package com.rehab2

import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import java.io.File

class PersonalIconDisplayActivity : com.rehab2.settings.LocalizedActivity() {
    private fun userError(error:Throwable?)=com.rehab2.settings.L10n.userErrorForUi(this,error)

    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    private lateinit var patient: String
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private var busy=false
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        patient=state?.getString("patient") ?: AacPatientImages.store(this).currentPatientId()
        content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(24,16,24,24) }
        setContentView(ScrollView(this).apply { addView(content) })
        text(t("screen.patient.3fd9d04562c2"),24f)
        val data=org.json.JSONObject(String(AacPatientImages.profiles(this).profileFor(patient),Charsets.UTF_8))
        text("${data.optString("firstName")} ${data.optString("lastName")}\nUUID: $patient")
        status=text(t("screen.patient.e238b9f14cb2"))
        val hidden=CheckBox(this).apply { text=t("screen.patient.725339e95ca1");isChecked=AacIconPresentation.hidden(this@PersonalIconDisplayActivity);minHeight=64 }
        val light=CheckBox(this).apply { text=t("screen.patient.909d881afd21");isChecked=AacIconPresentation.light(this@PersonalIconDisplayActivity);minHeight=64 }
        content.addView(hidden);content.addView(light)
        val urgent=CheckBox(this).apply { text=t("graphics.urgentBar");isChecked=AacIconPresentation.urgentBar(this@PersonalIconDisplayActivity);minHeight=64 }
        content.addView(urgent)
        urgent.setOnCheckedChangeListener{_,visible->
            runCatching{AacIconPresentation.saveUrgentBar(this,patient,visible)}.fold(
                {status.text=t("screen.patient.da21477af1eb")},{status.text=userError(it)})
        }
        val save={ runCatching { AacIconPresentation.save(this,patient,hidden.isChecked,light.isChecked) }.fold({status.text=t("screen.patient.da21477af1eb")},{status.text=userError(it)}) }
        hidden.setOnCheckedChangeListener { _,_->save() };light.setOnCheckedChangeListener { _,_->save() }
        button(t("screen.patient.e0f14e01f207")) { if(!busy) backups() }
        button(t("screen.patient.92fefaf652f4")) { if(!busy) gridBackups() }
        button(t("graphics.title")) { if(!busy) startActivity(Intent(this,GraphicStyleSettingsActivity::class.java)) }
        button(t("screen.patient.1baf330253cc")) { openMain() }
        button(t("screen.patient.0d434e303c42")) { if(!busy)finish() }
    }
    private fun gridBackups() {
        runCatching {
            val store=AacPatientImages.store(this);val ids=store.gridBackups(patient)
            if(ids.isEmpty()){status.text=t("screen.patient.efd07ee41798");return}
            val labels=ids.map{com.rehab2.settings.L10n.date(store.imageBackupTime(patient,it), com.rehab2.settings.L10n.ui(this))+" · "+it.take(8)}
            AlertDialog.Builder(this).setTitle(t("screen.patient.c7119e187a82")).setItems(labels.toTypedArray()){_,which->
                AlertDialog.Builder(this).setTitle(t("screen.patient.92fefaf652f4"))
                    .setMessage(t("screen.patient.418364a17f06", "p0" to (patient).toString()))
                    .setNegativeButton(t("screen.patient.1db7c8594cf6"),null).setPositiveButton(t("screen.patient.1f3b7c5fda89")){_,_->
                        runCatching{store.restoreGrid(patient,ids[which])}.fold({status.text=t("screen.patient.efd520259c7f")},{status.text=t("screen.patient.79370362418b", "p0" to userError(it))})
                    }.show()
            }.setNegativeButton(t("screen.patient.245fb6f29e34"),null).show()
        }.onFailure{status.text=t("screen.patient.79370362418b", "p0" to userError(it))}
    }
    private fun backups() {
        runCatching {
            check(patient==AacPatientImages.store(this).currentPatientId()) { throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("screen.patient.2d3d0b26c128")) }
            val store=AacPatientImages.store(this);val ids=store.imageBackups(patient)
            if(ids.isEmpty()){status.text=t("screen.patient.e9c02dc607da");return}
            val labels=ids.map { com.rehab2.settings.L10n.date(store.imageBackupTime(patient,it), com.rehab2.settings.L10n.ui(this))+" · "+it.take(8) }
            AlertDialog.Builder(this).setTitle(t("screen.patient.345652d6f0cb")).setItems(labels.toTypedArray()){_,which->preview(ids[which])}.setNegativeButton(t("screen.patient.245fb6f29e34"),null).show()
        }.onFailure { status.text=t("screen.patient.79370362418b", "p0" to userError(it)) }
    }
    private fun preview(backup: String) {
        runCatching {
            val store=AacPatientImages.store(this);val before=store.imageBackupBindings(patient,backup);val current=store.imageBindings(patient)
            val catalog=AacHomeLayout.catalog(this,AacEditorStorage.loadItems(this)).associateBy { it.id }
            val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(20,10,20,10) }
            body.addView(TextView(this).apply { text=t("screen.patient.1ca0dee438f3", "p0" to (patient).toString()) })
            (before.keys+current.keys).sorted().filter { before[it]!=current[it] }.forEach { id ->
                body.addView(TextView(this).apply { text="${catalog[id]?.let { AacLocalizedTextResolver.resolveLabel(it, com.rehab2.settings.L10n.ui(this@PersonalIconDisplayActivity)) } ?: id} · $id";textSize=18f })
                val row=LinearLayout(this)
                listOf(current[id],before[id]).forEach { file ->
                    if(file!=null) row.addView(ImageView(this).apply { scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(0xff35404b.toInt());setImageBitmap(BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=8})) },LinearLayout.LayoutParams(160,160))
                    else row.addView(TextView(this).apply { text=t("screen.patient.cdbd12f7f0ca") },LinearLayout.LayoutParams(160,160))
                }
                body.addView(row)
            }
            AlertDialog.Builder(this).setTitle(t("screen.patient.28ea12dca69c")).setView(ScrollView(this).apply{addView(body)})
                .setNegativeButton(t("screen.patient.b8d61bc006f4"),null).setPositiveButton(t("screen.patient.9e41276e5f6b")){_,_->restore(backup)}.show()
        }.onFailure { status.text=t("screen.patient.71d95a7cb249", "p0" to userError(it)) }
    }
    private fun restore(backup:String) {
        if(busy)return;busy=true;status.text=t("screen.patient.c5c59a9cfb86")
        val app=applicationContext
        Thread {
            val result=runCatching { AacPatientImages.store(app).restoreImages(patient,backup){file->
                val bitmap=BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=8});val ok=bitmap!=null;bitmap?.recycle();ok
            } }
            runOnUiThread { busy=false;if(!isDestroyed)result.fold({status.text=t("screen.patient.01cda4ac0210")},{status.text=t("screen.patient.79370362418b", "p0" to userError(it))}) }
        }.start()
    }
    private fun openMain(){if(!busy){startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK));finish()}}
    private fun text(value:String,size:Float=17f)=TextView(this).apply{text=value;textSize=size;setPadding(0,12,0,12);content.addView(this)}
    private fun button(label:String,action:()->Unit){content.addView(Button(this).apply{text=label;minHeight=64;setOnClickListener{action()}})}
    override fun onSaveInstanceState(out:Bundle){out.putString("patient",patient);super.onSaveInstanceState(out)}
}
