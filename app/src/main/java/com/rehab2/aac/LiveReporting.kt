package com.rehab2.aac

import android.content.Context
import com.rehab2.settings.L10n
import com.rehab2.settings.MailReports
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/** Bounded private outbox. Sending is opt-in and uses existing recipients; never includes raw media. */
object LiveReporting {
    @Volatile private var activeProposal:okhttp3.Call?=null
    fun stopProposalDelivery(){ activeProposal?.cancel() }
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var context: Context? = null
    private val bootId = UUID.randomUUID().toString()
    private var initialized = false
    private val flushing = java.util.concurrent.atomic.AtomicBoolean(false)
    private val queuedEvents = java.util.concurrent.atomic.AtomicInteger(0)
    private val omittedEvents = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile var status = com.rehab2.settings.L10n.message("screen.monitor.b5dc461b53ed")
        private set
    fun owner(c: Context) = AacPatientImages.store(c).currentPatientId()
    fun prefs(c: Context) = reportingPrefs(c,owner(c))
    internal fun reportingPrefs(c:Context,profile:String)=c.getSharedPreferences("live_reporting_848_$profile", Context.MODE_PRIVATE)
    internal fun mailRoute(c:Context,patient:String):String {
        check(owner(c)==patient)
        val grant=com.rehab2.data.ProfileExchange.current(c,patient)
        grant?.requireCurrent(c)
        val device=grant?.device ?: checkNotNull(LiveBackend.tabletFingerprint(c))
        return MailShelf.route(patient,device,grant)
    }
    private fun dir(c: Context, patient: String): File {
        require(patient.matches(Regex("[A-Za-z0-9_-]+")))
        return File(c.noBackupFilesDir, "live-patients/$patient/outbox").apply { check(isDirectory || mkdirs()) }
    }
    private fun <T> storage(c:Context,folder:File,action:(MailShelf)->T):T {
        val patient=checkNotNull(folder.parentFile).name
        require(folder==dir(c,patient) && folder.canonicalFile==File(c.noBackupFilesDir.canonicalFile,"live-patients/$patient/outbox"))
        return com.rehab2.data.RehabDatabase(c).use{action(MailShelf(it,patient))}
    }
    private fun save(c:Context,file:File,json:JSONObject,valid:()->Boolean={true}) {
        storage(c,checkNotNull(file.parentFile)){it.save(file.name,json,valid)}
    }
    private fun list(c:Context,folder:File,ready:Boolean=false):List<File>{
        val (all,entries)=storage(c,folder){box->
            val stored=box.entries()
            stored to (if(ready)box.entries(true) else stored).toMutableMap()
        }
        // Only a validated legacy name can ever enter the queue. An encrypted
        // acknowledgement takes precedence even if an old file is still present.
        for(file in folder.listFiles().orEmpty()){
            val name=file.name.removeSuffix(".bak")
            if(file.isFile && MailShelf.valid(name) && name !in all)entries[name]=file.lastModified()
        }
        return entries.keys.sortedBy{entries[it]}.map{File(folder,it)}
    }
    private fun read(c:Context,file:File):JSONObject {
        val folder=checkNotNull(file.parentFile)
        storage(c,folder){it.read(file.name)}?.let{return it}
        require(file.canonicalFile==File(folder.canonicalFile,file.name))
        val old=AtomicFile(file).openRead().use{
            require(it.channel.size() in 2L..(16L*1024*1024))
            JSONObject(it.bufferedReader().readText())
        }
        // Upgrade in one commit before processing. Never fall back on a damaged page.
        save(c,file,old)
        return old
    }
    private fun retire(c:Context,file:File) {
        require(MailShelf.valid(file.name))
        // Same retention as before. Remove any older file first, so an
        // interruption can only leave the authoritative encrypted entry.
        val backup=File(file.path+".bak")
        if(file.exists()||backup.exists()){
            AtomicFile(file).delete()
            check(!file.exists() && !backup.exists())
        }
        storage(c,checkNotNull(file.parentFile)){it.retire(file.name,System.currentTimeMillis())}
    }
    fun initialize(c: Context) {
        if(com.rehab2.recovery.StartupRecovery.isolated(c)||com.rehab2.recovery.StartupRecovery.needed(c))return
        if (initialized) return
        runCatching { owner(c) }.getOrElse { status=com.rehab2.settings.L10n.message("screen.monitor.cf912f029c20");return }
        initialized = true; context = c.applicationContext
        // A WorkManager wake is not a launch by the patient.
        ReportWakeWork.refresh(c)
        main.post(object : Runnable { override fun run() {
            if(flushing.compareAndSet(false,true))worker.execute { try { runCatching { flushAndSend(c.applicationContext) }.onFailure { status = com.rehab2.settings.L10n.message("screen.monitor.425532bfd936").copy(failed=true) } }finally{flushing.set(false)} }
            EventClips.tick(c.applicationContext)
            com.rehab2.calls.CallReportQueue.retry(c.applicationContext)
            main.postDelayed(this, 30000)
        } })
    }
    private val foregroundSeen = java.util.concurrent.atomic.AtomicBoolean(false)
    internal fun foreground(c: Context) {
        if (!initialized || !foregroundSeen.compareAndSet(false,true)) return
        val app=c.applicationContext
        val patient=runCatching { owner(app) }.getOrNull() ?: return
        if(!prefs(app).getBoolean("startup",false))return
        main.postDelayed({
            runCatching {
                if(owner(app)==patient && prefs(app).getBoolean("startup",false))
                    enqueue(app,"startup",bootId)
            }
        },10000)
    }

