package com.rehab2.update

import android.util.Log
import com.rehab2.settings.L10n
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.regex.Pattern

class GitHubUpdateClient {
    data class ReleaseInfo(
        val tagName: String,
        val body: String,
        val apkUrl: String?,
        val versionCode: Long?,
        val versionCodeFromBody: Long?,
        val versionCodeSource: String,
        val diagnostics: List<L10n.Message>,
        val expectedApk: ApkTrust.Expected? = null
    ) {
        fun diagnosticText(language: String) = diagnostics.joinToString("\n") { it.render(language) }
    }

    enum class CheckFailure(val messageKey: String) {
        NO_STABLE("update.failure.noStable"), NO_ROLLBACK("update.failure.noRollback"),
        INVALID_ROLLBACK("update.failure.invalidRollback"), HTTP("update.failure.http"),
        TIMEOUT("update.failure.timeout"), OFFLINE("update.failure.offline"),
        INVALID_RESPONSE("update.failure.invalidResponse"), IO("update.failure.io"),
        MISSING_APK("update.failure.missingApk")
    }

    class UpdateCheckException(
        val reason: CheckFailure,
        val diagnostics: List<L10n.Message>
    ) : IllegalStateException(reason.name) {
        fun diagnosticText(language: String) = diagnostics.joinToString("\n") { it.render(language) }
    }

    private fun detail(key: String, value: Any) = L10n.message("update.diagnostic.$key", "value" to value)

    fun fetchLatestRelease(): ReleaseInfo {
        val releases = fetchReleases()
        val stableSelection = findLatestStableRelease(releases)
        val root = stableSelection.release
            ?: throw UpdateCheckException(
                CheckFailure.NO_STABLE,
                listOf(
                    detail("url", RELEASES_URL),
                    detail("releases", releases.length()),
                    detail("missingCode", stableSelection.skippedMissingVersionCode),
                    detail("oddCode", stableSelection.skippedOddVersionCode),
                    detail("draft", stableSelection.skippedDraftOrPrerelease),
                    detail("selectedTag", stableSelection.selectedTagName ?: "—"),
                    detail("selectedCode", stableSelection.selectedVersionCode?.toString() ?: "—")
                )
            )
        return releaseInfoFromJson(root, releases.length())
    }

    fun fetchRollbackRelease(currentVersionCode: Long): ReleaseInfo {
        val releases = fetchReleases()
        val root = findLatestRollbackRelease(releases)
            ?: throw UpdateCheckException(
                CheckFailure.NO_ROLLBACK,
                listOf(detail("url", RELEASES_URL), detail("releases", releases.length()))
            )

        val releaseInfo = releaseInfoFromJson(root, releases.length())
        val rollbackVersionName = releaseInfo.tagName.removePrefix(ROLLBACK_TAG_PREFIX)
        val rollbackVersionCode = releaseInfo.versionCode ?: extractReleaseVersionCode(rollbackVersionName)
        if (rollbackVersionCode == null || rollbackVersionCode <= currentVersionCode || rollbackVersionCode % 2L != 1L) {
            throw UpdateCheckException(
                CheckFailure.INVALID_ROLLBACK,
                listOf(
                    detail("url", RELEASES_URL), detail("releases", releases.length()),
                    detail("rollbackTag", releaseInfo.tagName),
                    detail("rollbackCode", rollbackVersionCode?.toString() ?: "—"),
                    detail("installedCode", currentVersionCode.toString())
                )
            )
        }

        return releaseInfo
    }

    fun getLatestReleaseUrl(): String {
        return RELEASES_URL
    }

    private data class ParsedReleaseVersion(
        val versionCode: Long?,
        val versionCodeFromBody: Long?,
        val source: String
    )

    private data class StableReleaseSelection(
        val release: JSONObject?,
        val skippedMissingVersionCode: Int,
        val skippedOddVersionCode: Int,
        val skippedDraftOrPrerelease: Int,
        val selectedTagName: String?,
        val selectedVersionCode: Long?
    )

