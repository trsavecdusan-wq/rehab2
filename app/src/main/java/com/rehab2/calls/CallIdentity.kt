package com.rehab2.calls

import android.content.Context
import com.rehab2.aac.PatientProfileSettings
import org.json.JSONObject

/** Display names are never diagnostic fields or authentication credentials. */
object CallIdentity {
    private fun clean(value:String)=value.filterNot { it.isISOControl() }.trim().take(100)
    fun patientName(c:Context):String {
        val p=PatientProfileSettings.load(c)
        return clean(listOf(p.firstName,p.lastName).filter { it.isNotBlank() }.joinToString(" "))
    }
    fun remember(c:Context,response:JSONObject) {
        CallPortrait.remember(c,response)
        if(response.has("patientName"))c.getSharedPreferences("call_role",Context.MODE_PRIVATE).edit()
            .putString("patient_name",clean(response.optString("patientName"))).apply()
    }
    fun remote(c:Context,contact:String="",response:JSONObject?=null):String {
        if(CallNetwork.peer(c)) {
            if(response!=null)remember(c,response)
            return clean(c.getSharedPreferences("call_role",Context.MODE_PRIVATE).getString("patient_name","").orEmpty()).ifBlank { com.rehab2.settings.L10n.uiText(c,"call.identity.patient") }
        }
        return runCatching { CallContactStore.contacts(c).firstOrNull { CallNetwork.key(c,it)==contact }?.name }
            .getOrNull()?.let(::clean)?.takeIf { it.isNotBlank() } ?: com.rehab2.settings.L10n.uiText(c,"call.identity.contact")
    }
}
