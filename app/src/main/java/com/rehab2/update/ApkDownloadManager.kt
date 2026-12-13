package com.rehab2.update

import android.content.Context
import android.util.Log
import com.rehab2.settings.L10n
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class ApkDownloadManager(private val context: Context) {
    data class DownloadResult(
        val success: Boolean,
        val file: File?,
        val message: L10n.Message
    )

    private fun message(key: String, vararg args: Pair<String, Any>) = L10n.message("update.download.$key", *args)

    fun downloadLatestApk(release: GitHubUpdateClient.ReleaseInfo, onStatus: (L10n.Message) -> Unit): DownloadResult {
        val expected = release.expectedApk ?: return DownloadResult(false, null, message("verification"))
        val url = release.apkUrl ?: return DownloadResult(false, null, message("verification"))
        val updatesDir = File(context.filesDir, "updates")
        var pending: File? = null
        var connection: HttpURLConnection? = null
        return try {
            check(updatesDir.isDirectory || updatesDir.mkdirs())
            // Old completed download remains intact until a complete authenticated successor exists.
            pending = File.createTempFile("rehab-download-", ".pending", updatesDir)
            onStatus(message("connecting"))
            connection = openConnectionFollowingRedirects(url, onStatus)
            check(connection.responseCode == 200) { "APK_HTTP" }
            onStatus(message("downloading"))
            connection.inputStream.use { input -> FileOutputStream(pending).use { output ->
                val buffer = ByteArray(65536); var total = 0L; var n = input.read(buffer)
                while (n >= 0) {
                    total += n; check(total <= 536870912L) { "APK_SIZE" }
                    if (n > 0) output.write(buffer, 0, n)
                    n = input.read(buffer)
                }
                output.fd.sync()
            } }
            ApkTrust.verify(context, pending, expected)
            val target = File(updatesDir, APK_FILE_NAME)
            android.system.Os.rename(pending.absolutePath, target.absolutePath)
            onStatus(message("saved"))
            DownloadResult(true, target, message("saved"))
        } catch (_: UnknownHostException) {
            DownloadResult(false, null, message("offline"))
        } catch (_: SocketTimeoutException) {
            DownloadResult(false, null, message("timeout"))
        } catch (error: Exception) {
            // Never log signed redirect URLs, response bodies or patient/device credentials.
            Log.w("NovaRehabUpdater", "APK rejected: ${error.javaClass.simpleName}")
            DownloadResult(false, null, message("verification"))
        } finally {
            connection?.disconnect()
            pending?.delete()
        }
    }

    private fun openConnectionFollowingRedirects(
        initialUrl: String,
        onStatus: (L10n.Message) -> Unit
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var redirectCount = 0

        while (redirectCount <= MAX_REDIRECTS) {
            val checkedUrl = URL(currentUrl)
            require(checkedUrl.protocol == "https" && checkedUrl.userInfo == null && checkedUrl.host.isNotBlank()) { "APK_HTTPS_REQUIRED" }
            val currentConnection = (checkedUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "rehab2-apk-download")
                instanceFollowRedirects = false
            }

            val responseCode = try { currentConnection.connect(); currentConnection.responseCode }
                catch (error: Exception) { currentConnection.disconnect(); throw error }
            Log.i("NovaRehabUpdater", "APK HTTP $responseCode")

            if (responseCode in REDIRECT_CODES) {
                val location = currentConnection.getHeaderField("Location")
                if (location.isNullOrBlank()) {
                    return currentConnection
                }
                val redirectedUrl = URL(URL(currentUrl), location).toString()
                onStatus(message("http", "code" to responseCode.toString()))
                currentConnection.disconnect()
                currentUrl = redirectedUrl
                redirectCount += 1
                continue
            }

            return currentConnection
        }

        throw IOException("TOO_MANY_REDIRECTS")
    }

    companion object {
        private const val APK_FILE_NAME = "rehab-release.apk"
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
