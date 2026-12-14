import com.rehab2.security.PinVerifier;
import java.util.*;
import java.security.*;

/** Fixed synthetic PINs only. Nothing here is an application default or production bypass. */
public final class PinVerifierTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("PIN test "+checks);}
    public static void main(String[] args)throws Exception {
        char[] pin="628491".toCharArray(),other="372816".toCharArray();
        byte[] record=PinVerifier.create(pin),different=PinVerifier.create(pin);
        check(!Arrays.equals(record,different));check(PinVerifier.verify(pin,record));check(!PinVerifier.verify(other,record));
        for(String invalid:List.of("","12345","1234567890123","abcdef","１２３４５６","62849 "))check(!PinVerifier.valid(invalid.toCharArray()));
        check(!PinVerifier.verify(new char[0],record));
        for(byte[] malformed:new byte[][]{new byte[0],new byte[48],new byte[50],new byte[49]}) {
            try{PinVerifier.verify(pin,malformed);throw new AssertionError();}catch(GeneralSecurityException expected){checks++;}
        }
        record[20]^=1;check(!PinVerifier.verify(pin,record));
        check(PinVerifier.delayMs(0)==0&&PinVerifier.delayMs(2)==0);
        check(PinVerifier.delayMs(3)==30000&&PinVerifier.delayMs(4)==60000&&PinVerifier.delayMs(100)==300000);
        check(PinVerifier.remainingMs(3,100000,5000,8,105000,10000,8)==25000);
        // Changing wall time cannot bypass a running boot's delay.
        check(PinVerifier.remainingMs(3,100000,5000,8,999999999,6000,8)==29000);
        check(PinVerifier.remainingMs(3,100000,5000,8,0,35000,8)==0);
        // After reboot or an unknown boot counter: bounded wall-time fallback.
        check(PinVerifier.remainingMs(3,100000,5000,8,105000,500,9)==25000);
        check(PinVerifier.remainingMs(3,100000,5000,8,0,500,9)==30000);
        check(PinVerifier.remainingMs(3,100000,5000,-1,105000,35000,-1)==25000);
        Arrays.fill(pin,'\0');Arrays.fill(other,'\0');
        System.out.println("PASS "+checks+" PIN verifier / cooldown checks; no device owner authentication claimed");
    }
}
