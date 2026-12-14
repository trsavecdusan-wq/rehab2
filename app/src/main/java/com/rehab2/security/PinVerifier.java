package com.rehab2.security;

import java.security.*;
import java.util.Arrays;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Fixed-cost salted verifier; no reversible PIN, default PIN or master override.
 * PBKDF2-HMAC-SHA1 is available on API 21. Its use as a PRF does not rely on
 * SHA-1 collision resistance. The complete verifier is additionally Keystore encrypted.
 */
public final class PinVerifier {
    private static final int ITERATIONS=600000;
    public static boolean valid(char[] pin) {
        if(pin==null||pin.length<6||pin.length>12)return false;
        for(char c:pin)if(c<'0'||c>'9')return false;
        return true;
    }
    public static byte[] create(char[] pin)throws GeneralSecurityException {
        if(!valid(pin))throw new GeneralSecurityException("PIN_FORMAT");
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        byte[] hash=derive(pin,salt),record=new byte[49];record[0]=1;
        System.arraycopy(salt,0,record,1,16);System.arraycopy(hash,0,record,17,32);
        Arrays.fill(hash,(byte)0);return record;
    }
    public static boolean verify(char[] pin,byte[] record)throws GeneralSecurityException {
        if(record==null||record.length!=49||record[0]!=1)throw new GeneralSecurityException("PIN_RECORD");
        if(!valid(pin))return false;
        byte[] actual=derive(pin,Arrays.copyOfRange(record,1,17));
        try{return MessageDigest.isEqual(actual,Arrays.copyOfRange(record,17,49));}
        finally{Arrays.fill(actual,(byte)0);}
    }
    private static byte[] derive(char[] pin,byte[] salt)throws GeneralSecurityException {
        PBEKeySpec spec=new PBEKeySpec(pin,salt,ITERATIONS,256);
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();}
        finally{spec.clearPassword();}
    }
    public static long delayMs(int failures) {
        if(failures<3)return 0;
        return Math.min(300000L,30000L << Math.min(4,failures-3));
    }
    /** Monotonic within a boot; bounded wall clock fallback across boot, never an indefinite lockout. */
    public static long remainingMs(int failures,long thenWall,long thenElapsed,int thenBoot,
                                   long nowWall,long nowElapsed,int nowBoot) {
        long delay=delayMs(failures);
        long elapsed=thenBoot>=0&&thenBoot==nowBoot&&nowElapsed>=thenElapsed?nowElapsed-thenElapsed:Math.max(0,nowWall-thenWall);
        return Math.max(0,delay-Math.min(delay,elapsed));
    }
}
