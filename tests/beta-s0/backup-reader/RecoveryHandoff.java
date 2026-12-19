package com.novarehab.s0backup;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

/** One authenticated instrumentation run. Private key never leaves this process.
 * No general-purpose decrypt operation. No plaintext on disk or in Android extras. */
final class RecoveryHandoff {
    interface Announce { void ready(String challenge) throws Exception; }
    static final int CIPHER_BYTES=384;
    private static final String SCHEME="RHB1";
    private static final OAEPParameterSpec OAEP=new OAEPParameterSpec(
        "SHA-256","MGF1",MGF1ParameterSpec.SHA256,PSource.PSpecified.DEFAULT);

    static char[] receive(File directory,String candidate,String commitment,long waitMs,Announce announce) throws Exception {
        if(candidate==null||!candidate.matches("[0-9a-f]{64}")||commitment==null||
           !commitment.matches("[0-9a-f]{64}")||!directory.isDirectory()||
           !directory.equals(directory.getCanonicalFile()))throw new IOException("HANDOFF_REQUEST");
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");
        generator.initialize(3072);
        KeyPair pair=generator.generateKeyPair();
        String id=UUID.randomUUID().toString();
        File slot=new File(directory,"handoff-"+id);
        if(!slot.mkdir())throw new IOException("HANDOFF_SLOT");
        File packet=new File(slot,"sealed.bin");
        byte[] ciphertext=new byte[CIPHER_BYTES];
        byte[] plain=null;
        boolean cleared=false;
        try {
            String pub=Base64.getUrlEncoder().withoutPadding().encodeToString(pair.getPublic().getEncoded());
            long start=System.nanoTime();
            announce.ready(SCHEME+"."+id+"."+pub);
            while(!packet.exists()||packet.length()<CIPHER_BYTES) {
                if(System.nanoTime()-start>=TimeUnit.MILLISECONDS.toNanos(waitMs))throw new IOException("HANDOFF_TIMEOUT");
                Thread.sleep(100);
            }
            if(!packet.isFile()||!packet.getCanonicalFile().equals(packet)||packet.length()!=CIPHER_BYTES)
                throw new IOException("HANDOFF_PACKET");
            try(DataInputStream input=new DataInputStream(new FileInputStream(packet))){
                input.readFully(ciphertext);
                if(input.read()!=-1)throw new IOException("HANDOFF_PACKET");
            }
            try {
                Cipher c=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
                c.init(Cipher.DECRYPT_MODE,pair.getPrivate(),OAEP);
                plain=c.doFinal(ciphertext);
            } catch(GeneralSecurityException invalid){throw new IOException("HANDOFF_INVALID");}
            if(plain.length!=64)throw new IOException("HANDOFF_INVALID");
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            hash.update((SCHEME+"."+candidate+".").getBytes(StandardCharsets.US_ASCII));
            byte[] actual=hash.digest(plain);
            byte[] expected=new byte[32];
            for(int i=0;i<32;i++)expected[i]=(byte)Integer.parseInt(commitment.substring(i*2,i*2+2),16);
            if(!MessageDigest.isEqual(actual,expected))throw new IOException("HANDOFF_INVALID");
            for(byte b:plain)if(!((b>='A'&&b<='Z')||(b>='a'&&b<='z')||(b>='0'&&b<='9')||b=='-'||b=='_'))
                throw new IOException("HANDOFF_INVALID");
            if(!packet.delete()||!slot.delete())throw new IOException("HANDOFF_CLEANUP");
            cleared=true;
            char[] password=new char[plain.length];
            for(int i=0;i<plain.length;i++)password[i]=(char)plain[i];
            return password;
        } finally {
            if(plain!=null)Arrays.fill(plain,(byte)0);
            Arrays.fill(ciphertext,(byte)0);
            if(!cleared && slot.equals(slot.getCanonicalFile())) { packet.delete(); slot.delete(); }
        }
    }
}
