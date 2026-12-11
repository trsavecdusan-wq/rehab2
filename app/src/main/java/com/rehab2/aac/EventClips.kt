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

/** Private event bundles. Optional real MP4 capture needs a separate opt-in. */
object EventClips {
    fun formatLabel(c:Context,row:JSONObject):String = com.rehab2.settings.EventClipText.format(row,com.rehab2.settings.L10n.ui(c))
    fun questionLabel(c:Context,row:JSONObject):String = com.rehab2.settings.EventClipText.question(row,com.rehab2.settings.L10n.ui(c))
    fun stateLabel(c:Context,row:JSONObject):String {
        val state=row.optString("state").takeIf { it in setOf("local","waiting","delete_pending","deleted","stored_private") } ?: "unknown"
        return com.rehab2.settings.L10n.uiText(c,"screen.monitor.clipState.$state")
    }
    private val worker=Executors.newSingleThreadExecutor()
    private val ticking=java.util.concurrent.atomic.AtomicBoolean(false)
    private val captureQueued=java.util.concurrent.atomic.AtomicInteger(0)
    private var latestCamera:Triple<String,String,JSONObject>?=null
    @Volatile var status=com.rehab2.settings.L10n.message("screen.monitor.5aa3c7bc1dcf")
        private set
    fun prefs(c:Context,owner:String=AacPatientImages.store(c).currentPatientId())=c.getSharedPreferences("event_clips_848_$owner",Context.MODE_PRIVATE)
    private fun dir(c:Context,owner:String)=File(c.noBackupFilesDir,"live-patients/$owner/event-clips").also { check(it.isDirectory||it.mkdirs()) }
    private fun write(file:File,j:JSONObject){val a=AtomicFile(file);val out=a.startWrite();try{out.write(j.toString().toByteArray());a.finishWrite(out)}catch(e:Exception){a.failWrite(out);throw e}}
    fun rows(c:Context,owner:String=AacPatientImages.store(c).currentPatientId()):List<JSONObject> = dir(c,owner).listFiles().orEmpty().filter { it.extension=="json" }.mapNotNull { runCatching { JSONObject(AtomicFile(it).openRead().bufferedReader().use { r->r.readText() }) }.getOrNull() }.sortedByDescending { it.optLong("createdAt") }
    @Synchronized fun camera(c:Context,owner:String,session:String,body:JSONObject) {
        if(prefs(c,owner).getBoolean("capture",false))latestCamera=Triple(owner,session,JSONObject(body.toString())) else latestCamera=null
    }
    @Synchronized fun forget(){latestCamera=null}
    fun testVideo(c:Context) {
        val owner=AacPatientImages.store(c).currentPatientId()
        if(!LiveTestSession.active||!prefs(c,owner).getBoolean("capture",false)||!prefs(c,owner).getBoolean("video",false)){
            status=com.rehab2.settings.L10n.message("screen.monitor.8f3f22d2a369");return
        }
        val emptyWav=java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(36).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(16000).putInt(32000).putShort(2).putShort(16).put("data".toByteArray()).putInt(0).array()
        val ms=LiveTestSession.elapsedMs()
        capture(c,owner,LiveTestSession.sessionId,"",JSONObject()
            .put("wav",Base64.encodeToString(emptyWav,Base64.NO_WRAP)).put("startMs",ms).put("endMs",ms),technicalTest=true)
    }
    fun capture(c:Context,owner:String,session:String,question:String,audio:JSONObject,technicalTest:Boolean=false) {
        if(!prefs(c,owner).getBoolean("capture",false))return
        if(captureQueued.incrementAndGet()>2){captureQueued.decrementAndGet();status=com.rehab2.settings.L10n.message("screen.monitor.018671e6dcb2");return}
        val camera=synchronized(this){latestCamera?.takeIf { it.first==owner&&it.second==session&&kotlin.math.abs(it.third.optLong("endMs")-audio.optLong("startMs"))<=20000 }?.third}
        worker.execute { try { runCatching {
            if(AacPatientImages.store(c).currentPatientId()!=owner||!prefs(c,owner).getBoolean("capture",false))return@runCatching
            if(rows(c,owner).size>=20){status=com.rehab2.settings.L10n.message("screen.monitor.444ca8b0d1ed");return@runCatching}
            val id=UUID.randomUUID().toString();val folder=dir(c,owner);val file=File(folder,"$id.zip");val pending=File(folder,"$id.pending")
            val manifest=JSONObject().put("format",com.rehab2.settings.EventClipText.IMAGES).put("formatCode",com.rehab2.settings.EventClipText.IMAGES).put("session",session)
                .put("question",question.take(2000)).put("questionKind",if(technicalTest)"technical_test" else "original").put("speaker","unknown").put("understanding","unconfirmed")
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
                write(File(folder,"$id.json"),JSONObject().put("id",id).put("patient",owner).put("createdAt",System.currentTimeMillis()).put("state","local").put("question",question.take(500)).put("questionKind",manifest.getString("questionKind")).put("formatCode",manifest.getString("formatCode")).put("format",manifest.getString("format")))
                status=com.rehab2.settings.L10n.message("screen.monitor.839dc166b6d6")
                if(prefs(c,owner).getBoolean("video",false))LiveCapture.eventVideo(owner,session){result->
                    if(result==null){status=com.rehab2.settings.L10n.message("screen.monitor.6315db1589b7")}
                    else worker.execute { try { attachVideo(c,owner,id,session,result) }finally{result.video.delete()} }
                }
            }finally{pending.delete()}
        }.onFailure { status=com.rehab2.settings.L10n.message("screen.monitor.8e6c97289db7").copy(failed=true) } }finally{captureQueued.decrementAndGet()} }
    }
    private fun attachVideo(c:Context,owner:String,id:String,session:String,result:EventVideo.Result) {
        runCatching {
            check(AacPatientImages.store(c).currentPatientId()==owner&&prefs(c,owner).getBoolean("capture",false)&&prefs(c,owner).getBoolean("video",false))
            val folder=dir(c,owner);val row=rows(c,owner).first{it.getString("id")==id}
            // Never mutate an already shared immutable bundle.
            check(row.optString("state")=="local"&&!row.optBoolean("attempted"))
            val target=File(folder,"$id.zip");val pending=File(folder,"$id.video.pending")
            try {
                java.util.zip.ZipFile(target).use { old->
                    val manifest=JSONObject(old.getInputStream(old.getEntry("manifest.json")).bufferedReader().use{it.readText()})
                    manifest.put("format",com.rehab2.settings.EventClipText.VIDEO).put("formatCode",com.rehab2.settings.EventClipText.VIDEO)
                        .put("videoStartMs",result.startMs).put("videoEndMs",result.endMs)
                        .put("videoAudioStartMs",result.audioStartMs).put("videoAudioEndMs",result.audioEndMs)
                        .put("videoHasEmbeddedAudio",false).put("pairedAudioAvailable",result.wav!=null)
                        .put("videoStartsAfterRecognition",true)
                    val taps=org.json.JSONArray()
                    if(LiveTestSession.sessionId==session)LiveTestSession.snapshot().filter{it.kind=="tap"&&it.elapsedMs in result.startMs..result.endMs}
                        .forEach{taps.put(JSONObject().put("ms",it.elapsedMs).put("detail",it.detail))}
                    manifest.put("taps",taps)
                    ZipOutputStream(pending.outputStream()).use{zip->
                        fun entry(name:String,bytes:ByteArray){zip.putNextEntry(ZipEntry(name));zip.write(bytes);zip.closeEntry()}
                        entry("manifest.json",manifest.toString(2).toByteArray())
                        entry("speech.wav",old.getInputStream(old.getEntry("speech.wav")).use{it.readBytes()})
                        entry("event.mp4",result.video.readBytes());result.wav?.let{entry("video-audio.wav",it)}
                    }
                    check(pending.length()<=2_000_000);android.system.Os.rename(pending.path,target.path)
                    row.put("format",manifest.getString("format")).put("formatCode",manifest.getString("formatCode"));write(File(folder,"$id.json"),row)
                    status=com.rehab2.settings.L10n.message("screen.monitor.a8384c48c99a", "p0" to (if(result.wav!=null)com.rehab2.settings.L10n.message("screen.monitor.e91acc197367") else com.rehab2.settings.L10n.message("screen.monitor.86c6e55c892f")))
                }
            }finally{pending.delete()}
        }.onFailure { status=com.rehab2.settings.L10n.message("screen.monitor.0ef467a9f86d") }
    }
    fun share(c:Context,id:String){val owner=AacPatientImages.store(c).currentPatientId();worker.execute{runCatching{
        check(prefs(c,owner).getBoolean("share",false)){"Deljenje ni dovoljeno."}
        val file=File(dir(c,owner),"$id.json");val row=rows(c,owner).first{it.getString("id")==id}
        check(row.optString("state") !in setOf("delete_pending","deleted"));row.put("state","waiting");write(file,row);maintain(c,owner)
    }.onFailure{status=com.rehab2.settings.L10n.message("screen.monitor.c1f79114e081").copy(failed=true)}}}
    fun delete(c:Context,id:String?=null){val owner=AacPatientImages.store(c).currentPatientId();worker.execute{runCatching{
        rows(c,owner).filter{id==null||it.getString("id")==id}.forEach { row->revoke(c,owner,row) };maintain(c,owner)
    }.onFailure{status=com.rehab2.settings.L10n.message("screen.monitor.3abc8f375af7")}}}
    fun cancel(c:Context){val owner=AacPatientImages.store(c).currentPatientId();worker.execute{runCatching{rows(c,owner).filter{it.optString("state")=="waiting"}.forEach{it.put("state","local");write(File(dir(c,owner),"${it.getString("id")}.json"),it)};status=com.rehab2.settings.L10n.message("screen.monitor.391e112f706a")}}}
    fun tick(c:Context){if(!ticking.compareAndSet(false,true))return;worker.execute { try { runCatching {
        EventVideo.prune(c)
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
                runCatching { LiveBackend.request(c,"/v1/delivery/clip-delete",JSONObject().put("id",id).put("patient",owner),track=false);file.delete();status=com.rehab2.settings.L10n.message("screen.monitor.ca7c92672dde") }.onFailure { status=com.rehab2.settings.L10n.message("screen.monitor.f593db68984d") };continue
            }
            if(row.optString("state")!="waiting"||row.optLong("retryAt")>System.currentTimeMillis())continue
            if(AacPatientImages.store(c).currentPatientId()!=owner)continue
            if(!prefs(c,owner).getBoolean("share",false)){row.put("state","local");write(file,row);continue}
            if(uploads>=1)continue
            uploads++
            try {
                val capability=LiveBackend.request(c,"/v1/delivery/status",track=false);check(capability.optBoolean("privateStorage")){"storitev ni nastavljena"}
                val bytes=File(dir(c,owner),"$id.zip").readBytes();check(bytes.size<=2_000_000)
                check(AacPatientImages.store(c).currentPatientId()==owner&&prefs(c,owner).getBoolean("share",false))
                row.put("attempted",true);write(file,row)
                LiveBackend.request(c,"/v1/delivery/clip",JSONObject().put("id",id).put("patient",owner).put("createdAt",row.getLong("createdAt")).put("sharingConsent",true).put("zip",Base64.encodeToString(bytes,Base64.NO_WRAP)),track=false)
                row.put("state","stored_private");write(file,row);status=com.rehab2.settings.L10n.message("screen.monitor.6c20ef5ab9eb")
                if(!prefs(c,owner).getBoolean("share",false))revoke(c,owner,row)
            }catch(_:Exception){row.put("retryAt",System.currentTimeMillis()+300000);write(file,row);status=com.rehab2.settings.L10n.message("screen.monitor.cdcaec6a3be9")}
        }
    }
    fun link(c:Context,id:String,done:(String?)->Unit){val owner=AacPatientImages.store(c).currentPatientId();worker.execute {
        val url=runCatching{check(prefs(c,owner).getBoolean("share",false));LiveBackend.request(c,"/v1/delivery/clip-link",JSONObject().put("id",id).put("patient",owner),track=false).getString("url")}.getOrNull()
        android.os.Handler(android.os.Looper.getMainLooper()).post { if(AacPatientImages.store(c).currentPatientId()==owner)done(url) }
    }}
}
