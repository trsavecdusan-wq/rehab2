package com.rehab2.aac

import android.content.Context
import java.io.File

object AacStoragePaths {
    const val PROFILES_DATA_DIR = "NovaRehab/data/profiles/"
    // Soča starter AAC paths such as "soca/voda.png" resolve to NovaRehab/icons/soca/voda.png.
    const val SOCA_ICONS_DIR = "NovaRehab/icons/soca/"
    const val SYSTEM_ICONS_DIR = "NovaRehab/icons/system/"
    const val ARASAAC_ICONS_DIR = "NovaRehab/icons/arasaac/"
    const val CUSTOM_ICONS_DIR = "NovaRehab/icons/custom/"
    const val PATIENT_ICONS_DIR = "NovaRehab/icons/patient/"
    const val PLACES_ICONS_DIR = "NovaRehab/icons/places/"
    const val TRANSLATIONS_DATA_DIR = "NovaRehab/data/translations/"
    const val AUDIO_DATA_DIR = "NovaRehab/data/audio/"
    const val TTS_CACHE_DIR = "NovaRehab/audio/tts_cache/"
    const val IMPORT_DIR = "NovaRehab/import/"
    const val AAC_ITEMS_FILE = "NovaRehab/data/aac_items.json"
    const val PATIENT_PROFILE_FILE = "NovaRehab/data/patient_profile.json"
    const val PROFILES_DIR = "NovaRehab/profiles/"
    const val SOCA_STARTER_WATER_ICON = "voda.png"
    const val SOCA_STARTER_WC_ICON = "wc.png"
    const val SOCA_STARTER_HELP_ICON = "pomoc.png"
    const val SOCA_STARTER_PAIN_ICON = "boli.png"

    fun getAacItemsFile(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, AAC_ITEMS_FILE).also { AacHomeTransaction.recover(it) }
    }

    fun getPatientProfileFile(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, PATIENT_PROFILE_FILE)
    }

    fun getProfilesDataDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, PROFILES_DATA_DIR).also { AacHomeTransaction.recover(File(it,"dom.json")) }
    }

    fun getIconsSocaDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, SOCA_ICONS_DIR)
    }

    fun getIconsSystemDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, SYSTEM_ICONS_DIR)
    }

    fun getIconsArasaacDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, ARASAAC_ICONS_DIR)
    }

    fun getIconsCustomDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, CUSTOM_ICONS_DIR)
    }

    fun getIconsPatientDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, PATIENT_ICONS_DIR)
    }

    fun getIconsPlacesDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, PLACES_ICONS_DIR)
    }

    fun getImportDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, IMPORT_DIR)
    }

    fun getTranslationsDataDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, TRANSLATIONS_DATA_DIR)
    }

    fun getAudioDataDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, AUDIO_DATA_DIR)
    }

    fun getTtsCacheDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, TTS_CACHE_DIR)
    }

    fun ensureAacContentDirs(context: Context): Boolean {
        val dirs = listOfNotNull(
            getAacItemsFile(context)?.parentFile,
            getProfilesDataDir(context),
            getIconsSocaDir(context),
            getIconsSystemDir(context),
            getIconsCustomDir(context),
            getIconsPatientDir(context),
            getIconsPlacesDir(context),
            getIconsArasaacDir(context),
            getTranslationsDataDir(context),
            getAudioDataDir(context),
            getTtsCacheDir(context),
            getImportDir(context)
        )
        return dirs.size == 12 && dirs.all { dir -> dir.exists() || dir.mkdirs() }
    }

    fun resolveIconFile(context: Context, imagePath: String, iconSource: IconSource): File? {
        val rawPath = imagePath.trim()
        if (rawPath.isEmpty()) {
            return null
        }

        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        val iconRoot = File(externalFilesDir,"NovaRehab/icons")
        val directFile = File(rawPath)
        if (directFile.isAbsolute) {
            return IconPathBoundary.resolve(iconRoot,directFile)
        }

        val normalizedPath = rawPath.replace('\\', '/').removePrefix("/")

        if (normalizedPath.startsWith("NovaRehab/icons/", ignoreCase = true)) {
            return IconPathBoundary.resolve(iconRoot,File(externalFilesDir, normalizedPath))
        }

        if (normalizedPath.startsWith("icons/", ignoreCase = true)) {
            return IconPathBoundary.resolve(iconRoot,File(externalFilesDir, "NovaRehab/$normalizedPath"))
        }

        val baseRelativeDir = when (iconSource) {
            IconSource.SOCA -> SOCA_ICONS_DIR
            IconSource.ARASAAC -> ARASAAC_ICONS_DIR
            IconSource.CUSTOM, IconSource.CUSTOM_PHOTO -> CUSTOM_ICONS_DIR
            IconSource.PATIENT, IconSource.PATIENT_PHOTO -> PATIENT_ICONS_DIR
            IconSource.PLACE_PHOTO -> PLACES_ICONS_DIR
            IconSource.SYSTEM -> SYSTEM_ICONS_DIR
        }

        val fullRelativePath = if (
            normalizedPath.startsWith("custom/", ignoreCase = true) ||
            normalizedPath.startsWith("patient/", ignoreCase = true) ||
            normalizedPath.startsWith("places/", ignoreCase = true) ||
            normalizedPath.startsWith("soca/", ignoreCase = true) ||
            normalizedPath.startsWith("system/", ignoreCase = true) ||
            normalizedPath.startsWith("arasaac/", ignoreCase = true)
        ) {
            "NovaRehab/icons/$normalizedPath"
        } else {
            baseRelativeDir + normalizedPath
        }

        return IconPathBoundary.resolve(iconRoot,File(externalFilesDir, fullRelativePath))
    }
}
