package com.rehab2.data

import android.content.Context
import android.content.ContextWrapper
import com.rehab2.security.SpeechCredentialStore
import java.io.File
import org.json.JSONObject
import org.json.JSONTokener

/** Prepare a restored generation, NEVER publish over a live profile. The input must be
 * the authenticated tree returned by PatientArchive.restore. All paths are app-selected;
 * archive sourceRoot values are informational and cannot select a destination.
 */
object PatientRestoreStage {
    private fun document(root:File,name:String):JSONObject {
        val file=File(root,name)
        check(file.canonicalFile==File(root.canonicalFile,name)&&file.isFile&&file.length() in 1..16L*1024*1024){"RESTORE_METADATA"}
        val bytes=file.inputStream().use{input->
            val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
            while(true){val n=input.read(buffer);if(n<0)break;check(output.size()+n<=16*1024*1024);output.write(buffer,0,n)};output.toByteArray()
        }
        val text=String(bytes,Charsets.UTF_8);check(text.toByteArray(Charsets.UTF_8).contentEquals(bytes))
        val parser=JSONTokener(text);val value=parser.nextValue();check(value is JSONObject&&parser.nextClean()=='\u0000');return value
    }
    fun prepare(c:Context,tree:File,newStage:File):File {
        val allowed=File(c.noBackupFilesDir,"backup-v1").canonicalFile
        check(newStage.canonicalFile.parentFile==allowed){"RESTORE_STAGE_BOUNDARY"}
        check(tree.isDirectory&&tree.canonicalFile!=newStage.canonicalFile)
        val manifest=document(tree,"snapshot.json")
        check(manifest.getInt("schema")==1&&manifest.getString("format")=="rehab-patient-snapshot"){"RESTORE_SCHEMA"}
        val domains=manifest.getJSONArray("domains");check(domains.length() in 3..16)
        val keys=linkedSetOf<String>();val sources=mutableListOf<PatientSnapshot.Source>()
        for(index in 0 until domains.length()) {
            val key=domains.getJSONObject(index).getString("id")
            check((key in setOf("private","files")||key.matches(Regex("external-[0-9]{1,2}")))&&keys.add(key)){"RESTORE_DOMAIN"}
            val directory=File(tree,key);check(directory.canonicalFile==File(tree.canonicalFile,key)&&directory.isDirectory)
            sources.add(PatientSnapshot.Source(key,directory))
        }
        check(keys.containsAll(setOf("private","files","external-0")))
        check(requireNotNull(tree.list()).toSet()==keys+setOf("snapshot.json","preferences.json","speech-settings.json","clinical.rdb")){"RESTORE_UNREVIEWED_DATA"}
        val preferences=document(tree,"preferences.json");PortablePreferences.validate(preferences)
        val speech=document(tree,"speech-settings.json")
        check(speech.get("present") is Boolean)
        check(speech.keys().asSequence().toSet()==if(speech.getBoolean("present"))setOf("present","value")else setOf("present")){"RESTORE_SPEECH_DOCUMENT"}
        val speechValues=if(speech.getBoolean("present"))speech.getJSONObject("value") else null
        if(speechValues!=null) {
            check(speechValues.keys().asSequence().all{it in setOf("provider","baseUrl","model","voiceId","responseFormat","speed")}){"RESTORE_SPEECH_SECRET"}
            for(key in speechValues.keys()) {
                val value=speechValues.get(key)
                if(key=="speed")check(value is Number&&value.toDouble().isFinite()&&value.toDouble() in 0.25..4.0){"RESTORE_SPEECH_SPEED"}
                else check(value is String&&value.length in 1..2048&&value.none{it.isISOControl()}){"RESTORE_SPEECH_VALUE"}
            }
            if(speechValues.has("baseUrl")) {
                val uri=java.net.URI(speechValues.getString("baseUrl"))
                check(uri.scheme=="https"&&!uri.host.isNullOrBlank()&&uri.rawUserInfo==null&&uri.rawQuery==null&&uri.rawFragment==null){"RESTORE_SPEECH_URL"}
            }
        }
        val db=File(tree,"clinical.rdb");check(db.canonicalFile==File(tree.canonicalFile,"clinical.rdb")&&db.isFile&&db.length()<=ProtectedEnvelope.STREAM_LIMIT)
        check(allowed.isDirectory||allowed.mkdirs());check(newStage.mkdir()){"RESTORE_STAGE_EXISTS"}
        try {
            PatientSnapshot.copyPortableDomains(sources,newStage)
            // The archive keeps exact original paths and bytes. Opaque legacy artifacts
            // are retained, but must not be loaded as live runtime state on another device.
            for((domain,name) in listOf("files" to "rList","external-0" to "check852-ui.xml")) {
                val original=File(newStage,"$domain/$name")
                if(!original.exists())continue
                val bytes=original.readBytes()
                val digest=java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
                val retained=File(newStage,"files/NovaRehab2/recovery-retained/$domain/$name.$digest")
                check(retained.parentFile!!.isDirectory||retained.parentFile!!.mkdirs())
                if(retained.exists()) {
                    check(retained.isFile&&retained.length()==bytes.size.toLong()&&retained.readBytes().contentEquals(bytes)){"RESTORE_RETAINED_CONFLICT"}
                    check(original.delete())
                } else check(original.renameTo(retained)){"RESTORE_RETAINED_MOVE"}
                PlatformAtomicFiles.syncDirectory(retained.parentFile!!)
                PlatformAtomicFiles.syncDirectory(original.parentFile!!)
            }
            PortablePreferences.writeStaged(File(newStage,"shared_prefs"),preferences)
            val stageContext=object:ContextWrapper(c) {
                override fun getApplicationContext():Context=this
                override fun getNoBackupFilesDir()=File(newStage,"private")
                override fun getFilesDir()=File(newStage,"files")
            }
            RehabDatabase(stageContext).use{database->db.inputStream().use{database.restorePortable(it)}}
            // These are public voice/cache choices only. Never transfer an API key or reuse a
            // destination credential with a source-selected endpoint. Reconnection is explicit.
            if(speechValues!=null)SpeechCredentialStore(stageContext).save(speechValues)
            PlatformAtomicFiles.syncDirectory(newStage)
            return newStage
        }catch(e:Exception){PatientSnapshot.discard(newStage,allowed);throw e}
    }
}
