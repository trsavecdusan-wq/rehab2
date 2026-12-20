package com.rehab2.rehabilitation

/** A higher tier can only re-order existing, explicitly allowed meanings.
 * A caller may use an already prepared response, never wait on a network or
 * model in the UI. No permission, provider or budget is carried across restart. */
object AnswerPolicy {
    // At most two in-flight lookups, no queue. Even an uncooperative optional
    // provider cannot exhaust the local engine or indefinitely delay the AAC.
    private val lookups by lazy {
        java.util.concurrent.ThreadPoolExecutor(0,2,10,java.util.concurrent.TimeUnit.SECONDS,
            java.util.concurrent.SynchronousQueue<Runnable>(),java.util.concurrent.ThreadFactory { action->
                Thread(action,"answer-ready").apply{isDaemon=true}
            })
    }
    data class Session @JvmOverloads constructor(val owner:String,val revision:Long,val generation:Long,val enabled:Boolean,
        val allowModel:Boolean=false,val measured:Boolean=false,val allowRemote:Boolean=false,
        val language:String="",val channel:String="",val actor:Long?=null)
    interface Tier {
        fun ready(ids:List<String>):List<String>?
    }
    /** Single-use refinement for a tied first place. Construct only after independent
     * measurement/consent checks by the host. There is deliberately no persisted or
     * process-global provider. A cold start, a clear winner, and a new question
     * cannot spend a previous question's permission. */
    class Refinement(
        private val scope:Session, ids:List<String>, private val permitted:()->Boolean,
        private val model:Tier?, private val remote:Tier?, private val reserve:(()->Boolean)?
    ){
        private val ids=ids.toList()
        private val issued=android.os.SystemClock.elapsedRealtime()
        private val used=java.util.concurrent.atomic.AtomicBoolean()
        private val revoked=java.util.concurrent.atomic.AtomicBoolean()
        fun cancel(){ revoked.set(true) }
        internal fun resolve(base:List<String>,local:List<String>,scores:Map<String,Int>,
                             session:Session,current:()->Session):List<String>{
            if(!used.compareAndSet(false,true))return local
            val top=scores.values.maxOrNull()?:return local
            val ties=local.takeWhile{scores[it]==top}
            if(top<=0 || ties.size<2 || ids!=base || base.distinct()!=base ||
                PersonalGuide.topics.none{it.containsAll(base)} || scope.actor==null ||
                scope.copy(allowModel=false,measured=false,allowRemote=false)!=session)return local
            fun checked():Session {
                if(revoked.get() || android.os.SystemClock.elapsedRealtime()-issued !in 0L..500L ||
                    !runCatching{permitted() && current()==session}.getOrDefault(false)){
                    cancel()
                    return scope.copy(enabled=false)
                }
                return scope
            }
            // Only tied semantic IDs may reach the optional tiers. Do not expose
            // scores, source history, profile identifiers, speech or images.
            val order=AnswerPolicy.rank(ties,ties,false,scope,::checked,model,remote,reserve)
            return if(checked()==scope)order+local.drop(ties.size) else local
        }
    }
    fun rank(base:List<String>,local:List<String>,sufficient:Boolean,session:Session,current:()->Session,
             model:Tier?=null,remote:Tier?=null,reserve:(()->Boolean)?=null):List<String>{
        // Snapshot both inputs before invoking any callback. A budget check or a delayed
        // provider must not substitute a different set of meanings after validation.
        return ranked(base.toList(),local.toList(),sufficient,session,current,model,remote,reserve)
    }
    private fun ranked(base:List<String>,local:List<String>,sufficient:Boolean,session:Session,current:()->Session,
                       model:Tier?,remote:Tier?,reserve:(()->Boolean)?):List<String>{
        if(!session.enabled || session.owner.isBlank() || session.revision<=0 || base.isEmpty() ||
            base.distinct()!=base || base.any{it !in PersonalGuide.answerIds})return base
        fun valid()=runCatching{
            current()==session && (session.actor==null || ChoiceOrigin.accepts(session.owner,session.actor))
        }.getOrDefault(false)
        fun complete(ids:List<String>)=ids.size==base.size && ids.toSet()==base.toSet()
        if(!valid() || !complete(local))return base
        // One budget for the entire optional lookup, including executor handoff.
        // A timed-out model cannot trigger a second full wait or a paid fallback.
        val started=System.nanoTime()
        fun remaining()=80_000_000L-(System.nanoTime()-started)
        fun tryTier(t:Tier,paid:Boolean=false):List<String>?{
            if(!valid() || remaining()<=0L)return null
            val cancelled=java.util.concurrent.atomic.AtomicBoolean()
            val result=try {
                lookups.submit(java.util.concurrent.Callable {
                    // An exhausted executor must never charge a rejected request.
                    if(!valid() || Thread.currentThread().isInterrupted)return@Callable null
                    if(cancelled.get() || !valid() || remaining()<=0L)return@Callable null
                    if(paid && reserve?.invoke()!=true)return@Callable null
                    if(!cancelled.get() && valid() && remaining()>0L && !cancelled.get() && !Thread.currentThread().isInterrupted)t.ready(base.toList())?.take(4) else null
                })
            }catch(_:java.util.concurrent.RejectedExecutionException){return null}
            val top=try {
                result.get(remaining().coerceAtLeast(0L),java.util.concurrent.TimeUnit.NANOSECONDS)?:return null
            }catch(e:Exception){
                cancelled.set(true)
                result.cancel(true)
                if(e is InterruptedException)Thread.currentThread().interrupt()
                return null
            }
            if(remaining()<=0L || !valid() || top.size !in 1..3 || top!=top.distinct() || !base.containsAll(top))return null
            return top+local.filterNot{it in top}
        }
        // Never send a mixed topic, an unlabelled legacy request or a stale
        // role to optional providers. They receive only the scoped semantic IDs.
        val eligible=session.actor!=null && session.language in setOf("sl","uk") &&
            session.channel in setOf("call","ambient") && PersonalGuide.topics.any{it.containsAll(base)}
        if(!sufficient && eligible){
            if(session.measured && session.allowModel && model!=null)
                tryTier(model)?.let{return it}
            if(!Thread.currentThread().isInterrupted && remote!=null && session.allowRemote && valid() && reserve!=null)
                tryTier(remote,true)?.let{return it}
        }
        return if(valid())local else base
    }
}
