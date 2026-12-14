package com.rehab2.aac

import android.content.Context
import org.json.JSONObject
import java.io.File

object AiObservationSettings {
    private const val SETTINGS_FILE = "NovaRehab/data/ai_observation_settings.json"

    data class Settings(
        val allowMicrophoneAnalysis: Boolean = false,
        val allowCameraAnalysis: Boolean = false,
        val allowMimicLearning: Boolean = false,
        val allowDailyLearning: Boolean = false,
        val allowCompanionSuggestions: Boolean = false,
        val requireYesNoConfirmation: Boolean = true,
        val lastUpdatedAt: Long = 0L
    )

    fun load(context: Context): Settings {
        return try {
            val file = settingsFile(context) ?: return Settings()
            val json = com.rehab2.data.GuardedSettingsDocument.read(file)
            sanitize(
                Settings(
                    allowMicrophoneAnalysis = json.optBoolean("allowMicrophoneAnalysis", false),
                    allowCameraAnalysis = json.optBoolean("allowCameraAnalysis", false),
                    allowMimicLearning = json.optBoolean("allowMimicLearning", false),
                    allowDailyLearning = json.optBoolean("allowDailyLearning", false),
                    allowCompanionSuggestions = json.optBoolean("allowCompanionSuggestions", false),
                    requireYesNoConfirmation = json.optBoolean("requireYesNoConfirmation", true),
                    lastUpdatedAt = json.optLong("lastUpdatedAt", 0L).coerceAtLeast(0L)
                )
            )
        } catch (_: Exception) {
            Settings()
        }
    }

    fun save(context: Context, settings: Settings): Boolean {
        return try {
            val file = settingsFile(context) ?: return false
            file.parentFile?.let { parent ->
                if (!parent.exists() && !parent.mkdirs()) {
                    return false
                }
            }
            val safeSettings = sanitize(settings)
            val json = JSONObject()
                .put("allowMicrophoneAnalysis", safeSettings.allowMicrophoneAnalysis)
                .put("allowCameraAnalysis", safeSettings.allowCameraAnalysis)
                .put("allowMimicLearning", safeSettings.allowMimicLearning)
                .put("allowDailyLearning", safeSettings.allowDailyLearning)
                .put("allowCompanionSuggestions", safeSettings.allowCompanionSuggestions)
                .put("requireYesNoConfirmation", safeSettings.requireYesNoConfirmation)
                .put("lastUpdatedAt", safeSettings.lastUpdatedAt.coerceAtLeast(0L))
            com.rehab2.data.GuardedSettingsDocument.update(file,json)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun settingsFile(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        val store = AacPatientImages.store(context)
        val id = store.currentPatientId()
        val scoped = File(context.noBackupFilesDir, "aac-patients/$id/ai_observation_settings.json")
        val legacy = File(externalFilesDir, SETTINGS_FILE)
        if (!scoped.exists() && store.ownsLegacyImages(id) && legacy.isFile) {
            val target=com.rehab2.data.GuardedSettingsDocument.store(scoped)
            if(target.readWithLegacyBackup()==null) {
                val source=com.rehab2.data.GuardedSettingsDocument.store(legacy).readWithLegacyBackup()
                if(source!=null)target.commit(null,source) // preserve the original; refuse lost current + history
            }
        }
        return scoped
    }

    private fun sanitize(settings: Settings): Settings {
        return settings.copy(
            requireYesNoConfirmation = true,
            lastUpdatedAt = settings.lastUpdatedAt.coerceAtLeast(0L)
        )
    }
}
