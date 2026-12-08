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
class CallSettingsActivity : AppCompatActivity() {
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
        text("VIDEO KLICI / ВІДЕОДЗВІНКИ")
        button("NAZAJ / НАЗАД") { finish() }
        button("DIAGNOSTIKA KLICEV") { startActivity(Intent(this,CallDiagnosticsActivity::class.java)) }
        text("TESTNI VIDEO KLICI: za dohodne klice vključite zvonjenje v ozadju in dovolite obvestila. Klici se ne snemajo. Prepis z obdelavo OpenAI in e-poštnimi predlogi je privzeto vključen. Skrbnik ga lahko s spodnjim stikalom izključi za ta pacientov profil. Shranjeni izklop se ohrani tudi po nadgradnji. Osnutke potrdi skrbnik.")
        button(if(com.rehab2.calls.CallNetwork.enabled(this)) "IZKLJUČI TESTNE KLICE" else "VKLJUČI TESTNE KLICE") {
            com.rehab2.calls.CallNetwork.enable(this,!com.rehab2.calls.CallNetwork.enabled(this));render()
        }
        button("POVEŽI TA TELEFON S POVABILOM") {startActivity(Intent(this,CallPairActivity::class.java))}
        button("OMOGOČI ZVONJENJE V OZADJU") {com.rehab2.calls.CallPush.setup(this)}
        button("POVEZANI TELEFONI") {checkPhones()}
        button("PREDOGLED KLICNE MREŽE / ПЕРЕГЛЯД") {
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
                Toast.makeText(this,"Nastavitev ni shranjena.",Toast.LENGTH_LONG).show(); finish()
            }
        }
        text(com.rehab2.calls.CallTranscription.NOTICE)
        toggle("SAMODEJNI PREPIS KLICA / АВТОМАТИЧНА ТРАНСКРИПЦІЯ",com.rehab2.calls.CallTranscription.enabled(this)) {
            if(!com.rehab2.calls.CallTranscription.save(this,it)) { Toast.makeText(this,"Nastavitev ni shranjena.",Toast.LENGTH_LONG).show();render() }
        }
        toggle("MIKROFON OB SPREJETEM KLICU / МІКРОФОН",settings.microphone) { save(mic=it) }
        toggle("KAMERA OB SPREJETEM KLICU / КАМЕРА",settings.camera) { save(cam=it) }
        text("To ne vključi kamere ali mikrofona zdaj. Dovoljenja Android se preverijo pred klicem. Snemanje klicev ni vključeno.")
        button("DODAJ KONTAKT IZ OBSTOJEČIH IKON") { chooseIcon() }
        button("PREDOGLED IZBIRE KONTAKTA") { startActivity(Intent(this,CallContactsActivity::class.java)) }
        val result=runCatching { CallContactStore.contacts(this,patient) }
        if(result.isFailure) { text("Podatkov kontaktov ni mogoče prebrati. Obstoječih podatkov ne prepisujem."); return }
        result.getOrThrow().sortedBy { it.name.lowercase() }.forEach { contact ->
            button("${contact.name}\n${if(contact.group=="family") "DRUŽINA" else "PRIJATELJI"} · kliče: ${if(contact.outgoing) "DA" else "NE"} · prejema: ${if(contact.incoming) "DA" else "NE"}") { edit(contact) }
            button("POVABI: ${contact.name}") {invite(contact)}
        }
        text("Dovoljenja veljajo samo za ta pacientov profil. Kontakt je lahko v obeh smereh dovoljen, dovoljen samo v eni smeri ali blokiran. Za aktivacijo bo potrebna potrjena povezava z napravo sogovornika.")
    }
    private fun chooseIcon() {
        val items=AacEditorStorage.loadItems(this).distinctBy { CallContactStore.identity(it.id) }.sortedBy { it.labelSl }
        val language=AacLanguageResolver.readSelectedLanguageCode(this)
        AlertDialog.Builder(this).setTitle("Izberi ikono osebe")
            .setItems(items.map { AacLocalizedTextResolver.resolveLabel(it,language) }.toTypedArray()) { _, index ->
                val item=items[index]
                val existing=runCatching { CallContactStore.contacts(this,patient).firstOrNull { CallContactStore.identity(it.iconId)==CallContactStore.identity(item.id) } }.getOrElse { return@setItems }
                edit(existing ?: CallContactStore.Contact(item.id,AacLocalizedTextResolver.resolveLabel(item,language).take(100)))
            }.setNegativeButton("PREKLIČI",null).show()
    }
    private fun edit(contact: CallContactStore.Contact) {
        val form=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,8,24,8) }
        val name=EditText(this).apply { setText(contact.name); hint="Ime kontakta"; maxLines=1; filters=arrayOf(android.text.InputFilter.LengthFilter(100)) }
        val phone=EditText(this).apply { setText(contact.phone); hint="Telefon z mednarodno predpono, npr. +386 …"; inputType=android.text.InputType.TYPE_CLASS_PHONE; maxLines=1 }
        val email=EditText(this).apply { setText(contact.email); hint="E-poštni naslov / Електронна пошта"; inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; maxLines=1 }
        val language=AutoCompleteTextView(this).apply {
            hint="Jezik sporazumevanja: sl, uk, en, de, it …"
            setText(contact.language); maxLines=1
            setAdapter(ArrayAdapter(this@CallSettingsActivity,android.R.layout.simple_dropdown_item_1line,java.util.Locale.getAvailableLocales().map{it.toLanguageTag().lowercase(java.util.Locale.ROOT)}.filter{CallContactStore.validLanguage(it)}.distinct().sorted()))
        }
        val family=Switch(this).apply { text="DRUŽINA (izključeno: PRIJATELJI)"; isChecked=contact.group=="family" }
        val outgoing=Switch(this).apply { text="PACIENT LAHKO KLIČE TO OSEBO"; isChecked=contact.outgoing }
        val incoming=Switch(this).apply { text="OSEBA LAHKO KLIČE PACIENTA"; isChecked=contact.incoming }
        val symbols=Switch(this).apply { text="SOGOVORNIKU PRIKAŽI IZBRANO IKONO IN NAPIS"; isChecked=contact.showSymbols }
        listOf(name,phone,email,language,family,outgoing,incoming,symbols).forEach { form.addView(it) }
        val dialog=AlertDialog.Builder(this).setTitle("Kontakt / Контакт").setView(ScrollView(this).apply{addView(form)})
            .setPositiveButton("SHRANI",null).setNegativeButton("PREKLIČI",null).create()
        dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val value=contact.copy(name=name.text.toString().trim(),group=if(family.isChecked)"family" else "friends",outgoing=outgoing.isChecked,incoming=incoming.isChecked,showSymbols=symbols.isChecked,phone=phone.text.toString().trim(),email=email.text.toString().trim(),language=AacLanguageResolver.normalize(language.text.toString()))
            if(language.text.isBlank()||!CallContactStore.validLanguage(value.language)){language.error="Vnesite jezikovno kodo, npr. sl, uk, en ali de.";return@setOnClickListener}
            if(!CallContactStore.validPhone(value.phone)){phone.error="Preverite telefonsko številko.";return@setOnClickListener}
            if(value.email.isNotEmpty()&&!android.util.Patterns.EMAIL_ADDRESS.matcher(value.email).matches()){email.error="Preverite e-poštni naslov.";return@setOnClickListener}
            val ok=runCatching { CallContactStore.save(this,patient,value) }.getOrDefault(false)
            if(ok) { dialog.dismiss(); render();Thread{val saved=runCatching{com.rehab2.calls.CallNetwork.configure(this,value)}.isSuccess;runOnUiThread{if(!saved)Toast.makeText(this,"Lokalno shranjeno; strežnik ni potrdil spremembe. Pred klicem ponovite shranjevanje.",Toast.LENGTH_LONG).show()}}.start() } else name.error="Ni shranjeno: preveri ime in aktivni profil."
        } }; dialog.show()
    }
    private fun invite(contact:CallContactStore.Contact){
        Thread{val result=runCatching{com.rehab2.calls.CallNetwork.configure(this,contact);com.rehab2.calls.CallNetwork.request(this,"invite",org.json.JSONObject().put("contact",com.rehab2.calls.CallNetwork.key(this,contact)))}
            runOnUiThread{if(isFinishing||patient!=CallContactStore.patient(this))return@runOnUiThread
                if(result.isSuccess){val url="https://novarehab-backend.onrender.com/call#"+result.getOrThrow().getString("invite")
                    shareInvitation(contact,"NovaRehab — osebno povabilo za ${contact.name}. Velja 24 ur. Dostop je že odobren; povezave ne posredujte drugim.\n$url")
                }else Toast.makeText(this,"Povabilo ni ustvarjeno. Preverite povezavo s strežnikom.",Toast.LENGTH_LONG).show()
            }
        }.start()
    }
    private fun shareInvitation(contact:CallContactStore.Contact,message:String){
        val choices=mutableListOf<String>()
        if(contact.phone.isNotBlank())choices.add("SMS: "+contact.phone)
        if(contact.email.isNotBlank())choices.add("E-POŠTA: "+contact.email)
        choices.add("VIBER ALI DRUGA APLIKACIJA")
        AlertDialog.Builder(this).setTitle("Pošlji osebno povabilo").setItems(choices.toTypedArray()){_,index->
            val target=when {
                choices[index].startsWith("SMS:")->Intent(Intent.ACTION_SENDTO,android.net.Uri.fromParts("smsto",contact.phone,null)).putExtra("sms_body",message)
                choices[index].startsWith("E-POŠTA:")-> {
                    // Some mail clients ignore SENDTO extras. Encode the complete message
                    // in the mailto URI, including the invitation URL's private # fragment.
                    val subject="NovaRehab — osebno povabilo"
                    val uri=android.net.Uri.parse("mailto:"+android.net.Uri.encode(contact.email)+
                        "?subject="+android.net.Uri.encode(subject)+"&body="+android.net.Uri.encode(message))
                    Intent(Intent.ACTION_SENDTO,uri)
                }
                else->Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,message),"Pošlji povabilo")
            }
            try{startActivity(target)}catch(_:android.content.ActivityNotFoundException){Toast.makeText(this,"Aplikacija za ta način ni nameščena. Izberite drug način pošiljanja.",Toast.LENGTH_LONG).show()}
        }.setNegativeButton("NAZAJ",null).show()
    }
    private fun checkPhones(){Thread{val result=runCatching{com.rehab2.calls.CallNetwork.request(this,"status")};runOnUiThread{
        if(isFinishing||patient!=CallContactStore.patient(this))return@runOnUiThread
        val list=result.getOrNull()?.optJSONArray("contacts")
        if(list==null){Toast.makeText(this,"Strežnik ni dosegljiv.",Toast.LENGTH_LONG).show();return@runOnUiThread}
        val contacts=CallContactStore.contacts(this,patient)
        val rows=(0 until list.length()).map{list.getJSONObject(it)}.filter{row->contacts.any{com.rehab2.calls.CallNetwork.key(this,it)==row.optString("contact")}}
        AlertDialog.Builder(this).setTitle("Telefoni — primerjajte kodo z zaslonom telefona")
            .setItems(rows.map{row->val name=contacts.first{com.rehab2.calls.CallNetwork.key(this,it)==row.optString("contact")}.name;"$name: ${row.optString("confirmation")} ${if(row.optBoolean("approved")) "POTRJEN" else "ČAKA"}"}.toTypedArray()){_,index->
                val row=rows[index]
                AlertDialog.Builder(this).setTitle("${row.optString("confirmation")}").setMessage("Potrdite samo, če se ta koda ujema s telefonom sogovornika.")
                    .setPositiveButton("POTRDI"){_,_->updatePhone("approve",row)}.setNeutralButton("PREKLIČI DOSTOP"){_,_->updatePhone("revoke",row)}.setNegativeButton("NAZAJ",null).show()
            }.setNegativeButton("NAZAJ",null).show()
    }}.start()}
    private fun updatePhone(action:String,row:org.json.JSONObject){Thread{val ok=runCatching{com.rehab2.calls.CallNetwork.request(this,action,row)}.isSuccess;runOnUiThread{Toast.makeText(this,if(ok)"Shranjeno na strežniku." else "Sprememba ni potrjena.",Toast.LENGTH_LONG).show()}}.start()}
}
