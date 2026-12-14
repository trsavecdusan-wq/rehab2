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
        return run(owner,null);
    }
    public static String run(Context owner,String candidateHash)throws Exception {
        return run(owner,candidateHash,false);
    }
    public static String statisticsOnly(Context owner,String candidateHash)throws Exception {
        return run(owner,candidateHash,true);
    }
    private static String run(Context owner,String candidateHash,boolean statisticsOnly)throws Exception {
        checks=0;final File sandbox=new File(owner.getCacheDir(),"beta-s0-"+UUID.randomUUID());check(sandbox.mkdirs());
        // Exercise the emulated external filesystem too, not only a private-cache substitute.
        final File external=new File(owner.getExternalFilesDir(null),"s0-storage-"+UUID.randomUUID()),privateFiles=new File(sandbox,"private");check(external.mkdir());check(privateFiles.mkdir());
        final Context appResources=owner.createPackageContext("com.rehab2",0);
        final String prefix="beta_s0_"+UUID.randomUUID()+"_";final Set<String> preferences=Collections.synchronizedSet(new HashSet<String>());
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
            ClassLoader loader=candidateHash==null?new dalvik.system.PathClassLoader(owner.getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,S0AndroidTest.class.getClassLoader()):VerifiedCandidate.load(owner,candidateHash,sandbox);
            if(statisticsOnly) {
                learnedStatistics(loader,isolated,external);
                return "PASS "+checks+" isolated learned-statistics concurrency, corruption and patient-switch checks";
            }
            Class<?> editorType=loader.loadClass("com.rehab2.aac.AacEditorStorage");Object editor=editorType.getField("INSTANCE").get(null);
            Method edit=editorType.getMethod("updateLabel",Context.class,String.class,String.class,String.class);
            File file=new File(external,"NovaRehab/data/aac_items.json"),previous=new File(file.getPath()+".rehab-previous");
            String original="{\"customRoot\":\"keep\",\"items\":[{\"id\":\"water\",\"labelSl\":\"VODA\",\"imagePath\":\"patient/own.png\",\"children\":[\"milk\"],\"placements\":[{\"pageId\":\"page_1\",\"position5x5\":8}]},{\"id\":\"milk\",\"labelUk\":\"МОЛОКО\"}]}";
            write(file,original);
            // Surface the guarded reader's root cause instead of a swallowed editor false.
            Class<?> document=loader.loadClass("com.rehab2.aac.AacDocumentStore");
            Object storage=document.getMethod("store",File.class,boolean.class).invoke(document.getField("INSTANCE").get(null),file,true);
            storage.getClass().getMethod("readWithLegacyBackup").invoke(storage);
            Method publish=storage.getClass().getMethod("commit",byte[].class,byte[].class);
            publish.invoke(storage,original.getBytes("UTF-8"),(original+" ").getBytes("UTF-8"));
            publish.invoke(storage,(original+" ").getBytes("UTF-8"),original.getBytes("UTF-8"));
            check((Boolean)edit.invoke(editor,isolated,"water","sl","MOJA VODA"));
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
            learnedStatistics(loader,isolated,external);
            aiStorage(loader, new File(sandbox,"ai"));
            bundledPages(loader, isolated, external);
            protectedStreams(loader, sandbox);
            pinStore(loader, isolated, privateFiles);
            patientImages(loader, isolated, privateFiles);
            speechCredentials(loader, isolated, privateFiles);
            pairingCredentials(loader, isolated, privateFiles);
            personalizationCredentials(loader, isolated, privateFiles);
            databaseArchive(loader, isolated, sandbox);
            homeTransaction(loader, sandbox);
            String imagePaths=IconPathsAndroidTest.run(owner,loader,new File(sandbox,"icon-paths"));
            String backend=BackendCredentialsAndroidTest.run(owner,loader,new File(sandbox,"backend-credentials"));
            String snapshot=SnapshotAndroidTest.run(owner,loader,new File(sandbox,"snapshot"));
            String legacyZip=LegacyImportAndroidTest.run(owner,loader,new File(sandbox,"legacy-zip"));
            String publication=PublicationAndroidTest.run(owner,loader,new File(sandbox,"publication"));
            return "PASS "+checks+" "+(candidateHash==null?"installed":"verified-candidate")+" APK S0 checks: guarded catalogue and AI edits, previous bytes, corrupt/empty/duplicate/trailing data refusal, missing-with-backup refusal, 100 stable ordering repetitions; isolated synthetic UID; "+imagePaths+"; "+backend+"; "+snapshot+"; "+publication+"; "+legacyZip;
        } finally {
            for(String name:preferences)owner.getSharedPreferences(name,0).edit().clear().commit();
            cleanup(sandbox);cleanup(external);
        }
    }

    static void learnedStatistics(ClassLoader loader,final Context c,File external)throws Exception {
        Class<?> patient=loader.loadClass("com.rehab2.patient.PatientImageStore");
        Object patients=patient.getConstructor(File.class).newInstance(new File(c.getNoBackupFilesDir(),"aac-patients"));
        String id=(String)patient.getMethod("currentPatientId").invoke(patients);
        c.getSharedPreferences("aac_ai_v1",0).edit().putBoolean("usage_observation."+id,true).commit();
        Class<?> usage=loader.loadClass("com.rehab2.aac.AacUsageStats"),memory=loader.loadClass("com.rehab2.aac.AacMemoryEngine");
        final Object usageApi=usage.getField("INSTANCE").get(null),memoryApi=memory.getField("INSTANCE").get(null);
        final Method recordUse=usage.getMethod("recordUse",Context.class,String.class,long.class),recordTransition=memory.getMethod("recordTransition",Context.class,String.class,String.class);
        File usageFile=new File(external,"NovaRehab/data/aac_usage_stats.json"),memoryFile=(File)memory.getMethod("memoryFile",Context.class).invoke(memoryApi,c);
        write(usageFile,"{\"custom\":\"keep\",\"items\":[{\"itemId\":\"tea\",\"useCount\":7,\"lastUsedAt\":1,\"custom\":\"keep\"}]}");
        write(memoryFile,"{\"food\":{\"tea\":{\"count\":7,\"lastUsedAt\":1,\"custom\":\"keep\"}}}");
        final java.util.concurrent.atomic.AtomicInteger failures=new java.util.concurrent.atomic.AtomicInteger();
        List<Thread> workers=new ArrayList<>();
        for(int i=0;i<4;i++){Thread worker=new Thread(new Runnable(){public void run(){try{for(int j=0;j<20;j++){
            if(!(Boolean)recordUse.invoke(usageApi,c,"tea",2L))failures.incrementAndGet();
            if(!(Boolean)recordTransition.invoke(memoryApi,c,"food","tea"))failures.incrementAndGet();
        }}catch(Exception e){failures.incrementAndGet();}}});workers.add(worker);worker.start();}
        for(Thread worker:workers){worker.join(30000);check(!worker.isAlive());}check(failures.get()==0);
        JSONObject observed=new JSONObject(new String(read(usageFile),"UTF-8")),transition=new JSONObject(new String(read(memoryFile),"UTF-8")).getJSONObject("food").getJSONObject("tea");
        check(observed.getString("custom").equals("keep"));check(observed.getJSONArray("items").getJSONObject(0).getInt("useCount")==87);
        check(observed.getJSONArray("items").getJSONObject(0).getString("custom").equals("keep"));check(transition.getInt("count")==87&&transition.getString("custom").equals("keep"));
        final Method later=usage.getMethod("recordUseLater",Context.class,String.class);
        final java.util.concurrent.CountDownLatch returned=new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicReference<Throwable> asyncFailure=new java.util.concurrent.atomic.AtomicReference<>();
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable(){public void run(){
            try{later.invoke(usageApi,c,"tea");}catch(Throwable e){asyncFailure.set(e);}finally{returned.countDown();}
        }});
        check(returned.await(5,java.util.concurrent.TimeUnit.SECONDS)&&asyncFailure.get()==null);
        long deadline=android.os.SystemClock.elapsedRealtime()+5000;int count=0;
        do {count=new JSONObject(new String(read(usageFile),"UTF-8")).getJSONArray("items").getJSONObject(0).getInt("useCount");if(count==88)break;Thread.sleep(20);}while(android.os.SystemClock.elapsedRealtime()<deadline);
        check(count==88);
        // Deterministic profile switch after permission capture but before writer identity lock.
        Class<?> images=loader.loadClass("com.rehab2.aac.AacPatientImages");
        final Object profiles=images.getMethod("profiles",Context.class).invoke(images.getField("INSTANCE").get(null),c);
        final Method select=profiles.getClass().getMethod("selectPatient",String.class);
        final String other=(String)profiles.getClass().getMethod("createPatient",byte[].class).invoke(profiles,(Object)"{\"name\":\"synthetic stats target\"}".getBytes("UTF-8"));
        final String capturedKey="usage_observation."+id;
        c.getSharedPreferences("aac_ai_v1",0).edit().putBoolean("usage_observation."+other,false).commit();
        final java.util.concurrent.atomic.AtomicBoolean switchNow=new java.util.concurrent.atomic.AtomicBoolean();
        Context switching=new ContextWrapper(c){@Override public SharedPreferences getSharedPreferences(String name,int mode){
            final SharedPreferences prefs=super.getSharedPreferences(name,mode);
            if(!name.equals("aac_ai_v1"))return prefs;
            return (SharedPreferences)Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},new InvocationHandler(){
                public Object invoke(Object proxy,Method method,Object[] args)throws Throwable {
                    Object value=method.invoke(prefs,args);
                    if(method.getName().equals("getBoolean")&&args[0].equals(capturedKey)&&switchNow.compareAndSet(true,false))select.invoke(profiles,other);
                    return value;
                }
            });
        }};
        byte[] originalUsage=read(usageFile),originalMemory=read(memoryFile);
        for(boolean use:new boolean[]{true,false}) {
            select.invoke(profiles,id);switchNow.set(true);
            check(!(Boolean)(use?recordUse.invoke(usageApi,switching,"tea",3L):recordTransition.invoke(memoryApi,switching,"food","tea")));
            check(!switchNow.get());check(Arrays.equals(originalUsage,read(usageFile))&&Arrays.equals(originalMemory,read(memoryFile)));
            check(!new File(c.getNoBackupFilesDir(),"aac-patients/"+other+"/aac_usage_stats.json").exists());
            check(!new File(c.getNoBackupFilesDir(),"aac-patients/"+other+"/aac_memory.json").exists());
        }
        select.invoke(profiles,id);
        for(File file:Arrays.asList(usageFile,memoryFile)) {
            File previous=new File(file+".rehab-previous");check(previous.isFile());byte[] retained=read(previous);
            for(String corrupt:Arrays.asList("", "{broken", "[]", "{} trailing", file.equals(usageFile)?"{\"items\":[{\"itemId\":\"tea\"}]}":"{\"food\":{\"tea\":null}}")) {
                write(file,corrupt);Object result=file.equals(usageFile)?recordUse.invoke(usageApi,c,"tea",3L):recordTransition.invoke(memoryApi,c,"food","tea");
                check(!(Boolean)result);check(Arrays.equals(read(file),corrupt.getBytes("UTF-8")));check(Arrays.equals(read(previous),retained));
            }
            check(file.delete());Object result=file.equals(usageFile)?recordUse.invoke(usageApi,c,"tea",3L):recordTransition.invoke(memoryApi,c,"food","tea");
            check(!(Boolean)result&&!file.exists());check(Arrays.equals(read(previous),retained));
        }
    }
    static void homeTransaction(final ClassLoader loader,File root)throws Exception {
        final File dir=new File(root,"home/data"),items=new File(dir,"aac_items.json"),dom=new File(dir,"profiles/dom.json");
        byte[] beforeItems="{\"items\":[{\"id\":\"personal\",\"imagePath\":\"patient/original.png\",\"priority\":7}]}".getBytes("UTF-8");
        byte[] afterItems="{\"items\":[{\"id\":\"personal\",\"imagePath\":\"patient/original.png\",\"priority\":7,\"labelSl\":\"MOJE\"}]}".getBytes("UTF-8");
        byte[] beforeDom="{\"itemIds\":[\"personal\"],\"language\":\"uk\"}".getBytes("UTF-8"),afterDom="{\"itemIds\":[\"personal\"],\"language\":\"uk\",\"custom\":true}".getBytes("UTF-8");
        write(items,new String(beforeItems,"UTF-8"));write(dom,new String(beforeDom,"UTF-8"));
        Class<?> api=loader.loadClass("com.rehab2.aac.AacHomeTransaction");Object instance=api.getField("INSTANCE").get(null);
        Method commit=api.getMethod("commit",File.class,File.class,byte[].class,byte[].class,byte[].class,byte[].class),recover=api.getMethod("recover",File.class);
        Class<?> stores=loader.loadClass("com.rehab2.aac.AacDocumentStore");Object storeApi=stores.getField("INSTANCE").get(null);
        Map<String,Object> docs=new HashMap<>();docs.put("items",stores.getMethod("store",File.class,boolean.class).invoke(storeApi,items,true));docs.put("dom",stores.getMethod("store",File.class,boolean.class).invoke(storeApi,dom,false));
        // Replace the target stores' adapter too: failure occurs after DOM publication, before catalogue publication.
        Class<?> storeType=loader.loadClass("com.rehab2.data.RecoverableFileStore"),moveType=loader.loadClass("com.rehab2.data.RecoverableFileStore$AtomicReplace");
        final Method platform=loader.loadClass("com.rehab2.data.PlatformAtomicFiles").getMethod("replace",File.class,File.class);
        Object fail=Proxy.newProxyInstance(loader,new Class[]{moveType},new InvocationHandler(){
            public Object invoke(Object proxy,Method method,Object[] args)throws Throwable {
                if(((File)args[1]).equals(items))throw new IOException("Synthetic catalogue publish failure");
                try{return platform.invoke(null,args);}catch(InvocationTargetException e){throw e.getCause();}
            }
        });
        Field adapter=storeType.getDeclaredField("replace");adapter.setAccessible(true);adapter.set(docs.get("items"),fail);
        Class<?> setType=loader.loadClass("com.rehab2.data.RecoverableFileSet");
        Object set=setType.getConstructor(File.class,Map.class,moveType).newInstance(new File(dir,".home-transaction-v1.bin"),docs,fail);
        Map<String,byte[]> before=new HashMap<>(),after=new HashMap<>();before.put("items",beforeItems);before.put("dom",beforeDom);after.put("items",afterItems);after.put("dom",afterDom);
        denied(setType.getMethod("commit",Map.class,Map.class),set,before,after);
        check(Arrays.equals(read(items),beforeItems)&&Arrays.equals(read(dom),afterDom));
        recover.invoke(instance,items);check(Arrays.equals(read(items),afterItems)&&Arrays.equals(read(dom),afterDom));
        check(Arrays.equals(read(new File(items.getPath()+".rehab-previous")),beforeItems));
        denied(commit,instance,items,dom,beforeItems,beforeDom,afterItems,afterDom);
        check(Arrays.equals(read(items),afterItems)&&Arrays.equals(read(dom),afterDom));
        write(new File(dir,".home-transaction-v1.bin"),"broken");denied(recover,instance,items);
        check(Arrays.equals(read(items),afterItems)&&Arrays.equals(read(dom),afterDom));
    }

    static void pairingCredentials(ClassLoader loader,Context context,File root)throws Exception {
        Class<?> type=loader.loadClass("com.rehab2.calls.CallPairPending");Object api=type.getField("INSTANCE").get(null);
        Method secret=type.getMethod("secret",Context.class,String.class),clear=type.getMethod("clear",Context.class);
        String invite=String.format("%064d",0)+"."+String.format("%048d",1),other=String.format("%064d",2)+"."+String.format("%048d",3);
        File file=new File(root,"call-pair-pending.json");
        String first=(String)secret.invoke(api,context,invite);check(first.matches("[a-f0-9]{64}"));
        byte[] before=read(file);check(!new String(before,"UTF-8").contains(first));
        for(int i=0;i<5;i++)check(first.equals(secret.invoke(api,context,invite)));
        check(Arrays.equals(before,read(file)));
        // Upgrade a real synthetic v1 cipher without a service call or changing its claim.
        java.security.KeyStore keys=java.security.KeyStore.getInstance("AndroidKeyStore");keys.load(null);
        javax.crypto.SecretKey key=(javax.crypto.SecretKey)keys.getKey("novarehab_call_pair_pending",null);
        javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,key);
        byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(invite.getBytes("UTF-8"));StringBuilder hex=new StringBuilder();for(byte b:hash)hex.append(String.format("%02x",b));
        JSONObject legacy=new JSONObject().put("inviteHash",hex.toString()).put("iv",android.util.Base64.encodeToString(cipher.getIV(),android.util.Base64.NO_WRAP))
            .put("secret",android.util.Base64.encodeToString(cipher.doFinal(first.getBytes("UTF-8")),android.util.Base64.NO_WRAP));
        write(file,legacy.toString());check(first.equals(secret.invoke(api,context,invite)));
        check(new JSONObject(new String(read(file),"UTF-8")).getInt("schema")==2);
        clear.invoke(api,context);check(file.isFile());String next=(String)secret.invoke(api,context,invite);check(!first.equals(next));
        before=read(file);write(file,"broken");denied(secret,api,context,other);check(new String(read(file),"UTF-8").equals("broken"));
        try(FileOutputStream output=new FileOutputStream(file)){output.write(before);output.getFD().sync();}
        keys.deleteEntry("novarehab_call_pair_pending");denied(secret,api,context,invite);denied(secret,api,context,other);
        check(!keys.containsAlias("novarehab_call_pair_pending"));check(Arrays.equals(before,read(file)));
    }

    static void personalizationCredentials(ClassLoader loader,Context context,File root)throws Exception {
        Class<?> type=loader.loadClass("com.rehab2.patient.PatientIconPersonalizer");Object instance=type.getConstructor(Context.class).newInstance(context);
        Method read=type.getMethod("configuration"),save=type.getMethod("configure",String.class,String.class);
        File old=new File(root,"personalization-service.json"),sealed=new File(root,"security/personalization-service-v1.bin");
        String token="synthetic-local-token-do-not-use";
        write(old,new JSONObject().put("endpoint","https://example.invalid").put("token",token).put("custom","keep").toString());
        JSONObject value=(JSONObject)read.invoke(instance);check(value.getString("token").equals(token)&&value.getString("custom").equals("keep"));
        check(!old.exists()&&sealed.isFile()&&!new String(S0AndroidTest.read(sealed),"UTF-8").contains(token));
        save.invoke(instance,"https://example.invalid/new",token+"-new");check(((JSONObject)read.invoke(instance)).getString("endpoint").endsWith("/new"));
        byte[] before=S0AndroidTest.read(sealed);denied(save,instance,"http://example.invalid",token);check(Arrays.equals(before,S0AndroidTest.read(sealed)));
        before[before.length-1]^=1;try(FileOutputStream output=new FileOutputStream(sealed)){output.write(before);output.getFD().sync();}
        denied(read,instance);denied(save,instance,"https://example.invalid",token);check(Arrays.equals(before,S0AndroidTest.read(sealed)));
    }

    static void databaseArchive(ClassLoader loader,Context owner,File sandbox)throws Exception {
        final File sourceRoot=new File(sandbox,"database-source"),destinationRoot=new File(sandbox,"database-destination"),badRoot=new File(sandbox,"database-invalid");
        check(sourceRoot.mkdir()&&destinationRoot.mkdir()&&badRoot.mkdir());
        Context sourceContext=new ContextWrapper(owner){@Override public File getNoBackupFilesDir(){return sourceRoot;}};
        Context destinationContext=new ContextWrapper(owner){@Override public File getNoBackupFilesDir(){return destinationRoot;}};
        Context invalidContext=new ContextWrapper(owner){@Override public File getNoBackupFilesDir(){return badRoot;}};
        Class<?> type=loader.loadClass("com.rehab2.data.RehabDatabase");
        Object source=type.getConstructor(Context.class).newInstance(sourceContext);
        Method put=type.getMethod("put",String.class,String.class,String.class,long.class,JSONObject.class),export=type.getMethod("exportPortable",OutputStream.class),restore=type.getMethod("restorePortable",InputStream.class),close=type.getMethod("close");
        String a=UUID.randomUUID().toString(),b=UUID.randomUUID().toString();
        String[] kinds={"state","period","session","result","observation","report","content","sync","archive"};
        for(String patient:new String[]{a,b})for(String kind:kinds) {
            put.invoke(source,patient,kind,"example",0L,new JSONObject().put("text","Čšž / українська").put("source",patient));
            put.invoke(source,patient,kind,"example",1L,new JSONObject().put("text","Čšž / українська").put("source",patient).put("changed",true));
        }
        android.database.sqlite.SQLiteDatabase raw=(android.database.sqlite.SQLiteDatabase)type.getMethod("getWritableDatabase").invoke(source);
        raw.execSQL("INSERT INTO migrations(name,completed) VALUES('synthetic-completed',123)");
        JSONObject snapshot=(JSONObject)type.getMethod("snapshot",String.class).invoke(source,a);
        check(snapshot.getJSONArray("content").length()==1&&snapshot.getJSONArray("sync").length()==1);
        ByteArrayOutputStream original=new ByteArrayOutputStream();export.invoke(source,original);close.invoke(source);
        byte[] bytes=original.toByteArray();
        java.security.KeyStore keys=java.security.KeyStore.getInstance("AndroidKeyStore");keys.load(null);
        keys.deleteEntry("rehab-private-records-v1"); // Inspector-only key: simulate another device's independent Keystore.
        Object destination=type.getConstructor(Context.class).newInstance(destinationContext);
        try {
            restore.invoke(destination,new ByteArrayInputStream(bytes));
            ByteArrayOutputStream actual=new ByteArrayOutputStream();export.invoke(destination,actual);
            check(Arrays.equals(bytes,actual.toByteArray()));
            denied(restore,destination,new ByteArrayInputStream(bytes));
            actual.reset();export.invoke(destination,actual);check(Arrays.equals(bytes,actual.toByteArray()));
            for(String patient:new String[]{a,b})for(String kind:kinds) {
                List<?> records=(List<?>)type.getMethod("list",String.class,String.class).invoke(destination,patient,kind);
                check(records.size()==1);Object record=records.get(0);
                check((Long)record.getClass().getMethod("getRevision").invoke(record)==2L);
            }
        }finally{close.invoke(destination);}
        Object invalid=type.getConstructor(Context.class).newInstance(invalidContext);
        try {
            for(byte[] malformed:new byte[][]{Arrays.copyOf(bytes,bytes.length-1),Arrays.copyOf(bytes,bytes.length+1),new byte[]{0,0,0,0}}) {
                denied(restore,invalid,new ByteArrayInputStream(malformed));
                android.database.sqlite.SQLiteDatabase checkDb=(android.database.sqlite.SQLiteDatabase)type.getMethod("getReadableDatabase").invoke(invalid);
                for(String table:new String[]{"patients","records","migrations"})try(android.database.Cursor cursor=checkDb.rawQuery("SELECT COUNT(*) FROM "+table,null)){check(cursor.moveToFirst()&&cursor.getInt(0)==0);}
            }
            restore.invoke(invalid,new ByteArrayInputStream(bytes));ByteArrayOutputStream recovered=new ByteArrayOutputStream();export.invoke(invalid,recovered);
            check(Arrays.equals(bytes,recovered.toByteArray()));
        }finally{close.invoke(invalid);}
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
        Method load=type.getMethod("read"),save=type.getMethod("save",JSONObject.class),snapshotRead=type.getMethod("readSnapshot");
        check(load.invoke(store)==null);
        String marker="synthetic-provider-secret-not-a-real-key";
        File legacy=new File(privateFiles,"NovaRehab2/aac/config/speech_api.json");
        JSONObject expected=new JSONObject().put("apiKey",marker).put("voiceId","echo").put("speed",0.75).put("enabled",true).put("customSetting","preserved");
        write(legacy,expected.toString());write(new File(legacy.getPath()+".bak"),expected.toString());
        byte[] oldSource=read(legacy);
        for(int i=0;i<2;i++)check(((JSONObject)snapshotRead.invoke(store)).toString().equals(expected.toString()));
        check(Arrays.equals(oldSource,read(legacy)));check(Arrays.equals(oldSource,read(new File(legacy.getPath()+".bak"))));
        check(!new File(privateFiles,"security/speech-provider-v1.bin").exists());
        JSONObject migrated=(JSONObject)load.invoke(store);
        check(migrated.toString().equals(expected.toString()));check(!legacy.exists());check(!new File(legacy.getPath()+".bak").exists());
        File encrypted=new File(privateFiles,"security/speech-provider-v1.bin");
        check(encrypted.isFile());check(!new String(read(encrypted),"UTF-8").contains(marker));
        byte[] sourceCipher=read(encrypted);check(((JSONObject)snapshotRead.invoke(store)).toString().equals(expected.toString()));check(Arrays.equals(sourceCipher,read(encrypted)));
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
        // A proven owner can recover even when normal guarded reads correctly refuse
        // an empty file, a missing current generation, or an oversized damaged record.
        for(int variant=0;variant<3;variant++) {
            byte[] retained=read(file);
            if(variant==0)write(file,"");
            else if(variant==1){try(FileOutputStream previous=new FileOutputStream(file.getPath()+".rehab-previous")){previous.write(retained);previous.getFD().sync();}check(file.delete());}
            else {try(FileOutputStream output=new FileOutputStream(file)){output.write(new byte[16385]);output.getFD().sync();}}
            denied(initialized,reopened);
            set.invoke(reopened,null,next);check((Boolean)initialized.invoke(reopened));
            Object verified=verify.invoke(reopened,"admin",next);check((Boolean)verified.getClass().getMethod("getAccepted").invoke(verified));
            check(file.getParentFile().listFiles().length>=2);
        }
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
