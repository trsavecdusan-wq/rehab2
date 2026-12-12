package com.rehab2.settings

import android.content.Context
import com.rehab2.patient.ProfileDocument
import com.rehab2.rehabilitation.LearningCatalog
import org.json.JSONArray
import org.json.JSONObject

/** Shared metadata; each setting identifies its authoritative encrypted record. */
object SettingsCatalog {
    const val SCHEMA=1
    const val VERSION="fg-catalog-12"
    val compatibleVersions=setOf("fg-learning-1","fg-catalog-2","fg-catalog-3","fg-catalog-4","fg-catalog-5","fg-catalog-6","fg-catalog-7","fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11",VERSION)
    fun namespaces(version:String)=when(version){"fg-learning-1"->setOf("learning");"fg-catalog-2"->setOf("learning","usage");"fg-catalog-3"->setOf("learning","usage","games");"fg-catalog-4","fg-catalog-5","fg-catalog-6"->setOf("learning","usage","games","drawing");"fg-catalog-7"->setOf("learning","usage","games","drawing","mirror");"fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11",VERSION->setOf("learning","usage","games","drawing","mirror","modules");else->emptySet()}
    fun supports(version:String,spec:Spec)=spec.namespace in namespaces(version)&&
        (version in setOf("fg-catalog-5","fg-catalog-6","fg-catalog-7","fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11",VERSION)||spec.id !in setOf("games.bubblesLevel","games.butterflyLevel"))&&
        (version in setOf("fg-catalog-6","fg-catalog-7","fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11",VERSION)||spec.id !in setOf("games.puzzleLevel","games.puzzlePhotosEnabled"))&&
        (version in setOf("fg-catalog-9","fg-catalog-10","fg-catalog-11",VERSION)||spec.id!="games.sortingLevel")&&
        (version in setOf("fg-catalog-10","fg-catalog-11",VERSION)||spec.id!="games.gardenLevel")&&
        (version in setOf("fg-catalog-11",VERSION)||spec.id!="games.coffeeLevel")&&
        (version==VERSION||spec.id !in setOf("games.memoriesLevel","games.memoriesPhotosEnabled"))
    enum class Kind { BOOLEAN, INTEGER, ENUM, TEXT, SET, DATE, ORDER }
    data class Text(val key:String) {fun get(language:String)=L10n.text(key,language)}
    data class Spec(val key:String,val category:String,val title:Text,val help:Text,val kind:Kind,
        val defaultValue:Any,val minimum:Int=0,val maximum:Int=0,val choices:List<String> = emptyList(),val unit:String="",
        val scope:String="patient",val roles:Set<String> = setOf("local_pin"),val sensitive:Boolean=false,
        val exportable:Boolean=true,val importable:Boolean=true,val restart:Boolean=false,val immediate:Boolean=false,
        val reversible:Boolean=true,val schema:Int=SCHEMA,val namespace:String="learning",
        val storage:String="learning_settings",val templateAllowed:Boolean=true) {
        val id get()="$namespace.$key"
        val subcategory get()=category
        fun allowed()=when(kind){Kind.INTEGER->"$minimum..$maximum";Kind.BOOLEAN->"true|false";Kind.TEXT->"0..$maximum";Kind.DATE->"empty|YYYY-MM-DD";else->choices.joinToString("|")}
        fun parse(raw:String):Any=when(kind){
            Kind.BOOLEAN->when(raw){"true"->true;"false"->false;else->error("INVALID_BOOLEAN:$id")}
            Kind.INTEGER->raw.toIntOrNull()?.takeIf{it in minimum..maximum}?:error("INVALID_RANGE:$id")
            Kind.ENUM->raw.takeIf{it in choices}?:error("INVALID_CHOICE:$id")
            Kind.TEXT->raw.takeIf{it.length<=maximum&&!it.any{ch->ch<' '}}?:error("INVALID_TEXT:$id")
            Kind.DATE->raw.takeIf{it.isEmpty()||com.rehab2.patient.PatientDates.parse(it)!=null}?:error("INVALID_DATE:$id")
            Kind.SET->{val a=JSONArray(raw);require(a.length()<=choices.size);val v=(0 until a.length()).map{a.getString(it)};require(v.distinct().size==v.size&&v.all{it in choices});JSONArray(v)}
            Kind.ORDER->{val a=JSONArray(raw);require(a.length()==choices.size);val v=(0 until a.length()).map{a.getString(it)};require(v.distinct().size==v.size&&v.toSet()==choices.toSet());JSONArray(v)}
        }
        fun text(value:Any)=if(value is JSONArray)value.toString() else value.toString()
    }
    private fun s(key:String,category:String,kind:Kind,value:Any,min:Int=0,max:Int=0,choices:List<String> = emptyList(),unit:String="")=
        Spec(key,category,Text("setting.learning.$key.title"),Text("setting.learning.$key.help"),kind,value,min,max,choices,unit)
    private fun game(key:String,kind:Kind,value:Any,min:Int=0,max:Int=0,unit:String="")=
        Spec(key,"games",Text("setting.games.$key.title"),Text("setting.games.$key.help"),kind,value,min,max,unit=unit,namespace="games",storage="games_settings")
    private fun drawing(key:String,kind:Kind,value:Any,min:Int=0,max:Int=0,choices:List<String> = emptyList(),unit:String="")=
        Spec(key,"drawing",Text("setting.drawing.$key.title"),Text("setting.drawing.$key.help"),kind,value,min,max,choices,unit,namespace="drawing",storage="drawing_settings")
    private fun mirror(key:String,kind:Kind,value:Any,choices:List<String> = emptyList(),unit:String="")=
        Spec(key,"mirror",Text("setting.mirror.$key.title"),Text("setting.mirror.$key.help"),kind,value,choices=choices,unit=unit,namespace="mirror",storage="mirror_settings",scope="device",templateAllowed=false)
    private fun module(key:String,kind:Kind,value:Any,min:Int=0,max:Int=0,choices:List<String> = emptyList(),unit:String="")=
        Spec(key,"modules",Text("setting.modules.$key.title"),Text("setting.modules.$key.help"),kind,value,min,max,choices,unit,namespace="modules",storage="module_settings",scope="device",templateAllowed=false)
    val all get()=listOf(
        s("enabled","learning",Kind.BOOLEAN,true),
        s("instructionLanguage","languages",Kind.ENUM,"sl",choices=L10n.supported()),
        s("wordLanguage","languages",Kind.ENUM,"sl",choices=L10n.supported()),
        s("level","learning",Kind.INTEGER,2,2,6),
        s("maximum","learning",Kind.INTEGER,4,2,6),
        s("manual","learning",Kind.BOOLEAN,false),
        s("rounds","learning",Kind.INTEGER,3,1,10),
        s("minutes","learning",Kind.INTEGER,10,1,60,unit="min"),
        s("responseDelayMs","access",Kind.INTEGER,300,0,3000,unit="ms"),
        s("suggestionMinutes","learning",Kind.ENUM,"0",choices=listOf("0","30","60","120","240"),unit="min"),
        s("source","speech",Kind.ENUM,"synth",choices=listOf("synth","recording","familiar")),
        s("voice","speech",Kind.TEXT,"",max=200),
        s("preferred","learning",Kind.SET,JSONArray(listOf("objects")),choices=LearningCatalog.categories),
        s("allowed","learning",Kind.SET,JSONArray(LearningCatalog.categories),choices=LearningCatalog.categories),
        Spec("tracking","usage",Text("setting.usage.tracking.title"),Text("setting.usage.tracking.help"),Kind.BOOLEAN,false,
            namespace="usage",storage="usage_settings",templateAllowed=false),
        Spec("startedOn","usage",Text("setting.usage.startedOn.title"),Text("setting.usage.startedOn.help"),Kind.DATE,"",
            namespace="usage",storage="usage_settings",templateAllowed=false),
        game("gamesEnabled",Kind.BOOLEAN,false),
        game("memoryPairs",Kind.INTEGER,2,2,6),
        game("blocksLevel",Kind.INTEGER,1,1,6),
        game("bubblesLevel",Kind.INTEGER,1,1,6),
        game("butterflyLevel",Kind.INTEGER,1,1,6),
        game("puzzleLevel",Kind.INTEGER,1,1,6),
        game("sortingLevel",Kind.INTEGER,1,1,6),
        game("gardenLevel",Kind.INTEGER,1,1,6),
        game("coffeeLevel",Kind.INTEGER,1,1,3),
        game("memoriesLevel",Kind.INTEGER,1,1,3),
        game("memoriesPhotosEnabled",Kind.BOOLEAN,false).copy(templateAllowed=false),
        game("puzzlePhotosEnabled",Kind.BOOLEAN,false).copy(templateAllowed=false),
        game("automaticFall",Kind.BOOLEAN,false),
        game("fallIntervalMs",Kind.INTEGER,3000,800,10000,"ms"),
        drawing("drawingEnabled",Kind.BOOLEAN,false),
        drawing("drawingWidth",Kind.INTEGER,8,2,24,unit="dp"),
        drawing("drawingColor",Kind.ENUM,"blue",choices=com.rehab2.rehabilitation.DrawingDocument.colors),
        drawing("drawingMotifs",Kind.SET,JSONArray(com.rehab2.rehabilitation.DrawingDocument.motifs),choices=com.rehab2.rehabilitation.DrawingDocument.motifs),
        mirror("mirrorPhoto",Kind.BOOLEAN,true),
        mirror("mirrorSound",Kind.BOOLEAN,false),
        mirror("mirrorRearSeconds",Kind.ENUM,"30",choices=listOf("0","10","15","30","60","120","300"),unit="s"),
        mirror("mirrorIdleSeconds",Kind.ENUM,"0",choices=listOf("0","10","15","30","60","120","300"),unit="s"),
        module("moduleVideo",Kind.BOOLEAN,true),module("moduleGallery",Kind.BOOLEAN,true),
        module("moduleMirror",Kind.BOOLEAN,true),module("moduleApps",Kind.BOOLEAN,true),
        module("moduleMusic",Kind.BOOLEAN,false),module("moduleLearning",Kind.BOOLEAN,true),
        module("moduleHeight",Kind.INTEGER,58,58,96,unit="dp"),
        module("moduleOrder",Kind.ORDER,JSONArray(ModuleConfiguration.ids),choices=ModuleConfiguration.ids)
    )
    val byId get()=all.associateBy{it.id}
    /** Search only translated catalog metadata; never index saved patient values or secrets. */
    fun search(query:String,language:String,category:String?=null):List<Spec> {
        val terms=query.lowercase(java.util.Locale.ROOT).split(Regex("[\\s\\p{Z}]+")).filter{it.isNotEmpty()}
        return all.filter { spec ->
            (category==null||spec.category==category) && run {
                val description=listOf(spec.id,spec.title.get(language),spec.help.get(language),SettingsCatalog.category(spec.category,language))
                    .joinToString("\n").lowercase(java.util.Locale.ROOT)
                terms.all{it in description}
            }
        }
    }
    fun defaults(c:Context,owner:String):JSONObject {
        L10n.init(c)
        val p=ProfileDocument.read(c,owner);val lang=p.optString("learningLanguage").ifBlank{p.optString("primaryLanguage","sl")}.takeIf{it in L10n.supported()}?:"sl"
        val result=JSONObject();all.forEach{result.put(it.key,if(it.defaultValue is JSONArray)JSONArray(it.defaultValue.toString()) else it.defaultValue)}
        result.put("instructionLanguage",lang).put("wordLanguage",lang).put("suggestionMinutes",0);return result
    }
    fun category(id:String,lang:String)=L10n.text("ui.category.$id",lang)
}
