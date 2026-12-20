package com.rehab2

import android.os.SystemClock
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.rehab2.calls.CallContactStore
import com.rehab2.data.CatalogTransport
import com.rehab2.data.ProfileExchange
import com.rehab2.settings.L10n

/** Only constructed in the protected settings activity. Retain neither the URI
 * nor the ability to publish after recreation, timeout or leaving the screen. */
internal class CatalogUpload(private val host:CallSettingsActivity):DefaultLifecycleObserver {
    private var selected:ProfileExchange.Grant?=null
    private var deadline=0L
    private var busy=false
    @Volatile private var running=false
    private fun label(id:String)=L10n.uiText(host,"workspace.parcel.$id")
    private fun notifyUser(id:String)=Toast.makeText(host,label(id),Toast.LENGTH_LONG).show()
    private fun valid(g:ProfileExchange.Grant)=!host.isFinishing && !host.isDestroyed &&
        CallContactStore.patient(host)==g.local && SystemClock.elapsedRealtime()<deadline
    private val picker=host.registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val g=selected
        selected=null
        if(g!=null && uri!=null && uri.scheme=="content" && valid(g)){
            AlertDialog.Builder(host).setTitle(label("open")).setMessage(label("review"))
                .setNegativeButton(L10n.uiText(host,"call.back"),null)
                .setPositiveButton(label("send")){_,_->
                    if(!busy && valid(g)){
                        val c=host.applicationContext
                        running=true
                        busy=true
                        notifyUser("working")
                        Thread({
                            val ok=runCatching{
                                CatalogTransport.forward(c,g,{
                                    check(running)
                                    checkNotNull(c.contentResolver.openInputStream(uri))
                                }){running && SystemClock.elapsedRealtime()<deadline}
                            }.isSuccess
                            host.runOnUiThread{
                                busy=false
                                if(running && valid(g))notifyUser(if(ok)"done" else "error")
                                running=false
                            }
                        },"reviewed-catalog").start()
                    }else notifyUser("error")
                }.show()
        }else if(uri!=null)notifyUser("error")
    }
    init{host.lifecycle.addObserver(this)}
    fun pick(patient:String){
        if(busy){notifyUser("working");return}
        val grant=runCatching{ProfileExchange.current(host,patient)}.getOrNull()
        if(grant==null || grant.pin.isBlank() || !grant.active()){notifyUser("error");return}
        selected=grant
        deadline=SystemClock.elapsedRealtime()+15*60*1000L
        runCatching{picker.launch(arrayOf("application/octet-stream","application/x-novarehab"))}
            .onFailure{selected=null;notifyUser("error")}
    }
    override fun onStop(owner:LifecycleOwner){running=false}
    override fun onDestroy(owner:LifecycleOwner){running=false;selected=null}
}
