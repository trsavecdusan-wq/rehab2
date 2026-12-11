import com.rehab2.patient.*;
import com.rehab2.settings.*;
import com.rehab2.data.RehabDatabase;
import org.json.*;
import java.util.*;
import java.time.LocalDate;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

public final class RehabilitationDatesTest {
    static int checks;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    static String day(int offset){return LocalDate.of(2020,2,20).plusDays(offset).toString();}
    static JSONObject pause(int start,Integer end){return new JSONObject().put("start",day(start)).put("end",end==null?"":day(end));}
    static JSONObject source(){return new JSONObject().put("startDate",day(0)).put("endDate",day(20)).put("pauses",new JSONArray())
        .put("provider","  SYNTHETIC Її Ґґ  ").put("notes","=Izvirnik; {value}\nОригінал").put("archived",false);}
    static void reject(JSONObject value){boolean fail=false;try{RehabilitationStore.Companion.validated(value,"2026-12-11");}catch(RuntimeException expected){fail=true;}check(fail,"Invalid period accepted");}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        JSONObject raw=source().put("pauses",new JSONArray().put(pause(2,5)).put(pause(4,8)).put(pause(2,5)));
        String original=raw.toString();JSONObject clean=RehabilitationStore.Companion.validated(raw,"2026-12-11");
        check(original.equals(raw.toString())&&clean.getString("notes").equals(raw.getString("notes")),"Validation rewrote source");
        var duration=RehabilitationStore.Companion.duration(clean,day(50));
        check(duration.getElapsed()==20&&duration.getPaused()==6&&duration.getActive()==14&&duration.getSinceEnd()==30,"Closed days / overlapping pauses");
        duration=RehabilitationStore.Companion.duration(clean,day(5));
        check(duration.getElapsed()==5&&duration.getActive()==2&&duration.getPaused()==3&&duration.getSinceEnd()==null,"Historical report used later course length");
        duration=RehabilitationStore.Companion.duration(clean,day(-1));check(duration.getElapsed()==0&&duration.getActive()==0,"Future historical source counted");
        JSONObject open=source().put("endDate","").put("pauses",new JSONArray().put(pause(5,null)));
        check(RehabilitationStore.Companion.duration(open,day(10)).getActive()==5&&RehabilitationStore.Companion.duration(open,day(20)).getActive()==5,"Open pause incorrectly adds days");
        open.getJSONArray("pauses").getJSONObject(0).put("end",day(12));
        check(RehabilitationStore.Companion.duration(open,day(20)).getActive()==13,"Resume did not end pause");
        reject(source().put("startDate",""));reject(source().put("endDate",day(-1)));reject(source().put("startDate","2027-01-01"));reject(source().put("endDate","2027-01-01"));
        reject(source().put("notes",new JSONObject()));reject(source().put("hours",24));reject(source().put("archived","true"));
        for(JSONObject p:Arrays.asList(pause(-1,2),pause(2,21),pause(5,4),pause(2,null),new JSONObject().put("start","2020-02-30").put("end",day(4))))reject(source().put("pauses",new JSONArray().put(p)));
        // Independent daily-set oracle across overlapping courses/pauses, incl. leap day.
        Random random=new Random(874);
        for(int trial=0;trial<250;trial++) {
            int reference=random.nextInt(45);List<RehabDatabase.Record> records=new ArrayList<>();Set<Integer> covered=new HashSet<>();
            for(int course=0;course<3;course++) {
                int start=random.nextInt(10),end=start+1+random.nextInt(24);JSONArray pauses=new JSONArray();List<int[]> excluded=new ArrayList<>();
                for(int p=0;p<4;p++){int from=start+random.nextInt(end-start),until=from+random.nextInt(end-from+1);pauses.put(pause(from,until));excluded.add(new int[]{from,until});}
                JSONObject v=source().put("startDate",day(start)).put("endDate",day(end)).put("pauses",pauses);records.add(new RehabDatabase.Record("rehab_"+course,1L,v));
                for(int d=start;d<Math.min(end,reference);d++){boolean active=true;for(int[] p:excluded)if(d>=p[0]&&d<p[1])active=false;if(active)covered.add(d);}
            }
            check(RehabilitationStore.Companion.totalActive(records,day(reference))==covered.size(),"Daily union/subtraction oracle failed");
        }
        List<RehabDatabase.Record> records=Arrays.asList(new RehabDatabase.Record("rehab_a",2L,clean),new RehabDatabase.Record("rehab_b",1L,new JSONObject(clean.toString()).put("archived",true)));
        for(String language:new String[]{"sl","uk"})for(boolean include:new boolean[]{false,true}) {
            List<List<String>> csv=SafeCsv.read(new String(RehabilitationReports.INSTANCE.csv(999999L,records,language,day(5),include),StandardCharsets.UTF_8));
            check(csv.get(3).subList(6,9).equals(Arrays.asList("5","2","3")),"CSV is not historical");
            check(csv.size()==5&&csv.get(4).get(10).equals("true"),"Explicit archive removed");
            check(csv.get(3).size()==(include?13:11),"Optional original export changed");
            if(include)check(csv.get(3).get(12).equals(clean.getString("notes")),"Original notes altered");
        }
        check(RehabilitationStore.Companion.totalActive(records,day(50))==14,"Archived course counted");
        System.out.println("PASS: "+checks+" rehabilitation sources, pause/resume, historical dates, daily union oracle and localized CSV checks");
    }
}
