package com.rehab2.rehabilitation

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import com.rehab2.security.ProfileKeyEnvelope

internal object SheetImage {
    fun read(c:Context,uri:Uri,page:Int):Pair<Bitmap,Int>{
        check(uri.scheme=="content" && Build.VERSION.SDK_INT>=28)
        val r=c.contentResolver
        return checkNotNull(r.openFileDescriptor(uri,"r")).use{fd->
            require(fd.statSize in 1..16777216L)
            if(r.getType(uri)=="application/pdf"){
                PdfRenderer(fd).use{pdf->
                    require(pdf.pageCount in 1..64 && page in 0 until pdf.pageCount)
                    pdf.openPage(page).use{sheet->
                        require(sheet.width in 1..12000 && sheet.height in 1..12000)
                        val scale=1536.0/maxOf(sheet.width,sheet.height)
                        val bitmap=Bitmap.createBitmap(maxOf(1,(sheet.width*scale).toInt()),maxOf(1,(sheet.height*scale).toInt()),Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        sheet.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap to pdf.pageCount
                    }
                }
            }else{
                require(r.getType(uri) in setOf("image/jpeg","image/png","image/webp"))
                val input=android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)
                val bytes=ByteArray(fd.statSize.toInt())
                java.io.DataInputStream(input).use{it.readFully(bytes)}
                val source=ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))
                ImageDecoder.decodeBitmap(source){d,info,_->
                    val w=info.size.width;val h=info.size.height
                    require(w in 1..16000 && h in 1..16000 && w.toLong()*h<=48000000L)
                    d.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                    val scale=minOf(1.0,1536.0/maxOf(w,h))
                    d.setTargetSize(maxOf(1,(w*scale).toInt()),maxOf(1,(h*scale).toInt()))
                } to 1
            }
        }
    }

    fun proposals(source:Bitmap):List<FloatArray>{
        val scale=minOf(1.0,640.0/maxOf(source.width,source.height))
        val w=maxOf(1,(source.width*scale).toInt());val h=maxOf(1,(source.height*scale).toInt())
        val small=Bitmap.createScaledBitmap(source,w,h,true)
        val px=IntArray(w*h)
        small.getPixels(px,0,w,0,0,w,h)
        if(small!==source)small.recycle()
        return SheetReview.regions(w,h,px).map{
            val x=it.x.toFloat()/w;val y=it.y.toFloat()/h
            val r=it.right.toFloat()/w;val d=it.bottom.toFloat()/h
            floatArrayOf(x,y,r,y,r,d,x,d,if(it.inspect)1f else 0f)
        }
    }

    fun crop(source:Bitmap,points:FloatArray,rotation:Int):Bitmap{
        val p=FloatArray(8){i->points[i]*(if(i%2==0)source.width else source.height)}
        fun distance(i:Int,j:Int)=kotlin.math.hypot(p[i]-p[j],p[i+1]-p[j+1])
        for(i in 0..6 step 2){
            val j=(i+2)%8;val k=(i+4)%8
            require((p[j]-p[i])*(p[k+1]-p[j+1])-(p[j+1]-p[i+1])*(p[k]-p[j])>1)
        }
        val w=maxOf(distance(0,2),distance(6,4));val h=maxOf(distance(0,6),distance(2,4))
        require(minOf(w,h)>=8f)
        val scale=minOf(1f,224f/maxOf(w,h))
        val width=(w*scale).toInt().coerceAtLeast(1);val height=(h*scale).toInt().coerceAtLeast(1)
        val mat=Matrix()
        check(mat.setPolyToPoly(p,0,floatArrayOf(0f,0f,width.toFloat(),0f,width.toFloat(),height.toFloat(),0f,height.toFloat()),0,4))
        val output=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(source,mat,Paint(Paint.FILTER_BITMAP_FLAG))
        return if(rotation==0)output else Bitmap.createBitmap(output,0,0,width,height,Matrix().apply{setRotate(rotation*90f)},true)
    }

    fun encode(image:Bitmap):Pair<String,String>{
        val bytes=ByteArrayOutputStream().apply{check(image.compress(Bitmap.CompressFormat.PNG,100,this))}.toByteArray()
        require(bytes.size<=225000)
        return android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP) to ProfileKeyEnvelope.digest(bytes)
    }
}
