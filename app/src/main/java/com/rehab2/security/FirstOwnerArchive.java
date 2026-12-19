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

    public enum Result { VERIFIED, VALID_FORMAT, LENGTH, FORMAT, ARCHIVE_CHANGED, UNREADABLE, REJECTED }

    // Only the literal separators shown by the owner's offline viewer are optional.
    // Never "correct" similar-looking characters, case or key material.
    public static Result checkInput(char[] raw, char[] key) {
        if (key.length != 64) throw new IllegalArgumentException();
        Arrays.fill(key, '\0');
        int n=0;
        for(int i=0;i<raw.length;i++){
            char c=raw[i];
            if(c==' ' && n>0 && n<64 && n%8==0 && raw[i-1]!=' ')continue;
            if(!(c>='A'&&c<='Z'||c>='a'&&c<='z'||c>='0'&&c<='9'||c=='-'||c=='_'))return Result.FORMAT;
            if(n==64)return Result.LENGTH;
            key[n++]=c;
        }
        return n==64?Result.VALID_FORMAT:Result.LENGTH;
    }

    public static boolean authenticate(File noBackup,long installedAt,String id,char[] raw){
        return verify(noBackup,installedAt,id,raw)==Result.VERIFIED;
    }

    public static Result verify(File noBackup,long installedAt,String id,char[] raw){
        char[] key=new char[64];
        try {
            Result format=checkInput(raw,key);
            if(format!=Result.VALID_FORMAT)return format;
            File file=oldest(noBackup,installedAt);
            if(file==null||!file.getName().equals(id))return Result.ARCHIVE_CHANGED;
            try(FileInputStream input=new FileInputStream(file)){
                return ProtectedEnvelope.verifyStream(key,input)>0?Result.VERIFIED:Result.REJECTED;
            }
        } catch (IOException unavailable) {
            return Result.UNREADABLE;
        } catch (Exception rejected) {
            return Result.REJECTED;
        } finally {
            Arrays.fill(key,'\0');
            Arrays.fill(raw,'\0');
        }
    }
}
