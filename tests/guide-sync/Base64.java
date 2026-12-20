package android.util;
public final class Base64 {
    public static final int NO_WRAP=2;
    public static String encodeToString(byte[] value,int flags){
        if(flags!=11)throw new AssertionError();
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
    public static String encodeToString(byte[] value,int from,int size,int flags){
        return encodeToString(java.util.Arrays.copyOfRange(value,from,from+size),flags);
    }
    public static byte[] decode(String s,int flags){
        if(flags==NO_WRAP)return java.util.Base64.getDecoder().decode(s);
        if(flags!=11)throw new AssertionError();
        return java.util.Base64.getUrlDecoder().decode(s);
    }
}
