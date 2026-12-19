package com.rehab2.calls

import android.app.Activity
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.rehab2.CallIncomingActivity

/** Foreground discovery uses the same incoming screen as push, never a second dialog. */
class CallLobby(private val a:Activity,private val changed:()->Unit) {
    private val handler=Handler(Looper.getMainLooper())
    private var stopped=false
    private val patient=CallContactStore.patient(a)
    private val missed=if(CallBackendAccess.ready(a))CallMissed(a) else null
    private val poll=object:Runnable { override fun run(){
        if(stopped||!CallBackendAccess.ready(a))return
        if(CallNetwork.active!=null){handler.postDelayed(this,2000);return}
        Thread {
            val r=runCatching{CallNetwork.request(a,"poll")}.getOrNull()
            a.runOnUiThread {
                if(stopped)return@runOnUiThread
                if(!CallNetwork.peer(a)&&CallContactStore.patient(a)!=patient){close();return@runOnUiThread}
                val role=if(CallNetwork.peer(a))"peer" else "patient"
                val id=r?.optString("id").orEmpty()
                if(r?.optString("state")=="ringing" && r.optString("caller")!=role && id.matches(Regex("[a-f0-9]{48}"))){
                    val contact=runCatching{CallContactStore.contacts(a).firstOrNull{CallNetwork.key(a,it)==r.optString("contact")}}.getOrNull()
                    if((role=="peer" || contact?.incoming==true) && CallPush.mayOpen(a,id)){
                        a.startActivity(Intent(a,CallIncomingActivity::class.java).putExtra("callId",id)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    }
                }
                handler.postDelayed(this,2000)
            }
        }.start()
    }}
    init{if(missed!=null){CallPush.register(a);handler.post(poll)}}
    fun close(){stopped=true;handler.removeCallbacksAndMessages(null);missed?.close()}
    fun refreshUi(){if(!stopped)missed?.refreshUi()}
}
