package com.rehab2

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.AacEditorStorage
import com.rehab2.aac.AacLocalizedTextResolver
import com.rehab2.aac.AacLanguageResolver
import com.rehab2.calls.CallContactStore

/** Internal entry only, with one-use authorization issued after the existing admin PIN. */
class CallSettingsActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(k:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(this,k,*args)
    companion object {
        private var grantUntil = 0L
        @Synchronized fun openAfterPin(c: Context) {
            grantUntil = SystemClock.elapsedRealtime() + 10000
            c.startActivity(Intent(c, CallSettingsActivity::class.java))
        }
        @Synchronized private fun consumeGrant(): Boolean {
            val ok = grantUntil > SystemClock.elapsedRealtime(); grantUntil = 0; return ok
        }
    }
    private lateinit var patient: String
    private lateinit var root: LinearLayout
    private var grantBusy=false
    private data class Requested(val owner:String,val tv:Boolean,val music:Boolean,val fields:Int)
    private var bookmarkRequest:Requested?=null
    private fun grantDialog(){
        if(grantBusy || patient!=CallContactStore.patient(this) || com.rehab2.calls.CallNetwork.peer(this))return
        fun label(key:String)=t("profile.sync.$key")
        val bookmarks=CheckBox(this).apply{text=label("tvApproval");isChecked=false;isSaveEnabled=false}
        val music=CheckBox(this).apply{text=label("musicApproval");isChecked=false;isSaveEnabled=false}
        val fields=com.rehab2.data.ProfileFields.flags.map{(name,bit)->
            bit to CheckBox(this).apply{text=label(name);isChecked=false;isSaveEnabled=false}
        }
        fun selected()=fields.filter{it.second.isChecked}.sumOf{it.first}
        val options=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;addView(bookmarks);addView(music)
            fields.forEach{addView(it.second)}
        }
        AlertDialog.Builder(this).setTitle(label("access")).setMessage(label("accessHelp")).setView(ScrollView(this).apply{addView(options)})
            .setNegativeButton(t("call.back"),null)
            .setNeutralButton(label("export")){_,_->bookmarkRequest=Requested(patient,bookmarks.isChecked,music.isChecked,selected());requestDocument.launch("REHAB-request.json")}
            .setPositiveButton(label("import")){_,_->bookmarkRequest=Requested(patient,bookmarks.isChecked,music.isChecked,selected());chooseApproval.launch(arrayOf("application/json","application/octet-stream"))}
            .show()
    }

    private val requestDocument=registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")){uri->
        val scope=bookmarkRequest
        bookmarkRequest=null
        if(uri!=null && scope!=null)processGrant(uri,false,scope)
    }
    private val chooseApproval=registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()){uri->
        val scope=bookmarkRequest
        bookmarkRequest=null
        if(uri!=null && scope!=null)processGrant(uri,true,scope)
    }

    private val catalogUpload=CatalogUpload(this)
    private fun processGrant(uri:android.net.Uri,install:Boolean,scope:Requested){
        if(!::patient.isInitialized || grantBusy || isFinishing || isDestroyed ||
            patient!=scope.owner || patient!=CallContactStore.patient(this) || uri.scheme!="content")return
        val owner=patient
        val app=applicationContext
        grantBusy=true
        Thread({
            val ok=runCatching {
                val registration=com.rehab2.security.ProfileRegistration
                if(install){
                    val packet=checkNotNull(app.contentResolver.openInputStream(uri)).use{stream->
                        val buffer=ByteArray(8193)
                        var size=0
                        while(size<buffer.size){
                            val n=stream.read(buffer,size,buffer.size-size)
                            if(n<0)break
                            check(n>0)
                            size+=n
                        }
                        check(size in 1..8192)
                        buffer.copyOf(size)
                    }
                    try{registration.install(app,owner,packet,scope.tv,scope.music,scope.fields)}finally{packet.fill(0)}
                }else{
                    val request=registration.request(app,owner,scope.tv,scope.music,scope.fields)
                    checkNotNull(app.contentResolver.openOutputStream(uri,"wt")).use{it.write(request)}
                }
            }.isSuccess
            runOnUiThread{
                grantBusy=false
                if(!isFinishing && !isDestroyed && CallContactStore.patient(this)==owner){
                    val key=when{!ok->"grantError";install->"granted";else->"exported"}
                    Toast.makeText(this,t("profile.sync.$key"),Toast.LENGTH_LONG).show()
                    if(ok && install)showProfileSync(owner)
                }
            }
        },"rehab-profile-approval").start()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (!consumeGrant()) { finish(); return }
        patient = CallContactStore.patient(this)
        render()
    }
    override fun onResume() { super.onResume(); if (::patient.isInitialized && CallContactStore.patient(this) != patient) finish() }
    private fun text(value: String) { root.addView(TextView(this).apply { text = value; textSize = 19f; setPadding(8,12,8,12) }) }
    private fun button(value: String, action: () -> Unit) { root.addView(Button(this).apply { text = value; minHeight = 64; setOnClickListener { action() } }) }
    private fun render() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,16,24,16) }
        setContentView(ScrollView(this).apply { addView(root) })
        SettingsGuide.install(this, SettingsGuideTopics.calls)
        text(t("call.videoTitle"))
        button(t("call.back")) { finish() }
        button(t("diagnostics.title")) { startActivity(Intent(this,CallDiagnosticsActivity::class.java)) }
        if (com.rehab2.workspace.WorkspaceActivity.available(this)) {
            button(t("workspace.title")) { startActivity(Intent(this, com.rehab2.workspace.WorkspaceActivity::class.java)) }
        }
        text(t("call.testHelp"))
        if(!com.rehab2.calls.CallBackendAccess.ready(this))text(t("call.backendUnavailable"))
        button(if(com.rehab2.calls.CallNetwork.enabled(this)) t("call.disableTest") else t("call.enableTest")) {
            com.rehab2.calls.CallNetwork.enable(this,!com.rehab2.calls.CallNetwork.enabled(this));render()
        }
        button(t("call.pairPhone")) {startActivity(Intent(this,CallPairActivity::class.java))}
        button(t("call.background")) {com.rehab2.calls.CallPush.setup(this)}
        button(t("call.connectedPhones")) {checkPhones()}
        if(!com.rehab2.calls.CallNetwork.peer(this)){
            button(t("call.binding.title")) { tabletBinding() }
            button(t("profile.sync.title")) { showProfileSync(patient) }
            if(android.os.Build.VERSION.SDK_INT>=23)button(t("workspace.parcel.open")){
                if(!grantBusy)catalogUpload.pick(patient)
            }
            if(android.os.Build.VERSION.SDK_INT>=23)button(t("profile.sync.access")){grantDialog()}
        }
        button(t("call.history")) { com.rehab2.calls.CallMissed.showHistory(this) }
        button(t("call.previewGrid")) {
            com.rehab2.calls.CallPreview.prepare(this)
            startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish()
        }
        val settings = CallContactStore.settings(this, patient)
        fun toggle(label: String, value: Boolean, changed: (Boolean) -> Unit) {
            root.addView(Switch(this).apply { text=label; isChecked=value; setOnCheckedChangeListener { _, checked -> changed(checked) } })
        }
        fun save(mic: Boolean?=null, cam: Boolean?=null) {
            val old=CallContactStore.settings(this,patient)
            if(!CallContactStore.saveSettings(this,patient,old.copy(microphone=mic?:old.microphone,camera=cam?:old.camera))) {
                Toast.makeText(this,t("call.settingFailed"),Toast.LENGTH_LONG).show(); finish()
            }
        }
        text(com.rehab2.calls.CallTranscription.notice(this))
        toggle(t("call.automaticTranscript"),com.rehab2.calls.CallTranscription.enabled(this)) {
            if(!com.rehab2.calls.CallTranscription.save(this,it)) { Toast.makeText(this,t("call.settingFailed"),Toast.LENGTH_LONG).show();render() }
        }
        toggle(t("call.microphoneOnAccept"),settings.microphone) { save(mic=it) }
        toggle(t("call.cameraOnAccept"),settings.camera) { save(cam=it) }
        text(t("call.mediaHelp"))
        toggle(t("call.shared"),com.rehab2.calls.CallGroup.enabled(this,patient)) {
            if(!com.rehab2.calls.CallGroup.save(this,patient,it)) { Toast.makeText(this,t("call.settingFailed"),Toast.LENGTH_LONG).show();render() }
        }
        text(t("call.sharedHelp"))
        button(t("call.addContact")) { chooseIcon() }
        button(t("call.previewContacts")) { startActivity(Intent(this,CallContactsActivity::class.java)) }
        val result=CallContactStore.read(this,patient)
        if(result.damaged)text(t("call.contactsPreserved"))
        result.contacts.sortedBy { it.name.lowercase() }.forEach { contact ->
            button(t("call.contactSummary","name" to contact.name,"group" to t(if(contact.group=="family")"call.family" else "call.friends"),"outgoing" to t(if(contact.outgoing)"call.yes" else "call.no"),"incoming" to t(if(contact.incoming)"call.yes" else "call.no"))) { edit(contact) }
            button(t("call.inviteContact","name" to contact.name)) {invite(contact)}
        }
        text(t("call.permissionsHelp"))
    }
    private fun tabletBinding(create:Boolean=false) {
        if(isFinishing||patient!=CallContactStore.patient(this))return
        val title=t("call.binding.title")
        val result=runCatching {
            val contacts=CallContactStore.read(this,patient)
            check(!contacts.damaged)
            val hash=com.rehab2.aac.LiveBackend.tabletFingerprint(this,create)?:return@runCatching null
            val lines=contacts.contacts.filter{it.incoming}.joinToString("\n"){it.name+" · "+CallContactStore.identity(it.iconId)}
            t("call.binding.help")+"\n\n"+t("call.binding.fields","hash" to hash,"profile" to patient)+"\n"+lines
        }
        val dlg=AlertDialog.Builder(this).setTitle(title)
        if(result.isSuccess&&result.getOrNull()==null){
            dlg.setMessage(t("call.binding.new")).setNegativeButton(t("call.cancel"),null)
                .setPositiveButton(t("call.binding.create")){_,_->tabletBinding(true)}
        }else dlg.setMessage(result.getOrNull()?:t("call.binding.blocked")).setPositiveButton(t("call.close"),null)
        val dialog=dlg.create()
        dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        dialog.show()
    }
    private fun chooseIcon() {
        val items=AacEditorStorage.loadItems(this).distinctBy { CallContactStore.identity(it.id) }.sortedBy { it.labelSl }
        val language=AacLanguageResolver.readSelectedLanguageCode(this)
        AlertDialog.Builder(this).setTitle(t("call.choosePersonIcon"))
            .setItems(items.map { AacLocalizedTextResolver.resolveLabel(it,language) }.toTypedArray()) { _, index ->
                val item=items[index]
                val existing=runCatching { CallContactStore.contacts(this,patient).firstOrNull { CallContactStore.identity(it.iconId)==CallContactStore.identity(item.id) } }.getOrElse { return@setItems }
                edit(existing ?: CallContactStore.Contact(item.id,AacLocalizedTextResolver.resolveLabel(item,language).take(100)),existing)
            }.setNegativeButton(t("call.cancel"),null).show()
    }
    private fun edit(contact: CallContactStore.Contact,before:CallContactStore.Contact?=contact) {
        val form=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,8,24,8) }
        val name=EditText(this).apply { setText(contact.name); hint=t("call.contactName"); maxLines=1; filters=arrayOf(android.text.InputFilter.LengthFilter(100)) }
        val phone=EditText(this).apply { setText(contact.phone); hint=t("call.phoneHint"); inputType=android.text.InputType.TYPE_CLASS_PHONE; maxLines=1 }
        val email=EditText(this).apply { setText(contact.email); hint=t("call.emailHint"); inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; maxLines=1 }
        val language=AutoCompleteTextView(this).apply {
            hint=t("call.languageHint")
            setText(contact.language); maxLines=1
            setAdapter(ArrayAdapter(this@CallSettingsActivity,android.R.layout.simple_dropdown_item_1line,java.util.Locale.getAvailableLocales().map{it.toLanguageTag().lowercase(java.util.Locale.ROOT)}.filter{CallContactStore.validLanguage(it)}.distinct().sorted()))
        }
        val family=Switch(this).apply { text=t("call.familySwitch"); isChecked=contact.group=="family" }
        val outgoing=Switch(this).apply { text=t("call.allowOutgoing"); isChecked=contact.outgoing }
        val incoming=Switch(this).apply { text=t("call.allowIncoming"); isChecked=contact.incoming }
        val symbols=Switch(this).apply { text=t("call.sendSymbols"); isChecked=contact.showSymbols }
        listOf(name,phone,email,language,family,outgoing,incoming,symbols).forEach { form.addView(it) }
        val dialog=AlertDialog.Builder(this).setTitle(t("call.contact")).setView(ScrollView(this).apply{addView(form)})
            .setPositiveButton(t("call.save"),null).setNegativeButton(t("call.cancel"),null).create()
        dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val value=contact.copy(name=name.text.toString().trim(),group=if(family.isChecked)"family" else "friends",outgoing=outgoing.isChecked,incoming=incoming.isChecked,showSymbols=symbols.isChecked,phone=phone.text.toString().trim(),email=email.text.toString().trim(),language=AacLanguageResolver.normalize(language.text.toString()))
            if(language.text.isBlank()||!CallContactStore.validLanguage(value.language)){language.error=t("call.invalidLanguage");return@setOnClickListener}
            if(!CallContactStore.validPhone(value.phone)){phone.error=t("call.invalidPhone");return@setOnClickListener}
            if(value.email.isNotEmpty()&&!android.util.Patterns.EMAIL_ADDRESS.matcher(value.email).matches()){email.error=t("call.invalidEmail");return@setOnClickListener}
            val ok=runCatching { CallContactStore.save(this,patient,value,before) }.getOrDefault(false)
            if(ok) { dialog.dismiss(); render();Thread{val saved=runCatching{com.rehab2.calls.CallNetwork.configure(this,patient,value)}.isSuccess;runOnUiThread{if(!saved)Toast.makeText(this,t("call.savedLocalOnly"),Toast.LENGTH_LONG).show()}}.start() } else name.error=t("call.invalidNameProfile")
        } }; dialog.show()
    }
    private fun invite(contact:CallContactStore.Contact){
        Thread{val result=runCatching{com.rehab2.calls.CallNetwork.configure(this,patient,contact,"invite"){!isFinishing && !isDestroyed}}
            runOnUiThread{if(isFinishing||isDestroyed||!CallContactStore.still(this,patient,contact))return@runOnUiThread
                if(result.isSuccess){val response=result.getOrThrow()
                    // The old live server accepts /call only. Add the preference only after
                    // the server creating this invitation advertises localized pages.
                    val url=runCatching{com.rehab2.calls.CallInvitationLink.create(response,invitationLanguage(contact))}.getOrNull()
                    if(url==null){Toast.makeText(this,t("call.inviteFailed"),Toast.LENGTH_LONG).show();return@runOnUiThread}
                    shareInvitation(contact,url,com.rehab2.settings.L10n.text("call.inviteBody",invitationLanguage(contact),"name" to contact.name,"url" to url))
                }else Toast.makeText(this,t("call.inviteFailed"),Toast.LENGTH_LONG).show()
            }
        }.start()
    }
    private fun invitationLanguage(contact:CallContactStore.Contact)=com.rehab2.settings.L10n.recipient(this,contact.email)?:contact.language.takeIf{it in com.rehab2.settings.L10n.supported()}?:com.rehab2.settings.L10n.professional(this)
    private fun shareInvitation(contact:CallContactStore.Contact,url:String,message:String){
        val choices=mutableListOf<Pair<String,String>>()
        if(contact.phone.isNotBlank())choices.add("sms" to ("SMS: "+contact.phone))
        if(contact.email.isNotBlank())choices.add("email" to (t("call.emailOption")+": "+contact.email))
        choices.add("qr" to t("workspace.qr"))
        choices.add("other" to t("call.otherShare"))
        AlertDialog.Builder(this).setTitle(t("call.sendInvitation")).setItems(choices.map{it.second}.toTypedArray()){_,index->
            if(isFinishing || isDestroyed || !CallContactStore.still(this,patient,contact)){
                Toast.makeText(this,t("call.inviteFailed"),Toast.LENGTH_LONG).show()
                return@setItems
            }
            if(choices[index].first=="qr"){
                com.rehab2.workspace.InvitationQr.show(this,url)
                return@setItems
            }
            val target=when {
                choices[index].first=="sms"->Intent(Intent.ACTION_SENDTO,android.net.Uri.fromParts("smsto",contact.phone,null)).putExtra("sms_body",message)
                choices[index].first=="email"-> {
                    // Some mail clients ignore SENDTO extras. Encode the complete message
                    // in the mailto URI, including the invitation URL's private # fragment.
                    val subject=com.rehab2.settings.L10n.text("call.inviteSubject",invitationLanguage(contact))
                    val uri=android.net.Uri.parse("mailto:"+android.net.Uri.encode(contact.email)+
                        "?subject="+android.net.Uri.encode(subject)+"&body="+android.net.Uri.encode(message))
                    Intent(Intent.ACTION_SENDTO,uri)
                }
                else->Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,message),t("call.shareInvitation"))
            }
            try{startActivity(target)}catch(_:android.content.ActivityNotFoundException){Toast.makeText(this,t("call.shareAppMissing"),Toast.LENGTH_LONG).show()}
        }.setNegativeButton(t("call.back"),null).show()
    }
    private fun checkPhones(){Thread{val result=runCatching{com.rehab2.calls.CallNetwork.request(this,"status",org.json.JSONObject().put("profile",patient))};runOnUiThread{
        if(isFinishing||patient!=CallContactStore.patient(this))return@runOnUiThread
        val list=result.getOrNull()?.optJSONArray("contacts")
        if(list==null){Toast.makeText(this,t("call.serverUnavailable"),Toast.LENGTH_LONG).show();return@runOnUiThread}
        val contacts=CallContactStore.contacts(this,patient)
        fun key(c:CallContactStore.Contact)=patient+"_"+CallContactStore.identity(c.iconId)
        val rows=(0 until list.length()).map{list.getJSONObject(it)}.filter{row->contacts.any{key(it)==row.optString("contact")}}
        AlertDialog.Builder(this).setTitle(t("call.comparePhones"))
            .setItems(rows.map{row->val name=contacts.first{key(it)==row.optString("contact")}.name;"$name: ${row.optString("confirmation")} ${if(row.optBoolean("approved")) t("call.confirmed") else t("call.waiting")}"}.toTypedArray()){_,index->
                val row=rows[index]
                val reviewed=contacts.singleOrNull{key(it)==row.optString("contact")}?:return@setItems
                if(!CallContactStore.still(this,patient,reviewed))return@setItems
                AlertDialog.Builder(this).setTitle("${row.optString("confirmation")}").setMessage(t("call.confirmCodeHelp"))
                    .setPositiveButton(t("call.confirm")){_,_->updatePhone("approve",row,reviewed)}.setNeutralButton(t("call.revoke")){_,_->updatePhone("revoke",row,reviewed)}.setNegativeButton(t("call.back"),null).show()
            }.setNegativeButton(t("call.back"),null).show()
    }}.start()}
    private fun updatePhone(action:String,row:org.json.JSONObject,reviewed:CallContactStore.Contact){
        Thread{
            val ok=runCatching{
                val body=org.json.JSONObject().put("profile",patient).put("contact",row.getString("contact"))
                    .put("confirmation",row.getString("confirmation"))
                fun valid()=CallContactStore.still(this,patient,reviewed) && !com.rehab2.calls.CallNetwork.peer(this)
                check(valid())
                com.rehab2.calls.CallNetwork.request(this,action,body){check(valid())}
            }.isSuccess
            runOnUiThread{if(!isFinishing && patient==CallContactStore.patient(this))
                Toast.makeText(this,if(ok)t("call.serverSaved") else t("call.changeUnconfirmed"),Toast.LENGTH_LONG).show()}
        }.start()
    }
}
