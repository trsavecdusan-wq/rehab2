package com.rehab2.aac

import com.rehab2.settings.L10n

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.*
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.ImageReader
import android.media.MediaRecorder
import android.os.*
import android.util.Base64
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** No foreground service: captures exist only on visible communicator/test screens. Raw retention is opt-in. */
object LiveCapture : Application.ActivityLifecycleCallbacks {
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val busy = AtomicBoolean(false)
    private var registered = false
    private var activityCount=0
    private val policy=CaptureLaunchPolicy()
    private val audioWorker=Executors.newSingleThreadExecutor()
    private var sessionPatient=""
    @Volatile private var sessionReady = false
    @Volatile private var sendAi = false
    @Volatile private var keepRaw = false
    private var app: Context? = null
    private var visible = WeakReference<Activity>(null)
    private var focusIdentity: Any? = null
    private var observer: android.view.ViewTreeObserver? = null
    private var focusListener: android.view.ViewTreeObserver.OnWindowFocusChangeListener? = null
    @Volatile private var ambientEpoch = -1
    private fun detachFocus() {
        focusIdentity = null
        val tree = observer?.takeIf { it.isAlive } ?: visible.get()?.window?.decorView?.viewTreeObserver
        if (tree?.isAlive == true) focusListener?.let { tree.removeOnWindowFocusChangeListener(it) }
        observer = null
        focusListener = null
    }
    private fun pauseAmbient() {
        if (ambientEpoch < 0) return
        stopCapture()
        LiveBackend.cancel()
        LiveQuestionChoices.clear("foreground_left")
    }
    private fun watch(a:Activity) {
        detachFocus()
        val tree = a.window.decorView.viewTreeObserver
        if (!tree.isAlive) return
        val key = Any()
        focusIdentity = key
        val listener = android.view.ViewTreeObserver.OnWindowFocusChangeListener { focus ->
            if (focusIdentity === key && visible.get() === a && !covered() && LiveTestSession.active) {
                if (!focus) pauseAmbient()
                else if (ambientEpoch < 0 && sessionReady && allowed(a)) resumeCapture()
            }
        }
        tree.addOnWindowFocusChangeListener(listener)
        observer = tree
        focusListener = listener
    }
    private fun visibleStop(a:Activity):Boolean {
        val control = if (covered()) galleryStop.get() else a.findViewById<android.view.View>(com.rehab2.R.id.btnLiveTestStop)
        if (control == null) return false
        return CaptureVisibility.permits(visible.get() === a && !a.isFinishing && !a.isDestroyed,
            control.hasWindowFocus(),control.isShown && control.alpha > 0f,control.isEnabled && control.isClickable,
            control.isAttachedToWindow,com.rehab2.calls.CallNetwork.active != null)
    }
    @Volatile private var generation = 0
    private val resources=CaptureResourceGate()
    private val captureGeneration get()=resources.generation
    private data class RemoteSession(val id:String,val token:String,val origin:String)
    @Volatile private var remote:RemoteSession?=null
    private val remoteId get()=remote?.id.orEmpty()
    @Volatile private var mic = false
    @Volatile private var camera = false
    @Volatile private var recording: AudioRecord? = null
    private var cameraLease:com.rehab2.camera.CameraArbiter.Ticket?=null
    private var cameraOpening=false
    private var cameraReleased:(()->Unit)?=null
    private fun releaseCameraLease() {val old=cameraLease;cameraLease=null;com.rehab2.camera.CameraOwnership.cancel(old)}
    private fun cameraClosed() {
        cameraDevice=null;cameraSession=null
        runCatching {reader?.close()};reader=null
        cameraThread?.quitSafely();cameraThread=null;cameraOpening=false
        val done=cameraReleased;cameraReleased=null;done?.invoke()
    }
    private var cameraDevice: CameraDevice? = null
    private var cameraSession: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var cameraThread: HandlerThread? = null
    @Volatile private var cameraSerial = 0
    @Volatile var status = com.rehab2.settings.L10n.message("screen.monitor.63d1432344ed")
        private set
    private val audioGate=CaptureAudioGate { SystemClock.elapsedRealtime() }
    @Volatile var audioVerified = false
        private set
    @Volatile var cameraVerified = false
        private set
    var retentionDays = 0
    fun initialize(application:Application) {
        if(com.rehab2.recovery.StartupRecovery.isolated(application)||com.rehab2.recovery.StartupRecovery.needed(application))return
        app=application
        io.execute { LivePatientNotes.purgeExpired(application) }
        if(!registered){application.registerActivityLifecycleCallbacks(this);registered=true}
        main.post(object:Runnable {override fun run(){
            visible.get()?.let { if(allowed(it)) { LiveTestSession.validate(it); LiveTestSession.attach(it) } }
            main.postDelayed(this,1000)
        }})
    }
    fun manualStop(){policy.stop();stop()}
    fun settingsChanged(c:Context) {
        val s=LiveCaptureSettings.load(c)
        LiveQuestionChoices.clear("settings_changed")
        if(LiveTestSession.active){
            // Revocation is immediate, including the in-flight request. Never auto-start a disabled modality.
            if(!s.microphone)mic=false
            if(!s.camera)camera=false
            if(!s.sendAi){
                sendAi=false
                val old=remote;remote=null
                old?.let{deleteRemote(c,it)}
            }
            keepRaw=s.keepRaw
            stopCapture();LiveBackend.cancel()
            if(!mic && !camera){LiveTestSession.stop()}else resumeCapture()
        }
    }
    fun speechEvent(kind: String) { audioGate.event(kind) }
    fun questionSessionValid(id:String,owner:String) = sessionReady && sendAi && mic && LiveTestSession.active &&
        id==LiveTestSession.sessionId && owner==sessionPatient && visible.get()?.let(::allowed)==true
    fun questionsEnabled() = LiveTestSession.active && mic && sendAi

