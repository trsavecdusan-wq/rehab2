package com.rehab2.aac

import org.json.JSONObject

/** Read-only compatibility adapter. Language maps are authoritative, including explicit empty values. */
data class AacLanguageFields(
    val baseLanguage: String,
    val labels: Map<String, String>,
    val speech: Map<String, String>,
    val questions: Map<String, String>
) {
    companion object {
        fun textMap(json: JSONObject?): Map<String, String> = buildMap {
            json?.keys()?.forEach { raw ->
                if (raw.isNotBlank()) {
                    val language = AacLanguageResolver.normalize(raw)
                    val value = json.opt(raw)
                    if (language.matches(Regex("[a-zA-Z]{2,8}(-[a-zA-Z0-9]{1,8})*")) && value is String)
                        put(language, value)
                }
            }
        }

        fun read(row: JSONObject, node: Boolean = false): AacLanguageFields {
            val base = AacLanguageResolver.normalize(row.optString("baseLanguage").ifBlank { row.optString("base_language") })
            fun value(vararg names: String): String? = names.firstNotNullOfOrNull { (row.opt(it) as? String)?.takeIf { text -> text.isNotBlank() } }
            fun fields(name: String, generic: String?, legacy: Map<String, String?>, alias: String? = null): Map<String, String> {
                val result = textMap(alias?.let { row.optJSONObject(it) }).toMutableMap()
                result.putAll(textMap(row.optJSONObject(name)))
                legacy.forEach { (language, text) -> if (text != null) result.putIfAbsent(language, text) }
                if (generic != null) result.putIfAbsent(base, generic)
                return result.toMap()
            }
            return AacLanguageFields(base,
                fields("labelByLanguage", if (node) value("title") else value("text", "label"),
                    mapOf("sl" to value("labelSl"), "uk" to value(if (node) "titleUk" else "labelUk"), "en" to value("labelEn")),
                    if (node) "titleByLanguage" else null),
                fields("speechTextByLanguage", value("speechText"), mapOf("sl" to value("speakTextSl", "speechTextSl"),
                    "uk" to value("speakTextUk", "speechTextUk"), "en" to value("speechTextEn", "speakTextEn"))),
                fields("questionByLanguage", value("question"), mapOf("sl" to value("questionSl"), "uk" to value("questionUk"))))
        }
    }
}
