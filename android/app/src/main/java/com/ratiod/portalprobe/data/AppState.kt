package com.ratiod.portalprobe.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.ratiod.portalprobe.logic.AcademicCalendar
import com.ratiod.portalprobe.logic.DataDiff
import com.ratiod.portalprobe.logic.compareData
import com.ratiod.portalprobe.logic.isMeaningfulAcademiaName
import com.ratiod.portalprobe.ui.theme.migrateTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.ratiod.portalprobe.logic.today
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.time.ZoneId

data class UpdateHistoryItem(val id: String, val timestamp: Long, val diff: DataDiff)

/** Thrown by the login functions: either a plain message or a CAPTCHA challenge. */
class LoginError(
    message: String,
    val type: String? = null,
    val image: String? = null,
    val cdigest: String? = null,
    val ocrStatus: String? = null,
    val loginFormFields: JsonElement? = null,
    val domainFieldName: String? = null,
    val captchaFieldName: String? = null,
    val randomDelimiter: String? = null,
) : Exception(message) {
    val isCaptcha get() = type == "CAPTCHA_REQUIRED" || type == "WRONG_CAPTCHA" || image != null
}

/**
 * Port of context/AppContext.tsx + context/ThemeContext.tsx: the app-wide
 * state, login, background sync and update-diff notifications.
 */
object AppState {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val reminderDispatcher = Dispatchers.Default.limitedParallelism(1)
    private lateinit var app: Context

    val userData = MutableStateFlow<JsonObject?>(null)
    val customDisplayName = MutableStateFlow("")
    val isUpdating = MutableStateFlow(false)
    val isOffline = MutableStateFlow(false)
    val isBackendError = MutableStateFlow(false)
    val backendErrorMsg = MutableStateFlow<String?>(null)
    val latestDiff = MutableStateFlow<DataDiff?>(null)
    val updateHistory = MutableStateFlow<List<UpdateHistoryItem>>(emptyList())
    val isUpdateHistoryOpen = MutableStateFlow(false)
    val showWelcome = MutableStateFlow(false)
    val profileSeed = MutableStateFlow("")
    val portalAuthOpen = MutableStateFlow(false)
    val portalAuthMode = MutableStateFlow("full")
    val isCheckingPortal = MutableStateFlow(false)
    val theme = MutableStateFlow("minimalist_minimalist-dark")
    /** AppContext.loginPromise: a login started on the login page that onboarding awaits. */
    val loginJob = MutableStateFlow<kotlinx.coroutines.Deferred<JsonObject>?>(null)
    /** Login page handed off to onboarding before the login finished (web: router.push("/onboarding")). */
    val onboardingPending = MutableStateFlow(false)
    /** Set when onboarding's background login failed (web: /login?error=bg_failed); a captcha
     *  challenge comes back as the [LoginError] itself so the login page can show it. */
    val loginBgError = MutableStateFlow<Throwable?>(null)

    /** In-memory only: what the last login job was started with, so the login page can resume
     *  a failed hand-off (e.g. a captcha OCR couldn't read) without retyping everything. */
    var lastLogin: Pair<Boolean, JsonObject>? = null

    fun startLoginJob(portal: Boolean, creds: JsonObject): kotlinx.coroutines.Deferred<JsonObject> {
        lastLogin = portal to creds
        return scope.async {
            val r = if (portal) performPortalLogin(creds) else performLogin(creds)
            lastLogin = null
            r
        }.also { loginJob.value = it }
    }
    /** Counts finished refreshes (the ratio_refresh_completed event). */
    val refreshCompleted = MutableStateFlow(0)

    private var updateInProgress = false
    private var hasRefreshed = false
    private val sessionNotificationsSent = HashSet<String>()

    val hasSession: Boolean get() = Storage.get("ratio_session") == "active"
    val isOnboarded: Boolean get() = Storage.get("ratiod_onboarded") == "true"

    fun init(context: Context) {
        app = context.applicationContext
        loadFromStorage()
        watchConnectivity()
        startCollectors()
    }

