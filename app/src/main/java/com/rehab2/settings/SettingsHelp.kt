package com.rehab2.settings

import java.text.Normalizer
import java.util.Locale

/** Offline navigation help. Questions never become commands, storage keys or network payloads. */
object SettingsHelp {
    enum class Destination { CATALOG, EXPORTS, HISTORY, RECIPIENTS, GUIDE, RECOVERY }
    data class Topic(val id:String,val destination:Destination,val category:String?=null) {
        fun text(part:String,language:String)=L10n.text("help.settings.$id.$part",language)
    }
    val topics=listOf(
        Topic("languages",Destination.CATALOG,"languages"),
        Topic("learning",Destination.CATALOG,"learning"),
        Topic("speech",Destination.CATALOG,"speech"),
        Topic("access",Destination.CATALOG,"access"),
        Topic("usage",Destination.CATALOG,"usage"),
        Topic("games",Destination.CATALOG,"games"),
        Topic("drawing",Destination.CATALOG,"drawing"),
        Topic("mirror",Destination.CATALOG,"mirror"),
        Topic("modules",Destination.CATALOG,"modules"),
        Topic("reports",Destination.EXPORTS),
        Topic("templates",Destination.EXPORTS),
        Topic("history",Destination.HISTORY),
        Topic("recipients",Destination.RECIPIENTS),
        Topic("guide",Destination.GUIDE),
        Topic("recovery",Destination.RECOVERY)
    )
    private fun words(value:String)=Normalizer.normalize(value,Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"),"").lowercase(Locale.ROOT)
        .split(Regex("[^\\p{L}\\p{N}]+" )).filter{it.isNotBlank()}
    /** A topic is a suggested help page, not an inferred diagnosis or a claim that a setting changed. */
    fun search(query:String,language:String):List<Topic> {
        require(query.length<=500)
        val tokens=words(query)
        if(tokens.isEmpty())return topics
        return topics.map { topic ->
            val stems=words(topic.text("keywords",language))
            topic to stems.count{stem->tokens.any{it.startsWith(stem)}}
        }.filter{it.second>0}.sortedByDescending{it.second}.map{it.first}
    }
    /** Same authoritative catalog; no saved personal values or secrets enter search. */
    fun settings(query:String,language:String)=SettingsCatalog.search(query,language)
        .filter{!it.sensitive&&"local_pin" in it.roles}
}
