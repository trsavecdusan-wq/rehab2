package com.rehab2.aac

/** Scoped to one authorized observation period in this process only. No text,
 * wall clock, microphone samples, event IDs, file paths or persistent writes. */
object SuggestionTiming {
    private var revision=-1L
    private val buffers=mutableMapOf<String,java.util.ArrayDeque<LongArray>>()
    data class Stats(val count:Int,val median:Long,val p95:Long,val inputP95:Long,val held:Int)

    @Synchronized fun clear(){revision=-1;buffers.clear()}
    @Synchronized fun add(stamp:Long,lang:String,local:Long,input:Long,hold:Long){
        if(lang !in listOf("sl","uk") || stamp<0 || local<0 || input<0 || hold<0)return
        if(revision!=stamp){clear();revision=stamp}
        val samples=buffers.getOrPut(lang){java.util.ArrayDeque()}
        if(samples.size>=200)samples.removeFirst()
        samples.addLast(longArrayOf(local,input,hold))
    }
    @Synchronized fun read(stamp:Long,lang:String):Stats? {
        if(stamp!=revision)return null
        val samples=buffers[lang]?:return null
        fun percentile(i:Int,p:Int)=samples.map{it[i]}.sorted()[(samples.size*p+99)/100-1]
        return Stats(samples.size,percentile(0,50),percentile(0,95),percentile(1,95),samples.count{it[2]>0})
    }
}
