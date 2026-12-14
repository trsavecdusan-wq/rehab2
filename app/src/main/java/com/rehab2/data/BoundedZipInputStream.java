package com.rehab2.data;

import java.io.*;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.*;

/** Limits apply to EVERY entry, including skipped/unsupported/existing files and directories.
 * closeEntry/nextEntry must not drain a zip bomb outside the caller's copy loop.
 * Once an error occurs the stream remains failed, even if a preview helper catches it.
 * This is a read boundary, not a transactional publisher or a central-directory validator.
 */
public final class BoundedZipInputStream extends ZipInputStream {
    private final long singleLimit,totalLimit;
    private final int countLimit;
    private final Set<String> names=new HashSet<>();
    private long single,total;private boolean entryOpen;private IOException failed;
    public BoundedZipInputStream(InputStream input) {this(input,2000,25L*1024*1024,100L*1024*1024,128L*1024*1024);}
    public BoundedZipInputStream(InputStream input,int count,long single,long total,long compressed) {
        super(new LimitedInput(input,compressed));
        if(count<1||single<1||total<single||compressed<1)throw new IllegalArgumentException("ZIP limits");
        countLimit=count;singleLimit=single;totalLimit=total;
    }
    private void healthy()throws IOException{if(failed!=null)throw failed;}
    private IOException fail(IOException e){failed=e;return e;}
    @Override public ZipEntry getNextEntry()throws IOException {
        healthy();
        try {
            closeEntry();ZipEntry entry=super.getNextEntry();if(entry==null)return null;
            String name=entry.getName();String body=name.endsWith("/")?name.substring(0,name.length()-1):name;
            if(name.length()>1024||body.isEmpty()||body.startsWith("/")||body.indexOf('\\')>=0||body.indexOf(':')>=0||
                    body.chars().anyMatch(Character::isISOControl))throw new IOException("ZIP path");
            String[] parts=body.split("/",-1);if(parts.length>32)throw new IOException("ZIP depth");
            for(String part:parts)if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("ZIP path");
            if(names.size()>=countLimit||!names.add(Normalizer.normalize(body,Normalizer.Form.NFC).toLowerCase(Locale.ROOT)))throw new IOException("ZIP count or duplicate");
            if(entry.getSize()>singleLimit)throw new IOException("ZIP entry size");
            single=0;entryOpen=true;return entry;
        }catch(IOException e){throw fail(e);}
    }
    @Override public int read(byte[] bytes,int offset,int length)throws IOException {
        healthy();
        try {
            int n=super.read(bytes,offset,length);
            if(n>0){single+=n;total+=n;if(single>singleLimit||total>totalLimit)throw new IOException("ZIP expanded size");}
            return n;
        }catch(IOException e){throw fail(e);}
    }
    @Override public void closeEntry()throws IOException {
        healthy();if(!entryOpen)return;
        byte[] buffer=new byte[8192];while(read(buffer,0,buffer.length)!=-1){}
        entryOpen=false;
    }
    private static final class LimitedInput extends FilterInputStream {
        private final long limit;private long count;
        LimitedInput(InputStream input,long limit){super(input);this.limit=limit;}
        private void add(int n)throws IOException{if(n>0&&(count+=n)>limit)throw new IOException("ZIP compressed size");}
        @Override public int read()throws IOException{int b=in.read();if(b!=-1)add(1);return b;}
        @Override public int read(byte[] bytes,int offset,int length)throws IOException{int n=in.read(bytes,offset,length);add(n);return n;}
        @Override public long skip(long amount)throws IOException {long skipped=0;byte[] b=new byte[8192];while(skipped<amount){int n=read(b,0,(int)Math.min(b.length,amount-skipped));if(n<0)break;skipped+=n;}return skipped;}
    }
}
