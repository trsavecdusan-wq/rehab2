package com.rehab2.aac.ai

import java.util.UUID

enum class SuggestionStatus { DETECTED, TEMPORARY, ADMIN_REVIEW, APPROVED, REJECTED, MERGED_WITH_EXISTING }
enum class TemporaryCategory { PERSON, PLACE, FOOD, DRINK, CLOTHING, ACTIVITY, HEALTH, OTHER }

data class AacSuggestion(
    val id: String = UUID.randomUUID().toString(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val normalizedMeaning: String,
    val labelSl: String,
    val labelUk: String = "",
    val speechSl: String = "",
    val speechUk: String = "",
    val suggestedParentId: String? = null,
    val semanticTags: List<String> = emptyList(),
    val sourceType: String = "LOCAL",
    val sourceContext: String = "",
    val confidence: Double = 0.0,
    val status: SuggestionStatus = SuggestionStatus.DETECTED,
    val temporaryCategory: TemporaryCategory = TemporaryCategory.OTHER,
    val duplicateOfItemId: String? = null,
    val adminNote: String = "",
    val baseLanguage: String = "sl",
    val content: Map<String, Map<String, String>> = emptyMap()
) {
    /** Same content schema/resolver as the other draft queue; legacy columns are aliases only. */
    fun contentJson() = org.json.JSONObject().put("baseLanguage",baseLanguage)
        .put("labelSl",labelSl).put("labelUk",labelUk).put("speechSl",speechSl).put("speechUk",speechUk)
        .put("content",org.json.JSONObject().also { all -> content.forEach { (language,fields) -> all.put(language,org.json.JSONObject(fields)) } })
    fun label(language:String)=com.rehab2.aac.DraftContent.value(contentJson(),language,"label")
    fun speech(language:String)=com.rehab2.aac.DraftContent.value(contentJson(),language,"speech")
    fun languages()=com.rehab2.aac.DraftContent.languages(contentJson())
    fun withContent(row:org.json.JSONObject):AacSuggestion {
        val all=com.rehab2.aac.DraftContent.canonical(row)
        val values=all.keys().asSequence().associateWith { language ->
            val fields=all.getJSONObject(language)
            fields.keys().asSequence().associateWith { key -> fields.get(key).also { require(it is String) }.toString() }
        }
        return copy(baseLanguage=com.rehab2.aac.DraftContent.base(row),content=values,
            labelSl=com.rehab2.aac.DraftContent.value(row,"sl","label"),labelUk=com.rehab2.aac.DraftContent.value(row,"uk","label"),
            speechSl=com.rehab2.aac.DraftContent.value(row,"sl","speech"),speechUk=com.rehab2.aac.DraftContent.value(row,"uk","speech"))
    }
}
