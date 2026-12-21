package com.rehab2

import android.app.Activity
import android.content.*
import android.os.*
import android.provider.Settings
import android.util.Log

/** Process-wide power observation, without a continuously held wake lock. */
object PowerRecovery {
    private var registered=false
    private var app:Context?=null
    private val handler=Handler(Looper.getMainLooper())
    private val deadline=object:Runnable {
        override fun run() {
            val c=app?:return
            if(prefs(c).getBoolean("connected",true))return
            val settings=c.getSharedPreferences("rehab2_prefs",Context.MODE_PRIVATE)
            if(settings.getString("power_mode","ALWAYS_ON")=="ALWAYS_ON") {cancelSleep(c);return}
            val now=System.currentTimeMillis()
            val due=disconnectAt(c)+(settings.getInt("power_allowed_unplug_minutes",15).coerceAtLeast(0).toLong()+
                settings.getInt("power_warning_grace_minutes",5).coerceAtLeast(0))*60000L
            val bypass=settings.getLong("power_admin_bypass_until",0)
            if(now>=due && now>=bypass) {sleep(c);return}
            // Handler timeouts do not hold a wake lock. One timer serves the whole
            // process, including when a permitted external application is visible.
            handler.postDelayed(this,1000)
        }
    }
    private fun prefs(c:Context)=c.getSharedPreferences("power_recovery_852",Context.MODE_PRIVATE)
    private fun boot(c:Context)=if(Build.VERSION.SDK_INT>=24)Settings.Global.getInt(c.contentResolver,Settings.Global.BOOT_COUNT,-1)else -1
    fun record(c:Context,connected:Boolean) {
        val p=prefs(c)
        if(connected){if(!p.getBoolean("connected",true))p.edit().putBoolean("connected",true).remove("wall").remove("elapsed").apply()}
        else if(p.getBoolean("connected",true)||!p.contains("wall"))p.edit().putBoolean("connected",false)
            .putLong("wall",System.currentTimeMillis()).putLong("elapsed",SystemClock.elapsedRealtime()).putInt("boot",boot(c))
            .putBoolean("slept",false).apply()
        app=c.applicationContext
        handler.removeCallbacks(deadline)
        if(!connected)handler.post(deadline)
    }
    fun disconnectAt(c:Context):Long {
        val p=prefs(c);val now=System.currentTimeMillis();val elapsed=SystemClock.elapsedRealtime()
        val start=p.getLong("elapsed",elapsed)
        return if(p.getInt("boot",-2)==boot(c)&&elapsed>=start)now-(elapsed-start)
            else p.getLong("wall",now).coerceIn(now-86400000,now)
    }
    fun initialize(c:Context) {
        if(registered)return;registered=true
        val receiver=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){receive(context,intent)}}
        val filter=IntentFilter().apply{addAction(Intent.ACTION_POWER_CONNECTED);addAction(Intent.ACTION_POWER_DISCONNECTED);addAction(Intent.ACTION_BATTERY_CHANGED)}
        if(Build.VERSION.SDK_INT>=33)c.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") c.registerReceiver(receiver,filter)
    }
    fun receive(c:Context,intent:Intent) {
        when(intent.action) {
            Intent.ACTION_POWER_DISCONNECTED->record(c,false)
            Intent.ACTION_BATTERY_CHANGED->record(c,intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0)
            Intent.ACTION_POWER_CONNECTED->{
                val slept=prefs(c).getBoolean("slept",false)
                record(c,true)
                val power=c.getSystemService(Context.POWER_SERVICE) as PowerManager
                val charging=c.getSharedPreferences("rehab2_prefs",Context.MODE_PRIVATE).getBoolean("keep_screen_on_while_charging",true)
                val companion=com.rehab2.calls.CallNetwork.peer(c)
                val requested=PowerWakePolicy.shouldWake(power.isInteractive,companion,charging,slept,KioskPolicy.home(c),KioskPolicy.enabled(c))
                Log.i("NovaPower","connected interactive=${power.isInteractive} charging=$charging companion=$companion wake=$requested")
                if(requested)wake(c)
                prefs(c).edit().putBoolean("slept",false).apply()
            }
            Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED->{
                if(KioskPolicy.home(c)||KioskPolicy.enabled(c))launch(c)
                if(intent.action==Intent.ACTION_MY_PACKAGE_REPLACED)com.rehab2.update.UpdateReturn.ready(c)
            }
        }
    }
    @Suppress("DEPRECATION") private fun wake(c:Context) {
        runCatching {
            val power=c.getSystemService(Context.POWER_SERVICE) as PowerManager
            power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,"NovaRehab:power-return").acquire(3000)
            launch(c)
        }.onFailure{Log.w("NovaPower","Wake needs system permission: ${it.javaClass.simpleName}")}
    }
    private fun launch(c:Context) {
        runCatching { c.startActivity(Intent(c,MainActivity::class.java).putExtra("power_return",true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
            .onFailure{Log.w("NovaPower","Foreground return restricted: ${it.javaClass.simpleName}")}
    }
    fun sleep(a:Context) {
        val p=prefs(a);if(p.getBoolean("slept",false))return
        p.edit().putBoolean("slept",true).apply()
        // The fallback remains dim/allow-system-sleep; lockNow is used only when
        // the administrator capability was explicitly provisioned beforehand.
        val sleepMode=a.getSharedPreferences("rehab2_prefs",Context.MODE_PRIVATE).getString("power_mode","ALWAYS_ON")=="POWER_SLEEP"
        if(sleepMode && KioskPolicy.manager(a).isAdminActive(KioskPolicy.admin(a)))runCatching { KioskPolicy.manager(a).lockNow() }
    }
    fun cancelSleep(c:Context){val p=prefs(c);if(p.getBoolean("slept",false))p.edit().putBoolean("slept",false).apply()}
}
