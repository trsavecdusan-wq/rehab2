package com.rehab2.calls

import android.content.Context
import com.rehab2.aac.LiveBackend

/** Optional call setup is not a prerequisite for the offline communicator.
 * No credential, profile or call permission is created or changed by this probe.
 */
object CallBackendAccess {
    fun binding(c: Context): String? = try {
        if (LiveBackend.url(c).isBlank()) null else {
            val token = LiveBackend.deviceToken(c)
            require(token.length in 32..256 && !token.startsWith("sk-"))
            java.security.MessageDigest.getInstance("SHA-256")
                .digest((token + ":" + CallContactStore.patient(c)).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }
    } catch (_: Exception) { null }

    fun ready(c: Context) = binding(c) != null
}
