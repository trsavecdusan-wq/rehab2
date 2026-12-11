package com.rehab2
import android.app.Application
import com.rehab2.aac.LiveCapture
class LiveApplication : Application() {
    override fun onCreate() { super.onCreate(); com.rehab2.settings.L10n.init(this); com.rehab2.calls.CallOrientation.initialize(this); com.rehab2.calls.CallInstallHandoff.initialize(this); com.rehab2.calls.CallPush.initialize(this); PowerRecovery.initialize(this); LiveCapture.initialize(this); com.rehab2.aac.LiveReporting.initialize(this) }
}
