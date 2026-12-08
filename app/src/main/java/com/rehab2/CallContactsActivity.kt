package com.rehab2

import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.calls.CallContactStore

/** Patient-side contact selection. Until transport is configured, never pretend a call was placed. */
class CallContactsActivity : AppCompatActivity() {
    private lateinit var patient: String
    private lateinit var root: LinearLayout
    private var screenSerial=0
    override fun onCreate(state: Bundle?) { super.onCreate(state); patient=CallContactStore.patient(this); showContacts()
        val selected=intent.getStringExtra("contactIcon")
        runCatching{CallContactStore.contacts(this,patient).firstOrNull{it.iconId==selected&&it.outgoing}}.getOrNull()?.let{choose(it)}
    }
    override fun onResume() { super.onResume(); if(::patient.isInitialized && patient!=CallContactStore.patient(this)) finish() }
    private fun screen() {
        screenSerial++
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,16,24,16) }
        setContentView(ScrollView(this).apply { addView(root) })
    }
    private fun text(value: String) { root.addView(TextView(this).apply { text=value; textSize=23f; gravity=Gravity.CENTER; setPadding(8,16,8,16) }) }
    private fun button(value: String, action: () -> Unit) { root.addView(Button(this).apply { text=value; minHeight=96; setOnClickListener { action() } }) }
    private fun showContacts() {
        screen(); text("KLIC / ДЗВІНОК"); button("NAZAJ / НАЗАД") { finish() }
        val group=intent.getStringExtra("group")
        val contacts=runCatching { CallContactStore.contacts(this,patient).filter { it.outgoing && (group==null || it.group==group) } }.getOrDefault(emptyList())
        if(contacts.isEmpty())text("Ni dovoljenih kontaktov. / Немає дозволених контактів.")
        contacts.sortedBy { it.name.lowercase() }.forEach { contact -> button(contact.name) { choose(contact) } }
    }
    private fun choose(contact: CallContactStore.Contact) {
        screen(); text(contact.name)
        val image=ImageView(this).apply { contentDescription=contact.name; scaleType=ImageView.ScaleType.FIT_CENTER }
        root.addView(image,LinearLayout.LayoutParams(-1,240))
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
                if(!isFinishing && !isDestroyed && serial==screenSerial && CallContactStore.patient(this)==patient)image.setImageBitmap(bitmap)
                else bitmap?.recycle()
            }
        }.start()
        text("VIDEO KLIC / ВІДЕОДЗВІНОК\nKamera in mikrofon se vključita po sprejemu klica.")
        button("POKLIČI / ЗАТЕЛЕФОНУВАТИ") {
            val allowed=patient==CallContactStore.patient(this) && runCatching {
                CallContactStore.contacts(this,patient).any { CallContactStore.identity(it.iconId)==CallContactStore.identity(contact.iconId) && it.outgoing }
            }.getOrDefault(false)
            if(!allowed){Toast.makeText(this,"Klic ni dovoljen.",Toast.LENGTH_LONG).show();return@button}
            if(!com.rehab2.calls.CallNetwork.enabled(this)){Toast.makeText(this,"Skrbnik mora vključiti testne klice.",Toast.LENGTH_LONG).show();return@button}
            if(!com.rehab2.calls.CallNetwork.mediaPermissions(this))return@button
            Thread {
                val key=com.rehab2.calls.CallNetwork.key(this,contact)
                val result=runCatching{com.rehab2.calls.CallNetwork.configure(this,contact);com.rehab2.calls.CallNetwork.request(this,"start",org.json.JSONObject().put("contact",key))}
                runOnUiThread {
                    if(isFinishing||patient!=CallContactStore.patient(this))return@runOnUiThread
                    if(result.isSuccess){val r=result.getOrThrow();com.rehab2.calls.CallNetwork.begin(this,com.rehab2.calls.CallNetwork.Active(r.getString("id"),key,contact.name,r.getString("caller"),"patient",patient,r.optString("language",contact.language)));finish()}
                    else Toast.makeText(this,"Klic ni uspel. Preverite povezavo, zasedenost in potrditev telefona.",Toast.LENGTH_LONG).show()
                }
            }.start()
        }
        button("PREKLIČI / СКАСУВАТИ") { showContacts() }
    }
}
