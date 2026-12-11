package com.rehab2.rehabilitation

import org.json.JSONArray
import org.json.JSONObject

/** A voluntary, fully cued sequence in patient-selected beds. No decay or real-time timers. */
class GardenGame private constructor(val level:Int,private val stages:MutableList<Int>,initialSelection:Int,initialOther:Int) {
    constructor(level:Int):this(level,MutableList(level.also{require(it in 1..6)}){0},-1,0)
    var selection=initialSelection;private set
    var otherActions=initialOther;private set
    val size get()=stages.size
    val steps get()=stages.sum()
    val bouquets get()=stages.count{it==3}
    val complete get()=stages.all{it==3}
    val attempts get()=steps+otherActions
    fun stage(index:Int)=stages[index]
    fun select(index:Int):Boolean {if(index !in stages.indices||complete)return false;selection=index;return true}
    fun care(action:Int):Boolean {
        if(selection !in stages.indices||action !in 0..2||complete||stages[selection]==3)return false
        if(action==stages[selection])stages[selection]++ else {if(otherActions>=100000)return false;otherActions++}
        return true
    }
    fun snapshot()=JSONObject().put("schema",1).put("level",level).put("stages",JSONArray(stages)).put("selection",selection).put("otherActions",otherActions)
    companion object {
        fun restore(value:JSONObject):GardenGame {
            require(value.getInt("schema")==1)
            val level=value.getInt("level");val array=value.getJSONArray("stages");val selection=value.getInt("selection");val other=value.getInt("otherActions")
            require(level in 1..6&&array.length()==level&&selection in -1 until level&&other in 0..100000)
            val stages=(0 until level).map{array.getInt(it)};require(stages.all{it in 0..3})
            return GardenGame(level,stages.toMutableList(),selection,other)
        }
    }
}
