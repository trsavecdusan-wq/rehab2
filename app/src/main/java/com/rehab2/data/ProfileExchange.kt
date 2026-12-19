package com.rehab2.data

import android.content.Context
import android.util.Base64
import com.rehab2.aac.LiveBackend
import com.rehab2.aac.LiveReporting
import com.rehab2.calls.CallNetwork
import com.rehab2.patient.PatientUsage
import com.rehab2.patient.UsageStore
import com.rehab2.rehabilitation.GuideExchange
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
        check(grant.version==2 || (grant.version in 3..1026 && row.has("enrollment")))
        if(row.has("enrollment"))check(grant.pin.matches(Regex("[a-f0-9]{64}")) &&
            row.getLong("end")>row.getLong("start") && row.getString("profile")==local)
        check(grant.shared.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9_-]{0,79}")) && grant.epoch>0 &&
            grant.device==LiveBackend.tabletFingerprint(c))
        return grant
    }

    /** No new route from a remote bookmark. The UI supplies the IDs of
     * already approved sources. Nothing from v2/v3 enables this feature. */
    data class Marks(val grant:Grant,val rows:Map<String,TvBookmarks.Mark>,val music:Boolean)
    fun bookmarks(c:Context,local:String,ids:List<String>,music:Boolean=false):Marks?{
        val g=current(c,local)?.takeIf{TvBookmarks.permitted(it.version,music) && it.active()}?:return null
        require(ids.size<=48)
        return RehabDatabase(c).use{db->
            g.requireCurrent(c)
            if(!g.authorized(db))return@use null
            val stars=TvBookmarks(db,local,g.shared,g.epoch,music)
            val previous=LiveBackend.profileGrant(c,g.local)?.optInt("precedingVersion",0)?:0
            if(TvBookmarks.permitted(previous,music)){
                val journal=ProfileJournal(db,g.local,g.shared,g.epoch,g.outbox()){g.key(c)}
                stars.carry(previous,g.version,journal,ids){
                    g.requireCurrent(c)
                    g.authorized(db)
                }
            }
            val snapshot=db.atomic{ids.associateWith{stars.read(it)}}
            g.requireCurrent(c)
            if(g.authorized(db))Marks(g,snapshot,music) else null
        }
    }
    fun editBookmark(c:Context,marks:Marks,id:String,star:Boolean,active:()->Boolean){
        val g=marks.grant
        require(TvBookmarks.permitted(g.version,marks.music) && active())
        g.requireCurrent(c)
        RehabDatabase(c).use{db->
            fun permitted():Boolean{
                g.requireCurrent(c)
                return active() && g.authorized(db)
            }
            val journal=ProfileJournal(db,g.local,g.shared,g.epoch,g.outbox()){
                check(permitted())
                g.key(c)
            }
            TvBookmarks(db,g.local,g.shared,g.epoch,marks.music).edit(id,marks.rows.getValue(id),star,journal,::permitted)
        }
    }

    private fun validateId(id:String) { require(UUID.fromString(id).toString()==id) }

    /** Pull confirmed activities and measured intervals through the existing stores.
     * Unsupported kinds stop the page instead of discarding unprocessed changes. */
    private fun matches(row:JSONObject,g:Grant)=row.optString("shared")==g.shared && row.optLong("epoch")==g.epoch
    private class PermissionChanged:IllegalStateException()
    private const val STATUS="exchange_status"
    private val catalogProof=ReviewedCatalog.Verification()
    private fun catalogState(row:JSONObject,g:Grant):String {
        val state=row.optString("catalogState","local")
        return if(state in setOf("staged","graphChecked") && !catalogProof.fresh(g,android.os.SystemClock.elapsedRealtime()))
            "transferring" else state
    }
    private fun previous(db:RehabDatabase,g:Grant)=db.record(g.local,"sync",STATUS)?.value?.takeIf {
        matches(it,g) && it.optString("device")==g.device && it.optLong("permission")==g.permission &&
            it.optString("catalog")==g.catalog && it.optString("inventory")==g.inventory
    } ?: JSONObject().put("shared",g.shared).put("epoch",g.epoch).put("device",g.device)
        .put("permission",g.permission).put("catalog",g.catalog).put("inventory",g.inventory)

    data class Status(val result:String,val last:Long=0,val pending:Int=0,val conflicts:Int=0,
                      val devices:JSONArray=JSONArray(),val checked:Long=0,val catalogState:String="local",val verified:Long=0,
                      val tvConflicts:Int?=null,val musicConflicts:Int?=null,val fields:Int=0,val decisions:List<FieldCoordinator.Decision> = emptyList(),val binding:Grant?=null)
    fun status(c:Context,patient:String):Status {
        val g=current(c,patient)?:return Status("disabled")
        if(!g.active())return Status("denied")
        g.requireCurrent(c)
        return RehabDatabase(c).use { db->
            if(!g.authorized(db))return@use Status("denied")
            val row=previous(db,g)
            val scope=if(g.catalog.isNotBlank() && g.inventory.isNotBlank())g.outbox() else null
            val states=db.list(patient,"sync").filter{matches(it.value,g)}.map {
                scope?.state(it.value) ?: when(val state=it.value.optString("state")){
                    "pending"->"conflict"
                    else->state
                }
            }
            val decisions=if(g.version>=7 && scope!=null)replica(c,g,db).coordinator().decisions() else emptyList()
            Status(row.optString("result","none"),row.optLong("last"),states.count{it=="pending"},
                states.count{it=="conflict"}+decisions.size,row.optJSONArray("devices")?:JSONArray(),row.optLong("checked"),catalogState(row,g),row.optLong("verified"),
                if(TvBookmarks.permitted(g.version,false) && scope!=null)TvBookmarks(db,g.local,g.shared,g.epoch).conflicts() else null,
                if(TvBookmarks.permitted(g.version,true) && scope!=null)TvBookmarks(db,g.local,g.shared,g.epoch,true).conflicts() else null,
                if(scope!=null && g.version>=7)g.version-3 else 0,decisions,g)
        }
    }

    private fun replica(c:Context,g:Grant,db:RehabDatabase)=ProfileReplica(c,db,g,
        ProfileJournal(db,g.local,g.shared,g.epoch,g.outbox()){
            check(g.authorized(db))
            g.key(c)
        })

    @Synchronized fun resolve(c:Context,status:Status,d:FieldCoordinator.Decision,value:String){
        val g=checkNotNull(status.binding)
        check(d in status.decisions && g.version>=7)
        g.requireCurrent(c)
        // Refresh approval and all heads. A cached conflict must not be used
        // after server-side revocation, offline, or over an unseen revision.
        catchUp(c,g.local)
        val fresh=ProfileExchange.status(c,g.local)
        check(fresh.binding==g && fresh.result=="conflict" && d in fresh.decisions)
        RehabDatabase(c).use{replica(c,g,it).coordinator().choose(d,value)}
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
                track=false,onCall={call->
                    try { allowed() } catch (e:Exception) { call.cancel(); throw e }
                },boundOrigin=ORIGIN).also{allowed()}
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
            val previous=LiveBackend.profileGrant(c,patient)?.optInt("precedingVersion",0)?:0
            if(previous>=4)for(music in listOf(false,true)){
                TvBookmarks(db,patient,grant.shared,grant.epoch,music).carry(previous,grant.version,journal,emptyList()){
                    allowed()
                    true
                }
            }
            val replica=if(grant.version>=7)ProfileReplica(c,db,grant,journal).coordinator() else null
            replica?.fields?.retainForReview(previous){allowed()}
            replica?.capture()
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
            val reviewed=server.optInt("exchangeVersion",1) in 2..1026
            val version=if(reviewed)grant.version else 1
            if(reviewed){
                guide.exchangeCutoff(permission)?.let{offer("progress",it.getString("eventId"),it)}
                if(grant.version>=3)for(exclusion in guide.exclusions(permission)){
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
                val safe=try { GuideExchange.choice(entry) }
                catch(_:IllegalArgumentException){journal.holdInvalid(id);continue}
                catch(_:org.json.JSONException){journal.holdInvalid(id);continue}
                offer("aiMemory",id,safe)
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
            for(candidate in journal.dispatchBatch()){
                allowed()
                val event=journal.forDispatch(candidate.getString("eventId"),permission,version)?:continue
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
                journal.receive(after,page,grant.version>=3){delta,bytes->
                    check(!delta.deleted&&delta.expected==0L&&delta.id==delta.eventId)
                    val value=GuideExchange.checkedActivity(delta.kind,delta.id,bytes,version,null)
                    journal.reconcile(delta,value,version,permission.revision)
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
                                check(grant.version>=3)
                                guide.mergeExclusion(delta.id,value,permission,System.currentTimeMillis())
                            }else guide.mergeReset(delta.id,value,permission,System.currentTimeMillis())
                        }
                        "learning"->{
                            check(reviewed)
                            GuideExchange.receive(db,patient,delta.id,value,permission)
                        }
                        "contact","profile","reporting","proposal","language","reportLocale","plan","lessonReset"->checkNotNull(replica).fields.receive(delta.kind,delta.id,value)
                        "favorite"->{
                            val music=value.has("media")
                            check(reviewed && TvBookmarks.permitted(grant.version,music))
                            TvBookmarks(db,patient,grant.shared,grant.epoch,music).apply(delta.id,value)
                        }
                        "aiMemory"->{
                            require(value.getLong("at")<=System.currentTimeMillis()+300000)
                            guide.mergeChoice(value,permission)
                        }
                        else->error("UNSUPPORTED_DELTA")
                    }
                    // Received operations must never be published again with a fresh nonce.
                    journal.rememberRemote(delta.eventId)
                }
                if(!page.getBoolean("more"))return@let when {
                    replica?.drain()==false || journal.conflicted()->"conflict"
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
        }else if(activityResult=="success"&&(manual||catalogState(row,grant) !in setOf("staged","graphChecked","typeMismatch"))){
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
                var graph=false
                var typesMatch=true
                if(cache.stage(4,{bytes,resources->
                    graph=com.rehab2.aac.AacTransferReview.verifiedGraph(bytes,resources)
                },{kind,head,length->
                    if(!com.rehab2.aac.AacTransferReview.matches(kind,head,length))typesMatch=false
                })){
                    allowed()
                    if(graph && !typesMatch)"typeMismatch" else {
                        catalogProof.record(grant,android.os.SystemClock.elapsedRealtime())
                        row.put("verified",System.currentTimeMillis())
                        if(graph)"graphChecked" else "staged"
                    }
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
