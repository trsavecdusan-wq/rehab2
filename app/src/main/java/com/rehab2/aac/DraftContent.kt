package com.rehab2.aac

import com.rehab2.settings.L10n
import org.json.JSONArray
import org.json.JSONObject

/** Language maps are authoritative. Flat SL/UK fields are a read/write compatibility boundary. */
object DraftContent {
    val fields=listOf("label","speech","reason","motif","meaning","placement")
    private val languageTag=Regex("[a-zA-Z]{2,8}(-[a-zA-Z0-9]{1,8})*")
    private val legacyLabels=mapOf("sl" to "labelSl","uk" to "labelUk")
    private val legacySpeech=mapOf("sl" to "speechSl","uk" to "speechUk")
    fun base(row:JSONObject)=row.optString("baseLanguage").takeIf{it.matches(languageTag)}?:"sl"
    fun languages(row:JSONObject):List<String> = (L10n.supported()+
        row.optJSONObject("content")?.keys()?.asSequence()?.toList().orEmpty()+
        legacyLabels.filter{row.optString(it.value).isNotBlank()}.keys+
        legacySpeech.filter{row.optString(it.value).isNotBlank()}.keys+base(row)).filter{it.matches(languageTag)}.distinct()
    fun value(row:JSONObject,language:String,field:String):String {
        require(field in fields)
        val content=row.optJSONObject("content")?.optJSONObject(language)
        if(content?.has(field)==true)return content.optString(field)
        val legacy=when(field) {
            "label" -> legacyLabels[language]
            "speech" -> legacySpeech[language]
            "reason","motif" -> field.takeIf{language==base(row)}
            "meaning","placement" -> (field+"Sl").takeIf{language=="sl"}
            else -> null
        }
        return legacy?.let{row.optString(it)}.orEmpty()
    }
    /** Returns a copy; read-only rendering never migrates or rewrites stored evidence. */
    fun canonical(row:JSONObject):JSONObject {
        val all=row.optJSONObject("content")?.let{JSONObject(it.toString())}?:JSONObject()
        languages(row).forEach { language ->
            val content=all.optJSONObject(language)?:JSONObject()
            fields.forEach { field -> if(!content.has(field))value(row,language,field).takeIf{it.isNotBlank()}?.let{content.put(field,it)} }
            if(content.length()>0)all.put(language,content)
        }
        return all
    }
    fun set(row:JSONObject,language:String,field:String,text:String) {
        require(language.matches(languageTag)&&field in fields&&text.length<=2000)
        val all=canonical(row);val content=all.optJSONObject(language)?:JSONObject()
        content.put(field,text);all.put(language,content);row.put("content",all)
        syncAliases(row)
    }
    fun copyIncoming(row:JSONObject,incoming:JSONObject) {
        val all=canonical(row);val source=canonical(incoming)
        source.keys().forEach { language ->
            require(language.matches(languageTag))
            val content=source.getJSONObject(language);val target=all.optJSONObject(language)?:JSONObject()
            fields.forEach { field -> if(content.has(field)) {
                val value=content.get(field);require(value is String && value.length<=2000)
                target.put(field,value)
            } }
            all.put(language,target)
        }
        row.put("content",all);syncAliases(row)
    }
    private fun syncAliases(row:JSONObject) {
        legacyLabels.forEach{(language,key)->row.put(key,value(row,language,"label"))}
        legacySpeech.forEach{(language,key)->row.put(key,value(row,language,"speech"))}
        for(field in listOf("reason","motif"))row.put(field,value(row,base(row),field))
        for(field in listOf("meaning","placement"))row.put(field+"Sl",value(row,"sl",field))
    }
    fun values(row:JSONObject,field:String):Map<String,String> = languages(row).associateWith{value(row,it,field)}.filterValues{it.isNotBlank()}
    fun complete(row:JSONObject,required:List<String>):Boolean = required.isNotEmpty()&&required.all {
        it.matches(languageTag)&&value(row,it,"label").isNotBlank()&&value(row,it,"speech").isNotBlank()
    }
    /** Existing approvals keep their language contract when another language pack is added. */
    fun approvedLanguages(row:JSONObject):List<String> = row.optJSONArray("approvedLanguages")?.let { a ->
        (0 until a.length()).map{a.optString(it)}.distinct()
    }?:listOf("sl","uk") // Old approvals always required these two languages.
    fun markApprovedLanguages(row:JSONObject,required:List<String>) { require(complete(row,required));row.put("approvedLanguages",JSONArray(required)) }
    /** An existing icon that already opens sub-icons. A speaking icon must never turn into a menu. */
    fun isMenu(item:AacItem)=item.children.isNotEmpty() || item.opensSubicons
    /** Additions only: every existing icon keeps its place, words, picture and action.
     * A menu gets the new sub-icons after its own; new main icons come after all others. */
    fun append(catalog:List<AacItem>,additions:List<AacItem>):List<AacItem> {
        val ids=catalog.mapTo(HashSet()){it.id}
        val fresh=additions.filter{it.id !in ids}.distinctBy{it.id}
        return catalog.map{item->
            val children=fresh.filter{it.parentId==item.id}.map{it.id}
            if(children.isEmpty())item else item.copy(children=(item.children+children).distinct())
        }+fresh
    }
    fun toItem(row:JSONObject):AacItem {
        val parent=row.optString("parent").takeIf{it.isNotBlank()}
        val labels=values(row,"label");val speech=values(row,"speech");val base=base(row)
        return AacItem(id=row.getString("id"),labelSl=labels["sl"].orEmpty(),labelUk=labels["uk"],imagePath="",actionType="speak",targetPageId="",
            speakTextSl=speech["sl"],speakTextUk=speech["uk"],speechText=speech[base],baseLanguage=base,
            labelByLanguage=labels,speechTextByLanguage=speech,activeLanguages=approvedLanguages(row),
            parentId=parent,visibleUnderIds=listOfNotNull(parent),isRootItem=parent==null,isHiddenUntilParent=parent!=null,
            conceptId=row.getString("id"),userEdited=true,addsToSentence=false,speaksImmediately=true,priority=Int.MAX_VALUE)
    }
}