    /** (Re)read everything persisted — at launch, and after the legacy WebView data is migrated. */
    fun loadFromStorage() {
        theme.value = migrateTheme(Storage.get("ratiod_theme"))
        loadHistory()
        Storage.get("ratiod_custom_name")?.let { customDisplayName.value = it }

        var seed = Storage.get("ratio_profile_seed")
        var parsed = Storage.getJson("ratio_data").obj
        if (parsed != null) {
            val oldName = (parsed["profile"]["name"].strOrNull ?: "").trim()
            val profile = parsed["profile"].obj
            if (profile != null && !isMeaningfulAcademiaName(oldName, profile["regNo"].strOrNull)) {
                parsed = parsed.with("profile" to profile.with("name" to JsonPrimitive("Student")))
                Storage.setJson("ratio_data", parsed)
                if (seed?.trim()?.lowercase() == oldName.lowercase()) { Storage.remove("ratio_profile_seed"); seed = null }
            }
            userData.value = parsed
            if (!hasRefreshed) {
                hasRefreshed = true
                // Launch sync, then the throttled GitHub release check.
                scope.launch { runCatching { refreshData(parsed) }; AppUpdater.autoCheck() }
            }
        }
        if (seed != null) profileSeed.value = seed
        else parsed["profile"]["name"].strOrNull?.let { profileSeed.value = it; Storage.set("ratio_profile_seed", it) }
    }

    private fun startCollectors() {
        scope.launch {
            userData.collect { d ->
                if (d != null && d["profile"]["name"].truthy && Storage.get("ratio_profile_seed") == null) {
                    val s = d["profile"]["name"].str!!
                    profileSeed.value = s
                    Storage.set("ratio_profile_seed", s)
                }
            }
        }
        // Rescheduling is dozens of AlarmManager IPCs: run it off the main thread, one at a time,
        // and only when the schedule or the date changed (a sync usually only touches attendance).
        scope.launch {
            userData.map { it?.get("schedule") to today() }.distinctUntilChanged().collect { (schedule, _) ->
                withContext(reminderDispatcher) { Notifications.scheduleClassReminders(schedule) }
            }
        }
        scope.launch {
            Storage.changes.collect { k ->
                if (k == "ratio_notifications_changed" || k == CustomClassesEvent)
                    withContext(reminderDispatcher) { Notifications.scheduleClassReminders(userData.value?.get("schedule")) }
            }
        }
        scope.launch { latestDiff.collect { it?.let(::notifyDiff) } }
    }

    private const val CustomClassesEvent = "custom_classes_updated"

    /** Apply a theme after [delayMs], outliving whatever UI asked for it (a sheet that is closing). */
    fun setThemeLater(full: String, delayMs: Long) {
        scope.launch { kotlinx.coroutines.delay(delayMs); setTheme(full) }
    }

    fun setTheme(full: String) {
        val m = migrateTheme(full)
        theme.value = m
        Storage.set("ratiod_theme", m)
    }

    fun setCustomDisplayName(name: String) {
        customDisplayName.value = name
        Storage.set("ratiod_custom_name", name)
    }

    fun setProfileSeed(seed: String) {
        profileSeed.value = seed
        Storage.set("ratio_profile_seed", seed)
    }

