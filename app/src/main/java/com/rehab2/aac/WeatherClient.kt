package com.rehab2.aac

import android.util.Log
import android.content.Context
import com.rehab2.settings.L10n
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

object WeatherClient {
    private const val TIMEOUT_MS = 1800
    private const val TAG = "WeatherClient"

    fun fetchOrientationSentence(
        context: Context,
        sourceUrl: String,
        languageCode: String = AacLanguageResolver.DEFAULT_LANGUAGE_CODE
    ): String? {
        L10n.init(context)
        if (AacLanguageResolver.normalize(languageCode) !in L10n.supported()) return null
        if (sourceUrl.isBlank()) {
            logWeatherFailure()
            return null
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(sourceUrl).openConnection() as? HttpURLConnection)?.apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                requestMethod = "GET"
                useCaches = false
            }
            val activeConnection = connection ?: return null
            val responseCode = activeConnection.responseCode
            if (responseCode !in 200..299) {
                logWeatherFailure()
                return null
            }

            val body = activeConnection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseOpenMeteo(body, languageCode).also { sentence ->
                Log.d(TAG, "STATUS_ORIENTATION weatherFetchOk=${sentence != null}")
            }
        } catch (_: Exception) {
            logWeatherFailure()
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun fetchCompactStatus(context: Context, sourceUrl: String, languageCode: String): String? {
        L10n.init(context)
        if (sourceUrl.isBlank()) {
            return null
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(sourceUrl).openConnection() as? HttpURLConnection)?.apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                requestMethod = "GET"
                useCaches = false
            }
            val activeConnection = connection ?: return null
            if (activeConnection.responseCode !in 200..299) {
                return null
            }

            val body = activeConnection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseOpenMeteoCompact(body, languageCode)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseOpenMeteo(body: String, languageCode: String): String? {
        val root = JSONObject(body)
        val current = root.optJSONObject("current")
            ?: root.optJSONObject("current_weather")
            ?: run {
                Log.d(TAG, "STATUS_ORIENTATION temperature=null")
                Log.d(TAG, "STATUS_ORIENTATION weatherCode=null")
                return null
            }
        val temperature = when {
            current.has("temperature_2m") -> current.optDouble("temperature_2m")
            current.has("temperature") -> current.optDouble("temperature")
            else -> Double.NaN
        }
        if (!temperature.isFinite()) {
            Log.d(TAG, "STATUS_ORIENTATION temperature=null")
            Log.d(TAG, "STATUS_ORIENTATION weatherCode=null")
            return null
        }

        val weatherCode = when {
            current.has("weather_code") -> current.optInt("weather_code")
            current.has("weathercode") -> current.optInt("weathercode")
            else -> null
        }
        Log.d(TAG, "STATUS_ORIENTATION temperature=${temperature.roundToInt()}")
        Log.d(TAG, "STATUS_ORIENTATION weatherCode=$weatherCode")
        val language = AacLanguageResolver.normalize(languageCode)
        if (language !in L10n.supported()) return null
        val description = when (weatherCode) {
            0 -> "clear"
            1, 2, 3 -> "cloud"
            45, 48 -> "fog"
            51, 53, 55 -> "drizzle"
            61, 63, 65 -> "rain"
            71, 73, 75 -> "snow"
            95 -> "storm"
            else -> null
        }?.let { L10n.text("content.orientation.weather.$it", language) }
        val condition = description?.let { L10n.text("content.orientation.condition", language, "description" to it) }.orEmpty()
        return L10n.text("content.orientation.weather", language,
            "temperature" to L10n.number(temperature.roundToInt(), language), "condition" to condition)
    }

    private fun parseOpenMeteoCompact(body: String, languageCode: String): String? {
        val root = JSONObject(body)
        val current = root.optJSONObject("current")
            ?: root.optJSONObject("current_weather")
            ?: return null
        val temperature = when {
            current.has("temperature_2m") -> current.optDouble("temperature_2m")
            current.has("temperature") -> current.optDouble("temperature")
            else -> Double.NaN
        }
        if (!temperature.isFinite()) {
            return null
        }
        val weatherCode = when {
            current.has("weather_code") -> current.optInt("weather_code")
            current.has("weathercode") -> current.optInt("weathercode")
            else -> null
        }
        return "${weatherIcon(weatherCode)} ${L10n.number(temperature.roundToInt(), languageCode)}\u00b0"
    }

    private fun weatherIcon(code: Int?): String {
        return when (code) {
            0 -> "\u2600"
            1, 2, 3 -> "\u2601"
            45, 48 -> "\ud83c\udf2b"
            51, 53, 55, 61, 63, 65, 95 -> "\ud83c\udf27"
            71, 73, 75 -> "\u2744"
            else -> "\u2601"
        }
    }

    private fun logWeatherFailure() {
        Log.d(TAG, "STATUS_ORIENTATION weatherFetchOk=false")
        Log.d(TAG, "STATUS_ORIENTATION temperature=null")
        Log.d(TAG, "STATUS_ORIENTATION weatherCode=null")
    }
}
