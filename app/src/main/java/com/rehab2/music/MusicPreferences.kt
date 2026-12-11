package com.rehab2.music

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Patient-owned favourites, independent of the existing device-local imported library. */
object MusicPreferences {
    fun favorites(owner:String,value:JSONObject?):Set<String> {
        require(UUID.fromString(owner).toString()==owner)
        if(value==null)return emptySet()
        require(value.getInt("schema")==1&&value.getString("patient")==owner)
        val list=value.getJSONArray("favorites");require(list.length()<=500)
        return (0 until list.length()).map{list.getString(it).also{id->require(UUID.fromString(id).toString()==id)}}.toSet()
    }
    fun snapshot(owner:String,ids:Set<String>):JSONObject {
        val value=JSONObject().put("schema",1).put("patient",owner).put("favorites",JSONArray(ids.sorted()))
        favorites(owner,value);return value
    }
    /** Voluntary tapping, not a timing test or speech/clinical ability estimate. No audio capture. */
    class Rhythm {
        var taps=0;private set
        private var previous=-1L
        fun tap(now:Long):Boolean {
            if(now<0||now<previous||(previous>=0&&now-previous<100)||taps>=1000)return false
            previous=now;taps++;return true
        }
        fun reset(){taps=0;previous=-1}
    }
}
