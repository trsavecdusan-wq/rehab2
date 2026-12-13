package com.rehab2

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.*
import com.rehab2.recovery.StartupRecovery
import com.rehab2.settings.L10n
import com.rehab2.ui.RehabDesign

/** Native, non-exported emergency screen. Does not initialize the patient, calls, capture or speech. */
class RecoveryActivity:Activity() {
    private lateinit var body:LinearLayout
    private var pinFailures=0
    private var pinRetryAt=0L
    private fun t(key:String):String=runCatching {
        L10n.init(this)
        val language=L10n.recoveryLanguage(this)
        L10n.text("recovery.$key",language)
    }.getOrDefault("REHAB · recovery.$key") // Last-resort diagnostic code if even the shipped language pack is damaged.
    override fun onCreate(state:Bundle?) {
        super.onCreate(state);StartupRecovery.suspendWatch()
        val padding=RehabDesign.dp(this,16)
        body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(padding,padding,padding,padding);setBackgroundColor(RehabDesign.background)}
        setContentView(ScrollView(this).apply{addView(body)})
        text(t("title"),heading=true);text("REHAB ${BuildConfig.VERSION_NAME} / ${BuildConfig.VERSION_CODE}")
        text(t("explanation"));text(diagnostic(),technical=true)
        button(t("export")) { safe { startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{
            addCategory(Intent.CATEGORY_OPENABLE);type="application/json";putExtra(Intent.EXTRA_TITLE,"rehab-startup-diagnostic.json")
        },946) } }
        button(t("update")) { pin { safe { startActivity(Intent(this,BackupSettingsActivity::class.java)) } } }
        button(t("settings")) { pin { safe {
            val owner=com.rehab2.aac.AacPatientImages.store(this).currentPatientId()
            SettingsCenterActivity.openAfterPin(this,owner)
        } } }
        button(t("retry")) { pin { retry(false) } }
        button(t("isolate")) { pin { AlertDialog.Builder(this).setMessage(t("isolateHelp"))
            .setPositiveButton(t("confirm")){_,_->retry(true)}.setNegativeButton(t("cancel"),null).show() } }
        text(t("limits"))
        button(t("exit")) { if(KioskPolicy.enabled(this)||KioskPolicy.home(this))message(t("kiosk")) else finish() }
    }
    private fun diagnostic()=runCatching{StartupRecovery.diagnostic(this)}.getOrDefault("{\"schema\":\"rehab-startup-1\",\"error\":\"LEDGER_UNAVAILABLE\"}")
    private fun text(value:String,heading:Boolean=false,technical:Boolean=false){body.addView(TextView(this).apply{
        text=value;textSize=if(heading)22f else if(technical)14f else 16f;setTextIsSelectable(true)
        RehabDesign.text(this,heading)
        if(technical)typeface=android.graphics.Typeface.MONOSPACE
        val gap=RehabDesign.dp(context,8);setPadding(0,gap,0,gap)
    })}
    private fun button(value:String,action:()->Unit){body.addView(Button(this).apply{text=value;RehabDesign.button(this);setOnClickListener{action()}})}
    private fun message(value:String)=Toast.makeText(this,value,Toast.LENGTH_LONG).show()
    private fun safe(action:()->Unit){try{action()}catch(_:Exception){StartupRecovery.suspendWatch();message(t("unavailable"))}}
    private fun pin(action:()->Unit) {
        if(android.os.SystemClock.elapsedRealtime()<pinRetryAt){message(t("wait"));return}
        val input=EditText(this).apply{inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD;setSingleLine()}
        val dialog=AlertDialog.Builder(this).setTitle(R.string.admin_pin_title).setView(input)
            .setPositiveButton(android.R.string.ok,null).setNegativeButton(t("cancel"),null).create()
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            val expected=runCatching{getSharedPreferences("rehab2_prefs",MODE_PRIVATE).getString("admin_pin","0416")?.trim()?.ifBlank{"0416"}}.getOrNull()
            if(expected!=null&&input.text.toString()==expected){input.text.clear();dialog.dismiss();pinFailures=0;action()}
            else {input.text.clear();pinFailures++;if(pinFailures>=3){pinRetryAt=android.os.SystemClock.elapsedRealtime()+30000;dialog.dismiss()};message(getString(R.string.wrong_pin))}
        }};dialog.show()
    }
    private fun retry(isolate:Boolean)=safe {
        if(isolate&&(application as LiveApplication).optionalModulesActive()){message(t("isolateUnavailable"));return@safe}
        StartupRecovery.retry(this,isolate)
        (application as LiveApplication).initializeModules()
        startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
    @Deprecated("Android back compatibility") override fun onBackPressed(){if(KioskPolicy.enabled(this)||KioskPolicy.home(this))message(t("kiosk")) else super.onBackPressed()}
    @Deprecated("Document result compatibility") override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(request==946&&result==RESULT_OK)data?.data?.let{uri->safe{contentResolver.openOutputStream(uri,"wt")!!.use{it.write(diagnostic().toByteArray(Charsets.UTF_8))};message(t("saved"))}}
    }
}
