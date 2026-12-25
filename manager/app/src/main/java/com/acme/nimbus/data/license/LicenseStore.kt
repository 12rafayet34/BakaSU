package com.acme.nimbus.data.license

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * Tiny synchronous store for the activation state. `SharedPreferences` instead of DataStore
 * because the gate has to answer before the first frame is drawn.
 */
class LicenseStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) {
            prefs.edit().putString(KEY_TOKEN, value).apply()
        }

    /**
     * Highest wall-clock value ever observed by this install. Comparing against it is what
     * stops "set the date back to last year" from resurrecting an expired token.
     */
    var highWaterMillis: Long
        get() = prefs.getLong(KEY_HIGH_WATER, 0L)
        set(value) {
            prefs.edit().putLong(KEY_HIGH_WATER, value).apply()
        }

    var firstActivatedMillis: Long
        get() = prefs.getLong(KEY_FIRST_ACTIVATED, 0L)
        set(value) {
            prefs.edit().putLong(KEY_FIRST_ACTIVATED, value).apply()
        }

    /** 16 hex chars derived from ANDROID_ID, only used when a token is device bound. */
    val deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, null) ?: computeDeviceId().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }

    @SuppressLint("HardwareIds")
    private fun computeDeviceId(): String {
        val androidId = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ANDROID_ID,
        ) ?: appContext.packageName
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$androidId|${appContext.packageName}".toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02X".format(it) }
    }

    private companion object {
        const val PREFS_NAME = "nimbus_license"
        const val KEY_TOKEN = "token"
        const val KEY_HIGH_WATER = "high_water_millis"
        const val KEY_FIRST_ACTIVATED = "first_activated_millis"
        const val KEY_DEVICE_ID = "device_id"
    }
}
