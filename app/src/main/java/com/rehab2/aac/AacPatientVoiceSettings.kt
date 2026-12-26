package com.rehab2.aac

import android.content.Context
import com.rehab2.patient.PatientSpeechGrammar

/** Patient UUID remains owned by the existing image store. No second patient/profile catalog. */
object AacPatientVoiceSettings {
    @Volatile private var app: Context? = null
    fun bind(context: Context) { app = context.applicationContext }
    fun usesCalculatedAge(item:AacItem)=item.id=="my_age" && item.meaningId=="patient.my_age" && !item.userEdited && !item.locked && !item.translationManualOverride
    /** Resolve at selection time, without rewriting icons or cached audio at midnight. */
    fun calculatedSpeech(item:AacItem,language:String):String? {
        if(!usesCalculatedAge(item))return null
        val context=app?:return null
        return PatientProfileSettings.load(context).speechForItem("my_age",language)
    }
    fun stamp(context: Context): String = runCatching {
        val id = AacPatientImages.store(context).currentPatientId()
        val file = java.io.File(context.noBackupFilesDir, "aac-patients/$id/images.properties")
        val digest = if (file.isFile) java.security.MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes()).joinToString("") { "%02x".format(it) } else "empty"
        "$id:${male(context)}:$digest:display=${AacLanguageResolver.displayLanguage(context)}"
    }.getOrDefault("unavailable")
    fun itemText(item: AacItem, text: String, language: String): String {
        if (item.userEdited || item.locked || item.translationManualOverride) return text
        val context = app ?: return text
        return this.text(context, text, language)
    }
    fun male(context: Context): Boolean {
        val store = AacPatientImages.store(context)
        val id = runCatching { store.currentPatientId() }.getOrDefault("unavailable")
        val saved = context.getSharedPreferences("patient_voice_roles", Context.MODE_PRIVATE).getString("$id.gender", null)
        val legacy = runCatching { store.ownsLegacyImages(id) }.getOrDefault(false)
        val grammar = com.rehab2.patient.PatientProfileStore.load(context).grammarGender
        val gender = grammar.takeIf { it in setOf("MALE", "FEMALE") } ?: saved ?: if (legacy) PatientProfileSettings.load(context).gender else PatientProfileSettings.GENDER_FEMALE
        return gender == PatientProfileSettings.GENDER_MALE
    }
    @Synchronized fun saveGender(context: Context, gender: String) {
        val id = runCatching { AacPatientImages.store(context).currentPatientId() }.getOrNull() ?: return
        val prefs=context.getSharedPreferences("patient_voice_roles", Context.MODE_PRIVATE)
        prefs.edit().putString("$id.gender", PatientProfileSettings.normalizeGender(gender))
            .putLong("$id.revision",prefs.getLong("$id.revision",0).let { if(it==Long.MAX_VALUE) 0 else it+1 }).apply()
    }
    fun voice(context: Context, guide: Boolean): String {
        val id = runCatching { AacPatientImages.store(context).currentPatientId() }.getOrDefault("unavailable")
        val prefs = context.getSharedPreferences("patient_voice_roles", Context.MODE_PRIVATE)
        val key = "$id.${if (guide) "guide" else "patient"}.${if (male(context)) "male" else "female"}"
        return prefs.getString(key, null)?.takeIf { it in voices }
            ?: PatientSpeechGrammar.voice(male(context), guide)
    }
    fun saveVoice(context: Context, guide: Boolean, voice: String) {
        check(saveSelection(context, AacPatientImages.store(context).currentPatientId(), guide, voice, speed(context)))
    }
    /** One patient preference shared by AAC, guide, local TTS and learning. No service key required. */
    fun speed(context: Context): Double = speedFor(context,AacPatientImages.store(context).currentPatientId())
    fun speedFor(context: Context, id: String): Double {
        val value = context.getSharedPreferences("patient_voice_roles", Context.MODE_PRIVATE)
            .getString("$id.speed", null)?.toDoubleOrNull()
        return value?.takeIf { it.isFinite() && it in 0.25..4.0 }
            ?: AacSpeechApiConfig.read(context).normalizedSpeed()
    }
    fun configuration(context: Context, guide: Boolean = false): AacSpeechApiConfig =
        AacSpeechApiConfig.read(context).copy(voiceId = voice(context, guide), speed = speed(context))
    /** Capture at request/preview creation; stale profile or preference results cannot start audio. */
    fun selectionToken(context: Context): String {
        val id=AacPatientImages.store(context).currentPatientId()
        val revision=context.getSharedPreferences("patient_voice_roles",Context.MODE_PRIVATE).getLong("$id.revision",0)
        return listOf(id,male(context),voice(context,false),voice(context,true),speed(context),revision).joinToString(":")
    }
    @Synchronized fun saveSelection(context: Context, expectedPatient: String, guide: Boolean, voice: String, speed: Double, localName:String?=null, language:String="", explicit:Boolean=false): Boolean {
        require(voice in voices && speed.isFinite() && speed in 0.25..4.0)
        if (AacPatientImages.store(context).currentPatientId() != expectedPatient) return false
        val previous = this.voice(context, guide)
        val id = expectedPatient
        val key = "$id.${if (guide) "guide" else "patient"}.${if (male(context)) "male" else "female"}"
        val prefs=context.getSharedPreferences("patient_voice_roles", Context.MODE_PRIVATE)
        val edit=prefs.edit().putString(key, voice)
        if(previous!=voice)edit.putString("$key.previous",previous)
        if(explicit || previous!=voice){
            edit.putBoolean("$key.explicit",true)
            if(localName!=null) edit.putString("$key.local.$language",localName)
            else prefs.all.keys.filter{it.startsWith("$key.local.")}.forEach { edit.remove(it) }
        }
        edit.putString("$id.speed", speed.toString())
        edit.putLong("$id.revision",prefs.getLong("$id.revision",0).let { if(it==Long.MAX_VALUE) 0 else it+1 })
        if (AacPatientImages.store(context).currentPatientId() != expectedPatient) return false
        return edit.commit()
    }
    private fun role(c:Context,guide:Boolean):String {
        val id=AacPatientImages.store(c).currentPatientId()
        return "$id.${if(guide)"guide" else "patient"}.${if(male(c))"male" else "female"}"
    }
    fun local(c:Context,guide:Boolean,language:String)=c.getSharedPreferences("patient_voice_roles",0)
        .getString(role(c,guide)+".local."+AacLanguageResolver.normalize(language),null)
    fun explicit(c:Context,guide:Boolean)=c.getSharedPreferences("patient_voice_roles",0).getBoolean(role(c,guide)+".explicit",false)
    // Keep old files available without silently choosing them after an explicit switch.
    fun previousVoices(context:Context,guide:Boolean):List<String> {
        if(explicit(context,guide))return emptyList()
        val id=AacPatientImages.store(context).currentPatientId()
        val key="$id.${if(guide) "guide" else "patient"}.${if(male(context)) "male" else "female"}"
        return listOfNotNull(context.getSharedPreferences("patient_voice_roles",Context.MODE_PRIVATE).getString("$key.previous",null),
            PatientSpeechGrammar.voice(male(context),guide)).distinct().filter{it in voices && it!=voice(context,guide)}
    }
    fun text(context: Context, text: String, language: String) =
        PatientSpeechGrammar.resolve(text, AacLanguageResolver.normalize(language), male(context))
    val voices = listOf("coral", "onyx", "marin", "cedar", "nova", "alloy", "ash", "ballad", "echo", "fable", "sage", "shimmer", "verse")
}
