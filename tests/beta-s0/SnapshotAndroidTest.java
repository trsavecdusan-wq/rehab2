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
    static void check(boolean value)throws Exception {checks++;if(!value)throw new IOException("Snapshot check "+checks);}
    static void write(File root,String path,String value)throws Exception {S0AndroidTest.write(new File(root,path),value);}
    static Object api(ClassLoader loader,String name)throws Exception{return loader.loadClass(name).getField("INSTANCE").get(null);}
    static Object call(Object object,String method,Class<?>[] signature,Object... args)throws Exception{return object.getClass().getMethod(method,signature).invoke(object,args);}
    static void denied(Object object,String method,Class<?>[] signature,Object... args)throws Exception {
        try{call(object,method,signature,args);}catch(InvocationTargetException expected){checks++;return;}throw new IOException("Expected snapshot refusal");
    }
    static Context sandbox(final Context owner,final File root,final String prefix,final Set<String> preferences)throws Exception {
        for(String path:Arrays.asList("files","private","external"))check(new File(root,path).mkdirs());
        return new ContextWrapper(owner){
            @Override public Context getApplicationContext(){return this;}
            @Override public File getFilesDir(){return new File(root,"files");}
            @Override public File getNoBackupFilesDir(){return new File(root,"private");}
            @Override public File getExternalFilesDir(String ignored){return new File(root,"external");}
            @Override public File[] getExternalFilesDirs(String ignored){return new File[]{getExternalFilesDir(ignored)};}
            @Override public SharedPreferences getSharedPreferences(String name,int mode){preferences.add(prefix+name);return super.getSharedPreferences(prefix+name,mode);}
        };
    }
    static void same(File before,File after)throws Exception {
        check(before.isDirectory()==after.isDirectory());
        if(before.isDirectory()) {String[] a=before.list(),b=after.list();check(a!=null&&b!=null);Arrays.sort(a);Arrays.sort(b);check(Arrays.equals(a,b));for(String name:a)same(new File(before,name),new File(after,name));}
        else check(Arrays.equals(S0AndroidTest.read(before),S0AndroidTest.read(after)));
    }
    public static String run(Context owner,ClassLoader loader,File root)throws Exception {
        checks=0;Set<String> preferences=new HashSet<>();String prefix="snapshot_"+UUID.randomUUID()+"_";
        try {
            Context source=sandbox(owner,new File(root,"source"),prefix+"s_",preferences);
            Context destination=sandbox(owner,new File(root,"destination"),prefix+"d_",preferences);
            String patient="11111111-2222-4333-8444-555555555555";
            write(source.getNoBackupFilesDir(),"aac-patients/active.properties","_version=1\npatientId="+patient+"\nlegacyPatientId="+patient);
            write(source.getNoBackupFilesDir(),"aac-patients/"+patient+"/images.properties","_version=1\nwater=personal.png\n");
            write(source.getNoBackupFilesDir(),"aac-patients/"+patient+"/images/personal.png","synthetic-original-photo");
            write(source.getNoBackupFilesDir(),"learning/"+patient+"/personal.wav","synthetic-personal-voice");
            write(source.getNoBackupFilesDir(),"live-patients/"+patient+"/drafts/report.json","{\"original\":\"Мені добре.\"}");
            write(source.getExternalFilesDir(null),"NovaRehab/data/aac_items.json","{\"items\":[{\"id\":\"water\",\"children\":[\"own\"],\"placements\":[{\"position5x5\":8}]}]}");
            write(source.getExternalFilesDir(null),"NovaRehab/data/profiles/dom.json","{\"itemIds\":[\"water\"]}");
            write(source.getExternalFilesDir(null),"NovaRehab/ContentPacks/URI_SOCA/manifest.json","{\"fixture\":true}");
            write(source.getFilesDir(),"NovaRehab2/aac/patients/"+patient+"/audio/sl/cached.mp3","synthetic-cached-speech");
            write(source.getFilesDir(),"music/library/song.mp3","synthetic-music");
            write(source.getNoBackupFilesDir(),"live-backend.json","synthetic-device-secret-excluded");
            write(source.getNoBackupFilesDir(),"security/admin-access-v1.bin","synthetic-nonportable-pin-store");
            write(source.getFilesDir(),"updates/rehab-release.apk","synthetic-installer-excluded");
            source.getSharedPreferences("rehab2_prefs",0).edit().putString("admin_pin","synthetic-not-an-actual-pin").putBoolean("keep",true).putLong("exact",Long.MAX_VALUE).putFloat("speed",.88f).putInt("grid",5).putStringSet("languages",new HashSet<String>(Arrays.asList("sl","uk"))).commit();
            source.getSharedPreferences("aac_calls_v1_"+patient,0).edit().putString("contacts","[{\"name\":\"Synthetic contact\"}]").commit();
            List<String> names=Arrays.asList("rehab2_prefs","aac_calls_v1_"+patient);
            Object pref=api(loader,"com.rehab2.data.PortablePreferences"),snapshot=api(loader,"com.rehab2.data.PatientSnapshot");
            Class<?>[] captureSignature={Context.class,List.class};
            JSONObject captured=(JSONObject)call(pref,"capture",captureSignature,source,names);
            check(!captured.toString().contains("synthetic-not-an-actual-pin"));
            call(pref,"restoreIntoEmpty",new Class[]{Context.class,JSONObject.class},destination,captured);
            check(destination.getSharedPreferences("rehab2_prefs",0).getLong("exact",0)==Long.MAX_VALUE);
            check(destination.getSharedPreferences("rehab2_prefs",0).getStringSet("languages",Collections.<String>emptySet()).size()==2);
            denied(pref,"restoreIntoEmpty",new Class[]{Context.class,JSONObject.class},destination,captured);
            denied(pref,"portable",new Class[]{String.class},"new_module_unreviewed");
            check(!(Boolean)call(pref,"portable",new Class[]{String.class},"call_push"));
            // Every clinical record type and revision is preserved by the same portable DB path.
            Class<?> database=loader.loadClass("com.rehab2.data.RehabDatabase");Object db=database.getConstructor(Context.class).newInstance(source);
            for(String kind:Arrays.asList("state","period","session","result","observation","report","content","sync","archive")) {
                database.getMethod("put",String.class,String.class,String.class,long.class,JSONObject.class).invoke(db,patient,kind,"test",0L,new JSONObject().put("original","Їжак / čšž").put("kind",kind));
            }
            database.getMethod("close").invoke(db);
            File stage=new File(source.getNoBackupFilesDir(),"backup-v1/prepared");
            call(snapshot,"prepare",new Class[]{Context.class,File.class,List.class},source,stage,names);
            check(new File(stage,"clinical.rdb").isFile());check(!new File(stage,"private/security").exists());check(!new File(stage,"private/live-backend.json").exists());check(!new File(stage,"files/updates").exists());
            Class<?> archive=loader.loadClass("com.rehab2.data.PatientArchive");File encrypted=new File(root,"profile.rhb"),restored=new File(root,"restored");char[] password="synthetic-archive-passphrase".toCharArray();
            archive.getMethod("create",File.class,File.class,char[].class).invoke(null,stage,encrypted,password);
            archive.getMethod("restore",File.class,File.class,char[].class).invoke(null,encrypted,restored,password);
            same(stage,new File(restored,"tree"));
            Object restoredDb=database.getConstructor(Context.class).newInstance(destination);
            try(InputStream input=new FileInputStream(new File(restored,"tree/clinical.rdb"))){database.getMethod("restorePortable",InputStream.class).invoke(restoredDb,input);}
            for(String kind:Arrays.asList("state","period","session","result","observation","report","content","sync","archive")) {
                List<?> records=(List<?>)database.getMethod("list",String.class,String.class).invoke(restoredDb,patient,kind);check(records.size()==1);
                JSONObject value=(JSONObject)records.get(0).getClass().getMethod("getValue").invoke(records.get(0));check(value.getString("original").equals("Їжак / čšž"));
            }
            database.getMethod("close").invoke(restoredDb);Arrays.fill(password,'\0');
            // Unreviewed material cannot disappear from an allegedly complete backup.
            write(source.getNoBackupFilesDir(),"unknown-patient-data/new.json","{\"doNotLose\":true}");
            File refused=new File(source.getNoBackupFilesDir(),"backup-v1/refused");
            denied(snapshot,"prepare",new Class[]{Context.class,File.class,List.class},source,refused,names);check(!refused.exists());check(new File(stage,"snapshot.json").exists());
            return "PASS "+checks+" isolated snapshot/archive/preferences/9-kind DB checks; live activation and cross-device acceptance not claimed";
        } finally {for(String name:preferences)owner.getSharedPreferences(name,0).edit().clear().commit();}
    }
}
