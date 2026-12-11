package com.rehab2.rehabilitation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rehab2.settings.SettingsStore
import android.content.Context

/** Uses only caregiver-curated learning work copies, after a separate games permission.
 * No gallery enumeration, network fetch, original modification or second photo database. */
object PuzzlePhoto {
    data class Source(val id:String,val fingerprint:String,val image:Bitmap)
    fun read(context:Context,repo:LearningRepository,owner:String,id:String,expected:String?=null):Source {
        return readAllowed(context,repo,owner,id,expected,"puzzlePhotosEnabled")
    }
    fun readMemories(context:Context,repo:LearningRepository,owner:String,id:String,expected:String?=null):Source {
        return readAllowed(context,repo,owner,id,expected,"memoriesPhotosEnabled")
    }
    private fun readAllowed(context:Context,repo:LearningRepository,owner:String,id:String,expected:String?,permission:String):Source {
        check(SettingsStore(context,repo.db).read(owner).values.getBoolean(permission)){"PHOTO_PERMISSION_REQUIRED"}
        java.util.UUID.fromString(id)
        val record=repo.photos(owner).firstOrNull{it.id==id}?:error("PHOTO_NOT_AVAILABLE")
        val file=repo.file(owner,record.value.getString("file"))?:error("PHOTO_NOT_AVAILABLE")
        check(file.canonicalFile.parentFile==repo.directory(owner).canonicalFile&&file.length() in 1..2L*1024*1024){"INVALID_PHOTO"}
        // Capture once, so replacing a work copy between digest and decoding cannot change this session.
        val bytes=file.inputStream().use{stream->
            val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0
            while(true){val n=stream.read(buffer);if(n<0)break;total+=n;check(total<=2*1024*1024){"INVALID_PHOTO"};out.write(buffer,0,n)};out.toByteArray()
        }
        val hash=java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
        check(expected==null||expected==hash){"PHOTO_CHANGED"}
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        check(bounds.outWidth in 1..10000&&bounds.outHeight in 1..10000){"INVALID_PHOTO"}
        val options=BitmapFactory.Options().apply{inSampleSize=1};while(maxOf(bounds.outWidth/options.inSampleSize,bounds.outHeight/options.inSampleSize)>1024)options.inSampleSize*=2
        val image=BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)?:error("INVALID_PHOTO")
        if(image.width<4||image.height<4){image.recycle();error("INVALID_PHOTO")}
        return Source(id,hash,image)
    }
}
