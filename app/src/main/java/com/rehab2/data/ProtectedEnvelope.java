package com.rehab2.data;

import java.io.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Versioned authenticated encryption. Header/KDF bounds are fixed, not chosen by the input file. */
public final class ProtectedEnvelope {
    private static final byte[] MAGIC={'R','H','B','K',1};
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
}
