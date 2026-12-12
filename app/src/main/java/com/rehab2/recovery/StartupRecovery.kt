package com.rehab2.recovery

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.rehab2.BuildConfig
import com.rehab2.RecoveryActivity

/** Separate device-local startup ledger; never opens a patient store or records exception text. */
object StartupRecovery {
    private const val PREFS = "startup_recovery_946"
    @Volatile private var watching = false
    @Volatile private var module = "unknown"
    @Volatile private var installed = false
    private var healthyTicket = 0
    private fun prefs(c:Context)=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
    fun needed(c:Context):Boolean=runCatching {
        val p=prefs(c)
        StartupFailurePolicy.recover(p.getLong("version",0),BuildConfig.VERSION_CODE.toLong(),p.getInt("failures",0))
    }.getOrDefault(true)
    fun isolated(c:Context):Boolean=runCatching { prefs(c).getBoolean("optional_isolated",false) }.getOrDefault(true)
    fun install(c:Context) {
        if(installed)return
        installed=true
        val previous=Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread,error ->
            if(watching && thread===Looper.getMainLooper().thread)runCatching {
                val p=prefs(c)
                var cause=error
                repeat(8){ cause.cause?.takeIf{it!==cause}?.let{cause=it} }
                val modules=cause.stackTrace.map{StartupFailurePolicy.module(it.className)}
                val identified=if("calls" in modules)"calls" else modules.firstOrNull{it!="unknown"}?:module
                p.edit().putLong("version",BuildConfig.VERSION_CODE.toLong())
                    .putInt("failures",StartupFailurePolicy.next(p.getLong("version",0),BuildConfig.VERSION_CODE.toLong(),p.getInt("failures",0)))
                    .putLong("at",System.currentTimeMillis()).putString("module",identified)
                    .putString("error",cause.javaClass.simpleName.filter{it.isLetterOrDigit()||it=='_'}.take(80)).commit()
            }
            // Preserve Android's original crash reporting/termination. Never restart from a handler.
            if(previous!=null)previous.uncaughtException(thread,error)
            else { android.os.Process.killProcess(android.os.Process.myPid()); kotlin.system.exitProcess(10) }
        }
    }
    fun begin(stage:String) { healthyTicket++;module=stage;watching=true }
    fun endApplication() { watching=false }
    fun suspendWatch() { healthyTicket++;watching=false }
    fun healthy(a:Activity) {
        val ticket=++healthyTicket
        Handler(Looper.getMainLooper()).postDelayed({
            if(ticket==healthyTicket&&!a.isFinishing&&!a.isDestroyed) {
                watching=false
                runCatching { prefs(a).edit().putLong("version",BuildConfig.VERSION_CODE.toLong()).putInt("failures",0).commit() }
            }
        },3000)
    }
    fun route(a:Activity):Boolean {
        if(!needed(a))return false
        suspendWatch()
        a.startActivity(Intent(a,RecoveryActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        a.finish();return true
    }
    /** Called only by RecoveryActivity after the existing caregiver PIN. Data/preferences stay intact. */
    fun retry(c:Context,isolateOptional:Boolean) {
        check(prefs(c).edit().putLong("version",BuildConfig.VERSION_CODE.toLong()).putInt("failures",0)
            .putBoolean("optional_isolated",isolateOptional).commit())
    }
    fun diagnostic(c:Context):String {
        val p=prefs(c)
        // Whitelisted fields only. No raw stack, UUID, contact, file path, token or speech text.
        val known=setOf("calls","monitor","localization","speech_or_aac","communicator","unknown")
        return org.json.JSONObject().put("schema","rehab-startup-1")
            .put("versionName",BuildConfig.VERSION_NAME).put("versionCode",BuildConfig.VERSION_CODE)
            .put("androidApi",Build.VERSION.SDK_INT).put("failedVersionCode",p.getLong("version",0))
            .put("consecutiveFailures",p.getInt("failures",0).coerceIn(0,StartupFailurePolicy.LIMIT))
            .put("lastFailureAtEpochMs",p.getLong("at",0))
            .put("module",p.getString("module","unknown").takeIf{it in known}?:"unknown")
            .put("exceptionType",p.getString("error","").orEmpty().filter{it.isLetterOrDigit()||it=='_'}.take(80))
            .put("optionalStartupIsolated",isolated(c)).toString(2)
    }
}
