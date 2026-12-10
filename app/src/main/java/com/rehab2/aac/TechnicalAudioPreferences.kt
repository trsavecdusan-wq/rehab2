package com.rehab2.aac
import android.content.Context
object TechnicalAudioPreferences {
    fun forPatient(context: Context) = context.getSharedPreferences(
        "audio_diagnostics_v2_" + AacPatientImages.store(context).currentPatientId(), Context.MODE_PRIVATE)
}
