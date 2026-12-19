package com.rehab2.calls

import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject

/** Reuse the encrypted, portable patient database. Never send these rows via
 * ProfileExchange. The handling device alone owns the delivery lease. */
class CallReportLedger(private val db:RehabDatabase,private val owner:String){
    init { require(java.util.UUID.fromString(owner).toString()==owner) }

    private val head="pending_calls_v2"
    private fun key(id:String):String {
        require(id.matches(Regex("[0-9a-f]{48}")))
        return "call_queue_$id"
    }
    private fun index():MutableList<String>{
        val row=db.record(owner,"state",head)?:return mutableListOf()
        val ids=row.value.getJSONArray("ids")
        return (0 until ids.length()).map{ids.getString(it).also{v->key(v)}}.toMutableList().also{
            check(it.distinct().size==it.size)
        }
    }
    private fun publish(ids:List<String>){
        val old=db.record(owner,"state",head)
        require(ids.size<=4096)
        db.put(owner,"state",head,old?.revision?:0,JSONObject().put("ids",JSONArray(ids)))
    }
    private fun validate(id:String,v:JSONObject){
        require(v.getString("id")==id && v.getString("patient")==owner && v.getString("contact").isNotBlank())
        require(v.getString("caller") in setOf("patient","peer") && v.getLong("createdAt")>0)
        require((v.optJSONArray("selections")?.length()?:0)<=100 && !v.has("result"))
        require(v.toString().toByteArray(Charsets.UTF_8).size<=768*1024)
    }
    fun begin(row:JSONObject)=db.atomic{
        val id=row.getString("id")
        val item=key(id)
        // Old cached text is never authorization and never needed to retry.
        val copy=JSONObject(row.toString()).apply{remove("result")}
        validate(id,copy)
        val old=db.record(owner,"state",item)
        if(old==null){
            val ids=index()
            check(id !in ids)
            db.put(owner,"state",item,0,copy)
            ids.add(id)
            publish(ids)
        }else if(!old.value.has("retired")){
            validate(id,old.value)
            check(old.value.getString("contact")==copy.getString("contact") && old.value.getString("caller")==copy.getString("caller"))
        }
        Unit
    }
    fun read(id:String):JSONObject?{
        val row=db.record(owner,"state",key(id))?:return null
        if(row.value.has("retired"))return null
        return row.value.also{validate(id,it)}
    }
    fun contains(id:String)=db.record(owner,"state",key(id))!=null
    private fun update(id:String,change:(JSONObject)->Unit)=db.atomic{
        val item=key(id)
        val old=checkNotNull(db.record(owner,"state",item))
        val value=old.value
        validate(id,value)
        change(value)
        validate(id,value)
        db.put(owner,"state",item,old.revision,value)
        Unit
    }
    @JvmOverloads fun selection(id:String,label:String,path:String,reference:JSONObject?=null)=update(id){row->
        check(!row.optBoolean("mailQueued"))
        val selections=row.optJSONArray("selections")?:JSONArray()
        if(selections.length()<100){
            val item=JSONObject().put("label",label.take(500))
            if(reference!=null && reference.getString("path")==path)item.put("catalogImage",reference)
            selections.put(item)
        }
        row.put("selections",selections)
    }
    fun stop(id:String)=update(id){it.put("stopForCall",true)}
    fun queued(id:String)=update(id){it.put("mailQueued",true);it.remove("selections")}
    fun hold(id:String)=update(id){row->
        val created=row.getLong("createdAt")
        require(created in 1L..(Long.MAX_VALUE-604800001L))
        row.put("state","manual_review").put("nextAt",created+604800001L)
    }
    fun postpone(id:String,now:Long):Int{
        var attempts=0
        update(id){row->
            attempts=row.optInt("attempts").coerceIn(0,9999)+1
            row.put("attempts",attempts).put("nextAt",now+minOf(3600000L,30000L*(1L shl minOf(attempts,6))))
        }
        return attempts
    }
    fun next(now:Long,active:String?):JSONObject?=db.atomic {
        for(id in index()){
            if(id==active)continue
            val v=checkNotNull(read(id))
            if(v.optLong("nextAt")<=now)return@atomic v
        }
        null
    }
    fun retire(id:String,expired:Boolean)=db.atomic{
        val item=key(id)
        val current=checkNotNull(db.record(owner,"state",item))
        if(current.value.has("retired"))return@atomic
        validate(id,current.value)
        val ids=index()
        check(ids.remove(id))
        // Retain a receipt only. A stale legacy copy cannot resurrect the payload.
        db.put(owner,"state",item,current.revision,JSONObject().put("retired",if(expired)"expired" else "delivered"))
        publish(ids)
        Unit
    }
}

/** A persisted filename never authorizes reading a file. Only a live catalogue
 * lookup can supply the candidate. Missing or changed bindings give text only. */
object CallCatalogImage {
    fun reference(owner:String,id:String?,file:java.io.File?):JSONObject?=runCatching {
        if(id.isNullOrBlank() || id.length>256 || file==null || !file.isFile)return null
        val size=file.length()
        val modified=file.lastModified()
        if(size !in 1..16L*1024*1024 || modified<=0L || !file.isAbsolute)return null
        JSONObject().put("owner",owner).put("id",id).put("path",file.absolutePath)
            .put("size",size).put("modified",modified)
    }.getOrNull()
    fun resolve(ref:JSONObject?,owner:String,current:()->String,lookup:(String)->java.io.File?):java.io.File?=runCatching {
        if(ref==null || ref.getString("owner")!=owner || current()!=owner)return null
        val id=ref.getString("id")
        if(id.isBlank() || id.length>256)return null
        val file=lookup(id)?:return null
        if(file.absolutePath!=ref.getString("path") || file.canonicalFile!=file.absoluteFile)return null
        val now=reference(owner,id,file)?:return null
        file.takeIf{now.getLong("size")==ref.getLong("size") &&
            now.getLong("modified")==ref.getLong("modified") && current()==owner}
    }.getOrNull()
}
