package com.rehab2.content;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Bounded data-only staging. No execution, no activation, no deletion/replacement of the active pack. */
public final class ContentPackageStage {
    public static final long FILE_LIMIT=16L*1024*1024, TOTAL_LIMIT=128L*1024*1024;
    public static File verify(InputStream archive,File staging,Map<String,String> sha256) throws Exception {
        if(sha256.isEmpty()||sha256.size()>256)throw new IOException("Invalid manifest size");
        if(staging.exists())throw new IOException("Staging already exists");
        for(var e:sha256.entrySet())if(!safe(e.getKey())||!e.getValue().matches("[a-f0-9]{64}"))throw new IOException("Invalid manifest");
        if(!staging.mkdirs())throw new IOException("Cannot create staging");
        HashSet<String> seen=new HashSet<>();long total=0;
        try(ZipInputStream zip=new ZipInputStream(archive)) {
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null) {
                String name=entry.getName();
                if(entry.isDirectory()||!safe(name)||!sha256.containsKey(name)||!seen.add(name))throw new IOException("Unexpected entry");
                File target=new File(staging,name);
                if(!target.getCanonicalPath().startsWith(staging.getCanonicalPath()+File.separator))throw new IOException("Outside staging");
                if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs())throw new IOException("Cannot create folder");
                MessageDigest hash=MessageDigest.getInstance("SHA-256");long size=0;
                try(FileOutputStream output=new FileOutputStream(target)) {
                    byte[] buffer=new byte[8192];int n;
                    while((n=zip.read(buffer))!=-1) {
                        size+=n;total+=n;if(size>FILE_LIMIT||total>TOTAL_LIMIT)throw new IOException("Expanded size limit");
                        output.write(buffer,0,n);hash.update(buffer,0,n);
                    }
                    output.getFD().sync();
                }
                StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b));
                if(!MessageDigest.isEqual(hex.toString().getBytes("US-ASCII"),sha256.get(name).getBytes("US-ASCII")))throw new IOException("Hash mismatch");
            }
            if(seen.size()!=sha256.size())throw new IOException("Missing content");
            return staging;
        } catch(Exception error) { // Remove only this newly created staging tree, never the active content.
            cleanup(staging);throw error;
        }
    }
    private static boolean safe(String name) {
        if(name.length()>180||!name.matches("[a-zA-Z0-9_-]+(/[a-zA-Z0-9_-]+)*\\.(png|jpg|jpeg|webp|wav|mp3|json)"))return false;
        return !name.contains("..");
    }
    private static void cleanup(File dir){File[] files=dir.listFiles();if(files!=null)for(File f:files){if(f.isDirectory())cleanup(f);else f.delete();}dir.delete();}
}
