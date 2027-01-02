package com.rehab2

import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.calls.CallContactStore

/** Patient-side contact selection. Until transport is configured, never pretend a call was placed. */
class CallContactsActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(k:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(this,k,*args)
    private lateinit var patient: String
    private lateinit var root: LinearLayout
    @Volatile private var screenSerial=0
    private var starting=false
    override fun onCreate(state: Bundle?) { super.onCreate(state); patient=CallContactStore.patient(this); showContacts()
        val selected=intent.getStringExtra("contactIcon")
        runCatching{CallContactStore.contacts(this,patient).firstOrNull{it.iconId==selected&&it.outgoing}}.getOrNull()?.let{choose(it)}
    }
    override fun onResume() { super.onResume(); if(::patient.isInitialized && patient!=CallContactStore.patient(this)) finish() }
    private fun screen() {
        screenSerial++
        val side=if(com.rehab2.ui.CommunicatorReturn.left(this))Gravity.LEFT else Gravity.RIGHT
        root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            gravity=Gravity.BOTTOM or side
            setPadding(24,16,24,16)
        }
        setContentView(com.rehab2.ui.CommunicatorReturn.shell(this,ScrollView(this).apply{isFillViewport=true;addView(root)}){finish()})
    }
    private fun near(height:Int=-2):LinearLayout.LayoutParams {
        val width=minOf((236*resources.displayMetrics.density).toInt(),resources.displayMetrics.widthPixels-48)
        return LinearLayout.LayoutParams(width,height)
    }
    private fun text(value: String) { root.addView(TextView(this).apply { text=value; textSize=12f; gravity=Gravity.CENTER; setPadding(8,16,8,16) },near()) }
    private fun button(value: String, action: () -> Unit) { root.addView(Button(this).apply { com.rehab2.ui.pictureCaption(this,"📹",value,40); minHeight=(80*resources.displayMetrics.density).toInt(); setOnClickListener { action() } },near()) }
    private fun showContacts() {
        screen()
        val group=intent.getStringExtra("group")
        if(group==null && com.rehab2.workspace.WorkspaceActivity.available(this)){
            val ward=ImageButton(this).apply{
                contentDescription=t("workspace.department")
                setImageResource(android.R.drawable.sym_action_call)
                setOnClickListener {
                    startActivity(android.content.Intent(this@CallContactsActivity,com.rehab2.workspace.WorkspaceActivity::class.java)
                        .putExtra("patientWard",true))
                }
            }
            root.addView(ward,LinearLayout.LayoutParams(-1,(96*resources.displayMetrics.density).toInt()))
        }
        val contacts=runCatching { CallContactStore.contacts(this,patient).filter { it.outgoing && (group==null || it.group==group) } }.getOrDefault(emptyList())
        if(contacts.isEmpty()) root.addView(TextView(this).apply{com.rehab2.ui.pictureCaption(this,"📞 ∅",t("call.noContacts"),52)})
        contacts.sortedBy { it.name.lowercase() }.forEach { contact ->
            val image=ImageView(this).apply{contentDescription=contact.name;scaleType=ImageView.ScaleType.FIT_CENTER;setImageDrawable(com.rehab2.ui.ContactPlaceholder());setOnClickListener{choose(contact)}}
            root.addView(image,near((132*resources.displayMetrics.density).toInt()))
            loadPortrait(contact,image)
            text(contact.name)
        }
    }
    private fun choose(contact: CallContactStore.Contact) {
        screen()
        val image=ImageView(this).apply { setImageDrawable(com.rehab2.ui.ContactPlaceholder());contentDescription=contact.name; scaleType=ImageView.ScaleType.FIT_CENTER }
        root.addView(image,near((120*resources.displayMetrics.density).toInt()))
        val serial=screenSerial
        loadPortrait(contact,image)
        text(contact.name)
        callButton(contact,serial)
    }
    private fun loadPortrait(contact:CallContactStore.Contact,image:ImageView){
        val serial=screenSerial
        Thread {
            val bitmap=runCatching {
                val item=com.rehab2.aac.AacEditorStorage.loadItems(this).firstOrNull { it.id==contact.iconId }
                val file=item?.let { com.rehab2.aac.AacPatientImages.resolve(this,it) }
                if(file==null || CallContactStore.patient(this)!=patient) null else {
                    val bounds=android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds=true }
                    android.graphics.BitmapFactory.decodeFile(file.path,bounds)
                    var sample=1
                    while(bounds.outWidth/sample>512 || bounds.outHeight/sample>512)sample*=2
                    android.graphics.BitmapFactory.decodeFile(file.path,android.graphics.BitmapFactory.Options().apply { inSampleSize=sample })
                }
            }.getOrNull()
            runOnUiThread {
                if(!isFinishing && !isDestroyed && serial==screenSerial && CallContactStore.patient(this)==patient)bitmap?.let{image.setImageBitmap(it)}
                else bitmap?.recycle()
            }
        }.start()
    }
    private fun callButton(contact:CallContactStore.Contact,serial:Int){
        text(t("call.videoBeforeAccept"))
        button(t("call.start")) {
            if(starting || serial!=screenSerial)return@button
            val allowed=contact.outgoing && CallContactStore.still(this,patient,contact)
            if(!allowed){Toast.makeText(this,t("call.notAllowed"),Toast.LENGTH_LONG).show();return@button}
            if(!com.rehab2.calls.CallNetwork.enabled(this)){Toast.makeText(this,t("call.enableRequired"),Toast.LENGTH_LONG).show();return@button}
            if(!com.rehab2.calls.CallNetwork.mediaPermissions(this))return@button
            starting=true
            Thread {
                val key=patient+"_"+CallContactStore.identity(contact.iconId)
                fun current()=!isFinishing && !isDestroyed && serial==screenSerial
                val result=runCatching{com.rehab2.calls.CallNetwork.configure(this,patient,contact,"start",::current)}
                runOnUiThread {
                    starting=false
                    if(!current() || !CallContactStore.still(this,patient,contact)){
                        val id=result.getOrNull()?.optString("id")
                        if(id!=null && id.matches(Regex("[a-f0-9]{48}")))Thread{
                            runCatching{
                                if(!com.rehab2.calls.CallNetwork.peer(this))com.rehab2.calls.CallNetwork.request(this,"end",
                                    org.json.JSONObject().put("profile",patient).put("id",id).put("contact",key))
                            }
                        }.start()
                        return@runOnUiThread
                    }
                    if(result.isSuccess){
                        val r=result.getOrThrow()
                        val language=com.rehab2.calls.CallNetwork.initialLanguage(
                            contact.language,r.optString("language"),com.rehab2.aac.AacLanguageResolver.readSelectedLanguageCode(this))
                        com.rehab2.calls.CallNetwork.begin(this,com.rehab2.calls.CallNetwork.Active(
                            r.getString("id"),key,contact.name,r.getString("caller"),"patient",patient,language))
                        finish()
                    }
                    else Toast.makeText(this,t("call.startFailed"),Toast.LENGTH_LONG).show()
                }
            }.start()
        }

    }
}
