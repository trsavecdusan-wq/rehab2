package com.rehab2.aac

import android.content.Context
import org.json.JSONObject

/** Last actual playback only. No phrase, path, patient ID, provider response or credential. */
object SpeechPlaybackDiagnostic {
    fun record(c: Context, requestedVoice: String, actualVoice: String, requestedSpeed: Double,
               encodedSpeed: Double?, playbackRate: Float, language: String, source: String) {
        fun safe(v: String) = v.filter { it.isLetterOrDigit() || it in "._-" }.take(100)
        val value = JSONObject().put("schema", "speech-playback-1").put("at", System.currentTimeMillis())
            .put("versionCode",com.rehab2.BuildConfig.VERSION_CODE)
            .put("requestedVoice", safe(requestedVoice)).put("actualVoice", safe(actualVoice))
            .put("requestedSpeed", requestedSpeed).put("encodedSpeed", encodedSpeed ?: JSONObject.NULL)
            .put("playbackRate", playbackRate.toDouble()).put("language", safe(language)).put("source", safe(source))
        TechnicalAudioPreferences.forPatient(c).edit().putString("speech_playback", value.toString()).apply()
    }
    fun read(c:Context): String = TechnicalAudioPreferences.forPatient(c).getString("speech_playback", "{}").orEmpty()
    fun formatted(c:Context): String {
        val language=com.rehab2.settings.L10n.ui(c)
        fun t(key:String)=com.rehab2.settings.L10n.text("speech.$key",language)
        val record=runCatching { JSONObject(read(c)) }.getOrNull()?:return t("unknown")
        if(!record.has("at"))return t("unknown")
        return buildString {
            appendLine(t("diagnostic"))
            appendLine(com.rehab2.settings.L10n.date(record.optLong("at"),language))
            for(key in listOf("requestedVoice","actualVoice","requestedSpeed","encodedSpeed","playbackRate","language","source")) {
                val value=if(record.isNull(key)||record.optString(key)=="unknown")t("unknown")
                    else if(key=="source")runCatching { t("source."+record.optString(key)) }.getOrDefault(t("unknown"))
                    else if(record.opt(key) is Number)com.rehab2.settings.L10n.number(record.getDouble(key),language)
                    else record.optString(key).take(100)
                appendLine(t(key)+": "+value)
            }
        }
    }
}
