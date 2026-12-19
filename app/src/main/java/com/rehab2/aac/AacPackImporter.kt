package com.rehab2.aac

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

object AacPackImporter {
    private fun m(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args)

    private const val MAX_IMPORTED_FILE_COUNT = 2_000
    private const val MAX_SINGLE_ENTRY_BYTES = 25L * 1024L * 1024L
    private const val MAX_TOTAL_EXTRACTED_BYTES = 100L * 1024L * 1024L
    private const val COPY_BUFFER_SIZE = 16 * 1024

    sealed class Result {
        data class Success(
            val importedCount: Int,
            val skippedExistingCount: Int,
            val importedByCategory: CategoryCounts,
            val skippedExistingByCategory: CategoryCounts
        ) : Result()

        data class Rejected(val reason: com.rehab2.settings.L10n.Message) : Result()
        data class Failure(val reason: com.rehab2.settings.L10n.Message) : Result()
    }

    data class CategoryCounts(
        val aacItems: Int,
        val profiles: Int,
        val customIcons: Int,
        val socaIcons: Int,
        val arasaacIcons: Int,
        val manifest: Int
    ) {
        companion object {
            fun empty(): CategoryCounts {
                return CategoryCounts(
                    aacItems = 0,
                    profiles = 0,
                    customIcons = 0,
                    socaIcons = 0,
                    arasaacIcons = 0,
                    manifest = 0
                )
            }
        }
    }

    fun importNoOverwrite(context: Context, uri: Uri): Result {
        return try {
            val input=context.contentResolver.openInputStream(uri)
                ?:return Result.Failure(m("screen.zip.issue.8dc4780914cf"))
            com.rehab2.data.VerifiedZipSource.prepare(input,context.cacheDir).use { source ->
                when (val preflight = AacPackImportPreflight.inspect(source.open())) {
                    is AacPackImportPreflight.Result.Success -> importCheckedZip(context, source)
                    is AacPackImportPreflight.Result.Rejected -> Result.Rejected(preflight.reason)
                    is AacPackImportPreflight.Result.Failure -> Result.Failure(preflight.reason)
                }
            }
        } catch (error: IOException) {
            Result.Failure(m("screen.zip.issue.2f2c53d55be2"))
        } catch (error: SecurityException) {
            Result.Failure(m("screen.zip.issue.4c77d1a4ac76"))
        } catch (error: Exception) {
            Result.Failure(m("screen.zip.issue.761ea9f3da6e"))
        }
    }

