package com.rehab2.rehabilitation

import org.json.JSONArray
import org.json.JSONObject

/** Matching a colour sample and selecting a visible target are distinct tasks, never a diagnosis.
 * No timer, moving target, speech or automatic advance. A solved board waits for explicit Next. */
class TargetGame private constructor(val kind:String,val level:Int,private val seed:Long,
    initialStage:Int,private val picked:MutableSet<Int>,initialMisses:Int) {
    var stage=initialStage;private set
    var misses=initialMisses;private set
    constructor(kind:String,level:Int,seed:Long):this(kind,level,seed,0,mutableSetOf(),0){require(kind in kinds&&level in 1..6)}
    val columns get()=if(level<=2)2 else if(level<=4)3 else 4
    val rows get()=2+level/2
    val size get()=columns*rows
    val rounds get()=8
    private fun board(round:Int):Pair<Int,List<Int>> {
        val random=java.util.Random(seed xor (round.toLong()*0x51ed2705L))
        if(kind=="butterfly") {
            val location=random.nextInt(size)
            return 0 to (0 until size).map{if(it==location)0 else -1}
        }
        val colors=(level+1).coerceAtMost(6);val target=random.nextInt(colors)
        val values=(0 until size).map{val other=random.nextInt(colors-1);if(other>=target)other+1 else other}.toMutableList()
        val locations=(0 until size).shuffled(random).take(if(level<=2)1 else if(level<=4)2 else 3)
        locations.forEach{values[it]=target};return target to values
    }
    val target get()=board(stage).first
    fun symbol(index:Int)=board(stage).second[index]
    fun selected(index:Int)=index in picked
    fun isTarget(index:Int)=index in 0 until size&&symbol(index)==target
    private fun solved()=picked.size==board(stage).second.count{it==target}
    val complete get()=stage==rounds-1&&solved()
    val awaitingNext get()=solved()&&!complete
    val hits get()=(0 until stage).sumOf{val b=board(it);b.second.count{x->x==b.first}}+picked.size
    val attempts get()=hits+misses
    fun choose(index:Int):Boolean {
        if(index !in 0 until size||index in picked||complete||awaitingNext)return false
        if(isTarget(index))picked.add(index)else {if(misses>=100000)return false;misses++}
        return true
    }
    fun next():Boolean {if(!awaitingNext)return false;stage++;picked.clear();return true}
    fun snapshot()=JSONObject().put("schema",1).put("kind",kind).put("level",level).put("seed",seed).put("stage",stage)
        .put("picked",JSONArray(picked.sorted())).put("misses",misses)
    companion object {
        val kinds=setOf("bubbles","butterfly")
        fun restore(value:JSONObject):TargetGame {
            require(value.getInt("schema")==1)
            val kind=value.getString("kind");val level=value.getInt("level");val stage=value.getInt("stage");val misses=value.getInt("misses")
            require(kind in kinds&&level in 1..6&&stage in 0..7&&misses in 0..100000)
            val list=value.getJSONArray("picked");require(list.length()<=3)
            val picked=(0 until list.length()).map{list.getInt(it)};require(picked.distinct().size==picked.size)
            val game=TargetGame(kind,level,value.getLong("seed"),stage,picked.toMutableSet(),misses)
            require(picked.all{game.isTarget(it)});return game
        }
    }
}
