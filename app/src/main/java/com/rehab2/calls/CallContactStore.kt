package com.rehab2.calls

import android.content.Context
import com.rehab2.aac.AacContactImageAliases
import com.rehab2.aac.AacPatientImages
import org.json.JSONArray
import org.json.JSONObject

/** Local caregiver choices are NOT network authorization or a pairing credential. */
object CallContactStore {
    data class Contact(val iconId: String, val name: String, val group: String = "friends",
        val outgoing: Boolean = false, val incoming: Boolean = false, val showSymbols: Boolean = true, val phone: String = "", val email: String = "", val language: String = "sl")
    data class Settings(val microphone: Boolean = true, val camera: Boolean = true)
    fun patient(c: Context) = AacPatientImages.store(c).currentPatientId()
    private fun prefs(c: Context, patient: String) = c.getSharedPreferences("aac_calls_v1_$patient", Context.MODE_PRIVATE)
    fun validLanguage(value:String)=value.matches(Regex("[a-z]{2,5}(-[a-z0-9]{2,8}){0,3}"))
    fun validPhone(value:String)=value.isEmpty() || value.replace(" ","").replace("(","").replace(")","").replace("-","").matches(Regex("[+]?[0-9]{3,15}"))
    fun identity(id: String): String = AacContactImageAliases.candidates(id).minOrNull() ?: id
    fun contacts(c: Context, patient: String = patient(c)): List<Contact> {
        // Corruption must never turn into permissive defaults or an overwrite.
        val raw = prefs(c, patient).getString("contacts", "[]") ?: "[]"
        val array = JSONArray(raw)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Contact(o.getString("iconId"), o.getString("name"), o.optString("group", "friends"),
                o.optBoolean("outgoing", false), o.optBoolean("incoming", false), o.optBoolean("showSymbols", true), o.optString("phone", ""), o.optString("email", ""), o.optString("language", "sl"))
        }.also { list -> require(list.map { identity(it.iconId) }.distinct().size == list.size) }
    }
    fun save(c: Context, expectedPatient: String, contact: Contact): Boolean {
        require(contact.iconId.matches(Regex("[A-Za-z0-9_-]{1,160}")))
        require(contact.name.isNotBlank() && contact.name.length <= 100)
        require(contact.group in setOf("family", "friends"))
        require(validLanguage(contact.language))
        require(validPhone(contact.phone))
        require(contact.email.isEmpty() || (contact.email.length<=254 && android.util.Patterns.EMAIL_ADDRESS.matcher(contact.email).matches()))
        if (patient(c) != expectedPatient) return false
        val existing = contacts(c, expectedPatient)
        val updated = existing.filterNot { identity(it.iconId) == identity(contact.iconId) } + contact
        val json = JSONArray().apply { updated.forEach { v -> put(JSONObject()
            .put("iconId", v.iconId).put("name", v.name).put("group", v.group)
            .put("outgoing", v.outgoing).put("incoming", v.incoming).put("showSymbols", v.showSymbols).put("phone",v.phone).put("email",v.email).put("language",v.language)) } }
        if (patient(c) != expectedPatient) return false
        return prefs(c, expectedPatient).edit().putString("contacts", json.toString()).commit()
    }
    fun settings(c: Context, patient: String = patient(c)): Settings = prefs(c, patient).let {
        Settings(it.getBoolean("microphone", true), it.getBoolean("camera", true))
    }
    fun saveSettings(c: Context, expectedPatient: String, value: Settings): Boolean =
        patient(c) == expectedPatient && prefs(c, expectedPatient).edit()
            .putBoolean("microphone", value.microphone).putBoolean("camera", value.camera).commit()
}
