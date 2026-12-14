package com.rehab2.calls

import android.content.Context
import android.util.Base64
import com.rehab2.data.PlatformAtomicFiles
import com.rehab2.data.ProtectedEnvelope
import com.rehab2.data.RecoverableFileStore
import com.rehab2.security.DeviceKey
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/** Persist the claim before contacting the service. Missing keys/corrupt generations never
 * create a different secret for an already consumed invitation. No network activity here. */
object CallPairPending {
    private const val alias="novarehab_call_pair_pending"
    private val aad="rehab-call-pair-pending-v2".toByteArray(Charsets.UTF_8)
    private fun parse(bytes:ByteArray):JSONObject {
        val text=String(bytes,Charsets.UTF_8);require(text.toByteArray(Charsets.UTF_8).contentEquals(bytes))
        val parser=JSONTokener(text);val value=parser.nextValue();require(value is JSONObject&&parser.nextClean()=='\u0000');return value
    }
    private fun store(c:Context)=RecoverableFileStore(File(c.noBackupFilesDir,"call-pair-pending.json"),16384,
        {parse(it)},{a,b->PlatformAtomicFiles.replace(a,b)})
    private fun decode(bytes:ByteArray):JSONObject {
        val row=parse(bytes)
        if(row.optInt("schema")==2) {
            val plain=ProtectedEnvelope.open(DeviceKey.get(alias,false),aad,Base64.decode(row.getString("payload"),Base64.NO_WRAP))
            return try {parse(plain).also{value->
                if(value.optBoolean("cleared",false))require(value.length()==1)
                else require(value.getString("inviteHash").matches(Regex("[a-f0-9]{64}"))&&value.getString("secret").matches(Regex("[a-f0-9]{64}")))
            }}finally{plain.fill(0)}
        }
        // Existing v1 is read with the existing key; never generate a key while reading.
        require(!row.has("schema"));val hash=row.getString("inviteHash");require(hash.matches(Regex("[a-f0-9]{64}")))
        val iv=Base64.decode(row.getString("iv"),Base64.NO_WRAP);require(iv.size==12)
        val encrypted=Base64.decode(row.getString("secret"),Base64.NO_WRAP);require(encrypted.size==80)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.DECRYPT_MODE,DeviceKey.get(alias,false),GCMParameterSpec(128,iv))}
        val plain=cipher.doFinal(encrypted)
        return try{val secret=String(plain,Charsets.UTF_8);require(secret.matches(Regex("[a-f0-9]{64}")));JSONObject().put("inviteHash",hash).put("secret",secret)}finally{plain.fill(0)}
    }
    private fun write(store:RecoverableFileStore,old:ByteArray?,value:JSONObject) {
        val plain=value.toString().toByteArray(Charsets.UTF_8)
        try {
            val sealed=ProtectedEnvelope.seal(DeviceKey.get(alias,true),aad,plain)
            val bytes=JSONObject().put("schema",2).put("payload",Base64.encodeToString(sealed,Base64.NO_WRAP)).toString().toByteArray(Charsets.UTF_8)
            store.commit(old,bytes);check(decode(requireNotNull(store.read())).toString()==value.toString())
        }finally{plain.fill(0)}
    }
    @Synchronized fun secret(c:Context,invite:String):String {
        require(invite.matches(Regex("[a-f0-9]{64}\\.[a-f0-9]{48}")))
        val hash=MessageDigest.getInstance("SHA-256").digest(invite.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        val target=store(c);val before=target.readWithLegacyBackup();val old=before?.let{decode(it)}
        if(old?.optString("inviteHash")==hash) {
            if(parse(before!!).optInt("schema")!=2)write(target,before,old)
            return old.getString("secret")
        }
        val secret=java.security.SecureRandom().let { r->ByteArray(32).also(r::nextBytes).joinToString(""){"%02x".format(it)} }
        write(target,before,JSONObject().put("inviteHash",hash).put("secret",secret));return secret
    }
    @Synchronized fun clear(c:Context) {
        val target=store(c);val before=target.readWithLegacyBackup()?:return
        decode(before) // Do not conceal a failed claim-state write or lost key.
        write(target,before,JSONObject().put("cleared",true))
    }
}
