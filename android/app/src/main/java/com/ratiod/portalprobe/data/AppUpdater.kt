package com.ratiod.portalprobe.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.ratiod.portalprobe.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val updateAvailable: Boolean,
    val tagName: String,
    val releaseName: String,
    val changelog: String,
    val apkUrl: String?,
    val apkSize: Long,
    val currentVersion: String,
    val checkFailed: Boolean = false,
    val message: String? = null,
)

/**
 * Checks GitHub Releases for a newer signed APK, downloads it and hands it to
 * the system installer. Replaces AppUpdaterPlugin.java, fixing:
 *  - the launch check only ran after a portal sync, so most launches never checked;
 *  - a stale staged APK from an older release could be "installed" again;
 *  - downloads were never verified, so a wrong package, an older build or an APK
 *    signed with a different key only failed inside the system installer.
 */
object AppUpdater {
    private const val TAG = "AppUpdater"
    private val REPO = BuildConfig.GITHUB_REPO
    private val RELEASES_API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val ANNOUNCEMENTS_API = "https://api.getratiod.lol/api/announcements"
    private const val UA = "RatioD-Android-App"
    private const val LAST_CHECK_KEY = "ratio_update_last_check"
    /** Auto checks at most this often; a manual check always runs. */
    private const val AUTO_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L

