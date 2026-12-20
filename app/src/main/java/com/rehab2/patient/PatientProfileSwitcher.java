package com.rehab2.patient;

import java.io.*;
import java.util.*;
import com.rehab2.data.RecoverableFileStore;

/** Uses the image store's UUIDs; snapshots only the active patient's profile file. */
public final class PatientProfileSwitcher {
    private static final Object LOCK = new Object();
    public interface AtomicReplace { void replace(File source, File target) throws Exception; }
    private final File root, profile; private final PatientImageStore images;
    private final AtomicReplace replace;
    private final RecoverableFileStore.Validator validator;
    public PatientProfileSwitcher(File root, File profile, AtomicReplace replace, RecoverableFileStore.Validator validator) {
        this.root=root; this.profile=profile; this.replace=replace; this.validator=validator; this.images=new PatientImageStore(root);
    }
    private RecoverableFileStore.Recovery setup=()->{};
    public PatientProfileSwitcher withSetup(RecoverableFileStore.Recovery hook){setup=hook;return this;}
    public void exclusive(String id, RecoverableFileStore.Recovery task) throws Exception {
        synchronized(LOCK){ recover(); images.forCurrentPatient(id,()->{task.run();return null;}); }
    }
    private File snapshot(String id) throws IOException {
        try { if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException(); }
        catch (IllegalArgumentException e) { throw new IOException("Invalid patient UUID",e); }
        File dir=new File(root,id);
        if (!dir.isDirectory()) throw new IOException("Unknown patient");
        return new File(dir,"profile-snapshot.json");
    }
    private File journal() { return new File(root,"profile-switch.pending"); }
    private RecoverableFileStore store(File file) {
        return new RecoverableFileStore(file,16*1024*1024,file.equals(journal())?bytes->{
            if(bytes.length!=1||(bytes[0]!=0&&bytes[0]!=1))throw new IOException("Invalid profile transaction");
        }:validator,replace::replace);
    }
    private byte[] read(File file) throws Exception {
        byte[] bytes=store(file).readWithLegacyBackup();
        return bytes==null?"{}".getBytes(java.nio.charset.StandardCharsets.UTF_8):bytes;
    }
    private void write(File file, byte[] bytes) throws Exception {
        RecoverableFileStore store=store(file);byte[] before=store.readWithLegacyBackup();store.commit(before,bytes);
    }
    /** A crash before the identity commit restores old data; after it restores new data. */
    public void recover() throws Exception {
        synchronized (LOCK) {
            setup.run();
            byte[] pending=store(journal()).readWithLegacyBackup();
            if(pending==null||pending[0]==0)return;
            File saved=snapshot(images.currentPatientId());
            if (!saved.isFile()) throw new IOException("Missing recovery profile");
            write(profile,read(saved));
            write(journal(),new byte[]{0});
        }
    }
    public List<String> listPatients() throws Exception {
        synchronized (LOCK) {
            recover(); images.currentPatientId();
            List<String> ids=new ArrayList<>();
            File[] files=root.listFiles();
            if (files!=null) for (File file:files) {
                try { if (file.isDirectory() && UUID.fromString(file.getName()).toString().equals(file.getName())) ids.add(file.getName()); }
                catch (IllegalArgumentException ignored) {}
            }
            Collections.sort(ids); return ids;
        }
    }
    public byte[] profileFor(String id) throws Exception {
        synchronized (LOCK) { recover(); return read(id.equals(images.currentPatientId())?profile:snapshot(id)); }
    }
    public interface ProfileUpdate { byte[] apply(byte[] current) throws Exception; }
    /** Same lock and atomic replacement as profile switching: no read/modify/write lost fields. */
    public void updateProfile(String id, boolean requireActive, ProfileUpdate update) throws Exception {
        synchronized (LOCK) {
            recover(); String active=images.currentPatientId();
            if (requireActive && !id.equals(active)) throw new IOException("Patient changed");
            File target=id.equals(active)?profile:snapshot(id);
            write(target,update.apply(read(target)));
        }
    }
    public String createPatient(byte[] initialProfile) throws Exception {
        synchronized (LOCK) {
            recover(); images.currentPatientId(); String id=images.createPatient();
            write(snapshot(id),initialProfile); return id;
        }
    }
    /** Compare and switch under the same lock as profile reads and writes. */
    public void selectIfCurrent(String expected, String id) throws Exception {
        synchronized (LOCK) {
            recover();
            if (!images.currentPatientId().equals(expected)) throw new IOException("Stale selection");
            snapshot(id);
            selectPatient(id);
        }
    }
    public void selectPatient(String id) throws Exception {
        synchronized (LOCK) {
            recover(); String old=images.currentPatientId(); if (old.equals(id)) return;
            File next=snapshot(id);
            if(!next.isFile()&&!new File(next.getPath()+".bak").isFile())throw new IOException("Missing selected patient profile");
            byte[] current=read(profile), target=read(next);
            write(snapshot(old),current); write(next,target); write(journal(),new byte[]{1});
            try {
                write(profile,target); images.selectPatient(id);
                write(journal(),new byte[]{0});
            } catch (Exception error) {
                try { recover(); } catch (Exception recovery) { error.addSuppressed(recovery); }
                throw error;
            }
        }
    }
}
