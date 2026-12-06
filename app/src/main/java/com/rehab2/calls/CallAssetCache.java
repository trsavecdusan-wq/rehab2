package com.rehab2.calls;

import java.io.*;
import java.security.*;

/** Per-pairing, content-addressed receiver cache. Never trust a sender-supplied path. */
public final class CallAssetCache {
    private final File directory;
    private static final long MAX_ASSET = 8L * 1024 * 1024;
    private static final long MAX_CACHE = 128L * 1024 * 1024;
    public CallAssetCache(File root, String pairingId) throws IOException {
        if(pairingId==null || !pairingId.matches("[A-Za-z0-9_-]{1,128}")) throw new IOException("Invalid pairing");
        directory=new File(root,pairingId);
        if(!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cache unavailable");
    }
    public synchronized File resolve(String sha256) throws IOException {
        File file=address(sha256);
        return file.isFile() && file.length()<=MAX_ASSET && digest(file).equals(sha256)?file:null;
    }
    /** Retains every old revision until an explicitly verified replacement is available. */
    public synchronized File receive(String sha256, long expectedBytes, InputStream input) throws IOException {
        File target=address(sha256);
        if(expectedBytes<1 || expectedBytes>MAX_ASSET) throw new IOException("Asset size rejected");
        File existing=resolve(sha256); if(existing!=null) return existing;
        long used=0;File[] files=directory.listFiles();if(files==null)throw new IOException("Cache unavailable");
        for(File f:files)if(f.isFile())used+=f.length();
        if(used+expectedBytes>MAX_CACHE)throw new IOException("Cache full; previous assets retained");
        File temporary=File.createTempFile("incoming-", ".part",directory);
        try {
            long total=0;byte[] buffer=new byte[16384];
            try(FileOutputStream output=new FileOutputStream(temporary)) {
                for(int n;(n=input.read(buffer))!=-1;) {
                    total+=n;if(total>expectedBytes)throw new IOException("Asset too large");output.write(buffer,0,n);
                }
                output.getFD().sync();
            }
            if(total!=expectedBytes || !digest(temporary).equals(sha256)) throw new IOException("Asset verification failed");
            // Same-directory rename works on Android API 21+. Never delete the
            // previous target first: on failure it must remain available.
            if(!temporary.renameTo(target)) throw new IOException("Asset commit failed");
            return target;
        } finally { if(temporary.exists() && !temporary.delete()) temporary.deleteOnExit(); }
    }
    private File address(String sha) throws IOException {
        if(sha==null || !sha.matches("[a-f0-9]{64}"))throw new IOException("Invalid asset hash");
        return new File(directory,sha);
    }
    private static String digest(File file) throws IOException {
        try {
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(file)) { byte[] buffer=new byte[16384];for(int n;(n=in.read(buffer))!=-1;)hash.update(buffer,0,n); }
            StringBuilder result=new StringBuilder();for(byte b:hash.digest())result.append(String.format(java.util.Locale.ROOT,"%02x",b));return result.toString();
        } catch(NoSuchAlgorithmException e) { throw new IOException(e); }
    }
}
