package com.rehab2

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** Non-exported; reached only through the existing caregiver PIN or the apps-page PIN. */
class KioskSettingsActivity:com.rehab2.settings.LocalizedActivity() {
    override fun onCreate(state:Bundle?){super.onCreate(state)}
    override fun onResume(){super.onResume();render()}
    private fun render() {
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        fun text(s:String){root.addView(TextView(this).apply{text=s;textSize=18f})}
        fun button(s:String,action:()->Unit){root.addView(Button(this).apply{text=s;minHeight=72;setOnClickListener{runCatching(action).onFailure{Toast.makeText(context,it.message,Toast.LENGTH_LONG).show()}}})}
        text(KioskPolicy.status(this))
        text("Izberite dovoljene aplikacije. NovaRehab ostane na prvi strani s 25 ikonami; programi so na ločeni strani. Seznam ne pomeni sistemske omejitve, dokler upravljani kiosk ni vključen.")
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
        button("SHRANI DOVOLJENE APLIKACIJE") {
            if(KioskPolicy.enabled(this))KioskPolicy.manager(this).setLockTaskPackages(KioskPolicy.admin(this),(selected+packageName).toTypedArray())
            KioskPolicy.prefs(this).edit().putStringSet("apps",selected).apply();Toast.makeText(this,"Seznam shranjen.",Toast.LENGTH_SHORT).show()
        }
        button("IZBERI NOVAREHAB KOT DOMAČO APLIKACIJO") { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        text("Nastavljivo spanje brez skrbniške pravice zaslon zatemni in prepusti izklop Androidu. Za zaklep ob točnem roku lahko ločeno omogočite samo pravico zaklepanja. To ne vključi kioska in ne briše podatkov. Varen PIN zaslona ostane veljaven.")
        button("OMOGOČI PRAVICO ZA SPANJE / ZAKLEP ZASLONA") {
            startActivity(Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN,KioskPolicy.admin(this))
                .putExtra(android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,"NovaRehab lahko zaklene zaslon po nastavljenem času brez napajanja. Podatkov ne briše."))
        }
        button("VKLJUČI UPRAVLJANI KIOSK") {
            AlertDialog.Builder(this).setMessage("Vključim sistemsko omejitev na shranjeni seznam? Izhod ostane prek SKRBNIK in vašega PIN-a. Na nepripravljeni napravi se dejanje zavrne; podatkov ne ponastavlja.")
                .setNegativeButton("NAZAJ",null).setPositiveButton("VKLJUČI"){_,_->runCatching{KioskPolicy.enable(this)}.onFailure{Toast.makeText(this,it.message,Toast.LENGTH_LONG).show()}}.show()
        }
        button("SKRBNIŠKI IZHOD IZ KIOSKA") {KioskPolicy.disable(this);render()}
        text("Popolnoma ugasnjene tablice običajen APK ne more prižgati. Podpora zagonu ob polnilcu je odvisna od modela. Varnega zaklepa po zagonu ne obidemo. Brez rootanja, sprememb zagona ali ponastavljanja.")
        button("NAZAJ"){finish()};setContentView(ScrollView(this).apply{addView(root)})
        SettingsGuide.install(this, SettingsGuideTopics.kiosk)
    }
}