    // Same executor and durable outbox as the foreground check. Do not copy any
    // addresses, authorization data or report bodies into WorkManager's database.
    internal fun scheduledPass(c:Context) = worker.submit<Boolean> {
        if(!initialized)return@submit true
        val expected=owner(c)
        val work=ReportWakeWork.plan(c)
        work.execute({expected==owner(c) && work==ReportWakeWork.plan(c)},
            {com.rehab2.data.ProfileExchange.catchUp(c,expected)},
            {flushAndSend(c)})
        true
    }

    private fun header(c:Context,patient:String,language:String)=MailReports.header(language,"${com.rehab2.BuildConfig.VERSION_NAME} / ${com.rehab2.BuildConfig.VERSION_CODE}",patient,System.currentTimeMillis(),LiveCapture.stateForReport())
    fun enqueue(c: Context, kind: String = "test", id: String = UUID.randomUUID().toString()) {
        val patient = owner(c); L10n.init(c); val texts = L10n.supported().associateWith{header(c,patient,it)}
        worker.execute { runCatching {
            if (owner(c) != patient) return@runCatching
            put(c, patient, id, kind, texts)
            flushAndSend(c)
        }.onFailure { status = com.rehab2.settings.L10n.message("screen.monitor.b81c800c4ad1").copy(failed=true) } }
    }
    fun callMail(c:Context)=prefs(c).getBoolean("callMail",true)
    fun callImages(c:Context)=prefs(c).getBoolean("callImages",false)
    fun callReview(c: Context, patient: String, id: String, texts: Map<String,String>, attachments: JSONArray = JSONArray(), onStored:(Boolean)->Unit={}, review:String?=null, active:()->Boolean={true}) {
        worker.execute {
            val stored=runCatching {
                check(owner(c)==patient)
                if(!callMail(c))return@runCatching true
                fun valid()=owner(c)==patient && active() && callMail(c) &&
                    com.rehab2.calls.ReviewPermission.maySend(id,review,com.rehab2.calls.CallTranscription.revision(c,patient))
                check(valid())
                put(c, patient, id, "call", texts, attachments,review=review,valid=::valid)
            }.getOrElse { status=com.rehab2.settings.L10n.message("screen.monitor.442f4dc1f3c8").copy(failed=true);false }
            onStored(stored)
            if(stored)runCatching { flushAndSend(c) }.onFailure { status=com.rehab2.settings.L10n.message("screen.monitor.7d06479a1af0") }
        }
    }
    /** Stable call ID plus a durable receipt prevents re-queuing after outbox cleanup/restart. */
    fun missedCall(c:Context,patient:String,id:String,texts:Map<String,String>) {
        worker.execute { runCatching {
            if(owner(c)!=patient || !callMail(c))return@runCatching
            val receipts=c.getSharedPreferences("call_mail_$patient",Context.MODE_PRIVATE)
            val stored=JSONArray(receipts.getString("queued_ids","[]"))
            val sent=(0 until stored.length()).map{stored.getString(it)}
            if(id in sent)return@runCatching
            if(put(c,patient,"missed-$id","call",texts)){
                check(receipts.edit().putString("queued_ids",JSONArray((sent+id).takeLast(200)).toString()).commit())
                flushAndSend(c)
            }
        }.onFailure { status=com.rehab2.settings.L10n.message("screen.monitor.ec95c81ae4b9") } }
    }
    private fun put(c: Context, patient: String, id: String, kind: String, texts: Map<String,String>, attachments: JSONArray = JSONArray(),
                    optedIn:List<String>?=null, config:Long=0, closedAt:Long=0,review:String?=null,valid:()->Boolean={true}): Boolean {
        require(attachments.length()<=3 && attachments.toString().length<=850000)
        val to = optedIn ?: ScheduledReports.addresses(c)
        if (to.isEmpty()) { status = com.rehab2.settings.L10n.message("screen.monitor.09e147cb0ca0"); return false }
        val route=mailRoute(c,patient)
        val folder = dir(c, patient)
        val file = File(folder, "mail-$id.json")
        require(MailShelf.valid(file.name) && file.parentFile==folder)
        val existing=list(c,folder)
        if(file in existing){
            val row=read(c,file)
            if(kind in ScheduledReports.defaults && (row.optLong("closedAt")!=closedAt ||
                row.optLong("config")!=config || !valid()))return false
            return MailShelf.matches(row,route) && row.getString("kind")==kind && row.optString("state") !in setOf("cancelled","expired","manual_review")
        }
        if (existing.count { it.name.startsWith("mail-") } >= 50) { status = com.rehab2.settings.L10n.message("screen.monitor.a7f659fb8963"); return false }
        L10n.init(c)
        val deliveries=JSONArray(to.map{address->val language=(if(com.rehab2.calls.CallNetwork.peer(c))L10n.recipient(c,address) else L10n.recipient(c,address,patient))?:L10n.professional(c);val text=texts.getValue(language)
            JSONObject().put("id",id+"-"+L10n.recipientKey(address).take(12)).put("to",JSONArray(listOf(address))).put("language",language)
                .put("text",if(text.length>24000)text.take(23800)+"\n"+L10n.text("mail.truncated",language) else text).put("state","waiting")})
        check(valid())
        save(c,file, JSONObject().put("mailRoute",route).put("reviewRevision",review).put("id", id).put("patient", patient).put("kind", kind).put("config",config).put("closedAt",closedAt).put("createdAt", System.currentTimeMillis())
            .put("to", JSONArray(to)).put("deliveries",deliveries).put("attachments",attachments).put("state", "waiting").put("attempts", 0).put("nextAt", 0)){ owner(c)==patient && valid() && mailRoute(c,patient)==route }
        status = com.rehab2.settings.L10n.message("screen.monitor.df92313af302")
        return true
    }
    fun record(patient: String, session: String, event: LiveTestSession.Event) {
        val c = context ?: return
        if (event.kind !in setOf("question_recognized", "question_ended", "question_candidates", "question_missing_concept", "question_review_needed", "tap", "ai_visible", "review_confirmed", "review_unknown", "review_proposal", "capture_error", "network_error")) return
        // Capture consent and audience before the executor can be delayed by
        // earlier delivery retries. No key access or database scan on the tap.
        val binding=LiveBackend.bindingRevision()
        val atCapture=runCatching{
            if(!reportingPrefs(c,patient).getBoolean("events",false))return
            ScheduledReports.addresses(c).sorted().takeIf{it.isNotEmpty()}
        }.getOrNull()?:return
        if(queuedEvents.incrementAndGet()>500){queuedEvents.decrementAndGet();omittedEvents.incrementAndGet();return}
        worker.execute { try { runCatching {
            fun current()=LiveBackend.bindingRevision()==binding && owner(c)==patient &&
                prefs(c).getBoolean("events",false) && ScheduledReports.addresses(c).sorted()==atCapture
            if(!current())return@runCatching
            val route=mailRoute(c,patient)
            val file = File(dir(c, patient), "pending-events.json")
            val queued=list(c,checkNotNull(file.parentFile))
            val previous = if (file in queued) read(c,file) else null
            val json = previous?.takeIf{MailShelf.sameAudience(it,route,atCapture)}
                ?.takeUnless { File(dir(c, patient), "mail-${it.optString("id")}.json") in queued }
                ?: JSONObject().put("mailRoute",route).put("audience",MailShelf.audience(atCapture))
                    .put("id", UUID.randomUUID().toString()).put("since", System.currentTimeMillis()).put("events", JSONArray())
            val rows = json.getJSONArray("events")
            json.put("omitted",json.optInt("omitted")+omittedEvents.getAndSet(0))
            if (rows.length() >= 500) { rows.remove(0);json.put("omitted",json.optInt("omitted")+1) }
            rows.put(JSONObject().put("session", session).put("ms", event.elapsedMs).put("kind", event.kind).put("detail", event.detail.take(1000)).put("referenceMs",event.referenceMs).apply {
                event.presentation?.let { put("presentation",L10n.messageToJson(it)) }
            })
            storage(c,checkNotNull(file.parentFile)){box->
                box.saveEvents(json,previous?.getString("id")){current() && mailRoute(c,patient)==route}
            }
        }.onFailure { status = com.rehab2.settings.L10n.message("screen.monitor.15b3487572d4").copy(failed=true) } }finally{queuedEvents.decrementAndGet()} }
    }
    private fun flushAndSend(c: Context) {
        // Expire private text even for profiles that have not been opened again.
        File(c.noBackupFilesDir,"live-patients").listFiles().orEmpty().filter { it.isDirectory }.forEach { profile->
            val source=File(profile,"outbox")
            if(source.isDirectory)runCatching {
                val stored=storage(c,source){it.entries()}
                list(c,source).forEach { file->
                    runCatching {
                        val created=stored[file.name]?:read(c,file).let{it.optLong("createdAt",it.optLong("since"))}
                        if(created>0 && System.currentTimeMillis()-created>7*86400000L)retire(c,file)
                    }.onFailure { status=L10n.message("screen.monitor.425532bfd936").copy(failed=true) }
                }
            }.onFailure { status=L10n.message("screen.monitor.425532bfd936").copy(failed=true) }
        }
        val patient = owner(c); val folder = dir(c, patient); val preferences = prefs(c)
        // A grouped report must wait for the local import transaction to commit.
        val profileReady=runCatching { com.rehab2.data.ProfileExchange.catchUp(c,patient) }.getOrElse {
            status=L10n.message("screen.monitor.425532bfd936").copy(failed=true)
            false
        }
        if(profileReady)runCatching {
            ScheduledReports.tick(c,patient){id,type,stamp,closedAt,targets,body->
                put(c,patient,id,type,body,optedIn=targets,config=stamp,closedAt=closedAt,
                    valid={ScheduledReports.allowed(c,patient,type,stamp,targets)})
            }
        }.onFailure { status=L10n.message("screen.monitor.425532bfd936").copy(failed=true) }
        runCatching { ProposalMail.tick(c,patient){id,body,images->
            put(c,patient,id,"proposal",body,images,valid={owner(c)==patient && ProposalMail.enabled(c)})
        } }.onFailure { status=L10n.message("screen.monitor.425532bfd936").copy(failed=true) }
        val events = File(folder, "pending-events.json")
        if (events in list(c,folder)) {
            if (!preferences.getBoolean("events", false)) retire(c,events)
            else {
                val json = read(c,events)
                val interval = preferences.getInt("minutes", 5).coerceIn(1, 60) * 60000L
                val permitted=ScheduledReports.addresses(c)
                if(!MailShelf.sameAudience(json,mailRoute(c,patient),permitted)){
                    status=L10n.message("screen.monitor.425532bfd936").copy(failed=true)
                }else if (System.currentTimeMillis() - json.getLong("since") >= interval) {
                    val rows = json.getJSONArray("events")
                    val texts=L10n.supported().associateWith { language ->
                        val complete=(0 until rows.length()).joinToString("\n") { i ->
                            val row=rows.getJSONObject(i)
                            "${row.optString("session")} • "+com.rehab2.settings.MonitoringText.jsonLine(row,language)
                        }
                        val body=complete.take(22000).let { if(it.lastOrNull()?.isHighSurrogate()==true)it.dropLast(1) else it }
                        val truncated=complete.length>body.length || json.optInt("omitted")>0
                        header(c,patient,language)+L10n.text("mail.eventsOriginal",language)+"\n"+body+
                            if(truncated)L10n.text("screen.monitor.d31045455946",language) else ""
                    }
                    if (put(c, patient, json.getString("id"), "events", texts,optedIn=permitted,valid={
                        owner(c)==patient && preferences.getBoolean("events",false) &&
                            MailShelf.sameAudience(json,mailRoute(c,patient),ScheduledReports.addresses(c))
                    })) retire(c,events)
                }
            }
        }
        var networkAttempts=0
        list(c,folder,true).filter { it.name.startsWith("mail-") }.forEach { file ->
            if (owner(c) != patient) return
            val row = runCatching { read(c,file) }.getOrElse {
                status=L10n.message("screen.monitor.425532bfd936").copy(failed=true)
                return@forEach
            }
            val age = System.currentTimeMillis() - row.getLong("createdAt")
            if (age > 7 * 86400000L) { retire(c,file); return@forEach }
            if (row.optString("state") in setOf("accepted", "expired", "cancelled", "manual_review")) return@forEach
            if(!MailShelf.matches(row,mailRoute(c,patient))){
                row.put("state","manual_review")
                save(c,file,row)
                status=L10n.message("screen.monitor.425532bfd936").copy(failed=true)
                return@forEach
            }
            val kind=row.getString("kind")
            if(kind=="call" && !row.has("reviewRevision") &&
                !com.rehab2.calls.ReviewPermission.maySend(row.getString("id"),null,"")){
                // A legacy queue item cannot establish the permission it was
                // created under. Retain it for review, never authorize by guessing.
                row.put("state","manual_review");save(c,file,row);return@forEach
            }
            val summary=kind in ScheduledReports.defaults
            if(summary&&!profileReady)return@forEach
            fun approved():Boolean {
                if(owner(c)!=patient || !MailShelf.matches(row,mailRoute(c,patient)) || !MailShelf.approvedDestinations(row,ScheduledReports.addresses(c)))return false
                if(!summary && kind!="call")return when(kind){
                    "startup" -> preferences.getBoolean("startup",false)
                    "events" -> preferences.getBoolean("events",false)
                    "proposal" -> ProposalMail.enabled(c)
                    "test" -> true
                    else -> false
                }
                val targets=row.getJSONArray("to").let{a->(0 until a.length()).map{a.getString(it)}}
                if(summary)return ScheduledReports.allowed(c,patient,kind,row.optLong("config"),targets)
                if(!com.rehab2.calls.ReviewPermission.maySend(row.getString("id"),row.optString("reviewRevision",""),
                    com.rehab2.calls.CallTranscription.revision(c,patient)))return false
                val files=row.optJSONArray("attachments")?:JSONArray()
                val usesImages=(0 until files.length()).any{
                    files.getJSONObject(it).optString("filename")=="uporabljene-ikone.jpg"
                }
                return ReportClock.permits(callMail(c),callImages(c),usesImages,targets,ScheduledReports.addresses(c))
            }
            if (!approved() || (row.getString("kind") == "startup" && !preferences.getBoolean("startup", false)) ||
                (row.getString("kind") == "events" && !preferences.getBoolean("events", false))) {
                row.put("state", "cancelled"); save(c,file, row); return@forEach
            }
            // Provider's idempotency window is 24h. Never auto-resend an uncertain old request.
            val untouchedSummary=summary && !row.has("firstAttempt")
            if (ReportClock.expired(System.currentTimeMillis(),row.getLong("createdAt"),summary,row.optLong("firstAttempt"))) { row.put("state", "expired"); save(c,file, row); status = com.rehab2.settings.L10n.message("screen.monitor.20ae72b0eb52"); return@forEach }
            if (row.optLong("nextAt") > System.currentTimeMillis()) return@forEach
            if(networkAttempts>=1)return@forEach
            val deliveries=row.optJSONArray("deliveries")
            val delivery=if(deliveries==null)null else com.rehab2.settings.RecipientDelivery.next(row,System.currentTimeMillis())
            if(deliveries!=null&&delivery==null){com.rehab2.settings.RecipientDelivery.refresh(row);save(c,file,row);return@forEach}
            networkAttempts++ // Bound one worker pass, including during a slow network outage.
            try {
                val capability = LiveBackend.request(c, "/v1/delivery/status", JSONObject(), track = false)
                if(!capability.optBoolean("mail"))throw LiveBackend.HttpFailure(503)
                check(owner(c)==patient && approved() && when(row.getString("kind")) {
                    "startup" -> preferences.getBoolean("startup",false)
                    "events" -> preferences.getBoolean("events",false)
                    else -> true
                }) { "Dovoljenje je preklicano ali pacient spremenjen." }
                val request=if(delivery==null)JSONObject(row.toString()) else JSONObject(row.toString()).apply{
                    if(capability.optInt("localizedMail")<1)throw LiveBackend.HttpFailure(503)
                    remove("deliveries");put("id",delivery.getString("id"));put("to",delivery.getJSONArray("to"));put("language",delivery.getString("language"));put("text",delivery.getString("text"))
                }
                // Compatible with deployed mail service. The translated body names the period.
                request.remove("config")
                request.remove("reviewRevision")
                request.remove("mailRoute")
                request.remove("firstAttempt")
                if(summary) request.put("summaryKind",kind)
                else if(kind=="events") request.put("stream","events")
                // The mail service accepts draft pictures only with this existing kind.
                else if(kind=="proposal") request.put("kind","call")
                val outgoing=com.rehab2.data.ProfileExchange.current(c,patient)
                check(MailShelf.matches(row,MailShelf.route(patient,
                    outgoing?.device ?: checkNotNull(LiveBackend.tabletFingerprint(c)),outgoing)))
                outgoing?.let { grant->
                    grant.requireCurrent(c)
                    check(com.rehab2.data.RehabDatabase(c).use{grant.authorized(it)})
                    if(grant.pin.isNotEmpty())request.put("approvalHash",grant.pin)
                    request.put("sharedProfile",grant.shared).put("sharedEpoch",grant.epoch)
                        .put("catalog",grant.catalog).put("inventory",grant.inventory)
                }
                if(summary){
                    // No delivery attempt before connectivity. Persist the first attempt
                    // before sending, never restart an ambiguous idempotency window.
                    if(untouchedSummary){
                        row.put("firstAttempt",System.currentTimeMillis())
                        save(c,file,row)
                    }
                    request.put("kind","events").put("createdAt",row.getLong("firstAttempt"))
                }
                val revision=LiveBackend.bindingRevision()
                check(revision%2L==0L && approved())
                val result = LiveBackend.request(c, "/v1/delivery/report", request, track = false,
                    boundOrigin=LiveBackend.CALL_SERVER,onCall={
                        if(kind=="proposal")activeProposal=it
                        check(LiveBackend.bindingRevision()==revision && approved())
                    })
                check(result.optString("state") == "accepted")
                if(delivery!=null)com.rehab2.settings.RecipientDelivery.accepted(row,delivery,result.optString("providerId"))
                else row.put("state", "accepted").put("receipt", result.optString("providerId"))
                status = com.rehab2.settings.L10n.message("screen.monitor.e30d1053a7d5")
            } catch (e: Exception) {
                if(delivery!=null)com.rehab2.settings.RecipientDelivery.failed(row,delivery,System.currentTimeMillis(),e is LiveBackend.HttpFailure && e.code==409)
                else {val attempt = row.optInt("attempts") + 1
                    row.put("state", "error").put("attempts", attempt).put("nextAt", System.currentTimeMillis() + minOf(3600000L, 30000L * (1L shl minOf(attempt, 6))))}
                status = if (e is LiveBackend.HttpFailure && e.code in setOf(403, 404, 503) || e is com.rehab2.settings.L10n.Failure)
                    com.rehab2.settings.L10n.message("screen.monitor.12a2da930219").copy(failed=true) else com.rehab2.settings.L10n.message("screen.monitor.807d54a4e31a").copy(failed=true)
            } finally {
                if(kind=="proposal")activeProposal=null
            }
            save(c,file, row)
        }
    }
    fun cancelPending(c: Context) {
        val patient = owner(c)
        worker.execute { runCatching {
            list(c,dir(c,patient)).forEach { file ->
                if (file.name == "pending-events.json") retire(c,file)
                else { val row = read(c,file); if (row.optString("state") !in setOf("accepted","cancelled","expired","manual_review")) { row.put("state", "cancelled"); save(c,file, row) } }
            }; status = com.rehab2.settings.L10n.message("screen.monitor.3f23dd3ef51e")
        } }
    }
}
