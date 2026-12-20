package com.rehab2.rehabilitation

import android.os.SystemClock
import java.util.concurrent.atomic.AtomicReference

/**
 * v1 boundary to the trusted, opt-in host. This object cannot load a provider
 * from a catalogue, a network response or a preference. Inputs to ready() are
 * tied semantic IDs only. The host owns the verified policy and cost ledger.
 * Every new actor/permission invalidates the process-only attachment.
 */
internal object AnswerTierSession {
    data class Build(val device:String,val system:String,val app:String,val model:String){
        fun valid()=device.isNotBlank() && listOf(system,app,model).all{it.matches(Regex("[a-f0-9]{64}"))}
    }
    data class Measurement(val build:Build,val language:String,val channel:String,
        val runs:Int,val p95Ms:Double,val memoryPassed:Boolean,val energyPassed:Boolean,
        val validUntilElapsed:Long)
    class Attachment(val session:AnswerPolicy.Session,val measured:Measurement?,
        val currentBuild:()->Build?,val authorized:()->Boolean,
        val model:AnswerPolicy.Tier?,val external:AnswerPolicy.Tier?,val reserve:(()->Boolean)?,
        val untilElapsed:Long)
    private val current=AtomicReference<Attachment?>()
    fun clear(){current.set(null)}
    fun attached()=current.get()!=null
    private fun permitted(a:Attachment):Boolean=runCatching {
        val s=a.session
        s.enabled && s.revision>0 && s.language in setOf("sl","uk") &&
            s.channel in setOf("ambient","call") && s.actor!=null &&
            ChoiceOrigin.accepts(s.owner,s.actor) && SystemClock.elapsedRealtime()<a.untilElapsed &&
            a.authorized()
    }.getOrDefault(false)
    private fun measured(a:Attachment):Boolean {
        val m=a.measured?:return false
        return m.channel==a.session.channel && m.language==a.session.language &&
            m.runs in 20..10000 && m.p95Ms>0 && m.p95Ms<=80 && m.memoryPassed && m.energyPassed &&
            SystemClock.elapsedRealtime()<m.validUntilElapsed && m.build.valid() &&
            runCatching{a.currentBuild()==m.build}.getOrDefault(false)
    }
    fun attach(a:Attachment):Boolean{
        if(!permitted(a) || a.untilElapsed-SystemClock.elapsedRealtime() !in 1L..900000L)return false
        if(a.model!=null && (!a.session.allowModel || !a.session.measured || !measured(a)))return false
        if(a.external!=null && (!a.session.allowRemote || a.reserve==null))return false
        if(a.model==null && a.external==null)return false
        current.set(a)
        if(permitted(a))return true
        current.compareAndSet(a,null)
        return false
    }
    fun forQuestion(local:AnswerPolicy.Session,ids:List<String>,capture:()->Boolean):AnswerPolicy.Refinement? {
        val a=current.get()?:return null
        if(!permitted(a)){current.compareAndSet(a,null);return null}
        if(a.session.copy(allowModel=false,measured=false,allowRemote=false)!=local)return null
        fun valid():Boolean {
            if(current.get()!==a || !runCatching{capture()}.getOrDefault(false))return false
            if(!permitted(a) || (a.model!=null && !measured(a))){
                current.compareAndSet(a,null)
                return false
            }
            return current.get()===a
        }
        if(!valid())return null
        return AnswerPolicy.Refinement(a.session,ids,::valid,a.model,a.external,a.reserve)
    }
}
