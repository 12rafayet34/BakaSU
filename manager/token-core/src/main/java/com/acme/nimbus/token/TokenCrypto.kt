package com.acme.nimbus.token

import java.math.BigInteger
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Low level primitives shared by the admin panel (JS / WebCrypto) and the manager app.
 *
 * Curve  : NIST P-256 (secp256r1)
 * Hash   : SHA-256
 * Sig    : ECDSA, transported as raw `r || s` (64 bytes, big endian) so that it matches
 *          exactly what `crypto.subtle.sign({name: "ECDSA", hash: "SHA-256"})` returns in
 *          the browser. The JCA only speaks ASN.1/DER, so we convert on the fly.
 *
 * Both `EC` key factory and `SHA256withECDSA` exist on every Android release >= API 23,
 * which is below the manager app's minSdk (26), so this works offline, no extra deps.
 */
object TokenCrypto {
    private const val CURVE_BYTES = 32
    const val RAW_SIGNATURE_BYTES = CURVE_BYTES * 2

    private val urlEncoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
    private val urlDecoder: Base64.Decoder = Base64.getUrlDecoder()

    fun b64UrlEncode(bytes: ByteArray): String = urlEncoder.encodeToString(bytes)

    fun b64UrlDecode(text: String): ByteArray = urlDecoder.decode(text.trim().trimEnd('='))

    fun publicKeyFromSpki(spki: ByteArray): PublicKey =
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(spki))

    fun publicKeyFromSpkiBase64(base64: String): PublicKey =
        publicKeyFromSpki(Base64.getDecoder().decode(base64.trim()))

    /**
     * @return true when [rawSignature] (64 byte `r || s`) is a valid ECDSA-SHA256 signature of
     *   [message] under [publicKey].
     */
    fun verify(publicKey: PublicKey, message: ByteArray, rawSignature: ByteArray): Boolean {
        if (rawSignature.size != RAW_SIGNATURE_BYTES) return false
        return runCatching {
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(publicKey)
            verifier.update(message)
            verifier.verify(rawToDer(rawSignature))
        }.getOrDefault(false)
    }

    /** `r || s` (64 bytes) -> ASN.1 DER `SEQUENCE { INTEGER r, INTEGER s }`. */
    fun rawToDer(raw: ByteArray): ByteArray {
        require(raw.size == RAW_SIGNATURE_BYTES) { "raw ECDSA signature must be 64 bytes" }
        val r = derInteger(BigInteger(1, raw.copyOfRange(0, CURVE_BYTES)))
        val s = derInteger(BigInteger(1, raw.copyOfRange(CURVE_BYTES, RAW_SIGNATURE_BYTES)))
        val body = ByteArray(r.size + s.size).also {
            r.copyInto(it, 0)
            s.copyInto(it, r.size)
        }
        return byteArrayOf(0x30) + derLength(body.size) + body
    }

    /** ASN.1 DER `SEQUENCE { INTEGER r, INTEGER s }` -> `r || s` (64 bytes). */
    fun derToRaw(der: ByteArray): ByteArray {
        var index = 0
        require(der[index++].toInt() and 0xFF == 0x30) { "not a DER sequence" }
        val sequence = readLength(der, index)
        index += sequence.consumed
        require(index + sequence.value == der.size) { "unexpected trailing data" }

        val out = ByteArray(RAW_SIGNATURE_BYTES)
        for (slot in 0 until 2) {
            require(index < der.size && der[index++].toInt() and 0xFF == 0x02) { "expected INTEGER" }
            val length = readLength(der, index)
            index += length.consumed
            val bigInt = BigInteger(1, der.copyOfRange(index, index + length.value))
            index += length.value
            writeFixed(bigInt, out, slot * CURVE_BYTES)
        }
        return out
    }

    private fun derInteger(value: BigInteger): ByteArray {
        val magnitude = value.toByteArray()
        return byteArrayOf(0x02) + derLength(magnitude.size) + magnitude
    }

    private fun derLength(length: Int): ByteArray = when {
        length < 0x80 -> byteArrayOf(length.toByte())
        length < 0x100 -> byteArrayOf(0x81.toByte(), length.toByte())
        else -> byteArrayOf(0x82.toByte(), (length shr 8).toByte(), length.toByte())
    }

    private class DerLength(val value: Int, val consumed: Int)

    private fun readLength(source: ByteArray, offset: Int): DerLength {
        val first = source[offset].toInt() and 0xFF
        if (first < 0x80) return DerLength(first, 1)
        val count = first and 0x7F
        require(count in 1..2) { "unsupported DER length" }
        var value = 0
        for (i in 0 until count) {
            value = (value shl 8) or (source[offset + 1 + i].toInt() and 0xFF)
        }
        return DerLength(value, 1 + count)
    }

    private fun writeFixed(value: BigInteger, destination: ByteArray, offset: Int) {
        val bytes = value.toByteArray()
        val length = minOf(CURVE_BYTES, bytes.size)
        System.arraycopy(bytes, bytes.size - length, destination, offset + CURVE_BYTES - length, length)
    }
}
