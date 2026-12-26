package com.rehab2.security;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

/** API 26+. One foreground enrollment, one ephemeral recipient, no PIN authority.
 * The Windows owner compares the digest of the entire request on both displays.
 * Only public request data and an OAEP packet cross the USB boundary. */
public final class FirstOwnerTransfer implements AutoCloseable {
    private final String request;
    private final String code;
    private PrivateKey recipient;
    private final long started;
    private final File challenge, reply;

    public FirstOwnerTransfer(File root, File archive, long now) throws Exception {
        if (!root.isDirectory() || !root.equals(root.getCanonicalFile()) ||
            !archive.getName().matches("[a-f0-9-]{36}\\.rhb") || !archive.isFile() ||
            !archive.equals(archive.getCanonicalFile())) throw new IOException();
        String id = UUID.randomUUID().toString();
        challenge = new File(root, "first-owner-v1.txt");
        reply = new File(root, "owner-" + id + ".sealed");
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(3072);
        KeyPair keys = generator.generateKeyPair();
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new FileInputStream(archive)) {
            byte[] buf = new byte[65536];
            for (int n; (n = input.read(buf)) != -1;) sha.update(buf, 0, n);
        }
        request = "RHO1." + archive.getName() + "." + hex(sha.digest()) + ".RHB1." +
            id + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(keys.getPublic().getEncoded());
        byte[] bytes = request.getBytes(StandardCharsets.US_ASCII);
        code = hex(sha.digest(bytes)).substring(0, 16);
        recipient = keys.getPrivate();
        started = now;
        if (!challenge.equals(challenge.getCanonicalFile()) || reply.exists()) throw new IOException();
        // Only replace the previous public request, never follow a link or truncate a target.
        if (challenge.exists() && (!challenge.isFile() || !challenge.delete())) throw new IOException();
        if (!challenge.createNewFile()) throw new IOException();
        try (FileOutputStream out = new FileOutputStream(challenge)) { out.write(bytes); }
        catch (IOException e) { close(); throw e; }
    }

    private static String hex(byte[] value) {
        StringBuilder s = new StringBuilder();
        for (byte b : value) s.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        return s.toString();
    }

    public String code() { return code; }

    /** Null only while waiting. A malformed complete packet consumes the request. */
    public synchronized char[] receive(long now) throws Exception {
        if (recipient == null || now < started || now - started >= 300000) {
            close();
            throw new IOException();
        }
        if (!reply.exists() || reply.length() < 384) return null;
        byte[] plain = null;
        try {
            if (!reply.equals(reply.getCanonicalFile()) || !reply.isFile() ||
                reply.length() != 384) throw new IOException();
            byte[] packet = new byte[384];
            try (DataInputStream in = new DataInputStream(new FileInputStream(reply))) {
                in.readFully(packet);
                if (in.read() != -1) throw new IOException();
            }
            Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
            rsa.init(Cipher.DECRYPT_MODE, recipient, new OAEPParameterSpec(
                "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT));
            plain = rsa.doFinal(packet);
            if (plain.length != 64) throw new IOException();
            char[] raw = new char[64];
            for (int i = 0; i < raw.length; i++) raw[i] = (char)(plain[i] & 255);
            return raw;
        } finally {
            if (plain != null) Arrays.fill(plain, (byte)0);
            close();
        }
    }

    @Override public synchronized void close() {
        if (recipient == null) return;
        recipient = null;
        if (reply.isFile()) reply.delete();
        byte[] expected = request.getBytes(StandardCharsets.US_ASCII);
        if (challenge.isFile() && challenge.length() == expected.length) {
            byte[] current = new byte[expected.length];
            try (DataInputStream in = new DataInputStream(new FileInputStream(challenge))) {
                in.readFully(current);
                if (Arrays.equals(expected, current)) challenge.delete();
            } catch (IOException ignored) { /* Public request only. */ }
        }
    }
}
