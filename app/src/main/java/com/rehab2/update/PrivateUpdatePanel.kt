package com.rehab2.update

import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import com.rehab2.settings.L10n
import java.io.File

/** A separate, explicit action shared by the contact and communicator. Never automatic. */
internal class PrivateUpdatePanel(
    private val host:AppCompatActivity, private val button:Button, private val status:TextView,
    private val busy:(Boolean)->Unit, private val install:(File,ApkTrust.Expected)->Unit
) {
    private fun text(key:String,vararg values:Pair<String,String>)=
        L10n.uiText(host,"workspace.ota."+key,*values)
    private fun resumed()= !host.isFinishing && !host.isDestroyed &&
        host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    fun checkNow(code:Long,label:String,recovery:Boolean=false) {
        if(!resumed())return
        busy(true)
        status.text=text("checking")
        Thread {
            val client=runCatching { PrivateTransfer(host.applicationContext,code,label,recovery) }.getOrNull()
            val result=runCatching { client?.checkOffer() }
            val offer=result.getOrNull()
            host.runOnUiThread {
                if(host.isDestroyed || host.isFinishing)return@runOnUiThread
                busy(false)
                if(client==null || !client.current()){status.text=text("blocked");return@runOnUiThread}
                if(result.isSuccess && offer==null){
                    status.text=text("current")
                    return@runOnUiThread
                }
                if(offer==null){
                    if(android.os.Build.MODEL.equals("SM-X306B",true)){
                        status.text=text("unavailable")
                        return@runOnUiThread
                    }
                    status.text=text("missing","id" to client.id)
                    status.setTextIsSelectable(true)
                    return@runOnUiThread
                }
                status.text=text("ready","version" to offer.expected.versionName)
                if(!resumed())return@runOnUiThread
                AlertDialog.Builder(host).setTitle(if(recovery)text("recover") else button.text)
                    .setMessage(text(if(recovery)"undo" else "confirm","version" to offer.expected.versionName,"from" to label))
                    .setNegativeButton(android.R.string.cancel,null)
                    .setPositiveButton(text("download")){_,_-> receive(client,offer)}.show()
            }
        }.start()
    }

    private fun receive(client:PrivateTransfer,offer:PrivateOffer) {
        if(!resumed() || !client.current()) {status.text=text("blocked");return}
        busy(true)
        status.text=text("receiving")
        Thread {
            val file=runCatching { client.download(offer) }.getOrNull()
            host.runOnUiThread {
                if(host.isDestroyed || host.isFinishing)return@runOnUiThread
                busy(false)
                if(file==null || !resumed() || !client.current())status.text=text("failed")
                else install(file,offer.expected)
            }
        }.start()
    }
}
