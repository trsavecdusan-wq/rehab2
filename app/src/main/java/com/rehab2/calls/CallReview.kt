package com.rehab2.calls

import android.content.Context
import com.rehab2.aac.*
import org.json.JSONArray
import org.json.JSONObject

/** Same caregiver drafts and durable mail outbox; no automatic icon approval or speech. */
object CallReview {
    private data class Used(val label:String,val file:java.io.File?)
    private val selections=linkedMapOf<String,MutableList<Used>>()
    @Synchronized fun selection(c:Context,call:CallNetwork.Active,label:String,file:java.io.File?) {
        if(call.role!="patient"||CallContactStore.patient(c)!=call.patient)return
        CallReportQueue.selection(c,call,label,file)
        val list=selections.getOrPut(call.id){mutableListOf()}
        if(list.size<100)list.add(Used(label.take(500),file))
        while(selections.size>10)selections.remove(selections.keys.first())
    }
    @Synchronized fun finish(c:Context,call:CallNetwork.Active,result:JSONObject,onStored:(Boolean)->Unit={}) {
        if(call.role!="patient"||CallContactStore.patient(c)!=call.patient){onStored(false);return}
        val info=result.optJSONObject("call")?:JSONObject()
        fun date(key:String)=info.optLong(key).takeIf{it>0}?.let{java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it))}?:"Ni potrjeno"
        val patient=CallIdentity.patientName(c).ifBlank{"Pacient"}
        val contact=CallIdentity.remote(c,call.contact)
        val accepted=info.optLong("acceptedAt")
        val duration=if(accepted>0)"${((info.optLong("endedAt")-accepted).coerceAtLeast(0))/1000} sekund od sprejema" else "Pogovor ni bil sprejet oziroma čas ni potrjen"
        val persisted=CallReportQueue.selections(c,call)
        val used=if(persisted.length()>0)(0 until persisted.length()).map { val r=persisted.getJSONObject(it);Used(r.getString("label"),r.optString("file").takeIf{it.isNotBlank()}?.let{java.io.File(it)}) }else selections[call.id].orEmpty()
        val header="REHAB — POROČILO KLICA\nKlical: ${if(call.caller=="patient")patient else contact}\nKlicani: ${if(call.caller=="patient")contact else patient}\nZačetek: ${date("startedAt")}\nSprejem: ${date("acceptedAt")}\nKonec: ${date("endedAt")}\nTrajanje: $duration\nČasovni pas: ${java.util.TimeZone.getDefault().id}\nPrepis: ${if(info.optBoolean("transcription"))"vključen; spodaj so prejeti odseki" else "izključen ali ni bil vzpostavljen"}\n\nIzbrane ikone (zaporedje, največ 100):\n${used.joinToString("\n"){it.label}.ifBlank{"Ni zabeleženih izbir."}}\n\n"
        val rows=result.optJSONArray("rows")?:JSONArray()
        val proposals=result.optJSONArray("proposals")?:JSONArray()
        for(i in 0 until proposals.length())DevelopmentDrafts.proposeCall(c,call.patient,proposals.getJSONObject(i),call.id)
        val attachments=JSONArray()
        if(proposals.length()==0 && used.isNotEmpty())runCatching {
            val icons=used.distinctBy{it.file?.path?:it.label}.take(100)
            val bitmap=android.graphics.Bitmap.createBitmap(640,((icons.size+3)/4)*160,android.graphics.Bitmap.Config.ARGB_8888)
            val canvas=android.graphics.Canvas(bitmap);canvas.drawColor(android.graphics.Color.WHITE)
            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=android.graphics.Color.BLACK;textSize=14f}
            icons.forEachIndexed{i,v->
                val x=(i%4)*160f;val y=(i/4)*160f
                v.file?.takeIf{it.isFile}?.let{file->
                    val b=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true};android.graphics.BitmapFactory.decodeFile(file.path,b)
                    var sample=1;while(b.outWidth/sample>256||b.outHeight/sample>256)sample*=2
                    android.graphics.BitmapFactory.decodeFile(file.path,android.graphics.BitmapFactory.Options().apply{inSampleSize=sample})?.let{img->
                        val scale=minOf(140f/img.width,120f/img.height);val w=img.width*scale;val h=img.height*scale
                        canvas.drawBitmap(img,null,android.graphics.RectF(x+(160-w)/2,y,x+(160+w)/2,y+h),paint);img.recycle()
                    }
                }
                canvas.drawText(v.label.take(22),x+5,y+145,paint)
            }
            val bytes=java.io.ByteArrayOutputStream();var quality=65
            do {bytes.reset();bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,quality,bytes);quality-=15}while(bytes.size()>210000&&quality>=20)
            bitmap.recycle()
            if(bytes.size()<=210000)attachments.put(JSONObject().put("filename","uporabljene-ikone.jpg").put("content",android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP)))
        }
        val recovery=if(info.optBoolean("timingEstimated"))"OPOZORILO: strežnik ali povezava sta se prekinila. Konec in trajanje nista potrjena; čas označuje zadnji shranjeni dogodek. Prepis je lahko nepopoln.\n\n" else ""
        sendReport(c,call.patient,"call-final-"+call.id,(0 until rows.length()).map{rows.getJSONObject(it)},proposals,result.optBoolean("reviewUnavailable"),prefix=recovery+header,extra=attachments,onStored=onStored)
    }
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
    private fun sendReport(c:Context,patient:String,id:String,fresh:List<JSONObject>,proposals:JSONArray,reviewUnavailable:Boolean,synthetic:Boolean=false,prefix:String="",extra:JSONArray=JSONArray(),onStored:(Boolean)->Unit={}) {
        val attachments=extra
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
        LiveReporting.callReview(c,patient,id,prefix+text,attachments,onStored)
    }
}
