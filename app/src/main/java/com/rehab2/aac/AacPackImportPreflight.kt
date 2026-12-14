package com.rehab2.aac

import android.content.ContentResolver
import android.net.Uri
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream

object AacPackImportPreflight {
    private fun m(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args)

    private const val MAX_MANIFEST_PREVIEW_BYTES = 64 * 1024
    private const val MAX_PROFILE_EMPTY_CHECK_BYTES = 64 * 1024
    private const val SUSPICIOUS_ICON_FOLDER_COUNT = 1_000
    private const val SUSPICIOUS_TOTAL_ICON_COUNT = 3_000

    sealed class Result {
        data class Success(
            val entryCount: Int,
            val importEntryNames: List<String>,
            val hasItems: Boolean,
            val profileCount: Int,
            val profileNames: List<String>,
            val customIconCount: Int,
            val socaIconCount: Int,
            val arasaacIconCount: Int,
            val hasManifest: Boolean,
            val manifestMetadata: ManifestMetadata?,
            val integrityWarnings: List<com.rehab2.settings.L10n.Message>
        ) : Result()

        data class Rejected(val reason: com.rehab2.settings.L10n.Message) : Result()
        data class Failure(val reason: com.rehab2.settings.L10n.Message) : Result()
    }

    data class ManifestMetadata(
        val packageName: String?,
        val packageVersion: String?,
        val exportTimestamp: String?,
        val therapistAuthor: String?,
        val description: String?,
        val warning: com.rehab2.settings.L10n.Message?
    )

    fun inspect(contentResolver: ContentResolver, uri: Uri): Result {
        return try {
            contentResolver.openInputStream(uri)?.let { inspect(it) }
                ?: Result.Failure(m("screen.zip.issue.8dc4780914cf"))
        } catch (error: IOException) {
            Result.Failure(m("screen.zip.issue.ec955227add1"))
        } catch (error: SecurityException) {
            Result.Failure(m("screen.zip.issue.4c77d1a4ac76"))
        } catch (error: Exception) {
            Result.Failure(m("screen.zip.issue.89c74e8d57f7"))
        }
    }

    /** Owns the supplied stream. Import callers pass their already verified private
     * snapshot, so a provider cannot replace the package after this review. */
    fun inspect(input: java.io.InputStream): Result = try {
        com.rehab2.data.BoundedZipInputStream(input).use { inspect(it) }
    } catch (error: IOException) {
        Result.Failure(m("screen.zip.issue.ec955227add1"))
    } catch (error: SecurityException) {
        Result.Failure(m("screen.zip.issue.4c77d1a4ac76"))
    } catch (error: Exception) {
        Result.Failure(m("screen.zip.issue.89c74e8d57f7"))
    }