    private lateinit var app: Context
    /** Every hop, redirects included, must stay on GitHub (or the announcements API) over HTTPS. */
    private fun isAllowedHost(url: okhttp3.HttpUrl): Boolean {
        val h = url.host
        return url.isHttps && (h == "github.com" || h == "api.github.com" || h.endsWith(".githubusercontent.com") || h == "api.getratiod.lol")
    }
    private val client = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS)
        .addNetworkInterceptor { chain ->
            val url = chain.request().url
            if (!isAllowedHost(url)) throw java.io.IOException("Blocked request to an unexpected host")
            chain.proceed(chain.request())
        }.build()

    /** download progress 0..100, or -1 when idle */
    private val _progress = MutableStateFlow(-1)
    val progress: StateFlow<Int> = _progress

    /** Set when an automatic check found (and staged) an update; the UI shows the prompt. */
    private val _prompt = MutableStateFlow<Pair<UpdateInfo, Boolean>?>(null)
    val prompt: StateFlow<Pair<UpdateInfo, Boolean>?> = _prompt
    fun dismissPrompt() { _prompt.value = null }

    fun init(context: Context) { app = context.applicationContext }

    val currentVersion: String
        get() = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "1.0.0"

    private val currentVersionCode: Long
        get() = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).let(::versionCodeOf) }.getOrDefault(0L)

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    suspend fun getAnnouncements(): JsonElement = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(ANNOUNCEMENTS_API).header("User-Agent", UA).header("Accept", "application/json").build()
        client.newCall(req).execute().use { r ->
            val body = r.body?.string()
            if (!r.isSuccessful || body == null) throw BackendException("Announcements could not be loaded (HTTP ${r.code}).")
            parseJsonOrNull(body) ?: throw BackendException("Announcements could not be loaded.")
        }
    }

    suspend fun checkUpdate(): UpdateInfo = withContext(Dispatchers.IO) {
        val current = currentVersion
        try {
            val req = Request.Builder().url(RELEASES_API).header("User-Agent", UA).header("Accept", "application/vnd.github+json").build()
            client.newCall(req).execute().use { r ->
                if (r.code == 403 || r.code == 404 || r.code == 429 || !r.isSuccessful) {
                    return@withContext checkLatestReleasePage(current) ?: if (r.code in setOf(403, 404, 429)) noPublicRelease(current)
                    else throw BackendException("GitHub Releases could not be reached. Check your connection and try again.")
                }
                val json = parseJsonOrNull(r.body?.string()) ?: throw BackendException("Empty response from GitHub API")
                val tag = (json["tag_name"].str ?: "").trim()
                val asset = json["assets"].list.firstOrNull { (it["name"].str ?: "").lowercase().endsWith(".apk") }
                val apkUrl = asset["browser_download_url"].strOrNull
                UpdateInfo(
                    updateAvailable = isNewerVersion(tag, current) && apkUrl != null,
                    tagName = tag, releaseName = json["name"].strOrNull ?: tag, changelog = json["body"].str ?: "",
                    apkUrl = apkUrl, apkSize = asset["size"].numOr0.toLong(), currentVersion = current,
                )
            }
        } catch (e: BackendException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check GitHub releases: ${e.message}", e)
            runCatching { checkLatestReleasePage(current) }.getOrNull()
                ?: throw BackendException("GitHub Releases could not be reached. Check your connection and try again.")
        }
    }

    /** The /releases/latest page redirects to /releases/tag/<tag>, which works without the API quota. */
    private fun checkLatestReleasePage(current: String): UpdateInfo? {
        val req = Request.Builder().url("https://github.com/$REPO/releases/latest").header("User-Agent", UA).header("Accept", "text/html").build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return null
            val m = Regex("/releases/tag/([^/]+)$").find(r.request.url.encodedPath) ?: return null
            val tag = URLDecoder.decode(m.groupValues[1], "UTF-8")
            return UpdateInfo(isNewerVersion(tag, current), tag, "Ratio'd $tag", "",
                "https://github.com/$REPO/releases/download/$tag/ratiod-$tag.apk", 0, current)
        }
    }

    private fun noPublicRelease(current: String) = UpdateInfo(false, "", "", "", null, 0, current, checkFailed = true,
        message = "No public GitHub release is available. The app cannot read private repository releases.")

    fun isNewerVersion(remoteTag: String, local: String): Boolean {
        val r = remoteTag.replace(Regex("^[vV]"), "").trim()
        val l = local.replace(Regex("^[vV]"), "").trim()
        val rPre = r.indexOf('-')
        val lPre = l.indexOf('-')
        val rCore = (if (rPre >= 0) r.substring(0, rPre) else r).split("+")[0]
        val lCore = (if (lPre >= 0) l.substring(0, lPre) else l).split("+")[0]
        if (rCore.isEmpty() || lCore.isEmpty()) return false
        val rp = rCore.split(".")
        val lp = lCore.split(".")
        for (i in 0 until maxOf(rp.size, lp.size)) {
            val a = rp.getOrNull(i)?.let { if (it.matches(Regex("""\d+"""))) it.toIntOrNull() else null } ?: if (i < rp.size) return false else 0
            val b = lp.getOrNull(i)?.let { if (it.matches(Regex("""\d+"""))) it.toIntOrNull() else null } ?: if (i < lp.size) return false else 0
            if (a > b) return true
            if (a < b) return false
        }
        return rPre < 0 && lPre >= 0
    }

    /** App-private cache only: external cache is writable by other apps on older Android. */
    private fun updatesDir(): File = File(app.cacheDir, "updates").also { it.mkdirs() }
    private fun stagedApk(): File = File(updatesDir(), "ratiod-update.apk")
    private fun stagedTagFile(): File = File(updatesDir(), "ratiod-update.tag")

    /** True if the staged APK is for [tag] and still passes verification. */
    fun isStaged(tag: String): Boolean {
        val apk = stagedApk()
        return apk.isFile && apk.length() > 0 && runCatching { stagedTagFile().readText() }.getOrNull() == tag && verify(apk) == null
    }

    suspend fun downloadUpdate(info: UpdateInfo) = withContext(Dispatchers.IO) {
        val url = info.apkUrl ?: throw BackendException("apkUrl is required")
        val uri = Uri.parse(url)
        val host = uri.host
        if (!"https".equals(uri.scheme, true) || host == null || !(host.equals("github.com", true) || host.endsWith(".githubusercontent.com")))
            throw BackendException("Update APK must come from GitHub over HTTPS")
        if (isStaged(info.tagName)) { _progress.value = 100; return@withContext }
        val apk = stagedApk()
        val part = File(apk.parentFile, "ratiod-update.apk.part")
        part.delete()
        _progress.value = 0
        try {
            client.newCall(Request.Builder().url(url).header("User-Agent", UA).build()).execute().use { r ->
                if (!r.isSuccessful) throw BackendException("Download failed: HTTP ${r.code}")
                val body = r.body ?: throw BackendException("Empty body while downloading APK")
                val total = body.contentLength()
                var done = 0L
                body.byteStream().use { input ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(16 * 1024)
                        var last = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val now = System.currentTimeMillis()
                            if (now - last > 200) { last = now; _progress.value = if (total > 0) (done * 100 / total).toInt() else 0 }
                        }
                    }
                }
                if (done == 0L || (total > 0 && done != total)) { part.delete(); throw BackendException("The update download was incomplete.") }
            }
            verify(part)?.let { part.delete(); throw BackendException(it) }
            apk.delete()
            if (!part.renameTo(apk)) { part.delete(); throw BackendException("Could not save the downloaded update.") }
            stagedTagFile().writeText(info.tagName)
            _progress.value = 100
        } catch (e: Exception) {
            _progress.value = -1
            throw e
        }
    }

    /** Returns a reason the APK must not be installed, or null if it is a valid upgrade. */
    @Suppress("DEPRECATION")
    private fun verify(file: File): String? {
        val pm = app.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return "The downloaded file is not a valid APK."
        if (archive.packageName != app.packageName) return "The downloaded APK is for a different app."
        if (versionCodeOf(archive) <= currentVersionCode) return "The downloaded APK is not newer than this version."
        // fail closed: no installed info or no signatures to compare means no install
        val installed = runCatching { pm.getPackageInfo(app.packageName, flags) }.getOrNull() ?: return "Could not verify the update's signature."
        val a = signaturesOf(archive)
        val b = signaturesOf(installed)
        if (a.isEmpty() || b.isEmpty()) return "Could not verify the update's signature."
        if (a != b) return "The update is signed with a different key and can't replace this install."
        return null
    }

    @Suppress("DEPRECATION")
    private fun signaturesOf(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.let {
            if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory
        } else info.signatures
        return sigs?.map { it.toCharsString() }?.toSet() ?: emptySet()
    }

    fun canRequestPackageInstalls(): Boolean =
        Build.VERSION.SDK_INT < 26 || app.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).setData(Uri.parse("package:${app.packageName}")))
        }
    }

    fun installDownloadedUpdate(context: Context) {
        if (!canRequestPackageInstalls()) throw BackendException("Allow Ratio'd to install apps in Android settings, then tap Install again.")
        val apk = stagedApk()
        if (!apk.isFile || apk.length() == 0L) throw BackendException("The update has not finished downloading. Check again in a moment.")
        // re-check right before handing it to the installer
        verify(apk)?.let { apk.delete(); throw BackendException(it) }
        val uri = FileProvider.getUriForFile(context, "${app.packageName}.fileprovider", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Quiet launch check, run once the launch sync settles. Throttled; stages
     * the APK in the background and raises [prompt] when there is one.
     */
    suspend fun autoCheck() {
        val last = Storage.get(LAST_CHECK_KEY)?.toLongOrNull() ?: 0L
        if (System.currentTimeMillis() - last < AUTO_CHECK_INTERVAL_MS) return
        try {
            val info = checkUpdate()
            Storage.set(LAST_CHECK_KEY, System.currentTimeMillis().toString())
            if (!info.updateAvailable || info.apkUrl == null) return
            val downloaded = runCatching { downloadUpdate(info) }.isSuccess
            _prompt.value = info to downloaded
        } catch (_: Exception) {
            // quiet: Settings offers a manual check
        }
    }
}
