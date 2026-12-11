package com.rehab2.rehabilitation

import org.json.JSONArray
import org.json.JSONObject

/** No timer hides a missed pair. Only an explicit Next selection turns it over. */
class MemoryGame private constructor(val pairs:Int, private val cards:List<Int>, private val matched:MutableSet<Int>,
    private val open:MutableList<Int>, var attempts:Int, var misses:Int) {
    constructor(pairs:Int,seed:Long):this(pairs,(0 until pairs).flatMap{listOf(it,it)}.shuffled(java.util.Random(seed)),mutableSetOf(),mutableListOf(),0,0) {
        require(pairs in 2..6)
    }
    val size get()=cards.size
    val complete get()=matched.size==size
    val awaitingNext get()=open.size==2
    val matches get()=matched.size/2
    fun visible(index:Int)=index in matched||index in open
    fun symbol(index:Int)=cards[index]
    fun choose(index:Int):Boolean {
        if(index !in cards.indices||awaitingNext||visible(index)||complete)return false
        open.add(index)
        if(open.size==2){attempts++;if(cards[open[0]]==cards[open[1]]){matched.addAll(open);open.clear()}else misses++}
        return true
    }
    fun next():Boolean {if(!awaitingNext)return false;open.clear();return true}
    fun snapshot()=JSONObject().put("schema",1).put("pairs",pairs).put("cards",JSONArray(cards)).put("matched",JSONArray(matched.sorted()))
        .put("open",JSONArray(open)).put("attempts",attempts).put("misses",misses)
    companion object {
        fun restore(v:JSONObject):MemoryGame {
            require(v.getInt("schema")==1);val pairs=v.getInt("pairs");require(pairs in 2..6)
            fun ints(key:String,max:Int):List<Int>{val a=v.getJSONArray(key);require(a.length()<=max);return (0 until a.length()).map{a.getInt(it)}}
            val cards=ints("cards",12);require(cards.size==2*pairs&&cards.groupingBy{it}.eachCount()==(0 until pairs).associateWith{2})
            val matched=ints("matched",12);val open=ints("open",2)
            require(matched.distinct().size==matched.size&&matched.all{it in cards.indices}&&matched.groupingBy{cards[it]}.eachCount().values.all{it==2})
            require(open.distinct().size==open.size&&open.all{it in cards.indices&&it !in matched}&&(open.size!=2||cards[open[0]]!=cards[open[1]]))
            val attempts=v.getInt("attempts");val misses=v.getInt("misses");require(attempts in 0..100000&&misses>=0&&attempts==misses+matched.size/2)
            return MemoryGame(pairs,cards,matched.toMutableSet(),open.toMutableList(),attempts,misses)
        }
    }
}
