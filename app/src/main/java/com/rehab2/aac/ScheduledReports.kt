package com.rehab2.aac

import android.content.Context
import com.rehab2.settings.L10n
import com.rehab2.rehabilitation.LearningRepository
import com.rehab2.rehabilitation.PersonalGuide
import java.util.TimeZone

internal object ScheduledReports {
    val defaults=mapOf("interim" to "10:00,14:00,17:00","evening" to "20:00","weekly" to "20:30")
    /** Only wall-clock times are shared. Keep opt-in, destinations, queue
     * permissions and delivery watermarks on the device. */
    internal fun applyTimes(c:Context,owner:String,kind:String,prior:String,data:String,allowed:()->Unit){
        val p=LiveReporting.reportingPrefs(c,owner)
        com.rehab2.data.ProfileFields.validate("reporting",kind,data)
        synchronized(p){
            allowed()
            val old=p.getString("times.$kind",null)?.let{com.rehab2.data.ProfileFields.schedule(kind,it)}?:""
            check(old==prior && owner==LiveReporting.owner(c))
            check(p.edit().putString("times.$kind",data).commit())
        }
    }
    fun addresses(c:Context)=AacEmailRecipients.load(c).map{it.trim()}.filter{it.isNotBlank()}.distinctBy{L10n.recipientKey(it)}
    internal fun approvedLanguages(c:Context,profile:String):Set<String>{
        val prefs=LiveReporting.reportingPrefs(c,profile)
        if(profile!=LiveReporting.owner(c))return emptySet()
        val local=addresses(c).map(L10n::recipientKey).toSet()
        val enabled=defaults.keys.filter{prefs.getLong("enabled.$it",0)>0}
        val targets=enabled.flatMap{prefs.getStringSet("to.$it",emptySet()).orEmpty()}
        return if(profile==LiveReporting.owner(c))local.intersect(targets.toSet()) else emptySet()
    }
    fun scope(c:Context,kind:String):List<String>{
        val allowed=LiveReporting.prefs(c).getStringSet("to.$kind",emptySet()).orEmpty()
        return addresses(c).filter{L10n.recipientKey(it) in allowed}
    }
    fun allowed(c:Context,owner:String,kind:String,config:Long,targets:List<String>):Boolean {
        if(kind !in defaults || config<=0 || owner!=LiveReporting.owner(c))return false
        val p=LiveReporting.prefs(c)
        return p.getLong("enabled.$kind",0)==config && targets.isNotEmpty() &&
            scope(c,kind).containsAll(targets) && owner==LiveReporting.owner(c)
    }

    internal fun measuredMs(intervals:List<com.rehab2.patient.PatientDates.Interval>,from:Long):Long {
        var last=from
        var measured=0L
        for(span in intervals.sortedBy{it.start}){
            measured+=(span.end-maxOf(last,span.start)).coerceAtLeast(0L)
            last=maxOf(last,span.end)
        }
        return measured
    }

    /** Counts only. Never copy a transcript, name, raw diagnostic or patient image into a digest. */
    fun digest(c:Context,owner:String,kind:String,from:Long,to:Long):Map<String,String>{
        require(owner==LiveReporting.owner(c) && kind in defaults)
        val drafts=DevelopmentDrafts.rows(c,owner).filter{it.optLong("createdAt") in from until to}
        return LearningRepository(c).use{repo->
            val guide=PersonalGuide(repo.db,owner)
            val consent=guide.permission()
            val events=com.rehab2.rehabilitation.GuideExchange.report(repo.db,owner,from,to)
            val measured=measuredMs(guide.intervals(from,to).values.flatten(),from)
            val enabled=consent.enabled
            val learned=if(enabled)ReactionStore(repo.db,owner).state() else null
            check(owner==LiveReporting.owner(c) && guide.permission()==consent)
            L10n.supported().associateWith{lang->
                fun n(v:Number)=L10n.number(v,lang)
                buildString{
                    appendLine(L10n.text("summary.$kind",lang))
                    appendLine(L10n.date(from,lang)+" – "+L10n.date(to,lang))
                    appendLine(L10n.text("summary.drafts",lang,"all" to n(drafts.size),
                        "pending" to n(drafts.count{it.optString("state")=="pending"})))
                    if(enabled)append(L10n.text("summary.stats",lang,
                        "seconds" to n(measured/1000),
                        "practice" to n(events.count{it.optString("module") in setOf("practice","games","learning")}),
                        "stops" to n(events.count{it.optString("outcome") in setOf("STOPPED","DECLINED")}),
                        "music" to n(events.count{it.optString("module")=="music" && it.optString("outcome")=="PLAYED"}),
                        "video" to n(events.count{it.optString("module")=="video"})))
                    if(learned!=null)append(learning(learned,from,to,lang))
                }
            }
        }
    }

    /** Counts of her own answers. A movement is reported, never translated into a wish. */
    internal fun learning(state:org.json.JSONObject,from:Long,to:Long,lang:String)=buildString {
        val yes=ReactionRules.reliability(state,"yes",from,to)
        val no=ReactionRules.reliability(state,"no",from,to)
        if(yes.second+no.second>0)append("\n"+L10n.text("summary.checks",lang,"yes" to "${yes.first}/${yes.second}","no" to "${no.first}/${no.second}"))
        for((movement,counts) in ReactionRules.observed(state,from,to))append("\n"+L10n.text("summary.movement",lang,
            "movement" to L10n.text("screen.review.movement."+movement,lang),"yes" to (counts["yes"]?:0).toString(),
            "no" to (counts["no"]?:0).toString(),"unclear" to (counts["dont_understand"]?:0).toString()))
    }
    fun tick(c:Context,owner:String,queue:(String,String,Long,Long,List<String>,Map<String,String>)->Boolean) {
        if(owner!=LiveReporting.owner(c))return
        val p=LiveReporting.prefs(c)
        val now=System.currentTimeMillis()
        for((kind,default) in defaults){
            val config=p.getLong("enabled.$kind",0)
            if(config<=0)continue
            val last=p.getLong("last.$kind",0)
            val times=p.getString("times.$kind",default)?:default
            val zone=TimeZone.getDefault()
            val interval=ReportClock.window(config,last,now,times,kind=="weekly",zone)
            if(interval.isEmpty())continue
            val (from,at)=interval
            val targets=scope(c,kind)
            if(!allowed(c,owner,kind,config,targets))continue
            val body=digest(c,owner,kind,from,at)
            val id=java.util.UUID.nameUUIDFromBytes("summary|$owner|$kind|$at".toByteArray()).toString()
            fun current()=allowed(c,owner,kind,config,targets) &&
                p.getString("times.$kind",default)==times && p.getLong("last.$kind",0)==last &&
                zone==TimeZone.getDefault()
            if(current() && queue(id,kind,config,at,targets,body))synchronized(p){
                if(current())check(p.edit().putLong("last.$kind",at).commit())
            }
        }
    }
}
