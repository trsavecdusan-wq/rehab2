package com.rehab2.calls

import com.rehab2.data.RehabDatabase
import com.rehab2.rehabilitation.PersonalGuide
import org.json.JSONArray
import org.json.JSONObject

/** Device-private index, never a second statistics stream. A pointer is
 * meaningful only while the original permitted practice event is readable. */
class CallTimeline(private val db:RehabDatabase,private val owner:String,device:String,private val peer:Boolean){
    init { require(device.matches(Regex("[a-f0-9]{64}"))) }
    private val key="timeline_"+(if(peer)"peer_" else "patient_")+device
    private val idPattern=Regex("[a-f0-9]{48}")
    private val faults=mapOf("RECONNECT" to "retry","TERMINAL_ERROR" to "failed",
        "REMOTE_AUDIO_FAILED" to "audio","PLAYBACK_ERROR" to "playback",
        "TRANSCRIPTION_ERROR" to "transcription","SIGNAL_ERROR" to "signal")
    private fun rows(value:JSONObject?):List<JSONObject>{
        val data=value?.getJSONArray("entries")?:return emptyList()
        return (0 until data.length()).map{data.getJSONObject(it)}
    }
    fun append(id:String,event:String,ref:String,now:Long,valid:()->Boolean)=db.atomic{
        require(id.matches(idPattern) && now>0L)
        val activity=event=="PRACTICE"
        if(activity)require(!peer && java.util.UUID.fromString(ref).toString()==ref)
        else require(event in faults && ref.isEmpty())
        check(valid())
        val old=db.record(owner,"state",key)
        val list=rows(old?.value).filter{now-it.getLong("when") in 0..30L*86400000L}
        if(list.any{it.getString("id")==id && it.getString("type")==event && it.optString("ref")==ref})return@atomic
        val row=JSONObject().put("id",id).put("type",event).put("when",now)
        if(activity)row.put("ref",ref)
        check(valid())
        db.put(owner,"state",key,old?.revision?:0,JSONObject().put("entries",JSONArray(list.takeLast(199)+row)))
        Unit
    }
    fun read(ids:Set<String>,now:Long):Map<String,List<String>> {
        val records=rows(db.record(owner,"state",key)?.value).filter{
            it.getString("id") in ids && now-it.getLong("when") in 0..30L*86400000L
        }
        val events=if(peer || records.none{it.has("ref")})emptyMap() else
            PersonalGuide(db,owner).events().filter{it.optString("module")=="practice" && it.optBoolean("shared") &&
                it.optString("outcome")!="DECLINED"}.associateBy{it.optString("eventId")}
        return records.groupBy{it.getString("id")}.mapValues{(_,rows)->
            rows.mapNotNull{row->
                if(row.getString("type")=="PRACTICE"){
                    events[row.getString("ref")]?.optString("exercise")?.takeIf{it in PersonalGuide.games}?.let{"web.play.$it"}
                }else faults[row.getString("type")]?.let{"call.history.event.$it"}
            }.distinct()
        }
    }
}
