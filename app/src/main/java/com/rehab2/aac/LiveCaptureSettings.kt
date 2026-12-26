package com.rehab2.aac
import android.content.Context
/** Preferences survive restart/update, but are scoped to a patient. They do not grant Android permissions. */
object LiveCaptureSettings {
    // The former consent covered single confirmed samples. Continuous watching needs a new one.
    data class Settings(val microphone:Boolean=false,val camera:Boolean=false,val sendAi:Boolean=false,val keepRaw:Boolean=false,val showAnswers:Boolean=false,val activityCamera:Boolean=false,val discover:Boolean=false,val galleryCamera:Boolean=false,val callCamera:Boolean=false,val checkAnswers:Boolean=false)
    private fun prefs(c:Context)=c.getSharedPreferences("live_capture_828_"+AacPatientImages.store(c).currentPatientId(),Context.MODE_PRIVATE)
    fun load(c:Context):Settings = runCatching { val p=prefs(c);Settings(p.getBoolean("microphone",false),p.getBoolean("camera",false),p.getBoolean("sendAi",false),p.getBoolean("keepRaw",false),p.getBoolean("showAnswers",false),p.getBoolean("activityCamera",false),p.getBoolean("discover",false),p.getBoolean("galleryCamera",false),p.getBoolean("callMotionContinuous",false),p.getBoolean("checkAnswers",false)) }.getOrDefault(Settings())
    fun save(c:Context,s:Settings) { prefs(c).edit().putBoolean("microphone",s.microphone).putBoolean("camera",s.camera).putBoolean("sendAi",s.sendAi).putBoolean("keepRaw",s.keepRaw).putBoolean("showAnswers",s.showAnswers).putBoolean("activityCamera",s.activityCamera).putBoolean("discover",s.discover).putBoolean("galleryCamera",s.galleryCamera).putBoolean("callMotionContinuous",s.callCamera).putBoolean("checkAnswers",s.checkAnswers).commit() }
}
