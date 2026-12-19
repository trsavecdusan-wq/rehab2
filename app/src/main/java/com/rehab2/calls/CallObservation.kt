package com.rehab2.calls

import android.app.Activity
import android.app.AlertDialog
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import com.rehab2.aac.LiveCapture
import com.rehab2.aac.LiveTestSession
import com.rehab2.settings.L10n
import org.json.JSONObject
import org.json.JSONTokener

/** The bridge can request a prompt, never inject a frame or authorize a transfer. */
internal class CallObservation(private val activity:Activity,private val call:CallNetwork.Active,
                               private val web:WebView,private val page:String) {
    private val ui=Handler(Looper.getMainLooper())
    private var dialog:AlertDialog?=null
    private var closed=false
    @Volatile private var pending:Burst?=null
    private class Burst(val epoch:Int,val start:Long,val session:CallNetwork.Active){
        val frames=mutableListOf<String>()
        @Volatile var request:okhttp3.Call?=null
    }

    private fun text(id:String)=L10n.uiText(activity,"content.answer."+id)
    private fun connected()=call.role=="patient" && CallNetwork.active?.let{
        it.id==call.id && it.patient==call.patient && it.contact==call.contact &&
            it.caller==call.caller && it.role==call.role
    }==true
    private fun current(b:Burst)=CallNetwork.active===b.session && ready(b.epoch)
    private fun window():Int? {
        if(closed || !connected() || activity.isFinishing || activity.isDestroyed ||
            web.url!=page || CallNetwork.peer(activity) ||
            !CallContactStore.settings(activity,call.patient).camera)return null
        return LiveCapture.callWindow(activity,call.patient)
    }
    private fun ready(epoch:Int)=web.hasWindowFocus() && web.isShown && window()==epoch
    fun showControl(){
        if(closed || web.url!=page)return
        val label=when{
            window()==null -> ""
            pending!=null -> text("stopSample")
            else -> text("startSample")
        }
        web.evaluateJavascript("window.observationControl&&observationControl("+JSONObject.quote(label)+","+(pending!=null)+")",null)
    }
    fun promptOrStop(){
        pending?.let{finish(it);return}
        val session=CallNetwork.active?:return showControl()
        val epoch=window()?:return showControl()
        if(dialog!=null || !ready(epoch))return
        dialog=AlertDialog.Builder(activity).setMessage(text("callConsent"))
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(text("startSample")){_,_->
                ui.postDelayed({if(pending==null && CallNetwork.active===session && ready(epoch))start(epoch,session)},250)
            }.create().also { it.setOnDismissListener{dialog=null};it.show() }
    }
    private fun start(epoch:Int,session:CallNetwork.Active){
        val burst=Burst(epoch,LiveTestSession.elapsedMs(),session)
        pending=burst
        showControl()
        ui.postDelayed({finish(burst,false)},15000)
        ui.postDelayed({capture(burst)},150)
        monitor(burst)
    }
    private fun monitor(b:Burst){
        if(pending!==b)return
        if(!current(b))return finish(b)
        web.evaluateJavascript("window.observationVisible&&observationVisible()"){
            if(pending===b){
                if(it!="true")finish(b) else ui.postDelayed({monitor(b)},250)
            }
        }
    }
    private fun capture(b:Burst){
        if(pending!==b)return
        if(!current(b))return finish(b)
        web.evaluateJavascript("localObservationFrame("+b.frames.size+")"){raw->
            if(pending!==b)return@evaluateJavascript
            val frame=runCatching{if(raw.length>160000)null else JSONTokener(raw).nextValue() as? String}.getOrNull()
            if(!current(b) || frame==null || !frame.startsWith("/9j/"))finish(b,false)
            else {
                b.frames.add(frame)
                if(b.frames.size<3)ui.postDelayed({capture(b)},500)
                else LiveCapture.callSample(call.patient,b.epoch,b.start,b.frames.toList(),
                    {pending===b && CallNetwork.active===b.session && connected()},
                    {request->b.request=request;if(pending!==b)request.cancel()},
                    {success->finish(b,success)})
            }
        }
    }
    private fun finish(b:Burst,success:Boolean?=null){
        if(pending!==b)return
        pending=null
        b.request?.cancel()
        b.frames.clear()
        ui.removeCallbacksAndMessages(null)
        if(!closed){
            showControl()
            if(success!=null && current(b))
                android.widget.Toast.makeText(activity,text(if(success)"sampleDone" else "sampleFailed"),android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    fun close(){
        closed=true
        dialog?.dismiss()
        pending?.let{finish(it)}
        ui.removeCallbacksAndMessages(null)
    }
}
