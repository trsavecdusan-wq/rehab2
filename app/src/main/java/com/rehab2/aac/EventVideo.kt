package com.rehab2.aac

import android.content.Context
import android.hardware.camera2.*
import android.media.MediaRecorder
import android.media.MediaMetadataRetriever
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Explicit request 2026-12-05 section 6: opt-in real video, foreground events only. */
object EventVideo {
    data class Result(val video:File,val wav:ByteArray?,val startMs:Long,val endMs:Long,val audioStartMs:Long,val audioEndMs:Long)
    private val thread=HandlerThread("event-video").apply { start() }
    private val handler=Handler(thread.looper)
    private val main=Handler(Looper.getMainLooper())
    @Volatile private var serial=0
    @Volatile var active=false
        private set
    private var cameraLease:com.rehab2.camera.CameraArbiter.Ticket?=null
    @Volatile private var cameraOpening=false
    private var releaseAcknowledgement:(()->Unit)?=null
    private fun releaseLease(){val old=cameraLease;cameraLease=null;com.rehab2.camera.CameraOwnership.cancel(old)}
    private var device:CameraDevice?=null
    private var session:CameraCaptureSession?=null
    private var recorder:MediaRecorder?=null
    private var file:File?=null
    private var completion:((Result?)->Unit)?=null
    private var started=0L
    private var lastStarted=0L
    @Volatile private var recording=false
    private val pcm=ByteArrayOutputStream()
    private var audioStart=-1L
    private var audioEnd=-1L
    fun prune(c:Context) {
        // A killed process cannot run finish(). Remove its stale private temporary
        // video on subsequent app maintenance, not only when another video starts.
        File(c.cacheDir,"event-video").listFiles().orEmpty()
            .filter { it.isFile && System.currentTimeMillis()-it.lastModified()>3600000 }
            .forEach { it.delete() }
    }
    @Synchronized fun audio(bytes:ByteArray,count:Int,endMs:Long) {
        if(!active||!recording||pcm.size()+count>320000)return
        val begin=endMs-count*1000L/32000
        val skip=((started-begin).coerceAtLeast(0)*32).toInt().coerceAtMost(count) and -2
        if(skip>=count)return
        if(audioStart<0)audioStart=begin+skip*1000L/32000
        pcm.write(bytes,skip,count-skip);audioEnd=endMs
    }
    fun cancel(){serial++;handler.post { finish(false) }}
    @Suppress("DEPRECATION","MissingPermission")
    fun start(c:Context,stillAllowed:()->Boolean,done:(Result?)->Unit) {
        if(active||(lastStarted>0&&android.os.SystemClock.elapsedRealtime()-lastStarted<60000)){done(null);return};active=true;val token=++serial
        main.post {
            cameraLease=com.rehab2.camera.CameraOwnership.request(com.rehab2.camera.CameraOwnership.EVENT, {
                openOwned(c,token,stillAllowed,done)
            }, {_,released->
                handler.post {
                    releaseAcknowledgement=released
                    finish(false)
                    if(!cameraOpening&&device==null){val ack=releaseAcknowledgement;releaseAcknowledgement=null;ack?.invoke()}
                }
            })
        }
    }
    @Suppress("MissingPermission","DEPRECATION")
    private fun openOwned(c:Context,token:Int,stillAllowed:()->Boolean,done:(Result?)->Unit) {
        handler.post {
            if(token!=serial||!stillAllowed()){active=false;releaseLease();main.post{done(null)};return@post}
            completion=done
            try {
                val manager=c.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val id=manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING)==CameraCharacteristics.LENS_FACING_FRONT }
                    ?:error("Front camera unavailable")
                val chars=manager.getCameraCharacteristics(id)
                val size=chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!.getOutputSizes(MediaRecorder::class.java)
                    .filter { it.width<=640&&it.height<=480 }.maxByOrNull { it.width*it.height }?:error("Small video unavailable")
                val folder=File(c.cacheDir,"event-video").apply { check(isDirectory||mkdirs()) }
                prune(c)
                file=File.createTempFile("event-",".mp4",folder)
                recorder=MediaRecorder().apply {
                    setVideoSource(MediaRecorder.VideoSource.SURFACE);setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setVideoEncoder(MediaRecorder.VideoEncoder.H264);setVideoSize(size.width,size.height)
                    setVideoFrameRate(15);setVideoEncodingBitRate(500000);setMaxDuration(8000);setMaxFileSize(800000)
                    setOrientationHint(chars.get(CameraCharacteristics.SENSOR_ORIENTATION)?:0);setOutputFile(file!!.path)
                    setOnInfoListener { _,what,_->if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED||what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED)handler.post { if(token==serial)finish(stillAllowed()) } }
                    setOnErrorListener { _,_,_->handler.post { if(token==serial)finish(false) } };prepare()
                }
                cameraOpening=true
                manager.openCamera(id,object:CameraDevice.StateCallback(){
                    override fun onClosed(camera:CameraDevice){cameraOpening=false;val ack=releaseAcknowledgement;releaseAcknowledgement=null;ack?.invoke()}
                    override fun onOpened(camera:CameraDevice){
                        if(token!=serial||!stillAllowed()){camera.close();if(token==serial)finish(false);return};device=camera
                        try { camera.createCaptureSession(listOf(recorder!!.surface),object:CameraCaptureSession.StateCallback(){
                            override fun onConfigured(s:CameraCaptureSession){
                                if(token!=serial||!stillAllowed()){s.close();if(token==serial)finish(false);return};session=s
                                try {
                                    val request=camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                                        addTarget(recorder!!.surface)
                                        chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                                            ?.filter { it.upper<=15 }?.maxByOrNull { it.upper }
                                            ?.let { set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,it) }
                                    }.build()
                                    s.setRepeatingRequest(request,null,handler);recorder!!.start()
                                    synchronized(this@EventVideo){started=LiveTestSession.elapsedMs();lastStarted=android.os.SystemClock.elapsedRealtime();pcm.reset();audioStart=-1;audioEnd=-1;recording=true}
                                    LiveTestSession.recordSystem("video_start",com.rehab2.settings.L10n.message("monitor.system.videoStart"))
                                    handler.postDelayed({if(token==serial)finish(stillAllowed())},8000)
                                }catch(_:Exception){finish(false)}
                            }
                            override fun onConfigureFailed(s:CameraCaptureSession){s.close();if(token==serial)finish(false)}
                        },handler) }catch(_:Exception){finish(false)}
                    }
                    override fun onDisconnected(camera:CameraDevice){camera.close();if(token==serial)finish(false)}
                    override fun onError(camera:CameraDevice,error:Int){camera.close();if(token==serial)finish(false)}
                },handler)
                handler.postDelayed({if(token==serial&&!recording)finish(false)},5000)
            }catch(_:Exception){cameraOpening=false;finish(false)}
        }
    }
    private fun finish(keep:Boolean) {
        val done=completion;completion=null
        if(done==null)return
        serial++
        val end=LiveTestSession.elapsedMs();val wasRecording=recording
        val bytes=synchronized(this){recording=false;pcm.toByteArray().also{pcm.reset()}}
        val stopped=runCatching { if(wasRecording)recorder?.stop() }.isSuccess
        runCatching { session?.close() };session=null
        runCatching { device?.close() };device=null
        runCatching { recorder?.release() };recorder=null
        val video=file;file=null;active=false;releaseLease()
        val valid=keep&&stopped&&wasRecording&&video!=null&&video.length() in 1..900000&&runCatching {
            val m=MediaMetadataRetriever();try {m.setDataSource(video!!.path);m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)=="yes" && (m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0) in 1..9000}finally{m.release()}
        }.getOrDefault(false)
        val wav=if(bytes.isEmpty())null else ByteBuffer.allocate(44+bytes.size).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(36+bytes.size).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(16000).putInt(32000).putShort(2).putShort(16).put("data".toByteArray()).putInt(bytes.size).put(bytes).array()
        val result=if(valid)Result(video!!,wav,started,end,audioStart,audioEnd)else null
        if(!valid)video?.delete()
        LiveTestSession.recordSystem(if(valid)"video_end" else "video_unavailable",com.rehab2.settings.L10n.message("monitor.system.videoEnd","duration" to (end-started)))
        main.post{done(result)}
    }
}
