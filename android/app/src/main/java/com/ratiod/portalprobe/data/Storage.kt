package com.ratiod.portalprobe.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.serialization.json.JsonElement
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Native replacement for the web app's localStorage + sessionStorage +
 * window events. Keys keep their web names so the ported code reads the same.
 * Secrets (credentials, cookies) go through [saveEncrypted], which uses an
 * AES-GCM key held in the Android Keystore instead of IndexedDB.
 */
object Storage {
    private const val PREFS = "ratiod_local"
    private const val SECURE_PREFS = "ratiod_secure"
    private const val KEY_ALIAS = "ratiod_dk"

    private lateinit var prefs: SharedPreferences
    private lateinit var secure: SharedPreferences
    private val session = ConcurrentHashMap<String, String>()

    private val _changes = MutableSharedFlow<String>(extraBufferCapacity = 64)
    /** Emits a key whenever it is written or removed (the window event bus). */
    val changes: SharedFlow<String> = _changes

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        secure = context.getSharedPreferences(SECURE_PREFS, Context.MODE_PRIVATE)
    }

    fun get(key: String): String? = prefs.getString(key, null)

    fun set(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
        _changes.tryEmit(key)
    }

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
        _changes.tryEmit(key)
    }

    fun getJson(key: String): JsonElement? = parseJsonOrNull(get(key))

    fun setJson(key: String, value: JsonElement) = set(key, value.toString())

    /** Fire a named event with no stored value (window.dispatchEvent). */
    fun emit(event: String) { _changes.tryEmit(event) }

    // sessionStorage
    fun sessionGet(key: String): String? = session[key]
    fun sessionSet(key: String, value: String) { session[key] = value }

    // ---------------- encrypted storage ----------------

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun saveEncrypted(key: String, value: JsonElement) {
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val ct = cipher.doFinal(value.toString().toByteArray(Charsets.UTF_8))
            val buf = cipher.iv + ct
            secure.edit().putString(key, Base64.encodeToString(buf, Base64.NO_WRAP)).apply()
        } catch (_: Exception) {
            android.util.Log.e("Storage", "Encryption failed")
        }
    }

    fun loadDecrypted(key: String): JsonElement? {
        val raw = secure.getString(key, null) ?: return null
        return try {
            val buf = Base64.decode(raw, Base64.NO_WRAP)
            // too short to hold an IV + tag: corrupt, not decryptable by any key
            if (buf.size < 12 + 16) { secure.edit().remove(key).apply(); return null }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, buf.copyOfRange(0, 12)))
            parseJsonOrNull(String(cipher.doFinal(buf.copyOfRange(12, buf.size)), Charsets.UTF_8))
        } catch (_: javax.crypto.AEADBadTagException) {
            // authenticated decryption failed: the ciphertext (or its key) is gone for good
            secure.edit().remove(key).apply()
            null
        } catch (_: IllegalArgumentException) {
            secure.edit().remove(key).apply() // not valid base64
            null
        } catch (_: Exception) {
            // transient Keystore trouble: keep the stored value and try again next time
            null
        }
    }

    /** EncryptionUtils.flushAllStorage: wipe everything except the onboarding flag. */
    fun flushAll() {
        val onboarded = get("ratiod_onboarded")
        prefs.edit().clear().apply()
        secure.edit().clear().apply()
        session.clear()
        try {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_ALIAS)
        } catch (_: Exception) { }
        if (onboarded != null) set("ratiod_onboarded", onboarded)
        _changes.tryEmit("*")
    }
}

/** Observe a stored string, recomposing when it changes (or when [alsoOn] fires). */
@Composable
fun rememberStored(key: String, vararg alsoOn: String): State<String?> {
    val state = remember(key) { mutableStateOf(Storage.get(key)) }
    LaunchedEffect(key) {
        state.value = Storage.get(key)
        Storage.changes.filter { it == key || it == "*" || it in alsoOn }.collect { state.value = Storage.get(key) }
    }
    return state
}
