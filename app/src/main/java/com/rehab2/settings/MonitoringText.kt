package com.rehab2.settings

import org.json.JSONObject

/** Localize system metadata at presentation time; original observations are a separate field. */
object MonitoringText {
    fun eventName(kind:String,language:String):String {
        val key="monitor.event.$kind"
        return if(L10n.contains(key,language))L10n.text(key,language)
            else L10n.text("monitor.unknownEvent",language)
    }
    fun detail(original:String,presentation:L10n.Message?,language:String):String = listOf(
        presentation?.render(language).orEmpty(),
        if(original.isBlank())"" else L10n.text("monitor.original",language,"text" to original)
    ).filter{it.isNotBlank()}.joinToString("\n")
    fun line(kind:String,elapsedMs:Long,original:String,presentation:L10n.Message?,language:String):String {
        val code=kind.takeIf{it.matches(Regex("[a-z_]{1,60}"))}?:"UNKNOWN"
        return "${L10n.measure(elapsedMs,"ms",language)} — ${eventName(kind,language)} [$code]\n"+detail(original,presentation,language)
    }
    fun jsonLine(row:JSONObject,language:String):String {
        val message=row.optJSONObject("presentation")?.let {
            runCatching { L10n.messageFromJson(it) }.getOrElse { L10n.message("monitor.invalidContext") }
        }
        return line(row.optString("kind"),row.optLong("ms"),row.optString("detail"),message,language)
    }
}
