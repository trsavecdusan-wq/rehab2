package com.rehab2.patient

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import com.rehab2.LanaGridImportActivity
import com.rehab2.settings.L10n

/** Once per installation, not once per patient. No download happens without confirmation. */
object LanaIconOffer {
    fun showOnce(activity: Activity, remember:(AlertDialog)->Unit={}) {
        if(com.rehab2.calls.CallNetwork.active!=null)return
        if (activity.isFinishing || activity.isDestroyed) return
        val prefs = activity.getSharedPreferences("personal_package_offers",0)
        val key = "offered_" + LanaGridImportActivity.HASHES[0]
        if (prefs.getBoolean(key,false)) return
        if (!prefs.edit().putBoolean(key,true).commit()) return
        AlertDialog.Builder(activity).setTitle(L10n.uiText(activity,"screen.personalOffer.title"))
            .setMessage(L10n.uiText(activity,"screen.personalOffer.message"))
            .setPositiveButton(L10n.uiText(activity,"screen.personalOffer.title")) { _, _ ->
                activity.startActivity(Intent(activity,LanaGridImportActivity::class.java).putExtra("offerLana",true))
            }.setNegativeButton(L10n.uiText(activity,"screen.callUpdate.later"),null).show().also(remember)
    }
}
