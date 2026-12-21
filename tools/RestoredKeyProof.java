import java.io.ByteArrayInputStream;
import java.io.Console;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.*;

/** Offline restored copy only. No app signing, export, network or CI credential lookup. */
final class RestoredKeyProof {
    static final String SIGNER="b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b";
    static final String SOURCE="1f3d84f73c22f4e82ffe8f071a0dadab63ce4ab3";
    static void require(boolean valid) {
        if (!valid) throw new IllegalStateException();
    }

    static long validate(byte[] message, String approval, long now) {
        require(message.length<=512);
        String[] parts=new String(message,StandardCharsets.US_ASCII).split("\n",-1);
        require(parts.length==10 && parts[9].isEmpty() && parts[0].equals("NovaRehab/restore-proof/v1") &&
            parts[1].equals("trsavecdusan-wq/rehab2") && parts[2].equals(SOURCE) &&
            parts[3].equals("com.rehab2/11288/11289") &&
            parts[4].matches("[a-f0-9]{64}") && !parts[4].matches("0+") &&
            parts[5].matches("[1-9][0-9]{0,18}") && parts[6].matches("[1-9][0-9]{0,11}") &&
            parts[7].matches("[1-9][0-9]{0,11}") &&
            parts[8].matches("[a-f0-9]{64}") && !parts[8].matches("0+") &&
            ("F1 "+parts[5]+" "+parts[4]).equals(approval));
        long issued=Long.parseLong(parts[6]), end=Long.parseLong(parts[7]);
        require(issued<=now && now<end && end-issued<=3600);
        return end;
    }

    static byte[] read(Path p,int limit) throws Exception {
        require(p.isAbsolute() && p.equals(p.toRealPath()) && Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS));
        try(var in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){
            byte[] data=in.readNBytes(limit+1);
            require(data.length>0 && data.length<=limit);
            return data;
        }
    }

    static byte[] prove(Path restored, char[] password, char[] entry, byte[] challenge,
                        String approval) throws Exception {
        byte[] raw=null;
        try {
            long until=validate(challenge,approval,Instant.now().getEpochSecond());
            require(password!=null && password.length>0 && entry!=null && entry.length>0);
            raw=read(restored,1048576);
            boolean jks=raw.length>4 && ByteBuffer.wrap(raw).getInt()==0xfeedfeed;
            KeyStore store=KeyStore.getInstance(jks?"JKS":"PKCS12");
            store.load(new ByteArrayInputStream(raw),password);
            String alias=null;
            for (String id:Collections.list(store.aliases())) {
                if (!store.entryInstanceOf(id,KeyStore.PrivateKeyEntry.class)) continue;
                if (!(store.getCertificate(id) instanceof X509Certificate cert)) continue;
                if (HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded())).equals(SIGNER)){
                    require(alias==null);
                    alias=id;
                }
            }
            require(alias!=null);
            PrivateKey key=(PrivateKey)store.getKey(alias,entry);
            String algorithm=switch(key.getAlgorithm()){
                case "RSA" -> "SHA256withRSA";
                case "EC" -> "SHA256withECDSA";
                default -> throw new IllegalStateException();
            };
            Signature sig=Signature.getInstance(algorithm);
            sig.initSign(key);
            sig.update(challenge);
            byte[] proof=sig.sign();
            sig.initVerify(store.getCertificate(alias));
            sig.update(challenge);
            require(sig.verify(proof) && Instant.now().getEpochSecond()<until);
            return proof;
        } finally {
            if(raw!=null) Arrays.fill(raw,(byte)0);
            if(password!=null) Arrays.fill(password,'\0');
            if(entry!=null) Arrays.fill(entry,'\0');
        }
    }

    public static void main(String[] args) {
        try {
            Console c=System.console();
            require(c!=null && args.length==2 && System.getenv("GITHUB_ACTIONS")==null &&
                System.getenv().keySet().stream().noneMatch(k->k.startsWith("ANDROID_KEY")));
            Path input=Path.of(args[0]);
            Path output=Path.of(args[1]);
            require(output.isAbsolute() && output.getParent().equals(output.getParent().toRealPath()) &&
                    !Files.exists(output,LinkOption.NOFOLLOW_LINKS));
            byte[] challenge=read(input,512);
            String approval=c.readLine("Exact approved GitHub F1 comment: ");
            validate(challenge,approval,Instant.now().getEpochSecond());
            Path restored=Path.of(c.readLine("Offline restored archive (absolute path): "));
            char[] password=c.readPassword("Restored store password: ");
            byte[] sig;
            try {
                sig=prove(restored,password,c.readPassword("Restored entry password: "),challenge,approval);
            } finally {
                if(password!=null) Arrays.fill(password,'\0');
            }
            try(FileChannel f=FileChannel.open(output,Set.of(StandardOpenOption.WRITE,StandardOpenOption.CREATE_NEW),
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))){
                ByteBuffer b=ByteBuffer.wrap(sig);
                while(b.hasRemaining()) f.write(b);
                f.force(true);
            }
            System.out.println("PROOF_ONLY");
        } catch(Exception failure) {
            System.err.println("HOLD");
            System.exit(2);
        }
    }
}
