package com.rehab2.aac

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Short event bundles only: real WAV + timestamped JPEG samples, explicitly NOT video. */
object EventClips {
    private val worker=Executors.newSingleThreadExecutor()
    private val ticking=java.util.concurrent.atomic.AtomicBoolean(false)
    private val captureQueued=java.util.concurrent.atomic.AtomicInteger(0)
    private var latestCamera:Triple<String,String,JSONObject>?=null
    @Volatile var status="Testni izseki niso vključeni."
        private set
    fun prefs(c:Context,owner:String=AacPatientImages.store(c).currentPatientId())=c.getSharedPreferences("event_clips_848_$owner",Context.MODE_PRIVATE)
    private fun dir(c:Context,owner:String)=File(c.noBackupFilesDir,"live-patients/$owner/event-clips").also { check(it.isDirectory||it.mkdirs()) }
    private fun write(file:File,j:JSONObject){val a=AtomicFile(file);val out=a.startWrite();try{out.write(j.toString().toByteArray());a.finishWrite(out)}catch(e:Exception){a.failWrite(out);throw e}}
    fun rows(c:Context,owner:String=AacPatientImages.store(c).currentPatientId()):List<JSONObject> = dir(c,owner).listFiles().orEmpty().filter { it.extension=="json" }.mapNotNull { runCatching { JSONObject(AtomicFile(it).openRead().bufferedReader().use { r->r.readText() }) }.getOrNull() }.sortedByDescending { it.optLong("createdAt") }
    @Synchronized fun camera(c:Context,owner:String,session:String,body:JSONObject) {
        if(prefs(c,owner).getBoolean("capture",false))latestCamera=Triple(owner,session,JSONObject(body.toString())) else latestCamera=null
    }
    @Synchronized fun forget(){latestCamera=null}
    fun capture(c:Context,owner:String,session:String,question:String,audio:JSONObject) {
        if(!prefs(c,owner).getBoolean("capture",false))return
        if(captureQueued.incrementAndGet()>2){captureQueued.decrementAndGet();status="Zapis izseka zaseden; nov izsek izpuščen.";return}
        val camera=synchronized(this){latestCamera?.takeIf { it.first==owner&&it.second==session&&kotlin.math.abs(it.third.optLong("endMs")-audio.optLong("startMs"))<=20000 }?.third}
        worker.execute { try { runCatching {
            if(AacPatientImages.store(c).currentPatientId()!=owner||!prefs(c,owner).getBoolean("capture",false))return@runCatching
            maintain(c,owner)
            if(rows(c,owner).size>=20){status="Dosežena omejitev 20 izsekov. Najprej pregled/izbris.";return@runCatching}
            val id=UUID.randomUUID().toString();val folder=dir(c,owner);val file=File(folder,"$id.zip");val pending=File(folder,"$id.pending")
            val manifest=JSONObject().put("format","WAV + časovno označene JPEG slike; NI VIDEO").put("session",session)
                .put("question",question.take(2000)).put("speaker","unknown").put("understanding","ni potrjeno")
                .put("audioStartMs",audio.optLong("startMs")).put("audioEndMs",audio.optLong("endMs"))
                .put("cameraStartMs",camera?.optLong("startMs")).put("cameraEndMs",camera?.optLong("endMs"))
            try {
                ZipOutputStream(pending.outputStream()).use { zip->
                    fun entry(name:String,bytes:ByteArray){zip.putNextEntry(ZipEntry(name));zip.write(bytes);zip.closeEntry()}
                    entry("manifest.json",manifest.toString(2).toByteArray())
                    entry("speech.wav",Base64.decode(audio.getString("wav"),Base64.NO_WRAP))
                    val frames=camera?.optJSONArray("frames");if(frames!=null)for(i in 0 until frames.length())entry("frame-$i.jpg",Base64.decode(frames.getString(i),Base64.NO_WRAP))
                }
                check(pending.length()<=2_000_000){"Izsek presega omejitev 2 MB."};check(pending.renameTo(file))
                write(File(folder,"$id.json"),JSONObject().put("id",id).put("patient",owner).put("createdAt",System.currentTimeMillis()).put("state","local").put("question",question.take(500)).put("format",manifest.getString("format")))
                status="Izsek shranjen zasebno za 7 dni; ni poslan."
            }finally{pending.delete()}
        }.onFailure { status="Napaka lokalnega izseka; komunikator ostaja uporaben." } }finally{captureQueued.decrementAndGet()} }
    }
    fun share(c:Context,id:String){val owner=AacPatientImages.store(c).currentPatientId();worker.execute{runCatching{
        check(prefs(c,owner).getBoolean("share",false)){"Deljenje ni dovoljeno."}
        val file=File(dir(c,owner),"$id.json");val row=rows(c,owner).first{it.getString("id")==id}
        check(row.optString("state") !in setOf("delete_pending","deleted"));row.put("state","waiting");write(file,row);maintain(c,owner)
    }.onFailure{status=it.message?:"Napaka izseka"}}}
    fun delete(c:Context,id:String?=null){val owner=AacPatientImages.store(c).currentPatientId();worker.execute{runCatching{
        rows(c,owner).filter{id==null||it.getString("id")==id}.forEach { row->revoke(c,owner,row) };maintain(c,owner)
    }.onFailure{status="Izbris čaka na povezavo."}}}
    fun cancel(c:Context){val owner=AacPatientImages.store(c).currentPatientId();worker.execute{runCatching{rows(c,owner).filter{it.optString("state")=="waiting"}.forEach{it.put("state","local");write(File(dir(c,owner),"${it.getString("id")}.json"),it)};status="Neposlani izseki preklicani."}}}
    fun tick(c:Context){if(!ticking.compareAndSet(false,true))return;worker.execute { try { runCatching {
        File(c.noBackupFilesDir,"live-patients").listFiles().orEmpty().filter { it.isDirectory&&it.name.matches(Regex("[A-Za-z0-9_-]+"))&&File(it,"event-clips").isDirectory }.forEach { maintain(c,it.name) }
    } }finally{ticking.set(false)} }}
    private fun revoke(c:Context,owner:String,row:JSONObject){
        val id=row.getString("id");File(dir(c,owner),"$id.zip").delete()
        if(row.optBoolean("attempted")){row.put("state","delete_pending");write(File(dir(c,owner),"$id.json"),row)}else File(dir(c,owner),"$id.json").delete()
    }
    private fun maintain(c:Context,owner:String){
        var uploads=0
        for(row in rows(c,owner)){
            val id=row.getString("id");val file=File(dir(c,owner),"$id.json")
            if(System.currentTimeMillis()-row.getLong("createdAt")>=7*86400000L&&row.optString("state")!="delete_pending"){revoke(c,owner,row);if(!file.exists())continue}
            if(row.optString("state")=="delete_pending"){
                runCatching { LiveBackend.request(c,"/v1/delivery/clip-delete",JSONObject().put("id",id).put("patient",owner),track=false);file.delete();status="Lokalni in oddaljeni izsek izbrisana." }.onFailure { status="Lokalno izbrisano; preklic oddaljene kopije čaka na povezavo." };continue
            }
            if(row.optString("state")!="waiting"||row.optLong("retryAt")>System.currentTimeMillis())continue
            if(AacPatientImages.store(c).currentPatientId()!=owner)continue
            if(!prefs(c,owner).getBoolean("share",false)){row.put("state","local");write(file,row);continue}
            if(uploads>=1)continue
            uploads++
            try {
                val capability=LiveBackend.request(c,"/v1/delivery/status",track=false);check(capability.optBoolean("privateStorage")){"storitev ni nastavljena"}
                val bytes=File(dir(c,owner),"$id.zip").readBytes();check(bytes.size<=2_000_000)
                row.put("attempted",true);write(file,row)
                LiveBackend.request(c,"/v1/delivery/clip",JSONObject().put("id",id).put("patient",owner).put("createdAt",row.getLong("createdAt")).put("sharingConsent",true).put("zip",Base64.encodeToString(bytes,Base64.NO_WRAP)),track=false)
                row.put("state","stored_private");write(file,row);status="Sprejeto v zasebno shrambo; povezava velja 15 minut."
                if(!prefs(c,owner).getBoolean("share",false))revoke(c,owner,row)
            }catch(_:Exception){row.put("retryAt",System.currentTimeMillis()+300000);write(file,row);status="Izsek čaka; storitev ni nastavljena ali povezava ni uspela."}
        }
    }
    fun link(c:Context,id:String,done:(String?)->Unit){val owner=AacPatientImages.store(c).currentPatientId();worker.execute {
        val url=runCatching{check(prefs(c,owner).getBoolean("share",false));LiveBackend.request(c,"/v1/delivery/clip-link",JSONObject().put("id",id).put("patient",owner),track=false).getString("url")}.getOrNull()
        android.os.Handler(android.os.Looper.getMainLooper()).post { if(AacPatientImages.store(c).currentPatientId()==owner)done(url) }
    }}
}
