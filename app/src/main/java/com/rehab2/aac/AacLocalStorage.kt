package com.rehab2.aac

import android.content.Context
import java.io.File

object AacLocalStorage {
    private const val AAC_ROOT_DIR_NAME = "NovaRehab2/aac"
    private const val SEEDED_TEST_AUDIO_ASSET_PATH = "aac/audio/sl/water.wav"
    private const val SEEDED_TEST_AUDIO_FILE_NAME = "water.wav"
    private const val SEEDED_TEST_V2_PAGE_ASSET_PATH = "aac/pages/drinks_v2_test.json"
    private const val SEEDED_TEST_V2_PAGE_FILE_NAME = "drinks_v2_test.json"
    private const val SEEDED_DRINKS_V2_PAGE_ASSET_PATH = "aac/pages/drinks_v2.json"
    private const val SEEDED_DRINKS_V2_PAGE_FILE_NAME = "drinks_v2.json"
    private val DEFAULT_PAGE_ASSET_NAMES = listOf(
        "home.json",
        "drinks.json",
        "juice.json",
        "food.json",
        "pain.json"
    )

    private var lastEnsureResult = "NOT_RUN"
    private var lastSeedPagesResult = "NOT_RUN"
    private var lastSeedAudioResult = "NOT_RUN"

    var lastStorageDebugStatus: String = "NOT_RUN"
        private set

