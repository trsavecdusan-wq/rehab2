package com.rehab2.aac

import java.io.File
import org.json.JSONObject

/** Full validated snapshot for saving. A failed preview never means "start empty". */
internal class AacCatalogueEdit(file: File) {
    private val store = AacDocumentStore.store(file)
    private val source = store.readWithLegacyBackup()
    val text = source?.toString(Charsets.UTF_8)

    fun commit(output: String) {
        store.commit(source, output.toByteArray(Charsets.UTF_8))
    }

    companion object {
        // A form can be open while a translation or another editor changes this item.
        fun checkTarget(id: String, current: JSONObject?, loaded: String?) {
            val original = loaded?.let { JSONObject(it) }
            if (current == null) {
                check(original?.optString("id")?.trim() != id)
            } else {
                check(current.optString("id").trim() == id && loaded == current.toString())
            }
        }
    }
}
