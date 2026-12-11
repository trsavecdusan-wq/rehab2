package com.rehab2.calls

import android.content.Context

/** Enabled by default; preserve each profile's explicit opt-out. Recipients see the first-use notice once. */
object CallTranscription {
    private fun key(c:Context)=if(CallNetwork.peer(c)) "peer" else "patient_"+CallContactStore.patient(c)
    fun enabled(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).getBoolean(key(c),true) && (!CallNetwork.peer(c) || noticeShown(c))
    fun save(c:Context,enabled:Boolean)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).edit().putBoolean(key(c),enabled).commit()
    fun noticeShown(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).getBoolean("peer_notice_v1",false)
    fun markNoticeShown(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).edit().putBoolean("peer_notice_v1",true).commit()
    fun notice(c:Context)=com.rehab2.settings.L10n.uiText(c,"call.transcriptionNotice")
}
