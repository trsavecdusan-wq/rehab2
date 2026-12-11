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

    fun downloadLatestApk(apkUrl: String, onStatus: (L10n.Message) -> Unit): DownloadResult {
        val updatesDir = File(context.filesDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, APK_FILE_NAME)
        if (targetFile.exists()) {
            targetFile.delete()
        }

        var connection: HttpURLConnection? = null

        return try {
            onStatus(message("starting"))
            onStatus(message("connecting"))
            onStatus(message("downloading"))
            Log.i("NovaRehabUpdater", "Download target path: ${targetFile.absolutePath}")

            connection = openConnectionFollowingRedirects(apkUrl, onStatus)
            onStatus(message("http", "code" to connection.responseCode.toString()))

            if (connection.responseCode !in 200..299) {
                return DownloadResult(
                    success = false,
                    file = null,
                    message = message("httpFailure", "code" to connection.responseCode.toString())
                )
            }

            connection.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (!targetFile.exists() || targetFile.length() <= 0L) {
                targetFile.delete()
                DownloadResult(
                    success = false,
                    file = null,
                    message = message("empty")
                )
            } else {
                onStatus(message("saved"))
                onStatus(message("size", "bytes" to targetFile.length()))
                Log.i("NovaRehabUpdater", "Downloaded APK path=${targetFile.absolutePath} size=${targetFile.length()}")
                DownloadResult(
                    success = true,
                    file = targetFile,
                    message = message("saved")
                )
            }
        } catch (error: UnknownHostException) {
            onStatus(message("error", "code" to error.javaClass.simpleName))
            Log.e("NovaRehabUpdater", "APK download failed", error)
            targetFile.delete()
            DownloadResult(
                success = false,
                file = null,
                message = message("offline")
            )
        } catch (error: SocketTimeoutException) {
            onStatus(message("error", "code" to error.javaClass.simpleName))
            Log.e("NovaRehabUpdater", "APK download timed out", error)
            targetFile.delete()
            DownloadResult(
                success = false,
                file = null,
                message = message("timeout")
            )
        } catch (error: IOException) {
            onStatus(message("error", "code" to error.javaClass.simpleName))
            Log.e("NovaRehabUpdater", "APK download IO failure", error)
            targetFile.delete()
            DownloadResult(
                success = false,
                file = null,
                message = message("io")
            )
        } catch (error: Exception) {
            onStatus(message("error", "code" to error.javaClass.simpleName))
            Log.e("NovaRehabUpdater", "APK download unexpected failure", error)
            targetFile.delete()
            DownloadResult(
                success = false,
                file = null,
                message = message("unknown")
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(
        initialUrl: String,
        onStatus: (L10n.Message) -> Unit
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var redirectCount = 0

        while (redirectCount <= MAX_REDIRECTS) {
            val currentConnection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "rehab2-apk-download")
                instanceFollowRedirects = false
            }

            currentConnection.connect()
            val responseCode = currentConnection.responseCode
            Log.i("NovaRehabUpdater", "HTTP ${responseCode} for $currentUrl")

            if (responseCode in REDIRECT_CODES) {
                val location = currentConnection.getHeaderField("Location")
                if (location.isNullOrBlank()) {
                    return currentConnection
                }
                val redirectedUrl = URL(URL(currentUrl), location).toString()
                Log.i("NovaRehabUpdater", "Redirecting download to $redirectedUrl")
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
