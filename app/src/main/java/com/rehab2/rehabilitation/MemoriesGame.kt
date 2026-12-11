package com.rehab2.rehabilitation

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Self-reported reactions to a permitted photo. No recognition/recall score or inferred feeling. */
class MemoriesGame private constructor(val level:Int,val photo:String,val fingerprint:String,private val answers:MutableList<Int>,initialStep:Int) {
    constructor(level:Int,photo:String,fingerprint:String):this(level,photo,fingerprint,MutableList(level.also{require(it in 1..3)}){-1},0){
        require(UUID.fromString(photo).toString()==photo&&fingerprint.matches(Regex("[0-9a-f]{64}")))
    }
    var step=initialStep;private set
    val complete get()=step==level
    val awaitingNext get()=!complete&&answers[step]>=0
    val responses get()=answers.indices.count{answers[it]>=0&&answers[it]!=options(it)-1}
    val skipped get()=answers.indices.count{answers[it]==options(it)-1}
    fun answer(index:Int)=answers[index]
    fun options(question:Int):Int {require(question in 0..2);return if(question==0)3 else 4}
    fun choose(option:Int):Boolean {if(complete||awaitingNext||option !in 0 until options(step))return false;answers[step]=option;return true}
    fun next():Boolean {if(!awaitingNext)return false;step++;return true}
    fun snapshot()=JSONObject().put("schema",1).put("level",level).put("photo",photo).put("fingerprint",fingerprint).put("answers",JSONArray(answers)).put("step",step)
    companion object {
        fun restore(value:JSONObject):MemoriesGame {
            require(value.getInt("schema")==1)
            val level=value.getInt("level");val id=value.getString("photo");val hash=value.getString("fingerprint");val step=value.getInt("step");val a=value.getJSONArray("answers")
            require(level in 1..3&&a.length()==level&&step in 0..level&&UUID.fromString(id).toString()==id&&hash.matches(Regex("[0-9a-f]{64}")))
            val answers=(0 until level).map{a.getInt(it)};val game=MemoriesGame(level,id,hash,answers.toMutableList(),step)
            require(answers.indices.all{answers[it] in -1 until game.options(it)})
            require(answers.take(step).all{it>=0}&&answers.drop(step+1).all{it==-1})
            return game
        }
    }
}
