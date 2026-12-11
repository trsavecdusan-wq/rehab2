package com.rehab2.settings

import com.rehab2.aac.TechnicalAudioEvent

/** Read-only rendering of the existing redacted audio timeline. Never changes an audio route. */
object AudioDiagnosticText {
    private val timing=Regex("(playerStartMs|firstPositionMs|cacheLookupMs|mediaPosition)=([0-9]{1,9})")
    fun render(original:String,language:String):String {
        val safe=TechnicalAudioEvent.redact(original)
        if(safe.startsWith("SPEECH_TIMING")) {
            val fields=timing.findAll(safe).joinToString("; ") {
                L10n.text("audio.diagnostic.${it.groupValues[1]}",language)+": "+L10n.measure(it.groupValues[2].toLong(),"ms",language)
            }
            return L10n.text("audio.diagnostic.timing",language)+if(fields.isEmpty())"" else ": $fields"
        }
        val key=when(safe){
            "onSpeechStarted" -> "started"
            "onSpeechCompleted" -> "completed"
            "onSpeechCancelled" -> "cancelled"
            "notifySpeechError", "AUDIO_FAILURE" -> "failed"
            "input unlocked" -> "inputReady"
            else -> "unknown"
        }
        return L10n.text("audio.diagnostic.$key",language)
    }
}
