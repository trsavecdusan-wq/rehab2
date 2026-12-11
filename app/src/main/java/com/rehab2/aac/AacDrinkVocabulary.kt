package com.rehab2.aac

import com.rehab2.settings.L10n
import java.util.Locale

/** Compatibility rendering for short factory drink captions, using the shared language packs. */
object AacDrinkVocabulary {
    private val priority = listOf("cold_water", "warm_water", "sparkling_water", "still_water",
        "water", "tea", "juice", "coffee", "milk", "lemonade")

    fun sentence(captions: List<String>, language: String): String? = resolve(captions, language, "sentence")
    fun tile(caption: String, language: String): String? = resolve(listOf(caption), language, "tile")

    private fun resolve(captions: List<String>, language: String, field: String): String? {
        val selected = AacLanguageResolver.normalize(language)
        if (selected !in L10n.supported()) return null
        val values = captions.map { it.trim().uppercase(Locale.ROOT) }.toSet()
        val id = priority.firstOrNull {
            L10n.text("content.drink.$it.label", selected).uppercase(Locale.ROOT) in values
        } ?: return null
        return L10n.text("content.drink.$id.$field", selected)
    }
}
