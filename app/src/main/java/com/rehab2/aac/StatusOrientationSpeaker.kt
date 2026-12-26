package com.rehab2.aac

import android.content.Context
import com.rehab2.settings.L10n
import java.util.Calendar

object StatusOrientationSpeaker {
    fun buildSpeechText(
        context: Context,
        calendar: Calendar = Calendar.getInstance(),
        weatherSentence: String? = null,
        languageCode: String = AacLanguageResolver.DEFAULT_LANGUAGE_CODE
    ): String {
        val baseText = buildBaseSpeechText(context, calendar, languageCode)
        if (baseText.isBlank()) return ""
        return listOfNotNull(baseText, weatherSentence?.trim()?.takeIf { it.isNotBlank() }).joinToString(" ")
    }

    fun buildBaseSpeechText(
        context: Context,
        calendar: Calendar = Calendar.getInstance(),
        languageCode: String = AacLanguageResolver.DEFAULT_LANGUAGE_CODE
    ): String {
        val settings = StatusOrientationSettings.load(context)
        if (!settings.enabled) return ""
        L10n.init(context)
        val language = AacLanguageResolver.normalize(languageCode)
        // Never speak Slovenian under another language's voice when its pack is absent.
        if (language !in L10n.supported()) return ""
        fun t(key: String, vararg args: Pair<String, String>) = L10n.text("content.orientation.$key", language, *args)
        val parts = mutableListOf<String>()
        if (settings.speakGreeting) {
            val period = when (calendar.get(Calendar.HOUR_OF_DAY)) {
                in 5..9 -> "morning"
                in 10..17 -> "day"
                in 18..21 -> "evening"
                else -> "night"
            }
            parts += t("greeting.$period")
        }
        if (settings.speakDate) {
            parts += t("date",
                "day" to t("weekday.${calendar.get(Calendar.DAY_OF_WEEK)}"),
                "ordinal" to t("ordinal.${calendar.get(Calendar.DAY_OF_MONTH)}"),
                "month" to t("month.${calendar.get(Calendar.MONTH)}"))
        }
        if (settings.speakTime) {
            parts += if(language=="sl" || language=="uk") SpokenClock.say(calendar.get(Calendar.HOUR_OF_DAY),calendar.get(Calendar.MINUTE),language)
                else t("time", "time" to L10n.dateSkeleton(calendar.timeInMillis, "Hm", language, calendar.timeZone))
        }
        return parts.joinToString(" ").trim()
    }
}
