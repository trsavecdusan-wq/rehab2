package com.rehab2.aac

import android.content.Context
import android.util.Log
import android.util.AtomicFile
import java.io.File
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

object AacStoredTranslationCache {
    data class Translation(
        val label: String,
        val speechText: String,
        val questionText: String? = null,
        val cacheEntry: AacTranslationCacheEntry? = null
    )

    data class PretranslationResult(
        val languageCode: String,
        val missingCount: Int,
        val translatedCount: Int,
        val failedCount: Int
    )

    fun ensureTranslation(
        context: Context,
        item: AacItem,
        languageCode: String
    ): Translation? {
        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        val source = AacTranslationSource.from(item) ?: return null
        if (normalizedLanguage == source.language) return null

        val hasStoredLabel = AacLocalizedTextResolver.hasStoredLabelForLanguage(item, normalizedLanguage)
        val hasStoredSpeechText = AacLocalizedTextResolver.hasStoredSpeakTextForLanguage(item, normalizedLanguage)
        val hasStoredQuestion = AacLocalizedTextResolver.hasStoredQuestionForLanguage(item, normalizedLanguage)
        val storedLabel = AacLocalizedTextResolver.resolveLabel(item, normalizedLanguage)
        val storedSpeechText = AacLocalizedTextResolver.resolveSpeakText(item, normalizedLanguage)
        val storedQuestion = AacLocalizedTextResolver.resolveQuestion(item, normalizedLanguage)
        val sourceQuestion = source.question
        val refreshNeeded = needsTranslationRefresh(item, normalizedLanguage)
        if (hasStoredLabel && hasStoredSpeechText && (sourceQuestion.isBlank() || hasStoredQuestion) && !refreshNeeded) {
            return Translation(storedLabel, storedSpeechText, storedQuestion, item.translationCacheMeta[normalizedLanguage])
        }

        if (item.locked || item.translationManualOverride) return null
        val snapshot = captureSnapshot(context,item,normalizedLanguage) ?: return null
        val generated = generateTranslation(context, item, normalizedLanguage) ?: return null
        val replaceExisting = AacTranslationSource.mayReplace(item,normalizedLanguage)
        val resolved = generated.copy(
            label = if (hasStoredLabel && !replaceExisting) storedLabel else generated.label,
            speechText = if (hasStoredSpeechText && !replaceExisting) storedSpeechText else generated.speechText,
            questionText = if (hasStoredQuestion && !replaceExisting) storedQuestion else generated.questionText)
        return resolved.takeIf { saveTranslation(context,item,normalizedLanguage,it,snapshot) }
    }

    fun needsTranslationRefresh(item: AacItem, languageCode: String): Boolean {
        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        val source = AacTranslationSource.from(item) ?: return false
        if (normalizedLanguage == source.language || item.locked || item.translationManualOverride) return false

        val hasStoredLabel = AacLocalizedTextResolver.hasStoredLabelForLanguage(item, normalizedLanguage)
        val hasStoredSpeechText = AacLocalizedTextResolver.hasStoredSpeakTextForLanguage(item, normalizedLanguage)
        val hasStoredQuestion = AacLocalizedTextResolver.hasStoredQuestionForLanguage(item, normalizedLanguage)
        if (!hasStoredLabel || !hasStoredSpeechText || (source.question.isNotBlank() && !hasStoredQuestion)) {
            return true
        }
        return AacTranslationSource.mayReplace(item,normalizedLanguage)
    }

    fun ensureTranslationsForLanguage(
        context: Context,
        languageCode: String,
        items: List<AacItem>
    ): PretranslationResult {
        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        var missingCount = 0
        var translatedCount = 0
        var failedCount = 0
        items.asSequence()
            .filter { item -> item.id.isNotBlank() && AacTranslationSource.from(item) != null }
            .distinctBy { item -> item.id }
            .forEach { item ->
                if (!needsTranslationRefresh(item, normalizedLanguage)) {
                    return@forEach
                }
                missingCount += 1
                if (ensureTranslation(context, item, normalizedLanguage) != null) {
                    translatedCount += 1
                } else {
                    failedCount += 1
                }
            }
        val result = PretranslationResult(normalizedLanguage, missingCount, translatedCount, failedCount)
        savePretranslationResult(context, result)
        return result
    }

