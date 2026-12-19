package com.rehab2.data;

import java.io.*;
import java.util.Arrays;

/** API 21 file primitives. Caller supplies a same-filesystem atomic replace (Os.rename on Android).
 * One previous verified generation is retained. Corruption never authorizes a factory reset.
 * Compare-and-set rejects stale editors rather than silently losing another writer's changes.
 */
public final class RecoverableFileStore {
    public interface Validator { void validate(byte[] bytes) throws Exception; }
    public interface AtomicReplace { void replace(File source, File target) throws Exception; }
    public interface SyncedWrite { void write(File target, byte[] bytes) throws Exception; }
    public interface Operation<T> { T run() throws Exception; }
    private static final Object LOCK = new Object();
    private final File file, previous;
    private final int limit;
    private final Validator validator;
    private final AtomicReplace replace;
    private final SyncedWrite writer;
    public interface Recovery { void run() throws Exception; }
    private final Recovery beforeAccess;

    /** Handles can outlive a failed transaction. Run recovery under the common
     * store lock at every operation, not just when constructing the handle.
     * The journal and its internal stores must use the unguarded constructors. */
    public static RecoverableFileStore guarded(File file,int limit,Validator validator,AtomicReplace replace,Recovery recovery) {
        if(recovery==null)throw new IllegalArgumentException("Missing recovery");
        return new RecoverableFileStore(file,limit,validator,replace,RecoverableFileStore::writeSynced,recovery);
    }

    public static <T> T atomic(Operation<T> operation)throws Exception {synchronized(LOCK){return operation.run();}}
    public void validate(byte[] bytes)throws Exception {validateSize(bytes);validator.validate(bytes);}

    public RecoverableFileStore(File file, int limit, Validator validator, AtomicReplace replace) {
        this(file,limit,validator,replace,RecoverableFileStore::writeSynced);
    }
    /** Injectable disk operations for interrupted/full-disk regression tests. */
    public RecoverableFileStore(File file, int limit, Validator validator, AtomicReplace replace, SyncedWrite writer) {
        this(file,limit,validator,replace,writer,()->{});
    }
    private RecoverableFileStore(File file, int limit, Validator validator, AtomicReplace replace, SyncedWrite writer, Recovery recovery) {
        this.beforeAccess=recovery;
        if(limit<=0)throw new IllegalArgumentException("Invalid document limit");
        this.file=file;this.previous=new File(file.getPath()+".rehab-previous");this.limit=limit;
        this.validator=validator;this.replace=replace;this.writer=writer;
    }
    public byte[] read() throws Exception {
        synchronized(LOCK) {
            beforeAccess.run();
            return readLocked();
        }
    }
    private byte[] readLocked() throws Exception {
        byte[] bytes=readBounded(file);
        if(bytes==null && previous.exists())throw new IOException("Document recovery required");
        if(bytes!=null)validator.validate(bytes);
        return bytes;
    }
    /** Compatibility with old AtomicFile stores: never discard a conflicting current file.
     * A lone valid old backup is copied through the normal guarded path and retained.
     */
    public byte[] readWithLegacyBackup() throws Exception {
        synchronized(LOCK) {
            beforeAccess.run();
            File legacy=new File(file.getPath()+".bak");
            byte[] old=readBounded(legacy);
            if(old==null)return readLocked();
            validator.validate(old);
            byte[] current=readLocked();
            if(current!=null&&!Arrays.equals(current,old))throw new IOException("Conflicting legacy documents require review");
            File retained=new File(file.getPath()+".legacy-preserved");rejectLeafLink(retained);
            if(retained.exists())throw new IOException("Legacy recovery history requires review");
            if(current==null)commitLocked(null,old);
            replace.replace(legacy,retained);
            return readLocked();
        }
    }
    /** Read-only recovery candidate. Restoration requires a separate explicit workflow. */
    public byte[] readPrevious() throws Exception {
        synchronized(LOCK) {beforeAccess.run();byte[] bytes=readBounded(previous);if(bytes!=null)validator.validate(bytes);return bytes;}
    }
    public void commit(byte[] expected, byte[] proposed) throws Exception {
        synchronized(LOCK) {
            validateSize(proposed);
            if(expected!=null)validateSize(expected);
            byte[] prior=expected==null?null:expected.clone(),next=proposed.clone();
            beforeAccess.run();
            commitLocked(prior,next);
        }
    }
    private void commitLocked(byte[] expected,byte[] next) throws Exception {
        validateSize(next);validator.validate(next);
        byte[] current=readLocked();
        if(!Arrays.equals(current,expected))throw new IOException("Document changed; reload required");
        if(Arrays.equals(current,next))return;
        File parent=file.getAbsoluteFile().getParentFile();
        if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Document directory unavailable");
        rejectLeafLink(previous);
        File pending=File.createTempFile(".rehab-document-",".pending",parent), old=null;
        try {
            writer.write(pending,next);verifyCopy(pending,next);
            if(current!=null) {
                old=File.createTempFile(".rehab-previous-",".pending",parent);
                writer.write(old,current);verifyCopy(old,current);
                replace.replace(old,previous);old=null;
            }
            // Never delete/truncate the current document before a complete verified replacement exists.
            replace.replace(pending,file);
        } finally {
            if(pending.exists())pending.delete();
            if(old!=null&&old.exists())old.delete();
        }
    }
    private void verifyCopy(File path, byte[] expected) throws Exception {
        byte[] actual=readBounded(path);
        if(!Arrays.equals(expected,actual))throw new IOException("Document write verification failed");
        validator.validate(actual);
    }
    private void validateSize(byte[] bytes)throws IOException {
        if(bytes.length==0||bytes.length>limit)throw new IOException("Document size limit");
    }
    private byte[] readBounded(File path)throws Exception {
        rejectLeafLink(path);
        if(!path.exists())return null;
        if(!path.isFile()||path.length()==0||path.length()>limit)throw new IOException("Document unavailable or invalid size");
        try(InputStream input=new FileInputStream(path);ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buffer=new byte[8192];int n;
            while((n=input.read(buffer))!=-1) {
                if(out.size()+n>limit)throw new IOException("Document size limit");
                out.write(buffer,0,n);
            }
            byte[] bytes=out.toByteArray();validateSize(bytes);return bytes;
        }
    }
    private static void rejectLeafLink(File path)throws IOException {
        File parent=path.getAbsoluteFile().getParentFile();
        if(!new File(parent.getCanonicalFile(),path.getName()).equals(path.getCanonicalFile()))
            throw new IOException("Linked document rejected");
    }
    private static void writeSynced(File path,byte[] bytes)throws IOException {
        try(FileOutputStream output=new FileOutputStream(path)){output.write(bytes);output.getFD().sync();}
    }
}
