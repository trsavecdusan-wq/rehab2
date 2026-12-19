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
    data class ReadResult(val contacts: List<Contact>, val rejected: Int) { val damaged: Boolean get() = rejected > 0 }
    /** Read-only quarantine: retain the exact stored original, exclude ambiguous identities,
     * never coerce a malformed permission into authorization and never overwrite damage.
     */
    fun decode(raw: String): ReadResult {
        val array = try { require(raw.length <= 1_048_576); JSONArray(raw) } catch (_: Exception) { return ReadResult(emptyList(), 1) }
        val identities = (0 until array.length()).mapNotNull { i ->
            (array.optJSONObject(i)?.opt("iconId") as? String)?.let { identity(it) }
        }.groupingBy { it }.eachCount()
        val accepted = mutableListOf<Contact>()
        var rejected = 0
        for (i in 0 until array.length()) {
            val contact = runCatching {
                val o = array.getJSONObject(i)
                fun string(key: String, default: String? = null): String =
                    if (!o.has(key) && default != null) default else o.get(key) as String
                fun boolean(key: String, default: Boolean): Boolean = if (!o.has(key)) default else o.get(key) as Boolean
                Contact(string("iconId"), string("name"), string("group", "friends"),
                    boolean("outgoing", false), boolean("incoming", false), boolean("showSymbols", true),
                    string("phone", ""), string("email", ""), string("language", "sl")).also {
                        validate(it)
                        require(identities[identity(it.iconId)] == 1)
                    }
            }.getOrNull()
            if (contact == null) rejected++ else accepted.add(contact)
        }
        return ReadResult(accepted, rejected)
    }
    fun read(c: Context, patient: String = patient(c)): ReadResult = try {
        decode(prefs(c, patient).getString("contacts", "[]") ?: "[]")
    } catch (_: Exception) { ReadResult(emptyList(), 1) }
    fun contacts(c: Context, patient: String = patient(c)): List<Contact> = read(c, patient).contacts
    internal fun validate(contact: Contact) {
        require(contact.iconId.matches(Regex("[A-Za-z0-9_-]{1,160}")))
        require(contact.name.isNotBlank() && contact.name.length <= 100)
        require(contact.group in setOf("family", "friends"))
        require(validLanguage(contact.language))
        require(validPhone(contact.phone))
        require(contact.email.isEmpty() || (contact.email.length<=254 && contact.email.matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))))
    }
    /** A null baseline is a create-only editor. Never turn a stale create into
     * an edit, even when the new row was added using a historic icon alias. */
    fun unchanged(expected:String,current:String,icon:String,before:Contact?,stored:ReadResult):Boolean{
        if(expected.isBlank() || expected!=current || stored.damaged || icon.isBlank())return false
        if(before!=null && before.iconId!=icon)return false
        val rows=stored.contacts.filter{identity(it.iconId)==identity(icon)}
        return if(before==null)rows.isEmpty() else rows.singleOrNull()==before
    }
    fun still(c:Context,expected:String,before:Contact):Boolean = runCatching{
        patient(c)==expected && unchanged(expected,patient(c),before.iconId,before,read(c,expected)) && patient(c)==expected
    }.getOrDefault(false)
    fun ordered(existing:List<Contact>,before:Contact?,next:Contact):List<Contact> {
        require(existing.filter{identity(it.iconId)==identity(next.iconId)}==listOfNotNull(before))
        return if(before==null)existing+next else existing.map{if(it==before)next else it}
    }
    @Synchronized fun save(c: Context, expectedPatient: String, contact: Contact,before:Contact?): Boolean {
        validate(contact)
        if (patient(c) != expectedPatient) return false
        val stored = read(c, expectedPatient)
        if (!unchanged(expectedPatient,patient(c),contact.iconId,before,stored)) return false
        val existing = stored.contacts
        val updated = ordered(existing,before,contact)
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
