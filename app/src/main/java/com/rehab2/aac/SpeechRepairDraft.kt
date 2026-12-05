package com.rehab2.aac

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Durable preview isolated from the active generated cache. No automatic approval. */
object SpeechRepairDraft {
    private fun dir(c:Context,owner:String=AacPatientImages.store(c).currentPatientId()):File {
        require(owner.matches(Regex("[a-zA-Z0-9-]+")))
        return File(c.noBackupFilesDir,"speech-review/$owner").apply { check(isDirectory||mkdirs()) }
    }
    private fun journal(c:Context,owner:String=AacPatientImages.store(c).currentPatientId())=AtomicFile(File(dir(c,owner),"draft.json"))
    fun load(c:Context):JSONObject?=runCatching { journal(c).openRead().use { JSONObject(it.readBytes().toString(Charsets.UTF_8)) } }
        .getOrNull()?.takeIf { it.optString("patient")==AacPatientImages.store(c).currentPatientId() }
    fun file(c:Context,row:JSONObject):File {
        val name=row.getString("file");require(name.matches(Regex("[a-f0-9-]+\\.mp3")))
        return File(dir(c,row.getString("patient")),name)
    }
    @Synchronized fun prepare(c:Context,text:String,language:String,voice:String,speed:Double):JSONObject?=runCatching {
        val owner=AacPatientImages.store(c).currentPatientId()
        val identity=AacSpeechCache(c).generationIdentity(language)
        val bytes=OpenAiAacSpeechApiClient(c).generateSpeech(text,language,voice,speed)?:return null
        check(bytes.isNotEmpty()&&bytes.size<=8_000_000)
        check(identity==AacSpeechCache(c).generationIdentity(language)&&owner==AacPatientImages.store(c).currentPatientId())
        val audio=File(dir(c,owner),"${UUID.randomUUID()}.mp3")
        try {
            audio.outputStream().use { it.write(bytes);it.fd.sync() }
            SpeechPlaybackPreparation.prepare(c,audio){owner==AacPatientImages.store(c).currentPatientId()}
            check(identity==AacSpeechCache(c).generationIdentity(language)&&owner==AacPatientImages.store(c).currentPatientId())
            val row=JSONObject().put("text",text).put("language",language).put("voice",voice).put("speed",speed)
                .put("identity",identity).put("patient",owner).put("file",audio.name).put("createdAt",System.currentTimeMillis())
            val atomic=journal(c,owner)
            val previous=runCatching { atomic.openRead().use { JSONObject(it.readBytes().toString(Charsets.UTF_8)) } }.getOrNull()
            val out=atomic.startWrite()
            try { out.write(row.toString().toByteArray(Charsets.UTF_8));atomic.finishWrite(out) }
            catch(e:Exception){atomic.failWrite(out);throw e}
            previous?.let { runCatching { file(c,it).delete() } };row
        }catch(e:Exception){audio.delete();throw e}
    }.getOrNull()
    @Synchronized fun approve(c:Context,row:JSONObject):File?=runCatching {
        val owner=row.getString("patient")
        check(owner==AacPatientImages.store(c).currentPatientId())
        check(load(c)?.optString("file")==row.getString("file"))
        val language=row.getString("language");val cache=AacSpeechCache(c)
        check(row.getString("identity")==cache.generationIdentity(language))
        val result=cache.saveGeneratedSpeech(row.getString("text"),language,row.getString("voice"),row.getDouble("speed"),file(c,row).readBytes(),true)
        if(result!=null){journal(c,owner).delete();file(c,row).delete()};result
    }.getOrNull()
}
