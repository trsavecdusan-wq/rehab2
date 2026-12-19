package com.rehab2.aac

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

object AacSampleContentCreator {
    private const val TAG = "AacSampleContentCreator"

    data class Result(
        val createdFiles: List<String>,
        val skippedFiles: List<String>,
        val failed: Boolean
    )

    fun createIfMissing(context: Context): Result {
        com.rehab2.settings.L10n.init(context)
        val created = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        val itemsFile = AacStoragePaths.getAacItemsFile(context)
        val profilesDir = AacStoragePaths.getProfilesDataDir(context)
        val customIconsDir = AacStoragePaths.getIconsCustomDir(context)
        val socaIconsDir = AacStoragePaths.getIconsSocaDir(context)
        val arasaacIconsDir = AacStoragePaths.getIconsArasaacDir(context)
        if (
            itemsFile == null ||
            profilesDir == null ||
            customIconsDir == null ||
            socaIconsDir == null ||
            arasaacIconsDir == null
        ) {
            return Result(created, skipped, failed = true)
        }

        return try {
            if (!AacStoragePaths.ensureAacContentDirs(context)) {
                return Result(created, skipped, failed = true)
            }

            val profileFiles = listOf(
                java.io.File(profilesDir, "dom.json") to buildDomProfileJson(),
                java.io.File(profilesDir, "video_call.json") to buildVideoCallProfileJson(),
                java.io.File(profilesDir, "real_world.json") to buildRealWorldProfileJson()
            )

            val (home, homeJson) = profileFiles.first()
            // Never graft a sample home onto an existing patient tree, or vice versa.
            if (itemsFile.exists() != home.exists()) return Result(created, skipped, failed = true)
            if (itemsFile.exists()) {
                skipped += itemsFile.absolutePath
                skipped += home.absolutePath
            } else {
                val structure = context.assets.open("aac/sample_catalog.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                AacHomeTransaction.commit(itemsFile,home,null,null,
                    prepareItems(structure).toString(2).toByteArray(Charsets.UTF_8),
                    homeJson.toString(2).toByteArray(Charsets.UTF_8))
                created += itemsFile.absolutePath
                created += home.absolutePath
            }
            profileFiles.drop(1).forEach { (profileFile, profileJson) ->
                if (profileFile.exists()) {
                    skipped += profileFile.absolutePath
                } else {
                    ensureParentExists(profileFile.parentFile)
                    AacDocumentStore.store(profileFile,false).commit(null,profileJson.toString(2).toByteArray(Charsets.UTF_8))
                    created += profileFile.absolutePath
                }
            }

            Result(created, skipped, failed = false)
        } catch (error: Exception) {
            Log.w(TAG, "AAC_SAMPLE CREATE_FAILED")
            Result(created, skipped, failed = true)
        }
    }

    private fun ensureParentExists(dir: java.io.File?) {
        if (dir == null) throw IllegalStateException("Storage directory is unavailable.")
        if (!dir.exists() && !dir.mkdirs()) {
            throw IllegalStateException("Could not create directory: ${dir.absolutePath}")
        }
    }

    /** New sample files only. Existing files are skipped before reading or preparing this template. */
    fun prepareItems(structure: String): JSONObject {
        val json=JSONObject(structure)
        val items=json.getJSONArray("items")
        val languages=com.rehab2.settings.L10n.supported()
        for(index in 0 until items.length()) {
            val row=items.getJSONObject(index)
            val id=row.getString("id")
            fun texts(field:String)=JSONObject().apply {
                languages.forEach { language -> put(language,com.rehab2.settings.L10n.text("content.sample.$id.$field",language)) }
            }
            val labels=texts("label");val speech=texts("speech")
            row.optString("labelEn").takeIf { it.isNotBlank() }?.let { if(!labels.has("en"))labels.put("en",it) }
            row.optString("speechTextEn").takeIf { it.isNotBlank() }?.let { if(!speech.has("en"))speech.put("en",it) }
            row.put("labelByLanguage",labels).put("speechTextByLanguage",speech).put("baseLanguage","sl")
                .put("activeLanguages",JSONArray((languages+listOf("en").filter { labels.has(it)||speech.has(it) }).distinct()))
                .put("labelSl",labels.getString("sl")).put("labelUk",labels.optString("uk"))
                .put("text",labels.getString("sl")).put("baseText",labels.getString("sl"))
                .put("speakTextSl",speech.getString("sl")).put("speakTextUk",speech.optString("uk"))
                .put("speechText",speech.getString("sl"))
            if(com.rehab2.settings.L10n.contains("content.sample.$id.question","sl")) {
                val questions=row.optJSONObject("questionByLanguage")?:JSONObject()
                languages.forEach { questions.put(it,com.rehab2.settings.L10n.text("content.sample.$id.question",it)) }
                row.put("questionByLanguage",questions)
                if(row.optBoolean("hasFollowUpQuestion"))row.put("followUpQuestion",questions.getString("sl"))
            }
            row.remove("hasFollowUpQuestion")
        }
        return json
    }

    private fun buildDomProfileJson(): JSONObject {
        return buildProfileJson(
            id = "dom",
            displayName = com.rehab2.settings.L10n.text("content.aacProfile.dom","sl"),
            icon = "custom/dom.png",
            context = AacCommunicationContext.NORMAL_COMMUNICATION,
            itemIds = listOf("no", "yes", "dont_understand", "thank_you", "sorry", "help", "pain", "thirsty")
        )
    }

    private fun buildVideoCallProfileJson(): JSONObject {
        return buildProfileJson(
            id = "video_call",
            displayName = com.rehab2.settings.L10n.text("content.aacProfile.video_call","sl"),
            icon = "arasaac/video_call.png",
            context = AacCommunicationContext.VIDEO_CALL_COMMUNICATION,
            itemIds = listOf("no", "yes", "dont_understand", "thank_you", "sorry", "help", "pain")
        )
    }

    private fun buildRealWorldProfileJson(): JSONObject {
        return buildProfileJson(
            id = "real_world",
            displayName = com.rehab2.settings.L10n.text("content.aacProfile.real_world","sl"),
            icon = "soca/real_world.png",
            context = AacCommunicationContext.REAL_WORLD_ASSISTANT,
            itemIds = listOf("no", "yes", "dont_understand", "thank_you", "sorry", "soca_water", "soca_wc", "soca_help", "soca_pain", "thirsty")
        )
    }

    private fun buildProfileJson(
        id: String,
        displayName: String,
        icon: String,
        context: AacCommunicationContext,
        itemIds: List<String>
    ): JSONObject {
        return JSONObject()
            .put("id", id)
            .put("displayName", displayName)
            .put("displayNameByLanguage",JSONObject().apply { com.rehab2.settings.L10n.supported().forEach { put(it,com.rehab2.settings.L10n.text("content.aacProfile.$id",it)) } })
            .put("icon", icon)
            .put("context", context.name)
            .put("itemIds", JSONArray().apply {
                itemIds.forEach { put(it) }
            })
            .put("enabled", true)
    }

}
