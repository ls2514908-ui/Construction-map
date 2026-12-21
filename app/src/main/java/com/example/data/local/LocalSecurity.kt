package com.example.data.local

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hashes local passwords using PBKDF2WithHmacSHA256 with a per-user random salt.
 * Plaintext passwords are never stored.
 */
object LocalPasswordHasher {
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun generateSalt(): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashPassword(password: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        return Base64.encodeToString(derived, Base64.NO_WRAP)
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        val computed = Base64.decode(hashPassword(password, saltBase64), Base64.NO_WRAP)
        val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
        return MessageDigest.isEqual(computed, expected)
    }
}

/**
 * Stores only the currently signed-in local user ID in private app preferences.
 */
class LocalSessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getActiveUid(): String? = prefs.getString(KEY_ACTIVE_UID, null)?.takeIf { it.isNotBlank() }

    fun setActiveUid(uid: String?) {
        prefs.edit().apply {
            if (uid.isNullOrBlank()) remove(KEY_ACTIVE_UID) else putString(KEY_ACTIVE_UID, uid)
        }.apply()
    }

    companion object {
        private const val PREFS_NAME = "obralink_local_session"
        private const val KEY_ACTIVE_UID = "active_uid"
    }
}
