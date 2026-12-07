package com.rehab2.calls

import android.content.Context
import com.rehab2.aac.*
import org.json.JSONArray
import org.json.JSONObject

/** Same caregiver drafts and durable mail outbox; no automatic icon approval or speech. */
object CallReview {
    private val cursors=linkedMapOf<String,Int>()
    @Synchronized fun cursor(id:String)=cursors[id]?:0
    fun catalog(c:Context):JSONArray {
        val drafts=DevelopmentDrafts.rows(c).asReversed().flatMap { listOf(it.optString("labelSl"),it.optString("labelUk"),it.optString("missing")) }
            .filter { it.isNotBlank() }.distinct().take(100)
        return JSONArray((drafts+LiveSuggestions.catalog(c).flatMap { listOfNotNull(it.labelSl,it.labelUk) }).distinct().take(300).map { it.take(160) })
    }
    @Synchronized fun accept(c:Context,call:CallNetwork.Active,result:JSONObject) {
        if(call.role!="patient"||CallNetwork.peer(c)||CallContactStore.patient(c)!=call.patient)return
        val rows=result.optJSONArray("rows")?:return
        val fresh=(0 until rows.length()).map { rows.getJSONObject(it) }.filter { it.optInt("seq")>cursor(call.id) }
        if(fresh.isEmpty())return
        val proposals=result.optJSONArray("proposals")?:JSONArray()
        for(i in 0 until proposals.length())DevelopmentDrafts.proposeCall(c,call.patient,proposals.getJSONObject(i),call.id)
        val last=fresh.maxOf { it.optInt("seq") }
        sendReport(c,call.patient,"call-"+call.id+"-"+last,fresh,proposals,result.optBoolean("reviewUnavailable"))
        cursors[call.id]=last;while(cursors.size>20)cursors.remove(cursors.keys.first())
    }
    /** Caregiver-only test uses a fixed synthetic example; never adds a patient draft. */
    fun syntheticTest(c:Context):Int {
        check(!CallNetwork.peer(c));val patient=CallContactStore.patient(c)
        val result=CallNetwork.request(c,"testReview");check(result.optBoolean("synthetic"))
        check(CallContactStore.patient(c)==patient)
        val rows=result.getJSONArray("rows");val proposals=result.getJSONArray("proposals")
        check(proposals.length() in 1..3) { "AI ne vrne osnutka; test ni potrjen." }
        for(i in 0 until proposals.length()) {
            val image=proposals.getJSONObject(i).optString("imageJpeg")
            check(image.isNotBlank() && image.length<=280000) { "Slika ni izdelana (HTTP ${proposals.getJSONObject(i).optInt("imageStatus")}); test ni potrjen." }
            val bytes=android.util.Base64.decode(image,android.util.Base64.DEFAULT)
            val bounds=android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds=true }
            android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            check(bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192) { "Slika ni berljiva." }
        }
        sendReport(c,patient,"call-test-"+java.util.UUID.randomUUID(),(0 until rows.length()).map { rows.getJSONObject(it) },proposals,false,true)
        return proposals.length()
    }
    private fun sendReport(c:Context,patient:String,id:String,fresh:List<JSONObject>,proposals:JSONArray,reviewUnavailable:Boolean,synthetic:Boolean=false) {
        val attachments=JSONArray()
        val drafts=(0 until proposals.length()).joinToString("\n\n") { i ->
            val p=proposals.getJSONObject(i);val filename="draft-${i+1}.jpg"
            val image=p.optString("imageJpeg").takeIf { it.isNotBlank() && it.length<=280000 }
            if(image!=null)attachments.put(JSONObject().put("filename",filename).put("content",image))
            "OSNUTEK ${i+1}: ${p.optString("labelSl")} / ${p.optString("labelUk")}\n"+
                "Kaj bi z njo lahko izrazila: ${p.optString("meaningSl")}\n"+
                "Predlog umestitve (ni izveden): ${p.optString("placementSl")}\n"+
                "Govor SL: ${p.optString("speechSl")}\nGovor UK: ${p.optString("speechUk")}\n"+
                "Motiv: ${p.optString("motif")}\nRazlog: ${p.optString("reason")}\n"+
                "Izhodiščni navedek: ${p.optString("question")}\n"+
                (if(image!=null)"Predlagana slika je v prilogi $filename." else "Slika NI bila izdelana; motiv ostaja besedilni predlog.")
        }
        val text=(if(synthetic)"TEHNIČNI PREIZKUS — izmišljeno vprašanje, brez pacientovih podatkov. To ni prepis pravega klica. Testnih ikon ne dodajamo v pacientov dnevnik.\n\n" else "")+
            "OSNUTKI ZA SKRBNIKOV PREGLED — brez samodejnega dodajanja ali spreminjanja mreže:\n"+drafts+"\n\n"+
            "Delni samodejni prepis. Lahko manjkajo odseki ob govoru komunikatorja, čakanju na obdelavo ali koncu klica.\n"+
            (if(reviewUnavailable)"AI-pregled ni bil dosegljiv; posredovan je samo prepis.\n" else "")+
            fresh.joinToString("\n") { it.optString("source")+": "+it.optString("text")+
                (if(it.optString("language")=="sl") "" else "\nSlovenski prevod (samodejni): "+it.optString("translationSl").ifBlank { "NI NA VOLJO — izvirnik je ohranjen." }) }+
            "\n"
        LiveReporting.callReview(c,patient,id,text,attachments)
    }
}
