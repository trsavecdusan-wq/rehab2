package com.rehab2.data

import android.util.Base64
import org.json.JSONObject
import java.util.UUID
import javax.crypto.SecretKey

/** Scope is kept inside the encrypted local record, never in the wire event.
 * Old or unscoped drafts remain available for review but cannot be sent again
 * just because the new grant uses the same shared key. */
internal class OutboxScope(private val device:String,private val permission:Long,
                           private val catalog:String,private val inventory:String) {
    init { require(device.isNotBlank() && permission>0 && catalog.isNotBlank() && inventory.isNotBlank()) }

    fun pending(shared:String,epoch:Long,event:JSONObject):JSONObject =
        JSONObject().put("shared",shared).put("epoch",epoch).put("state","pending").put("event",event)
            .put("scope",JSONObject().put("device",device).put("permission",permission)
                .put("catalog",catalog).put("inventory",inventory))

    // Owner, shared profile and key epoch have already been matched by the caller.
    fun state(record:JSONObject):String {
        val state=record.optString("state")
        if(state!="pending")return state
        val scope=record.optJSONObject("scope")?:return "conflict"
        val revision=scope.opt("permission")
        return if(scope.opt("device")==device && scope.opt("catalog")==catalog &&
            scope.opt("inventory")==inventory && (revision is Int || revision is Long) &&
            (revision as Number).toLong()==permission) "pending" else "conflict"
    }
}

/** Local transaction boundary for one explicitly authorized tablet and one shared
 * profile. No direct Android settings/backup file is accepted as a wire record.
 * The controller supplies an independently provisioned data key and checks its
 * grant on every use. The key never travels in the outbox or a WorkRequest. */
