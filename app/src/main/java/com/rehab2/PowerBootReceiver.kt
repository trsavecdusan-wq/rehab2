package com.rehab2
class PowerBootReceiver:android.content.BroadcastReceiver() {
    override fun onReceive(c:android.content.Context,intent:android.content.Intent){PowerRecovery.receive(c,intent)}
}
