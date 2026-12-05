package com.ratiod.portalprobe.data

import android.content.Context
import android.util.Base64
import com.ratiod.core.NativeCore
import com.ratiod.portalprobe.NativeCoreManager
import com.ratiod.portalprobe.PortalProbePlugin
import com.ratiod.portalprobe.compat.JSObject
import com.ratiod.portalprobe.compat.PluginCall
import com.ratiod.portalprobe.logic.isMeaningfulAcademiaName
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.coroutines.resume

/** A JSON response with an HTTP-like status, as backendProxy.ts produced. */
data class BackendResponse(val status: Int, val body: JsonElement) {
    val ok get() = status in 200..299
}

class BackendException(message: String) : Exception(message)

/**
 * Port of utils/backendProxy.ts handleNativeBridge: routes each endpoint to the
 * Rust NativeCore (path A) or the Java OkHttp probe (path B).
 */
object NativeBackend {
    private lateinit var plugin: PortalProbePlugin

    fun init(context: Context) {
        if (::plugin.isInitialized) return
        plugin = PortalProbePlugin().also { it.attach(context) }
    }

    private fun resp(body: JsonElement, status: Int = 200) = BackendResponse(status, body)
    private fun detail(msg: String, status: Int) = resp(jsonOf("detail" to msg), status)

    private suspend fun call(args: JsonObject = JsonObject(emptyMap()), fn: (PluginCall) -> Unit): JsonElement =
        suspendCancellableCoroutine { cont ->
            val data = JSObject(args.toString())
            fn(PluginCall(data, object : PluginCall.Callback {
                override fun onResolve(result: JSObject) {
                    if (cont.isActive) cont.resume(parseJsonOrNull(result.toString()) ?: JsonObject(emptyMap()))
                }
                override fun onReject(message: String) {
                    if (cont.isActive) cont.resumeWith(Result.failure(BackendException(message)))
                }
            }))
        }

    private suspend fun nativeInvoke(request: JsonObject): JsonElement =
        call(jsonOf("request" to request)) { plugin.nativeInvoke(it) }

    private fun req(service: String, method: String, vararg extra: Pair<String, Any?>): JsonObject =
        jsonOf("apiVersion" to 1, "service" to service, "method" to method, *extra.filter { it.second != null }.toTypedArray())

    private fun nativeErrorResponse(error: JsonElement?, fallback: String = "Refresh failed"): BackendResponse {
        val code = (error["code"].strOrNull ?: "").uppercase()
        val message = error["message"].strOrNull ?: fallback
        val authError = code in setOf("SESSION_EXPIRED", "SESSION_CONFLICT", "INVALID_CREDENTIALS", "ACCOUNT_LOCKED",
            "CAPTCHA_REQUIRED", "CAPTCHA_REJECTED", "OCR_UNCERTAIN", "OCR_UNAVAILABLE")
        return resp(jsonOf("detail" to jsonOf("type" to code.ifEmpty { "NATIVE_ERROR" }, "message" to message)), if (authError) 401 else 502)
    }

    private fun extractRefreshSections(sec: JsonElement?, isPortal: Boolean, fallbackUsername: String? = null): JsonObject {
        val att = if (sec["attendance"]["ok"].truthy) sec["attendance"]["data"] else jsonOf("attendance" to emptyList<Any>(), "monthly" to emptyList<Any>())
        val tt = if (sec["timetable"]["ok"].truthy) sec["timetable"]["data"] else jsonOf("schedule" to emptyMap<String, Any>(), "courses" to emptyMap<String, Any>())
        val prof = if (sec["profile"]["ok"].truthy) sec["profile"]["data"] else tt["profile"] ?: (if (fallbackUsername != null) jsonOf("regNo" to fallbackUsername) else JsonObject(emptyMap()))
        val marks = if (sec["marks"]["ok"].truthy) sec["marks"]["data"] else jsonOf("marks" to emptyList<Any>())
        val requiredOk = if (isPortal) sec["attendance"]["ok"].truthy else sec["timetable"]["ok"].truthy
        val m = linkedMapOf<String, Any?>("success" to requiredOk, "isPortal" to isPortal)
        if (isPortal) {
            m["attendance"] = att["attendance"] ?: emptyList<Any>()
            m["monthly"] = att["monthly"] ?: emptyList<Any>()
            m["profile"] = prof ?: JsonObject(emptyMap())
            m["marks"] = marks["marks"] ?: emptyList<Any>()
        } else m["profile"] = prof ?: JsonObject(emptyMap())
        m["schedule"] = tt["schedule"] ?: JsonObject(emptyMap())
        m["timetable"] = tt["schedule"] ?: JsonObject(emptyMap())
        m["courses"] = tt["courses"] ?: JsonObject(emptyMap())
        return toJson(m) as JsonObject
    }