internal class ProfileJournal(
    private val db:RehabDatabase, private val local:String, private val shared:String,
    private val epoch:Long, private val scope:OutboxScope, private val authorize:()->SecretKey
) {
    private val flags=Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
    private fun belongs(value:JSONObject)=value.optString("shared")==shared && value.optLong("epoch")==epoch
    private fun rows()=db.list(local,"sync").filter { belongs(it.value) }
    private fun outId(id:String):String {
        val tag=java.security.MessageDigest.getInstance("SHA-256").digest("$shared:$epoch:$id".toByteArray())
        return "out_"+tag.joinToString(""){"%02x".format(it)}
    }
    fun has(id:String)=db.record(local,"sync",outId(id))!=null
    fun rememberRemote(id:String) {
        if(!has(id))db.put(local,"sync",outId(id),0,JSONObject().put("shared",shared)
            .put("epoch",epoch).put("state","received"))
    }
    fun conflicted()=rows().any{scope.state(it.value)=="conflict"}
    private fun encode(b:ByteArray)=Base64.encodeToString(b,flags)
    private fun decode(s:String):ByteArray {
        require(s.length<=262144)
        return Base64.decode(s,flags).also{require(encode(it)==s)}
    }
    // Call inside the same db.atomic transaction as the domain edit. A retry sends
    // this very ciphertext and event ID, never a new random nonce or a new operation.
    fun enqueue(change:ProfileDelta,content:ByteArray) = db.atomic {
        require(change.patient==shared)
        val raw=change.seal(authorize(),content)
        val box=JSONObject().put("v",1).put("nonce",encode(raw.copyOfRange(0,12)))
            .put("ciphertext",encode(raw.copyOfRange(12,raw.size)))
        val event=JSONObject().put("kind",change.kind).put("id",change.id)
            .put("eventId",change.eventId).put("expected",change.expected)
            .put("deleted",change.deleted).put("value",box)
        val record=scope.pending(shared,epoch,event)
        db.put(local,"sync",outId(change.eventId),0,record)
    }
    // A malformed local source is retained in the original history. Record
    // only a scoped conflict, never a free-form track name or path.
    fun holdInvalid(id:String)=db.atomic {
        authorize()
        require(UUID.fromString(id).toString()==id)
        if(!has(id))db.put(local,"sync",outId(id),0,JSONObject().put("shared",shared)
            .put("epoch",epoch).put("state","conflict").put("reason","projection"))
        authorize()
        Unit
    }
    fun pending():List<JSONObject> {
        authorize()
        return rows().filter { scope.state(it.value)=="pending" }.map { it.value.getJSONObject("event") }
    }
    /** Re-open the durable entry just before dispatch. A previously enumerated
     * request is not authority to send after a correction, reset or role change.
     * Hold superseded ciphertext locally. Never rewrite a clinical result or an
     * operation that may already have reached the server on a lost response. */
    fun forDispatch(eventId:String,permission:com.rehab2.patient.UsageStore.Permission):JSONObject?=db.atomic {
        val key=authorize()
        val guide=com.rehab2.rehabilitation.PersonalGuide(db,local)
        check(permission.enabled && guide.permission()==permission)
        val row=checkNotNull(db.record(local,"sync",outId(eventId)))
        check(belongs(row.value))
        if(scope.state(row.value)!="pending")return@atomic null
        val event=row.value.getJSONObject("event")
        check(event.getString("eventId")==eventId)
        if(event.getString("kind")=="aiMemory"){
            check(event.get("id")==eventId && event.getLong("expected")==0L && event.get("deleted")==false)
            val delta=ProfileDelta(shared,"aiMemory",eventId,eventId,0,false)
            val box=event.getJSONObject("value")
            val nonce=decode(box.getString("nonce"))
            require(box.getInt("v")==1 && nonce.size==12)
            val content=delta.open(key,nonce+decode(box.getString("ciphertext")))
            val at=try {
                // Old ciphertext must meet today's projection too. Validate
                // the entire serialized object, including unparsed suffixes.
                val wire=try {
                    val value=JSONObject(String(content,Charsets.UTF_8))
                    check(value.get("eventId")==eventId)
                    val canonical=value.toString().toByteArray(Charsets.UTF_8)
                    try{require(content.contentEquals(canonical))}finally{canonical.fill(0)}
                    val projection=com.rehab2.rehabilitation.GuideExchange.choice(value)
                    require(com.rehab2.rehabilitation.GuideExchange.same(value,projection))
                    projection.getLong("at")
                }catch(_:org.json.JSONException){null}
                catch(_:IllegalArgumentException){null}
                catch(_:IllegalStateException){null}
                if(wire==null){
                    db.put(local,"sync",row.id,row.revision,row.value.put("state","conflict"))
                    authorize()
                    return@atomic null
                }
                wire
            }finally{content.fill(0)}
            if(at<=guide.since() || guide.exclusions(permission).any{it.getString("exclude")==eventId}){
                db.put(local,"sync",row.id,row.revision,row.value.put("state","withdrawn"))
                authorize()
                return@atomic null
            }
        }
        authorize()
        event
    }
    // A conflict retains the original encrypted draft. It is never silently rebased.
    fun finish(eventId:String,acceptedRevision:Long?)=db.atomic {
        authorize()
        val row=checkNotNull(db.record(local,"sync",outId(eventId)))
        check(belongs(row.value))
        val value=row.value
        val event=value.getJSONObject("event")
        check(scope.state(value)=="pending" && event.getString("eventId")==eventId)
        if(acceptedRevision==null)value.put("state","conflict")
        else {
            check(acceptedRevision==event.getLong("expected")+1)
            value.remove("event")
            value.remove("scope")
            value.put("state","sent").put("revision",acceptedRevision)
        }
        db.put(local,"sync",row.id,row.revision,value)
    }
    private fun marker()=rows().singleOrNull{it.value.optString("state")=="cursor"}
    fun cursor():Long { authorize();return marker()?.value?.getLong("after")?:0L }
    // apply must only write to this database, rejecting unapplied local conflicts.
    // Throwing rolls the whole page back, including the cursor.
    @JvmOverloads fun receive(after:Long,page:JSONObject,contiguous:Boolean=false,apply:(ProfileDelta,ByteArray)->Unit)=db.atomic {
        val key=authorize()
        val old=marker()
        check(after==(old?.value?.getLong("after")?:0L))
        val records=page.getJSONArray("records")
        require(records.length()<=64)
        if(contiguous)check(records.length()>0 || page.get("more")==false)
        var last=after
        for(i in 0 until records.length()){
            val row=records.getJSONObject(i)
            val delta=ProfileDelta(shared,row.getString("kind"),row.getString("id"),row.getString("eventId"),
                row.getLong("expected"),row.getBoolean("deleted"))
            check(row.getLong("revision")==delta.expected+1 && row.getLong("sequence")>last)
            if(contiguous)check(row.getLong("sequence")==last+1 && row.getLong("revision")==1L &&
                delta.expected==0L && !delta.deleted && delta.eventId==delta.id)
            val box=row.getJSONObject("value")
            check(box.getInt("v")==1)
            val nonce=decode(box.getString("nonce"))
            require(nonce.size==12)
            val content=delta.open(key,nonce+decode(box.getString("ciphertext")))
            try { apply(delta,content) } finally { content.fill(0) }
            last=row.getLong("sequence")
        }
        check(last==page.getLong("next"))
        if(last!=after){
            authorize()
            db.put(local,"sync",old?.id?:"cursor_"+UUID.randomUUID(),old?.revision?:0L,
                JSONObject().put("shared",shared).put("epoch",epoch).put("state","cursor").put("after",last))
        }
    }
}
