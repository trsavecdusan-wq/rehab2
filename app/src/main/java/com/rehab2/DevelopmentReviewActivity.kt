package com.rehab2

import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import org.json.JSONObject

/** Internal activity: reachable only from the existing caregiver/PIN settings route. */
class DevelopmentReviewActivity:com.rehab2.settings.LocalizedActivity() {
    private lateinit var owner:String
    private var selected=""
    private val picker=registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null)runCatching { DevelopmentDrafts.importImage(this,owner,selected,uri) }
            .onSuccess { toast("Zasebna slika shranjena.");render() }.onFailure { toast(it.message?:"Napaka slike") }
    }
    override fun onCreate(state:Bundle?) { super.onCreate(state);owner=state?.getString("owner")?:AacPatientImages.store(this).currentPatientId();selected=state?.getString("selected").orEmpty();render() }
    private fun render() {
        if(owner!=AacPatientImages.store(this).currentPatientId()){finish();return}
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16) }
        fun button(label:String,action:()->Unit){root.addView(Button(this).apply { text=label;minHeight=72;setOnClickListener { action() } })}
        root.addView(TextView(this).apply { text="RAZVOJNI PREDLOGI TEGA PACIENTA\nNepotrjeni prepisi niso pacientove želje. Razumevanje ni potrjeno. Prva stran se ne spreminja. Pred potrditvijo preverite pomen, sliko, SL/UK in obstoječe poti.";textSize=18f })
        root.addView(Button(this).apply {
            text="PREIZKUS AI-OSNUTKA IN E-POŠTE";minHeight=72
            setOnClickListener {
                isEnabled=false;text="IZDELUJEM TESTNO SLIKO …"
                Thread {
                    val result=runCatching { com.rehab2.calls.CallReview.syntheticTest(applicationContext) }
                    runOnUiThread {
                        if(!isFinishing) {
                            text=result.fold({"TEST: $it SLIK — POROČILO V ČAKALNI VRSTI"},{"TEST NI USPEL: ${it.message?.take(100)}"})
                            isEnabled=true
                        }
                    }
                }.start()
            }
        })
        button("NOV ROČNI PREDLOG") {
            val input=EditText(this).apply { hint="Vprašanje ali nov razlog za pregled" }
            AlertDialog.Builder(this).setTitle("Vir: skrbnik").setView(input).setPositiveButton("SHRANI OSNUTEK") { _,_->
                runCatching { require(input.text.isNotBlank());DevelopmentDrafts.propose(this,owner,input.text.toString(),"","Ročni predlog skrbnika","",LiveTestSession.sessionId,LiveTestSession.elapsedMs());render() }.onFailure { toast("Vnesite razlog.") }
            }.setNegativeButton("NAZAJ",null).show()
        }
        val rows=runCatching { DevelopmentDrafts.rows(this,owner) }.getOrElse { toast("Dnevnik ni berljiv; nič ni prepisano.");emptyList() }
        for(row in rows.reversed())button("${row.optString("state")} • ${row.optString("labelSl").ifBlank { row.optString("question") }.take(100)}") { edit(row) }
        button("OBNOVI STANJE PRED ZADNJO POTRDITVIJO") {
            AlertDialog.Builder(this).setMessage("Obnovim prejšnje stanje predlogov in dodatkov? Slike in govor ostanejo shranjeni.").setPositiveButton("OBNOVI") { _,_->
                runCatching { DevelopmentDrafts.restore(this,owner);render() }.onFailure { toast("Ni berljive obnovitvene kopije.") }
            }.setNegativeButton("NAZAJ",null).show()
        }
        button("NAZAJ") { finish() };setContentView(ScrollView(this).apply { addView(root) })
        SettingsGuide.install(this, SettingsGuideTopics.drafts)
    }
    private fun edit(original:JSONObject) {
        val row=JSONObject(original.toString());val form=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8) }
        if(row.optString("meaningSl").isNotBlank() || row.optString("placementSl").isNotBlank())form.addView(TextView(this).apply {
            text="AI-OSNUTEK — ni izvedeno\nKaj bi lahko izrazila: ${row.optString("meaningSl")}\nPredlog umestitve: ${row.optString("placementSl")}"
        })
        val fields=linkedMapOf("missing" to "Manjkajoči pojem", "reason" to "Razlog / nov dokaz", "nearest" to "Najbližji obstoječi ID in pot", "parent" to "Nadrejeni ID (prazno = druga glavna stran)", "motif" to "Slikovni motiv", "labelSl" to "Napis SL", "speechSl" to "Govor SL", "labelUk" to "Napis UK", "speechUk" to "Govor UK")
        val edits=fields.mapValues { (key,label)->EditText(this).apply { hint=label;setText(row.optString(key));form.addView(this) } }
        form.addView(TextView(this).apply { text="NEPOTRJENO: ${row.optString("question")}\nSeja ${row.optString("session")}, ${row.optLong("elapsedMs")} ms\nGovorec neznan, razumevanje ni potrjeno." })
        DevelopmentDrafts.image(this,owner,row.getString("id"))?.let { file->form.addView(ImageView(this).apply { setImageURI(android.net.Uri.fromFile(file));adjustViewBounds=true;maxHeight=240 }) }
        fun save(approve:Boolean=false){edits.forEach { (key,input)->row.put(key,input.text.toString().trim()) };DevelopmentDrafts.save(this,owner,row,approve)}
        form.addView(Button(this).apply { text="IZBERI ZASEBNO SLIKO";setOnClickListener { runCatching { save();selected=row.getString("id");picker.launch("image/*") }.onFailure { toast(it.message?:"Napaka") } } })
        form.addView(Button(this).apply { text="ZAVRNI / UMAKNI DODATEK";setOnClickListener { runCatching { row.put("state","rejected");save();render();toast("Označeno kot zavrnjeno. Zaprite urejanje.") }.onFailure { toast(it.message?:"Napaka") } } })
        val dialog=AlertDialog.Builder(this).setTitle("Skrbniški pregled").setView(ScrollView(this).apply { addView(form) })
            .setPositiveButton("POTRDI DODATEK",null).setNeutralButton("SHRANI OSNUTEK",null).setNegativeButton("NAZAJ",null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                runCatching { save(true) }.onSuccess { dialog.dismiss();render();toast("Potrjeno samo v tem profilu. Preverite lokalni govor z dotikom.") }.onFailure { toast(it.message?:"Potrditev ni uspela.") }
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                runCatching { if(row.optString("state")=="approved")row.put("state","pending");save() }.onSuccess { dialog.dismiss();render() }.onFailure { toast(it.message?:"Napaka") }
            }
        };dialog.show()
    }
    private fun toast(value:String)=Toast.makeText(this,value,Toast.LENGTH_LONG).show()
    override fun onSaveInstanceState(out:Bundle){out.putString("owner",owner);out.putString("selected",selected);super.onSaveInstanceState(out)}
}
