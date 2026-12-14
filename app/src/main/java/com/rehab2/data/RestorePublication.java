package com.rehab2.data;

import java.io.*;
import java.util.*;

/** Durable publication of a caller-selected set of cold application roots.
 * Built on the existing verified journal store. No live caller is enabled yet.
 * The application must be quiescent and run recover BEFORE opening any patient store.
 * No paths are accepted from the journal: keys resolve through a fixed caller map.
 * Every replaced tree is retained beside its original destination for explicit rollback.
 */
public final class RestorePublication {
    private static final int MAGIC=0x52525031,LIMIT=2*1024*1024;
    private final SortedMap<String,File> targets;
    private final RecoverableFileStore journal;
    private final RecoverableFileStore.AtomicReplace move;
    private static final class Row {
        final String key,before,after;
        Row(String key,String before,String after){this.key=key;this.before=before;this.after=after;}
    }
    private static final class Plan {
        final String id;final boolean complete;final SortedMap<String,Row> rows;
        Plan(String id,boolean complete,SortedMap<String,Row> rows){this.id=id;this.complete=complete;this.rows=rows;}
    }
    public RestorePublication(File journal,Map<String,File> targets,RecoverableFileStore.AtomicReplace move)throws Exception {
        if(targets.isEmpty()||targets.size()>2000)throw new IOException("RESTORE_TARGET_COUNT");
        this.targets=new TreeMap<>(targets);this.move=move;
        Set<String> paths=new HashSet<>();
        for(Map.Entry<String,File> item:this.targets.entrySet()) {
            if(!item.getKey().matches("[a-z0-9_-]{1,80}"))throw new IOException("RESTORE_TARGET_KEY");
            File target=item.getValue().getAbsoluteFile();File parent=target.getParentFile();
            if(!parent.isDirectory()||!target.getCanonicalFile().equals(new File(parent.getCanonicalFile(),target.getName())))throw new IOException("RESTORE_TARGET_BOUNDARY");
            String path=target.getCanonicalPath();
            for(String old:paths)if(path.equals(old)||path.startsWith(old+File.separator)||old.startsWith(path+File.separator))throw new IOException("RESTORE_OVERLAPPING_TARGETS");
            paths.add(path);
            String log=journal.getCanonicalPath();if(log.equals(path)||log.startsWith(path+File.separator))throw new IOException("RESTORE_JOURNAL_BOUNDARY");
        }
        this.journal=new RecoverableFileStore(journal,LIMIT,this::decode,PlatformAtomicFiles::replace);
    }
    private static boolean stamp(String value){return value.equals("absent")||value.matches("[a-f0-9]{64}");}
    private Plan decode(byte[] bytes)throws Exception {
        DataInputStream input=new DataInputStream(new ByteArrayInputStream(bytes));
        if(input.readInt()!=MAGIC)throw new IOException("RESTORE_JOURNAL_SCHEMA");
        String id=input.readUTF();if(!UUID.fromString(id).toString().equals(id))throw new IOException("RESTORE_JOURNAL_ID");
        int state=input.readUnsignedByte(),count=input.readInt();if(state>1||count<1||count>targets.size())throw new IOException("RESTORE_JOURNAL_COUNT");
        SortedMap<String,Row> rows=new TreeMap<>();
        for(int i=0;i<count;i++) {
            String key=input.readUTF(),before=input.readUTF(),after=input.readUTF();
            if(!targets.containsKey(key)||rows.containsKey(key)||!stamp(before)||!stamp(after)||before.equals(after))throw new IOException("RESTORE_JOURNAL_ROW");
            rows.put(key,new Row(key,before,after));
        }
        if(input.read()!=-1)throw new IOException("RESTORE_JOURNAL_END");return new Plan(id,state==1,rows);
    }
    private static byte[] encode(Plan plan)throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        out.writeInt(MAGIC);out.writeUTF(plan.id);out.writeByte(plan.complete?1:0);out.writeInt(plan.rows.size());
        for(Row row:plan.rows.values()){out.writeUTF(row.key);out.writeUTF(row.before);out.writeUTF(row.after);}
        out.flush();if(bytes.size()>LIMIT)throw new IOException("RESTORE_JOURNAL_SIZE");return bytes.toByteArray();
    }
    private File side(Plan plan,String key,String suffix) {
        File target=targets.get(key).getAbsoluteFile();return new File(target.getParentFile(),".rehab-restore-"+plan.id+"-"+key+suffix);
    }
    public Map<String,String> inventory()throws Exception {
        return RecoverableFileStore.atomic(()->{recoverLocked();Map<String,String> result=new TreeMap<>();for(String key:targets.keySet())result.put(key,PatientArchive.fingerprint(targets.get(key)));return result;});
    }
    public boolean pending()throws Exception {return RecoverableFileStore.atomic(()->{byte[] bytes=journal.read();return bytes!=null&&!decode(bytes).complete;});}
    /** Prepared sources must be immutable and caller-validated; null explicitly means absent.
     * Before values come from the preview/inventory, never inferred after user review.
     */
    public void publish(Map<String,String> expected,Map<String,File> prepared)throws Exception {
        final Map<String,String> preview=new TreeMap<>(expected);
        final Map<String,File> proposals=new TreeMap<>(prepared);
        RecoverableFileStore.atomic(()->{
            recoverLocked();
            if(!targets.keySet().equals(preview.keySet())||!targets.keySet().equals(proposals.keySet()))throw new IOException("RESTORE_SET_MISMATCH");
            SortedMap<String,Row> changes=new TreeMap<>();
            for(String key:targets.keySet()) {
                String actual=PatientArchive.fingerprint(targets.get(key));if(!actual.equals(preview.get(key)))throw new IOException("RESTORE_TARGET_CHANGED");
                File source=proposals.get(key);String after=source==null?"absent":PatientArchive.fingerprint(source);
                if(source!=null&&after.equals("absent"))throw new IOException("RESTORE_SOURCE_MISSING");
                if(!actual.equals(after))changes.put(key,new Row(key,actual,after));
            }
            if(changes.isEmpty())return null;
            Plan plan=new Plan(UUID.randomUUID().toString(),false,changes);boolean recorded=false;
            try {
                long[] budget={0,0};
                for(Row row:changes.values())if(!row.after.equals("absent")) {
                    File source=proposals.get(row.key),staged=side(plan,row.key,".new");
                    if(staged.getCanonicalPath().startsWith(source.getCanonicalPath()+File.separator))throw new IOException("RESTORE_STAGE_INSIDE_SOURCE");
                    copy(source,staged,budget,0);if(!PatientArchive.fingerprint(staged).equals(row.after)||!PatientArchive.fingerprint(source).equals(row.after))throw new IOException("RESTORE_SOURCE_CHANGED");
                }
                // Nothing is published until every source is staged and verified, and every
                // destination still matches the preview. Concurrent edits stop without overwrite.
                for(Row row:changes.values())if(!PatientArchive.fingerprint(targets.get(row.key)).equals(row.before))throw new IOException("RESTORE_TARGET_CHANGED");
                byte[] previous=journal.read();journal.commit(previous,encode(plan));recorded=true;recoverLocked();
            }finally {
                // Once recorded, only recover may touch these roots. A failed stage is retained
                // if journal publication was ambiguous (fsync failed after rename).
                if(!recorded) {
                    byte[] current=journal.read();boolean reserved=current!=null&&decode(current).id.equals(plan.id);
                    if(!reserved)for(Row row:changes.values())removeNew(side(plan,row.key,".new"));
                }
            }
            return null;
        });
    }
    public void recover()throws Exception {RecoverableFileStore.atomic(()->{recoverLocked();return null;});}
    private int state(Plan plan,Row row)throws Exception {
        String active=PatientArchive.fingerprint(targets.get(row.key)),old=PatientArchive.fingerprint(side(plan,row.key,".before")),next=PatientArchive.fingerprint(side(plan,row.key,".new"));
        if(active.equals(row.after)&&old.equals(row.before)&&next.equals("absent"))return 2;
        if(active.equals("absent")&&old.equals(row.before)&&next.equals(row.after))return 1;
        if(active.equals(row.before)&&old.equals("absent")&&next.equals(row.after))return 0;
        throw new IOException("RESTORE_GENERATION_CONFLICT");
    }
    private void recoverLocked()throws Exception {
        byte[] bytes=journal.read();if(bytes==null)return;Plan plan=decode(bytes);if(plan.complete)return;
        for(Row row:plan.rows.values())state(plan,row); // Validate ALL roots before moving one.
        for(Row row:plan.rows.values()) {
            int state=state(plan,row);if(state==2)continue;
            if(state==0&&!row.before.equals("absent"))move.replace(targets.get(row.key),side(plan,row.key,".before"));
            if(!row.after.equals("absent"))move.replace(side(plan,row.key,".new"),targets.get(row.key));
            if(state(plan,row)!=2)throw new IOException("RESTORE_PUBLISH_VERIFY");
        }
        journal.commit(bytes,encode(new Plan(plan.id,true,plan.rows)));
    }
    /** Bounded fingerprints run before/after copying; this only copies checked regular trees. */
    private static void copy(File source,File target,long[] budget,int depth)throws Exception {
        if(++budget[0]>100000||depth>32)throw new IOException("RESTORE_STAGE_LIMIT");
        if(target.exists())throw new IOException("RESTORE_STAGE_COLLISION");
        if(source.isDirectory()) {
            if(!target.mkdir())throw new IOException("RESTORE_STAGE_CREATE");File[] list=source.listFiles();if(list==null)throw new IOException("RESTORE_SOURCE_UNREADABLE");
            for(File child:list) {
                if(!child.getCanonicalFile().equals(new File(source.getCanonicalFile(),child.getName())))throw new IOException("RESTORE_LINK");
                copy(child,new File(target,child.getName()),budget,depth+1);
            }
            PlatformAtomicFiles.syncDirectory(target);
        }else {
            if(!source.isFile()||!target.createNewFile())throw new IOException("RESTORE_SOURCE_FILE");long expected=source.length(),size=0;
            try(InputStream input=new FileInputStream(source);FileOutputStream output=new FileOutputStream(target)) {
                byte[] b=new byte[65536];int n;while((n=input.read(b))!=-1){size+=n;budget[1]+=n;if(size>expected)throw new IOException("RESTORE_SOURCE_CHANGED");if(budget[1]>ProtectedEnvelope.STREAM_LIMIT)throw new IOException("RESTORE_STAGE_LIMIT");output.write(b,0,n);}if(size!=expected)throw new IOException("RESTORE_SOURCE_CHANGED");output.getFD().sync();
            }
        }
        PlatformAtomicFiles.syncDirectory(target.getAbsoluteFile().getParentFile());
    }
    private static void removeNew(File file)throws Exception {
        if(!file.exists())return;
        if(!file.getCanonicalFile().equals(new File(file.getAbsoluteFile().getParentFile().getCanonicalFile(),file.getName())))throw new IOException("RESTORE_CLEANUP_LINK");
        if(file.isDirectory()){File[] list=file.listFiles();if(list==null)throw new IOException("RESTORE_CLEANUP");for(File child:list)removeNew(child);}
        if(!file.delete())throw new IOException("RESTORE_CLEANUP");
    }
}
