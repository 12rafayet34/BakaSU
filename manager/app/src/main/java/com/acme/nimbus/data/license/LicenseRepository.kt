package com.acme.nimbus.data.license

import com.acme.nimbus.token.LicenseCheck
import com.acme.nimbus.token.LicenseError
import com.acme.nimbus.token.LicensePublicKey
import com.acme.nimbus.token.LicenseValidator

sealed interface LicenseState {
    /** Nothing has been activated yet. */
    data object Missing : LicenseState

    data class Active(
        val tokenId: String,
        val note: String,
        val deviceBound: Boolean,
        val daysLeft: Int,
        val hoursLeft: Int,
        val issuedAtMillis: Long,
        val expiresAtMillis: Long,
    ) : LicenseState

    data class Invalid(val error: LicenseError) : LicenseState
}

val LicenseState.isActive: Boolean get() = this is LicenseState.Active

class LicenseRepository(
    private val store: LicenseStore,
    private val signature: AppSignature,
) {
    private val validator = LicenseValidator(LicensePublicKey.SPKI_BASE64)

    val deviceId: String get() = store.deviceId

    /**
     * Verifies whatever is stored right now. Safe to call as often as you like: it never
     * writes a token, it only advances the clock watermark.
     */
    fun evaluate(nowMillis: Long = System.currentTimeMillis()): LicenseState {
        // The APK must carry the kernel-trusted signing certificate; a re-signed build with
        // the license code patched out dies here before anything else can run.
        if (!signature.isTrusted) return LicenseState.Invalid(LicenseError.TAMPERED)

        val highWater = store.highWaterMillis
        if (highWater > 0L && nowMillis + CLOCK_TOLERANCE_MILLIS < highWater) {
            return LicenseState.Invalid(LicenseError.CLOCK_ROLLBACK)
        }
        val trustedNow = maxOf(nowMillis, highWater)
        if (trustedNow > highWater) store.highWaterMillis = trustedNow

        val token = store.token ?: return LicenseState.Missing
        return verify(token, trustedNow)
    }

    /** Checks a freshly pasted token and only persists it when it is actually valid. */
    fun activate(rawToken: String, nowMillis: Long = System.currentTimeMillis()): LicenseState {
        if (!signature.isTrusted) return LicenseState.Invalid(LicenseError.TAMPERED)

        val cleaned = rawToken.filterNot { it.isWhitespace() }
        if (cleaned.isEmpty()) return LicenseState.Invalid(LicenseError.MALFORMED)

        val trustedNow = maxOf(nowMillis, store.highWaterMillis)
        val state = verify(cleaned, trustedNow)
        if (state is LicenseState.Active) {
            store.token = cleaned
            if (store.firstActivatedMillis == 0L) store.firstActivatedMillis = nowMillis
            if (trustedNow > store.highWaterMillis) store.highWaterMillis = trustedNow
        }
        return state
    }

    private fun verify(token: String, nowMillis: Long): LicenseState =
        when (val check = validator.validate(token, store.deviceId, nowMillis)) {
            is LicenseCheck.Active -> {
                if (check.payload.tid in LicensePublicKey.REVOKED_TOKEN_IDS) {
                    LicenseState.Invalid(LicenseError.REVOKED)
                } else {
                    LicenseState.Active(
                        tokenId = check.payload.tid,
                        note = check.payload.note,
                        deviceBound = check.payload.did.isNotEmpty(),
                        daysLeft = check.daysLeft,
                        hoursLeft = (check.millisLeft / HOUR_MILLIS).toInt(),
                        issuedAtMillis = check.payload.issuedAtMillis,
                        expiresAtMillis = check.expiresAtMillis,
                    )
                }
            }

            is LicenseCheck.Denied -> LicenseState.Invalid(check.error)
        }

    private companion object {
        const val HOUR_MILLIS = 60L * 60L * 1000L

        /** Forgiving enough for a device that just synced its clock over NTP. */
        const val CLOCK_TOLERANCE_MILLIS = 10L * 60L * 1000L
    }
}
