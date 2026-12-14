package com.rehab2.aac

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream

object AacIconZipImporter {
    private fun m(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args)
    private const val MAX_IMPORTED_FILE_COUNT = 2_000
    private const val MAX_SINGLE_ENTRY_BYTES = 25L * 1024L * 1024L
    private const val MAX_TOTAL_EXTRACTED_BYTES = 100L * 1024L * 1024L
    private const val COPY_BUFFER_SIZE = 16 * 1024

    sealed class Result {
        data class Success(
            val importedCount: Int,
            val skippedExistingCount: Int,
            val rejectedUnsafeCount: Int,
            val ignoredUnsupportedCount: Int,
            val importedSocaCount: Int,
            val importedCustomCount: Int,
            val importedArasaacCount: Int
        ) : Result()

        data class Failure(val reason: com.rehab2.settings.L10n.Message) : Result()
    }

    fun importNoOverwrite(context: Context, uri: Uri): Result {
        return try {
            val input=context.contentResolver.openInputStream(uri)
                ?:return Result.Failure(m("screen.zip.issue.8dc4780914cf"))
            com.rehab2.data.VerifiedZipSource.prepare(input,context.cacheDir).use { importZip(context,it) }
        } catch (error: IOException) {
            Result.Failure(m("screen.zip.issue.2f2c53d55be2"))
        } catch (error: SecurityException) {
            Result.Failure(m("screen.zip.issue.4c77d1a4ac76"))
        } catch (error: Exception) {
            Result.Failure(m("screen.zip.issue.ba0c029dae3b"))
        }
    }

    private fun importZip(context: Context, source: com.rehab2.data.VerifiedZipSource): Result {
        val socaDir = AacStoragePaths.getIconsSocaDir(context)
            ?: return Result.Failure(m("screen.zip.issue.487d5e03352e"))
        val customDir = AacStoragePaths.getIconsCustomDir(context)
            ?: return Result.Failure(m("screen.zip.issue.b430c3fc7d24"))
        val arasaacDir = AacStoragePaths.getIconsArasaacDir(context)
            ?: return Result.Failure(m("screen.zip.issue.3095d004161a"))

        val targetDirs = listOf(socaDir, customDir, arasaacDir)
        targetDirs.forEach { dir ->
            if (!dir.exists() && !dir.mkdirs()) {
                return Result.Failure(m("screen.zip.issue.5d41ddbf24ca", "p0" to (dir.name)))
            }
            if (!dir.isDirectory) {
                return Result.Failure(m("screen.zip.issue.a3bd8c92cfd4", "p0" to (dir.name)))
            }
        }

        var importedCount = 0
        var skippedExistingCount = 0
        var rejectedUnsafeCount = 0
        var ignoredUnsupportedCount = 0
        var importedSocaCount = 0
        var importedCustomCount = 0
        var importedArasaacCount = 0
        var totalExtractedBytes = 0L

        source.open().use { inputStream ->
            com.rehab2.data.BoundedZipInputStream(inputStream).use { zip ->
                zipLoop@ while (true) {
                    val entry = zip.nextEntry ?: break
                    val entryName = entry.name
                    val unsafeReason = rejectionReasonForEntry(entryName)
                    if (unsafeReason != null) {
                        rejectedUnsafeCount += 1
                        zip.closeEntry()
                        continue
                    }

                    val target = targetForEntry(entryName, socaDir, customDir, arasaacDir)
                    if (entry.isDirectory || target == null) {
                        if (!entry.isDirectory) {
                            ignoredUnsupportedCount += 1
                        }
                        zip.closeEntry()
                        continue
                    }

                    if (entry.size > MAX_SINGLE_ENTRY_BYTES) {
                        ignoredUnsupportedCount += 1
                        zip.closeEntry()
                        continue
                    }

                    if (!isInsideDirectory(target.file, target.dir)) {
                        rejectedUnsafeCount += 1
                        zip.closeEntry()
                        continue
                    }

                    if (target.file.exists()) {
                        skippedExistingCount += 1
                        zip.closeEntry()
                        continue
                    }

                    if (importedCount >= MAX_IMPORTED_FILE_COUNT) {
                        return Result.Failure(m("screen.zip.issue.60762ec2b49e"))
                    }

                    val tempFile = File.createTempFile("aac_icon_import_", ".tmp", target.dir)
                    val copyResult = copyEntryWithLimits(
                        zip = zip,
                        tempFile = tempFile,
                        entryName = entryName,
                        totalExtractedBytes = totalExtractedBytes
                    )
                    when (copyResult) {
                        is CopyResult.Success -> totalExtractedBytes = copyResult.totalExtractedBytes
                        is CopyResult.Rejected -> {
                            tempFile.delete()
                            ignoredUnsupportedCount += 1
                            zip.closeEntry()
                            continue@zipLoop
                        }
                        is CopyResult.Failure -> {
                            tempFile.delete()
                            return Result.Failure(copyResult.reason)
                        }
                    }

                    if (target.file.exists()) {
                        tempFile.delete()
                        skippedExistingCount += 1
                    } else if (!tempFile.renameTo(target.file)) {
                        tempFile.delete()
                        return Result.Failure(m("screen.zip.issue.3961dc931ef2", "p0" to (entryName)))
                    } else {
                        importedCount += 1
                        when (target.kind) {
                            IconFolder.SOCA -> importedSocaCount += 1
                            IconFolder.CUSTOM -> importedCustomCount += 1
                            IconFolder.ARASAAC -> importedArasaacCount += 1
                        }
                    }

                    zip.closeEntry()
                }
            }
        }

        return Result.Success(
            importedCount = importedCount,
            skippedExistingCount = skippedExistingCount,
            rejectedUnsafeCount = rejectedUnsafeCount,
            ignoredUnsupportedCount = ignoredUnsupportedCount,
            importedSocaCount = importedSocaCount,
            importedCustomCount = importedCustomCount,
            importedArasaacCount = importedArasaacCount
        )
    }

