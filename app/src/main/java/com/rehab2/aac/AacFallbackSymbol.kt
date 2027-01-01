package com.rehab2.aac

/** Shared non-verbal fallback when no approved bitmap can be decoded. */
internal object AacFallbackSymbol {
    fun resolve(value: String?): String? {
        when (value?.trim()?.lowercase()) {
            "drink", "drinks", "thirsty", "water", "juice", "soca_water" -> return "\uD83E\uDD64"
            "food", "hungry" -> return "\uD83C\uDF7D"
            "help", "soca_help" -> return "\uD83C\uDD98"
            "thank_you" -> return "\uD83D\uDE4F"
            "back_to_main" -> return "↩"
            "yes", "quick_yes", "core.yes" -> return "✓"
            "wc", "toilet", "soca_wc" -> return "\uD83D\uDEBD"
            "no", "quick_no", "core.no" -> return "✕"
            "dont_understand" -> return "❓"
            "pain", "pain_area", "soca_pain" -> return "\uD83E\uDD15"
            "understand" -> return "👍"
        }
        return null
    }
}
