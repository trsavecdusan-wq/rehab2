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

    // Limits are opt-in per profile and device. Meter only a network dispatch,
    // never cached playback. Changing a limit does not reset consumed slots.
    private const val POLICY="direct_limits_v1"
    data class Policy(val revision:Long,val speech:Int,val images:Int,val month:String,
        val usedSpeech:Long,val usedImages:Long)
    fun parseLimit(raw:String):Int{
        val value=raw.trim()
        if(value.isEmpty())return -1
        require(value.matches(Regex("0|[1-9][0-9]{0,6}")))
        return value.toInt()
    }
    fun policy(db:RehabDatabase,owner:String,period:String):Policy{
        require(period.matches(Regex("[0-9]{4}-(0[1-9]|1[0-2])")))
        val row=db.record(owner,"state",POLICY)?:return Policy(0,-1,-1,period,0,0)
        val v=row.value
        fun num(key:String):Long{
            val field=v.get(key)
            check(field is Int || field is Long)
            return (field as Number).toLong()
        }
        val stamp=v.getString("month")
        check(stamp.matches(Regex("[0-9]{4}-(0[1-9]|1[0-2])")) && stamp<=period)
        val speech=num("speech")
        val images=num("images")
        check(speech in -1L..9999999L && images in -1L..9999999L)
        fun used(key:String)=num(key).also{check(it in 0L..9999999L)}.let{if(stamp==period)it else 0L}
        return Policy(row.revision,speech.toInt(),images.toInt(),period,used("usedSpeech"),used("usedImages"))
    }
    private fun save(db:RehabDatabase,owner:String,p:Policy){
        db.put(owner,"state",POLICY,p.revision,JSONObject().put("month",p.month)
            .put("speech",p.speech).put("images",p.images)
            .put("usedSpeech",p.usedSpeech).put("usedImages",p.usedImages))
    }
    fun edit(db:RehabDatabase,owner:String,prior:Policy,speech:String,images:String,valid:()->Boolean)=db.atomic{
        check(valid() && policy(db,owner,month(System.currentTimeMillis()))==prior)
        save(db,owner,prior.copy(speech=parseLimit(speech),images=parseLimit(images)))
        check(valid())
    }
    fun reserve(db:RehabDatabase,owner:String,chars:Int?,period:String,valid:()->Boolean):Boolean=db.atomic{
        check(valid())
        require(chars==null || chars>0)
        val limits=policy(db,owner,period)
        val limit=if(chars==null)limits.images else limits.speech
        if(limit>=0){
            val used=if(chars==null)limits.usedImages else limits.usedSpeech
            if(used>=limit)return@atomic false
            save(db,owner,if(chars==null)limits.copy(usedImages=used+1) else limits.copy(usedSpeech=used+1))
        }
        val p=UsageStore(db).permission(owner)
        if(p.enabled){
            val old=db.record(owner,"state",ID)
            check((old?.value?.optString("month")?:"")<=period)
            db.put(owner,"state",ID,old?.revision?:0,increment(old?.value,period,p.revision,chars))
        }
        check(valid())
        true
    }
    // Both provider clients already run on worker threads. Make the decision
    // before sending. A pending queue must not count against a later consent.
    fun attempted(c:Context,chars:Int)=record(c.applicationContext,AacPatientImages.store(c).currentPatientId(),chars)
    fun illustration(c:Context,patient:String)=record(c.applicationContext,patient,null)
    private fun record(app:Context,owner:String,chars:Int?)=RehabDatabase(app).use{db->
        reserve(db,owner,chars,month(System.currentTimeMillis())){
            AacPatientImages.store(app).currentPatientId()==owner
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
