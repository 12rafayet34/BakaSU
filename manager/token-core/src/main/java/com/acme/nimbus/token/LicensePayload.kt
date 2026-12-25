package com.acme.nimbus.token

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object LicenseTokenFormat {
    /** Prefix of every token, also part of the signed input. */
    const val PREFIX = "NIMBUS1"
    const val VERSION = 1
    const val DAY_MILLIS = 24L * 60L * 60L * 1000L
}

/**
 * Contents of an activation token. All timestamps are UTC epoch **seconds**.
 *
 * @param tid unique token id, 8 hex chars. Lets you tell two tokens apart / blacklist one.
 * @param iat issued-at.
 * @param exp expires-at (inclusive upper bound).
 * @param did optional device binding: the 16 hex char device id shown in the manager app.
 *   Empty means "any device".
 * @param note free-form label, e.g. `"for my Pixel 9"`.
 */
@Serializable
data class LicensePayload(
    val v: Int = LicenseTokenFormat.VERSION,
    val tid: String,
    val iat: Long,
    val exp: Long,
    val did: String = "",
    val note: String = "",
) {
    val issuedAtMillis: Long get() = iat * 1000L
    val expiresAtMillis: Long get() = exp * 1000L

    fun millisLeft(nowMillis: Long): Long = expiresAtMillis - nowMillis

    /** Whole days left, rounded up so the last partial day still reads "1 day left". */
    fun daysLeft(nowMillis: Long): Int {
        val left = millisLeft(nowMillis)
        if (left <= 0L) return 0
        return ((left + LicenseTokenFormat.DAY_MILLIS - 1) / LicenseTokenFormat.DAY_MILLIS).toInt()
    }
}

/** A token that has been split apart, but not verified yet. */
class DecodedToken(
    val payload: LicensePayload,
    val signingInput: ByteArray,
    val signature: ByteArray,
)

object LicenseTokenCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Removes spaces / newlines that sneak in when a token is pasted from a chat app. */
    fun normalize(raw: String): String = raw.filterNot { it.isWhitespace() }

    fun signingInput(payloadSegment: String): ByteArray =
        "${LicenseTokenFormat.PREFIX}.$payloadSegment".toByteArray(Charsets.US_ASCII)

    fun encode(payload: LicensePayload, sign: (ByteArray) -> ByteArray): String {
        val body = json.encodeToString(LicensePayload.serializer(), payload).toByteArray(Charsets.UTF_8)
        val payloadSegment = TokenCrypto.b64UrlEncode(body)
        val signature = sign(signingInput(payloadSegment))
        return "${LicenseTokenFormat.PREFIX}.$payloadSegment.${TokenCrypto.b64UrlEncode(signature)}"
    }

    /** @return null when the string is not even shaped like a token. */
    fun decode(raw: String): DecodedToken? {
        val text = normalize(raw)
        val parts = text.split('.')
        if (parts.size != 3) return null
        if (!parts[0].equals(LicenseTokenFormat.PREFIX, ignoreCase = true)) return null
        if (parts[1].isEmpty() || parts[2].isEmpty()) return null

        return runCatching {
            val payload = json.decodeFromString(
                LicensePayload.serializer(),
                String(TokenCrypto.b64UrlDecode(parts[1]), Charsets.UTF_8),
            )
            DecodedToken(
                payload = payload,
                signingInput = signingInput(parts[1]),
                signature = TokenCrypto.b64UrlDecode(parts[2]),
            )
        }.getOrNull()
    }
}
