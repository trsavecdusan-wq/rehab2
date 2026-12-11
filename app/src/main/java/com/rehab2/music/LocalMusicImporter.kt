package com.rehab2.music

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.FileOutputStream

class LocalMusicImporter(private val context: Context) {
    companion object {private val importLock=Any()}
    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(context, key, *arguments)
    data class ImportResult(
        val totalFound: Int,
        val importedTracks: List<String>,
        val skippedTracks: List<String>,
        val failedTracks: List<String>
    )

    private data class SourceAudioFile(
        val uri: Uri,
        val displayName: String,
        val sizeBytes: Long,
        val mimeType: String
    )

    private val supportedExtensions = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac")

    fun importFromTree(treeUri: Uri, onProgress: (String) -> Unit): ImportResult = synchronized(importLock) {
        val store = LocalMusicStore(context)
        onProgress(t("screen.system.3114e83683f6"))

        val foundFiles = mutableListOf<SourceAudioFile>()
        try {
            onProgress(t("screen.system.c455c7064313"))
            collectAudioFiles(treeUri, foundFiles)
        } catch (_: Exception) {
            onProgress(t("screen.system.1992c99a104e"))
        }

        onProgress(t("screen.system.4768bffcffa0", "p0" to (foundFiles.size).toString()))
        onProgress(t("screen.system.b5bf1dec3de9"))

        val imported = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        val failed = mutableListOf<String>()
        val newFiles = foundFiles.filterNot { store.hasTrack(it.displayName, it.sizeBytes) }

        newFiles.forEachIndexed { index, source ->
            try {
                onProgress(t("screen.system.52a8ddf0fc1b", "p0" to (index + 1).toString(), "p1" to (newFiles.size).toString()))
                val targetFile = store.createUniqueLibraryFile(source.displayName)
                context.contentResolver.openInputStream(source.uri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: throw IllegalStateException(t("screen.system.1992c99a104e"))

                val track = store.createTrack(
                    displayName = source.displayName,
                    localFileName = targetFile.name,
                    localPath = targetFile.absolutePath,
                    sourceDisplayName = source.displayName,
                    sizeBytes = source.sizeBytes,
                    mimeType = source.mimeType
                )
                store.addImportedTrack(track)
                imported += source.displayName
            } catch (_: Exception) {
                failed += source.displayName
            }
        }

        foundFiles.filter { store.hasTrack(it.displayName, it.sizeBytes) && it.displayName !in imported }
            .forEach { skipped += it.displayName }

        onProgress(t("screen.system.22837426a4c2"))
        ImportResult(
            totalFound = foundFiles.size,
            importedTracks = imported,
            skippedTracks = skipped,
            failedTracks = failed
        )
    }

    private fun collectAudioFiles(treeUri: Uri, results: MutableList<SourceAudioFile>) {
        val rootDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDocumentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocumentId)
        scanDocumentRecursively(rootDocumentUri, results)
    }

    private fun scanDocumentRecursively(documentUri: Uri, results: MutableList<SourceAudioFile>) {
        val documentId = DocumentsContract.getDocumentId(documentUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(documentUri, documentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)

            while (cursor.moveToNext()) {
                val childDocumentId = cursor.getString(idIndex)
                val displayName = cursor.getString(nameIndex) ?: continue
                val mimeType = cursor.getString(mimeIndex) ?: ""
                val sizeBytes = if (cursor.isNull(sizeIndex)) 0L else cursor.getLong(sizeIndex)
                val childUri = DocumentsContract.buildDocumentUriUsingTree(documentUri, childDocumentId)

                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    scanDocumentRecursively(childUri, results)
                } else if (isSupportedAudio(displayName, mimeType)) {
                    results += SourceAudioFile(
                        uri = childUri,
                        displayName = displayName,
                        sizeBytes = sizeBytes,
                        mimeType = mimeType
                    )
                }
            }
        }
    }

    private fun isSupportedAudio(displayName: String, mimeType: String): Boolean {
        if (mimeType.startsWith("audio/")) {
            return true
        }
        val extension = displayName.substringAfterLast('.', "").lowercase()
        return extension in supportedExtensions
    }
}
