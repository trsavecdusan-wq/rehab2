package com.novarehab.media872probe;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
import java.io.*;
public class Probe extends Activity {
 WebView web;
 public void onCreate(Bundle b){super.onCreate(b);web=new WebView(this);setContentView(web);
  web.getSettings().setJavaScriptEnabled(true);web.getSettings().setMediaPlaybackRequiresUserGesture(false);
  web.addJavascriptInterface(new Result(),"ProbeResult");
  web.setWebChromeClient(new WebChromeClient(){public void onPermissionRequest(PermissionRequest p){p.grant(p.getResources());}});
  web.setWebViewClient(new WebViewClient(){public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
   String html="<video id='v' autoplay muted playsinline></video><p id='s'>Starting local-only camera/microphone test</p><script>navigator.mediaDevices.getUserMedia({audio:{echoCancellation:true,noiseSuppression:true},video:{facingMode:'user',width:{ideal:480},height:{ideal:360}}}).then(s=>{v.srcObject=s;ProbeResult.done(JSON.stringify({ok:true,audio:s.getAudioTracks().length,video:s.getVideoTracks().length}));setTimeout(()=>{s.getTracks().forEach(t=>t.stop());v.srcObject=null;},3000);}).catch(e=>ProbeResult.done(JSON.stringify({ok:false,name:e.name,message:e.message})));</script>";
   return new WebResourceResponse("text/html","UTF-8",new ByteArrayInputStream(html.getBytes()));
  }});web.loadUrl("https://novarehab.invalid/probe.html");
 }
 public class Result {@JavascriptInterface public void done(String text){try{FileOutputStream o=new FileOutputStream(new File(getExternalFilesDir(null),"result.json"));o.write(text.getBytes("UTF-8"));o.close();}catch(Exception e){throw new RuntimeException(e);}}}
 protected void onDestroy(){web.destroy();super.onDestroy();}
}
