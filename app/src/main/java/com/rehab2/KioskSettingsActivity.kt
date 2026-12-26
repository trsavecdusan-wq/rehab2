package com.rehab2

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** Non-exported; reached only through the existing caregiver PIN or the apps-page PIN. */
class KioskSettingsActivity:com.rehab2.settings.LocalizedActivity() {
    private fun userError(error:Throwable?)=com.rehab2.settings.L10n.userErrorForUi(this,error)

    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    override fun onCreate(state:Bundle?){super.onCreate(state)}
    override fun onResume(){super.onResume();render()}
    private fun render() {
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        fun text(s:String){root.addView(TextView(this).apply{text=s;textSize=18f})}
        fun button(s:String,action:()->Unit){root.addView(Button(this).apply{text=s;minHeight=72;setOnClickListener{runCatching(action).onFailure{Toast.makeText(context,userError(it),Toast.LENGTH_LONG).show()}}})}
        text(KioskPolicy.status(this))
        val ua=com.rehab2.settings.L10n.ui(this)=="uk"
        if(android.os.Build.VERSION.SDK_INT>=26)button(if(ua)"Кнопка повернення поверх програм" else "Tipka za vrnitev nad aplikacijami"){
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:$packageName")))
        }
        val owner=com.rehab2.aac.AacPatientImages.store(this).currentPatientId()
        if(com.rehab2.calls.GalleryExchange.available(this,owner))
            button(t("gallery.exchange.receive")){com.rehab2.calls.GalleryExchange.choose(this,owner)}
        text(t("screen.system.2c25864c0cd2"))
        val selected=KioskPolicy.packages(this).toMutableSet()
        val apps=packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
            .filter{it.activityInfo.packageName !in setOf(packageName,"com.android.settings")}.distinctBy{it.activityInfo.packageName}.sortedBy{it.loadLabel(packageManager).toString()}
        for(app in apps) {
            val pkg=app.activityInfo.packageName
            root.addView(CheckBox(this).apply {
                text=app.loadLabel(packageManager);isChecked=pkg in selected
                val icon=app.loadIcon(packageManager).apply{setBounds(0,0,72,72)};setCompoundDrawables(null,null,icon,null)
                setOnCheckedChangeListener{_,checked->if(checked)selected.add(pkg)else selected.remove(pkg)}
            })
        }
        button(t("screen.system.5f5545106eb9")) {
            if(KioskPolicy.enabled(this))KioskPolicy.manager(this).setLockTaskPackages(KioskPolicy.admin(this),(selected+packageName).toTypedArray())
            KioskPolicy.prefs(this).edit().putStringSet("apps",selected).apply();Toast.makeText(this,t("screen.system.bcd89aa07816"),Toast.LENGTH_SHORT).show()
        }
        button(t("screen.system.619751c973f5")) { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        text(t("screen.system.e305f8cb038a"))
        button(t("screen.system.2b227db43af7")) {
            startActivity(Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN,KioskPolicy.admin(this))
                .putExtra(android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,t("screen.system.d9a18e1c5f51")))
        }
        button(t("screen.system.3396f4ca3945")) {
            AlertDialog.Builder(this).setMessage(t("screen.system.83773de9295a"))
                .setNegativeButton(t("screen.system.0d434e303c42"),null).setPositiveButton(t("screen.system.270f66598375")){_,_->runCatching{KioskPolicy.enable(this)}.onFailure{Toast.makeText(this,userError(it),Toast.LENGTH_LONG).show()}}.show()
        }
        button(t("screen.system.b01e6d22b569")) {KioskPolicy.disable(this);render()}
        text(t("screen.system.4545597c5cf2"))
        button(t("screen.system.0d434e303c42")){finish()};setContentView(ScrollView(this).apply{addView(root)})
        SettingsGuide.install(this, SettingsGuideTopics.kiosk)
    }
}
