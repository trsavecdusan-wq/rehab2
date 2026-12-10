package com.rehab2.aac

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object AacUsageStats {
    private const val USAGE_STATS_FILE = "NovaRehab/data/aac_usage_stats.json"
    private const val PREFS_FILE = "rehab2_prefs"
    const val PREF_CORRECTION_BACK_COUNT = "aac_correction_back_count"
    const val PREF_CORRECTION_LAST_AT = "aac_correction_last_at"
    const val PREF_AUTO_RETURN_AFTER_PARTIAL_COUNT = "aac_auto_return_after_partial_count"
    const val PREF_AUTO_RETURN_AFTER_PARTIAL_LAST_AT = "aac_auto_return_after_partial_last_at"
    private const val MIN_TOP_SUGGESTION_USE_COUNT = 5

    data class Entry(
        val itemId: String,
        val useCount: Int,
        val lastUsedAt: Long
    )

    fun recordUse(context: Context, itemId: String, now: Long = System.currentTimeMillis()): Boolean {
        if (!com.rehab2.aac.ai.AacObservation.isEnabled(context)) return false
        val safeItemId = itemId.trim()
        if (safeItemId.isEmpty()) {
            return false
        }
        val file = usageStatsFile(context) ?: return false
        val entries = loadEntries(file).toMutableMap()
        val existing = entries[safeItemId]
        entries[safeItemId] = Entry(
            itemId = safeItemId,
            useCount = ((existing?.useCount ?: 0) + 1).coerceAtLeast(1),
            lastUsedAt = now.coerceAtLeast(existing?.lastUsedAt ?: 0L)
        )
        return writeEntries(file, entries.values)
    }

    fun sortByUsage(context: Context, items: List<AacItem>): List<AacItem> {
        if (items.size < 2) {
            return items
        }
        val file = usageStatsFile(context) ?: return items
        val entries = loadEntries(file)
        if (entries.isEmpty()) {
            return items
        }
        val ranked = items.filter { it.id !in AacFixedTopRow.protectedIds }.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<AacItem>> { indexed ->
                    entries[indexed.value.id]?.useCount ?: 0
                }.thenByDescending { indexed ->
                    entries[indexed.value.id]?.lastUsedAt ?: 0L
                }.thenBy { indexed ->
                    indexed.index
                }
            )
            .map { indexed -> indexed.value }
            .iterator()
        return items.map { if (it.id in AacFixedTopRow.protectedIds) it else ranked.next() }
    }

    fun topSuggestion(context: Context, itemIds: List<String>): String? {
        if (itemIds.isEmpty()) {
            return null
        }
        val entries = load(context)
        if (entries.isEmpty()) {
            return null
        }
        return itemIds.asSequence()
            .filter { it !in AacFixedTopRow.protectedIds }
            .mapNotNull { itemId ->
                val entry = entries[itemId] ?: return@mapNotNull null
                if (entry.useCount >= MIN_TOP_SUGGESTION_USE_COUNT) entry else null
            }
            .maxWithOrNull(
                compareBy<Entry> { entry -> entry.useCount }
                    .thenBy { entry -> entry.lastUsedAt }
            )
            ?.itemId
    }

    fun load(context: Context): Map<String, Entry> {
        val file = usageStatsFile(context) ?: return emptyMap()
        return loadEntries(file)
    }

    fun recordBackCorrection(context: Context, now: Long = System.currentTimeMillis()) {
        if (!com.rehab2.aac.ai.AacObservation.isEnabled(context)) return
        val prefs = preferences(context)
        val currentCount = prefs.getLong(PREF_CORRECTION_BACK_COUNT, 0L).coerceAtLeast(0L)
        prefs.edit()
            .putLong(PREF_CORRECTION_BACK_COUNT, currentCount + 1L)
            .putLong(PREF_CORRECTION_LAST_AT, now)
            .apply()
    }

    fun backCorrectionCount(context: Context): Long {
        return preferences(context)
            .getLong(PREF_CORRECTION_BACK_COUNT, 0L)
            .coerceAtLeast(0L)
    }

    fun recordAutoReturnAfterPartial(context: Context, now: Long = System.currentTimeMillis()) {
        if (!com.rehab2.aac.ai.AacObservation.isEnabled(context)) return
        val prefs = preferences(context)
        val currentCount = prefs.getLong(PREF_AUTO_RETURN_AFTER_PARTIAL_COUNT, 0L).coerceAtLeast(0L)
        prefs.edit()
            .putLong(PREF_AUTO_RETURN_AFTER_PARTIAL_COUNT, currentCount + 1L)
            .putLong(PREF_AUTO_RETURN_AFTER_PARTIAL_LAST_AT, now)
            .apply()
    }

    fun autoReturnAfterPartialCount(context: Context): Long {
        return preferences(context)
            .getLong(PREF_AUTO_RETURN_AFTER_PARTIAL_COUNT, 0L)
            .coerceAtLeast(0L)
    }

    private fun preferences(context: Context): android.content.SharedPreferences {
        val store = AacPatientImages.store(context)
        val owner = store.currentPatientId()
        return context.getSharedPreferences(if(store.ownsLegacyImages(owner)) PREFS_FILE else "aac_usage_$owner", Context.MODE_PRIVATE)
    }

    private fun usageStatsFile(context: Context): File? {
        val store = AacPatientImages.store(context)
        val owner = store.currentPatientId()
        if (!store.ownsLegacyImages(owner)) return File(context.noBackupFilesDir, "aac-patients/$owner/aac_usage_stats.json")
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, USAGE_STATS_FILE)
    }

    private fun loadEntries(file: File): Map<String, Entry> {
        return try {
            if (!file.exists()) {
                return emptyMap()
            }
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val itemsArray = root.optJSONArray("items") ?: JSONArray()
            val entries = mutableMapOf<String, Entry>()
            for (index in 0 until itemsArray.length()) {
                val itemObject = itemsArray.optJSONObject(index) ?: continue
                val itemId = itemObject.optString("itemId").trim()
                if (itemId.isEmpty()) {
                    continue
                }
                entries[itemId] = Entry(
                    itemId = itemId,
                    useCount = itemObject.optInt("useCount", 0).coerceAtLeast(0),
                    lastUsedAt = itemObject.optLong("lastUsedAt", 0L).coerceAtLeast(0L)
                )
            }
            entries
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun writeEntries(file: File, entries: Collection<Entry>): Boolean {
        return try {
            file.parentFile?.let { parent ->
                if (!parent.exists() && !parent.mkdirs()) {
                    return false
                }
            }
            val itemsArray = JSONArray()
            entries.sortedBy { entry -> entry.itemId }.forEach { entry ->
                itemsArray.put(
                    JSONObject()
                        .put("itemId", entry.itemId)
                        .put("useCount", entry.useCount.coerceAtLeast(0))
                        .put("lastUsedAt", entry.lastUsedAt.coerceAtLeast(0L))
                )
            }
            val root = JSONObject().put("items", itemsArray)
            file.writeText(root.toString(2), Charsets.UTF_8)
            true
        } catch (_: Exception) {
            false
        }
    }
}
