package com.rehab2.settings

import android.content.Context
import com.rehab2.patient.ProfileDocument
import com.rehab2.rehabilitation.LearningCatalog
import org.json.JSONArray
import org.json.JSONObject

/** Metadata only. Values remain in the existing learning_settings record in RehabDatabase. */
object SettingsCatalog {
    const val SCHEMA=1
    const val VERSION="fg-learning-1"
    enum class Kind { BOOLEAN, INTEGER, ENUM, TEXT, SET }
    data class Text(val key:String) {fun get(language:String)=L10n.text(key,language)}
    data class Spec(val key:String,val category:String,val title:Text,val help:Text,val kind:Kind,
        val defaultValue:Any,val minimum:Int=0,val maximum:Int=0,val choices:List<String> = emptyList(),val unit:String="",
        val scope:String="patient",val roles:Set<String> = setOf("local_pin"),val sensitive:Boolean=false,
        val exportable:Boolean=true,val importable:Boolean=true,val restart:Boolean=false,val immediate:Boolean=false,
        val reversible:Boolean=true,val schema:Int=SCHEMA) {
        val id get()="learning.$key"
        val subcategory get()=category
        fun allowed()=when(kind){Kind.INTEGER->"$minimum..$maximum";Kind.BOOLEAN->"true|false";Kind.TEXT->"0..$maximum";else->choices.joinToString("|")}
        fun parse(raw:String):Any=when(kind){
            Kind.BOOLEAN->when(raw){"true"->true;"false"->false;else->error("INVALID_BOOLEAN:$id")}
            Kind.INTEGER->raw.toIntOrNull()?.takeIf{it in minimum..maximum}?:error("INVALID_RANGE:$id")
            Kind.ENUM->raw.takeIf{it in choices}?:error("INVALID_CHOICE:$id")
            Kind.TEXT->raw.takeIf{it.length<=maximum&&!it.any{ch->ch<' '}}?:error("INVALID_TEXT:$id")
            Kind.SET->{val a=JSONArray(raw);require(a.length()<=choices.size);val v=(0 until a.length()).map{a.getString(it)};require(v.distinct().size==v.size&&v.all{it in choices});JSONArray(v)}
        }
        fun text(value:Any)=if(value is JSONArray)value.toString() else value.toString()
    }
    private fun s(key:String,category:String,kind:Kind,value:Any,min:Int=0,max:Int=0,choices:List<String> = emptyList(),unit:String="")=
        Spec(key,category,Text("setting.learning.$key.title"),Text("setting.learning.$key.help"),kind,value,min,max,choices,unit)
    val all=listOf(
        s("enabled","learning",Kind.BOOLEAN,true),
        s("instructionLanguage","languages",Kind.ENUM,"sl",choices=listOf("sl","uk")),
        s("wordLanguage","languages",Kind.ENUM,"sl",choices=listOf("sl","uk")),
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
        s("allowed","learning",Kind.SET,JSONArray(LearningCatalog.categories),choices=LearningCatalog.categories)
    )
    val byId=all.associateBy{it.id}
    init {check(byId.size==all.size)}
    fun defaults(c:Context,owner:String):JSONObject {
        val p=ProfileDocument.read(c,owner);val lang=p.optString("learningLanguage").ifBlank{p.optString("primaryLanguage","sl")}.let{if(it=="uk")it else "sl"}
        val result=JSONObject();all.forEach{result.put(it.key,if(it.defaultValue is JSONArray)JSONArray(it.defaultValue.toString()) else it.defaultValue)}
        result.put("instructionLanguage",lang).put("wordLanguage",lang).put("suggestionMinutes",0);return result
    }
    fun category(id:String,lang:String)=L10n.text("ui.category.$id",lang)
}
