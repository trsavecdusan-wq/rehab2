package com.novarehab.ui850;

import android.content.*;
import android.content.pm.*;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** Read-only production package inspection, synthetic isolated download directory; never installs. */
public final class OtaAndroidTest {
    static int checks;
    static void check(boolean b)throws Exception {checks++;if(!b)throw new Exception("OTA check "+checks);}
    interface Action {void run()throws Exception;}
    static void reject(Action a)throws Exception {try{a.run();}catch(InvocationTargetException e){if(e.getCause() instanceof IllegalArgumentException || e.getCause() instanceof IllegalStateException){checks++;return;}throw e;}throw new Exception("Expected OTA refusal");}
    public static String run(Context owner)throws Exception {
        return run(owner,null);
    }
    public static String run(Context owner,String candidateHash)throws Exception {
        File stage=new File(owner.getCacheDir(),"ota-candidate-"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("OTA test stage");
        try {
            ClassLoader loader=candidateHash==null?new dalvik.system.PathClassLoader(owner.getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,OtaAndroidTest.class.getClassLoader()):VerifiedCandidate.load(owner,candidateHash,stage);
            return execute(owner,loader);
        } finally {S0AndroidTest.cleanup(stage);}
    }
    private static String execute(Context owner,ClassLoader loader)throws Exception {
        checks=0;
        Context rehab=owner.createPackageContext("com.rehab2",0);
        File apk=new File(owner.getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir);
        Class<?> trust=loader.loadClass("com.rehab2.update.ApkTrust"),expected=loader.loadClass("com.rehab2.update.ApkTrust$Expected");
        Object api=trust.getField("INSTANCE").get(null);
        Method signers=trust.getDeclaredMethod("signatures",PackageInfo.class);signers.setAccessible(true);
        PackageInfo absent=new PackageInfo();check(((Set<?>)signers.invoke(api,absent)).isEmpty());
        PackageInfo legacy=owner.getPackageManager().getPackageInfo("com.rehab2",PackageManager.GET_SIGNATURES);
        legacy.signingInfo=null;check(!((Set<?>)signers.invoke(api,legacy)).isEmpty());
        Method verify=trust.getMethod("verify",Context.class,File.class,expected,boolean.class);
        String hash=(String)trust.getMethod("sha256",File.class).invoke(api,apk);
        PackageInfo info=owner.getPackageManager().getPackageInfo("com.rehab2",0);
        long version=android.os.Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
        Constructor<?> ex=expected.getConstructor(String.class,long.class,String.class,boolean.class);
        Object valid=ex.newInstance(info.versionName,version,hash,false);
        check(verify.invoke(api,rehab,apk,valid,false)!=null);
        reject(new Action(){public void run()throws Exception {verify.invoke(api,rehab,apk,valid,true);}}); // Same version isn't a newer download.
        reject(new Action(){public void run()throws Exception {verify.invoke(api,rehab,apk,ex.newInstance(info.versionName,version,new String(new char[64]).replace('\0','0'),false),false);}});
        reject(new Action(){public void run()throws Exception {verify.invoke(api,rehab,apk,ex.newInstance("wrong",version,hash,false),false);}});
        reject(new Action(){public void run()throws Exception {verify.invoke(api,rehab,apk,ex.newInstance(info.versionName,version+2,hash,false),false);}});
        reject(new Action(){public void run()throws Exception {verify.invoke(api,rehab,apk,ex.newInstance(info.versionName,version,hash,true),false);}});
        reject(new Action(){public void run()throws Exception {verify.invoke(api,rehab,new File(owner.getApplicationInfo().sourceDir),null,false);}});
        Class<?> client=loader.loadClass("com.rehab2.update.GitHubUpdateClient");Object updater=client.getConstructor().newInstance();
        Method select=client.getDeclaredMethod("findLatestStableRelease",JSONArray.class);select.setAccessible(true);
        JSONArray releases=new JSONArray("[{\"tag_name\":\"v1.2.938\",\"prerelease\":true,\"body\":\"VERSION_CODE=11126\"},{\"tag_name\":\"v1.2.852\",\"body\":\"VERSION_CODE=11040\"},{\"tag_name\":\"v1.2.999\",\"body\":\"VERSION_CODE=11199\"}]");
        Object selected=select.invoke(updater,releases);Method tag=selected.getClass().getDeclaredMethod("getSelectedTagName");tag.setAccessible(true);
        check("v1.2.852".equals(tag.invoke(selected)));
        // Test actual private redirect implementation. HTTP is refused before a socket is opened.
        Class<?> manager=loader.loadClass("com.rehab2.update.ApkDownloadManager"),fn=loader.loadClass("kotlin.jvm.functions.Function1");
        Object progress=java.lang.reflect.Proxy.newProxyInstance(loader,new Class[]{fn},new InvocationHandler(){public Object invoke(Object proxy,Method method,Object[] args){return null;}});
        Object downloader=manager.getConstructor(Context.class).newInstance(rehab);
        Method connect=manager.getDeclaredMethod("openConnectionFollowingRedirects",String.class,fn);connect.setAccessible(true);
        reject(new Action(){public void run()throws Exception {connect.invoke(downloader,"http://127.0.0.1/not-opened",progress);}});
        reject(new Action(){public void run()throws Exception {connect.invoke(downloader,"https://user:password@example.invalid/not-opened",progress);}});
        final int[] requests={0};final boolean[] downgrade={true};
        URL.setURLStreamHandlerFactory(new URLStreamHandlerFactory(){public URLStreamHandler createURLStreamHandler(String protocol){return "https".equals(protocol)?new URLStreamHandler(){
            protected URLConnection openConnection(URL u)throws IOException {
                if(!u.getHost().equals("s0.invalid"))throw new IOException("No external network in test");
                requests[0]++;
                return new HttpURLConnection(u){
                    public void connect(){} public void disconnect(){} public boolean usingProxy(){return false;}
                    public int getResponseCode(){return downgrade[0]?302:200;}
                    public String getHeaderField(String name){return "Location".equals(name)?"http://s0.invalid/refused":null;}
                    public InputStream getInputStream(){return new ByteArrayInputStream(new byte[]{1,2,3});}
                };
            }
        }:null;}});
        reject(new Action(){public void run()throws Exception {connect.invoke(downloader,"https://s0.invalid/start",progress);}});check(requests[0]==1);
        File synthetic=new File(owner.getCacheDir(),"ota-synthetic-"+UUID.randomUUID());check(synthetic.mkdir());
        try {
            File foreign=new File(synthetic,"foreign.apk");
            try(InputStream input=owner.getAssets().open("foreign-signer.apk");FileOutputStream output=new FileOutputStream(foreign)){
                byte[] buffer=new byte[8192];int n;while((n=input.read(buffer))!=-1)output.write(buffer,0,n);
            }
            try {verify.invoke(api,rehab,foreign,null,false);throw new Exception("Foreign signer accepted");}
            catch(InvocationTargetException error){check("APK_CERTIFICATE".equals(error.getCause().getMessage()));}
            File staged=new File(synthetic,"verified.pending");
            try(InputStream input=new FileInputStream(apk);FileOutputStream output=new FileOutputStream(staged)){
                byte[] buffer=new byte[65536];int n;while((n=input.read(buffer))!=-1)output.write(buffer,0,n);output.getFD().sync();
            }
            check(verify.invoke(api,rehab,staged,valid,false)!=null);check(staged.delete());
            Context isolated=new ContextWrapper(rehab){@Override public File getFilesDir(){return synthetic;}};
            File updates=new File(synthetic,"updates");check(updates.mkdir());File previous=new File(updates,"rehab-release.apk");
            byte[] keep="synthetic previous download".getBytes("UTF-8");try(FileOutputStream output=new FileOutputStream(previous)){output.write(keep);}
            downgrade[0]=false;
            JSONObject release=new JSONObject().put("tag_name","v"+info.versionName).put("body","VERSION_CODE="+(version+2)+"\nVERSION_NAME="+info.versionName)
                .put("assets",new JSONArray().put(new JSONObject().put("name","rehab-release.apk").put("digest","sha256:"+hash).put("browser_download_url","https://s0.invalid/invalid-apk")));
            Method parse=client.getDeclaredMethod("releaseInfoFromJson",JSONObject.class,int.class);parse.setAccessible(true);Object metadata=parse.invoke(updater,release,1);
            Class<?> releaseType=loader.loadClass("com.rehab2.update.GitHubUpdateClient$ReleaseInfo");
            Object result=manager.getMethod("downloadLatestApk",releaseType,fn).invoke(manager.getConstructor(Context.class).newInstance(isolated),metadata,progress);
            check(!(Boolean)result.getClass().getMethod("getSuccess").invoke(result));
            check(Arrays.equals(S0AndroidTest.read(previous),keep));check(updates.list().length==1);
        } finally {S0AndroidTest.cleanup(synthetic);}
        return "PASS "+checks+" OTA checks: installed signature/hash metadata, mismatch refusals, parity, withdrawn prerelease exclusion, HTTPS downgrade refusal, failed download preserves previous bytes; no installer opened, simulated HTTPS transport";
    }
}
