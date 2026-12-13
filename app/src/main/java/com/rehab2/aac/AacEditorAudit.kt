package com.rehab2.aac

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object AacEditorAudit {
    data class Report(val problems: List<Problem>, val storedCount: Int,
        val inspectedCount: Int, val personalCount: Int?)
    data class Problem(
        val itemId: String,
        val labelSl: String,
        val problem: String,
        val suggestion: String
    )

    fun run(context: Context, language: String = com.rehab2.settings.L10n.ui(context)): List<Problem> =
        report(context, language).problems

    fun report(context: Context, language: String = com.rehab2.settings.L10n.ui(context)): Report {
        fun t(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args).render(context)
        val rawItems = AacEditorStorage.rawItemsForAudit(context)
        val items = itemObjects(rawItems)
        val itemIds = items.map { it.optString("id").trim() }
        val existingIds = itemIds.filter { it.isNotBlank() }.toSet()
        val duplicateIds = itemIds.filter { it.isNotBlank() }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        // Diagnose what the communicator actually exposes, including approved recovery.
        // Raw records above remain the source for schema/content diagnostics; never save this overlay.
        val catalogue = AacLegacyRouteRecovery.apply(context, AacRuntimeCatalog.base(context))
        val reachableIds = AacCatalogGraph.reachable(catalogue)
        val rendered = catalogue.associateBy { it.id }
        val imageIssues = rendered.mapValues { AacImageAudit.inspect(context, it.value) }
        val personalBindings = runCatching {
            val store = AacPatientImages.store(context)
            store.imageBindings(store.currentPatientId())
        }

        val problems = buildList {
            items.forEach { item ->
                val itemId = item.optString("id").trim()
                val label = item.optJSONObject("labelByLanguage")?.optString(language).orEmpty().ifBlank {
                    when (language) { "sl" -> item.optString("labelSl"); "uk" -> item.optString("labelUk"); "en" -> item.optString("labelEn"); else -> "" }
                }.trim()
                val speech = item.optJSONObject("speechTextByLanguage")?.optString(language).orEmpty().ifBlank {
                    when (language) { "sl" -> item.optString("speakTextSl").ifBlank { item.optString("speechText") }; "uk" -> item.optString("speakTextUk"); "en" -> item.optString("speechTextEn"); else -> "" }
                }.trim()
                val imagePath = item.optString("imagePath").trim()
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
                }
                imageIssues[itemId]?.forEach { issue ->
                        add(Problem(itemId, label, "[${issue.name}] " + t("aac.audit.${issue.name}"), t("aac.audit.preserveSource")))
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
            // Include generated/presentation records and bindings not present in the
            // old JSON; never silently skip a private original outside the first page.
            imageIssues.filterKeys { it !in existingIds }.forEach { (id, issues) ->
                issues.forEach { issue -> add(Problem(id, "", "[${issue.name}] " +
                    t("aac.audit.${issue.name}"), t("aac.audit.preserveSource"))) }
            }
            personalBindings.onSuccess { bindings ->
                bindings.filterKeys { it !in rendered }.forEach { (id, file) ->
                    if (!AacImageAudit.readable(file)) add(Problem(id, "",
                        "[IMAGE_UNREADABLE] " + t("aac.audit.IMAGE_UNREADABLE"), t("aac.audit.preserveSource")))
                }
            }.onFailure {
                add(Problem("", "", "[PERSONAL_INDEX_UNAVAILABLE] " + t("aac.audit.privateIndex"),
                    t("aac.audit.preserveSource")))
            }
        }
        return Report(problems, items.size, rendered.size, personalBindings.getOrNull()?.size)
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
