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
        require(bounds.outWidth in 1..65536 && bounds.outHeight in 1..65536)
        var sample=1
        while(bounds.outWidth/sample>1024 || bounds.outHeight/sample>1024)sample*=2
        var bitmap=checkNotNull(BitmapFactory.decodeFile(source.path,BitmapFactory.Options().apply { inSampleSize=sample }))
        try {
            val orientation=runCatching { ExifInterface(source.path).getAttributeInt(ExifInterface.TAG_ORIENTATION,1) }.getOrDefault(1)
            val matrix=Matrix().apply {
                when(orientation) {
                    2->setScale(-1f,1f);3->setRotate(180f);4->setScale(1f,-1f)
                    5->{setRotate(90f);postScale(-1f,1f)};6->setRotate(90f)
                    7->{setRotate(-90f);postScale(-1f,1f)};8->setRotate(-90f)
                }
            }
            val oriented=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true)
            if(oriented!==bitmap){bitmap.recycle();bitmap=oriented}
            var edge=512
            while(true) {
                val ratio=minOf(1f,edge.toFloat()/maxOf(bitmap.width,bitmap.height))
                val small=Bitmap.createScaledBitmap(bitmap,(bitmap.width*ratio).toInt().coerceAtLeast(1),(bitmap.height*ratio).toInt().coerceAtLeast(1),true)
                val data=ByteArrayOutputStream()
                try { check(small.compress(if(small.hasAlpha())Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,82,data)) }
                finally { if(small!==bitmap)small.recycle() }
                if(data.size()<=240*1024) { destination.parentFile?.mkdirs();destination.outputStream().use{data.writeTo(it)};return destination }
                check(edge>128);edge/=2
            }
        } finally { bitmap.recycle() }
    }
}
