package com.rehab2.aac

import android.content.Context
import android.os.SystemClock
import com.rehab2.data.RehabDatabase
import com.rehab2.patient.UsageStore
import com.rehab2.rehabilitation.ChoiceOrigin
import com.rehab2.rehabilitation.LearningRepository
import com.rehab2.rehabilitation.PersonalGuide
import org.json.JSONArray
import org.json.JSONObject

/**
 * The app learns this patient's own movements; it never applies a general meaning of a face.
 * Evidence is one visible movement after a question together with the picture she then chose herself.
 * A rule has no effect until the caregiver confirms it, and even then it only marks a picture.
 */
object ReactionRules {
    @JvmField val movements=setOf("head_up_down","head_left_right","head_turn","gaze_away","smile","expression_change")
    @JvmField val answers=setOf("yes","no","dont_understand")
    const val AFTER_MS=20000L
    const val MINIMUM=5
    const val KEEP=240
    data class Rule(val movement:String,val answer:String,val hits:Int,val total:Int)

    /** A movement that started before the end of the question cannot be a reply to it. */
    @JvmStatic fun belongs(asked:Long,started:Long)=asked>0 && started>=asked && started-asked<=AFTER_MS

    @JvmStatic fun add(state:JSONObject,movement:String,answer:String,at:Long):JSONObject {
        require(movement in movements && answer in answers && at>0)
        val old=state.optJSONArray("pairs")?:JSONArray()
        val rows=(0 until old.length()).map{old.getJSONObject(it)}+JSONObject().put("m",movement).put("a",answer).put("at",at)
        return state.put("pairs",JSONArray(rows.takeLast(KEEP)))
    }
    private fun count(state:JSONObject,movement:String):Map<String,Int> {
        val rows=state.optJSONArray("pairs")?:return emptyMap()
        return (0 until rows.length()).map{rows.getJSONObject(it)}.filter{it.optString("m")==movement}
            .groupingBy{it.optString("a")}.eachCount().filterKeys{it in answers}
    }
    /** Five or more of her own answers, at least four in five the same. */
    @JvmStatic fun rule(state:JSONObject,movement:String):Rule? {
        val counts=count(state,movement)
        val best=counts.maxByOrNull{it.value}?:return null
        val total=counts.values.sum()
        return if(total>=MINIMUM && best.value*5>=total*4)Rule(movement,best.key,best.value,total) else null
    }
    /** The second choice contradicted her yes or no, so its movement must not teach anything. */
    @JvmStatic fun checked(state:JSONObject,answer:String,ok:Boolean,answeredAt:Long,at:Long):JSONObject {
        require(answer=="yes" || answer=="no")
        val old=state.optJSONArray("checks")?:JSONArray()
        val rows=(0 until old.length()).map{old.getJSONObject(it)}+JSONObject().put("a",answer).put("ok",ok).put("at",at)
        state.put("checks",JSONArray(rows.takeLast(KEEP)))
        val pairs=state.optJSONArray("pairs")
        if(!ok && pairs!=null && pairs.length()>0){
            val last=pairs.getJSONObject(pairs.length()-1)
            if(last.optString("a")==answer && last.optLong("at")>=answeredAt-1000)
                state.put("pairs",JSONArray((0 until pairs.length()-1).map{pairs.getJSONObject(it)}))
        }
        return state
    }
    /** Agreed and all checks of one answer in a period. */
    @JvmStatic fun reliability(state:JSONObject,answer:String,from:Long,to:Long):Pair<Int,Int> {
        val rows=state.optJSONArray("checks")?:return 0 to 0
        val mine=(0 until rows.length()).map{rows.getJSONObject(it)}.filter{it.optString("a")==answer && it.optLong("at") in from until to}
        return mine.count{it.optBoolean("ok")} to mine.size
    }
    /** How often each movement went with each of her answers in a period. */
    @JvmStatic fun observed(state:JSONObject,from:Long,to:Long):Map<String,Map<String,Int>> {
        val rows=state.optJSONArray("pairs")?:return emptyMap()
        return (0 until rows.length()).map{rows.getJSONObject(it)}.filter{it.optLong("at") in from until to && it.optString("m") in movements}
            .groupBy{it.optString("m")}.mapValues{(_,v)->v.groupingBy{it.optString("a")}.eachCount()}
    }
    /** A rejected rule returns only after twice as much evidence. */
    @JvmStatic fun suggestions(state:JSONObject):List<Rule> = movements.mapNotNull{rule(state,it)}.filter{r->
        val d=state.optJSONObject("decisions")?.optJSONObject(r.movement)
        d==null || d.optString("answer")!=r.answer || (d.optString("state")=="rejected" && r.total>=2*d.optInt("total"))
    }
    @JvmStatic fun decide(state:JSONObject,rule:Rule,approve:Boolean):JSONObject {
        val all=state.optJSONObject("decisions")?:JSONObject()
        all.put(rule.movement,JSONObject().put("answer",rule.answer).put("total",rule.total)
            .put("state",if(approve)"approved" else "rejected"))
        return state.put("decisions",all)
    }
    /** A confirmed meaning ends by itself when her later answers no longer support it. */
    @JvmStatic fun confirmed(state:JSONObject,movement:String):String? {
        val d=state.optJSONObject("decisions")?.optJSONObject(movement)?:return null
        if(d.optString("state")!="approved")return null
        return rule(state,movement)?.answer?.takeIf{it==d.optString("answer")}
    }
}

