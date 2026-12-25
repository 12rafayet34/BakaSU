package com.acme.nimbus.token

import java.security.PublicKey

enum class LicenseError {
    /** The pasted text is not a token at all. */
    MALFORMED,

    /** Token from a newer/older format version than this build understands. */
    UNSUPPORTED_VERSION,

    /** Signature does not match the embedded public key -> token was forged or edited. */
    BAD_SIGNATURE,

    /** Validity window is over. */
    EXPIRED,

    /** `iat` is in the future -> clock skew or a hand-crafted token. */
    NOT_YET_VALID,

    /** Token is bound to another device. */
    DEVICE_MISMATCH,

    /** System clock moved backwards: we refuse to hand out extra days. */
    CLOCK_ROLLBACK,

    /** Token id is listed in [LicensePublicKey.REVOKED_TOKEN_IDS]. */
    REVOKED,

    /** The APK itself was re-signed / patched: signing certificate is not the kernel-trusted one. */
    TAMPERED,
}

sealed interface LicenseCheck {
    data class Active(
        val payload: LicensePayload,
        val millisLeft: Long,
        val daysLeft: Int,
        val expiresAtMillis: Long,
    ) : LicenseCheck

    data class Denied(val error: LicenseError) : LicenseCheck
}

/**
 * Offline token verification. Nothing here touches the network.
 *
 * @param publicKeySpkiBase64 base64 of the X.509 SubjectPublicKeyInfo of the admin key pair.
 */
class LicenseValidator(publicKeySpkiBase64: String) {
    private val publicKey: PublicKey = TokenCrypto.publicKeyFromSpkiBase64(publicKeySpkiBase64)

    /** Tolerated clock skew between the admin device and this device, in seconds. */
    private val clockSkewSeconds = 300L

    fun validate(token: String, deviceId: String, nowMillis: Long): LicenseCheck {
        val decoded = LicenseTokenCodec.decode(token) ?: return LicenseCheck.Denied(LicenseError.MALFORMED)
        val payload = decoded.payload

        if (payload.v != LicenseTokenFormat.VERSION) {
            return LicenseCheck.Denied(LicenseError.UNSUPPORTED_VERSION)
        }

        // 1. signature first: never trust anything in the payload before this passes.
        val signatureOk = TokenCrypto.verify(publicKey, decoded.signingInput, decoded.signature)
        if (!signatureOk) return LicenseCheck.Denied(LicenseError.BAD_SIGNATURE)

        // 2. validity window
        val nowSeconds = nowMillis / 1000L
        if (payload.iat > nowSeconds + clockSkewSeconds) {
            return LicenseCheck.Denied(LicenseError.NOT_YET_VALID)
        }
        if (nowSeconds >= payload.exp) {
            return LicenseCheck.Denied(LicenseError.EXPIRED)
        }

        // 3. device binding (optional)
        if (payload.did.isNotEmpty() && !payload.did.equals(deviceId, ignoreCase = true)) {
            return LicenseCheck.Denied(LicenseError.DEVICE_MISMATCH)
        }

        val millisLeft = payload.expiresAtMillis - nowMillis
        return LicenseCheck.Active(
            payload = payload,
            millisLeft = millisLeft,
            daysLeft = payload.daysLeft(nowMillis),
            expiresAtMillis = payload.expiresAtMillis,
        )
    }
}
