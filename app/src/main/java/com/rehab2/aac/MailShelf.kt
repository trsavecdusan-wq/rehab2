package com.rehab2.aac

import com.rehab2.data.RehabDatabase
import org.json.JSONObject
import java.util.UUID

/** Local only. No raw recipient, filename, patient text or external service ID
 * in record keys. An encrypted directory maps logical names onto reusable slots.
 * A committed receipt must shadow any earlier file until ordinary expiry.
 * Updates and their directory entries always travel in one SQL transaction. */
internal class MailShelf(private val db:RehabDatabase,private val patient:String) {
    companion object {
        const val EVENTS="pending-events.json"
        private const val INDEX="mail_index_v1"
        private const val BLOCK=48*1024
        private const val MAX=4*1024*1024
        private const val LIMIT=90
        private val MAIL=Regex("mail-[a-zA-Z0-9_-]{1,200}\\.json")
        // Bind before queuing. Never attach today's grant to yesterday's mail.
        fun route(patient:String,device:String,grant:com.rehab2.data.ProfileExchange.Grant?):String {
            require(UUID.fromString(patient).toString()==patient && device.matches(Regex("[a-f0-9]{64}")))
            val parts=org.json.JSONArray().put("mail-v1").put(patient).put(device)
            if(grant==null)parts.put("local") else {
                require(grant.device==device && grant.local==patient && grant.active())
                parts.put("shared").put(grant.shared).put(grant.epoch).put(grant.permission)
                    .put(grant.catalog).put(grant.inventory).put(grant.pin).put(grant.version)
                    .put(grant.start).put(grant.end)
            }
            return com.rehab2.security.ProfileKeyEnvelope.digest(parts.toString().toByteArray(Charsets.UTF_8))
        }
        fun matches(row:JSONObject,current:String):Boolean =
            current.matches(Regex("[a-f0-9]{64}")) && row.opt("mailRoute")==current

        /** Compare the audience at capture and dispatch, including all changes
         * made before the first report exists. This digest is local only. */
        fun audience(addresses:List<String>):String {
            require(addresses.size in 1..3 && addresses.distinctBy{it.trim().lowercase()}.size==addresses.size)
            require(addresses.all{it.isNotBlank() && it==it.trim() && it.length<=320})
            val sorted=org.json.JSONArray(addresses.sorted()).toString()
            return com.rehab2.security.ProfileKeyEnvelope.digest(sorted.toByteArray(Charsets.UTF_8))
        }
        fun sameAudience(row:JSONObject,route:String,addresses:List<String>)=runCatching {
            matches(row,route) && row.opt("audience")==audience(addresses)
        }.getOrDefault(false)

        fun approvedDestinations(row:JSONObject,allowed:List<String>):Boolean = runCatching {
            val to=row.getJSONArray("to")
            val targets=(0 until to.length()).map{to.get(it) as String}
            require(targets.isNotEmpty() && targets.all{it.isNotBlank() && it in allowed})
            require(targets.distinctBy{it.trim().lowercase()}.size==targets.size)
            if(row.has("deliveries")){
                val deliveries=row.getJSONArray("deliveries")
                require(deliveries.length()==targets.size)
                val ids=HashSet<String>()
                val listed=(0 until deliveries.length()).map{
                    val one=deliveries.getJSONObject(it)
                    val key=one.getString("id")
                    require(key.startsWith(row.getString("id")+"-") && ids.add(key))
                    val address=one.getJSONArray("to")
                    require(address.length()==1)
                    address.get(0) as String
                }
                require(listed.sorted()==targets.sorted())
            }
            true
        }.getOrDefault(false)
        fun valid(name:String)=name==EVENTS || MAIL.matches(name)
    }
    init { require(UUID.fromString(patient).toString()==patient) }
    private fun key(slot:Int,page:Int)="mail_v1_${slot}_$page"
    private fun directory():Pair<Long,JSONObject> {
        val record=db.record(patient,"archive",INDEX)
        if(record==null){
            check(db.record(patient,"archive",key(0,0))==null)
            return 0L to JSONObject()
        }
        val index=record.value
        require(index.length()<=51)
        val seen=HashSet<Int>()
        for(name in index.keys()){
            val info=index.getJSONObject(name)
            val slot=info.getInt("slot")
            require(valid(name) && slot in 0..50 && seen.add(slot))
            require(info.getInt("pages") in 1..LIMIT && info.getLong("batch") in 1L..record.revision)
            require(info.getLong("at")>0)
        }
        return record.revision to index
    }
    fun entries(ready:Boolean=false):Map<String,Long> = db.atomic {
        val index=directory().second
        index.keys().asSequence().filter {
            !ready || !index.getJSONObject(it).optBoolean("terminal")
        }.associateWith { index.getJSONObject(it).getLong("at") }
    }
    private fun validate(name:String,row:JSONObject):Long {
        require(valid(name))
        val id=row.getString("id")
        require(id.matches(Regex("[a-zA-Z0-9_-]{1,200}")))
        if(name==EVENTS) {
            require(row.getJSONArray("events").length()<=500)
            return row.getLong("since").also{require(it>0)}
        }
        require(row.getString("patient")==patient && name=="mail-$id.json")
        return row.getLong("createdAt").also{require(it>0)}
    }
    private fun load(name:String,info:JSONObject):JSONObject {
        val text=StringBuilder()
        for(i in 0 until info.getInt("pages")){
            val page=checkNotNull(db.record(patient,"archive",key(info.getInt("slot"),i))).value
            check(page.getLong("batch")==info.getLong("batch"))
            val chunk=page.getString("part")
            require(chunk.length in 1..BLOCK && text.length+chunk.length<=MAX)
            text.append(chunk)
        }
        return JSONObject(text.toString()).also{ check(validate(name,it)==info.getLong("at")) }
    }
    fun read(name:String):JSONObject?=db.atomic {
        require(valid(name))
        directory().second.optJSONObject(name)?.let{load(name,it)}
    }
    /** Separate the old encrypted group before accepting an event for a
     * different audience. A full queue or an interrupted write keeps the original
     * pending record. The held group can never become a delivery. */
    fun saveEvents(next:JSONObject,expected:String?,allowed:()->Boolean)=db.atomic {
        require(next.getString("audience").matches(Regex("[a-f0-9]{64}")) &&
            next.getString("mailRoute").matches(Regex("[a-f0-9]{64}")))
        val old=read(EVENTS)
        check(old?.getString("id")==expected && allowed())
        if(old!=null && (old.opt("audience")!=next.opt("audience") || old.opt("mailRoute")!=next.opt("mailRoute"))){
            check(old.getString("id")!=next.getString("id"))
            val id="held-"+UUID.randomUUID()
            val held=JSONObject().put("id",id).put("kind","events").put("createdAt",old.getLong("since"))
                .put("patient",patient).put("to",org.json.JSONArray()).put("state","manual_review").put("group",old)
            save("mail-$id.json",held,allowed)
            retire(EVENTS,System.currentTimeMillis())
        }
        save(EVENTS,next,allowed)
    }
    fun save(name:String,row:JSONObject,allowed:()->Boolean)=db.atomic {
        check(allowed())
        val at=validate(name,row)
        val (revision,index)=directory()
        val previous=index.optJSONObject(name)
        if(previous!=null){
            val old=load(name,previous)
            require(old.opt("mailRoute")==row.opt("mailRoute"))
            if(name==EVENTS)require(old.opt("audience")==row.opt("audience"))
            if(name!=EVENTS) {
                require(at==previous.getLong("at") && old.getString("kind")==row.getString("kind"))
                require(old.getJSONArray("to").toString()==row.getJSONArray("to").toString())
                check(old.optString("state") !in setOf("accepted","cancelled","expired","manual_review") ||
                    old.optString("state")==row.optString("state"))
            }
        }
        val taken=index.keys().asSequence().map{index.getJSONObject(it).getInt("slot")}.toSet()
        require(previous!=null || name==EVENTS || index.length()-(if(index.has(EVENTS))1 else 0)<50)
        val slot=previous?.getInt("slot") ?: (0..50).first{it !in taken}
        val text=row.toString()
        require(text.length in 2..MAX)
        var page=0
        var start=0
        val oldPages=previous?.getInt("pages")?:0
        while(start<text.length || page<oldPages) {
            var end=minOf(start+BLOCK,text.length)
            if(end<text.length && text[end-1].isHighSurrogate())end--
            val id=key(slot,page)
            val old=db.record(patient,"archive",id)
            if(page>=oldPages)check(old==null || old.value.length()==0)
            val value=JSONObject()
            if(start<end)value.put("batch",revision+1).put("part",text.substring(start,end))
            db.put(patient,"archive",id,old?.revision?:0,value)
            start=end
            page++
            if(start==text.length && value.length()!=0)
                index.put(name,JSONObject().put("slot",slot).put("pages",page).put("at",at)
                    .put("terminal",row.optString("state") in setOf("accepted","expired","cancelled","manual_review"))
                    .put("batch",revision+1))
        }
        check(page<=LIMIT)
        db.put(patient,"archive",INDEX,revision,index)
        check(allowed())
    }
    /** Only committed event handoff, opted-out events or normal retention expiry. */
    fun retire(name:String,now:Long)=db.atomic {
        require(valid(name))
        val (revision,index)=directory()
        val info=index.optJSONObject(name)?:return@atomic
        check(name==EVENTS || now-info.getLong("at")>7L*86400000)
        load(name,info)
        for(i in 0 until info.getInt("pages")){
            val id=key(info.getInt("slot"),i)
            val old=checkNotNull(db.record(patient,"archive",id))
            db.put(patient,"archive",id,old.revision,JSONObject())
        }
        index.remove(name)
        db.put(patient,"archive",INDEX,revision,index)
        Unit
    }
}