    private fun inspect(zip: ZipInputStream): Result {
        var entryCount = 0
        val importEntryNames = mutableListOf<String>()
        val seenEntryNames = mutableSetOf<String>()
        val duplicateEntryNames = mutableListOf<String>()
        var hasItems = false
        var profileCount = 0
        val profileNames = mutableListOf<String>()
        val emptyProfileNames = mutableListOf<String>()
        var customIconCount = 0
        var socaIconCount = 0
        var arasaacIconCount = 0
        var hasManifest = false
        var manifestMetadata: ManifestMetadata? = null

        while (true) {
            val entry = zip.nextEntry ?: break
            val name = entry.name
            val unsafeReason = rejectionReasonForEntry(name)
            if (unsafeReason != null) {
                return Result.Rejected(m("screen.zip.issue.aa0c3365c3d1", "p0" to (unsafeReason)))
            }
            if (!seenEntryNames.add(name) && duplicateEntryNames.size < 10) {
                duplicateEntryNames += name
            }

            if (!entry.isDirectory) {
                if (!isAllowedImportEntry(name)) {
                    return Result.Rejected(m("screen.zip.issue.1d1c5a45a28d", "p0" to (name)))
                }
                entryCount += 1
                importEntryNames += name
                when {
                    name == "data/aac_items.json" -> hasItems = true
                    isDirectJsonChild(name, "data/profiles/") -> {
                        profileCount += 1
                        val profileName = name.removePrefix("data/profiles/")
                        profileNames += profileName
                        if (isProfileEntryEmpty(zip)) {
                            emptyProfileNames += profileName
                        }
                    }
                    name.startsWith("icons/custom/") -> customIconCount += 1
                    name.startsWith("icons/soca/") -> socaIconCount += 1
                    name.startsWith("icons/arasaac/") -> arasaacIconCount += 1
                    name == "aac_export_manifest.json" -> {
                        hasManifest = true
                        manifestMetadata = readManifestMetadata(zip)
                    }
                }
            }

            zip.closeEntry()
        }

        return Result.Success(
            entryCount = entryCount,
            importEntryNames = importEntryNames.sortedBy { it.lowercase(Locale.ROOT) },
            hasItems = hasItems,
            profileCount = profileCount,
            profileNames = profileNames.sortedBy { it.lowercase(Locale.ROOT) },
            customIconCount = customIconCount,
            socaIconCount = socaIconCount,
            arasaacIconCount = arasaacIconCount,
            hasManifest = hasManifest,
            manifestMetadata = manifestMetadata,
            integrityWarnings = buildIntegrityWarnings(
                hasItems = hasItems,
                profileCount = profileCount,
                customIconCount = customIconCount,
                socaIconCount = socaIconCount,
                arasaacIconCount = arasaacIconCount,
                duplicateEntryNames = duplicateEntryNames,
                emptyProfileNames = emptyProfileNames
            )
        )
    }

    private fun buildIntegrityWarnings(
        hasItems: Boolean,
        profileCount: Int,
        customIconCount: Int,
        socaIconCount: Int,
        arasaacIconCount: Int,
        duplicateEntryNames: List<String>,
        emptyProfileNames: List<String>
    ): List<com.rehab2.settings.L10n.Message> {
        val warnings = mutableListOf<com.rehab2.settings.L10n.Message>()
        val totalIconCount = customIconCount + socaIconCount + arasaacIconCount

        if (duplicateEntryNames.isNotEmpty()) {
            warnings += m("screen.zip.issue.f7322d369acf", "p0" to (duplicateEntryNames.joinToString(", ")))
        }
        if (emptyProfileNames.isNotEmpty()) {
            warnings += m("screen.zip.issue.5a27e7d55b47", "p0" to (emptyProfileNames.take(10).joinToString(", ")))
        }
        if (!hasItems) {
            warnings += m("screen.zip.issue.11a5c795788b")
        }
        if (profileCount == 0) {
            warnings += m("screen.zip.issue.cdd6158892d5")
        }
        if (profileCount > 0 && totalIconCount == 0) {
            warnings += m("screen.zip.issue.e65612775d77")
        }
        if (totalIconCount > 0 && profileCount == 0) {
            warnings += m("screen.zip.issue.047cefca02fa")
        }
        if (customIconCount > SUSPICIOUS_ICON_FOLDER_COUNT) {
            warnings += m("screen.zip.issue.f601a8b67b83", "p0" to (customIconCount))
        }
        if (socaIconCount > SUSPICIOUS_ICON_FOLDER_COUNT) {
            warnings += m("screen.zip.issue.1b80aa0ff526", "p0" to (socaIconCount))
        }
        if (arasaacIconCount > SUSPICIOUS_ICON_FOLDER_COUNT) {
            warnings += m("screen.zip.issue.a6ee857426ed", "p0" to (arasaacIconCount))
        }
        if (totalIconCount > SUSPICIOUS_TOTAL_ICON_COUNT) {
            warnings += m("screen.zip.issue.d198d8777e6e", "p0" to (totalIconCount))
        }

        return warnings
    }

