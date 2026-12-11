package android.util;
/** JVM test substitute: never sends synthetic diagnostics to Android's log. */
public final class Log {
    public static int d(String tag, String message) { return 0; }
    public static int i(String tag, String message) { return 0; }
}
