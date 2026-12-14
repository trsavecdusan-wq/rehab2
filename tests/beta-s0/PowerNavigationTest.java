import com.rehab2.PowerWakePolicy;
import com.rehab2.aac.TechnicalAudioEvent;
public final class PowerNavigationTest {
    static int checks;
    static void expect(boolean v){checks++;if(!v)throw new AssertionError("Power/navigation check "+checks);}
    public static void main(String[] args) {
        // System timeout with the charging preference enabled was the reported failure.
        expect(PowerWakePolicy.shouldWake(false,false,true,false,false,false));
        // A BATTERY_CHANGED/MainActivity callback may already have cleared appSlept.
        expect(PowerWakePolicy.shouldWake(false,false,true,false,true,false));
        expect(!PowerWakePolicy.shouldWake(true,false,true,true,true,true));
        expect(!PowerWakePolicy.shouldWake(false,true,true,true,true,true));
        expect(!PowerWakePolicy.shouldWake(false,false,false,false,false,false));
        expect(PowerWakePolicy.shouldWake(false,false,false,true,false,false));
        expect(PowerWakePolicy.shouldWake(false,false,false,false,false,true));
        for(String event:new String[]{"NAV input kind=device ageMs=0 pointers=1","NAV input kind=injected ageMs=12 pointers=10","NAV input kind=none ageMs=999999 pointers=0"}) {
            expect(TechnicalAudioEvent.redact(event).equals(event));
            expect(TechnicalAudioEvent.redact(event+" private=secret").isEmpty());
        }
        for(String invalid:new String[]{"NAV input kind=secret ageMs=0 pointers=1","NAV input kind=device ageMs=-1 pointers=1","NAV input kind=device ageMs=10 pointers=11","NAV input kind=device ageMs=10 pointers=1\nsecret"})expect(TechnicalAudioEvent.redact(invalid).isEmpty());
        System.out.println("PASS "+checks+" charging-wake and fixed navigation diagnostic regressions; physical wake still required");
    }
}