    private fun isProfileEntryEmpty(zip: ZipInputStream): Boolean {
        val buffer = ByteArray(1024)
        var totalBytes = 0
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) {
                return true
            }
            totalBytes += read
            for (index in 0 until read) {
                if (!buffer[index].toInt().toChar().isWhitespace()) {
                    return false
                }
            }
            if (totalBytes > MAX_PROFILE_EMPTY_CHECK_BYTES) {
                return false
            }
        }
    }

    private fun readManifestMetadata(zip: ZipInputStream): ManifestMetadata {
        return try {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var totalBytes = 0
            while (true) {
                val read = zip.read(buffer)
                if (read < 0) break
                totalBytes += read
                if (totalBytes > MAX_MANIFEST_PREVIEW_BYTES) {
                    return ManifestMetadata(
                        packageName = null,
                        packageVersion = null,
                        exportTimestamp = null,
                        therapistAuthor = null,
                        description = null,
                        warning = m("screen.zip.issue.73bb96e3ef9b")
                    )
                }
                output.write(buffer, 0, read)
            }

            val manifestText = output.toString(Charsets.UTF_8.name()).trim()
            if (manifestText.isEmpty()) {
                return ManifestMetadata(
                    packageName = null,
                    packageVersion = null,
                    exportTimestamp = null,
                    therapistAuthor = null,
                    description = null,
                    warning = m("screen.zip.issue.43a64305a63f")
                )
            }

            val json = JSONObject(manifestText)
            ManifestMetadata(
                packageName = firstString(json, "packageName", "name", "title"),
                packageVersion = firstString(json, "packageVersion", "version", "appVersion", "exportVersion"),
                exportTimestamp = firstString(json, "exportTimestamp", "exportedAt", "createdAt"),
                therapistAuthor = firstString(json, "therapist", "author", "exportedBy"),
                description = firstString(json, "description"),
                warning = null
            )
        } catch (_: Exception) {
            ManifestMetadata(
                packageName = null,
                packageVersion = null,
                exportTimestamp = null,
                therapistAuthor = null,
                description = null,
                warning = m("screen.zip.issue.03665bb10713")
            )
        }
    }

    private fun firstString(json: JSONObject, vararg keys: String): String? {
        for (key in keys) {
            if (!json.has(key) || json.isNull(key)) continue
            val value = json.opt(key)?.toString()?.trim()
            if (!value.isNullOrEmpty()) {
                return value
            }
        }
        return null
    }

    internal fun rejectionReasonForEntry(name: String?): com.rehab2.settings.L10n.Message? {
        if (name.isNullOrEmpty()) {
            return m("screen.zip.issue.7a3e3c4f1fc1")
        }
        if (name.startsWith("/") || name.startsWith("\\")) {
            return m("screen.zip.issue.path", "value" to name)
        }
        if (name.length >= 2 && name[1] == ':' && name[0].isLetter()) {
            return m("screen.zip.issue.path", "value" to name)
        }
        if (name.contains('\\')) {
            return m("screen.zip.issue.path", "value" to name)
        }
        if (name.split('/').any { it == ".." }) {
            return m("screen.zip.issue.path", "value" to name)
        }
        return null
    }

    internal fun isAllowedImportEntry(name: String): Boolean {
        return when {
            name == "data/aac_items.json" -> true
            isDirectJsonChild(name, "data/profiles/") -> true
            name == "aac_export_manifest.json" -> true
            isAllowedImageChild(name, "icons/custom/") -> true
            isAllowedImageChild(name, "icons/soca/") -> true
            isAllowedImageChild(name, "icons/arasaac/") -> true
            else -> false
        }
    }

    internal fun relativeDestinationPath(name: String): String? {
        if (!isAllowedImportEntry(name)) {
            return null
        }
        return if (name == "aac_export_manifest.json") {
            "NovaRehab/$name"
        } else {
            "NovaRehab/$name"
        }
    }

    private fun isDirectJsonChild(name: String, directory: String): Boolean {
        if (!name.startsWith(directory) || !name.endsWith(".json")) {
            return false
        }
        val childName = name.removePrefix(directory)
        return childName.isNotEmpty() && !childName.contains("/")
    }

    private fun isAllowedImageChild(name: String, directory: String): Boolean {
        val childName = name.removePrefix(directory)
        if (!name.startsWith(directory) || childName.isEmpty()) {
            return false
        }
        val lowerName = childName.lowercase(Locale.ROOT)
        return lowerName.endsWith(".png") ||
            lowerName.endsWith(".jpg") ||
            lowerName.endsWith(".jpeg") ||
            lowerName.endsWith(".webp")
    }
}
