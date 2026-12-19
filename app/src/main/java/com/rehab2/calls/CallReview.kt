package com.rehab2.calls

import android.content.Context
import com.rehab2.settings.L10n
import com.rehab2.settings.MailReports
import com.rehab2.aac.*
import org.json.JSONArray
import org.json.JSONObject

/** Same caregiver drafts and durable mail outbox; no automatic icon approval or speech. */
object CallReview {
    private data class Used(val label:String,val ref:JSONObject?)
    private val selections=linkedMapOf<String,MutableList<Used>>()
    @Synchronized fun selection(c:Context,call:CallNetwork.Active,label:String,file:java.io.File?,itemId:String?=null) {
        if(call.role!="patient"||CallContactStore.patient(c)!=call.patient)return
        val ref=CallCatalogImage.reference(call.patient,itemId,file)
        CallReportQueue.selection(c,call,label,file,ref)
        val list=selections.getOrPut(call.id){mutableListOf()}
        if(list.size<100)list.add(Used(label.take(500),ref))
        while(selections.size>10)selections.remove(selections.keys.first())
    }
    @Synchronized fun finish(c:Context,call:CallNetwork.Active,result:JSONObject,stamp:String,sameRoute:()->Boolean,onStored:(Boolean)->Unit={}) {
        if(call.role!="patient"||CallContactStore.patient(c)!=call.patient||!sameRoute()){onStored(false);return}
        val info=result.optJSONObject("call")?:JSONObject()
        L10n.init(c)
        val patient=CallIdentity.patientName(c)
        val contact=CallIdentity.remote(c,call.contact)
        val persisted=CallReportQueue.selections(c,call)
        val used=if(persisted.length()>0)(0 until persisted.length()).map { val r=persisted.getJSONObject(it);Used(r.getString("label"),r.optJSONObject("catalogImage")) }else selections[call.id].orEmpty()
        val headers=L10n.supported().associateWith{MailReports.callHeader(it,patient,contact,call.caller,info,used.map{v->v.label})}
        fun current()=sameRoute() && ReviewPermission.permits(stamp,CallTranscription.revision(c,call.patient),call.transcriptStopped)
        val permitted=info.optBoolean("transcription",false)&&current()
        val rows=if(permitted)result.optJSONArray("rows")?:JSONArray() else JSONArray()
        val proposals=if(permitted)result.optJSONArray("proposals")?:JSONArray() else JSONArray()
        fun discover()=current() && LiveCaptureSettings.load(c).discover
        if(proposals.length()>0 && discover())for(i in 0 until proposals.length())
            DevelopmentDrafts.proposeCall(c,call.patient,proposals.getJSONObject(i),call.id,::discover)
        val attachments=JSONArray()
        if(LiveReporting.callImages(c) && proposals.length()==0 && used.isNotEmpty())runCatching {
            val catalog=LiveSuggestions.catalog(c).filter{it.activeForPatient}.groupBy{it.id}
            val icons=used.distinctBy{it.ref?.optString("id")?:it.label}.take(100)
            val bitmap=android.graphics.Bitmap.createBitmap(640,((icons.size+3)/4)*160,android.graphics.Bitmap.Config.ARGB_8888)
            val canvas=android.graphics.Canvas(bitmap);canvas.drawColor(android.graphics.Color.WHITE)
            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=android.graphics.Color.BLACK;textSize=14f}
            icons.forEachIndexed{i,v->
                val x=(i%4)*160f;val y=(i/4)*160f
                CallCatalogImage.resolve(v.ref,call.patient,{CallContactStore.patient(c)}){id->
                    catalog[id]?.singleOrNull()?.let{AacPatientImages.resolve(c,it)}
                }?.let{file->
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
        if(CallContactStore.patient(c)!=call.patient || (permitted&&!current())){onStored(false);return}
        if(attachments.length()>0&&!LiveReporting.callImages(c))attachments.remove(0)
        sendReport(c,call.patient,"call-final-"+call.id,(0 until rows.length()).map{rows.getJSONObject(it)},proposals,result.optBoolean("reviewUnavailable"),prefix=headers,extra=attachments,onStored=onStored,stamp=if(permitted)stamp else "metadata",active={sameRoute() && (!permitted||current())})
    }
    private val cursors=linkedMapOf<String,Int>()
    @Synchronized fun cursor(id:String)=cursors[id]?:0
    fun catalog(c:Context):JSONArray {
        val drafts=DevelopmentDrafts.rows(c).asReversed().flatMap { listOf(it.optString("labelSl"),it.optString("labelUk"),it.optString("missing")) }
            .filter { it.isNotBlank() }.distinct().take(100)
        return JSONArray((drafts+LiveSuggestions.catalog(c).flatMap { listOfNotNull(it.labelSl,it.labelUk) }).distinct().take(300).map { it.take(160) })
    }
    @Synchronized fun accept(c:Context,call:CallNetwork.Active,result:JSONObject,stamp:String,capture:()->Boolean) {
        if(call.role!="patient"||CallNetwork.peer(c)||CallContactStore.patient(c)!=call.patient)return
        fun current()=capture() && ReviewPermission.permits(stamp,CallTranscription.revision(c,call.patient),call.transcriptStopped)
        if(!current())return
        val rows=result.optJSONArray("rows")?:return
        val fresh=(0 until rows.length()).map { rows.getJSONObject(it) }.filter { it.optInt("seq")>cursor(call.id) }
        if(fresh.isEmpty())return
        val proposals=result.optJSONArray("proposals")?:JSONArray()
        fun discover()=current() && LiveCaptureSettings.load(c).discover
        if(proposals.length()>0 && discover())for(i in 0 until proposals.length())
            DevelopmentDrafts.proposeCall(c,call.patient,proposals.getJSONObject(i),call.id,::discover)
        val last=fresh.maxOf { it.optInt("seq") }
        if(!current())return
        sendReport(c,call.patient,"call-"+call.id+"-"+last,fresh,proposals,result.optBoolean("reviewUnavailable"),stamp=stamp,active=::current)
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
    private fun sendReport(c:Context,patient:String,id:String,fresh:List<JSONObject>,proposals:JSONArray,reviewUnavailable:Boolean,synthetic:Boolean=false,prefix:Map<String,String> = emptyMap(),extra:JSONArray=JSONArray(),onStored:(Boolean)->Unit={},stamp:String?=null,active:()->Boolean={true}) {
        L10n.init(c)
        val attachments=JSONArray(extra.toString())
        for(i in 0 until proposals.length()) {val image=proposals.getJSONObject(i).optString("imageJpeg").takeIf{it.isNotBlank()&&it.length<=280000}
            if(image!=null)attachments.put(JSONObject().put("filename","draft-${i+1}.jpg").put("content",image))}
        val texts=L10n.supported().associateWith{language->prefix[language].orEmpty()+MailReports.callBody(language,fresh,proposals,reviewUnavailable,synthetic)}
        LiveReporting.callReview(c,patient,id,texts,attachments,onStored,stamp,active)
    }
}
