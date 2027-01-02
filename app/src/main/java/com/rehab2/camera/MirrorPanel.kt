package com.rehab2.camera

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.*
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.*
import android.view.*
import android.widget.*
import androidx.core.content.ContextCompat
import com.rehab2.aac.AacPatientImages

/** Replaces only the grid's visible area; the original views and their positions are retained. */
class MirrorPanel internal constructor(private val a:Activity, private val review:((ByteArray)->Unit)?,
                                       private val exit:()->Unit):LinearLayout(a),TextureView.SurfaceTextureListener {
    constructor(a:Activity,exit:()->Unit):this(a,null,exit)
    private val owner=AacPatientImages.store(a).currentPatientId()
    private fun t(key:String)=com.rehab2.settings.L10n.uiText(a,key)
    private val policy=MirrorPolicy()
    private val main=Handler(Looper.getMainLooper())
    private val io=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val texture=TextureView(a)
    private val message=TextView(a)
    private var ticket:CameraArbiter.Ticket?=null
    private var leaseToken=0L
    private var camera:CameraDevice?=null
    private var session:CameraCaptureSession?=null
    private var reader:ImageReader?=null
    private var surface:Surface?=null
    private var opening=false
    private var releasing:(()->Unit)?=null
    private var config:com.rehab2.settings.MirrorConfiguration.Values?=null
    private var configGeneration=0L
    private var resumed=false
    private var destroyed=false
    private var capturePending=false
    private var captureSerial=0L
    private var savingSerial=-1L
    private var noticeSerial=0L
    private var sensor=90
    private var preview=android.util.Size(640,480)
    private var idleToken=0L
    private val photo:Button
    private val switch:Button
    init {
        orientation=VERTICAL;setBackgroundColor(Color.BLACK)
        texture.surfaceTextureListener=this
        addView(texture,LayoutParams(-1,0,1f))
        message.apply {setTextColor(Color.WHITE);gravity=Gravity.CENTER;textSize=16f;text=t("screen.camera.8081e0b347c0")}
        addView(message,LayoutParams(-1,-2))
        val controls=LinearLayout(a).apply {orientation=HORIZONTAL}
        fun button(key:String,description:String,action:()->Unit)=Button(a).apply {
            text=t(key);contentDescription=t(description);textSize=16f;maxLines=1
            minHeight=(64*resources.displayMetrics.density).toInt()
            val padding=(8*resources.displayMetrics.density).toInt();setPadding(padding,0,padding,0)
            setOnClickListener{touch();action()}
        }
        val back=button("camera.mirror.back","screen.camera.7003728b6bab",exit)
        photo=button("camera.mirror.photo","screen.camera.257a7ab9a91c"){capture()}
        switch=button("camera.mirror.switch","screen.camera.00697616d9fc"){if(!capturePending){policy.switchLens();restart()}}
        if(review==null){
            photo.text="📷";photo.textSize=30f
            switch.text="🔄";switch.textSize=30f
            addView(com.rehab2.ui.CommunicatorReturn.bar(a,listOf(photo,switch),exit))
        }else{
            listOf(back,photo,switch).forEach{controls.addView(it,LayoutParams(0,-1,1f))}
            addView(controls,LayoutParams(-1,(80*resources.displayMetrics.density).toInt()))
        }
        policy.open();if(review!=null)policy.switchLens();photo.isEnabled=false;switch.isEnabled=false
        texture.setOnTouchListener {_,e->if(e.action==MotionEvent.ACTION_DOWN)touch();true}
    }
    fun resume() {if(destroyed)return;resumed=true;if(owner!=AacPatientImages.store(a).currentPatientId()){exit();return}
        val generation=++configGeneration;config=null
        io.execute{val value=runCatching{com.rehab2.settings.MirrorConfiguration.load(a,owner)}
            main.post{if(!destroyed&&resumed&&generation==configGeneration&&owner==AacPatientImages.store(a).currentPatientId()){
                value.onSuccess{config=it;touch();start()}.onFailure{message.text=t("screen.camera.06cbf97ee50e")}
            }}
        }
    }
    fun pause() {resumed=false;configGeneration++;idleToken++;main.removeCallbacksAndMessages(null);release()}
    fun destroy() {destroyed=true;pause();policy.close();io.shutdown()}
    private fun valid(token:Long)=!destroyed&&resumed&&policy.current(token)&&owner==AacPatientImages.store(a).currentPatientId()
    private fun touch() {
        val token=++idleToken
        val seconds=config?.idleSeconds?:0
        if(MirrorPolicy.validDelay(seconds)&&seconds>0)main.postDelayed({if(resumed&&token==idleToken)exit()},seconds*1000L)
    }
    private fun restart() {release();main.post{start()}}
    private fun release() {val old=ticket;ticket=null;CameraOwnership.cancel(old)}
    private fun start() {
        if(destroyed||!resumed||config==null||!texture.isAvailable||texture.width<=0||texture.height<=0||ticket!=null)return
        if(ContextCompat.checkSelfPermission(a,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
            message.text=t("screen.camera.be2ccb19d300");return
        }
        val token=policy.generation()
        ticket=CameraOwnership.request(CameraOwnership.MIRROR,{lease->leaseToken=lease;if(valid(token))open(token) else release()}, {_,done->
            photo.isEnabled=false;switch.isEnabled=false;capturePending=false;captureSerial++
            releasing=done
            runCatching{session?.close()};session=null
            val device=camera;camera=null
            if(device!=null)device.close() else if(!opening)closed()
        })
    }
    private fun closed() {
        camera=null;session=null
        reader?.close();reader=null;surface?.release();surface=null;opening=false
        val done=releasing;releasing=null;done?.invoke()
    }
    private fun fail() {
        message.text=t("screen.camera.06cbf97ee50e")
        release()
    }
    @Suppress("MissingPermission","DEPRECATION")
    private fun open(token:Long) {
        try {
            val manager=a.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val facing=if(policy.isFront())CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            val lenses=manager.cameraIdList.mapNotNull { id ->
                val side=manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
                if(side==CameraCharacteristics.LENS_FACING_FRONT || side==CameraCharacteristics.LENS_FACING_BACK) id to side else null
            }
            val both=lenses.map{it.second}.distinct().size==2
            val id=lenses.firstOrNull{it.second==facing}?.first ?: run {
                if(review!=null || lenses.isEmpty())error("NO_CAMERA")
                policy.switchLens();restart();return
            }
            val chars=manager.getCameraCharacteristics(id)
            sensor=chars.get(CameraCharacteristics.SENSOR_ORIENTATION)?:90
            val map=chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?:error("NO_STREAMS")
            val sizes=map.getOutputSizes(SurfaceTexture::class.java)
            val selected=MirrorGeometry.select(texture.width,texture.height,
                sizes.map{intArrayOf(it.width,it.height)}.toTypedArray(),sensor,displayRotation())
            preview=sizes.getOrNull(selected)?:error("NO_PREVIEW")
            val size=map.getOutputSizes(ImageFormat.JPEG).filter{it.width.toLong()*it.height<=5_000_000}.maxByOrNull{it.width*it.height}?:error("NO_PHOTO")
            texture.surfaceTexture!!.setDefaultBufferSize(preview.width,preview.height)
            surface=Surface(texture.surfaceTexture)
            reader=ImageReader.newInstance(size.width,size.height,ImageFormat.JPEG,2).also {images->
                images.setOnImageAvailableListener({source->
                    val bytes=runCatching {source.acquireLatestImage()?.use {image-> val buffer=image.planes[0].buffer
                        require(buffer.remaining() in 1..16*1024*1024)
                        ByteArray(buffer.remaining()).also{buffer.get(it)}}}.getOrNull()
                    if(bytes==null||!valid(token)||!capturePending||savingSerial==captureSerial)return@setOnImageAvailableListener
                    // A worksheet capture is handed off exactly once in memory.
                    // Even rejection or a late callback must never fall back to the gallery.
                    if(review!=null){
                        capturePending=false
                        if(ticket?.active(leaseToken)==true && config?.photo==true)review.invoke(bytes)
                        else bytes.fill(0)
                        return@setOnImageAvailableListener
                    }
                    val capture=captureSerial
                    savingSerial=capture
                    io.execute {
                        val result=runCatching{check(valid(token)&&capture==captureSerial);PatientGallery.save(a,owner,bytes)}
                        main.post {if(valid(token)&&capture==captureSerial) {capturePending=false;photo.isEnabled=(config?.photo==true)
                            message.text=if(result.isSuccess)t("screen.camera.843e33701b50") else t("screen.camera.4f1e17ee4d51")
                            val notice=++noticeSerial
                            if(result.isSuccess)main.postDelayed({if(valid(token)&&notice==noticeSerial)message.text=""},1800)
                        }}
                    }
                },main)
            }
            transform();opening=true
            manager.openCamera(id,object:CameraDevice.StateCallback(){
                override fun onOpened(device:CameraDevice) {
                    if(!valid(token)||ticket?.active(leaseToken)!=true){device.close();return}
                    camera=device
                    try {device.createCaptureSession(listOf(surface!!,reader!!.surface),object:CameraCaptureSession.StateCallback(){
                        override fun onConfigured(s:CameraCaptureSession) {
                            if(!valid(token)||ticket?.active(leaseToken)!=true){s.close();device.close();return}
                            session=s
                            try {s.setRepeatingRequest(device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {addTarget(surface!!);set(CaptureRequest.CONTROL_AF_MODE,CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)}.build(),null,main)
                                photo.isEnabled=(config?.photo==true);switch.isEnabled=review!=null || both
                                message.text=when {
                                    config?.photo!=true -> t("screen.camera.be2ccb19d300")
                                    review==null && !both -> "🔄 🚫"
                                    else -> ""
                                }
                                val seconds=config?.rearSeconds?:0
                                if((review!=null || both)&&!policy.isFront()&&MirrorPolicy.validDelay(seconds)&&seconds>0)main.postDelayed({
                                    // A worksheet timeout must never start a second camera.
                                    if(valid(token)){
                                        if(review!=null)exit() else if(policy.returnToFront(token))restart()
                                    }
                                },seconds*1000L)
                            }catch(_:Exception){fail()}
                        }
                        override fun onConfigureFailed(s:CameraCaptureSession){s.close();if(valid(token))fail()}
                    },main)}catch(_:Exception){fail()}
                }
                override fun onClosed(device:CameraDevice){closed()}
                override fun onDisconnected(device:CameraDevice){device.close();if(valid(token))fail()}
                override fun onError(device:CameraDevice,error:Int){device.close();if(valid(token))fail()}
            },main)
        }catch(_:Exception){opening=false;fail()}
    }
    @Suppress("DEPRECATION")
    private fun displayRotation():Int = when(a.windowManager.defaultDisplay.rotation){Surface.ROTATION_90->90;Surface.ROTATION_180->180;Surface.ROTATION_270->270;else->0}
    // JPEG buffers do not receive TextureView's producer transform.
    private fun jpegRotation():Int = (sensor+(if(policy.isFront())displayRotation() else -displayRotation())+360)%360
    private fun transform() {
        if(texture.width<=0||texture.height<=0)return
        val w=texture.width.toFloat();val h=texture.height.toFloat()
        val geometry=MirrorGeometry.texture(texture.width,texture.height,preview.width,preview.height,sensor,displayRotation())
        // Undo TextureView's aspect stretch, compensate display only, then fill
        // uniformly. Sensor orientation/front mirroring have already been applied
        // by the camera producer; applying them here again turns/flips the image twice.
        texture.setTransform(Matrix().apply {
            setTranslate(-w/2,-h/2);postScale(geometry.unscaleX,geometry.unscaleY)
            postRotate(geometry.displayCorrection.toFloat());postScale(geometry.fillScale,geometry.fillScale)
            postTranslate(w/2,h/2)
        })
    }
    private fun capture() {
        if(capturePending || config?.photo!=true || !valid(policy.generation()) ||
            ticket?.active(leaseToken)!=true || ContextCompat.checkSelfPermission(a,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return
        val device=camera?:return;val s=session?:return;val images=reader?:return
        val token=policy.generation();val capture=++captureSerial
        capturePending=true;photo.isEnabled=false
        main.postDelayed({if(valid(token)&&capturePending&&capture==captureSerial&&savingSerial!=capture){capturePending=false;fail()}},5000)
        try {
            s.capture(device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {addTarget(images.surface);set(CaptureRequest.JPEG_ORIENTATION,jpegRotation());set(CaptureRequest.JPEG_QUALITY,92.toByte())}.build(),object:CameraCaptureSession.CaptureCallback(){
                override fun onCaptureFailed(s:CameraCaptureSession,r:CaptureRequest,f:CaptureFailure){if(valid(token)&&capture==captureSerial&&savingSerial!=capture){capturePending=false;fail()}}
            },main)
            if((config?.sound==true))android.media.MediaActionSound().apply{play(android.media.MediaActionSound.SHUTTER_CLICK);main.postDelayed({release()},1000)}
        }catch(_:Exception){capturePending=false;photo.isEnabled=true;message.text=t("screen.camera.d90060f2f4ea")}
    }
    override fun onSurfaceTextureAvailable(s:SurfaceTexture,w:Int,h:Int){start()}
    override fun onSurfaceTextureSizeChanged(s:SurfaceTexture,w:Int,h:Int){transform()}
    override fun onSurfaceTextureDestroyed(s:SurfaceTexture):Boolean {release();return true}
    override fun onSurfaceTextureUpdated(s:SurfaceTexture){}
}
