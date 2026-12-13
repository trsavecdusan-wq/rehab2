package com.rehab2.aac

/** One runtime merge for the communicator and recovery preview. Preserves the existing legacy placement policy. */
object AacRuntimeCatalog {
        private const val CORE_V2_REPAIR_PREFS_NAME = "aac_core_v2_home_repair"
        private const val KEY_CORE_V2_HOME_REPAIR_DONE = "aac_core_v2_home_repair_done"
        private const val KEY_AAC_HOME_LAYOUT_VERSION = "aac_home_layout_version"
        private const val CORE_V2_HOME_LAYOUT_VERSION = "core_v2"
        private const val CORE_V2_HOME_PAGE_ID = "page_1"
        private val CORE_V2_FIXED_TOP_ROW_POSITIONS get() = AacFixedTopRow.positions
        private val CORE_V2_HOME_PAGE_POSITIONS = mapOf(
            "wc" to 6,
            "pain" to 7,
            "thirsty" to 8,
            "hungry" to 9,
            "tired" to 10,
            "i_want" to 11,
            "need" to 12,
            "people" to 13,
            "miss_someone" to 14,
            "call" to 15,
            "feeling" to 16,
            "place_group" to 17,
            "care" to 18,
            "health" to 19,
            "dont_want" to 20,
            "please" to 21,
            "wait" to 22,
            "repeat" to 23,
            "pogovor" to 24,
            "activity_group" to 25
        )
    fun merge(
        context: android.content.Context,
        fallbackItems: List<AacItem>,
        loadedItems: List<AacItem>
    ): List<AacItem> {
        val coreV2HomeLayoutActive = coreV2(context, loadedItems)
        val loadedById = loadedItems.associateBy { it.id }
        val fallbackIds = fallbackItems.map { it.id }.toSet()
        val mergedFallbackItems = fallbackItems.map { fallbackItem ->
            loadedById[fallbackItem.id]?.let { storedItem ->
                mergeMainAacFallbackItem(fallbackItem, storedItem, coreV2HomeLayoutActive)
            } ?: fallbackItem
        }
        val extraLoadedItems = loadedItems.filter { it.id !in fallbackIds }
            .map { it.copy(fixedTopRowPosition = AacFixedTopRow.positions[it.id]) }
        return mergedFallbackItems + extraLoadedItems
    }

    private fun mergeMainAacFallbackItem(
        fallbackItem: AacItem,
        storedItem: AacItem,
        coreV2HomeLayoutActive: Boolean
    ): AacItem {
        val mergedPlacements = when {
            storedItem.placements.isNotEmpty() -> if (coreV2HomeLayoutActive) {
                storedItem.placements.filter { placement ->
                    placement.pageId != CORE_V2_HOME_PAGE_ID ||
                        CORE_V2_HOME_PAGE_POSITIONS[fallbackItem.id] == placement.position5x5
                }
            } else {
                storedItem.placements
            }
            coreV2HomeLayoutActive -> emptyList()
            else -> fallbackItem.placements
        }
        return com.rehab2.aac.AacCatalogMerge.merge(fallbackItem, storedItem, mergedPlacements)
    }

    fun coreV2(context: android.content.Context, items: List<AacItem>): Boolean {
        return isCoreV2HomeRepairMarked(context) ||
            isCoreV2HomeLayout(items) ||
            isCoreV2DomProfileItemIds(context)
    }

    fun isCoreV2HomeRepairMarked(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences(CORE_V2_REPAIR_PREFS_NAME, android.content.Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_CORE_V2_HOME_REPAIR_DONE, false) ||
            prefs.getString(KEY_AAC_HOME_LAYOUT_VERSION, "").orEmpty() == CORE_V2_HOME_LAYOUT_VERSION
    }

    private fun isCoreV2HomeLayout(items: List<AacItem>): Boolean {
        val itemsById = items.associateBy { it.id }
        val fixedMatches = CORE_V2_FIXED_TOP_ROW_POSITIONS.all { (itemId, position) ->
            itemsById[itemId]?.fixedTopRowPosition == position
        }
        val pageMatches = CORE_V2_HOME_PAGE_POSITIONS.all { (itemId, position) ->
            itemsById[itemId]?.placements?.any { placement ->
                placement.pageId == CORE_V2_HOME_PAGE_ID && placement.position5x5 == position
            } == true
        }
        return fixedMatches && pageMatches
    }

    private fun isCoreV2DomProfileItemIds(context: android.content.Context): Boolean {
        val lockedIds = CORE_V2_FIXED_TOP_ROW_POSITIONS.keys.toList() + CORE_V2_HOME_PAGE_POSITIONS.keys.toList()
        return AacLocalJsonLoader.loadProfiles(context).any { profile ->
            profile.id == "dom" && profile.itemIds == lockedIds
        }
    }

    fun base(context: android.content.Context): List<AacItem> {
        val defaults = AacRuntimeDefaults.items()
        val stored = AacLocalJsonLoader.loadItems(context, defaults)
        return AacHomeLayout.baseCatalog(context, merge(context, defaults, stored))
    }
}
