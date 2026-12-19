package com.rehab2.rehabilitation

import org.json.JSONObject

/** Device-local session attribution. No mode is inherited from another profile or process. */
object ChoiceOrigin {
    val modes=listOf("unknown","patient","assistant","demo")
    private val sources=modes+listOf("automatic","joint")
    private val contexts=listOf("ambient","call","menu","individual","joint","media")
    private var owner=""
    private var generation=0L
    @Synchronized fun end(){
        generation++
        owner="";mode="unknown";began=0;expires=0
        forget()
    }
    /** Invalidate work captured before a permission edit or reset without silently
     * granting a new role or extending the current session. A rolled-back edit
     * may discard a suggestion, but must never resurrect the previous ticket. */
    @Synchronized fun invalidate(profile:String) {
        if(profile==owner) {
            generation++
            forget()
        }
    }
    @Synchronized fun ticket(profile:String):Long?=generation.takeIf{current(profile)=="patient"}
    @Synchronized fun accepts(profile:String,ticket:Long)=ticket==generation && current(profile)=="patient"
    private var mode="unknown"
    private var began=0L
    private var expires=0L
    private var previous=""
    private var lastContext=""
    private var lastAt=0L
    private var lastRevision=0L

    /** Preserve even unknown/helper origin across asynchronous photo loads.
     * Returning to the same role after a switch is still a different session. */
    class Activity internal constructor(private val profile:String,private val role:String,private val epoch:Long){
        fun currentFor(owner:String)=synchronized(ChoiceOrigin){
            owner==profile && epoch==generation && current(owner)==role
        }
        fun personalized(owner:String,tracking:Boolean,manual:Boolean)=
            tracking && !manual && role=="patient" && currentFor(owner)
    }
    @Synchronized fun activity(profile:String)=Activity(profile,current(profile),generation)

    @Synchronized fun begin(profile:String,role:String){
        require(profile.isNotBlank() && role in modes)
        generation++
        owner=profile;mode=role;began=System.currentTimeMillis()
        // Count deep sleep as well. A tablet left idle must not resume
        // attributing a different person's gestures to the previous patient.
        expires=android.os.SystemClock.elapsedRealtime()+30L*60*1000L
        forget()
    }
    @Synchronized fun forget(){previous="";lastContext="";lastAt=0;lastRevision=0}
    @Synchronized fun remainingMs(profile:String):Long {
        if(profile!=owner || mode=="unknown")return 0L
        val remaining=expires-android.os.SystemClock.elapsedRealtime()
        if(remaining !in 1L..1800000L){end();return 0L}
        return remaining
    }
    @Synchronized fun current(profile:String):String =
        if(remainingMs(profile)>0)mode else "unknown"
    @Synchronized fun previous(profile:String,channel:String,rev:Long,cut:Long):String {
        if(current(profile)!="patient" || lastContext!=channel || lastRevision!=rev || lastAt<=cut ||
            System.currentTimeMillis()-lastAt !in 0..120000)return ""
        return previous
    }
    @Synchronized fun remember(profile:String,channel:String,rev:Long,id:String,at:Long){
        if(current(profile)=="patient" && at>=began){
            previous=id;lastContext=channel;lastRevision=rev;lastAt=at
        }
    }
    @Synchronized fun annotate(v:JSONObject,profile:String,started:Long,context:String,automatic:Boolean=false):JSONObject{
        require(context in contexts)
        val actor=when{
            automatic->"automatic"
            context=="joint"->"joint"
            started<began->"unknown"
            else->current(profile)
        }
        return v.put("proof",2).put("actor",actor).put("context",context)
    }
    fun project(v:JSONObject,out:JSONObject){
        if(!v.has("proof")){
            require(!v.has("actor") && !v.has("context") && !v.has("previous"))
            return
        }
        val actor=v.getString("actor")
        val context=v.getString("context")
        require(v.get("proof")==2 && actor in sources && context in contexts)
        // The receiving tablet checks the same relationships as the producer.
        // A contribution to a joint game may adjust that game only.
        require(when(out.getString("module")){
            "practice"->{
                val joint=out.getBoolean("shared")
                context==(if(joint)"joint" else "individual") &&
                    (actor!="joint" || joint) && actor!="automatic" &&
                    (actor!="patient" || out.getInt("attempts")>0) &&
                    (out.getString("exercise")!="lesson" || joint)
            }
            "games","learning"->context=="individual" && actor in modes
            "choice"->context=="menu" && actor in modes
            "answer"->context in listOf("ambient","call") && actor=="patient"
            "video"->context=="media" && actor=="patient"
            "music"->context=="media" && actor==(if(out.getString("outcome")=="CHOSEN")"patient" else "automatic")
            else->false
        })
        // A failed prompt is not a trusted independent exercise. Keep the
        // original actor locally, but do not grant older readers a learning
        // signal or add a new wire field without a negotiated protocol.
        val eligible=out.optString("module")!="learning" || !v.optBoolean("promptUnavailable")
        if(eligible || actor!="patient")out.put("proof",2).put("actor",actor).put("context",context)
        if(v.has("previous")){
            require(v.optString("module")=="answer" && v.getString("previous") in PersonalGuide.answerIds)
            out.put("previous",v.getString("previous"))
        }
    }
    fun finishEvidence(row:JSONObject,profile:String,token:Long?){
        // A paused exercise can outlive its actor, including across a process restart.
        // Never promote unknown or assisted history to independent practice.
        if(row.optString("actor")=="patient" && (token==null || !accepts(profile,token)))
            row.put("actor","unknown")
    }
    fun patientEvidence(v:JSONObject):Boolean {
        val proof=v.opt("proof")
        return (proof==2 || proof==2L) && v.opt("actor")=="patient"
    }
    fun personal(v:JSONObject)=patientEvidence(v) && (!v.has("shared") || v.opt("shared")==false) &&
        !(v.optString("module")=="learning" && (v.optBoolean("promptUnavailable") ||
            (v.optString("outcome")=="COMPLETED" && v.optInt("correct")==0 && v.optInt("incorrect")==0))) &&
        v.optString("context") in contexts && v.optString("context")!="joint"
    fun confirmed(v:JSONObject)=personal(v) && when(v.optString("module")){
        "answer"->v.optString("context") in listOf("ambient","call") && v.optString("outcome")=="CHOSEN"
        "choice"->v.optString("context")=="menu" && v.optString("outcome")=="CHOSEN"
        "music","video"->v.optString("context")=="media" && v.optString("outcome")=="CHOSEN"
        else->false
    }

