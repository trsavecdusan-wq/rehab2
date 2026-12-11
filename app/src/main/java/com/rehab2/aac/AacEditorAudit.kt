package com.rehab2.aac

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object AacEditorAudit {
    data class Problem(
        val itemId: String,
        val labelSl: String,
        val problem: String,
        val suggestion: String
    )

    fun run(context: Context, language: String = com.rehab2.settings.L10n.ui(context)): List<Problem> {
        fun t(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args).render(context)
        val rawItems = AacEditorStorage.rawItemsForAudit(context)
        val items = itemObjects(rawItems)
        val itemIds = items.map { it.optString("id").trim() }
        val existingIds = itemIds.filter { it.isNotBlank() }.toSet()
        val duplicateIds = itemIds.filter { it.isNotBlank() }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        val childrenById = items.associate { item ->
            item.optString("id").trim() to stringList(item.optJSONArray("children"))
        }
        val reachableIds = reachableFromPageOne(items, childrenById)

        return buildList {
            items.forEach { item ->
                val itemId = item.optString("id").trim()
                val label = item.optJSONObject("labelByLanguage")?.optString(language).orEmpty().ifBlank {
                    when (language) { "sl" -> item.optString("labelSl"); "uk" -> item.optString("labelUk"); "en" -> item.optString("labelEn"); else -> "" }
                }.trim()
                val speech = item.optJSONObject("speechTextByLanguage")?.optString(language).orEmpty().ifBlank {
                    when (language) { "sl" -> item.optString("speakTextSl").ifBlank { item.optString("speechText") }; "uk" -> item.optString("speakTextUk"); "en" -> item.optString("speechTextEn"); else -> "" }
                }.trim()
                val imagePath = item.optString("imagePath").trim()
                val iconSource = parseIconSource(item.optString("iconSource"))
                val children = stringList(item.optJSONArray("children"))

                if (itemId.isBlank()) {
                    add(Problem("", label, t("screen.editor.c92557fb7aff"), t("screen.editor.1aad98de7633")))
                }
                if (itemId in duplicateIds) {
                    add(Problem(itemId, label, t("screen.editor.29577a7a4d29"), t("screen.editor.6818b46556a1")))
                }
                if (label.isBlank()) {
                    add(Problem(itemId, label, t("screen.editor.6fb45a26a354"), t("screen.editor.a27435dead1f")))
                }
                if (speech.isBlank()) {
                    add(Problem(itemId, label, t("screen.editor.3d55c6f5c0ce"), t("screen.editor.3f1bc3067775")))
                }
                if (imagePath.isBlank()) {
                    add(Problem(itemId, label, t("screen.editor.3c12522d4f31"), t("screen.editor.1168f7e54efd")))
                } else {
                    val imageFile = AacStoragePaths.resolveIconFile(context, imagePath, iconSource)
                    if (imageFile?.isFile != true) {
                        add(Problem(itemId, label, t("screen.editor.540c19712c85"), t("screen.editor.cbf34cb1d92b")))
                    }
                }
                children.forEach { childId ->
                    if (childId !in existingIds) {
                        add(Problem(itemId, label, t("screen.editor.923e7d589ccc", "p0" to (childId)), t("screen.editor.90fa8c37bfc6")))
                    }
                }
                if (item.optBoolean("hidden", false)) {
                    add(Problem(itemId, label, t("screen.editor.e216862de528"), t("screen.editor.8587eac90770")))
                }
                if (itemId.isNotBlank() && itemId !in reachableIds && item.optInt("fixedTopRowPosition", 0) !in 1..5) {
                    add(Problem(itemId, label, t("screen.editor.60e7d6678f14"), t("screen.editor.f61fec51d388")))
                }
            }
        }
    }

    fun format(context: Context, problems: List<Problem>): String {
        fun t(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args).render(context)
        if (problems.isEmpty()) return t("screen.editor.04244eab3921")
        return problems.joinToString("\n\n") { problem ->
            buildString {
                appendLine(problem.itemId.ifBlank { t("screen.editor.fc72f8a3d7dc") })
                appendLine(problem.labelSl.ifBlank { t("screen.editor.a927521729f2") })
                appendLine(problem.problem)
                append(t("screen.editor.7b5bbfb7fb23", "p0" to (problem.suggestion)))
            }
        }
    }

    private fun reachableFromPageOne(
        items: List<JSONObject>,
        childrenById: Map<String, List<String>>
    ): Set<String> {
        val roots = items
            .filter { item -> item.optInt("fixedTopRowPosition", 0) in 1..5 || hasPageOnePlacement(item) }
            .mapNotNull { it.optString("id").trim().takeIf(String::isNotBlank) }
        val reachable = linkedSetOf<String>()
        val pending = ArrayDeque<String>()
        roots.forEach { pending.add(it) }
        while (pending.isNotEmpty()) {
            val id = pending.removeFirst()
            if (!reachable.add(id)) continue
            childrenById[id].orEmpty().forEach { childId ->
                if (childId !in reachable) pending.add(childId)
            }
        }
        return reachable
    }

    private fun hasPageOnePlacement(item: JSONObject): Boolean {
        val placements = item.optJSONArray("placements") ?: return false
        for (index in 0 until placements.length()) {
            val placement = placements.optJSONObject(index) ?: continue
            if (placement.optString("pageId") == "page_1") return true
        }
        return false
    }

    private fun parseIconSource(value: String): IconSource {
        return runCatching { IconSource.valueOf(value.ifBlank { IconSource.SYSTEM.name }) }.getOrDefault(IconSource.SYSTEM)
    }

    private fun itemObjects(array: JSONArray): List<JSONObject> {
        return buildList {
            for (index in 0 until array.length()) {
                array.optJSONObject(index)?.let(::add)
            }
        }
    }

    private fun stringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                array.optString(index).trim().takeIf(String::isNotBlank)?.let(::add)
            }
        }
    }
}
