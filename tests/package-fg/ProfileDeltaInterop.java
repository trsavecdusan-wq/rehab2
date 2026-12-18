import com.rehab2.data.ProfileDelta;
import javax.crypto.spec.SecretKeySpec;
import java.io.DataInputStream;
import java.nio.charset.StandardCharsets;

public final class ProfileDeltaInterop {
    public static void main(String[] args) throws Exception {
        DataInputStream in=new DataInputStream(System.in);
        byte[] key=new byte[32];in.readFully(key);
        SecretKeySpec k=new SecretKeySpec(key,"AES");
        java.util.Arrays.fill(key,(byte)0);
        ProfileDelta change=new ProfileDelta("shared","aiMemory","entry","operation",0,false);
        if("seal".equals(args[0])){
            System.out.write(change.seal(k,"Hvala · Дякую".getBytes(StandardCharsets.UTF_8)));
        } else {
            System.out.write(change.open(k,in.readAllBytes()));
        }
        System.out.flush();
    }
}
