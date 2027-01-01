package com.rehab2.aac

import com.rehab2.data.ReviewedCatalog
import org.json.JSONObject

/** Read-only projection of an authenticated review-v1 layout. No catalogue writer or network budget. */
internal object AacV10Preview {
    enum class Decision { NEW_OPTION, IMAGE_OPTION, KEEP_PERSONAL, HOLD_RIGHTS, HOLD_QUALITY }
    class Option(val id: String, val target: String, val group: String, val place: AacPlacement,
        val image: String, val sha256: String, val labelSl: String, val labelUk: String,
        val speakTextSl: String, val speakTextUk: String, val decision: Decision)

    // The caller supplies independent evidence for the current profile, never flags from the package.
    fun read(cache: ReviewedCatalog, active: List<AacItem>, personal: Set<String>,
             licensed: Set<String>, quality: Set<String>): List<Option>? {
        var result: List<Option>? = null
        val check = object : ReviewedCatalog.LayoutCheck {
            override fun verify(layout: ByteArray, resources: Map<String,String>) = error("Missing digests")
            override fun verified(layout: ByteArray, resources: Map<String,String>, hashes: Map<String,String>) {
                AacTransferReview.verify(layout, resources)
                val root = JSONObject(String(layout, Charsets.UTF_8))
                require(root.get("contentVersion") == 10)
                result = compare(root, hashes, active, personal, licensed, quality)
            }
        }
        if (!cache.stage(0, check) { kind, head, length ->
                require(AacTransferReview.matches(kind, head, length))
            }) return null
        return checkNotNull(result)
    }

    private fun JSONObject.text(name: String): String {
        val value = get(name)
        require(value is String && value.isNotBlank() && value.length <= 512 && value.none { it.isISOControl() })
        return value
    }

    private fun compare(root: JSONObject, hashes: Map<String,String>, active: List<AacItem>,
                        personal: Set<String>, licensed: Set<String>, quality: Set<String>): List<Option> {
        val byId = active.associateBy { it.id }
        require(byId.size == active.size && byId.keys.containsAll(AacHomeLayout.ids))
        val meanings = active.flatMap { item ->
            listOfNotNull(item.meaningId, item.conceptId).map { it.trim() }.distinct().map { it to item }
        }.groupBy({ it.first }, { it.second })
        val slots = mutableMapOf<AacPlacement,String>()
        active.forEach { item -> item.placements.forEach { slot ->
            require(slots.put(slot,item.id).let { it == null || it == item.id })
        } }
        val targets = hashSetOf<String>()
        val proposed = hashSetOf<String>()
        val rows = root.getJSONArray("items")
        val options = mutableListOf<Option>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            if (!row.has("preview")) continue
            require(row.get("preview") == true && !row.has("imagePath"))
            val id = row.text("id")
            val meaning = row.text("meaningId")
            require(meaning == meaning.trim() && proposed.add(meaning))
            val matches = meanings[meaning].orEmpty()
            val old = byId[id] ?: matches.singleOrNull()
            if (old != null && !old.meaningId.isNullOrBlank()) require(old.meaningId.trim() == meaning)
            if (old != null && old.meaningId.isNullOrBlank() && !old.conceptId.isNullOrBlank())
                require(old.conceptId.trim() == meaning)
            require(matches.isEmpty() || (matches.size == 1 && matches.first() === old))
            val target = old?.id ?: id
            require(id !in AacHomeLayout.ids || id == target)
            require(targets.add(target))
            val media = row.getJSONObject("media")
            require(media.get("personal") == false)
            val image = media.text("image")
            val sha = hashes.getValue(image)
            require(row.text("imageSha256") == sha)
            val parents = row.getJSONArray("visibleUnderIds")
            val positions = row.getJSONArray("placements")
            require(parents.length() == 1 && positions.length() == 1)
            val group = parents.getString(0)
            require(group in byId && group != target)
            val p = positions.getJSONObject(0)
            val place = AacPlacement(p.text("pageId"),p.getInt("position5x5"))
            if (place.pageId == "page_1" || place.position5x5 <= 5)
                require(target == AacHomeLayout.ids[place.position5x5 - 1])
            require(slots[place].let { it == null || it == target })
            val decision = when {
                target in personal || id in personal || (old != null && (old.locked || old.protectedPlacement || old.userEdited || old.translationManualOverride ||
                    old.iconSource !in setOf(IconSource.SYSTEM, IconSource.SOCA, IconSource.ARASAAC))) -> Decision.KEEP_PERSONAL
                sha !in licensed -> Decision.HOLD_RIGHTS
                sha !in quality -> Decision.HOLD_QUALITY
                old != null -> Decision.IMAGE_OPTION
                else -> Decision.NEW_OPTION
            }
            options.add(Option(id,target,group,place,image,sha,row.text("labelSl"),row.text("labelUk"),
                row.text("speakTextSl"),row.text("speakTextUk"),decision))
        }
        require(options.isNotEmpty())
        return options
    }
}
