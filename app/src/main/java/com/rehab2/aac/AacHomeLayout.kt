package com.rehab2.aac

import android.content.Context
import java.io.File

/** Versioned presentation overlay. Never rewrites patient items, links, pages or pictures. */
object AacHomeLayout {
    val ids = listOf("yes", "no", "thank_you", "understand", "dont_understand",
        "wc", "pain", "cold", "bad", "tired", "thirsty", "hungry", "hot", "good", "sleepy",
        "family_group", "friends_group", "wait", "slower", "faster", "need", "i_want",
        "correct_message", "lets_go", "angry")
    val labels get() = ids.map { com.rehab2.settings.L10n.text("content.home.$it.label", "sl") }
    val ukLabels get() = ids.map { com.rehab2.settings.L10n.text("content.home.$it.label", "uk") }
    private val speechIds = setOf("need", "i_want", "thirsty", "hungry", "sleepy")
    private fun key(context: Context) = "reviewed_home_824_" + AacPatientImages.store(context).currentPatientId()
    fun enabled(context: Context): Boolean = runCatching {
        AacGridV4.enabled(context) || context.getSharedPreferences("aac_home_layout", Context.MODE_PRIVATE).getBoolean(key(context), true)
    }.getOrDefault(false)
    fun setEnabled(context: Context, value: Boolean) {
        context.getSharedPreferences("aac_home_layout", Context.MODE_PRIVATE).edit().putBoolean(key(context), value).commit()
        initialize(context)
    }
    fun initialize(context: Context) {
        AacFixedTopRow.reviewedLayout = enabled(context)
    }
    fun backup(context: Context): Boolean = runCatching {
        val store = AacPatientImages.store(context)
        store.backupMigrationOnce(store.currentPatientId(), "home-824-presentation",
            AacStoragePaths.getAacItemsFile(context), AacStoragePaths.getPatientProfileFile(context),
            AacStoragePaths.getProfilesDataDir(context)?.let { File(it, "dom.json") },
            File(context.applicationInfo.dataDir, "shared_prefs/aac_patient_pages.xml"))
        true
    }.getOrDefault(false)

    fun additions(): List<AacItem> = listOf("faster", "correct_message", "lets_go").map(::extra)
    private fun extra(id: String): AacItem {
        fun texts(field: String) = com.rehab2.settings.L10n.supported().associateWith {
            com.rehab2.settings.L10n.text("content.starter.$id.$field", it)
        }
        val labels = texts("label"); val speech = texts("speech")
        return AacItem(id = id, labelSl = labels.getValue("sl"), imagePath = "system/home824_$id.png", actionType = "speak", targetPageId = "",
            speakTextSl = speech.getValue("sl"), speechText = speech.getValue("sl"), speakTextUk = speech["uk"], labelUk = labels["uk"],
            labelByLanguage = labels, speechTextByLanguage = speech,
            conceptId = id, sentenceRole = "quick", speaksImmediately = true, isRootItem = true)
    }

    fun catalog(context: Context, stored: Collection<AacItem>): List<AacItem> {
        if (!enabled(context)) return DevelopmentDrafts.merge(context, stored.toList())
        return DevelopmentDrafts.merge(context, AacGridV4.apply(context, (AacStarterContentV1.items() + stored).associateBy { it.id }.values.map { decorate(recoverLegacyLinks(it)) }))
    }
    private val approvedChildren by lazy { AacStarterContentV1.items().associate { it.id to it.children } }
    fun recoverLegacyLinks(item: AacItem): AacItem {
        val next = AacDailyTreeUpgrade.missingApprovedLinks(item.id, item.children, approvedChildren[item.id].orEmpty(),
            item.userEdited || item.locked || item.translationManualOverride || item.iconSource != IconSource.SYSTEM)
        return if (next == item.children) item else item.copy(children = next, opensSubicons = next.isNotEmpty())
    }
    fun decorate(item: AacItem): AacItem {
        val index = ids.indexOf(item.id)
        if (index < 0) return item
        val custom = item.userEdited || item.locked || item.translationManualOverride
        val labels = if (custom) emptyMap() else com.rehab2.settings.L10n.supported().associateWith {
            com.rehab2.settings.L10n.text("content.home.${item.id}.label", it)
        }
        val speech = if (custom) emptyMap() else com.rehab2.settings.L10n.supported()
            .filter { item.id in speechIds || (item.id == "understand" && it != "sl") }.associateWith {
                com.rehab2.settings.L10n.text("content.home.${item.id}.speech", it)
            }
        return item.copy(labelSl = labels["sl"] ?: item.labelSl, labelUk = labels["uk"] ?: item.labelUk,
            labelByLanguage = item.labelByLanguage + labels,
            speakTextSl = speech["sl"] ?: item.speakTextSl, speechText = speech["sl"] ?: item.speechText,
            speakTextUk = speech["uk"] ?: item.speakTextUk,
            speechTextByLanguage = item.speechTextByLanguage + speech,
            fixedTopRowPosition = (index + 1).takeIf { it <= 5 },
            conceptId = item.conceptId ?: item.id, isRootItem = true, isHiddenUntilParent = false)
    }
    fun ordered(catalog: Collection<AacItem>): List<AacItem> {
        val byId = catalog.associateBy { it.id }
        return ids.mapNotNull { byId[it]?.let(::decorate) }
    }
    /** Extra existing roots stay reachable on page two; no extra concepts enter page one. */
    fun homeItems(catalog: Collection<AacItem>): List<AacItem> = ordered(catalog) +
        catalog.filter { it.id !in ids && (it.isRootItem || it.id == "help" || it.placements.isNotEmpty()) }
            .distinctBy { it.id }

    fun systemImage(id: String): String? = when (id) {
        "faster", "correct_message", "lets_go", "understand", "hungry", "need" -> "system/home824_$id.png"
        else -> AacAuditedIcons.defaultPaths[id]
    }
}