    private fun watchConnectivity() {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        fun online() = cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        isOffline.value = !online()
        cm.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { isOffline.value = false }
                override fun onLost(network: Network) { isOffline.value = !online() }
            })
    }

    // ---------------- update history ----------------

    private fun cleanup(h: List<UpdateHistoryItem>): List<UpdateHistoryItem> {
        val cutoff = LocalDate.now().minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return h.filter { it.timestamp >= cutoff }
    }

    private fun historyJson(h: List<UpdateHistoryItem>) = JsonArray(h.map {
        JsonObject(mapOf("id" to JsonPrimitive(it.id), "timestamp" to JsonPrimitive(it.timestamp), "diff" to it.diff.toJson()))
    })

    private fun loadHistory() {
        val saved = Storage.getJson("ratio_update_history") ?: return
        val items = saved.list.map { UpdateHistoryItem(it["id"].str ?: "", it["timestamp"].numOr0.toLong(), DataDiff.fromJson(it["diff"])) }
        val cleaned = cleanup(items)
        updateHistory.value = cleaned
        Storage.setJson("ratio_update_history", historyJson(cleaned))
    }

    // ---------------- auth ----------------

    private fun setSessionCookie() = Storage.set("ratio_session", "active")

    private fun checkConnectivity(e: Throwable) {
        if (e.message != "timeout" && e !is java.io.IOException) return
        if (isOffline.value) return
        isBackendError.value = true
    }

    private fun throwDetail(detail: JsonElement?, fallback: String): Nothing {
        if (detail is JsonObject) throw LoginError(detail["message"].strOrNull ?: fallback, detail["type"].strOrNull,
            detail["image"].strOrNull ?: detail["captcha_image"].strOrNull, detail["cdigest"].strOrNull ?: detail["session"].strOrNull,
            detail["ocrStatus"].strOrNull, detail["loginFormFields"], detail["domainFieldName"].strOrNull,
            detail["captchaFieldName"].strOrNull, detail["randomDelimiter"].strOrNull)
        throw LoginError(detail.strOrNull ?: fallback)
    }

    suspend fun performLogin(creds: JsonObject): JsonObject {
        isBackendError.value = false
        backendErrorMsg.value = null
        try {
            val res = NativeBackend.fetch("/login", creds)
            if (res.status in setOf(429, 502, 503, 504)) {
                isBackendError.value = true
                res.body["detail"].strOrNull?.let { backendErrorMsg.value = it }
                throw LoginError("Backend error")
            }
            val data = res.body.obj ?: JsonObject(emptyMap())
            if (!res.ok || !data["success"].truthy) throwDetail(data["detail"], "Login failed")
            data["cookies"]?.let { Storage.saveEncrypted("academia_cookies", it) }
            Storage.saveEncrypted("ratio_credentials", jsonOf("username" to creds["username"], "password" to creds["password"]))
            val previous = Storage.getJson("ratio_data").obj ?: JsonObject(emptyMap())
            val parsedName = (data["profile"]["name"].strOrNull ?: "").trim()
            val profileReady = data["profile"] != null && data["profileParsed"].str == "true" &&
                isMeaningfulAcademiaName(parsedName, data["profile"]["regNo"].strOrNull, creds["username"].str)
            val prevReady = isMeaningfulAcademiaName(previous["profile"]["name"].strOrNull, previous["profile"]["regNo"].strOrNull, creds["username"].str)
            val m = LinkedHashMap<String, JsonElement>(previous)
            m.putAll(data)
            m.remove("cookies")
            m["attendance"] = data["attendance"].takeIf { it.arrLen() > 0 } ?: previous["attendance"] ?: JsonArray(emptyList())
            m["marks"] = data["marks"].takeIf { it.arrLen() > 0 } ?: previous["marks"] ?: JsonArray(emptyList())
            m["profile"] = when {
                profileReady -> data["profile"]!!
                prevReady -> previous["profile"]!!
                else -> (data["profile"].obj ?: JsonObject(emptyMap())).with("name" to JsonPrimitive("Student"))
            }
            m["schedule"] = data["schedule"].takeIf { it.keyCount() > 0 } ?: previous["schedule"] ?: JsonObject(emptyMap())
            m["courses"] = data["courses"].takeIf { it.keyCount() > 0 } ?: previous["courses"] ?: JsonObject(emptyMap())
            m["isPortal"] = JsonPrimitive(previous["isPortal"].truthy)
            m.remove("profileParsed")
            m["timetable"] = m["schedule"]!!
            val merged = JsonObject(m)
            setSessionCookie()
            userData.value = merged
            Storage.setJson("ratio_data", merged)
            return merged
        } catch (e: LoginError) {
            if (e.message == "Backend error") isBackendError.value = true
            throw e
        } catch (e: Exception) {
            checkConnectivity(e)
            throw LoginError(e.message ?: "Authentication failed.")
        }
    }

    suspend fun performPortalLogin(creds: JsonObject): JsonObject {
        isBackendError.value = false
        backendErrorMsg.value = null
        try {
            var digest = creds["cdigest"].strOrNull
            if (digest == null && creds["captcha"].truthy) {
                val cap = NativeBackend.fetch("/portal/captcha")
                if (!cap.ok || !cap.body["session"].truthy) throw LoginError(cap.body["detail"].strOrNull ?: "Failed to load portal security check")
                digest = cap.body["session"].str
            }
            val res = NativeBackend.fetch("/portal/login", jsonOf(
                "username" to creds["username"], "password" to creds["password"], "captcha" to creds["captcha"].strOrNull,
                "cdigest" to digest, "loginFormFields" to creds["loginFormFields"], "domainFieldName" to creds["domainFieldName"],
                "captchaFieldName" to creds["captchaFieldName"], "randomDelimiter" to creds["randomDelimiter"]))
            if (res.status in setOf(429, 502, 503, 504)) {
                isBackendError.value = true
                res.body["detail"].strOrNull?.let { backendErrorMsg.value = it }
                throw LoginError("Backend error")
            }
            val data = res.body.obj ?: JsonObject(emptyMap())
            if (!res.ok || !data["success"].truthy) {
                val detail = data["detail"]
                if (detail is JsonObject) {
                    val type = detail["type"].str
                    if (type == "WRONG_CAPTCHA" || type == "CAPTCHA_REQUIRED") {
                        val img = detail["captcha_image"].strOrNull ?: detail["image"].strOrNull
                        val dg = detail["cdigest"].strOrNull ?: detail["session"].strOrNull
                        if (img != null && dg != null) throw LoginError(detail["message"].strOrNull ?: "Invalid captcha. Please enter the new one.",
                            "CAPTCHA_REQUIRED", img, dg, detail["ocrStatus"].strOrNull, detail["loginFormFields"], detail["domainFieldName"].strOrNull,
                            detail["captchaFieldName"].strOrNull, detail["randomDelimiter"].strOrNull)
                        val fresh = NativeBackend.fetch("/portal/captcha").body
                        throw LoginError(detail["message"].strOrNull ?: "Invalid captcha. Please enter the new one.", "CAPTCHA_REQUIRED",
                            fresh["captcha_image"].strOrNull ?: fresh["image"].strOrNull, fresh["session"].strOrNull, null, fresh["loginFormFields"],
                            fresh["domainFieldName"].strOrNull, fresh["captchaFieldName"].strOrNull, fresh["randomDelimiter"].strOrNull)
                    }
                    throwDetail(detail, "Login failed")
                }
                val d = detail.strOrNull
                if (d != null && (d.lowercase().contains("captcha"))) {
                    val fresh = NativeBackend.fetch("/portal/captcha").body
                    throw LoginError("Invalid captcha. Please enter the security check characters.", "CAPTCHA_REQUIRED",
                        fresh["captcha_image"].strOrNull ?: fresh["image"].strOrNull, fresh["session"].strOrNull)
                }
                throw LoginError(d ?: "Login failed")
            }
            data["cookies"]?.let { Storage.saveEncrypted("portal_cookies", it) }
            Storage.saveEncrypted("portal_credentials", jsonOf("username" to creds["username"], "password" to creds["password"]))
            setSessionCookie()
            val previous = Storage.getJson("ratio_data").obj ?: JsonObject(emptyMap())
            val m = LinkedHashMap<String, JsonElement>(previous)
            m.putAll(data)
            m.remove("cookies")
            m["isPortal"] = JsonPrimitive(true)
            m["profile"] = previous["profile"].takeIf { it.keyCount() > 0 } ?: data["profile"] ?: JsonObject(emptyMap())
            m["schedule"] = previous["schedule"].takeIf { it.keyCount() > 0 } ?: data["schedule"] ?: JsonObject(emptyMap())
            m["courses"] = previous["courses"].takeIf { it.keyCount() > 0 } ?: data["courses"] ?: JsonObject(emptyMap())
            m["timetable"] = m["schedule"]!!
            val merged = JsonObject(m)
            userData.value = merged
            Storage.setJson("ratio_data", merged)
            return merged
        } catch (e: LoginError) {
            if (e.message == "Backend error") isBackendError.value = true
            throw e
        } catch (e: Exception) {
            checkConnectivity(e)
            throw LoginError(e.message ?: "Authentication failed.")
        }
    }

    private val BadCredentialTypes = setOf("INVALID_CREDENTIALS", "ACCOUNT_LOCKED")

    /** Keep the username (to prefill) but drop a password the server rejected. */
    private fun forgetPassword(key: String) {
        val creds = Storage.loadDecrypted(key).obj ?: return
        Storage.saveEncrypted(key, JsonObject(creds - "password"))
    }

    fun logout() {
        lastLogin = null
        loginJob.value?.cancel()
        loginJob.value = null
        Storage.flushAll()
        NativeBackend.clearSession()
        sessionNotificationsSent.clear()
        userData.value = null
        updateHistory.value = emptyList()
        customDisplayName.value = ""
        profileSeed.value = ""
        theme.value = migrateTheme(null)
    }

    // ---------------- sync ----------------

    fun refreshAsync() { userData.value?.let { d -> scope.launch { refreshData(d) } } }

    suspend fun refreshData(existing: JsonObject): JsonObject {
        if (updateInProgress) return existing
        updateInProgress = true
        isUpdating.value = true
        isBackendError.value = false
        backendErrorMsg.value = null
        fun reportError(msg: String) { isBackendError.value = true; backendErrorMsg.value = msg }
        try {
            // keystore decrypts, the merge and the save stay off the main thread
            val (portalCookies, portalCreds, academiaCreds) = withContext(Dispatchers.IO) {
                Triple(Storage.loadDecrypted("portal_cookies"), Storage.loadDecrypted("portal_credentials"), Storage.loadDecrypted("ratio_credentials"))
            }
            val hasPortal = portalCookies.truthy || portalCreds["password"].truthy
            val hasCourses = existing["courses"].keyCount() > 0
            val needsCourses = !hasCourses && academiaCreds["username"].truthy && academiaCreds["password"].truthy
            if (!hasPortal && !needsCourses) return existing

            val portalJob = scope.async {
                if (!hasPortal) return@async null
                isCheckingPortal.value = true
                try {
                    val res = NativeBackend.fetch("/portal/refresh", jsonOf("cookies" to portalCookies,
                        "username" to portalCreds["username"], "password" to portalCreds["password"]), 60_000)
                    val data = res.body.obj
                    if (res.ok && data["success"].truthy && data["attendance"].arrLen() > 0) {
                        data!!["cookies"]?.let { withContext(Dispatchers.IO) { Storage.saveEncrypted("portal_cookies", it) } }
                        return@async data
                    }
                    if (res.status == 401 && portalCreds["password"].truthy) {
                        if (data["detail"]["type"].str in BadCredentialTypes) {
                            // a changed or locked password: stop retrying it silently on every foreground
                            forgetPassword("portal_credentials")
                            portalAuthMode.value = "full"
                        } else portalAuthMode.value = "captcha_only"
                        portalAuthOpen.value = true
                    }
                    reportError(data["detail"].takeIf { it is JsonPrimitive }.strOrNull ?: "student portal didn't sync")
                    null
                } catch (e: Exception) {
                    checkConnectivity(e)
                    reportError("student portal timed out")
                    null
                } finally {
                    isCheckingPortal.value = false
                }
            }
            val academiaJob = scope.async {
                if (!needsCourses) return@async null
                try {
                    val res = NativeBackend.fetch("/refresh", jsonOf("username" to academiaCreds["username"], "password" to academiaCreds["password"]), 60_000)
                    if (res.status == 401 && res.body["detail"]["type"].str in BadCredentialTypes) forgetPassword("ratio_credentials")
                    res.body.obj?.takeIf { res.ok && it["success"].truthy && it["courses"].keyCount() > 0 }
                } catch (_: Exception) { null }
            }
            val portal = portalJob.await()
            val academia = academiaJob.await()
            if (portal == null && academia == null) return existing

            return withContext(Dispatchers.Default) {
                val m = LinkedHashMap<String, JsonElement>(existing)
                if (portal != null) {
                    m["attendance"] = portal["attendance"]!!
                    m["isPortal"] = JsonPrimitive(true)
                    for (k in listOf("monthly", "marks")) {
                        val v = portal[k]
                        if (v != null && (v !is JsonArray || v.isNotEmpty())) m[k] = v
                    }
                }
                academia?.get("courses")?.takeIf { it.keyCount() > 0 }?.let { m["courses"] = it }
                setSessionCookie()
                var merged = JsonObject(m)
                val hasOld = existing["attendance"].arrLen() > 0 || existing["marks"].arrLen() > 0
                val diff = if (hasOld) compareData(existing, merged) else null
                if (diff != null) {
                    latestDiff.value = diff
                    val ts = System.currentTimeMillis()
                    val updated = cleanup(listOf(UpdateHistoryItem("update-$ts", ts, diff)) + updateHistory.value)
                    updateHistory.value = updated
                    Storage.setJson("ratio_update_history", historyJson(updated))
                    val changed = (diff.attendanceChanges.map { it.course } + diff.newMarks.map { it.course }).toSet()
                    val now = JsonPrimitive(System.currentTimeMillis())
                    merged = merged.with(
                        "attendance" to JsonArray(merged["attendance"].list.map { a ->
                            val key = a["title"].strOrNull ?: a["course"].strOrNull ?: a["code"].strOrNull
                            a.obj!!.with("updatedAt" to if (key in changed) now else (a["updatedAt"] ?: JsonPrimitive(0)))
                        }),
                        "marks" to JsonArray(merged["marks"].list.map { mk ->
                            val key = mk["courseTitle"].strOrNull ?: mk["courseCode"].strOrNull
                            mk.obj!!.with("updatedAt" to if (key in changed) now else (mk["updatedAt"] ?: JsonPrimitive(0)))
                        }),
                    )
                }
                userData.value = merged
                Storage.setJson("ratio_data", merged)
                merged
            }
        } finally {
            isUpdating.value = false
            updateInProgress = false
            refreshCompleted.value++
        }
    }

    /** visibilitychange → visible: re-sync when the portal is linked. */
    fun onForeground() {
        // the in-memory copy is what was last saved; re-parsing it on every foreground was main-thread work
        val saved = userData.value ?: return
        scope.launch {
            val linked = withContext(Dispatchers.IO) {
                Storage.loadDecrypted("portal_cookies").truthy || Storage.loadDecrypted("portal_credentials")["password"].truthy
            }
            if (linked) refreshData(saved)
        }
    }

    private fun notifyDiff(diff: DataDiff) {
        diff.attendanceChanges.forEach { c ->
            val id = "att-${c.course}-${c.newMargin}-${c.newPercent}"
            if (!sessionNotificationsSent.add(id)) return@forEach
            val dir = if (c.diff > 0) "Increased" else "Decreased"
            val icon = if (c.diff > 0) "📈" else "📉"
            val label = if (c.newPercent >= 75) "Margin" else "Required"
            Notifications.send("Attendance $dir", "$icon ${c.course}: $label ${c.oldMargin} -> ${c.newMargin}", "attendance-${c.course}")
        }
        diff.newMarks.forEach { mk ->
            val id = "mark-${mk.course}-${mk.test}-${mk.score}"
            if (!sessionNotificationsSent.add(id)) return@forEach
            Notifications.send("New Marks: ${mk.course}", "📝 ${mk.test}: ${jsNum(mk.score)}/${jsNum(mk.max)} scored!", "marks-${mk.course}-${mk.test}")
        }
    }

    /** AppContext.calendarData */
    val calendar get() = AcademicCalendar.events
}
