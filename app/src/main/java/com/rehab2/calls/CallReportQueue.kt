package com.rehab2.calls

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Private profile-scoped recovery journal, independent of APK version and process lifetime. */
object CallReportQueue {
    private val working=AtomicBoolean(false)
    private data class Status(val patient:String,val key:String,val attempts:Int=0)
    @Volatile private var currentStatus=Status("","empty")
    fun status(c:Context,patient:String=CallContactStore.patient(c)):String {
        val value=currentStatus.takeIf{it.patient==patient && !CallNetwork.peer(c)}?:Status("","empty")
        return com.rehab2.settings.L10n.uiText(c,"call.queue.${value.key}","attempts" to com.rehab2.settings.L10n.number(value.attempts,com.rehab2.settings.L10n.ui(c)))}
    private fun <T> ledger(c:Context,patient:String,block:(CallReportLedger)->T):T =
        com.rehab2.data.RehabDatabase(c).use{db->block(CallReportLedger(db,patient))}

    // Admit only an exact profile/call pair. Do not copy cached provider output
    // into the database or modify an unreadable pre-upgrade file.
    private fun legacy(c:Context,patient:String,id:String):File{
        require(id.matches(Regex("[0-9a-f]{48}")) && java.util.UUID.fromString(patient).toString()==patient)
        val root=c.noBackupFilesDir.canonicalFile
        val file=File(root,"call-reports/$patient/$id.json")
        check(file.canonicalFile==file)
        return file
    }
    private fun legacyRow(file:File,patient:String,id:String):JSONObject {
        require(file.isFile && file.length() in 1..16L*1024*1024)
        val raw=AtomicFile(file).openRead().use{input->
            val bytes=ByteArray(file.length().toInt().also{require(it in 1..16*1024*1024)})
            java.io.DataInputStream(input).readFully(bytes)
            check(input.read()==-1)
            bytes
        }
        try {
            val parser=org.json.JSONTokener(String(raw,Charsets.UTF_8))
            val v=parser.nextValue()
            require(v is JSONObject && parser.nextClean()=='\u0000')
            require(v.getString("patient")==patient && v.getString("id")==id)
            // Legacy rows predate the catalogue binding. Never open a path they supply.
            v.optJSONArray("selections")?.let{list->
                require(list.length()<=100)
                for(i in 0 until list.length()){
                    val old=list.getJSONObject(i)
                    list.put(i,JSONObject().put("label",old.getString("label").take(500)))
                }
            }
            return v
        }finally{raw.fill(0)}
    }
    private fun loadOld(c:Context,patient:String,queue:CallReportLedger){
        val folder=File(c.noBackupFilesDir,"call-reports/$patient")
        if(!folder.exists())return
        check(folder.canonicalFile==File(c.noBackupFilesDir.canonicalFile,"call-reports/$patient"))
        val files=checkNotNull(folder.listFiles())
        for(f in files.filter{it.extension=="json"}.sortedBy{it.lastModified()}){
            runCatching{
                val id=f.nameWithoutExtension
                if(queue.contains(id)||id==CallNetwork.active?.id)return@runCatching
                val old=legacyRow(legacy(c,patient,id),patient,id)
                if(!old.optBoolean("expired"))queue.begin(old)
            }.onFailure{currentStatus=Status(patient,"unavailable")}
        }
    }
    private fun acknowledge(c:Context,patient:String,id:String) {
        ledger(c,patient){it.retire(id,false)}
        // Same retention rule as before, and only for the verified, delivered item.
        val old=legacy(c,patient,id)
        if(old.isFile){
            val row=legacyRow(old,patient,id)
            if(!row.optBoolean("expired"))check(old.delete())
        }
    }
    @Synchronized fun remember(c:Context,call:CallNetwork.Active) {
        if(call.role!="patient")return
        runCatching {
            ledger(c,call.patient){queue->
                if(!queue.contains(call.id)){
                    val file=legacy(c,call.patient,call.id)
                    val row=if(file.exists())legacyRow(file,call.patient,call.id)
                        else JSONObject().put("id",call.id).put("contact",call.contact).put("name",call.name)
                            .put("caller",call.caller).put("patient",call.patient).put("language",call.language)
                            .put("createdAt",System.currentTimeMillis()).put("selections",JSONArray())
                            .put("reviewRevision",CallTranscription.revision(c,call.patient))
                            .put("mailRoute",com.rehab2.aac.LiveReporting.mailRoute(c,call.patient))
                    check(!row.optBoolean("expired")&&row.getString("contact")==call.contact)
                    queue.begin(row)
                }
                if(call.transcriptStopped)queue.stop(call.id)
            }
        }.onFailure{currentStatus=Status(call.patient,"saveFailed")}
    }
    @Synchronized fun selection(c:Context,call:CallNetwork.Active,label:String,image:File?,reference:JSONObject?=null) {
        if(call.role!="patient")return
        remember(c,call)
        runCatching{ledger(c,call.patient){it.selection(call.id,label,image?.absolutePath?:"",reference)}}
            .onFailure{currentStatus=Status(call.patient,"selectionFailed")}
    }
    @Synchronized fun selections(c:Context,call:CallNetwork.Active):JSONArray=
        ledger(c,call.patient){it.read(call.id)?.optJSONArray("selections")?:JSONArray()}
    fun finish(c:Context,call:CallNetwork.Active){remember(c,call);retry(c)}
    fun retry(c:Context){
        if(CallNetwork.peer(c)||!working.compareAndSet(false,true))return
        val app=c.applicationContext
        Thread {
            val owner=runCatching{CallDiagnostics.scope(app)}.getOrElse{working.set(false);return@Thread}
            val patient=owner.profile
            fun sameProfile()=!owner.peer && owner.revision%2L==0L && owner==CallDiagnostics.scope(app)
            try {
                if(!sameProfile())return@Thread
                val now=System.currentTimeMillis()
                val row=ledger(app,patient){
                    loadOld(app,patient,it)
                    it.next(now,CallNetwork.active?.id)
                }?:return@Thread
                val id=row.getString("id")
                if(now-row.getLong("createdAt")>7*86400000L){
                    ledger(app,patient){it.retire(id,true)}
                    currentStatus=Status(patient,"expired")
                    return@Thread
                }
                val call=CallNetwork.Active(row.getString("id"),row.getString("contact"),row.optString("name"),row.getString("caller"),"patient",patient,row.optString("language","sl"))
                try {
                    check(sameProfile())
                    val body=JSONObject().put("profile",patient).put("id",call.id).put("contact",call.contact)
                    if(!row.optBoolean("mailQueued")) {
                        CallNetwork.request(app,"end",body.put("stopForCall",row.optBoolean("stopForCall"))){if(!sameProfile())it.cancel()}
                        check(sameProfile())
                        // A cached payload is not current authorization. The server replays its
                        // existing result only after checking caller, handler and pairing.
                        fun sameRoute()=sameProfile() && com.rehab2.aac.MailShelf.matches(row,com.rehab2.aac.LiveReporting.mailRoute(app,patient))
                        check(sameProfile())
                        if(!sameRoute()){
                            ledger(app,patient){it.hold(id)}
                            currentStatus=Status(patient,"unavailable")
                            return@Thread
                        }
                        val stamp=row.optString("reviewRevision","")
                        fun permitted()=ReviewPermission.permits(stamp,CallTranscription.revision(app,patient),row.optBoolean("stopForCall"))
                        val include=permitted()
                        val result=CallNetwork.request(app,"finishReview",JSONObject(body.toString())
                            .put("includeTranscript",include)
                            .put("catalog",if(include) CallReview.catalog(app) else org.json.JSONArray())){
                                if(!sameRoute() || (include && !permitted()))it.cancel()
                            }
                        check(sameProfile())
                        check(include||result.optBoolean("delivered")||result.optJSONObject("call")?.optBoolean("transcription")==false)
                        if(result.optBoolean("delivered")){acknowledge(app,patient,id);currentStatus=Status(patient,"received");return@Thread}
                        check(sameRoute() && (!include||permitted()))
                        check(sameProfile())
                        val latch=CountDownLatch(1);var stored=false
                        CallReview.finish(app,call,result,if(include)stamp else "",::sameRoute){ok->stored=ok;latch.countDown()}
                        check(latch.await(45,TimeUnit.SECONDS)&&stored)
                        ledger(app,patient){it.queued(id)}
                    }
                    check(sameProfile())
                    check(CallNetwork.request(app,"ackReview",body){if(!sameProfile())it.cancel()}.optBoolean("acknowledged"))
                    acknowledge(app,patient,id);currentStatus=Status(patient,if(com.rehab2.aac.LiveReporting.callMail(app))"queued" else "mailOff")
                }catch(_:Exception){
                    val attempts=ledger(app,patient){it.postpone(id,now)}
                    currentStatus=Status(patient,"retry",attempts);if(sameProfile())CallDiagnostics.event(app,"FINAL_REPORT_PENDING",JSONObject().put("attempt",attempts))
                }
            }catch(_:Exception){currentStatus=Status(patient,"unavailable")}
            finally {working.set(false)}
        }.start()
    }
}
