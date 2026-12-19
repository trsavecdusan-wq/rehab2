import com.rehab2.settings.L10n;
import com.rehab2.settings.MonitoringText;
import org.json.JSONObject;
import java.nio.file.Path;
public final class MonitoringLanguageTest {
    private static int checks;
    private static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        String original="Moja izjava: ČŠŽ — Її Єє Ґґ; {start}; 🙂";
        JSONObject context=new JSONObject().put("messageVersion",1).put("key","monitor.system.transcript").put("failed",false)
            .put("arguments",new JSONObject().put("start",1250).put("end",2500));
        JSONObject event=new JSONObject().put("kind","ai_transcript").put("ms",1250).put("detail",original).put("presentation",context);
        String before=event.toString();
        String uk=MonitoringText.INSTANCE.jsonLine(event,"uk"),sl=MonitoringText.INSTANCE.jsonLine(event,"sl");
        check(uk.contains("Непідтверджена транскрипція ШІ")&&uk.contains("Оригінальний текст:"),"UK event not localized");
        check(!uk.contains("Začetek:")&&!uk.contains("Izvirno besedilo:"),"Mixed system languages");
        check(sl.contains("Nepotrjen prepis AI")&&sl.contains("Izvirno besedilo:"),"SL event not localized");
        check(sl.contains(original)&&uk.contains(original),"Original statement rewritten, interpolated or lost Unicode");
        check(event.toString().equals(before),"Rendering changed stored evidence");
        event.remove("presentation");String legacy=MonitoringText.INSTANCE.jsonLine(event,"uk");
        check(legacy.contains(original)&&legacy.contains("Оригінальний текст:"),"Legacy source not preserved separately");
        event.put("presentation",new JSONObject().put("messageVersion",99));
        check(MonitoringText.INSTANCE.jsonLine(event,"uk").contains(original),"Invalid old metadata lost original evidence");
        for(String lang:new String[]{"sl","uk"}) {
            check(!MonitoringText.INSTANCE.line("secret user token",0,"",null,lang).contains("secret user token"),"Unknown event code exposed arbitrary text");
            check(!MonitoringText.INSTANCE.detail("",null,lang).contains("null"),"Empty original rendered as null");
        }
        var reports=com.rehab2.settings.MailReports.INSTANCE;
        for(String tag:java.util.List.of("SL-si","uk-Cyrl-UA")){
            boolean isSl=tag.startsWith("SL");
            String nativeText=isSl?"Ne želim vode.":"Я не хочу води.";
            String translated=isSl?"Я не хочу води.":"Ne želim vode.";
            String local=isSl?"sl":"uk", other=isSl?"uk":"sl";
            var row=new JSONObject().put("language",tag).put("text",nativeText)
                .put("translations",new JSONObject().put(local,"DO NOT DISPLAY").put(other,translated));
            var body=reports.callBody(local,java.util.List.of(row),new org.json.JSONArray(),false,true);
            check(body.contains(nativeText) && !body.contains("DO NOT DISPLAY") && !body.contains(translated),"Regional original duplicated");
            var remote=reports.callBody(other,java.util.List.of(row),new org.json.JSONArray(),false,true);
            check(remote.contains(nativeText) && remote.indexOf(translated)>remote.indexOf(nativeText),"Lost original or separate translation");
        }
        try{MonitoringText.INSTANCE.jsonLine(event,"de");throw new AssertionError("Unsupported language used SL fallback");}
        catch(IllegalArgumentException expected){checks++;}
        System.out.println("PASS: "+checks+" monitoring event languages, durable metadata and original Unicode checks");
    }
}
