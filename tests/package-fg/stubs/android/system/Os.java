package android.system;

/** Desktop regression adapter only. Android instrumentation exercises real Os.rename. */
public final class Os {
    public static void rename(String from, String to) throws java.io.IOException {
        java.nio.file.Files.move(java.nio.file.Path.of(from), java.nio.file.Path.of(to),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }
}
