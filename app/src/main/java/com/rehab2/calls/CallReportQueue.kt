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
    private data class Status(val key:String,val attempts:Int=0)
    @Volatile private var currentStatus=Status("empty")
    fun status(c:Context):String {val value=currentStatus;return com.rehab2.settings.L10n.uiText(c,"call.queue.${value.key}","attempts" to com.rehab2.settings.L10n.number(value.attempts,com.rehab2.settings.L10n.ui(c)))}
    private fun file(c:Context,call:CallNetwork.Active):File {
        require(call.id.matches(Regex("[a-f0-9]{48}")) && call.patient.matches(Regex("[A-Za-z0-9_-]+")))
        return File(c.noBackupFilesDir,"call-reports/${call.patient}/${call.id}.json").also{it.parentFile?.mkdirs()}
    }
    private fun read(f:File)=JSONObject(AtomicFile(f).openRead().bufferedReader().use{it.readText()})
    private fun save(f:File,row:JSONObject){val a=AtomicFile(f);val out=a.startWrite();try{out.write(row.toString().toByteArray(Charsets.UTF_8));a.finishWrite(out)}catch(e:Exception){a.failWrite(out);throw e}}
    @Synchronized fun remember(c:Context,call:CallNetwork.Active) {
        if(call.role!="patient")return
        runCatching { val f=file(c,call);if(!f.exists())save(f,JSONObject().put("id",call.id).put("contact",call.contact).put("name",call.name).put("caller",call.caller).put("patient",call.patient).put("language",call.language).put("createdAt",System.currentTimeMillis()).put("selections",JSONArray())) }
            .onFailure{currentStatus=Status("saveFailed")}
    }
    @Synchronized fun selection(c:Context,call:CallNetwork.Active,label:String,image:File?) {
        remember(c,call);runCatching { val f=file(c,call);val r=read(f);val a=r.optJSONArray("selections")?:JSONArray();if(a.length()<100)a.put(JSONObject().put("label",label.take(500)).put("file",image?.path?:""));r.put("selections",a);save(f,r) }.onFailure{currentStatus=Status("selectionFailed")}
    }
    @Synchronized fun selections(c:Context,call:CallNetwork.Active):JSONArray=runCatching{read(file(c,call)).optJSONArray("selections")?:JSONArray()}.getOrDefault(JSONArray())
    fun finish(c:Context,call:CallNetwork.Active){remember(c,call);retry(c)}
    fun retry(c:Context){
        if(CallNetwork.peer(c)||!working.compareAndSet(false,true))return
        val app=c.applicationContext
        Thread {
            try {
                val patient=CallContactStore.patient(app)
                val folder=File(app.noBackupFilesDir,"call-reports/$patient")
                val now=System.currentTimeMillis()
                val file=folder.listFiles().orEmpty().filter{it.extension=="json"}.sortedBy{it.lastModified()}.firstOrNull{f->
                    runCatching{val r=read(f);r.optString("id")!=CallNetwork.active?.id&&!r.optBoolean("expired")&&r.optLong("nextAt")<=now}.getOrDefault(false)
                }?:return@Thread
                val row=read(file)
                if(now-row.getLong("createdAt")>7*86400000L){row.remove("result");row.remove("selections");row.put("expired",true);save(file,row);currentStatus=Status("expired");return@Thread}
                val call=CallNetwork.Active(row.getString("id"),row.getString("contact"),row.optString("name"),row.getString("caller"),"patient",patient,row.optString("language","sl"))
                try {
                    check(CallContactStore.patient(app)==patient)
                    val body=JSONObject().put("id",call.id).put("contact",call.contact)
                    if(!row.optBoolean("mailQueued")) {
                        CallNetwork.request(app,"end",body)
                        // A cached payload is not current authorization. The server replays its
                        // existing result only after checking caller, handler and pairing.
                        val include=CallTranscription.enabled(app)
                        val result=CallNetwork.request(app,"finishReview",JSONObject(body.toString())
                            .put("includeTranscript",include)
                            .put("catalog",if(include) CallReview.catalog(app) else org.json.JSONArray()))
                        check(include||result.optBoolean("delivered")||result.optJSONObject("call")?.optBoolean("transcription")==false)
                        if(result.optBoolean("delivered")){file.delete();currentStatus=Status("received");return@Thread}
                        // Keep any pre-upgrade pending payload sealed until the queue commits.
                        check(!include||CallTranscription.enabled(app))
                        check(CallContactStore.patient(app)==patient)
                        val latch=CountDownLatch(1);var stored=false
                        CallReview.finish(app,call,result){ok->stored=ok;latch.countDown()}
                        check(latch.await(45,TimeUnit.SECONDS)&&stored)
                        row.put("mailQueued",true);row.remove("result");row.remove("selections");save(file,row)
                    }
                    check(CallContactStore.patient(app)==patient)
                    check(CallNetwork.request(app,"ackReview",body).optBoolean("acknowledged"))
                    file.delete();currentStatus=Status(if(com.rehab2.aac.LiveReporting.callMail(app))"queued" else "mailOff")
                }catch(_:Exception){
                    val attempts=row.optInt("attempts")+1;row.put("attempts",attempts).put("nextAt",now+minOf(3600000L,30000L*(1L shl minOf(attempts,6))));save(file,row)
                    currentStatus=Status("retry",attempts);CallDiagnostics.event(app,"FINAL_REPORT_PENDING",JSONObject().put("attempt",attempts))
                }
            }catch(_:Exception){currentStatus=Status("unavailable")}
            finally {working.set(false)}
        }.start()
    }
}
