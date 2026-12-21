package com.rehab2.update

import android.app.*
import android.content.*
import android.os.Build
import com.rehab2.MainActivity
import com.rehab2.settings.L10n

/** Package replacement starts the application process. Background UI is Android controlled. */
object UpdateReturn {
    private const val ID=12794
    private const val CHANNEL="rehab_updates"
    fun clear(c:Context) { (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(ID) }
    fun ready(c:Context) {
        val intent=Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if(Build.VERSION.SDK_INT<29) { runCatching { c.startActivity(intent) }; return }
        val nm=c.getSystemService(NotificationManager::class.java)?:return
        if(!nm.areNotificationsEnabled())return
        runCatching {
            val text=L10n.uiText(c,"workspace.ota.reopen")
            nm.createNotificationChannel(NotificationChannel(CHANNEL,"REHAB",NotificationManager.IMPORTANCE_DEFAULT))
            val action=PendingIntent.getActivity(c,ID,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            nm.notify(ID,Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("REHAB").setContentText(text).setContentIntent(action).setAutoCancel(true).build())
        }
    }
}
