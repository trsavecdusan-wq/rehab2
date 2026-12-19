package com.rehab2

import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import com.rehab2.calls.CallContactStore
import com.rehab2.data.ProfileExchange
import com.rehab2.data.FieldCoordinator
import com.rehab2.data.ProfileFields
import com.rehab2.settings.L10n

/** Only reachable from the existing PIN-protected settings activity. */
internal fun CallSettingsActivity.showProfileSync(patient:String) {
    val app=applicationContext
    fun label(key:String)=L10n.uiText(this,"profile.sync.$key")
    fun time(ms:Long)=if(ms>0)L10n.date(ms,L10n.ui(this)) else label("unknown")
    val dialog=AlertDialog.Builder(this).setTitle(label("title")).setMessage(label("loading"))
        .setNegativeButton(L10n.uiText(this,"call.back"),null)
        .setNeutralButton(label("reviewFields"),null)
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
        for((name,bit) in ProfileFields.flags)if((s.fields and bit)!=0)appendLine(label(name+"Active"))
        append(label(s.catalogState))
        if(s.catalogState in setOf("staged","graphChecked"))append(" "+time(s.verified))
    }
    val review=dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
    fun valid()=dialog.isShowing && !isFinishing && !isDestroyed &&
        lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
        CallContactStore.patient(this)==patient && !com.rehab2.calls.CallNetwork.peer(this)
    fun title(d:FieldCoordinator.Decision):String{
        val r=d.view.ref
        return when(r.kind){
            "reportLocale"->label("reportField")+" · "+com.rehab2.aac.ScheduledReports.addresses(this)
                .firstOrNull{L10n.recipientKey(it)==d.guard}.orEmpty()
            "language"->label(r.field)
            "lessonReset"->{
                val target=com.rehab2.data.LessonReset.target(r.field)
                val catalog=com.rehab2.rehabilitation.LearningCatalog
                val lang=L10n.ui(this)
                listOf(label("resetField"),catalog.category(target.category,lang),catalog.mode(target.mode,lang),
                    L10n.languageName(target.language,lang)).joinToString(" · ")
            }
            "plan"->ProfileFields.planKeys(r.field).joinToString(" / "){key->
                com.rehab2.settings.SettingsCatalog.byId.getValue(key).title.get(L10n.ui(this))}
            "profile"->com.rehab2.settings.SettingsCatalog.byId.getValue(r.field).title.get(L10n.ui(this))
            "proposal"->label("proposalField")
            "reporting"->L10n.uiText(this,"summary."+r.field)
            else->label("contactField")+" · "+r.field
        }
    }
    fun display(d:FieldCoordinator.Decision,v:String):String{
        if(d.view.ref.kind=="proposal"){
            val a=com.rehab2.aac.SharedProposal.parse(d.view.ref.field,v)
            return label(if(a[0]=="rejected")"declined" else "draft")+" · "+a.drop(2).joinToString(" · ")
        }
        if(d.view.ref.kind in setOf("language","reportLocale"))return L10n.languageName(v,L10n.ui(this))
        if(d.view.ref.kind=="lessonReset"){
            val item=com.rehab2.data.LessonReset.parse(d.view.ref.field,v)
            return L10n.uiText(this,"games.level","count" to L10n.number(item.level,L10n.ui(this)))+" · "+time(item.at)
        }
        if(d.view.ref.kind=="plan"){
            val lang=L10n.ui(this)
            return ProfileFields.planChanges(d.view.ref.field,v).entries.joinToString(" / "){(key,raw)->
                val spec=com.rehab2.settings.SettingsCatalog.byId.getValue(key)
                com.rehab2.settings.SettingsReports.display(spec,spec.parse(raw),lang)
            }
        }
        if(d.view.ref.kind!="contact")return v
        val row=ProfileFields.decode(d.view.ref.field,v)
        return listOf(row.name,row.phone,row.email,row.language,L10n.uiText(this,"call."+row.group))
            .filter{it.isNotBlank()}.joinToString(" · ")
    }
    fun secure(d:AlertDialog){
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if(valid())d.show()
    }
    fun refresh(run:Boolean){
        review.visibility=android.view.View.GONE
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
                if(status.decisions.isNotEmpty()){
                    review.visibility=android.view.View.VISIBLE
                    review.setOnClickListener {
                        if(!valid())return@setOnClickListener
                        val list=status.decisions
                        secure(AlertDialog.Builder(this).setTitle(label("reviewFields"))
                            .setItems(list.map{title(it)}.toTypedArray()){_,index->
                                val item=list[index]
                                val options=(listOf(item.local)+item.view.choices).filter{it.isNotEmpty()}.distinct()
                                val titles=options.map{v->
                                    (if(v==item.local)label("keepHere") else label("otherValue"))+" · "+display(item,v)
                                }
                                secure(AlertDialog.Builder(this).setTitle(title(item))
                                    .setItems(titles.toTypedArray()){_,j->
                                        val compare=if(item.view.ref.kind=="contact" && item.local.isNotEmpty() &&
                                            options[j]!=item.local)label("samePerson")+"\n\n"+titles.first()+"\n\n" else ""
                                        secure(AlertDialog.Builder(this).setTitle(label("resolve"))
                                            .setMessage(compare+titles[j]).setNegativeButton(L10n.uiText(this,"call.back"),null)
                                            .setPositiveButton(label("publish")){_,_->
                                                if(valid()){
                                                    review.visibility=android.view.View.GONE
                                                    button.isEnabled=false
                                                    Thread({
                                                        val ok=runCatching{ProfileExchange.resolve(app,status,item,options[j])}.isSuccess
                                                        runOnUiThread{
                                                            if(valid()){
                                                                if(!ok)android.widget.Toast.makeText(this,label("changed"),android.widget.Toast.LENGTH_LONG).show()
                                                                refresh(ok)
                                                            }
                                                        }
                                                    },"rehab-field-review").start()
                                                }
                                            }.create())
                                    }.create())
                            }.create())
                    }
                }
                button.isEnabled=status.result !in setOf("disabled","unavailable")
            }
        },"rehab-profile-sync").start()
    }
    button.setOnClickListener{refresh(true)}
    refresh(false)
}
