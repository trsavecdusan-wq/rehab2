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
    private boolean syntheticSpeechFixture;
    private int checks;
    public void onCreate(Bundle args) { super.onCreate(args); baseline=args!=null&&args.containsKey("baseline"); staged=args!=null&&args.containsKey("staged"); recoveryAction=args==null?"":args.getString("recovery",""); speechAction=args==null?"":args.getString("speech",""); syntheticSpeechFixture=args!=null&&"synthetic".equals(args.getString("speechFixture")); start(); }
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
        if(speechAction.equals("localTts")){localTts(c,result);return;}
        if(speechAction.equals("playback")||speechAction.equals("race")){playback(c,result);return;}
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
    /** Real device engine through the public player in a separate UID, without API credentials
     * or patient data. A provider can have its own network access: this is not an offline test. */
    private void localTts(final Context base,Bundle result)throws Exception {
        final Context resources=base.createPackageContext("com.rehab2",0);
        final Context c=new android.content.ContextWrapper(base){
            public android.content.res.AssetManager getAssets(){return resources.getAssets();}
            public android.content.res.Resources getResources(){return resources.getResources();}
            public Context getApplicationContext(){return this;}
        };
        final Class<?> audio=loader.loadClass("com.rehab2.aac.AacAudioPlayer"),listener=loader.loadClass("com.rehab2.aac.AacAudioPlayer$SpeechListener");
        final Class<?> f1=loader.loadClass("kotlin.jvm.functions.Function1");
        final Object kotlinUnit=loader.loadClass("kotlin.Unit").getField("INSTANCE").get(null);
        final Object debug=Proxy.newProxyInstance(loader,new Class[]{f1},new InvocationHandler(){public Object invoke(Object p,Method m,Object[] a){return kotlinUnit;}});
        final Object[] player={null};final Throwable[] failure={null};
        runOnMainSync(new Runnable(){public void run(){try{player[0]=audio.getConstructor(Context.class,f1).newInstance(c,debug);}catch(Throwable e){failure[0]=e;}}});
        if(failure[0]!=null)throw new AssertionError(failure[0]);
        final Field ready=audio.getDeclaredField("isTtsReady"),failed=audio.getDeclaredField("isTtsFailed"),engineField=audio.getDeclaredField("textToSpeech");
        ready.setAccessible(true);failed.setAccessible(true);engineField.setAccessible(true);
        JSONArray samples=new JSONArray();
        try {
            long deadline=android.os.SystemClock.elapsedRealtime()+15000;
            while(!ready.getBoolean(player[0])&&!failed.getBoolean(player[0])&&android.os.SystemClock.elapsedRealtime()<deadline)Thread.sleep(50);
            android.speech.tts.TextToSpeech engine=(android.speech.tts.TextToSpeech)engineField.get(player[0]);
            result.putString("ttsInit",ready.getBoolean(player[0])?"READY":failed.getBoolean(player[0])?"FAILED":"TIMEOUT");
            if(!ready.getBoolean(player[0]))return;
            String owner=(String)call(call(unit("aac.AacPatientImages"),"store",c),"currentPatientId");
            for(final String language:new String[]{"sl","uk"}) {
                final int available=engine.isLanguageAvailable(java.util.Locale.forLanguageTag(language));
                for(final double speed:new double[]{.75,1,1.25}) {
                    check(Boolean.TRUE.equals(call(unit("aac.AacPatientVoiceSettings"),"saveSelection",c,owner,false,"echo",speed)),"Offline preference save");
                    final java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
                    final long[] times={0,0};final String[] state={"TIMEOUT"};final float[] actual={0,0};
                    Object events=Proxy.newProxyInstance(loader,new Class[]{listener},new InvocationHandler(){public Object invoke(Object p,Method m,Object[] a)throws Throwable{
                        if(m.getName().equals("beforeAudioPlayback")){call(a[0],"invoke",true);return null;}
                        if(m.getName().equals("handlesCommunicationAudio"))return false;
                        if(m.getName().equals("onSpeechStarted")){
                            times[0]=android.os.SystemClock.elapsedRealtime();
                            Field media=audio.getDeclaredField("mediaPlayer");media.setAccessible(true);
                            android.media.PlaybackParams params=((android.media.MediaPlayer)media.get(player[0])).getPlaybackParams();
                            actual[0]=params.getSpeed();actual[1]=params.getPitch();
                        }
                        if(m.getName().equals("onSpeechCompleted")){state[0]="COMPLETED";times[1]=android.os.SystemClock.elapsedRealtime();done.countDown();}
                        if(m.getName().equals("onSpeechError")){state[0]="UNAVAILABLE";done.countDown();}
                        return null;
                    }});
                    call(player[0],"setSpeechListener",events);
                    runOnMainSync(new Runnable(){public void run(){try{call(player[0],"speakText",language.equals("sl")?"Hvala. Lep dan.":"Дякую. Гарного дня.",language);}catch(Throwable e){failure[0]=e;done.countDown();}}});
                    check(done.await(45,java.util.concurrent.TimeUnit.SECONDS),"Local speech did not complete or report an error");
                    if(failure[0]!=null)throw new AssertionError(failure[0]);
                    JSONObject sample=new JSONObject().put("language",language).put("requestedSpeed",speed).put("languageAvailability",available).put("status",state[0]);
                    if(state[0].equals("COMPLETED")){
                        check(actual[0]==1f&&actual[1]==1f,"TTS speed applied twice at playback");
                        JSONObject diagnostic=new JSONObject((String)call(unit("aac.SpeechPlaybackDiagnostic"),"read",c));
                        check(diagnostic.getString("source").equals("android_tts")&&diagnostic.getString("language").equals(language),"Wrong speech source or language");
                        check(diagnostic.getDouble("encodedSpeed")==speed,"Wrong TTS encoded rate");
                        sample.put("playbackRate",actual[0]).put("pitch",actual[1]).put("elapsedMs",times[1]-times[0]);
                    }
                    samples.put(sample);
                }
            }
            result.putString("localTts",samples.toString());
            result.putString("listening","NOT_TESTED: engine callbacks and route only");
        } finally {runOnMainSync(new Runnable(){public void run(){try{call(player[0],"release");}catch(Exception ignored){}}});}
    }
    /** Real retained speech supplied as a COPY to this test UID. Uses production native player.
     * Measurements are MediaPlayer callbacks, not a microphone/acoustic measurement. */
    private void playback(final Context base,Bundle result)throws Exception {
        final Context resources=base.createPackageContext("com.rehab2",0);
        final Context c=new android.content.ContextWrapper(base){
            public android.content.res.AssetManager getAssets(){return resources.getAssets();}
            public android.content.res.Resources getResources(){return resources.getResources();}
            public Context getApplicationContext(){return this;}
        };
        // Create CI PCM inside this probe UID. Files pushed by root into Android 11
        // scoped external storage are not proof that the app UID can open them.
        check(!syntheticSpeechFixture||speechAction.equals("race"),"Synthetic fixture only for event-order tests");
        final File source=syntheticSpeechFixture?new File(base.getCacheDir(),"synthetic-gate.wav"):new File(base.getExternalFilesDir(null),"retained-speech.wav");
        if(syntheticSpeechFixture){
            java.nio.ByteBuffer wav=java.nio.ByteBuffer.allocate(16044).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            wav.put("RIFF".getBytes("US-ASCII")).putInt(16036).put("WAVEfmt ".getBytes("US-ASCII")).putInt(16);
            wav.putShort((short)1).putShort((short)1).putInt(8000).putInt(16000).putShort((short)2).putShort((short)16);
            wav.put("data".getBytes("US-ASCII")).putInt(16000); // Remaining zero bytes: one second of silence.
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(source)){out.write(wav.array());}
        }
        check(source.isFile(),"Supply a retained speech COPY in probe storage");
        final byte[] original=digest(source);
        android.media.MediaMetadataRetriever metadata=new android.media.MediaMetadataRetriever();
        final long duration;try{metadata.setDataSource(source.getPath());duration=Long.parseLong(metadata.extractMetadata(9));}finally{metadata.release();}
        check(duration>=500,"Speech fixture too short for event timing");
        final Class<?> audio=loader.loadClass("com.rehab2.aac.AacAudioPlayer"),listener=loader.loadClass("com.rehab2.aac.AacAudioPlayer$SpeechListener");
        final Class<?> f1=loader.loadClass("kotlin.jvm.functions.Function1");
        // Build a synthetic AAC selection with a retained recording. Use the PUBLIC selection
        // entry point, so preference resolution and fallback routing are also exercised.
        Class<?> itemClass=loader.loadClass("com.rehab2.aac.AacItem");
        Constructor<?> itemConstructor=null;
        for(Constructor<?> candidate:itemClass.getConstructors()) {
            Class<?>[] types=candidate.getParameterTypes();
            if(types.length>10&&!types[types.length-1].getName().contains("DefaultConstructorMarker")){itemConstructor=candidate;break;}
        }
        check(itemConstructor!=null,"AAC constructor missing");
        Class<?>[] types=itemConstructor.getParameterTypes();Object[] args=new Object[types.length];
        for(int i=0;i<types.length;i++) {
            if(types[i]==String.class)args[i]="";
            else if(types[i]==boolean.class)args[i]=false;
            else if(types[i]==int.class)args[i]=0;
            else if(java.util.Map.class.isAssignableFrom(types[i]))args[i]=java.util.Collections.emptyMap();
            else if(java.util.List.class.isAssignableFrom(types[i]))args[i]=java.util.Collections.emptyList();
            else if(types[i].isEnum())args[i]=types[i].getEnumConstants()[0];
        }
        args[0]="synthetic_retained_speech";args[1]="Hvala";args[3]=source.getPath();args[4]="speak";args[6]="Hvala";args[10]="Hvala";args[12]="sl";
        final Object item=itemConstructor.newInstance(args);
        final Object unit=loader.loadClass("kotlin.Unit").getField("INSTANCE").get(null);
        final Object debug=Proxy.newProxyInstance(loader,new Class[]{f1},new InvocationHandler(){public Object invoke(Object p,Method m,Object[] a){return unit;}});
        final Object[] player={null};final Throwable[] failure={null};
        runOnMainSync(new Runnable(){public void run(){try{player[0]=audio.getConstructor(Context.class,f1).newInstance(c,debug);}catch(Throwable e){failure[0]=e;}}});
        if(failure[0]!=null)throw new AssertionError(failure[0]);
        JSONArray measurements=new JSONArray();
        try {
            if(speechAction.equals("race")){
                playbackRace(c,player[0],item,listener,result);
                result.putString("fixture",syntheticSpeechFixture?"synthetic silence; no acoustic claim":"retained speech copy");
                check(java.util.Arrays.equals(original,digest(source)),"Retained source modified by cancellation");
                return;
            }
            final Object settings=unit("aac.AacPatientVoiceSettings");
            String owner=(String)call(call(unit("aac.AacPatientImages"),"store",c),"currentPatientId");
            for(final double rate:new double[]{.75,1,1.25})for(int repetition=0;repetition<3;repetition++) {
                check(Boolean.TRUE.equals(call(settings,"saveSelection",c,owner,false,"echo",rate)),"Probe rate save");
                final java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
                final long[] time={0,0};final float[] actual={0,0};final String[] error={null};
                Object events=Proxy.newProxyInstance(loader,new Class[]{listener},new InvocationHandler(){public Object invoke(Object p,Method m,Object[] a)throws Throwable{
                    String name=m.getName();
                    if(name.equals("beforeAudioPlayback")){call(a[0],"invoke",true);return null;}
                    if(name.equals("handlesCommunicationAudio"))return false;
                    if(name.equals("onSpeechStarted")){
                        time[0]=android.os.SystemClock.elapsedRealtime();
                        Field field=audio.getDeclaredField("mediaPlayer");field.setAccessible(true);
                        android.media.MediaPlayer nativePlayer=(android.media.MediaPlayer)field.get(player[0]);
                        actual[0]=nativePlayer.getPlaybackParams().getSpeed();actual[1]=nativePlayer.getPlaybackParams().getPitch();
                    }
                    if(name.equals("onSpeechCompleted")){time[1]=android.os.SystemClock.elapsedRealtime();done.countDown();}
                    if(name.equals("onSpeechError")){error[0]="production_player_error";done.countDown();}
                    return null;
                }});
                call(player[0],"setSpeechListener",events);
                runOnMainSync(new Runnable(){public void run(){try{
                    call(player[0],"playOrSpeak",item,"sl");
                }catch(Throwable e){failure[0]=e;done.countDown();}}});
                check(done.await(45,java.util.concurrent.TimeUnit.SECONDS),"Playback completion timeout");
                if(failure[0]!=null)throw new AssertionError(failure[0]);
                check(error[0]==null&&time[0]>0&&time[1]>time[0],"Actual playback failed");
                check(Math.abs(actual[0]-rate)<.01&&Math.abs(actual[1]-1)<.01,"Wrong native rate or pitch");
                long elapsed=time[1]-time[0];double expected=duration/rate;
                check(Math.abs(elapsed-expected)<Math.max(500,expected*.20),"Native duration inconsistent with single rate");
                measurements.put(new JSONObject().put("rate",rate).put("pitch",actual[1]).put("elapsedMs",elapsed).put("sourceDurationMs",duration));
            }
            check(java.util.Arrays.equals(original,digest(source)),"Retained source modified");
            result.putString("speech","PASS native retained-speech playback, 3 rates x 3 repetitions; source unchanged; subjective listening NOT_VERIFIED");
            result.putString("measurements",measurements.toString());
        } finally {runOnMainSync(new Runnable(){public void run(){try{call(player[0],"release");}catch(Exception ignored){}}});}
    }

    private void mainCall(final Object object,final String method,final Object...args)throws Exception {
        final Throwable[] error={null};
        runOnMainSync(new Runnable(){public void run(){try{call(object,method,args);}catch(Throwable e){error[0]=e;}}});
        if(error[0]!=null)throw new AssertionError(error[0]);
    }
    /** Deterministic delayed acknowledgements around the real native audio player. */
    private void playbackRace(final Context c,final Object player,final Object item,Class<?> listener,Bundle result)throws Exception {
        final java.util.concurrent.BlockingQueue<Object> gates=new java.util.concurrent.LinkedBlockingQueue<>();
        final java.util.concurrent.atomic.AtomicInteger starts=new java.util.concurrent.atomic.AtomicInteger(),errors=new java.util.concurrent.atomic.AtomicInteger(),completed=new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
        final Class<?> audio=player.getClass();
        final Field media=audio.getDeclaredField("mediaPlayer");media.setAccessible(true);
        final Object settings=unit("aac.AacPatientVoiceSettings");
        String owner=(String)call(call(unit("aac.AacPatientImages"),"store",c),"currentPatientId");
        check(Boolean.TRUE.equals(call(settings,"saveSelection",c,owner,false,"echo",1.0)),"Race initial selection");
        Object events=Proxy.newProxyInstance(loader,new Class[]{listener},new InvocationHandler(){public Object invoke(Object p,Method m,Object[] a)throws Throwable{
            if(m.getName().equals("beforeAudioPlayback")){gates.add(a[0]);return null;}
            if(m.getName().equals("handlesCommunicationAudio"))return false;
            if(m.getName().equals("onSpeechStarted"))starts.incrementAndGet();
            if(m.getName().equals("onSpeechError"))errors.incrementAndGet();
            if(m.getName().equals("onSpeechCompleted")){completed.incrementAndGet();done.countDown();}
            return null;
        }});
        mainCall(player,"setSpeechListener",events);
        mainCall(player,"playOrSpeak",item,"sl");Object old=gates.poll(15,java.util.concurrent.TimeUnit.SECONDS);check(old!=null,"First gate missing");
        check(starts.get()==0,"Started before gate acknowledgement");
        mainCall(player,"playOrSpeak",item,"sl");Object current=gates.poll(15,java.util.concurrent.TimeUnit.SECONDS);check(current!=null,"Replacement gate missing");
        mainCall(old,"invoke",true);check(starts.get()==0,"Superseded acknowledgement started stale speech");
        mainCall(current,"invoke",true);mainCall(current,"invoke",true);check(starts.get()==1,"Duplicate acknowledgement replayed speech");
        long stopStart=android.os.SystemClock.elapsedRealtime();mainCall(player,"stopCurrentSpeech");long stopMs=android.os.SystemClock.elapsedRealtime()-stopStart;
        check(media.get(player)==null,"Stop retained a native player");
        mainCall(current,"invoke",true);check(starts.get()==1,"Old acknowledgement revived stopped player");
        mainCall(player,"playOrSpeak",item,"sl");Object denied=gates.poll(15,java.util.concurrent.TimeUnit.SECONDS);check(denied!=null,"Denied gate missing");
        mainCall(denied,"invoke",false);check(errors.get()==1&&starts.get()==1&&media.get(player)==null,"Denied acknowledgement did not release safely");
        mainCall(player,"playOrSpeak",item,"sl");Object valid=gates.poll(15,java.util.concurrent.TimeUnit.SECONDS);check(valid!=null,"Recovery gate missing");
        mainCall(valid,"invoke",true);check(done.await(10,java.util.concurrent.TimeUnit.SECONDS),"Playback after denial did not complete");
        check(starts.get()==2&&completed.get()==1&&errors.get()==1,"Cancelled/denied playback generated late events");
        mainCall(player,"playOrSpeak",item,"sl");Object stalePreference=gates.poll(15,java.util.concurrent.TimeUnit.SECONDS);check(stalePreference!=null,"Preference gate missing");
        check(Boolean.TRUE.equals(call(settings,"saveSelection",c,owner,false,"echo",1.25)),"Race preference update");
        mainCall(stalePreference,"invoke",true);check(starts.get()==2&&media.get(player)==null,"Stale preference started speech");
        result.putString("speechRace","PASS delayed/superseded/duplicate/denied/stop/preference-change acknowledgements; recovery completes once");
        result.putLong("nativeStopCallbackMs",stopMs);
        result.putString("scope","Isolated real native player; not a WebRTC microphone, acoustic echo, touch-latency or subjective listening test");
    }
}
