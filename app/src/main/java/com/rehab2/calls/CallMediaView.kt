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
    @Volatile private var closed=false
    @Volatile private var audioEpoch=0
    @Volatile private var symbolEpoch=0
    private val origin="https://novarehab.invalid"
    private val connectivity=activity.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val callback=object:ConnectivityManager.NetworkCallback(){override fun onAvailable(network:Network){activity.runOnUiThread { js("window.networkChanged&&networkChanged()") }}}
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
                return if(r.url.toString()=="$origin/call.html" || r.url.toString()=="$origin/call.js")
                    WebResourceResponse(if(path!!.endsWith(".js"))"application/javascript" else "text/html","UTF-8",activity.assets.open("calls/"+path.substringAfterLast('/')))
                else WebResourceResponse("text/plain","UTF-8",java.io.ByteArrayInputStream(byteArrayOf()))
            }
            override fun onPageFinished(v:WebView,url:String){if(url=="$origin/call.html") {
                val s=CallContactStore.settings(activity)
                val pairing=java.security.MessageDigest.getInstance("SHA-256").digest(com.rehab2.aac.LiveBackend.deviceToken(activity).toByteArray()).joinToString(""){"%02x".format(it)}
                js("boot("+JSONObject().put("id",call.id).put("pairing",pairing).put("role",call.role).put("caller",call.caller).put("microphone",s.microphone).put("camera",s.camera).toString()+")")
            }}
        }
        view.webChromeClient=object:WebChromeClient(){override fun onPermissionRequest(r:PermissionRequest){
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
            if(closed || action !in setOf("poll","signal","ice","end"))return
            worker.execute {
                val result=runCatching {
                    check(CallNetwork.peer(activity) || CallContactStore.patient(activity)==call.patient)
                    val b=JSONObject(raw).put("id",call.id).put("contact",call.contact)
                    CallNetwork.request(activity,action,b)
                }
                activity.runOnUiThread { js("reply($ticket,"+(result.getOrNull()?.toString()?:"null")+","+if(result.isFailure)"true)" else "false)") }
            }
        }
        @JavascriptInterface fun ended(){activity.runOnUiThread { if(!closed)ended.invoke() }}
    }
    fun speaking(value:Boolean){js("window.localSpeech&&localSpeech($value)")}
    fun cancelSpeech(){audioEpoch++;js("cancelSpeech()")}
    fun audio(file:File){
        if(closed || call.role!="patient" || file.length()>8*1024*1024)return
        val epoch=audioEpoch
        worker.execute { val bytes=runCatching{file.readBytes()}.getOrNull()?:return@execute
            val data=android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP)
            activity.runOnUiThread { if(epoch==audioEpoch)js("queueAsset('audio',"+JSONObject.quote(data)+")") }
        }
    }
    fun symbol(label:String,file:File?){
        if(closed || call.role!="patient")return
        if(runCatching{CallContactStore.contacts(activity).firstOrNull{CallNetwork.key(activity,it)==call.contact}?.showSymbols==false}.getOrDefault(true))return
        val epoch=++symbolEpoch
        js("sendLabel("+JSONObject.quote(label)+")")
        if(file==null || file.length()>2*1024*1024)return
        worker.execute { val data=runCatching{android.util.Base64.encodeToString(file.readBytes(),android.util.Base64.NO_WRAP)}.getOrNull()?:return@execute
            activity.runOnUiThread { if(epoch==symbolEpoch)js("queueAsset('image',"+JSONObject.quote(data)+")") }
        }
    }
    fun close(){if(closed)return;js("shutdown()");closed=true;runCatching { connectivity.unregisterNetworkCallback(callback) };view.removeJavascriptInterface("NativeCall");view.destroy();worker.shutdownNow()}
}
