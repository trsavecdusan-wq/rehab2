package com.rehab2.rehabilitation

import org.json.JSONArray
import org.json.JSONObject

/** A voluntary illustrated plan, not an order, memory quiz or a correctness score. */
class CoffeeGame private constructor(val level:Int,private val choices:MutableList<Int>,initialStep:Int,
    initialSelections:Int,initialRevisions:Int,initialComplete:Boolean) {
    constructor(level:Int):this(level.also{require(it in 1..3)},MutableList(3){-1},0,0,0,false)
    val options get()=level+1
    var step=initialStep;private set
    var selections=initialSelections;private set
    var revisions=initialRevisions;private set
    var complete=initialComplete;private set
    fun choice(index:Int)=choices[index]
    fun choose(index:Int):Boolean {
        if(complete||step !in 0..2||index !in 0 until options||choices[step]==index||selections>=100000)return false
        if(choices[step]>=0)revisions++
        choices[step]=index;selections++;return true
    }
    fun next():Boolean {if(complete||step !in 0..2||choices[step]<0)return false;step++;return true}
    fun back():Boolean {if(complete||step<=0)return false;step--;return true}
    fun confirm():Boolean {if(complete||step!=3||choices.any{it<0})return false;complete=true;return true}
    fun snapshot()=JSONObject().put("schema",1).put("level",level).put("choices",JSONArray(choices)).put("step",step)
        .put("selections",selections).put("revisions",revisions).put("complete",complete)
    companion object {
        fun restore(value:JSONObject):CoffeeGame {
            require(value.getInt("schema")==1)
            val level=value.getInt("level");val array=value.getJSONArray("choices");val step=value.getInt("step")
            val selections=value.getInt("selections");val revisions=value.getInt("revisions");val complete=value.getBoolean("complete")
            require(level in 1..3&&array.length()==3&&step in 0..3&&selections in 0..100000&&revisions in 0..selections)
            val choices=(0..2).map{array.getInt(it)};require(choices.all{it in -1..level})
            val chosen=choices.count{it>=0};require(choices.take(chosen).none{it<0}&&selections-revisions==chosen&&step<=chosen)
            require(!complete||(step==3&&chosen==3))
            return CoffeeGame(level,choices.toMutableList(),step,selections,revisions,complete)
        }
    }
}
