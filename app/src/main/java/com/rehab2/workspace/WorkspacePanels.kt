package com.rehab2.workspace

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.widget.EditText
import com.rehab2.calls.CallNetwork
import com.rehab2.settings.L10n
import org.json.JSONObject

/** Rendering and explicit user actions only. The session owns transport and lifecycle. */
internal class WorkspacePanels(private val host:Activity,private val ui:Port,private val role:String) {
    interface Port {
        fun revision():Int
        fun valid(value:Int):Boolean
        fun track(dialog:Dialog)
        fun field(input:EditText)
        fun page(key:String)
        fun label(value:String)
        fun button(key:String,action:()->Unit)
        fun send(op:String,body:JSONObject=JSONObject(),done:(JSONObject)->Unit)
    }
    private fun t(k:String)=L10n.uiText(host,"workspace."+k)
    fun offers(){
        ui.send("inbox"){ data ->
            ui.page("inbox")
            ui.button("refresh"){offers()}
            val rows=data.getJSONArray("offers")
            if(rows.length()==0)ui.label(t("empty"))
            for(i in 0 until rows.length()){
                val row=rows.getJSONObject(i)
                val kind=row.getString("kind")
                check(kind=="lesson" || kind=="callback")
                ui.label(t(kind))
                if(role!="patient"){
                    val status=row.getString("answer")
                    if(status in listOf("accepted","declined","pending"))ui.label(t(status))
                    continue
                }
                for(choice in listOf("accepted","declined"))ui.button(if(choice=="accepted")"yes" else "no"){
                    val body=JSONObject().put("id",row.getString("id")).put("answer",choice)
                    ui.page("working")
                    ui.send("reply",body){ acknowledged ->
                        val generation=ui.revision()
                        if(choice=="accepted" && acknowledged.getString("kind")==kind &&
                            ui.valid(generation) && CallNetwork.active==null && !CallNetwork.peer(host)){
                            val screen=if(kind=="lesson")com.rehab2.LearningActivity::class.java
                                else com.rehab2.CallContactsActivity::class.java
                            host.startActivity(Intent(host,screen))
                        }else offers()
                    }
                }
            }
        }
    }
    fun invite(target:String) {
        val admin=role=="administrator" && target=="employee"
        if(!admin && !(role=="caregiver" && target in listOf("patient","contact","therapist","caregiver")))return
        ui.button("issue"+target.replaceFirstChar{it.uppercaseChar()}){
            val guard=ui.revision()
            val name=EditText(host).apply{isSingleLine=true;hint=t("name");isSaveEnabled=false}
            ui.track(android.app.AlertDialog.Builder(host).setTitle(t("issue")+" · "+t(target)).setView(name)
                .setNegativeButton(t("cancel"),null)
                .setPositiveButton(t("confirm")){_,_->
                    if(ui.valid(guard)&&name.text.isNotBlank()){
                        ui.send("issueLink",JSONObject().put("role",target).put("name",name.text.toString())){ r->
                            val link=InvitationQr.link(com.rehab2.aac.LiveBackend.url(host),r.getString("code"))
                            ui.track(InvitationQr.show(host,link))
                        }
                    }
                }.show())
        }
    }
    fun readLink(submit:(String)->Unit){
        val guard=ui.revision()
        val field=EditText(host).apply{
            isSingleLine=true
            isSaveEnabled=false
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            if(android.os.Build.VERSION.SDK_INT>=26)importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
        val dialog=android.app.AlertDialog.Builder(host).setTitle(t("enterLink")).setView(field)
            .setNegativeButton(t("cancel"),null).setPositiveButton(t("confirm"),null).create()
        dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        dialog.setOnDismissListener{field.text.clear()}
        dialog.show()
        ui.track(dialog)
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            if(!ui.valid(guard)){dialog.dismiss();return@setOnClickListener}
            val token=InvitationQr.deviceCode(field.text.toString(),com.rehab2.aac.LiveBackend.url(host))
            if(token==null){field.error=t("invalid");return@setOnClickListener}
            dialog.dismiss()
            submit(token)
        }
    }
    fun devices(inviteAllowed:Boolean){
        ui.send("devices"){ data ->
            ui.page("devices")
            if(inviteAllowed)listOf("patient","contact","caregiver","therapist").forEach { invite(it) }
            val entries=data.getJSONArray("devices")
            for(i in 0 until entries.length()){
                val d=entries.getJSONObject(i)
                val target=d.optString("role","patient")
                check(target in setOf("patient","contact","therapist"))
                ui.label(t(target))
                val field=EditText(host).apply{setText(d.getString("name"));isSingleLine=true;isSaveEnabled=false}
                ui.field(field)
                ui.button("rename"){
                    ui.send("rename",JSONObject().put("id",d.getString("id")).put("name",field.text.toString())){devices(inviteAllowed)}
                }
                ui.button("revoke"){
                    val guard=ui.revision()
                    ui.track(android.app.AlertDialog.Builder(host).setTitle(t("revoke"))
                        .setMessage(d.getString("name")).setNegativeButton(t("cancel"),null)
                        .setPositiveButton(t("confirm")){_,_->
                            if(ui.valid(guard))ui.send("revoke",JSONObject().put("id",d.getString("id"))){devices(inviteAllowed)}
                        }.show())
                }
            }
        }
    }

}
