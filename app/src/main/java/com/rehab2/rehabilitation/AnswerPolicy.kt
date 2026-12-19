package com.rehab2.rehabilitation

/** A higher tier can only re-order existing, explicitly allowed meanings.
 * A caller may use an already prepared response, never wait on a network or
 * model in the UI. No permission, provider or budget is carried across restart. */
object AnswerPolicy {
    data class Session(val owner:String,val revision:Long,val generation:Long,val enabled:Boolean,
        val allowModel:Boolean=false,val measured:Boolean=false,val allowRemote:Boolean=false)
    interface Tier {
        fun ready(ids:List<String>):List<String>?
    }
    fun rank(base:List<String>,local:List<String>,sufficient:Boolean,session:Session,current:()->Session,
             model:Tier?=null,remote:Tier?=null,reserve:(()->Boolean)?=null):List<String>{
        if(!session.enabled || session.owner.isBlank() || session.revision<=0 || base.isEmpty() ||
            base.distinct()!=base || base.any{it !in PersonalGuide.answerIds})return base
        fun valid()=runCatching{current()==session}.getOrDefault(false)
        fun complete(ids:List<String>)=ids.size==base.size && ids.toSet()==base.toSet()
        if(!valid() || !complete(local))return base
        fun tryTier(t:Tier):List<String>?{
            if(!valid())return null
            val top=runCatching{t.ready(base.toList())?.toList()}.getOrNull()?:return null
            if(!valid() || top.size !in 1..3 || top!=top.distinct() || !base.containsAll(top))return null
            return top+local.filterNot{it in top}
        }
        if(!sufficient){
            if(session.measured && session.allowModel && model!=null)
                tryTier(model)?.let{return it}
            if(remote!=null && session.allowRemote && valid() && runCatching{reserve?.invoke()==true}.getOrDefault(false))
                tryTier(remote)?.let{return it}
        }
        return if(valid())local else base
    }
}
