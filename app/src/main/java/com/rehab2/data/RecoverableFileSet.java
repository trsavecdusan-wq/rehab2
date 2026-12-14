package com.rehab2.data;

import java.io.*;
import java.util.*;

/** Durable roll-forward of a fixed, caller-owned set of documents using the same store lock.
 * Journal contains logical keys, never attacker-selected filesystem paths. All readers of
 * the set must call recover before use. Corruption/conflicts stop recovery without overwrite.
 */
public final class RecoverableFileSet {
    private static final int MAGIC=0x52465331,LIMIT=32*1024*1024;
    private final SortedMap<String,RecoverableFileStore> documents;
    private final RecoverableFileStore journal;
    public RecoverableFileSet(File journal,Map<String,RecoverableFileStore> documents,RecoverableFileStore.AtomicReplace replace) {
        if(documents.isEmpty()||documents.size()>16)throw new IllegalArgumentException("Document set size");
        this.documents=new TreeMap<>(documents);
        for(String key:documents.keySet())if(!key.matches("[a-z0-9_-]{1,48}"))throw new IllegalArgumentException("Document key");
        this.journal=new RecoverableFileStore(journal,LIMIT,this::decode,replace);
    }
    private static final class Change {
        final byte[] before,after;
        Change(byte[] before,byte[] after){this.before=before;this.after=after;}
    }
    private SortedMap<String,Change> decode(byte[] bytes)throws Exception {
        DataInputStream input=new DataInputStream(new ByteArrayInputStream(bytes));
        if(input.readInt()!=MAGIC)throw new IOException("Document transaction schema");
        int state=input.readUnsignedByte();SortedMap<String,Change> result=new TreeMap<>();
        if(state==0){if(input.read()!=-1)throw new IOException("Transaction trailing data");return result;}
        if(state!=1||input.readInt()!=documents.size())throw new IOException("Document transaction count");
        for(int i=0;i<documents.size();i++) {
            String key=input.readUTF();RecoverableFileStore store=documents.get(key);
            if(store==null||result.containsKey(key))throw new IOException("Document transaction key");
            byte[] before=readBytes(input,true),after=readBytes(input,false);
            if(before!=null)store.validate(before);store.validate(after);
            result.put(key,new Change(before,after));
        }
        if(input.read()!=-1)throw new IOException("Transaction trailing data");return result;
    }
    private static byte[] readBytes(DataInputStream input,boolean nullable)throws IOException {
        int length=input.readInt();if(length==-1&&nullable)return null;
        if(length<=0||length>LIMIT||length>input.available())throw new IOException("Document transaction length");
        byte[] value=new byte[length];input.readFully(value);return value;
    }
    private static void writeBytes(DataOutputStream out,byte[] bytes)throws IOException {
        out.writeInt(bytes==null?-1:bytes.length);if(bytes!=null)out.write(bytes);
    }
    private byte[] encode(SortedMap<String,Change> changes)throws Exception {
        long length=9;
        for(Map.Entry<String,Change> row:changes.entrySet())length+=2+row.getKey().length()+8+(row.getValue().before==null?0:row.getValue().before.length)+row.getValue().after.length;
        if(length>LIMIT)throw new IOException("Document transaction size");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        out.writeInt(MAGIC);out.writeByte(changes.isEmpty()?0:1);
        if(!changes.isEmpty()) {
            out.writeInt(changes.size());
            for(Map.Entry<String,Change> row:changes.entrySet()){out.writeUTF(row.getKey());writeBytes(out,row.getValue().before);writeBytes(out,row.getValue().after);}
        }
        return bytes.toByteArray();
    }
    public void recover()throws Exception {RecoverableFileStore.atomic(()->{recoverLocked();return null;});}
    private void recoverLocked()throws Exception {
        byte[] current=journal.read();if(current==null)return;
        SortedMap<String,Change> changes=decode(current);if(changes.isEmpty())return;
        // Check the whole set before the first write. Unrelated later edits are never rolled back.
        for(Map.Entry<String,Change> row:changes.entrySet()) {
            byte[] actual=documents.get(row.getKey()).readWithLegacyBackup();Change change=row.getValue();
            if(!Arrays.equals(actual,change.before)&&!Arrays.equals(actual,change.after))throw new IOException("Document transaction conflict");
        }
        for(Map.Entry<String,Change> row:changes.entrySet()) {
            RecoverableFileStore store=documents.get(row.getKey());byte[] actual=store.readWithLegacyBackup();
            store.commit(actual,row.getValue().after);
        }
        journal.commit(current,encode(new TreeMap<>()));
    }
    public void commit(Map<String,byte[]> expected,Map<String,byte[]> proposed)throws Exception {
        RecoverableFileStore.atomic(()->{
            recoverLocked();
            if(!documents.keySet().equals(expected.keySet())||!documents.keySet().equals(proposed.keySet()))throw new IOException("Document set mismatch");
            SortedMap<String,Change> changes=new TreeMap<>();boolean changed=false;
            for(String key:documents.keySet()) {
                byte[] before=expected.get(key)==null?null:expected.get(key).clone(),after=proposed.get(key).clone();
                RecoverableFileStore store=documents.get(key);store.validate(after);
                if(!Arrays.equals(store.readWithLegacyBackup(),before))throw new IOException("Document changed; reload required");
                changes.put(key,new Change(before,after));changed|=!Arrays.equals(before,after);
            }
            if(changed){byte[] old=journal.read();journal.commit(old,encode(changes));recoverLocked();}
            return null;
        });
    }
}
