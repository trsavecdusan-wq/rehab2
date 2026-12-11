package com.rehab2.aac

import android.content.Context
import java.util.concurrent.atomic.AtomicBoolean

/** User-initiated bounded warmup, never playback. A second start cannot duplicate a batch. */
object AacSpeechPreparation {
    private val running = AtomicBoolean(false)
    @Volatile private var cancelled = false
    @Volatile var status = com.rehab2.settings.L10n.message("screen.monitor.b19633ac3326")
        private set
    fun cancel() { cancelled = true; status = com.rehab2.settings.L10n.message("screen.monitor.a8d37f3278cc") }
    fun start(context: Context, language: String): Boolean {
        if (!running.compareAndSet(false, true)) return false
        cancelled = false
        val app = context.applicationContext
        val catalog = AacHomeLayout.catalog(app, AacEditorStorage.loadItems(app))
        val v4 = AacGridV4.enabled(app)
        val items = if (v4) AacGridV4.ordered(app, catalog).take(25) else AacHomeLayout.ordered(catalog)
        val patientId = AacPatientImages.store(app).currentPatientId()
        val patientVoice = AacPatientVoiceSettings.voice(app, false)
        val guideVoice = AacPatientVoiceSettings.voice(app, true)
        val speed = AacSpeechApiConfig.read(app).normalizedSpeed()
        val phrases = items.flatMap { item ->
            val patient = when {
                item.id == "dont_understand" -> if (language == "uk") "Я не розумію." else "Ne razumem."
                v4 && AacGridV4.mode(app, item.id) == "navigate_only" -> ""
                v4 && AacGridV4.mode(app, item.id) == "speak_label" -> AacLocalizedTextResolver.resolveLabel(item, language)
                else -> AacLocalizedTextResolver.resolveSpeakText(item, language)
            }
            val guide = if (language == "sl") AacGuidedPromptEngine.questionFor(item).ifBlank { AacLocalizedTextResolver.resolveQuestion(item, language).orEmpty() } else AacLocalizedTextResolver.resolveQuestion(item, language)
            listOfNotNull(patient.takeIf { it.isNotBlank() }?.let { it to patientVoice },
                guide?.takeIf { it.isNotBlank() }?.let { it to guideVoice })
        }.distinct().take(50)
        Thread {
            try {
                val cache = AacSpeechCache(app)
                val coordinator = AacSpeechCoordinator(cache, OpenAiAacSpeechApiClient(app))
                var ready = 0
                for ((index, phrase) in phrases.withIndex()) {
                    if (cancelled || AacPatientImages.store(app).currentPatientId() != patientId) break
                    val text = AacPatientVoiceSettings.text(app, phrase.first, language)
                    status = com.rehab2.settings.L10n.message("screen.monitor.0883f306875c", "p0" to (index + 1), "p1" to (phrases.size), "p2" to (ready))
                    coordinator.getOrGenerateSpeechFile(text, language, phrase.second, speed)
                    if (cache.getGeneratedSpeechFile(text, language, phrase.second, speed) != null) ready++
                }
                status = com.rehab2.settings.L10n.message("screen.monitor.bf2d1bd7f75c", "p0" to (if (cancelled) com.rehab2.settings.L10n.message("screen.monitor.5ad24386601b") else com.rehab2.settings.L10n.message("screen.monitor.cd8307698936")), "p1" to (ready), "p2" to (phrases.size))
            } catch (_: Exception) { status = com.rehab2.settings.L10n.message("screen.monitor.b8f6c9511390") }
            finally { running.set(false) }
        }.start()
        return true
    }
}
