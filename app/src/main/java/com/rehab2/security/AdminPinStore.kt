package com.rehab2.security

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import com.rehab2.data.ProtectedEnvelope
import com.rehab2.data.RecoverableFileStore
import org.json.JSONObject
import java.io.File

/** Device-only credentials, independent of patient data and excluded from portable backups.
 * Legacy plaintext values never authorize access. An Android owner confirmation provisions
 * replacement PINs; cancellation leaves all patient data and old values untouched.
 */
internal class AdminPinStore(private val context:Context) {
    companion object {
        private val LOCK=Any()
        private const val ALIAS="rehab-admin-access-v1"
        private val AAD="rehab-admin-access-v1".toByteArray(Charsets.UTF_8)
    }
    private val file get()=File(context.noBackupFilesDir,"security/admin-access-v1.bin")
    private fun store()=RecoverableFileStore(file,16384,
        { require(it.isNotEmpty()) },{a,b->com.rehab2.data.PlatformAtomicFiles.replace(a,b)})
    private fun decode(bytes:ByteArray):JSONObject {
        val plain=ProtectedEnvelope.open(DeviceKey.get(ALIAS,false),AAD,bytes)
        return try { JSONObject(String(plain,Charsets.UTF_8)).also {
            require(it.getInt("schema")==1)
            for(role in listOf("admin","advanced"))require(Base64.decode(it.getString(role),Base64.NO_WRAP).size==49)
            require(it.getInt("failures") in 0..100)
        } } finally { plain.fill(0) }
    }
    private fun commit(store:RecoverableFileStore,old:ByteArray?,value:JSONObject) {
        val plain=value.toString().toByteArray(Charsets.UTF_8)
        try {store.commit(old,ProtectedEnvelope.seal(DeviceKey.get(ALIAS,true),AAD,plain))} finally {plain.fill(0)}
    }
    fun initialized():Boolean=synchronized(LOCK){val bytes=store().read()?:return@synchronized false;decode(bytes);true}
    // A previous credential or Keystore alias (even orphaned) requires Android
    // owner recovery. A backup can only authorize the first-ever enrollment.
    private fun pristine():Boolean {
        val dir=file.parentFile!!
        return (!dir.exists() || dir.listFiles()?.none {
            it.name.startsWith("admin-access-") || it.name.startsWith("retained-") ||
                it.name.startsWith("owner-reset-") || it.name.startsWith(".rehab-")
        }==true) &&
            !java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.containsAlias(ALIAS)
    }
    private fun updatedAt()=context.packageManager.getPackageInfo(context.packageName,0).lastUpdateTime
    fun firstArchive():String?=synchronized(LOCK) {
        if(!pristine()) null else FirstOwnerArchive.oldest(context.noBackupFilesDir,updatedAt())?.name
    }
    fun beginUsb(id:String):FirstOwnerTransfer {
        require(android.os.Build.VERSION.SDK_INT>=26 && firstArchive()==id)
        val file=File(context.noBackupFilesDir,"backup-v1/archives/$id")
        return FirstOwnerTransfer(requireNotNull(context.getExternalFilesDir(null)),file,SystemClock.elapsedRealtime())
    }
    private var verified:Pair<String,Long>?=null
    fun verifyFirstOwner(id:String,key:CharArray):Boolean =
        firstOwnerResult(id,key)==FirstOwnerArchive.Result.VERIFIED

