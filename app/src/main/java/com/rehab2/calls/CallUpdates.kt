package com.rehab2.calls

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import com.rehab2.BackupSettingsActivity
import com.rehab2.update.GitHubUpdateClient
import com.rehab2.settings.L10n

/** Uses the existing stable OTA channel. Never downloads during a call or installs silently. */
object CallUpdates {
    private var checking = false
    fun check(a: Activity, manual: Boolean = false) {
        if (checking || CallNetwork.active != null || !CallNetwork.peer(a)) return
        val prefs = a.getSharedPreferences("call_updates", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("last_success", 0)
        if (!manual && now >= last && now - last < 6 * 60 * 60 * 1000L) return
        checking = true
        Thread {
            val result = runCatching { GitHubUpdateClient().fetchLatestRelease() }
            a.runOnUiThread {
                checking = false
                if (a.isFinishing || a.isDestroyed || CallNetwork.active != null ||
                    (a is androidx.lifecycle.LifecycleOwner && !a.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))) return@runOnUiThread
                if (result.isSuccess) prefs.edit().putLong("last_success", now).apply()
                val release = result.getOrNull()
                val installed = a.packageManager.getPackageInfo(a.packageName, 0).let {
                    if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong()
                }
                if (release?.versionCode != null && release.versionCode > installed && !release.apkUrl.isNullOrBlank()) {
                    AlertDialog.Builder(a).setTitle(L10n.uiText(a,"screen.callUpdate.title"))
                        .setMessage(L10n.uiText(a,"screen.callUpdate.message","version" to release.tagName))
                        .setPositiveButton(L10n.uiText(a,"screen.callUpdate.install")) { _, _ -> if(CallNetwork.active==null)open(a) }
                        .setNegativeButton(L10n.uiText(a,"screen.callUpdate.later"), null).show().also { (a as? com.rehab2.CallPhoneActivity)?.rememberPrompt(it) }
                } else if (manual) open(a)
            }
        }.start()
    }
    private fun open(a: Activity) {
        a.startActivity(Intent(a, BackupSettingsActivity::class.java).putExtra("check_call_update", true))
    }
}
