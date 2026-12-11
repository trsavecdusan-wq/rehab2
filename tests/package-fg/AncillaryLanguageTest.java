import com.rehab2.aac.*;
import com.rehab2.settings.EventClipText;
import java.nio.file.Path;
import java.util.*;
import org.json.*;

public final class AncillaryLanguageTest {
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        String[][] drinks={
            {"MRZLA VODA","mrzlo vodo","ХОЛОДНА ВОДА","холодної води"},
            {"TOPLA VODA","toplo vodo","ТЕПЛА ВОДА","теплої води"},
            {"VODA Z MEHURČKI","vodo z mehurčki","ГАЗОВАНА ВОДА","газованої води"},
            {"VODA BREZ MEHURČKOV","vodo brez mehurčkov","НЕГАЗОВАНА ВОДА","негазованої води"},
            {"VODA","vodo","ВОДА","води"},{"ČAJ","čaj","ЧАЙ","чаю"},
            {"SOK","sok","СІК","соку"},{"KAVA","kavo","КАВА","кави"},
            {"MLEKO","mleko","МОЛОКО","молока"},{"LIMONADA","limonado","ЛИМОНАД","лимонаду"}
        };
        for(String[] row:drinks) {
            check(AacDrinkVocabulary.INSTANCE.tile(row[0],"sl").equals("Želim piti "+row[1]+"."),"Legacy SL tile changed");
            check(AacDrinkVocabulary.INSTANCE.tile(row[2],"uk").equals("Я хочу випити "+row[3]+"."),"UK tile has wrong grammar");
            AacSentenceStateManager sentence=new AacSentenceStateManager();sentence.addItem(new AacSentenceItem("water",row[0],null));
            check(sentence.getSpeakText("sl").equals("Rada bi "+row[1]+"."),"Legacy drink sentence changed");
            sentence.clear();sentence.addItem(new AacSentenceItem("water",row[2],null));
            check(sentence.getSpeakText("uk").equals("Я хочу "+row[3]+"."),"UK fallback still lacks sentence");
        }
        check(AacDrinkVocabulary.INSTANCE.tile("VODA","uk")==null,"Foreign original interpreted as UK");
        check(AacDrinkVocabulary.INSTANCE.tile("WASSER","de")==null,"Unsupported language fabricated");
        check(AacDrinkVocabulary.INSTANCE.tile("Мій власний текст {p0}.","uk")==null,"Original replaced or interpolated");
        AacSentenceStateManager personal=new AacSentenceStateManager();personal.addItem(new AacSentenceItem("water","VODA",null,false));
        check(personal.getSpeakText("sl").equals("Voda."),"Factory sentence replaced protected personal caption");
        for(List<String> sequence:Arrays.asList(Arrays.asList("want"),Arrays.asList("go"),Arrays.asList("pain"),Arrays.asList("pain","where"),Arrays.asList("food","what"),Arrays.asList("drink","what"))) {
            AacMeaningContext context=new AacMeaningContext(sequence,null,null,null);
            List<AacSuggestion> sl=AacMeaningEngine.INSTANCE.suggest(context,"sl"),uk=AacMeaningEngine.INSTANCE.suggest(context,"uk");
            check(sl.size()==uk.size()&&!sl.isEmpty(),"Language changed suggestions");
            for(int n=0;n<sl.size();n++){
                check(sl.get(n).getItemId().equals(uk.get(n).getItemId())&&sl.get(n).getPriority()==uk.get(n).getPriority(),"Language changed priority/identity");
                check(!sl.get(n).getReason().equals(uk.get(n).getReason())&&uk.get(n).getReason().matches("(?s).*[А-Яа-яІіЇїЄєҐґ].*"),"Reason missing translation");
            }
        }
        JSONObject legacy=new JSONObject().put("format","WAV + časovno označene JPEG slike; NI VIDEO").put("question","ROČNI TEHNIČNI PREIZKUS — brez prepoznanega vprašanja");
        JSONObject current=new JSONObject().put("formatCode",EventClipText.IMAGES).put("questionKind","technical_test").put("question","");
        String legacyBefore=legacy.toString(),currentBefore=current.toString();
        for(String language:Arrays.asList("sl","uk")) {
            check(EventClipText.INSTANCE.format(legacy,language).equals(EventClipText.INSTANCE.format(current,language)),"Legacy format incompatible");
            check(EventClipText.INSTANCE.question(legacy,language).equals(EventClipText.INSTANCE.question(current,language)),"Legacy manual test incompatible");
        }
        check(legacy.toString().equals(legacyBefore)&&current.toString().equals(currentBefore),"Presentation rewrote persisted metadata");
        String original="ČŠŽ — ОРИГІНАЛ: Її Єє Ґґ; {p0}";
        JSONObject question=new JSONObject().put("questionKind","original").put("question",original).put("format",original);
        for(String language:Arrays.asList("sl","uk")) {
            check(EventClipText.INSTANCE.question(question,language).equals(original),"Question was translated or interpolated");
            check(EventClipText.INSTANCE.format(question,language).equals(original),"Unknown original metadata was guessed");
        }
        // An explicitly recognized original must not be reclassified just because it matches old system text.
        legacy.put("questionKind","original");check(EventClipText.INSTANCE.question(legacy,"uk").equals(legacy.getString("question")),"Original wrongly reclassified");
        check(AacKeywordListenerSettings.INSTANCE.defaultKeywords("sl").equals(Arrays.asList("voda","čaj","kava","wc","boli","domov")),"SL keyword defaults changed");
        check(AacKeywordListenerSettings.INSTANCE.defaultKeywords("uk").equals(Arrays.asList("вода","чай","кава","туалет","болить","додому")),"UK defaults silently use SL");
        check(AacKeywordListenerSettings.INSTANCE.defaultKeywords("de").isEmpty(),"Unsupported keyword language silently became SL");
        com.rehab2.settings.L10n dates=com.rehab2.settings.L10n.INSTANCE;
        for(String invalid:new String[]{"2025-02-29","1900-02-29","2024-13-01","2024-01-00","0000-01-01","2024-1-01","2024-01-01 extra"," 2024-01-01","Лютий 2024","11. 12. 1990"}) {
            check(dates.calendarDateParts(invalid)==null,"Guessed or accepted invalid canonical date");
            check(dates.calendarDate(invalid,"uk").equals(invalid),"Legacy date original rewritten");
        }
        for(int[] date:new int[][]{{2024,2,29},{2000,2,29},{2026,3,29},{2026,10,25},{1,1,1},{9999,12,31}}) {
            String iso=dates.calendarDateValue(date[0],date[1],date[2]);
            check(Arrays.equals(date,dates.calendarDateParts(iso)),"Canonical calendar date roundtrip");
        }
        for(int[] date:new int[][]{{0,1,1},{2025,2,29},{1900,2,29},{2024,13,1},{2024,1,0}}) {
            boolean rejected=false;try{dates.calendarDateValue(date[0],date[1],date[2]);}catch(IllegalArgumentException expected){rejected=true;}
            check(rejected,"Picker value normalized an invalid date");
        }
        TimeZone oldZone=TimeZone.getDefault();Locale oldLocale=Locale.getDefault();
        try {
            String slDate=dates.calendarDate("1990-12-11","sl"),ukDate=dates.calendarDate("1990-12-11","uk");
            check(!slDate.equals(ukDate)&&ukDate.matches(".*[А-Яа-яІіЇїЄєҐґ].*"),"Date did not use selected locale");
            for(String zone:new String[]{"Europe/Ljubljana","Europe/Kyiv","Pacific/Kiritimati","Pacific/Honolulu"})for(Locale system:new Locale[]{Locale.US,Locale.forLanguageTag("ar-EG")}) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone));Locale.setDefault(system);
                check(dates.calendarDate("1990-12-11","sl").equals(slDate),"Calendar date shifted with device timezone/locale");
                check(dates.calendarDate("1990-12-11","uk").equals(ukDate),"UK calendar date shifted with device timezone/locale");
                check(dates.calendarDateValue(1990,12,11).equals("1990-12-11"),"Machine date became localized");
            }
        } finally {TimeZone.setDefault(oldZone);Locale.setDefault(oldLocale);}
        System.out.println("PASS: "+checks+" fallback speech, suggestion languages and immutable event metadata checks");
    }
}
