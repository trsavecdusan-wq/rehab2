package com.rehab2.settings

import org.json.JSONObject

/** Stable bundle metadata; a recognized question remains verbatim and is never translated here. */
object EventClipText {
    const val IMAGES = "WAV_JPEG_TIMELINE"
    const val VIDEO = "MP4_WAV_TIMELINE"
    private const val LEGACY_IMAGES = "WAV + časovno označene JPEG slike; NI VIDEO"
    private const val LEGACY_VIDEO = "MP4 video + ločen WAV zvok na skupni časovnici; brez sklepanja o razumevanju"
    private const val LEGACY_MANUAL = "ROČNI TEHNIČNI PREIZKUS — brez prepoznanega vprašanja"

    fun format(row: JSONObject, language: String): String {
        val original = row.optString("format")
        return when (row.optString("formatCode").ifBlank { original }) {
            IMAGES, LEGACY_IMAGES -> L10n.text("screen.monitor.clipFormat.images", language)
            VIDEO, LEGACY_VIDEO -> L10n.text("screen.monitor.clipFormat.video", language)
            else -> original
        }
    }

    fun question(row: JSONObject, language: String): String {
        val original = row.optString("question")
        val legacy = !row.has("questionKind") && original == LEGACY_MANUAL
        return if (row.optString("questionKind") == "technical_test" || legacy)
            L10n.text("monitor.clip.technicalTest", language)
        else original
    }
}
