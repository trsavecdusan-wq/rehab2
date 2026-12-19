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
    fun rank(base:List<String>,local:List<String>,sufficient:Boolean,session:Session,current:()->Session,
             model:Tier?=null,remote:Tier?=null,reserve:(()->Boolean)?=null):List<String>{
        if(!session.enabled || session.owner.isBlank() || session.revision<=0 || base.isEmpty() ||
            base.distinct()!=base || base.any{it !in PersonalGuide.answerIds})return base
        fun valid()=runCatching{
            current()==session && (session.actor==null || ChoiceOrigin.accepts(session.owner,session.actor))
        }.getOrDefault(false)
        fun complete(ids:List<String>)=ids.size==base.size && ids.toSet()==base.toSet()
        if(!valid() || !complete(local))return base
        fun tryTier(t:Tier,paid:Boolean=false):List<String>?{
            if(!valid())return null
            val cancelled=java.util.concurrent.atomic.AtomicBoolean()
            val result=try {
                lookups.submit(java.util.concurrent.Callable {
                    // An exhausted executor must never charge a rejected request.
                    if(!valid() || Thread.currentThread().isInterrupted)return@Callable null
                    if(cancelled.get() || !valid())return@Callable null
                    if(paid && reserve?.invoke()!=true)return@Callable null
                    if(!cancelled.get() && valid() && !cancelled.get() && !Thread.currentThread().isInterrupted)t.ready(base.toList())?.take(4) else null
                })
            }catch(_:java.util.concurrent.RejectedExecutionException){return null}
            val top=try {
                result.get(80,java.util.concurrent.TimeUnit.MILLISECONDS)?:return null
            }catch(e:Exception){
                cancelled.set(true)
                result.cancel(true)
                if(e is InterruptedException)Thread.currentThread().interrupt()
                return null
            }
            if(!valid() || top.size !in 1..3 || top!=top.distinct() || !base.containsAll(top))return null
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
