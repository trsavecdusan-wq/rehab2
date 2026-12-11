package com.rehab2.patient

import android.content.Context
import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Calendar courses share existing encrypted period records, but are not timed therapy visits. */
class RehabilitationStore(private val context:Context,private val db:RehabDatabase) {
    companion object {
        const val MODULE="rehabilitation"
        private val keys=listOf("startDate","endDate","pauses","provider","notes","archived")
        fun validated(input:JSONObject,reference:String):JSONObject {
            require(input.keys().asSequence().all{it in keys}){"UNKNOWN_REHAB_FIELD"}
            for(key in listOf("startDate","endDate","provider","notes"))if(input.has(key))require(input.get(key) is String)
            val start=input.getString("startDate");val end=input.optString("endDate")
            require(PatientDates.daysBetween(start,reference)!=null){"REHAB_START"}
            require(end.isEmpty()||(PatientDates.daysBetween(start,end)!=null&&PatientDates.daysBetween(end,reference)!=null)){"REHAB_END"}
            val pauses=input.getJSONArray("pauses");require(pauses.length()<=100){"REHAB_PAUSE_LIMIT"}
            val clean=JSONArray()
            for(i in 0 until pauses.length()) {
                val p=pauses.getJSONObject(i);require(p.keys().asSequence().all{it in setOf("start","end")})
                require(p.get("start") is String&&p.get("end") is String)
                val from=p.getString("start");val until=p.getString("end")
                require(PatientDates.daysBetween(start,from)!=null&&PatientDates.daysBetween(from,end.ifEmpty{reference})!=null){"REHAB_PAUSE_START"}
                require(if(until.isEmpty())end.isEmpty() else PatientDates.daysBetween(from,until)!=null&&PatientDates.daysBetween(until,end.ifEmpty{reference})!=null){"REHAB_PAUSE_END"}
                clean.put(JSONObject().put("start",from).put("end",until))
            }
            val result=JSONObject().put("startDate",start).put("endDate",end).put("pauses",clean)
            for((key,limit) in listOf("provider" to 200,"notes" to 4000)) {
                val text=input.optString(key);require(text.length<=limit&&!text.contains('\u0000'));result.put(key,text)
            }
            if(input.has("archived"))require(input.get("archived") is Boolean)
            return result.put("archived",input.optBoolean("archived"))
        }
        data class Duration(val elapsed:Long,val active:Long,val paused:Long,val sinceEnd:Long?)
        fun intervals(value:JSONObject,reference:String):List<PatientDates.Interval> {
            val pauses=value.getJSONArray("pauses")
            return PatientDates.activeIntervals(PatientDates.Period(value.getString("startDate"),value.optString("endDate").ifEmpty{null}),
                (0 until pauses.length()).map{val p=pauses.getJSONObject(it);PatientDates.Period(p.getString("start"),p.getString("end").ifEmpty{null})},reference)
        }
        fun duration(value:JSONObject,reference:String):Duration {
            val start=value.getString("startDate");val end=value.optString("endDate")
            val elapsed=PatientDates.activeDays(listOf(PatientDates.Period(start,end.ifEmpty{null})),reference)
            val active=PatientDates.union(intervals(value,reference))
            return Duration(elapsed,active,elapsed-active,end.takeIf{it.isNotEmpty()}?.let{PatientDates.daysBetween(it,reference)})
        }
        fun totalActive(records:List<RehabDatabase.Record>,reference:String)=PatientDates.union(records.filter{!it.value.optBoolean("archived")}.flatMap{intervals(it.value,reference)})
        private fun source(v:JSONObject)=JSONObject().also {out->keys.forEach{out.put(it,v.get(it))}}
        private fun canonical(v:JSONObject):String {
            val pauses=v.getJSONArray("pauses");val p=JSONArray()
            for(i in 0 until pauses.length()){val item=pauses.getJSONObject(i);p.put(JSONArray().put(item.getString("start")).put(item.getString("end")))}
            return JSONArray().put(v.getString("startDate")).put(v.getString("endDate")).put(p).put(v.getString("provider")).put(v.getString("notes")).put(v.getBoolean("archived")).toString()
        }
    }
    fun list(owner:String)=db.list(owner,"period").filter{it.value.optString("module")==MODULE}.sortedByDescending{it.value.optString("startDate")}
    fun history(owner:String)=db.list(owner,"observation").filter{it.value.optString("module")=="rehabilitation_audit"}.asReversed().sortedByDescending{it.value.optLong("at")}
    fun save(owner:String,id:String,expected:Long,input:JSONObject,transaction:String,role:String):Long=db.atomic {
        require(role=="local_pin"){"ACCESS_DENIED"};require(UUID.fromString(id).toString()==id&&UUID.fromString(transaction).toString()==transaction)
        val next=validated(input,PatientDates.today());val request=JSONArray().put(id).put(expected).put(canonical(next)).toString()
        val repeated=history(owner).firstOrNull{it.id=="rehab_audit_$transaction"}
        if(repeated!=null){check(repeated.value.getString("request")==request){"TRANSACTION_CONFLICT"};return@atomic repeated.value.getLong("afterRevision")}
        val old=list(owner).firstOrNull{it.id=="rehab_$id"};check((old?.revision?:0)==expected){"REVISION_CONFLICT"}
        if(old!=null&&canonical(source(old.value))==canonical(next))return@atomic old.revision
        val value=JSONObject(old?.value?.toString()?:"{}");keys.forEach{value.put(it,next.get(it))}
        value.put("module",MODULE).put("schema",1).put("precision","date")
        val revision=db.put(owner,"period","rehab_$id",expected,value)
        val version=runCatching{context.packageManager.getPackageInfo("com.rehab2",0).versionName}.getOrNull().orEmpty()
        db.put(owner,"observation","rehab_audit_$transaction",0,JSONObject().put("module","rehabilitation_audit").put("schema",1)
            .put("record",id).put("transaction",transaction).put("at",System.currentTimeMillis()).put("clock","device_unverified")
            .put("actor","unknown").put("role",role).put("source","manual").put("device",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL).put("apk",version)
            .put("beforeRevision",expected).put("afterRevision",revision).put("before",old?.value?.let{source(it)}?:JSONObject.NULL).put("after",next).put("request",request))
        revision
    }
}
