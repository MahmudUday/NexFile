package com.nexfile.app.data

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN lock for the app. Only a salted PBKDF2 hash is stored, never the PIN itself.
 */
object AppLock {
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    private fun sp(context: Context) =
        context.applicationContext.getSharedPreferences("nexfile_lock", Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean {
        val p = sp(context)
        return p.getBoolean("enabled", false) && !p.getString("hash", null).isNullOrEmpty()
    }

    fun isValidPin(pin: String): Boolean = pin.length in 4..6 && pin.all { it.isDigit() }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    fun setPin(context: Context, pin: String): String? {
        if (!isValidPin(pin)) return "PIN must be 4 to 6 digits"
        return try {
            val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
            val hash = derive(pin, salt)
            sp(context).edit()
                .putBoolean("enabled", true)
                .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("hash", Base64.encodeToString(hash, Base64.NO_WRAP))
                .apply()
            null
        } catch (e: Exception) {
            e.message ?: "Could not save PIN"
        }
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        return try {
            val p = sp(context)
            val salt = Base64.decode(p.getString("salt", "") ?: "", Base64.NO_WRAP)
            val expected = Base64.decode(p.getString("hash", "") ?: "", Base64.NO_WRAP)
            if (salt.isEmpty() || expected.isEmpty()) return false
            val actual = derive(pin, salt)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    fun disable(context: Context) {
        sp(context).edit().putBoolean("enabled", false).remove("hash").remove("salt").apply()
    }

    fun biometricEnabled(context: Context): Boolean = sp(context).getBoolean("biometric", false)

    fun setBiometric(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean("biometric", enabled).apply()
    }
}
