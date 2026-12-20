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
    // Up to four language/channel pairs for one live actor. A concurrent
    // detach invalidates an in-flight attach even when both states are empty.
    private class Binding(val value:Attachment)
    private class State(val byScope:Map<AnswerPolicy.Session,Binding> = emptyMap())
    private val current=AtomicReference(State())
    private fun key(s:AnswerPolicy.Session)=s.copy(allowModel=false,measured=false,allowRemote=false)
    fun clear(){current.set(State())}
    fun attached()=current.get().byScope.isNotEmpty()
    private fun remove(binding:Binding){
        while(true){
            val old=current.get()
            val scope=key(binding.value.session)
            if(old.byScope[scope]!==binding || current.compareAndSet(old,State(old.byScope-scope)))return
        }
    }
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
        val old=current.get()
        if(!permitted(a) || a.untilElapsed-SystemClock.elapsedRealtime() !in 1L..900000L)return false
        if(a.model!=null && (!a.session.allowModel || !a.session.measured || !measured(a)))return false
        if(a.external!=null && (!a.session.allowRemote || a.reserve==null))return false
        if(a.model==null && a.external==null)return false
        val scope=key(a.session)
        val sameActor=old.byScope.filterKeys{it.copy(language=scope.language,channel=scope.channel)==scope}
        val binding=Binding(a)
        if(!current.compareAndSet(old,State(sameActor+(scope to binding))))return false
        if(permitted(a) && current.get().byScope[scope]===binding)return true
        remove(binding)
        return false
    }
    fun forQuestion(local:AnswerPolicy.Session,ids:List<String>,capture:()->Boolean):AnswerPolicy.Refinement? {
        val binding=current.get().byScope[local]?:return null
        val a=binding.value
        fun valid():Boolean {
            if(current.get().byScope[local]!==binding || !runCatching{capture()}.getOrDefault(false))return false
            if(!permitted(a) || (a.model!=null && !measured(a))){
                remove(binding)
                return false
            }
            return current.get().byScope[local]===binding
        }
        if(!valid())return null
        return AnswerPolicy.Refinement(a.session,ids,::valid,a.model,a.external,a.reserve)
    }
}
