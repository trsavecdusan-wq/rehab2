package com.rehab2.camera

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.widget.*
import com.rehab2.aac.AacPatientImages
import java.io.File
import java.util.UUID

/** Local, private photographs. Never scanned by the call upload or AI observation modules. */
object PatientGallery {
    fun folder(c:Context,owner:String):File {
        require(UUID.fromString(owner).toString()==owner)
        return File(c.noBackupFilesDir,"patient-gallery/$owner")
    }
    fun save(c:Context,owner:String,jpeg:ByteArray):File = store(c,owner,jpeg,false){true}
    fun received(c:Context,owner:String,data:ByteArray,allowed:()->Boolean):File=store(c,owner,data,true,allowed)
    private fun store(c:Context,owner:String,jpeg:ByteArray,received:Boolean,allowed:()->Boolean):File {
        check(allowed())
        require(jpeg.size in 1..16*1024*1024)
        val folder=folder(c,owner).apply {check(isDirectory||mkdirs())}
        check(folder.usableSpace>jpeg.size*3L+8*1024*1024) {"STORAGE_FULL"}
        val pending=File.createTempFile("capture-",".pending",folder)
        var bitmap:Bitmap?=null;var rotated:Bitmap?=null
        try {
            pending.writeBytes(jpeg)
            val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeFile(pending.path,bounds)
            require(bounds.outWidth>0&&bounds.outHeight>0)
            var sample=1;while(bounds.outWidth/sample>2048||bounds.outHeight/sample>2048)sample*=2
            bitmap=BitmapFactory.decodeFile(pending.path,BitmapFactory.Options().apply {inSampleSize=sample})?:error("DECODE")
            val matrix=Matrix()
            // The chosen transfer was already normalized on the sender. Never
            // rotate it again on save or trust metadata inserted by a peer.
            if(!received)when(ExifInterface(pending.path).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)) {
                2->matrix.setScale(-1f,1f);3->matrix.setRotate(180f);4->matrix.setScale(1f,-1f)
                5->{matrix.setRotate(90f);matrix.postScale(-1f,1f)}
                6->matrix.setRotate(90f);7->{matrix.setRotate(270f);matrix.postScale(-1f,1f)};8->matrix.setRotate(270f)
            }
            rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true)
            // Re-encoding removes EXIF location and normalizes orientation; no public MediaStore insertion.
            java.io.FileOutputStream(pending).use {check(rotated.compress(Bitmap.CompressFormat.JPEG,92,it));it.fd.sync()}
            check(AacPatientImages.store(c).currentPatientId()==owner) {"PATIENT_CHANGED"}
            val origin=if(received)"received-" else ""
            val target=File(folder,"${System.currentTimeMillis()}-$origin${UUID.randomUUID()}.jpg")
            check(!target.exists() && allowed())
            android.system.Os.rename(pending.path,target.path)
            return target
        } finally {pending.delete();if(rotated!==bitmap)rotated?.recycle();bitmap?.recycle()}
    }
    fun show(a:Activity) {
        fun t(key:String)=com.rehab2.settings.L10n.uiText(a,key)
        val owner=AacPatientImages.store(a).currentPatientId()
            val files=folder(a,owner).listFiles().orEmpty().filter{it.extension=="jpg"}.sortedByDescending{it.name}
        val dialog=android.app.Dialog(a,android.R.style.Theme_Material_NoActionBar)
        val frame=FrameLayout(a)
        val executor=java.util.concurrent.Executors.newSingleThreadExecutor()
        val grid=GridView(a).apply{numColumns=3;verticalSpacing=6;horizontalSpacing=6}
        val full=ImageView(a).apply{scaleType=ImageView.ScaleType.FIT_CENTER;visibility=android.view.View.GONE}
        frame.addView(grid);frame.addView(full)
        if(files.isEmpty())frame.addView(TextView(a).apply{text=t("screen.camera.0e41b782c7d6");gravity=android.view.Gravity.CENTER;textSize=22f})
        var position=0
        fun load(view:ImageView,index:Int,limit:Int){
            val ticket=Any();view.tag=ticket;view.setImageDrawable(null)
            executor.execute{
                if(view.tag!==ticket)return@execute
                val bitmap=runCatching{
                    val path=files[index].path
                    val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                    BitmapFactory.decodeFile(path,opt)
                    opt.inJustDecodeBounds=false;opt.inSampleSize=1
                    while(maxOf(opt.outWidth,opt.outHeight)/opt.inSampleSize>limit)opt.inSampleSize*=2
                    BitmapFactory.decodeFile(path,opt)
                }.getOrNull()
                a.runOnUiThread{
                    if(dialog.isShowing && owner==AacPatientImages.store(a).currentPatientId() && view.tag===ticket)view.setImageBitmap(bitmap)
                    else bitmap?.recycle()
                }
            }
        }
        fun display(index:Int){
            if(files.isEmpty()||owner!=AacPatientImages.store(a).currentPatientId())return
            position=index.coerceIn(files.indices)
            grid.visibility=android.view.View.GONE;full.visibility=android.view.View.VISIBLE
            load(full,position,2048)
        }
        grid.adapter=object:BaseAdapter(){
            override fun getCount()=files.size
            override fun getItem(i:Int)=i
            override fun getItemId(i:Int)=i.toLong()
            override fun getView(i:Int,old:android.view.View?,parent:android.view.ViewGroup):android.view.View{
                val v=old as? ImageView?:ImageView(a).apply{
                    layoutParams=AbsListView.LayoutParams(-1,(160*resources.displayMetrics.density).toInt())
                    scaleType=ImageView.ScaleType.CENTER_CROP
                }
                load(v,i,512);return v
            }
        }
        grid.setOnItemClickListener{_,_,i,_->display(i)}
        full.setOnClickListener{full.visibility=android.view.View.GONE;grid.visibility=android.view.View.VISIBLE}
        var down=0f
        full.setOnTouchListener{v,e->
            when(e.actionMasked){
                android.view.MotionEvent.ACTION_DOWN->down=e.x
                android.view.MotionEvent.ACTION_UP->if(kotlin.math.abs(e.x-down)>48*a.resources.displayMetrics.density)display(position+if(e.x<down)1 else -1) else v.performClick()
            };true
        }
        dialog.setContentView(com.rehab2.ui.CommunicatorReturn.shell(a,frame){dialog.dismiss()})
        dialog.setOnDismissListener{executor.shutdownNow();com.rehab2.aac.LiveCapture.uncoverMedia(a,dialog)}
        dialog.show()
        com.rehab2.aac.LiveCapture.coverMedia(a,dialog)
    }
}
