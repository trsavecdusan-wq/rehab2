package com.rehab2.video

/** The UI records one explicit selection, never an inferred watch duration.
 * A late page finish cannot clear a failed load or count a second selection. */
internal class VideoAttempt(private val target:String){
    private var failed=false
    private var recorded=false
    private var disposed=false
    init{require(VideoPolicy.allowed(target))}
    fun permits(raw:String):Boolean{
        val link=raw.substringBefore('#')
        return !disposed && (link==target ||
            (target.startsWith("https://365.rtvslo.si/vzivo/") &&
                target in setOf("https://365.rtvslo.si/vzivo/tvs1","https://365.rtvslo.si/vzivo/tvs2","https://365.rtvslo.si/vzivo/tvs3") &&
                link==target+"/"))
    }
    fun fail(){failed=true}
    fun close(){disposed=true}
    fun loading()=!failed && !disposed && !recorded
    fun finish(url:String,active:Boolean):Boolean{
        if(!active || !loading() || !permits(url))return false
        recorded=true
        return true
    }
}
