import com.rehab2.settings.L10n;
import java.nio.file.*;
import org.json.JSONArray;
public final class UserErrorLanguageTest {
    private static int checks;
    private static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        JSONArray old=new JSONArray(Files.readString(Path.of("tests/package-fg/legacy-error-keys.json")));
        for(int i=0;i<old.length();i++) {
            Throwable error=new java.io.IOException(old.getString(i));
            String sl=L10n.INSTANCE.userError(error,"sl"),uk=L10n.INSTANCE.userError(error,"uk");
            check(!sl.contains("IOException")&&!uk.contains("IOException"),"Known storage error fell back to generic: "+i);
            check(!sl.equals(uk)&&uk.matches("(?s).*[А-Яа-яІіЇїЄєҐґ].*"),"Wrong error language: "+i);
        }
        for(String lang:new String[]{"sl","uk"}) {
            String unknown=L10n.INSTANCE.userError(new IllegalStateException("PRIVATE: ČŠŽ Ґґ token=user-secret"),lang);
            check(!unknown.contains("user-secret")&&!unknown.contains("PRIVATE")&&unknown.contains("IllegalStateException"),"Raw unknown error exposed");
            String typed=L10n.INSTANCE.userError(new L10n.Failure(L10n.INSTANCE.message("personal.error.invalidImage",new kotlin.Pair[0])),lang);
            check(typed.equals(L10n.INSTANCE.text("personal.error.invalidImage",lang,new kotlin.Pair[0])),"Typed failure not translated at presentation time");
        }
        check(L10n.INSTANCE.userError(new java.io.IOException("Patient changed"),"uk").startsWith("Пацієнт змінився."),"Patient change explanation lost");
        check(com.rehab2.settings.AudioDiagnosticText.INSTANCE.render("AAC onSpeechStarted","uk").equals("Мовлення почалося."),"Audio status not Ukrainian");
        check(com.rehab2.settings.AudioDiagnosticText.INSTANCE.render("onSpeechCompleted","sl").equals("Govor se je končal."),"Audio status not Slovenian");
        for(String lang:new String[]{"sl","uk"}) {
            String timing=com.rehab2.settings.AudioDiagnosticText.INSTANCE.render("SPEECH_TIMING playerStartMs=123 firstPositionMs=456 cacheLookupMs=12 mediaPosition=789 SECRET",lang);
            check(timing.contains("123")&&timing.contains("456")&&!timing.contains("playerStartMs")&&!timing.contains("SECRET"),"Timing value lost or raw diagnostics exposed");
            check(!com.rehab2.settings.AudioDiagnosticText.INSTANCE.render("PRIVATE patient utterance",lang).contains("PRIVATE"),"Unrecognized old audio event exposed");
        }
        System.out.println("PASS: "+checks+" legacy/typed/unknown error language and privacy checks");
    }
}