    private suspend fun isNative(): Boolean = NativeCore.isAvailable() || NativeCoreManager.getInstance().isReady

    suspend fun fetch(endpoint: String, body: JsonObject = JsonObject(emptyMap()), timeoutMs: Long = 25_000): BackendResponse =
        try {
            withTimeout(timeoutMs) { route(endpoint, body) }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw BackendException("timeout")
        }

    private suspend fun route(endpoint: String, creds: JsonObject): BackendResponse {
        if (endpoint == "/api/announcements") return try {
            resp(AppUpdater.getAnnouncements())
        } catch (e: Exception) {
            detail(e.message ?: "Announcements could not be loaded.", 502)
        }

        if (isNative()) {
            when (endpoint) {
                "/portal/captcha" -> return try {
                    val res = nativeInvoke(req("portal", "loadCaptcha"))
                    val ch = res["data"] ?: res["error"]["challenge"]
                    if (ch != null) resp(jsonOf("session" to ch["challengeId"], "cdigest" to ch["challengeId"], "image" to ch["image"],
                        "captcha_image" to ch["image"], "ocrStatus" to (ch["ocrStatus"].strOrNull ?: "unavailable")))
                    else detail(res["error"]["message"].strOrNull ?: "Failed to load portal captcha", 503)
                } catch (e: Exception) { detail(e.message ?: "Native CAPTCHA exception", 503) }

                "/portal/login" -> return try {
                    val manual = (creds["captcha"].strOrNull ?: "").trim().isNotEmpty()
                    val challengeId = creds["cdigest"].strOrNull ?: creds["session"].strOrNull ?: creds["challengeId"].strOrNull
                    val loginRes = nativeInvoke(req("portal", "login", "username" to creds["username"], "password" to creds["password"],
                        "useOcr" to !manual, "challengeId" to challengeId, "captchaAnswer" to if (manual) creds["captcha"].str!!.trim() else null))
                    if (loginRes["ok"].truthy) {
                        val refresh = nativeInvoke(req("portal", "refresh"))
                        val merged = extractRefreshSections(refresh["data"]["sections"], true, creds["username"].str)
                        resp(merged.with("cookies" to (refresh["data"]["cookies"] ?: JsonObject(emptyMap()))))
                    } else {
                        val err = loginRes["error"]
                        val code = err["code"].str
                        if (code in setOf("CAPTCHA_REQUIRED", "CAPTCHA_REJECTED", "OCR_UNAVAILABLE", "OCR_UNCERTAIN")) {
                            val ch = err["challenge"]
                            resp(jsonOf("success" to false, "detail" to jsonOf(
                                "type" to if (code == "CAPTCHA_REQUIRED") "CAPTCHA_REQUIRED" else "WRONG_CAPTCHA",
                                "image" to ch["image"], "captcha_image" to ch["image"], "cdigest" to ch["challengeId"], "session" to ch["challengeId"],
                                "ocrStatus" to (ch["ocrStatus"].strOrNull ?: "unavailable"),
                                "message" to (err["message"].strOrNull ?: "Enter the CAPTCHA to continue."))), 401)
                        } else resp(jsonOf("success" to false, "detail" to jsonOf("type" to (code ?: "PORTAL_LOGIN_FAILED"),
                            "message" to (err["message"].strOrNull ?: "Student Portal login failed."))), 401)
                    }
                } catch (e: Exception) { detail(e.message ?: "Portal login exception", 500) }

                "/login" -> return try {
                    val loginRes = nativeInvoke(req("academia", "login", "username" to creds["username"], "password" to creds["password"], "useOcr" to false,
                        "challengeId" to (creds["cdigest"].strOrNull ?: creds["challengeId"].strOrNull),
                        "captchaAnswer" to creds["captcha"].strOrNull?.trim()))
                    if (loginRes["ok"].truthy) {
                        val tt = nativeInvoke(req("academia", "getTimetable"))
                        if (!tt["ok"].truthy) nativeErrorResponse(tt["error"], "Academia timetable could not be parsed")
                        else {
                            val data = tt["data"]
                            val prof = data["profile"].obj ?: JsonObject(emptyMap())
                            val realName = (prof["name"].strOrNull ?: "").trim()
                            val realReg = (prof["regNo"].strOrNull ?: "").trim()
                            val hasName = isMeaningfulAcademiaName(realName, realReg, creds["username"].str)
                            resp(jsonOf("success" to true, "isPortal" to false,
                                "profile" to prof.with("name" to JsonPrimitive(if (hasName) realName else ""), "regNo" to JsonPrimitive(realReg.ifEmpty { creds["username"].str ?: "" })),
                                "profileParsed" to hasName, "schedule" to (data["schedule"] ?: JsonObject(emptyMap())),
                                "timetable" to (data["schedule"] ?: JsonObject(emptyMap())), "courses" to (data["courses"] ?: JsonObject(emptyMap()))))
                        }
                    } else {
                        val err = loginRes["error"]
                        val code = err["code"].str
                        if (code == "CAPTCHA_REQUIRED" || code == "CAPTCHA_REJECTED") {
                            val ch = err["challenge"]
                            resp(jsonOf("success" to false, "detail" to jsonOf("type" to "CAPTCHA_REQUIRED", "image" to ch["image"], "captcha_image" to ch["image"],
                                "cdigest" to ch["challengeId"], "session" to ch["challengeId"], "message" to (err["message"].strOrNull ?: "CAPTCHA required"))), 401)
                        } else resp(jsonOf("success" to false, "detail" to jsonOf("type" to (code ?: "AUTHENTICATION_FAILED"),
                            "message" to if (code == "INVALID_CREDENTIALS") "Invalid credentials" else (err["message"].strOrNull ?: "Academia login failed"))), 401)
                    }
                } catch (e: Exception) { detail(e.message ?: "Academia login failed", 500) }

                "/portal/refresh" -> return try {
                    var r = nativeInvoke(req("portal", "refresh", "cookies" to creds["cookies"]))
                    if (!r["ok"].truthy && r["error"]["code"].str == "SESSION_EXPIRED" && creds["username"].truthy && creds["password"].truthy) {
                        val l = nativeInvoke(req("portal", "login", "username" to creds["username"], "password" to creds["password"], "useOcr" to true))
                        if (!l["ok"].truthy) return nativeErrorResponse(l["error"], "Student Portal sign-in is required")
                        r = nativeInvoke(req("portal", "refresh", "cookies" to creds["cookies"]))
                    }
                    if (r["ok"].truthy) resp(extractRefreshSections(r["data"]["sections"], true, creds["username"].str).with("cookies" to (r["data"]["cookies"] ?: JsonObject(emptyMap()))))
                    else nativeErrorResponse(r["error"])
                } catch (e: Exception) { detail(e.message ?: "Refresh failed", 500) }

                "/refresh" -> return try {
                    var r = nativeInvoke(req("academia", "refresh"))
                    if (!r["ok"].truthy && r["error"]["code"].str == "SESSION_EXPIRED" && creds["username"].truthy && creds["password"].truthy) {
                        val l = nativeInvoke(req("academia", "login", "username" to creds["username"], "password" to creds["password"], "useOcr" to false))
                        if (l["ok"].truthy) r = nativeInvoke(req("academia", "refresh")) else return nativeErrorResponse(l["error"])
                    }
                    if (r["ok"].truthy) {
                        val merged = extractRefreshSections(r["data"]["sections"], false)
                        if (merged["success"].truthy) resp(merged)
                        else {
                            val e = r["data"]["sections"]["timetable"]["error"]
                            resp(jsonOf("detail" to jsonOf("type" to (e["code"].strOrNull ?: "TIMETABLE_REFRESH_FAILED"),
                                "message" to (e["message"].strOrNull ?: "Academia timetable could not be parsed."))), 502)
                        }
                    } else nativeErrorResponse(r["error"])
                } catch (e: Exception) { detail(e.message ?: "Refresh failed", 500) }
            }
        }

        // ---------------- path B: Java OkHttp probe ----------------
        when (endpoint) {
            "/portal/captcha" -> return try {
                val d = call { plugin.loadCaptcha(it) }
                val sid = d["nonce"].strOrNull ?: "sess_${System.currentTimeMillis()}"
                resp(jsonOf("session" to sid, "cdigest" to sid, "image" to d["captchaImage"], "captcha_image" to d["captchaImage"],
                    "exposedText" to (d["exposedCaptchaText"].strOrNull ?: ""), "nonce" to d["nonce"], "domainFieldName" to d["domainFieldName"],
                    "captchaFieldName" to d["captchaFieldName"], "randomDelimiter" to d["randomDelimiter"],
                    "loginFormFields" to (d["loginFormFields"] ?: JsonObject(emptyMap()))))
            } catch (e: Exception) { detail(e.message ?: "Failed to load portal captcha", 503) }

            "/portal/login" -> return try {
                val nowMs = System.currentTimeMillis()
                val elapsed = maxOf(3, (Math.random() * 3 + 3).toInt())
                val domainField = creds["domainFieldName"].strOrNull ?: "dtoken_x"
                val captchaField = creds["captchaFieldName"].strOrNull ?: "cptoken_x"
                val delim = creds["randomDelimiter"].strOrNull ?: "0000"
                fun b64(s: String) = Base64.encodeToString(s.toByteArray(), Base64.NO_WRAP)
                val dm = android.content.res.Resources.getSystem().displayMetrics
                val telemetry = b64(jsonOf("screenWidth" to Math.round(dm.widthPixels / dm.density), "screenHeight" to Math.round(dm.heightPixels / dm.density),
                    "devicePixelRatio" to dm.density, "startTime" to nowMs - 4000, "submitTime" to nowMs).toString())
                val loginRes = call(jsonOf("username" to creds["username"], "password" to creds["password"], "captcha" to (creds["captcha"].strOrNull ?: ""),
                    "domainFieldName" to domainField, "captchaFieldName" to captchaField, "dtoken" to b64("sp.srmist.edu.in".reversed()),
                    "cptoken" to b64("$elapsed${delim}3"), "fpPayload" to b64(jsonOf("fp" to "", "nonce" to (creds["cdigest"].strOrNull ?: ""), "ts" to nowMs).toString()),
                    "telemetryPayload" to telemetry, "loginFormFields" to (creds["loginFormFields"] ?: JsonObject(emptyMap())))) { plugin.login(it) }
                if (loginRes["ok"].truthy) {
                    val att = runCatching { call { plugin.getAttendance(it) } }.getOrDefault(JsonObject(emptyMap()))
                    val portalMarks = loginRes["marks"].takeIf { it.arrLen() > 0 } ?: att["marks"]
                    val m = linkedMapOf<String, Any?>("success" to true, "isPortal" to true,
                        "attendance" to (att["courses"] ?: loginRes["attendance"] ?: emptyList<Any>()),
                        "monthly" to (att["monthly"] ?: loginRes["monthly"] ?: emptyList<Any>()),
                        "marks" to (loginRes["marks"] ?: att["marks"] ?: emptyList<Any>()),
                        "cookies" to (loginRes["cookies"] ?: JsonObject(emptyMap())))
                    if (portalMarks.arrLen() > 0) m["marks"] = portalMarks
                    resp(toJson(m))
                } else if (loginRes["reason"].str == "wrong_captcha") {
                    val fresh = runCatching { call { plugin.loadCaptcha(it) } }.getOrNull()
                    resp(jsonOf("success" to false, "detail" to jsonOf("type" to "WRONG_CAPTCHA", "image" to fresh["captchaImage"],
                        "captcha_image" to fresh["captchaImage"], "cdigest" to fresh["nonce"], "session" to fresh["nonce"],
                        "loginFormFields" to (fresh["loginFormFields"] ?: JsonObject(emptyMap())),
                        "domainFieldName" to (fresh["domainFieldName"].strOrNull ?: "dtoken_x"), "captchaFieldName" to (fresh["captchaFieldName"].strOrNull ?: "cptoken_x"),
                        "randomDelimiter" to (fresh["randomDelimiter"].strOrNull ?: "0000"),
                        "message" to (loginRes["message"].strOrNull ?: "Invalid captcha. Please enter the new one."))), 401)
                } else resp(jsonOf("success" to false, "detail" to (loginRes["message"].strOrNull ?: "Login failed")), 401)
            } catch (e: Exception) { detail(e.message ?: "Portal login exception", 500) }

            "/login" -> return try {
                val res = call(jsonOf("username" to creds["username"], "password" to creds["password"], "captcha" to creds["captcha"], "cdigest" to creds["cdigest"])) { plugin.loginAcademia(it) }
                if (res["ok"].truthy) {
                    val prof = res["profile"].obj ?: JsonObject(emptyMap())
                    val realName = (prof["name"].strOrNull ?: "").trim()
                    val realReg = (prof["regNo"].strOrNull ?: "").trim()
                    val hasName = isMeaningfulAcademiaName(realName, realReg, creds["username"].str)
                    resp(jsonOf("success" to true, "isPortal" to false, "attendance" to (res["attendance"] ?: emptyList<Any>()),
                        "profile" to prof.with("name" to JsonPrimitive(if (hasName) realName else ""), "regNo" to JsonPrimitive(realReg.ifEmpty { creds["username"].str ?: "" })),
                        "profileParsed" to hasName, "marks" to (res["marks"] ?: emptyList<Any>()), "schedule" to (res["schedule"] ?: JsonObject(emptyMap())),
                        "timetable" to (res["timetable"] ?: res["schedule"] ?: JsonObject(emptyMap())), "courses" to (res["courses"] ?: JsonObject(emptyMap())),
                        "cookies" to (res["cookies"] ?: JsonObject(emptyMap()))))
                } else if (res["reason"].str == "captcha_required") {
                    resp(jsonOf("success" to false, "detail" to jsonOf("type" to "CAPTCHA_REQUIRED", "image" to res["captchaImage"], "captcha_image" to res["captchaImage"],
                        "cdigest" to res["cdigest"], "message" to (res["message"].strOrNull ?: "Captcha required"))), 401)
                } else resp(jsonOf("success" to false, "detail" to (res["message"].strOrNull ?: "Invalid credentials")), 401)
            } catch (e: Exception) { detail(e.message ?: "Academia login failed", 500) }

            "/portal/refresh" -> return try {
                val att = call { plugin.getAttendance(it) }
                resp(jsonOf("success" to true, "isPortal" to true, "attendance" to (att["courses"] ?: emptyList<Any>()),
                    "monthly" to (att["monthly"] ?: emptyList<Any>()), "marks" to (att["marks"] ?: emptyList<Any>())))
            } catch (e: Exception) { detail(e.message ?: "Refresh failed", 500) }

            "/refresh" -> return try {
                val att = call { plugin.getAcademiaAttendance(it) }
                resp(jsonOf("success" to true, "isPortal" to false, "attendance" to (att["courses"] ?: att["attendance"] ?: emptyList<Any>()),
                    "profile" to (att["profile"] ?: JsonObject(emptyMap())), "marks" to (att["marks"] ?: emptyList<Any>()),
                    "schedule" to (att["schedule"] ?: JsonObject(emptyMap())), "timetable" to (att["timetable"] ?: att["schedule"] ?: JsonObject(emptyMap())),
                    "courses" to (att["courses"] ?: JsonObject(emptyMap()))))
            } catch (e: Exception) { detail(e.message ?: "Refresh failed", 500) }

            "/feedback" -> return resp(jsonOf("success" to true, "message" to "Feedback received locally"))
        }
        return detail("Endpoint $endpoint not mapped natively", 404)
    }

    fun clearSession() {
        runCatching { plugin.clearSession(PluginCall(JSObject(), object : PluginCall.Callback {
            override fun onResolve(result: JSObject) {}
            override fun onReject(message: String) {}
        })) }
    }
}
