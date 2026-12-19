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
        val picker=AlertDialog.Builder(a).setTitle(t("screen.camera.ea3d4d502933"))
            .setItems(files.map {com.rehab2.settings.L10n.date(it.lastModified(),com.rehab2.settings.L10n.ui(a))}.toTypedArray()) {_,i->
                if(owner!=AacPatientImages.store(a).currentPatientId())return@setItems
                val image=ImageView(a).apply {adjustViewBounds=true;scaleType=ImageView.ScaleType.FIT_CENTER}
                val dialog=AlertDialog.Builder(a).setView(image).setPositiveButton(t("screen.camera.0d434e303c42"),null)
                    .setNeutralButton(com.rehab2.aac.PatientHelp.title(a),null).create()
                val observe=a is com.rehab2.MainActivity&&com.rehab2.aac.LiveTestSession.active&&
                    com.rehab2.aac.LiveCaptureSettings.load(a).let{it.galleryCamera&&it.camera&&it.sendAi}
                if(observe) dialog.setButton(AlertDialog.BUTTON_NEGATIVE,t("content.answer.galleryStop"),null as android.content.DialogInterface.OnClickListener?)
                dialog.show()
                val stop=if(observe)dialog.getButton(AlertDialog.BUTTON_NEGATIVE)else null
                com.rehab2.aac.LiveCapture.coverMedia(a,dialog,stop)
                dialog.setOnDismissListener{com.rehab2.aac.LiveCapture.uncoverMedia(a,dialog)}
                com.rehab2.aac.PatientHelp.attachToDialog(a,dialog)
                Thread {
                    val b=BitmapFactory.decodeFile(files[i].path,BitmapFactory.Options().apply{inSampleSize=2})
                    a.runOnUiThread {if(dialog.isShowing&&owner==AacPatientImages.store(a).currentPatientId())image.setImageBitmap(b) else b?.recycle()}
                }.start()
            }.setNegativeButton(t("screen.camera.0d434e303c42"),null)
            .setNeutralButton(com.rehab2.aac.PatientHelp.title(a),null)
            .apply {
                if(a is androidx.appcompat.app.AppCompatActivity && com.rehab2.calls.GalleryExchange.available(a,owner))
                    setPositiveButton(t("gallery.exchange.receive")){_,_->com.rehab2.calls.GalleryExchange.choose(a,owner)}
                if(files.isEmpty())setMessage(t("screen.camera.0e41b782c7d6"))}.show()
            .also {com.rehab2.aac.PatientHelp.attachToDialog(a,it)}
        com.rehab2.aac.LiveCapture.coverMedia(a,picker)
        picker.setOnDismissListener{com.rehab2.aac.LiveCapture.uncoverMedia(a,picker)}
    }
}
