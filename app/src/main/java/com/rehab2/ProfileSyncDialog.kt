package com.rehab2

import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import com.rehab2.calls.CallContactStore
import com.rehab2.data.ProfileExchange
import com.rehab2.settings.L10n

/** Only reachable from the existing PIN-protected settings activity. */
internal fun CallSettingsActivity.showProfileSync(patient:String) {
    val app=applicationContext
    fun label(key:String)=L10n.uiText(this,"profile.sync.$key")
    fun time(ms:Long)=if(ms>0)L10n.date(ms,L10n.ui(this)) else label("unknown")
    val dialog=AlertDialog.Builder(this).setTitle(label("title")).setMessage(label("loading"))
        .setNegativeButton(L10n.uiText(this,"call.back"),null)
        .setPositiveButton(label("now"),null).create()
    dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    dialog.show()
    val button=dialog.getButton(AlertDialog.BUTTON_POSITIVE)
    fun render(s:ProfileExchange.Status)=buildString {
        appendLine(label(s.result))
        appendLine()
        appendLine(label("last")+"  "+time(s.last))
        if(s.result!="disabled"&&s.result!="unavailable"){
            appendLine(label("queue")+"  "+s.pending)
            appendLine(label("conflicts")+"  "+s.conflicts)
            appendLine()
            appendLine(label("devices")+"  "+time(s.checked))
            for(i in 0 until s.devices.length()){
                val device=s.devices.getJSONObject(i)
                append(label("tablet")+" "+device.getInt("number"))
                if(device.getBoolean("self"))append(" "+label("self"))
                appendLine(" · "+time(device.getLong("lastSeen")))
            }
        }
        appendLine()
        appendLine(label(if(s.tvConflicts==null)"scope" else "tvScope"))
        if(s.musicConflicts!=null)appendLine(label("musicScope"))
        if((s.musicConflicts?:0)>0)appendLine(label("musicConflict")+" "+s.musicConflicts)
        if((s.tvConflicts?:0)>0)appendLine(label("tvConflict")+" "+s.tvConflicts)
        append(label(s.catalogState))
        if(s.catalogState=="staged")append(" "+time(s.verified))
    }
    fun refresh(run:Boolean){
        button.isEnabled=false
        dialog.setMessage(label(if(run)"running" else "loading"))
        Thread({
            val status=runCatching {
                check(CallContactStore.patient(app)==patient)
                if(run)ProfileExchange.catchUp(app,patient,manual=true)
                ProfileExchange.status(app,patient)
            }.getOrElse { ProfileExchange.Status("unavailable") }
            runOnUiThread {
                if(isFinishing||isDestroyed||!dialog.isShowing)return@runOnUiThread
                if(CallContactStore.patient(this)!=patient){dialog.dismiss();finish();return@runOnUiThread}
                dialog.setMessage(render(status))
                button.isEnabled=status.result !in setOf("disabled","unavailable")
            }
        },"rehab-profile-sync").start()
    }
    button.setOnClickListener{refresh(true)}
    refresh(false)
}