    fun check(c: Context, done: (String) -> Unit) {
        io.execute {
            val result = runCatching { val r=LiveBackend.request(c,"/v1/health",JSONObject().put("camera",LiveCaptureSettings.load(c).camera)); check(r.optBoolean("ready") && r.optInt("protocol")==1); com.rehab2.settings.L10n.message("screen.monitor.8146b9783454") }
                .getOrElse { LiveBackend.failure(it) }
            main.post { status=result; done(result.render(c)) }
        }
    }
    fun start(activity: Activity, microphone: Boolean, useCamera: Boolean, done: (Boolean) -> Unit) {
        stop(); policy.manualStart()
        app = activity.applicationContext; visible = WeakReference(activity)
        if (!registered) { activity.application.registerActivityLifecycleCallbacks(this); registered = true }
        LiveTestSession.start(activity)
        sessionPatient=AacPatientImages.store(activity).currentPatientId()
        LiveQuestionChoices.reset(sessionPatient,LiveTestSession.sessionId)
        mic = microphone; camera = useCamera; audioVerified = false; cameraVerified = false
        val settings=LiveCaptureSettings.load(activity);sendAi=settings.sendAi;keepRaw=settings.keepRaw
        val epoch = ++generation
        val startingOwner = sessionPatient
        val startingSession = LiveTestSession.sessionId
        fun openingAllowed(): Boolean = runCatching {
            val current = LiveCaptureSettings.load(activity)
            epoch == generation && LiveTestSession.active && startingSession == LiveTestSession.sessionId &&
                startingOwner == AacPatientImages.store(activity).currentPatientId() &&
                sendAi && current.sendAi &&
                (!microphone || (mic && current.microphone && ContextCompat.checkSelfPermission(activity,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)) &&
                (!useCamera || (camera && current.camera && ContextCompat.checkSelfPermission(activity,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED))
        }.getOrDefault(false)
        if ((!mic && !camera) || !sendAi) { sessionReady=true;status = com.rehab2.settings.L10n.message("screen.monitor.11b53f4b30ce");resumeCapture();done(true);return }
        status = com.rehab2.settings.L10n.message("screen.monitor.3d410154af64")
        io.execute {
            var created:RemoteSession?=null
            val result = runCatching {
                val origin=LiveBackend.url(activity)
                check(origin.isNotEmpty()){"BACKEND_NOT_CONFIGURED"}
                val guard: (okhttp3.Call)->Unit = { if(!openingAllowed())it.cancel() }
                val health=LiveBackend.request(activity,"/v1/health",JSONObject().put("camera",useCamera),onCall=guard,boundOrigin=origin)
                check(health.optBoolean("ready") && health.optInt("protocol")==1)
                check(openingAllowed())
                val response=LiveBackend.request(activity,"/v1/sessions",JSONObject().put("consent",true).put("replace",true)
                    .put("microphone",microphone).put("camera",useCamera).put("language",AacLanguageResolver.readSelectedLanguageCode(activity)),onCall=guard,boundOrigin=origin)
                val id=response.getString("id");val token=response.getString("token")
                check(id.matches(Regex("[a-f0-9]{32}"))&&token.matches(Regex("[a-f0-9]{64}"))){"BACKEND_SESSION_RESPONSE"}
                created=RemoteSession(id,token,origin)
            }
            main.post {
                if (!openingAllowed()) {
                    created?.let{deleteRemote(activity,it)}
                    if(epoch == generation && LiveTestSession.active) {
                        LiveTestSession.stop()
                        if(!activity.isFinishing&&!activity.isDestroyed)done(false)
                    }
                } else if (result.isSuccess) {
                    remote=created
                    sessionReady=true
                    LiveTestSession.recordSystem("external_consent", L10n.message("monitor.system.consent", "mic" to mic, "camera" to camera))
                    status=com.rehab2.settings.L10n.message("screen.monitor.109c31bee059"); resumeCapture(); done(true)
                } else { status=com.rehab2.settings.L10n.message("screen.monitor.b5e7b5de4a0c").copy(failed=true); done(false) }
            }
        }
    }
    fun stop() {
        EventClips.forget()
        generation++; stopCapture(); LiveBackend.cancel(); LiveQuestionChoices.stop()
        sessionReady=false
        val old=remote;remote=null
        app?.let { c->old?.let{deleteRemote(c,it)} }
        mic=false;camera=false;status=com.rehab2.settings.L10n.message("screen.monitor.f7271914c3a9")
    }
    private fun deleteRemote(c: Context,session:RemoteSession) {
        // Separate worker allows deletion to abort an in-flight provider request immediately.
        Thread { runCatching { LiveBackend.request(c,"/v1/sessions/${session.id}",null,session.token,false,boundOrigin=session.origin) }.onFailure {
            main.post { if(remoteId.isEmpty() && !sessionReady)status=com.rehab2.settings.L10n.message("screen.monitor.939e8ed03b3f") }
        } }.start()
    }
    // A dialog can hide the main stop button without pausing MainActivity.
    // Suspend ambient capture whenever a media surface covers it. Only a
    // focused photo viewer with its own visible stop button may use the camera.
    private var cover=WeakReference<android.app.Dialog>(null)
    private var galleryStop=WeakReference<android.view.View>(null)
    private fun covered()=cover.get()?.isShowing==true
    private fun galleryAllowed(a:Activity)=covered()&&galleryStop.get()?.let{
        it.isShown&&it.hasWindowFocus()&&it.isEnabled
    }==true&&camera&&sendAi&&LiveTestSession.active&&
        com.rehab2.calls.CallNetwork.active==null&&
        LiveCaptureSettings.load(a).let{it.camera&&it.galleryCamera&&it.sendAi}
    fun coverMedia(a:Activity,d:android.app.Dialog,control:android.view.View?=null) {
        if(visible.get()!==a||!d.isShowing)return
        cover=WeakReference(d)
        galleryStop=WeakReference(control)
        fun pause(){
            if(LiveTestSession.active){
                stopCapture()
                LiveBackend.cancel()
                LiveQuestionChoices.clear("media_dialog")
            }
        }
        pause()
        if(control!=null){
            fun update(){
                if(cover.get()!==d||!d.isShowing||visible.get()!==a)return
                if(galleryAllowed(a))resumeCapture() else pause()
            }
            control.setOnClickListener{LiveTestSession.stop();control.visibility=android.view.View.GONE}
            control.viewTreeObserver.addOnWindowFocusChangeListener{update()}
            if(control.hasWindowFocus())control.post{update()}
        }
    }
    fun uncoverMedia(a:Activity,d:android.app.Dialog) {
        if(cover.get()!==d)return
        cover.clear();galleryStop.clear()
        if(!LiveTestSession.active)return
        stopCapture();LiveBackend.cancel()
        if(visible.get()===a&&!a.isFinishing&&LiveTestSession.active&&com.rehab2.calls.CallNetwork.active==null)resumeCapture()
    }
    private fun activityOnly(a:Activity)=a.javaClass.simpleName in setOf("LearningActivity","GamesActivity")
    fun extendedCamera(a:Activity)=activityOnly(a) && LiveTestSession.active && camera && sendAi &&
        LiveCaptureSettings.load(a).let{it.camera && it.activityCamera && it.sendAi}
    private fun allowed(a: Activity) = if(covered())galleryAllowed(a) else extendedCamera(a) || a.javaClass.simpleName in setOf("MainActivity","AacCommunicatorActivity","LiveCaptureActivity","LiveTestActivity")
    private fun valid(epoch: Int) = epoch==captureGeneration && sessionReady && LiveTestSession.active
    private fun unlocked(c:Context):Boolean = (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive &&
        !(c.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).isKeyguardLocked &&
        (c.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager).mode==android.media.AudioManager.MODE_NORMAL
    private fun resumeCapture() {
        val a=visible.get() ?: return
        LiveTestSession.validate(a)
        if (com.rehab2.calls.CallNetwork.active != null || !unlocked(a) || !policy.mayCapture(allowed(a),LiveTestSession.active,sessionReady)) return
        if(LiveTestSession.elapsedMs()>=1800000){LiveTestSession.stop();status=com.rehab2.settings.L10n.message("screen.monitor.8f6ad2bfe921").copy(failed=true);return}
        stopCapture(); val epoch=captureGeneration
        LiveTestSession.attach(a)
        if (!visibleStop(a)) return
        ambientEpoch=epoch
        if(mic && !activityOnly(a) && !covered()) {
            if(ContextCompat.checkSelfPermission(a,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) startAudio(epoch)
            else { mic=false; status=com.rehab2.settings.L10n.message("screen.monitor.cec80fc114ff") }
        }
        if(camera) {
            if(ContextCompat.checkSelfPermission(a,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) startCamera(a,epoch)
            else { camera=false; status=com.rehab2.settings.L10n.message("screen.monitor.f14f31d079ae") }
        }
        main.post(object:Runnable{override fun run(){
            if(!valid(epoch))return
            app?.let { LiveTestSession.validate(it) }
            if (!unlocked(a) || !allowed(a) || !visibleStop(a)) { pauseAmbient(); return }
            if(LiveTestSession.elapsedMs()>=1800000) { LiveTestSession.stop();status=com.rehab2.settings.L10n.message("screen.monitor.8f6ad2bfe921").copy(failed=true);return }
            main.postDelayed(this,1000)
        }})
    }
    private fun stopCapture() = resources.stop {
        ambientEpoch = -1
        cameraSerial++
        EventVideo.cancel()
        val rec=recording;recording=null;runCatching { rec?.stop() }
        releaseCameraLease()
    }
    private fun startAudio(epoch:Int) {
        audioWorker.execute {
            var rec: AudioRecord? = null
            try {
                val min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
                check(min>0)
                resources.open(epoch) {
                    if(valid(epoch)) {
                        val created=AudioRecord(MediaRecorder.AudioSource.MIC,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(min,8192))
                        rec=created;check(created.state==AudioRecord.STATE_INITIALIZED)
                        recording=created;created.startRecording();check(created.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                    }
                }
                val recorder=rec ?: return@execute
                val buffer=ByteArray(4096)
                val utterance=CaptureUtteranceBuffer()
                var speech:Long?=null
                while(valid(epoch)) {
                    val gate=audioGate.begin()
                    if(gate!=speech){utterance.reset();speech=gate}
                    val n=recorder.read(buffer,0,buffer.size);check(n>0)
                    if(!valid(epoch))break
                    EventVideo.audio(buffer,n,LiveTestSession.elapsedMs())
                    if(!audioGate.accepts(speech)){utterance.reset();continue}
                    val segment=utterance.add(buffer,n,LiveTestSession.elapsedMs()) ?: continue
                    val pcm=segment.pcm
                    val wav=ByteBuffer.allocate(44+pcm.size).order(ByteOrder.LITTLE_ENDIAN)
                        .put("RIFF".toByteArray()).putInt(36+pcm.size).put("WAVEfmt ".toByteArray()).putInt(16)
                        .putShort(1).putShort(1).putInt(16000).putInt(32000).putShort(2).putShort(16)
                        .put("data".toByteArray()).putInt(pcm.size).put(pcm).array()
                    submit(epoch,"audio",JSONObject().put("wav",Base64.encodeToString(wav,Base64.NO_WRAP))
                        .put("appSpeechOverlap",false).put("startMs",segment.startMs).put("endMs",segment.endMs)
                        .put("questionEndMs",segment.speechEndMs),speech)
                }
            } catch(_:Exception) { if(valid(epoch)) { audioVerified=false;status=com.rehab2.settings.L10n.message("screen.monitor.635f0bc35711").copy(failed=true); LiveTestSession.record("capture_error","microphone") } }
            finally { resources.release { runCatching { rec?.stop() };runCatching { rec?.release() };if(recording===rec)recording=null } }
        }
    }
    @Suppress("DEPRECATION", "MissingPermission")
    private fun startCamera(c:Context,epoch:Int) {
        if(cameraLease!=null)return
        cameraLease=com.rehab2.camera.CameraOwnership.request(com.rehab2.camera.CameraOwnership.OBSERVATION,
            {if(valid(epoch)&&camera)openOwnedCamera(c,epoch) else releaseCameraLease()}, {_,done->
                cameraSerial++;cameraReleased=done
                runCatching{cameraSession?.close()};cameraSession=null
                val device=cameraDevice;cameraDevice=null
                if(device!=null)device.close() else if(!cameraOpening)cameraClosed()
            })
    }
    @Suppress("MissingPermission","DEPRECATION")
    private fun openOwnedCamera(c:Context,epoch:Int) {
        val cameraToken=++cameraSerial
        fun cameraValid()=valid(epoch)&&cameraToken==cameraSerial
        try {
            resources.open(epoch) {
            val manager=c.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id=manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING)==CameraCharacteristics.LENS_FACING_FRONT }
                ?: throw IllegalStateException("Sprednja kamera ni na voljo")
            val chars=manager.getCameraCharacteristics(id)
            val size=chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!.getOutputSizes(ImageFormat.JPEG)
                .filter { it.width<=1280 && it.height<=1280 }.minByOrNull { kotlin.math.abs(it.width*it.height-640*480) }
                ?: throw IllegalStateException("Ni podprte majhne slike")
            val thread=HandlerThread("live-camera").apply { start() };cameraThread=thread;val handler=Handler(thread.looper)
            val images=ImageReader.newInstance(size.width,size.height,ImageFormat.JPEG,2);reader=images
            val frames=ArrayList<String>();var start=0L
            images.setOnImageAvailableListener({ source ->
                runCatching { source.acquireLatestImage()?.use { image ->
                    if(!cameraValid())return@use
                    if(frames.isEmpty())start=LiveTestSession.elapsedMs()
                    val bytes=ByteArray(image.planes[0].buffer.remaining());image.planes[0].buffer.get(bytes)
                    if(bytes.size<=400000)frames.add(Base64.encodeToString(bytes,Base64.NO_WRAP))
                    if(frames.size==3) {
                        submit(epoch,"camera",JSONObject().put("frames",JSONArray(frames)).put("startMs",start).put("endMs",LiveTestSession.elapsedMs()))
                        frames.clear()
                    }
                } }
            },handler)
            cameraOpening=true
            manager.openCamera(id,object:CameraDevice.StateCallback(){
                override fun onClosed(device:CameraDevice){cameraClosed()}
                override fun onOpened(device:CameraDevice){
                    if(!cameraValid()){device.close();return}
                    if(!resources.open(epoch) { runCatching {
                    cameraDevice=device
                    device.createCaptureSession(listOf(images.surface),object:CameraCaptureSession.StateCallback(){
                        override fun onConfigured(session:CameraCaptureSession){
                            if(!cameraValid()){session.close();device.close();return}
                            if(!resources.open(epoch) { runCatching {
                            cameraSession=session
                            val request=device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                addTarget(images.surface);set(CaptureRequest.JPEG_QUALITY,60.toByte())
                                set(CaptureRequest.JPEG_ORIENTATION,chars.get(CameraCharacteristics.SENSOR_ORIENTATION)?:0)
                            }.build()
                            handler.post(object:Runnable{override fun run(){
                                if(!cameraValid())return
                                frames.clear()
                                for(i in 0..2)handler.postDelayed({if(cameraValid())resources.open(epoch){runCatching { session.capture(request,null,handler) }}},i*500L)
                                handler.postDelayed(this,20000)
                            }})
                            }.onFailure{session.close();device.close();cameraVerified=false;status=com.rehab2.settings.L10n.message("screen.monitor.dd9a04106845").copy(failed=true)} })session.close()
                        }
                        override fun onConfigureFailed(session:CameraCaptureSession){session.close();device.close();if(cameraValid()){cameraVerified=false;status=com.rehab2.settings.L10n.message("screen.monitor.9c137f43e1d3").copy(failed=true)}}
                    },main)
                    }.onFailure{device.close();cameraVerified=false;status=com.rehab2.settings.L10n.message("screen.monitor.2c33a2e5dc22").copy(failed=true)} })device.close()
                }
                override fun onDisconnected(device:CameraDevice){device.close();if(cameraValid()){cameraVerified=false;status=com.rehab2.settings.L10n.message("screen.monitor.8122401bb5dd").copy(failed=true)}}
                override fun onError(device:CameraDevice,error:Int){device.close();if(cameraValid()){cameraVerified=false;status=com.rehab2.settings.L10n.message("screen.monitor.c211740b38ef").copy(failed=true)}}
            },main)
            }
        }catch(_:Exception){cameraOpening=false;releaseCameraLease();cameraVerified=false;status=com.rehab2.settings.L10n.message("screen.monitor.527bf82d087d").copy(failed=true);LiveTestSession.record("capture_error","camera")}
    }
    fun eventVideo(owner:String,sessionId:String,done:(EventVideo.Result?)->Unit) {
        main.post {
            val c=app;val epoch=captureGeneration
            fun permitted()=!covered()&&c!=null&&valid(epoch)&&owner==sessionPatient&&sessionId==LiveTestSession.sessionId&&camera&&
                EventClips.prefs(c,owner).getBoolean("capture",false)&&EventClips.prefs(c,owner).getBoolean("video",false)&&
                ambientEpoch==epoch&&visible.get()?.let{allowed(it)&&unlocked(it)&&visibleStop(it)}==true
            if(!permitted()||EventVideo.active){done(null);return@post}
            // The coordinator waits for onClosed before granting the event recorder.
            releaseCameraLease()
            EventVideo.start(c!!,::permitted){result->
                done(result)
                if(valid(epoch)&&camera&&ambientEpoch==epoch&&visible.get()?.let{allowed(it)&&unlocked(it)&&visibleStop(it)}==true)startCamera(c,epoch)
            }
        }
    }
    // Never open a second camera during WebRTC. This gate only accepts a single
    // short burst explicitly released from the on-screen local preview.
    internal fun callWindow(a:Activity, owner:String):Int? {
        if (com.rehab2.calls.CallNetwork.active != null && visible.get() === a) pauseAmbient()
        val epoch=captureGeneration
        return epoch.takeIf {
            visible.get()===a && !covered() && callPermitted(a,owner,epoch)
        }
    }
    private fun callPermitted(c:Context,owner:String,epoch:Int):Boolean = runCatching {
        valid(epoch) && owner.isNotBlank() && owner==sessionPatient &&
            sendAi && camera && remote!=null && LiveTestSession.elapsedMs() in 0L until 1800000L &&
            (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive &&
            !(c.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).isKeyguardLocked &&
            ContextCompat.checkSelfPermission(c,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED &&
            AacPatientImages.store(c).currentPatientId()==owner &&
            LiveCaptureSettings.load(c).let { it.camera && it.sendAi && it.callCamera }
    }.getOrDefault(false)

    internal fun callSample(owner:String,epoch:Int,start:Long,frames:List<String>,current:()->Boolean,
                            track:(okhttp3.Call)->Unit,done:(Boolean)->Unit) {
        val c=app ?: return done(false)
        val session=remote ?: return done(false)
        val local=LiveTestSession.sessionId
        val end=LiveTestSession.elapsedMs()
        val evidence=CaptureEvidence(owner,local,"camera")
        fun permitted()=current() && session===remote && local.isNotBlank() &&
            local==LiveTestSession.sessionId && callPermitted(c,owner,epoch)
        if(!permitted() || end-start !in 500L..5000L || frames.size!=3 ||
            frames.any{it.length !in 100..150000 || !it.startsWith("/9j/")} ||
            !busy.compareAndSet(false,true))return done(false)
        io.execute {
            var accepted=false
            try {
                if(!permitted())return@execute
                val body=JSONObject().put("frames",JSONArray(frames)).put("startMs",start).put("endMs",end)
                val result=LiveBackend.request(c,"/v1/sessions/${session.id}/camera",body,session.token,
                    onCall={call -> track(call);if(!permitted())call.cancel()},boundOrigin=session.origin)
                if(!permitted() || result.optBoolean("simulated",true))return@execute
                val hint=evidence.description(result.optString("text"))
                val metadata=L10n.message("monitor.system.observation","start" to start,"end" to end,
                    "description" to L10n.message("monitor.system.$hint"))
                accepted=LiveTestSession.acceptCapture(evidence,start,"",metadata,::permitted)
            } catch(_:Exception){ /* No raw frame, response or exception in diagnostics. */ }
            finally { busy.set(false);main.post{done(accepted && permitted())} }
        }
    }

    private fun submit(epoch:Int,kind:String,body:JSONObject,speech:Long?=null) {
        if(!valid(epoch))return
        // Bind before touching any buffer. Never obtain a new destination from a later session.
        val context=app?:return
        val owner=sessionPatient
        val localSession=LiveTestSession.sessionId
        if(owner.isBlank()||localSession.isBlank()||kind !in setOf("audio","camera"))return
        val scope=CaptureEvidence(owner,localSession,kind)
        val permission=if(kind=="audio")Manifest.permission.RECORD_AUDIO else Manifest.permission.CAMERA
        fun allowedNow(raw:Boolean=false,external:Boolean=false):Boolean {
            if(ambientEpoch!=epoch || !valid(epoch) || !scope.matches(sessionPatient,LiveTestSession.sessionId))return false
            val settings=LiveCaptureSettings.load(context)
            val actual=runCatching{AacPatientImages.store(context).currentPatientId()}.getOrNull()?:return false
            return scope.permits(actual,LiveTestSession.sessionId,epoch,captureGeneration,
                ContextCompat.checkSelfPermission(context,permission)==PackageManager.PERMISSION_GRANTED,
                mic && settings.microphone,camera && settings.camera) &&
                (!raw || (keepRaw && settings.keepRaw && galleryStop.get()==null)) &&
                (!external || (sendAi && settings.sendAi)) && valid(epoch)
        }
        if(!allowedNow())return
        val privateViewer=galleryStop.get()!=null
        if(kind=="camera"&&!privateViewer)EventClips.camera(context,owner,localSession,body)
        if(!sendAi){if(kind=="audio")audioVerified=true else cameraVerified=true}
        LiveTestSession.recordCapture(scope,"capture_${kind}",L10n.message("monitor.system.capture",
            "start" to body.optLong("startMs"),"end" to body.optLong("endMs")))
        if(keepRaw&&!privateViewer)runCatching {
            fun save(ext:String,encoded:String){
                if(!allowedNow(raw=true))return
                val bytes=Base64.decode(encoded,Base64.NO_WRAP)
                LivePatientNotes.saveRaw(context,owner,ext,bytes){allowedNow(raw=true)}
            }
            if(kind=="audio")save("wav",body.getString("wav"))
            else for(i in 0 until body.getJSONArray("frames").length())save("jpg",body.getJSONArray("frames").getString(i))
        }
        if(!valid(epoch))return
        if(!sendAi){status=com.rehab2.settings.L10n.message("screen.monitor.3e3ad9c0fc2b", "p0" to (audioVerified), "p1" to (cameraVerified));return}
        val session=remote?:return
        val id=session.id
        fun permitted()=allowedNow(external=true) && id==remoteId
        if(!permitted())return
        if(!busy.compareAndSet(false,true)){LiveTestSession.recordCapture(scope,"capture_skipped",L10n.message("monitor.system.busy"));return}
        io.execute {
            try {
                if(!permitted())return@execute
                val result=LiveBackend.request(app!!,"/v1/sessions/$id/$kind",body,session.token,
                    onCall={if(!permitted())it.cancel()},boundOrigin=session.origin)
                if(!permitted())return@execute
                if(kind=="audio" && !audioGate.accepts(speech)){LiveTestSession.recordSystem("audio_excluded",L10n.message("monitor.system.speechOverlap"));return@execute}
                check(!result.optBoolean("simulated",true))
                val original=scope.transcript(result.optString("text"))
                val metadata=if(kind=="audio" && original.isNotBlank())
                    L10n.message("monitor.system.transcript","start" to body.optLong("startMs"),"end" to body.optLong("endMs"))
                else {
                    val observation=scope.description(result.optString("text"))
                    L10n.message("monitor.system.observation","start" to body.optLong("startMs"),"end" to body.optLong("endMs"),
                        "description" to L10n.message("monitor.system.$observation"))
                }
                if(!LiveTestSession.acceptCapture(scope,body.optLong("startMs"),original,metadata){
                    permitted() && (kind!="audio" || audioGate.accepts(speech))
                })return@execute
                if(kind=="audio")audioVerified=true else cameraVerified=true
                if(kind=="audio" && original.isNotBlank()) main.post {
                    if(permitted() && audioGate.accepts(speech))
                        LiveQuestionChoices.transcript(app!!,result.optString("text"),body.optLong("startMs"),body.optLong("questionEndMs",body.optLong("endMs")),owner,localSession,body,::permitted)
                    else LiveTestSession.recordSystem("question_stale",L10n.message("monitor.system.staleDisplay"))
                }
                status=com.rehab2.settings.L10n.message("screen.monitor.39e0fe099a90", "p0" to (if(mic) if(audioVerified) com.rehab2.settings.L10n.message("screen.monitor.ea6ec146ddab") else com.rehab2.settings.L10n.message("screen.monitor.81a35fe2a783") else com.rehab2.settings.L10n.message("screen.monitor.1afac640b4cc")), "p1" to (if(camera) if(cameraVerified) com.rehab2.settings.L10n.message("screen.monitor.ea6ec146ddab") else com.rehab2.settings.L10n.message("screen.monitor.2a86234bcf3a") else com.rehab2.settings.L10n.message("screen.monitor.572e0228f5a1")))
            }catch(error:Exception){if(valid(epoch)){main.post { if(valid(epoch))LiveQuestionChoices.clear("network_unavailable") };status=com.rehab2.settings.L10n.message("screen.monitor.2ac1bc3ed409").copy(failed=true);LiveTestSession.record("network_error",kind)
                if(error is LiveBackend.HttpFailure && error.code in setOf(401,403,410,429))main.post {
                    if(valid(epoch)){LiveTestSession.stop();status=com.rehab2.settings.L10n.message("screen.monitor.d963f560ac83").copy(failed=true)}
                }
            }}
            finally {busy.set(false)}
        }
    }
    fun stateForReport() = org.json.JSONObject().put("microphone",recording!=null).put("camera",cameraSession!=null||EventVideo.active).put("video",EventVideo.active).put("ai",sessionReady&&remoteId.isNotBlank()&&sendAi)
    fun indicator(c:Context) = com.rehab2.settings.L10n.uiText(c,"screen.monitor.indicator",
        "mic" to if(recording!=null) "●" else "—", "camera" to if(cameraSession!=null||EventVideo.active) "●" else "—",
        "video" to if(EventVideo.active) "●" else "—", "ai" to if(sessionReady&&remoteId.isNotBlank()&&sendAi) "●" else "—",
        "error" to if(status.failed) " !" else "")

    override fun onActivityResumed(a:Activity){
        if(a is com.rehab2.MainActivity || a is com.rehab2.CallPhoneActivity)
            LiveReporting.foreground(a)
        if(visible.get() !== a) pauseAmbient()
        visible=WeakReference(a)
        watch(a)
        LiveTestSession.validate(a)
        if(!allowed(a))return
        if(LiveTestSession.active)resumeCapture()
        else if(a.javaClass.simpleName in setOf("MainActivity","AacCommunicatorActivity")) {
            val s=LiveCaptureSettings.load(a)
            val decision=policy.autoStart(s.microphone,s.camera,ContextCompat.checkSelfPermission(a,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED,
                ContextCompat.checkSelfPermission(a,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) ?: return
            val (m,cam)=decision
            if(m||cam)start(a,m,cam){} else if(s.microphone||s.camera)status=com.rehab2.settings.L10n.message("screen.monitor.b08f9549cc41").copy(failed=true)
        }
    }
    override fun onActivityPaused(a:Activity){if(visible.get()===a){detachFocus();visible.clear();stopCapture();LiveBackend.cancel();LiveQuestionChoices.clear("foreground_left")}}
    override fun onActivityCreated(a:Activity,b:Bundle?){
        if(activityCount==0 && b==null && a.intent?.action==android.content.Intent.ACTION_MAIN)policy.newLaunch()
        activityCount++
    }
    override fun onActivityStarted(a:Activity){}
    override fun onActivityStopped(a:Activity){}
    override fun onActivitySaveInstanceState(a:Activity,b:Bundle){}
    override fun onActivityDestroyed(a:Activity){
        if (visible.get()===a) onActivityPaused(a)
        activityCount=(activityCount-1).coerceAtLeast(0)
        if(activityCount==0 && !a.isChangingConfigurations && LiveTestSession.active)LiveTestSession.stop()
    }
}
