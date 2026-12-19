package com.rehab2.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.KeyProtection
import android.util.Base64
import com.rehab2.aac.LiveBackend
import com.rehab2.aac.LiveReporting
import com.rehab2.calls.CallNetwork
import com.rehab2.data.RehabDatabase
import com.rehab2.patient.UsageStore
import org.json.JSONObject
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import javax.crypto.spec.SecretKeySpec

/** Explicit admin operation only. No enrollment on startup, restore, pairing or push. */
internal object ProfileRegistration {
    private const val ORIGIN="https://novarehab-backend.onrender.com"
    private val digest=Regex("[0-9a-f]{64}")
    private val id=Regex("[a-zA-Z0-9][a-zA-Z0-9_-]{0,79}")
    private fun store()=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
    private fun requestAlias(device:String,local:String)="rehab-join-v1:$device:$local"

    private fun validate(c:Context,local:String):Pair<String,Long>{
        check(Build.VERSION.SDK_INT>=23 && local.matches(id) && !CallNetwork.peer(c) && LiveReporting.owner(c)==local)
        val device=checkNotNull(LiveBackend.tabletFingerprint(c))
        val p=RehabDatabase(c).use{UsageStore(it).permission(local)}
        check(device.matches(digest) && p.enabled && p.revision>0)
        return device to p.revision
    }

    @Synchronized fun request(c:Context,local:String,bookmarks:Boolean=false,music:Boolean=false,fields:Int=0):ByteArray {
        val (device,permission)=validate(c,local)
        val prior=LiveBackend.profileGrant(c,local)
        val alias=requestAlias(device,local)
        if(!store().containsAlias(alias)){
            KeyPairGenerator.getInstance("RSA","AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(3072).setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA1)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP).build())
            }.generateKeyPair()
        }
        val pub=store().getCertificate(alias).publicKey.encoded
        check(validate(c,local)==(device to permission))
        require(fields in 0..1020 && fields%4==0)
        return JSONObject().put("version",1).put("maxExchange",com.rehab2.data.TvBookmarks.scope(bookmarks,music)+fields).put("device",device).put("profile",local)
            .put("permission",permission).put("shared",prior?.getString("shared")?:"")
            .put("previous",prior?.getLong("epoch")?:0L)
            .put("publicKey",Base64.encodeToString(pub,Base64.NO_WRAP)).toString().toByteArray()
    }

    @Synchronized fun install(c:Context,local:String,bytes:ByteArray,bookmarks:Boolean=false,music:Boolean=false,fields:Int=0){
        require(bytes.size in 1..8192)
        val (device,permission)=validate(c,local)
        val packet=JSONObject(String(bytes,Charsets.UTF_8))
        check(packet.getInt("version")==1 && packet.getString("profile")==local &&
            packet.getString("device")==device && packet.getLong("permission")==permission)
        val alias=requestAlias(device,local)
        val ks=store()
        check(ProfileKeyEnvelope.digest(ks.getCertificate(alias).publicKey.encoded)==packet.getString("recipient"))
        val shared=packet.getString("shared")
        val epoch=packet.getLong("epoch")
        val version=if(!packet.has("exchangeVersion"))2 else (packet.get("exchangeVersion") as Int).also{require(it in 3..1026)}
        require(fields==((version-3).coerceAtLeast(0) and 1020))
        for((name,bit) in com.rehab2.data.ProfileFields.flags){
            if((fields and bit)!=0)check(packet.opt(name)==true) else check(!packet.has(name))
        }
        check(bookmarks==com.rehab2.data.TvBookmarks.permitted(version,false))
        check(music==com.rehab2.data.TvBookmarks.permitted(version,true))
        if(music)check(packet.opt("musicBookmarks")==true) else check(!packet.has("musicBookmarks"))
        if(bookmarks)check(packet.opt("tvBookmarks")==true) else check(!packet.has("tvBookmarks"))
        val prior=LiveBackend.profileGrant(c,local)
        check(shared.matches(id) && epoch>0)
        if(prior!=null)check(prior.getString("shared")==shared && prior.getLong("epoch")<epoch &&
            prior.getString("device")==device)
        val start=packet.getLong("start")
        val end=packet.getLong("end")
        val row=JSONObject().put("profile",local).put("shared",shared).put("epoch",epoch)
            .put("inventory",packet.getString("inventory").also{require(it.matches(digest))})
            .put("catalog",packet.getString("catalog").also{require(it.matches(digest))})
            .put("exchangeVersion",version).put("enrollment",ProfileKeyEnvelope.digest(bytes))
        // Local continuity only. Not a request flag or a new server permission.
        val verify=LiveBackend.request(c,"/v1/profile/binding",row,track=false,boundOrigin=ORIGIN)
        check(verify.optInt("exchangeVersion",2)==version && verify.getBoolean("accepted") && verify.getLong("epoch")==epoch && verify.getLong("start")==start &&
            verify.getLong("end")==end && System.currentTimeMillis() in start until end)
        // Bind recovery after interruption to this exact sealed file, never another
        // key for the same profile or generation.
        val target="rehab-grant-v2:"+row.getString("enrollment")
        if(!ks.containsAlias(target)){
            val raw=ProfileKeyEnvelope.open(ks.getKey(alias,null) as PrivateKey,Base64.decode(packet.getString("sealed"),Base64.NO_WRAP))
            try{
                val protection=KeyProtection.Builder(KeyProperties.PURPOSE_DECRYPT or KeyProperties.PURPOSE_ENCRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
                ks.setEntry(target,KeyStore.SecretKeyEntry(SecretKeySpec(raw,"AES")),protection)
            }finally{raw.fill(0)}
        }
        DeviceKey.get(target,false)
        check(validate(c,local)==(device to permission) && System.currentTimeMillis() in start until end)
        if(prior!=null && prior.getLong("epoch")==epoch-1 && prior.optLong("permission")==permission &&
            prior.optString("profile")==local && prior.optString("enrollment").matches(digest)){
            row.put("precedingVersion",prior.optInt("exchangeVersion",2))
        }
        LiveBackend.saveGrant(c,local,prior?.getLong("epoch")?:0L,row.put("device",device)
            .put("permission",permission).put("start",start).put("end",end))
        com.rehab2.aac.ReportWakeWork.refresh(c.applicationContext)
    }
}
