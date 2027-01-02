package com.rehab2.calls

import android.app.Activity
import android.webkit.*
import android.net.*
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** Only bundled, fixed-origin content can invoke this bridge. No device credential enters JS. */
class CallMediaView(private val activity:Activity, private val call:CallNetwork.Active, private val languageChanged:()->Unit={}, private val answer:(com.rehab2.aac.AacItem,String)->Unit={_,_->}, private val ended:()->Unit) {
    private var cameraLease:com.rehab2.camera.CameraArbiter.Ticket?=null
    val view=WebView(activity)
    private val worker=Executors.newSingleThreadExecutor()
    private val transcriptionWorker=Executors.newFixedThreadPool(2)
    private val imageWorker=Executors.newSingleThreadExecutor()
    private val imageGeneration=java.util.concurrent.atomic.AtomicLong()
    private val transportFolder=File(activity.cacheDir,"call-transport/"+java.util.UUID.randomUUID())
    private val speechRenderer=CallSpeechRenderer(activity,transportFolder){!closed&&CallNetwork.active?.id==call.id&&CallContactStore.patient(activity)==call.patient}
    private var selection:CallSpeechSelection?=null
    private var selectionGuide=false
    private var selectionAccess=CallSymbolPolicy.Access.NONE
    private fun access():CallSymbolPolicy.Access = runCatching {
        if(closed || call.role!="patient" || CallNetwork.active!==call || CallNetwork.peer(activity) ||
            !CallNetwork.enabled(activity)) return CallSymbolPolicy.Access.NONE
        CallSymbolPolicy.access(call.patient,CallContactStore.patient(activity),call.contact,call.caller,
            CallContactStore.contacts(activity,call.patient))
    }.getOrDefault(CallSymbolPolicy.Access.NONE)
    private var heardLanguage=call.language
    private var heardEpoch=0L
    private var localLanguageChange=false
    private val transcriptionBusy=java.util.concurrent.atomic.AtomicBoolean(false)
    private val reviewBusy=java.util.concurrent.atomic.AtomicBoolean(false)
    private val consentBusy=java.util.concurrent.atomic.AtomicBoolean(false)
    private data class Asset(val file:File,val stamp:Long?=null,
        val allowed:CallSymbolPolicy.Access=CallSymbolPolicy.Access.NONE,val image:Boolean=false)
    private val files=java.util.LinkedHashMap<String,Asset>()
    private val requests=java.util.concurrent.ConcurrentHashMap.newKeySet<okhttp3.Call>()
    @Volatile private var closed=false
    private val captureScope=CallCaptureScope(call.id)
    @Volatile private var captureEnded=call.transcriptStopped
    private val reviewRevision=if(call.role=="patient")CallTranscription.revision(activity,call.patient) else ""
    private fun captureAllowed()=!captureEnded&&!closed&&CallNetwork.active?.id==call.id&&
        (if(call.role=="peer")CallNetwork.peer(activity) else !CallNetwork.peer(activity)&&CallContactStore.patient(activity)==call.patient)&&
        CallTranscription.enabled(activity) &&
        (call.role=="peer" || ReviewPermission.permits(reviewRevision,CallTranscription.revision(activity,call.patient),call.transcriptStopped))
    private fun permitsCapture(epoch:Long)=captureScope.permits(call.id,epoch,captureAllowed())
    private val ui=android.os.Handler(android.os.Looper.getMainLooper())
    private val speechGate=SpeechStartGate(object:SpeechStartGate.Driver {
        override fun prepare(token:Long) { js("window.prepareNativeSpeech ? prepareNativeSpeech($token) : NativeCall.speechGateReady($token,false)") }
        override fun release(token:Long) { js("window.releaseNativeSpeech&&releaseNativeSpeech($token)") }
    })
    private val group=CallGroup(activity,call){!closed&&CallNetwork.active?.id==call.id}
    private val origin="https://novarehab.invalid"
    private val observation=CallObservation(activity,call,view,"$origin/call.html")
    private val activities=CallActivities(activity,call,imageWorker,::js,answer){observation.question()}
    private val connectivity=activity.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var lastNetwork:Network?=if(Build.VERSION.SDK_INT>=23)connectivity.activeNetwork else null
    private val callback=object:ConnectivityManager.NetworkCallback(){
        private fun changed(network:Network?){activity.runOnUiThread { if(network!=lastNetwork){lastNetwork=network;CallDiagnostics.event(activity,"NETWORK_CHANGED");js("window.networkChanged&&networkChanged()")} }}
        override fun onAvailable(network:Network){changed(network)}
        override fun onLost(network:Network){if(network==lastNetwork)changed(null)}
        override fun onCapabilitiesChanged(network:Network,capabilities:NetworkCapabilities){
            if(Build.VERSION.SDK_INT>=23 && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))changed(network)
        }
    }
    init {
        com.rehab2.aac.LiveTestSession.stop()
        CallAudioSession.acquire(activity,this)
        CallDiagnostics.event(activity,"MEDIA_VIEW_CREATED",JSONObject().put("state",call.role))
        view.settings.javaScriptEnabled=true;view.settings.domStorageEnabled=true
        view.settings.allowFileAccess=false;view.settings.allowContentAccess=false
        view.settings.mediaPlaybackRequiresUserGesture=false;view.settings.mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
        view.addJavascriptInterface(Bridge(),"NativeCall")
        view.webViewClient=object:WebViewClient(){
            override fun onReceivedError(v:WebView,r:WebResourceRequest,e:WebResourceError){if(r.isForMainFrame){CallDiagnostics.event(activity,"WEBVIEW_ERROR");js("window.fatal&&fatal('WEBVIEW_ERROR')")}}
            // The shared-call tile is a frame with the same bundled page. Nothing else may load.
            override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest)=r.isForMainFrame || r.url.toString()!="$origin/call.html"
            override fun shouldInterceptRequest(v:WebView,r:WebResourceRequest):WebResourceResponse {
                val path=r.url.path
                if(r.url.toString().startsWith("$origin/asset/")){
                    val asset=synchronized(files){files[path?.substringAfterLast('/')]}
                    val file=asset?.takeIf{entry->
                        if(entry.stamp==null) !closed && CallNetwork.active===call // local cached portrait
                        else CallSymbolPolicy.permits(entry.stamp,imageGeneration.get(),entry.allowed,access(),entry.image)
                    }?.file
                    val input=runCatching{file?.takeIf{it.isFile&&it.length()<=8*1024*1024}?.inputStream()}.getOrNull()
                    return WebResourceResponse("application/octet-stream",null,input?:java.io.ByteArrayInputStream(byteArrayOf()))
                }
                return if(r.url.toString()=="$origin/call.html" || r.url.toString()=="$origin/call.js" || r.url.toString() in setOf("$origin/call-l10n.js","$origin/play-engine.js","$origin/play-ui.js","$origin/play.css","$origin/group.js"))
                    WebResourceResponse(when(path!!.substringAfterLast('.')){"js"->"application/javascript";"css"->"text/css";else->"text/html"},"UTF-8",activity.assets.open("calls/"+path.substringAfterLast('/')))
                else WebResourceResponse("text/plain","UTF-8",java.io.ByteArrayInputStream(byteArrayOf()))
            }
            override fun onPageFinished(v:WebView,url:String){if(url=="$origin/call.html") {
                CallDiagnostics.event(activity,"PAGE_READY")
                val s=CallContactStore.settings(activity)
                val pairing=java.security.MessageDigest.getInstance("SHA-256").digest(com.rehab2.aac.LiveBackend.deviceToken(activity).toByteArray()).joinToString(""){"%02x".format(it)}
                val left=com.rehab2.ui.CommunicatorReturn.left(activity)
                js("boot("+JSONObject().put("id",call.id).put("name",call.name).put("leftControls",left).put("pairing",pairing).put("role",call.role).put("caller",call.caller).put("language",call.language).put("recognitionLanguage",call.language).put("uiLanguage",com.rehab2.settings.L10n.ui(activity)).put("groupCalls",call.role=="peer"||CallGroup.enabled(activity,call.patient)).put("transcription",CallTranscription.enabled(activity)).put("microphone",s.microphone).put("camera",s.camera).put("showSymbols",activity.getSharedPreferences("call_role",android.content.Context.MODE_PRIVATE).getBoolean("show_received_symbols",true)).toString()+")")
                activities.init()
                observation.start()
                imageWorker.execute {
                    fun displayCached(){val photo=runCatching{CallPortrait.remote(activity,call.patient,call.contact)?.let{CallImageTransport.prepare(it,File(transportFolder,"portrait-${java.util.UUID.randomUUID()}.img"))}}.getOrNull()
                        activity.runOnUiThread {if(!closed&&CallContactStore.patient(activity)==call.patient&&photo!=null){val key=java.util.UUID.randomUUID().toString();synchronized(files){files[key]=Asset(photo)};js("window.setPortrait&&setPortrait("+JSONObject.quote("$origin/asset/$key")+")")}}
                    }
                    displayCached() // Cached portrait never waits for a sleeping/offline server.
                    if(CallNetwork.peer(activity)&&runCatching{CallNetwork.request(activity,"status")}.isSuccess)displayCached()
                }
            }}
        }
        view.webChromeClient=object:WebChromeClient(){
            override fun onJsConfirm(v:WebView,url:String,message:String,result:JsResult):Boolean {
                if(closed || url!="$origin/call.html") { result.cancel();return true }
                androidx.appcompat.app.AlertDialog.Builder(activity).setTitle(com.rehab2.settings.L10n.uiText(activity,"call.transcription")).setMessage(message)
                    .setPositiveButton(com.rehab2.settings.L10n.uiText(activity,"call.allow")) { _,_->result.confirm() }
                    .setNegativeButton(com.rehab2.settings.L10n.uiText(activity,"call.no")) { _,_->result.cancel() }.setOnCancelListener { result.cancel() }.show()
                return true
            }
            override fun onPermissionRequest(r:PermissionRequest){
            val s=CallContactStore.settings(activity)
            val allowed=r.resources.filter { (it==PermissionRequest.RESOURCE_AUDIO_CAPTURE && s.microphone && ContextCompat.checkSelfPermission(activity,android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) || (it==PermissionRequest.RESOURCE_VIDEO_CAPTURE && s.camera && ContextCompat.checkSelfPermission(activity,android.Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) }
            CallDiagnostics.event(activity,"WEB_PERMISSION",JSONObject().put("audio",PermissionRequest.RESOURCE_AUDIO_CAPTURE in allowed).put("video",PermissionRequest.RESOURCE_VIDEO_CAPTURE in allowed))
            if(!closed && r.origin.toString().trimEnd('/')==origin && allowed.size==r.resources.size)r.grant(allowed.toTypedArray()) else r.deny()
        }}
        if(Build.VERSION.SDK_INT>=24)connectivity.registerDefaultNetworkCallback(callback)
        else connectivity.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),callback)
        cameraLease=com.rehab2.camera.CameraOwnership.request(com.rehab2.camera.CameraOwnership.CALL,
            {if(!closed)view.loadUrl("$origin/call.html")}, {_,released->released()})
    }
    private fun js(code:String){if(!closed)view.evaluateJavascript(code,null)}
    inner class Bridge {
        @JavascriptInterface fun observeLocal(){ui.post{if(!closed)observation.toggle()}}
        @JavascriptInterface fun playArea(on:Boolean){ui.post{if(!closed)activities.area(on)}}
        @JavascriptInterface fun mayAdapt()=!closed && activities.mayAdapt()
        @JavascriptInterface fun practice(raw:String){if(raw.length<=512)ui.post{if(!closed)activities.practice(raw)}}
        @JavascriptInterface fun invitation(kind:String,token:Long){ui.post{if(!closed)activities.invite(kind,token)}}
        @JavascriptInterface fun cancelInvitation(){ui.post{if(!closed)activities.silence()}}
        @JavascriptInterface fun choosePhoto(id:Int){ui.post{if(!closed)activities.photos(id)}}
        @JavascriptInterface fun stopTranscription(){
            val first=!captureEnded
            captureEnded=true
            call.transcriptStopped=true
            captureScope.close()
            if(first && call.role=="patient")runCatching{
                imageWorker.execute{CallReportQueue.remember(activity.applicationContext,call)}
            }
            ui.post{if(!closed)activities.question(""){false}}
        }
        @JavascriptInterface fun question(text:String,epoch:Long){
            if(text.length<=512)ui.post{
                if(!closed)activities.question(text){permitsCapture(epoch)}
            }
        }
        @JavascriptInterface fun language(value:String){activity.runOnUiThread {
            if(!closed&&value in com.rehab2.settings.L10n.supported()&&CallNetwork.active?.id==call.id&&CallContactStore.patient(activity)==call.patient){
                // Keep the same session and its transcript-stop decision.
                CallNetwork.active?.language=value
                // Changing this device's voice may stop its old local utterance, not the peer's.
                localLanguageChange=true
                try{languageChanged()}finally{localLanguageChange=false}
            }
        }}
        @JavascriptInterface fun peerLanguage(value:String,version:Long){activity.runOnUiThread {
            if(!closed&&call.role=="patient"&&version>heardEpoch&&version<=Int.MAX_VALUE&&value in com.rehab2.settings.L10n.supported()&&CallNetwork.active?.id==call.id&&CallContactStore.patient(activity)==call.patient){
                heardLanguage=value;heardEpoch=version;cancelSpeech()
                CallDiagnostics.event(activity,"AAC_HEARD_LANGUAGE_CHANGED",JSONObject().put("generation",version))
            }
        }}
        @JavascriptInterface fun speechGateReady(token:Long,allowed:Boolean){activity.runOnUiThread {
            if(!closed){
                val failedCurrent=!allowed&&speechGate.isPending(token)
                CallDiagnostics.event(activity,"NATIVE_GATE_ACK",JSONObject().put("generation",token).put("audio",allowed))
                speechGate.acknowledge(token,allowed)
                if(failedCurrent){CallDiagnostics.event(activity,"NATIVE_GATE_FAILED");ended.invoke()}
            }
        }}
        @JavascriptInterface fun diagnostic(event:String,raw:String){if(!closed&&raw.length<=2048)runCatching{CallDiagnostics.event(activity,event,JSONObject(raw));CallMissed.timeline(activity,call,event)}}
        @JavascriptInterface fun request(ticket:Int,action:String,raw:String){
            if(closed || action !in setOf("poll","signal","ice","end","consent","transcribe","review","selection","language","mesh","guestStart","guestContacts"))return
            val slow=action=="transcribe" || action=="review" || action=="consent"
            val gate=when(action){"review"->reviewBusy;"consent"->consentBusy;else->transcriptionBusy}
            if(slow && !gate.compareAndSet(false,true)) { activity.runOnUiThread { js("reply($ticket,null,true)") };return }
            try{(if(slow)transcriptionWorker else worker).execute {
                var running:okhttp3.Call?=null
                val result=runCatching {
                    check(CallNetwork.peer(activity) || CallContactStore.patient(activity)==call.patient)
                    val b=JSONObject(raw).put("id",call.id).put("contact",call.contact)
                    if(action=="mesh")check(call.role=="peer")
                    if(action.startsWith("guest")||b.has("guestCall"))return@runCatching group.request(action,b){
                        running=it;requests.add(it);if(closed)it.cancel()
                    }
                    if(action=="consent"){
                        if(b.optBoolean("stopForCall"))stopTranscription()
                        b.put("enabled",b.optBoolean("enabled")&&captureAllowed())
                        if(captureEnded)b.put("stopForCall",true)
                    }
                    val sensitive=action=="review"||action=="selection"||action=="transcribe"
                    val epoch=b.optLong("captureEpoch",-1L)
                    if(sensitive)check(permitsCapture(epoch))
                    if(action=="review") {
                        check(call.role=="patient")
                        b.put("after",CallReview.cursor(call.id))
                        b.put("catalog",CallReview.catalog(activity))
                    }
                    CallNetwork.request(activity,action,b,onCall={
                        running=it;requests.add(it)
                        if(closed||(sensitive&&!permitsCapture(epoch)))it.cancel()
                    }).also { result ->
                        if(action=="poll"){
                            val consent=result.optJSONObject("consent")
                            val both=consent?.optBoolean("patient")==true&&consent.optBoolean("peer")
                            val allowed=captureScope.observe(result.optString("id"),result.optLong("captureEpoch",-1L),
                                both&&result.optString("state")=="accepted",captureAllowed())
                            if(!allowed){
                                result.remove("transcripts")
                                if(both)consent?.put(call.role,false)
                            }
                        }
                        if(sensitive)check(permitsCapture(epoch))
                        if(action=="review")CallReview.accept(activity,call,result,reviewRevision){permitsCapture(epoch)}
                    }
                }
                running?.let{requests.remove(it)}
                if(slow)gate.set(false)
                result.exceptionOrNull()?.let { CallDiagnostics.failure(activity,action,it) }
                val error=result.exceptionOrNull()?.let { JSONObject().put("code",if(it is com.rehab2.aac.LiveBackend.HttpFailure)"HTTP_${it.code}" else "BACKEND_FAILURE").toString() }?:"false"
                activity.runOnUiThread { js("reply($ticket,"+(result.getOrNull()?.toString()?:"null")+","+error+")") }
            }}catch(_:java.util.concurrent.RejectedExecutionException){if(slow)gate.set(false)}
        }
        @JavascriptInterface fun ended(){activity.runOnUiThread { if(!closed)ended.invoke() }}
    }
    fun beforeSpeech(ready:(Boolean)->Unit){
        activities.silence()
        if(closed){ready(false);return}
        val started=android.os.SystemClock.elapsedRealtime()
        val token=speechGate.begin { allowed ->
            CallDiagnostics.event(activity,"NATIVE_GATE_DECISION",JSONObject().put("audio",allowed).put("ms",android.os.SystemClock.elapsedRealtime()-started))
            ready(allowed)
        }
        ui.postDelayed({if(speechGate.isPending(token)){
            CallDiagnostics.event(activity,"NATIVE_GATE_TIMEOUT")
            speechGate.acknowledge(token,false)
            // A frozen WebView cannot prove capture restoration; close its media resources.
            if(!closed)ended.invoke()
        }},2000)
    }
    fun answerOutcome(kind:String){if(!closed)activities.answerOutcome(kind)}
    fun finishSpeech(){speechGate.cancel()}
    fun cancelSpeech(){if(localLanguageChange)return;selection=null;imageGeneration.incrementAndGet();speechRenderer.cancel();js("window.cancelSpeech&&cancelSpeech()")}
    fun relayout(){if(!closed)activities.layout()}
    fun selectLanguage(language:String){if(language in com.rehab2.settings.L10n.supported())js("window.chooseLanguage&&chooseLanguage("+JSONObject.quote(language)+")")}
    private fun offerFile(kind:String,file:File,version:Long=heardEpoch,playbackRate:Float=1f){
        val key=java.util.UUID.randomUUID().toString()
        val asset=Asset(file,imageGeneration.get(),selectionAccess,kind=="image")
        synchronized(files){files[key]=asset;while(files.size>16){val old=files.remove(files.keys.first())?.file;if(old?.parentFile==transportFolder)old.delete()}}
        js("queueNativeAsset("+JSONObject.quote(kind)+","+JSONObject.quote("$origin/asset/$key")+",$version,$playbackRate)")
    }
    fun audio(file:File,playbackRate:Float=1f){
        if(!playbackRate.isFinite() || playbackRate !in 0.25f..4f)return
        if(closed || call.role!="patient" || file.length()>8*1024*1024)return
        val chosen=selection?:return
        val generation=imageGeneration.get()
        val version=heardEpoch
        speechRenderer.render(chosen,selectionGuide,if(version>0)heardLanguage else chosen.sourceLanguage,file,playbackRate){prepared,actual,actualRate->
            if(closed||chosen!==selection||version!=heardEpoch)return@render
            val latest=access()
            if(!CallSymbolPolicy.permits(generation,imageGeneration.get(),selectionAccess,latest,false))return@render
            val selectionShowsSymbols=CallSymbolPolicy.permits(generation,imageGeneration.get(),selectionAccess,latest,true)
            js("sendSpeechMeaning("+JSONObject().put("semantic",chosen.semantic).put("catalogRevision",chosen.catalogRevision).put("sourceLanguage",chosen.sourceLanguage).put("language",actual.language).put("text",actual.text).put("originalFallback",actual.originalFallback).put("heardEpoch",version).put("showSymbols",selectionShowsSymbols).toString()+")")
            CallDiagnostics.event(activity,"AAC_AUDIO_OFFER",JSONObject().put("bytesSent",prepared.length()))
            offerFile("audio",prepared,version,actualRate)
        }
    }
    fun symbol(label:String,file:File?,language:String,item:com.rehab2.aac.AacItem?,guide:Boolean){
        if(closed || call.role!="patient")return
        val generation=imageGeneration.incrementAndGet()
        selection=null
        selectionAccess=access()
        if(selectionAccess==CallSymbolPolicy.Access.NONE)return
        selection=runCatching{CallSpeechSelection.create(label,language,item)}.getOrNull()?:return
        selectionGuide=guide
        CallReview.selection(activity,call,label,file,item?.id)
        if(call.role=="patient" && item!=null)com.rehab2.aac.ReactionLog.answer(activity,call.patient,item.id)
        js("window.recordCommunicatorText&&recordCommunicatorText("+JSONObject.quote(label)+")")
        if(selectionAccess!=CallSymbolPolicy.Access.SYMBOLS)return
        val version=heardEpoch
        if(file==null){CallDiagnostics.event(activity,"AAC_IMAGE_UNAVAILABLE");return}
        imageWorker.execute {
            if(closed || generation!=imageGeneration.get())return@execute
            val result=runCatching { CallImageTransport.prepare(file,File(transportFolder,"$generation.img")) }
            activity.runOnUiThread {
                if(closed || !CallSymbolPolicy.permits(generation,imageGeneration.get(),selectionAccess,access(),true)){
                    result.getOrNull()?.delete();return@runOnUiThread
                }
                result.onSuccess { CallDiagnostics.event(activity,"AAC_IMAGE_READY",JSONObject().put("bytesSent",it.length()));offerFile("image",it,version) }
                    .onFailure { CallDiagnostics.event(activity,"AAC_IMAGE_UNAVAILABLE") }
            }
        }
    }
    fun close(){if(closed)return;observation.close();captureScope.close();activities.close();speechGate.cancel();speechRenderer.close();ui.removeCallbacksAndMessages(null);js("shutdown()");closed=true;imageGeneration.incrementAndGet();requests.forEach{it.cancel()};requests.clear();CallDiagnostics.event(activity,"MEDIA_VIEW_CLOSED");synchronized(files){files.clear()};runCatching { connectivity.unregisterNetworkCallback(callback) }
        try { view.removeJavascriptInterface("NativeCall");view.destroy() }
        finally { com.rehab2.camera.CameraOwnership.cancel(cameraLease);cameraLease=null;CallAudioSession.release(activity,this);worker.shutdownNow();transcriptionWorker.shutdownNow();imageWorker.execute{transportFolder.deleteRecursively()};imageWorker.shutdown() }
    }
}
