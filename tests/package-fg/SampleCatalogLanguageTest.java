import com.rehab2.aac.AacSampleContentCreator;
import java.nio.file.*;
import java.util.*;
import org.json.*;

public final class SampleCatalogLanguageTest {
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        String structure=Files.readString(Path.of("app/src/main/assets/aac/sample_catalog.json"));
        JSONArray actual=AacSampleContentCreator.INSTANCE.prepareItems(structure).getJSONArray("items");
        JSONArray baseline=new JSONObject(Files.readString(Path.of("tests/package-fg/sample-catalog-baseline.json"))).getJSONArray("items");
        JSONObject repairs=new JSONObject(Files.readString(Path.of("tests/package-fg/sample-uk-repairs.json")));
        check(actual.length()==38&&actual.length()==baseline.length(),"Sample item count changed");
        for(int i=0;i<baseline.length();i++) {
            JSONObject before=baseline.getJSONObject(i),after=actual.getJSONObject(i);String id=before.getString("id");
            check(after.getString("id").equals(id),"Sample order/identity changed");
            for(String key:before.keySet()) {
                if(repairs.has(id)&&(key.equals("labelUk")||key.equals("speakTextUk")))continue;
                check(new JSONObject().put("value",before.get(key)).similar(new JSONObject().put("value",after.get(key))),"Legacy sample field changed: "+id+"."+key);
            }
            if(repairs.has(id)) {
                check(after.getString("labelUk").equals(repairs.getJSONArray(id).getString(0)),"Missing/wrong UK label not repaired");
                check(after.getString("speakTextUk").equals(repairs.getJSONArray(id).getString(1)),"Missing/wrong UK speech not repaired");
            }
            for(String language:Arrays.asList("sl","uk")) {
                String label=after.getJSONObject("labelByLanguage").getString(language),speech=after.getJSONObject("speechTextByLanguage").getString(language);
                check(label.equals(after.getString(language.equals("sl")?"labelSl":"labelUk"))&&speech.equals(after.getString(language.equals("sl")?"speakTextSl":"speakTextUk")),"Language map and legacy alias diverged");
                if(language.equals("uk"))check((label+speech).matches("(?s).*[А-Яа-яІіЇїЄєҐґ].*")&&!(label+speech).matches("(?s).*[ČŠŽčšž].*"),"Sample has mixed/wrong UK language");
            }
            check(!after.has("hasFollowUpQuestion"),"Template marker persisted");
            if(id.equals("thirsty"))check(after.getJSONObject("questionByLanguage").getString("uk").equals("Що ти хочеш пити?"),"UK followup missing");
            if(id.startsWith("soca_"))check(after.getString("labelEn").equals(before.getString("labelUk"))&&after.getString("speechTextEn").equals(before.getString("speakTextUk")),"Former English content discarded instead of relabelled");
        }
        check(AacSampleContentCreator.INSTANCE.prepareItems(structure).getJSONArray("items").similar(actual),"Sample preparation is nondeterministic");
        System.out.println("PASS: "+checks+" sample catalog fields, navigation, translations and legacy originals");
    }
}
