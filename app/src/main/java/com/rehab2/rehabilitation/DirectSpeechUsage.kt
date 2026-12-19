package com.rehab2.rehabilitation

import android.content.Context
import com.rehab2.aac.AacPatientImages
import com.rehab2.data.RehabDatabase
import com.rehab2.patient.UsageStore
import org.json.JSONObject

/** Aggregate direct speech and illustration attempts only. No utterances, provider keys, model names or voice data. */
object DirectSpeechUsage {
    private const val ID="direct_speech_month"
    fun month(at:Long)=java.text.SimpleDateFormat("yyyy-MM",java.util.Locale.ROOT).apply {
        timeZone=java.util.TimeZone.getTimeZone("UTC")
    }.format(java.util.Date(at))

    fun add(old:JSONObject?,period:String,revision:Long,chars:Int):JSONObject {
        require(chars>0)
        return increment(old,period,revision,chars)
    }
    fun increment(old:JSONObject?,period:String,revision:Long,chars:Int?):JSONObject {
        require(chars==null || chars>0)
        require(period.matches(Regex("[0-9]{4}-(0[1-9]|1[0-2])")))
        val same=old?.takeIf{it.optString("month")==period&&it.optLong("revision")==revision}
        fun total(field:String,inc:Long):Long{
            val prev=same?.optLong(field,0L)?:0L
            check(prev>=0 && prev<=Long.MAX_VALUE-inc)
            return prev+inc
        }
        return JSONObject().put("month",period).put("revision",revision)
            .put("requests",total("requests",if(chars==null)0L else 1L))
            .put("characters",total("characters",chars?.toLong()?:0L))
            .put("illustrations",total("illustrations",if(chars==null)1L else 0L))
    }

    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    fun attempted(c:Context,chars:Int) {
        val app=c.applicationContext
        val owner=AacPatientImages.store(app).currentPatientId()
        record(app,owner,chars)
    }
    fun illustration(c:Context,patient:String)=record(c.applicationContext,patient,null)
    private fun record(app:Context,owner:String,chars:Int?){
        val at=System.currentTimeMillis()
        worker.execute {
            runCatching {
                if(AacPatientImages.store(app).currentPatientId()!=owner)return@runCatching
                RehabDatabase(app).use { db->db.atomic {
                    val p=UsageStore(db).permission(owner)
                    if(!p.enabled)return@atomic
                    val old=db.record(owner,"state",ID)
                    val period=month(at)
                    if((old?.value?.optString("month")?:"")>period)return@atomic
                    db.put(owner,"state",ID,old?.revision?:0,increment(old?.value,period,p.revision,chars))
                } }
            }
        }
    }

    fun current(db:RehabDatabase,owner:String):JSONObject?=db.atomic {
        val p=UsageStore(db).permission(owner)
        if(!p.enabled)return@atomic null
        val period=month(System.currentTimeMillis())
        db.record(owner,"state",ID)?.value?.takeIf{
            it.optString("month")==period&&it.optLong("revision")==p.revision
        }
    }
}
