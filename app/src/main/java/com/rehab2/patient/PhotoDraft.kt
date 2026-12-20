package com.rehab2.patient

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer

/** Selected document stays read-only. Only a new in-memory derivative can be
 * encoded to the installed slot format. Its bytes are previewed before save. */
internal class PhotoDraft(val ext:String,val bytes:ByteArray){
    companion object {
        private const val LIMIT=8*1024*1024
        fun outputSlot(mime:String?,slot:String?,api:Int,width:Int,height:Int):String {
            require(width>0 && height>0 && width.toLong()*height<=64000000L)
            val ext=when(mime){
                "image/jpeg"->"jpg"
                "image/webp"->"webp"
                "image/png"->"png"
                else->throw IllegalArgumentException()
            }
            if(slot==null || slot==ext)return ext
            require(api>=28 && slot in setOf("jpg","webp","png"))
            return slot
        }
        fun load(input:InputStream,slot:String?):PhotoDraft {
            val out=ByteArrayOutputStream()
            val block=ByteArray(16384)
            while(true){
                val n=input.read(block)
                if(n<0)break
                require(n>0 && out.size()+n<=LIMIT)
                out.write(block,0,n)
            }
            val raw=out.toByteArray()
            val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(raw,0,raw.size,bounds)
            val api=Build.VERSION.SDK_INT
            val target=outputSlot(bounds.outMimeType,slot,api,bounds.outWidth,bounds.outHeight)
            if(target==outputSlot(bounds.outMimeType,null,api,bounds.outWidth,bounds.outHeight))return PhotoDraft(target,raw)
            require(api>=28)
            return try { convert(raw,target) } finally { raw.fill(0) }
        }
        @android.annotation.TargetApi(28)
        private fun convert(raw:ByteArray,slot:String):PhotoDraft {
            val bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(raw))){ decoder,info,_->
                require(!info.isAnimated)
                decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                var sample=1
                while(maxOf(info.size.width,info.size.height)>1024*sample)sample*=2
                decoder.setTargetSampleSize(sample)
            }
            try{
                require(bitmap.width in 1..1024 && bitmap.height in 1..1024)
                val format=when(slot){
                    "jpg"->Bitmap.CompressFormat.JPEG
                    "png"->Bitmap.CompressFormat.PNG
                    "webp"->Bitmap.CompressFormat.WEBP
                    else->throw IllegalArgumentException()
                }
                val out=ByteArrayOutputStream()
                check(bitmap.compress(format,94,out) && out.size() in 1..LIMIT)
                return PhotoDraft(slot,out.toByteArray())
            }finally{bitmap.recycle()}
        }
    }
}
