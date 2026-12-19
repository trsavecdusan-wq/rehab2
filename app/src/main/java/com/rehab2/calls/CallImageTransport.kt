package com.rehab2.calls

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

/** Bounded, metadata-free copy. Never writes to or renames the patient's original. */
object CallImageTransport {
    fun prepare(source:File, destination:File):File {
        require(source.isFile && source.canonicalPath != destination.canonicalPath)
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeFile(source.path,bounds)
        val sample=CallImagePolicy.sample(bounds.outWidth,bounds.outHeight)
        var bitmap=checkNotNull(BitmapFactory.decodeFile(source.path,BitmapFactory.Options().apply { inSampleSize=sample }))
        try {
            val orientation=runCatching { ExifInterface(source.path).getAttributeInt(ExifInterface.TAG_ORIENTATION,1) }.getOrDefault(1)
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
                if(data.size()<=CallImagePolicy.CAP)return CallImagePolicy.writeCopy(destination,data)
                check(edge>128);edge/=2
            }
        } finally { bitmap.recycle() }
    }
}
