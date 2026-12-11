package com.rehab2.rehabilitation

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Spatial placement against a visible reference. The photo itself is never part of a result/export. */
class PhotoPuzzle private constructor(val level:Int,val photo:String,val fingerprint:String,private val seed:Long,
    private val placed:MutableSet<Int>,initialSelection:Int,initialMisses:Int) {
    constructor(level:Int,photo:String,fingerprint:String,seed:Long):this(level,photo,fingerprint,seed,mutableSetOf(),-1,0) {
        require(level in 1..6&&UUID.fromString(photo).toString()==photo&&fingerprint.matches(Regex("[0-9a-f]{64}")))
    }
    var selection=initialSelection;private set
    var misses=initialMisses;private set
    val columns get()=when(level){1,2->2;3,4->3;else->4}
    val rows get()=when(level){1->1;2,3->2;4,5->3;else->4}
    val size get()=columns*rows
    val order:List<Int> get()=(0 until size).shuffled(java.util.Random(seed))
    val hits get()=placed.size
    val attempts get()=hits+misses
    val complete get()=hits==size
    fun placed(slot:Int)=slot in placed
    fun select(piece:Int):Boolean {if(piece !in 0 until size||piece in placed||complete||piece==selection)return false;selection=piece;return true}
    fun place(slot:Int):Boolean {
        if(slot !in 0 until size||slot in placed||selection<0||complete)return false
        if(slot==selection){placed.add(slot);selection=-1}else{if(misses>=100000)return false;misses++};return true
    }
    fun snapshot()=JSONObject().put("schema",1).put("level",level).put("photo",photo).put("fingerprint",fingerprint).put("seed",seed)
        .put("placed",JSONArray(placed.sorted())).put("selection",selection).put("misses",misses)
    companion object {
        fun restore(value:JSONObject):PhotoPuzzle {
            require(value.getInt("schema")==1)
            val level=value.getInt("level");val id=value.getString("photo");val hash=value.getString("fingerprint")
            require(level in 1..6&&UUID.fromString(id).toString()==id&&hash.matches(Regex("[0-9a-f]{64}")))
            val a=value.getJSONArray("placed");require(a.length()<=16);val placed=(0 until a.length()).map{a.getInt(it)}
            val selection=value.getInt("selection");val misses=value.getInt("misses");require(misses in 0..100000&&placed.distinct().size==placed.size)
            val game=PhotoPuzzle(level,id,hash,value.getLong("seed"),placed.toMutableSet(),selection,misses)
            require(placed.all{it in 0 until game.size}&&selection in -1 until game.size&&selection !in placed)
            return game
        }
    }
}
