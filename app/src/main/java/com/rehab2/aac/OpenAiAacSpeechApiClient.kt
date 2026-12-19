package com.rehab2.aac

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class OpenAiAacSpeechApiClient(context: Context, private val previewConfig: AacSpeechApiConfig? = null) : AacSpeechApiClient {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val httpClient = OkHttpClient.Builder().retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    override fun generateSpeech(
        text: String,
        languageCode: String,
        voiceId: String,
        speed: Double
    ): ByteArray? {
        val config = previewConfig ?: AacSpeechApiConfig.read(appContext)
        if (!config.isOpenAiEnabled()) {
            return null
        }

        val trimmedText = text.trim()
        if (trimmedText.isEmpty()) return null

        return try {
            val requestJson = JSONObject().apply {
                put("model", config.normalizedModel())
                put("input", trimmedText)
                put("voice", voiceId.trim().ifBlank { config.normalizedVoiceId() })
                put("speed", speed.coerceIn(0.25, 4.0))
                if (config.normalizedModel().startsWith("gpt-"))
                    put("instructions", AacSpeechPronunciationPolicy.instructions(languageCode))
                put("response_format", config.normalizedResponseFormat())
            }

            val request = Request.Builder()
                .url(buildEndpoint(config.normalizedBaseUrl(), "v1/audio/speech"))
                .header("Authorization", "Bearer ${config.apiKey}")
                .header("Content-Type", "application/json")
                .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            if(!com.rehab2.rehabilitation.DirectSpeechUsage.attempted(appContext,trimmedText.codePointCount(0,trimmedText.length))){
                mainHandler.post { Toast.makeText(appContext,com.rehab2.settings.L10n.uiText(appContext,"cost.reached"),Toast.LENGTH_SHORT).show() }
                return null
            }
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "OpenAI speech failed: HTTP ${response.code}")
                    showFailureToast()
                    return null
                }

                val bytes = response.body?.bytes()
                if (bytes == null || bytes.size <= MIN_AUDIO_BYTES) {
                    Log.e(TAG, "OpenAI speech failed: empty audio response")
                    showFailureToast()
                    null
                } else {
                    Log.d(TAG, "OPENAI SPEECH OK bytes=${bytes.size}")
                    bytes
                }
            }
        } catch (error: Exception) {
            Log.e(TAG, "OpenAI speech failed: ${error.javaClass.simpleName}")
            showFailureToast()
            null
        }
    }

    private fun showFailureToast() {
        mainHandler.post {
            Toast.makeText(appContext, com.rehab2.settings.L10n.uiText(appContext, "audio.providerError"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildEndpoint(baseUrl: String, path: String): String {
        val base = baseUrl.trim().trimEnd('/')
        val cleanPath = path.trim().trimStart('/')
        if (base.endsWith("/v1")) {
            return "$base/${cleanPath.removePrefix("v1/")}"
        }
        return "$base/$cleanPath"
    }

    private fun languageInstructions(languageCode: String): String {
        return when (AacLanguageResolver.normalize(languageCode)) {
            "uk", "ua" -> "Speak clearly in Ukrainian."
            "en" -> "Speak clearly in English."
            "de" -> "Speak clearly in German."
            "hr" -> "Speak clearly in Croatian."
            "sr" -> "Speak clearly in Serbian."
            else -> AacSpeechPronunciationPolicy.SLOVENIAN_INSTRUCTIONS
        }
    }

    private companion object {
        const val TAG = "OpenAiAacSpeech"
        const val MIN_AUDIO_BYTES = 1024
    }
}
