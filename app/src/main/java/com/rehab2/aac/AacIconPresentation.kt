package com.rehab2.aac

import android.content.Context

/** Opt-in presentation only, keyed by the existing patient UUID. */
object AacIconPresentation {
    private fun prefs(c: Context) = c.getSharedPreferences("patient_icon_presentation",Context.MODE_PRIVATE)
    fun hidden(c: Context): Boolean = prefs(c).getBoolean("hidden_"+AacPatientImages.store(c).currentPatientId(),false)
    fun light(c: Context): Boolean = prefs(c).getBoolean("light_"+AacPatientImages.store(c).currentPatientId(),AacGridV4.enabled(c))
    // A damaged profile/presentation preference must not remove the independent help surface.
    fun urgentBar(c:Context):Boolean=runCatching {
        prefs(c).getBoolean("urgent_bar_"+AacPatientImages.store(c).currentPatientId(),false)
    }.getOrDefault(true)
    fun saveUrgentBar(c:Context,patient:String,visible:Boolean) {
        AacPatientImages.store(c).forCurrentPatient(patient) {
            check(prefs(c).edit().putBoolean("urgent_bar_$patient",visible).commit())
        }
    }
    fun save(c: Context, patient: String, hidden: Boolean, light: Boolean) {
        check(patient==AacPatientImages.store(c).currentPatientId()) { throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("screen.patient.2d3d0b26c128")) }
        check(prefs(c).edit().putBoolean("hidden_$patient",hidden).putBoolean("light_$patient",light).commit()) { throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("personal.error.saveSettings")) }
    }
}
