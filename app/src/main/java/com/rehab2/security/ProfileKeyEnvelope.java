package com.rehab2.security;

import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

/** AndroidKeyStore interoperable OAEP parameters. The independent approval pins
 * the complete sealed file before this device is allowed to open it. */
public final class ProfileKeyEnvelope {
    private ProfileKeyEnvelope(){}
    public static String digest(byte[] bytes) throws GeneralSecurityException {
        StringBuilder out=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))
            out.append(Integer.toHexString((b&255)+256).substring(1));
        return out.toString();
    }
    public static Cipher cipher(Key key,int mode) throws GeneralSecurityException {
        Cipher c=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        c.init(mode,key,new OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA1,PSource.PSpecified.DEFAULT));
        return c;
    }
    public static byte[] open(PrivateKey key,byte[] encrypted) throws GeneralSecurityException {
        if(encrypted.length!=384)throw new GeneralSecurityException("PROFILE_PACKAGE_SIZE");
        byte[] raw=cipher(key,Cipher.DECRYPT_MODE).doFinal(encrypted);
        if(raw.length==32)return raw;
        Arrays.fill(raw,(byte)0);
        throw new GeneralSecurityException("PROFILE_KEY_SIZE");
    }
}
