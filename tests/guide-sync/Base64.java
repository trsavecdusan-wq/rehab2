package android.util;
public final class Base64 {
    public static String encodeToString(byte[] value,int flags){
        if(flags!=11)throw new AssertionError();
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
    public static byte[] decode(String s,int flags){
        if(flags!=11)throw new AssertionError();
        return java.util.Base64.getUrlDecoder().decode(s);
    }
}
