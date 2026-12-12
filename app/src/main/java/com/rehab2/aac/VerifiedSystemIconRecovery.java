package com.rehab2.aac;

import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.Collection;
import java.util.Locale;

/** Local, byte-verified system artwork only. Never replaces an existing unknown file. */
public final class VerifiedSystemIconRecovery {
    private static final long MAX_BYTES = 4L * 1024 * 1024;
    private VerifiedSystemIconRecovery() {}

    public static boolean eligible(String source, boolean edited, boolean locked, boolean translatedManually) {
        return "SYSTEM".equals(source) && !edited && !locked && !translatedManually;
    }

    private static File inside(File root, String path) throws Exception {
        if (path == null || !path.matches("system/[A-Za-z0-9_-]+\\.(png|jpg|webp)")) return null;
        File directory = new File(root, "system").getCanonicalFile();
        if (!directory.getParentFile().equals(root.getCanonicalFile())) return null;
        File file = new File(root, path).getCanonicalFile();
        return directory.equals(file.getParentFile()) ? file : null;
    }

    public static String digest(File file) throws Exception {
        if (!file.isFile() || file.length() <= 0 || file.length() > MAX_BYTES) return "";
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[8192]; int count; long total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_BYTES) return "";
                hash.update(buffer, 0, count);
            }
        }
        StringBuilder result = new StringBuilder(64);
        for (byte b : hash.digest()) result.append(String.format(Locale.ROOT, "%02x", b & 255));
        return result.toString();
    }

    /** A missing legacy system file may be recovered; unknown bytes must stay the chosen image. */
    public static File reviewed(File root, String legacyPath, Collection<String> legacyHashes, String reviewedPath,
                                String reviewedHash, byte[] bundled, SystemIconUpgrade.AtomicReplace replace) throws Exception {
        File legacy = inside(root, legacyPath);
        if (legacy == null || legacyHashes == null || legacyHashes.isEmpty()) return null;
        for (String hash : legacyHashes) if (hash == null || !hash.matches("[0-9a-f]{64}")) return null;
        if (legacy.exists() && !legacyHashes.contains(digest(legacy))) return null;
        return missing(root, reviewedPath, reviewedHash, bundled, replace);
    }

    /** Restore only an absent bundled copy. Corrupt or personal replacements require review. */
    public static File missing(File root, String path, String hash, byte[] bundled,
                               SystemIconUpgrade.AtomicReplace replace) throws Exception {
        File target = inside(root, path);
        if (target == null || bundled == null || bundled.length == 0 || bundled.length > MAX_BYTES ||
            hash == null || !hash.equals(SystemIconUpgrade.sha256(bundled))) return null;
        if (target.exists()) return hash.equals(digest(target)) ? target : null;
        SystemIconUpgrade.install(target, bundled, Collections.emptySet(), replace);
        return hash.equals(digest(target)) ? target : null;
    }
}
