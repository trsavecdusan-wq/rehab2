package com.rehab2.patient

import com.rehab2.data.RehabDatabase
import com.rehab2.settings.ReportDates
import org.json.JSONObject
import java.util.TimeZone
import java.util.UUID

/** Observed, explicitly enabled foreground intervals. Never derives use from device uptime,
 * old result durations, installation dates or time spent on a menu. */
object PatientUsage {
    const val MODULE="usage_intervals"
    const val MAX_SEGMENT_MS=120000L
    val activities=setOf("learning","communication","game","drawing","music")
    private val fields=setOf("id","permissionRevision","start","observedEnd","elapsedStart","elapsedEnd","run","endRun","state")
    data class Clock(val wall:Long,val elapsed:Long,val run:String)
    data class Metrics(val startedOn:String,val daysSinceStart:Long?,val activeDays:Int,val totalMs:Long?,
        val averageMs:Long?,val byActivity:Map<String,Long>,val byDay:Map<String,Long>,val firstObserved:Long?,
        val lastObserved:Long?,val uncertain:Int)

    /** A collector belongs to one activity instance and one permission revision. Closed
     * intervals are immutable; a lost process never resumes an unclosed interval. */
    class Collector(val owner:String,val activity:String,val session:String,val permissionRevision:Long) {
        private var start:Clock?=null
        init {uuid(owner);uuid(session);require(activity in activities&&permissionRevision>0)}
        fun begin(clock:Clock):Boolean {if(start!=null)return false;start=clock;return true}
        fun checkpoint(clock:Clock):JSONObject? = finish(clock,true)
        fun pause(clock:Clock):JSONObject? = finish(clock,false)
        private fun finish(clock:Clock,keep:Boolean):JSONObject? {
            val first=start?:return null;start=if(keep)clock else null
            if(first.run==clock.run&&clock.elapsed==first.elapsed&&clock.wall==first.wall)return null
            val elapsed=clock.elapsed-first.elapsed
            val measured=first.run==clock.run&&elapsed in 1..MAX_SEGMENT_MS&&
                clock.wall>0&&first.wall>0&&kotlin.math.abs((clock.wall-first.wall)-elapsed)<=2000
            return JSONObject().put("id",UUID.randomUUID().toString()).put("permissionRevision",permissionRevision)
                .put("start",first.wall).put("observedEnd",clock.wall).put("elapsedStart",first.elapsed).put("elapsedEnd",clock.elapsed)
                .put("run",first.run).put("endRun",clock.run).put("state",if(measured)"measured" else "uncertain")
        }
    }
    private fun uuid(value:String){require(UUID.fromString(value).toString()==value)}
    private fun integer(v:JSONObject,key:String):Long {
        val n=v.get(key);require(n is Int||n is Long);return (n as Number).toLong()
    }
    /** Revalidate at storage/report boundaries; transport fields cannot assert trusted duration. */
    fun interval(value:JSONObject):PatientDates.Interval? {
        require(value.keys().asSequence().toSet()==fields){"USAGE_FIELDS"}
        uuid(value.getString("id"));uuid(value.getString("run"));uuid(value.getString("endRun"))
        require(integer(value,"permissionRevision")>0)
        val start=integer(value,"start");val observedEnd=integer(value,"observedEnd")
        val a=integer(value,"elapsedStart");val b=integer(value,"elapsedEnd")
        require(start>0&&observedEnd>0&&a>=0&&b>=0)
        require(value.getString("state") in setOf("measured","uncertain"))
        if(value.getString("state")=="uncertain")return null
        val elapsed=b-a
        require(value.getString("run")==value.getString("endRun")&&elapsed in 1..MAX_SEGMENT_MS)
        require(kotlin.math.abs((observedEnd-start)-elapsed)<=2000)
        require(start<=Long.MAX_VALUE-elapsed)
        // Preserve observedEnd in the record. Calendar attribution uses the recorded
        // start plus the monotonic duration (device clock, not a trusted server clock).
        return PatientDates.Interval(start,start+elapsed)
    }
    fun canonicalSegment(value:JSONObject):String {interval(value);return org.json.JSONArray(fields.sorted().map{value.get(it)}).toString()}
    fun metrics(owner:String,records:List<RehabDatabase.Record>,startedOn:String,reference:String,zone:TimeZone):Metrics {
        uuid(owner);require(PatientDates.parse(reference)!=null&&records.size<=10000)
        require(startedOn.isEmpty()||PatientDates.parse(startedOn)!=null)
        val limit=ReportDates.dayEnd(ReportDates.calendarDay(reference,zone),zone)+1
        val all=mutableListOf<PatientDates.Interval>();val modules=linkedMapOf<String,MutableList<PatientDates.Interval>>()
        val days=linkedMapOf<String,MutableList<PatientDates.Interval>>();var uncertain=0;var count=0
        // A replay of an identical observation is harmless. A conflicting UUID
        // has no reliable winner: exclude both spans independent of device order.
        data class Seen(val activity:String,val session:String,val raw:JSONObject,val span:PatientDates.Interval?)
        val observed=linkedMapOf<String,Seen>()
        val conflicts=hashSetOf<String>()
        for(row in records) {
            val v=row.value;if(v.optString("module")!=MODULE)continue
            try {
                require(v.getInt("schema")==1&&v.getString("owner")==owner)
                val activity=v.getString("activity");require(activity in activities);uuid(v.getString("session"))
                val segments=v.getJSONArray("segments");require(segments.length()<=1000)
                for(i in 0 until segments.length()) {
                    count++;require(count<=100000){"USAGE_LIMIT"}
                    val segment=segments.getJSONObject(i)
                    try {
                        val span=interval(segment)
                        val id=segment.getString("id")
                        if(id in conflicts)continue
                        val prior=observed[id]
                        val session=v.getString("session")
                        if(prior==null)observed[id]=Seen(activity,session,segment,span)
                        else if(prior.activity!=activity || prior.session!=session ||
                                canonicalSegment(prior.raw)!=canonicalSegment(segment)){
                            observed.remove(id)
                            conflicts.add(id)
                            uncertain++
                        }
                    }catch(_:IllegalArgumentException){uncertain++}catch(_:org.json.JSONException){uncertain++}
                }
            }catch(_:IllegalArgumentException){uncertain++}catch(_:org.json.JSONException){uncertain++}
        }
        for((activity,_,segment,span) in observed.values){
            if(span==null){if(segment.getLong("start")<limit)uncertain++;continue}
            val clipped=PatientDates.Interval(span.start,minOf(span.end,limit))
            if(clipped.end<=clipped.start)continue
            all.add(clipped);modules.getOrPut(activity){mutableListOf()}.add(clipped)
            var cursor=clipped.start
            while(cursor<clipped.end) {
                val day=PatientDates.today(cursor,zone)
                val end=minOf(clipped.end,ReportDates.dayEnd(cursor,zone)+1)
                check(end>cursor)
                days.getOrPut(day){mutableListOf()}.add(PatientDates.Interval(cursor,end))
                cursor=end
            }
        }
        val total=if(all.isEmpty())null else PatientDates.union(all)
        return Metrics(startedOn,if(startedOn.isEmpty())null else PatientDates.daysBetween(startedOn,reference),days.size,total,
            total?.let{it/days.size},modules.mapValues{PatientDates.union(it.value)},days.toSortedMap().mapValues{PatientDates.union(it.value)},
            all.minOfOrNull{it.start},all.maxOfOrNull{it.end-1},uncertain)
    }
}
