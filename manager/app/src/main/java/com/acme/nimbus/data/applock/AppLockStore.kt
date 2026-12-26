package com.acme.nimbus.data.applock

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * PIN based app lock.
 *
 * The PIN is never stored: only `SHA-256(salt || pin)` with a random 16 byte salt lives in
 * the app's private SharedPreferences, so clearing app data (or a reinstall) removes it.
 *
 * The store is synchronous on purpose — [com.acme.nimbus.ui.AppLockGate] has to answer
 * before the first frame is drawn.
 */
class AppLockStore(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val hasPin: Boolean
        get() = !prefs.getString(KEY_HASH, null).isNullOrEmpty()

    /** Lock is only active when a PIN has been set. */
    val isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false) && hasPin

    /** Number of digits of the stored PIN (4..8) — the lock screen auto-submits on it. */
    val pinLength: Int
        get() = prefs.getInt(KEY_LEN, 4)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun setPin(pin: String) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString(KEY_SALT, salt.joinToString("") { "%02x".format(it) })
            .putString(KEY_HASH, hash(salt, pin))
            .putInt(KEY_LEN, pin.length)
            .apply()
    }

    fun verify(pin: String): Boolean {
        val saltHex = prefs.getString(KEY_SALT, null) ?: return false
        val stored = prefs.getString(KEY_HASH, null) ?: return false
        val salt = saltHex.chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        if (salt.isEmpty()) return false
        val candidate = hash(salt, pin)
        return MessageDigest.isEqual(
            stored.toByteArray(Charsets.UTF_8),
            candidate.toByteArray(Charsets.UTF_8),
        )
    }

    /** Removes the PIN and switches the lock off. */
    fun clearPin() {
        prefs.edit()
            .remove(KEY_HASH)
            .remove(KEY_SALT)
            .remove(KEY_LEN)
            .putBoolean(KEY_ENABLED, false)
            .apply()
    }

    private fun hash(salt: ByteArray, pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(salt + pin.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MIN_PIN = 4
        const val MAX_PIN = 8

        private const val PREFS_NAME = "app_lock"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_HASH = "pin_hash"
        private const val KEY_SALT = "pin_salt"
        private const val KEY_LEN = "pin_len"
        private const val SALT_BYTES = 16

        /**
         * Unlocked state for the running process only — a fresh process start (or the app
         * being swiped away) resets it, so the PIN is asked again the next time the app
         * is opened. Rotation / recreate keeps it unlocked.
         */
        @Volatile
        var unlocked: Boolean = false
    }
}
