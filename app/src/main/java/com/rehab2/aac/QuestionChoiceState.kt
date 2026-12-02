package com.rehab2.aac

/** Pure state machine: no speech, catalogue writes, Android or network. All access on UI thread. */
class QuestionChoiceState(private val now: () -> Long) {
    data class Batch(val serial: Long, val patient: String, val question: String, val language: String,
        val ids: List<String>, val endedAt: Long, val receivedAt: Long)
    var patient = ""; private set
    var current: Batch? = null; private set
    private var pending: Batch? = null
    private var shownAt = 0L
    private var touched: Pair<Long, String>? = null
    private var answered = false
    private var latestEnd = -1L
    private var serial = 0L
    fun reset(owner: String) { patient=owner;current=null;pending=null;touched=null;answered=false;latestEnd=-1L;serial++ }
    fun offer(owner: String, text: String, language: String, ids: List<String>, end: Long): Boolean {
        if(owner != patient || owner.isBlank() || end <= latestEnd || end>now() || now()-end > 45000 || answered) return false
        latestEnd=end
        if(current?.question == text && current?.ids == ids) return true
        val batch=Batch(++serial,owner,text,language,ids.distinct().take(3),end,now())
        if(touched!=null || (current!=null && now()-shownAt<20000)) pending=batch else show(batch)
        return true
    }
    private fun show(batch:Batch) { current=batch;shownAt=now();pending=null }
    fun tick() {
        if(touched!=null || answered)return
        pending?.let { if(now()-it.endedAt>45000) pending=null else if(now()-shownAt>=20000)show(it) }
        if(current!=null && now()-shownAt>=90000) { current=null;pending=null }
    }
    fun down(batch:Long,id:String):Boolean {
        if(answered || touched!=null || current?.serial!=batch || id !in current!!.ids)return false
        touched=batch to id;return true
    }
    fun cancelTouch(){touched=null}
    fun choose(batch:Long,id:String):Batch? {
        if(answered || current?.serial!=batch || touched!=batch to id)return null
        touched=null;answered=true;pending=null
        return current
    }
    fun clear(){current=null;pending=null;touched=null;answered=false;serial++}
    fun isAnswering()=answered
}
