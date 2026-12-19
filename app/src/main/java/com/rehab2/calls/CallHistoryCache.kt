package com.rehab2.calls

import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject

/** Device projection from the existing authorized history endpoint. No pairing
 * secret, transcript, attachment, or per-device read flags enter profile sync. */
class CallHistoryCache(private val db:RehabDatabase,private val owner:String,binding:String,private val peer:Boolean){
    init { require(java.util.UUID.fromString(owner).toString()==owner && binding.matches(Regex("[a-f0-9]{64}"))) }
    private val key="history_"+(if(peer)"peer_" else "patient_")+binding
    data class Snapshot(val rows:List<JSONObject>,val read:Set<String>)
    private fun project(data:JSONArray,now:Long):List<JSONObject>{
        require(data.length()<=100 && now>0)
        val seen=hashSetOf<String>()
        val rows=mutableListOf<JSONObject>()
        for(i in 0 until data.length()){
            val v=data.getJSONObject(i)
            val id=v.getString("id")
            val contact=v.getString("contact")
            val started=v.getLong("startedAt")
            val caller=v.getString("caller")
            val outcome=v.getString("outcome")
            require(id.matches(Regex("[a-f0-9]{48}")) && seen.add(id))
            require(contact.matches(Regex("[A-Za-z0-9_-]{1,160}")) && (peer || contact.startsWith(owner+"_")))
            require(started>0 && caller in setOf("peer","patient"))
            require(outcome in setOf("missed","ringing","declined","accepted","ended"))
            if(now-started>=30*86400000L)continue
            val row=JSONObject().put("id",id).put("contact",contact).put("startedAt",started)
                .put("outcome",outcome).put("caller",caller)
            for(k in listOf("acceptedAt","endedAt"))if(v.has(k))row.put(k,v.getLong(k).also{require(it>=started)})
            if(row.has("acceptedAt") && row.has("endedAt"))require(row.getLong("acceptedAt")<=row.getLong("endedAt"))
            for(k in listOf("handledHere","missedMailOwner","interrupted")){
                if(v.has(k) && (!peer || k=="interrupted"))row.put(k,v.get(k).also{require(it is Boolean)})
            }
            rows.add(row)
        }
        return rows
    }
    private fun snapshot(value:JSONObject,now:Long):Snapshot{
        val rows=project(value.getJSONArray("rows"),now)
        val ids=rows.map{it.getString("id")}.toSet()
        val read=value.getJSONArray("read")
        require(read.length()<=100)
        return Snapshot(rows,(0 until read.length()).map{read.getString(it)}.filter{it in ids}.toSet())
    }
    fun load(now:Long,legacy:()->JSONObject):Snapshot =
        snapshot(db.record(owner,"state",key)?.value ?: legacy(),now)

    /** An old open history dialog can acknowledge only its displayed IDs, never replace newer rows. */
    fun update(now:Long,received:JSONArray?,ack:Set<String>,legacy:()->JSONObject,valid:()->Boolean):Snapshot=db.atomic{
        check(valid())
        val old=db.record(owner,"state",key)
        val source=old?.value ?: legacy()
        val rows=project(received?:source.getJSONArray("rows"),now)
        val seen=source.getJSONArray("read")
        require(seen.length()<=100)
        val keep=(0 until seen.length()).map{seen.getString(it)}.toSet()+ack
        val read=rows.map{it.getString("id")}.filter{it in keep}.toSet()
        val value=JSONObject().put("rows",JSONArray(rows)).put("read",JSONArray(read.sorted()))
        check(valid())
        if(old==null || old.value.toString()!=value.toString())
            db.put(owner,"state",key,old?.revision?:0,value)
        check(valid())
        Snapshot(rows,read)
    }
}
