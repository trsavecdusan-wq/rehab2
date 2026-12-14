package com.novarehab.ui850;

import android.content.Context;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Real rename/fsync over private + emulated external storage, always inspector-owned. */
public final class PublicationAndroidTest {
    static int checks;
    static void check(boolean value)throws Exception {checks++;if(!value)throw new IOException("Publication check "+checks);}
    static Object invoke(Object target,String name,Class<?>[] types,Object... args)throws Exception {
        return target.getClass().getMethod(name,types).invoke(target,args);
    }
    public static String run(Context owner,final ClassLoader loader,File root)throws Exception {
        checks=0;check(root.mkdir());
        File external=new File(owner.getExternalFilesDir(null),"s0-publication-"+UUID.randomUUID());check(external.mkdir());
        final Class<?> moveType=loader.loadClass("com.rehab2.data.RecoverableFileStore$AtomicReplace");
        final Method replace=loader.loadClass("com.rehab2.data.PlatformAtomicFiles").getMethod("replace",File.class,File.class);
        final Method fingerprint=loader.loadClass("com.rehab2.data.PatientArchive").getMethod("fingerprint",File.class);
        Constructor<?> ctor=loader.loadClass("com.rehab2.data.RestorePublication").getConstructor(File.class,Map.class,moveType);
        try {
            // Four moves span two filesystems. Fail immediately before/after each rename.
            for(int fault=0;fault<=8;fault++) {
                final int boundary=fault;final int[] calls={0};
                File privateRoot=new File(root,"attempt-"+fault),externalRoot=new File(external,"attempt-"+fault);
                check(privateRoot.mkdir());check(externalRoot.mkdir());
                File first=new File(privateRoot,"active"),second=new File(externalRoot,"active");
                S0AndroidTest.write(new File(first,"own-photo.txt"),"original synthetic private photograph");
                S0AndroidTest.write(new File(second,"voice.txt"),"original synthetic speech");
                File newFirst=new File(privateRoot,"source"),newSecond=new File(privateRoot,"source-external");
                S0AndroidTest.write(new File(newFirst,"own-photo.txt"),"restored synthetic private photograph");
                S0AndroidTest.write(new File(newSecond,"voice.txt"),"restored synthetic speech");
                Map<String,File> targets=new TreeMap<>(),prepared=new TreeMap<>();
                targets.put("private",first);targets.put("external",second);prepared.put("private",newFirst);prepared.put("external",newSecond);
                Object move=Proxy.newProxyInstance(loader,new Class[]{moveType},new InvocationHandler(){
                    public Object invoke(Object proxy,Method method,Object[] args)throws Throwable {
                        if(method.getName().equals("replace")) {
                            int step=++calls[0];
                            if(boundary==step*2-1)throw new IOException("Synthetic failure before rename");
                            try {replace.invoke(null,args);}catch(InvocationTargetException error){throw error.getCause();}
                            if(boundary==step*2)throw new IOException("Synthetic failure after rename");
                        }
                        return null;
                    }
                });
                File journal=new File(privateRoot,"restore-journal");Object engine=ctor.newInstance(journal,targets,move);
                Map<?,?> before=(Map<?,?>)invoke(engine,"inventory",new Class[]{});
                boolean failed=false;
                try {invoke(engine,"publish",new Class[]{Map.class,Map.class},before,prepared);}
                catch(InvocationTargetException expected){failed=true;}
                check(failed==(fault!=0));
                check((Boolean)invoke(engine,"pending",new Class[]{})==(fault!=0));
                Object safeMove=Proxy.newProxyInstance(loader,new Class[]{moveType},new InvocationHandler(){
                    public Object invoke(Object proxy,Method method,Object[] args)throws Throwable {
                        if(method.getName().equals("replace"))try{return replace.invoke(null,args);}catch(InvocationTargetException e){throw e.getCause();}
                        return null;
                    }
                });
                Object reopened=ctor.newInstance(journal,targets,safeMove);
                invoke(reopened,"recover",new Class[]{});check(!(Boolean)invoke(reopened,"pending",new Class[]{}));
                for(String key:targets.keySet()) {
                    File target=targets.get(key);check(fingerprint.invoke(null,target).equals(fingerprint.invoke(null,prepared.get(key))));
                    List<File> copies=new ArrayList<>();for(File file:target.getParentFile().listFiles())if(file.getName().endsWith("-"+key+".before"))copies.add(file);
                    check(copies.size()==1);check(fingerprint.invoke(null,copies.get(0)).equals(before.get(key)));
                }
                byte[] complete=S0AndroidTest.read(journal);invoke(reopened,"recover",new Class[]{});check(Arrays.equals(complete,S0AndroidTest.read(journal)));
            }
            return "PASS "+checks+" private/external cold publication checks, 8 before/after rename faults, retained originals and idempotent recovery; isolated UID only";
        } finally {S0AndroidTest.cleanup(external);}
    }
}
