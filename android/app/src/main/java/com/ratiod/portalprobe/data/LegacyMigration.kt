package com.ratiod.portalprobe.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * One-time import of the Capacitor build's data.
 *
 * The old app was a WebView at https://localhost: everything lived in its
 * localStorage, the session flag was a cookie, and credentials/cookies were
 * AES-GCM encrypted with a non-extractable key in IndexedDB. A hidden WebView
 * at the same origin can read all of that (and decrypt in-page with the same
 * key), so we copy it into native storage and re-encrypt secrets with the
 * Android Keystore. Native values that already exist are never overwritten.
 */
object LegacyMigration {
    private const val TAG = "LegacyMigration"
    private const val DONE_KEY = "ratiod_native_migrated"
    private const val ATTEMPTS_KEY = "ratiod_native_migration_attempts"
    /** A read that keeps failing (timeout, WebView error) is retried on this many launches before giving up. */
    private const val MAX_ATTEMPTS = 3
    private const val ORIGIN = "https://localhost"
    private val SECRET_KEYS = listOf("ratio_credentials", "academia_cookies", "portal_cookies", "portal_credentials")

    fun needed(context: Context): Boolean =
        Storage.get(DONE_KEY) == null && File(context.applicationInfo.dataDir, "app_webview").isDirectory

    /**
     * Once migration has finished (the data was read, or every attempt failed), the old WebView's data (localStorage, IndexedDB with the
     * old encryption key, cookies, caches) is dead weight. Must run before anything in
     * this process creates a WebView, so call it first thing at launch.
     */
    fun cleanupIfDone(context: Context) {
        if (Storage.get(DONE_KEY) == null) return
        val data = context.applicationInfo.dataDir
        val dirs = listOf(
            File(data, "app_webview"),
            File(data, "app_textures"),
            File(context.cacheDir, "WebView"),
            File(context.cacheDir, "org.chromium.android_webview"),
        )
        for (d in dirs) if (d.exists()) {
            val ok = d.deleteRecursively()
            Log.i(TAG, "removed legacy ${d.name}: $ok")
        }
    }

    /** Clears the old origin's storage and cookies in-process (directories go next launch). */
    private fun wipeWebData() {
        try {
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        } catch (e: Throwable) { Log.w(TAG, "wipe failed", e) }
    }

    private val DUMP_JS = """
        (async () => {
          const ls = {};
          for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i); ls[k] = localStorage.getItem(k); }
          const secrets = {};
          try {
            const db = await new Promise((res, rej) => { const r = indexedDB.open('ratio_secure', 1);
              r.onupgradeneeded = e => e.target.result.createObjectStore('keys'); r.onsuccess = e => res(e.target.result); r.onerror = () => rej(r.error); });
            const key = await new Promise((res, rej) => { const g = db.transaction('keys', 'readonly').objectStore('keys').get('dk');
              g.onsuccess = () => res(g.result); g.onerror = () => rej(g.error); });
            if (key) for (const k of ${SECRET_KEYS.joinToString(",", "[", "]") { "'$it'" }}) {
              const raw = ls[k]; if (!raw) continue;
              try {
                const buf = Uint8Array.from(atob(raw), c => c.charCodeAt(0));
                const pt = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: buf.slice(0, 12) }, key, buf.slice(12));
                secrets[k] = new TextDecoder().decode(pt);
              } catch (e) {}
            }
          } catch (e) {}
          return JSON.stringify({ ls, secrets });
        })()
    """.trimIndent()

    /** Runs on the main thread; [done] is always called exactly once (also on failure/timeout). */
    @SuppressLint("SetJavaScriptEnabled")
    fun run(context: Context, done: (imported: Boolean) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        var finished = false
        var web: WebView? = null
        fun finish(imported: Boolean, readOk: Boolean = false) {
            if (finished) return
            finished = true
            // Only a successful read ends the migration. A failed one leaves the old data in place
            // and tries again next launch; marking it done would let cleanupIfDone delete it unread.
            val attempts = (Storage.get(ATTEMPTS_KEY)?.toIntOrNull() ?: 0) + 1
            if (readOk || attempts >= MAX_ATTEMPTS) { Storage.set(DONE_KEY, "1"); Storage.remove(ATTEMPTS_KEY) }
            else Storage.set(ATTEMPTS_KEY, attempts.toString())
            main.post {
                web?.destroy(); web = null
                // only wipe once the dump was read and imported: secrets can't be decrypted afterwards
                if (readOk) wipeWebData()
            }
            done(imported)
        }
        main.postDelayed({ if (!finished) { Log.w(TAG, "timed out"); finish(false) } }, 5000)

        try {
            val w = WebView(context.applicationContext)
            web = w
            w.settings.javaScriptEnabled = true
            w.settings.domStorageEnabled = true
            w.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    if (request.url.host == "localhost") WebResourceResponse("text/html", "utf-8", "<!doctype html><title>m</title>".byteInputStream())
                    else WebResourceResponse("text/plain", "utf-8", "".byteInputStream()) // never touch the network

                override fun onPageFinished(view: WebView, url: String) {
                    // evaluateJavascript can't await, so hand the promise result back through a title change
                    view.evaluateJavascript("$DUMP_JS.then(r => { window.__r = r; document.title = 'ready'; })", null)
                    pollResult(view, 0)
                }

                private fun pollResult(view: WebView, n: Int) {
                    view.evaluateJavascript("window.__r || null") { r ->
                        if (finished) return@evaluateJavascript
                        if (r == null || r == "null") {
                            if (n < 40) main.postDelayed({ pollResult(view, n + 1) }, 100) else finish(false)
                        } else {
                            val n = importDump(r)
                            finish(imported = (n ?: 0) > 0, readOk = n != null)
                        }
                    }
                }
            }
            w.loadUrl("$ORIGIN/")
        } catch (e: Throwable) {
            Log.w(TAG, "webview unavailable", e)
            finish(false)
        }
    }

    /** Number of values imported, or null if the dump couldn't be read. */
    private fun importDump(jsResult: String): Int? = try {
        // evaluateJavascript returns the string JSON-encoded once more
        val json = parseJsonOrNull((parseJsonOrNull(jsResult) as JsonPrimitive).content) as JsonObject
        val ls = json["ls"] as? JsonObject ?: JsonObject(emptyMap())
        val secrets = json["secrets"] as? JsonObject ?: JsonObject(emptyMap())
        var count = 0
        for ((k, v) in ls) {
            if (k in SECRET_KEYS || k == "ratio_internal_dk") continue
            if (Storage.get(k) == null) { Storage.set(k, v.jsonPrimitive.content); count++ }
        }
        for ((k, v) in secrets) {
            if (Storage.loadDecrypted(k) == null) parseJsonOrNull(v.jsonPrimitive.content)?.let { Storage.saveEncrypted(k, it); count++ }
        }
        val cookies = CookieManager.getInstance().getCookie(ORIGIN) ?: ""
        if (cookies.split(";").any { it.trim().startsWith("ratio_session=") } && Storage.get("ratio_session") == null) {
            Storage.set("ratio_session", "active"); count++
        }
        Log.i(TAG, "imported $count values (${secrets.size} secrets)")
        count
    } catch (e: Throwable) {
        Log.w(TAG, "import failed", e)
        null
    }
}
