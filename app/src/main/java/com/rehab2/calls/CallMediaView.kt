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
class CallMediaView(private val activity:Activity, private val call:CallNetwork.Active, private val ended:()->Unit) {
    val view=WebView(activity)
    private val worker=Executors.newSingleThreadExecutor()
    private val transcriptionWorker=Executors.newSingleThreadExecutor()
    private val transcriptionBusy=java.util.concurrent.atomic.AtomicBoolean(false)
    private var reviewedThrough=0
    private val files=java.util.LinkedHashMap<String,File>()
    @Volatile private var closed=false
    private val origin="https://novarehab.invalid"
    private val connectivity=activity.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val callback=object:ConnectivityManager.NetworkCallback(){
        private fun changed(){activity.runOnUiThread { js("window.networkChanged&&networkChanged()") }}
        override fun onAvailable(network:Network){changed()}
        override fun onLost(network:Network){changed()}
        override fun onCapabilitiesChanged(network:Network,capabilities:NetworkCapabilities){
            if(Build.VERSION.SDK_INT>=23 && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))changed()
        }
    }
    init {
        com.rehab2.aac.LiveTestSession.stop()
        view.settings.javaScriptEnabled=true;view.settings.domStorageEnabled=true
        view.settings.allowFileAccess=false;view.settings.allowContentAccess=false
        view.settings.mediaPlaybackRequiresUserGesture=false;view.settings.mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
        view.addJavascriptInterface(Bridge(),"NativeCall")
        view.webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest)=true
            override fun shouldInterceptRequest(v:WebView,r:WebResourceRequest):WebResourceResponse {
                val path=r.url.path
                if(r.url.toString().startsWith("$origin/asset/")){
                    val file=synchronized(files){files[path?.substringAfterLast('/')]}
                    val input=runCatching{file?.takeIf{it.isFile&&it.length()<=8*1024*1024}?.inputStream()}.getOrNull()
                    return WebResourceResponse("application/octet-stream",null,input?:java.io.ByteArrayInputStream(byteArrayOf()))
                }
                return if(r.url.toString()=="$origin/call.html" || r.url.toString()=="$origin/call.js")
                    WebResourceResponse(if(path!!.endsWith(".js"))"application/javascript" else "text/html","UTF-8",activity.assets.open("calls/"+path.substringAfterLast('/')))
                else WebResourceResponse("text/plain","UTF-8",java.io.ByteArrayInputStream(byteArrayOf()))
            }
            override fun onPageFinished(v:WebView,url:String){if(url=="$origin/call.html") {
                val s=CallContactStore.settings(activity)
                val pairing=java.security.MessageDigest.getInstance("SHA-256").digest(com.rehab2.aac.LiveBackend.deviceToken(activity).toByteArray()).joinToString(""){"%02x".format(it)}
                js("boot("+JSONObject().put("id",call.id).put("pairing",pairing).put("role",call.role).put("caller",call.caller).put("language",call.language).put("microphone",s.microphone).put("camera",s.camera).put("showSymbols",activity.getSharedPreferences("call_role",android.content.Context.MODE_PRIVATE).getBoolean("show_received_symbols",true)).toString()+")")
            }}
        }
        view.webChromeClient=object:WebChromeClient(){
            override fun onJsConfirm(v:WebView,url:String,message:String,result:JsResult):Boolean {
                if(closed || url!="$origin/call.html") { result.cancel();return true }
                androidx.appcompat.app.AlertDialog.Builder(activity).setTitle("PREPIS KLICA / ТРАНСКРИПЦІЯ").setMessage(message)
                    .setPositiveButton("DOVOLIM / ДОЗВОЛЯЮ") { _,_->result.confirm() }
                    .setNegativeButton("NE / НІ") { _,_->result.cancel() }.setOnCancelListener { result.cancel() }.show()
                return true
            }
            override fun onPermissionRequest(r:PermissionRequest){
            val s=CallContactStore.settings(activity)
            val allowed=r.resources.filter { (it==PermissionRequest.RESOURCE_AUDIO_CAPTURE && s.microphone && ContextCompat.checkSelfPermission(activity,android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) || (it==PermissionRequest.RESOURCE_VIDEO_CAPTURE && s.camera && ContextCompat.checkSelfPermission(activity,android.Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) }
            if(!closed && r.origin.toString().trimEnd('/')==origin && allowed.isNotEmpty())r.grant(allowed.toTypedArray()) else r.deny()
        }}
        if(Build.VERSION.SDK_INT>=24)connectivity.registerDefaultNetworkCallback(callback)
        else connectivity.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),callback)
        view.loadUrl("$origin/call.html")
    }
    private fun js(code:String){if(!closed)view.evaluateJavascript(code,null)}
    inner class Bridge {
        @JavascriptInterface fun request(ticket:Int,action:String,raw:String){
            if(closed || action !in setOf("poll","signal","ice","end","consent","transcribe","review"))return
            val slow=action=="transcribe" || action=="review"
            if(slow && !transcriptionBusy.compareAndSet(false,true)) { activity.runOnUiThread { js("reply($ticket,null,true)") };return }
            (if(slow)transcriptionWorker else worker).execute {
                val result=runCatching {
                    check(CallNetwork.peer(activity) || CallContactStore.patient(activity)==call.patient)
                    val b=JSONObject(raw).put("id",call.id).put("contact",call.contact)
                    if(action=="review") {
                        check(call.role=="patient")
                        b.put("after",reviewedThrough)
                        b.put("catalog",org.json.JSONArray(com.rehab2.aac.LiveSuggestions.catalog(activity).flatMap { listOfNotNull(it.labelSl,it.labelUk) }.distinct().take(500).map { it.take(200) }))
                    }
                    CallNetwork.request(activity,action,b).also { result ->
                        if(action=="review" && !closed && CallContactStore.patient(activity)==call.patient) {
                            val rows=result.optJSONArray("rows")?:org.json.JSONArray()
                            val fresh=(0 until rows.length()).map { rows.getJSONObject(it) }.filter { it.optInt("seq")>reviewedThrough }
                            if(fresh.isNotEmpty()) {
                                val proposals=result.optJSONArray("proposals")?:org.json.JSONArray()
                                for(i in 0 until proposals.length())com.rehab2.aac.DevelopmentDrafts.proposeCall(activity,call.patient,proposals.getJSONObject(i),call.id)
                                val last=fresh.maxOf { it.optInt("seq") }
                                val text="Delni samodejni prepis. Lahko manjkajo odseki ob govoru komunikatorja, čakanju na obdelavo ali koncu klica.\n"+(if(result.optBoolean("reviewUnavailable"))"AI-pregled ni bil dosegljiv; posredovan je samo prepis.\n" else "")+fresh.joinToString("\n") { it.optString("source")+": "+it.optString("text") }+"\n\nOSNUTKI ZA PREGLED:\n"+(0 until proposals.length()).joinToString("\n") { proposals.getJSONObject(it).toString() }
                                com.rehab2.aac.LiveReporting.callReview(activity,call.patient,"call-"+call.id+"-"+last,text)
                                reviewedThrough=last
                            }
                        }
                    }
                }
                if(slow)transcriptionBusy.set(false)
                activity.runOnUiThread { js("reply($ticket,"+(result.getOrNull()?.toString()?:"null")+","+if(result.isFailure)"true)" else "false)") }
            }
        }
        @JavascriptInterface fun ended(){activity.runOnUiThread { if(!closed)ended.invoke() }}
    }
    fun speaking(value:Boolean){js("window.localSpeech&&localSpeech($value)")}
    fun cancelSpeech(){js("window.cancelSpeech&&cancelSpeech()")}
    private fun offerFile(kind:String,file:File){
        val key=java.util.UUID.randomUUID().toString()
        synchronized(files){files[key]=file;while(files.size>16)files.remove(files.keys.first())}
        js("queueNativeAsset("+JSONObject.quote(kind)+","+JSONObject.quote("$origin/asset/$key")+")")
    }
    fun audio(file:File){
        if(closed || call.role!="patient" || file.length()>8*1024*1024)return
        offerFile("audio",file)
    }
    fun symbol(label:String,file:File?){
        if(closed || call.role!="patient")return
        if(runCatching{CallContactStore.contacts(activity).firstOrNull{CallNetwork.key(activity,it)==call.contact}?.showSymbols==false}.getOrDefault(true))return
        js("sendLabel("+JSONObject.quote(label)+")")
        if(file==null || file.length()>2*1024*1024)return
        offerFile("image",file)
    }
    fun close(){if(closed)return;js("shutdown()");closed=true;synchronized(files){files.clear()};runCatching { connectivity.unregisterNetworkCallback(callback) };view.removeJavascriptInterface("NativeCall");view.destroy();worker.shutdownNow();transcriptionWorker.shutdownNow()}
}