    fun firstOwnerResult(id:String,key:CharArray):FirstOwnerArchive.Result {
        try {
            synchronized(LOCK){verified=null}
            if(firstArchive()!=id)return FirstOwnerArchive.Result.ARCHIVE_CHANGED
            val result=FirstOwnerArchive.verify(context.noBackupFilesDir,updatedAt(),id,key)
            if(result==FirstOwnerArchive.Result.VERIFIED)synchronized(LOCK){
                if(firstArchive()!=id)return FirstOwnerArchive.Result.ARCHIVE_CHANGED
                verified=id to SystemClock.elapsedRealtime()
            }
            return result
        } finally { key.fill(0.toChar()) }
    }
    fun enrollFirst(pin:CharArray)=synchronized(LOCK) {
        val grant=checkNotNull(verified)
        verified=null
        check(SystemClock.elapsedRealtime()-grant.second in 0L..300000L&&firstArchive()==grant.first)
        setPin(null,pin)
    }
    /** Reserve the attempt durably BEFORE expensive comparison, including if the process dies. */
    fun verify(role:String,pin:CharArray):Result=synchronized(LOCK) {
        require(role in listOf("admin","advanced"))
        val store=store();val original=store.read()?:return@synchronized Result(false,0,false)
        val state=decode(original)
        val wall=System.currentTimeMillis();val elapsed=SystemClock.elapsedRealtime()
        val boot=Settings.Global.getInt(context.contentResolver,"boot_count",-1)
        val wait=PinVerifier.remainingMs(state.getInt("failures"),state.optLong("wall"),state.optLong("elapsed"),state.optInt("boot",-2),wall,elapsed,boot)
        if(wait>0)return@synchronized Result(false,wait,true)
        state.put("failures",(state.getInt("failures")+1).coerceAtMost(100)).put("wall",wall).put("elapsed",elapsed).put("boot",boot)
        commit(store,original,state)
        val valid=PinVerifier.verify(pin,Base64.decode(state.getString(role),Base64.NO_WRAP))
        if(valid){val reserved=store.read();state.put("failures",0);commit(store,reserved,state)}
        Result(valid,if(valid)0 else PinVerifier.delayMs(state.getInt("failures")),true)
    }
    data class Result(val accepted:Boolean,val waitMs:Long,val configured:Boolean)
    /** Invoked only after local Android owner confirmation, or a fresh successful role check. */
    fun setPin(role:String?,pin:CharArray)=synchronized(LOCK) {
        require(role==null||role in listOf("admin","advanced"))
        // A role change must read and validate the current credential. Owner reset is the
        // sole path allowed to replace a damaged/missing credential, never patient data.
        val store=store();val old=if(role==null)null else store.read()
        val state=if(role==null)JSONObject().put("schema",1) else decode(requireNotNull(old))
        val record=Base64.encodeToString(PinVerifier.create(pin),Base64.NO_WRAP)
        if(role==null)state.put("admin",record).put("advanced",record) else state.put(role,record)
        state.put("failures",0).put("wall",0).put("elapsed",0).put("boot",-2)
        if(role==null)resetCredential(state) else commit(store,old,state)
        check(decode(requireNotNull(store.read())).getString(role?:"admin")==record)
        // Remove old reversible values only after the new encrypted record is durably verified.
        check(context.getSharedPreferences("rehab2_prefs",Context.MODE_PRIVATE).edit()
            .remove("admin_pin").remove("advanced_settings_pin").commit()) {"LEGACY_CREDENTIAL_CLEANUP"}
    }

    /** Caller already proved device ownership. Preserve every old artifact, even zero-byte
     * or unreadable ciphertext, before publishing a freshly verified credential. An
     * interruption requires another owner confirmation; it never grants access. */
    private fun resetCredential(state:JSONObject) {
        val parent=file.parentFile!!;check(parent.isDirectory||parent.mkdirs())
        val stage=File(parent,"owner-reset-${java.util.UUID.randomUUID()}.bin")
        val plain=state.toString().toByteArray(Charsets.UTF_8)
        try {
            val sealed=ProtectedEnvelope.seal(DeviceKey.get(ALIAS,true),AAD,plain)
            val staging=RecoverableFileStore(stage,16384,{decode(it)},{a,b->com.rehab2.data.PlatformAtomicFiles.replace(a,b)})
            staging.commit(null,sealed);decode(requireNotNull(staging.read()))
            for(path in listOf(file,File(file.path+".rehab-previous"))) {
                check(File(parent.canonicalFile,path.name)==path.canonicalFile){"LINKED_CREDENTIAL"}
                if(path.exists()) {
                    check(path.isFile){"INVALID_CREDENTIAL_PATH"}
                    com.rehab2.data.PlatformAtomicFiles.replace(path,File(parent,"retained-${java.util.UUID.randomUUID()}.bin"))
                }
            }
            com.rehab2.data.PlatformAtomicFiles.replace(stage,file)
        } finally {plain.fill(0)}
    }
}
