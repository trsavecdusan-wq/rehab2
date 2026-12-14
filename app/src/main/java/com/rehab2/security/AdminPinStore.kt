package com.rehab2.security

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.rehab2.data.ProtectedEnvelope
import com.rehab2.data.RecoverableFileStore
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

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
    private fun key():SecretKey {
        check(android.os.Build.VERSION.SDK_INT>=23){"KEYSTORE_REQUIRED"}
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        return (ks.getKey(ALIAS,null) as? SecretKey) ?: KeyGenerator.getInstance("AES","AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun store()=RecoverableFileStore(File(context.noBackupFilesDir,"security/admin-access-v1.bin"),16384,
        { require(it.isNotEmpty()) },{a,b->android.system.Os.rename(a.absolutePath,b.absolutePath)})
    private fun decode(bytes:ByteArray):JSONObject {
        val plain=ProtectedEnvelope.open(key(),AAD,bytes)
        return try { JSONObject(String(plain,Charsets.UTF_8)).also {
            require(it.getInt("schema")==1)
            for(role in listOf("admin","advanced"))require(Base64.decode(it.getString(role),Base64.NO_WRAP).size==49)
            require(it.getInt("failures") in 0..100)
        } } finally { plain.fill(0) }
    }
    private fun commit(store:RecoverableFileStore,old:ByteArray?,value:JSONObject) {
        val plain=value.toString().toByteArray(Charsets.UTF_8)
        try {store.commit(old,ProtectedEnvelope.seal(key(),AAD,plain))} finally {plain.fill(0)}
    }
    fun initialized():Boolean=synchronized(LOCK){val bytes=store().read()?:return@synchronized false;decode(bytes);true}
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
        val store=store();val old=store.read()
        val state=if(role==null)JSONObject().put("schema",1) else decode(requireNotNull(old))
        val record=Base64.encodeToString(PinVerifier.create(pin),Base64.NO_WRAP)
        if(role==null)state.put("admin",record).put("advanced",record) else state.put(role,record)
        state.put("failures",0).put("wall",0).put("elapsed",0).put("boot",-2)
        commit(store,old,state)
        check(decode(requireNotNull(store.read())).getString(role?:"admin")==record)
        // Remove old reversible values only after the new encrypted record is durably verified.
        check(context.getSharedPreferences("rehab2_prefs",Context.MODE_PRIVATE).edit()
            .remove("admin_pin").remove("advanced_settings_pin").commit()) {"LEGACY_CREDENTIAL_CLEANUP"}
    }
}
