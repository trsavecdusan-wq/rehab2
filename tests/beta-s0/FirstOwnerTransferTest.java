import com.rehab2.security.FirstOwnerArchive;
import com.rehab2.security.FirstOwnerTransfer;
import com.rehab2.data.ProtectedEnvelope;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;

public final class FirstOwnerTransferTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static void reject(FirstOwnerTransfer t, long when) throws Exception {
        try { t.receive(when); throw new AssertionError(); }
        catch (IOException | GeneralSecurityException expected) {}
    }
    public static void main(String[] args) throws Exception {
        Path root=Files.createTempDirectory("synthetic-owner");
        Path dir=Files.createDirectories(root.resolve("backup-v1/archives"));
        File file=dir.resolve(UUID.randomUUID()+".rhb").toFile();
        String key="Az09_a-B".repeat(8);
        try(OutputStream out=new FileOutputStream(file)){
            ProtectedEnvelope.exportStream(key.toCharArray(),new ByteArrayInputStream(new byte[78000]),out);
        }
        long update=file.lastModified()+10000;
        byte[] previous=null;
        for(String mode:List.of("valid","replay","wrong","tamper","expire","cancel","truncated","long")){
            try(FirstOwnerTransfer t=new FirstOwnerTransfer(root.toFile(),file,100)){
                Path request=root.resolve("first-owner-v1.txt");
                String challenge=Files.readString(request);
                String[] parts=challenge.split("\\.");
                check(parts.length==7 && parts[0].equals("RHO1") && parts[4].equals("RHB1"));
                check((parts[1]+"."+parts[2]).equals(file.getName()));
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                check(parts[3].equals(HexFormat.of().formatHex(hash.digest(Files.readAllBytes(file.toPath())))));
                check(t.code().equals(HexFormat.of().formatHex(hash.digest(Files.readAllBytes(request))).substring(0,16)));
                check(!challenge.contains(key) && t.receive(101)==null);
                Path reply=root.resolve("owner-"+parts[5]+".sealed");
                PublicKey pub=KeyFactory.getInstance("RSA").generatePublic(
                    new X509EncodedKeySpec(Base64.getUrlDecoder().decode(parts[6])));
                Cipher c=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
                c.init(Cipher.ENCRYPT_MODE,pub,new OAEPParameterSpec("SHA-256","MGF1",
                    MGF1ParameterSpec.SHA256,PSource.PSpecified.DEFAULT));
                byte[] packet=c.doFinal((mode.equals("wrong")?key.toUpperCase(Locale.ROOT):key).getBytes("US-ASCII"));
                if(mode.equals("replay")) packet=previous;
                if(mode.equals("tamper")) packet[7]^=1;
                if(mode.equals("long")) packet=Arrays.copyOf(packet,385);
                if(mode.equals("truncated")) packet=Arrays.copyOf(packet,383);
                Files.write(reply,packet);
                if(mode.equals("valid")||mode.equals("wrong")){
                    char[] raw=t.receive(102);
                    check(FirstOwnerArchive.authenticate(root.toFile(),update,file.getName(),raw)==mode.equals("valid"));
                    check(Arrays.equals(raw,new char[64]));
                    if(mode.equals("valid")) previous=packet;
                    reject(t,103);
                } else {
                    if(mode.equals("cancel")) t.close();
                    if(mode.equals("truncated")) check(t.receive(102)==null);
                    reject(t,mode.equals("expire")||mode.equals("truncated")?300100:102);
                }
                check(!Files.exists(request)&&!Files.exists(reply));
            }
        }
        System.out.println("PASS first-owner USB proof, wrong key, replay, tamper, timeout, cancellation, size");
    }
}
