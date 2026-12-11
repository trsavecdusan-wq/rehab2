package com.rehab2.settings

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatActivity

/** Local UI resources use the selected UI locale, never the active call's speech locale.
 * Does not change the device locale, patient profile, or force recreation of PIN-gated screens.
 */
open class LocalizedActivity : AppCompatActivity() {
    override fun attachBaseContext(base:Context) {
        val configuration=Configuration(base.resources.configuration)
        configuration.setLocale(L10n.locale(L10n.ui(base)))
        super.attachBaseContext(base.createConfigurationContext(configuration))
    }
}
