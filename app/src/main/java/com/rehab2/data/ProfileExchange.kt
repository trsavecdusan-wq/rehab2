package com.rehab2.data

import android.content.Context
import android.util.Base64
import com.rehab2.aac.LiveBackend
import com.rehab2.aac.LiveReporting
import com.rehab2.calls.CallNetwork
import com.rehab2.patient.PatientUsage
import com.rehab2.patient.UsageStore
import com.rehab2.rehabilitation.GuideExchange
import com.rehab2.rehabilitation.LearningCatalog
import com.rehab2.rehabilitation.PersonalGuide
import com.rehab2.security.DeviceKey
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

/** Only a separate local data grant and the matching remote registration allow exchange.
 * Neither a phone token nor an incoming-call group is sufficient. */
internal object ProfileExchange {
    private const val ORIGIN="https://novarehab-backend.onrender.com"
    data class Grant(val local:String,val shared:String,val epoch:Long,val device:String,val permission:Long,
                     val catalog:String,val inventory:String,val pin:String="",val start:Long=0,val end:Long=Long.MAX_VALUE,val version:Int=2) {
        fun active()=System.currentTimeMillis() in start until end
        fun requireCurrent(c:Context) {
            check(active() && local==LiveReporting.owner(c) && current(c,local)==this)
        }
        fun outbox()=OutboxScope(device,permission,catalog,inventory)
        fun authorized(db:RehabDatabase):Boolean {
            val p=UsageStore(db).permission(local)
            return p.enabled && p.revision==permission
        }
        fun key(c:Context):javax.crypto.SecretKey {
            requireCurrent(c)
            return DeviceKey.get(if(pin.isEmpty())"rehab-profile-v1:$device:$local:$shared:$epoch" else "rehab-grant-v2:$pin",false)
        }
    }

