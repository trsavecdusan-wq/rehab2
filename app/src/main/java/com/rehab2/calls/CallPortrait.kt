package com.rehab2.calls

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rehab2.aac.*
import java.io.File

/** Small authenticated portrait, scoped to current patient or paired credential. Never an external URL. */
object CallPortrait {
    private fun paired(c:Context):File {
        val key=java.security.MessageDigest.getInstance("SHA-256").digest(LiveBackend.deviceToken(c).toByteArray()).joinToString(""){"%02x".format(it)}
        return File(c.noBackupFilesDir,"call-portraits/$key.jpg")
    }
    fun remember(c:Context,response:org.json.JSONObject){if(!CallNetwork.peer(c)||!response.has("patientPhoto"))return
        val target=paired(c);val text=response.optString("patientPhoto")
        if(text.isEmpty()){target.delete();return};if(text.length>44000)return
        runCatching {val bytes=android.util.Base64.decode(text,android.util.Base64.DEFAULT);val b=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,b)
            require(b.outWidth in 1..256&&b.outHeight in 1..256);target.parentFile?.mkdirs();val pending=File(target.path+".pending");pending.writeBytes(bytes);android.system.Os.rename(pending.path,target.path)
        }
    }
    fun outgoing(c:Context):String {
        val store=AacPatientImages.store(c);val owner=store.currentPatientId()
        // Old wizard photo is shared legacy storage: never infer that it belongs to a newly selected patient.
        if(!store.ownsLegacyImages(owner))return ""
        val directory=AacStoragePaths.getIconsPatientDir(c)?:return ""
        val source=listOf("jpg","png","webp").map{File(directory,"patient_profile_photo.$it")}.firstOrNull{it.isFile&&it.length() in 1..16L*1024*1024}?:return ""
        val normalized=File(c.cacheDir,"portrait-${java.util.UUID.randomUUID()}.img")
        return try {runCatching {CallImageTransport.prepare(source,normalized);val b=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(normalized.path,b);require(b.outWidth>0&&b.outHeight>0)
            var sample=1;while(b.outWidth/sample>256||b.outHeight/sample>256)sample*=2
            val bitmap=BitmapFactory.decodeFile(normalized.path,BitmapFactory.Options().apply{inSampleSize=sample})?:error("PHOTO")
            val bytes=java.io.ByteArrayOutputStream();try{bitmap.compress(Bitmap.CompressFormat.JPEG,75,bytes)}finally{bitmap.recycle()}
            check(bytes.size()<=32768&&owner==store.currentPatientId());android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP)
        }.getOrDefault("")}finally{normalized.delete()}
    }
    fun remote(c:Context,patient:String,contact:String):File? {
        if(CallNetwork.peer(c))return paired(c).takeIf{it.isFile}
        if(CallContactStore.patient(c)!=patient)return null
        val allowed=CallContactStore.contacts(c,patient).firstOrNull{CallNetwork.key(c,it)==contact&&(it.outgoing||it.incoming)}?:return null
        val item=AacEditorStorage.loadItems(c).firstOrNull{it.id==allowed.iconId}?:return null
        return AacPatientImages.resolve(c,item)?.takeIf{CallContactStore.patient(c)==patient}
    }
}
