package com.rehab2.aac

/**
 * Her YES or NO may not mean yes or no. After such an answer about food, drink or a place
 * she can show the same wish once more with two pictures. Pain and help are never checked or delayed.
 */
object AnswerCheck {
    private val families=listOf(listOf("water","tea","juice","coffee"),listOf("soup","bread"),listOf("home","outside","room","shop"))
    const val EVERY_MS=600000L
    const val DAILY=8
    /** The one thing a yes/no question was about, or null when it must not be checked. */
    @JvmStatic fun subject(ids:List<String>):String? =
        ids.takeIf{it.size==3 && it[0]=="yes" && it[1]=="no"}?.get(2)?.takeIf{id->families.any{id in it}}
    /** The place of the pictures changes, so always touching the same side proves nothing. */
    @JvmStatic fun options(subject:String,available:Set<String>,turn:Int):List<String>? {
        val others=families.firstOrNull{subject in it}.orEmpty().filter{it!=subject && it in available}
        if(others.isEmpty() || subject !in available || "not_this" !in available)return null
        val other=others[Math.floorMod(turn/2,others.size)]
        return (if(turn%2==0)listOf(subject,other) else listOf(other,subject))+"not_this"
    }
    @JvmStatic fun agrees(answer:String,subject:String,picked:String)=if(answer=="yes")picked==subject else picked!=subject
    @JvmStatic fun due(earlier:List<Long>,now:Long)=earlier.none{now-it<EVERY_MS} && earlier.count{now-it<86400000L}<DAILY
}
