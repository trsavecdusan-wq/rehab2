package com.rehab2.calls

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.widget.Button
import android.widget.LinearLayout
import com.rehab2.CallPairActivity
import com.rehab2.CallPhoneActivity
import com.rehab2.MainActivity
import com.rehab2.settings.L10n
import java.io.File

object RoleEntry {
    private const val KEY="installation_role_v1"
    private fun prefs(c:Context)=c.getSharedPreferences("call_role",Context.MODE_PRIVATE)
    fun bound(c:Context)=c.noBackupFilesDir.listFiles()?.any { it.name.startsWith("live-backend.json") }!=false ||
        com.rehab2.aac.LiveBackend.url(c).isNotBlank()

    @Synchronized fun role(c:Context):RolePolicy.Role {
        val p=prefs(c)
        if(CallNetwork.peer(c))return RolePolicy.Role.CONTACT
        val state=p.getString(KEY,null)
        if(state!=null)return RolePolicy.resolve(false,state,false,true)
        val info=c.packageManager.getPackageInfo(c.packageName,0)
        val legacy=p.contains("peer") || c.getSharedPreferences("call_install_handoff",Context.MODE_PRIVATE).contains("eligible") ||
            File(c.noBackupFilesDir,"aac-patients").exists() || bound(c)
        val result=RolePolicy.resolve(false,null,info.firstInstallTime==info.lastUpdateTime,legacy)
        check(p.edit().putString(KEY,if(result==RolePolicy.Role.CHOOSE)"choose" else "patient").commit())
        return result
    }

    /** Explicit selection precedes patient module initialization and any invitation claim. */
    fun route(a:Activity):Boolean {
        when(role(a)) {
            RolePolicy.Role.CONTACT -> {
                a.startActivity(Intent(a,CallPhoneActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                a.finish()
            }
            RolePolicy.Role.PATIENT -> return false
            RolePolicy.Role.CONTACT_SETUP -> {
                if(a is CallPairActivity)return false
                a.startActivity(Intent(a,CallPairActivity::class.java));a.finish()
            }
            RolePolicy.Role.CHOOSE -> {
                val root=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;gravity=android.view.Gravity.CENTER;setPadding(32,32,32,32)}
                fun choice(key:String, patient:Boolean){
                    root.addView(Button(a).apply {
                        text=L10n.uiText(a,"workspace.role."+key);textSize=23f;minHeight=180
                        setOnClickListener {
                            if(role(a)!=RolePolicy.Role.CHOOSE || bound(a))return@setOnClickListener
                            if(!prefs(a).edit().putString(KEY,if(patient)"patient" else "contact_setup").commit())return@setOnClickListener
                            val next=if(patient)Intent(a,MainActivity::class.java) else Intent(a,CallPairActivity::class.java)
                                .setData(if(a is CallPairActivity)a.intent.data else null)
                            // Recreate even for singleTask. Never trust externally supplied extras.
                            a.finish()
                            a.startActivity(next)
                        }
                    },LinearLayout.LayoutParams(-1,-2))
                }
                choice("patient",true);choice("contact",false)
                a.setContentView(root)
            }
        }
        return true
    }
}
