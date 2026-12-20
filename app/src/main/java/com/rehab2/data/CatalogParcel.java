package com.rehab2.data;

import java.io.*;
import java.security.*;
import java.util.*;
import javax.crypto.SecretKey;

/**
 * SYNC03. Offline issuer to approved publisher. No clear text paths, image
 * data or secrets in the transfer file. Not a grant and not a live import.
 * The encrypted manifest comes first on disk and LAST on the network.
 */
public final class CatalogParcel {
    public interface Document { InputStream open() throws Exception; }
    private final String shared, catalog;
    private final long epoch;
    private static final int MAGIC=0x4e524301;
    public CatalogParcel(String shared,long epoch,String catalog){
        if(epoch<1 || !catalog.matches("[0-9a-f]{64}"))throw new IllegalArgumentException();
        this.shared=shared;this.epoch=epoch;this.catalog=catalog;
    }
    private ProfileDelta part(String kind,String id,int n)throws Exception{
        return ReviewedCatalog.part(shared,epoch,catalog,kind,id,n);
    }
    private ProfileDelta index()throws Exception{return part("contentManifest","index",0);}
    private static void check(boolean ok)throws IOException{
        if(!ok)throw new IOException("CATALOG_PARCEL_REJECTED");
    }
    private static void write(DataOutputStream out,byte[] encrypted)throws IOException{
        out.writeInt(encrypted.length);out.write(encrypted);
    }
    private static byte[] read(DataInputStream input,int limit)throws IOException{
        int size=input.readInt();
        check(size>=29 && size<=limit+28);
        byte[] cipher=new byte[size];input.readFully(cipher);return cipher;
    }
    public void pack(byte[] manifest,ReviewedCatalog.Source source,SecretKey key,OutputStream dest)throws Exception{
        List<ReviewedCatalog.Entry> entries=ReviewedCatalog.parse(manifest,catalog);
        DataOutputStream out=new DataOutputStream(dest);
        out.writeInt(MAGIC);
        write(out,index().seal(key,manifest));
        for(ReviewedCatalog.Entry e:entries){
            MessageDigest sha=MessageDigest.getInstance("SHA-256");
            try(DataInputStream in=new DataInputStream(source.open(e.id))){
                for(int pos=0;pos<e.length;pos+=ReviewedCatalog.CHUNK){
                    byte[] data=new byte[Math.min(ReviewedCatalog.CHUNK,e.length-pos)];
                    try{
                        in.readFully(data);sha.update(data);
                        write(out,part(e.kind,e.id,pos/ReviewedCatalog.CHUNK).seal(key,data));
                    }finally{Arrays.fill(data,(byte)0);}
                }
                check(in.read()==-1 && ReviewedCatalog.hex(sha.digest()).equals(e.sha));
            }
        }
        out.flush();
    }
    private static void send(ProfileDelta p,byte[] encrypted,byte[] clear,ReviewedCatalog.Access access,
                             ReviewedCatalog.Transport dest)throws Exception{
        access.key();
        byte[] prior=dest.fetch(p);
        if(prior==null){access.key();dest.publish(p,encrypted);}
        else{
            byte[] data=p.open(access.key(),prior);
            try{check(MessageDigest.isEqual(clear,data));}finally{Arrays.fill(data,(byte)0);}
        }
    }
    public void forward(Document source,ReviewedCatalog.Access access,ReviewedCatalog.Transport dest)throws Exception{
        // Validate ALL authenticated bytes before first network use. Verify the
        // ciphertext of every frame again before forwarding it from a reopened URI.
        List<String> frameHashes=new ArrayList<>();
        for(int pass=0;pass<2;pass++){
            try(DataInputStream in=new DataInputStream(new BufferedInputStream(source.open()))){
                check(in.readInt()==MAGIC);
                byte[] encrypted=read(in,180*1024);
                byte[] manifest=index().open(access.key(),encrypted);
                try{
                    int cursor=0;
                    Map<String,String> refs=new HashMap<>();
                    List<ReviewedCatalog.Entry> entries=ReviewedCatalog.parse(manifest,catalog);
                    for(ReviewedCatalog.Entry e:entries)if(!e.kind.equals("layout"))refs.put(e.id,e.kind);
                    for(ReviewedCatalog.Entry e:entries){
                        MessageDigest sha=MessageDigest.getInstance("SHA-256");
                        check(!e.kind.equals("layout") || e.length<=4194304);
                        byte[] grid=e.kind.equals("layout")?new byte[e.length]:null;
                        try{
                            for(int pos=0;pos<e.length;pos+=ReviewedCatalog.CHUNK){
                                ProfileDelta p=part(e.kind,e.id,pos/ReviewedCatalog.CHUNK);
                                int len=Math.min(ReviewedCatalog.CHUNK,e.length-pos);
                                byte[] frame=read(in,len);
                                String h=ReviewedCatalog.digest(frame);
                                if(pass==0)frameHashes.add(h);else check(h.equals(frameHashes.get(cursor++)));
                                byte[] data=p.open(access.key(),frame);
                                try{
                                    check(data.length==len);sha.update(data);
                                    if(pass==1)send(p,frame,data,access,dest);
                                    else if(grid!=null)System.arraycopy(data,0,grid,pos,len);
                                    else if(pos==0)check(ReviewManifest.matches(e.kind,data,e.length));
                                }finally{Arrays.fill(data,(byte)0);}
                            }
                            check(ReviewedCatalog.hex(sha.digest()).equals(e.sha));
                            if(pass==0 && grid!=null)ReviewManifest.verify(grid,refs);
                        }finally{if(grid!=null)Arrays.fill(grid,(byte)0);}
                    }
                    check(in.read()==-1);
                    if(pass==1)send(index(),encrypted,manifest,access,dest);
                    access.key();
                }finally{Arrays.fill(manifest,(byte)0);}
            }
        }
    }
}
