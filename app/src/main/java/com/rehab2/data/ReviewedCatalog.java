package com.rehab2.data;

import org.json.JSONArray;
import org.json.JSONObject;
import javax.crypto.SecretKey;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** A separately reviewed, content-addressed transfer. This class has no writer
 * for the active catalog, the gallery, external storage or any preferences.
 * The encrypted cache is disposable. A new process revalidates every part. */
public final class ReviewedCatalog {
    /** A persisted timestamp alone cannot prove that Android retained the cache.
     * Revalidate at process start, binding changes and on a bounded schedule. */
    public static final class Verification {
        private Object binding;
        private long verifiedAt;
        public synchronized void clear(){binding=null;verifiedAt=0;}
        public synchronized void record(Object current,long now){
            binding=Objects.requireNonNull(current);verifiedAt=now;
        }
        public synchronized boolean fresh(Object current,long now){
            return binding!=null && binding.equals(current) && now>=verifiedAt &&
                now-verifiedAt<24L*60*60*1000;
        }
    }
    public static final int CHUNK=128*1024;
    private static final int MAX_INDEX=180*1024;
    private static final Set<String> TYPES=new HashSet<>(Arrays.asList("layout","translation","imageChunk","speechChunk"));
    public interface Transport {
        byte[] fetch(ProfileDelta part) throws Exception;
        void publish(ProfileDelta part,byte[] encrypted) throws Exception;
    }
    public interface Source { InputStream open(String id) throws Exception; }
    public interface Access { SecretKey key() throws Exception; }
    private final String patient,catalog;
    private final File cache;
    private final Transport remote;
    private final Access access;
    private final long epoch;
    private int budget;
    private static void guard(boolean ok) throws IOException {
        if(!ok)throw new IOException("CATALOG_REJECTED");
    }
    static String hex(byte[] bytes) {
        char[] chars=new char[bytes.length*2];
        String digits="0123456789abcdef";
        for(int i=0;i<bytes.length;i++){
            int b=bytes[i]&255;
            chars[2*i]=digits.charAt(b>>>4);chars[2*i+1]=digits.charAt(b&15);
        }
        return new String(chars);
    }
    public static String digest(byte[] raw) throws GeneralSecurityException {
        return hex(MessageDigest.getInstance("SHA-256").digest(raw));
    }
    public ReviewedCatalog(File privateCache,String patient,long epoch,String catalog,Access access,Transport remote) throws Exception {
        guard(patient.matches("[a-zA-Z0-9][a-zA-Z0-9_-]{0,79}")&&epoch>0&&catalog.matches("[0-9a-f]{64}"));
        this.patient=patient;this.epoch=epoch;this.catalog=catalog;this.access=access;this.remote=remote;
        cache=new File(privateCache.getCanonicalFile(),"review-"+part("contentManifest","index",0).id);
        guard(cache.getCanonicalFile().equals(cache)&&(cache.isDirectory()||cache.mkdirs()));
    }
    private ProfileDelta part(String kind,String asset,int n)throws GeneralSecurityException {
        return part(patient,epoch,catalog,kind,asset,n);
    }
    static ProfileDelta part(String patient,long epoch,String catalog,String kind,String asset,int n)throws GeneralSecurityException {
        String id=digest(("review-v1/"+patient+"/"+epoch+"/"+catalog+"/"+kind+"/"+asset+"/"+n).getBytes(StandardCharsets.US_ASCII));
        return new ProfileDelta(patient,kind,id,id,0,false);
    }
    static final class Entry {
        final String id,kind,sha;
        final int length;
        final List<byte[]> chunks=new ArrayList<>();
        Entry(JSONArray row)throws Exception{
            guard(row.length()==4);
            id=row.getString(0);kind=row.getString(1);sha=row.getString(3);
            guard(row.get(0) instanceof String && row.get(1) instanceof String && row.get(3) instanceof String);
            Object supplied=row.get(2);
            guard(supplied instanceof Integer || supplied instanceof Long);
            long size=((Number)supplied).longValue();
            guard(id.matches("[a-zA-Z0-9_-]{1,64}")&&TYPES.contains(kind)&&sha.matches("[a-f0-9]{64}")&&
                size>0&&size<=32L*1024*1024);
            length=(int)size;
        }
    }
    /** Build an index only from an explicit map of opaque IDs. No directory
     * discovery, phone enrollment or network call. The exact output digest
     * must be separately reviewed and pinned before publishing. */
    public static byte[] prepare(Map<String,String> selected,Source source,LayoutCheck check)throws Exception {
        return prepare(selected,source,check,null);
    }
    public static byte[] prepare(Map<String,String> selected,Source source,LayoutCheck check,PrefixCheck examine)throws Exception {
        guard(check!=null && selected!=null && selected.size()>0 && selected.size()<=1600);
        Map<String,String> items=new TreeMap<>(selected);
        Map<String,String> resources=new TreeMap<>();
        JSONArray index=new JSONArray();
        String layout=null;
        for(Map.Entry<String,String> e:items.entrySet()){
            guard(e.getKey().matches("[a-zA-Z0-9_-]{1,64}")&&TYPES.contains(e.getValue()));
            if("layout".equals(e.getValue())){guard(layout==null);layout=e.getKey();}
            else resources.put(e.getKey(),e.getValue());
        }
        guard(layout!=null);
        long total=0;
        byte[] buffer=new byte[32768];
        try{
            for(Map.Entry<String,String> e:items.entrySet()){
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                int length=0;
                boolean grid=e.getKey().equals(layout);
                byte[] prefix=grid || examine==null ? null : new byte[CHUNK];
                try(InputStream in=source.open(e.getKey())){
                    for(int n;(n=in.read(buffer))!=-1;){
                        guard(n>0);
                        if(prefix!=null && length<CHUNK)System.arraycopy(buffer,0,prefix,length,Math.min(n,CHUNK-length));
                        total+=n;length+=n;
                        guard(length<=(grid?4:32)*1024*1024 && total<=512L*1024*1024);
                        hash.update(buffer,0,n);
                    }
                    if(prefix!=null){
                        byte[] header=length>=CHUNK?prefix:Arrays.copyOf(prefix,length);
                        try{examine.examine(e.getValue(),header,length);}
                        finally{Arrays.fill(header,(byte)0);}
                    }
                }finally{if(prefix!=null)Arrays.fill(prefix,(byte)0);}
                guard(length>0);
                byte[] digest=hash.digest();
                if(grid){
                    byte[] data=new byte[length];
                    try(DataInputStream in=new DataInputStream(source.open(layout))){
                        in.readFully(data);
                        guard(in.read()==-1 && MessageDigest.isEqual(digest,hash.digest(data)));
                        check.verify(data,Collections.unmodifiableMap(resources));
                    }finally{Arrays.fill(data,(byte)0);}
                }
                index.put(new JSONArray().put(e.getKey()).put(e.getValue()).put(length).put(hex(digest)));
            }
        }finally{Arrays.fill(buffer,(byte)0);}
        byte[] manifest=("{\"v\":1,\"items\":"+index+"}").getBytes(StandardCharsets.UTF_8);
        guard(manifest.length<=MAX_INDEX);
        return manifest;
    }
    private List<Entry> parse(byte[] manifest)throws Exception {
        return parse(manifest,catalog);
    }
    static List<Entry> parse(byte[] manifest,String catalog)throws Exception {
        guard(manifest.length<=MAX_INDEX&&digest(manifest).equals(catalog));
        org.json.JSONTokener input=new org.json.JSONTokener(StandardCharsets.UTF_8.newDecoder()
            .decode(java.nio.ByteBuffer.wrap(manifest)).toString());
        JSONObject root=new JSONObject(input);
        guard(input.nextClean()==0 && root.length()==2 && Integer.valueOf(1).equals(root.get("v")));
        JSONArray items=root.getJSONArray("items");
        guard(items.length()>0&&items.length()<=1600);
        ArrayList<Entry> entries=new ArrayList<>();
        HashSet<String> ids=new HashSet<>();
        long size=0;int layouts=0;
        for(int i=0;i<items.length();i++){
            Entry e=new Entry(items.getJSONArray(i));
            size+=e.length;
            guard(size<=512L*1024*1024&&ids.add(e.id));
            if(e.kind.equals("layout"))layouts++;
            entries.add(e);
        }
        guard(layouts==1);
        return entries;
    }
    private byte[] cached(ProfileDelta part)throws Exception {
        File file=new File(cache,part.id);
        guard(file.equals(file.getCanonicalFile()));
        if(!file.isFile())return null;
        long len=file.length();
        if(len<29||len>MAX_INDEX+28)return null;
        byte[] raw=new byte[(int)len];
        try(DataInputStream in=new DataInputStream(new FileInputStream(file))){
            in.readFully(raw);guard(in.read()==-1);
        }
        SecretKey key=access.key();
        try{return part.open(key,raw);}catch(GeneralSecurityException corrupt){return null;}
    }
    private void save(ProfileDelta part,byte[] sealed)throws Exception {
        File tmp=File.createTempFile("sealed-",".part",cache);
        try{
            try(FileOutputStream out=new FileOutputStream(tmp)){
                out.write(sealed);out.getFD().sync();
            }
            File dest=new File(cache,part.id);
            guard(dest.getCanonicalFile().equals(dest));
            if(!tmp.renameTo(dest)){
                // Windows refuses replacement. Only evict a damaged disposable
                // cache record, after independently authenticating its replacement.
                if(cached(part)!=null)return;
                guard(dest.isFile()&&dest.delete()&&tmp.renameTo(dest));
            }
        }finally{if(tmp.exists())tmp.delete();}
    }
    private byte[] receive(ProfileDelta part)throws Exception {
        byte[] present=cached(part);
        if(present!=null)return present;
        if(budget<=0)return null;
        budget--;
        access.key();
        byte[] cipher=remote.fetch(part);
        if(cipher==null)return null;
        guard(cipher.length<=MAX_INDEX+28);
        byte[] clear=part.open(access.key(),cipher);
        try{save(part,cipher);return clear;}catch(Exception failed){Arrays.fill(clear,(byte)0);throw failed;}
    }
    /** Returns true only for a complete, authenticated local candidate. Never activates it. */
    public interface LayoutCheck {
        void verify(byte[] layout,Map<String,String> resources)throws Exception;
        // Only stage supplies digests, after authenticating the entire pinned index.
        default void verified(byte[] layout,Map<String,String> resources,Map<String,String> hashes)throws Exception {
            verify(layout,resources);
        }
    }
    public synchronized boolean stage(int maxDownloads)throws Exception {
        return stage(maxDownloads,null);
    }
    /** Optional application-level check, after verifying the complete index and all
     * media. Does not expose source paths, write plaintext or fetch a second copy. */
    public synchronized boolean stage(int maxDownloads,LayoutCheck check)throws Exception {
        return stage(maxDownloads,check,null);
    }
    /** Inspect types from the first authenticated chunk only. The buffer is borrowed
     * and cleared on return. No result may be used until stage completes. */
    public interface PrefixCheck {
        void examine(String kind,byte[] prefix,int length)throws Exception;
    }
    public synchronized boolean stage(int maxDownloads,LayoutCheck check,PrefixCheck examine)throws Exception {
        guard(maxDownloads>=0&&maxDownloads<=32);
        budget=maxDownloads;
        byte[] index=receive(part("contentManifest","index",0));
        if(index==null)return false;
        List<Entry> entries;
        try{entries=parse(index);}finally{Arrays.fill(index,(byte)0);}
        // A four-part wake must not re-decrypt hundreds of MiB before it can
        // fetch the next four parts. Names are only hints, never proof. Run
        // full authentication and per-file digests below even after a restart.
        if(maxDownloads>0){
            String[] names=cache.list();
            guard(names!=null);
            Set<String> hints=new HashSet<>(Arrays.asList(names));
            for(Entry e:entries){
                for(int offset=0;offset<e.length;offset+=CHUNK){
                    ProfileDelta piece=part(e.kind,e.id,offset/CHUNK);
                    if(hints.contains(piece.id))continue;
                    if(budget==0)return false;
                    byte[] fetched=receive(piece);
                    if(fetched==null)return false;
                    try{guard(fetched.length==Math.min(CHUNK,e.length-offset));}
                    finally{Arrays.fill(fetched,(byte)0);}
                }
            }
        }
        Map<String,String> resources=new HashMap<>();
        byte[] layout=null;
        try{
        for(Entry e:entries){
            boolean capture=check!=null && e.kind.equals("layout");
            if(capture){
                guard(e.length<=4*1024*1024);
                layout=new byte[e.length];
            }else resources.put(e.id,e.kind);
            MessageDigest sha=MessageDigest.getInstance("SHA-256");
            for(int offset=0;offset<e.length;offset+=CHUNK){
                byte[] bytes=receive(part(e.kind,e.id,offset/CHUNK));
                if(bytes==null)return false;
                try{guard(bytes.length==Math.min(CHUNK,e.length-offset));sha.update(bytes);
                    if(capture)System.arraycopy(bytes,0,layout,offset,bytes.length);
                    else if(offset==0 && examine!=null && !e.kind.equals("layout")){
                        access.key();
                        examine.examine(e.kind,bytes,e.length);
                    }
                }
                finally{Arrays.fill(bytes,(byte)0);}
            }
            guard(hex(sha.digest()).equals(e.sha));
        }
        access.key();
        if(check!=null){
            guard(layout!=null);
            Map<String,String> hashes=new HashMap<>();
            for(Entry entry:entries)if(!entry.kind.equals("layout"))hashes.put(entry.id,entry.sha);
            check.verified(layout,Collections.unmodifiableMap(resources),Collections.unmodifiableMap(hashes));
            access.key();
        }
        return true;
        }finally{if(layout!=null)Arrays.fill(layout,(byte)0);}
    }
    private void publishPart(ProfileDelta part,byte[] plain)throws Exception {
        access.key();
        byte[] previous=remote.fetch(part);
        if(previous==null){
            remote.publish(part,part.seal(access.key(),plain));
        }else{
            byte[] old=part.open(access.key(),previous);
            try{guard(MessageDigest.isEqual(old,plain));}finally{Arrays.fill(old,(byte)0);}
        }
    }
    private void scan(Entry e,Source source,boolean upload)throws Exception {
        access.key();
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(source.open(e.id)))){
            MessageDigest sha=MessageDigest.getInstance("SHA-256");
            for(int offset=0;offset<e.length;offset+=CHUNK){
                byte[] bytes=new byte[Math.min(CHUNK,e.length-offset)];
                try{
                    in.readFully(bytes);sha.update(bytes);
                    byte[] hash=MessageDigest.getInstance("SHA-256").digest(bytes);
                    if(upload){
                        guard(MessageDigest.isEqual(e.chunks.get(offset/CHUNK),hash));
                        publishPart(part(e.kind,e.id,offset/CHUNK),bytes);
                    }else e.chunks.add(hash);
                }finally{Arrays.fill(bytes,(byte)0);}
            }
            guard(in.read()==-1&&hex(sha.digest()).equals(e.sha));
        }
    }
    /** Source must be an immutable reviewed export, never a live device directory.
     * Publish the manifest last. Interrupted publishing is safe to repeat. */
    public synchronized void publish(byte[] manifest,Source source)throws Exception {
        guard(manifest.length<=MAX_INDEX);
        // Keep the approved bytes across both scans. A source may hand control
        // back to a UI or a transport which reuses the caller's byte buffer.
        byte[] approved=manifest.clone();
        try{
            access.key();
            List<Entry> entries=parse(approved);
            for(Entry e:entries)scan(e,source,false);
            for(Entry e:entries)scan(e,source,true);
            publishPart(part("contentManifest","index",0),approved);
            access.key();
        }finally{Arrays.fill(approved,(byte)0);}
    }
}
