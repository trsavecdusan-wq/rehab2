package com.rehab2.rehabilitation

import org.json.JSONObject

/** Sort one visible card into stable reference baskets. This is cued matching,
 * not proof of naming, unaided recognition or recovery. No time pressure. */
class SortingGame private constructor(val level:Int,private val seed:Long,initialStage:Int,
    initialSolved:Boolean,initialMisses:Int) {
    data class Token(val shape:Int,val color:Int)
    constructor(level:Int,seed:Long):this(level,seed,0,false,0){require(level in 1..6)}
    var stage=initialStage;private set
    var solved=initialSolved;private set
    var misses=initialMisses;private set
    val rounds get()=8
    val baskets:List<Token> = when(level){
        1->listOf(Token(0,5),Token(1,5))
        2->listOf(Token(0,0),Token(0,1))
        3->(0..2).map{Token(it,5)}
        4->(0..3).map{Token(0,it)}
        5->(0..1).flatMap{s->(0..1).map{Token(s,it)}}
        6->(0..2).flatMap{s->(0..1).map{Token(s,it)}}
        else->error("INVALID_SORTING_LEVEL")
    }.shuffled(java.util.Random(seed))
    val target:Int get(){val random=java.util.Random(seed xor 0x36d149b7L);var result=random.nextInt(baskets.size)
        repeat(stage){val next=random.nextInt(baskets.size-1);result=if(next>=result)next+1 else next};return result}
    val card get()=baskets[target]
    val hits get()=stage+if(solved)1 else 0
    val attempts get()=hits+misses
    val complete get()=stage==rounds-1&&solved
    val awaitingNext get()=solved&&!complete
    fun choose(index:Int):Boolean {
        if(index !in baskets.indices||solved||misses>=100000)return false
        if(index==target)solved=true else misses++
        return true
    }
    fun next():Boolean {if(!awaitingNext)return false;stage++;solved=false;return true}
    fun snapshot()=JSONObject().put("schema",1).put("level",level).put("seed",seed).put("stage",stage).put("solved",solved).put("misses",misses)
    companion object {
        fun restore(value:JSONObject):SortingGame {
            require(value.getInt("schema")==1)
            val level=value.getInt("level");val stage=value.getInt("stage");val misses=value.getInt("misses")
            require(level in 1..6&&stage in 0..7&&misses in 0..100000)
            return SortingGame(level,value.getLong("seed"),stage,value.getBoolean("solved"),misses)
        }
    }
}
