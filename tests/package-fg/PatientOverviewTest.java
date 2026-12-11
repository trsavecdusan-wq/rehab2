import com.rehab2.patient.*;
import com.rehab2.settings.*;
import org.json.*;
import java.util.*;
import java.time.*;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

public final class PatientOverviewTest {
    static int checks;
    static final String OWNER="12345678-1234-1234-1234-123456789abc";
    static final TimeZone UTC=TimeZone.getTimeZone("UTC");
    static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    static void reject(Runnable block,String why){boolean failed=false;try{block.run();}catch(RuntimeException e){failed=true;}check(failed,why);}
    static long at(String time){return Instant.parse(time).toEpochMilli();}
    static JSONObject record(String id,JSONObject value){return new JSONObject().put("id",id).put("revision",3).put("value",value);}
    static JSONObject period(String module,String start,String end){return new JSONObject().put("module",module).put("startDate",start).put("endDate",end).put("pauses",new JSONArray())
        .put("provider","SYNTHETIC_CLINIC").put("notes","PRIVATE_NOTES").put("archived",false).put("type","speech").put("goals","=ORIGINAL Її Ґґ ČŠŽ").put("plannedEndDate","");}
    static JSONObject snapshot(){
        JSONObject s=new JSONObject().put("schema",1).put("patient",OWNER).put("number",999999L);
        for(String kind:new String[]{"state","period","session","result","observation","report","archive"})s.put(kind,new JSONArray());
        s.getJSONArray("period").put(record("rehab_a",period("rehabilitation","2020-02-20","2020-02-27").put("pauses",new JSONArray().put(new JSONObject().put("start","2020-02-22").put("end","2020-02-24")))))
          .put(record("rehab_b",period("rehabilitation","2020-02-23",""))).put(record("therapy_a",period("therapy_course","2020-02-20","")));
        s.getJSONArray("observation").put(record("event_a",new JSONObject().put("module","patient_health_event").put("type","operation").put("date","2020-02-21")
            .put("time","01:30").put("zone","Europe/Ljubljana").put("description","=ORIGINAL Її Ґґ ČŠŽ").put("notes","PRIVATE_NOTES")))
          .put(record("event_b",new JSONObject().put("module","patient_health_event").put("type","operation").put("date","2020-02-21")))
          .put(record("settings_a",new JSONObject().put("module","settings_audit").put("at",at("2020-02-23T12:00:00Z")).put("request","SECRET_TOKEN").put("reason","PRIVATE_REASON")))
          .put(record("source_a",new JSONObject().put("module","patient_event_audit").put("at",at("2020-02-24T11:00:00Z")).put("beforeRevision",2).put("before",new JSONObject().put("date","1900-01-01"))));
        s.getJSONArray("session").put(record("visit_a",new JSONObject().put("period","therapy_a").put("state","complete").put("start",at("2020-02-24T12:00:00Z"))
          .put("end",at("2020-02-24T12:01:00Z")).put("actualMs",60000L).put("notes","VISIT_ORIGINAL")));
        s.getJSONArray("result").put(record("learn_a",new JSONObject().put("module","learning").put("at",at("2020-02-25T00:30:00Z")).put("durationMs",999999999L)));
        return s;
    }
    static PatientOverview.View view(PatientOverview.Source s,String day,String from,String category,boolean archived,TimeZone zone){return PatientOverview.INSTANCE.view(s,day,from,category,archived,zone);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        JSONObject snap=snapshot();String original=snap.toString();var s=PatientOverview.INSTANCE.source(OWNER,snap,"1990-02-25");
        var v=view(s,"2020-02-25","","",false,UTC);
        check(v.getAge()==30,"Historical age");check(v.getRehabilitationDays()==4,"Rehab union with overlapping pause/resume");
        var resumed=v.getEntries().stream().filter(e->e.getPart().equals("resume_0")).findFirst().get();
        check(resumed.getTitle().equals("rehab.resumed"),"Timeline must not reuse form-only instructions");
        for(String lang:new String[]{"sl","uk"})check(!PatientOverviewReports.INSTANCE.title(resumed,lang).contains("("),"Resume label includes input help");
        check(v.getCourses().size()==1&&v.getCourses().get(0).getMetrics().getKnownActualMs()==60000L,"Therapy duration is separate");
        check(v.getLastActivity()==at("2020-02-25T00:30:00Z"),"Last evidenced activity");
        check(snap.toString().equals(original),"Projection mutated source or history");
        check(v.getEntries().stream().filter(e->e.getTitle().equals("patient.eventType.operation")).count()==2,"Same type/date health events collapsed");
        check(v.getEntries().stream().noneMatch(e->e.getPart().equals("end")),"Future actual end leaked into historical timeline");
        check(v.getEntries().stream().filter(e->e.getCategory().equals("settings")).count()==1,"Settings transaction duplicated");
        check(v.getEntries().stream().noneMatch(e->e.getDate().equals("1900-01-01")),"Audit before-date became current event");
        var event=v.getEntries().stream().filter(e->e.getSourceId().equals("event_a")).findFirst().get();
        check(event.getInstant()==null&&event.getTime().equals("01:30")&&event.getZone().equals("Europe/Ljubljana"),"Civil date/time given invented UTC instant");
        var filtered=view(s,"2020-02-21","2020-02-21","health",false,UTC);
        check(filtered.getEntries().size()==2&&filtered.getAge()==29,"Inclusive single-date filter and historical age");
        check(view(s,"2020-02-25","2020-02-25","health",false,UTC).getEntries().isEmpty(),"Period filter ignored");
        var past=view(s,"2020-02-19","","",false,UTC);
        check(past.getEntries().isEmpty()&&past.getCourses().isEmpty()&&past.getRehabilitationDays()==null&&past.getLastActivity()==null,"Future facts shown as current");
        var losAngeles=view(s,"2020-02-24","","",false,TimeZone.getTimeZone("America/Los_Angeles"));
        check(losAngeles.getLastActivity()==at("2020-02-25T00:30:00Z")&&view(s,"2020-02-24","","",false,UTC).getLastActivity()==at("2020-02-24T12:01:00Z"),"Instant filter ignores report timezone");
        reject(()->view(s,"2020-02-25","2020-02-26","",false,UTC),"Reversed range accepted");
        reject(()->view(s,"2020-02-30","","",false,UTC),"Invalid reference accepted");
        reject(()->view(s,"2020-02-25","","secret",false,UTC),"Unknown category accepted");
        reject(()->PatientOverview.INSTANCE.source(UUID.randomUUID().toString(),snap,""),"Other patient snapshot accepted");
        JSONObject duplicate=snapshot();duplicate.getJSONArray("observation").put(duplicate.getJSONArray("observation").get(0));
        reject(()->PatientOverview.INSTANCE.source(OWNER,duplicate,""),"Duplicate record accepted");
        snap.getJSONArray("observation").getJSONObject(0).getJSONObject("value").put("date","2001-01-01");
        check(view(s,"2020-02-25","","",false,UTC).getEntries().stream().noneMatch(e->e.getDate().equals("2001-01-01")),"Snapshot aliases mutable DB values");
        JSONObject bad=snapshot();bad.getJSONArray("observation").put(record("bad",new JSONObject().put("module","patient_health_event").put("type","operation").put("date","nonsense")));
        check(view(PatientOverview.INSTANCE.source(OWNER,bad,""),"2020-02-25","","",false,UTC).getInvalidSources()==1,"Invalid source silently lost");
        JSONObject archived=snapshot();archived.getJSONArray("period").getJSONObject(0).getJSONObject("value").put("archived",true);
        archived.getJSONArray("observation").getJSONObject(0).getJSONObject("value").put("archived",true);
        var a=PatientOverview.INSTANCE.source(OWNER,archived,"");
        check(view(a,"2020-02-25","","",false,UTC).getRehabilitationDays()==2,"Archived rehab included by default");
        check(view(a,"2020-02-25","","",true,UTC).getRehabilitationDays()==4,"Explicit archive selection lost");
        check(view(a,"2020-02-25","","health",false,UTC).getEntries().size()==1&&view(a,"2020-02-25","","health",true,UTC).getEntries().size()==2,"Health archive filter");
        for(String lang:new String[]{"sl","uk"})for(boolean include:new boolean[]{false,true}) {
            String csv=new String(PatientOverviewReports.INSTANCE.csv(s,v,lang,include),StandardCharsets.UTF_8);
            var rows=SafeCsv.read(csv);var keys=rows.get(1);
            check(rows.size()==v.getEntries().size()+3,"CSV omitted events");
            check(!csv.contains("SECRET_TOKEN")&&!csv.contains("PRIVATE_REASON")&&!csv.contains("1990-02-25"),"CSV leaks secret, audit payload or birth date");
            check(csv.contains("PRIVATE_NOTES")==include&&csv.contains("VISIT_ORIGINAL")==include,"Original opt-in ignored");
            check(!csv.contains("999999999"),"Learning duration claimed as total use");
            for(int i=3;i<rows.size();i++) {
                check(rows.get(i).get(keys.indexOf("reference_date")).equals("2020-02-25"),"Machine date translated");
                check(rows.get(i).get(keys.indexOf("revision")).equals("3"),"Source revision lost");
            }
        }
        JSONObject other=snapshot().put("patient",UUID.randomUUID().toString());var foreign=PatientOverview.INSTANCE.source(other.getString("patient"),other,"");
        reject(()->PatientOverviewReports.INSTANCE.csv(foreign,v,"sl",false),"Mixed-patient export accepted");
        var summary=PatientOverviewReports.INSTANCE.summary(v,"uk",false);
        check(summary.stream().noneMatch(e->e.getFirst().equals("patient.ageAtReference")),"Age opt-in ignored");
        System.out.println("PASS: "+checks+" patient overview, timeline source, historical filter, timezone, privacy and cross-patient checks");
    }
}
