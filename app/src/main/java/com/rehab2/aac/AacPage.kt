package com.rehab2.aac

import com.rehab2.settings.L10n

data class AacPage @JvmOverloads constructor(
    val pageId: String,
    val title: String,
    val items: List<AacItem>,
    val titleByLanguage: Map<String, String> = emptyMap(),
    val factoryTitleKey: String? = null
) {
    fun titleFor(language: String): String {
        val selected = AacLanguageResolver.normalize(language)
        titleByLanguage[selected]?.takeIf { it.isNotBlank() }?.let { return it }
        if(factoryTitleKey != null && selected in L10n.supported()) return L10n.text(factoryTitleKey, selected)
        return title // An original page name is not silently translated.
    }
}
