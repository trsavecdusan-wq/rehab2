package com.rehab2.security;

import com.rehab2.data.ProtectedEnvelope;
import java.io.*;
import java.util.Arrays;

/**
 * An existing private, pre-upgrade backup and its independently held random key
 * are both required. Never scan external storage or accept an imported file.
 * No plaintext extraction and no ability to replace an existing PIN.
 */
public final class FirstOwnerArchive {
    private FirstOwnerArchive() {}

    public static File oldest(File noBackup, long installedAt) throws IOException {
        File base = noBackup.getCanonicalFile();
        File dir = new File(base, "backup-v1/archives");
        if (!dir.equals(dir.getCanonicalFile()) || !dir.isDirectory()) return null;
        File[] entries = dir.listFiles();
        if (entries == null) return null;
        File first = null;
        for (File file : entries) {
            if (!file.getName().endsWith(".rhb")) continue;
            if (!file.getName().matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}\\.rhb")
                    || !file.equals(file.getCanonicalFile()) || !file.isFile()
                    || file.lastModified() <= 0) return null;
            if (first == null || file.lastModified() < first.lastModified()) first = file;
        }
        if (first == null || first.lastModified() >= installedAt) return null;
        for (File f : entries) if (!f.equals(first) && f.getName().endsWith(".rhb")
                && f.lastModified() == first.lastModified()) return null;
        return first;
    }

    public static boolean authenticate(File noBackup, long installedAt, String id, char[] key) {
        try {
            if (key.length != 64) return false;
            for (char c : key) if (!(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z'
                    || c >= '0' && c <= '9' || c == '-' || c == '_')) return false;
            File file = oldest(noBackup, installedAt);
            if (file == null || !file.getName().equals(id)) return false;
            try (FileInputStream input = new FileInputStream(file)) {
                return ProtectedEnvelope.verifyStream(key, input) > 0;
            }
        } catch (Exception rejected) {
            return false;
        } finally {
            Arrays.fill(key, '\0');
        }
    }
}
