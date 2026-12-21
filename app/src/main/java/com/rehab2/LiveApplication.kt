package com.rehab2
import android.app.Application
import com.rehab2.aac.LiveCapture
class LiveApplication : Application() {
    private var baseInitialized=false
    private var optionalInitialized=false
    private var optionalAttempted=false
    fun optionalModulesActive()=optionalAttempted
    override fun onCreate() {
        super.onCreate()
        com.rehab2.recovery.StartupRecovery.install(this)
        if(com.rehab2.recovery.StartupRecovery.needed(this))return
        initializeModules()
    }
    fun initializeModules() {
        val guard=com.rehab2.recovery.StartupRecovery
        if(!baseInitialized) {
            guard.begin("localization");com.rehab2.settings.L10n.init(this)
            com.rehab2.calls.CallOrientation.initialize(this)
            guard.begin("communicator");PowerRecovery.initialize(this)
            baseInitialized=true
        }
        if(!guard.isolated(this)){
            when(com.rehab2.calls.RoleEntry.role(this)){
                com.rehab2.calls.RolePolicy.Role.CHOOSE,com.rehab2.calls.RolePolicy.Role.CONTACT_SETUP -> {guard.endApplication();return}
                else -> Unit
            }
        }
        if(!optionalInitialized&&!guard.isolated(this)) {
            optionalAttempted=true
            guard.begin("calls");com.rehab2.calls.CallInstallHandoff.initialize(this);com.rehab2.calls.CallPush.initialize(this)
            if(!com.rehab2.calls.CallNetwork.peer(this)){guard.begin("monitor");LiveCapture.initialize(this);com.rehab2.aac.LiveReporting.initialize(this)}
            optionalInitialized=true
        }
        guard.endApplication()
    }
}
