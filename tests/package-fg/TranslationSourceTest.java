import com.rehab2.aac.*;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/** Original content, cache compatibility and explicit protection; no network provider is used. */
public final class TranslationSourceTest {
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    private static void set(AacItem item,String field,Object value)throws Exception {
        java.lang.reflect.Field f=AacItem.class.getDeclaredField(field);f.setAccessible(true);f.set(item,value);
    }
    private static AacItem item(String language)throws Exception {
        JSONObject row=new JSONObject().put("id","synthetic").put("baseLanguage",language).put("content",new JSONObject()
            .put("sl",new JSONObject().put("label","Čaj").put("speech","Želim čaj."))
            .put("uk",new JSONObject().put("label","Чай").put("speech","Я хочу чаю."))
            .put("de",new JSONObject().put("label","Tee").put("speech","Ich möchte Tee.")));
        AacItem item=DraftContent.INSTANCE.toItem(row);set(item,"userEdited",false);
        set(item,"questionByLanguage",new HashMap<>(Map.of("sl","Kakšen čaj?","uk","Який чай?","de","Welchen Tee?")));
        return item;
    }
    private static AacTranslationCacheEntry entry(AacTranslationSource source,String target,String hash) {
        return new AacTranslationCacheEntry(source.getLanguage(),source.getText(),hash,target,"123","openai","synthetic");
    }
    private static String legacyHash(String text)throws Exception {
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest(text.trim().replaceAll("\\s+"," ").getBytes(StandardCharsets.UTF_8));
        StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b));return out.toString();
    }
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        for(String lang:Arrays.asList("sl","uk","de")) {
            AacItem i=item(lang);AacTranslationSource source=AacTranslationSource.Companion.from(i);
            check(source.getLanguage().equals(lang)&&source.getLabel().equals(i.getLabelByLanguage().get(lang)),"Source label language");
            check(source.getSpeech().equals(i.getSpeechTextByLanguage().get(lang))&&source.getQuestion().equals(i.getQuestionByLanguage().get(lang)),"Source speech/question language");
            String target=lang.equals("sl")?"uk":"sl";
            AacTranslationCacheEntry valid=entry(source,target,source.getFingerprint());
            check(source.matches(valid,target),"Valid structured fingerprint rejected");
            check(!source.matches(valid,"fr"),"Wrong target language accepted");
            set(i,"translationCacheMeta",Map.of(target,valid));
            check(!AacTranslationSource.Companion.mayReplace(i,target),"Valid cache replaced");
            AacTranslationCacheEntry stale=entry(source,target,"stale");set(i,"translationCacheMeta",Map.of(target,stale));
            check(AacTranslationSource.Companion.mayReplace(i,target),"Known stale cache cannot be refreshed");
            for(String flag:Arrays.asList("locked","userEdited","translationManualOverride")) {
                set(i,flag,true);check(!AacTranslationSource.Companion.mayReplace(i,target),"Protected translation overwritten: "+flag);set(i,flag,false);
            }
            set(i,"translationCacheMeta",Collections.emptyMap());set(i,"translationGenerated",true);
            check(!AacTranslationSource.Companion.mayReplace(i,target),"Unknown provenance treated as replaceable");
            check(!AacTranslationSource.Companion.mayReplace(i,lang),"Original language replaced");
        }
        AacTranslationSource sl=AacTranslationSource.Companion.from(item("sl"));
        check(sl.matches(entry(sl,"uk",legacyHash(sl.getText())),"uk"),"Unchanged SL legacy cache unnecessarily invalidated");
        AacTranslationSource uk=AacTranslationSource.Companion.from(item("uk"));
        check(!uk.matches(entry(sl,"sl",legacyHash(sl.getText())),"sl"),"Incorrectly tagged SL source reused for UK");
        AacTranslationSource de=AacTranslationSource.Companion.from(item("de"));
        check(!sl.getFingerprint().equals(uk.getFingerprint())&&!uk.getFingerprint().equals(de.getFingerprint()),"Fingerprint ignores language/source");
        check(!new AacTranslationSource("sl","a b","c","").getFingerprint().equals(new AacTranslationSource("sl","a  b","c","").getFingerprint()),"Fingerprint collapses original whitespace");
        AacItem missing=item("fr");check(AacTranslationSource.Companion.from(missing)==null,"Missing FR original replaced with SL or identifier");
        AacItem own=item("uk");set(own,"speechTextByLanguage",Collections.emptyMap());set(own,"speakTextUk",null);set(own,"speechText","Мій оригінал 🙂");
        check(AacTranslationSource.Companion.from(own).getSpeech().equals("Мій оригінал 🙂"),"Generic original lost Unicode or base language");
        System.out.println("PASS: "+checks+" original language, protected translations and cache compatibility checks");
    }
}
