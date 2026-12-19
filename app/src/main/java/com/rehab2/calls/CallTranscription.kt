package com.rehab2.calls

import android.content.Context

/** Enabled by default; preserve each profile's explicit opt-out. Recipients see the first-use notice once. */
object CallTranscription {
    private fun key(c:Context)=if(CallNetwork.peer(c)) "peer" else "patient_"+CallContactStore.patient(c)
    fun enabled(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).getBoolean(key(c),true) && (!CallNetwork.peer(c) || noticeShown(c))
    /** A later opt-in is a new permission, never consent for an earlier call. */
    @Synchronized fun revision(c:Context,patient:String):String{
        if(CallNetwork.peer(c)||CallContactStore.patient(c)!=patient)return ""
        val prefs=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE)
        val name="patient_"+patient
        return if(prefs.getBoolean(name,true))prefs.getString(name+"_revision","initial").orEmpty() else ""
    }
    @Synchronized fun save(c:Context,enabled:Boolean):Boolean{
        val name=key(c)
        val prefs=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE)
        if(prefs.getBoolean(name,true)==enabled)return true
        return prefs.edit().putBoolean(name,enabled).putString(name+"_revision",java.util.UUID.randomUUID().toString()).commit()
    }
    fun noticeShown(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).getBoolean("peer_notice_v1",false)
    fun markNoticeShown(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).edit().putBoolean("peer_notice_v1",true).commit()
    fun notice(c:Context)=com.rehab2.settings.L10n.uiText(c,"call.transcriptionNotice")
}
