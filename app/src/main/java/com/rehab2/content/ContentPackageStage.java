package com.rehab2.content;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Bounded data-only staging. No execution, no activation, no deletion/replacement of the active pack. */
public final class ContentPackageStage {
    public static final long FILE_LIMIT=16L*1024*1024, TOTAL_LIMIT=128L*1024*1024;
    public static final long SOCA_STYLE_TOTAL_LIMIT=256L*1024*1024;
    static boolean styled(Map<String,String> manifest) {
        return manifest.keySet().stream().anyMatch(n->n!=null&&(n.startsWith("ILLUSTRATED/")||n.startsWith("REALISTIC/")||n.startsWith("REFERENCES/")));
    }
    static long collectionLimit(Map<String,String> manifest) {return styled(manifest)?SOCA_STYLE_TOTAL_LIMIT:TOTAL_LIMIT;}
    static boolean collectionDirectory(String name,boolean styled) {
        return styled?Set.of("ILLUSTRATED","REALISTIC","REFERENCES").contains(name):Set.of("Original","Corrected").contains(name);
    }
    public static File verify(InputStream archive,File staging,Map<String,String> sha256) throws Exception {
        return verify(archive, staging, sha256, false);
    }
    /** Explicit collection profile: originals + reviewed derivatives, never executable content. */
    public static File verifySoca(InputStream archive,File staging,Map<String,String> sha256) throws Exception {
        return verify(archive, staging, sha256, true);
    }
    static void validateManifest(Map<String,String> sha256, boolean soca) throws IOException {
        if(sha256==null||sha256.isEmpty()||sha256.size()>(soca?1241:256))throw new IOException("Invalid manifest size");
        boolean styles=soca&&styled(sha256);
        if(soca&&!styles&&sha256.size()>828)throw new IOException("Invalid legacy manifest size");
        HashSet<String> folded=new HashSet<>(); int originals=0,drawn=0;
        for(var e:sha256.entrySet()) {
            String name=e.getKey(), hash=e.getValue();
            if(name==null||hash==null||!safe(name)||!hash.matches("[a-f0-9]{64}")||
                !folded.add(name.toLowerCase(Locale.ROOT)))throw new IOException("Invalid manifest");
            if(soca) {
                if(styles) {
                    if(!name.equals("catalog.json")&&!name.equals("manifest.json")&&!name.matches("(ILLUSTRATED|REALISTIC|REFERENCES)/soca_[a-z0-9_]+\\.png"))throw new IOException("Invalid styled collection entry");
                    if(name.startsWith("REFERENCES/"))originals++;
                    if(name.startsWith("ILLUSTRATED/")) {
                        drawn++;
                        if(!sha256.containsKey(name.replace("ILLUSTRATED/","REALISTIC/"))||!sha256.containsKey(name.replace("ILLUSTRATED/","REFERENCES/")))throw new IOException("Style pair/reference missing");
                    }
                    if(name.startsWith("REALISTIC/")&&!sha256.containsKey(name.replace("REALISTIC/","ILLUSTRATED/")))throw new IOException("Style pair missing");
                    continue;
                }
                if(!name.equals("catalog.json")&&!name.equals("manifest.json")&&!name.matches("(Original|Corrected)/soca_[a-z0-9_]+\\.png"))throw new IOException("Invalid collection entry");
                if(name.startsWith("Original/")) originals++;
                if(name.startsWith("Corrected/")&&!sha256.containsKey(name.replace("Corrected/","Original/")))throw new IOException("Correction without original");
            }
        }
        if(soca&&(!sha256.containsKey("catalog.json")||originals<1||originals>413))throw new IOException("Invalid collection originals");
        if(styles&&(drawn<1||drawn>413))throw new IOException("Invalid style pair count");
    }
    private static File verify(InputStream archive,File staging,Map<String,String> sha256,boolean soca) throws Exception {
        // Snapshot protects the allowlist from a caller changing it during streaming.
        sha256=sha256==null?null:new LinkedHashMap<>(sha256);
        validateManifest(sha256,soca);
        final long totalLimit=soca?collectionLimit(sha256):TOTAL_LIMIT;
        if(staging.exists())throw new IOException("Staging already exists");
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
                        size+=n;total+=n;if(size>FILE_LIMIT||total>totalLimit)throw new IOException("Expanded size limit");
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
