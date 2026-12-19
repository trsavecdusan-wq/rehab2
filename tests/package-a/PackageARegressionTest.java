import com.rehab2.aac.LatestSelectionRequests;
import com.rehab2.aac.TechnicalAudioEvent;
import com.rehab2.aac.AacSpeechRequestPolicy;

public final class PackageARegressionTest {
    static int checks;
    static void expect(boolean value) { checks++; if (!value) throw new AssertionError("Check " + checks); }
    public static void main(String[] args) {
        LatestSelectionRequests requests = new LatestSelectionRequests();
        expect(requests.begin("patient-a:sl:one", 1));
        expect(!requests.begin("patient-a:sl:one", 3));
        expect(requests.complete("patient-a:sl:one", 3)); // Newest repeated tap is not lost.
        expect(!requests.complete("patient-a:sl:one", 3)); // Never consume twice.
        requests.begin("patient-a:uk:one", 4);
        expect(!requests.complete("patient-a:uk:one", 5)); // User selected another icon.
        for (int i=0;i<1000;i++) requests.begin("patient-a:sl:"+i, i);
        for (int i=0;i<999;i++) expect(!requests.complete("patient-a:sl:"+i, 999));
        expect(requests.complete("patient-a:sl:999", 999));
        requests.begin("patient-a:sl:one", 1001);
        expect(!requests.complete("patient-b:sl:one", 1001));
        for (int i=1;i<1000;i++) expect(!AacSpeechRequestPolicy.isCurrent("aac_"+i,1000,false));
        expect(AacSpeechRequestPolicy.isCurrent("aac_1000",1000,false));
        expect(!AacSpeechRequestPolicy.isCurrent("aac_1000",1000,true));
        String[] privateEvents={"AAC click itemId=private_person label=Private speech='secret'", "audio file error=/private/patient/photo", "speakText called text='medical detail'", "SPEECH_TIMING playerStartMs=23 private='hidden'"};
        for (String event:privateEvents) {
            String safe=TechnicalAudioEvent.redact(event);
            expect(!safe.contains("private")&&!safe.contains("secret")&&!safe.contains("medical")&&!safe.contains("hidden")&&!safe.contains("patient"));
        }
        expect(TechnicalAudioEvent.redact(privateEvents[3]).equals("SPEECH_TIMING playerStartMs=23"));
        for (String event:new String[]{"RADIO start","RADIO stopped","RADIO failed","URGENT_SPEECH_REQUEST local_only=true","NAV language_opened","NAV language_selected","NAV language_cancelled","NAV language_dismissed","NAV music_radio","NAV music_module","NAV config orientation=1 font=200 call=0"}) {
            expect(TechnicalAudioEvent.redact(event).equals(event));
            expect(TechnicalAudioEvent.redact(event+" patient=private").isEmpty());
            expect(TechnicalAudioEvent.redact(event+"\nprivate").isEmpty());
        }
        for (String event:new String[]{"RADIO play request url=https://example.invalid/?access=synthetic","RADIO player error=hidden","NAV music_private_person","NAV config orientation=1 font=200 call=private","NAV config orientation=9 font=200 call=0","NAV https://private.invalid/token"})
            expect(TechnicalAudioEvent.redact(event).isEmpty());
        System.out.println("VERIFIED: " + checks + " latest-selection, stale callback and diagnostic privacy checks");
    }
}
