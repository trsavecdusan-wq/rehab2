package com.rehab2.data;

import java.io.*;
import java.security.*;
import java.util.*;

/** Encrypted file bundle for a caller-prepared, quiescent patient snapshot.
 * Inventory/credential filtering and activation are deliberately separate responsibilities.
 * No ZIP parser, original-file rewrite or live-profile destination is used here.
 * Payloads are streamed; paths, lengths, checksums and the final record are authenticated.
 */
public final class PatientArchive {
    private static final int MAGIC=0x52484131,END=0x454e4431,MAX_ENTRIES=100000,MAX_METADATA=16*1024*1024;
    private static final long MAX_FILE=8L*1024*1024*1024;
    private static final byte[] EMPTY_HASH=sha().digest();
    private static final class Entry {
        final String path;final boolean directory;final long size;final byte[] hash;final File file;
        Entry(String path,boolean directory,long size,byte[] hash,File file){this.path=path;this.directory=directory;this.size=size;this.hash=hash;this.file=file;}
    }
    public static final class Result {
        public final int files;public final long bytes;
        Result(int files,long bytes){this.files=files;this.bytes=bytes;}
    }
    private static MessageDigest sha(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    private static void path(String value)throws IOException {
        if(value.isEmpty()||value.length()>1024||value.startsWith("/")||value.indexOf('\\')>=0||value.indexOf(':')>=0)throw new IOException("ARCHIVE_PATH");
        String[] parts=value.split("/",-1);if(parts.length>32)throw new IOException("ARCHIVE_DEPTH");
        for(String part:parts) {
            if(part.isEmpty()||part.equals(".")||part.equals("..")||part.endsWith(".")||part.endsWith(" "))throw new IOException("ARCHIVE_PATH");
            for(int i=0;i<part.length();i++)if(Character.isISOControl(part.charAt(i)))throw new IOException("ARCHIVE_PATH");
        }
        byte[] bytes=value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if(bytes.length>4096||!new String(bytes,java.nio.charset.StandardCharsets.UTF_8).equals(value))throw new IOException("ARCHIVE_ENCODING");
    }
    private static void local(File root,File file)throws IOException {
        File parent=file.getAbsoluteFile().getParentFile();
        if(!new File(parent.getCanonicalFile(),file.getName()).equals(file.getCanonicalFile())||
            !file.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator))throw new IOException("ARCHIVE_LINK");
    }
    private static byte[] hash(File file,long size)throws IOException {
        MessageDigest digest=sha();long total=0;byte[] buffer=new byte[65536];
        try(InputStream input=new FileInputStream(file)) {
            int n;while((n=input.read(buffer))!=-1){total+=n;if(total>size)throw new IOException("SNAPSHOT_CHANGED");digest.update(buffer,0,n);}
        }
        if(total!=size)throw new IOException("SNAPSHOT_CHANGED");return digest.digest();
    }
    private static SortedMap<String,Entry> inventory(File root)throws IOException {
        return inventory(root,false);
    }
    private static SortedMap<String,Entry> inventory(File root,boolean allowEmpty)throws IOException {
        if(!root.isDirectory())throw new IOException("SNAPSHOT_MISSING");
        TreeMap<String,Entry> entries=new TreeMap<>();Set<String> names=new HashSet<>();long[] bounds={0,0};
        walk(root.getCanonicalFile(),root.getCanonicalFile(),"",entries,names,bounds);
        if(entries.isEmpty()&&!allowEmpty)throw new IOException("EMPTY_SNAPSHOT");return entries;
    }
    /** Bounded structural checksum shared with the cold-start publication journal. */
    public static String fingerprint(File file)throws IOException {
        File parent=file.getAbsoluteFile().getParentFile();local(parent,file);
        if(!file.exists())return "absent";
        MessageDigest digest=sha();
        if(file.isFile()) {
            long size=file.length();if(size<0||size>MAX_FILE)throw new IOException("ARCHIVE_SIZE_LIMIT");
            digest.update(header(new Entry("root",false,size,hash(file,size),file)));
        }else if(file.isDirectory()) {
            digest.update((byte)0);
            for(Entry entry:inventory(file,true).values())digest.update(header(entry));
        }else throw new IOException("SNAPSHOT_SPECIAL_FILE");
        StringBuilder text=new StringBuilder();for(byte b:digest.digest())text.append(String.format(Locale.ROOT,"%02x",b));return text.toString();
    }
    private static void walk(File root,File dir,String prefix,SortedMap<String,Entry> entries,Set<String> names,long[] bounds)throws IOException {
        File[] children=dir.listFiles();if(children==null)throw new IOException("SNAPSHOT_UNREADABLE");
        Arrays.sort(children,Comparator.comparing(File::getName));
        for(File file:children) {
            String name=prefix+file.getName();path(name);local(root,file);
            if(!names.add(name.toLowerCase(Locale.ROOT)))throw new IOException("ARCHIVE_DUPLICATE");
            if(entries.size()>=MAX_ENTRIES||(bounds[0]+=name.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+64)>MAX_METADATA)throw new IOException("ARCHIVE_INVENTORY_LIMIT");
            boolean directory=file.isDirectory();if(!directory&&!file.isFile())throw new IOException("SNAPSHOT_SPECIAL_FILE");
            long size=directory?0:file.length();if(size<0||size>MAX_FILE||(bounds[1]+=size)>ProtectedEnvelope.STREAM_LIMIT-MAX_METADATA)throw new IOException("ARCHIVE_SIZE_LIMIT");
            entries.put(name,new Entry(name,directory,size,directory?EMPTY_HASH:hash(file,size),file));
            if(directory)walk(root,file,name+"/",entries,names,bounds);
        }
    }
    private static byte[] header(Entry e)throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        byte[] path=e.path.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        out.writeByte(e.directory?0:1);out.writeInt(path.length);out.write(path);out.writeLong(e.size);out.write(e.hash);return bytes.toByteArray();
    }
    private static byte[] integers(int... values)throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        for(int value:values)out.writeInt(value);return bytes.toByteArray();
    }
    private static final class VerifiedInput extends InputStream {
        final InputStream source;final Entry entry;final MessageDigest digest=sha();long count;boolean done;
        VerifiedInput(Entry entry)throws IOException{this.entry=entry;source=new FileInputStream(entry.file);}
        @Override public int read()throws IOException{byte[] b=new byte[1];return read(b,0,1)<0?-1:b[0]&255;}
        @Override public int read(byte[] b,int off,int len)throws IOException {
            if(len==0)return 0;if(done)return -1;
            int n=source.read(b,off,len);
            if(n<0){done=true;if(count!=entry.size||!MessageDigest.isEqual(digest.digest(),entry.hash))throw new IOException("SNAPSHOT_CHANGED");return -1;}
            count+=n;if(count>entry.size)throw new IOException("SNAPSHOT_CHANGED");digest.update(b,off,n);return n;
        }
        @Override public void close()throws IOException{source.close();}
    }
    private static InputStream packed(SortedMap<String,Entry> entries)throws IOException {
        final Iterator<Entry> iterator=entries.values().iterator();
        // SequenceInputStream.close() consumes its enumeration: on a failed export it would
        // open every remaining photograph just to close it. Cancellation closes only current.
        return new InputStream() {
            int step=0;Entry pending;InputStream current;boolean closed;
            private InputStream next()throws IOException {
                if(step==0){step=1;return new ByteArrayInputStream(integers(MAGIC,entries.size()));}
                if(pending!=null){Entry e=pending;pending=null;return new VerifiedInput(e);}
                if(iterator.hasNext()){Entry e=iterator.next();if(!e.directory)pending=e;return new ByteArrayInputStream(header(e));}
                if(step==1){step=2;return new ByteArrayInputStream(integers(END));}
                return null;
            }
            @Override public int read()throws IOException {byte[] one=new byte[1];return read(one,0,1)<0?-1:one[0]&255;}
            @Override public int read(byte[] bytes,int off,int len)throws IOException {
                if(closed)throw new IOException("ARCHIVE_STREAM_CLOSED");if(len==0)return 0;
                while(true) {
                    if(current==null){current=next();if(current==null)return -1;}
                    int count=current.read(bytes,off,len);if(count>=0)return count;
                    current.close();current=null;
                }
            }
            @Override public void close()throws IOException {closed=true;if(current!=null){current.close();current=null;}}
        };
    }
    private static void same(SortedMap<String,Entry> before,SortedMap<String,Entry> after)throws IOException {
        if(!before.keySet().equals(after.keySet()))throw new IOException("SNAPSHOT_CHANGED");
        for(String path:before.keySet()) {Entry a=before.get(path),b=after.get(path);
            if(a.directory!=b.directory||a.size!=b.size||!Arrays.equals(a.hash,b.hash))throw new IOException("SNAPSHOT_CHANGED");}
    }
    /** New immutable backup only. Must not be inside the snapshot; source files never change. */
    public static synchronized Result create(File snapshot,File destination,char[] password)throws Exception {
        File parent=destination.getAbsoluteFile().getParentFile();
        if(!parent.isDirectory()||destination.exists())throw new IOException("BACKUP_DESTINATION");
        if(destination.getCanonicalPath().startsWith(snapshot.getCanonicalPath()+File.separator))throw new IOException("BACKUP_INSIDE_SNAPSHOT");
        local(parent,destination);
        SortedMap<String,Entry> entries=inventory(snapshot);
        File pending=File.createTempFile(".backup-",".pending",parent);
        boolean published=false;
        try {
            try(InputStream input=packed(entries);FileOutputStream output=new FileOutputStream(pending)) {
                ProtectedEnvelope.exportStream(password,input,output);output.getFD().sync();
            }
            same(entries,inventory(snapshot));
            try(InputStream verify=new FileInputStream(pending)){ProtectedEnvelope.verifyStream(password,verify);}
            if(destination.exists())throw new IOException("BACKUP_DESTINATION_CHANGED");
            PlatformAtomicFiles.replace(pending,destination);published=true;
            int files=0;long bytes=0;for(Entry e:entries.values())if(!e.directory){files++;bytes+=e.size;}
            return new Result(files,bytes);
        } finally {if(!published&&pending.exists()&&!pending.delete())throw new IOException("BACKUP_STAGE_CLEANUP");}
    }
    /** Authenticate/extract into a NEW private stage. This never activates or overwrites a profile. */
    public static Result restore(File encrypted,File newPrivateStage,char[] password)throws Exception {
        File parent=newPrivateStage.getAbsoluteFile().getParentFile();
        if(!parent.isDirectory())throw new IOException("RESTORE_PARENT");local(parent,newPrivateStage);
        if(!newPrivateStage.mkdir())throw new IOException("RESTORE_STAGE_EXISTS");
        boolean valid=false;
        try {
            File raw=new File(newPrivateStage,"authenticated.bin");
            try(InputStream input=new FileInputStream(encrypted)){ProtectedEnvelope.restoreStream(password,input,raw);}
            File tree=new File(newPrivateStage,"tree");if(!tree.mkdir())throw new IOException("RESTORE_STAGE");
            Result result=extract(raw,tree);
            if(!raw.delete())throw new IOException("RESTORE_RAW_CLEANUP");
            PlatformAtomicFiles.syncDirectory(newPrivateStage);valid=true;return result;
        } finally {if(!valid)cleanup(newPrivateStage,newPrivateStage.getCanonicalFile());}
    }
    private static Result extract(File raw,File tree)throws Exception {
        Set<String> names=new HashSet<>(),directories=new HashSet<>();directories.add("");
        int files=0,metadata=0;long total=0;byte[] buffer=new byte[65536];
        try(DataInputStream input=new DataInputStream(new BufferedInputStream(new FileInputStream(raw)))) {
            if(input.readInt()!=MAGIC)throw new IOException("ARCHIVE_SCHEMA");int count=input.readInt();
            if(count<=0||count>MAX_ENTRIES)throw new IOException("ARCHIVE_COUNT");
            for(int i=0;i<count;i++) {
                int kind=input.readUnsignedByte(),length=input.readInt();
                if((kind!=0&&kind!=1)||length<=0||length>4096||(metadata+=length+64)>MAX_METADATA)throw new IOException("ARCHIVE_ENTRY");
                byte[] encoded=new byte[length];input.readFully(encoded);String name=new String(encoded,java.nio.charset.StandardCharsets.UTF_8);path(name);
                if(!Arrays.equals(encoded,name.getBytes(java.nio.charset.StandardCharsets.UTF_8)))throw new IOException("ARCHIVE_ENCODING");
                if(!names.add(name.toLowerCase(Locale.ROOT)))throw new IOException("ARCHIVE_DUPLICATE");
                long size=input.readLong();byte[] expected=new byte[32];input.readFully(expected);
                if(size<0||size>MAX_FILE||(total+=size)>ProtectedEnvelope.STREAM_LIMIT-MAX_METADATA)throw new IOException("ARCHIVE_SIZE_LIMIT");
                File target=new File(tree,name);local(tree,target);File folder=target.getParentFile();
                String parent=name.contains("/")?name.substring(0,name.lastIndexOf('/')):"";
                // Parents must be explicit, earlier records with the same spelling. Avoid
                // case-fold aliases and files that silently create undeclared directories.
                if(!directories.contains(parent)||!folder.isDirectory())throw new IOException("ARCHIVE_PARENT");
                if(kind==0){if(size!=0||!Arrays.equals(expected,EMPTY_HASH)||!target.mkdir())throw new IOException("ARCHIVE_DIRECTORY");
                    directories.add(name);PlatformAtomicFiles.syncDirectory(folder);continue;}
                if(!target.createNewFile())throw new IOException("ARCHIVE_COLLISION");
                MessageDigest digest=sha();long remaining=size;
                try(FileOutputStream output=new FileOutputStream(target)) {
                    while(remaining>0){int n=input.read(buffer,0,(int)Math.min(buffer.length,remaining));if(n<=0)throw new EOFException("ARCHIVE_TRUNCATED");output.write(buffer,0,n);digest.update(buffer,0,n);remaining-=n;}
                    output.getFD().sync();
                }
                if(!MessageDigest.isEqual(expected,digest.digest())||!Arrays.equals(expected,hash(target,size)))throw new IOException("ARCHIVE_CHECKSUM");
                PlatformAtomicFiles.syncDirectory(folder);files++;
            }
            if(input.readInt()!=END||input.read()!=-1)throw new IOException("ARCHIVE_END");
        }
        return new Result(files,total);
    }
    private static void cleanup(File path,File allowed)throws IOException {
        File resolved=path.getCanonicalFile();
        if(!resolved.equals(allowed)&&!resolved.getPath().startsWith(allowed.getPath()+File.separator))throw new IOException("RESTORE_CLEANUP_BOUNDARY");
        if(path.isDirectory()){File[] children=path.listFiles();if(children==null)throw new IOException("RESTORE_CLEANUP");for(File child:children)cleanup(child,allowed);}
        if(path.exists()&&!path.delete())throw new IOException("RESTORE_CLEANUP");
    }
}
