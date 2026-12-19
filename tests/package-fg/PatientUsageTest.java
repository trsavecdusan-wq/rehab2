import com.rehab2.patient.*;
import com.rehab2.data.RehabDatabase;
import com.rehab2.settings.*;
import org.json.*;
import java.util.*;
import java.time.*;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

/** Synthetic clocks and independent interval oracle. No real patient's metrics. */
public final class PatientUsageTest {
    static int checks;
    static final String OWNER="12345678-1234-1234-1234-123456789abc",SESSION="12345678-1234-1234-1234-123456789abd",RUN="12345678-1234-1234-1234-123456789abe";
    static final PatientUsage U=PatientUsage.INSTANCE;
    static final TimeZone UTC=TimeZone.getTimeZone("UTC");
    static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    static void rejected(Runnable action){boolean fail=false;try{action.run();}catch(RuntimeException e){fail=true;}check(fail,"Invalid usage accepted");}
    static long at(String time){return Instant.parse(time).toEpochMilli();}
    static PatientUsage.Clock clock(long wall,long elapsed){return new PatientUsage.Clock(wall,elapsed,RUN);}
    static JSONObject segment(long start,long duration){var c=new PatientUsage.Collector(OWNER,"learning",SESSION,3L);c.begin(clock(start,100));return c.pause(clock(start+duration,100+duration));}
    static RehabDatabase.Record row(String owner,String activity,JSONObject... segments){return new RehabDatabase.Record("usage_"+UUID.randomUUID(),1L,new JSONObject()
        .put("module",PatientUsage.MODULE).put("schema",1).put("owner",owner).put("activity",activity).put("session",SESSION).put("segments",new JSONArray(Arrays.asList(segments))));}
    static PatientUsage.Metrics metrics(List<RehabDatabase.Record> rows,String start,String ref,TimeZone zone){return U.metrics(OWNER,rows,start,ref,zone);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));long now=at("2026-12-10T23:59:50Z");
        var empty=metrics(Collections.emptyList(),"","2026-12-11",UTC);
        check(empty.getTotalMs()==null&&empty.getFirstObserved()==null&&empty.getDaysSinceStart()==null,"Unknown history fabricated");
        check(empty.getActiveDays()==0&&empty.getAverageMs()==null,"Unknown duration became zero/average");
        var c=new PatientUsage.Collector(OWNER,"learning",SESSION,3L);
        check(c.pause(clock(now,100))==null,"Menu counted before explicit start");
        check(c.begin(clock(now,100)),"First start rejected");check(!c.begin(clock(now+10,110)),"Repeated question reset interval");
        var a=c.checkpoint(clock(now+20000,20100));var b=c.pause(clock(now+30000,30100));
        check(U.interval(a).getEnd()==U.interval(b).getStart(),"Checkpoint duplicated or lost interval");
        check(c.pause(clock(now+60000,60100))==null&&c.checkpoint(clock(now+70000,70100))==null,"Pause/background counted");
        c.begin(clock(now+60000,60100));var d=c.pause(clock(now+80000,80100));
        var result=metrics(Arrays.asList(row(OWNER,"learning",a,b,d)),"2026-12-01","2026-12-11",UTC);
        check(result.getTotalMs()==50000&&result.getActiveDays()==2&&result.getAverageMs()==25000,"Foreground intervals or average incorrect");
        check(result.getByDay().get("2026-12-10")==10000&&result.getByDay().get("2026-12-11")==40000,"Midnight attribution incorrect");
        check(result.getDaysSinceStart()==10&&result.getFirstObserved()==now,"Known start conflated with first observed interval");
        var history=metrics(Arrays.asList(row(OWNER,"learning",a,b,d)),"2026-12-01","2026-12-10",UTC);
        check(history.getTotalMs()==10000&&history.getLastObserved()==at("2026-12-10T23:59:59.999Z"),"Historical cutoff includes next day");
        var duplicate=metrics(Arrays.asList(row(OWNER,"learning",a,a,b),row(OWNER,"learning",a,b)),"","2026-12-11",UTC);
        check(duplicate.getTotalMs()==30000,"Duplicate interval counted twice");
        var altered=segment(now,1000).put("id",a.getString("id"));
        for(var conflicting:List.of(row(OWNER,"learning",altered),row(OWNER,"drawing",a),
                row(OWNER,"learning",new JSONObject(a.toString()).put("permissionRevision",4)))){
            var original=row(OWNER,"learning",a,b);
            for(var order:List.of(List.of(original,conflicting,original),List.of(conflicting,original,conflicting))){
                var safe=metrics(order,"","2026-12-11",UTC);
                check(safe.getUncertain()==1 && safe.getTotalMs()==10000 && safe.getByActivity().size()==1,
                    "Unverified conflict counted or ordering changed total");
            }
        }
        var simultaneous=metrics(Arrays.asList(row(OWNER,"learning",segment(now,20000)),row(OWNER,"game",segment(now+10000,20000))),"","2026-12-11",UTC);
        check(simultaneous.getTotalMs()==30000&&simultaneous.getByActivity().get("learning")==20000&&simultaneous.getByActivity().get("game")==20000,"Simultaneous modules doubled total");
        c.begin(clock(now,100));var jump=c.pause(clock(now+3600000,20100));
        check(U.interval(jump)==null,"Clock jump converted to use");
        c.begin(clock(now,100));check(U.interval(c.pause(new PatientUsage.Clock(now+10000,10100,UUID.randomUUID().toString())))==null,"Restart bridged elapsed clocks");
        c.begin(clock(now,100));check(U.interval(c.pause(clock(now+200000,200100)))==null,"Unobserved long stall counted");
        c.begin(clock(now,100));check(U.interval(c.pause(clock(now-1000,20100)))==null,"Backward wall clock counted");
        check(metrics(Arrays.asList(row(OWNER,"learning",jump)),"","2026-12-11",UTC).getUncertain()==1,"Uncertain evidence hidden");
        var foreign=metrics(Arrays.asList(row(UUID.randomUUID().toString(),"learning",a)),"","2026-12-11",UTC);
        check(foreign.getTotalMs()==null&&foreign.getUncertain()==1,"Another patient's interval leaked");
        rejected(()->U.interval(new JSONObject(a.toString()).put("elapsedEnd",9999999)));
        rejected(()->U.interval(new JSONObject(a.toString()).put("elapsedEnd","20100")));
        rejected(()->U.interval(new JSONObject(a.toString()).put("permissionRevision",0)));
        rejected(()->new PatientUsage.Collector(OWNER,"hidden_uptime",SESSION,1L));
        rejected(()->metrics(Collections.emptyList(),"2026-02-29","2026-12-11",UTC));
        check(metrics(Collections.emptyList(),"2026-12-11","2026-12-10",UTC).getDaysSinceStart()==null,"Future known start invented historical duration");
        // Union oracle at one-second resolution over randomized overlapping foreground records.
        Random random=new Random(8700);long base=at("2026-12-10T12:00:00Z");
        for(int run=0;run<100;run++) {
            boolean[] seconds=new boolean[360];List<RehabDatabase.Record> rows=new ArrayList<>();
            for(int i=0;i<30;i++){int start=random.nextInt(240),length=1+random.nextInt(120);for(int j=start;j<start+length;j++)seconds[j]=true;rows.add(row(OWNER,i%2==0?"learning":"drawing",segment(base+start*1000,length*1000)));}
            long expected=0;for(boolean used:seconds)if(used)expected+=1000;
            var m=metrics(rows,"","2026-12-11",UTC);check(m.getTotalMs()==expected,"Random interval oracle differs");check(m.getByDay().values().stream().mapToLong(Long::longValue).sum()==expected,"Day totals differ from union");
        }
        for(String zone:new String[]{"Europe/Ljubljana","Europe/Kyiv","America/New_York","Pacific/Kiritimati","America/Sao_Paulo"}) {
            var m=metrics(Arrays.asList(row(OWNER,"learning",a,b,d)),"","2026-12-12",TimeZone.getTimeZone(zone));
            check(m.getTotalMs()==50000&&m.getByDay().values().stream().mapToLong(Long::longValue).sum()==50000,"Time zone changed elapsed time");
        }
        // Genuine gap/fold transitions: monotonic duration stays independent of civil hour.
        for(String iso:new String[]{"2026-03-29T00:59:40Z","2026-10-25T00:59:40Z"}) {
            var m=metrics(Arrays.asList(row(OWNER,"learning",segment(at(iso),60000))),"","2026-12-11",TimeZone.getTimeZone("Europe/Ljubljana"));
            check(m.getTotalMs()==60000&&m.getActiveDays()==1,"DST changed measured use");
        }
        // Unknown old results never backfill intervals. All source objects remain untouched.
        var old=new RehabDatabase.Record("legacy",1L,new JSONObject().put("module","learning").put("durationMs",9999999).put("at",now));
        check(metrics(Arrays.asList(old),"","2026-12-11",UTC).getTotalMs()==null,"Legacy result fabricated usage interval");
        String original=a.toString();metrics(Arrays.asList(row(OWNER,"learning",a)),"","2026-12-11",UTC);check(a.toString().equals(original),"Metrics rewrote original clock evidence");
        var startSpec=SettingsCatalog.INSTANCE.getById().get("usage.startedOn");
        check(startSpec.parse("").equals("")&&startSpec.parse("2020-02-29").equals("2020-02-29"),"Optional canonical source date rejected");
        rejected(()->startSpec.parse("2021-02-29"));rejected(()->startSpec.parse("01/02/2020"));
        check(!SettingsCatalog.INSTANCE.getById().get("usage.tracking").getTemplateAllowed()&&!startSpec.getTemplateAllowed(),"Template transfers consent or personal start date");
        for(String language:Arrays.asList("sl","uk")) {
            var summary=PatientUsageReports.INSTANCE.summary(result,language,UTC);
            check(summary.stream().anyMatch(p->p.getFirst().equals("usage.firstActivation")&&p.getSecond().equals(L10n.INSTANCE.text("ui.unknown",language,new kotlin.Pair[0]))),"First observed interval fabricated activation date");
        }
        System.out.println("PASS: "+checks+" explicit usage intervals, monotonic clocks, foreground pauses, overlap oracle, privacy and multilingual summaries");
    }
}
