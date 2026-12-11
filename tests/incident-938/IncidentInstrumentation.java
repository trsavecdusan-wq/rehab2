package com.rehab2.incidentprobe;

import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import java.io.File;
import java.lang.reflect.*;
import org.json.*;

/** Execute installed production code with synthetic data in the probe's separate UID.
 * Does not read/write the patient's private storage or require a debug production APK.
 */
public class IncidentInstrumentation extends Instrumentation {
    private ClassLoader loader;
    private boolean baseline;
    private boolean staged;
    private String recoveryAction="";
    private String speechAction="";
    private int checks;
    public void onCreate(Bundle args) { super.onCreate(args); baseline=args!=null&&args.containsKey("baseline"); staged=args!=null&&args.containsKey("staged"); recoveryAction=args==null?"":args.getString("recovery",""); speechAction=args==null?"":args.getString("speech",""); start(); }
    private void check(boolean value,String label) { checks++;if(!value)throw new AssertionError(label); }
    private Object unit(String name)throws Exception{return loader.loadClass("com.rehab2."+name).getField("INSTANCE").get(null);}
    private Object call(Object o,String name,Object...args)throws Exception {
        for(Method m:o.getClass().getMethods())if(m.getName().equals(name)&&m.getParameterTypes().length==args.length){
            try{return m.invoke(o,args);}catch(IllegalArgumentException ignored){}catch(InvocationTargetException e){Throwable x=e.getCause();if(x instanceof Exception)throw (Exception)x;throw e;}
        }throw new NoSuchMethodException(name);
    }
    private void write(File f,String s)throws Exception{f.getParentFile().mkdirs();try(java.io.FileOutputStream out=new java.io.FileOutputStream(f)){out.write(s.getBytes("UTF-8"));}}
    private String read(File f)throws Exception{try(java.io.FileInputStream in=new java.io.FileInputStream(f);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
    private byte[] digest(File f)throws Exception{java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256");try(java.io.FileInputStream in=new java.io.FileInputStream(f)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}return d.digest();}
    public void onStart(){Bundle result=new Bundle();try{
        final Context c=getContext();check(c.getPackageName().equals("com.rehab2.incidentprobe"),"Synthetic UID required");
        String apk=c.getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir;
        if(staged){
            File source=new File(c.getExternalFilesDir(null),"candidate.apk");
            File executable=new File(c.getCodeCacheDir(),"candidate.apk");
            // Android 14+ requires dynamic code to be read-only BEFORE writing.
            if(executable.exists())check(java.util.Arrays.equals(digest(source),digest(executable)),"Staged candidate changed; use fresh synthetic probe state");
            else try(java.io.FileInputStream in=new java.io.FileInputStream(source);java.io.FileOutputStream out=new java.io.FileOutputStream(executable)){
                check(executable.setReadOnly(),"Read-only test code");byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
            }
            apk=executable.getPath();
        }
        loader=new dalvik.system.PathClassLoader(apk,getClass().getClassLoader());
        if(!speechAction.isEmpty()) { speech(c,result);finish(-1,result);return; }
        if(!recoveryAction.isEmpty()) {
            final Object recovery=unit("recovery.StartupRecovery");
            if(recoveryAction.equals("crash")) {
                call(recovery,"install",c);call(recovery,"begin","communicator");
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable(){public void run(){throw new IllegalStateException("synthetic-secret-never-export");}});
                Thread.sleep(8000);throw new AssertionError("Expected isolated probe crash did not occur");
            }
            result.putString("recovery",String.valueOf(call(recovery,"diagnostic",c)));
            result.putString("needed",String.valueOf(call(recovery,"needed",c)));
            finish(-1,result);return;
        }
        File config=new File(c.getNoBackupFilesDir(),"live-backend.json");
        check(!config.exists(),"Use a fresh probe install or clear ONLY probe data");
        Object worker=loader.loadClass("com.rehab2.calls.CallPushWork").getField("Companion").get(null);
        if(baseline){
            try{call(worker,"history",c);throw new AssertionError("Expected baseline failure absent");}
            catch(Exception e){check(e.getClass().getName().equals("com.rehab2.settings.L10n$Failure"),"Unexpected baseline exception type");check("screen.monitor.caa114206cf8".equals(e.getMessage()),"Unexpected baseline failure code");}
            result.putString("baseline","REPRODUCED: missing backend -> CallPushWork.history throws");finish(-1,result);return;
        }
        Object access=unit("calls.CallBackendAccess"),backend=unit("aac.LiveBackend"),store=unit("calls.CallContactStore");
        check(Boolean.FALSE.equals(call(access,"ready",c)),"Missing backend must be unavailable");
        for(int i=0;i<5;i++) {call(worker,"history",c);for(String action:new String[]{"history","register","decline"})call(worker,"schedule",c,action,"");checks++;}
        check(!config.exists(),"Read probe created configuration");
        for(String invalid:new String[]{"{broken", "{\"url\":\"https://example.invalid\",\"iv\":\"bad\",\"token\":\"bad\"}"}){
            write(config,invalid);check(Boolean.FALSE.equals(call(access,"ready",c)),"Malformed backend must be unavailable");call(worker,"history",c);check(read(config).equals(invalid),"Damaged configuration overwritten");
        }
        String owner=(String)call(store,"patient",c);
        call(backend,"save",c,"https://example.invalid","0123456789012345678901234567890123456789");
        String binding=(String)call(access,"binding",c);check(binding!=null&&binding.length()==64,"Configured binding absent");
        check(binding.equals(call(access,"binding",c)),"Unstable binding");
        Class<?> contact=loader.loadClass("com.rehab2.calls.CallContactStore$Contact");
        Constructor<?> ctor=contact.getConstructor(String.class,String.class,String.class,boolean.class,boolean.class,boolean.class,String.class,String.class,String.class);
        Object first=ctor.newInstance("test_first","Synthetic A","friends",false,false,true,"+386 (31) 123-456","","sl");
        Object second=ctor.newInstance("test_second","Synthetic B","family",true,false,true,"00380 50 123 4567","","uk");
        check(Boolean.TRUE.equals(call(store,"save",c,owner,first)),"First contact");
        check(Boolean.TRUE.equals(call(store,"save",c,owner,second)),"Second contact");
        check(((java.util.List<?>)call(store,"contacts",c,owner)).size()==2,"Two contacts survive read");
        check(Boolean.FALSE.equals(call(store,"save",c,"wrong-profile",second)),"Cross-profile write");
        check(Boolean.TRUE.equals(call(store,"save",c,owner,first)),"Update existing");
        check(((java.util.List<?>)call(store,"contacts",c,owner)).size()==2,"Update duplicated identity");
        android.content.SharedPreferences prefs=c.getSharedPreferences("aac_calls_v1_"+owner,0);
        String original=prefs.getString("contacts","");
        for(String invalid:new String[]{"{broken", "[{}]", "[1]", "[{\"iconId\":\"bad\",\"name\":\"A\",\"outgoing\":\"true\"}]", "[{\"iconId\":\"same\",\"name\":\"A\",\"outgoing\":true},{\"iconId\":\"same\",\"name\":\"B\"}]"}){
            prefs.edit().putString("contacts",invalid).commit();
            check(((java.util.List<?>)call(store,"contacts",c,owner)).isEmpty(),"Corruption authorized a contact");
            check(Boolean.FALSE.equals(call(store,"save",c,owner,first)),"Corruption silently overwritten");
            check(invalid.equals(prefs.getString("contacts",null)),"Original corruption not preserved");
        }
        prefs.edit().putString("contacts",original).commit();
        Object bad=ctor.newInstance("bad","Synthetic","friends",false,false,true,"not a phone","","sl");
        try{call(store,"save",c,owner,bad);throw new AssertionError("Invalid phone accepted");}catch(IllegalArgumentException expected){checks++;}
        check(original.equals(prefs.getString("contacts",null)),"Validation changed existing data");
        result.putString("result","PASS "+checks+" isolated production-code checks; patient storage untouched");finish(-1,result);
    }catch(Throwable e){result.putString("failure",e.getClass().getName()+": "+e.getMessage());finish(1,result);}}

    private byte[] wav() {
        java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(44+16000).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{82,73,70,70}).putInt(36+16000).put(new byte[]{87,65,86,69,102,109,116,32}).putInt(16);
        b.putShort((short)1).putShort((short)1).putInt(8000).putInt(16000).putShort((short)2).putShort((short)16);
        b.put(new byte[]{100,97,116,97}).putInt(16000);
        for(int i=0;i<8000;i++)b.putShort((short)(1500*Math.sin(i*2*Math.PI*220/8000)));
        return b.array(); // Codec fixture only; not a voice, accent or perceived loudness test.
    }
    private void speech(Context c,Bundle result)throws Exception {
        Object preferences=unit("aac.AacPatientVoiceSettings");
        Object images=call(unit("aac.AacPatientImages"),"store",c);
        String owner=(String)call(images,"currentPatientId");
        if(speechAction.equals("inspect")) {
            check("echo".equals(call(preferences,"voice",c,false)),"Voice survives process restart");
            check(Double.valueOf(.75).equals(call(preferences,"speed",c)),"Rate survives process restart");
            result.putString("speech","PASS persisted patient selection; no credential required");return;
        }
        String token=(String)call(preferences,"selectionToken",c);
        check(Boolean.TRUE.equals(call(preferences,"saveSelection",c,owner,false,"echo",.75)),"Offline preference save");
        check("echo".equals(call(preferences,"voice",c,false)),"Patient selected voice");
        check(Double.valueOf(.75).equals(call(preferences,"speed",c)),"Patient selected rate");
        check(!token.equals(call(preferences,"selectionToken",c)),"Preference invalidates pending result");
        check(Boolean.TRUE.equals(call(preferences,"saveSelection",c,owner,true,"marin",1.25)),"Separate guide voice");
        check("echo".equals(call(preferences,"voice",c,false)),"Guide save retains patient voice");
        check("marin".equals(call(preferences,"voice",c,true)),"Guide selected voice");
        check(Double.valueOf(1.25).equals(call(preferences,"speed",c)),"Shared patient/guide rate");
        token=(String)call(preferences,"selectionToken",c);
        check(Boolean.FALSE.equals(call(preferences,"saveSelection",c,"other-owner",false,"coral",1.0)),"Cross-profile save denied");
        check(token.equals(call(preferences,"selectionToken",c)),"Denied save retains exact preference");
        try{call(preferences,"saveSelection",c,owner,false,"echo",Double.NaN);throw new AssertionError("NaN accepted");}catch(IllegalArgumentException expected){checks++;}
        call(preferences,"saveSelection",c,owner,false,"echo",.75);
        token=(String)call(preferences,"selectionToken",c);
        call(preferences,"saveSelection",c,owner,false,"marin",1.0);
        call(preferences,"saveSelection",c,owner,false,"echo",.75);
        check(!token.equals(call(preferences,"selectionToken",c)),"A-B-A cannot revive a stale result");
        Object config=call(preferences,"configuration",c,false);
        check("echo".equals(call(config,"normalizedVoiceId")),"Common generation voice");
        check(Double.valueOf(.75).equals(call(config,"normalizedSpeed")),"Common generation rate");
        check(!new File(c.getFilesDir(),"NovaRehab2/aac/config/speech_api.json").exists(),"Preference save wrote service credential file");
        Class<?> cacheClass=loader.loadClass("com.rehab2.aac.AacSpeechCache"),api=loader.loadClass("com.rehab2.aac.AacSpeechApiClient"),f0=loader.loadClass("kotlin.jvm.functions.Function0");
        Object cache=cacheClass.getConstructor(Context.class).newInstance(c);
        final java.util.List<String> requests=new java.util.ArrayList<>();
        final boolean[] available={true};
        Object client=Proxy.newProxyInstance(loader,new Class[]{api},new InvocationHandler(){public Object invoke(Object proxy,Method method,Object[] args){
            if(method.getName().equals("generateSpeech")){requests.add(args[1]+":"+args[2]+":"+args[3]);return available[0]?wav():null;}return null;
        }});
        Object voiceProvider=Proxy.newProxyInstance(loader,new Class[]{f0},new InvocationHandler(){public Object invoke(Object proxy,Method method,Object[] args){return "echo";}});
        Object speedProvider=Proxy.newProxyInstance(loader,new Class[]{f0},new InvocationHandler(){public Object invoke(Object proxy,Method method,Object[] args){return .75;}});
        Object coordinator=loader.loadClass("com.rehab2.aac.AacSpeechCoordinator").getConstructor(cacheClass,api,f0,f0).newInstance(cache,client,voiceProvider,speedProvider);
        java.util.Set<String> paths=new java.util.HashSet<>();
        for(String lang:new String[]{"sl","uk"})for(String voice:new String[]{"echo","marin"})for(double speed:new double[]{.75,1,1.25}) {
            File file=(File)call(coordinator,"getOrGenerateSpeechFile","Synthetic cache identity sentence",lang,voice,speed,false);
            check(file!=null&&file.length()>44,"Validated generated recording");
            check(paths.add(file.getPath()),"Voice/rate/language cache collision");
            check(requests.get(requests.size()-1).equals(lang+":"+voice+":"+speed),"Wrong effective request parameters");
            int before=requests.size();
            check(file.equals(call(coordinator,"getOrGenerateSpeechFile","Synthetic cache identity sentence",lang,voice,speed,false)),"Cache lookup differs");
            check(requests.size()==before,"Exact cache unnecessarily regenerated");
        }
        available[0]=false;
        Method legacyPath=cacheClass.getDeclaredMethod("getGeneratedSpeechCacheFile",String.class,String.class,String.class,double.class,boolean.class,boolean.class);legacyPath.setAccessible(true);
        File legacy=(File)legacyPath.invoke(cache,"Synthetic legacy sentence","sl","echo",.75,false,true);
        write(legacy,"original unverified fixture");
        check(call(coordinator,"getOrGenerateSpeechFile","Synthetic legacy sentence","sl","echo",.75,false)==null,"Strict generation mislabeled legacy as verified");
        check(legacy.equals(call(coordinator,"getOrGenerateSpeechFile","Synthetic legacy sentence","sl","echo",.75,true)),"Explicit legacy fallback lost");
        check(read(legacy).equals("original unverified fixture"),"Legacy source overwritten");
        result.putString("speech","PASS "+checks+" isolated preference/cache/request checks; generated fixture is NOT audible speech evidence");
    }
}
