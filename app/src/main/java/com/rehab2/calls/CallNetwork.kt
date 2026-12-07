package com.rehab2.calls

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.rehab2.aac.LiveBackend
import org.json.JSONObject

object CallNetwork {
    data class Active(val id:String,val contact:String,val name:String,val caller:String,val role:String,val patient:String)
    @Volatile var active:Active?=null
    fun peer(c:Context)=c.getSharedPreferences("call_role",Context.MODE_PRIVATE).getBoolean("peer",false)
    fun enabled(c:Context)=peer(c)||c.getSharedPreferences("aac_calls_v1_${CallContactStore.patient(c)}",Context.MODE_PRIVATE).getBoolean("enabled",false)
    fun enable(c:Context,value:Boolean){c.getSharedPreferences("aac_calls_v1_${CallContactStore.patient(c)}",Context.MODE_PRIVATE).edit().putBoolean("enabled",value).commit()}
    fun key(c:Context,contact:CallContactStore.Contact)=CallContactStore.patient(c)+"_"+CallContactStore.identity(contact.iconId)
    fun request(c:Context,action:String,body:JSONObject=JSONObject())=LiveBackend.request(c,"/v1/calls/$action",body,track=false)
    fun configure(c:Context,contact:CallContactStore.Contact)=request(c,"configure",JSONObject().put("contact",key(c,contact)).put("outgoing",contact.outgoing).put("incoming",contact.incoming))
    fun mediaPermissions(a:Activity):Boolean {
        val s=CallContactStore.settings(a)
        val needed=mutableListOf<String>()
        if(s.microphone)needed.add(android.Manifest.permission.RECORD_AUDIO)
        if(s.camera)needed.add(android.Manifest.permission.CAMERA)
        val missing=needed.filter { ContextCompat.checkSelfPermission(a,it)!=PackageManager.PERMISSION_GRANTED }
        if(missing.isEmpty())return true
        ActivityCompat.requestPermissions(a,missing.toTypedArray(),854);return false
    }
    fun begin(a:Activity,call:Active){active=call;a.startActivity(Intent(a,if(peer(a)) com.rehab2.CallPhoneActivity::class.java else com.rehab2.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))}
    fun stop(c:Context){val v=active;active=null;if(v!=null)Thread { runCatching { request(c.applicationContext,"end",JSONObject().put("id",v.id).put("contact",v.contact)) } }.start()}
}
