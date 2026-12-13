package com.rehab2.aac.ai

import com.rehab2.data.RecoverableFileStore
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** Shared recoverable writer; corruption never authorizes empty/factory replacement. */
internal class AiJsonStore @JvmOverloads constructor(
    private val file: File,
    private val replace: RecoverableFileStore.AtomicReplace = RecoverableFileStore.AtomicReplace { from, to ->
        android.system.Os.rename(from.absolutePath, to.absolutePath)
    }
) {
    companion object { val lock = Any(); const val MAX_BYTES = 8 * 1024 * 1024 }
    private val store = RecoverableFileStore(file, MAX_BYTES, { parse(it) }, replace)
    private var observed: ByteArray? = null
    private var loaded = false

    private fun parse(bytes: ByteArray): JSONArray {
        require(bytes.isNotEmpty() && bytes.size <= MAX_BYTES) { "AI storage limit exceeded" }
        val text = bytes.toString(Charsets.UTF_8)
        require(text.toByteArray(Charsets.UTF_8).contentEquals(bytes)) { "Invalid AI storage encoding" }
        val parser = JSONTokener(text)
        val rows = parser.nextValue()
        require(rows is JSONArray && parser.nextClean() == '\u0000') { "Invalid AI storage document" }
        require(rows.length() <= 10000 && (0 until rows.length()).all { rows.get(it) is JSONObject }) {
            "Invalid AI storage rows"
        }
        return rows
    }

    private fun recoverLegacy() {
        val backup = File(file.path + ".bak")
        if (!backup.exists()) return
        // Keep both versions if an old interrupted transaction left different documents.
        val previous = RecoverableFileStore(backup, MAX_BYTES, { parse(it) }, replace).read()
            ?: error("Legacy AI recovery required")
        val current = store.read()
        check(current == null || current.contentEquals(previous)) { "Legacy AI recovery required" }
        val retained = File(file.path + ".legacy-preserved")
        check(retained.canonicalFile == File(requireNotNull(retained.absoluteFile.parentFile).canonicalFile, retained.name)) {
            "Linked legacy AI storage rejected"
        }
        check(!retained.exists()) { "Legacy AI recovery review required" }
        if (current == null) store.commit(null, previous)
        // Restart before this rename is safe: the two documents are identical on retry.
        replace.replace(backup, retained)
    }

    fun read(): JSONArray = synchronized(lock) {
        loaded = false
        recoverLegacy()
        val bytes = store.read()
        val rows = bytes?.let(::parse) ?: JSONArray()
        observed = bytes
        loaded = true
        rows
    }

    fun write(rows: JSONArray) = synchronized(lock) {
        check(loaded) { "Read AI storage before editing" }
        val next = rows.toString().toByteArray(Charsets.UTF_8)
        store.commit(observed, next)
        observed = next
    }
}

internal fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