    /** Snapshot before queuing work. A renewed role or grant cannot adopt an older proposal. */
    class Training internal constructor(private val profile:String,val token:Long?,
            private val consent:com.rehab2.patient.UsageStore.Permission,val started:Long) {
        fun active(owner:String,p:com.rehab2.patient.UsageStore.Permission,reset:Long)=
            token!=null && owner==profile && consent.enabled && consent==p &&
                started>reset && accepts(owner,token)
        fun permits(owner:String,guide:PersonalGuide)=active(owner,guide.permission(),guide.since())
    }
    @Synchronized fun training(owner:String,p:com.rehab2.patient.UsageStore.Permission)=
        Training(owner,ticket(owner),p,System.currentTimeMillis())

    /** Capture authorization at the actual tap, never from a later player callback. */
    class MediaTap internal constructor(private val profile:String,private val actor:Long,
            private val revision:Long,private val target:String,val started:Long) {
        private val consumed=java.util.concurrent.atomic.AtomicBoolean()
        fun current(owner:String,p:com.rehab2.patient.UsageStore.Permission)=
            profile==owner && p.enabled && p.revision==revision && accepts(owner,actor)
        fun claim(owner:String,p:com.rehab2.patient.UsageStore.Permission,id:String)=
            consumed.compareAndSet(false,true) && id==target && current(owner,p)
    }
    fun mediaTap(owner:String,p:com.rehab2.patient.UsageStore.Permission,id:String):MediaTap? {
        if(id.isBlank() || !p.enabled)return null
        return MediaTap(owner,ticket(owner)?:return null,p.revision,id,System.currentTimeMillis())
    }
    /** Created only for a deliberate tap. Playback alone cannot create a preference. */
    class Reply(val owner:String,val ticket:Long,val id:String){
        private val consumed=java.util.concurrent.atomic.AtomicBoolean()
        fun completed(kind:String):Boolean {
            if(!consumed.compareAndSet(false,true))return false
            return kind=="completed" && id in PersonalGuide.answerIds && accepts(owner,ticket)
        }
    }

    /** Invalid evidence never deletes a clinical record. Only skip it for adaptation. */
    fun unambiguous(events:List<JSONObject>):List<JSONObject>{
        // No "first arrival wins" when the same event has conflicting evidence.
        // Filter after comparing copies so a different topic or actor cannot hide a conflict.
        val seen=mutableMapOf<String,JSONObject>()
        val disputed=mutableSetOf<String>()
        for(event in events){
            val key=event.opt("eventId") as? String?:continue
            if(key.isBlank() || key in disputed)continue
            val old=seen[key]
            if(old==null)seen[key]=event
            else if(!GuideExchange.same(event,old)){
                seen.remove(key)
                disputed.add(key)
            }
        }
        return seen.values.toList()
    }

    data class Reason(val frequency:Int,val recent:Int,val sequences:Int){
        val score get()=frequency*4+recent*2+sequences*3
    }
    /** One calculation for ranking and explanation, without conversation text. */
    fun reasons(events:List<JSONObject>,ids:List<String>,previous:String):Map<String,Reason>{
        if(ids.isEmpty() || ids.any{it !in PersonalGuide.answerIds})return emptyMap()
        val rows=unambiguous(events).filter{confirmed(it) && it.optString("module")=="answer" && it.optString("exercise") in ids}
            .sortedWith(compareBy<JSONObject>{it.optLong("at")}.thenBy{it.getString("eventId")}).takeLast(24)
        if(rows.size<3)return emptyMap()
        return ids.associateWith{id->
            var all=0;var recent=0;var transitions=0
            rows.forEachIndexed{i,r->
                if(r.getString("exercise")==id){
                    all++
                    if(i>=rows.size-6)recent++
                    if(previous in PersonalGuide.answerIds && r.optString("previous")==previous)transitions++
                }
            }
            Reason(all,recent,transitions)
        }
    }
    fun scores(events:List<JSONObject>,ids:List<String>,previous:String):Map<String,Int> =
        reasons(events,ids,previous).mapValues{it.value.score}
}
