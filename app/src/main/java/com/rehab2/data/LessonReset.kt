package com.rehab2.data

import com.rehab2.rehabilitation.ChoiceOrigin
import com.rehab2.rehabilitation.LearningCatalog
import com.rehab2.rehabilitation.PersonalGuide
import org.json.JSONObject

/** Only a caregiver's explicit return level. Never publish auto-derived difficulty,
 * trial results, assistance settings or the device permission revision. */
internal class LessonReset(private val db:RehabDatabase,private val owner:String,private val revision:Long){
    data class Target(val category:String,val mode:String,val language:String)
    data class Value(val level:Int,val at:Long)
    companion object {
        fun target(field:String):Target {
            val category=field.substringBefore('_')
            val language=field.substringAfterLast('_')
            val mode=field.substringAfter('_').substringBeforeLast('_')
            require(category in LearningCatalog.categories && language in setOf("sl","uk"))
            require(mode in LearningCatalog.modes || mode=="sequence_next")
            require(field=="${category}_${mode}_${language}")
            return Target(category,mode,language)
        }
        fun parse(field:String,data:String):Value{
            target(field)
            val level=data.substringBefore('/').toInt()
            val at=data.substringAfter('/').toLong()
            require(level in 2..6 && at in 1..9007199254740991L && data=="$level/$at")
            return Value(level,at)
        }
        private const val PREFIX="learning_level_"
    }
    private val guide=PersonalGuide(db,owner)
    private fun permitted(){
        val p=guide.permission()
        check(p.enabled && p.revision==revision)
    }
    private fun encode(field:String,v:JSONObject?,cut:Long):String{
        if(v==null || v.optLong("permission")!=revision || !v.has("restoreAt"))return ""
        if(v.getLong("restoreAt")<=cut)return ""
        val data=v.getInt("restoreLevel").toString()+"/"+v.getLong("restoreAt")
        parse(field,data)
        return data
    }
    fun entries():Map<String,String> = db.atomic {
        permitted()
        val cut=guide.since()
        val result=linkedMapOf<String,String>()
        for(row in db.list(owner,"state")){
            if(!row.id.startsWith(PREFIX))continue
            val field=row.id.removePrefix(PREFIX)
            if(runCatching{target(field)}.isFailure)continue
            val encoded=encode(field,row.value,cut)
            if(encoded.isNotEmpty())result[field]=encoded
        }
        result
    }
    fun apply(field:String,expected:String,data:String,now:Long,allowed:()->Unit):Boolean=db.atomic{
        allowed()
        permitted()
        val next=parse(field,data)
        val cut=guide.since()
        if(next.at<=cut || next.at>now+300000)return@atomic false
        val key=PREFIX+field
        val row=db.record(owner,"state",key)
        if(encode(field,row?.value,cut)!=expected)return@atomic false
        // Newer local trial metadata survives. The proposal algorithm recomputes
        // from the reviewed return level plus evidence after its timestamp.
        val current=row?.value?.takeIf{it.optLong("permission")==revision && it.optLong("at")>cut}
        val v=if(current==null)JSONObject() else JSONObject(current.toString())
        if(v.optLong("at")<=next.at){
            v.put("previous",v.optInt("level",next.level)).put("level",next.level)
                .put("at",next.at).put("reason","CAREGIVER_RESTORE")
        }
        v.put("restoreAt",next.at).put("restoreLevel",next.level).put("permission",revision)
        db.put(owner,"state",key,row?.revision?:0,v)
        allowed()
        permitted()
        check(cut==guide.since())
        ChoiceOrigin.invalidate(owner)
        true
    }
}
