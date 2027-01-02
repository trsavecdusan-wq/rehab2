package com.rehab2.aac

import android.content.Context
import android.media.AudioManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.widget.Toast
import com.rehab2.radio.RadioDuckingCoordinator
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class AacAudioPlayer(
    private val context: Context,
    private val audioDebug: (String) -> Unit = {}
) : TextToSpeech.OnInitListener {
    interface SpeechListener {
        fun beforeAudioPlayback(ready: (Boolean) -> Unit) { ready(true) }
        fun handlesCommunicationAudio(): Boolean = false
        /** After invalidating the old utterance, before any file or TTS can start. */
        fun onSpeechRequested(text:String, language:String, item:AacItem?, guide:Boolean) {}
        fun onAudioFileReady(file:File) {}
        fun onAudioFileReady(file:File, playbackRate:Float) { onAudioFileReady(file) }
        fun onAudioStopped() {}
        fun onSpeechStarted()
        fun onSpeechCompleted()
        fun onSpeechCancelled()
        fun onSpeechError()
    }

    private val speechCache = AacSpeechCache(context)
    private val speechCoordinator = AacSpeechCoordinator(
        speechCache,
        OpenAiAacSpeechApiClient(context),
        voiceIdProvider = { AacPatientVoiceSettings.voice(context, guide = false) },
        speedProvider = { AacPatientVoiceSettings.speed(context) }
    )
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            mainHandler.post { stopCurrentSpeech() }
        }
    }
    private val synthesisFiles = java.util.concurrent.ConcurrentHashMap<String, File>()
    private var temporaryPlayback: File? = null
    private var mediaPlayer: MediaPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var textToSpeech: TextToSpeech? = TextToSpeech(context, this)
    @Volatile private var released = false
    private var isTtsReady = false
    private var isTtsFailed = false
    private var pendingTextToSpeak: String? = null
    private var pendingLanguageCode: String = AacLanguageResolver.DEFAULT_LANGUAGE_CODE
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var speechRequestSerial = 0
    @Volatile
    private var isSpeechActive = false
    @Volatile
    private var hasMusicAudioFocus = false
    private var speechListener: SpeechListener? = null
    private var requestStartedAt=0L
    private var requestSelection = ""
    private var requestedVoice = "unknown"
    private var selectedLocal:String?=null
    private var explicitVoice=false
    private var requestedSpeed = 1.0
    private var requestedLanguage = "sl"
    private var requestedLocalOnly = false
    private var urgentUnavailable: (() -> Unit)? = null
    private var localRescue:(()->Boolean)?=null
    private var failedLocal:String?=null
    private var activeLocal:String?=null
    private data class PlaybackDetails(val source:String="review", val voice:String="unknown", val encodedSpeed:Double?=null, val rate:Float=1f)
    private fun currentRequest(serial:Int) = !released && serial==speechRequestSerial && requestSelection==AacPatientVoiceSettings.selectionToken(context)
    private fun playVerified(file:File?, voice:String=requestedVoice, source:String="cache_verified") =
        playAudioFileIfAvailable(file, PlaybackDetails(source, voice, requestedSpeed, SpeechPlaybackRate.factor(requestedSpeed,requestedSpeed).toFloat()))
    private fun playRetained(file:File?) = !explicitVoice && playAudioFileIfAvailable(file,
        PlaybackDetails("retained_unknown","unknown",null,SpeechPlaybackRate.factor(requestedSpeed,null).toFloat()))

    private fun logTechnical(tag: String, message: String) {
        val safe = com.rehab2.aac.TechnicalAudioEvent.redact(message)
        if (safe.isNotBlank()) android.util.Log.d(tag, safe)
    }
    override fun onInit(status: Int) {
        if (released) return
        traceAudio("TTS onInit status=$status")
        if (status != TextToSpeech.SUCCESS) {
            isTtsFailed = true
            isTtsReady = false
            traceAudio("TTS unavailable: init failed")
            if (pendingTextToSpeak != null) {
                pendingTextToSpeak = null
                notifySpeechError()
            }
            return
        }

        // Engine readiness is separate from the language of an individual request.
        isTtsReady = true
        isTtsFailed = false
        traceAudio("TTS available=$isTtsReady")
        textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                // Synthesis is silent. Playback alone reports speech start/ducks radio.
            }

            override fun onDone(utteranceId: String?) {
                val file = utteranceId?.let { synthesisFiles.remove(it) } ?: return
                mainHandler.post {
                    if (AacSpeechRequestPolicy.isCurrent(utteranceId, speechRequestSerial, released) && currentRequest(speechRequestSerial)) {
                        temporaryPlayback = file
                        if (!playAudioFileIfAvailable(file, PlaybackDetails("android_tts",textToSpeech?.voice?.name?:"local",requestedSpeed))) { file.delete(); notifySpeechError() }
                    } else file.delete()
                }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                utteranceId?.let { synthesisFiles.remove(it)?.delete() }
                postCurrentTtsCallback(utteranceId) { notifySpeechCancelled() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                utteranceId?.let { synthesisFiles.remove(it)?.delete() }
                postCurrentTtsCallback(utteranceId) { notifySpeechError() }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                utteranceId?.let { synthesisFiles.remove(it)?.delete() }
                postCurrentTtsCallback(utteranceId) { notifySpeechError() }
            }
        })
        if (isTtsReady) {
            pendingTextToSpeak?.let { text ->
                pendingTextToSpeak = null
                speakAndroidFallback(text, pendingLanguageCode)
            }
        }
    }

    fun localVoices(language:String):List<String> = textToSpeech?.voices.orEmpty()
        .filter{!it.isNetworkConnectionRequired && it.locale.language==language}.map{it.name}.sorted()

    fun setSpeechListener(listener: SpeechListener?) {
        speechListener = listener
    }

    fun playOrSpeak(item: AacItem) {
        playOrSpeak(item, AacLanguageResolver.DEFAULT_LANGUAGE_CODE)
    }

    fun playOrSpeak(item: AacItem, languageCode: String) {
        traceAudio("playOrSpeak itemId=${item.id} label=${item.labelSl}")
        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        val resolvedSpeech = resolveTileSpeechText(item, languageCode)
        val fallbackText = if (item.userEdited || item.locked || item.translationManualOverride) resolvedSpeech.text else
            AacPatientVoiceSettings.text(context, resolvedSpeech.text, resolvedSpeech.languageCode)
        val speechLanguageCode = resolvedSpeech.languageCode
        val requestSerial = beginSpeechRequest(false, speechLanguageCode)
        // An ID-only recording cannot prove which birthday/age it describes. Preserve the file,
        // but calculated age uses an exact-text cache or TTS, never an old age recording.
        val allowLegacyItemRecording=!AacPatientVoiceSettings.usesCalculatedAge(item)
        traceAudio("playOrSpeak resolvedText='${fallbackText.take(80)}'")
        if (fallbackText.isBlank()) {
            traceAudio("playOrSpeak missing speech text itemId=${item.id} language=$normalizedLanguage")
            notifySpeechError()
            return
        }
        speechListener?.onSpeechRequested(fallbackText, speechLanguageCode, item, false)
        if(selectedLocal!=null){speakAndroidFallback(fallbackText,speechLanguageCode);return}

        // Existing speech must work immediately, including offline. Exact reviewed
        // generation wins; personal/legacy item recordings are never overwritten.
        val speed = AacPatientVoiceSettings.speed(context)
        val exact = speechCache.getGeneratedSpeechFile(fallbackText, speechLanguageCode,
            AacPatientVoiceSettings.voice(context, false), speed)
        if (playVerified(exact)) return
        if (!hasUsableNetwork() && allowLegacyItemRecording && !AacPatientVoiceSettings.male(context) && speechLanguageCode == AacLanguageResolver.DEFAULT_LANGUAGE_CODE) {
            val saved = item.audioSl.takeIf { it.isNotBlank() }?.let { File(it) }
                ?.takeIf { it.isFile } ?: speechCache.getExistingCacheFile(item.id, speechLanguageCode)
            if (playRetained(saved)) {
                traceAudio("selected path=saved item audio; generation settings unverified itemId=${item.id}")
                return
            }
        }

        playGeneratedSpeechOrFallback(
            text = fallbackText,
            languageCode = speechLanguageCode,
            requestSerial = requestSerial,
            generatedLog = "AUDIO GENERATED: ${item.id}",
            timeoutMs = SPEECH_GENERATION_TIMEOUT_MS
        ) {
            if (allowLegacyItemRecording && !AacPatientVoiceSettings.male(context) && AacLanguageResolver.normalize(speechLanguageCode) == AacLanguageResolver.DEFAULT_LANGUAGE_CODE) {
                val directAudioFile = item.audioSl.takeIf { it.isNotBlank() }?.let { File(it) }
                if (playRetained(directAudioFile)) {
                    traceAudio("selected path=direct audio file=${directAudioFile?.absolutePath}")

                    return@playGeneratedSpeechOrFallback
                }

                val cachedAudioFile = speechCache.getExistingCacheFile(item.id, speechLanguageCode)
                if (playRetained(cachedAudioFile)) {
                    traceAudio("selected path=cached audio file=${cachedAudioFile?.absolutePath}")

                    return@playGeneratedSpeechOrFallback
                }
            } else {
                traceAudio("skip sl item audio cache for language=$speechLanguageCode itemId=${item.id}")
            }

            traceAudio("selected path=Android TTS fallback itemId=${item.id}")
            speakAndroidFallback(fallbackText, speechLanguageCode)
        }
    }

    fun speakText(text: String) {
        speakText(text, AacLanguageResolver.DEFAULT_LANGUAGE_CODE)
    }

    fun speakText(text: String, languageCode: String) {
        speakTextWithGenerationTimeout(text, languageCode, SPEECH_GENERATION_TIMEOUT_MS)
    }

    // Date text is fresh on each tap. An installed local voice avoids network latency.
    fun speakStatusText(text: String, languageCode: String) {
        val started=android.os.SystemClock.elapsedRealtime()
        val trimmed=AacPatientVoiceSettings.text(context,text,languageCode).trim()
        if(trimmed.isBlank())return
        val requestSerial=beginSpeechRequest(true,languageCode)
        speechListener?.onSpeechRequested(trimmed, languageCode, null, true)
        if(selectedLocal!=null){speakAndroidFallback(trimmed,languageCode);return}
        traceAudio("speakText called text='${trimmed.take(80)}' language=$languageCode statusLocalFirst=true")
        val config=AacPatientVoiceSettings.configuration(context, true)
        val voice=AacPatientVoiceSettings.voice(context,true)
        val cached=speechCache.getGeneratedSpeechFile(trimmed,languageCode,voice,config.normalizedSpeed())
        traceAudio("STATUS_TIMING cacheLookupMs=${android.os.SystemClock.elapsedRealtime()-started}")
        if(playVerified(cached,voice))return
        // Local synthesis does not wait behind network generation, weather or AI.
        if(!explicitVoice && isTtsReady && !isTtsFailed && configureTtsLanguage(languageCode)) {
            speakAndroidFallback(trimmed,languageCode);return
        }
        traceAudio("STATUS_TIMING noLocalVoice=true; network required on this device")
        playGeneratedSpeechOrFallback(trimmed,languageCode,requestSerial,"AUDIO GENERATED STATUS",
            voiceId=voice,timeoutMs=STATUS_SPEECH_GENERATION_TIMEOUT_MS,
            fallbackVoiceIds=AacPatientVoiceSettings.previousVoices(context,true)) {
            speakAndroidFallback(trimmed,languageCode)
        }
    }

    fun speakGuideText(text: String, languageCode: String) {
        speakTextWithGenerationTimeout(text, languageCode, STATUS_SPEECH_GENERATION_TIMEOUT_MS, guide = true)
    }

    fun speakPatientText(text: String, languageCode: String, item:AacItem? = null) {
        speakTextWithGenerationTimeout(text, languageCode, STATUS_SPEECH_GENERATION_TIMEOUT_MS, item = item)
    }

    /** Urgent communication never waits for a server. Keeps the same call microphone gate,
     * cancellation tokens, normalization and radio ducking as ordinary patient speech.
     */
    fun speakUrgentText(text: String, languageCode: String, item: AacItem? = null, unavailable: (() -> Unit)? = null) {
        val trimmed = AacPatientVoiceSettings.text(context,text,languageCode).trim()
        if(trimmed.isEmpty()){unavailable?.invoke();return}
        traceAudio("URGENT_SPEECH_REQUEST local_only=true")
        beginSpeechRequest(false,languageCode)
        requestedLocalOnly = true
        urgentUnavailable = unavailable
        speechListener?.onSpeechRequested(trimmed,languageCode,item,false)
        // Never start a network request from HELP. A verified cache hit for
        // the chosen web voice is also a valid offline first choice.
        if(selectedLocal==null && playVerified(speechCache.getGeneratedSpeechFile(trimmed,languageCode,requestedVoice,requestedSpeed))){
            localRescue={speakAndroidFallback(trimmed,languageCode);true}
            return
        }
        speakAndroidFallback(trimmed,languageCode)
    }

    private fun speakTextWithGenerationTimeout(text: String, languageCode: String, timeoutMs: Long, guide: Boolean = false, item:AacItem? = null) {
        val trimmed = AacPatientVoiceSettings.text(context, text, languageCode).trim()
        traceAudio("speakText called text='${trimmed.take(80)}' language=$languageCode")
        if (trimmed.isEmpty()) {
            traceAudio("speakText ignored: blank text")
            return
        }

        val requestSerial = beginSpeechRequest(guide, languageCode)
        speechListener?.onSpeechRequested(trimmed, languageCode, item, guide)
        if(selectedLocal!=null){speakAndroidFallback(trimmed,languageCode);return}

        playGeneratedSpeechOrFallback(
            text = trimmed,
            languageCode = languageCode,
            requestSerial = requestSerial,
            generatedLog = "AUDIO GENERATED",
            voiceId = AacPatientVoiceSettings.voice(context, guide),
            timeoutMs = timeoutMs,
            fallbackVoiceIds = AacPatientVoiceSettings.previousVoices(context,guide)
        ) {
            traceAudio("selected path=Android TTS fallback")
            speakAndroidFallback(trimmed, languageCode)
        }
    }

    fun playReviewFile(file: File, previewVoice:String?=null, previewSpeed:Double?=null, language:String="sl") {
        beginSpeechRequest(false, language)
        if(previewVoice!=null)requestedVoice=previewVoice
        if(previewSpeed!=null)requestedSpeed=previewSpeed
        if (!playAudioFileIfAvailable(file,PlaybackDetails("review",previewVoice?:"unknown",previewSpeed))) notifySpeechError()
    }

    fun stopCurrentSpeech() {
        nextSpeechRequestSerial()
        pendingTextToSpeak = null
        stopPlayback()
        textToSpeech?.stop()
    }

    fun interruptCurrentSpeechForNewInput() {
        nextSpeechRequestSerial()
        pendingTextToSpeak = null
        stopPlayback(notifyCancellation = false, restoreDuckingWhenSilent = true)
        textToSpeech?.stop()
    }

    private fun beginSpeechRequest(guide:Boolean=false, language:String="sl"): Int {
        requestSelection = AacPatientVoiceSettings.selectionToken(context)
        selectedLocal=AacPatientVoiceSettings.local(context,guide,language)
        explicitVoice=AacPatientVoiceSettings.explicit(context,guide)
        requestedVoice = selectedLocal ?: AacPatientVoiceSettings.voice(context,guide)
        requestedSpeed = AacPatientVoiceSettings.speed(context)
        requestedLanguage = AacLanguageResolver.normalize(language)
        requestedLocalOnly = false
        requestStartedAt=android.os.SystemClock.elapsedRealtime()
        // Invalidate old callbacks before stopping TTS; keep only the newest pending text.
        val serial = nextSpeechRequestSerial()
        pendingTextToSpeak = null
        stopPlayback(notifyCancellation = false, restoreDuckingWhenSilent = true)
        textToSpeech?.stop()
        return serial
    }

    private fun postCurrentTtsCallback(utteranceId: String?, callback: () -> Unit) {
        mainHandler.post {
            if (AacSpeechRequestPolicy.isCurrent(utteranceId, speechRequestSerial, released)) callback()
        }
    }

    private fun playGeneratedSpeechOrFallback(
        text: String,
        languageCode: String,
        requestSerial: Int,
        generatedLog: String,
        voiceId: String = AacPatientVoiceSettings.voice(context, guide = false),
        timeoutMs: Long = SPEECH_GENERATION_TIMEOUT_MS,
        fallbackVoiceIds: List<String> = AacPatientVoiceSettings.previousVoices(context,false),
        fallback: () -> Unit
    ) {
        val speed = AacPatientVoiceSettings.speed(context)
        val cached = speechCache.getGeneratedSpeechFile(text, languageCode, voiceId, speed)
        if (playVerified(cached,voiceId)) return
        val legacy = speechCache.getLegacyGeneratedSpeechFile(text, languageCode, voiceId, speed)
        if ((!hasUsableNetwork() || !AacSpeechApiConfig.read(context).isOpenAiEnabled()) && playRetained(legacy)) {
            traceAudio("legacy fallback: speed/settings unverified; immediate offline playback")
            return
        }
        val previousVoice=fallbackVoiceIds.asSequence().mapNotNull { oldVoice ->
            speechCache.getGeneratedSpeechFile(text,languageCode,oldVoice,speed)?.let { oldVoice to it }
        }.firstOrNull()
        val previousVoiceFile=previousVoice?.second
        fun savedFallback():Boolean {
            if(playVerified(previousVoiceFile,previousVoice?.first?:"unknown","previous_voice")) {
                traceAudio("previous voice fallback: retained offline recording; current voice not yet available")
                return true
            }
            return playRetained(legacy)
        }
        if(previousVoiceFile!=null && !hasUsableNetwork() && savedFallback())return
        val hasFallback = previousVoiceFile != null || legacy != null || (isTtsReady && configureTtsLanguage(languageCode))
        val responsiveTimeout = if (hasFallback) minOf(timeoutMs, SPEECH_GENERATION_TIMEOUT_MS) else timeoutMs
        showSpeechApiConfigIssueIfNeeded()
        traceAudio("speech generation requested serial=$requestSerial")
        val handled = AtomicBoolean(false)
        mainHandler.postDelayed({
            if (currentRequest(requestSerial) && handled.compareAndSet(false, true)) {
                traceAudio("speech generation timeout -> Android TTS fallback")
                if (!savedFallback()) fallback()
            }
        }, responsiveTimeout)
        Thread {
            val generatedAudioFile = speechCoordinator.getOrGenerateSpeechFile(
                text = text,
                languageCode = languageCode,
                voiceId = voiceId,
                speed = speed,
                allowLegacyFallback = false
            )

            mainHandler.post {
                if (!currentRequest(requestSerial)) {
                    traceAudio("speech generation ignored: stale serial=$requestSerial current=$speechRequestSerial")
                    return@post
                }
                if (!handled.compareAndSet(false, true)) {
                    traceAudio("speech generation ignored: fallback already used")
                    return@post
                }

                if (playVerified(generatedAudioFile,voiceId,"generated_verified")) {
                    if (generatedAudioFile == legacy) traceAudio("legacy fallback: speed/settings unverified")
                    else logTechnical(TAG, generatedLog)
                    traceAudio("selected path=generated audio file=${generatedAudioFile?.absolutePath}")
                    return@post
                }

                traceAudio("generated audio unavailable -> fallback")
                if (!savedFallback()) fallback()
            }
        }.start()
    }

    @Suppress("DEPRECATION") private fun hasUsableNetwork():Boolean = runCatching {
        (context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).activeNetworkInfo?.isConnected==true
    }.getOrDefault(true)

    private fun showSpeechApiConfigIssueIfNeeded() {
        val configFile = AacSpeechApiConfig.getConfigFile(context)
        if (!configFile.exists() || !configFile.isFile || configFile.length() <= 0L) {
            AacSpeechApiConfig.ensureExampleConfigFile(context)
            logTechnical(TAG, AacSpeechApiConfig.readDiagnostics(context))
            traceAudio("Speech API config missing")
            Toast.makeText(context, com.rehab2.settings.L10n.uiText(context, "audio.configMissing"), Toast.LENGTH_SHORT).show()
            return
        }

        val config = AacSpeechApiConfig.read(context)
        logTechnical(TAG, AacSpeechApiConfig.readDiagnostics(context))
        if (config.enabled && config.apiKey.isBlank()) {
            traceAudio("Speech API enabled but API key missing")
            Toast.makeText(context, com.rehab2.settings.L10n.uiText(context, "audio.keyMissing"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun savedSpeech(text:String,language:String):Boolean {
        // Only exact phrase/language matches. Never reuse an ID-only recording.
        val voices=listOf(AacPatientVoiceSettings.voice(context,false)) + if(requestedLocalOnly) AacPatientVoiceSettings.previousVoices(context,false) else AacPatientVoiceSettings.voices
        for(speed in listOf(requestedSpeed,0.88,1.0,0.75,1.25).distinct()){
            val rate=requestedSpeed/speed
            if(rate !in 0.25..4.0)continue
            for(voice in voices.distinct()){
                val file=speechCache.getGeneratedSpeechFile(text,language,voice,speed)?:continue
                if(playAudioFileIfAvailable(file,PlaybackDetails("previous_voice",voice,speed,rate.toFloat())))return true
            }
        }
        if(requestedLocalOnly)return false
        val legacy=speechCache.getLegacyGeneratedSpeechFile(text,language,voices.first(),requestedSpeed)
        return playAudioFileIfAvailable(legacy,PlaybackDetails("retained_unknown","unknown",null,requestedSpeed.toFloat()))
    }

    private fun speakAndroidFallback(text: String, languageCode: String) {
        if (released) return
        val ticket=speechRequestSerial
        localRescue={
            if(!currentRequest(ticket))false else if(activeLocal!=null && failedLocal==null){
                failedLocal=activeLocal
                // Give a different local voice a fresh synthesis ID. Late callbacks
                // from the failed voice must not cancel the replacement.
                speechRequestSerial++
                speakAndroidFallback(text,languageCode)
                true
            }else savedSpeech(text,languageCode)
        }
        if (isTtsReady && !configureTtsLanguage(languageCode)) {
            val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
            traceAudio("Android TTS fallback unavailable language=$normalizedLanguage")
            Toast.makeText(context, com.rehab2.settings.L10n.uiText(context, "audio.languageMissing", "language" to normalizedLanguage), Toast.LENGTH_SHORT).show()
            notifySpeechError()
            return
        }
        speak(text, languageCode)
    }

    private fun playAudioFileIfAvailable(audioFile: File?, details:PlaybackDetails=PlaybackDetails()): Boolean {
        if (audioFile == null || !audioFile.isFile) return false
        val serial = speechRequestSerial
        playbackPreparation.execute {
            if (!currentRequest(serial)) return@execute
            val preparationStarted = android.os.SystemClock.elapsedRealtime()
            val prepared = runCatching { SpeechPlaybackPreparation.prepare(context, audioFile) { currentRequest(serial) } }
            mainHandler.post {
                if (!currentRequest(serial)) return@post
                traceAudio("Speech preparation elapsedMs=${android.os.SystemClock.elapsedRealtime()-preparationStarted}; success=${prepared.isSuccess}")
                if (prepared.isFailure) traceAudio("Speech leveling unavailable; original retained, level unverified")
                if (!playPreparedAudioFile(prepared.getOrDefault(audioFile),details)) notifySpeechError()
            }
        }
        return true
    }

    private fun playPreparedAudioFile(audioFile: File?, details:PlaybackDetails): Boolean {
        if (audioFile == null || !audioFile.exists() || !audioFile.isFile) {
            traceAudio("audio file unavailable=${audioFile?.absolutePath}")
            return false
        }

        return try {
            val serial = speechRequestSerial
            val player = MediaPlayer()
            mediaPlayer = player
            player.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            player.setDataSource(audioFile.absolutePath)
            player.setOnCompletionListener { completed ->
                if (mediaPlayer !== completed || serial != speechRequestSerial || released) return@setOnCompletionListener
                releaseMediaPlayer()
                notifySpeechCompleted()
            }
            player.setOnErrorListener { failed, _, _ ->
                if (mediaPlayer !== failed || serial != speechRequestSerial || released) return@setOnErrorListener true
                releaseMediaPlayer()
                notifySpeechError()
                true
            }
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared || !currentRequest(serial)) { if(mediaPlayer===prepared)stopCurrentSpeech(); return@setOnPreparedListener }
                val decided = AtomicBoolean(false)
                val allowedToStart: (Boolean) -> Unit = { allowed ->
                    if (decided.compareAndSet(false, true)) {
                        val deliver = Runnable {
                            if (mediaPlayer === prepared && currentRequest(serial)) {
                                if (allowed) startPreparedSpeech(prepared, audioFile, serial, details)
                                else { releaseMediaPlayer(); notifySpeechError() }
                            } else if(mediaPlayer===prepared) stopCurrentSpeech()
                        }
                        if (Looper.myLooper() == Looper.getMainLooper()) deliver.run() else mainHandler.post(deliver)
                    }
                }
                try { speechListener?.beforeAudioPlayback(allowedToStart) ?: allowedToStart(true) }
                catch (_: Exception) { allowedToStart(false) }
            }
            player.prepareAsync()
            true
        } catch (error: Exception) {
            traceAudio("audio file play error=${error.javaClass.simpleName}")
            releaseMediaPlayer()
            false
        }
    }

    private fun startPreparedSpeech(prepared: MediaPlayer, audioFile: File, serial: Int, details:PlaybackDetails) {
        try {
                    applySpeechLoudness(prepared)
                    // The call owns communication focus; transient media focus must not duck it.
                    if (speechListener?.handlesCommunicationAudio() != true) requestMusicAudioFocus()
                    RadioDuckingCoordinator.duckForSpeech(context, this)
                    com.rehab2.aac.LiveTestSession.record("speech_will_start")
                    speechListener?.onAudioFileReady(audioFile, details.rate)
                    if(details.rate!=1f) prepared.playbackParams=android.media.PlaybackParams().allowDefaults()
                        .setAudioFallbackMode(android.media.PlaybackParams.AUDIO_FALLBACK_MODE_FAIL).setPitch(1f).setSpeed(details.rate)
                    prepared.start()
                    SpeechPlaybackDiagnostic.record(context,requestedVoice,details.voice,requestedSpeed,details.encodedSpeed,details.rate,requestedLanguage,details.source)
                    if(!requestedLocalOnly && details.source=="retained_unknown") Toast.makeText(context,com.rehab2.settings.L10n.uiText(context,"speech.retained"),Toast.LENGTH_LONG).show()
                    else if(!requestedLocalOnly && (details.source=="previous_voice" || (details.source=="android_tts" && selectedLocal!=details.voice))) Toast.makeText(context,
                        com.rehab2.settings.L10n.uiText(context,"speech.fallback","voice" to details.voice),Toast.LENGTH_LONG).show()
                    traceAudio("SPEECH_TIMING playerStartMs=${android.os.SystemClock.elapsedRealtime()-requestStartedAt}; callback not acoustic measurement")
                    val playSerial=serial
                    fun observeProgress(attempt:Int) {
                        if(mediaPlayer!==prepared || playSerial!=speechRequestSerial || released)return
                        val position=runCatching { prepared.currentPosition }.getOrDefault(0)
                        if(position>0)traceAudio("SPEECH_TIMING firstPositionMs=${android.os.SystemClock.elapsedRealtime()-requestStartedAt}; mediaPosition=$position; not acoustic")
                        else if(attempt<50)mainHandler.postDelayed({observeProgress(attempt+1)},10)
                    }
                    observeProgress(0)
                    notifySpeechStarted()
                } catch (_: Exception) {
                    releaseMediaPlayer()
                    notifySpeechError()
                }
    }

    private fun configureTtsLanguage(languageCode: String): Boolean {
        val tts = textToSpeech ?: return false
        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        val ttsLanguageTag = AacLanguageResolver.ttsLanguageTag(languageCode)
        val selectedResult = runCatching{tts.setLanguage(Locale.forLanguageTag(ttsLanguageTag))}.getOrDefault(TextToSpeech.ERROR)
        if(requestedLocalOnly || selectedLocal!=null || failedLocal!=null) {
            activeLocal=null
            val language=Locale.forLanguageTag(ttsLanguageTag).language
            val choices=runCatching { tts.voices.orEmpty().filter {
                !it.isNetworkConnectionRequired && it.locale.language==language && it.name!=failedLocal
            }.sortedWith(compareByDescending<android.speech.tts.Voice>{it.name==selectedLocal}.thenByDescending{it.quality}) }.getOrDefault(emptyList())
            for(voice in choices){
                if(runCatching{tts.setVoice(voice)==TextToSpeech.SUCCESS &&
                    tts.voice?.name==voice.name && tts.voice?.locale?.language==language && tts.voice?.isNetworkConnectionRequired==false &&
                    tts.setPitch(1f)==TextToSpeech.SUCCESS}.getOrDefault(false)){
                    activeLocal=voice.name
                    return true
                }
            }
            traceAudio("URGENT_LOCAL_VOICE_UNAVAILABLE language=$normalizedLanguage")
            return false
        }
        if(isLanguageUsable(selectedResult)) {
            tts.voices?.filter { !it.isNetworkConnectionRequired && it.locale.language==Locale.forLanguageTag(ttsLanguageTag).language }
                ?.maxByOrNull { it.quality }?.let { tts.voice=it }
            tts.setPitch(1f)
        }
        logTechnical(TAG, "TTS language selected=$normalizedLanguage tag=$ttsLanguageTag result=$selectedResult")
        traceAudio("TTS language selected=$normalizedLanguage tag=$ttsLanguageTag result=$selectedResult")
        traceAudio("TTS voice selected=${tts.voice?.name ?: "unknown"} locale=${tts.voice?.locale?.toLanguageTag() ?: "unknown"}")
        if (isLanguageUsable(selectedResult)) {
            return true
        }
        if (normalizedLanguage == "uk") {
            Log.w(TAG, "Ukrainian TTS locale unsupported tag=$ttsLanguageTag result=$selectedResult")
            traceAudio("WARNING Ukrainian TTS locale unsupported tag=$ttsLanguageTag result=$selectedResult")
            return false
        }

        val slovenianResult = tts.setLanguage(Locale("sl"))
        logTechnical(TAG, "TTS language sl result=$slovenianResult")
        traceAudio("TTS language sl result=$slovenianResult")
        if (isLanguageUsable(slovenianResult)) {
            return true
        }

        // Never read Slovenian text using the device's unrelated default language.
        return false
    }

    private fun isLanguageUsable(result: Int): Boolean {
        return result != TextToSpeech.ERROR &&
            result != TextToSpeech.LANG_MISSING_DATA &&
            result != TextToSpeech.LANG_NOT_SUPPORTED
    }

    private fun speak(text: String, languageCode: String) {
        if (!isTtsReady && !isTtsFailed) {
            pendingTextToSpeak = text
            pendingLanguageCode = AacLanguageResolver.normalize(languageCode)
            traceAudio("TTS not ready; queued text")
            val serial=speechRequestSerial
            mainHandler.postDelayed({
                if(currentRequest(serial) && pendingTextToSpeak!=null){
                    pendingTextToSpeak=null
                    notifySpeechError()
                }
            },if(requestedLocalOnly)900L else 2500L)

            return
        }

        if (isTtsFailed) {
            traceAudio("TTS unavailable before speak")
            Toast.makeText(context, com.rehab2.settings.L10n.uiText(context, "audio.unavailable"), Toast.LENGTH_SHORT).show()
            notifySpeechError()
            return
        }

        traceAudio("TTS speak request text='${text.take(80)}' language=${AacLanguageResolver.normalize(languageCode)} voice=${textToSpeech?.voice?.name ?: "unknown"}")

        val utteranceId = "aac_${speechRequestSerial}"
        val file = runCatching { File.createTempFile("aac-tts-", ".wav", context.cacheDir) }.getOrNull()
        if (file == null) { notifySpeechError(); return }
        synthesisFiles[utteranceId] = file
        val result = runCatching {
            val rate = textToSpeech?.setSpeechRate(requestedSpeed.toFloat())
            if (rate != TextToSpeech.SUCCESS) TextToSpeech.ERROR
            else textToSpeech?.synthesizeToFile(text, Bundle(), file, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) synthesisFiles.remove(utteranceId)?.delete()
        mainHandler.postDelayed({
            if (synthesisFiles.remove(utteranceId) != null) {
                if (AacSpeechRequestPolicy.isCurrent(utteranceId, speechRequestSerial, released) && currentRequest(speechRequestSerial)) {
                    textToSpeech?.stop()
                    notifySpeechError()
                }
                file.delete()
            }
        }, STATUS_SPEECH_GENERATION_TIMEOUT_MS)
        when (result) {
            TextToSpeech.SUCCESS -> {
                logTechnical(TAG, "TTS synthesis accepted")
                traceAudio("TTS speak OK")
            }
            TextToSpeech.ERROR -> {
                Log.e(TAG, "TTS synthesis failed")
                traceAudio(com.rehab2.settings.L10n.uiText(context, "audio.error"))
                notifySpeechError()
                Toast.makeText(context, com.rehab2.settings.L10n.uiText(context, "audio.error"), Toast.LENGTH_SHORT).show()
            }
            else -> {
            Log.e(TAG, "TTS speak unavailable")
                traceAudio("TTS speak unavailable result=$result")
                notifySpeechError()
                Toast.makeText(context, com.rehab2.settings.L10n.uiText(context, "audio.error"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestMusicAudioFocus() {
        val result = audioManager.requestAudioFocus(
            audioFocusChangeListener,
            AudioManager.STREAM_MUSIC,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        )
        hasMusicAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        traceAudio("audio focus request result=$result granted=$hasMusicAudioFocus")
    }

    @Suppress("DEPRECATION")
    private fun abandonMusicAudioFocus() {
        if (!hasMusicAudioFocus) return
        audioManager.abandonAudioFocus(audioFocusChangeListener)
        hasMusicAudioFocus = false
        traceAudio("audio focus abandoned")
    }

    private fun resolveTileSpeechText(
        item: AacItem,
        languageCode: String
    ): AacLocalizedTextResolver.ResolvedSpeechText {
        val resolvedSpeech = AacLocalizedTextResolver.resolveSpeakTextResult(item, languageCode)
        val resolvedText = resolvedSpeech.text
        if (resolvedSpeech.usedLanguageFallback) {
            traceAudio("speech language fallback itemId=${item.id} language=${resolvedSpeech.languageCode}")
        }
        if (item.userEdited || item.locked || item.translationManualOverride || resolvedSpeech.usedLanguageFallback) return resolvedSpeech
        val text = AacDrinkVocabulary.tile(resolvedText, languageCode) ?: resolvedText
        return resolvedSpeech.copy(text = text)
    }

    fun release() {
        released = true
        stopCurrentSpeech()
        textToSpeech?.stop()
        textToSpeech?.setOnUtteranceProgressListener(null)
        textToSpeech?.shutdown()
        textToSpeech = null
        synthesisFiles.values.forEach { it.delete() }
        synthesisFiles.clear()
        isTtsReady = false
        speechListener = null
    }

    private fun stopPlayback(
        notifyCancellation: Boolean = true,
        restoreDuckingWhenSilent: Boolean = false
    ) {
        val hadActiveSpeech = mediaPlayer != null || isSpeechActive
        val shouldNotifyCancelled = notifyCancellation && hadActiveSpeech
        mediaPlayer?.stopSafely()
        releaseMediaPlayer()
        // Silent UI interruption must still release the call microphone gate.
        speechListener?.onAudioStopped()
        if (shouldNotifyCancelled) {
            notifySpeechCancelled()
        } else {
            // Silent navigation suppresses UI callbacks, not the capture echo gate's end event.
            if (hadActiveSpeech) com.rehab2.aac.LiveTestSession.record("speech_cancelled")
            isSpeechActive = false
            abandonMusicAudioFocus()
            runCatching { RadioDuckingCoordinator.restoreAfterSpeech(this) }
        }
    }

    private fun nextSpeechRequestSerial(): Int {
        localRescue=null
        failedLocal=null
        activeLocal=null
        urgentUnavailable = null
        speechRequestSerial += 1
        return speechRequestSerial
    }

    private fun releaseMediaPlayer() {
        releaseLoudnessEnhancer()
        mediaPlayer?.release()
        mediaPlayer = null
        temporaryPlayback?.delete()
        temporaryPlayback = null
    }

    private fun applySpeechLoudness(player: MediaPlayer) {
        releaseLoudnessEnhancer()
        // A single sample-domain pass handles all sources. No device-dependent second boost.
        player.setVolume(1f, 1f)
    }

    private fun releaseLoudnessEnhancer() {
        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null
    }

    private fun notifySpeechStarted() {
        localRescue=null
        com.rehab2.aac.LiveTestSession.record("sound_start")
        isSpeechActive = true
        runCatching { RadioDuckingCoordinator.duckForSpeech(context, this) }
        logTechnical(TAG, "SPEECH_STARTED")
        traceAudio("onSpeechStarted")
        postSpeechCallback { it.onSpeechStarted() }
    }

    private fun notifySpeechCompleted() {
        urgentUnavailable = null
        com.rehab2.aac.LiveTestSession.record("playback_end")
        if (!isSpeechActive) return
        isSpeechActive = false
        abandonMusicAudioFocus()
        runCatching { RadioDuckingCoordinator.restoreAfterSpeech(this) }
        logTechnical(TAG, "SPEECH_COMPLETED")
        traceAudio("onSpeechCompleted")
        postSpeechCallback { it.onSpeechCompleted() }
    }

    private fun notifySpeechCancelled() {
        com.rehab2.aac.LiveTestSession.record("speech_cancelled")
        isSpeechActive = false
        abandonMusicAudioFocus()
        runCatching { RadioDuckingCoordinator.restoreAfterSpeech(this) }
        logTechnical(TAG, "SPEECH_CANCELLED")
        traceAudio("onSpeechCancelled")
        postSpeechCallback { it.onSpeechCancelled() }
    }

    private fun notifySpeechError() {
        val serial=speechRequestSerial
        val rescue=localRescue
        localRescue=null
        if(rescue!=null && currentRequest(serial) && runCatching{rescue()}.getOrDefault(false))return
        val warn=urgentUnavailable
        urgentUnavailable=null
        if(warn!=null)mainHandler.post{if(!released && serial==speechRequestSerial)warn()}
        com.rehab2.aac.LiveTestSession.record("speech_error")
        isSpeechActive = false
        abandonMusicAudioFocus()
        runCatching { RadioDuckingCoordinator.restoreAfterSpeech(this) }
        logTechnical(TAG, "SPEECH_ERROR")
        traceAudio("notifySpeechError called")
        postSpeechCallback { it.onSpeechError() }
    }

    private fun traceAudio(message: String) {
        val safe = TechnicalAudioEvent.redact(message)
        if (safe.isBlank()) return
        logTechnical(TAG, safe)
        val event = "AAC $safe"
        appendAudioDiagnosticEvent(event)
        audioDebug(event)
    }

    private fun appendAudioDiagnosticEvent(event: String) {
        val prefs = TechnicalAudioPreferences.forPatient(context)
        val existing = prefs.getString(KEY_AUDIO_EVENTS, "[]").orEmpty()
        val sourceArray = runCatching { JSONArray(existing) }.getOrElse { JSONArray() }
        val events = mutableListOf<JSONObject>()
        for (index in 0 until sourceArray.length()) {
            sourceArray.optJSONObject(index)?.let(events::add)
        }
        events += JSONObject()
            .put("timestamp", System.currentTimeMillis())
            .put("event", event.take(180))
        val targetArray = JSONArray()
        events.takeLast(AUDIO_EVENT_LIMIT).forEach { targetArray.put(it) }
        prefs.edit().putString(KEY_AUDIO_EVENTS, targetArray.toString()).apply()
    }

    private fun postSpeechCallback(callback: (SpeechListener) -> Unit) {
        val serial = speechRequestSerial
        val deliver = {
            if (!released && serial == speechRequestSerial) speechListener?.let(callback)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) deliver() else mainHandler.post { deliver() }
    }

    private fun MediaPlayer.stopSafely() {
        try {
            if (isPlaying) {
                stop()
            }
        } catch (_: IllegalStateException) {
        }
    }

    private companion object {
        const val TAG = "AacAudioPlayer"
        private val playbackPreparation = java.util.concurrent.Executors.newSingleThreadExecutor()
        const val SPEECH_GENERATION_TIMEOUT_MS = 1800L
        const val STATUS_SPEECH_GENERATION_TIMEOUT_MS = 30_000L
        const val PREFS_AUDIO_DIAGNOSTICS = "audio_diagnostics"
        const val KEY_AUDIO_EVENTS = "audio_events"
        const val AUDIO_EVENT_LIMIT = 20
    }
}
