package com.ratiod.portalprobe

import android.content.Context
import android.content.Intent
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.parseJsonOrNull
import kotlinx.serialization.json.JsonObject

/**
 * Debug builds only: `adb shell am start -n com.ratiod.portalprobe/.MainActivity
 *   --es seed demo --es theme brutalist_brutalist` loads demo_data.json so every
 * screen can be checked without a real SRM account.
 */
object DebugSeed {
    fun apply(context: Context, intent: Intent?) {
        intent ?: return
        intent.getStringExtra("theme")?.let { AppState.setTheme(it) }
        when (intent.getStringExtra("seed")) {
            "demo" -> {
                val text = context.assets.open("demo_data.json").bufferedReader().use { it.readText() }
                val data = parseJsonOrNull(text) as JsonObject
                Storage.setJson("ratio_data", data)
                Storage.set("ratio_session", "active")
                if (intent.getStringExtra("onboarded") != "false") Storage.set("ratiod_onboarded", "true") else Storage.remove("ratiod_onboarded")
                for (k in listOf("ratiod_seen_theme_feature_v9", "ratiod_seen_portal_feature_v1", "ratiod_community_seen", "ratiod_feedback_seen")) Storage.set(k, "true")
                AppState.userData.value = data
            }
            "clear" -> AppState.logout()
            "onboarding" -> Storage.remove("ratiod_onboarded") // replay onboarding, keeps the session
            "onboarded" -> Storage.set("ratiod_onboarded", "true")
            "fake-legacy" -> fakeLegacy(context)
            // wipe only native storage (old WebView data untouched) so the legacy migration runs again
            "wipe-native" -> {
                context.getSharedPreferences("ratiod_local", Context.MODE_PRIVATE).edit().clear().commit()
                context.getSharedPreferences("ratiod_secure", Context.MODE_PRIVATE).edit().clear().commit()
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    /**
     * Writes data the way the Capacitor build did (localStorage at https://localhost,
     * ratio_session cookie, AES-GCM secrets keyed in IndexedDB) so LegacyMigration
     * can be tested on a device that never had the old app.
     */
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private fun fakeLegacy(context: Context) {
        val demo = context.assets.open("demo_data.json").bufferedReader().use { it.readText() }
        val w = android.webkit.WebView(context)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.webViewClient = object : android.webkit.WebViewClient() {
            override fun shouldInterceptRequest(v: android.webkit.WebView, r: android.webkit.WebResourceRequest) =
                android.webkit.WebResourceResponse("text/html", "utf-8", "<!doctype html>".byteInputStream())
            override fun onPageFinished(v: android.webkit.WebView, url: String) {
                val js = """
                  (async () => {
                    localStorage.setItem('ratio_data', JSON.stringify(${demo}));
                    localStorage.setItem('ratiod_onboarded', 'true');
                    localStorage.setItem('ratiod_theme', 'minimalist_steve');
                    localStorage.setItem('ratiod_custom_name', 'legacy');
                    const db = await new Promise(res => { const r = indexedDB.open('ratio_secure', 1);
                      r.onupgradeneeded = e => e.target.result.createObjectStore('keys'); r.onsuccess = e => res(e.target.result); });
                    const key = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
                    await new Promise(res => { const t = db.transaction('keys', 'readwrite'); t.objectStore('keys').put(key, 'dk'); t.oncomplete = res; });
                    const iv = crypto.getRandomValues(new Uint8Array(12));
                    const ct = await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, new TextEncoder().encode(JSON.stringify({ username: 'ab1234', password: 'fake' })));
                    const buf = new Uint8Array(12 + ct.byteLength); buf.set(iv, 0); buf.set(new Uint8Array(ct), 12);
                    localStorage.setItem('ratio_credentials', btoa(String.fromCharCode(...buf)));
                    document.cookie = 'ratio_session=active; path=/; max-age=31536000';
                    return 'ok';
                  })().then(r => console.log('fake-legacy ' + r));
                """.trimIndent()
                v.evaluateJavascript(js, null)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    android.webkit.CookieManager.getInstance().flush()
                    android.util.Log.i("DebugSeed", "fake legacy data written")
                }, 1500)
            }
        }
        w.loadUrl("https://localhost/")
    }
}
