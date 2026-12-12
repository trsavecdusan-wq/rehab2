package com.rehab2.settings

import java.util.UUID

object SettingsCsv {
    val columns=listOf("id","category","description","current_value","new_value","type","unit","allowed","scope","editable","revision","schema","catalog","patient","export_id")
    data class Preview(val owner:String,val revision:Long,val changes:Map<String,String>,val unchanged:Int,val errors:List<String>,val template:Boolean,val exportId:String) {val valid get()=errors.isEmpty()}
    fun templateSpecs()=SettingsCatalog.all.filter{it.exportable&&!it.sensitive&&it.templateAllowed&&it.key !in listOf("source","voice")}
    fun export(snapshot:SettingsStore.Snapshot,language:String,template:Boolean=false):ByteArray =
        exportRows(snapshot,language,template,if(template)templateSpecs() else SettingsCatalog.all.filter{it.exportable&&!it.sensitive})
    /** A template is an explicit subset, never a copy of private or device-specific fields. */
    fun exportSelectedTemplate(snapshot:SettingsStore.Snapshot,language:String,selected:List<String>):ByteArray {
        val allowed=templateSpecs()
        require(selected.isNotEmpty()&&selected.distinct().size==selected.size&&selected.all{id->allowed.any{it.id==id}}){"INVALID_TEMPLATE_SELECTION"}
        return exportRows(snapshot,language,true,allowed.filter{it.id in selected})
    }
    private fun exportRows(snapshot:SettingsStore.Snapshot,language:String,template:Boolean,specs:List<SettingsCatalog.Spec>):ByteArray {
        L10n.requireLanguage(language)
        val rows=mutableListOf(listOf("#REHAB_SETTINGS","2",SettingsCatalog.VERSION,language),columns,columns.map{L10n.text("csv.$it",language)});val export=UUID.randomUUID().toString()
        specs.forEach {s->val value=s.text(snapshot.values.get(s.key));rows.add(listOf(s.id,SettingsCatalog.category(s.category,language),s.title.get(language),value,value,s.kind.name,s.unit,s.allowed(),s.scope,s.importable.toString(),if(template)"0" else snapshot.revision.toString(),"1",SettingsCatalog.VERSION,if(template)"template" else snapshot.owner,export))}
        return SafeCsv.write(rows).toByteArray(Charsets.UTF_8)
    }
    fun preview(bytes:ByteArray,snapshot:SettingsStore.Snapshot,allowTemplate:Boolean=false):Preview {
        require(bytes.size<=524288)
        val decoder=Charsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
        val rows=SafeCsv.read(decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString())
        require(rows.size>=3&&rows[0].size==4&&rows[0][0]=="#REHAB_SETTINGS"&&rows[0][2] in SettingsCatalog.compatibleVersions){"CSV_HEADER"}
        val catalog=rows[0][2]
        val language=rows[0][3]
        val dataStart=when(rows[0][1]) {
            "1" -> { // Exact compatibility with the first shipped format.
                L10n.requireLanguage(language);require(rows[1]==columns.map{L10n.text("csv.$it",language)}){"CSV_HEADER"};2
            }
            "2" -> {
                require(language.matches(Regex("[a-zA-Z]{2,8}(-[a-zA-Z0-9]{1,8})*"))&&language.length<=64){"CSV_HEADER"}
                require(rows.size>=4&&rows[1]==columns&&rows[2].size==columns.size){"CSV_HEADER"}
                // Human labels are presentation, not a schema or authorization decision.
                // A revised translation or unavailable display pack must not break an import.
                3
            }
            else -> error("CSV_HEADER")
        }
        val errors=mutableListOf<String>();val seen=hashSetOf<String>();val changes=linkedMapOf<String,String>();var unchanged=0;var exportId="";var isTemplate=false
        for(row in rows.drop(dataStart)){
            if(row.size!=columns.size){errors.add("CSV_COLUMNS");continue}
            val id=row[0];if(!seen.add(id)){errors.add("DUPLICATE:$id");continue};val s=SettingsCatalog.byId[id]
            if(s==null){errors.add("UNKNOWN:$id");continue}
            val template=row[13]=="template";if(seen.size==1){isTemplate=template;exportId=row[14]}
            if(template&&(!s.templateAllowed||s.key in listOf("source","voice")))errors.add("PERSONAL_TEMPLATE_FIELD:$id")
            if(template!=isTemplate||row[14]!=exportId||runCatching{UUID.fromString(exportId).toString()==exportId}.getOrDefault(false).not())errors.add("EXPORT_ID:$id")
            if(row[11]!="1"||row[12]!=catalog||!SettingsCatalog.supports(catalog,s))errors.add("SCHEMA:$id")
            if(if(template)!allowTemplate else row[13]!=snapshot.owner)errors.add("PATIENT:$id")
            if(row[10]!=(if(template)"0" else snapshot.revision.toString()))errors.add("REVISION:$id")
            if(row[5]!=s.kind.name||row[6]!=s.unit||row[7]!=s.allowed()||row[8]!=s.scope||row[9]!=s.importable.toString()||!s.importable||s.sensitive)errors.add("METADATA:$id")
            if(!template&&row[3]!=s.text(snapshot.values.get(s.key)))errors.add("BASELINE:$id")
            val parsed=runCatching{s.parse(row[4])}.getOrElse{errors.add("INVALID:$id");null}
            if(parsed!=null){if(s.text(parsed)==s.text(snapshot.values.get(s.key)))unchanged++ else changes[id]=s.text(parsed)}
        }
        return Preview(snapshot.owner,snapshot.revision,changes,unchanged,errors.distinct(),isTemplate,exportId)
    }
}
