package com.rehab2.aac

import android.content.Context
import org.json.JSONObject

data class PatientProfileSettings(
    val firstName: String = "",
    val lastName: String = "",
    val gender: String = GENDER_FEMALE,
    // Legacy original retained for migration only. It is never used as the current age.
    val age: String = "",
    val birthDate: String = "",
    val homeTown: String = "",
    val country: String = "",
    val mainLanguage: String = "",
    val caregiverContact: String = "",
    val therapistContact: String = "",
    val shortDescription: String = ""
) {
    companion object {
        val EMPTY_FIELD_SENTENCE get() = com.rehab2.settings.L10n.text("content.profile.empty", "sl")
        const val GENDER_FEMALE = "FEMALE"
        const val GENDER_MALE = "MALE"

        /** Read-only adapter for former free-text SL/UK language names. */
        fun languageDisplay(value: String, language: String): String {
            val code = when(value.trim().lowercase(java.util.Locale.ROOT)) {
                "slovenščina", "slovenscina", "словенська" -> "sl"
                "ukrajinščina", "ukrajinscina", "українська" -> "uk"
                else -> value.trim().takeIf { it.matches(Regex("[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})*")) }
            }
            return code?.let { com.rehab2.settings.L10n.languageName(it, language) } ?: value
        }

        fun load(context: Context): PatientProfileSettings {
            AacPatientImages.store(context) // Complete an interrupted UUID/profile switch first.
            return try {
                val json = com.rehab2.patient.ProfileDocument.read(context)
                PatientProfileSettings(
                    firstName = json.optString("firstName", ""),
                    lastName = json.optString("lastName", ""),
                    gender = normalizeGender(json.optString("gender", GENDER_FEMALE)),
                    age = json.optString("age", ""),
                    birthDate = json.optString("birthDate", ""),
                    homeTown = json.optString("homeTown", ""),
                    country = json.optString("country", ""),
                    mainLanguage = json.optString("mainLanguage", ""),
                    caregiverContact = json.optString("caregiverContact", ""),
                    therapistContact = json.optString("therapistContact", ""),
                    shortDescription = json.optString("shortDescription", "")
                )
            } catch (_: Exception) {
                PatientProfileSettings()
            }
        }

        fun save(context: Context, settings: PatientProfileSettings): Boolean =
            saveWithChoices(context, settings, null, null, null, null)

        internal fun saveWithChoices(context: Context, settings: PatientProfileSettings,
            owner: String?, display: String?, speech: String?, controls: String?,
            publish: (((JSONObject)->Unit)->Unit)? = null): Boolean {
            return try {
                val normalized = settings.normalized()
                val applyChanges: (org.json.JSONObject) -> Unit = { json ->
                    if(controls!=null){ require(controls=="left" || controls=="right");json.put("controlsSide",controls) }
                    if(display!=null){com.rehab2.settings.L10n.requireLanguage(display);json.put("displayLanguage",display)}
                    if(speech!=null){com.rehab2.settings.L10n.requireLanguage(speech);json.put("speechLanguage",speech)}
                    require(normalized.birthDate==json.optString("birthDate") || normalized.birthDate.isEmpty() ||
                        com.rehab2.patient.PatientDates.validBirthDate(normalized.birthDate)) { "INVALID_BIRTH_DATE" }
                    json
                    .put("firstName", normalized.firstName)
                    .put("lastName", normalized.lastName)
                    .put("gender", normalized.gender)
                    .put("birthDate", normalized.birthDate)
                    .put("homeTown", normalized.homeTown)
                    .put("country", normalized.country)
                    .put("mainLanguage", normalized.mainLanguage)
                    .put("caregiverContact", normalized.caregiverContact)
                    .put("therapistContact", normalized.therapistContact)
                    .put("shortDescription", normalized.shortDescription)
                }
                if(publish!=null){
                    check(owner!=null)
                    publish(applyChanges)
                    return true
                }
                if(owner==null) com.rehab2.patient.ProfileDocument.update(context) { applyChanges(it) }
                else com.rehab2.patient.ProfileDocument.update(context,owner) { applyChanges(it) }
                AacPatientVoiceSettings.saveGender(context, normalized.gender)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun speechForItem(context: Context, itemId: String): String {
            com.rehab2.settings.L10n.init(context)
            return load(context).speechForItem(itemId, AacLanguageResolver.readSelectedLanguageCode(context))
        }

        fun genderDisplayLabel(gender: String, language: String = "sl"): String =
            com.rehab2.settings.L10n.text(if (normalizeGender(gender) == GENDER_MALE) "screen.settings.genderMale" else "screen.settings.genderFemale", language)

        fun genderFromDisplayLabel(label: String): String {
            val value = label.trim().uppercase()
            return if (value == GENDER_MALE || value.contains("MO\u0160")) {
                GENDER_MALE
            } else {
                GENDER_FEMALE
            }
        }

        fun normalizeGender(gender: String): String {
            return when (gender.trim().uppercase()) {
                GENDER_MALE -> GENDER_MALE
                GENDER_FEMALE -> GENDER_FEMALE
                else -> GENDER_FEMALE
            }
        }
    }

    /** Personal free text is an original, never silently translated or replaced. */
    @JvmOverloads fun speechForItem(itemId: String, language: String = "sl", reference:String=com.rehab2.patient.PatientDates.today()): String {
        if (language !in com.rehab2.settings.L10n.supported()) return ""
        val fullName = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
        val value = when (itemId) {
            "about_me" -> shortDescription.ifBlank { fullName }
            "my_name" -> fullName
            "my_age" -> com.rehab2.patient.PatientDates.age(birthDate,reference)?.let {
                com.rehab2.settings.L10n.quantity("patient.years",it.toLong(),language)
            }.orEmpty()
            "my_birth_date" -> birthDate
            "my_home" -> homeTown
            "my_country" -> country
            "my_language" -> languageDisplay(mainLanguage, language)
            "my_caregiver", "call_my_caregiver" -> caregiverContact
            "my_therapist", "call_my_therapist" -> therapistContact
            else -> ""
        }.trim()
        if (value.isBlank()) return com.rehab2.settings.L10n.text("content.profile.empty", language)
        if (itemId == "about_me") return value.ensureSentenceEnding()
        if (itemId == "my_age") return com.rehab2.settings.L10n.text("content.profile.calculatedAge.${normalizeGender(gender)}",language,"value" to value)
        val field = if (itemId in setOf("my_age", "my_birth_date")) "$itemId.${normalizeGender(gender)}" else itemId
        return com.rehab2.settings.L10n.text("content.profile.$field", language, "value" to value)
    }

    fun speechByItemId(language: String = "sl"): Map<String, String> =
        PATIENT_PROFILE_ITEM_IDS.associateWith { speechForItem(it, language) }

    private fun normalized(): PatientProfileSettings {
        return copy(
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            gender = normalizeGender(gender),
            age = age.trim(),
            birthDate = birthDate,
            homeTown = homeTown.trim(),
            country = country.trim(),
            mainLanguage = mainLanguage.trim(),
            caregiverContact = caregiverContact.trim(),
            therapistContact = therapistContact.trim(),
            shortDescription = shortDescription.trim()
        )
    }

    private fun String.ensureSentenceEnding(): String {
        val value = trim()
        return if (value.endsWith(".") || value.endsWith("!") || value.endsWith("?")) value else "$value."
    }
}

val PATIENT_PROFILE_ITEM_IDS = listOf(
    "about_me",
    "my_name",
    "my_age",
    "my_birth_date",
    "my_home",
    "my_country",
    "my_language",
    "my_caregiver",
    "my_therapist",
    "call_my_caregiver",
    "call_my_therapist"
)
