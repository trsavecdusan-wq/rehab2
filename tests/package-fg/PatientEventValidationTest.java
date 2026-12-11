import com.rehab2.patient.PatientEventStore;
import org.json.*;
import java.util.*;
public final class PatientEventValidationTest {
    static int checks;
    static void check(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
    static JSONObject source(){return new JSONObject().put("type","operation").put("date","2020-02-29").put("time","14:05").put("zone","Europe/Ljubljana")
        .put("description","  Izvirnik {age}; Її Ґґ  ").put("notes","First line\nДругий рядок").put("provider","SYNTHETIC").put("archived",false);}
    static void reject(JSONObject source){boolean rejected=false;try{PatientEventStore.Companion.validated(source,"2026-12-11");}catch(RuntimeException expected){rejected=true;}check(rejected,"Invalid clinical source accepted");}
    public static void main(String[] args){
        for(String type:PatientEventStore.Companion.getTypes()){
            JSONObject raw=source().put("type",type);String original=raw.toString();JSONObject got=PatientEventStore.Companion.validated(raw,"2026-12-11");
            check(got.getString("type").equals(type),"Event type changed");check(got.getString("description").equals(raw.getString("description")),"Original rewritten");
            check(got.getString("notes").equals(raw.getString("notes")),"Notes translated/trimmed");check(original.equals(raw.toString()),"Validation mutated source");
        }
        for(String date:Arrays.asList("2027-01-01","2026-02-29","1900-02-29","2020-2-29","29/02/2020","","2020-02-30"))reject(source().put("date",date));
        for(String time:Arrays.asList("24:00","12:60","12","12:10:11","-1:00","noon"))reject(source().put("time",time));
        reject(source().put("zone","Europe/not-a-real-zone"));reject(source().put("type","diagnosis_guess"));reject(source().put("age",42));
        reject(source().put("notes",new JSONObject().put("unexpected","object")));reject(source().put("archived","true"));
        reject(source().put("description","a\u0000b"));reject(source().put("notes","x".repeat(4001)));
        JSONObject dateOnly=PatientEventStore.Companion.validated(source().put("time",""),"2026-12-11");
        check(dateOnly.getString("time").isEmpty()&&dateOnly.getString("zone").isEmpty(),"Date-only event invented clock/zone");
        check(PatientEventStore.Companion.validated(source().put("date","2026-12-11"),"2026-12-11").getString("date").equals("2026-12-11"),"Today rejected");
        check(PatientEventStore.Companion.validated(source().put("archived",true),"2026-12-11").getBoolean("archived"),"Archive lost");
        System.out.println("PASS: "+checks+" clinical event source validation, original Unicode and calendar/clock checks");
    }
}
