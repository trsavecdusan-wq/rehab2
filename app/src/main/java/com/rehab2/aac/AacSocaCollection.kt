package com.rehab2.aac

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.rehab2.content.SocaCollectionStore
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import org.json.JSONObject

/** Local, immutable content library; never edits a patient's catalogue or image choices. Worker thread only. */
object AacSocaCollection {
    data class Imported(val id: String, val symbols: Int, val corrections: Int)
    private const val ARCHIVE_LIMIT = 128L * 1024 * 1024
    private const val JSON_LIMIT = 2 * 1024 * 1024
    // Android may return /data/user/0 or emulated-storage aliases. Resolve only the
    // framework-owned container; the store still rejects links below this boundary.
    private fun root(context: Context) = File(requireNotNull(context.getExternalFilesDir(null)).canonicalFile, "NovaRehab/ContentPacks/URI_SOCA")
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun readJson(file: File): JSONObject {
        check(file.isFile && file.length() in 1..JSON_LIMIT.toLong()) { "SOCA_INDEX_LIMIT" }
        return JSONObject(file.readText(Charsets.UTF_8))
    }

    fun importUri(context: Context, uri: Uri): Imported {
        val temporary = File.createTempFile("soca-transfer-", ".zip", context.cacheDir)
        try {
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(8192); var size = 0L
                    while (true) { val n = input.read(buffer); if (n < 0) break
                        size += n; check(size <= ARCHIVE_LIMIT) { "SOCA_ARCHIVE_LIMIT" }; output.write(buffer, 0, n)
                    }
                    output.fd.sync()
                }
            }
            return importFile(context, temporary)
        } finally { temporary.delete() } // Derived transfer only, never the source URI or stored collection.
    }

    fun importFile(context: Context, archive: File): Imported {
        check(archive.isFile && archive.length() in 1..ARCHIVE_LIMIT) { "SOCA_ARCHIVE_LIMIT" }
        val expected = ZipFile(archive).use { zip ->
            check(zip.size() in 3..828) { "SOCA_ENTRY_LIMIT" }
            val entry = requireNotNull(zip.getEntry("manifest.json")) { "SOCA_MANIFEST_MISSING" }
            check(!entry.isDirectory && entry.size in 1..JSON_LIMIT.toLong()) { "SOCA_MANIFEST_LIMIT" }
            val bytes = zip.getInputStream(entry).use { input ->
                val data = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192)
                while (true) { val n = input.read(buffer); if (n < 0) break
                    check(data.size() + n <= JSON_LIMIT) { "SOCA_MANIFEST_LIMIT" }; data.write(buffer, 0, n)
                }; data.toByteArray()
            }
            val manifest = JSONObject(bytes.toString(Charsets.UTF_8)); check(manifest.getInt("schema") == 1)
            val files = manifest.getJSONObject("files"); check(files.length() in 2..827 && !files.has("manifest.json"))
            files.keys().asSequence().associateWith { files.getString(it) }.toMutableMap().apply { put("manifest.json", sha(bytes)) }
        }
        val stored = archive.inputStream().use { input ->
            SocaCollectionStore.importCollection(input, root(context), expected) { directory -> validate(directory, expected) }
        }
        val symbols = readJson(File(stored, "catalog.json")).getJSONArray("symbols")
        return Imported(stored.name, symbols.length(), (0 until symbols.length()).count { symbols.getJSONObject(it).has("corrected_path") })
    }

    private fun validate(directory: File, expected: Map<String, String>) {
        val catalog = readJson(File(directory, "catalog.json"))
        check(catalog.getInt("schema") == 1 && catalog.getString("collection") == "URI_SOCA" &&
            catalog.getString("activation") == "PREVIEW_ONLY") { "SOCA_NOT_PREVIEW" }
        val items = catalog.getJSONArray("symbols"); check(items.length() in 1..413)
        val ids = HashSet<String>(); val paths = hashSetOf("catalog.json", "manifest.json")
        for (i in 0 until items.length()) {
            val row = items.getJSONObject(i); val id = row.getString("id")
            check(id.matches(Regex("soca_[a-z0-9_]+")) && ids.add(id)) { "SOCA_DUPLICATE_ID" }
            check(row.isNull("target_concept_id") && row.getString("activation") == "PREVIEW_ONLY" &&
                row.getString("semantic_acceptance") == "PENDING") { "SOCA_UNREVIEWED_BINDING" }
            for (field in listOf("labels", "speech")) for (language in listOf("sl", "uk"))
                check(row.getJSONObject(field).getString(language).let { it.isNotBlank() && it.length <= 500 }) { "SOCA_TEXT_INVALID" }
            for ((field, folder) in listOf("original_path" to "Original", "corrected_path" to "Corrected")) {
                if (field == "corrected_path" && !row.has(field)) continue
                val path = row.getString(field); check(path == "$folder/$id.png" && paths.add(path) && path in expected)
                check(row.getString(if (field == "original_path") "original_sha256" else "corrected_sha256") == expected[path])
                if (field == "corrected_path") check(row.getString("image_acceptance") == "CORRECTED_OUTLINE_REVIEWED")
                val file = File(directory, path)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                check(bounds.outMimeType == "image/png" && bounds.outWidth in 1..1024 && bounds.outHeight in 1..1024) { "SOCA_IMAGE_BOUNDS" }
                val bitmap = requireNotNull(BitmapFactory.decodeFile(file.path)) { "SOCA_IMAGE_DECODE" }; bitmap.recycle()
            }
        }
        check(paths == expected.keys) { "SOCA_UNINDEXED_FILE" }
        for (i in 0 until items.length()) {
            val alternate = items.getJSONObject(i).optString("alternate_of")
            check(alternate.isEmpty() || (alternate in ids && alternate != items.getJSONObject(i).getString("id")))
        }
    }
}
