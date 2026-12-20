package com.rehab2.workspace

import android.app.Activity
import android.webkit.*
import com.rehab2.calls.CallAudioSession
import com.rehab2.calls.CallContactStore
import com.rehab2.calls.CallNetwork
import com.rehab2.settings.L10n
import org.json.JSONObject
import java.util.concurrent.Executors

/** A separate origin for ward calls. Reuses the packaged WebRTC client without
 * exposing the personal contact, observation, asset or transcription bridges. */
internal class WardVideo(private val host: Activity, private val client: WorkspaceClient,
    private val scope: String, private val id: String, private val generation: Int,
    private val patient: Boolean, private val end: () -> Unit) {
    private val origin = "https://ward.invalid"
    private val executor = Executors.newSingleThreadExecutor()
    private val assetsByUrl = setOf(
        "calls/call.html", "calls/call.js", "calls/call-l10n.js",
        "calls/play-engine.js", "calls/play-ui.js", "calls/play.css"
    ).associateBy { "$origin/${it.substringAfterLast('/')}" }
    private val settings = CallContactStore.settings(host)
    @Volatile private var closed = false
    private val web = WebView(host)

    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    fun open() {
        check(CallNetwork.active == null)
        CallAudioSession.acquire(host,this)
        web.settings.javaScriptEnabled = true
        web.settings.allowFileAccess = false
        web.settings.allowContentAccess = false
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.webChromeClient = object: WebChromeClient() {
            override fun onPermissionRequest(r: PermissionRequest) {
                val allow = r.resources.isNotEmpty() && r.resources.all {
                    (it == PermissionRequest.RESOURCE_AUDIO_CAPTURE && settings.microphone) ||
                    (it == PermissionRequest.RESOURCE_VIDEO_CAPTURE && settings.camera)
                }
                if (!closed && host.hasWindowFocus() && client.current() && CallNetwork.active == null &&
                    r.origin.toString().trimEnd('/') == origin && allow) r.grant(r.resources) else r.deny()
            }
        }
        web.webViewClient = object: WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true
            @Deprecated("Old WebView")
            override fun shouldOverrideUrlLoading(v: WebView, url: String) = true
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse {
                val file = assetsByUrl[r.url.toString()]
                if (closed || file == null || r.method != "GET")
                    return WebResourceResponse("text/plain","UTF-8",byteArrayOf().inputStream())
                val mime = when (file.substringAfterLast('.')) {
                    "js" -> "application/javascript"
                    "css" -> "text/css"
                    else -> "text/html"
                }
                return WebResourceResponse(mime,"UTF-8",host.assets.open(file))
            }
            override fun onPageFinished(v: WebView, url: String) {
                if (closed || url != "$origin/call.html") return
                val language = L10n.ui(host)
                val cfg = JSONObject().put("id",id).put("role",if(patient)"patient" else "peer")
                    .put("caller","patient").put("uiLanguage",language).put("language",language)
                    .put("camera",settings.camera).put("microphone",settings.microphone)
                    .put("transcription",false).put("name",L10n.uiText(host,"workspace.title"))
                v.evaluateJavascript("boot($cfg)",null)
            }
        }
        web.addJavascriptInterface(Bridge(),"NativeCall")
        host.setContentView(web)
        web.loadUrl("$origin/call.html")
    }

    private inner class Bridge {
        @JavascriptInterface fun ended() { host.runOnUiThread { if (!closed) end() } }
        @JavascriptInterface fun request(ticket: Int, action: String, raw: String) {
            if (closed || raw.length > 70000 || action !in setOf("poll","signal","ice","consent","end")) return
            if (action == "end") { ended(); return }
            runCatching { executor.execute {
                if (closed) return@execute
                val result = runCatching {
                    check(CallNetwork.active == null)
                    client.send(scope,action,JSONObject(raw).put("id",id).put("generation",generation))
                }
                host.runOnUiThread {
                    if (closed) return@runOnUiThread
                    val error = result.exceptionOrNull()
                    if (!client.current() || CallNetwork.active != null ||
                        error is com.rehab2.aac.LiveBackend.HttpFailure && error.code in listOf(401,403,409)) {
                        end()
                    } else if (error != null) web.evaluateJavascript("reply($ticket,null,true)",null)
                    else {
                        val quoted = JSONObject.quote(result.getOrThrow().toString())
                        web.evaluateJavascript("reply($ticket,JSON.parse($quoted),null)",null)
                    }
                }
            } }
        }
    }

    fun close() {
        if (closed) return
        closed = true
        executor.shutdownNow()
        web.removeJavascriptInterface("NativeCall")
        web.stopLoading()
        web.destroy()
        CallAudioSession.release(host,this)
    }
}
