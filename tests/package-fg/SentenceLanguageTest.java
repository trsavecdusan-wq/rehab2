import com.rehab2.aac.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Semantic expectations, not generated from the production dictionary. */
public final class SentenceLanguageTest {
    private static int checks;
    private static List<AacItem> icons(String ids) throws Exception {
        List<AacItem> result=new ArrayList<>();
        for(String id:ids.split(",")) {
            AacItem item=DraftContent.INSTANCE.toItem(new JSONObject().put("id",id).put("labelSl",id));
            set(item,"userEdited",false);result.add(item);
        }
        return result;
    }
    private static void set(AacItem item,String name,boolean value)throws Exception {
        java.lang.reflect.Field field=AacItem.class.getDeclaredField(name);field.setAccessible(true);field.setBoolean(item,value);
    }
    private static String build(String ids,String language)throws Exception {return AacSentenceBuilder.INSTANCE.buildFactorySentence(icons(ids),language);}
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        String[][] cases={
            {"thank_you","Дякую."},
            {"care","Мені потрібна допомога з доглядом."},
            {"pain","Мені боляче."},
            {"pain,head","У мене болить голова."},
            {"pain,leg,pain_both","У мене болять обидві ноги."},
            {"pain,arm_fingers,pain_strong","У мене сильно болять пальці руки."},
            {"pain,arm,pain_left,pain_strong,pain_since_yesterday","Від учора у мене сильно болить ліва рука."},
            {"pain,leg,pain_right,pain_light,pain_when_walking","Під час ходьби у мене трохи болить права нога."},
            {"miss_someone,person_zana","Я сумую за Жаною."},
            {"miss_someone,person_dusan,miss_very","Я дуже сумую за Душаном."},
            {"person_see,person_zana","Я хочу побачити Жану."},
            {"contact_message,person_zana,later","Я хочу надіслати повідомлення Жані пізніше."},
            {"want,home","Я хочу піти додому."},
            {"need,help,wc","Мені потрібна допомога з відвідуванням туалету."},
            {"need,water","Я потребую води."},
            {"dont_want,water","Я не хочу води."},
            {"hungry_pleskavica","Будь ласка, я хочу плескавицю."}
        };
        for(String[] row:cases){String actual=build(row[0],"uk");check(actual.equals(row[1]),row[0]+": "+actual);}
        check(build("dont_want,water","sl").equals("Nočem vode."),"Stable negative ID became an affirmative request");
        check(build("dont_understand","uk").equals("Я не розумію."),"Compound understanding ID requires an SL caption");
        check(build("no_understand","sl").equals("Ne razumem."),"Legacy understanding ID lost its meaning");
        // Neither another intent, nor the terminal food shortcut, may override a rejection.
        for(String target:Arrays.asList("hungry_apple","wc","blanket","care","unknown")) {
            check(build("dont_want,"+target,"sl").equals("Tega ne želim."),"Unsupported negative target was guessed: "+target);
            check(build("dont_want,"+target,"uk").equals("Я цього не хочу."),"Unsupported negative target changed intent: "+target);
        }
        List<AacItem> originals=new ArrayList<>();
        for(String id:Arrays.asList("dont_want","water")) {
            AacItem item=DraftContent.INSTANCE.toItem(new JSONObject().put("id",id).put("baseLanguage","uk")
                .put("content",new JSONObject().put("uk",new JSONObject().put("label",id.equals("water")?"ВОДА":"НЕ ХОЧУ"))));
            set(item,"userEdited",false);originals.add(item);
        }
        check(AacSentenceBuilder.INSTANCE.buildFactorySentence(originals,"uk").equals("Я не хочу води."),"UK-only original depends on SL text");
        check(AacSentenceBuilder.INSTANCE.buildFactorySentence(originals,"sl").equals("Nočem vode."),"Independent SL composition lost stable ID meaning");
        check(build("pain,head","de").isEmpty(),"Unsupported language must not silently speak SL");
        check(build("pain,head","uk-UA").equals(build("pain,head","uk")),"Regional locale lost language");
        for(String field:Arrays.asList("userEdited","locked","translationManualOverride")) {
            List<AacItem> items=icons("pain,head");set(items.get(1),field,true);
            for(String language:Arrays.asList("sl","uk"))check(AacSentenceBuilder.INSTANCE.buildFactorySentence(items,language).isEmpty(),"Factory grammar replaced protected original: "+field);
        }
        // Per-language engines are immutable: concurrent reports/speech cannot switch each other's lexicon.
        ExecutorService pool=Executors.newFixedThreadPool(4);
        try {
            List<Future<Boolean>> results=new ArrayList<>();
            for(int n=0;n<200;n++){final String lang=n%2==0?"uk":"sl";results.add(pool.submit(()->build("pain,head",lang).equals(lang.equals("uk")?"У мене болить голова.":"Boli me glava.")));}
            for(Future<Boolean> result:results)check(result.get(),"Concurrent language contamination");
        } finally {pool.shutdownNow();}
        System.out.println("PASS: "+checks+" sentence semantics, protected originals and concurrent language checks");
    }
}
