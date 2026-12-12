import com.rehab2.aac.SpeechPlaybackRate;
public final class SpeechPlaybackRateTest {
    private static int checks;
    private static void equal(double actual,double expected){checks++;if(Math.abs(actual-expected)>1e-8)throw new AssertionError(actual+" != "+expected);}
    private static void invalid(double requested,Double encoded){checks++;try{SpeechPlaybackRate.factor(requested,encoded);throw new AssertionError("Invalid rate accepted");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        for(double rate:new double[]{.25,.5,.75,.88,1,1.25,1.5,4}){
            equal(SpeechPlaybackRate.factor(rate,rate),1); // No double application for generation or TTS.
            equal(SpeechPlaybackRate.factor(rate,null),rate); // Explicitly relative, not invented provenance.
        }
        equal(SpeechPlaybackRate.factor(.75,1.0),.75);
        equal(SpeechPlaybackRate.factor(1.0,.5),2);
        for(double bad:new double[]{0,-1,4.01,Double.NaN,Double.POSITIVE_INFINITY}){invalid(bad,null);invalid(1,bad);}
        invalid(4,.25);invalid(.25,4.0);
        System.out.println("PASS "+checks+" speech playback rate checks; no acoustic claim");
    }
}
