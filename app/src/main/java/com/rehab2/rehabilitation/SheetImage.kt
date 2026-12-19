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
        check(uri.scheme=="content")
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
                try { decode(bytes) to 1 } finally { bytes.fill(0) }
            }
        }
    }

    fun decode(bytes:ByteArray):Bitmap{
        require(bytes.size in 1..16777216)
        if(Build.VERSION.SDK_INT>=28){
            val source=ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))
            return ImageDecoder.decodeBitmap(source){d,info,_->
                val w=info.size.width;val h=info.size.height
                SheetReview.decodeSample(bytes.size,w,h)
                d.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                val scale=minOf(1.0,1536.0/maxOf(w,h))
                d.setTargetSize(maxOf(1,(w*scale).toInt()),maxOf(1,(h*scale).toInt()))
            }
        }
        val info=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,info)
        val sample=SheetReview.decodeSample(bytes.size,info.outWidth,info.outHeight)
        val bitmap=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,
            BitmapFactory.Options().apply{inSampleSize=sample}))
        check(bitmap.width in 1..1536 && bitmap.height in 1..1536)
        return bitmap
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

    fun crop(source:Bitmap,points:FloatArray,rotation:Int):Bitmap =
        transform(source,SheetReview.cropPlan(source.width,source.height,points,rotation),rotation)

    fun board(source:Bitmap,points:FloatArray):Bitmap =
        transform(source,SheetReview.boardPlan(source.width,source.height,points),0)

    private fun transform(source:Bitmap,plan:SheetReview.Crop,rotation:Int):Bitmap{
        val (p,width,height)=plan
        val mat=Matrix()
        check(mat.setPolyToPoly(p,0,floatArrayOf(0f,0f,width.toFloat(),0f,width.toFloat(),height.toFloat(),0f,height.toFloat()),0,4))
        val output=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(source,mat,Paint(Paint.FILTER_BITMAP_FLAG))
        return if(rotation==0)output else Bitmap.createBitmap(output,0,0,width,height,Matrix().apply{setRotate(rotation*90f)},true)
    }

    fun captions(image:Bitmap,labels:List<List<String>>,active:()->Boolean):List<Int>{
        val px=IntArray(image.width*image.height)
        image.getPixels(px,0,image.width,0,0,image.width,image.height)
        val crop=SheetCaption.sample(image.width,image.height,px)?:return emptyList()
        val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;textSize=24f}
        val scratch=Bitmap.createBitmap(768,48,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(scratch)
        val data=IntArray(768*48)
        try{
            return SheetCaption.hints(crop,labels){word->
                check(active())
                val width=pen.measureText(word)
                if(width>758 || width/crop.aspect !in 11.0..34.0)null else{
                    canvas.drawColor(Color.WHITE)
                    canvas.drawText(word,4f,34f,pen)
                    scratch.getPixels(data,0,768,0,0,768,48)
                    SheetCaption.sample(768,48,data)
                }
            }
        }finally{scratch.recycle()}
    }

    fun encode(image:Bitmap):Pair<String,String>{
        val bytes=ByteArrayOutputStream().apply{check(image.compress(Bitmap.CompressFormat.PNG,100,this))}.toByteArray()
        require(bytes.size<=225000)
        return android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP) to ProfileKeyEnvelope.digest(bytes)
    }
}
