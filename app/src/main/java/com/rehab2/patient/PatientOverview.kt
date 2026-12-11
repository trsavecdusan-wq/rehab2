package com.rehab2.patient

import com.rehab2.data.RehabDatabase
import org.json.JSONObject
import java.util.TimeZone
import java.util.UUID

/** Read-only projection of one encrypted clinical snapshot, never a second patient register.
 * Historical calculations use the currently corrected source, not a reconstruction of what
 * was known on that date. Unknown/invalid dates are not replaced with the import/device date. */
object PatientOverview {
    val categories=listOf("health","rehabilitation","therapy","activity","settings","correction")
    data class Source(val owner:String,val number:Long,val birth:String,val periods:List<RehabDatabase.Record>,
        val sessions:List<RehabDatabase.Record>,val observations:List<RehabDatabase.Record>,val results:List<RehabDatabase.Record>,val states:List<RehabDatabase.Record>)
    data class Entry(val sourceKind:String,val sourceId:String,val revision:Long,val part:String,val category:String,
        val date:String,val time:String,val zone:String,val instant:Long?,val title:String,val detail:String?,val archived:Boolean,
        val actualMs:Long?,val originals:List<Pair<String,String>>) {
        val key:String get()="$sourceKind/$sourceId/$part"
    }
    data class Course(val record:RehabDatabase.Record,val metrics:TherapyCourseStore.Companion.Metrics)
    data class View(val owner:String,val reference:String,val from:String,val category:String,val zone:String,val includeArchived:Boolean,
        val age:Int?,val rehabilitationDays:Long?,val courses:List<Course>,val lastActivity:Long?,val entries:List<Entry>,val invalidSources:Int,val usage:PatientUsage.Metrics)

