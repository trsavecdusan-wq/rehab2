package com.rehab2.aac

import android.app.Activity
import android.app.AlertDialog
import android.widget.*
import com.rehab2.settings.L10n

/** Shared, staged patient/guide voice editor. Dismissing never saves a preference. */
object SpeechPreferencesDialog {
    fun show(activity: Activity, guide: Boolean, initial: AacSpeechApiConfig = AacPatientVoiceSettings.configuration(activity, guide), saved: () -> Unit = {}) {
        val owner = AacPatientImages.store(activity).currentPatientId()
        val preview = AacSpeechPreview(activity)
        fun t(key: String) = L10n.uiText(activity, key)
        val content = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(24,16,24,16) }
        fun label(key: String) { content.addView(TextView(activity).apply { text = t(key); textSize = 17f }) }
        fun choices(values: List<String>, index: Int) = Spinner(activity).apply {
            adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_dropdown_item, values)
            setSelection(index.coerceAtLeast(0)); content.addView(this)
        }
        label("speech.voice")
        val voices = AacPatientVoiceSettings.voices
        val voice = choices(voices, voices.indexOf(initial.normalizedVoiceId()))
        label("speech.speed")
        val rates = (listOf(0.5, 0.75, 0.88, 1.0, 1.25, 1.5, initial.normalizedSpeed())).distinct().sorted()
        val rate = choices(rates.map { java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag(L10n.ui(activity))).format(it) + " ×" }, rates.indexOf(initial.normalizedSpeed()))
        label("speech.sampleLanguage")
        val languages = listOf("sl", "uk")
        val language = choices(listOf("Slovenščina", "Українська"), languages.indexOf(L10n.ui(activity)))
        val status = TextView(activity).apply { text = t("speech.previewUnsaved"); textSize = 16f; content.addView(this) }
        content.addView(Button(activity).apply { text = t("speech.preview"); minHeight = 64
            setOnClickListener { preview.play(initial.copy(voiceId = voices[voice.selectedItemPosition], speed = rates[rate.selectedItemPosition]), languages[language.selectedItemPosition]) { status.text = t(it) } }
        })
        val dialog = AlertDialog.Builder(activity).setTitle(t(if (guide) "speech.guide" else "speech.patient"))
            .setView(ScrollView(activity).apply { addView(content) }).setPositiveButton(t("speech.save"), null).setNegativeButton(android.R.string.cancel, null).create()
        val lifecycle = object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityPaused(a: Activity) { if (a === activity) preview.cancel() }
            override fun onActivityDestroyed(a: Activity) { if (a === activity) dialog.dismiss() }
            override fun onActivityCreated(a: Activity, state: android.os.Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, state: android.os.Bundle) {}
        }
        activity.application.registerActivityLifecycleCallbacks(lifecycle)
        dialog.setOnDismissListener { preview.close(); activity.application.unregisterActivityLifecycleCallbacks(lifecycle) }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                preview.cancel()
                val ok = runCatching { AacPatientVoiceSettings.saveSelection(activity, owner, guide, voices[voice.selectedItemPosition], rates[rate.selectedItemPosition],explicit=true) }.getOrDefault(false)
                if (ok) { saved(); dialog.dismiss() } else status.text = t("speech.saveFailed")
            }
        }
        val changed = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) { preview.cancel(); status.text = t("speech.previewUnsaved") }
        }
        voice.onItemSelectedListener = changed; rate.onItemSelectedListener = changed; language.onItemSelectedListener = changed
        dialog.show()
    }
}
