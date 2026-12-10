package com.rehab2.aac

import android.content.Context
import android.media.MediaMetadataRetriever
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

class AacSpeechCache(private val context: Context) {
    private val owner = AacPatientImages.store(context).currentPatientId()
    private val legacyOwner = AacPatientImages.store(context).ownsLegacyImages(owner)
    internal val namespace: String get() = "${context.filesDir.absolutePath}:$owner"
    private fun currentOwner() = AacPatientImages.store(context).currentPatientId() == owner
    internal fun generationIdentity(language: String) = AacSpeechApiConfig.read(context).generationIdentity(language)
    fun getCacheMp3File(itemId: String): File? = getCacheFile(itemId, "mp3")

    fun getCacheWavFile(itemId: String): File? = getCacheFile(itemId, "wav")

    fun getExistingCacheFile(
        itemId: String,
        languageCode: String = AacLanguageResolver.DEFAULT_LANGUAGE_CODE
    ): File? {
        if (!legacyOwner || !currentOwner()) return null
        if (AacLanguageResolver.normalize(languageCode) != AacLanguageResolver.DEFAULT_LANGUAGE_CODE) {
            return null
        }

        val mp3File = getCacheMp3File(itemId)
        if (mp3File != null && mp3File.exists() && mp3File.isFile) {
            return mp3File
        }

        val wavFile = getCacheWavFile(itemId)
        return if (wavFile != null && wavFile.exists() && wavFile.isFile) wavFile else null
    }

    fun getGeneratedSpeechFile(
        text: String,
        languageCode: String,
        voiceId: String,
        speed: Double
    ): File? {
        val cacheFile = getGeneratedSpeechCacheFile(text, languageCode, voiceId, speed) ?: return null
        return if (cacheFile.exists() && cacheFile.isFile && cacheFile.length() > 0L) {
            cacheFile
        } else {
            null
        }
    }

    fun saveGeneratedSpeech(
        text: String,
        languageCode: String,
        voiceId: String,
        speed: Double,
        audioBytes: ByteArray,
        replaceVerified: Boolean = false
    ): File? {
        if (audioBytes.isEmpty()) return null

        val cacheFile = getGeneratedSpeechCacheFile(text, languageCode, voiceId, speed) ?: return null
        if (!replaceVerified && cacheFile.exists() && cacheFile.isFile && cacheFile.length() > 0L) {
            return cacheFile
        }

        val parentDir = cacheFile.parentFile
        if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs()) {
            return null
        }

        val pending = File.createTempFile("speech-", ".mp3", parentDir)
        return try {
            FileOutputStream(pending).use { stream ->
                stream.write(audioBytes)
                stream.fd.sync()
            }
            // HTTP success/byte count alone does not prove that this is playable audio.
            val metadata = MediaMetadataRetriever()
            val valid = try {
                metadata.setDataSource(pending.absolutePath)
                (metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) > 0L
            } finally { metadata.release() }
            if (!valid) return null
            if (replaceVerified) SpeechPlaybackPreparation.prepare(context, pending) { true }
            synchronized(AacSpeechCache::class.java) {
                if (replaceVerified) {
                    // Copy first; an interrupted replacement leaves the playable original in place.
                    if (cacheFile.isFile) {
                        val backup = File(cacheFile.path + ".previous")
                        val backupPending = File(cacheFile.path + ".previous.pending")
                        cacheFile.inputStream().use { input -> FileOutputStream(backupPending).use { output -> input.copyTo(output); output.fd.sync() } }
                        android.system.Os.rename(backupPending.path, backup.path)
                    }
                    android.system.Os.rename(pending.path, cacheFile.path)
                    cacheFile
                } else if (cacheFile.isFile && cacheFile.length() > 0L) cacheFile
                else if (pending.renameTo(cacheFile)) cacheFile else null
            }
        } catch (_: Exception) {
            null
        } finally {
            pending.delete()
        }
    }

    /** Explicit rollback of this generated identity only; personal recordings are never touched. */
    fun restorePrevious(text: String, languageCode: String, voiceId: String, speed: Double): File? {
        val target = getGeneratedSpeechCacheFile(text, languageCode, voiceId, speed) ?: return null
        val previous = File(target.path + ".previous")
        if (!previous.isFile) return null
        return runCatching { saveGeneratedSpeech(text, languageCode, voiceId, speed, previous.readBytes(), true) }.getOrNull()
    }

    // Keep existing recordings available when regeneration cannot reach the service.
    fun getLegacyGeneratedSpeechFile(
        text: String,
        languageCode: String,
        voiceId: String,
        speed: Double
    ): File? {
        // 840 pronunciation-aware and pre-840 identities are offline fallback only.
        val texts = listOf(text) + AacTextCorrections842.previousSpeech(text, AacLanguageResolver.normalize(languageCode))
        return texts.flatMap { previousText -> listOf(false, true).mapNotNull {
            getGeneratedSpeechCacheFile(previousText, languageCode, voiceId, speed, legacy = it, previous = true)
        }
        }.firstOrNull { it.isFile && it.length() > 0L }
    }

    private fun getCacheFile(itemId: String, extension: String): File? {
        val normalizedItemId = itemId.trim()
        if (normalizedItemId.isBlank()) {
            return null
        }

        if (!currentOwner()) return null
        val audioDir = if (legacyOwner) AacLocalStorage.getAudioSlDir(context) ?: return null
            else File(context.filesDir, "NovaRehab2/aac/patients/$owner/audio/sl")
        return File(audioDir, "$normalizedItemId.$extension")
    }

    private fun getGeneratedSpeechCacheFile(
        text: String,
        languageCode: String,
        voiceId: String,
        speed: Double,
        legacy: Boolean = false,
        previous: Boolean = false
    ): File? {
        if (!currentOwner()) return null
        val normalizedText = text.trim()
        if (normalizedText.isBlank()) return null

        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        val normalizedVoice = normalizeVoiceId(voiceId)
        val normalizedSpeed = normalizeSpeed(speed)
        val normalizedHashText = normalizeTextForHash(normalizedText)
        val legacyIdentity = "$normalizedLanguage|$normalizedVoice|$normalizedSpeed|$normalizedHashText"
        val cacheIdentity = if (previous) {
            if (legacy) legacyIdentity else AacSpeechPronunciationPolicy.cacheIdentity(normalizedLanguage, legacyIdentity)
        } else org.json.JSONArray(listOf(normalizedLanguage, voiceId.trim(), speed.toString(),
            normalizedText, generationIdentity(normalizedLanguage))).toString()
        val hash = sha256(cacheIdentity)
        val audioDir = File(
            context.filesDir,
            if (legacyOwner) "NovaRehab2/aac/audio/generated/$normalizedLanguage/$normalizedVoice"
            else "NovaRehab2/aac/patients/$owner/audio/generated/$normalizedLanguage/$normalizedVoice"
        )
        return File(audioDir, "$hash.mp3")
    }

    private fun normalizeTextForHash(value: String): String {
        return value.trim().replace(Regex("\\s+"), " ")
    }

    private fun normalizeVoiceId(value: String): String {
        return value.trim()
            .ifBlank { DEFAULT_VOICE_ID }
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
    }

    private fun normalizeSpeed(value: Double): String {
        return "%.2f".format(java.util.Locale.ROOT, value.coerceIn(0.25, 4.0))
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    private companion object {
        const val DEFAULT_VOICE_ID = "default"
    }
}
