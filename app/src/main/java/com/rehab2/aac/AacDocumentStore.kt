package com.rehab2.aac

import com.rehab2.data.RecoverableFileStore
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** Shared guarded JSON writes. Personal fields are kept as supplied; no fallback is persisted. */
internal object AacDocumentStore {
    private const val LIMIT = 16 * 1024 * 1024
    fun store(file: File, catalogue: Boolean = true):RecoverableFileStore {
        return RecoverableFileStore.guarded(file, LIMIT,
            { bytes -> validate(bytes, catalogue) },
            { source, target -> com.rehab2.data.PlatformAtomicFiles.replace(source, target) },
            { AacHomeTransaction.recover(file) })
    }
    internal fun rawStore(file: File, catalogue: Boolean = true) = RecoverableFileStore(file, LIMIT,
        { bytes -> validate(bytes, catalogue) },
        { source, target -> com.rehab2.data.PlatformAtomicFiles.replace(source, target) })

    fun validate(bytes: ByteArray, catalogue: Boolean = true) {
        val text = bytes.toString(Charsets.UTF_8)
        check(text.toByteArray(Charsets.UTF_8).contentEquals(bytes)) { "Invalid document encoding" }
        check('\u0000' !in text) { "Invalid document terminator" }
        val parser = JSONTokener(text)
        val value = parser.nextValue()
        check(parser.nextClean() == '\u0000') { "Trailing document content" }
        if (!catalogue) { check(value is JSONObject); return }
        val items = when (value) {
            is JSONArray -> value
            is JSONObject -> value.getJSONArray("items")
            else -> error("Missing catalogue")
        }
        check(items.length() > 0) { "Empty catalogue requires recovery" }
        val ids = HashSet<String>()
        for (i in 0 until items.length()) {
            val id = items.getJSONObject(i).getString("id").trim()
            check(id.isNotEmpty() && ids.add(id)) { "Invalid catalogue IDs" }
        }
    }
}
