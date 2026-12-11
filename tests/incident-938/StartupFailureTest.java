import com.rehab2.recovery.StartupFailurePolicy;
public class StartupFailureTest {
    static int checks;
    static void check(boolean value) {checks++;if(!value)throw new AssertionError("startup policy check "+checks);}
    public static void main(String[] args) {
        int failures=0;
        for(int i=1;i<=12;i++){
            failures=StartupFailurePolicy.next(11134,11134,failures);
            check(failures==Math.min(i,3));
            check(StartupFailurePolicy.recover(11134,11134,failures)==(i>=3));
        }
        check(!StartupFailurePolicy.recover(11132,11134,3));
        check(StartupFailurePolicy.next(11132,11134,3)==1);
        check(!StartupFailurePolicy.recover(11134,11134,0));
        check(StartupFailurePolicy.next(11134,11134,-2)==1);
        check(StartupFailurePolicy.next(11134,11134,Integer.MAX_VALUE)==3);
        check(StartupFailurePolicy.module("com.rehab2.calls.CallPushWork").equals("calls"));
        check(StartupFailurePolicy.module("com.rehab2.aac.LiveBackend").equals("monitor"));
        check(StartupFailurePolicy.module("com.rehab2.aac.AacAudioPlayer").equals("speech_or_aac"));
        check(StartupFailurePolicy.module("com.rehab2.settings.L10n").equals("localization"));
        check(StartupFailurePolicy.module("android.os.Handler").equals("unknown"));
        System.out.println("Startup failure policy: "+checks+" checks passed");
    }
}
