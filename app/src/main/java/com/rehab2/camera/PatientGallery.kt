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
    fun save(c:Context,owner:String,jpeg:ByteArray):File {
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
            when(ExifInterface(pending.path).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)) {
                2->matrix.setScale(-1f,1f);3->matrix.setRotate(180f);4->matrix.setScale(1f,-1f)
                5->{matrix.setRotate(90f);matrix.postScale(-1f,1f)}
                6->matrix.setRotate(90f);7->{matrix.setRotate(270f);matrix.postScale(-1f,1f)};8->matrix.setRotate(270f)
            }
            rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true)
            // Re-encoding removes EXIF location and normalizes orientation; no public MediaStore insertion.
            java.io.FileOutputStream(pending).use {check(rotated.compress(Bitmap.CompressFormat.JPEG,92,it));it.fd.sync()}
            check(AacPatientImages.store(c).currentPatientId()==owner) {"PATIENT_CHANGED"}
            val target=File(folder,"${System.currentTimeMillis()}-${UUID.randomUUID()}.jpg")
            android.system.Os.rename(pending.path,target.path)
            return target
        } finally {pending.delete();if(rotated!==bitmap)rotated?.recycle();bitmap?.recycle()}
    }
    fun show(a:Activity) {
        val owner=AacPatientImages.store(a).currentPatientId()
        val uk=com.rehab2.aac.AacLanguageResolver.readSelectedLanguageCode(a)=="uk"
        val files=folder(a,owner).listFiles().orEmpty().filter{it.extension=="jpg"}.sortedByDescending{it.name}
        AlertDialog.Builder(a).setTitle(if(uk)"МОЇ ФОТОГРАФІЇ" else "MOJE FOTOGRAFIJE")
            .setItems(files.map {java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.lastModified()))}.toTypedArray()) {_,i->
                if(owner!=AacPatientImages.store(a).currentPatientId())return@setItems
                val image=ImageView(a).apply {adjustViewBounds=true;scaleType=ImageView.ScaleType.FIT_CENTER}
                val dialog=AlertDialog.Builder(a).setView(image).setPositiveButton(if(uk)"НАЗАД" else "NAZAJ",null).create()
                dialog.show()
                Thread {
                    val b=BitmapFactory.decodeFile(files[i].path,BitmapFactory.Options().apply{inSampleSize=2})
                    a.runOnUiThread {if(dialog.isShowing&&owner==AacPatientImages.store(a).currentPatientId())image.setImageBitmap(b) else b?.recycle()}
                }.start()
            }.setNegativeButton(if(uk)"НАЗАД" else "NAZAJ",null)
            .apply {if(files.isEmpty())setMessage(if(uk)"Фотографій ще немає. Зробіть фото в дзеркалі." else "Fotografij še ni. Posnemite jo v ogledalu.")}.show()
    }
}