    fun getRootDir(context: Context): File? {
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, AAC_ROOT_DIR_NAME)
    }

    fun getPagesDir(context: Context): File? = getRootDir(context)?.let { File(it, "pages") }

    fun getIconsSocaDir(context: Context): File? = getRootDir(context)?.let { File(it, "icons/soca") }

    fun getIconsArasaacDir(context: Context): File? = getRootDir(context)?.let { File(it, "icons/arasaac") }

    fun getIconsPatientDir(context: Context): File? = getRootDir(context)?.let { File(it, "icons/patient") }

    fun getIconsCustomDir(context: Context): File? = getRootDir(context)?.let { File(it, "icons/custom") }

    fun getAudioSlDir(context: Context): File? = getRootDir(context)?.let { File(it, "audio/sl") }

    fun getAudioUkDir(context: Context): File? = getRootDir(context)?.let { File(it, "audio/uk") }

    fun ensureStructure(context: Context): Boolean {
        val dirs = listOfNotNull(
            getRootDir(context),
            getPagesDir(context),
            getIconsSocaDir(context),
            getIconsArasaacDir(context),
            getIconsPatientDir(context),
            getIconsCustomDir(context),
            getAudioSlDir(context),
            getAudioUkDir(context)
        )

        val result = dirs.isNotEmpty() &&
            dirs.all { dir -> dir.exists() || dir.mkdirs() } &&
            AacStoragePaths.ensureAacContentDirs(context)
        lastEnsureResult = if (result) "OK" else "FAIL"
        refreshDebugStatus(context)
        return result
    }

    fun seedBundledDefaultPages(context: Context): Boolean {
        val pagesDir = getPagesDir(context)
        if (pagesDir == null || (!pagesDir.exists() && !pagesDir.mkdirs())) {
            lastSeedPagesResult = "FAIL"
            refreshDebugStatus(context)
            return false
        }

        val result = try {
            DEFAULT_PAGE_ASSET_NAMES.all { assetName ->
                copyAssetIfMissingOrEmpty(
                    context = context,
                    assetPath = "aac/pages/$assetName",
                    targetFile = File(pagesDir, assetName)
                )
            }
        } catch (_: Exception) {
            false
        }

        lastSeedPagesResult = if (result) "OK" else "FAIL"
        refreshDebugStatus(context)
        return result
    }

    fun seedBundledTestV2Page(context: Context): Boolean {
        val pagesDir = getPagesDir(context)
        if (pagesDir == null || (!pagesDir.exists() && !pagesDir.mkdirs())) {
            refreshDebugStatus(context)
            return false
        }

        return try {
            copyAssetIfMissingOrEmpty(
                context = context,
                assetPath = SEEDED_TEST_V2_PAGE_ASSET_PATH,
                targetFile = File(pagesDir, SEEDED_TEST_V2_PAGE_FILE_NAME)
            )
        } catch (_: Exception) {
            false
        }
    }

    fun seedBundledDrinksV2Page(context: Context): Boolean {
        val pagesDir = getPagesDir(context)
        if (pagesDir == null || (!pagesDir.exists() && !pagesDir.mkdirs())) {
            refreshDebugStatus(context)
            return false
        }

        return try {
            copyAssetIfMissingOrEmpty(
                context = context,
                assetPath = SEEDED_DRINKS_V2_PAGE_ASSET_PATH,
                targetFile = File(pagesDir, SEEDED_DRINKS_V2_PAGE_FILE_NAME)
            )
        } catch (_: Exception) {
            false
        }
    }

    fun rebuildBundledDrinksV2Page(context: Context): Boolean {
        // This is invoked on ordinary navigation, not an approved reset. A bundled
        // page must never replace a patient's edits merely because they opened it.
        return seedBundledDrinksV2Page(context)
    }

    fun seedBundledTestAudio(context: Context): Boolean {
        val audioSlDir = getAudioSlDir(context)
        if (audioSlDir == null || (!audioSlDir.exists() && !audioSlDir.mkdirs())) {
            lastSeedAudioResult = "FAIL"
            refreshDebugStatus(context)
            return false
        }

        val result = try {
            copyAssetIfMissingOrEmpty(
                context = context,
                assetPath = SEEDED_TEST_AUDIO_ASSET_PATH,
                targetFile = File(audioSlDir, SEEDED_TEST_AUDIO_FILE_NAME)
            )
        } catch (_: Exception) {
            false
        }

        lastSeedAudioResult = if (result) "OK" else "FAIL"
        refreshDebugStatus(context)
        return result
    }

    private fun copyAssetIfMissingOrEmpty(context: Context, assetPath: String, targetFile: File): Boolean {
        return try {
            val store = bundledDocument(targetFile)
            // A present-but-empty/corrupt document or a missing current generation
            // with a previous copy requires recovery, never factory reseeding.
            if (store.read() != null) return true
            val bytes = context.assets.open(assetPath).use { it.readBytesBounded() }
            store.commit(null, bytes)
            true
        } catch (_: Exception) {
            false
        }
    }

    private const val DOCUMENT_LIMIT = 16 * 1024 * 1024
    private fun bundledDocument(file: File) = com.rehab2.data.RecoverableFileStore(file, DOCUMENT_LIMIT,
        { bytes ->
            if (file.extension == "json") {
                AacDocumentStore.validate(bytes, catalogue = false)
                val json = org.json.JSONObject(bytes.toString(Charsets.UTF_8))
                check(json.getString("pageId") == file.nameWithoutExtension) { "Page identity mismatch" }
                val entries = if (json.optInt("version", 1) == 2) json.getJSONArray("nodes") else json.getJSONArray("items")
                check(entries.length() > 0) { "Empty page requires recovery" }
                val ids = HashSet<String>()
                for (i in 0 until entries.length()) {
                    val id = entries.getJSONObject(i).getString("id").trim()
                    check(id.isNotEmpty() && ids.add(id)) { "Invalid page IDs" }
                }
            }
        }, { source, target -> android.system.Os.rename(source.absolutePath, target.absolutePath) })

    internal fun readPage(file: File): ByteArray = bundledDocument(file).read() ?: error("Missing page")

    private fun java.io.InputStream.readBytesBounded(): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val size = read(buffer)
            if (size < 0) break
            check(output.size() + size <= DOCUMENT_LIMIT) { "Bundled document too large" }
            output.write(buffer, 0, size)
        }
        return output.toByteArray()
    }

    private fun refreshDebugStatus(context: Context) {
        val rootPath = getRootDir(context)?.absolutePath.orEmpty()
        val pagesPath = getPagesDir(context)?.absolutePath.orEmpty()
        val audioSlPath = getAudioSlDir(context)?.absolutePath.orEmpty()
        lastStorageDebugStatus = "root=$rootPath pages=$pagesPath audioSl=$audioSlPath ensure=$lastEnsureResult seedPages=$lastSeedPagesResult seedAudio=$lastSeedAudioResult"
    }
}
