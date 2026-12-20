package com.rehab2.calls

import android.app.*
import android.content.*
import android.os.Build
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import org.json.JSONObject

/** Push wakes only the ringing UI. It never grants access or starts capture. */
object CallPush {
    private val surface=IncomingSurface { android.os.SystemClock.elapsedRealtime() }
    private fun ignored(c:Context,id:String):Boolean {
        val prefs=c.getSharedPreferences("call_push",Context.MODE_PRIVATE)
        val remaining=prefs.getLong("ignoredUntil",0)-System.currentTimeMillis()
        return prefs.getString("ignored","")==id && remaining in 1L..120000L
    }
    fun mayOpen(c:Context,id:String)=CallNetwork.active==null && surface.eligible(id) && !ignored(c,id)
    // A canceled notification alone does not stop the separate full-screen ringtone.
    private val main=android.os.Handler(android.os.Looper.getMainLooper())
    private var screen=java.lang.ref.WeakReference<com.rehab2.CallIncomingActivity>(null)
    fun watch(a:com.rehab2.CallIncomingActivity,id:String):Boolean {
        if(!mayOpen(a,id))return false
        val current=java.lang.ref.WeakReference(a)
        if(!surface.show(id,current){runCatching{NotificationManagerCompat.from(a).cancel(id.hashCode())}})return false
        screen=current
        return true
    }
    fun unwatch(a:com.rehab2.CallIncomingActivity){
        if(screen.get()===a){surface.leave(screen);screen.clear()}
    }
    const val CHANNEL="novarehab_incoming_calls"
    fun initialize(c:Context){
        if(Build.VERSION.SDK_INT>=26){
            val channel=NotificationChannel(CHANNEL,com.rehab2.settings.L10n.uiText(c,"call.incomingChannel"),NotificationManager.IMPORTANCE_HIGH)
            channel.setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE),android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build())
            channel.enableVibration(true)
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    fun register(c:Context){
        val app=c.applicationContext
        if(!CallBackendAccess.ready(app))return
        if(CallNetwork.enabled(app))CallPushWork.history(app)
        if(!CallNetwork.enabled(app)||FirebaseApp.getApps(app).isEmpty())return
        CallPushWork.schedule(app,"register")
    }
    fun setup(a:Activity){
        if(!CallBackendAccess.ready(a)){android.widget.Toast.makeText(a,com.rehab2.settings.L10n.uiText(a,"call.backendUnavailable"),android.widget.Toast.LENGTH_LONG).show();return}
        initialize(a)
        if(FirebaseApp.getApps(a).isEmpty()){android.widget.Toast.makeText(a,com.rehab2.settings.L10n.uiText(a,"call.notificationsMissing"),android.widget.Toast.LENGTH_LONG).show();return}
        if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            a.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),858)
        if(Build.VERSION.SDK_INT>=34&&!a.getSystemService(NotificationManager::class.java).canUseFullScreenIntent())
            a.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+a.packageName)))
        register(a)
    }
    fun cancel(c:Context,id:String){
        surface.stop(id){
            c.getSharedPreferences("call_push",Context.MODE_PRIVATE).edit().putString("ignored",id)
                .putLong("ignoredUntil",System.currentTimeMillis()+120000).apply()
            runCatching{NotificationManagerCompat.from(c).cancel(id.hashCode())}
        }
        main.post{screen.get()?.dismissRemote(id)}
    }
    fun receive(c:Context,data:Map<String,String>){
        if(data["type"]!="novarehab_call")return
        CallDiagnostics.event(c,"PUSH_RECEIVED")
        val id=data["id"]?:return
        if(!id.matches(Regex("[a-f0-9]{48}")))return
        if(data["event"]=="end"){cancel(c,id);CallPushWork.schedule(c,"history",id);return}
        if(!mayOpen(c,id)){CallDiagnostics.event(c,"PUSH_ALREADY_PRESENTED");return}
        val remaining=(data["expires"]?.toLongOrNull()?:0)-System.currentTimeMillis()
        if(data["event"]!="ring"||remaining !in 1..60000||!CallNetwork.enabled(c)||!CallBackendAccess.ready(c)||CallNetwork.active!=null)return
        CallPushWork.schedule(c,"history",id)
        initialize(c)
        if(!NotificationManagerCompat.from(c).areNotificationsEnabled()){CallDiagnostics.event(c,"PUSH_NOTIFICATIONS_DISABLED");return}
        fun action(accept:Boolean)=PendingIntent.getActivity(c,(id+accept).hashCode(),Intent(c,com.rehab2.CallIncomingActivity::class.java)
            .setData(Uri.parse("novarehab://incoming/"+id+"/"+accept)).putExtra("callId",id).putExtra("accept",accept),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val decline=PendingIntent.getBroadcast(c,id.hashCode(),Intent(c,CallDeclineReceiver::class.java).setData(Uri.parse("novarehab://decline/"+id)).putExtra("callId",id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open=action(false)
        val notification=NotificationCompat.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(com.rehab2.settings.L10n.uiText(c,"call.incomingName","name" to CallIdentity.remote(c,data["contact"].orEmpty()))).setContentText(com.rehab2.settings.L10n.uiText(c,"call.acceptOrDecline"))
            .setCategory(NotificationCompat.CATEGORY_CALL).setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setContentIntent(open).setFullScreenIntent(open,true)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(Person.Builder().setName(CallIdentity.remote(c,data["contact"].orEmpty())).setImportant(true).build(),decline,action(true)))
            .setTimeoutAfter(remaining).setOnlyAlertOnce(true).build()
        notification.flags=notification.flags or Notification.FLAG_INSISTENT
        runCatching {
            val posted=surface.post(id){
                if(CallNetwork.active==null)NotificationManagerCompat.from(c).notify(id.hashCode(),notification)
            }
            if(posted && CallNetwork.active==null)CallDiagnostics.event(c,"PUSH_NOTIFICATION_POSTED")
        }
            .onFailure { CallDiagnostics.event(c,"PUSH_NOTIFICATION_FAILED") }
    }
}
class CallMessagingService:com.google.firebase.messaging.FirebaseMessagingService(){
    override fun onNewToken(token:String){CallPush.register(this);com.rehab2.workspace.WardWake.schedule(this,true)}
    override fun onMessageReceived(message:com.google.firebase.messaging.RemoteMessage){
        if(message.data["type"]=="novarehab_ward"){
            if(message.data["event"] in setOf("ward_refresh","ward_clear"))
                com.rehab2.workspace.WardWake.schedule(this,false)
            return
        }
        CallPush.receive(this,message.data)
    }
}
class CallDeclineReceiver:BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){
        val id=i.getStringExtra("callId")?:return;CallPush.cancel(c,id)
        CallPushWork.schedule(c,"decline",id)
    }
}
