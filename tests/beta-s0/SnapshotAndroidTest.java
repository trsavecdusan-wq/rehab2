package com.novarehab.ui850;

import android.content.*;
import android.content.res.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;

/** Real APK archive/database/preferences with a complete synthetic multi-domain fixture.
 * Own inspector UID only. No live restore, credentials, patient reads, or replacement of REHAB. */
public final class SnapshotAndroidTest {
    static int checks;
    static boolean exportFixture;
    static final String PATIENT="11111111-2222-4333-8444-555555555555",PHOTO="aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee.png";
    static void check(boolean value)throws Exception {checks++;if(!value)throw new IOException("Snapshot check "+checks);}
    static void write(File root,String path,String value)throws Exception {S0AndroidTest.write(new File(root,path),value);}
    static Object api(ClassLoader loader,String name)throws Exception{return loader.loadClass(name).getField("INSTANCE").get(null);}
    static Object call(Object object,String method,Class<?>[] signature,Object... args)throws Exception{return object.getClass().getMethod(method,signature).invoke(object,args);}
    static void denied(Object object,String method,Class<?>[] signature,Object... args)throws Exception {
        try{call(object,method,signature,args);}catch(InvocationTargetException expected){checks++;return;}throw new IOException("Expected snapshot refusal");
    }
    static Context sandbox(final Context owner,final File root,final String prefix,final Set<String> preferences,final List<File> externalRoots)throws Exception {
        for(String path:Arrays.asList("files","private"))check(new File(root,path).mkdirs());
        final File external=new File(owner.getExternalFilesDir(null),"s0-snapshot-"+UUID.randomUUID());check(external.mkdir());externalRoots.add(external);
        return new ContextWrapper(owner){
            @Override public Context getApplicationContext(){return this;}
            @Override public File getFilesDir(){return new File(root,"files");}
            @Override public File getNoBackupFilesDir(){return new File(root,"private");}
            @Override public File getExternalFilesDir(String ignored){return external;}
            @Override public File[] getExternalFilesDirs(String ignored){return new File[]{getExternalFilesDir(ignored)};}
            @Override public SharedPreferences getSharedPreferences(String name,int mode){preferences.add(prefix+name);return super.getSharedPreferences(prefix+name,mode);}
        };
    }
    static void same(File before,File after)throws Exception {
        check(before.isDirectory()==after.isDirectory());
        if(before.isDirectory()) {String[] a=before.list(),b=after.list();check(a!=null&&b!=null);Arrays.sort(a);Arrays.sort(b);check(Arrays.equals(a,b));for(String name:a)same(new File(before,name),new File(after,name));}
        else check(Arrays.equals(S0AndroidTest.read(before),S0AndroidTest.read(after)));
    }
    static void copy(File from,File to)throws Exception {
        check(to.getParentFile().isDirectory()||to.getParentFile().mkdirs());check(to.createNewFile());
        try(InputStream input=new FileInputStream(from);FileOutputStream output=new FileOutputStream(to)){byte[] buffer=new byte[8192];int n;while((n=input.read(buffer))!=-1)output.write(buffer,0,n);output.getFD().sync();}
    }
    static void photo(File target)throws Exception {
        target.getParentFile().mkdirs();android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(8,4,android.graphics.Bitmap.Config.ARGB_8888);b.eraseColor(0xff4488cc);
        try(FileOutputStream output=new FileOutputStream(target)){check(b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,output));output.getFD().sync();}finally{b.recycle();}
    }
    static String verifyStage(Context owner,ClassLoader loader,File tree,File root)throws Exception {
        final File application=new File(root,"new-application");check(new File(application,"private").mkdirs());
        Context destination=new ContextWrapper(owner){@Override public File getNoBackupFilesDir(){return new File(application,"private");}};
        Object restore=api(loader,"com.rehab2.data.PatientRestoreStage");
        File stage=new File(destination.getNoBackupFilesDir(),"backup-v1/ready");
        File speech=new File(tree,"speech-settings.json");byte[] speechOriginal=S0AndroidTest.read(speech);
        for(String invalid:Arrays.asList("{\"present\":true,\"value\":{\"apiKey\":\"synthetic-rejected\"}}",
                "{\"present\":true,\"value\":{\"baseUrl\":\"http://example.invalid\"}}",
                "{\"present\":true,\"value\":{\"speed\":0}}","{\"present\":false,\"value\":{}}")) {
            S0AndroidTest.write(speech,invalid);
            denied(restore,"prepare",new Class[]{Context.class,File.class,File.class},destination,tree,stage);check(!stage.exists());
        }
        try(FileOutputStream output=new FileOutputStream(speech)){output.write(speechOriginal);output.getFD().sync();}
        File injected=new File(tree,"private/security/injected.bin");S0AndroidTest.write(injected,"synthetic-untrusted-credential");
        denied(restore,"prepare",new Class[]{Context.class,File.class,File.class},destination,tree,stage);check(!stage.exists());
        check(injected.delete());check(injected.getParentFile().delete());
        call(restore,"prepare",new Class[]{Context.class,File.class,File.class},destination,tree,stage);
        same(new File(tree,"external-0"),new File(stage,"external-0"));same(new File(tree,"files"),new File(stage,"files"));
        // Publish the entire prepared synthetic profile, then open its NEW active stores.
        // The real REHAB process/profile is never used as a destination.
        File preparedStage=stage;final File active=new File(root,"activated");check(active.mkdir());
        final File activeExternal=new File(owner.getExternalFilesDir(null),"s0-activated-"+UUID.randomUUID());check(activeExternal.mkdir());
        try {
        Map<String,File> targets=new TreeMap<>(),proposals=new TreeMap<>();
        for(String key:Arrays.asList("private","files","shared_prefs","external-0")) {
            File target=key.equals("external-0")?new File(activeExternal,"external-0"):new File(active,key);
            targets.put(key,target);proposals.put(key,new File(stage,key));
        }
        final Method rename=loader.loadClass("com.rehab2.data.PlatformAtomicFiles").getMethod("replace",File.class,File.class);
        Class<?> moveType=loader.loadClass("com.rehab2.data.RecoverableFileStore$AtomicReplace");
        Object move=Proxy.newProxyInstance(loader,new Class[]{moveType},new InvocationHandler(){
            public Object invoke(Object proxy,Method method,Object[] args)throws Throwable {
                if(method.getName().equals("replace"))try{return rename.invoke(null,args);}catch(InvocationTargetException e){throw e.getCause();}
                return null;
            }
        });
        Object publication=loader.loadClass("com.rehab2.data.RestorePublication").getConstructor(File.class,Map.class,moveType)
            .newInstance(new File(root,"synthetic-restore-journal"),targets,move);
        Map<?,?> before=(Map<?,?>)call(publication,"inventory",new Class[]{});
        call(publication,"publish",new Class[]{Map.class,Map.class},before,proposals);
        check(!(Boolean)call(publication,"pending",new Class[]{}));
        for(String key:targets.keySet())same(proposals.get(key),targets.get(key));
        stage=active;
        Class<?> imageStore=loader.loadClass("com.rehab2.patient.PatientImageStore");Object images=imageStore.getConstructor(File.class).newInstance(new File(stage,"private/aac-patients"));
        check(imageStore.getMethod("currentPatientId").invoke(images).equals(PATIENT));
        File original=(File)imageStore.getMethod("resolve",String.class,String.class).invoke(images,PATIENT,"water");
        check(original!=null);android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeFile(original.getPath());check(bitmap!=null&&bitmap.getWidth()==8&&bitmap.getHeight()==4);bitmap.recycle();
        File prefs=new File(stage,"shared_prefs/rehab2_prefs.xml");check(prefs.isFile());
        String xml=new String(S0AndroidTest.read(prefs),"UTF-8");check(!xml.contains("synthetic-not-an-actual-pin")&&xml.contains(Long.toString(Long.MAX_VALUE)));
        // A new name ensures Android reads the restored XML from disk, with no cached map.
        String restoredName="s0_restored_xml_"+UUID.randomUUID();
        File restoredXml=new File(owner.getFilesDir().getParentFile(),"shared_prefs/"+restoredName+".xml");
        copy(prefs,restoredXml);
        try {
            SharedPreferences androidRead=owner.getSharedPreferences(restoredName,0);
            check(androidRead.getLong("exact",0)==Long.MAX_VALUE);check(androidRead.getBoolean("keep",false));
            check(androidRead.getInt("grid",0)==5);check(androidRead.getFloat("speed",0)==.88f);
            check(androidRead.getStringSet("languages",Collections.<String>emptySet()).equals(new HashSet<String>(Arrays.asList("sl","uk"))));
            check(!androidRead.contains("admin_pin"));
        } finally {owner.deleteSharedPreferences(restoredName);}
        File restoredPages=new File(stage,"shared_prefs/aac_patient_pages.xml");
        if(restoredPages.isFile()) {
            String pageName="s0_restored_pages_"+UUID.randomUUID();
            copy(restoredPages,new File(owner.getFilesDir().getParentFile(),"shared_prefs/"+pageName+".xml"));
            try {
                check(owner.getSharedPreferences(pageName,0).getString("patient_pages","").equals(
                    "page_1\u001fSTRAN 1\u001fdom\u001epage_2\u001fЇжак čšž \ud83e\udd64\u001fsecond"));
            }finally{owner.deleteSharedPreferences(pageName);}
        }
        final File privateFiles=new File(stage,"private");Context readContext=new ContextWrapper(owner){@Override public File getNoBackupFilesDir(){return privateFiles;}};
        Class<?> dbType=loader.loadClass("com.rehab2.data.RehabDatabase");Object db=dbType.getConstructor(Context.class).newInstance(readContext);
        for(String kind:Arrays.asList("state","period","session","result","observation","report","content","sync","archive")) {
            List<?> records=(List<?>)dbType.getMethod("list",String.class,String.class).invoke(db,PATIENT,kind);check(records.size()==1);
            JSONObject value=(JSONObject)records.get(0).getClass().getMethod("getValue").invoke(records.get(0));check(value.getString("original").equals("Їжак / čšž"));
        }
        dbType.getMethod("close").invoke(db);
        denied(restore,"prepare",new Class[]{Context.class,File.class,File.class},destination,tree,preparedStage);
        check(original.isFile());return "cold synthetic publication, active identity, photo decode, Android preferences and all 9 DB kinds verified";
        } finally {S0AndroidTest.cleanup(activeExternal);}
    }
    public static String imported(Context owner,String candidateHash)throws Exception {
        checks=0;File root=new File(owner.getCacheDir(),"s0-transfer-"+UUID.randomUUID());check(root.mkdir());
        try {
            ClassLoader loader=VerifiedCandidate.load(owner,candidateHash,root);
            File source=new File(owner.getExternalFilesDir(null),"s0-synthetic-transfer.rhb"),unpacked=new File(root,"unpacked");
            check(source.isFile()&&source.length()<4*1024*1024);
            loader.loadClass("com.rehab2.data.PatientArchive").getMethod("restore",File.class,File.class,char[].class)
                .invoke(null,source,unpacked,"synthetic-archive-passphrase".toCharArray());
            String verified=verifyStage(owner,loader,new File(unpacked,"tree"),root);
            return "PASS "+checks+" transferred synthetic archive checks: "+verified+"; actual patient untouched; live publication not claimed";
        }finally{S0AndroidTest.cleanup(root);}
    }
    /** Focused backup regression: do not repeat unrelated UI, PIN or sorting tests. */
    public static String candidate(Context owner,String candidateHash)throws Exception {
        return candidate(owner,candidateHash,false);
    }
    public static String candidate(Context owner,String candidateHash,boolean installed)throws Exception {
        if(!owner.getPackageName().equals("com.novarehab.ui850"))throw new IOException("Isolated UID required");
        File root=new File(owner.getCacheDir(),"snapshot-focused-"+UUID.randomUUID());
        if(!root.mkdir())throw new IOException("Snapshot fixture directory");
        try {return run(owner,installed?VerifiedCandidate.loadInstalled(owner,candidateHash,root):VerifiedCandidate.load(owner,candidateHash,root),new File(root,"fixture"));}
        finally {S0AndroidTest.cleanup(root);}
    }
    public static String run(Context owner,ClassLoader loader,File root)throws Exception {
        checks=0;Set<String> preferences=new HashSet<>();String prefix="snapshot_"+UUID.randomUUID()+"_";List<File> externalRoots=new ArrayList<>();
        try {
            Context source=sandbox(owner,new File(root,"source"),prefix+"s_",preferences,externalRoots);
            Context destination=sandbox(owner,new File(root,"destination"),prefix+"d_",preferences,externalRoots);
            String patient=PATIENT;
            write(source.getNoBackupFilesDir(),"aac-patients/active.properties","_version=1\npatientId="+patient+"\nlegacyPatientId="+patient);
            write(source.getNoBackupFilesDir(),"aac-patients/"+patient+"/images.properties","_version=1\nwater="+PHOTO+"\n");
            photo(new File(source.getNoBackupFilesDir(),"aac-patients/"+patient+"/originals/"+PHOTO));
            write(source.getNoBackupFilesDir(),"learning/"+patient+"/personal.wav","synthetic-personal-voice");
            write(source.getNoBackupFilesDir(),"live-patients/"+patient+"/drafts/report.json","{\"original\":\"Мені добре.\"}");
            write(source.getExternalFilesDir(null),"NovaRehab/data/aac_items.json","{\"items\":[{\"id\":\"water\",\"children\":[\"own\"],\"placements\":[{\"position5x5\":8}]}]}");
            write(source.getExternalFilesDir(null),"NovaRehab/data/profiles/dom.json","{\"itemIds\":[\"water\"]}");
            write(source.getExternalFilesDir(null),"NovaRehab/ContentPacks/URI_SOCA/manifest.json","{\"fixture\":true}");
            write(source.getFilesDir(),"NovaRehab2/aac/patients/"+patient+"/audio/sl/cached.mp3","synthetic-cached-speech");
            write(source.getFilesDir(),"music/library/song.mp3","synthetic-music");
            String legacySpeech="{\"apiKey\":\"synthetic-private-key-not-exported\",\"voiceId\":\"echo\",\"speed\":0.75,\"baseUrl\":\"https://example.invalid/v1\"}";
            File sourceSpeech=new File(source.getFilesDir(),"NovaRehab2/aac/config/speech_api.json");S0AndroidTest.write(sourceSpeech,legacySpeech);
            write(source.getNoBackupFilesDir(),"live-backend.json","synthetic-device-secret-excluded");
            write(source.getNoBackupFilesDir(),"security/admin-access-v1.bin","synthetic-nonportable-pin-store");
            write(source.getFilesDir(),"updates/rehab-release.apk","synthetic-installer-excluded");
            write(source.getFilesDir(),"backups/NovaRehab_current_installed_release.apk","synthetic-installer-cache-excluded");
            source.getSharedPreferences("rehab2_prefs",0).edit().putString("admin_pin","synthetic-not-an-actual-pin").putBoolean("keep",true).putLong("exact",Long.MAX_VALUE).putFloat("speed",.88f).putInt("grid",5).putStringSet("languages",new HashSet<String>(Arrays.asList("sl","uk"))).commit();
            source.getSharedPreferences("aac_calls_v1_"+patient,0).edit().putString("contacts","[{\"name\":\"Synthetic contact\"}]").commit();
            // Same record/field separators used by AacContentBootstrap/MainActivity.
            // Android SharedPreferences persists them as numeric character references;
            // the public XML serializer rejects them as ordinary text.
            String pages="page_1\u001fSTRAN 1\u001fdom\u001epage_2\u001fЇжак čšž \ud83e\udd64\u001fsecond";
            check(source.getSharedPreferences("aac_patient_pages",0).edit().putString("patient_pages",pages).commit());
            List<String> names=Arrays.asList("rehab2_prefs","aac_calls_v1_"+patient,"aac_patient_pages");
            for(String name:names)copy(new File(owner.getFilesDir().getParentFile(),"shared_prefs/"+prefix+"s_"+name+".xml"),new File(source.getFilesDir().getParentFile(),"shared_prefs/"+name+".xml"));
            Object pref=api(loader,"com.rehab2.data.PortablePreferences"),snapshot=api(loader,"com.rehab2.data.PatientSnapshot");
            for(String runtime:Arrays.asList("androidx.work.workdb","androidx.work.workdb-journal","androidx.work.workdb-shm","androidx.work.workdb-wal")) {
                check(!(Boolean)call(snapshot,"included",new Class[]{String.class,String.class},"private",runtime));
                write(source.getNoBackupFilesDir(),runtime,"synthetic-runtime-only");
                denied(snapshot,"included",new Class[]{String.class,String.class},"private",runtime+".unreviewed");
                denied(snapshot,"included",new Class[]{String.class,String.class},"private",runtime+"/patient.json");
            }
            for(String runtime:Arrays.asList("generatefid.lock","profileinstaller_profileWrittenFor_lastUpdateTime.dat","profileInstalled")) {
                check(!(Boolean)call(snapshot,"included",new Class[]{String.class,String.class},"files",runtime));
                write(source.getFilesDir(),runtime,"synthetic-runtime-only");
                denied(snapshot,"included",new Class[]{String.class,String.class},"files",runtime+".unreviewed");
                denied(snapshot,"included",new Class[]{String.class,String.class},"files",runtime+"/patient.json");
                denied(snapshot,"included",new Class[]{String.class,String.class},"external-0",runtime);
            }
            Class<?>[] captureSignature={Context.class,List.class};
            JSONObject captured=(JSONObject)call(pref,"capture",captureSignature,source,names);
            check(!captured.toString().contains("synthetic-not-an-actual-pin"));
            call(pref,"restoreIntoEmpty",new Class[]{Context.class,JSONObject.class},destination,captured);
            check(destination.getSharedPreferences("rehab2_prefs",0).getLong("exact",0)==Long.MAX_VALUE);
            check(destination.getSharedPreferences("rehab2_prefs",0).getStringSet("languages",Collections.<String>emptySet()).size()==2);
            check(destination.getSharedPreferences("aac_patient_pages",0).getString("patient_pages","").equals(pages));
            denied(pref,"restoreIntoEmpty",new Class[]{Context.class,JSONObject.class},destination,captured);
            denied(pref,"portable",new Class[]{String.class},"new_module_unreviewed");
            check(!(Boolean)call(pref,"portable",new Class[]{String.class},"call_push"));
            String heartbeat="FirebaseHeartBeatW0RFRkFVTFRd+MToyMzQ1OmFuZHJvaWQ6c3ludGhldGlj";
            check(!(Boolean)call(pref,"portable",new Class[]{String.class},heartbeat));
            for(String invalid:Arrays.asList("FirebaseHeartBeat", "FirebaseHeartBeatgarbage", "FirebaseHeartBeatA+", "FirebaseHeartBeat+A", "FirebaseHeartBeatA+B+C", "FirebaseHeartBeatA+../B", "patient+notes"))
                denied(pref,"portable",new Class[]{String.class},invalid);
            File heartbeatFile=new File(source.getFilesDir().getParentFile(),"shared_prefs/"+heartbeat+".xml");
            S0AndroidTest.write(heartbeatFile,"<map><long name=\"synthetic-heartbeat\" value=\"1\"/></map>");
            List<?> inventoried=(List<?>)call(pref,"names",new Class[]{Context.class},source);
            check(inventoried.size()==names.size()&&inventoried.containsAll(names));
            check(heartbeatFile.isFile());
            String samsungIds="android.app.ActivityThread.IDS";
            check(!(Boolean)call(pref,"portable",new Class[]{String.class},samsungIds));
            for(String invalid:Arrays.asList(samsungIds+".patient",samsungIds+"Extra","android.app.ActivityThread.Other"))
                denied(pref,"portable",new Class[]{String.class},invalid);
            File idsFile=new File(source.getFilesDir().getParentFile(),"shared_prefs/"+samsungIds+".xml");
            S0AndroidTest.write(idsFile,"<map><int name=\"IDSCount\" value=\"10\"/></map>");byte[] idsOriginal=S0AndroidTest.read(idsFile);
            List<?> withoutIds=(List<?>)call(pref,"names",new Class[]{Context.class},source);
            check(withoutIds.size()==names.size()&&withoutIds.containsAll(names));
            check(Arrays.equals(idsOriginal,S0AndroidTest.read(idsFile)));
            for(String runtime:Arrays.asList("WebViewChromiumPrefs","AwOriginVisitLoggerPrefs")) {
                check(!(Boolean)call(pref,"portable",new Class[]{String.class},runtime));
                denied(pref,"portable",new Class[]{String.class},runtime+".patient");
                File path=new File(source.getFilesDir().getParentFile(),"shared_prefs/"+runtime+".xml");
                S0AndroidTest.write(path,"<map><long name=\"synthetic\" value=\"1\"/></map>");byte[] original=S0AndroidTest.read(path);
                List<?> filtered=(List<?>)call(pref,"names",new Class[]{Context.class},source);
                check(filtered.size()==names.size()&&filtered.containsAll(names));check(Arrays.equals(original,S0AndroidTest.read(path)));
            }
            for(String[] runtime:new String[][]{{"private",".webview"},{"files","phenotype_storage_info"}}) {
                check(!(Boolean)call(snapshot,"included",new Class[]{String.class,String.class},runtime[0],runtime[1]));
                denied(snapshot,"included",new Class[]{String.class,String.class},runtime[0],runtime[1]+"-patient");
                denied(snapshot,"included",new Class[]{String.class,String.class},"external-0",runtime[1]);
                File directory=new File(runtime[0].equals("private")?source.getNoBackupFilesDir():source.getFilesDir(),runtime[1]);
                write(directory,"synthetic-runtime","unchanged");
            }
            // Every clinical record type and revision is preserved by the same portable DB path.
            Class<?> database=loader.loadClass("com.rehab2.data.RehabDatabase");Object db=database.getConstructor(Context.class).newInstance(source);
            for(String kind:Arrays.asList("state","period","session","result","observation","report","content","sync","archive")) {
                database.getMethod("put",String.class,String.class,String.class,long.class,JSONObject.class).invoke(db,patient,kind,"test",0L,new JSONObject().put("original","Їжак / čšž").put("kind",kind));
            }
            database.getMethod("close").invoke(db);
            File sourceDb=new File(source.getNoBackupFilesDir(),"rehab-private-v1.db");byte[] originalDb=S0AndroidTest.read(sourceDb);
            for(String variant:Arrays.asList("empty","corrupt","future","extra_table")) {
                Context invalidDb=sandbox(owner,new File(root,"invalid-db-"+variant),prefix+variant,preferences,externalRoots);
                File path=new File(invalidDb.getNoBackupFilesDir(),"rehab-private-v1.db");
                if(variant.equals("empty")){check(path.createNewFile());}
                else if(variant.equals("corrupt")){try(FileOutputStream output=new FileOutputStream(path)){output.write(new byte[512]);}}
                else {
                    copy(sourceDb,path);
                    android.database.sqlite.SQLiteDatabase alter=android.database.sqlite.SQLiteDatabase.openDatabase(path.getPath(),null,0);
                    try{if(variant.equals("future"))alter.setVersion(2);else alter.execSQL("CREATE TABLE unreviewed(value TEXT)");}finally{alter.close();}
                }
                byte[] original=S0AndroidTest.read(path);Object reader=database.getConstructor(Context.class).newInstance(invalidDb);
                denied(reader,"exportSnapshot",new Class[]{OutputStream.class},new ByteArrayOutputStream());
                database.getMethod("close").invoke(reader);check(Arrays.equals(original,S0AndroidTest.read(path)));
                if(variant.equals("corrupt")) {
                    Object ordinary=database.getConstructor(Context.class).newInstance(invalidDb);
                    denied(ordinary,"list",new Class[]{String.class,String.class},patient,"state");
                    database.getMethod("close").invoke(ordinary);check(Arrays.equals(original,S0AndroidTest.read(path)));
                }
            }
            File stage=new File(source.getNoBackupFilesDir(),"backup-v1/prepared");
            for(String[] runtime:new String[][]{{"private",".webview"},{"files","phenotype_storage_info"}}) {
                File directory=new File(runtime[0].equals("private")?source.getNoBackupFilesDir():source.getFilesDir(),runtime[1]);
                File sentinel=new File(directory,"synthetic-runtime");check(sentinel.delete());check(directory.delete());
                S0AndroidTest.write(directory,"must-not-disappear-as-runtime-directory");
                denied(snapshot,"prepare",new Class[]{Context.class,File.class},source,stage);check(!stage.exists());
                check(new String(S0AndroidTest.read(directory),"UTF-8").equals("must-not-disappear-as-runtime-directory"));
                check(directory.delete());write(directory,"synthetic-runtime","unchanged");
            }
            File runtimeFile=new File(source.getFilesDir(),"generatefid.lock");check(runtimeFile.delete());check(runtimeFile.mkdir());
            write(runtimeFile,"patient.json","synthetic-must-not-be-omitted");
            denied(snapshot,"prepare",new Class[]{Context.class,File.class},source,stage);check(!stage.exists());
            check(new File(runtimeFile,"patient.json").isFile());check(new File(runtimeFile,"patient.json").delete());check(runtimeFile.delete());
            write(source.getFilesDir(),"generatefid.lock","synthetic-runtime-only");
            call(snapshot,"prepare",new Class[]{Context.class,File.class},source,stage);
            for(String[] runtime:new String[][]{{"private",".webview"},{"files","phenotype_storage_info"}}) {
                File directory=new File(runtime[0].equals("private")?source.getNoBackupFilesDir():source.getFilesDir(),runtime[1]);
                check(new String(S0AndroidTest.read(new File(directory,"synthetic-runtime")),"UTF-8").equals("unchanged"));
                check(!new File(stage,runtime[0]+"/"+runtime[1]).exists());
            }
            for(String runtime:Arrays.asList("androidx.work.workdb","androidx.work.workdb-journal","androidx.work.workdb-shm","androidx.work.workdb-wal")) {
                check(new File(source.getNoBackupFilesDir(),runtime).isFile());check(!new File(stage,"private/"+runtime).exists());
            }
            for(String runtime:Arrays.asList("generatefid.lock","profileinstaller_profileWrittenFor_lastUpdateTime.dat","profileInstalled")) {
                check(new File(source.getFilesDir(),runtime).isFile());check(!new File(stage,"files/"+runtime).exists());
            }
            check(Arrays.equals(originalDb,S0AndroidTest.read(sourceDb)));
            check(new String(S0AndroidTest.read(sourceSpeech),"UTF-8").equals(legacySpeech));
            check(!new File(source.getNoBackupFilesDir(),"security/speech-provider-v1.bin").exists());
            check(!new String(S0AndroidTest.read(new File(stage,"speech-settings.json")),"UTF-8").contains("synthetic-private-key-not-exported"));
            check(new File(stage,"clinical.rdb").isFile());check(!new File(stage,"private/security").exists());check(!new File(stage,"private/live-backend.json").exists());check(!new File(stage,"files/updates").exists());check(!new File(stage,"files/backups").exists());
            Class<?> archive=loader.loadClass("com.rehab2.data.PatientArchive");File encrypted=new File(root,"profile.rhb"),restored=new File(root,"restored");char[] password="synthetic-archive-passphrase".toCharArray();
            archive.getMethod("create",File.class,File.class,char[].class).invoke(null,stage,encrypted,password);
            archive.getMethod("restore",File.class,File.class,char[].class).invoke(null,encrypted,restored,password);
            same(stage,new File(restored,"tree"));
            verifyStage(owner,loader,new File(restored,"tree"),root);
            String export="";
            if(exportFixture) {
                File saved=new File(owner.getExternalFilesDir(null),"s0-synthetic-profile-"+UUID.randomUUID()+".rhb");copy(encrypted,saved);export="; synthetic export="+saved.getName();
            }
            Object restoredDb=database.getConstructor(Context.class).newInstance(destination);
            try(InputStream input=new FileInputStream(new File(restored,"tree/clinical.rdb"))){database.getMethod("restorePortable",InputStream.class).invoke(restoredDb,input);}
            for(String kind:Arrays.asList("state","period","session","result","observation","report","content","sync","archive")) {
                List<?> records=(List<?>)database.getMethod("list",String.class,String.class).invoke(restoredDb,patient,kind);check(records.size()==1);
                JSONObject value=(JSONObject)records.get(0).getClass().getMethod("getValue").invoke(records.get(0));check(value.getString("original").equals("Їжак / čšž"));
            }
            database.getMethod("close").invoke(restoredDb);Arrays.fill(password,'\0');
            // A second DB handle commits while export is streaming. Never accept a
            // mixed logical snapshot, even when the file is opened strictly read-only.
            final Object concurrent=database.getConstructor(Context.class).newInstance(destination);
            final Class<?> databaseType=database;
            final boolean[] committed={false};
            ByteArrayOutputStream changedOutput=new ByteArrayOutputStream(){boolean fired;
                @Override public synchronized void write(int value){change();super.write(value);}
                @Override public synchronized void write(byte[] b,int off,int len){change();super.write(b,off,len);}
                void change(){if(fired)return;fired=true;try{
                    databaseType.getMethod("put",String.class,String.class,String.class,long.class,JSONObject.class)
                        .invoke(concurrent,PATIENT,"state","test",1L,new JSONObject().put("original","synthetic concurrent update"));
                    committed[0]=true;
                }catch(Exception e){throw new RuntimeException(e);}}
            };
            Object interrupted=database.getConstructor(Context.class).newInstance(destination);
            denied(interrupted,"exportSnapshot",new Class[]{OutputStream.class},changedOutput);
            check(committed[0]);
            database.getMethod("close").invoke(interrupted);database.getMethod("close").invoke(concurrent);
            Object backups=api(loader,"com.rehab2.data.PatientBackups");char[] backupPassword="synthetic-complete-backup-password".toCharArray();
            Object complete=call(backups,"create",new Class[]{Context.class,char[].class},source,backupPassword);
            File completedArchive=(File)call(complete,"getArchive",new Class[]{});check(completedArchive.isFile());
            check((Integer)call(complete,"getFiles",new Class[]{})>6);check(((String)call(complete,"getSha256",new Class[]{})).matches("[a-f0-9]{64}"));
            check(new String(S0AndroidTest.read(sourceSpeech),"UTF-8").equals(legacySpeech));
            for(String name:new File(source.getNoBackupFilesDir(),"backup-v1").list())check(!name.startsWith("snapshot-")&&!name.startsWith("verify-")&&!name.startsWith("restore-check-"));
            File backupRead=new File(root,"complete-restored");archive.getMethod("restore",File.class,File.class,char[].class).invoke(null,completedArchive,backupRead,backupPassword);
            same(stage,new File(backupRead,"tree"));Arrays.fill(backupPassword,'\0');
            // Retain the specifically observed opaque artifacts without interpreting or
            // activating them. Unknown names still fail; directory/oversize impostors fail.
            for(String[] artifact:new String[][]{{"files","rList"},{"external-0","check852-ui.xml"}}) {
                File base=artifact[0].equals("files")?source.getFilesDir():source.getExternalFilesDir(null);
                File value=new File(base,artifact[1]);
                S0AndroidTest.write(value,"synthetic opaque original bytes");
                denied(snapshot,"included",new Class[]{String.class,String.class},artifact[0],artifact[1]+".unknown");
                check(value.delete());check(value.mkdir());
                denied(snapshot,"prepare",new Class[]{Context.class,File.class},source,new File(source.getNoBackupFilesDir(),"backup-v1/retained-directory"));
                check(value.delete());
                try(RandomAccessFile huge=new RandomAccessFile(value,"rw")){huge.setLength(1024*1024+1);}
                denied(snapshot,"prepare",new Class[]{Context.class,File.class},source,new File(source.getNoBackupFilesDir(),"backup-v1/retained-large"));
                S0AndroidTest.write(value,"synthetic opaque original bytes");
            }
            Object retainedBackup=call(backups,"create",new Class[]{Context.class,char[].class},source,"synthetic-retained-backup".toCharArray());
            File retainedTree=new File(root,"retained-archive");
            archive.getMethod("restore",File.class,File.class,char[].class).invoke(null,call(retainedBackup,"getArchive",new Class[]{}),retainedTree,"synthetic-retained-backup".toCharArray());
            File retainedStage=new File(destination.getNoBackupFilesDir(),"backup-v1/retained-ready");
            call(api(loader,"com.rehab2.data.PatientRestoreStage"),"prepare",new Class[]{Context.class,File.class,File.class},destination,new File(retainedTree,"tree"),retainedStage);
            for(String[] artifact:new String[][]{{"files","rList"},{"external-0","check852-ui.xml"}}) {
                File original=new File(artifact[0].equals("files")?source.getFilesDir():source.getExternalFilesDir(null),artifact[1]);
                same(original,new File(retainedTree,"tree/"+artifact[0]+"/"+artifact[1]));
                check(!new File(retainedStage,artifact[0]+"/"+artifact[1]).exists());
                File retainedDir=new File(retainedStage,"files/NovaRehab2/recovery-retained/"+artifact[0]);
                File[] retained=retainedDir.listFiles();check(retained!=null&&retained.length==1);same(original,retained[0]);
            }
            // Unreviewed material cannot disappear from an allegedly complete backup.
            write(source.getNoBackupFilesDir(),"unknown-patient-data/new.json","{\"doNotLose\":true}");
            File refused=new File(source.getNoBackupFilesDir(),"backup-v1/refused");
            denied(snapshot,"prepare",new Class[]{Context.class,File.class,List.class},source,refused,names);check(!refused.exists());check(new File(stage,"snapshot.json").exists());
            return "PASS "+checks+" isolated snapshot/archive/preferences/9-kind DB and prepared restore checks; live activation not claimed"+export;
        } finally {for(String name:preferences)owner.deleteSharedPreferences(name);for(File external:externalRoots)S0AndroidTest.cleanup(external);}
    }
}
