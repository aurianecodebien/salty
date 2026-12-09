package com.axelfrache.salty.core.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

/**
 * Keeps the session in the app's private preferences, encrypted with an AES-GCM key that
 * lives in the Android Keystore and never leaves it.
 *
 * If the data cannot be decrypted (key lost after a restore, corrupted file) or the token
 * has expired, the user is simply signed out.
 */
@Singleton
class KeystoreSessionStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) : SessionStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val state = MutableStateFlow(read())
    override val session: StateFlow<StoredSession?> = state

    @Synchronized
    override fun save(session: StoredSession) {
        val encrypted = encrypt(json.encodeToString(StoredSession.serializer(), session).toByteArray())
        prefs.edit().putString(KEY_SESSION, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
        state.value = session
    }

    @Synchronized
    override fun clear() {
        prefs.edit().remove(KEY_SESSION).apply()
        state.value = null
    }

    private fun read(): StoredSession? {
        val stored = prefs.getString(KEY_SESSION, null) ?: return null
        val session = try {
            val plain = decrypt(Base64.decode(stored, Base64.NO_WRAP))
            json.decodeFromString(StoredSession.serializer(), String(plain))
        } catch (e: Exception) {
            Log.w(TAG, "Stored session is unreadable, signing out", e)
            null
        }
        if (session == null || !session.isFresh()) {
            prefs.edit().remove(KEY_SESSION).apply()
            return null
        }
        return session
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
        // The random IV is not secret; it is stored in front of the ciphertext.
        return cipher.iv + cipher.doFinal(plain)
    }

    private fun decrypt(data: ByteArray): ByteArray {
        val iv = data.copyOfRange(0, IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        }
        return cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES)
    }

    /** A handle to the key held by the Keystore: looked up once, not on every operation. */
    private val key: SecretKey by lazy { loadOrCreateKey() }

    private fun loadOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val TAG = "SessionStore"
        const val PREFS_NAME = "salty_auth"
        const val KEY_SESSION = "session"
        const val KEY_ALIAS = "salty_session_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
