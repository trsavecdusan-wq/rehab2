package com.rehab2.aac

object AacWcV1SentenceBuilder {
    private fun t(key:String,language:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.text(key,language,*args)
    fun buildSentence(items:List<AacItem>):String=buildSentence(items,"sl")

    private val WC_V1_IDS = setOf(
        "wc_wet",
        "wc_dirty",
        "wc_wet_and_dirty",
        "wc_diaper_change",
        "wc_burning",
        "wc_pain",
        "wc_itching",
        "wc_blood",
        "wc_please",
        "wc_now",
        "wc_very_urgent",
        "wc_call_nurse"
    )

    fun canBuild(items: List<AacItem>): Boolean {
        return items.any { item -> item.id in WC_V1_IDS }
    }

    fun buildSentence(items: List<AacItem>,language:String): String {
        if(language !in com.rehab2.settings.L10n.supported())return ""
        val ids = items.map { item -> item.id }.toSet()
        if (ids.isEmpty()) return ""

        val parts = mutableListOf<String>()
        val polite = "wc_please" in ids
        val now = "wc_now" in ids
        val veryUrgent = "wc_very_urgent" in ids
        val hasAction = "wc_diaper_change" in ids
        val state = when {
            "wc_wet_and_dirty" in ids -> t("content.composition.669cc1bc49c9",language)
            "wc_wet" in ids -> t("content.composition.e4f4d7d0aad8",language)
            "wc_dirty" in ids -> t("content.composition.3c0454ec5b9b",language)
            else -> null
        }
        val problem = when {
            "wc_blood" in ids -> t("content.composition.eb8f4978d66b",language)
            "wc_burning" in ids -> t("content.composition.26345fbe156f",language)
            "wc_pain" in ids -> t("content.composition.baab050ca041",language)
            "wc_itching" in ids -> t("content.composition.938b63ec5fd2",language)
            else -> null
        }

        when {
            hasAction && polite && now -> parts += t("content.composition.a8880de2ab6f",language)
            hasAction && polite && veryUrgent -> parts += t("content.composition.a30a89a82d43",language)
            hasAction && now -> parts += t("content.composition.7ca026f539c0",language)
            hasAction && veryUrgent -> parts += t("content.composition.04d6a9519351",language)
            hasAction && polite -> parts += t("content.composition.3543b84442e1",language)
            hasAction -> parts += t("content.composition.a70c231ba642",language)
        }

        if (state != null) {
            parts += state
        }
        if (problem != null) {
            parts += if (veryUrgent && !hasAction) t("content.composition.e139a2cead30",language,"problem" to problem.replaceFirstChar { it.lowercase(java.util.Locale.forLanguageTag(language)) }) else problem
        }
        if ("wc_call_nurse" in ids) {
            parts += t("content.composition.69c1e1eda5b2",language)
        }

        return parts.joinToString(" ")
    }
}
