package com.rehab2.data;

import java.io.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Versioned authenticated encryption. Header/KDF bounds are fixed, not chosen by the input file. */
public final class ProtectedEnvelope {
    private static final byte[] MAGIC={'R','H','B','K',1};
    private static final byte[] STREAM_MAGIC={'R','H','B','K',2};
    private static final int CHUNK=256*1024;
    public static final long STREAM_LIMIT=64L*1024*1024*1024;
    public static final int LIMIT=16*1024*1024;
    private static byte[] random(int n){byte[] b=new byte[n];new SecureRandom().nextBytes(b);return b;}
    public static byte[] seal(SecretKey key,byte[] aad,byte[] plain) throws GeneralSecurityException {
        if(plain.length>LIMIT)throw new IllegalArgumentException("Too large");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key);c.updateAAD(aad);
        byte[] iv=c.getIV(),body=c.doFinal(plain),out=new byte[iv.length+body.length];
        if(iv.length!=12)throw new GeneralSecurityException("IV length");
        System.arraycopy(iv,0,out,0,12);System.arraycopy(body,0,out,12,body.length);return out;
    }
    public static byte[] open(SecretKey key,byte[] aad,byte[] bytes) throws GeneralSecurityException {
        if(bytes.length<28||bytes.length>LIMIT+28)throw new GeneralSecurityException("Envelope size");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Arrays.copyOf(bytes,12)));c.updateAAD(aad);
        return c.doFinal(bytes,12,bytes.length-12);
    }
    private static SecretKey derive(char[] password,byte[] salt) throws GeneralSecurityException {
        if(password.length<12||password.length>256)throw new GeneralSecurityException("Password length");
        PBEKeySpec p=new PBEKeySpec(password,salt,210000,256);
        try {byte[] raw=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(p).getEncoded();try{return new SecretKeySpec(raw,"AES");}finally{Arrays.fill(raw,(byte)0);}}
        finally{p.clearPassword();}
    }
    public static byte[] export(char[] password,byte[] plain) throws GeneralSecurityException {
        byte[] salt=random(16),header=new byte[21];System.arraycopy(MAGIC,0,header,0,5);System.arraycopy(salt,0,header,5,16);
        byte[] encrypted=seal(derive(password,salt),header,plain),out=Arrays.copyOf(header,header.length+encrypted.length);
        System.arraycopy(encrypted,0,out,header.length,encrypted.length);return out;
    }
    public static byte[] restore(char[] password,byte[] file) throws GeneralSecurityException {
        if(file.length<49||file.length>LIMIT+49||!Arrays.equals(MAGIC,Arrays.copyOf(file,5)))throw new GeneralSecurityException("Unsupported backup");
        byte[] header=Arrays.copyOf(file,21);
        return open(derive(password,Arrays.copyOfRange(header,5,21)),header,Arrays.copyOfRange(file,21,file.length));
    }

    /** Version 2 supports full media archives without buffering them in RAM.
     * Every bounded chunk and the mandatory final record are authenticated in order.
     * Streams remain caller-owned; the source must be a consistent patient snapshot.
     */
    public static void exportStream(char[] password, InputStream plain, OutputStream encrypted) throws Exception {
        byte[] salt=random(16),header=new byte[21];
        System.arraycopy(STREAM_MAGIC,0,header,0,5);System.arraycopy(salt,0,header,5,16);
        SecretKey key=derive(password,salt);
        DataOutputStream out=new DataOutputStream(encrypted);out.write(header);
        byte[] buffer=new byte[CHUNK];long index=0,total=0;
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try {
            while(true) {
                int size=0;
                while(size<buffer.length) {
                    int count=plain.read(buffer,size,buffer.length-size);
                    if(count<0)break;
                    if(count==0)throw new IOException("Snapshot stream stalled");
                    size+=count;
                }
                if(size==0)break;
                if(total>STREAM_LIMIT-size)throw new IOException("Backup size limit");
                digest.update(buffer,0,size);total+=size;
                byte[] record=new byte[size+1];record[0]=1;System.arraycopy(buffer,0,record,1,size);
                try {writeRecord(out,key,header,index++,record);} finally {Arrays.fill(record,(byte)0);}
            }
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream end=new DataOutputStream(bytes);
            end.writeByte(0);end.writeLong(total);end.write(digest.digest());
            writeRecord(out,key,header,index,bytes.toByteArray());out.flush();
        } finally {Arrays.fill(buffer,(byte)0);}
    }

    /** Writes only to a new private staging file. No caller may activate partial plaintext.
     * On any authentication, order, length, truncation or I/O error, this stage is removed.
     * Existing destinations are refused, so a failed import cannot overwrite patient data.
     */
    public static long restoreStream(char[] password, InputStream encrypted, File newPrivateStage) throws Exception {
        File parent=newPrivateStage.getAbsoluteFile().getParentFile();
        if(!parent.isDirectory() || !new File(parent.getCanonicalFile(),newPrivateStage.getName()).equals(newPrivateStage.getCanonicalFile()))
            throw new IOException("Unsafe backup stage");
        if(!newPrivateStage.createNewFile())throw new IOException("Backup stage already exists");
        boolean valid=false;
        try {
            long total;
            try(FileOutputStream output=new FileOutputStream(newPrivateStage)) {
                total=readStream(password,encrypted,output);output.getFD().sync();
            }
            valid=true;return total;
        } finally {
            if(!valid && newPrivateStage.exists() && !newPrivateStage.delete())
                throw new IOException("Invalid backup stage cleanup failed");
        }
    }

    /** Validate without extracting anything. Used before publishing a completed backup. */
    public static long verifyStream(char[] password,InputStream encrypted)throws Exception {
        return readStream(password,encrypted,new OutputStream(){
            @Override public void write(int value){}
            @Override public void write(byte[] bytes,int offset,int length){}
        });
    }

    private static void writeRecord(DataOutputStream out,SecretKey key,byte[] header,long index,byte[] plain)throws Exception {
        byte[] encrypted=seal(key,streamAad(header,index),plain);
        out.writeInt(encrypted.length);out.write(encrypted);
    }
    private static byte[] streamAad(byte[] header,long index)throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        out.write(header);out.writeLong(index);return bytes.toByteArray();
    }
    // Also used by the package-local offline inventory reader. Treat staged bytes as
    // untrusted until the final authenticated record has been verified and this returns.
    static long readStream(char[] password,InputStream encrypted,OutputStream stage)throws Exception {
        DataInputStream input=new DataInputStream(encrypted);
        byte[] header=new byte[21];input.readFully(header);
        if(!Arrays.equals(STREAM_MAGIC,Arrays.copyOf(header,5)))throw new GeneralSecurityException("Unsupported streaming backup");
        SecretKey key=derive(password,Arrays.copyOfRange(header,5,21));
        MessageDigest digest=MessageDigest.getInstance("SHA-256");long index=0,total=0;boolean shortDataSeen=false;
        while(true) {
            int length=input.readInt();
            if(length<29||length>CHUNK+29)throw new GeneralSecurityException("Invalid backup record length");
            byte[] encryptedRecord=new byte[length];input.readFully(encryptedRecord);
            byte[] plain=open(key,streamAad(header,index++),encryptedRecord);
            try {
                if(plain[0]==0) {
                    if(plain.length!=41)throw new GeneralSecurityException("Invalid backup final record");
                    DataInputStream end=new DataInputStream(new ByteArrayInputStream(plain,1,plain.length-1));
                    long expected=end.readLong();byte[] hash=new byte[32];end.readFully(hash);
                    if(expected!=total || !MessageDigest.isEqual(hash,digest.digest()) || input.read()!=-1)
                        throw new GeneralSecurityException("Incomplete or trailing backup data");
                    return total;
                }
                if(plain[0]!=1 || plain.length<2 || shortDataSeen || total>STREAM_LIMIT-(plain.length-1))
                    throw new GeneralSecurityException("Invalid backup data record");
                shortDataSeen=plain.length<CHUNK+1;
                total+=plain.length-1;digest.update(plain,1,plain.length-1);
                stage.write(plain,1,plain.length-1);
            } finally {Arrays.fill(plain,(byte)0);}
        }
    }
}
