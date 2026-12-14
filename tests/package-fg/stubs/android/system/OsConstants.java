package android.system;
/** JVM test values only, never packaged in the app. */
public final class OsConstants {
    public static final int O_RDONLY=0;
    public static boolean S_ISDIR(int mode){return mode==16384;}
}
