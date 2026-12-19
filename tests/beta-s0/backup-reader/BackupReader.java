package com.novarehab.s0backup;

import android.app.Application;
import android.app.Instrumentation;
import android.content.Context;
import android.content.pm.*;
import android.os.Bundle;
import java.io.*;
import java.lang.reflect.*;
import java.security.*;
import java.util.*;

/** One-time pre-upgrade backup bridge. Android requires the installed app's signing
 * certificate to run this instrumentation. No exported component, PIN reset, data
 * restore, arbitrary path or network operation exists. Never shipped in REHAB/OTA.
 * The old application's initialization is deliberately NOT run: its background
 * patient writers and schema migrations must not start during a cold backup.
 */
public final class BackupReader extends Instrumentation {
    private String mode,expected,commitment;
    @Override public Application newApplication(ClassLoader ignored,String className,Context context)throws InstantiationException,IllegalAccessException,ClassNotFoundException {
        return Instrumentation.newApplication(Application.class,context);
    }
    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        mode=args==null?null:args.getString("mode");expected=args==null?null:args.getString("candidateHash");commitment=args==null?null:args.getString("keyCommitment");
        if(args!=null&&args.containsKey("backupKey")){args.remove("backupKey");mode=null;}
        start();
    }
    static String hex(byte[] value){StringBuilder s=new StringBuilder();for(byte b:value)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    static String digest(File file)throws Exception {
        MessageDigest sha=MessageDigest.getInstance("SHA-256");try(InputStream input=new FileInputStream(file)){byte[] buffer=new byte[65536];int n;while((n=input.read(buffer))!=-1)sha.update(buffer,0,n);}return hex(sha.digest());
    }
    static Set<String> signers(PackageInfo info)throws Exception {
        android.content.pm.Signature[] signatures=android.os.Build.VERSION.SDK_INT>=28&&info.signingInfo!=null?info.signingInfo.getApkContentsSigners():info.signatures;
        if(signatures==null||signatures.length==0)throw new IOException("BACKUP_SIGNER_REQUIRED");
        Set<String> values=new HashSet<>();for(android.content.pm.Signature s:signatures)values.add(hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));return values;
    }
    static void copy(InputStream input,File target,long limit)throws Exception {
        if(!target.createNewFile())throw new IOException("BACKUP_NEW_FILE_REQUIRED");
        try(FileOutputStream output=new FileOutputStream(target)){byte[] buffer=new byte[65536];long count=0;int n;while((n=input.read(buffer))!=-1){count+=n;if(count>limit)throw new IOException("BACKUP_SIZE");output.write(buffer,0,n);}output.getFD().sync();}
    }
    /** File names and classification only: never open preference values or device secrets.
     * The same Android signature gate applies as for backup. Unknown names remain
     * refused; this mode cannot change the candidate's portability policy. */
    static void preferenceInventory(Context c,ClassLoader loader,Bundle result)throws Exception {
        File directory=new File(c.getFilesDir().getParentFile(),"shared_prefs");
        if(!directory.isDirectory())throw new IOException("PREFERENCES_DIRECTORY");
        File[] files=directory.listFiles();if(files==null||files.length>2000)throw new IOException("PREFERENCES_COUNT");
        Class<?> type=loader.loadClass("com.rehab2.data.PortablePreferences");Object api=type.getField("INSTANCE").get(null);
        Method portable=type.getMethod("portable",String.class);ArrayList<String> unknown=new ArrayList<>();int accepted=0,local=0;
        for(File file:files) {
            if(!file.isFile()||!file.getCanonicalFile().equals(new File(directory.getCanonicalFile(),file.getName())))throw new IOException("PREFERENCES_LINK");
            String name=file.getName();
            if(!name.endsWith(".xml"))throw new IOException("PREFERENCES_RECOVERY_PENDING");
            name=name.substring(0,name.length()-4);
            try {if((Boolean)portable.invoke(api,name))accepted++;else local++;}
            catch(InvocationTargetException refused) {
                if(!name.matches("[A-Za-z0-9_.+\\-]{1,240}"))throw new IOException("PREFERENCES_NAME");
                unknown.add(name.replaceAll("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}","{patient}"));
            }
        }
        Collections.sort(unknown);result.putString("status","PREFERENCE_NAMES_ONLY");
        result.putStringArrayList("unreviewedNames",unknown);result.putInt("portableCount",accepted);result.putInt("deviceLocalCount",local);
    }
    /** Top-level names only, never recurse into a patient directory or read a file.
     * Unknown storage still prevents backup; this only explains that refusal. */
    static void storageInventory(Context c,ClassLoader loader,Bundle result)throws Exception {
        Class<?> type=loader.loadClass("com.rehab2.data.PatientSnapshot");Object api=type.getField("INSTANCE").get(null);
        Method included=type.getMethod("included",String.class,String.class);
        List<?> sources=(List<?>)type.getMethod("sources",Context.class).invoke(api,c);
        ArrayList<String> unknown=new ArrayList<>();int accepted=0,local=0;
        for(Object source:sources) {
            String domain=(String)source.getClass().getMethod("getKey").invoke(source);
            File root=(File)source.getClass().getMethod("getDirectory").invoke(source);
            File[] files=root.listFiles();if(files==null||files.length>2000)throw new IOException("STORAGE_INVENTORY_COUNT");
            for(File file:files) {
                if(!file.getCanonicalFile().equals(new File(root.getCanonicalFile(),file.getName())))throw new IOException("STORAGE_INVENTORY_LINK");
                try {if((Boolean)included.invoke(api,domain,file.getName()))accepted++;else local++;}
                catch(InvocationTargetException refused) {
                    if(!"SNAPSHOT_UNREVIEWED_STORAGE".equals(refused.getCause().getMessage()))throw refused;
                    String name=file.getName();
                    if(!name.matches("[A-Za-z0-9_.+\\-]{1,240}"))name="{unclassified-name}";
                    name=name.replaceAll("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}","{patient}");
                    unknown.add(domain+"/"+name+(file.isDirectory()?"/":""));
                }
            }
        }
        Collections.sort(unknown);result.putString("status","STORAGE_ROOT_NAMES_ONLY");
        result.putStringArrayList("unreviewedRoots",unknown);result.putInt("portableRootCount",accepted);result.putInt("deviceLocalRootCount",local);
        // One specifically observed, unclassified OEM file. Return shape only, never bytes,
        // strings, paths inside its payload, resource identifiers or deserialized objects.
        File runtime=new File(c.getFilesDir(),"rList");
        if(runtime.exists()) {
            if(!runtime.getCanonicalFile().equals(new File(c.getFilesDir().getCanonicalFile(),"rList"))||!runtime.isFile())throw new IOException("RUNTIME_INVENTORY_FILE");
            long size=runtime.length();result.putLong("unclassifiedRuntimeBytes",size);
            String format=size==0?"EMPTY":"OVER_LIMIT";
            if(size>0&&size<=1048576) {
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                try(InputStream input=new FileInputStream(runtime)) {
                    byte[] buffer=new byte[4096];int n;
                    while((n=input.read(buffer))!=-1){if(data.size()+n>1048576)throw new IOException("RUNTIME_INVENTORY_SIZE");data.write(buffer,0,n);}
                }
                byte[] bytes=data.toByteArray();if(bytes.length!=size)throw new IOException("RUNTIME_INVENTORY_CHANGED");
                String text=new String(bytes,java.nio.charset.StandardCharsets.UTF_8);
                boolean utf8=Arrays.equals(bytes,text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                format=utf8&&text.matches("[0-9a-fA-FxX,; \\r\\n\\t]+")?"NUMERIC_TEXT":
                    bytes.length>=4&&(bytes[0]&255)==172&&(bytes[1]&255)==237&&bytes[2]==0&&bytes[3]==5?"JAVA_SERIALIZED":
                    utf8?"UTF8_OTHER":"BINARY_OTHER";
                Arrays.fill(bytes,(byte)0);
            }
            result.putString("unclassifiedRuntimeShape",format);
        }
    }
    @Override public void onStart() {
        Bundle result=new Bundle();File session=null;char[] password=null;String phase="request";
        try {
            if(!("backup".equals(mode)||"inventory".equals(mode)||"storage-inventory".equals(mode))||expected==null||!expected.matches("[a-f0-9]{64}"))throw new IOException("BACKUP_REQUEST");
            if("backup".equals(mode)&&(commitment==null||!commitment.matches("[0-9a-f]{64}")))throw new IOException("BACKUP_REQUEST");
            phase="storage";Context c=getTargetContext();if(!c.getPackageName().equals("com.rehab2"))throw new IOException("BACKUP_TARGET");
            File base=new File(c.getNoBackupFilesDir(),"backup-v1");if(!base.isDirectory()&&!base.mkdirs())throw new IOException("BACKUP_STORAGE");
            if(!base.getCanonicalFile().equals(new File(c.getNoBackupFilesDir().getCanonicalFile(),"backup-v1")))throw new IOException("BACKUP_BOUNDARY");
            session=new File(base,"reader-"+UUID.randomUUID());if(!session.mkdir())throw new IOException("BACKUP_STAGE");
            File candidate=new File(session,"verified-reader.apk");
            try(InputStream input=getContext().getAssets().open("candidate.apk")){copy(input,candidate,512L*1024*1024);}
            if(!digest(candidate).equals(expected))throw new IOException("BACKUP_READER_HASH");
            phase="signature";int flags=PackageManager.GET_SIGNATURES|(android.os.Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:0);
            PackageInfo installed=c.getPackageManager().getPackageInfo("com.rehab2",flags),reader=c.getPackageManager().getPackageArchiveInfo(candidate.getPath(),flags);
            if(reader==null||!reader.packageName.equals("com.rehab2")||!signers(installed).equals(signers(reader))||reader.versionCode<installed.versionCode)throw new IOException("BACKUP_READER_SIGNATURE");
            if(!candidate.setReadOnly())throw new IOException("BACKUP_READER_READONLY");
            // Parent is the Android boot loader, so old target classes cannot shadow the verified reader.
            phase="load";ClassLoader loader=new dalvik.system.PathClassLoader(candidate.getPath(),ClassLoader.getSystemClassLoader().getParent());
            if("inventory".equals(mode)) {
                phase="preference-names";preferenceInventory(c,loader,result);
            } else if("storage-inventory".equals(mode)) {
                phase="storage-names";storageInventory(c,loader,result);
            } else {
            Class<?> type=loader.loadClass("com.rehab2.data.PatientBackups");Object api=type.getField("INSTANCE").get(null);
            phase="handoff";
            File files=c.getExternalFilesDir(null);
            if(files==null)throw new IOException("BACKUP_EXPORT_STORAGE");
            File exportRoot=new File(files.getCanonicalFile(),"backup-exports");
            if(!exportRoot.equals(exportRoot.getCanonicalFile()))throw new IOException("BACKUP_EXPORT_BOUNDARY");
            if(!exportRoot.isDirectory()&&!exportRoot.mkdir())throw new IOException("BACKUP_EXPORT_STORAGE");
            password=RecoveryHandoff.receive(exportRoot,expected,commitment,60000,new RecoveryHandoff.Announce(){
                @Override public void ready(String challenge) {
                    Bundle status=new Bundle();
                    status.putString("handoff",challenge);
                    sendStatus(1,status);
                }
            });
            phase="snapshot";Object backup=type.getMethod("create",Context.class,char[].class).invoke(api,c,password);
            File archive=(File)backup.getClass().getMethod("getArchive").invoke(backup);
            String sha=(String)backup.getClass().getMethod("getSha256").invoke(backup);
            phase="export";
            if(!exportRoot.equals(exportRoot.getCanonicalFile()))throw new IOException("BACKUP_EXPORT_BOUNDARY");
            File exported=new File(exportRoot,archive.getName());try(InputStream input=new FileInputStream(archive)){copy(input,exported,64L*1024*1024*1024+64L*1024*1024);}
            if(!digest(exported).equals(sha))throw new IOException("BACKUP_EXPORT_HASH");
            result.putString("status","VERIFIED_ENCRYPTED_BACKUP");result.putString("file",exported.getName());result.putString("sha256",sha);
            result.putInt("sourceVersionCode",installed.versionCode);
            result.putInt("files",(Integer)backup.getClass().getMethod("getFiles").invoke(backup));
            result.putLong("bytes",(Long)backup.getClass().getMethod("getBytes").invoke(backup));
            }
        }catch(Throwable failure) {
            Throwable cause=failure;while(cause.getCause()!=null&&cause.getCause()!=cause)cause=cause.getCause();
            String code=cause.getMessage();if(code==null||!code.matches("[A-Z_]{1,100}"))code="BACKUP_FAILED_"+cause.getClass().getSimpleName().replaceAll("[^A-Za-z]","");
            result.putString("status","FAILED");result.putString("reason",code);
            result.putString("phase",phase);
            // Code locations only: never exception messages, paths, preference values or secrets.
            StringBuilder locations=new StringBuilder();int count=0;
            for(StackTraceElement frame:cause.getStackTrace())if(frame.getClassName().startsWith("com.rehab2.")||frame.getClassName().equals(BackupReader.class.getName())) {
                if(count++==8)break;
                if(locations.length()>0)locations.append(';');
                locations.append(frame.getClassName()).append('.').append(frame.getMethodName()).append(':').append(frame.getLineNumber());
            }
            result.putString("codeLocations",locations.toString());
        }finally {
            if(password!=null)Arrays.fill(password,'\0');
            // This session contains only the embedded signed APK, never patient content.
            if(session!=null){File apk=new File(session,"verified-reader.apk");apk.delete();session.delete();}
        }
        finish(-1,result);
    }
}
