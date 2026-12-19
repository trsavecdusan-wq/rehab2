package com.rehab2.aac

/** Per authorized observation period, in memory. No question text, timestamps, profile IDs
 * or file paths. Unfinished attempts remain in the denominator of the last 200 offers. */
object SuggestionTiming {
    private var revision=-1L
    class Attempt internal constructor(internal val input:Long,internal val hold:Long){
        internal var local:Long?=null
        internal var committed=false
    }
    private val buffers=mutableMapOf<String,java.util.ArrayDeque<Attempt>>()
    data class Stats(val count:Int,val median:Long,val p95:Long,val inputP95:Long,val held:Int,
                     val incomplete:Int,val committed:Int,val estimated:Int,val totalP95:Long)

    @Synchronized fun clear(){revision=-1;buffers.clear()}
    @JvmOverloads @Synchronized fun begin(stamp:Long,lang:String,input:Long,hold:Long,channel:String="ambient"):Attempt?{
        if(channel!="ambient" && channel!="call")return null
        if(lang !in listOf("sl","uk") || stamp<0 || input<0 || hold<0 || stamp<revision)return null
        if(revision!=stamp){clear();revision=stamp}
        val samples=buffers.getOrPut("$channel:$lang"){java.util.ArrayDeque()}
        if(samples.size>=200)samples.removeFirst()
        return Attempt(input,hold).also{samples.addLast(it)}
    }
    @Synchronized fun finish(attempt:Attempt,local:Long,committed:Boolean){
        if(attempt.local!=null || local<0 || local>Long.MAX_VALUE-attempt.hold)return
        // A late callback only refers to its original object. Never reinsert a
        // sample after revocation, buffer rollover, language or profile change.
        attempt.local=local
        attempt.committed=committed
    }
    @Synchronized fun add(stamp:Long,lang:String,local:Long,input:Long,hold:Long){
        if(local>=0)begin(stamp,lang,input,hold)?.let{finish(it,local,false)}
    }
    @JvmOverloads @Synchronized fun read(stamp:Long,lang:String,channel:String="ambient"):Stats? {
        if(channel!="ambient" && channel!="call")return null
        if(stamp!=revision)return null
        val samples=buffers["$channel:$lang"]?:return null
        fun percentile(entries:List<Long>,p:Int)=if(entries.isEmpty())0L else entries.sorted()[(entries.size*p+99)/100-1]
        val done=samples.filter{it.local!=null}
        val committed=done.filter{it.committed}
        // Never mix frame-start estimates with frames actually submitted for presentation.
        val measured=committed.ifEmpty{done}
        val times=measured.map{checkNotNull(it.local)}
        return Stats(measured.size,percentile(times,50),percentile(times,95),
            percentile(samples.map{it.input},95),samples.count{it.hold>0},samples.size-done.size,
            committed.size,done.size-committed.size,percentile(measured.map{checkNotNull(it.local)+it.hold},95))
    }
}
