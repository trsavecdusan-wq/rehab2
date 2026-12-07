package com.rehab2.calls
import android.app.Activity
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AlertDialog
import org.json.JSONObject

/** Foreground test lobby. Never starts capture before an explicit accept. */
class CallLobby(private val a:Activity,private val changed:()->Unit) {
    private val handler=Handler(Looper.getMainLooper())
    private var stopped=false;private var dialog:AlertDialog?=null;private var shown=""
    private val patient=CallContactStore.patient(a)
    private val poll=object:Runnable { override fun run(){
        if(stopped)return
        if(CallNetwork.active!=null){handler.postDelayed(this,2000);return}
        Thread {
            val r=runCatching{CallNetwork.request(a,"poll")}.getOrNull()
            a.runOnUiThread {
                if(stopped)return@runOnUiThread
                if(!CallNetwork.peer(a)&&CallContactStore.patient(a)!=patient){close();return@runOnUiThread}
                val role=if(CallNetwork.peer(a))"peer" else "patient"
                val id=r?.optString("id").orEmpty()
                if(id.isEmpty()){dialog?.dismiss();dialog=null;shown=""}
                if(r?.optString("state")=="ringing" && r.optString("caller")!=role && id!=shown){
                    val key=r.optString("contact")
                    val contact=runCatching{CallContactStore.contacts(a).firstOrNull{CallNetwork.key(a,it)==key}}.getOrNull()
                    if(role=="patient" && contact?.incoming!=true){handler.postDelayed(this,2000);return@runOnUiThread}
                    shown=id
                    dialog=AlertDialog.Builder(a).setTitle("DOHODNI KLIC / ВХІДНИЙ ДЗВІНОК").setMessage(contact?.name?:"NovaRehab")
                        .setPositiveButton("SPREJMI / ПРИЙНЯТИ"){_,_->
                            if(!CallNetwork.mediaPermissions(a)){shown="";return@setPositiveButton}
                            Thread { val ok=runCatching{CallNetwork.request(a,"accept",JSONObject().put("id",id).put("contact",key))}.isSuccess
                                a.runOnUiThread { if(ok&&!stopped){CallPush.cancel(a,id);CallNetwork.active=CallNetwork.Active(id,key,contact?.name?:"NovaRehab",r.optString("caller"),role,patient,r.optString("language","sl"));changed()}else shown="" }
                            }.start()
                        }.setNegativeButton("ZAVRNI / ВІДХИЛИТИ"){_,_->CallPush.cancel(a,id);Thread{runCatching{CallNetwork.request(a,"end",JSONObject().put("id",id).put("contact",key))}}.start()}
                        .setCancelable(false).show()
                }
                handler.postDelayed(this,2000)
            }
        }.start()
    }}
    init{CallPush.register(a);handler.post(poll)}
    fun close(){stopped=true;handler.removeCallbacksAndMessages(null);dialog?.dismiss();dialog=null}
}
