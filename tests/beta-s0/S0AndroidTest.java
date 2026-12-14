package com.novarehab.ui850;

import android.content.*;
import android.content.res.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;

/** Installed app code, synthetic inspector-owned directories only. No real patient or PIN. */
public final class S0AndroidTest {
    static int checks;
    static void check(boolean value)throws Exception {checks++;if(!value)throw new Exception("S0 check "+checks);}
    static void write(File f,String value)throws Exception{f.getParentFile().mkdirs();try(FileOutputStream s=new FileOutputStream(f)){s.write(value.getBytes("UTF-8"));s.getFD().sync();}}
    static byte[] read(File f)throws Exception{try(InputStream s=new FileInputStream(f);ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=s.read(b))!=-1)o.write(b,0,n);return o.toByteArray();}}
    static void cleanup(File f){if(f.isDirectory()){File[] list=f.listFiles();if(list!=null)for(File c:list)cleanup(c);}f.delete();}
    public static String run(Context owner)throws Exception {
        checks=0;final File sandbox=new File(owner.getCacheDir(),"beta-s0-"+UUID.randomUUID());check(sandbox.mkdirs());
        final File external=new File(sandbox,"external"),privateFiles=new File(sandbox,"private");check(external.mkdir());check(privateFiles.mkdir());
        final Context appResources=owner.createPackageContext("com.rehab2",0);
        final String prefix="beta_s0_"+UUID.randomUUID()+"_";final Set<String> preferences=new HashSet<>();
        Context isolated=new ContextWrapper(owner){
            @Override public Context getApplicationContext(){return this;}
            @Override public File getExternalFilesDir(String ignored){return external;}
            @Override public File getNoBackupFilesDir(){return privateFiles;}
            @Override public File getFilesDir(){return privateFiles;}
            @Override public File getCacheDir(){return sandbox;}
            @Override public AssetManager getAssets(){return appResources.getAssets();}
            @Override public Resources getResources(){return appResources.getResources();}
            @Override public SharedPreferences getSharedPreferences(String name,int mode){preferences.add(prefix+name);return super.getSharedPreferences(prefix+name,mode);}
        };
        try {
            ClassLoader loader=new dalvik.system.PathClassLoader(owner.getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,S0AndroidTest.class.getClassLoader());
            Class<?> editorType=loader.loadClass("com.rehab2.aac.AacEditorStorage");Object editor=editorType.getField("INSTANCE").get(null);
            Method edit=editorType.getMethod("updateLabel",Context.class,String.class,String.class,String.class);
            File file=new File(external,"NovaRehab/data/aac_items.json"),previous=new File(file.getPath()+".rehab-previous");
            String original="{\"customRoot\":\"keep\",\"items\":[{\"id\":\"water\",\"labelSl\":\"VODA\",\"imagePath\":\"patient/own.png\",\"children\":[\"milk\"],\"placements\":[{\"pageId\":\"page_1\",\"position5x5\":8}]},{\"id\":\"milk\",\"labelUk\":\"МОЛОКО\"}]}";
            write(file,original);check((Boolean)edit.invoke(editor,isolated,"water","sl","MOJA VODA"));
            check(previous.isFile());check(Arrays.equals(read(previous),original.getBytes("UTF-8")));
            JSONObject changed=new JSONObject(new String(read(file),"UTF-8"));JSONObject item=changed.getJSONArray("items").getJSONObject(0);
            check(changed.getString("customRoot").equals("keep"));check(item.getString("imagePath").equals("patient/own.png"));
            check(item.getJSONArray("children").getString(0).equals("milk"));check(item.getJSONArray("placements").getJSONObject(0).getInt("position5x5")==8);
            byte[] goodPrevious=read(previous);
            for(String corrupt:Arrays.asList("{broken","{}","[]","{\"items\":[{\"id\":\"water\"},{\"id\":\"water\"}]}",original+" trailing")) {
                write(file,corrupt);check(!(Boolean)edit.invoke(editor,isolated,"water","sl","DO NOT WRITE"));
                check(Arrays.equals(read(file),corrupt.getBytes("UTF-8")));check(Arrays.equals(read(previous),goodPrevious));
            }
            check(file.delete());check(!(Boolean)edit.invoke(editor,isolated,"water","sl","DO NOT SEED"));check(!file.exists());
            // Same old sorting API used by both guided-path callers, with changing persisted usage.
            Class<?> starter=loader.loadClass("com.rehab2.aac.AacStarterContentV1");
            List<?> all=(List<?>)starter.getMethod("items").invoke(starter.getField("INSTANCE").get(null));
            List<Object> fixed=new ArrayList<>();for(String id:Arrays.asList("water","milk_drinks","tea"))for(Object row:all)if(row.getClass().getMethod("getId").invoke(row).equals(id))fixed.add(row);
            check(fixed.size()==3);Class<?> usage=loader.loadClass("com.rehab2.aac.AacUsageStats");Object api=usage.getField("INSTANCE").get(null);
            Method sort=usage.getMethod("sortByUsage",Context.class,List.class);
            for(int i=1;i<=100;i++) {
                write(new File(external,"NovaRehab/data/aac_usage_stats.json"),"{\"items\":[{\"itemId\":\"tea\",\"useCount\":"+i+",\"lastUsedAt\":"+i+"}]}");
                Map<?,?> observed=(Map<?,?>)usage.getMethod("load",Context.class).invoke(api,isolated);
                Object tea=observed.get("tea");check(tea!=null && ((Integer)tea.getClass().getMethod("getUseCount").invoke(tea))==i);
                check(fixed.equals(sort.invoke(api,isolated,fixed)));
            }
            aiStorage(loader, new File(sandbox,"ai"));
            bundledPages(loader, isolated, external);
            protectedStreams(loader, sandbox);
            pinStore(loader, isolated, privateFiles);
            patientImages(loader, isolated, privateFiles);
            speechCredentials(loader, isolated, privateFiles);
            return "PASS "+checks+" installed-APK S0 checks: guarded catalogue and AI edits, previous bytes, corrupt/empty/duplicate/trailing data refusal, missing-with-backup refusal, 100 stable ordering repetitions; isolated synthetic UID";
        } finally {
            for(String name:preferences)owner.getSharedPreferences(name,0).edit().clear().commit();
            cleanup(sandbox);
        }
    }

    static void patientImages(ClassLoader loader,Context context,File privateFiles)throws Exception {
        Class<?> api=loader.loadClass("com.rehab2.aac.AacPatientImages");Object singleton=api.getField("INSTANCE").get(null);
        Object store=api.getMethod("store",Context.class).invoke(singleton,context);
        Class<?> type=store.getClass();String a=(String)type.getMethod("currentPatientId").invoke(store);
        Class<?> validator=loader.loadClass("com.rehab2.patient.PatientImageStore$Validator");
        Object valid=Proxy.newProxyInstance(loader,new Class[]{validator},new InvocationHandler(){
            @Override public Object invoke(Object proxy,Method method,Object[] args){return true;}
        });
        byte[] source={12,23,34,45};
        File original=(File)type.getMethod("importImage",String.class,String.class,String.class,InputStream.class,validator)
            .invoke(store,a,"thank_you","png",new ByteArrayInputStream(source),valid);
        check(Arrays.equals(source,read(original)));
        Object profiles=api.getMethod("profiles",Context.class).invoke(singleton,context);Class<?> pt=profiles.getClass();
        String b=(String)pt.getMethod("createPatient",byte[].class).invoke(profiles,(Object)"{\"name\":\"synthetic second\"}".getBytes("UTF-8"));
        Method select=pt.getMethod("selectPatient",String.class);
        select.invoke(profiles,b);check(b.equals(type.getMethod("currentPatientId").invoke(store)));
        check(type.getMethod("resolve",String.class,String.class).invoke(store,b,"thank_you")==null);
        select.invoke(profiles,a);check(a.equals(type.getMethod("currentPatientId").invoke(store)));
        check(original.equals(type.getMethod("resolve",String.class,String.class).invoke(store,a,"thank_you")));
        File index=new File(privateFiles,"aac-patients/"+a+"/images.properties");byte[] accepted=read(index);
        write(new File(index.getPath()+".bak"),"_version=1\nthank_you=different.png\n");
        denied(type.getMethod("resolve",String.class,String.class),store,a,"thank_you");
        check(Arrays.equals(accepted,read(index)));check(Arrays.equals(source,read(original)));
        // Both actual internal and external directory fsyncs ran through the app's Android adapter.
    }

    static void speechCredentials(ClassLoader loader,Context context,File privateFiles)throws Exception {
        Class<?> type=loader.loadClass("com.rehab2.security.SpeechCredentialStore");Object store=type.getConstructor(Context.class).newInstance(context);
        Method load=type.getMethod("read"),save=type.getMethod("save",JSONObject.class);
        check(load.invoke(store)==null);
        String marker="synthetic-provider-secret-not-a-real-key";
        File legacy=new File(privateFiles,"NovaRehab2/aac/config/speech_api.json");
        JSONObject expected=new JSONObject().put("apiKey",marker).put("voiceId","echo").put("speed",0.75).put("enabled",true).put("customSetting","preserved");
        write(legacy,expected.toString());write(new File(legacy.getPath()+".bak"),expected.toString());
        JSONObject migrated=(JSONObject)load.invoke(store);
        check(migrated.toString().equals(expected.toString()));check(!legacy.exists());check(!new File(legacy.getPath()+".bak").exists());
        File encrypted=new File(privateFiles,"security/speech-provider-v1.bin");
        check(encrypted.isFile());check(!new String(read(encrypted),"UTF-8").contains(marker));
        Object reopened=type.getConstructor(Context.class).newInstance(context);
        check(((JSONObject)load.invoke(reopened)).getDouble("speed")==0.75);
        JSONObject next=new JSONObject(expected.toString()).put("voiceId","marin");save.invoke(reopened,next);
        check(((JSONObject)load.invoke(store)).getString("voiceId").equals("marin"));
        check(new File(encrypted.getPath()+".rehab-previous").isFile());
        byte[] good=read(encrypted),bad=good.clone();bad[bad.length-1]^=1;
        try(FileOutputStream output=new FileOutputStream(encrypted)){output.write(bad);output.getFD().sync();}
        denied(load,reopened);denied(save,reopened,expected);check(Arrays.equals(bad,read(encrypted)));
        try(FileOutputStream output=new FileOutputStream(encrypted)){output.write(good);output.getFD().sync();}
        java.security.KeyStore keys=java.security.KeyStore.getInstance("AndroidKeyStore");keys.load(null);
        keys.deleteEntry("rehab-speech-provider-v1"); // Inspector UID only; no key belonging to REHAB is accessible.
        denied(load,reopened);check(!keys.containsAlias("rehab-speech-provider-v1"));check(Arrays.equals(good,read(encrypted)));
    }

    static void protectedStreams(ClassLoader loader,File root)throws Exception {
        Class<?> type=loader.loadClass("com.rehab2.data.ProtectedEnvelope");
        Method export=type.getMethod("exportStream",char[].class,InputStream.class,OutputStream.class);
        Method restore=type.getMethod("restoreStream",char[].class,InputStream.class,File.class);
        Method verify=type.getMethod("verifyStream",char[].class,InputStream.class);
        char[] password="synthetic-android-backup-password".toCharArray();
        byte[] source=new byte[700000];new Random(17).nextBytes(source);
        ByteArrayOutputStream encrypted=new ByteArrayOutputStream();
        export.invoke(null,password,new ByteArrayInputStream(source),encrypted);byte[] bytes=encrypted.toByteArray();
        check((Long)verify.invoke(null,password,new ByteArrayInputStream(bytes))==source.length);
        File output=new File(root,"stream-restored");
        check((Long)restore.invoke(null,password,new ByteArrayInputStream(bytes),output)==source.length);
        check(Arrays.equals(source,read(output)));
        File invalid=new File(root,"stream-invalid");
        denied(restore,null,"synthetic-wrong-password".toCharArray(),new ByteArrayInputStream(bytes),invalid);check(!invalid.exists());
        bytes[bytes.length-1]^=1;denied(restore,null,password,new ByteArrayInputStream(bytes),invalid);check(!invalid.exists());
        check(Arrays.equals(source,read(output)));Arrays.fill(password,'\0');
    }

    static void pinStore(ClassLoader loader,Context context,File privateFiles)throws Exception {
        Class<?> type=loader.loadClass("com.rehab2.security.AdminPinStore");
        Object store=type.getConstructor(Context.class).newInstance(context);
        Method initialized=type.getMethod("initialized"),set=type.getMethod("setPin",String.class,char[].class),verify=type.getMethod("verify",String.class,char[].class);
        char[] pin="628491".toCharArray(),next="372816".toCharArray();
        check(!(Boolean)initialized.invoke(store));
        context.getSharedPreferences("rehab2_prefs",0).edit().putString("admin_pin","synthetic-legacy-value").commit();
        set.invoke(store,null,pin);check((Boolean)initialized.invoke(store));
        check(!context.getSharedPreferences("rehab2_prefs",0).contains("admin_pin"));
        File file=new File(privateFiles,"security/admin-access-v1.bin");byte[] before=read(file);
        check(!new String(before,"UTF-8").contains("628491"));
        Object result=verify.invoke(store,"admin",pin);check((Boolean)result.getClass().getMethod("getAccepted").invoke(result));
        result=verify.invoke(store,"advanced",pin);check((Boolean)result.getClass().getMethod("getAccepted").invoke(result));
        set.invoke(store,"advanced",next);
        for(int i=0;i<3;i++){result=verify.invoke(store,"advanced",pin);check(!(Boolean)result.getClass().getMethod("getAccepted").invoke(result));}
        Object reopened=type.getConstructor(Context.class).newInstance(context);
        result=verify.invoke(reopened,"advanced",next);check(!(Boolean)result.getClass().getMethod("getAccepted").invoke(result));
        check((Long)result.getClass().getMethod("getWaitMs").invoke(result)>0);
        // Explicit owner-reset storage operation in this isolated UID only, not a bypass in the app UI.
        set.invoke(reopened,null,next);
        result=verify.invoke(reopened,"admin",next);check((Boolean)result.getClass().getMethod("getAccepted").invoke(result));
        byte[] corrupted=read(file);corrupted[corrupted.length-1]^=1;
        try(FileOutputStream out=new FileOutputStream(file)){out.write(corrupted);out.getFD().sync();}
        denied(initialized,reopened);denied(verify,reopened,"admin",next);check(Arrays.equals(corrupted,read(file)));
        set.invoke(reopened,null,pin);check((Boolean)initialized.invoke(reopened));
        Arrays.fill(pin,'\0');Arrays.fill(next,'\0');
    }

    static void denied(Method method,Object instance,Object... args)throws Exception {
        try { method.invoke(instance,args); }
        catch(InvocationTargetException expected) {check(expected.getCause() instanceof Exception);return;}
        throw new Exception("Expected AI storage refusal");
    }

    static void bundledPages(ClassLoader loader, Context context, File external)throws Exception {
        Class<?> type=loader.loadClass("com.rehab2.aac.AacLocalStorage");Object api=type.getField("INSTANCE").get(null);
        Method seed=type.getMethod("seedBundledDrinksV2Page",Context.class),rebuild=type.getMethod("rebuildBundledDrinksV2Page",Context.class);
        File page=new File(external,"NovaRehab2/aac/pages/drinks_v2.json"),previous=new File(page.getPath()+".rehab-previous");
        check((Boolean)seed.invoke(api,context));byte[] shipped=read(page);
        JSONObject custom=new JSONObject(new String(shipped,"UTF-8"));custom.put("title","МОЯ ВОДА / osebna stran");
        custom.getJSONArray("nodes").getJSONObject(0).put("personalField","keep-original");
        write(page,custom.toString());byte[] edited=read(page);
        for(int i=0;i<10;i++) {check((Boolean)rebuild.invoke(api,context));check(Arrays.equals(edited,read(page)));}
        for(String bad:Arrays.asList("", "{broken", "{}", custom.toString()+" trailing", custom.toString().replace("drinks_v2","wrong_page"))) {
            write(page,bad);check(!(Boolean)rebuild.invoke(api,context));check(Arrays.equals(bad.getBytes("UTF-8"),read(page)));
        }
        check(page.delete());write(previous,new String(shipped,"UTF-8"));
        check(!(Boolean)seed.invoke(api,context));check(!page.exists());check(Arrays.equals(shipped,read(previous)));
    }
    static void aiStorage(ClassLoader loader, File root)throws Exception {
        Class<?> type=loader.loadClass("com.rehab2.aac.ai.AiJsonStore");
        Constructor<?> ctor=type.getConstructor(File.class);
        Method load=type.getMethod("read"),save=type.getMethod("write",JSONArray.class);
        File file=new File(root,"events.json"),previous=new File(file.getPath()+".rehab-previous");
        Object first=ctor.newInstance(file),second=ctor.newInstance(file);
        denied(save,first,new JSONArray());check(!file.exists());
        check(((JSONArray)load.invoke(first)).length()==0);
        JSONArray initial=new JSONArray().put(new JSONObject().put("text","Їжак / pomoč"));
        save.invoke(first,initial);byte[] bytes=read(file);load.invoke(second);
        save.invoke(first,new JSONArray().put(new JSONObject().put("text","new")));
        check(Arrays.equals(read(previous),bytes));
        denied(save,second,initial);check(new String(read(file),"UTF-8").contains("new"));
        write(file,"[] trailing");denied(load,first);denied(save,first,initial);
        check(new String(read(file),"UTF-8").equals("[] trailing"));
        check(Arrays.equals(read(previous),bytes));check(file.delete());denied(load,first);check(!file.exists());
        File legacy=new File(root,"legacy.json"),backup=new File(root,"legacy.json.bak");
        write(backup,initial.toString());Object old=ctor.newInstance(legacy);
        check(((JSONArray)load.invoke(old)).length()==1);
        check(new File(root,"legacy.json.legacy-preserved").isFile()&&!backup.exists());
        save.invoke(old,new JSONArray());check(((JSONArray)load.invoke(old)).length()==0);
        File ambiguous=new File(root,"ambiguous.json"),ambiguousBackup=new File(root,"ambiguous.json.bak");
        write(ambiguous,"[]");write(ambiguousBackup,initial.toString());
        denied(load,ctor.newInstance(ambiguous));
        check(new String(read(ambiguous),"UTF-8").equals("[]"));
        check(new String(read(ambiguousBackup),"UTF-8").equals(initial.toString()));
    }
}
