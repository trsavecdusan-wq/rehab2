package com.rehab2.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

/** Fail closed before any installer/settings handoff. Signing and version rules stay unchanged. */
object ApkTrust {
    data class Expected(val versionName: String, val versionCode: Long, val sha256: String, val rollback: Boolean)
    private fun code(info: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
        @Suppress("DEPRECATION")
        info.versionCode.toLong()
    }
    private fun signatures(info: PackageInfo): Set<String> {
        val values = if (Build.VERSION.SDK_INT >= 28 && info.signingInfo != null) info.signingInfo!!.apkContentsSigners else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return values.orEmpty().map { digest(it.toByteArray()) }.toSet()
    }
    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    fun sha256(file: File): String {
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buffer = ByteArray(65536); var n = input.read(buffer)
            while (n >= 0) { if (n > 0) hash.update(buffer, 0, n); n = input.read(buffer) }
        }
        return hash.digest().joinToString("") { "%02x".format(it) }
    }
    @Suppress("DEPRECATION")
    fun verify(context: Context, file: File, expected: Expected? = null, installing: Boolean = true): PackageInfo {
        check(file.isFile && file.length() in 1..536870912L) { "APK_SIZE" }
        // Some Android 10 vendor builds omit SigningInfo for an archive. Request both
        // verified representations; an empty signer set still rejects the APK.
        val flags = PackageManager.GET_SIGNATURES or if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags) ?: error("APK_PARSE")
        check(archive.packageName == installed.packageName) { "APK_PACKAGE" }
        val signers = signatures(installed)
        check(signers.isNotEmpty() && signers == signatures(archive)) { "APK_CERTIFICATE" }
        if (installing) check(code(archive) >= code(installed)) { "APK_DOWNGRADE" }
        if (expected != null) {
            check(expected.sha256.matches(Regex("[a-fA-F0-9]{64}"))) { "APK_DIGEST_MISSING" }
            check(sha256(file).equals(expected.sha256, true)) { "APK_DIGEST" }
            check(code(archive) == expected.versionCode && archive.versionName == expected.versionName) { "APK_METADATA" }
            check(expected.versionCode % 2L == if (expected.rollback) 1L else 0L) { "APK_CHANNEL" }
            if (installing) check(expected.versionCode > code(installed)) { "APK_NOT_NEWER" }
        }
        return archive
    }
}
