package com.rehab2

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.admin.DevicePolicyManager
import android.content.*
import android.os.Build

object KioskPolicy {
    private fun t(c:Context,key:String,vararg arguments:Pair<String,String>) = com.rehab2.settings.L10n.uiText(c,"screen.kiosk.$key",*arguments)
    private fun yesNo(c:Context,value:Boolean) = t(c,if(value)"yes" else "no")
    fun prefs(c:Context)=c.getSharedPreferences("kiosk_852",Context.MODE_PRIVATE)
    fun admin(c:Context)=ComponentName(c,NovaDeviceAdminReceiver::class.java)
    fun manager(c:Context)=c.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    fun owner(c:Context)=manager(c).isDeviceOwnerApp(c.packageName)
    fun enabled(c:Context)=prefs(c).getBoolean("enabled",false)
    fun packages(c:Context)=prefs(c).getStringSet("apps",emptySet()).orEmpty().toSet()
    fun home(c:Context):Boolean {
        val resolved=c.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0)
        return resolved?.activityInfo?.packageName==c.packageName
    }
    fun status(c:Context):String {
        val state=if(Build.VERSION.SDK_INT>=23)(c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).lockTaskModeState else 0
        return "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}\n"+
            t(c,"status","home" to yesNo(c,home(c)),"owner" to yesNo(c,owner(c)),"enabled" to yesNo(c,enabled(c)&&state==ActivityManager.LOCK_TASK_MODE_LOCKED))+"\n"+
            t(c,"requirements")
    }
    fun enable(a:Activity) {
        check(Build.VERSION.SDK_INT>=28&&owner(a)){throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("screen.kiosk.notProvisioned"))}
        val dpm=manager(a);val component=admin(a)
        // Keep system power controls. No notifications, overview or external settings.
        dpm.setLockTaskPackages(component,(packages(a)+a.packageName).toTypedArray())
        val externalBlock=if(Build.VERSION.SDK_INT>=30)DevicePolicyManager.LOCK_TASK_FEATURE_BLOCK_ACTIVITY_START_IN_TASK else 0
        dpm.setLockTaskFeatures(component,DevicePolicyManager.LOCK_TASK_FEATURE_HOME or DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS or externalBlock)
        dpm.addPersistentPreferredActivity(component,IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME);addCategory(Intent.CATEGORY_DEFAULT)
        },ComponentName(a,MainActivity::class.java))
        prefs(a).edit().putBoolean("enabled",true).apply()
        a.startActivity(Intent(a,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        a.finish()
    }
    fun enter(a:Activity) {
        if(enabled(a)&&owner(a)&&manager(a).isLockTaskPermitted(a.packageName))
            runCatching { a.startLockTask() }
    }
    fun disable(a:Activity) {
        // Called only after caregiver PIN. Leave device ownership intact for recovery.
        a.stopLockTask()
        if(owner(a)) {
            manager(a).setLockTaskPackages(admin(a),emptyArray())
            manager(a).clearPackagePersistentPreferredActivities(admin(a),a.packageName)
        }
        prefs(a).edit().putBoolean("enabled",false).apply()
    }
    fun launch(a:Activity,pkg:String) {
        check(pkg in packages(a))
        val intent=a.packageManager.getLaunchIntentForPackage(pkg)?:throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("screen.kiosk.missingApp"))
        if(enabled(a)) {
            check(Build.VERSION.SDK_INT>=28&&owner(a)&&manager(a).isLockTaskPermitted(pkg))
            a.startActivity(intent,ActivityOptions.makeBasic().setLockTaskEnabled(true).toBundle())
        }else a.startActivity(intent)
        com.rehab2.ui.ExternalReturn.show(a,pkg)
    }
}
