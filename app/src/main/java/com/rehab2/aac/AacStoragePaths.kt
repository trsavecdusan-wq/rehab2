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

    private fun paths(context:Context,root:File):ProfilePaths {
        val store=AacPatientImages.store(context)
        val owner=store.currentPatientId()
        return ProfilePaths(root,owner,store.ownsLegacyImages(owner))
    }
    fun profileKey(context:Context,key:String):String {
        val store=AacPatientImages.store(context)
        val owner=store.currentPatientId()
        return if(store.ownsLegacyImages(owner))key else "$owner.$key"
    }

    fun getAacItemsFile(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return paths(context,externalFilesDir).privatePath(AAC_ITEMS_FILE).also { AacHomeTransaction.recover(it) }
    }

    fun getPatientProfileFile(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, PATIENT_PROFILE_FILE)
    }

    fun getProfilesDataDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return paths(context,externalFilesDir).privatePath(PROFILES_DATA_DIR).also { AacHomeTransaction.recover(File(it,"dom.json")) }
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
        return paths(context,externalFilesDir).privatePath(CUSTOM_ICONS_DIR)
    }

    fun getIconsPatientDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return paths(context,externalFilesDir).privatePath(PATIENT_ICONS_DIR)
    }

    fun getIconsPlacesDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return paths(context,externalFilesDir).privatePath(PLACES_ICONS_DIR)
    }

    fun getImportDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return paths(context,externalFilesDir).privatePath(IMPORT_DIR)
    }

    fun getTranslationsDataDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return paths(context,externalFilesDir).privatePath(TRANSLATIONS_DATA_DIR)
    }

    fun getAudioDataDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return paths(context,externalFilesDir).privatePath(AUDIO_DATA_DIR)
    }

    fun getTtsCacheDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return paths(context,externalFilesDir).privatePath(TTS_CACHE_DIR)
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
        val sources=paths(context,externalFilesDir)
        val directFile = File(rawPath)
        if (directFile.isAbsolute) {
            return sources.image(rawPath)
        }

        val normalizedPath = rawPath.replace('\\', '/').removePrefix("/")

        if (normalizedPath.startsWith("NovaRehab/icons/", ignoreCase = true)) {
            return sources.image(normalizedPath)
        }

        if (normalizedPath.startsWith("icons/", ignoreCase = true)) {
            return sources.image("NovaRehab/$normalizedPath")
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

        return sources.image(fullRelativePath)
    }
}
