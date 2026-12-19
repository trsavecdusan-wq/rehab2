import com.rehab2.data.RehabDatabase;
import com.rehab2.settings.*;
import org.json.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** Compiled exporter: language-independent source values, optional unchanged prose, historical cutoff. */
public final class PatientEventReportsTest {
    static int checks;
    static void check(boolean valid,String message){checks++;if(!valid)throw new AssertionError(message);}
    static void clinicalDocuments(){
        var reports=ClinicalReports.INSTANCE;
        String note="ČŠŽ · Її Єє Ґґ · {value}\nдругий рядок";
        long start=1705000000000L;
        var period=new JSONObject().put("start",start).put("end",start+86400000L);
        var activity=new JSONObject().put("start",start).put("state","complete").put("actualMs",34000L).put("notes",note);
        var records=List.of(new RehabDatabase.Record("example",1L,activity));
        var original=activity.toString();
        for(String primary:List.of("sl","uk")){
            String other=primary.equals("sl")?"uk":"sl";
            for(int days:new int[]{1,2,5,11,21}){
                period.put("plannedDays",days);
                var single=reports.paragraphs(2,period,records,primary,null,false,null);
                var dual=reports.paragraphs(2,period,records,primary,other,true,null);
                String label=L10n.INSTANCE.measure(days,"days",primary);
                String second=L10n.INSTANCE.measure(days,"days",other);
                check(single.stream().anyMatch(x->x.getText().endsWith(": "+label)),"Missing local day inflection");
                check(dual.stream().anyMatch(x->x.getText().endsWith(": "+label+" / "+second)),"Missing two localized values");
                check(single.stream().noneMatch(x->x.getText().contains("ČŠŽ")),"Original included without request");
                check(dual.stream().filter(x->x.getText().equals(note)).count()==1,"Original lost or duplicated");
            }
            try{reports.paragraphs(2,period,records,primary,primary,false,null);throw new AssertionError("Same languages");}
            catch(IllegalArgumentException expected){checks++;}
            var rows=SafeCsv.read(new String(reports.csv(2,records,primary),StandardCharsets.UTF_8));
            check(rows.get(0).get(2).equals(primary)&&rows.get(3).equals(List.of("2",Long.toString(start),"34000","complete")),"CSV machine values changed");
        }
        check(original.equals(activity.toString()),"Original modified");
    }
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        clinicalDocuments();
        JSONObject source=new JSONObject().put("type","operation").put("date","2020-02-29").put("time","14:05").put("zone","Europe/Ljubljana")
            .put("description","=ORIGINAL; ČŠŽ Її Ґґ").put("notes","Original {value}\nДругий рядок").put("provider","SYNTHETIC").put("archived",false);
        List<RehabDatabase.Record> records=Arrays.asList(new RehabDatabase.Record("event_a",2L,source),
            new RehabDatabase.Record("event_b",3L,new JSONObject(source.toString()).put("archived",true).put("date","2020-02-28")),
            new RehabDatabase.Record("event_c",1L,new JSONObject(source.toString()).put("date","2020-03-02")));
        String original=source.toString();List<List<String>> previous=null;
        for(boolean include:new boolean[]{false,true})for(String language:new String[]{"sl","uk"}) {
            byte[] data=PatientEventReports.INSTANCE.csv(999999L,records,language,"2020-03-01",include);
            List<List<String>> rows=SafeCsv.read(new String(data,StandardCharsets.UTF_8));
            check(rows.size()==5,"Historical cutoff / two records lost");
            check(rows.get(3).subList(0,10).equals(Arrays.asList("999999","event_a","2","operation","2020-02-29","14:05","Europe/Ljubljana","2020-03-01","1","false")),"Machine values localized or historical reference lost");
            check(rows.get(4).get(9).equals("true")&&rows.get(4).get(8).equals("2"),"Explicitly selected archive silently hidden");
            check(rows.get(3).size()==(include?13:10),"Optional original fields incorrect");
            if(include){check(rows.get(3).get(10).equals(source.getString("description")),"CSV escaping changed original");check(rows.get(3).get(11).equals(source.getString("notes")),"Original notes modified");}
            else check(!new String(data,StandardCharsets.UTF_8).contains("ORIGINAL"),"Original leaked without opt-in");
            if(language.equals("sl"))previous=rows;
            else {check(previous.get(1).equals(rows.get(1)),"Machine headers depend on language");check(!previous.get(2).equals(rows.get(2)),"Human headers not localized");check(previous.subList(3,5).equals(rows.subList(3,5)),"Source values depend on language");}
        }
        check(original.equals(source.toString()),"Export mutated source");
        boolean failed=false;try{PatientEventReports.INSTANCE.csv(1L,records,"sl","2020-02-30",false);}catch(IllegalArgumentException expected){failed=true;}
        check(failed,"Invalid reference accepted");
        System.out.println("PASS: "+checks+" event CSV language, archive, historical reference and original-data checks");
    }
}
