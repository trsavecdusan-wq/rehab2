package com.rehab2.recovery;

/** Only observed Java startup failures count. Force-stop, task removal and reboot do not. */
public final class StartupFailurePolicy {
    public static final int LIMIT = 3;
    private StartupFailurePolicy() {}
    public static int next(long recordedVersion, long currentVersion, int failures) {
        return recordedVersion == currentVersion ? Math.min(LIMIT, Math.min(LIMIT, Math.max(0, failures)) + 1) : 1;
    }
    public static boolean recover(long recordedVersion, long currentVersion, int failures) {
        return recordedVersion == currentVersion && failures >= LIMIT;
    }
    public static String module(String className) {
        if (className.startsWith("com.rehab2.calls.")) return "calls";
        if (className.startsWith("com.rehab2.aac.Live")) return "monitor";
        if (className.startsWith("com.rehab2.settings.L10n")) return "localization";
        if (className.startsWith("com.rehab2.aac.")) return "speech_or_aac";
        if (className.startsWith("com.rehab2.")) return "communicator";
        return "unknown";
    }
}