    fun source(expectedOwner:String,snapshot:JSONObject,birth:String):Source {
        require(UUID.fromString(expectedOwner).toString()==expectedOwner&&snapshot.getString("patient")==expectedOwner){"PATIENT_MISMATCH"}
        require(snapshot.getInt("schema")==1&&snapshot.getLong("number")>0)
        fun rows(kind:String):List<RehabDatabase.Record> {
            val array=snapshot.getJSONArray(kind);require(array.length()<=10000)
            val ids=hashSetOf<String>()
            return (0 until array.length()).map {val r=array.getJSONObject(it);val id=r.getString("id")
                require(ids.add(id)&&r.getLong("revision")>0){"INVALID_SOURCE_RECORD"}
                RehabDatabase.Record(id,r.getLong("revision"),JSONObject(r.getJSONObject("value").toString()))}
        }
        return Source(expectedOwner,snapshot.getLong("number"),birth,rows("period"),rows("session"),rows("observation"),rows("result"),rows("state"))
    }
    fun view(source:Source,reference:String,from:String,category:String,includeArchived:Boolean,zone:TimeZone):View {
        require(PatientDates.parse(reference)!=null&&(from.isEmpty()||PatientDates.daysBetween(from,reference)!=null)){"INVALID_DATE_RANGE"}
        require(category.isEmpty()||category in categories)
        require(zone.id in TimeZone.getAvailableIDs())
        val entries=mutableListOf<Entry>();val rehabilitation=mutableListOf<RehabDatabase.Record>();val courses=mutableListOf<Course>()
        val activity=mutableListOf<Long>();var invalid=0
        val parents=source.periods.associateBy{it.id}
        fun originals(value:JSONObject,fields:List<Pair<String,String>>)=fields.mapNotNull{(field,label)->value.optString(field).takeIf{it.isNotEmpty()}?.let{label to it}}
        fun add(record:RehabDatabase.Record,kind:String,part:String,cat:String,date:String,title:String,detail:String?=null,
            at:Long?=null,time:String="",sourceZone:String="",archived:Boolean=record.value.optBoolean("archived"),actual:Long?=null,original:List<Pair<String,String>> = emptyList()) {
            require(PatientDates.parse(date)!=null){"INVALID_SOURCE_DATE"}
            entries.add(Entry(kind,record.id,record.revision,part,cat,date,time,sourceZone,at,title,detail,archived,actual,original))
        }
        fun instant(record:RehabDatabase.Record,kind:String,part:String,cat:String,at:Long,title:String,detail:String?=null,
            archived:Boolean=false,actual:Long?=null,original:List<Pair<String,String>> = emptyList()) {
            require(at>0){"INVALID_SOURCE_INSTANT"}
            add(record,kind,part,cat,PatientDates.today(at,zone),title,detail,at,sourceZone=zone.id,archived=archived,actual=actual,original=original)
        }
        fun guarded(block:()->Unit) {
            val size=entries.size
            try{block()}catch(_:IllegalArgumentException){while(entries.size>size)entries.removeAt(entries.lastIndex);invalid++}
            catch(_:org.json.JSONException){while(entries.size>size)entries.removeAt(entries.lastIndex);invalid++}
        }
        for(r in source.observations)guarded {
            val v=r.value
            when(v.optString("module")) {
                "patient_health_event" -> {
                    require(v.getString("type") in PatientEventStore.types)
                    add(r,"observation","event","health",v.getString("date"),"patient.eventType."+v.getString("type"),time=v.optString("time"),sourceZone=v.optString("zone"),
                        original=originals(v,listOf("description" to "patient.eventField.description","notes" to "patient.eventField.notes","provider" to "patient.eventField.provider")))
                }
                "settings_audit" -> instant(r,"observation","change","settings",v.getLong("at"),"overview.settingsChange")
                "patient_event_audit","rehabilitation_audit","therapy_course_audit" -> instant(r,"observation","correction","correction",v.getLong("at"),
                    if(v.optLong("beforeRevision")==0L)"overview.sourceAdded" else "overview.sourceCorrected",
                    when(v.getString("module")){"patient_event_audit"->"overview.category.health";"rehabilitation_audit"->"overview.category.rehabilitation";else->"overview.category.therapy"})
            }
        }
        for(r in source.periods)guarded {
            val v=r.value;val module=v.optString("module");val isTherapy=module==TherapyCourseStore.MODULE
            if(module==RehabilitationStore.MODULE||isTherapy) {
                val cat=if(isTherapy)"therapy" else "rehabilitation";val detail=if(isTherapy)"therapy.type."+v.getString("type") else null
                if(isTherapy)require(v.getString("type") in TherapyCourseStore.types)
                val date=v.getString("startDate");val end=v.getString("endDate")
                require(end.isEmpty()||PatientDates.daysBetween(date,end)!=null)
                val metrics=if(isTherapy)TherapyCourseStore.metrics(r.id,v,source.sessions,reference,zone) else null
                val duration=RehabilitationStore.duration(v,reference) // validate intervals even for future/excluded records
                require(duration.active>=0)
                add(r,"period","start",cat,date,if(isTherapy)"therapy.start" else "rehab.start",detail,
                    original=originals(v,if(isTherapy)listOf("provider" to "therapy.provider","goals" to "therapy.goals","notes" to "patient.eventField.notes")
                        else listOf("provider" to "patient.eventField.provider","notes" to "patient.eventField.notes")))
                if(end.isNotEmpty())add(r,"period","end",cat,end,if(isTherapy)"overview.therapyEnded" else "overview.rehabEnded",detail)
                val pauses=v.getJSONArray("pauses")
                for(i in 0 until pauses.length()){val p=pauses.getJSONObject(i)
                    add(r,"period","pause_$i",cat,p.getString("start"),"rehab.pauseStart",detail)
                    if(p.getString("end").isNotEmpty())add(r,"period","resume_$i",cat,p.getString("end"),"rehab.pauseEnd",detail)
                }
                if((includeArchived||!v.optBoolean("archived"))&&date<=reference) {
                    if(isTherapy)courses.add(Course(r,requireNotNull(metrics))) else rehabilitation.add(r)
                }
            } else if(module.isEmpty()&&v.has("start")) {
                instant(r,"period","start","therapy",v.getLong("start"),"therapy.start","overview.legacy",archived=v.optBoolean("archived"))
                if(v.optString("state")=="complete"&&v.optLong("end")>0)instant(r,"period","end","therapy",v.getLong("end"),"therapy.end","overview.legacy",archived=v.optBoolean("archived"))
            }
        }
        for(r in source.sessions)guarded {
            val v=r.value;val parent=parents[v.optString("period")]?:return@guarded
            if(parent.value.optString("module") !in listOf("",TherapyCourseStore.MODULE))return@guarded
            if(v.optString("state")!="complete")return@guarded
            val start=v.getLong("start");val end=v.getLong("end");require(start>0&&end>=start)
            val raw=v.opt("actualMs");val actual=if(raw is Int||raw is Long)(raw as Number).toLong().takeIf{it>=0} else null
            val archived=parent.value.optBoolean("archived")
            instant(r,"session","visit","therapy",end,"overview.visit",archived=archived,actual=actual,original=originals(v,listOf("notes" to "patient.eventField.notes")))
            if((includeArchived||!archived)&&PatientDates.today(end,zone)<=reference)activity.add(end)
        }
        for(r in source.results)guarded {
            val v=r.value;val module=v.optString("module");if(module !in setOf("learning","games","drawing"))return@guarded
            val at=v.getLong("at")
            if(module=="games"||module=="drawing"){
                val result=if(module=="games")com.rehab2.rehabilitation.GameRecord.validate(source.owner,r.id,v) else com.rehab2.rehabilitation.DrawingRecord.validate(source.owner,r.id,v)
                // A 908 record has no update timestamp. Keep its known start, but never
                // attribute a later stored duration to an earlier historical report.
                val updated=v.optLong("updatedAt",0)
                val known=updated>=at&&updated>0&&PatientDates.today(updated,zone)<=reference
                instant(r,"result","activity","activity",at,if(module=="games")"games.${v.getString("exercise")}.title" else "drawing.title",
                    detail=if(known)"gameReport.outcome.${result.outcome.name}" else "gameReport.historyUnknown",
                    actual=if(known)result.actualDurationMs else null)
            }else instant(r,"result","activity","activity",at,"overview.learningActivity")
            if(PatientDates.today(at,zone)<=reference)activity.add(at)
        }
        var startedOn=""
        source.states.firstOrNull{it.id=="usage_settings"}?.let{r->guarded {
            val date=r.value.optString("startedOn")
            if(date.isNotEmpty()){require(PatientDates.parse(date)!=null);startedOn=date;add(r,"state","usage_start","activity",date,"usage.startedOn",archived=false)}
        }}
        val usage=PatientUsage.metrics(source.owner,source.observations,startedOn,reference,zone)
        usage.lastObserved?.let{activity.add(it)}
        val selected=entries.filter{it.date<=reference&&(from.isEmpty()||it.date>=from)&&(category.isEmpty()||it.category==category)&&(includeArchived||!it.archived)}
            .sortedWith(compareByDescending<Entry>{it.date}.thenByDescending{it.instant?:0L}.thenBy{it.key})
        require(selected.map{it.key}.distinct().size==selected.size){"DUPLICATE_TIMELINE_ENTRY"}
        // Union across courses counts concurrent rehabilitation days once, including archived
        // courses only when explicitly selected. Do not sum unrelated therapy timers or uptime.
        val days=if(rehabilitation.isEmpty())null else PatientDates.union(rehabilitation.flatMap{RehabilitationStore.intervals(it.value,reference)})
        return View(source.owner,reference,from,category,zone.id,includeArchived,PatientDates.age(source.birth,reference),days,courses,activity.maxOrNull(),selected,invalid,usage)
    }
}
