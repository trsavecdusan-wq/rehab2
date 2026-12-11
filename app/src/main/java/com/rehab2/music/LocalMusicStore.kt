package com.rehab2.music

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class LocalMusicStore(private val context: Context) {
    fun getAllTracks(): List<LocalMusicTrack> {
        val file = getIndexFile()
        if (!file.exists() && !File(file.path+".bak").exists()) {
            return emptyList()
        }

        return run {
            val root = JSONObject(android.util.AtomicFile(file).openRead().bufferedReader(Charsets.UTF_8).use{it.readText()})
            val tracksArray = root.getJSONArray("tracks")
            buildList {
                for (index in 0 until tracksArray.length()) {
                    val item = tracksArray.getJSONObject(index)
                    require(item.getString("id").isNotBlank()&&item.getString("localPath").isNotBlank())
                    add(
                        LocalMusicTrack(
                            id = item.optString("id"),
                            displayName = item.optString("displayName"),
                            localFileName = item.optString("localFileName"),
                            localPath = item.optString("localPath"),
                            sourceDisplayName = item.optString("sourceDisplayName"),
                            sizeBytes = item.optLong("sizeBytes"),
                            mimeType = item.optString("mimeType"),
                            importedAt = item.optLong("importedAt")
                        )
                    )
                }
            }
        }
    }

    fun hasTrack(displayName: String, sizeBytes: Long): Boolean {
        return getAllTracks().any {
            it.displayName.equals(displayName, ignoreCase = true) && it.sizeBytes == sizeBytes
        }
    }

    fun addImportedTrack(track: LocalMusicTrack) {
        val tracks = getAllTracks().toMutableList()
        tracks += track
        writeTracks(tracks)
    }

    /** Index entries cannot point to arbitrary private files or remote URLs. Originals are read only. */
    fun resolveTrack(track:LocalMusicTrack):File {
        require(UUID.fromString(track.id).toString()==track.id)
        val file=File(track.localPath).canonicalFile
        val roots=(listOf(context.filesDir)+context.getExternalFilesDirs(null).filterNotNull()).map{File(it,"music/library").canonicalFile}
        require(roots.any{file.parentFile==it}&&file.name==track.localFileName&&file.isFile&&file.canRead())
        return file
    }

    fun createUniqueLibraryFile(displayName: String): File {
        val libraryDir = getLibraryDir()
        val sanitized = sanitizeFileName(displayName)
        val dotIndex = sanitized.lastIndexOf('.')
        val baseName = if (dotIndex > 0) sanitized.substring(0, dotIndex) else sanitized
        val extension = if (dotIndex > 0) sanitized.substring(dotIndex) else ""

        var counter = 0
        var candidate = File(libraryDir, sanitized)
        while (candidate.exists()) {
            counter += 1
            candidate = File(libraryDir, "${baseName}_$counter$extension")
        }
        return candidate
    }

    fun createTrack(
        displayName: String,
        localFileName: String,
        localPath: String,
        sourceDisplayName: String,
        sizeBytes: Long,
        mimeType: String
    ): LocalMusicTrack {
        return LocalMusicTrack(
            id = UUID.randomUUID().toString(),
            displayName = displayName,
            localFileName = localFileName,
            localPath = localPath,
            sourceDisplayName = sourceDisplayName,
            sizeBytes = sizeBytes,
            mimeType = mimeType,
            importedAt = System.currentTimeMillis()
        )
    }

    private fun writeTracks(tracks: List<LocalMusicTrack>) {
        val array = JSONArray()
        tracks.forEach { track ->
            array.put(
                JSONObject().apply {
                    put("id", track.id)
                    put("displayName", track.displayName)
                    put("localFileName", track.localFileName)
                    put("localPath", track.localPath)
                    put("sourceDisplayName", track.sourceDisplayName)
                    put("sizeBytes", track.sizeBytes)
                    put("mimeType", track.mimeType)
                    put("importedAt", track.importedAt)
                }
            )
        }

        val root = JSONObject().apply {
            put("tracks", array)
        }

        val file = getIndexFile()
        file.parentFile?.mkdirs()
        val atomic=android.util.AtomicFile(file)
        val output=atomic.startWrite()
        try {output.write(root.toString(2).toByteArray(Charsets.UTF_8));atomic.finishWrite(output)}
        catch(error:Exception){atomic.failWrite(output);throw error}
    }

    private fun getMusicBaseDir(): File {
        val externalDirs = context.getExternalFilesDirs(null)
        val removableDir = externalDirs.firstOrNull { dir ->
            dir != null && Environment.isExternalStorageRemovable(dir)
        }
        return (removableDir ?: context.filesDir).resolve("music")
    }

    private fun getLibraryDir(): File {
        return getMusicBaseDir().resolve("library").apply { mkdirs() }
    }

    private fun getIndexFile(): File {
        return getMusicBaseDir().resolve("index.json")
    }

    private fun sanitizeFileName(displayName: String): String {
        val cleaned = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return cleaned.ifBlank { "audio_file" }
    }
}
