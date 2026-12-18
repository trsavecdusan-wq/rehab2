package com.rehab2.rehabilitation

import android.content.Context
import com.rehab2.aac.AacPatientImages
import com.rehab2.data.RehabDatabase
import com.rehab2.patient.UsageStore
import org.json.JSONObject

/** Aggregate direct requests only. No utterances, provider keys, model names or voice data. */
object DirectSpeechUsage {
    private const val ID="direct_speech_month"
    fun month(at:Long)=java.text.SimpleDateFormat("yyyy-MM",java.util.Locale.ROOT).apply {
        timeZone=java.util.TimeZone.getTimeZone("UTC")
    }.format(java.util.Date(at))

    fun add(old:JSONObject?,period:String,revision:Long,chars:Int):JSONObject {
        require(chars>0)
        val same=old?.takeIf{it.optString("month")==period&&it.optLong("revision")==revision}
        return JSONObject().put("month",period).put("revision",revision)
            .put("requests",(same?.optLong("requests")?:0L)+1)
            .put("characters",(same?.optLong("characters")?:0L)+chars)
    }

    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    fun attempted(c:Context,chars:Int) {
        val app=c.applicationContext
        val owner=AacPatientImages.store(app).currentPatientId()
        val at=System.currentTimeMillis()
        worker.execute {
            runCatching {
                if(AacPatientImages.store(app).currentPatientId()!=owner)return@runCatching
                RehabDatabase(app).use { db->db.atomic {
                    val p=UsageStore(db).permission(owner)
                    if(!p.enabled)return@atomic
                    val old=db.list(owner,"state").firstOrNull{it.id==ID}
                    val period=month(at)
                    if((old?.value?.optString("month")?:"")>period)return@atomic
                    db.put(owner,"state",ID,old?.revision?:0,add(old?.value,period,p.revision,chars))
                } }
            }
        }
    }

    fun current(db:RehabDatabase,owner:String):JSONObject?=db.atomic {
        val p=UsageStore(db).permission(owner)
        if(!p.enabled)return@atomic null
        val period=month(System.currentTimeMillis())
        db.list(owner,"state").firstOrNull{it.id==ID}?.value?.takeIf{
            it.optString("month")==period&&it.optLong("revision")==p.revision
        }
    }
}
