package com.rehab2.patient;

import com.rehab2.data.RecoverableFileStore;
import java.io.*;
import java.security.MessageDigest;
import java.util.Arrays;

/** Roll forward under the profile lock. The private intent is the commit point.
 * A missing medium or foreign revision blocks replay rather than overwriting it. */
public final class SetupCommit {
    public interface Host {
        String owner() throws Exception;
        RecoverableFileStore photo(String extension) throws Exception;
        void preferences(int grid, byte[] document) throws Exception;
    }
    private final Host host;
    private final RecoverableFileStore intent,profile;
    private static final int MIB=1024*1024;
    private static final byte[] DONE={0};
    public SetupCommit(File marker, RecoverableFileStore.AtomicReplace replace,
                       RecoverableFileStore profile, Host host) {
        this.profile=profile;this.host=host;
        intent=new RecoverableFileStore(marker,25*MIB,bytes->{
            if(Arrays.equals(bytes,DONE))return;
            int n=bytes.length-32;
            check(n>0);
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            d.update(bytes,0,n);
            check(MessageDigest.isEqual(d.digest(),Arrays.copyOfRange(bytes,n,n+32)));
        },replace);
    }
    private static void check(boolean ok)throws IOException {
        if(!ok)throw new IOException("Setup revision mismatch");
    }
    public static byte[] stamp(byte[] data)throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(data==null?new byte[0]:data);
    }
    private static void put(DataOutputStream out,byte[] value)throws IOException {
        out.writeInt(value.length);out.write(value);
    }
    private static byte[] get(DataInputStream in,int max)throws IOException {
        int n=in.readInt();check(n>0&&n<=max&&n<=in.available());
        byte[] value=new byte[n];in.readFully(value);return value;
    }
    private static void extension(String ext)throws Exception {
        check("png".equals(ext)||"jpg".equals(ext)||"webp".equals(ext));
    }
    public void publish(String owner,byte[] expected,byte[] next,int grid,
                        String ext,byte[] picture,byte[] priorImage)throws Exception {
        byte[] marker=intent.read();
        check(marker==null||Arrays.equals(marker,DONE));
        check(owner.equals(host.owner())&&grid>=3&&grid<=6);
        profile.validate(next);
        byte[] before=profile.readWithLegacyBackup();
        check(Arrays.equals(stamp(before),expected));
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(buf)){
            out.writeInt(1);out.writeUTF(owner);out.writeInt(grid);
            put(out,expected);put(out,next);
            out.writeBoolean(picture!=null);
            if(picture!=null){
                extension(ext);
                RecoverableFileStore file=host.photo(ext);
                check(picture.length<=8*MIB);
                file.validate(picture);
                check(Arrays.equals(stamp(file.readWithLegacyBackup()),priorImage));
                out.writeUTF(ext);put(out,priorImage);put(out,picture);
            }
            out.write(stamp(buf.toByteArray()));
        }
        intent.commit(marker,buf.toByteArray());
        recover();
    }
    public void recover()throws Exception{
        byte[] marker=intent.read();
        if(marker==null||Arrays.equals(marker,DONE))return;
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(marker,0,marker.length-32))){
            check(in.readInt()==1&&in.readUTF().equals(host.owner()));
            int grid=in.readInt();check(grid>=3&&grid<=6);
            byte[] expected=get(in,32),next=get(in,16*MIB),current=profile.readWithLegacyBackup();
            profile.validate(next);
            check(Arrays.equals(current,next)||Arrays.equals(stamp(current),expected));
            if(in.readBoolean()){
                String ext=in.readUTF();extension(ext);
                byte[] original=get(in,32),photo=get(in,8*MIB);
                RecoverableFileStore file=host.photo(ext);
                byte[] old=file.readWithLegacyBackup();
                check(in.available()==0&&(Arrays.equals(old,photo)||Arrays.equals(stamp(old),original)));
                file.commit(old,photo);
            }
            check(in.available()==0);
            profile.commit(current,next);
            host.preferences(grid,next);
            intent.commit(marker,DONE);
        }
    }
}
