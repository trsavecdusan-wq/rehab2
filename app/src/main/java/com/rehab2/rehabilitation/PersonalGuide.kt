package com.rehab2.rehabilitation

import com.rehab2.data.RehabDatabase
import com.rehab2.patient.UsageStore
import org.json.JSONArray
import org.json.JSONObject

/** Compact encrypted history. A permission revision change invalidates pending writes. */
class PersonalGuide(private val db:RehabDatabase,private val owner:String) {
    companion object {
        val games=setOf("durak","easy","memory","objects","sorting","shapes","routine","puzzle","lesson")
        private const val KEY="individual_guide"
    }
    private fun row()=db.list(owner,"state").firstOrNull{it.id==KEY}
    fun permission()=UsageStore(db).permission(owner)
    fun since()=row()?.value?.optLong("since")?:0L
    fun reset()=db.atomic {
        val old=row()
        val value=old?.value?:JSONObject()
        db.put(owner,"state",KEY,old?.revision?:0,value.put("since",System.currentTimeMillis()))
    }
    fun events(includeBeforeReset:Boolean=false):List<JSONObject>{
        val p=permission()
        if(!p.enabled)return emptyList()
        val value=row()?.value?:return emptyList()
        if(value.optLong("revision")!=p.revision)return emptyList()
        val entries=value.optJSONArray("events")?:return emptyList()
        return (0 until entries.length()).mapNotNull{entries.optJSONObject(it)}.filter{includeBeforeReset||it.optLong("at")>value.optLong("since")}
    }
    private fun append(event:JSONObject,p:UsageStore.Permission,started:Long)=db.atomic {
        if(!p.enabled||permission()!=p)return@atomic
        val old=row()
        val value=old?.value?:JSONObject()
        if(started<=value.optLong("since"))return@atomic
        val entries=if(value.optLong("revision")==p.revision)value.optJSONArray("events")?:JSONArray() else JSONArray()
        while(entries.length()>=512)entries.remove(0)
        entries.put(event.put("at",System.currentTimeMillis()))
        db.put(owner,"state",KEY,old?.revision?:0,value.put("events",entries).put("revision",p.revision))
    }
    fun practice(raw:String,lang:String,shared:Boolean,p:UsageStore.Permission,started:Long){
        require(raw.length<=512)
        val v=JSONObject(raw)
        val kind=v.getString("kind")
        require(kind in games && (shared||kind!="lesson"))
        val outcome=v.getString("outcome")
        require(outcome in setOf("STOPPED","DECLINED","COMPLETED","WON","LOST","DRAW"))
        val event=JSONObject().put("module","practice").put("exercise",kind).put("language",lang)
            .put("shared",shared).put("outcome",outcome).put("durationMs",v.getLong("ms").coerceIn(0L,86400000L))
            .put("level",v.getInt("level").coerceIn(2,3))
        for(k in listOf("correct","help","errors","attempts"))event.put(k,v.optInt(k).coerceIn(0,1000))
        append(event,p,started)
    }
    fun choice(kind:String,lang:String,p:UsageStore.Permission,started:Long){
        require(kind in LearningCatalog.categories+listOf("games","social","communication","puzzle","drawing","music"))
        append(JSONObject().put("module","choice").put("exercise",kind).put("language",lang).put("outcome","CHOSEN"),p,started)
    }
    fun video(id:String,lang:String){
        require(id.matches(Regex("[0-9a-f]{64}")))
        val started=System.currentTimeMillis()
        append(JSONObject().put("module","video").put("source",id).put("language",lang),permission(),started)
    }
    fun music(id:String,done:Boolean,p:UsageStore.Permission,started:Long){
        require(id.length in 1..96)
        append(JSONObject().put("module","music").put("exercise","music").put("track",id)
            .put("outcome",if(done)"COMPLETED" else "PLAYED"),p,started)
    }
    /** Only measured foreground segments contribute. Ignore uncertainty rather than invent duration. */
    fun intervals(from:Long,to:Long):Map<String,List<com.rehab2.patient.PatientDates.Interval>>{
        val p=permission()
        if(!p.enabled)return emptyMap()
        val out=mutableMapOf<String,MutableList<com.rehab2.patient.PatientDates.Interval>>()
        for(row in db.list(owner,"observation")){
            val v=row.value
            if(v.optString("module")!=com.rehab2.patient.PatientUsage.MODULE||v.optString("owner")!=owner)continue
            val k=v.optString("activity")
            if(k !in com.rehab2.patient.PatientUsage.activities)continue
            val parts=v.optJSONArray("segments")?:continue
            for(i in 0 until parts.length()){
                val part=parts.optJSONObject(i)?:continue
                if(part.optLong("permissionRevision")!=p.revision)continue
                val span=runCatching{com.rehab2.patient.PatientUsage.interval(part)}.getOrNull()?:continue
                val start=maxOf(span.start,from)
                val end=minOf(span.end,to)
                if(end>start)out.getOrPut(k){mutableListOf()}.add(com.rehab2.patient.PatientDates.Interval(start,end))
            }
        }
        return out
    }
    fun recommendations(ids:List<String>,favorites:Set<String>)=ActivityGuide.recommendations(events(),ids,favorites)
    fun levels(lang:String,shared:Boolean)=ActivityGuide.levels(events(),lang,shared)
}
