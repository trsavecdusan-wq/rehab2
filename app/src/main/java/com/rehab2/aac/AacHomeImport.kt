package com.rehab2.aac

import com.rehab2.data.RecoverableFileStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Hold the two fixed names until the last archive entry has passed its bounds.
 * Never adopt a destination supplied by an archive or replace an existing file. */
internal class AacHomeImport(private val directory: File) {
    private val items = File(directory,"aac_items.json")
    private val dom = File(directory,"profiles/dom.json")
    private var catalogue: ByteArray? = null
    private var profile: ByteArray? = null

    fun stage(name: String, pending: File): Boolean {
        val primary = "data/aac_items.json"
        val secondary = "data/profiles/dom.json"
        if (!name.equals(primary,true) && !name.equals(secondary,true)) return false
        require(name == primary || name == secondary)
        require(pending.length() in 1L..16L*1024*1024)
        val bytes = pending.readBytes()
        AacDocumentStore.validate(bytes,name == primary)
        if (name == primary) { check(catalogue == null); catalogue = bytes }
        else { check(profile == null); profile = bytes }
        return true
    }

    private fun validateLinks(tree: ByteArray, settings: ByteArray) {
        val text = tree.toString(Charsets.UTF_8)
        val rows = if (text.trimStart().startsWith("[")) JSONArray(text) else JSONObject(text).getJSONArray("items")
        val ids = (0 until rows.length()).mapTo(hashSetOf()) { rows.getJSONObject(it).getString("id").trim() }
        val root = JSONObject(settings.toString(Charsets.UTF_8))
        val home = if (root.optString("id").trim() == "dom") root else {
            val candidates = root.getJSONArray("profiles")
            (0 until candidates.length()).map { candidates.getJSONObject(it) }.single { it.optString("id").trim() == "dom" }
        }
        if (home.has("itemIds")) {
            val links = home.getJSONArray("itemIds")
            for (i in 0 until links.length()) require((links.get(i) as String).trim() in ids)
        }
    }

    fun publish() {
        if (catalogue == null && profile == null) return
        RecoverableFileStore.atomic {
            val tree = AacDocumentStore.store(items)
            val layout = AacDocumentStore.store(dom,false)
            val previousTree = tree.readWithLegacyBackup()
            val previousLayout = layout.readWithLegacyBackup()
            check(previousTree == null || catalogue == null)
            check(previousLayout == null || profile == null)
            val nextTree = requireNotNull(catalogue ?: previousTree)
            val nextLayout = profile ?: previousLayout
            if (nextLayout == null) tree.commit(null,nextTree)
            else {
                validateLinks(nextTree,nextLayout)
                AacHomeTransaction.commit(items,dom,previousTree,previousLayout,nextTree,nextLayout)
            }
        }
    }
}
