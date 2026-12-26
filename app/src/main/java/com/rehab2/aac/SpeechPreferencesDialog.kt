package com.rehab2.aac

import android.app.Activity
import android.app.AlertDialog
import android.widget.*
import com.rehab2.settings.L10n

/** A deliberate voice or rate tap commits immediately. Opening the panel never changes the profile. */
object SpeechPreferencesDialog {
    fun show(activity: Activity, guide: Boolean, initial: AacSpeechApiConfig = AacPatientVoiceSettings.configuration(activity, guide), saved: () -> Unit = {}) {
        val owner=AacPatientImages.store(activity).currentPatientId()
        val api=AacPatientVoiceSettings
        val player=AacAudioPlayer(activity)
        fun t(key:String)=L10n.uiText(activity,key)
        val column=LinearLayout(activity).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        val status=TextView(activity).apply{textSize=16f}
        val language=AacLanguageResolver.readSelectedLanguageCode(activity)
        val voice=Button(activity)
        val rate=Button(activity)
        fun refresh(){
            val local=api.local(activity,guide,language)
            voice.text=if(local!=null)t("p005.local")+" · "+local else t("p005.online")+" · "+api.voice(activity,guide)
            rate.text=t("speech.speed")+" · "+L10n.number(api.speed(activity),L10n.ui(activity))+" ×"
        }
        player.setSpeechListener(object:AacAudioPlayer.SpeechListener{
            override fun onSpeechStarted(){status.text=SpeechPlaybackDiagnostic.formatted(activity)}
            override fun onSpeechCompleted()=Unit
            override fun onSpeechCancelled()=Unit
            override fun onSpeechError(){status.text=t("speech.previewUnavailable")}
        })
        fun sample(){
            if(AacPatientImages.store(activity).currentPatientId()!=owner)return
            status.text=t("speech.previewPreparing")
            val text=L10n.text("screen.settings.runtime.21e00f5c3824",language)
            if(guide)player.speakGuideText(text,language) else player.speakPatientText(text,language)
        }
        fun applyChoice(web:String,speed:Double,local:String?,explicit:Boolean){
            if(api.saveSelection(activity,owner,guide,web,speed,local,language,explicit)){
                refresh();saved();sample()
            }else status.text=t("speech.saveFailed")
        }
        val rates=listOf(0.5,0.75,0.88,1.0,1.25,1.5,initial.normalizedSpeed()).distinct().sorted()
        rate.setOnClickListener {
            AlertDialog.Builder(activity).setTitle(t("speech.speed")).setItems(rates.map{L10n.number(it,L10n.ui(activity))+" ×"}.toTypedArray()){_,i->
                applyChoice(api.voice(activity,guide),rates[i],null,false)
            }.show()
        }
        voice.setOnClickListener {
            val locals=player.localVoices(language)
            val labels=locals.map{t("p005.local")+" · "+it}+api.voices.map{t("p005.online")+" · "+it}
            AlertDialog.Builder(activity).setTitle(t("speech.voice")).setItems(labels.toTypedArray()){_,i->
                val local=locals.getOrNull(i)
                applyChoice(if(local==null)api.voices[i-locals.size] else api.voice(activity,guide),api.speed(activity),local,true)
            }.show()
        }
        refresh()
        column.addView(voice);column.addView(rate)
        column.addView(Button(activity).apply{text=t("speech.preview");setOnClickListener{sample()}})
        column.addView(status)
        val dialog=AlertDialog.Builder(activity).setTitle(t(if(guide)"speech.guide" else "speech.patient"))
            .setView(ScrollView(activity).apply{addView(column)}).setPositiveButton(android.R.string.ok,null).create()
        val lifecycle = object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityPaused(a: Activity) { if (a === activity) player.interruptCurrentSpeechForNewInput() }
            override fun onActivityDestroyed(a: Activity) { if (a === activity) dialog.dismiss() }
            override fun onActivityCreated(a: Activity, state: android.os.Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, state: android.os.Bundle) {}
        }
        activity.application.registerActivityLifecycleCallbacks(lifecycle)
        dialog.setOnDismissListener { player.release(); activity.application.unregisterActivityLifecycleCallbacks(lifecycle) }
        dialog.show()
    }
}
