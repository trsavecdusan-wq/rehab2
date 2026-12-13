package com.novarehab.ui850;

import android.app.Activity;
import android.os.Bundle;
import android.content.Context;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import org.json.JSONObject;

/** Isolated visual fixture: actual installed presentation, no INTERNET, camera or microphone permission. */
public class DesignPreviewActivity extends Activity {
    private WebView web;
    private Context app;
    private String language, state, kind;
    private void failure(Exception error) {
        JSONObject value=new JSONObject();
        try {value.put("error",error.getClass().getSimpleName());}catch(Exception ignored){}
        evidence(value);
    }
    private String text(JSONObject pack,String key)throws Exception {return pack.getString(key);}
    private void evidence(JSONObject value) {
        try(FileOutputStream out=new FileOutputStream(new File(getExternalFilesDir(null),"design-preview.json"))) {
            value.put("kind",kind).put("state",state).put("language",language);
            out.write(value.toString().getBytes("UTF-8"));
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    private String read(String path)throws Exception {
        try(InputStream in=app.getAssets().open(path);ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");
        }
    }
    private JSONObject viewBounds(android.view.View view)throws Exception {
        int[] location=new int[2];view.getLocationOnScreen(location);
        JSONObject value=new JSONObject().put("x",location[0]).put("y",location[1]).put("w",view.getWidth()).put("h",view.getHeight());
        if(view instanceof TextView){
            TextView label=(TextView)view;android.text.Layout layout=label.getLayout();boolean complete=layout!=null;
            if(layout!=null){
                complete=layout.getHeight()<=label.getHeight()-label.getCompoundPaddingTop()-label.getCompoundPaddingBottom();
                for(int line=0;line<layout.getLineCount();line++)complete &= layout.getEllipsisCount(line)==0 && layout.getLineWidth(line)<=label.getWidth()-label.getCompoundPaddingLeft()-label.getCompoundPaddingRight()+1;
            }
            value.put("text",label.getText()).put("enabled",label.isEnabled()).put("complete",complete);
        }
        return value;
    }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        kind=getIntent().getStringExtra("kind");state=getIntent().getStringExtra("state");language=getIntent().getStringExtra("language");
        try {
            if(!"com.novarehab.ui850".equals(getPackageName())||!("sl".equals(language)||"uk".equals(language)))throw new IllegalArgumentException("Fixture parameters");
            app=createPackageContext("com.rehab2",0);
            JSONObject pack=new JSONObject(read("localization/"+language+".json"));
            if("incoming".equals(kind)) {
                ClassLoader loader=new dalvik.system.PathClassLoader(getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClassLoader());
                Class<?> type=loader.loadClass("com.rehab2.ui.IncomingCallPanel");Object factory=type.getField("INSTANCE").get(null);
                String name="sl".equals(language)?"Dolgo preizkusno ime sogovornika za preverjanje prikaza":"Довге тестове ім’я співрозмовника для перевірки відображення";
                String key="ready".equals(state)?"call.incoming":"error".equals(state)?"call.checkConnection":"call.checkCall";
                Object panel=type.getMethod("create",Context.class,String.class,String.class,String.class,String.class).invoke(factory,this,
                    text(pack,key)+"\n"+name,text(pack,"call.peer"),text(pack,"call.accept"),text(pack,"call.decline"));
                Class<?> p=panel.getClass();Button accept=(Button)p.getMethod("getAccept").invoke(panel),decline=(Button)p.getMethod("getDecline").invoke(panel);
                accept.setEnabled("ready".equals(state));
                android.view.View.OnClickListener close=new android.view.View.OnClickListener(){public void onClick(android.view.View v){finish();}};
                accept.setOnClickListener(close);decline.setOnClickListener(close);
                final android.view.ViewGroup root=(android.view.ViewGroup)p.getMethod("getRoot").invoke(panel);
                final Button acceptView=accept,declineView=decline;
                root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener(){
                    public void onGlobalLayout(){try {
                        evidence(new JSONObject().put("ready",true).put("viewport",viewBounds(root))
                            .put("accept",viewBounds(acceptView)).put("decline",viewBounds(declineView))
                            .put("scroll",viewBounds(root.getChildAt(0))));
                    }catch(Exception e){failure(e);}}
                });
                setContentView(root);
            } else if("web".equals(kind)) {
                web=new WebView(this);web.getSettings().setJavaScriptEnabled(true);
                web.getSettings().setMediaPlaybackRequiresUserGesture(false);
                web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);
                web.getSettings().setTextZoom(Math.round(100*getResources().getConfiguration().fontScale));
                web.addJavascriptInterface(new Object(){@JavascriptInterface public void ended(){runOnUiThread(new Runnable(){public void run(){finish();}});}},"NativeCall");
                web.setWebViewClient(new WebViewClient(){
                    @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r) {
                        try {
                            String path=r.getUrl().getPath();
                            if(!r.getUrl().toString().startsWith("https://novarehab.invalid/")||!("/call.html".equals(path)||"/call.js".equals(path)||"/call-l10n.js".equals(path)))throw new IOException("Fixture origin only");
                            return new WebResourceResponse(path.endsWith(".js")?"application/javascript":"text/html","UTF-8",app.getAssets().open("calls"+path));
                        }catch(Exception e){return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}
                    }
                    @Override public void onPageFinished(WebView v,String url) {
                        if(!url.equals("https://novarehab.invalid/call.html"))return;
                        try {
                            String script=readFixtureScript();
                            v.evaluateJavascript(script,new ValueCallback<String>(){public void onReceiveValue(String result){
                                try {evidence(new JSONObject(new org.json.JSONTokener(result).nextValue().toString()));}
                                catch(Exception e){failure(e);}
                            }});
                        }catch(Exception e){throw new IllegalStateException(e);}
                    }
                });setContentView(web);web.loadUrl("https://novarehab.invalid/call.html");
            } else throw new IllegalArgumentException("Fixture kind");
        }catch(Exception e){evidence(new JSONObject());throw new IllegalStateException(e);}
    }
    private String readFixtureScript()throws Exception {
        // No boot(), API calls or real media acquisition. Only presentation state is exercised.
        JSONObject config=new JSONObject().put("uiLanguage",language).put("language",language).put("role","peer");
        String key="connected".equals(state)?"web.connected":"reconnecting".equals(state)?"web.reconnecting":"failed".equals(state)?"web.failed":"web.connecting";
        return "(()=>{cfg="+config+";applyLanguage(cfg.language);status("+JSONObject.quote(key)+",{attempt:2,maximum:3,code:'TEST_ONLY'});"+
            "$('remoteName').textContent='Test – dolg pogovor / довге тестове ім’я';"+
            "for(const [id,key] of [['language','web.changeLanguage'],['remote','web.peer'],['local','web.camera']])$(id).setAttribute('aria-label',t(key));"+
            ("connected".equals(state)?"$('portrait').hidden=true;for(const id of ['local','remote']){const c=document.createElement('canvas');c.width=600;c.height=400;const x=c.getContext('2d');x.fillStyle='#2671aa';x.fillRect(0,0,600,400);x.fillStyle='#e2b623';x.fillRect(300,0,300,200);x.fillStyle='#388457';x.fillRect(0,200,300,200);$(id).srcObject=c.captureStream(1);$(id).play();}$( 'aac').style.display='flex';$('label').textContent='HVALA ZA POMOČ / ДЯКУЮ ЗА ДОПОМОГУ';":"")+
            "const rect=id=>{const e=$(id),r=e.getBoundingClientRect();return {x:r.x,y:r.y,w:r.width,h:r.height,scroll:e.scrollHeight,client:e.clientHeight,text:e.textContent}};"+
            "return JSON.stringify({ready:true,viewport:{w:innerWidth,h:innerHeight},end:rect('end'),status:rect('status'),videos:rect('videos'),local:rect('local'),label:rect('label')});})()";
    }
    @Override public void onDestroy(){if(web!=null){web.destroy();web=null;}super.onDestroy();}
}
