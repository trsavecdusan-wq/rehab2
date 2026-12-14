package com.rehab2.data;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public final class VerifiedZipSourceTest {
    static int checks;
    static void check(boolean value)throws Exception{checks++;if(!value)throw new Exception("ZIP snapshot check "+checks);}
    static byte[] zip(String...names)throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){for(String name:names){zip.putNextEntry(new ZipEntry(name));zip.write("ČŠŽ / Її Єє Ґґ".getBytes("UTF-8"));zip.closeEntry();}}
        return bytes.toByteArray();
    }
    static byte[] read(InputStream input)throws Exception{try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[128];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toByteArray();}}
    static void denied(File root,InputStream input,long limit)throws Exception {
        boolean refused=false,published=false;
        try(VerifiedZipSource source=VerifiedZipSource.prepare(input,root,limit)){published=true;}
        catch(IOException expected){refused=true;}
        check(refused&&!published);check(root.list().length==0);
    }
    public static void main(String[] args)throws Exception {
        File root=Files.createTempDirectory("verified-zip-test-").toFile();
        try{
            byte[] valid=zip("icons/custom/ČŠŽ.png","data/aac_items.json");
            final int[] closed={0};InputStream provider=new ByteArrayInputStream(valid){@Override public void close(){closed[0]++;}};
            VerifiedZipSource source=VerifiedZipSource.prepare(provider,root);check(closed[0]==1);check(root.list().length==1);
            Arrays.fill(valid,(byte)0); // A later provider change cannot change the approved snapshot.
            byte[] first=read(source.open()),second=read(source.open());check(Arrays.equals(first,second));check(first[0]=='P');
            source.close();source.close();check(root.list().length==0);
            boolean closedRefused=false;try{source.open();}catch(IOException expected){closedRefused=true;}check(closedRefused);
            denied(root,new ByteArrayInputStream(zip("icons/ok.png","../bad")),4096);
            denied(root,new ByteArrayInputStream(zip("icons/ok.png","ICONS/OK.PNG")),4096);
            byte[] bytes=zip("icons/ok.png","icons/later.png");
            denied(root,new ByteArrayInputStream(bytes),32);
            denied(root,new ByteArrayInputStream(Arrays.copyOf(bytes,bytes.length-22)),4096);
            denied(root,new ByteArrayInputStream(new byte[0]),4096);
            byte[] mismatch=bytes.clone();
            for(int i=0;i<mismatch.length-46;i++)if(mismatch[i]==0x50&&mismatch[i+1]==0x4b&&mismatch[i+2]==1&&mismatch[i+3]==2){mismatch[i+16]^=1;break;}
            denied(root,new ByteArrayInputStream(mismatch),4096);
            denied(root,new ByteArrayInputStream(bytes){@Override public void close()throws IOException{throw new IOException("provider close failed");}},4096);
            InputStream failing=new InputStream(){int n;public int read()throws IOException{if(n++==50)throw new IOException("provider interrupted");return 0;}};
            denied(root,failing,4096);
            System.out.println("PASS "+checks+" immutable ZIP snapshot checks: late invalid entries never reach publication, central directory, provider mutation/interrupt/close failure, cleanup");
        }finally{if(!root.delete())throw new IOException("Test directory retained");}
    }
}
