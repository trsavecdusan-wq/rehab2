package com.rehab2.rehabilitation

import android.app.Activity
import android.webkit.*
import com.rehab2.settings.L10n
import org.json.JSONObject

/** Only local assets can report bounded results or save a profile-local card position. */
class SoloPlayView(a:Activity, saved:String, levels:JSONObject, private val permitted:()->Boolean, private val record:(String)->Unit, private val savePosition:(String)->Unit) {
    val view=WebView(a)
    private val origin="https://novarehab.invalid/"
    @Volatile private var closed=false
    private val files=setOf("solo.html","play.css","play-engine.js","play-ui.js","call-l10n.js")
    init {
        view.settings.apply{
            javaScriptEnabled=true;allowFileAccess=false;allowContentAccess=false
            mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        view.addJavascriptInterface(this,"SoloGame")
        view.webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest)=true
            override fun shouldInterceptRequest(v:WebView,r:WebResourceRequest):WebResourceResponse {
                val path=r.url.toString().removePrefix(origin)
                if(!closed&&r.url.toString()==origin+path&&path in files){
                    val mime=when(path.substringAfterLast('.')){"js"->"application/javascript";"css"->"text/css";else->"text/html"}
                    return WebResourceResponse(mime,"UTF-8",a.assets.open("calls/"+path))
                }
                return WebResourceResponse("text/plain","UTF-8",java.io.ByteArrayInputStream(byteArrayOf()))
            }
            override fun onPageFinished(v:WebView,url:String){
                if(!closed&&url==origin+"solo.html")v.evaluateJavascript("RehabPlay.init("+JSONObject.quote(L10n.ui(a))+","+JSONObject.quote(saved)+","+levels+")",null)
            }
        }
        view.loadUrl(origin+"solo.html")
    }
    @JavascriptInterface fun mayAdapt()=!closed && permitted()
    @JavascriptInterface fun practice(raw:String){
        if(!closed&&raw.length<=512)view.post{if(!closed)record(raw)}
    }
    @JavascriptInterface fun save(raw:String){
        if(!closed&&raw.length<=4096&&(raw=="null"||runCatching{JSONObject(raw).optString("kind") in setOf("durak","easy")}.getOrDefault(false)))
            view.post{if(!closed)savePosition(raw)}
    }
    fun close(){closed=true;view.removeJavascriptInterface("SoloGame");(view.parent as? android.view.ViewGroup)?.removeView(view);view.destroy()}
}
