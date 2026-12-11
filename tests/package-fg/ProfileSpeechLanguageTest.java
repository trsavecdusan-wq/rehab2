import com.rehab2.aac.*;
import java.nio.file.*;
import org.json.*;

/** Synthetic originals only; exercises compiled Kotlin, no Android profile or provider access. */
public final class ProfileSpeechLanguageTest {
    static int checks;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        PatientProfileSettings before=new PatientProfileSettings("ČŠŽ","Ґґ","FEMALE","42","11. 12. 1990","Ljubljana","Slovenija","sl","Опікун","Терапевт","Оригінал: {value}.");
        PatientProfileSettings after=new PatientProfileSettings("Novo","Ім’я","MALE","43","12. 12. 1990","Kyiv","Ukrajina","uk","Опікун","Терапевт","Оригінал: {value}.");
        check(before.speechForItem("my_name","uk").equals("Мене звати ČŠŽ Ґґ."),"UK phrase or original name");
        check(before.speechForItem("my_age","sl","2026-12-11").equals("Moja starost: 36 let."),"Age did not use birth date at reference");
        check(after.speechForItem("my_age","sl","2026-12-11").equals("Moja starost: 35 let."),"Age before birthday");
        check(before.getAge().equals("42")&&after.getAge().equals("43"),"Legacy original changed");
        check(after.speechForItem("my_birth_date","uk").equals("Я народився 12. 12. 1990."),"UK male grammar");
        check(before.speechForItem("about_me","uk").equals("Оригінал: {value}."),"Original not translated/interpolated");
        check(before.speechForItem("my_name","de").isEmpty(),"Unsupported language not silently SL");
        JSONObject item=new JSONObject().put("id","my_name").put("baseLanguage","sl")
            .put("speechTextByLanguage",new JSONObject().put("sl",before.speechForItem("my_name","sl")).put("uk","МОЯ ВЛАСНА ФРАЗА").put("de","MEIN ORIGINAL"))
            .put("imagePath","custom/KEEP.png").put("audioSl","KEEP.mp3").put("privateExtension",42);
        AacEditorStorage.INSTANCE.applyProfileSpeech(item,before,after);
        check(item.getJSONObject("speechTextByLanguage").getString("sl").equals("Ime mi je Novo Ім’я."),"Generated phrase updated");
        check(item.getJSONObject("speechTextByLanguage").getString("uk").equals("МОЯ ВЛАСНА ФРАЗА"),"Manual translation preserved");
        check(item.getJSONObject("speechTextByLanguage").getString("de").equals("MEIN ORIGINAL"),"Additional language preserved");
        check(item.getString("imagePath").equals("custom/KEEP.png")&&item.getString("audioSl").equals("KEEP.mp3")&&item.getInt("privateExtension")==42,"Media/metadata preserved");
        item.getJSONObject("speechTextByLanguage").put("sl","Ročna izjava.");
        AacEditorStorage.INSTANCE.applyProfileSpeech(item,after,before);
        check(item.getJSONObject("speechTextByLanguage").getString("sl").equals("Ročna izjava."),"Stale marker cannot overwrite new manual edit");
        for(String flag:new String[]{"locked","translationManualOverride"}) {
            JSONObject protectedItem=new JSONObject(item.toString()).put(flag,true);String original=protectedItem.toString();
            AacEditorStorage.INSTANCE.applyProfileSpeech(protectedItem,before,after);
            check(protectedItem.toString().equals(original),"Protected original: "+flag);
        }
        JSONObject empty=new JSONObject().put("id","my_name");
        AacEditorStorage.INSTANCE.applyProfileSpeech(empty,before,after);
        check(empty.getJSONObject("speechTextByLanguage").getString("uk").equals("Мене звати Novo Ім’я."),"New profile gets UK phrase");
        String unchanged=empty.toString();AacEditorStorage.INSTANCE.applyProfileSpeech(empty,after,after);
        check(unchanged.equals(empty.toString()),"Repeated save idempotent");
        check(PatientProfileSettings.Companion.languageDisplay("slovenščina","uk").equals("словенська"),"Legacy language label localized");
        check(PatientProfileSettings.Companion.languageDisplay("Moj osebni zapis","uk").equals("Moj osebni zapis"),"Original language description preserved");
        System.out.println("PASS: "+checks+" profile language, gender, original and safe-update checks");
    }
}
