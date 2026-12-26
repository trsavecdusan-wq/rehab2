package com.rehab2.calls

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject

/**
 * Adds at most one more approved contact to the tablet's current call.
 * The page may name a contact, but only this class decides whether it is allowed.
 */
class CallGroup(private val activity:Activity,private val call:CallNetwork.Active,private val open:()->Boolean) {
    @Volatile private var guest:Pair<String,String>?=null
    private fun verify(){
        check(call.role=="patient" && open() && !CallNetwork.peer(activity) &&
            CallContactStore.patient(activity)==call.patient && enabled(activity,call.patient))
    }
    private fun allowed()=CallContactStore.contacts(activity,call.patient)
        .filter{it.outgoing}.associateBy{CallNetwork.key(activity,it)}.filterKeys{it!=call.contact}

    fun request(action:String,body:JSONObject,onCall:(okhttp3.Call)->Unit):JSONObject {
        verify()
        return when(action){
            "guestContacts"->contacts(onCall)
            "guestStart"->{
                val key=body.getString("contact").takeIf{it!=call.contact && it in allowed()}?:error("GUEST_NOT_ALLOWED")
                val result=CallNetwork.request(activity,"start",JSONObject().put("contact",key).put("join",call.id),onCall)
                val id=result.getString("id")
                require(id.matches(Regex("[a-f0-9]{48}")))
                guest=id to key
                JSONObject().put("id",id)
            }
            "poll","signal","end"->{
                val (id,key)=guest?:error("NO_GUEST")
                require(body.optString("guestCall")==id)
                body.remove("guestCall")
                CallNetwork.request(activity,action,body.put("id",id).put("contact",key),onCall).also{
                    if(action=="end" && guest?.first==id)guest=null
                }
            }
            else->error("GUEST_ACTION")
        }
    }

    /** Only contacts that the caregiver allowed and whose phone is already paired. */
    private fun contacts(onCall:(okhttp3.Call)->Unit):JSONObject {
        val rows=CallNetwork.request(activity,"status",onCall=onCall).optJSONArray("contacts")?:JSONArray()
        // The answer may arrive after a hang-up, a profile change or a withdrawn permission.
        verify()
        val local=allowed()
        val paired=(0 until rows.length()).mapNotNull{rows.optJSONObject(it)}
            .filter{it.optBoolean("approved")&&it.optBoolean("outgoing")}.map{it.optString("contact")}.toSet()
        val result=JSONArray()
        local.filterKeys{it in paired}.entries.sortedBy{it.value.name.lowercase()}.take(12).forEach{(key,contact)->
            result.put(JSONObject().put("key",key).put("name",contact.name).put("image",picture(key)))
        }
        verify()
        return JSONObject().put("contacts",result)
    }
    private fun picture(key:String):String = runCatching {
        val file=CallPortrait.remote(activity,call.patient,key)?:return ""
        val size=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeFile(file.path,size)
        var sample=1
        while(size.outWidth/sample>360 || size.outHeight/sample>360)sample*=2
        val bitmap=BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=sample})?:return ""
        val bytes=java.io.ByteArrayOutputStream()
        try{bitmap.compress(Bitmap.CompressFormat.JPEG,75,bytes)}finally{bitmap.recycle()}
        if(bytes.size()>65536)"" else "data:image/jpeg;base64,"+android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP)
    }.getOrDefault("")

    companion object {
        private fun prefs(c:Context,patient:String)=c.getSharedPreferences("aac_calls_v1_$patient",Context.MODE_PRIVATE)
        /** Off until a caregiver turns it on: it also shows contact names to the other caller. */
        fun enabled(c:Context,patient:String)=prefs(c,patient).getBoolean("shared_calls",false)
        fun save(c:Context,patient:String,value:Boolean)=CallContactStore.patient(c)==patient &&
            prefs(c,patient).edit().putBoolean("shared_calls",value).commit()
    }
}