    fun readLastPretranslationResult(context: Context): PretranslationResult? {
        val prefs = context.getSharedPreferences(PREFS_PRETRANSLATION_STATUS, Context.MODE_PRIVATE)
        val languageCode = prefs.getString(KEY_PRETRANSLATION_LANGUAGE, null)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return PretranslationResult(
            languageCode = languageCode,
            missingCount = prefs.getInt(KEY_PRETRANSLATION_MISSING, 0),
            translatedCount = prefs.getInt(KEY_PRETRANSLATION_TRANSLATED, 0),
            failedCount = prefs.getInt(KEY_PRETRANSLATION_FAILED, 0)
        )
    }

    private fun generateTranslation(
        context: Context,
        item: AacItem,
        languageCode: String
    ): Translation? {
        val config = AacSpeechApiConfig.read(context)
        if (!config.isOpenAiEnabled()) {
            return null
        }

        val source = AacTranslationSource.from(item) ?: return null
        if (source.language == languageCode) return null
        val sourceLabel = source.label
        val sourceSpeech = source.speech
        val sourceQuestion = source.question
        val sourceText = source.text
        val sourceLanguage = source.language
        val sourceTextHash = source.fingerprint
        val model = translationModel(config.normalizedModel())

        return try {
            val requestJson = JSONObject().apply {
                put("model", model)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put(
                            "content",
                            "Translate AAC patient button text. Return only compact JSON with keys label, speechText, and questionText. Keep meaning simple and patient-safe. If Question is empty, return questionText as an empty string."
                        )
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put(
                            "content",
                            "Source language: $sourceLanguage\nTarget language: ${languageName(languageCode)} ($languageCode)\nLabel: $sourceLabel\nSpeech text: $sourceSpeech\nQuestion: $sourceQuestion"
                        )
                    })
                })
                put("temperature", 0)
            }
            val request = Request.Builder()
                .url(buildEndpoint(config.normalizedBaseUrl(), "v1/chat/completions"))
                .header("Authorization", "Bearer ${config.apiKey}")
                .header("Content-Type", "application/json")
                .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "AAC translation failed HTTP ${response.code}")
                    return null
                }
                val body = response.body?.string().orEmpty()
                val content = JSONObject(body)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                parseTranslation(content)?.let { translation ->
                    translation.copy(
                        cacheEntry = AacTranslationCacheEntry(
                            sourceLanguage = sourceLanguage,
                            sourceText = sourceText,
                            sourceTextHash = sourceTextHash,
                            targetLanguage = languageCode,
                            translatedAt = System.currentTimeMillis().toString(),
                            provider = "openai",
                            model = model
                        )
                    )
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "AAC translation failed: ${error.javaClass.simpleName}")
            null
        }
    }

    private data class Snapshot(val owner:String,val file:File,val content:String)
    @Synchronized private fun captureSnapshot(context:Context,sourceItem:AacItem,language:String):Snapshot? = runCatching {
        val store=AacPatientImages.store(context);val owner=store.currentPatientId()
        // This legacy cache writes the legacy catalog only; never another patient's catalog.
        if(!store.ownsLegacyImages(owner))return null
        val file=AacStoragePaths.getAacItemsFile(context)?:return null
        if(file.exists()&&(!file.isFile||file.length()>MAX_ITEMS_BYTES))return null
        val before=if(file.isFile)file.readText(Charsets.UTF_8) else ""
        val current=AacLocalJsonLoader.loadItems(context,emptyList()).firstOrNull{it.id==sourceItem.id}
        if(current!=null) {
            if(current.locked||current.translationManualOverride||AacTranslationSource.from(current)!=AacTranslationSource.from(sourceItem))return null
            if(AacLocalizedTextResolver.resolveLabel(current,language)!=AacLocalizedTextResolver.resolveLabel(sourceItem,language) ||
                AacLocalizedTextResolver.resolveSpeakText(current,language)!=AacLocalizedTextResolver.resolveSpeakText(sourceItem,language) ||
                AacLocalizedTextResolver.resolveQuestion(current,language)!=AacLocalizedTextResolver.resolveQuestion(sourceItem,language))return null
        } else if(sourceItem.userEdited)return null
        if((if(file.isFile)file.readText(Charsets.UTF_8) else "")!=before)return null
        Snapshot(owner,file,before)
    }.getOrNull()

    @Synchronized private fun saveTranslation(
        context: Context,
        sourceItem: AacItem,
        languageCode: String,
        translation: Translation,
        snapshot: Snapshot
    ): Boolean {
        val store=AacPatientImages.store(context)
        if(store.currentPatientId()!=snapshot.owner||!store.ownsLegacyImages(snapshot.owner))return false
        val itemsFile = AacStoragePaths.getAacItemsFile(context) ?: return false
        if(itemsFile.canonicalPath!=snapshot.file.canonicalPath)return false
        if (itemsFile.exists() && (!itemsFile.isFile || itemsFile.length() > MAX_ITEMS_BYTES)) return false
        return try {
            itemsFile.parentFile?.mkdirs()
            val itemsText = if (itemsFile.isFile) itemsFile.readText(Charsets.UTF_8) else ""
            if(itemsText!=snapshot.content)return false // Do not overwrite an edit made while the provider was working.
            val trimmed = itemsText.trimStart()
            val rootObject = when {
                trimmed.isBlank() -> JSONObject()
                trimmed.startsWith("[") -> null
                else -> JSONObject(itemsText)
            }
            val itemsArray = rootObject?.optJSONArray("items")
                ?: if (rootObject == null) JSONArray(itemsText) else JSONArray().also { rootObject.put("items", it) }
            val item = findItemById(itemsArray, sourceItem.id) ?: sourceItem.toJson().also { itemsArray.put(it) }
            val labelByLanguage = item.optJSONObject("labelByLanguage") ?: JSONObject()
            val speechTextByLanguage = item.optJSONObject("speechTextByLanguage") ?: JSONObject()
            val questionByLanguage = item.optJSONObject("questionByLanguage") ?: JSONObject()
            if(item.optBoolean("locked")||item.optBoolean("translationManualOverride"))return false
            val mayOverwrite = !item.optBoolean("userEdited") && AacTranslationSource.mayReplace(sourceItem,languageCode)
            if (labelByLanguage.optString(languageCode).trim().isBlank() || mayOverwrite) {
                labelByLanguage.put(languageCode, translation.label)
            }
            if (speechTextByLanguage.optString(languageCode).trim().isBlank() || mayOverwrite) {
                speechTextByLanguage.put(languageCode, translation.speechText)
            }
            translation.questionText?.trim()?.takeIf { it.isNotBlank() }?.let { questionText ->
                if (questionByLanguage.optString(languageCode).trim().isBlank() || mayOverwrite) {
                    questionByLanguage.put(languageCode, questionText)
                }
            }
            item.put("labelByLanguage", labelByLanguage)
            item.put("speechTextByLanguage", speechTextByLanguage)
            item.put("questionByLanguage", questionByLanguage)
            val translationCacheMeta = item.optJSONObject("translationCacheMeta") ?: JSONObject()
            translation.cacheEntry?.let { cacheEntry ->
                translationCacheMeta.put(languageCode, cacheEntry.toJson(sourceItem.id))
                item.put("translationCacheMeta", translationCacheMeta)
            }
            item.put("translationGenerated", true)
            item.put("translationSource", "ai")
            val output = rootObject?.toString(2) ?: itemsArray.toString(2)
            if(store.currentPatientId()!=snapshot.owner || (if(itemsFile.isFile)itemsFile.readText(Charsets.UTF_8) else "")!=snapshot.content)return false
            val atomic=AtomicFile(itemsFile);val out=atomic.startWrite()
            try { out.write(output.toByteArray(Charsets.UTF_8));atomic.finishWrite(out) }
            catch(error:Exception){atomic.failWrite(out);throw error}
            true
        } catch (error: Exception) {
            Log.w(TAG, "AAC translation save failed: ${error.javaClass.simpleName}")
            false
        }
    }

    private fun savePretranslationResult(context: Context, result: PretranslationResult) {
        context.getSharedPreferences(PREFS_PRETRANSLATION_STATUS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PRETRANSLATION_LANGUAGE, result.languageCode)
            .putInt(KEY_PRETRANSLATION_MISSING, result.missingCount)
            .putInt(KEY_PRETRANSLATION_TRANSLATED, result.translatedCount)
            .putInt(KEY_PRETRANSLATION_FAILED, result.failedCount)
            .apply()
    }

    private fun AacItem.toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("labelSl", labelSl)
            put("imagePath", imagePath)
            put("audioSl", audioSl)
            put("actionType", actionType)
            put("targetPageId", targetPageId)
            speakTextSl?.let { put("speakTextSl", it) }
            speakTextUk?.let { put("speakTextUk", it) }
            labelUk?.let { put("labelUk", it) }
            labelEn?.let { put("labelEn", it) }
            speechText?.let { put("speechText", it) }
            speechTextEn?.let { put("speechTextEn", it) }
            put("baseLanguage", baseLanguage)
            put("activeLanguages", JSONArray(activeLanguages))
            if (labelByLanguage.isNotEmpty()) put("labelByLanguage", JSONObject(labelByLanguage))
            if (speechTextByLanguage.isNotEmpty()) put("speechTextByLanguage", JSONObject(speechTextByLanguage))
            if (translationCacheMeta.isNotEmpty()) {
                put("translationCacheMeta", JSONObject().apply {
                    translationCacheMeta.forEach { (languageCode, entry) ->
                        put(languageCode, entry.toJson(id))
                    }
                })
            }
            put("translationGenerated", translationGenerated)
            translationSource?.let { put("translationSource", it) }
            put("translationManualOverride", translationManualOverride)
            put("locked", locked)
            put("userEdited", userEdited)
            categoryId?.let { put("categoryId", it) }
            if (scenarioIds.isNotEmpty()) {
                put("scenarioIds", JSONArray().apply {
                    scenarioIds.forEach { scenarioId -> put(scenarioId) }
                })
            }
            conceptId?.let { put("conceptId", it) }
            if (children.isNotEmpty()) put("children", JSONArray(children))
            sentenceRole?.let { put("sentenceRole", it) }
            questionSl?.let { put("questionSl", it) }
            questionUk?.let { put("questionUk", it) }
            if (questionByLanguage.isNotEmpty()) put("questionByLanguage", JSONObject(questionByLanguage))
            put("iconSource", iconSource.name)
            parentId?.let { put("parentId", it) }
            if (visibleUnderIds.isNotEmpty()) put("visibleUnderIds", JSONArray(visibleUnderIds))
            if (placements.isNotEmpty()) {
                put(
                    "placements",
                    JSONArray().apply {
                        placements.forEach { placement ->
                            put(JSONObject().apply {
                                put("pageId", placement.pageId)
                                put("position5x5", placement.position5x5)
                            })
                        }
                    }
                )
            }
            put("isRootItem", isRootItem)
            put("isHiddenUntilParent", isHiddenUntilParent)
            fixedTopRowPosition?.let { put("fixedTopRowPosition", it) }
            put("addsToSentence", addsToSentence)
            put("speaksImmediately", speaksImmediately)
            put("opensSubicons", opensSubicons)
            put("priority", priority)
        }
    }

    private fun findItemById(itemsArray: JSONArray, itemId: String): JSONObject? {
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            if (item.optString("id").trim() == itemId) {
                return item
            }
        }
        return null
    }

    private fun parseTranslation(content: String): Translation? {
        val jsonText = content.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val json = JSONObject(jsonText)
            val label = json.optString("label").trim()
            val speechText = json.optString("speechText").trim().ifBlank { label }
            val questionText = json.optString("questionText").trim().takeIf { it.isNotBlank() }
            if (label.isBlank()) null else Translation(label = label, speechText = speechText, questionText = questionText)
        } catch (_: Exception) {
            val clean = jsonText.lineSequence().firstOrNull()?.trim().orEmpty()
            if (clean.isBlank()) null else Translation(label = clean, speechText = clean)
        }
    }

    private fun AacTranslationCacheEntry.toJson(itemId: String): JSONObject {
        return JSONObject().apply {
            put("itemId", itemId)
            put("sourceLanguage", sourceLanguage)
            put("sourceText", sourceText)
            put("sourceTextHash", sourceTextHash)
            put("targetLanguage", targetLanguage)
            put("translatedAt", translatedAt)
            provider?.let { put("provider", it) }
            model?.let { put("model", it) }
        }
    }

    private fun translationModel(configuredModel: String): String {
        return if (configuredModel.contains("tts", ignoreCase = true)) {
            DEFAULT_TRANSLATION_MODEL
        } else {
            configuredModel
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

    private fun languageName(languageCode: String): String = Locale.forLanguageTag(languageCode).getDisplayName(Locale.ENGLISH).ifBlank { languageCode }

    private val httpClient = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private const val TAG = "AacTranslationCache"
    private const val DEFAULT_TRANSLATION_MODEL = "gpt-4o-mini"
    private const val MAX_ITEMS_BYTES = 512 * 1024L
    private const val PREFS_PRETRANSLATION_STATUS = "aac_pretranslation_status"
    private const val KEY_PRETRANSLATION_LANGUAGE = "language"
    private const val KEY_PRETRANSLATION_MISSING = "missing"
    private const val KEY_PRETRANSLATION_TRANSLATED = "translated"
    private const val KEY_PRETRANSLATION_FAILED = "failed"
}
