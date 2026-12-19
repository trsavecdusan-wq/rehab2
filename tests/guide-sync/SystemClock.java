package android.os;

// Synthetic time including sleep. Only the isolated guide JVM sees this class.
public final class SystemClock {
    private static volatile long elapsed = 120000;
    private SystemClock() {}
    public static long elapsedRealtime(){return elapsed;}
    public static void sleepForTest(long delta){elapsed+=delta;}
}
