@file:Suppress("DEPRECATION")
package com.rehab2.workspace

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.Camera
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.rehab2.camera.CameraArbiter
import com.rehab2.camera.CameraOwnership
import com.rehab2.calls.CallNetwork
import com.rehab2.settings.L10n
import java.util.concurrent.Executors

/** Explicit foreground capture. Decode one luminance frame at a time in memory. */
class InvitationReader:com.rehab2.settings.LocalizedActivity(),SurfaceHolder.Callback {
    private var ticket:CameraArbiter.Ticket?=null
    private var camera:Camera?=null
    private var surface:SurfaceHolder?=null
    private var foreground=false
    private var generation=0
    private val worker=Executors.newSingleThreadExecutor()
    private lateinit var status:TextView
    private fun t(k:String)=L10n.uiText(this,"workspace."+k)
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        status=TextView(this).apply{text=t("scan");textSize=22f}
        root.addView(status)
        val preview=SurfaceView(this)
        preview.holder.addCallback(this)
        root.addView(preview,LinearLayout.LayoutParams(-1,0,1f))
        root.addView(Button(this).apply{text=t("back");setOnClickListener{finish()}})
        setContentView(root)
        if(!permitted())ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.CAMERA),41)
    }
    private fun permitted()=ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray){
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==41){if(permitted())startReader() else finish()}
    }
    override fun surfaceCreated(holder:SurfaceHolder){surface=holder;startReader()}
    override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){}
    override fun surfaceDestroyed(holder:SurfaceHolder){surface=null;stopReader()}
    override fun onResume(){super.onResume();foreground=true;startReader()}
    override fun onPause(){foreground=false;stopReader();super.onPause()}
    override fun onDestroy(){worker.shutdownNow();super.onDestroy()}
    private fun stopReader(){
        generation++
        val old=camera
        camera=null
        runCatching{old?.stopPreview()}
        runCatching{old?.release()}
        CameraOwnership.cancel(ticket);ticket=null
    }
    private fun startReader(){
        val view=surface?:return
        if(!foreground || !permitted() || ticket!=null || isFinishing || CallNetwork.active!=null)return
        val run=++generation
        ticket=CameraOwnership.request(CameraOwnership.MIRROR,{_->
            if(run==generation && foreground && !isFinishing)runCatching {
                val cam=Camera.open()
                camera=cam
                val params=cam.parameters
                val dim=params.supportedPreviewSizes.filter{it.width<=1920&&it.height<=1080}
                    .minByOrNull{kotlin.math.abs(it.width-960)}?:error("CAMERA_SIZE")
                params.setPreviewSize(dim.width,dim.height)
                params.previewFormat=ImageFormat.NV21
                if(params.supportedFocusModes?.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)==true)
                    params.focusMode=Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
                cam.parameters=params
                cam.setDisplayOrientation(90)
                cam.setPreviewDisplay(view)
                cam.startPreview()
                next(cam,run,dim.width,dim.height)
            }.onFailure{stopReader();status.text=t("camera")}
        },{_,done->
            if(generation==run){stopReader();finish()}
            done()
        })
    }
    private fun next(cam:Camera,run:Int,width:Int,height:Int){
        if(!foreground||run!=generation||camera!==cam||isFinishing)return
        cam.setOneShotPreviewCallback { data,_->
            if(run==generation&&data!=null&&data.size>=width*height&&!worker.isShutdown){
                val luminance=data.copyOf(width*height)
                worker.execute{
                    val text=try{
                        val image=PlanarYUVLuminanceSource(luminance,width,height,0,0,width,height,false)
                        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(image))).text
                    }catch(_:Exception){null}finally{luminance.fill(0)}
                    runOnUiThread{
                        if(run!=generation||!foreground||isFinishing)return@runOnUiThread
                        if(text!=null && text.length in 1..300){
                            setResult(RESULT_OK,Intent().putExtra("value",text))
                            stopReader();finish()
                        }else status.postDelayed({next(cam,run,width,height)},180)
                    }
                }
            }
        }
    }
}
