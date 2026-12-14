package com.rehab2.settings

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatActivity

/** Local UI resources use the selected UI locale, never the active call's speech locale.
 * Does not change the device locale, patient profile, or force recreation of PIN-gated screens.
 */
open class LocalizedActivity : AppCompatActivity() {
    override fun onContentChanged() {
        super.onContentChanged()
        com.rehab2.aac.PatientHelp.installModuleBar(this)
    }
    override fun onDestroy() {
        com.rehab2.aac.PatientHelp.close(this)
        super.onDestroy()
    }
    override fun onStop() {
        com.rehab2.aac.PatientHelp.close(this)
        super.onStop()
    }
    override fun attachBaseContext(base:Context) {
        if(javaClass.name in setOf("com.rehab2.MainActivity","com.rehab2.CallPhoneActivity"))com.rehab2.recovery.StartupRecovery.begin("communicator")
        if(com.rehab2.recovery.StartupRecovery.needed(base)) { super.attachBaseContext(base);return }
        val configuration=Configuration(base.resources.configuration)
        configuration.setLocale(L10n.locale(L10n.ui(base)))
        super.attachBaseContext(base.createConfigurationContext(configuration))
    }
}
