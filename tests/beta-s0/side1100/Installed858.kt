package org.novarehab.trial1100

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

/** Local comparison only. No launch, IPC with the old app, data access, logging or export. */
internal object Installed858 {
    private const val PKG = "com.rehab2"
    private const val EXPECTED_APK = "4b3316f79443a435db291c885b3d46d2634faec44d29587869d8ff30bcb5f595"
    private const val EXPECTED_CERT = "b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b"

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }

    @Suppress("DEPRECATION")
    fun read(pm: PackageManager, uk: Boolean): String {
        fun label(match: Boolean) = if (match) "✓" else "×"
        val unknown = if (uk) "Неможливо перевірити" else "Ni mogoče preveriti"
        if (Build.VERSION.SDK_INT < 28) return unknown
        return try {
            val info = pm.getPackageInfo(PKG, PackageManager.GET_SIGNING_CERTIFICATES)
            val app = checkNotNull(info.applicationInfo)
            val cert = checkNotNull(info.signingInfo).apkContentsSigners.single()
            val signerMatch = hex(MessageDigest.getInstance("SHA-256").digest(cert.toByteArray())) == EXPECTED_CERT
            val versionMatch = info.packageName == PKG && info.longVersionCode == 11046L &&
                info.versionName == "1.2.858" && info.splitNames.isNullOrEmpty() &&
                app.flags and (ApplicationInfo.FLAG_DEBUGGABLE or ApplicationInfo.FLAG_TEST_ONLY) == 0
            val file = File(app.sourceDir)
            require(file.isFile && file.length() in 1L..1_073_741_824L)
            val hash = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(65536)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    hash.update(buffer, 0, n)
                }
            }
            val apkMatch = hex(hash.digest()) == EXPECTED_APK
            val after = pm.getPackageInfo(PKG, 0)
            require(after.lastUpdateTime == info.lastUpdateTime &&
                after.applicationInfo?.sourceDir == app.sourceDir && after.longVersionCode == info.longVersionCode)
            val signature = if (uk) "Підпис" else "Podpis"
            "858/11046 " + label(versionMatch) + "   " + signature + " " + label(signerMatch) + "   APK " + label(apkMatch)
        } catch (_: Exception) { unknown }
    }
}
