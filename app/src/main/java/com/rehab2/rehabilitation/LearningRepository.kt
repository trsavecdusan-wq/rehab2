package com.rehab2.rehabilitation

import android.content.Context
import com.rehab2.data.RehabDatabase
import com.rehab2.patient.ProfileDocument
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Uses the existing encrypted clinical database. No names, photographs or microphone data in results. */
class LearningRepository(private val c:Context):java.io.Closeable {
    init {com.rehab2.settings.L10n.init(c)}
    val db=RehabDatabase(c)
    fun settings(owner:String):JSONObject {
        val saved=db.list(owner,"state").firstOrNull{it.id=="learning_settings"}?.value
        if(saved!=null)return saved
        return com.rehab2.settings.SettingsCatalog.defaults(c,owner)
    }
    /** Resolve at session boundaries, without overwriting a deliberate split or other modules. */
    fun forLesson(owner:String):JSONObject {
        val values=JSONObject(settings(owner).toString())
        val profile=ProfileDocument.read(c,owner)
        val chosen=profile.optString("learningLanguage").ifBlank { profile.optString("speechLanguage") }
        return lessonLanguages(values,chosen)
    }
    fun saveSettings(owner:String,value:JSONObject) {
        require(value.getInt("level") in 2..6&&value.getInt("maximum") in 2..6&&value.getInt("rounds") in 1..10)
        require(value.getInt("minutes") in 1..60&&value.getInt("responseDelayMs") in 0..3000)
        require(value.getInt("suggestionMinutes") in listOf(0,30,60,120,240))
        com.rehab2.settings.L10n.requireLanguage(value.getString("instructionLanguage"))
        com.rehab2.settings.L10n.requireLanguage(value.getString("wordLanguage"))
        require(value.getString("source") in listOf("synth","recording","familiar"))
        require(value.optString("voice").length<=200)
        com.rehab2.settings.SettingsStore(c,db).saveLegacy(owner,value)
    }
    fun write(owner:String,kind:String,id:String,value:JSONObject) = db.atomic {
        val old=db.list(owner,kind).firstOrNull{it.id==id};db.put(owner,kind,id,old?.revision?:0,value)
    }
    /** A late write from a destroyed screen cannot overwrite a resumed or terminal session. */
    fun writeResult(owner:String,id:String,value:JSONObject):Boolean {
        require(value.getString("module")=="learning");return writeActivityResult(owner,id,value)
    }
    /** Games share the encrypted result table and stale-write rules, but never enter learning scores. */
    fun writeGameResult(owner:String,id:String,value:JSONObject):Boolean {
        GameRecord.validate(owner,id,value);return writeActivityResult(owner,id,value)
    }
    fun gameResults(owner:String)=db.list(owner,"result").filter{it.value.optString("module")=="games"}.sortedBy{it.value.optLong("at")}
    fun writeDrawingResult(owner:String,id:String,value:JSONObject):Boolean {
        DrawingRecord.validate(owner,id,value);return writeActivityResult(owner,id,value)
    }
    fun drawings(owner:String)=db.list(owner,"result").filter{it.value.optString("module")=="drawing"}.sortedBy{it.value.optLong("at")}
    private fun writeActivityResult(owner:String,id:String,value:JSONObject):Boolean = db.atomic {
        require(value.getLong("generation")>0&&value.getLong("sequence")>0)
        val old=db.list(owner,"result").firstOrNull{it.id==id}
        if(old!=null) {
            val prior=old.value
            require(prior.getString("module")==value.getString("module")){"RESULT_MODULE_CONFLICT"}
            if(prior.toString()==value.toString())return@atomic true
            if(prior.optString("outcome") in listOf("COMPLETED","DECLINED","STOPPED","INTERRUPTED"))return@atomic false
            val generation=value.getLong("generation");val before=prior.optLong("generation")
            if(generation<before||(generation==before&&value.getLong("sequence")<=prior.optLong("sequence")))return@atomic false
        }
        db.put(owner,"result",id,old?.revision?:0,value);true
    }
    fun results(owner:String)=db.list(owner,"result").filter{it.value.optString("module")=="learning"}.sortedBy{it.value.optLong("at")}
    fun evidence(owner:String)=GuideExchange.evidence(db,owner)
    fun samples(owner:String)=GuideExchange.samples(db,owner)
    fun proposal(owner:String,kind:String,lang:String,s:JSONObject)=GuideExchange.proposal(db,owner,kind,lang,s)
    fun acceptLevel(owner:String,kind:String,lang:String,proposal:LearningPolicy.Proposal) {
        val id="learning_level_${kind}_$lang"
        val guide=PersonalGuide(db,owner)
        val p=guide.permission()
        check(p.enabled)
        val old=db.record(owner,"state",id)?.value?.takeIf{
            it.optLong("permission")==p.revision && it.optLong("at")>guide.since()
        }
        val value=JSONObject().put("level",proposal.level).put("permission",p.revision)
            .put("reason",proposal.reason).put("at",System.currentTimeMillis())
        val previous=when{
            old==null->settings(owner).getInt("level")
            old.optInt("level")==proposal.level->old.optInt("previous",proposal.level)
            else->old.getInt("level")
        }
        value.put("previous",previous)
        if(old!=null && old.has("restoreAt"))value.put("restoreAt",old.getLong("restoreAt"))
            .put("restoreLevel",old.getInt("restoreLevel"))
        write(owner,"state",id,value)
    }
    fun rollbackLevels(owner:String) {db.atomic {
        val guide=PersonalGuide(db,owner)
        val permission=guide.permission()
        val cut=guide.since()
        if(permission.enabled)db.list(owner,"state").filter{
            it.id.startsWith("learning_level_") && it.value.optLong("at")>cut &&
                it.value.optLong("permission")==permission.revision
        }.forEach {
            val current=it.value.getInt("level");val prior=it.value.optInt("previous",current)
            val now=System.currentTimeMillis()
            db.put(owner,"state",it.id,it.revision,it.value.put("level",prior).put("previous",current)
                .put("reason","CAREGIVER_RESTORE").put("restoreAt",now).put("restoreLevel",prior).put("at",now))
        }
        Unit
    }}
    fun plan(owner:String)=db.list(owner,"state").firstOrNull{it.id=="learning_plan"}?.value
    fun photos(owner:String)=db.list(owner,"content").filter{it.value.optString("module")=="learning"&&!it.value.optBoolean("removed")}
    fun directory(owner:String):File {require(UUID.fromString(owner).toString()==owner);return File(c.noBackupFilesDir,"learning/$owner").apply{check(isDirectory||mkdirs())}}
    fun file(owner:String,name:String):File? {if(!name.matches(Regex("[a-zA-Z0-9_-]+\\.(jpg|audio|wav)")))return null;return File(directory(owner),name).takeIf{it.isFile}}
    fun addPhoto(owner:String,source:File,sl:String,uk:String,reference:String):String {
        return addPhoto(owner,source,mapOf("sl" to sl,"uk" to uk),reference)
    }
    fun addPhoto(owner:String,source:File,words:Map<String,String>,reference:String):String {
        require(words.isNotEmpty()&&words.keys.all{it in com.rehab2.settings.L10n.supported()}&&words.values.all{it.trim().length in 1..80})
        val gallery=com.rehab2.camera.PatientGallery.folder(c,owner).canonicalFile
        require(source.canonicalFile.parentFile==gallery&&source.isFile&&source.length() in 1..16L*1024*1024)
        require(reference in LearningCatalog.objects.map{it.id})
        val id=UUID.randomUUID().toString();val target=File(directory(owner),"$id.jpg")
        try {com.rehab2.calls.CallImageTransport.prepare(source,target)
            write(owner,"content",id,JSONObject().put("module","learning").put("file",target.name).put("words",JSONObject(words.mapValues{it.value.trim()}))
                .put("sl",words["sl"].orEmpty().trim()).put("uk",words["uk"].orEmpty().trim()).put("reference",reference))
        }catch(e:Exception){target.delete();throw e};return id
    }
    fun removePhoto(owner:String,id:String){val old=photos(owner).first{it.id==id};write(owner,"content",id,old.value.put("removed",true))}
    fun recording(owner:String,item:String,lang:String)=db.list(owner,"content").firstOrNull{it.id=="audio_${item}_$lang"}?.value
    fun recover(owner:String) {db.atomic {results(owner).filter{it.value.optString("outcome")=="ACTIVE"}.forEach {
        db.put(owner,"result",it.id,it.revision,it.value.put("outcome","INTERRUPTED").put("generation",it.value.optLong("generation")+1).put("reason","PROCESS_OR_ACTIVITY_ENDED"))
    }}}
    override fun close(){db.close()}
}

internal fun lessonLanguages(values:JSONObject,chosen:String):JSONObject {
    val allowed=com.rehab2.settings.L10n.supported()
        val words=values.getString("wordLanguage")
        val instructions=values.getString("instructionLanguage")
        if(chosen in allowed && words==instructions && values.optString("lessonLanguageAnchor")!=chosen)
            values.put("wordLanguage",chosen).put("instructionLanguage",chosen)
        return values
    }
