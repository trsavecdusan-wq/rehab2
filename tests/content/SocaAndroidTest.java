package com.novarehab.ui850;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import java.io.*;
import java.lang.reflect.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Runs installed app classes under the inspector UID; never the patient's storage. */
public final class SocaAndroidTest {
    /** Focused review parser regression. Exact signed classes, isolated UID, no patient writes. */
    public static String reviewDocument(Context owner,String candidateHash)throws Exception {
        File stage=new File(owner.getCacheDir(),"graphic-review-"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("Stage");
        try {
            ClassLoader loader=VerifiedCandidate.load(owner,candidateHash,stage);
            Class<?> type=loader.loadClass("com.rehab2.aac.AacGraphicReview");Object api=type.getField("INSTANCE").get(null);
            Method parse=type.getMethod("parse",byte[].class,Set.class);
            String sha=String.join("",Collections.nCopies(64,"a"));
            JSONObject row=new JSONObject().put("concept","bread").put("source","soca_bread").put("image","soca_bread").put("illustratedHash",sha).put("realisticHash","");
            JSONObject root=new JSONObject().put("schema",1).put("format","rehab-graphic-review").put("collection",sha).put("bindings",new JSONArray().put(row));
            Set<String> known=Collections.singleton("bread");int passed=0;
            Object proposal=parse.invoke(api,root.toString().getBytes("UTF-8"),known);
            if(((List<?>)proposal.getClass().getMethod("getBindings").invoke(proposal)).size()!=1)throw new AssertionError("Review count");passed++;
            List<byte[]> rejected=new ArrayList<>();
            rejected.add(root.toString().replace("\"bread\"","\"unknown\"").getBytes("UTF-8"));
            rejected.add(new JSONObject(root.toString()).put("bindings",new JSONArray().put(row).put(row)).toString().getBytes("UTF-8"));
            rejected.add(root.toString().replace("soca_bread","../bad").getBytes("UTF-8"));
            rejected.add(root.toString().replace(sha,"bad-hash").getBytes("UTF-8"));
            rejected.add((root.toString()+" {}").getBytes("UTF-8"));
            rejected.add(new byte[]{(byte)0xc3,(byte)0x28});
            rejected.add(new byte[262145]);
            for(byte[] bytes:rejected) {
                try {parse.invoke(api,bytes,known);throw new AssertionError("Unsafe review accepted");}
                catch(InvocationTargetException expected){passed++;}
            }
            final File privateRoot=new File(stage,"private");if(!privateRoot.mkdir())throw new IOException("Private fixture");
            final android.content.SharedPreferences pref=owner.getSharedPreferences("graphic-review-"+stage.getName(),Context.MODE_PRIVATE);
            Context isolated=new ContextWrapper(owner){
                @Override public File getNoBackupFilesDir(){return privateRoot;}
                @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){return pref;}
            };
            try {
                Class<?> presentation=loader.loadClass("com.rehab2.aac.AacIconPresentation");Object display=presentation.getField("INSTANCE").get(null);
                Method visible=presentation.getMethod("urgentBar",Context.class),save=presentation.getMethod("saveUrgentBar",Context.class,String.class,boolean.class);
                if(!Boolean.FALSE.equals(visible.invoke(display,isolated)))throw new AssertionError("Reserve bar default changed");passed++;
                Class<?> images=loader.loadClass("com.rehab2.aac.AacPatientImages");Object store=images.getMethod("store",Context.class).invoke(images.getField("INSTANCE").get(null),isolated);
                String patient=(String)store.getClass().getMethod("currentPatientId").invoke(store);
                save.invoke(display,isolated,patient,true);
                if(!Boolean.TRUE.equals(visible.invoke(display,isolated)))throw new AssertionError("Enabled bar not shown");passed++;
                save.invoke(display,isolated,patient,false);
                if(!Boolean.FALSE.equals(visible.invoke(display,isolated)))throw new AssertionError("Hidden help setting lost");passed++;
                try {save.invoke(display,isolated,UUID.randomUUID().toString(),true);throw new AssertionError("Wrong patient accepted");}
                catch(InvocationTargetException expected){passed++;}
                save.invoke(display,isolated,patient,true);
                String other=(String)store.getClass().getMethod("createPatient").invoke(store);
                store.getClass().getMethod("selectPatient",String.class).invoke(store,other);
                if(!Boolean.FALSE.equals(visible.invoke(display,isolated)))throw new AssertionError("Help leaked across patients");passed++;
                store.getClass().getMethod("selectPatient",String.class).invoke(store,patient);
                if(!Boolean.TRUE.equals(visible.invoke(display,isolated)))throw new AssertionError("Patient choice not retained");passed++;
                pref.edit().putString("urgent_bar_"+patient,"wrong type").commit();
                if(!Boolean.TRUE.equals(visible.invoke(display,isolated)))throw new AssertionError("Corrupt preference removed help");passed++;
            } finally {pref.edit().clear().commit();}
            return "PASS "+passed+" graphic review and optional help regressions; no real patient changes";
        } finally {S0AndroidTest.cleanup(stage);}
    }
    static int checks;
    static void check(boolean value)throws Exception{checks++;if(!value)throw new Exception("Soca check "+checks);}
    static String hash(byte[] bytes)throws Exception {StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))s.append(String.format(Locale.ROOT,"%02x",b));return s.toString();}
    static File archive(File root,Map<String,byte[]> files)throws Exception {
        return archive(root,files,1);
    }
    static File archive(File root,Map<String,byte[]> files,int schema)throws Exception {
        JSONObject hashes=new JSONObject();for(Map.Entry<String,byte[]> e:files.entrySet())hashes.put(e.getKey(),hash(e.getValue()));
        Map<String,byte[]> all=new LinkedHashMap<>(files);all.put("manifest.json",new JSONObject().put("schema",schema).put("files",hashes).toString().getBytes("UTF-8"));
        File zip=new File(root,"input-"+UUID.randomUUID()+".zip");
        try(ZipOutputStream output=new ZipOutputStream(new FileOutputStream(zip))){for(Map.Entry<String,byte[]> e:all.entrySet()){output.putNextEntry(new ZipEntry(e.getKey()));output.write(e.getValue());output.closeEntry();}}
        return zip;
    }
    static void cleanup(File dir){if(dir.isDirectory()){File[] children=dir.listFiles();if(children!=null)for(File f:children)cleanup(f);}dir.delete();}
    /** Real user-supplied data, but only within this inspector UID. Retained for an
     * offline preview/restart check; never accesses REHAB's storage or active catalogue. */
    public static String importPreview(Context owner,String candidateHash,String archiveHash)throws Exception {
        check(archiveHash!=null&&archiveHash.matches("[a-f0-9]{64}"));
        File input=new File(owner.getExternalFilesDir(null),"soca06-preview.zip");
        check(input.isFile()&&input.length()>0&&input.length()<=256L*1024*1024);
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream stream=new FileInputStream(input)){byte[] buffer=new byte[65536];int n;while((n=stream.read(buffer))!=-1)digest.update(buffer,0,n);}
        StringBuilder actual=new StringBuilder();for(byte b:digest.digest())actual.append(String.format(Locale.ROOT,"%02x",b));
        check(actual.toString().equals(archiveHash));
        final File external=new File(owner.getExternalFilesDir(null),"soca06-isolated-preview");check(external.isDirectory()||external.mkdir());
        Context context=new ContextWrapper(owner){@Override public File getExternalFilesDir(String ignored){return external;}};
        File cache=new File(owner.getCacheDir(),"soca06-reader-"+UUID.randomUUID());check(cache.mkdir());
        try {
            ClassLoader loader=VerifiedCandidate.load(owner,candidateHash,cache);
            Class<?> type=loader.loadClass("com.rehab2.aac.AacSocaCollection");Object api=type.getField("INSTANCE").get(null);
            Method importer=type.getMethod("importFile",Context.class,File.class);
            Object result=importer.invoke(api,context,input);String id=(String)result.getClass().getMethod("getId").invoke(result);
            check(((Integer)result.getClass().getMethod("getSymbols").invoke(result))==413);
            File collection=new File(external,"NovaRehab/ContentPacks/URI_SOCA_06/"+id);
            check(new File(collection,"ILLUSTRATED").list().length==378);
            check(new File(collection,"REALISTIC").list().length==378);
            check(new File(collection,"REFERENCES").list().length==413);
            check(!new File(external,"NovaRehab/data/aac_items.json").exists());
            return "PASS real collection 413 meanings / 378 A / 378 B / 413 references; decoded and hash-verified; inactive inspector-only; id="+id;
        }finally{cleanup(cache);}
    }
    public static String run(Context original)throws Exception {
        return run(original,null);
    }
    public static String run(Context original,String candidateHash)throws Exception {
        checks=0;
        final File sandbox=new File(original.getCacheDir(),"soca-native-"+UUID.randomUUID());check(sandbox.mkdirs());
        final File external=new File(original.getExternalFilesDir(null),"soca-native-"+UUID.randomUUID());check(external.mkdirs());
        final File patientPrivate=new File(sandbox,"patient-private");check(patientPrivate.mkdir());
        Context context=new ContextWrapper(original){@Override public File getExternalFilesDir(String type){return external;}@Override public File getCacheDir(){return sandbox;}@Override public File getNoBackupFilesDir(){return patientPrivate;}};
        try {
            ClassLoader loader=candidateHash==null?new dalvik.system.PathClassLoader(original.getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,SocaAndroidTest.class.getClassLoader()):VerifiedCandidate.load(original,candidateHash,sandbox);
            Class<?> type=loader.loadClass("com.rehab2.aac.AacSocaCollection");Object api=type.getField("INSTANCE").get(null);
            Method importFile=type.getMethod("importFile",Context.class,File.class);
            Bitmap bitmap=Bitmap.createBitmap(16,16,Bitmap.Config.ARGB_8888);bitmap.eraseColor(0xff00aaff);
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes);bitmap.recycle();byte[] image=bytes.toByteArray();
            Map<String,byte[]> files=new LinkedHashMap<>();JSONArray symbols=new JSONArray();
            for(int i=0;i<413;i++) {
                String id="soca_synthetic_"+i,path="Original/"+id+".png";files.put(path,image);
                symbols.put(new JSONObject().put("id",id).put("original_path",path).put("original_sha256",hash(image))
                    .put("target_concept_id",JSONObject.NULL).put("activation","PREVIEW_ONLY").put("semantic_acceptance","PENDING")
                    .put("labels",new JSONObject().put("sl","ČŠŽ").put("uk","Її Єє Ґґ"))
                    .put("speech",new JSONObject().put("sl","Vodo, prosim.").put("uk","Води, будь ласка.")));
            }
            JSONObject catalog=new JSONObject().put("schema",1).put("collection","URI_SOCA").put("activation","PREVIEW_ONLY").put("symbols",symbols);
            files.put("catalog.json",catalog.toString().getBytes("UTF-8"));File input=archive(sandbox,files);
            File personal=new File(external,"personal.png");try(FileOutputStream out=new FileOutputStream(personal)){out.write(image);}
            Object result=importFile.invoke(api,context,input);check(((Integer)result.getClass().getMethod("getSymbols").invoke(result))==413);
            String id=(String)result.getClass().getMethod("getId").invoke(result);
            Object repeated=importFile.invoke(api,context,input);check(id.equals(repeated.getClass().getMethod("getId").invoke(repeated)));
            File collectionRoot=new File(external,"NovaRehab/ContentPacks/URI_SOCA");check(collectionRoot.listFiles().length==1);
            // Framework container aliases are valid; links introduced below that boundary are not.
            final File alias=new File(sandbox,"framework-alias");android.system.Os.symlink(external.getCanonicalPath(),alias.getPath());
            Context aliased=new ContextWrapper(context){@Override public File getExternalFilesDir(String ignored){return alias;}};
            Object throughAlias=importFile.invoke(api,aliased,input);check(id.equals(throughAlias.getClass().getMethod("getId").invoke(throughAlias)));
            check(alias.delete());
            final File other=new File(sandbox,"other-container");check(other.mkdir());
            File outside=new File(sandbox,"must-stay-empty");check(outside.mkdir());
            File nestedLink=new File(other,"NovaRehab");android.system.Os.symlink(outside.getCanonicalPath(),nestedLink.getPath());
            Context linked=new ContextWrapper(context){@Override public File getExternalFilesDir(String ignored){return other;}};
            try {importFile.invoke(api,linked,input);throw new Exception("Nested link accepted");}catch(InvocationTargetException expected){checks++;}
            check(outside.listFiles().length==0);check(nestedLink.delete());
            File kept=new File(collectionRoot,id+"/catalog.json");byte[] keptBytes=read(kept);
            check(new String(keptBytes,"UTF-8").contains("Її Єє Ґґ"));check(Arrays.equals(read(personal),image));
            check(!new File(external,"NovaRehab/data/aac_items.json").exists());
            // Unreviewed activation, wrong labels, non-images, missing rows, repeated IDs all fail before promotion.
            for(int bad=0;bad<6;bad++) {
                JSONObject changed=new JSONObject(catalog.toString());Map<String,byte[]> payload=new LinkedHashMap<>(files);
                JSONObject first=changed.getJSONArray("symbols").getJSONObject(0);
                if(bad==0)changed.put("activation","ACTIVE");
                if(bad==1)first.put("target_concept_id","pain");
                if(bad==2)first.getJSONObject("labels").put("uk","");
                if(bad==3) {byte[] invalid="not a png".getBytes("UTF-8");payload.put("Original/soca_synthetic_0.png",invalid);first.put("original_sha256",hash(invalid));}
                if(bad==4)changed.put("symbols",new JSONArray());
                if(bad==5)changed.getJSONArray("symbols").put(1,new JSONObject(first.toString()));
                payload.put("catalog.json",changed.toString().getBytes("UTF-8"));
                try {importFile.invoke(api,context,archive(sandbox,payload));throw new Exception("Invalid collection accepted "+bad);}
                catch(InvocationTargetException expected){checks++;}
                check(collectionRoot.listFiles().length==1);check(Arrays.equals(read(kept),keptBytes));
            }
            // Cached files survive a fresh app adapter invocation; corrupt originals are not replaced silently.
            File storedImage=new File(collectionRoot,id+"/Original/soca_synthetic_0.png");try(FileOutputStream out=new FileOutputStream(storedImage)){out.write(7);}
            try {importFile.invoke(api,context,input);throw new Exception("Corrupt local collection accepted");}catch(InvocationTargetException expected){checks++;}
            check(read(storedImage).length==1);check(Arrays.equals(read(personal),image));
            modern(context,external,sandbox,api,importFile,image,loader);
            return "PASS "+checks+" installed-APK checks: 413 PNG decode/import, SL/UK, idempotency, inactive-only, corrupt storage, no patient mutation; synthetic UID";
        } finally {cleanup(sandbox);cleanup(external);}
    }

    static void modern(Context context,File external,File sandbox,Object api,Method importFile,byte[] image,ClassLoader loader)throws Exception {
        Map<String,byte[]> files=new LinkedHashMap<>();JSONArray symbols=new JSONArray();
        for(int i=0;i<413;i++) {
            String id="soca_synthetic_"+i,shared="soca_synthetic_"+(i%378);
            JSONObject row=new JSONObject().put("id",id).put("shared_image_id",shared).put("target_concept_id",JSONObject.NULL)
                .put("activation","PREVIEW_ONLY").put("semantic_acceptance","PENDING")
                .put("labels",new JSONObject().put("sl","ČŠŽ").put("uk","Її Єє Ґґ"))
                .put("speech",new JSONObject().put("sl","Vodo, prosim.").put("uk","Води, будь ласка."));
            for(String field:Arrays.asList("illustrated","realistic","reference")) {
                String path=(field.equals("reference")?"REFERENCES/"+id:field.toUpperCase(Locale.ROOT)+"/"+shared)+".png";
                files.put(path,image);row.put(field+"_path",path).put(field+"_sha256",hash(image));
            }
            symbols.put(row);
        }
        JSONObject catalog=new JSONObject().put("schema",2).put("collection","URI_SOCA_06").put("activation","PREVIEW_ONLY").put("symbols",symbols);
        files.put("catalog.json",catalog.toString().getBytes("UTF-8"));File input=archive(sandbox,files,2);
        Object result=importFile.invoke(api,context,input);check(((Integer)result.getClass().getMethod("getSymbols").invoke(result))==413);
        String id=(String)result.getClass().getMethod("getId").invoke(result);File root=new File(external,"NovaRehab/ContentPacks/URI_SOCA_06"),stored=new File(root,id);
        check(new File(stored,"ILLUSTRATED").listFiles().length==378);check(new File(stored,"REALISTIC").listFiles().length==378);check(new File(stored,"REFERENCES").listFiles().length==413);
        Object repeated=importFile.invoke(api,context,input);check(id.equals(repeated.getClass().getMethod("getId").invoke(repeated)));
        for(int variant=0;variant<5;variant++) {
            JSONObject changed=new JSONObject(catalog.toString());JSONObject row=changed.getJSONArray("symbols").getJSONObject(0);
            Map<String,byte[]> bad=new LinkedHashMap<>(files);
            if(variant==0)row.put("target_concept_id","pain");
            if(variant==1)row.put("shared_image_id","soca_missing");
            if(variant==2)row.put("illustrated_path","ILLUSTRATED/soca_synthetic_1.png");
            if(variant==3)row.getJSONObject("labels").put("uk","");
            if(variant==4)bad.put("unindexed.png",image);
            bad.put("catalog.json",changed.toString().getBytes("UTF-8"));
            try{importFile.invoke(api,context,archive(sandbox,bad,2));throw new Exception("Invalid styles accepted "+variant);}catch(InvocationTargetException expected){checks++;}
            check(root.listFiles().length==1);
        }
        check(!new File(external,"NovaRehab/data/aac_items.json").exists());
        styles(context,loader,stored,id,image);
    }

    static void styles(Context context,ClassLoader loader,File collection,String collectionId,byte[] image)throws Exception {
        Class<?> patientType=loader.loadClass("com.rehab2.patient.PatientImageStore");
        Object patients=patientType.getConstructor(File.class).newInstance(new File(context.getNoBackupFilesDir(),"aac-patients"));
        String patient=(String)patientType.getMethod("currentPatientId").invoke(patients);
        Class<?> adapter=loader.loadClass("com.rehab2.aac.AacGraphicStyles");Object api=adapter.getField("INSTANCE").get(null);
        Class<?> snapshot=loader.loadClass("com.rehab2.content.GraphicStyleStore$Snapshot"),state=loader.loadClass("com.rehab2.content.GraphicStyleStore$State"),
            binding=loader.loadClass("com.rehab2.content.GraphicStyleStore$Binding"),style=loader.loadClass("com.rehab2.content.GraphicStylePolicy$Style"),
            prefs=loader.loadClass("com.rehab2.content.GraphicStylePolicy$Preferences");
        Object before=adapter.getMethod("snapshot",Context.class,String.class).invoke(api,context,patient);
        File selectedFile=new File(context.getNoBackupFilesDir(),"aac-patients/"+patient+"/graphic-styles-v1.bin");check(!selectedFile.exists());
        Object drawn=Enum.valueOf((Class)style,"SOCA_DRAWN_A"),photo=Enum.valueOf((Class)style,"SOCA_PHOTO_B");
        Map<String,Object> category=new HashMap<>();category.put("food",photo);
        Object preferences=prefs.getConstructor(style,Map.class,Map.class).newInstance(drawn,category,Collections.emptyMap());
        Object mapping=binding.getConstructor(String.class,String.class,String.class,String.class,String.class)
            .newInstance("yes","soca_synthetic_0","soca_synthetic_0",hash(image),hash(image));
        Object proposed=state.getConstructor(String.class,String.class,boolean.class,prefs,Collection.class)
            .newInstance(patient,collectionId,true,preferences,Arrays.asList(mapping));
        Method save=adapter.getMethod("saveReviewed",Context.class,String.class,snapshot,state);
        Object current=save.invoke(api,context,patient,before,proposed);check(selectedFile.isFile());byte[] selectedBytes=read(selectedFile);
        Method resolve=loader.loadClass("com.rehab2.content.GraphicStyleStore").getMethod("resolve",state,String.class,List.class,boolean.class,boolean.class,File.class);
        Object selectedState=snapshot.getField("state").get(current);
        File selected=(File)resolve.invoke(null,selectedState,"yes",Collections.emptyList(),false,false,collection.getParentFile());
        check(selected.getParentFile().getName().equals("ILLUSTRATED"));check(Arrays.equals(read(selected),image));
        File categorized=(File)resolve.invoke(null,selectedState,"yes",Arrays.asList("food"),false,false,collection.getParentFile());
        check(categorized.getParentFile().getName().equals("REALISTIC"));
        check(resolve.invoke(null,selectedState,"yes",Collections.emptyList(),true,false,collection.getParentFile())==null);
        // Build a synthetic concept with the real catalogue parser, independent of the
        // older installed APK's language assets. No patient catalogue is loaded/written.
        Class<?> parser=loader.loadClass("com.rehab2.aac.AacLocalJsonLoader"),itemType=loader.loadClass("com.rehab2.aac.AacItem");
        Method parse=parser.getDeclaredMethod("parseItem",JSONObject.class,int.class);parse.setAccessible(true);
        Object item=parse.invoke(parser.getField("INSTANCE").get(null),new JSONObject().put("id","yes").put("labelSl","DA")
            .put("imagePath","").put("iconSource","SYSTEM").put("actionType","SPEAK").put("targetPageId",""),0);
        check(item!=null);String unchanged=item.toString();
        Method androidResolve=adapter.getMethod("resolve",Context.class,itemType,List.class);
        File nativeSelected=(File)androidResolve.invoke(api,context,item,Collections.emptyList());check(selected.equals(nativeSelected));
        check(categorized.equals(androidResolve.invoke(api,context,item,Arrays.asList("food"))));
        // Legacy personal paths are protected even when the old catalogue omitted
        // userEdited and still calls the source SYSTEM. Do not open those paths.
        for(String path:Arrays.asList("custom/photo.png","/storage/emulated/0/photo.png","content://synthetic/photo","personal/photo.png")) {
            Object legacy=parse.invoke(parser.getField("INSTANCE").get(null),new JSONObject().put("id","yes").put("labelSl","DA")
                .put("imagePath",path).put("iconSource","SYSTEM").put("actionType","SPEAK").put("targetPageId",""),0);
            check(legacy!=null);check(androidResolve.invoke(api,context,legacy,Collections.emptyList())==null);
        }
        // A missing personal photo still protects its explicit binding from a new style.
        Class<?> validator=loader.loadClass("com.rehab2.patient.PatientImageStore$Validator");
        Object valid=Proxy.newProxyInstance(loader,new Class[]{validator},new InvocationHandler(){public Object invoke(Object proxy,Method method,Object[] args){return true;}});
        File personal=(File)patientType.getMethod("importImage",String.class,String.class,String.class,InputStream.class,validator)
            .invoke(patients,patient,"yes","png",new ByteArrayInputStream(image),valid);
        check(androidResolve.invoke(api,context,item,Collections.emptyList())==null);check(personal.delete());
        check(androidResolve.invoke(api,context,item,Collections.emptyList())==null);
        patientType.getMethod("clearBinding",String.class,String.class).invoke(patients,patient,"yes");
        check(selected.equals(androidResolve.invoke(api,context,item,Collections.emptyList())));check(unchanged.equals(item.toString()));
        try{save.invoke(api,context,patient,before,proposed);throw new Exception("Stale style accepted");}catch(InvocationTargetException expected){checks++;}
        check(Arrays.equals(read(selectedFile),selectedBytes));
        Object disabled=state.getConstructor(String.class,String.class,boolean.class,prefs,Collection.class)
            .newInstance(patient,collectionId,false,preferences,Arrays.asList(mapping));
        Object off=save.invoke(api,context,patient,current,disabled);
        check(resolve.invoke(null,snapshot.getField("state").get(off),"yes",Collections.emptyList(),false,false,collection.getParentFile())==null);
        Object restored=adapter.getMethod("restorePrevious",Context.class,String.class,snapshot).invoke(api,context,patient,off);
        check(state.getField("enabled").getBoolean(snapshot.getField("state").get(restored)));
        String other=(String)patientType.getMethod("createPatient").invoke(patients);patientType.getMethod("selectPatient",String.class).invoke(patients,other);
        try{save.invoke(api,context,patient,restored,disabled);throw new Exception("Wrong patient style accepted");}catch(InvocationTargetException expected){checks++;}
        check(Arrays.equals(read(selectedFile),selectedBytes));
        check(!new File(context.getNoBackupFilesDir(),"aac-patients/"+other+"/graphic-styles-v1.bin").exists());
        check(!new File(context.getExternalFilesDir(null),"NovaRehab/data/aac_items.json").exists());
    }
    static byte[] read(File file)throws Exception {try(InputStream input=new FileInputStream(file);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=input.read(b))!=-1)out.write(b,0,n);return out.toByteArray();}}
}
