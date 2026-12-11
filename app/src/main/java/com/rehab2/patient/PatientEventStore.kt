package com.rehab2.patient

import android.content.Context
import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Protected clinician UI only. Reuses encrypted observation records and their patient UUID.
 * Date changes and audit are one SQLite transaction, included in the existing protected backup.
 * A local PIN is not represented as a verified remote therapist identity. */
class PatientEventStore(private val context:Context,private val db:RehabDatabase) {
    companion object {
        val types=listOf("stroke","injury","operation","treatment_start","rehab_admission","treatment_end","other")
        private val keys=setOf("type","date","time","zone","description","notes","provider","archived")
        fun validated(input:JSONObject,reference:String):JSONObject {
            require(input.keys().asSequence().all{it in keys}){"UNKNOWN_EVENT_FIELD"}
            input.keys().forEach{key->if(key!="archived")require(input.get(key) is String){"EVENT_FIELD_TYPE"}}
            val type=input.getString("type");require(type in types){"EVENT_TYPE"}
            val date=input.getString("date")
            require(PatientDates.parse(date)!=null&&PatientDates.daysBetween(date,reference)!=null){"EVENT_DATE"}
            val time=input.optString("time");require(time.isEmpty()||time.matches(Regex("([01][0-9]|2[0-3]):[0-5][0-9]"))){"EVENT_TIME"}
            val zone=input.optString("zone")
            require(time.isEmpty()||zone in java.util.TimeZone.getAvailableIDs()){"EVENT_ZONE"}
            val result=JSONObject().put("type",type).put("date",date).put("time",time).put("zone",if(time.isEmpty())"" else zone)
            for((key,limit) in listOf("description" to 500,"notes" to 4000,"provider" to 200)) {
                val value=input.optString(key);require(value.length<=limit&&!value.contains('\u0000')){"EVENT_TEXT"};result.put(key,value)
            }
            if(input.has("archived"))require(input.get("archived") is Boolean){"EVENT_ARCHIVED"}
            return result.put("archived",input.optBoolean("archived"))
        }
        private fun source(value:JSONObject)=JSONObject().also {out->keys.sorted().forEach{key->if(value.has(key))out.put(key,value.get(key))}}
        private fun canonical(value:JSONObject)=JSONArray(keys.sorted().map{value.get(it)}).toString()
    }
    fun list(owner:String)=db.list(owner,"observation").filter{it.value.optString("module")=="patient_health_event"}
        .sortedByDescending{it.value.optString("date")}
    fun history(owner:String)=db.list(owner,"observation").filter{it.value.optString("module")=="patient_event_audit"}
        .asReversed().sortedByDescending{it.value.optLong("at")}
    fun save(owner:String,id:String,expected:Long,input:JSONObject,transaction:String,role:String):Long=db.atomic {
        require(role=="local_pin"){"ACCESS_DENIED"}
        require(UUID.fromString(id).toString()==id&&UUID.fromString(transaction).toString()==transaction)
        val next=validated(input,PatientDates.today())
        val request=JSONArray().put(id).put(expected).put(canonical(next)).toString()
        val repeated=history(owner).firstOrNull{it.id=="event_audit_$transaction"}
        if(repeated!=null){check(repeated.value.getString("request")==request){"TRANSACTION_CONFLICT"};return@atomic repeated.value.getLong("afterRevision")}
        val old=list(owner).firstOrNull{it.id=="event_$id"}
        check((old?.revision?:0)==expected){"REVISION_CONFLICT"}
        if(old!=null&&canonical(source(old.value))==canonical(next))return@atomic old.revision
        val value=JSONObject(old?.value?.toString()?:"{}")
        next.keys().forEach{value.put(it,next.get(it))}
        value.put("module","patient_health_event").put("schema",1).put("precision",if(next.getString("time").isEmpty())"date" else "local_time_with_zone")
        // Optional clock is an original local civil time, not an invented unique UTC instant.
        val revision=db.put(owner,"observation","event_$id",expected,value)
        val version=runCatching{context.packageManager.getPackageInfo("com.rehab2",0).versionName}.getOrNull().orEmpty()
        db.put(owner,"observation","event_audit_$transaction",0,JSONObject().put("module","patient_event_audit").put("schema",1)
            .put("record",id).put("transaction",transaction).put("at",System.currentTimeMillis()).put("clock","device_unverified")
            .put("actor","unknown").put("role",role).put("source","manual").put("device",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL).put("apk",version)
            .put("beforeRevision",expected).put("afterRevision",revision).put("before",old?.value?.let{source(it)}?:JSONObject.NULL)
            .put("after",next).put("request",request))
        revision
    }
}
