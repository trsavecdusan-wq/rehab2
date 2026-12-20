package com.rehab2.calls

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rehab2.aac.LiveBackend
import java.io.File

/** Optional clipboard handoff from the download page, only on an unconfigured new install. */
object CallInstallHandoff {
    private var initialized=false
    private var pendingFirstFocus=false
    private fun prefs(c:Context)=c.getSharedPreferences("call_install_handoff",Context.MODE_PRIVATE)
    fun initialize(c:Context) {
        // Application initializes before creating the profile; MainActivity calls
        // this again. Do not consume the first-focus opportunity a second time.
        if(initialized)return
        initialized=true
        val p=prefs(c)
        // Consume eligibility at the first launch, not when a future clipboard happens
        // to contain an invitation. Older builds persisted eligible=true indefinitely.
        pendingFirstFocus=!p.contains("eligible") && !File(c.noBackupFilesDir,"aac-patients").exists() && LiveBackend.url(c).isBlank() && !CallNetwork.peer(c)
        p.edit().putBoolean("eligible",false).commit()
    }
    fun offer(a:Activity) {
        val p=prefs(a)
        if(!pendingFirstFocus)return
        pendingFirstFocus=false
        if(p.getBoolean("offered",false)||LiveBackend.url(a).isNotBlank()||CallNetwork.peer(a))return
        val cm=a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val raw=runCatching { cm.primaryClip?.getItemAt(0)?.text?.toString() }.getOrNull()?:return
        val code=code(raw)?:return
        p.edit().putBoolean("offered",true).apply()
        a.startActivity(Intent(a,com.rehab2.CallPairActivity::class.java).setData(Uri.parse("novarehab://pair?invite=$code")))
    }
    fun code(raw:String):String? {
        if(raw.length>300)return null
        val uri=runCatching { Uri.parse(raw) }.getOrNull()?:return null
        if(uri.userInfo!=null || uri.port != -1 || uri.isOpaque)return null
        val value=when {
            uri.scheme=="novarehab" && uri.host=="pair" && uri.path.isNullOrEmpty() && uri.fragment==null && uri.queryParameterNames==setOf("invite") && uri.getQueryParameters("invite").size==1 -> uri.getQueryParameter("invite")
            uri.scheme=="https" && uri.host=="novarehab-backend.onrender.com" && uri.path=="/call" && (uri.encodedQuery==null || uri.encodedQuery?.matches(Regex("lang=[a-zA-Z0-9-]{2,20}"))==true) -> uri.fragment
            else -> null
        }
        return value?.takeIf { it.matches(Regex("[a-f0-9]{64}\\.[a-f0-9]{48}")) }
    }
    fun completed(c:Context,inviteCode:String) {
        prefs(c).edit().putBoolean("eligible",false).putBoolean("offered",true).apply()
        val cm=c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        runCatching { if(code(cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty())==inviteCode)cm.setPrimaryClip(android.content.ClipData.newPlainText("NovaRehab","")) }
    }
}