    private fun findLatestStableRelease(releases: JSONArray): StableReleaseSelection {
        var latestRelease: JSONObject? = null
        var latestVersionCode: Long? = null
        var skippedMissingVersionCode = 0
        var skippedOddVersionCode = 0
        var skippedDraftOrPrerelease = 0

        for (index in 0 until releases.length()) {
            val release = releases.optJSONObject(index) ?: continue
            val tagName = release.optString("tag_name")
            if (!STABLE_RELEASE_TAG_REGEX.matcher(tagName).matches()) {
                continue
            }
            if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) {
                skippedDraftOrPrerelease++
                continue
            }

            val parsedVersion = parseReleaseVersion(release)
            val bodyVersionCode = parsedVersion.versionCodeFromBody
            if (bodyVersionCode == null) {
                skippedMissingVersionCode++
                continue
            }
            if (bodyVersionCode % 2L != 0L) {
                skippedOddVersionCode++
                continue
            }
            if (latestVersionCode == null || bodyVersionCode > latestVersionCode) {
                latestRelease = release
                latestVersionCode = bodyVersionCode
            }
        }

        return StableReleaseSelection(
            release = latestRelease,
            skippedMissingVersionCode = skippedMissingVersionCode,
            skippedOddVersionCode = skippedOddVersionCode,
            skippedDraftOrPrerelease = skippedDraftOrPrerelease,
            selectedTagName = latestRelease?.optString("tag_name")?.takeIf { it.isNotBlank() },
            selectedVersionCode = latestVersionCode
        )
    }

    private fun findLatestRollbackRelease(releases: JSONArray): JSONObject? {
        for (index in 0 until releases.length()) {
            val release = releases.optJSONObject(index) ?: continue
            val tagName = release.optString("tag_name")
            if (ROLLBACK_RELEASE_TAG_REGEX.matcher(tagName).matches()) {
                return release
            }
        }
        return null
    }

    private fun extractReleaseVersionCode(versionName: String): Long? {
        val parts = versionName.split('.').filter { it.isNotBlank() }
        if (parts.size >= 2) {
            return (parts.first() + parts.last()).toLongOrNull()
        }
        return parts.lastOrNull()?.toLongOrNull()
    }

    private fun extractReleaseVersionCodeFromBody(body: String): Long? {
        val matcher = RELEASE_BODY_VERSION_CODE_REGEX.matcher(body)
        return if (matcher.find()) {
            matcher.group(1)?.toLongOrNull()
        } else {
            null
        }
    }

    private fun parseReleaseVersion(root: JSONObject): ParsedReleaseVersion {
        val tagName = root.optString("tag_name")
        val body = root.optString("body")
        val fallbackVersionName = tagName.removePrefix(ROLLBACK_TAG_PREFIX).removePrefix("v")
        val bodyVersionCode = extractReleaseVersionCodeFromBody(body)
        val fallbackVersionCode = extractReleaseVersionCode(fallbackVersionName)
        return when {
            bodyVersionCode != null -> ParsedReleaseVersion(
                versionCode = bodyVersionCode,
                versionCodeFromBody = bodyVersionCode,
                source = "release_body"
            )
            fallbackVersionCode != null -> ParsedReleaseVersion(
                versionCode = fallbackVersionCode,
                versionCodeFromBody = null,
                source = "tag_fallback"
            )
            else -> ParsedReleaseVersion(
                versionCode = null,
                versionCodeFromBody = null,
                source = "missing"
            )
        }
    }

    private fun fetchReleases(): JSONArray {
        val releaseUrl = URL(RELEASES_URL)
        val connection = releaseUrl.openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "NovaRehab-Updater")

        return try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                // HTTP response bodies may contain unlocalized or sensitive provider data.
                // Only the status code is part of the user-facing diagnostic.
                throw UpdateCheckException(
                    CheckFailure.HTTP,
                    listOf(detail("url", RELEASES_URL), detail("http", responseCode.toString()))
                )
            }

            val responseText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            JSONArray(responseText)
        } catch (error: UpdateCheckException) {
            throw error
        } catch (error: SocketTimeoutException) {
            throwUpdateException(CheckFailure.TIMEOUT, error)
        } catch (error: UnknownHostException) {
            throwUpdateException(CheckFailure.OFFLINE, error)
        } catch (error: JSONException) {
            throwUpdateException(CheckFailure.INVALID_RESPONSE, error)
        } catch (error: IOException) {
            throwUpdateException(CheckFailure.IO, error)
        } finally {
            connection.disconnect()
        }
    }

    private fun releaseInfoFromJson(root: JSONObject, releaseCount: Int): ReleaseInfo {
        val tagName = root.optString("tag_name")
        val body = root.optString("body")
        val assets = root.optJSONArray("assets") ?: JSONArray()
        val assetNames = mutableListOf<String>()
        val apkUrl = findApkUrl(assets, assetNames)
        val parsedVersion = parseReleaseVersion(root)
        val diagnostics = listOf(
            detail("url", RELEASES_URL), detail("releases", releaseCount),
            detail("hasTag", tagName.isNotBlank()), detail("selectedTag", tagName.ifBlank { "—" }),
            detail("bodyCode", parsedVersion.versionCodeFromBody?.toString() ?: "—"),
            detail("selectedCode", parsedVersion.versionCode?.toString() ?: "—"),
            detail("codeSource", parsedVersion.source), detail("assets", assets.length()),
            detail("assetNames", assetNames.joinToString(prefix = "[", postfix = "]"))
        )
        if (tagName.isBlank()) {
            throw UpdateCheckException(CheckFailure.INVALID_RESPONSE, diagnostics)
        }
        if (apkUrl.isNullOrBlank()) {
            throw UpdateCheckException(CheckFailure.MISSING_APK, diagnostics)
        }

        return ReleaseInfo(
            tagName = tagName,
            body = body,
            apkUrl = apkUrl,
            versionCode = parsedVersion.versionCode,
            versionCodeFromBody = parsedVersion.versionCodeFromBody,
            versionCodeSource = parsedVersion.source,
            diagnostics = diagnostics,
            expectedApk = run {
                val asset = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
                    .firstOrNull { it.optString("browser_download_url") == apkUrl }
                val digest = asset?.optString("digest").orEmpty().removePrefix("sha256:")
                val name = Regex("(?m)^\\s*VERSION_NAME\\s*=\\s*(\\S+)\\s*$").find(body)?.groupValues?.get(1)
                if (name != null && (tagName.startsWith(ROLLBACK_TAG_PREFIX) || name == tagName.removePrefix("v")) && parsedVersion.versionCodeFromBody != null && digest.matches(Regex("[a-fA-F0-9]{64}")))
                    ApkTrust.Expected(name, parsedVersion.versionCodeFromBody, digest, tagName.startsWith(ROLLBACK_TAG_PREFIX))
                else null
            }
        )
    }

    private fun findApkUrl(assets: JSONArray, assetNames: MutableList<String>): String? {
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            if (name.isNotBlank()) {
                assetNames.add(name)
            }
            if (name in APK_ASSET_NAMES) {
                val assetUrl = asset.optString("browser_download_url")
                Log.i("NovaRehabUpdater", "ASSET: $name URL: $assetUrl")
                return assetUrl
            }
        }
        return null
    }

    private fun throwUpdateException(reason: CheckFailure, error: Exception): Nothing {
        throw UpdateCheckException(reason, listOf(
            detail("url", RELEASES_URL), detail("errorClass", error.javaClass.simpleName)
        ))
    }

    companion object {
        private const val RELEASES_URL =
            "https://api.github.com/repos/trsavecdusan-wq/rehab2/releases"
        private val APK_ASSET_NAMES = setOf(
            "app-debug.apk",
            "app-release.apk",
            "rehab-debug.apk",
            "rehab-release.apk"
        )
        private val STABLE_RELEASE_TAG_REGEX = Pattern.compile("^v\\d+\\.\\d+\\.\\d+$")
        private const val ROLLBACK_TAG_PREFIX = "rollback-v"
        private val RELEASE_BODY_VERSION_CODE_REGEX =
            Pattern.compile("(?m)^\\s*VERSION_CODE\\s*=\\s*(\\d+)\\s*$")
        private val ROLLBACK_RELEASE_TAG_REGEX =
            Pattern.compile("^rollback-v\\d+\\.\\d+\\.\\d+$")
    }
}
