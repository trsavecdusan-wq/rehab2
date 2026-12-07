package com.rehab2.calls

import android.content.Context

/** Enabled by default; preserve each profile's explicit opt-out. Recipients see the first-use notice once. */
object CallTranscription {
    private fun key(c:Context)=if(CallNetwork.peer(c)) "peer" else "patient_"+CallContactStore.patient(c)
    fun enabled(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).getBoolean(key(c),true) && (!CallNetwork.peer(c) || noticeShown(c))
    fun save(c:Context,enabled:Boolean)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).edit().putBoolean(key(c),enabled).commit()
    fun noticeShown(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).getBoolean("peer_notice_v1",false)
    fun markNoticeShown(c:Context)=c.getSharedPreferences("call_transcription",Context.MODE_PRIVATE).edit().putBoolean("peer_notice_v1",true).commit()
    const val NOTICE="Prepis klica: zvok se obdeluje pri OpenAI; izvirno besedilo, slovenski prevod in osnutki ikon so namenjeni skrbnikovemu pregledu in e-pošti. NovaRehab ne shranjuje zvočnih ali video posnetkov klica. Prepis lahko izključite v nastavitvah.\nТранскрипція: OpenAI обробляє звук; оригінал, словенський переклад і чернетки символів призначені для перегляду опікуном та електронної пошти. NovaRehab не зберігає аудіо чи відеозаписи. Вимкнути можна в налаштуваннях."
}
