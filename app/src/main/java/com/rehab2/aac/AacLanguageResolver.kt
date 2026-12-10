package com.rehab2.aac

import android.content.Context
import java.util.Locale

object AacLanguageResolver {
    const val PREFS_FILE = "rehab2_prefs"
    const val PREF_ACTIVE_SPEECH_LANGUAGE = "active_speech_language"
    const val DEFAULT_LANGUAGE_CODE = "sl"

    fun readSelectedLanguageCode(context: Context): String {
        com.rehab2.calls.CallNetwork.active?.takeIf { it.patient==com.rehab2.calls.CallContactStore.patient(context) }?.language?.let { return normalize(it) }
        val profile = com.rehab2.patient.PatientProfileStore.load(context)
        profile.speechLanguage.takeIf { it.isNotBlank() }?.let { return normalize(it) }
        val store = AacPatientImages.store(context)
        if (!store.ownsLegacyImages(store.currentPatientId())) return normalize(profile.primaryLanguage)
        val raw = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
            .getString(PREF_ACTIVE_SPEECH_LANGUAGE, DEFAULT_LANGUAGE_CODE)
        return normalize(raw)
    }

    fun displayLanguage(context: Context): String = com.rehab2.patient.PatientProfileStore.load(context).displayLanguage
        .takeIf { it.isNotBlank() }?.let(::normalize) ?: readSelectedLanguageCode(context)

    fun learningLanguage(context: Context): String = com.rehab2.patient.PatientProfileStore.load(context).learningLanguage
        .takeIf { it.isNotBlank() }?.let(::normalize) ?: readSelectedLanguageCode(context)

    fun normalize(value: String?): String {
        val code = value?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            code.isBlank() -> DEFAULT_LANGUAGE_CODE
            code == "ua" ||
                code == "uk" ||
                code == "uk-ua" ||
                code == "ua-ua" ||
                code.startsWith("ua_") ||
                code.startsWith("ua-") ||
                code.startsWith("uk_") ||
                code.startsWith("uk-") -> "uk"
            else -> code
        }
    }

    fun ttsLanguageTag(value: String?): String {
        return when (normalize(value)) {
            "uk" -> "uk-UA"
            else -> normalize(value)
        }
    }
}
