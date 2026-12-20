package com.rehab2.workspace

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat

/** Only a generic alert, never a patient name or request body on the lock screen. */
internal class WardAlert(private val context: Context) {
    private val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val channel="rehab_ward_request_v1"
    private var offered=""
    fun offer(id: String, label: String) {
        if (id==offered) return
        if (Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        if (Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(
            NotificationChannel(channel,label,NotificationManager.IMPORTANCE_HIGH))
        val open=android.app.PendingIntent.getActivity(context,4601,
            android.content.Intent(context,WorkspaceActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        val notice=NotificationCompat.Builder(context,channel)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentIntent(open).setAutoCancel(true).setContentTitle(label).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setTimeoutAfter(30000L).build()
        runCatching { manager.notify(channel,1,notice) }.onSuccess { offered=id }
    }
    fun clear(){ manager.cancel(channel,1);offered="" }
}
