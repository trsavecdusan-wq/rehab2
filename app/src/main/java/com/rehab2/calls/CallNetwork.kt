package com.rehab2.calls

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.rehab2.aac.LiveBackend
import org.json.JSONObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

object CallNetwork {
    private val pairingClient=okhttp3.OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(60,java.util.concurrent.TimeUnit.SECONDS).build()
    fun pairRequest(token:String,action:String,body:JSONObject):JSONObject {
        require(action in setOf("claim","status"))
        val request=okhttp3.Request.Builder().url("https://novarehab-backend.onrender.com/v1/calls/$action")
            .header("Authorization","Bearer $token").post(body.toString().toRequestBody("application/json".toMediaType())).build()
        return pairingClient.newCall(request).execute().use{r->check(r.isSuccessful){"Pairing unavailable"};JSONObject(r.body?.string()?:"{}")}
    }
    data class Active(val id:String,val contact:String,val name:String,val caller:String,val role:String,val patient:String,@Volatile var language:String="sl"){
        @Volatile var transcriptStopped=false
    }
    @Volatile var active:Active?=null
    fun peer(c:Context)=c.getSharedPreferences("call_role",Context.MODE_PRIVATE).getBoolean("peer",false)
    fun enabled(c:Context)=!com.rehab2.recovery.StartupRecovery.needed(c) && !com.rehab2.recovery.StartupRecovery.isolated(c) && (peer(c)||c.getSharedPreferences("aac_calls_v1_${CallContactStore.patient(c)}",Context.MODE_PRIVATE).getBoolean("enabled",false))
    fun enable(c:Context,value:Boolean){c.getSharedPreferences("aac_calls_v1_${CallContactStore.patient(c)}",Context.MODE_PRIVATE).edit().putBoolean("enabled",value).commit()}
    fun key(c:Context,contact:CallContactStore.Contact)=CallContactStore.patient(c)+"_"+CallContactStore.identity(contact.iconId)
    @Volatile private var lastPollState=""
    fun request(c:Context,action:String,body:JSONObject=JSONObject(),onCall:((okhttp3.Call)->Unit)?=null):JSONObject {
        check(!com.rehab2.recovery.StartupRecovery.needed(c)&&!com.rehab2.recovery.StartupRecovery.isolated(c)){throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("recovery.isolated"))}
        val start=android.os.SystemClock.elapsedRealtime()
        try {
            // Bind every tablet request, including background poll/accept, to this profile.
            val payload=if(peer(c))body else {
                val patient=CallContactStore.patient(c)
                check(!body.has("profile")||body.optString("profile")==patient)
                JSONObject(body.toString()).put("profile",patient)
            }
            val result=LiveBackend.request(c,"/v1/calls/$action",payload,track=false,onCall=onCall)
            if(peer(c))CallIdentity.remember(c,result)
            if(action=="poll") { val state=result.optString("state");if(state!=lastPollState){lastPollState=state;CallDiagnostics.event(c,"CALL_STATE",JSONObject().put("state",state))} }
            else if(action !in setOf("transcribe","selection","review","finishReview"))CallDiagnostics.event(c,"REQUEST_OK",JSONObject().put("stage",action).put("ms",android.os.SystemClock.elapsedRealtime()-start))
            return result
        }catch(e:Exception){CallDiagnostics.failure(c,action,e);throw e}
    }
    private val configurationLock=Any()
    // Bind to the profile that opened the editor. Re-read the stored row
    // before photo preparation, before dispatch and before any follow-up.
    fun configure(c:Context,patient:String,contact:CallContactStore.Contact,
                  next:String?=null,active:()->Boolean={true}):JSONObject=synchronized(configurationLock){
        require(next==null || next=="invite" || next=="start")
        fun checked(){
            check(active() && !peer(c) && CallContactStore.still(c,patient,contact))
            if(next=="start")check(contact.outgoing && enabled(c))
        }
        checked()
        val key=patient+"_"+CallContactStore.identity(contact.iconId)
        fun payload()=JSONObject().put("profile",patient).put("contact",key)
        val config=payload().put("outgoing",contact.outgoing).put("incoming",contact.incoming)
            .put("language",contact.language).put("patientName",CallIdentity.patientName(c))
            .put("patientPhoto",if(contact.outgoing||contact.incoming)CallPortrait.outgoing(c) else "")
        checked()
        val result=request(c,"configure",config){checked()}
        checked()
        CallPush.register(c)
        if(next==null)result else request(c,next,payload()){checked()}
    }
    fun mediaPermissions(a:Activity):Boolean {
        val s=CallContactStore.settings(a)
        val needed=mutableListOf<String>()
        if(s.microphone)needed.add(android.Manifest.permission.RECORD_AUDIO)
        if(s.camera)needed.add(android.Manifest.permission.CAMERA)
        val missing=needed.filter { ContextCompat.checkSelfPermission(a,it)!=PackageManager.PERMISSION_GRANTED }
        if(missing.isEmpty())return true
        ActivityCompat.requestPermissions(a,missing.toTypedArray(),854);return false
    }
    internal fun initialLanguage(contact:String?, offered:String, fallback:String):String {
        val supported=com.rehab2.settings.L10n.supported()
        return listOfNotNull(contact,offered,fallback).filter{it.isNotBlank()}
            .map{com.rehab2.aac.AacLanguageResolver.normalize(it)}.firstOrNull{it in supported} ?: "sl"
    }
    fun begin(a:Activity,call:Active){
        active=call
        CallReportQueue.remember(a,call)
        val screen=if(peer(a)) com.rehab2.CallPhoneActivity::class.java else com.rehab2.MainActivity::class.java
        a.startActivity(Intent(a,screen).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
    fun stop(c:Context){val v=active;active=null;if(v!=null){
        if(v.role=="patient")CallReportQueue.remember(c.applicationContext,v)
        // Hangup never waits for a previous call's AI/report queue.
        Thread{runCatching{request(c.applicationContext,"end",JSONObject().put("id",v.id).put("contact",v.contact).put("stopForCall",v.transcriptStopped))};if(v.role=="patient")CallReportQueue.retry(c.applicationContext)}.start()
    }}
}
