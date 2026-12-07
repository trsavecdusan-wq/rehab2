package com.rehab2.calls

import android.content.Context
import com.rehab2.aac.*
import org.json.JSONArray
import org.json.JSONObject

/** Same caregiver drafts and durable mail outbox; no automatic icon approval or speech. */
object CallReview {
    private val cursors=linkedMapOf<String,Int>()
    @Synchronized fun cursor(id:String)=cursors[id]?:0
    fun catalog(c:Context)=JSONArray(LiveSuggestions.catalog(c).flatMap { listOfNotNull(it.labelSl,it.labelUk) }.distinct().take(300).map { it.take(160) })
    @Synchronized fun accept(c:Context,call:CallNetwork.Active,result:JSONObject) {
        if(call.role!="patient"||CallNetwork.peer(c)||CallContactStore.patient(c)!=call.patient)return
        val rows=result.optJSONArray("rows")?:return
        val fresh=(0 until rows.length()).map { rows.getJSONObject(it) }.filter { it.optInt("seq")>cursor(call.id) }
        if(fresh.isEmpty())return
        val proposals=result.optJSONArray("proposals")?:JSONArray()
        for(i in 0 until proposals.length())DevelopmentDrafts.proposeCall(c,call.patient,proposals.getJSONObject(i),call.id)
        val last=fresh.maxOf { it.optInt("seq") }
        val text="Delni samodejni prepis. Lahko manjkajo odseki ob govoru komunikatorja, čakanju na obdelavo ali koncu klica.\n"+
            (if(result.optBoolean("reviewUnavailable"))"AI-pregled ni bil dosegljiv; posredovan je samo prepis.\n" else "")+
            fresh.joinToString("\n") { it.optString("source")+": "+it.optString("text")+
                (if(it.optString("language")=="sl") "" else "\nSlovenski prevod (samodejni): "+it.optString("translationSl").ifBlank { "NI NA VOLJO — izvirnik je ohranjen." }) }+
            "\n\nOSNUTKI ZA PREGLED:\n"+(0 until proposals.length()).joinToString("\n") { proposals.getJSONObject(it).toString() }
        LiveReporting.callReview(c,call.patient,"call-"+call.id+"-"+last,text)
        cursors[call.id]=last;while(cursors.size>20)cursors.remove(cursors.keys.first())
    }
}
