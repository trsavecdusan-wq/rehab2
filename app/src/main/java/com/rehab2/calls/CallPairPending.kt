package com.rehab2.calls

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

/** Keep one encrypted claim secret so a lost response/restart cannot strand a consumed invitation. */
object CallPairPending {
    private const val alias="novarehab_call_pair_pending"
    private fun file(c:Context)=AtomicFile(File(c.noBackupFilesDir,"call-pair-pending.json"))
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return (store.getKey(alias,null) as? SecretKey)?:KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());generateKey()
        }
    }
    @Synchronized fun secret(c:Context,invite:String):String {
        val hash=MessageDigest.getInstance("SHA-256").digest(invite.toByteArray()).joinToString(""){"%02x".format(it)}
        val old=runCatching { JSONObject(file(c).openRead().bufferedReader().use { it.readText() }) }.getOrNull()
        if(old?.optString("inviteHash")==hash) {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(old.getString("iv"),Base64.NO_WRAP))) }
            return String(cipher.doFinal(Base64.decode(old.getString("secret"),Base64.NO_WRAP)),Charsets.UTF_8)
        }
        val secret=java.security.SecureRandom().let { r->ByteArray(32).also(r::nextBytes).joinToString(""){"%02x".format(it)} }
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,key()) }
        val encrypted=cipher.doFinal(secret.toByteArray())
        val row=JSONObject().put("inviteHash",hash).put("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).put("secret",Base64.encodeToString(encrypted,Base64.NO_WRAP))
        val target=file(c);val out=target.startWrite();try { out.write(row.toString().toByteArray());target.finishWrite(out) }catch(e:Exception){target.failWrite(out);throw e}
        return secret
    }
    fun clear(c:Context){file(c).delete()}
}
