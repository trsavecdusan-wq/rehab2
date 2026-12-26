package com.rehab2.calls

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.WebView
import androidx.core.content.ContextCompat
import com.rehab2.aac.AacLanguageResolver
import com.rehab2.aac.LiveBackend
import com.rehab2.aac.LiveCaptureSettings
import com.rehab2.aac.ReactionLog
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Watches the patient's own picture for the whole call, only with the caregiver's separate setting.
 * Three small frames of the local preview at a time. No sound, no picture of the other person,
 * no second camera. The 👁 stays visible and one touch stops watching for this call.
 */
internal class CallObservation(private val activity:Activity,private val call:CallNetwork.Active,
                               private val web:WebView,private val page:String) {
    private companion object {
        const val EVERY=12000L
        const val AFTER_QUESTION=1000L
        const val SESSION=1700000L // The server closes a session after 30 minutes.
    }
    private class Remote(val id:String,val token:String,val origin:String,val opened:Long)
    private class Burst(val start:Long){val frames=mutableListOf<String>()}
    private val ui=Handler(Looper.getMainLooper())
    private val io=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var burst:Burst?=null
    private var next=0L
    private var paused=false
    private var shown:String?=null
    @Volatile private var sending=false
    @Volatile private var closed=false
    @Volatile private var remote:Remote?=null
    @Volatile private var running:okhttp3.Call?=null

    private fun permitted()=!closed && !paused && runCatching {
        call.role=="patient" && !CallNetwork.peer(activity) && CallNetwork.active?.id==call.id &&
            CallContactStore.patient(activity)==call.patient && CallContactStore.settings(activity,call.patient).camera &&
            LiveCaptureSettings.load(activity).let{it.camera && it.sendAi && it.callCamera} &&
            ContextCompat.checkSelfPermission(activity,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)
    private fun offered()=!closed && call.role=="patient" && runCatching{
        LiveCaptureSettings.load(activity).let{it.camera && it.sendAi && it.callCamera}
    }.getOrDefault(false)
    private val tick=object:Runnable{override fun run(){
        if(closed)return
        control()
        val now=SystemClock.elapsedRealtime()
        if(burst==null && !sending && now>=next && permitted() && web.url==page && web.hasWindowFocus())begin(now)
        ui.postDelayed(this,500)
    }}
    /** Pictures only: 👁 ● while watching, 👁 when stopped. */
    private fun control(){
        val state=if(!offered())"" else if(permitted())"👁 ●" else "👁"
        if(state==shown || web.url!=page)return
        shown=state
        web.evaluateJavascript("window.observationControl&&observationControl("+JSONObject.quote(state)+","+(state=="👁 ●")+")",null)
    }
    fun start(){ui.removeCallbacks(tick);shown=null;ui.post(tick)}
    fun toggle(){
        paused=!paused
        if(paused)stopNow() else next=0
        control()
    }
    /** A question just ended: look at the reply now instead of waiting for the next turn. */
    fun question(){if(!closed)next=minOf(next,SystemClock.elapsedRealtime()+AFTER_QUESTION)}

    private fun begin(now:Long){
        val current=Burst(now)
        burst=current
        next=now+EVERY
        frame(current)
    }
    private fun frame(b:Burst){
        if(burst!==b)return
        if(!permitted() || web.url!=page){burst=null;return}
        web.evaluateJavascript("window.localObservationFrame?localObservationFrame("+b.frames.size+"):''"){raw->
            if(burst!==b)return@evaluateJavascript
            val picture=runCatching{if(raw.length>160000)null else JSONTokener(raw).nextValue() as? String}.getOrNull()
            // A hidden preview, a game over the picture or a switched-off camera only skips this turn.
            if(picture==null || !picture.startsWith("/9j/") || picture.length !in 100..150000){burst=null;return@evaluateJavascript}
            b.frames.add(picture)
            if(b.frames.size<3)ui.postDelayed({frame(b)},500) else {burst=null;send(b)}
        }
    }
    private fun send(b:Burst){
        val end=SystemClock.elapsedRealtime()
        if(!permitted() || end-b.start !in 500L..6000L)return
        sending=true
        io.execute {
            var pause=0L
            try {
                val session=session()
                val body=JSONObject().put("frames",JSONArray(b.frames))
                    .put("startMs",maxOf(0L,b.start-session.opened)).put("endMs",end-session.opened+1)
                val result=LiveBackend.request(activity,"/v1/sessions/${session.id}/camera",body,session.token,false,
                    onCall={running=it;if(!permitted())it.cancel()},boundOrigin=session.origin)
                if(permitted() && !result.optBoolean("simulated",true))
                    ReactionLog.movement(activity,call.patient,result.optString("text"),b.start)
            } catch(e:Exception) {
                // The call never waits for this and no error is shown to the patient.
                val code=(e as? LiveBackend.HttpFailure)?.code
                if(code in setOf(401,403,410))remote=null
                pause=if(code==429)300000 else 30000
            } finally {
                running=null
                ui.post{sending=false;if(pause>0)next=SystemClock.elapsedRealtime()+pause}
            }
        }
    }
    private fun session():Remote {
        remote?.takeIf{SystemClock.elapsedRealtime()-it.opened<SESSION}?.let{return it}
        val origin=LiveBackend.url(activity)
        val opened=SystemClock.elapsedRealtime()
        val r=LiveBackend.request(activity,"/v1/sessions",JSONObject().put("consent",true).put("replace",true).put("microphone",false)
            .put("camera",true).put("language",AacLanguageResolver.readSelectedLanguageCode(activity)),track=false,
            onCall={running=it;if(!permitted())it.cancel()},boundOrigin=origin)
        val id=r.getString("id");val token=r.getString("token")
        check(id.matches(Regex("[a-f0-9]{32}")) && token.matches(Regex("[a-f0-9]{64}")))
        // Frames of this burst were taken just before the session existed. Keep times non-negative.
        val created=Remote(id,token,origin,opened-6000)
        if(!permitted()){
            runCatching{LiveBackend.request(activity,"/v1/sessions/$id",null,token,false,boundOrigin=origin)}
            error("STOPPED")
        }
        return created.also{remote=it}
    }
    private fun stopNow(){
        burst=null
        running?.cancel()
        val old=remote
        remote=null
        if(old!=null)runCatching{io.execute{runCatching{
            LiveBackend.request(activity,"/v1/sessions/${old.id}",null,old.token,false,boundOrigin=old.origin)
        }}}
    }
    fun close(){
        if(closed)return
        closed=true
        ui.removeCallbacksAndMessages(null)
        stopNow()
        io.shutdown()
    }
}