    private fun importCheckedZip(context: Context, source: com.rehab2.data.VerifiedZipSource): Result {
        val externalFilesDir = context.getExternalFilesDir(null)
            ?: return Result.Failure(m("screen.zip.issue.7b57bd64a5a4"))

        val home = AacHomeImport(File(externalFilesDir,"NovaRehab/data"))
        var importedCount = 0
        var skippedExistingCount = 0
        var importedByCategory = CategoryCounts.empty()
        var skippedExistingByCategory = CategoryCounts.empty()
        var totalExtractedBytes = 0L

        source.open().use { inputStream ->
            com.rehab2.data.BoundedZipInputStream(inputStream).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    val unsafeReason = AacPackImportPreflight.rejectionReasonForEntry(name)
                    if (unsafeReason != null) {
                        return Result.Rejected(m("screen.zip.issue.aa0c3365c3d1", "p0" to (unsafeReason)))
                    }

                    val relativeDestination = AacPackImportPreflight.relativeDestinationPath(name)
                    if (!entry.isDirectory && relativeDestination != null) {
                        if (entry.size > MAX_SINGLE_ENTRY_BYTES) {
                            return Result.Rejected(m("screen.zip.issue.ca8007ca285b", "p0" to (name)))
                        }
                        val destination = File(externalFilesDir, relativeDestination)
                        if (!isInsideDirectory(destination, externalFilesDir)) {
                            return Result.Rejected(m("screen.zip.issue.bce0281d9209", "p0" to (name)))
                        }
                        if (destination.exists()) {
                            skippedExistingCount += 1
                            skippedExistingByCategory = incrementCategory(skippedExistingByCategory, name)
                        } else {
                            if (importedCount >= MAX_IMPORTED_FILE_COUNT) {
                                return Result.Rejected(m("screen.zip.issue.8189002adb18"))
                            }
                            val parent = destination.parentFile
                            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                                return Result.Failure(m("screen.zip.issue.5d41ddbf24ca", "p0" to (parent.name)))
                            }
                            if (parent == null || !parent.isDirectory) {
                                return Result.Failure(m("screen.zip.issue.c0826b8cc4cd", "p0" to (name)))
                            }
                            val tempFile = File.createTempFile("aac_import_", ".tmp", parent)
                            val copyResult = copyEntryWithLimits(
                                zip = zip,
                                tempFile = tempFile,
                                entryName = name,
                                totalExtractedBytes = totalExtractedBytes
                            )
                            when (copyResult) {
                                is CopyResult.Success -> totalExtractedBytes = copyResult.totalExtractedBytes
                                is CopyResult.Rejected -> {
                                    tempFile.delete()
                                    return Result.Rejected(copyResult.reason)
                                }
                                is CopyResult.Failure -> {
                                    tempFile.delete()
                                    return Result.Failure(copyResult.reason)
                                }
                            }
                            if (destination.exists()) {
                                tempFile.delete()
                                skippedExistingCount += 1
                                skippedExistingByCategory = incrementCategory(skippedExistingByCategory, name)
                            } else if (try { home.stage(name, tempFile) } catch (e: Exception) {
                                    tempFile.delete()
                                    throw e
                                }) {
                                tempFile.delete()
                                importedCount += 1
                                importedByCategory = incrementCategory(importedByCategory, name)
                            } else if (!tempFile.renameTo(destination)) {
                                tempFile.delete()
                                return Result.Failure(m("screen.zip.issue.b8b964b9a22d", "p0" to (name)))
                            } else {
                                importedCount += 1
                                importedByCategory = incrementCategory(importedByCategory, name)
                            }
                        }
                    }

                    zip.closeEntry()
                }
            }
        }

        home.publish()
        return Result.Success(
            importedCount = importedCount,
            skippedExistingCount = skippedExistingCount,
            importedByCategory = importedByCategory,
            skippedExistingByCategory = skippedExistingByCategory
        )
    }

    private fun incrementCategory(counts: CategoryCounts, name: String): CategoryCounts {
        return when {
            name == "data/aac_items.json" -> counts.copy(aacItems = counts.aacItems + 1)
            name.startsWith("data/profiles/") -> counts.copy(profiles = counts.profiles + 1)
            name.startsWith("icons/custom/") -> counts.copy(customIcons = counts.customIcons + 1)
            name.startsWith("icons/soca/") -> counts.copy(socaIcons = counts.socaIcons + 1)
            name.startsWith("icons/arasaac/") -> counts.copy(arasaacIcons = counts.arasaacIcons + 1)
            name == "aac_export_manifest.json" -> counts.copy(manifest = counts.manifest + 1)
            else -> counts
        }
    }

    private sealed class CopyResult {
        data class Success(val totalExtractedBytes: Long) : CopyResult()
        data class Rejected(val reason: com.rehab2.settings.L10n.Message) : CopyResult()
        data class Failure(val reason: com.rehab2.settings.L10n.Message) : CopyResult()
    }

    private fun copyEntryWithLimits(
        zip: ZipInputStream,
        tempFile: File,
        entryName: String,
        totalExtractedBytes: Long
    ): CopyResult {
        var entryBytes = 0L
        var newTotalBytes = totalExtractedBytes
        val buffer = ByteArray(COPY_BUFFER_SIZE)

        return try {
            tempFile.outputStream().buffered().use { output ->
                while (true) {
                    val read = zip.read(buffer)
                    if (read < 0) break
                    entryBytes += read.toLong()
                    newTotalBytes += read.toLong()
                    if (entryBytes > MAX_SINGLE_ENTRY_BYTES) {
                        return CopyResult.Rejected(m("screen.zip.issue.ca8007ca285b", "p0" to (entryName)))
                    }
                    if (newTotalBytes > MAX_TOTAL_EXTRACTED_BYTES) {
                        return CopyResult.Rejected(m("screen.zip.issue.091597683d87"))
                    }
                    output.write(buffer, 0, read)
                }
            }
            CopyResult.Success(newTotalBytes)
        } catch (error: IOException) {
            CopyResult.Failure(m("screen.zip.issue.4793d0e15adf"))
        }
    }

    private fun isInsideDirectory(file: File, directory: File): Boolean {
        val basePath = directory.canonicalFile.path
        val filePath = file.canonicalFile.path
        return filePath == basePath || filePath.startsWith(basePath + File.separator)
    }
}
