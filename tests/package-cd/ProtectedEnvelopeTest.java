import com.rehab2.data.ProtectedEnvelope;
import java.util.*;
import javax.crypto.*;
public class ProtectedEnvelopeTest {
    static int checks;
    static void check(boolean b){checks++;if(!b)throw new AssertionError();}
    interface Operation {void run() throws Exception;}
    static void reject(Operation r)throws Exception {try{r.run();throw new AssertionError("accepted invalid data");}catch(java.security.GeneralSecurityException expected){checks++;}}
    public static void main(String[] args)throws Exception {
        char[] password="synthetic-test-password-2026".toCharArray();byte[] plain="{\"schema\":1,\"synthetic\":true}".getBytes("UTF-8");
        byte[] file=ProtectedEnvelope.export(password,plain);check(Arrays.equals(plain,ProtectedEnvelope.restore(password,file)));
        reject(()->ProtectedEnvelope.restore("incorrect-test-password".toCharArray(),file));
        for(int p:new int[]{0,4,7,20,21,32,file.length-1}) {byte[] bad=file.clone();bad[p]^=1;reject(()->ProtectedEnvelope.restore(password,bad));}
        reject(()->ProtectedEnvelope.restore(password,Arrays.copyOf(file,file.length-5)));
        reject(()->ProtectedEnvelope.restore(password,new byte[ProtectedEnvelope.LIMIT+50]));
        KeyGenerator g=KeyGenerator.getInstance("AES");g.init(256);var key=g.generateKey();
        byte[] encrypted=ProtectedEnvelope.seal(key,"patient-a:session:1".getBytes(),plain);
        check(Arrays.equals(plain,ProtectedEnvelope.open(key,"patient-a:session:1".getBytes(),encrypted)));
        reject(()->ProtectedEnvelope.open(key,"patient-b:session:1".getBytes(),encrypted));
        check(!Arrays.equals(encrypted,ProtectedEnvelope.seal(key,"patient-a:session:1".getBytes(),plain)));
        Arrays.fill(password,'\0');System.out.println("VERIFIED: "+checks+" encryption/backup corruption/isolation checks. Android Keystore and SAF require device tests.");
    }
}
