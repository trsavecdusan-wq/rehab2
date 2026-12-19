package com.rehab2.calls

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

/** Bounded, metadata-free copy. Never writes to or renames the patient's original. */
object CallImageTransport {
    /** File picker input remains in RAM. The sender previews the exact
     * downsampled copy before the only permitted upload. */
    fun selected(stream:java.io.InputStream,allowed:()->Boolean):ByteArray {
        require(android.os.Build.VERSION.SDK_INT>=24)
        val bytes=ByteArray(16*1024*1024)
        try{
            var n=0
            while(n<bytes.size){
                check(allowed())
                val count=stream.read(bytes,n,minOf(bytes.size-n,65536))
                if(count<0)break
                require(count>0)
                n+=count
            }
            require(n>0 && (n<bytes.size || stream.read()<0) && allowed())
            val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(bytes,0,n,bounds)
            val sample=CallImagePolicy.sample(bounds.outWidth,bounds.outHeight)
            val orientation=ExifInterface(java.io.ByteArrayInputStream(bytes,0,n)).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)
            check(allowed())
            val bitmap=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,n,BitmapFactory.Options().apply {inSampleSize=sample}))
            return encode(bitmap,orientation).toByteArray()
        }finally{bytes.fill(0)}
    }
    fun prepare(source:File, destination:File):File {
        require(source.isFile && source.canonicalPath != destination.canonicalPath)
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeFile(source.path,bounds)
        val sample=CallImagePolicy.sample(bounds.outWidth,bounds.outHeight)
        val bitmap=checkNotNull(BitmapFactory.decodeFile(source.path,BitmapFactory.Options().apply { inSampleSize=sample }))
        val orientation=runCatching { ExifInterface(source.path).getAttributeInt(ExifInterface.TAG_ORIENTATION,1) }.getOrDefault(1)
        return CallImagePolicy.writeCopy(destination,encode(bitmap,orientation))
    }
    private fun encode(decoded:Bitmap,orientation:Int):ByteArrayOutputStream{
        var bitmap=decoded
        try {
            val matrix=Matrix().apply {
                setRotate(CallImagePolicy.rotation(orientation).toFloat())
                when(CallImagePolicy.reflection(orientation)){
                    1->postScale(-1f,1f)
                    2->postScale(1f,-1f)
                }
            }
            val oriented=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true)
            if(oriented!==bitmap){bitmap.recycle();bitmap=oriented}
            var edge=512
            while(true) {
                val size=CallImagePolicy.size(bitmap.width,bitmap.height,edge)
                val small=Bitmap.createScaledBitmap(bitmap,size[0],size[1],true)
                val data=ByteArrayOutputStream()
                try { check(small.compress(if(small.hasAlpha())Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,82,data)) }
                finally { if(small!==bitmap)small.recycle() }
                if(data.size()<=CallImagePolicy.CAP)return data
                check(edge>128);edge/=2
            }
        } finally { bitmap.recycle() }
    }
}
