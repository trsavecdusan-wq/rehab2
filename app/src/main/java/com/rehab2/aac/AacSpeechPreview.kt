package com.rehab2.aac

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Handler
import android.os.Looper
import java.io.File

/** Unsaved preview. Only synthetic sample text; no patient cache or preference writes. */
class AacSpeechPreview(private val context: Context) {
    private val ui = Handler(Looper.getMainLooper())
    private val worker = java.util.concurrent.ThreadPoolExecutor(1,1,0L,java.util.concurrent.TimeUnit.MILLISECONDS,
        java.util.concurrent.ArrayBlockingQueue<Runnable>(1),java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy())
    private val audio = AacAudioPlayer(context)
    @Volatile private var generation = 0
    @Volatile private var closed = false
    private var temporary: File? = null
    private var callback: ((String) -> Unit)? = null
    init {
        audio.setSpeechListener(object : AacAudioPlayer.SpeechListener {
            override fun onSpeechStarted() { callback?.invoke("speech.previewPlaying") }
            override fun onSpeechCompleted() { callback?.invoke("speech.previewDone") }
            override fun onSpeechCancelled() {}
            override fun onSpeechError() { callback?.invoke("speech.previewUnavailable") }
        })
    }
    fun cancel() { generation++; audio.stopCurrentSpeech(); callback = null; temporary?.delete(); temporary = null }
    fun play(config: AacSpeechApiConfig, language: String, status: (String) -> Unit) {
        cancel()
        if (closed) return
        val token = generation
        val owner = AacPatientVoiceSettings.selectionToken(context)
        fun current() = !closed && token == generation && owner == AacPatientVoiceSettings.selectionToken(context)
        if (!config.isOpenAiEnabled()) { status("speech.previewUnavailable"); return }
        callback = status
        status("speech.previewPreparing")
        // The text is resolved in the explicitly selected sample language, never in the patient's transcript.
        val sample = com.rehab2.settings.L10n.text("speech.previewSample", language)
        worker.execute {
            if (!current()) return@execute
            val file = runCatching {
                val bytes = OpenAiAacSpeechApiClient(context, config).generateSpeech(sample, language,
                    config.normalizedVoiceId(), config.normalizedSpeed()) ?: return@runCatching null
                if (!current()) return@runCatching null
                val f = File.createTempFile("speech-preview-", ".mp3", context.cacheDir)
                try {
                    f.writeBytes(bytes)
                    val metadata = MediaMetadataRetriever()
                    try { metadata.setDataSource(f.path); check((metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0) > 0) }
                    finally { metadata.release() }
                    f
                } catch (e: Exception) { f.delete(); throw e }
            }.getOrNull()
            ui.post {
                if (!current()) { file?.delete(); return@post }
                if (file == null) status("speech.previewUnavailable")
                else { temporary = file; audio.playReviewFile(file, config.normalizedVoiceId(), config.normalizedSpeed(), language) }
            }
        }
    }
    fun close() { cancel(); closed = true; audio.release(); worker.shutdownNow() }
}
