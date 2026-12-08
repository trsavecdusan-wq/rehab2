package com.rehab2.calls

import android.app.Activity
import android.app.Application
import android.content.pm.ActivityInfo
import android.os.Bundle
import com.rehab2.CallPairActivity

/** Lock all companion screens, including shared diagnostics, without changing device settings. */
object CallOrientation {
    fun initialize(application: Application) {
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private fun apply(activity: Activity) {
                if (activity is CallPairActivity || CallNetwork.peer(activity)) {
                    if (activity.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                }
            }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = apply(activity)
            override fun onActivityResumed(activity: Activity) = apply(activity)
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
