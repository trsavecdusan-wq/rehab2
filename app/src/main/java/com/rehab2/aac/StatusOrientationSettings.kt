package com.rehab2.aac

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

data class StatusOrientationSettings(
    val enabled: Boolean = true,
    val speakGreeting: Boolean = true,
    val speakDate: Boolean = true,
    val speakTime: Boolean = true,
    val speakWeather: Boolean = false,
    val weatherSourceUrl: String = "",
    val selectedWeatherSourceName: String = "",
    val lastUpdatedAt: Long = 0L,
    val sourceNameKind: String = ""
) {
    /** Old generated names are read-only aliases; explicitly personal names are never translated. */
    fun sourceNameKey(): String? = when(sourceNameKind) {
        "custom" -> null
        "default" -> "content.weather.source.default"
        "manual" -> "content.weather.source.manual"
        else -> when(selectedWeatherSourceName) {
            DEFAULT_WEATHER_SOURCE_NAME -> "content.weather.source.default"
            "Ročni vir" -> "content.weather.source.manual"
            "" -> if(weatherSourceUrl.isBlank() || weatherSourceUrl==DEFAULT_WEATHER_SOURCE_URL) "content.weather.source.default" else "content.weather.source.manual"
            else -> null
        }
    }
    fun sourceName(language:String):String = sourceNameKey()?.let { com.rehab2.settings.L10n.text(it,language) } ?: selectedWeatherSourceName
    fun editableSourceName():String = if(sourceNameKey()==null)selectedWeatherSourceName else ""
    companion object {
        private const val SETTINGS_FILE = "NovaRehab/data/status_orientation_settings.json"
        private const val MAX_SETTINGS_BYTES = 65536
        const val DEFAULT_WEATHER_SOURCE_NAME = "Open-Meteo test"
        const val DEFAULT_WEATHER_SOURCE_URL =
            "https://api.open-meteo.com/v1/forecast?latitude=46.56&longitude=16.16&current=temperature_2m,weather_code"

        fun settingsFile(context: Context): File? {
            val externalFilesDir = context.getExternalFilesDir(null) ?: return null
            return File(externalFilesDir, SETTINGS_FILE)
        }

        @Synchronized fun load(context: Context): StatusOrientationSettings {
            val file = settingsFile(context) ?: return withDefaultWeatherSource(StatusOrientationSettings())
            return try {
                val json = readDocument(file)
                val loaded = StatusOrientationSettings(
                    enabled = json.optBoolean("enabled", true),
                    speakGreeting = json.optBoolean("speakGreeting", true),
                    speakDate = json.optBoolean("speakDate", true),
                    speakTime = json.optBoolean("speakTime", true),
                    speakWeather = json.optBoolean("speakWeather", json.optBoolean("weatherEnabled", false)),
                    weatherSourceUrl = json.optString("weatherSourceUrl", ""),
                    selectedWeatherSourceName = json.optString("selectedWeatherSourceName", ""),
                    lastUpdatedAt = json.optLong("lastUpdatedAt", 0L),
                    sourceNameKind = json.optString("sourceNameKind", "")
                )
                // Normalize only the in-memory view. Reading must not replace the
                // original with defaults or erase fields from a newer schema.
                withDefaultWeatherSource(loaded)
            } catch (_: Exception) {
                withDefaultWeatherSource(StatusOrientationSettings())
            }
        }

        /** AtomicFile also recovers the last completed write after an interrupted save. */
        private fun readDocument(file: File): JSONObject = AtomicFile(file).openRead().use { input ->
            val bytes = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(bytes.size() + count <= MAX_SETTINGS_BYTES) { "ORIENTATION_SETTINGS_TOO_LARGE" }
                bytes.write(buffer, 0, count)
            }
            val text = Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes.toByteArray())).toString()
            JSONObject(text)
        }

        @Synchronized fun save(context: Context, settings: StatusOrientationSettings): Boolean {
            val file = settingsFile(context) ?: return false
            return try {
                file.parentFile?.let { parent -> check(parent.isDirectory || parent.mkdirs()) }
                val safeSettings = withDefaultWeatherSource(settings)
                // Preserve unknown extensions. A corrupt or oversized existing
                // document is not silently discarded even by an explicit save.
                val json = (if (file.exists() || File(file.path + ".bak").exists()) readDocument(file) else JSONObject())
                    .put("enabled", safeSettings.enabled)
                    .put("speakGreeting", safeSettings.speakGreeting)
                    .put("speakDate", safeSettings.speakDate)
                    .put("speakTime", safeSettings.speakTime)
                    .put("speakWeather", safeSettings.speakWeather)
                    .put("weatherSourceUrl", safeSettings.weatherSourceUrl)
                    .put("selectedWeatherSourceName", safeSettings.selectedWeatherSourceName)
                    .put("sourceNameKind", safeSettings.sourceNameKind)
                    .put("lastUpdatedAt", safeSettings.lastUpdatedAt)
                val bytes = json.toString(2).toByteArray(Charsets.UTF_8)
                require(bytes.size <= MAX_SETTINGS_BYTES) { "ORIENTATION_SETTINGS_TOO_LARGE" }
                val atomic = AtomicFile(file)
                val output = atomic.startWrite()
                try { output.write(bytes); atomic.finishWrite(output) }
                catch (error: Exception) { atomic.failWrite(output); throw error }
                true
            } catch (_: Exception) {
                false
            }
        }

        private fun withDefaultWeatherSource(settings: StatusOrientationSettings): StatusOrientationSettings {
            val trimmedUrl = settings.weatherSourceUrl.trim()
            val weatherSourceUrl = trimmedUrl.ifBlank { DEFAULT_WEATHER_SOURCE_URL }
            val nameKind = if(settings.sourceNameKind.isBlank() && settings.selectedWeatherSourceName.isBlank()) {
                if(weatherSourceUrl==DEFAULT_WEATHER_SOURCE_URL) "default" else "manual"
            } else settings.sourceNameKind
            return settings.copy(
                speakWeather = settings.speakWeather && weatherSourceUrl.isNotBlank(),
                weatherSourceUrl = weatherSourceUrl,
                sourceNameKind = nameKind
            )
        }
    }
}