    fun current(c:Context,local:String):Grant? {
        if(CallNetwork.peer(c))return null
        val row=LiveBackend.profileGrant(c,local)?:return null
        val grant=Grant(local,row.getString("shared"),row.getLong("epoch"),row.getString("device"),row.getLong("permission"),
            row.optString("catalog",""),row.optString("inventory",""),row.optString("enrollment",""),
            row.optLong("start",0),row.optLong("end",Long.MAX_VALUE),row.optInt("exchangeVersion",2))
        check(grant.version==2 || (grant.version==3 && row.has("enrollment")))
        if(row.has("enrollment"))check(grant.pin.matches(Regex("[a-f0-9]{64}")) &&
            row.getLong("end")>row.getLong("start") && row.getString("profile")==local)
        check(grant.shared.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9_-]{0,79}")) && grant.epoch>0 &&
            grant.device==LiveBackend.tabletFingerprint(c))
        return grant
    }

    private fun validateId(id:String) { require(UUID.fromString(id).toString()==id) }

    /** Strict projection. Do not copy arbitrary event fields, utterances, names or local preferences. */
    private fun choice(row:JSONObject):JSONObject {
        val id=row.getString("eventId")
        validateId(id)
        val kind=row.getString("module")
        val out=JSONObject().put("eventId",id).put("at",row.getLong("at").also{require(it>0)}).put("module",kind)
        if(kind!="music")out.put("language",row.getString("language").also{require(it.matches(Regex("[a-zA-Z-]{2,16}")))})
        when(kind){
            "practice"->{
                out.put("exercise",row.getString("exercise").also{require(it in PersonalGuide.games)})
                out.put("outcome",row.getString("outcome").also{require(it in setOf("STOPPED","DECLINED","COMPLETED","WON","LOST","DRAW"))})
                out.put("shared",row.getBoolean("shared")).put("durationMs",row.getLong("durationMs").also{require(it in 0..86400000L)})
                out.put("level",row.getInt("level").also{require(it in 2..3)})
                for(k in listOf("correct","help","errors","attempts"))out.put(k,row.getInt(k).also{require(it in 0..1000)})
            }
            "answer"->{
                require(row.getString("outcome")=="CHOSEN" && row.getString("language") in setOf("sl","uk"))
                out.put("outcome","CHOSEN").put("exercise",row.getString("exercise").also{
                    require(it in PersonalGuide.answerIds)
                })
            }
            "choice"->{
                require(row.getString("outcome")=="CHOSEN")
                out.put("outcome","CHOSEN").put("exercise",row.getString("exercise").also{
                    require(it in LearningCatalog.categories+listOf("games","social","communication","puzzle","drawing","music"))
                })
            }
            "video"->{
                out.put("source",row.getString("source").also{require(it.matches(Regex("[0-9a-f]{64}")))})
                if(row.has("proof"))out.put("outcome",row.getString("outcome").also{require(it=="CHOSEN")})
            }
            "music"->out.put("exercise","music").put("track",row.getString("track").also{require(it.length in 1..96)})
                .put("outcome",row.getString("outcome").also{require(it=="PLAYED"||it=="COMPLETED"||(row.has("proof")&&it=="CHOSEN"))})
            else->error("UNSUPPORTED_ACTIVITY")
        }
        com.rehab2.rehabilitation.ChoiceOrigin.project(row,out)
        return out
    }

    /** Pull confirmed activities and measured intervals through the existing stores.
     * Unsupported kinds stop the page instead of discarding unprocessed changes. */
    private fun matches(row:JSONObject,g:Grant)=row.optString("shared")==g.shared && row.optLong("epoch")==g.epoch
    private class PermissionChanged:IllegalStateException()
    private const val STATUS="exchange_status"
    private val catalogProof=ReviewedCatalog.Verification()
    private fun catalogState(row:JSONObject,g:Grant):String {
        val state=row.optString("catalogState","local")
        return if(state=="staged" && !catalogProof.fresh(g,android.os.SystemClock.elapsedRealtime()))
            "transferring" else state
    }
    private fun previous(db:RehabDatabase,g:Grant)=db.record(g.local,"sync",STATUS)?.value?.takeIf {
        matches(it,g) && it.optString("device")==g.device && it.optLong("permission")==g.permission &&
            it.optString("catalog")==g.catalog && it.optString("inventory")==g.inventory
    } ?: JSONObject().put("shared",g.shared).put("epoch",g.epoch).put("device",g.device)
        .put("permission",g.permission).put("catalog",g.catalog).put("inventory",g.inventory)

    data class Status(val result:String,val last:Long=0,val pending:Int=0,val conflicts:Int=0,
                      val devices:JSONArray=JSONArray(),val checked:Long=0,val catalogState:String="local",val verified:Long=0)
    fun status(c:Context,patient:String):Status {
        val g=current(c,patient)?:return Status("disabled")
        if(!g.active())return Status("denied")
        g.requireCurrent(c)
        return RehabDatabase(c).use { db->
            val row=previous(db,g)
            val scope=if(g.authorized(db) && g.catalog.isNotBlank() && g.inventory.isNotBlank())g.outbox() else null
            val states=db.list(patient,"sync").filter{matches(it.value,g)}.map {
                scope?.state(it.value) ?: when(val state=it.value.optString("state")){
                    "pending"->"conflict"
                    else->state
                }
            }
            Status(row.optString("result","none"),row.optLong("last"),states.count{it=="pending"},
                states.count{it=="conflict"},row.optJSONArray("devices")?:JSONArray(),row.optLong("checked"),catalogState(row,g),row.optLong("verified"))
        }
    }

    // One writer for both manual and scheduled runs. Only a fully drained exchange
    // advances the success time. Do not copy exception messages or response bodies.
    @Synchronized fun catchUp(c:Context,patient:String,manual:Boolean=false):Boolean {
        val g=current(c,patient)?:return true // Local-only reports continue to work.
        if(!g.active())return false
        g.requireCurrent(c)
        val row=RehabDatabase(c).use {previous(it,g)}
        val result=try {
            RehabDatabase(c).use { db-> exchange(c,patient,g,row,manual,db) }
        }catch(_:PermissionChanged){"denied"}
        catch(e:LiveBackend.HttpFailure){
            when(e.code){401,403->"denied";409->"mismatch";412->"review";else->"server"}
        }catch(_:java.io.IOException){"offline"}
        catch(_:Exception){"error"}
        g.requireCurrent(c)
        row.put("result",result)
        if(result=="success")row.put("last",System.currentTimeMillis())
        if(result=="denied"||result=="mismatch"){row.remove("devices");row.remove("checked")}
        if(result in listOf("denied","mismatch","review")){
            catalogProof.clear()
            row.remove("verified");row.put("catalogState","local")
        }
        RehabDatabase(c).use{ db->
            val old=db.record(patient,"sync",STATUS)
            if(old?.value?.toString()!=row.toString())db.put(patient,"sync",STATUS,old?.revision?:0,row)
        }
        return result=="success"
    }

    private fun exchange(c:Context,patient:String,grant:Grant,row:JSONObject,manual:Boolean,access:RehabDatabase):String {
        fun allowed(){
            grant.requireCurrent(c)
            if(!grant.authorized(access))throw PermissionChanged()
        }
        allowed()
        val identity=JSONObject().put("exchangeVersion",grant.version).put("shared",grant.shared).put("profile",patient).put("epoch",grant.epoch)
            .put("catalog",grant.catalog).put("inventory",grant.inventory)
        if(grant.pin.isNotEmpty())identity.put("approvalHash",grant.pin)
        fun request(action:String,extra:JSONObject.()->Unit={}):JSONObject {
            allowed()
            return LiveBackend.request(c,"/v1/profile/$action",JSONObject(identity.toString()).apply(extra),
                track=false,boundOrigin=ORIGIN).also{allowed()}
        }
        val server=request("binding")
        if(server.getString("shared")!=grant.shared||server.getLong("epoch")!=grant.epoch)return "mismatch"
        if((grant.pin.isNotEmpty() || server.has("exchangeVersion")) && server.optInt("exchangeVersion")!=grant.version)return "review"
        val devices=server.optJSONArray("devices")?:return "review"
        require(devices.length() in 1..12)
        val safe=JSONArray()
        var self=0
        for(i in 0 until devices.length()){
            val device=devices.getJSONObject(i)
            val own=device.getBoolean("self")
            if(own)self++
            require(device.getInt("number")==i+1)
            safe.put(JSONObject().put("number",i+1).put("self",own)
                .put("lastSeen",device.getLong("lastSeen").also{require(it>=0)}))
        }
        require(self==1)
        row.put("devices",safe).put("checked",System.currentTimeMillis())
        if(!server.optBoolean("ready",false)||listOf(grant.catalog,grant.inventory).any{
            !it.matches(Regex("[a-f0-9]{64}"))
        })return "review"
        val activityResult=access.let { db->
            val usage=UsageStore(db)
            val guide=PersonalGuide(db,patient)
            val permission=guide.permission()
            if(!permission.enabled || permission.revision!=grant.permission)return@let "denied"
            val journal=ProfileJournal(db,patient,grant.shared,grant.epoch,grant.outbox()){
                grant.requireCurrent(c)
                if(guide.permission()!=permission)throw PermissionChanged()
                grant.key(c)
            }
            val queued=journal.pending().size
            var remaining=(24-queued).coerceAtLeast(0)
            var deferred=false
            fun offer(kind:String,id:String,value:JSONObject) {
                validateId(id)
                if(journal.has(id))return
                if(remaining==0){deferred=true;return}
                val bytes=value.toString().toByteArray(Charsets.UTF_8)
                try{journal.enqueue(ProfileDelta(grant.shared,kind,id,id,0,false),bytes)}finally{bytes.fill(0)}
                remaining--
            }
            val reviewed=server.optInt("exchangeVersion",1) in 2..3
            if(reviewed){
                guide.resetEvent(permission)?.let{offer("progress",it.getString("eventId"),it)}
                if(grant.version==3)for(exclusion in guide.exclusions(permission)){
                    offer("progress",exclusion.getString("eventId"),exclusion)
                }
                for(record in db.list(patient,"result")){
                    if(journal.has(record.id))continue
                    val summary=GuideExchange.local(patient,record.id,record.value,permission)?:continue
                    offer("learning",record.id,summary)
                }
            }
            // Pre-ID history remains local. Never assign a fresh event ID on every scan.
            for(entry in guide.history(permission,false)){
                if(!entry.has("eventId") || (!reviewed && (entry.optString("module")=="answer" || entry.has("proof"))))continue
                val id=entry.getString("eventId")
                if(journal.has(id))continue
                if(remaining==0){deferred=true;break}
                offer("aiMemory",id,choice(entry))
            }
            for(record in db.list(patient,"observation")){
                val row=record.value
                if(row.optString("module")!=PatientUsage.MODULE||row.optString("owner")!=patient)continue
                val activity=row.getString("activity")
                require(activity in PatientUsage.activities)
                val session=row.getString("session");validateId(session)
                val segments=row.getJSONArray("segments")
                for(i in 0 until segments.length()){
                    val part=segments.getJSONObject(i)
                    if(part.getLong("permissionRevision")!=permission.revision)continue
                    PatientUsage.interval(part)
                    offer("statistics",part.getString("id"),JSONObject().put("activity",activity)
                        .put("session",session).put("segment",part))
                }
            }
            // Publish corrections before fresh preferences. Never submit the stale
            // object obtained when counting/enumerating the outbox.
            for(candidate in journal.pending().sortedBy{it.getString("kind")!="progress"}.take(24)){
                allowed()
                val event=journal.forDispatch(candidate.getString("eventId"),permission)?:continue
                if(!reviewed && event.getString("kind") !in setOf("statistics","aiMemory"))return@let "review"
                val response=try{request("push"){put("event",event)}}catch(e:LiveBackend.HttpFailure){
                    if(e.code!=409)throw e
                    journal.finish(event.getString("eventId"),null)
                    continue
                }
                journal.finish(event.getString("eventId"),response.getLong("revision"))
            }
            for(batch in 1..8){
                allowed()
                val after=journal.cursor()
                val page=request("changes"){put("after",after).put("limit",16)}
                journal.receive(after,page,grant.version==3){delta,bytes->
                    check(!delta.deleted&&delta.expected==0L&&delta.id==delta.eventId)
                    val value=JSONObject(String(bytes,Charsets.UTF_8))
                    when(delta.kind){
                        "statistics"->{
                            val segment=value.getJSONObject("segment")
                            require(segment.getString("id")==delta.id)
                            segment.put("permissionRevision",permission.revision)
                            check(usage.append(patient,value.getString("activity"),value.getString("session"),segment))
                        }
                        "progress"->{
                            check(reviewed)
                            if(value.has("exclude")){
                                check(grant.version==3)
                                guide.mergeExclusion(delta.id,value,permission,System.currentTimeMillis())
                            }else guide.mergeReset(delta.id,value,permission,System.currentTimeMillis())
                        }
                        "learning"->{
                            check(reviewed)
                            GuideExchange.receive(db,patient,delta.id,value,permission)
                        }
                        "aiMemory"->{
                            require(value.getString("eventId")==delta.id)
                            check(reviewed || (value.optString("module")!="answer" && !value.has("proof")))
                            val normalized=choice(value)
                            require(GuideExchange.same(value,normalized))
                            require(normalized.getLong("at")<=System.currentTimeMillis()+300000)
                            guide.mergeChoice(normalized,permission)
                        }
                        else->error("UNSUPPORTED_DELTA")
                    }
                    // Received operations must never be published again with a fresh nonce.
                    journal.rememberRemote(delta.eventId)
                }
                if(!page.getBoolean("more"))return@let when {
                    journal.conflicted()->"conflict"
                    deferred||journal.pending().isNotEmpty()->"pending"
                    else->"success"
                }
            }
            "pending"
        }
        // Keep attachment progress independent from time-critical activity reports.
        // Existing active AAC storage is never a download destination.
        if(!server.optBoolean("stageCatalog",false)){
            catalogProof.clear()
            row.remove("verified")
            row.put("catalogState","local")
        }else if(activityResult=="success"&&(manual||catalogState(row,grant)!="staged")){
            catalogProof.clear()
            row.remove("verified")
            val state=try {
                val reader=object:ReviewedCatalog.Transport {
                    override fun fetch(part:ProfileDelta):ByteArray? {
                        val response=request("catalog"){
                            put("operation","read");put("kind",part.kind);put("id",part.id)
                        }
                        check(response.has("value"))
                        if(response.isNull("value"))return null
                        val value=response.getJSONObject("value")
                        check(value.getInt("v")==1)
                        fun bytes(field:String):ByteArray{
                            val text=value.getString(field)
                            val flags=Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE
                            require(text.length<=262144)
                            return Base64.decode(text,flags).also{require(Base64.encodeToString(it,flags)==text)}
                        }
                        return bytes("nonce").also{require(it.size==12)}+bytes("ciphertext")
                    }
                    override fun publish(part:ProfileDelta,encrypted:ByteArray){
                        error("READ_ONLY")
                    }
                }
                val cache=ReviewedCatalog(c.cacheDir,grant.shared,grant.epoch,grant.catalog,{allowed();grant.key(c)},reader)
                if(cache.stage(4)){
                    allowed()
                    catalogProof.record(grant,android.os.SystemClock.elapsedRealtime())
                    row.put("verified",System.currentTimeMillis())
                    "staged"
                }else "transferring"
            }catch(e:LiveBackend.HttpFailure){
                if(e.code==401||e.code==403||e.code==412)throw e
                "stageError"
            }catch(e:PermissionChanged){throw e}
            catch(_:Exception){"stageError"}
            row.put("catalogState",state)
        }
        allowed()
        return activityResult
    }
}
