package com.rehab2.aac

/** Pure state machine: no speech, catalogue writes, Android or network. All access on UI thread. */
class QuestionChoiceState(private val now: () -> Long) {
    companion object {
        /** Never let the last row win on a duplicate meaning, even if the
         * second row is inactive. Keep the order and original object identity. */
        @JvmStatic fun <T:Any> uniqueActive(rows:List<T>,id:(T)->String,enabled:(T)->Boolean):Map<String,T>{
            val seen=hashSetOf<String>()
            val result=linkedMapOf<String,T>()
            for(row in rows){
                val key=id(row)
                if(key.isBlank())continue
                if(!seen.add(key))result.remove(key)
                else if(enabled(row))result[key]=row
            }
            return result
        }
        const val VISIBLE_MS=90000L
        @JvmStatic fun currentAt(shown:Long,at:Long)=at>=shown && at-shown in 0 until VISIBLE_MS
    }
    data class Batch(val serial: Long, val patient: String, val question: String, val language: String,
        val ids: List<String>, val endedAt: Long, val receivedAt: Long,
        val options:List<String> = ids, val offset:Int=0, val readyAt:Long=receivedAt, val submittedAt:Long=receivedAt)
    var patient = ""; private set
    var current: Batch? = null; private set
    private var pending: Batch? = null
    /** Data for a queued question must not replace the visible question's
     * cards. Page changes keep the same end stamp but get a fresh serial. */
    class Permission(private val permitted:()->Boolean) {
        private val withdrawn=java.util.concurrent.atomic.AtomicBoolean()
        fun active():Boolean {
            if(withdrawn.get())return false
            if(!runCatching{permitted()}.getOrDefault(false))withdrawn.set(true)
            return !withdrawn.get()
        }
    }
    class Bindings<T:Any>(private val state:QuestionChoiceState){
        private val entries=mutableMapOf<Long,Map<String,T>>()
        private val access=mutableMapOf<Long,Permission>()
        fun clear(){entries.clear();access.clear()}
        fun permission(batch:Batch):Permission? =
            if(state.current===batch)access[batch.endedAt] else null
        @JvmOverloads fun attach(end:Long,values:Map<String,T>,permission:Permission?=null){
            val visible=state.current
            val waiting=state.pending
            entries.keys.retainAll(setOfNotNull(visible?.endedAt,waiting?.endedAt))
            access.keys.retainAll(entries.keys)
            val batch=when(end){
                visible?.endedAt->visible
                waiting?.endedAt->waiting
                else->null
            }?:return
            if(end !in entries){
                entries[end]=values.filterKeys{it in batch.options}
                if(permission!=null)access[end]=permission
            }
        }
        fun get(id:String):T?{
            val batch=state.current?:return null
            return entries[batch.endedAt]?.get(id)
        }
    }
    private var shownAt = 0L
    private var touched: Pair<Long, String>? = null
    private var answered = false
    private var latestEnd = -1L
    private var serial = 0L
    fun reset(owner: String) { patient=owner;current=null;pending=null;touched=null;answered=false;latestEnd=-1L;serial++ }
    @JvmOverloads fun offer(owner: String, text: String, language: String, ids: List<String>, end: Long,
                            submittedAt:Long=now()): Boolean {
        if(owner != patient || owner.isBlank() || end <= latestEnd || end>now() || now()-end > 45000 || answered) return false
        if(ids.isEmpty() || submittedAt !in 0..now())return false
        latestEnd=end
        if(current?.question == text && current?.options == ids.distinct()) { pending=null;return true }
        val options=ids.distinct()
        if(options.isEmpty())return false
        val batch=Batch(++serial,owner,text,language,options.take(3),end,now(),options,submittedAt=submittedAt)
        if(touched!=null || (current!=null && now()-shownAt<20000)) pending=batch else show(batch)
        return true
    }
    private fun show(batch:Batch) { shownAt=now();current=batch.copy(readyAt=shownAt);pending=null }
    fun more(expected:Long):Boolean {
        val batch=current?:return false
        if(batch.serial!=expected||answered||touched!=null||batch.options.size<=3)return false
        val offset=if(batch.offset+3<batch.options.size)batch.offset+3 else 0
        current=batch.copy(serial=++serial,offset=offset,ids=batch.options.drop(offset).take(3))
        return true
    }
    fun tick() {
        if(touched!=null || answered)return
        pending?.let { if(now()-it.endedAt>45000) pending=null else if(now()-shownAt>=20000)show(it) }
        if(current!=null && !currentAt(shownAt,now())) { current=null;pending=null }
    }
    fun down(batch:Long,id:String):Boolean {
        tick()
        if(answered || touched!=null || current?.serial!=batch || id !in current!!.ids)return false
        touched=batch to id;return true
    }
    fun cancelTouch(){touched=null}
    fun choose(batch:Long,id:String):Batch? {
        if(answered || current?.serial!=batch || touched!=batch to id)return null
        if(!currentAt(shownAt,now())){clear();return null}
        touched=null;answered=true;pending=null
        return current
    }
    fun clear(){current=null;pending=null;touched=null;answered=false;serial++}
    fun isAnswering()=answered
}