/** Encrypted per-patient state. A withdrawn permission or a learning reset empties it. */
class ReactionStore(private val db:RehabDatabase,private val owner:String) {
    private companion object{const val KEY="reaction_rules_v1"}
    private fun permission()=UsageStore(db).permission(owner)
    private fun since()=PersonalGuide(db,owner).since()
    private fun current(p:UsageStore.Permission):JSONObject {
        val value=db.record(owner,"state",KEY)?.value
        return if(value!=null && value.optLong("permission")==p.revision && value.optLong("since")==since())value
        else JSONObject().put("permission",p.revision).put("since",since())
    }
    fun state():JSONObject? {val p=permission();return if(p.enabled)current(p) else null}
    fun change(valid:()->Boolean,edit:(JSONObject)->JSONObject)=db.atomic {
        val p=permission()
        if(!p.enabled || !valid())return@atomic
        db.put(owner,"state",KEY,db.record(owner,"state",KEY)?.revision?:0,edit(current(p)))
        check(permission()==p && valid())
    }
}

/** One open question at a time. Holds no words, no picture and no frame. */
object ReactionLog {
    private val io=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var owner=""
    private var asked=0L
    private var ticket=0L
    private var movement=""
    private var hint:Pair<String,Long>?=null
    private var seen:Triple<String,String,Long>?=null
    fun question(c:Context,patient:String,endedAt:Long) {
        val early=synchronized(this){
            val actor=ChoiceOrigin.ticket(patient)
            hint=null;movement=""
            if(actor==null || patient.isBlank()){owner="";asked=0;return}
            owner=patient;ticket=actor;asked=endedAt
            seen.also{seen=null}
        }
        // In a call her reply can be seen before the words of the question arrive.
        if(early!=null && early.first==patient)movement(c,patient,early.second,early.third)
    }
    fun movement(c:Context,patient:String,event:String,startedAt:Long) {
        val at:Long
        synchronized(this){
            if(event !in ReactionRules.movements)return
            seen=Triple(patient,event,startedAt)
            if(patient!=owner || movement.isNotEmpty() ||
                !ReactionRules.belongs(asked,startedAt) || !ChoiceOrigin.accepts(patient,ticket))return
            movement=event;at=asked
        }
        val app=c.applicationContext
        io.execute{runCatching{
            val meaning=LearningRepository(app).use{ReactionStore(it.db,patient).state()?.let{s->ReactionRules.confirmed(s,event)}}?:return@runCatching
            synchronized(this){if(owner==patient && asked==at)hint=meaning to SystemClock.elapsedRealtime()}
        }}
    }
    /** Marks a picture for at most half a minute. It never speaks, opens or chooses anything. */
    @Synchronized fun hint(patient:String)=hint?.takeIf{
        patient==owner && ChoiceOrigin.accepts(patient,ticket) && SystemClock.elapsedRealtime()-it.second<30000
    }?.first
    /** Same worker as the answer itself, so the movement is already stored when it is withdrawn. */
    fun checked(c:Context,patient:String,actor:Long,answer:String,ok:Boolean,answeredAt:Long) {
        val app=c.applicationContext
        io.execute{runCatching{LearningRepository(app).use{
            ReactionStore(it.db,patient).change({ChoiceOrigin.accepts(patient,actor)}){s->
                ReactionRules.checked(s,answer,ok,answeredAt,System.currentTimeMillis())
            }
        }}}
    }
    fun answer(c:Context,patient:String,id:String) {
        val event:String;val actor:Long
        synchronized(this){
            val open=patient==owner && asked>0 && SystemClock.elapsedRealtime()-asked<=QuestionChoiceState.VISIBLE_MS
            event=if(open)movement else "";actor=ticket
            asked=0;movement="";hint=null
        }
        if(event.isEmpty() || id !in ReactionRules.answers)return
        val app=c.applicationContext
        io.execute{runCatching{LearningRepository(app).use{
            ReactionStore(it.db,patient).change({ChoiceOrigin.accepts(patient,actor)}){s->
                ReactionRules.add(s,event,id,System.currentTimeMillis())
            }
        }}}
    }
}
