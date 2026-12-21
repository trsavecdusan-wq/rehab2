import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HexFormat;

/**
 * Read-only JDK 17 check. No network, writes, signing, key export or password
 * prompts. File mode is strictly a public hint, even for an apparently valid
 * chain. Run only on a trusted host. Never upload an archived store to CI.
 */
final class SigningIdentity {
    private static final String HISTORICAL = "b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b";
    private static final int LIMIT = 1024 * 1024;

    private static boolean matches(KeyStore store, String alias) throws Exception {
        if (!store.entryInstanceOf(alias, KeyStore.PrivateKeyEntry.class)) return false;
        if (!(store.getCertificate(alias) instanceof X509Certificate leaf)) return false;
        byte[] fingerprint = MessageDigest.getInstance("SHA-256").digest(leaf.getEncoded());
        return MessageDigest.isEqual(fingerprint, HexFormat.of().parseHex(HISTORICAL));
    }

    private static String hint(Path path) throws Exception {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) ||
            !path.toAbsolutePath().normalize().equals(path.toRealPath()) ||
            Files.size(path) > LIMIT) return "INCONCLUSIVE";
        // Java may expose the public chain without a store password. It
        // cannot attest integrity or usability in this mode. Never getKey.
        KeyStore store = KeyStore.getInstance(path.toFile(), (char[]) null);
        int found = 0;
        for (String alias : Collections.list(store.aliases())) {
            if (matches(store,alias)) found++;
        }
        return found == 1 ? "PUBLIC_MATCH_UNVERIFIED" : "INCONCLUSIVE";
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalStateException();
        return value;
    }

    // Only an isolated owner-approved Actions step supplies these four
    // inputs. No credential lookup via APIs or fallback to a local file.
    private static String protectedCheck() throws Exception {
        if (!"true".equals(System.getenv("GITHUB_ACTIONS")) ||
            !"github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")) ||
            !"workflow_dispatch".equals(System.getenv("GITHUB_EVENT_NAME")) ||
            !"trsavecdusan-wq/rehab2".equals(System.getenv("GITHUB_REPOSITORY")) ||
            !"refs/heads/codex/private-signing".equals(System.getenv("GITHUB_REF")) ||
            !"true".equals(System.getenv("GITHUB_REF_PROTECTED")) ||
            !"1".equals(System.getenv("GITHUB_RUN_ATTEMPT")) ||
            !required("GITHUB_REPOSITORY_OWNER").equals(required("GITHUB_ACTOR")) ||
            !required("GITHUB_ACTOR").equals(required("GITHUB_TRIGGERING_ACTOR"))) return "HOLD";
        String alias=required("ANDROID_KEY_ALIAS");
        String encoded=required("ANDROID_KEYSTORE_BASE64").replace("\r","").replace("\n","");
        if (encoded.length()>2*LIMIT) return "HOLD";
        byte[] encrypted=Base64.getDecoder().decode(encoded);
        char[] password=null, entry=null;
        try {
            if (encrypted.length<4 || encrypted.length>LIMIT) return "HOLD";
            password=required("ANDROID_KEYSTORE_PASSWORD").toCharArray();
            boolean jks=encrypted[0]==(byte)0xfe && encrypted[1]==(byte)0xed &&
                        encrypted[2]==(byte)0xfe && encrypted[3]==(byte)0xed;
            KeyStore store=KeyStore.getInstance(jks ? "JKS" : "PKCS12");
            store.load(new ByteArrayInputStream(encrypted),password);
            if (!matches(store,alias)) return "HOLD";
            entry=required("ANDROID_KEY_PASSWORD").toCharArray();
            return store.getKey(alias,entry) instanceof PrivateKey ?
                "IDENTITY_AND_ACCESS_MATCH_ONLY" : "HOLD";
        } finally {
            Arrays.fill(encrypted,(byte)0);
            if (password!=null) Arrays.fill(password,'\0');
            if (entry!=null) Arrays.fill(entry,'\0');
        }
    }

    public static void main(String[] args) {
        boolean file=args.length==2 && args[0].equals("--public-hint");
        String result=file ? "INCONCLUSIVE" : "HOLD";
        try {
            if (file) result=hint(Path.of(args[1]));
            else if (args.length==1 && args[0].equals("--protected-check")) result=protectedCheck();
        } catch (Exception ignored) {
            // Diagnostics may name a credential or include provider details.
        }
        System.out.println(result);
        if (!"IDENTITY_AND_ACCESS_MATCH_ONLY".equals(result)) System.exit(2);
    }
}
