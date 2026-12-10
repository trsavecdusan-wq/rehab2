package com.rehab2.patient

import android.content.Context
import com.rehab2.aac.AacStoragePaths
import org.json.JSONObject

object PatientProfileStore {
    fun load(context: Context): PatientProfile {
        com.rehab2.aac.AacPatientImages.store(context)
        val file = AacStoragePaths.getPatientProfileFile(context) ?: return PatientProfile()
        if (!file.isFile && !java.io.File(file.path + ".bak").isFile) return PatientProfile()

        return try {
            val json = JSONObject(android.util.AtomicFile(file).openRead().bufferedReader(Charsets.UTF_8).use { it.readText() })
            PatientProfile(
                gender = json.optString("gender").trim(),
                paralyzedSide = json.optString("paralyzedSide").trim(),
                dominantHand = json.optString("dominantHand").trim(),
                aphasiaLevel = json.optString("aphasiaLevel").trim(),
                communicationLevel = json.optString("communicationLevel").trim(),
                primaryLanguage = json.optString("primaryLanguage").trim().ifBlank { "sl" },
                secondaryLanguage = json.optString("secondaryLanguage").trim(),
                personalityMode = json.optString("personalityMode").trim(),
                grammarGender = json.optString("grammarGender").trim(),
                controlHand = json.optString("controlHand").trim(),
                controlsSide = json.optString("controlsSide").trim(),
                displayLanguage = json.optString("displayLanguage").trim(),
                speechLanguage = json.optString("speechLanguage").trim(),
                learningLanguage = json.optString("learningLanguage").trim()
            )
        } catch (_: Exception) {
            PatientProfile()
        }
    }

    fun save(context: Context, profile: PatientProfile): Boolean {
        val file = AacStoragePaths.getPatientProfileFile(context) ?: return false
        val parent = file.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false

        return try {
            val json = if (file.isFile || java.io.File(file.path + ".bak").isFile)
                JSONObject(android.util.AtomicFile(file).openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }) else JSONObject()
            val updates = profile.toJson()
            updates.keys().forEach { key -> json.put(key, updates.get(key)) }
            val atomic = android.util.AtomicFile(file)
            val output = atomic.startWrite()
            try { output.write(json.toString(2).toByteArray(Charsets.UTF_8)); atomic.finishWrite(output) }
            catch (e: Exception) { atomic.failWrite(output); throw e }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun PatientProfile.toJson(): JSONObject {
        return JSONObject()
            .put("gender", gender)
            .put("paralyzedSide", paralyzedSide)
            .put("dominantHand", dominantHand)
            .put("aphasiaLevel", aphasiaLevel)
            .put("communicationLevel", communicationLevel)
            .put("primaryLanguage", primaryLanguage.ifBlank { "sl" })
            .put("secondaryLanguage", secondaryLanguage)
            .put("personalityMode", personalityMode)
            .put("grammarGender", grammarGender)
            .put("controlHand", controlHand)
            .put("controlsSide", controlsSide)
            .put("displayLanguage", displayLanguage)
            .put("speechLanguage", speechLanguage)
            .put("learningLanguage", learningLanguage)
    }
}
