package com.rehab2.patient

import android.content.Context
import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone
import java.util.UUID

/** Enriches the existing encrypted period/session evidence. Legacy periods are not migrated
 * or re-dated. A clinician's display name is original text, never an authorization identity. */
class TherapyCourseStore(private val context:Context,private val db:RehabDatabase) {
    companion object {
        const val MODULE="therapy_course"
        val types=listOf("speech","physical","occupational","other")
        private val keys=listOf("startDate","endDate","plannedEndDate","pauses","type","provider","goals","notes","archived")
        fun validated(input:JSONObject,reference:String):JSONObject {
            require(input.keys().asSequence().all{it in keys}){"UNKNOWN_THERAPY_FIELD"}
            val base=JSONObject()
            for(key in listOf("startDate","endDate","pauses","provider","notes","archived"))if(input.has(key))base.put(key,input.get(key))
            val next=RehabilitationStore.validated(base,reference)
            require(input.get("plannedEndDate") is String&&input.get("type") is String&&input.get("goals") is String)
            val planned=input.getString("plannedEndDate");val type=input.getString("type");val goals=input.getString("goals")
            require(planned.isEmpty()||PatientDates.daysBetween(next.getString("startDate"),planned)!=null){"THERAPY_PLAN"}
            require(type in types&&goals.length<=4000&&!goals.contains('\u0000')){"THERAPY_SOURCE"}
            return next.put("plannedEndDate",planned).put("type",type).put("goals",goals)
        }
        fun canStart(value:JSONObject,at:String):Boolean {
            if(value.optBoolean("archived")||value.optString("endDate").isNotEmpty()||PatientDates.daysBetween(value.optString("startDate"),at)==null)return false
            val pauses=value.getJSONArray("pauses")
            return (0 until pauses.length()).none {val p=pauses.getJSONObject(it)
                p.getString("start")<=at&&(p.getString("end").isEmpty()||at<p.getString("end"))}
        }
        data class Metrics(val elapsedDays:Long,val activeDays:Long,val pausedDays:Long,val completedVisits:Int,
            val knownActualMs:Long,val unknownDurations:Int,val daysSinceVisit:Long?,val daysUntilPlanned:Long?)
        fun completedVisits(id:String,sessions:List<RehabDatabase.Record>,reference:String,zone:TimeZone):List<RehabDatabase.Record> {
            require(PatientDates.parse(reference)!=null)
            // A historical day includes completed visits through the end of that civil day.
            // Unfinished sessions / unknown duration are never turned into device uptime.
            val selected=sessions.filter{it.value.optString("period")==id&&it.value.optString("state")=="complete"}
            require(selected.map{it.id}.distinct().size==selected.size){"DUPLICATE_VISIT"}
            return selected.filter {val v=it.value;val start=v.optLong("start",-1);val end=v.optLong("end",-1)
                start>0&&end>=start&&PatientDates.today(end,zone)<=reference}
        }
        fun metrics(id:String,value:JSONObject,sessions:List<RehabDatabase.Record>,reference:String,zone:TimeZone):Metrics {
            val duration=RehabilitationStore.duration(value,reference)
            val visits=completedVisits(id,sessions,reference,zone)
            var actual=0L;var unknown=0
            for(visit in visits) {
                val raw=visit.value.opt("actualMs")
                if((raw is Int||raw is Long)&&(raw as Number).toLong()>=0) {
                    val ms=raw.toLong();require(actual<=Long.MAX_VALUE-ms){"DURATION_OVERFLOW"};actual+=ms
                }else unknown++
            }
            val last=visits.maxOfOrNull{it.value.getLong("end")}
            val planned=value.getString("plannedEndDate")
            val until=if(planned.isEmpty())null else PatientDates.daysBetween(reference,planned)?:PatientDates.daysBetween(planned,reference)?.let{-it}
            return Metrics(duration.elapsed,duration.active,duration.paused,visits.size,actual,unknown,
                last?.let{PatientDates.daysBetween(PatientDates.today(it,zone),reference)},until)
        }
        private fun source(v:JSONObject)=JSONObject().also {out->keys.forEach{out.put(it,v.get(it))}}
        private fun canonical(v:JSONObject)=JSONArray().also{out->keys.forEach{k->
            if(k=="pauses") {val ps=v.getJSONArray(k);out.put(JSONArray().also{a->for(i in 0 until ps.length()){val p=ps.getJSONObject(i);a.put(JSONArray().put(p.getString("start")).put(p.getString("end")))}})}
            else out.put(v.get(k))
        }}.toString()
    }
    fun list(owner:String)=db.list(owner,"period").filter{it.value.optString("module")==MODULE}
    fun history(owner:String,id:String)=db.list(owner,"observation").filter{it.value.optString("module")=="therapy_course_audit"&&it.value.optString("record")==id}.asReversed().sortedByDescending{it.value.optLong("at")}
    fun startVisit(owner:String,id:String,visit:String,at:Long,elapsed:Long,boot:Int,role:String):Long=db.atomic {
        require(role=="local_pin"){"ACCESS_DENIED"}
        require(UUID.fromString(visit).toString()==visit&&at>0&&elapsed>=0)
        check(db.list(owner,"state").firstOrNull{it.id=="patient"}?.value?.optBoolean("archived")!=true){"PATIENT_ARCHIVED"}
        val course=list(owner).first{it.id==id};check(canStart(course.value,PatientDates.today(at))){"COURSE_NOT_ACTIVE"}
        val sessions=db.list(owner,"session")
        check(sessions.none{it.value.optString("state")=="active"}){"ACTIVE_VISIT"}
        val value=JSONObject().put("module",MODULE).put("period",id).put("state","active").put("start",at)
            .put("zone",TimeZone.getDefault().id).put("elapsedStart",elapsed).put("boot",boot)
        val revision=db.put(owner,"session",visit,0,value)
        visitAudit(owner,visit,0,revision,null,value);revision
    }
    fun finishVisit(owner:String,visit:String,expected:Long,notes:String,at:Long,elapsed:Long,boot:Int,role:String):Long=db.atomic {
        require(role=="local_pin"){"ACCESS_DENIED"}
        require(notes.length<=4000&&!notes.contains('\u0000')&&at>0&&elapsed>=0)
        val old=db.list(owner,"session").first{it.id==visit}
        check(old.revision==expected&&old.value.optString("module")==MODULE&&old.value.getString("state")=="active"){"VISIT_CONFLICT"}
        val next=JSONObject(old.value.toString()).put("state","complete").put("end",at).put("notes",notes)
        if(boot>=0&&old.value.getInt("boot")==boot&&elapsed>=old.value.getLong("elapsedStart"))
            next.put("actualMs",elapsed-old.value.getLong("elapsedStart")).put("elapsedEnd",elapsed)
        else next.put("actualMs",JSONObject.NULL).put("durationNeedsReview",true)
        if(at<old.value.getLong("start"))next.put("clockNeedsReview",true)
        val revision=db.put(owner,"session",visit,expected,next)
        visitAudit(owner,visit,expected,revision,old.value,next);revision
    }
    private fun visitAudit(owner:String,id:String,beforeRevision:Long,afterRevision:Long,before:JSONObject?,after:JSONObject) {
        val version=runCatching{context.packageManager.getPackageInfo("com.rehab2",0).versionName}.getOrNull().orEmpty()
        db.put(owner,"observation","visit_audit_${UUID.randomUUID()}",0,JSONObject().put("module","therapy_visit_audit").put("schema",1)
            .put("record",id).put("period",after.getString("period")).put("at",System.currentTimeMillis()).put("clock","device_unverified")
            .put("apk",version).put("device",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL)
            .put("actor","unknown").put("role","local_pin").put("source","manual").put("beforeRevision",beforeRevision).put("afterRevision",afterRevision)
            .put("before",before?:JSONObject.NULL).put("after",after))
    }
    fun save(owner:String,id:String,expected:Long,input:JSONObject,transaction:String,role:String):Long=db.atomic {
        require(role=="local_pin"){"ACCESS_DENIED"};require(UUID.fromString(id).toString()==id&&UUID.fromString(transaction).toString()==transaction)
        check(db.list(owner,"state").firstOrNull{it.id=="patient"}?.value?.optBoolean("archived")!=true){"PATIENT_ARCHIVED"}
        val next=validated(input,PatientDates.today());val request=JSONArray().put(id).put(expected).put(canonical(next)).toString()
        val prior=db.list(owner,"observation").firstOrNull{it.id=="therapy_audit_$transaction"}
        if(prior!=null){check(prior.value.getString("request")==request){"TRANSACTION_CONFLICT"};return@atomic prior.value.getLong("afterRevision")}
        val old=list(owner).firstOrNull{it.id==id};check((old?.revision?:0)==expected){"REVISION_CONFLICT"}
        if(old!=null&&canonical(source(old.value))==canonical(next))return@atomic old.revision
        // Source corrections cannot silently move an ongoing timer to another care course.
        check(db.list(owner,"session").none{it.value.optString("period")==id&&it.value.optString("state")=="active"}){"ACTIVE_VISIT"}
        val value=JSONObject(old?.value?.toString()?:"{}");keys.forEach{value.put(it,next.get(it))}
        value.put("module",MODULE).put("schema",1).put("precision","date").put("state",if(next.getString("endDate").isEmpty())"active" else "complete")
        val revision=db.put(owner,"period",id,expected,value)
        val version=runCatching{context.packageManager.getPackageInfo("com.rehab2",0).versionName}.getOrNull().orEmpty()
        db.put(owner,"observation","therapy_audit_$transaction",0,JSONObject().put("module","therapy_course_audit").put("schema",1)
            .put("record",id).put("transaction",transaction).put("at",System.currentTimeMillis()).put("clock","device_unverified")
            .put("actor","unknown").put("role",role).put("source","manual").put("apk",version)
            .put("device",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL)
            .put("beforeRevision",expected).put("afterRevision",revision).put("before",old?.value?.let{source(it)}?:JSONObject.NULL).put("after",next).put("request",request))
        revision
    }
}
