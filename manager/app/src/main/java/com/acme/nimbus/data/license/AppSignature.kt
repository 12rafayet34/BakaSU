package com.acme.nimbus.data.license

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import com.acme.nimbus.BuildConfig

/**
 * Ties the activation gate to the APK signing certificate that the kernel already trusts.
 *
 * `EXPECTED_SIGNER_SHA256` / `EXPECTED_CERT_SIZE` are the exact same two values the kernel
 * compares against in `kernel/manager/manager_sign.h` (`EXPECTED_HASH_FLOWERS` /
 * `EXPECTED_SIZE_FLOWERS`). So:
 *
 *  - patch the license code out and re-sign the APK with your own key  -> this check fails
 *    -> the manager refuses to open;
 *  - keep the original key                                             -> the kernel trusts
 *    the APK, and this check passes too.
 *
 * Debug builds are skipped (they are signed with the throwaway debug key).
 */
class AppSignature(private val context: Context) {

    private val lazyInfo: Pair<String, Int>? by lazy { readSigner() }

    private val signerSha256: String? get() = lazyInfo?.first
    private val signerSize: Int get() = lazyInfo?.second ?: 0

    val isTrusted: Boolean
        get() = when {
            BuildConfig.DEBUG -> true
            else -> signerSha256.equals(EXPECTED_SIGNER_SHA256, ignoreCase = true) &&
                signerSize == EXPECTED_CERT_SIZE
        }

    private fun readSigner(): Pair<String, Int>? = runCatching {
        val pm = context.packageManager
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES,
            )
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        }
        certBytes ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        digest.joinToString("") { "%02x".format(it) } to certBytes.size
    }.getOrNull()

    companion object {
        /** kernel/manager/manager_sign.h :: EXPECTED_HASH_FLOWERS */
        const val EXPECTED_SIGNER_SHA256 =
            "cd582d8ed36abb1eca2c9b6cb4560495558e6c9bee8dafadad26cc3d78a62799"

        /** kernel/manager/manager_sign.h :: EXPECTED_SIZE_FLOWERS */
        const val EXPECTED_CERT_SIZE = 0x0376
    }
}
