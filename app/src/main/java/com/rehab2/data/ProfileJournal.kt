package com.rehab2.data

import android.util.Base64
import org.json.JSONObject
import java.util.UUID
import javax.crypto.SecretKey

/** Local transaction boundary for one explicitly authorized tablet and one shared
 * profile. No direct Android settings/backup file is accepted as a wire record.
 * The controller supplies an independently provisioned data key and checks its
 * grant on every use. The key never travels in the outbox or a WorkRequest. */
internal class ProfileJournal(
    private val db:RehabDatabase, private val local:String, private val shared:String,
    private val epoch:Long, private val authorize:()->SecretKey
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
    fun conflicted()=rows().any{it.value.optString("state")=="conflict"}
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
        val record=JSONObject().put("shared",shared).put("epoch",epoch).put("state","pending").put("event",event)
        db.put(local,"sync",outId(change.eventId),0,record)
    }
    fun pending():List<JSONObject> {
        authorize()
        return rows().filter { it.value.optString("state")=="pending" }.map { it.value.getJSONObject("event") }
    }
    // A conflict retains the original encrypted draft. It is never silently rebased.
    fun finish(eventId:String,acceptedRevision:Long?)=db.atomic {
        authorize()
        val row=checkNotNull(db.record(local,"sync",outId(eventId)))
        check(belongs(row.value))
        val value=row.value
        val event=value.getJSONObject("event")
        check(value.getString("state")=="pending" && event.getString("eventId")==eventId)
        if(acceptedRevision==null)value.put("state","conflict")
        else {
            check(acceptedRevision==event.getLong("expected")+1)
            value.remove("event")
            value.put("state","sent").put("revision",acceptedRevision)
        }
        db.put(local,"sync",row.id,row.revision,value)
    }
    private fun marker()=rows().singleOrNull{it.value.optString("state")=="cursor"}
    fun cursor():Long { authorize();return marker()?.value?.getLong("after")?:0L }
    // apply must only write to this database, rejecting unapplied local conflicts.
    // Throwing rolls the whole page back, including the cursor.
    fun receive(after:Long,page:JSONObject,apply:(ProfileDelta,ByteArray)->Unit)=db.atomic {
        val key=authorize()
        val old=marker()
        check(after==(old?.value?.getLong("after")?:0L))
        val records=page.getJSONArray("records")
        require(records.length()<=64)
        var last=after
        for(i in 0 until records.length()){
            val row=records.getJSONObject(i)
            val delta=ProfileDelta(shared,row.getString("kind"),row.getString("id"),row.getString("eventId"),
                row.getLong("expected"),row.getBoolean("deleted"))
            check(row.getLong("revision")==delta.expected+1 && row.getLong("sequence")>last)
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
