import com.rehab2.patient.*;
import com.rehab2.settings.*;
import com.rehab2.data.RehabDatabase;
import org.json.*;
import java.util.*;
import java.time.*;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

public final class TherapyCourseTest {
    static int checks;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    static JSONObject source(){return new JSONObject().put("startDate","2020-02-20").put("endDate","").put("plannedEndDate","2027-01-15")
        .put("pauses",new JSONArray()).put("type","speech").put("provider","  SYNTHETIC Її Ґґ  ").put("goals","=Izvirnik; {value}\nОригінал").put("notes","PRIVATE_SOURCE").put("archived",false);}
    static void reject(JSONObject value){boolean fail=false;try{TherapyCourseStore.Companion.validated(value,"2026-12-11");}catch(RuntimeException expected){fail=true;}check(fail,"Invalid therapy accepted");}
    static RehabDatabase.Record visit(String id,String period,String end,Long duration,String state){long until=Instant.parse(end).toEpochMilli();return new RehabDatabase.Record(id,2,new JSONObject().put("period",period)
        .put("start",until-3600000).put("end",until).put("actualMs",duration==null?JSONObject.NULL:duration).put("state",state));}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        JSONObject raw=source();String original=raw.toString();JSONObject clean=TherapyCourseStore.Companion.validated(raw,"2026-12-11");
        check(raw.toString().equals(original)&&clean.getString("goals").equals(raw.getString("goals")),"Original changed");
        check(clean.getString("plannedEndDate").equals("2027-01-15"),"Future planned date disallowed or converted to actual end");
        for(String type:TherapyCourseStore.Companion.getTypes())check(TherapyCourseStore.Companion.validated(source().put("type",type),"2026-12-11").getString("type").equals(type),"Type changed");
        reject(source().put("startDate",""));reject(source().put("endDate","2027-01-01"));reject(source().put("plannedEndDate","2019-01-01"));
        reject(source().put("type","THERAPY"));reject(source().put("goals",42));reject(source().put("role","admin"));reject(source().put("goals","x".repeat(4001)));
        check(TherapyCourseStore.Companion.canStart(clean,"2020-02-20"),"Start day blocked");
        check(!TherapyCourseStore.Companion.canStart(clean,"2020-02-19"),"Visit before course");
        check(!TherapyCourseStore.Companion.canStart(source().put("endDate","2020-03-01"),"2020-02-25"),"Closed course reopened by reference date");
        check(!TherapyCourseStore.Companion.canStart(source().put("archived",true),"2020-02-25"),"Archived course visit allowed");
        JSONObject paused=source().put("pauses",new JSONArray().put(new JSONObject().put("start","2020-02-22").put("end","2020-02-27")));
        check(!TherapyCourseStore.Companion.canStart(paused,"2020-02-22")&&TherapyCourseStore.Companion.canStart(paused,"2020-02-27"),"Pause/resume boundaries");
        List<RehabDatabase.Record> visits=Arrays.asList(visit("a","course","2020-02-23T12:00:00Z",60000L,"complete"),visit("b","course","2020-02-24T12:00:00Z",null,"complete"),
            visit("foreign","other","2020-02-23T12:00:00Z",999999L,"complete"),visit("future","course","2020-03-01T12:00:00Z",120000L,"complete"),visit("active","course","2020-02-23T12:00:00Z",100L,"active"));
        var m=TherapyCourseStore.Companion.metrics("course",paused,visits,"2020-02-25",TimeZone.getTimeZone("UTC"));
        check(m.getElapsedDays()==5&&m.getActiveDays()==2&&m.getPausedDays()==3,"Historical calendar durations");
        check(m.getCompletedVisits()==2&&m.getKnownActualMs()==60000&&m.getUnknownDurations()==1&&m.getDaysSinceVisit()==1,"Visit count/actual not scoped to course and historical day");
        check(m.getDaysUntilPlanned()==ChronoUnitDays("2020-02-25","2027-01-15"),"Planned countdown");
        check(TherapyCourseStore.Companion.metrics("course",source().put("plannedEndDate","2020-02-21"),visits,"2020-02-25",TimeZone.getTimeZone("UTC")).getDaysUntilPlanned()==-4,"Overdue plan hidden");
        m=TherapyCourseStore.Companion.metrics("course",source().put("plannedEndDate",""),Collections.emptyList(),"2020-02-25",TimeZone.getTimeZone("UTC"));
        check(m.getCompletedVisits()==0&&m.getDaysSinceVisit()==null&&m.getDaysUntilPlanned()==null,"Unknown dates guessed");
        List<RehabDatabase.Record> midnight=Collections.singletonList(visit("zone","course","2020-02-25T00:30:00Z",1000L,"complete"));
        check(TherapyCourseStore.Companion.metrics("course",clean,midnight,"2020-02-24",TimeZone.getTimeZone("America/Los_Angeles")).getCompletedVisits()==1,"Civil day ignores display zone");
        check(TherapyCourseStore.Companion.metrics("course",clean,midnight,"2020-02-24",TimeZone.getTimeZone("UTC")).getCompletedVisits()==0,"Reference day includes later visit");
        TimeZone oldZone=TimeZone.getDefault();try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
            long moment=Instant.parse("2020-02-25T00:30:00Z").toEpochMilli();
            check(!L10n.INSTANCE.date(moment,"uk",TimeZone.getTimeZone("UTC")).equals(L10n.INSTANCE.date(moment,"uk")),"Report display zone inherited device silently");
        }finally{TimeZone.setDefault(oldZone);}
        boolean duplicate=false;try{TherapyCourseStore.Companion.metrics("course",clean,Arrays.asList(visits.get(0),visits.get(0)),"2020-03-05",TimeZone.getTimeZone("UTC"));}catch(RuntimeException e){duplicate=true;}check(duplicate,"Duplicate visit silently counted");
        RehabDatabase.Record record=new RehabDatabase.Record("course",1L,paused);
        for(String language:new String[]{"sl","uk"})for(boolean include:new boolean[]{false,true}) {
            String text=new String(TherapyCourseReports.INSTANCE.csv(999999L,record,visits,language,"2020-02-25",include,TimeZone.getTimeZone("UTC")),StandardCharsets.UTF_8);
            List<List<String>> csv=SafeCsv.read(text);List<String> keys=csv.get(1),row=csv.get(3);
            check(row.get(keys.indexOf("known_actual_ms")).equals("60000")&&row.get(keys.indexOf("completed_visits")).equals("2"),"CSV metrics changed by language");
            check(row.get(keys.indexOf("type")).equals("speech")&&row.get(keys.indexOf("reference_date")).equals("2020-02-25"),"Machine values localized");
            check(text.contains("PRIVATE_SOURCE")==include,"Export original opt-in broken");
            if(include)check(row.get(keys.indexOf("goals")).equals(raw.getString("goals")),"CSV original changed");
        }
        System.out.println("PASS: "+checks+" therapy source, planned/actual dates, visits, calendar/actual separation, timezone and SL/UK CSV checks");
    }
    static long ChronoUnitDays(String a,String b){return java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(a),LocalDate.parse(b));}
}
