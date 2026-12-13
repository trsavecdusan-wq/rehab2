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
    static int checks;
    static void check(boolean value)throws Exception{checks++;if(!value)throw new Exception("Soca check "+checks);}
    static String hash(byte[] bytes)throws Exception {StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))s.append(String.format(Locale.ROOT,"%02x",b));return s.toString();}
    static File archive(File root,Map<String,byte[]> files)throws Exception {
        JSONObject hashes=new JSONObject();for(Map.Entry<String,byte[]> e:files.entrySet())hashes.put(e.getKey(),hash(e.getValue()));
        Map<String,byte[]> all=new LinkedHashMap<>(files);all.put("manifest.json",new JSONObject().put("schema",1).put("files",hashes).toString().getBytes("UTF-8"));
        File zip=new File(root,"input-"+UUID.randomUUID()+".zip");
        try(ZipOutputStream output=new ZipOutputStream(new FileOutputStream(zip))){for(Map.Entry<String,byte[]> e:all.entrySet()){output.putNextEntry(new ZipEntry(e.getKey()));output.write(e.getValue());output.closeEntry();}}
        return zip;
    }
    static void cleanup(File dir){if(dir.isDirectory()){File[] children=dir.listFiles();if(children!=null)for(File f:children)cleanup(f);}dir.delete();}
    public static String run(Context original)throws Exception {
        checks=0;
        final File sandbox=new File(original.getCacheDir(),"soca-native-"+UUID.randomUUID());check(sandbox.mkdirs());
        final File external=new File(sandbox,"external");check(external.mkdirs());
        Context context=new ContextWrapper(original){@Override public File getExternalFilesDir(String type){return external;}@Override public File getCacheDir(){return sandbox;}};
        try {
            ClassLoader loader=new dalvik.system.PathClassLoader(original.getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,SocaAndroidTest.class.getClassLoader());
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
            android.system.Os.unlink(alias.getPath());
            final File other=new File(sandbox,"other-container");check(other.mkdir());
            File outside=new File(sandbox,"must-stay-empty");check(outside.mkdir());
            File nestedLink=new File(other,"NovaRehab");android.system.Os.symlink(outside.getCanonicalPath(),nestedLink.getPath());
            Context linked=new ContextWrapper(context){@Override public File getExternalFilesDir(String ignored){return other;}};
            try {importFile.invoke(api,linked,input);throw new Exception("Nested link accepted");}catch(InvocationTargetException expected){checks++;}
            check(outside.listFiles().length==0);android.system.Os.unlink(nestedLink.getPath());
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
            return "PASS "+checks+" installed-APK checks: 413 PNG decode/import, SL/UK, idempotency, inactive-only, corrupt storage, no patient mutation; synthetic UID";
        } finally {cleanup(sandbox);}
    }
    static byte[] read(File file)throws Exception {try(InputStream input=new FileInputStream(file);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=input.read(b))!=-1)out.write(b,0,n);return out.toByteArray();}}
}
