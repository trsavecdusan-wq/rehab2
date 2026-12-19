package com.rehab2.patient

import com.rehab2.data.RehabDatabase
import org.json.JSONObject
import java.util.UUID

/** Two independent intervals: a completed control gesture and confirmed
 * playback. Their union, never their sum, contributes to activity time. */
class CommunicationClock(val owner:String,val approval:Approval) {
    data class Approval(val tracking:UsageStore.Permission,val revision:Long,val enabled:Boolean)
    companion object {
        private const val KEY="aac_duration_opt_in"
        fun approval(db:RehabDatabase,owner:String):Approval {
            val p=UsageStore(db).permission(owner)
            val row=db.record(owner,"state",KEY)
            return Approval(p,row?.revision?:0,p.enabled && row!=null &&
                row.value.opt("enabled")==true && row.value.optLong("tracking")==p.revision)
        }
        fun set(db:RehabDatabase,owner:String,old:Approval,on:Boolean,valid:()->Boolean)=db.atomic{
            check(valid() && old==approval(db,owner) && (!on || old.tracking.enabled))
            db.put(owner,"state",KEY,old.revision,JSONObject().put("enabled",on).put("tracking",old.tracking.revision))
            check(valid())
        }
    }
    init{require(approval.enabled && approval.tracking.enabled)}
    data class Part(val session:String,val segment:JSONObject)
    private var count=0
    private var session=UUID.randomUUID().toString()
    private var selectedAt:Long?=null
    private var speech:PatientUsage.Clock?=null
    fun select(now:Long){selectedAt=now}
    fun automatic(){selectedAt=null}
    fun start(clock:PatientUsage.Clock){
        val selection=selectedAt?:return
        selectedAt=null
        if(clock.elapsed-selection in 0..30000L && speech==null)speech=clock
    }
    fun stop(clock:PatientUsage.Clock):Part?{
        val begin=speech?:return null
        speech=null
        return span(begin,clock)
    }
    fun gesture(clock:PatientUsage.Clock,held:Long):Part?{
        if(held !in 1..10000L || held>clock.elapsed || held>=clock.wall)return null
        return span(clock.copy(wall=clock.wall-held,elapsed=clock.elapsed-held),clock)
    }
    private fun span(begin:PatientUsage.Clock,end:PatientUsage.Clock):Part?{
        if(end.elapsed-begin.elapsed !in 1..PatientUsage.MAX_SEGMENT_MS || begin.run!=end.run)return null
        if(count>=900){session=UUID.randomUUID().toString();count=0}
        val collector=PatientUsage.Collector(owner,"communication",session,approval.tracking.revision)
        collector.begin(begin)
        val segment=collector.pause(end)?:return null
        count++
        return Part(session,segment)
    }
    fun persist(db:RehabDatabase,part:Part,valid:()->Boolean)=db.atomic{
        check(valid() && approval==Companion.approval(db,owner))
        check(UsageStore(db).append(owner,"communication",part.session,part.segment))
        check(valid())
    }
}
