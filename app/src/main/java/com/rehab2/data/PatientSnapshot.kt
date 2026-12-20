package com.rehab2.data

import android.content.Context
import com.rehab2.security.SpeechCredentialStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/** Full storage inventory for the existing app, separate from archive encryption/activation.
 * Caller must pause patient/background writes and supply a NEW private staging directory.
 * Sources are checked again after copying; unknown storage and concurrent changes fail closed.
 * No UI or scheduled caller may advertise a full backup until activation is also verified.
 */
object PatientSnapshot {
    private const val MAX_FILES=100000
    private const val MAX_FILE=8L*1024*1024*1024
    private val privateRoots=setOf("aac-patients","live-patients","patient-gallery","speech-review",
        "call-reports","call-portraits","aac_ai_v1","learning","personalization")
    private val filesRoots=setOf("NovaRehab2","radio","music")
    private val externalRoots=setOf("NovaRehab","NovaRehab2","music")
    private val credentialFiles=setOf("live-backend.json","call-pair-pending.json","personalization-service.json")
    private val speechFields=setOf("provider","baseUrl","model","voiceId","responseFormat","speed")
    // Exact install-local files observed in the signed emulator and checked against the
    // Firebase/AndroidX sources. Never exclude an arbitrary prefix or a directory here.
    private val workFiles=setOf("androidx.work.workdb","androidx.work.workdb-journal",
        "androidx.work.workdb-shm","androidx.work.workdb-wal")
    private val installFiles=setOf("generatefid.lock","profileinstaller_profileWrittenFor_lastUpdateTime.dat",
        "profileInstalled") // AndroidX ProfileVerifier's install/update-time compilation cache.
    private fun installationFile(domain:String,path:String)=
        (domain=="private"&&path in workFiles)||(domain=="files"&&path in installFiles)
    // Chromium persistent metrics and Google's Phenotype configuration storage info.
    // Exact roots only. Never transfer browser runtime state to a different installation.
    private fun installationDirectory(domain:String,path:String)=
        (domain=="private"&&path==".webview")||(domain=="files"&&path=="phenotype_storage_info")
    // Observed legacy artifacts whose original bytes must not be discarded. Their
    // payload is never deserialized. Restore retains them outside active runtime paths.
    internal fun retainedArtifact(domain:String,path:String)=
        (domain=="files"&&path=="rList")||(domain=="external-0"&&path=="check852-ui.xml")
    data class Source(val key:String,val directory:File)
    data class Stamp(val size:Long,val digest:String,val directory:Boolean)
    data class Prepared(val directory:File,val files:Int,val bytes:Long)