    private fun rejectionReasonForEntry(name: String?): String? {
        if (name.isNullOrEmpty()) return "EMPTY_ENTRY_NAME"
        if (name.startsWith("/") || name.startsWith("\\")) return name
        if (name.length >= 2 && name[1] == ':' && name[0].isLetter()) return name
        if (name.contains('\\')) return name
        if (name.split('/').any { it == ".." }) return name
        return null
    }

    private fun targetForEntry(
        entryName: String,
        socaDir: File,
        customDir: File,
        arasaacDir: File
    ): TargetFile? {
        val normalized = entryName.trim().replace('\\', '/')
        val lowerName = normalized.lowercase(Locale.ROOT)
        if (!lowerName.endsWith(".png")) {
            return null
        }
        return when {
            normalized.startsWith("soca/") ->
                targetForDirectChild(normalized, "soca/", socaDir, IconFolder.SOCA)
            normalized.startsWith("custom/") ->
                targetForDirectChild(normalized, "custom/", customDir, IconFolder.CUSTOM)
            normalized.startsWith("arasaac/") ->
                targetForDirectChild(normalized, "arasaac/", arasaacDir, IconFolder.ARASAAC)
            else -> null
        }
    }

    private fun targetForDirectChild(
        entryName: String,
        prefix: String,
        dir: File,
        kind: IconFolder
    ): TargetFile? {
        val fileName = entryName.removePrefix(prefix)
        if (fileName.isEmpty() || fileName.contains('/')) {
            return null
        }
        return TargetFile(file = File(dir, fileName), dir = dir, kind = kind)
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
                        return CopyResult.Rejected(m("screen.zip.issue.23c52f2ec835", "p0" to (entryName)))
                    }
                    if (newTotalBytes > MAX_TOTAL_EXTRACTED_BYTES) {
                        return CopyResult.Rejected(m("screen.zip.issue.ffe70540707b"))
                    }
                    output.write(buffer, 0, read)
                }
            }
            CopyResult.Success(newTotalBytes)
        } catch (error: IOException) {
            CopyResult.Failure(m("screen.zip.issue.79c09b329485"))
        }
    }

    private fun isInsideDirectory(file: File, directory: File): Boolean {
        val basePath = directory.canonicalFile.path
        val filePath = file.canonicalFile.path
        return filePath == basePath || filePath.startsWith(basePath + File.separator)
    }

    private data class TargetFile(
        val file: File,
        val dir: File,
        val kind: IconFolder
    )

    private enum class IconFolder {
        SOCA,
        CUSTOM,
        ARASAAC
    }

    private sealed class CopyResult {
        data class Success(val totalExtractedBytes: Long) : CopyResult()
        data class Rejected(val reason: com.rehab2.settings.L10n.Message) : CopyResult()
        data class Failure(val reason: com.rehab2.settings.L10n.Message) : CopyResult()
    }
}
