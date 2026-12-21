package com.rehab2.security

import android.content.Context
import com.rehab2.data.PlatformAtomicFiles
import com.rehab2.data.ProtectedEnvelope
import com.rehab2.data.RecoverableFileStore
import java.io.File
import java.security.MessageDigest
import org.json.JSONObject
import org.json.JSONTokener

/** Complete provider configuration encrypted together, preserving voice/cache identity.
 * No provider request, plaintext backup or export is made during migration.
 */
internal class EncryptedSettingsStore(private val context:Context, private val alias:String, private val name:String, private val legacyFile:File) {
    companion object {
        private const val LIMIT=65536
    }
    init { require(name.matches(Regex("[a-z0-9-]+"))) }
    private val aad=alias.toByteArray(Charsets.UTF_8)
    private fun file()=File(context.noBackupFilesDir,"security/$name.bin")
    private fun store()=RecoverableFileStore(file(),LIMIT+4096,
        {require(it.size>=28)}, {a,b->PlatformAtomicFiles.replace(a,b)})
    private fun legacy(suffix:String)=File(legacyFile.path+suffix)
    private fun parse(bytes:ByteArray):JSONObject {
        require(bytes.isNotEmpty()&&bytes.size<=LIMIT)
        val text=String(bytes,Charsets.UTF_8)
        require(text.toByteArray(Charsets.UTF_8).contentEquals(bytes)) {"CONFIG_ENCODING"}
        val parser=JSONTokener(text);val value=parser.nextValue()
        require(value is JSONObject && parser.nextClean()=='\u0000') {"CONFIG_FORMAT"}
        return value
    }
    private fun bounded(file:File):ByteArray? {
        check(file.canonicalFile==File(file.absoluteFile.parentFile!!.canonicalFile,file.name)) {"CONFIG_LINK"}
        if(!file.exists())return null
        check(file.isFile&&file.length() in 1..LIMIT.toLong()) {"CONFIG_SIZE"}
        return file.inputStream().use { input ->
            val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
            while(true){val n=input.read(buffer);if(n<0)break;check(out.size()+n<=LIMIT);out.write(buffer,0,n)}
            out.toByteArray()
        }
    }
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
    private fun decode(bytes:ByteArray):JSONObject {
        val plain=ProtectedEnvelope.open(DeviceKey.get(alias,false),aad,bytes)
        return try {parse(plain).also{require(it.getInt("schema")==1);it.getJSONObject("value")}} finally {plain.fill(0)}
    }
    private fun commit(before:ByteArray?,state:JSONObject) {
        val plain=state.toString().toByteArray(Charsets.UTF_8)
        try {
            require(plain.size<=LIMIT)
            val encrypted=ProtectedEnvelope.seal(DeviceKey.get(alias,true),aad,plain)
            val store=store();store.commit(before,encrypted)
            val verified=requireNotNull(store.read());check(verified.contentEquals(encrypted));decode(verified)
        } finally {plain.fill(0)}
    }
    private fun cleanMigrated(state:JSONObject,remove:Boolean=true) {
        val cleanup=state.optJSONObject("legacyCleanup")?:return
        var changed=false
        // Only exact artifacts recorded inside the verified encrypted migration may be removed.
        for(suffix in listOf("",".bak",".new"))if(cleanup.has(suffix)) {
            val file=legacy(suffix);val bytes=bounded(file)?:continue
            try {check(digest(bytes)==cleanup.getString(suffix)) {"CONFIG_CHANGED_DURING_MIGRATION"}}
            finally {bytes.fill(0)}
            if(remove){check(file.delete()) {"CONFIG_CLEANUP_FAILED"};changed=true}
        }
        if(changed)PlatformAtomicFiles.syncDirectory(legacy("").parentFile!!)
    }
    /** A backup must never migrate/delete the source configuration, especially when it
     * protects an older installed app before an upgrade. No key is created in this path. */
    fun readSnapshot():JSONObject?=RecoverableFileStore.atomic {
        val protected=store().read()
        if(protected!=null) {
            val state=decode(protected);cleanMigrated(state,false)
            return@atomic state.getJSONObject("value")
        }
        val parts=linkedMapOf<String,ByteArray>()
        try {
            for(suffix in listOf("",".bak",".new"))bounded(legacy(suffix))?.let{parts[suffix]=it}
            if(parts.isEmpty())return@atomic null
            val current=parts[""];val backup=parts[".bak"]
            check(current==null||backup==null||current.contentEquals(backup)){"CONFIG_RECOVERY_REQUIRED"}
            parse(current?:backup?:error("CONFIG_RECOVERY_REQUIRED"))
        }finally{parts.values.forEach{it.fill(0)}}
    }
    fun read():JSONObject?=read(false)
    // The signed 868 contact recovery reads the original Keystore-encrypted record.
    // Keep only its verified input in place on reads. Explicit replacement still cleans up.
    fun read(retainForContactRollback:Boolean):JSONObject?=RecoverableFileStore.atomic {
        val protected=store().read()
        if(protected!=null) {
            val state=decode(protected);cleanMigrated(state,!retainForContactRollback)
            return@atomic state.getJSONObject("value")
        }
        val parts=linkedMapOf<String,ByteArray>()
        try {
            for(suffix in listOf("",".bak",".new"))bounded(legacy(suffix))?.let{parts[suffix]=it}
            if(parts.isEmpty())return@atomic null
            val current=parts[""];val backup=parts[".bak"]
            check(current==null||backup==null||current.contentEquals(backup)) {"CONFIG_RECOVERY_REQUIRED"}
            val source=current?:backup?:error("CONFIG_RECOVERY_REQUIRED")
            val value=parse(source)
            val cleanup=JSONObject();for((suffix,bytes)in parts)cleanup.put(suffix,digest(bytes))
            val state=JSONObject().put("schema",1).put("value",value).put("legacyCleanup",cleanup)
            commit(null,state);cleanMigrated(state,!retainForContactRollback);value
        } finally {parts.values.forEach{it.fill(0)}}
    }
    fun save(value:JSONObject)=RecoverableFileStore.atomic {
        read() // Validate/migrate any existing value before replacing it.
        val state=JSONObject().put("schema",1).put("value",parse(value.toString().toByteArray(Charsets.UTF_8)))
        commit(store().read(),state)
    }
}