    fun sources(c:Context):List<Source> {
        val external=c.getExternalFilesDirs(null)
        check(external.isNotEmpty()&&external[0]!=null){"SNAPSHOT_EXTERNAL_UNAVAILABLE"}
        return listOf(Source("private",c.noBackupFilesDir),Source("files",c.filesDir))+
            external.mapIndexedNotNull{i,file->file?.let{Source("external-$i",it)}}
    }
    private fun variant(path:String,name:String)=path==name||path.startsWith("$name.")
    /** Reviewed storage policy. Exclusions are device authentication/runtime or derived exports.
     * Unknown roots stop the operation, so a new module cannot silently fall out of backups. */
    fun included(domain:String,path:String):Boolean {
        val top=path.substringBefore('/')
        if(retainedArtifact(domain,path))return true
        if(installationFile(domain,path)||installationDirectory(domain,path))return false
        if(domain=="private") {
            if(top in setOf("security","backup-v1")||credentialFiles.any{variant(top,it)}||
                top=="rehab-private-v1.db"||top.startsWith("rehab-private-v1.db-"))return false
            if(top in privateRoots||top=="call-diagnostics.jsonl")return true
            if(top.startsWith("com.google."))return false
        } else if(domain=="files") {
            if(top in setOf("updates","backups","aac_exports")||top.endsWith(".apk")||top.startsWith("PersistedInstallation.")||top.startsWith("firebase-"))return false
            if(variant(path,"NovaRehab2/aac/config/speech_api.json")||variant(path,"NovaRehab2/aac/config/speech_api_example.json"))return false
            if(top in filesRoots)return true
        } else if(domain.matches(Regex("external-[0-9]+"))) {
            if(top=="backup-exports")return false // verified encrypted copies, never the only archive
            if(top in externalRoots)return true
        } else error("SNAPSHOT_DOMAIN")
        error("SNAPSHOT_UNREVIEWED_STORAGE")
    }
    private fun digest(file:File):Stamp {
        check(file.isFile&&file.length() in 0..MAX_FILE){"SNAPSHOT_FILE"}
        val sha=MessageDigest.getInstance("SHA-256");var size=0L
        file.inputStream().use{input->val bytes=ByteArray(65536);while(true){val n=input.read(bytes);if(n<0)break;size+=n;check(size<=MAX_FILE);sha.update(bytes,0,n)}}
        check(size==file.length()){"SNAPSHOT_CHANGED"}
        return Stamp(size,sha.digest().joinToString(""){"%02x".format(it)},false)
    }
    private fun inventory(sources:List<Source>,rejectExcluded:Boolean=false):Map<String,Stamp> {
        val rows=sortedMapOf<String,Stamp>();var bytes=0L
        for(source in sources) {
            check(source.directory.isDirectory){"SNAPSHOT_SOURCE_UNAVAILABLE"}
            val root=source.directory.canonicalFile
            fun walk(directory:File,prefix:String) {
                val children=requireNotNull(directory.listFiles()){"SNAPSHOT_UNREADABLE"}
                for(file in children.sortedBy{it.name}) {
                    val relative=prefix+file.name
                    check(relative.length<=1024&&relative.count{it=='/'}<32&&file.name !in setOf(".","..")&&file.name.none{it.isISOControl()||it=='\\'||it==':'}){"SNAPSHOT_PATH"}
                    check(file.canonicalFile==File(directory.canonicalFile,file.name)&&file.canonicalPath.startsWith(root.path+File.separator)){"SNAPSHOT_LINK"}
                    if(retainedArtifact(source.key,relative))check(file.isFile&&file.length()<=1024*1024){"SNAPSHOT_RETAINED_ARTIFACT"}
                    if(!included(source.key,relative)){
                        check(!installationFile(source.key,relative)||file.isFile){"SNAPSHOT_RUNTIME_NOT_FILE"}
                        check(!installationDirectory(source.key,relative)||file.isDirectory){"SNAPSHOT_RUNTIME_NOT_DIRECTORY"}
                        check(!rejectExcluded){"RESTORE_EXCLUDED_DATA"};continue
                    }
                    check(rows.size<MAX_FILES){"SNAPSHOT_COUNT"}
                    val stamp=if(file.isDirectory)Stamp(0,"",true) else digest(file)
                    bytes+=stamp.size;check(bytes<=ProtectedEnvelope.STREAM_LIMIT-16*1024*1024){"SNAPSHOT_SIZE"}
                    rows["${source.key}/$relative"]=stamp
                    if(stamp.directory)walk(file,"$relative/")
                }
            }
            walk(root,"")
        }
        check(rows.isNotEmpty()){"SNAPSHOT_EMPTY"};return rows
    }
    private fun write(file:File,bytes:ByteArray) {
        check(file.parentFile!!.isDirectory||file.parentFile!!.mkdirs());check(file.createNewFile())
        FileOutputStream(file).use{it.write(bytes);it.fd.sync()}
    }
    /** Only an already authenticated archive tree may enter this copy operation.
     * Rejects injected device credentials instead of silently importing/dropping them. */
    internal fun copyPortableDomains(sources:List<Source>,target:File) {
        val before=inventory(sources,true)
        copyInventory(sources,target,before)
        check(before==inventory(sources,true)){"RESTORE_SOURCE_CHANGED"}
    }
    private fun copyInventory(sources:List<Source>,target:File,before:Map<String,Stamp>) {
        for(source in sources)check(File(target,source.key).mkdir())
        val sourceByKey=sources.associateBy{it.key}
        for((path,stamp)in before) {
            val destination=File(target,path)
            if(stamp.directory){check(destination.mkdir());continue}
            val source=File(sourceByKey.getValue(path.substringBefore('/')).directory,path.substringAfter('/'))
            check(destination.createNewFile())
            source.inputStream().use{input->FileOutputStream(destination).use{out->
                val buffer=ByteArray(65536);var size=0L
                while(true){val n=input.read(buffer);if(n<0)break;size+=n;check(size<=stamp.size){"SNAPSHOT_CHANGED"};out.write(buffer,0,n)}
                check(size==stamp.size);out.fd.sync()
            }}
            check(digest(destination)==stamp){"SNAPSHOT_COPY_VERIFY"}
        }
        for(path in before.filterValues{it.directory}.keys.sortedByDescending{it.count{c->c=='/'}})PlatformAtomicFiles.syncDirectory(File(target,path))
        for(source in sources)PlatformAtomicFiles.syncDirectory(File(target,source.key))
    }
    private fun publicSpeech(c:Context):JSONObject {
        // Direct strict store read: corruption must not turn a configured voice into defaults.
        val configured=SpeechCredentialStore(c).readSnapshot()?:return JSONObject().put("present",false)
        val values=JSONObject();for(key in speechFields.sorted())if(configured.has(key))values.put(key,configured.get(key))
        return JSONObject().put("present",true).put("value",values)
    }
    private fun database(c:Context,target:File) {
        check(target.createNewFile())
        FileOutputStream(target).use{output->
            if(File(c.noBackupFilesDir,"rehab-private-v1.db").exists())RehabDatabase(c).use{it.exportSnapshot(output)}
            else java.io.DataOutputStream(output).apply{writeInt(0x52444231);repeat(3){writeLong(0)};writeInt(0x454E4431);flush()}
            output.fd.sync()
        }
    }
    fun prepare(c:Context,newStage:File):Prepared {
        val names=PortablePreferences.names(c);PortablePreferences.validatePersisted(c,names)
        val prepared=prepare(c,newStage,names)
        try {
            check(names==PortablePreferences.names(c)){"SNAPSHOT_PREFERENCES_CHANGED"}
            PortablePreferences.validatePersisted(c,names)
            return prepared
        } catch(e:Exception) {discard(newStage,File(c.noBackupFilesDir,"backup-v1"));throw e}
    }
    /** explicit preference names support an isolated test Context; production uses names(c). */
    fun prepare(c:Context,newStage:File,preferenceNames:List<String>):Prepared {
        check(!com.rehab2.aac.SetupSession.pending(c)){"SNAPSHOT_SETUP_PENDING"}
        val roots=sources(c)
        // Preparation must be private and excluded from its own source scan.
        val allowed=File(c.noBackupFilesDir,"backup-v1").canonicalFile
        check(newStage.canonicalFile.parentFile==allowed){"SNAPSHOT_STAGE_BOUNDARY"}
        check(allowed.isDirectory||allowed.mkdirs());check(newStage.mkdir()){"SNAPSHOT_STAGE_EXISTS"}
        try {
            val speech=publicSpeech(c) // strict read only, including an older app's legacy file
            val preferences=PortablePreferences.capture(c,preferenceNames)
            val before=inventory(roots)
            copyInventory(roots,newStage,before)
            val db=File(newStage,"clinical.rdb");database(c,db)
            write(File(newStage,"preferences.json"),preferences.toString().toByteArray(Charsets.UTF_8))
            write(File(newStage,"speech-settings.json"),speech.toString().toByteArray(Charsets.UTF_8))
            check(before==inventory(roots)){"SNAPSHOT_CHANGED"}
            check(preferences.toString()==PortablePreferences.capture(c,preferenceNames).toString()){"SNAPSHOT_PREFERENCES_CHANGED"}
            check(speech.toString()==publicSpeech(c).toString()){"SNAPSHOT_SPEECH_CHANGED"}
            val dbAfter=File(newStage,"clinical.verify");database(c,dbAfter)
            check(digest(db)==digest(dbAfter)){"SNAPSHOT_DATABASE_CHANGED"};check(dbAfter.delete())
            val domains=JSONArray();for(source in roots)domains.put(JSONObject().put("id",source.key).put("sourceRoot",source.directory.canonicalPath))
            val manifest=JSONObject().put("schema",1).put("format","rehab-patient-snapshot")
                .put("versionCode",c.packageManager.getPackageInfo(c.packageName,0).versionCode)
                .put("readerVersionCode",com.rehab2.BuildConfig.VERSION_CODE).put("domains",domains)
                .put("excluded",JSONArray(listOf("device-credentials-and-pin","firebase-registration","transient-call-session",
                    "startup-ledger","apk-installers","derived-export-copies","rebuildable-cache")))
            write(File(newStage,"snapshot.json"),manifest.toString().toByteArray(Charsets.UTF_8))
            PlatformAtomicFiles.syncDirectory(newStage)
            check(!com.rehab2.aac.SetupSession.pending(c)){"SNAPSHOT_SETUP_PENDING"}
            return Prepared(newStage,before.values.count{!it.directory},before.values.sumOf{it.size})
        } catch(e:Exception) {discard(newStage,allowed);throw e}
    }
    fun discard(stage:File,allowedParent:File) {
        check(stage.canonicalFile.parentFile==allowedParent.canonicalFile){"SNAPSHOT_CLEANUP_BOUNDARY"}
        fun remove(file:File) {
            check(file.canonicalFile==File(file.absoluteFile.parentFile!!.canonicalFile,file.name)){"SNAPSHOT_LINK"}
            if(file.isDirectory)requireNotNull(file.listFiles()).forEach{remove(it)}
            check(!file.exists()||file.delete()){"SNAPSHOT_CLEANUP"}
        }
        remove(stage)
    }
}
