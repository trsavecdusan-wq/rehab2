import com.rehab2.data.*;
import com.rehab2.patient.UsageStore;
import com.rehab2.rehabilitation.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import javax.crypto.KeyGenerator;
import kotlin.Unit;
import org.json.*;

public class GuideSyncTest {
    static int checks;
    static void independentPractice(){
        var roles=ChoiceOrigin.INSTANCE;
        for(String lang:List.of("sl","uk"))for(int mask=0;mask<8;mask++){
            var db=new RehabDatabase();
            String owner=id();
            db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
            var guide=new PersonalGuide(db,owner);
            var p=guide.permission();
            roles.begin(owner,"patient");
            var sample=new JSONObject().put("kind","memory").put("level",2).put("outcome","COMPLETED")
                .put("attempts",3).put("correct",3).put("errors",0).put("help",0).put("ms",2000);
            for(boolean shared:List.of(true,false))for(int i=0;i<3;i++)
                guide.practice(sample.toString(),lang,shared,p,System.currentTimeMillis(),roles.ticket(owner));
            var keys=List.of("games","practice","daily");
            for(int i=0;i<3;i++)if((mask&(1<<i))==0)
                guide.setAdaptation(keys.get(i),guide.adaptation(keys.get(i)),false,()->true);
            var fresh=new PersonalGuide(db,owner);
            ok(fresh.levels(lang,false).optInt("memory",0)==((mask&1)>0?3:0));
            ok(fresh.levels(lang,true).optInt("memory",0)==((mask&2)>0?3:0));
            ok(fresh.dailyHistory().size()==((mask&5)==5?3:0));
            ok(fresh.dailyHistory().stream().noneMatch(r->r.optBoolean("shared")));
            ok(fresh.events(false).size()==6);
            roles.begin(owner,"assistant");
            ok(fresh.dailyHistory().isEmpty() && fresh.levels(lang,false).length()==0 && fresh.levels(lang,true).length()==0);
            roles.begin(owner,"patient");
            guide.reset();
            ok(fresh.dailyHistory().isEmpty() && fresh.levels(lang,false).length()==0 && fresh.levels(lang,true).length()==0);
        }
    }
    static void adaptationToggles(){
        var db=new RehabDatabase();
        String owner=id(),other=id(),song=id(),source="f".repeat(64);
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var one=new PersonalGuide(db,owner);var two=new PersonalGuide(db,other);
        var origin=ChoiceOrigin.INSTANCE;
        origin.begin(owner,"patient");
        var permission=one.permission();
        one.selectedMusic(song,origin.mediaTap(owner,permission,song));
        one.video(source,"sl",origin.mediaTap(owner,permission,source));
        ok(one.preferenceHistory().size()==2);
        for(String kind:List.of("music","video","daily","learning","games","practice")){
            var ticket=origin.ticket(owner);
            var baseline=one.adaptation(kind);
            int[] gate={0};
            rejects(()->one.setAdaptation(kind,baseline,false,()->++gate[0]==1));
            ok(one.adaptation(kind).equals(baseline));
            one.setAdaptation(kind,baseline,false,()->true);
            var fresh=new PersonalGuide(db,owner);
            ok(!fresh.adaptation(kind).getEnabled() && two.adaptation(kind).getEnabled());
            ok(!origin.accepts(owner,ticket));
            rejects(()->one.setAdaptation(kind,baseline,true,()->true));
            if(kind.equals("music")||kind.equals("video")){
                ok(fresh.preferenceHistory().size()==1 && !fresh.preferenceHistory().get(0).getString("module").equals(kind));
            }
            if(kind.equals("daily"))ok(fresh.dailyHistory().isEmpty());
            fresh.setAdaptation(kind,fresh.adaptation(kind),true,()->true);
            ok(fresh.preferenceHistory().size()==2 && fresh.events(false).size()==2 && fresh.permission().equals(permission));
        }
        rejects(()->one.adaptation("contacts"));
        db.put(other,"state","adapt_v1_learning",0,new JSONObject().put("enabled","true"));
        ok(!two.adaptation("learning").getEnabled() && one.adaptation("learning").getEnabled());
    }
    static String id(){return UUID.randomUUID().toString();}
    static void ok(boolean v){checks++;if(!v)throw new AssertionError("case "+checks);}
    static void rejects(Runnable block){
        try{block.run();}catch(RuntimeException e){checks++;return;}
        throw new AssertionError("unexpected acceptance "+checks);
    }
    static void verifyOfflineHistory(){
        var db=new RehabDatabase();
        String owner=id();
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var entries=new JSONArray();
        for(int i=1;i<=512;i++)entries.put(new JSONObject().put("eventId",id()).put("at",i)
            .put("module","music").put("track",id()).put("outcome","PLAYED"));
        db.put(owner,"state","individual_guide",0,new JSONObject().put("revision",1).put("events",entries));
        var memory=new PersonalGuide(db,owner);
        var p=memory.permission();
        var reports=GuideExchange.INSTANCE;
        // Crash before commit rolls back both the overflow page and the head.
        rejects(()->db.atomic(()->{
            memory.music(id(),true,p,System.currentTimeMillis());
            throw new IllegalStateException("interrupted");
        }));
        ok(db.record(owner,"state","guide_page_1_0")==null && memory.events(false).size()==512);
        for(int i=0;i<129;i++)memory.music(id(),false,p,System.currentTimeMillis());
        var reopened=new PersonalGuide(db,owner);
        ok(reopened.events(false).size()==512 && db.record(owner,"state","guide_page_1_1")!=null);
        var sent=new HashSet<String>();
        reopened.history(p,false).iterator().forEachRemaining(e->sent.add(e.getString("eventId")));
        ok(sent.size()==641 && sent.contains(entries.getJSONObject(0).getString("eventId")));
        var original=entries.getJSONObject(0);
        reopened.mergeChoice(original,p);
        rejects(()->reopened.mergeChoice(new JSONObject(original.toString()).put("track",id()),p));
        ok(reports.report(db,owner,1,6).size()==5 && reports.report(db,owner,0,Long.MAX_VALUE).size()==641);
        var stream=reopened.history(p,true).iterator();
        stream.next();
        reopened.reset();
        ok(!reopened.history(p,false).iterator().hasNext());
        ok(reports.report(db,owner,0,Long.MAX_VALUE).size()==641);
        db.put(owner,"state","usage_settings",1,new JSONObject().put("tracking",false));
        rejects(()->stream.forEachRemaining(v->{}));
        ok(reports.report(db,owner,0,Long.MAX_VALUE).isEmpty());
        db.put(owner,"state","usage_settings",2,new JSONObject().put("tracking",true));
        ok(!reopened.history(reopened.permission(),true).iterator().hasNext());
        System.out.println("Offline guide: 641 unique events, 512 active, 129 archived, replay/reset/revocation checked");
    }
    static void callImageBinding()throws Exception {
        var policy=com.rehab2.calls.CallCatalogImage.INSTANCE;
        String owner=id(),other=id();
        var image=java.nio.file.Files.createTempFile("synthetic-icon-", ".bin");
        try{
            java.nio.file.Files.write(image,new byte[]{1,2,3});
            var file=image.toFile().getCanonicalFile();
            var ref=policy.reference(owner,"water",file);
            ok(ref!=null && policy.resolve(ref,owner,()->owner,key->key.equals("water")?file:null).equals(file));
            ok(policy.reference(owner,null,file)==null);
            ok(policy.resolve(null,owner,()->owner,key->{throw new AssertionError();})==null);
            ok(policy.resolve(ref,other,()->other,key->{throw new AssertionError();})==null);
            ok(policy.resolve(ref,owner,()->other,key->{throw new AssertionError();})==null);
            ok(policy.resolve(ref,owner,()->owner,key->null)==null);
            var active=new String[]{owner};
            ok(policy.resolve(ref,owner,()->active[0],key->{active[0]=other;return file;})==null);
            var moved=new JSONObject(ref.toString()).put("path","/unrelated/private");
            ok(policy.resolve(moved,owner,()->owner,key->file)==null);
            ok(policy.resolve(new JSONObject().put("file",file.getPath()),owner,()->owner,key->file)==null);
            java.nio.file.Files.write(image,new byte[]{1,2,3,4});
            ok(policy.resolve(ref,owner,()->owner,key->file)==null);
        }finally{java.nio.file.Files.deleteIfExists(image);}
    }
    static void jointPractice(){
        var db=new RehabDatabase();
        var owner=id();
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var player=new PersonalGuide(db,owner);
        var roles=ChoiceOrigin.INSTANCE;
        var sample=new JSONObject().put("kind","memory").put("level",2).put("outcome","COMPLETED")
            .put("attempts",3).put("correct",3).put("errors",0).put("help",0).put("ms",2000);
        roles.begin(owner,"patient");
        var token=roles.ticket(owner);
        roles.begin(owner,"assistant");roles.begin(owner,"patient");
        var allowed=player.permission();
        for(int i=0;i<3;i++){
            player.practice(sample.toString(),"uk",true,allowed,System.currentTimeMillis(),token);
            player.practice(new JSONObject(sample.toString()).put("resumed",true).toString(),"uk",false,
                allowed,System.currentTimeMillis(),roles.ticket(owner));
        }
        ok(player.levels("uk",true).length()==0 && player.levels("uk",false).length()==0);
        for(int i=0;i<3;i++)player.practice(sample.toString(),"uk",true,allowed,System.currentTimeMillis(),roles.ticket(owner));
        ok(player.levels("uk",true).getInt("memory")==3);
        ok(!player.levels("uk",false).has("memory")&&!player.levels("sl",true).has("memory"));
        ok(player.preferenceHistory().isEmpty() && player.events(false).size()==9);
        roles.begin(owner,"demo");ok(player.levels("uk",true).length()==0);
        var second=new RehabDatabase();
        second.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var ambient=new JSONArray();
        for(int i=0;i<512;i++)ambient.put(new JSONObject().put("eventId",id()).put("at",1000+i)
             .put("proof",2).put("actor","automatic").put("context","media").put("module","music")
             .put("track",id()).put("outcome","PLAYED"));
        second.put(owner,"state","individual_guide",0,new JSONObject().put("events",ambient).put("revision",1));
        var copy=new PersonalGuide(second,owner);
        var played=player.events(false);
        Collections.reverse(played);
        int stamp=100;
        for(var item:played){
            var record=new JSONObject(item.toString()).put("at",stamp--);
            copy.mergeChoice(record,copy.permission());
            copy.mergeChoice(record,copy.permission());
        }
        roles.begin(owner,"patient");
        copy=new PersonalGuide(second,owner);
        ok(copy.levels("uk",true).getInt("memory")==3);
        ok(!copy.levels("sl",true).has("memory")&&!copy.levels("uk",false).has("memory"));
        ok(copy.preferenceHistory().isEmpty());
        copy.reset();
        ok(copy.levels("uk",true).length()==0);
        var afterReset=new ArrayList<JSONObject>();
        copy.history(copy.permission(),true).iterator().forEachRemaining(afterReset::add);
        ok(afterReset.size()==521);
        roles.end();
    }
    static void callTimeline(){
        var db=new RehabDatabase();
        var owner=id();
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var player=new PersonalGuide(db,owner);
        String device="d".repeat(64), call="e".repeat(48);
        var marks=new com.rehab2.calls.CallTimeline(db,owner,device,false);
        long now=System.currentTimeMillis();
        var sample=new JSONObject().put("kind","lesson").put("level",2).put("outcome","COMPLETED")
            .put("attempts",1).put("correct",1).put("errors",0).put("help",0).put("ms",1000);
        var ref=player.practice(sample.toString(),"uk",true,player.permission(),now);
        ok(ref!=null);
        for(int i=0;i<2;i++){
            marks.append(call,"PRACTICE",ref,now,()->true);
            marks.append(call,"RECONNECT","",now,()->true);
        }
        rejects(()->marks.append(call,"unknown","",now,()->true));
        rejects(()->marks.append(call,"RECONNECT","never-store-this",now,()->true));
        rejects(()->marks.append(call,"SIGNAL_ERROR","",now,()->false));
        var other=new com.rehab2.calls.CallTimeline(db,owner,device,true);
        rejects(()->other.append(call,"PRACTICE",ref,now,()->true));
        ok(other.read(Set.of(call),now).isEmpty());
        ok(new com.rehab2.calls.CallTimeline(db,id(),device,false).read(Set.of(call),now).isEmpty());
        ok(new com.rehab2.calls.CallTimeline(db,owner,"c".repeat(64),false).read(Set.of(call),now).isEmpty());
        ok(marks.read(Set.of("f".repeat(48)),now).isEmpty());
        ok(marks.read(Set.of(call),now).get(call).equals(List.of("web.play.lesson","call.history.event.retry")));
        ok(player.events(false).size()==1);
        player.reset();
        ok(marks.read(Set.of(call),now).get(call).equals(List.of("call.history.event.retry")));
        ok(marks.read(Set.of(call),now+31L*86400000).isEmpty());
    }
    static void directUsage(){
        var cost=DirectSpeechUsage.INSTANCE;
        var db=new RehabDatabase();
        String owner=id(),other=id(),month=cost.month(System.currentTimeMillis());
        var policy=cost.policy(db,owner,month);
        ok(policy.getSpeech()==-1 && policy.getImages()==-1 && cost.parseLimit("  ")==-1);
        for(String bad:List.of("-1","1.5","00","10000000","1e3"))rejects(()->cost.parseLimit(bad));
        ok(cost.reserve(db,owner,8,month,()->true) && cost.current(db,owner)==null);
        cost.edit(db,owner,policy,"1","0",()->true);
        rejects(()->cost.edit(db,owner,policy,"","",()->true));
        ok(!cost.reserve(db,owner,null,month,()->true));
        int[] checks={0};
        rejects(()->cost.reserve(db,owner,5,month,()->++checks[0]==1));
        ok(cost.policy(db,owner,month).getUsedSpeech()==0);
        ok(cost.reserve(db,owner,5,month,()->true) && !cost.reserve(db,owner,5,month,()->true));
        ok(cost.reserve(db,other,null,month,()->true));
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        ok(!cost.reserve(db,owner,3,month,()->true));
        cost.edit(db,owner,cost.policy(db,owner,month),"1","2",()->true);
        ok(!cost.reserve(db,owner,3,month,()->true));
        ok(cost.reserve(db,owner,null,month,()->true));
        ok(cost.current(db,owner).getLong("illustrations")==1);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(3);
        try{
            var results=pool.invokeAll(Collections.nCopies(6,(java.util.concurrent.Callable<Boolean>)
                ()->cost.reserve(db,owner,null,month,()->true)));
            int successes=0;
            for(var result:results)if(result.get())successes++;
            ok(successes==1 && cost.current(db,owner).getLong("illustrations")==2);
        }catch(Exception e){throw new AssertionError(e);}finally{pool.shutdownNow();}
        ok(cost.reserve(db,owner,8,"9999-12",()->true));
        rejects(()->cost.reserve(db,owner,3,month,()->true));
        var speech=cost.add(null,"2026-12",1,14);
        var image=cost.increment(speech,"2026-12",1,null);
        var both=cost.add(image,"2026-12",1,8);
        ok(both.getLong("requests")==2 && both.getLong("characters")==22 && both.getLong("illustrations")==1);
        ok(both.length()==5 && speech.getLong("illustrations")==0);
        ok(cost.increment(both,"2027-01",1,null).getLong("characters")==0);
        ok(cost.increment(both,"2026-12",2,null).getLong("requests")==0);
        var legacy=new JSONObject(speech.toString());
        legacy.remove("illustrations");legacy.put("untrusted","never copy");
        var next=cost.increment(legacy,"2026-12",1,null);
        ok(!next.has("untrusted") && next.getLong("illustrations")==1 && next.getLong("characters")==14);
        rejects(()->cost.add(next.put("requests",Long.MAX_VALUE),"2026-12",1,8));
        rejects(()->cost.increment(null,"2026-00",2,null));
    }
    static void followUp(){
        var q=com.rehab2.calls.CallQuestionIds.INSTANCE;
        var available=Set.of("yes","no","water","juice","tea","coffee","not_this","soup","bread");
        for(String lang:List.of("sl","uk")){
            String next=lang.equals("sl")?"Bi raje kaj drugega?":"А щось інше?";
            var choices=List.of("tea","water","not_this");
            var first=q.offer(choices,lang,100);
            var result=q.contextual(next,available,Map.of(),first,15000);
            ok(result.getLanguage().equals(lang) && result.getIds().equals(List.of("juice","coffee")));
            ok(q.contextual(next,Set.of("juice"),Map.of(),first,101).getIds().equals(List.of("juice")));
            ok(q.contextual(next,available,Map.of(),q.offer(List.of("yes","no","soup"),lang,100),101)
                .getIds().equals(List.of("bread")));
            for(var prior:Arrays.asList(first,null,q.offer(choices,lang.equals("sl")?"uk":"sl",100))){
                for(String text:List.of(next,next+"?",next+" no","Ne želiš kaj drugega?","Болить?","Kaj želiš piti?")){
                    for(long time:new long[]{3,100,101,15101}){
                        if(prior==first && text.equals(next) && time==101)continue;
                        ok(Objects.equals(q.contextual(text,available,Map.of(),prior,time),q.interpret(text,available,Map.of())));
                    }
                }
            }
        }
        ok(q.offer(List.of("tea","bread","not_this"),"sl",10)==null);
        ok(q.offer(List.of("yes","no","pain"),"sl",10)==null);
    }
    static void historyCache(){
        followUp();
        directUsage();
        callTimeline();
        jointPractice();
        var db=new RehabDatabase();
        String owner=id(),other=id(),hash="b".repeat(64),one="a".repeat(48),two="d".repeat(48);
        var cache=new com.rehab2.calls.CallHistoryCache(db,owner,hash,true);
        var missed=new JSONObject().put("id",one).put("contact",other+"_friend").put("caller","patient")
            .put("startedAt",10).put("outcome","missed").put("transcript","synthetic").put("handledHere",true);
        var next=new JSONObject(missed.toString()).put("id",two).put("startedAt",11);
        kotlin.jvm.functions.Function0<JSONObject> none=()->new JSONObject().put("read",new JSONArray()).put("rows",new JSONArray());
        kotlin.jvm.functions.Function0<JSONObject> legacy=()->none.invoke().put("rows",new JSONArray().put(missed));
        var old=cache.load(100,legacy);
        ok(old.getRows().size()==1&&!old.getRows().get(0).has("transcript")&&!old.getRows().get(0).has("handledHere"));
        var received=new JSONArray().put(missed).put(next);
        cache.update(100,received,Set.of(),none,()->true);
        var read=cache.update(100,null,Set.of(one),none,()->true);
        ok(read.getRead().equals(Set.of(one)) && read.getRows().size()==2);
        var reopened=new com.rehab2.calls.CallHistoryCache(db,owner,hash,true);
        ok(reopened.load(101,()->{throw new AssertionError();}).getRead().equals(Set.of(one)));
        ok(new com.rehab2.calls.CallHistoryCache(db,other,hash,true).load(101,none).getRows().isEmpty());
        ok(new com.rehab2.calls.CallHistoryCache(db,owner,"c".repeat(64),true).load(101,none).getRows().isEmpty());
        var tablet=new com.rehab2.calls.CallHistoryCache(db,owner,hash,false);
        ok(tablet.load(101,none).getRows().isEmpty());
        rejects(()->tablet.update(101,received,Set.of(),none,()->true));
        var safe=new JSONObject(missed.toString()).put("contact",owner+"_friend").put("missedMailOwner",false);
        var stored=tablet.update(101,new JSONArray().put(safe),Set.of(),none,()->true);
        ok(!stored.getRows().get(0).getBoolean("missedMailOwner")&&!stored.getRows().get(0).has("transcript"));
        rejects(()->cache.update(101,new JSONArray().put(next).put(next),Set.of(),none,()->true));
        var checks=new java.util.concurrent.atomic.AtomicInteger();
        rejects(()->cache.update(101,new JSONArray(),Set.of(),none,()->checks.incrementAndGet()<3));
        ok(cache.load(101,none).getRows().size()==2);
        ok(cache.load(30*86400000L+11,none).getRows().isEmpty());
        cache.update(102,new JSONArray(),Set.of(),none,()->true);
        ok(cache.load(103,legacy).getRows().isEmpty());
    }
    static void callLedger(){
        historyCache();
        var db=new RehabDatabase();
        String a=id(),b=id(),key="c".repeat(48),second="d".repeat(48);
        var q=new com.rehab2.calls.CallReportLedger(db,a);
        var row=new JSONObject().put("id",key).put("patient",a).put("caller","peer").put("createdAt",1L)
            .put("contact","test-contact").put("result",new JSONObject().put("rows","old"));
        rejects(()->db.atomic(()->{q.begin(row);throw new IllegalStateException();}));
        ok(!q.contains(key)&&q.next(5L,null)==null);
        q.begin(row);
        ok(q.next(5L,key)==null&&!q.read(key).has("result"));
        var other=new com.rehab2.calls.CallReportLedger(db,b);
        rejects(()->other.begin(row));
        ok(other.next(5L,null)==null&&other.read(key)==null);
        rejects(()->q.begin(new JSONObject(row.toString()).put("contact","different")));
        rejects(()->q.begin(new JSONObject(row.toString()).put("id","../bad")));
        q.selection(key,"synthetic","");q.stop(key);q.begin(row);
        var reopened=new com.rehab2.calls.CallReportLedger(db,a);
        ok(reopened.read(key).getBoolean("stopForCall"));
        ok(reopened.read(key).getJSONArray("selections").length()==1);
        q.begin(new JSONObject(row.toString()).put("id",second));
        ok(q.next(100L,key).getString("id").equals(second));
        ok(q.postpone(key,100L)==1);
        ok(q.next(101L,null).getString("id").equals(second));
        q.hold(second);
        ok(q.next(101L,null)==null);
        ok(q.next(604800002L,key).getString("state").equals("manual_review"));
        q.retire(second,true);
        ok(q.next(101L,null)==null);
        ok(q.next(61000L,null).getString("id").equals(key));
        q.queued(key);
        ok(reopened.read(key).getBoolean("mailQueued")&&!reopened.read(key).has("selections"));
        rejects(()->q.selection(key,"late",""));
        rejects(()->db.atomic(()->{q.retire(key,false);throw new IllegalStateException();}));
        ok(reopened.read(key).getBoolean("mailQueued"));
        q.retire(key,false);q.retire(key,false);q.begin(row);
        ok(q.contains(key)&&q.next(70000L,null)==null&&q.read(key)==null);
        ok(db.record(a,"state","call_queue_"+key).getValue().length()==1);
        ok(db.list(a,"sync").isEmpty()&&db.list(b,"state").isEmpty());
        System.out.println("Call ledger: interruption, replay, stop, profile isolation, retry, receipt and expiry checked");
    }
    static void preferenceOrderAfterSync(){
        var left=new RehabDatabase();
        var right=new RehabDatabase();
        String owner=id(),song=id(),other=id(),station="b".repeat(64);
        var a=new PersonalGuide(left,owner);
        var b=new PersonalGuide(right,owner);
        long day=ActivityGuide.INSTANCE.since("day",System.currentTimeMillis());
        for(var db:List.of(left,right)){
            db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
            var demos=new JSONArray();
            for(int i=0;i<512;i++)demos.put(new JSONObject().put("eventId",id()).put("at",day+i)
                .put("actor",i%2==0?"demo":"automatic").put("proof",2).put("context","media")
                .put("module","music").put("track",other).put("outcome","PLAYED"));
            db.put(owner,"state","individual_guide",0,new JSONObject().put("revision",1).put("events",demos));
        }
        var rows=new ArrayList<JSONObject>();
        for(int i=0;i<8;i++){
            var row=new JSONObject().put("eventId",id()).put("at",day-86400000L+i)
                .put("proof",2).put("actor","patient").put("context","media").put("outcome","CHOSEN");
            if(i==7)row.put("context","menu").put("module","choice").put("exercise","objects").put("language","uk");
            else if(i==6)row.put("module","video").put("source",station).put("language","uk");
            else row.put("module","music").put("exercise","music").put("track",song);
            rows.add(row);
        }
        var roles=ChoiceOrigin.INSTANCE;
        roles.begin(owner,"patient");
        for(var event:rows)a.mergeChoice(event,a.permission());
        Collections.reverse(rows);
        for(var event:rows)b.mergeChoice(event,b.permission());
        b.mergeChoice(rows.get(0),b.permission());
        for(var guide:List.of(a,new PersonalGuide(right,owner))){
            var picks=guide.preferenceHistory();
            ok(picks.size()==8 && picks.get(6).getString("source").equals(station));
            ok(guide.recommendations(List.of(other,song),Set.of()).equals(List.of(song)));
            ok(guide.dailyHistory().size()==8);
            ok(guide.events(false).size()==512);
        }
        roles.begin(owner,"demo");
        ok(a.preferenceHistory().isEmpty() && b.preferenceHistory().isEmpty());
        ok(a.recommendations(List.of(song),Set.of(song)).isEmpty());
        ok(b.recommendations(List.of(other),Set.of(other)).isEmpty());
        roles.begin(owner,"patient");
        a.reset();
        var reset=a.resetEvent(a.permission());
        b.mergeReset(reset.getString("eventId"),reset,b.permission(),System.currentTimeMillis());
        for(var event:rows)b.mergeChoice(event,b.permission());
        ok(a.preferenceHistory().isEmpty() && b.preferenceHistory().isEmpty());
        var ids=new HashSet<String>();
        b.history(b.permission(),true).iterator().forEachRemaining(e->ids.add(e.getString("eventId")));
        ok(ids.size()==520);
        roles.end();
    }
    static void answerOrderAfterSync(){
        var left=new RehabDatabase();
        var right=new RehabDatabase();
        String owner=id();
        var drinks=List.of("water","tea","coffee","juice");
        var a=new PersonalGuide(left,owner);
        var b=new PersonalGuide(right,owner);
        var rows=new ArrayList<JSONObject>();
        for(int i=0;i<32;i++)rows.add(new JSONObject().put("eventId",id()).put("at",1+i)
                .put("proof",2).put("actor","patient").put("context","ambient").put("language","uk")
                .put("module","answer").put("exercise",i<8?"water":"tea").put("outcome","CHOSEN"));
        for(var db:List.of(left,right)){
            db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
            var nonChoices=new JSONArray();
            for(int i=0;i<512;i++)nonChoices.put(new JSONObject().put("eventId",id()).put("at",100+i)
                .put("actor",i%2==0?"demo":"assistant").put("proof",2).put("context","media")
                .put("module","music").put("track",id()).put("outcome","PLAYED"));
            db.put(owner,"state","individual_guide",0,new JSONObject().put("revision",1).put("events",nonChoices));
        }
        ChoiceOrigin.INSTANCE.begin(owner,"patient");
        for(var row:rows)a.mergeChoice(row,a.permission());
        Collections.reverse(rows);
        for(var row:rows)b.mergeChoice(row,b.permission());
        b.mergeChoice(rows.get(0),b.permission());
        ok(a.rankAnswers(drinks).equals(b.rankAnswers(drinks)));
        ok(a.rankAnswers(drinks).get(0).equals("tea"));
        ok(a.explanation().equals(b.explanation()));
        ok(a.explanation().get("tea")==108 && !a.explanation().containsKey("water"));
        ok(new PersonalGuide(right,owner).rankAnswers(drinks).get(0).equals("tea"));
        ok(b.events(false).size()==512);
        a.reset();
        var reset=a.resetEvent(a.permission());
        b.mergeReset(reset.getString("eventId"),reset,b.permission(),System.currentTimeMillis());
        for(var row:rows)b.mergeChoice(row,b.permission());
        ok(b.rankAnswers(drinks).equals(drinks)&&b.explanation().isEmpty());
        ok(GuideExchange.INSTANCE.report(right,owner,0,1000).size()==512);
        var all=new HashSet<String>();
        b.history(b.permission(),true).iterator().forEachRemaining(e->all.add(e.getString("eventId")));
        ok(all.size()==544);
        ChoiceOrigin.INSTANCE.end();
        System.out.println("AI19: both delivery orders, 512 non-choices, replay, reload and reset agree");
    }
    static JSONObject page(JSONObject event,long seq){
        var entry=new JSONObject(event.toString()).put("revision",1).put("sequence",seq);
        return new JSONObject().put("next",seq).put("records",new JSONArray().put(entry));
    }
    static void verifyTrainingScope(){
        var db=new RehabDatabase();
        String owner=id();
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var guide=new PersonalGuide(db,owner);
        var p=guide.permission();
        var roles=ChoiceOrigin.INSTANCE;
        roles.begin(owner,"demo");
        var demo=roles.training(owner,p);
        roles.begin(owner,"patient");
        ok(!demo.permits(owner,guide));
        var activity=roles.training(owner,p);
        ok(activity.permits(owner,guide));
        ok(!activity.active(id(),p,0));
        ok(!activity.active(owner,new UsageStore.Permission(false,p.getRevision()),0));
        ok(!activity.active(owner,new UsageStore.Permission(true,p.getRevision()+1),0));
        ok(!activity.active(owner,p,activity.getStarted()));
        roles.begin(owner,"patient");
        ok(!activity.permits(owner,guide));
        guide.choice("games","sl",p,activity.getStarted(),()->activity.permits(owner,guide));
        ok(guide.events(false).isEmpty());
        var fresh=roles.training(owner,p);
        guide.choice("games","sl",p,fresh.getStarted(),()->fresh.permits(owner,guide));
        ok(guide.events(false).size()==1);
        guide.reset();
        ok(!fresh.permits(owner,guide));
        roles.end();
    }
    static byte[] encodeActivity(JSONObject value){
        return value.toString().getBytes(StandardCharsets.UTF_8);
    }
    static void verifyPromptEvidence(){
        int start=checks;
        var collection=LessonCollections.INSTANCE;
        String owner=id();
        var guide=GuideExchange.INSTANCE;
        for(String lang:List.of("uk","sl")){
            String other=lang.equals("uk")?"sl":"uk";
            ok(collection.verifiedVoice(lang,"test",lang,"test",false));
            ok(!collection.verifiedVoice(lang,"test",lang,"test",true));
            ok(!collection.verifiedVoice(lang,"test",other,"test",false));
            ok(!collection.verifiedVoice(lang,"test",lang,"old",false));
            ok(!collection.verifiedVoice(lang,"test",null,null,false));
            ChoiceOrigin.INSTANCE.begin(owner,"patient");
            var source=new RehabDatabase();
            var target=new RehabDatabase();
            for(var db:List.of(source,target))db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
            var permission=new PersonalGuide(source,owner).permission();
            var settings=new JSONObject().put("level",2).put("maximum",3);
            String skill="colors_spoken_image";
            for(int i=1;i<=6;i++){
                String key=id();
                var result=new JSONObject().put("guideRevision",permission.getRevision()).put("module","learning")
                    .put("exercise",skill).put("category","colors").put("language",lang).put("level",2)
                    .put("at",i).put("durationMs",2500).put("outcome","COMPLETED")
                    .put("correct",i<=3?2:0).put("incorrect",0).put("help",0).put("repeats",0).put("pauses",0)
                    .put("actor","patient").put("proof",2).put("context","individual");
                if(i<=3)result.put("promptUnavailable",true);
                else result.put("skipped",2);
                source.put(owner,"result",key,0,result);
                var summary=guide.local(owner,key,result,permission);
                ok(!ChoiceOrigin.INSTANCE.personal(result)&&!ChoiceOrigin.INSTANCE.personal(summary));
                ok(result.getString("actor").equals("patient")&&result.getInt("incorrect")==0);
                guide.receive(target,owner,key,summary,permission);
                guide.receive(target,owner,key,summary,permission);
            }
            for(var db:List.of(source,target)){
                ok(guide.evidence(db,owner).isEmpty());
                ok(guide.proposal(db,owner,skill,lang,settings).level==2);
                ok(guide.report(db,owner,0,10).size()==6);
                ok(guide.report(db,owner,0,10).stream().mapToInt(r->r.getInt("correct")).sum()==6);
            }
            ChoiceOrigin.INSTANCE.end();
        }
        System.out.println("Prompt failures and skipped lessons OK "+(checks-start)+" checks");
    }
    static void verifyActivityBoundary() throws Exception{
        int start=checks;
        var db=new RehabDatabase();
        String patient=id(),session=id(),run=id(),shared=id(),receiver=id();
        db.put(patient,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var permission=new PersonalGuide(db,patient).permission();
        var key=KeyGenerator.getInstance("AES").generateKey();
        var scope=new OutboxScope("source",permission.getRevision(),"scope","inventory");
        var origin=new ProfileJournal(db,patient,shared,2,scope,()->key);
        var target=new ProfileJournal(db,receiver,shared,2,new OutboxScope("dest",9,"scope","other"),()->key);
        var transfer=GuideExchange.INSTANCE;
        var recording=new com.rehab2.patient.PatientUsage.Collector(patient,"learning",session,permission.getRevision());
        recording.begin(new com.rehab2.patient.PatientUsage.Clock(100,100,run));
        var part=recording.pause(new com.rehab2.patient.PatientUsage.Clock(4100,4100,run));
        var message=new JSONObject().put("segment",part).put("activity","learning").put("session",session);
        String event=part.getString("id");
        var input=encodeActivity(message);
        var decoded=transfer.checkedActivity("statistics",event,input,3,null);
        ok(decoded.getJSONObject("segment").getLong("permissionRevision")==permission.getRevision());
        decoded.getJSONObject("segment").put("permissionRevision",9);
        ok(part.getLong("permissionRevision")==permission.getRevision());
        rejects(()->transfer.checkedActivity("statistics",event,input,3,9L));
        rejects(()->transfer.checkedActivity("statistics",id(),input,3,null));
        rejects(()->transfer.checkedActivity("statistics",event,encodeActivity(new JSONObject(message.toString()).put("note","synthetic")),3,null));
        rejects(()->transfer.checkedActivity("statistics",event,encodeActivity(new JSONObject(message.toString()).put("session","device")),3,null));
        for(Object revision:List.of(0,-1,false,1.5,"1",JSONObject.NULL)){
            var invalid=new JSONObject(message.toString());
            String bad=id();
            invalid.getJSONObject("segment").put("id",bad).put("permissionRevision",revision);
            byte[] raw=encodeActivity(invalid);
            rejects(()->transfer.checkedActivity("statistics",bad,raw,3,null));
            origin.enqueue(new ProfileDelta(shared,"statistics",bad,bad,0,false),raw);
            var prior=origin.pending().get(0);
            rejects(()->target.receive(0,page(prior,1),true,(delta,bytes)->{
                transfer.checkedActivity(delta.kind,delta.eventId,bytes,3,null);
                return Unit.INSTANCE;
            }));
            ok(target.cursor()==0);
            var restart=new ProfileJournal(db,patient,shared,2,scope,()->key);
            ok(restart.forDispatch(bad,permission,3)==null && restart.pending().isEmpty() && restart.conflicted());
        }
        origin.enqueue(new ProfileDelta(shared,"statistics",event,event,0,false),input);
        var packet=origin.forDispatch(event,permission,3);
        ok(packet!=null && !packet.toString().contains("permissionRevision"));
        target.receive(0,page(packet,1),true,(delta,bytes)->{
            var value=transfer.checkedActivity(delta.kind,delta.eventId,bytes,3,null);
            ok(value.getJSONObject("segment").getString("id").equals(event));
            return Unit.INSTANCE;
        });
        ok(target.cursor()==1);
        String correction=id();
        var reset=new JSONObject().put("eventId",correction).put("at",2000);
        ok(transfer.checkedActivity("progress",correction,encodeActivity(reset),2,null).length()==2);
        var fix=reset.put("exclude",id()).put("targetAt",1999);
        rejects(()->transfer.checkedActivity("progress",correction,encodeActivity(fix),2,null));
        ok(transfer.checkedActivity("progress",correction,encodeActivity(fix),3,null).length()==4);
        rejects(()->transfer.checkedActivity("progress",correction,encodeActivity(fix.put("targetAt",2001)),3,null));
        String game=id();
        var completed=new JSONObject().put("eventId",game).put("module","games").put("exercise","memory")
                .put("outcome","COMPLETED").put("at",100).put("durationMs",87).put("language","sl")
                .put("level",2).put("correct",2).put("incorrect",0).put("help",0).put("pauses",0);
        ok(transfer.same(completed,transfer.checkedActivity("learning",game,encodeActivity(completed),2,null)));
        rejects(()->transfer.checkedActivity("learning",game,encodeActivity(completed),1,null));
        rejects(()->transfer.checkedActivity("learning",game,encodeActivity(completed.put("description","synthetic")),3,null));
        rejects(()->transfer.checkedActivity("contact",event,input,3,null));
        System.out.println("Activity boundary OK "+(checks-start)+" checks");
    }
    static void verifyUsageReplay(){
        var db=new RehabDatabase();
        String patient=id(),session=id(),run=id();
        db.put(patient,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var store=new UsageStore(db);
        var recording=new com.rehab2.patient.PatientUsage.Collector(patient,"learning",session,1);
        recording.begin(new com.rehab2.patient.PatientUsage.Clock(100,100,run));
        var part=recording.pause(new com.rehab2.patient.PatientUsage.Clock(4100,4100,run));
        ok(store.append(patient,"learning",session,part));
        ok(store.append(patient,"learning",session,new JSONObject(part.toString())));
        rejects(()->store.append(patient,"learning",id(),part));
        rejects(()->store.append(patient,"game",session,part));
        ok(db.list(patient,"observation").size()==1&&db.list(patient,"observation").get(0).getValue().getJSONArray("segments").length()==1);
        db.put(patient,"state","usage_settings",1,new JSONObject().put("tracking",false));
        ok(!store.append(patient,"learning",session,part));
    }
    static void selectiveRestore(){
        int start=checks;
        var db=new RehabDatabase();
        var owner=id();
        var journal=new com.rehab2.aac.DraftJournal(db,owner);
        var original=new JSONObject().put("id","draft_"+id().replace("-","")).put("state","pending")
            .put("labelSl","čaj").put("labelUk","чай").put("image","v1");
        var approved=new JSONObject(original.toString()).put("state","approved");
        var later=new JSONObject(original.toString()).put("image","v2");
        var other=new JSONObject().put("id","draft_"+id().replace("-","")).put("state","pending");
        var rejected=new JSONObject(other.toString()).put("state","rejected");
        var extra=new JSONObject().put("id","draft_"+id().replace("-","")).put("state","pending");
        ok(com.rehab2.aac.DraftJournal.sameReview(original,new JSONObject(original.toString())));
        ok(!com.rehab2.aac.DraftJournal.sameReview(original,later));
        ok(!com.rehab2.aac.DraftJournal.sameReview(other,rejected));
        var reviewed=new JSONObject(rejected.toString()).put("question","Želiš čaj?").put("missing","tea").put("reason","test");
        ok(com.rehab2.aac.DraftJournal.reviewed(reviewed," Z\u030celiš   C\u030cAJ? ","tea","test"));
        ok(!com.rehab2.aac.DraftJournal.reviewed(reviewed,"Ne želiš čaja?","tea","test"));
        ok(!com.rehab2.aac.DraftJournal.reviewed(reviewed,"Želiš čaj?","coffee","test"));
        reviewed.put("question","Хочеш чай?");
        ok(com.rehab2.aac.DraftJournal.reviewed(reviewed,"ХОЧЕШ\u00a0чай?","tea","test"));
        var prior=List.of(original,other);
        var changed=List.of(approved,rejected,extra);
        rejects(()->journal.restored(changed,prior));
        ok(journal.restored(List.of(approved,other,extra),prior).get(0)==original);
        journal.commit(List.of(approved,other),prior,()->true);
        journal.commit(changed,null,()->true);
        var again=new com.rehab2.aac.DraftJournal(db,owner);
        var restored=again.restored(again.read(false),again.read(true));
        ok(restored.size()==3 && restored.get(0).getString("state").equals("pending"));
        ok(restored.get(1).getString("state").equals("rejected") && restored.get(2).getString("id").equals(extra.getString("id")));
        rejects(()->again.restored(List.of(approved,extra),prior));
        rejects(()->again.restored(restored,prior));
        var lease=new java.util.concurrent.atomic.AtomicInteger(2);
        rejects(()->again.commit(restored,null,()->lease.getAndDecrement()>0));
        ok(journal.read(false).get(0).getString("state").equals("approved"));
        journal.commit(restored,null,()->true);
        ok(again.read(false).size()==3 && again.read(false).get(1).getString("state").equals("rejected"));
        System.out.println("Selective draft restore OK "+(checks-start)+" checks");
    }
    static void draftJournal(){
        selectiveRestore();
        var db=new RehabDatabase();
        String owner=id(),other=id();
        var a=new com.rehab2.aac.DraftJournal(db,owner);
        var b=new com.rehab2.aac.DraftJournal(db,other);
        ok(a.read(false)==null && a.read(true)==null);
        var rows=new ArrayList<JSONObject>();
        for(int i=0;i<200;i++)rows.add(new JSONObject()
            .put("id","draft_"+id().replace("-","")).put("state",i%2==0?"pending":"rejected")
            .put("labelSl","čaj "+i).put("labelUk","чай "+i).put("question","ж".repeat(780)));
        var legacy=List.of(rows.get(0));
        a.commit(legacy,null,()->true);
        for(int abort=0;abort<3;abort++){
            var gate=new java.util.concurrent.atomic.AtomicInteger(abort);
            rejects(()->a.commit(rows,legacy,()->gate.getAndDecrement()>0));
            ok(a.read(false).size()==1 && a.read(true)==null);
        }
        var audio=new com.rehab2.aac.CaptureEvidence(owner,"original","audio");
        for(int abort=0;abort<3;abort++){
            var gate=new java.util.concurrent.atomic.AtomicInteger(abort);
            // Discovery is already on again but the original lease is gone.
            rejects(()->a.commit(rows,legacy,()->audio.permits(owner,"original",5,
                gate.getAndDecrement()>0?5:7,true,true,false)));
            ok(a.read(false).size()==1 && a.read(true)==null);
        }
        a.commit(rows,legacy,()->true);
        var again=new com.rehab2.aac.DraftJournal(db,owner);
        ok(again.read(false).size()==200&&again.read(true).size()==1);
        ok(again.read(false).get(199).getString("labelUk").equals("чай 199"));
        ok(again.read(false).get(1).getString("state").equals("rejected"));
        ok(b.read(false)==null&&b.read(true)==null&&db.list(owner,"sync").isEmpty());
        rejects(()->a.commit(List.of(rows.get(0),rows.get(0)),null,()->true));
        rejects(()->a.commit(List.of(new JSONObject().put("id","bad")),null,()->true));
        rejects(()->a.commit(List.of(new JSONObject(rows.get(1).toString()).put("question","x".repeat(200000))),null,()->true));
        ok(a.read(false).size()==200);
        a.commit(again.read(true),null,()->true);
        ok(again.read(false).size()==1);
        a.commit(List.of(),null,()->true);
        ok(again.read(false).isEmpty()&&again.read(true).size()==1);
        a.commit(legacy,null,()->true);
        String page="aac_draft_current_v1_0";
        var record=db.record(owner,"archive",page);
        db.put(owner,"archive",page,record.getRevision(),record.getValue().put("batch",0));
        rejects(()->a.read(false));
        ok(a.read(true).size()==1 && b.read(false)==null);
        rejects(()->new com.rehab2.aac.DraftJournal(db,"other"));
    }
    static void resetWhileShowing(){
        String owner=id(),second=id();
        var db=new RehabDatabase();
        var guide=new PersonalGuide(db,owner);
        var roles=ChoiceOrigin.INSTANCE;
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        roles.begin(owner,"patient");
        long old=roles.ticket(owner);
        var waiting=new ChoiceOrigin.Reply(owner,old,"tea");
        roles.invalidate(second);
        ok(roles.accepts(owner,old));
        guide.reset();
        ok(!roles.accepts(owner,old) && !waiting.completed("completed"));
        long after=roles.ticket(owner);
        String event=id();
        long now=guide.since()+1;
        var reset=new JSONObject().put("eventId",event).put("at",now);
        guide.mergeReset(event,reset,guide.permission(),now);
        ok(!roles.accepts(owner,after));
        long fresh=roles.ticket(owner);
        guide.mergeReset(event,reset,guide.permission(),now);
        ok(roles.accepts(owner,fresh));
        var pending=new ChoiceOrigin.Reply(owner,fresh,"water");
        db.put(owner,"state","usage_settings",1,new JSONObject().put("tracking",false));
        db.put(owner,"state","usage_settings",2,new JSONObject().put("tracking",true));
        ok(!roles.accepts(owner,fresh) && !pending.completed("completed"));
        ok(roles.current(owner).equals("patient"));
        roles.begin(owner,"demo");
        roles.invalidate(owner);
        ok(roles.ticket(owner)==null);
        roles.end();
    }
    static void callSymbolPolicy(){
        var policy=com.rehab2.calls.CallSymbolPolicy.INSTANCE;
        var both=com.rehab2.calls.CallSymbolPolicy.Access.SYMBOLS;
        var speech=com.rehab2.calls.CallSymbolPolicy.Access.SPEECH;
        var none=com.rehab2.calls.CallSymbolPolicy.Access.NONE;
        String owner=id(),other=id(),symbol="person_synthetic";
        String link=owner+"_"+com.rehab2.calls.CallContactStore.INSTANCE.identity(symbol);
        var outgoing=new com.rehab2.calls.CallContactStore.Contact(symbol,"Test","friends",true,false,true,"","","uk");
        var incoming=new com.rehab2.calls.CallContactStore.Contact(symbol,"Test","friends",false,true,false,"","","uk");
        ok(policy.access(owner,owner,link,"patient",List.of(outgoing))==both);
        ok(policy.access(owner,owner,link,"peer",List.of(incoming))==speech);
        ok(policy.access(owner,owner,link,"peer",List.of(outgoing))==none);
        ok(policy.access(owner,owner,link,"patient",List.of(incoming))==none);
        ok(policy.access(owner,owner,link,"patient",List.of())==none);
        ok(policy.access(owner,owner,link,"unknown",List.of(outgoing))==none);
        ok(policy.access(owner,other,link,"patient",List.of(outgoing))==none);
        ok(policy.access(owner,owner,link+"2","patient",List.of(outgoing))==none);
        ok(policy.access(owner,owner,link,"patient",List.of(outgoing,incoming))==none);
        for(var before:List.of(both,speech,none))for(var after:List.of(both,speech,none)){
            ok(policy.permits(7,7,before,after,false)==(before!=none && after!=none));
            ok(policy.permits(7,7,before,after,true)==(before==both && after==both));
            ok(!policy.permits(7,8,before,after,true));
            ok(!policy.permits(7,8,before,after,false));
        }
    }
    static void incomingSurfaces() throws Exception {
        var phone=new com.rehab2.calls.CallPrompts<Object>();
        var tablet=new com.rehab2.calls.CallPrompts<Object>();
        Object notice=new Object(), language=new Object(), next=new Object();
        phone.remember(notice);phone.remember(notice);phone.remember(language);
        tablet.remember(language);
        List<Object> dismissed=new java.util.ArrayList<>();
        phone.clear(win->{dismissed.add(win);phone.remember(next);return Unit.INSTANCE;});
        ok(dismissed.equals(List.of(notice,language)));
        dismissed.clear();
        phone.clear(win->{dismissed.add(win);return Unit.INSTANCE;});
        ok(dismissed.equals(List.of(next)));
        phone.clear(win->{throw new AssertionError("prompt retained");});
        tablet.clear(win->{dismissed.add(win);return Unit.INSTANCE;});
        ok(dismissed.equals(List.of(next,language)));
        var clock=new java.util.concurrent.atomic.AtomicLong(1);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try{
            for(int i=0;i<60;i++){
                var surface=new com.rehab2.calls.IncomingSurface(clock::get);
                var seen=new java.util.concurrent.atomic.AtomicBoolean();
                Object full=new Object(),old=new Object();
                var start=new java.util.concurrent.CountDownLatch(1);
                var poll=pool.submit(()->{start.await();return surface.show("alpha",full,()->{seen.set(false);return Unit.INSTANCE;});});
                var push=pool.submit(()->{start.await();return surface.post("alpha",()->{seen.set(true);return Unit.INSTANCE;});});
                start.countDown();
                ok(poll.get());
                push.get();
                ok(!seen.get() && !surface.eligible("alpha"));
                surface.leave(old);
                ok(!surface.show("alpha",old,()->Unit.INSTANCE));
                surface.stop("alpha",()->{seen.set(false);return Unit.INSTANCE;});
                surface.leave(full);
                ok(!surface.post("alpha",()->{throw new AssertionError("late notification");}));
                ok(surface.eligible("beta"));
                surface.stop("beta",()->Unit.INSTANCE);
                ok(!surface.eligible("alpha")&&!surface.eligible("beta"));
                clock.addAndGet(120000);
                ok(surface.eligible("alpha")&&surface.eligible("beta"));
            }
        }finally{pool.shutdownNow();}
    }

    static void testLocalAnswers(){
        record Icon(String key,boolean active,String picture){}
        var trusted=new Icon("tea",true,"synthetic-private");
        var rows=List.of(new Icon("water",true,"1"),new Icon("coffee",false,"2"),trusted,
                new Icon("coffee",true,"3"),new Icon("water",false,"4"),new Icon("water",true,"5"),
                new Icon("juice",true,"6"),new Icon("juice",true,"7"),new Icon("shop",false,"8"),
                new Icon(" ",true,"empty"),new Icon("home",true,"9"));
        var lookup=com.rehab2.calls.CallQuestionIds.INSTANCE;
        for(int i=0;i<rows.size();i++){
            var items=new ArrayList<>(rows);
            Collections.rotate(items,i);
            var menu=com.rehab2.aac.QuestionChoiceState.uniqueActive(items,Icon::key,Icon::active);
            ok(menu.size()==2 && menu.get("tea")==trusted && menu.containsKey("home"));
            ok(new ArrayList<>(menu.values()).equals(items.stream()
                    .filter(item->item==trusted||item.key().equals("home")).toList()));
            for(String q:List.of("Kaj želiš piti?","Що ти хочеш пити?")){
                ok(lookup.interpret(q,menu.keySet(),Map.of()).getIds().equals(List.of("tea")));
                ok(lookup.options(q,menu.keySet()).equals(List.of("tea")));
            }
        }
        System.out.println("Local catalogue: 11 permutations x 6 identity, order, duplicate and SL/UK checks");
    }
    static void tileBindings(){
        var press=new com.rehab2.aac.AacTilePress();
        var ignore=com.rehab2.aac.AacTilePress.Action.IGNORE;
        Object tile=new String("same"), fresh=new String("same");
        for(int mode=0;mode<7;mode++){
            ok(!press.answer(tile,1,1,1,1,true,true,true,false));
            if(mode!=0)ok(!press.answer(mode==1?fresh:tile,mode==2?7:1,mode==3?2:1,mode==4?Float.NaN:1,1,mode!=5,mode!=6,false,false));
            ok(press.answer(tile,1,1,1,1,true,true,false,true)==(mode==0));
            ok(!press.answer(tile,1,1,1,1,true,true,false,true));
        }
        for (int i=0;i<100;i++){
            press.begin(tile,0,10,20);
            ok(press.finish(fresh,0,10,20,true,1,80)==ignore);
        }
        press.begin(tile,1,10,20);
        ok(press.finish(tile,0,10,20,true,1,80)==ignore);
        press.begin(tile,0,10,20);
        press.cancel();
        ok(press.finish(tile,0,10,20,true,1,80)==ignore);
        press.begin(tile,0,10,20);
        ok(press.finish(tile,0,12,140,false,1,80)==ignore);
        press.begin(tile,0,10,20);
        ok(press.finish(tile,0,12,21,true,3,80)==com.rehab2.aac.AacTilePress.Action.SELECT);
        ok(press.finish(tile,0,12,21,true,3,80)==ignore);
        press.begin(tile,0,200,20);
        ok(press.finish(tile,0,10,20,false,3,80)==com.rehab2.aac.AacTilePress.Action.NEXT);
        press.begin(tile,0,10,20);
        ok(press.finish(tile,0,200,20,false,3,80)==com.rehab2.aac.AacTilePress.Action.PREVIOUS);
        press.begin(tile,0,10,20);
        ok(press.finish(tile,0,Float.NaN,20,true,1,80)==ignore);
    }
    static void projectionAndRanking(){
        var roles=ChoiceOrigin.INSTANCE;
        String subject=id();
        roles.begin(subject,"assistant");
        var helper=roles.activity(subject);
        ok(helper.currentFor(subject)&&!helper.personalized(subject,true,false));
        roles.begin(subject,"patient");
        ok(!helper.currentFor(subject));
        var selection=roles.activity(subject);
        ok(selection.personalized(subject,true,false));
        ok(!selection.personalized(subject,true,true)&&!selection.personalized(subject,false,false));
        ok(!selection.currentFor(id()));
        roles.begin(subject,"demo");roles.begin(subject,"patient");
        ok(!selection.currentFor(subject));
        var pendingBoard=roles.activity(subject);
        roles.invalidate(subject);
        ok(!pendingBoard.personalized(subject,true,false));
        roles.end();
        var record=new JSONObject().put("module","practice").put("exercise","memory").put("shared",true)
            .put("attempts",2).put("proof",2).put("actor","patient").put("context","joint");
        roles.project(record,record);
        ok(!roles.confirmed(record));
        for(var bad:List.of(new JSONObject(record.toString()).put("shared",false),
            new JSONObject(record.toString()).put("context","individual"),
            new JSONObject(record.toString()).put("attempts",0),
            new JSONObject(record.toString()).put("actor","automatic"))){
            rejects(()->roles.project(bad,bad));
        }
        var play=new JSONObject().put("module","music").put("context","media").put("proof",2)
            .put("outcome","PLAYED").put("actor","automatic");
        roles.project(play,play);
        ok(!roles.confirmed(play));
        rejects(()->roles.project(play.put("actor","patient"),play));
        roles.project(play.put("outcome","CHOSEN"),play);
        ok(roles.confirmed(play));
        var events=new ArrayList<JSONObject>();
        var ids=List.of("water","tea","coffee","juice");
        for(int i=0;i<30;i++)events.add(new JSONObject().put("module","answer").put("context","call")
            .put("proof",2).put("actor","patient").put("outcome","CHOSEN")
            .put("eventId",id()).put("exercise",ids.get(i%4)).put("at",1L+i));
        var why=roles.reasons(events,ids,"");
        var latest=events.get(29);
        events.add(new JSONObject(latest.toString()));
        Collections.reverse(events);
        ok(roles.reasons(events,ids,"").equals(why));
        var disputed=new JSONObject(latest.toString()).put("actor","assistant");
        events.add(disputed);
        var clean=events.stream().filter(r->!r.getString("eventId").equals(latest.getString("eventId"))).toList();
        var expected=roles.reasons(clean,ids,"");
        ok(!expected.equals(why) && roles.reasons(events,ids,"").equals(expected));
        Collections.reverse(events);
        ok(roles.reasons(events,ids,"").equals(expected));
        rejects(()->roles.project(disputed,disputed));
        disputed.put("actor","patient").put("context","media");
        rejects(()->roles.project(disputed,disputed));
        disputed.remove("proof");
        rejects(()->roles.project(disputed,disputed));
        roles.project(new JSONObject().put("module","music"),new JSONObject());
    }
    static void correctedPreference() throws Exception{
        var left=new RehabDatabase();var right=new RehabDatabase();
        String owner=id(),other=id();
        for(var db:List.of(left,right))for(String who:List.of(owner,other))
            db.put(who,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var a=new PersonalGuide(left,owner);var b=new PersonalGuide(right,owner);
        var roles=ChoiceOrigin.INSTANCE;
        roles.begin(owner,"patient");
        var p=a.permission();
        var rows=new ArrayList<JSONObject>();
        for(int i=1;i<=3;i++){
            var r=new JSONObject().put("eventId",id()).put("at",i).put("proof",2).put("actor","patient")
                .put("context","ambient").put("language","sl").put("module","answer").put("exercise","tea")
                .put("outcome","CHOSEN").put("previous","water");
            rows.add(r);a.mergeChoice(r,p);
        }
        var drinks=List.of("water","tea","coffee","juice");
        ok(a.rankAnswers(drinks).get(0).equals("tea"));
        String target=rows.get(1).getString("eventId");
        var old=roles.ticket(owner);
        rejects(()->left.atomic(()->{a.exclude(target,p);throw new IllegalStateException("interrupted");}));
        ok(a.exclusions(p).isEmpty() && a.reviewChoices(p).size()==3);
        old=roles.ticket(owner);
        a.exclude(target,p);
        ok(!roles.accepts(owner,old)&&a.reviewChoices(p).size()==2&&a.rankAnswers(drinks).equals(drinks));
        rejects(()->a.exclude(target,p));
        ok(a.events(true).size()==3);
        var sent=new ArrayList<JSONObject>();
        a.history(p,false).iterator().forEachRemaining(sent::add);
        ok(sent.size()==2);
        var e=a.exclusions(p).get(0);
        String eid=e.getString("eventId");
        long now=System.currentTimeMillis();
        rejects(()->b.mergeExclusion(eid,new JSONObject(e.toString()).put("text","forbidden"),p,now));
        rejects(()->b.mergeExclusion(eid,new JSONObject(e.toString()).put("targetAt",0),p,now));
        rejects(()->b.mergeExclusion(eid,new JSONObject(e.toString()).put("exclude",eid),p,now));
        rejects(()->b.mergeExclusion(id(),e,p,now));
        var secret=KeyGenerator.getInstance("AES").generateKey();
        var group=id();
        var source=new ProfileJournal(left,owner,group,3,new OutboxScope("A",1,"catalog","A"),()->secret);
        var dest=new ProfileJournal(right,owner,group,3,new OutboxScope("B",1,"catalog","B"),()->secret);
        // Existing offline ciphertext and the history projection must agree at dispatch.
        var queueDb=new RehabDatabase();
        queueDb.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var localGuide=new PersonalGuide(queueDb,owner);
        var scope=new OutboxScope("A",1,"catalog","A");
        var queued=new ProfileJournal(queueDb,owner,group,3,scope,()->secret);
        for(var r:rows){
            localGuide.mergeChoice(r,p);
            String key=r.getString("eventId");
            queued.enqueue(new ProfileDelta(group,"aiMemory",key,key,0,false),r.toString().getBytes(StandardCharsets.UTF_8));
            ok(queued.forDispatch(key,p)!=null);
        }
        var firstId=rows.get(0).getString("eventId");
        var stale=queued.pending();
        ok(stale.size()==3);
        localGuide.exclude(target,p);
        var restart=new ProfileJournal(queueDb,owner,group,3,scope,()->secret);
        ok(restart.forDispatch(target,p)==null && restart.pending().size()==2 && !restart.conflicted());
        ok(restart.forDispatch(firstId,p)!=null && restart.has(target));
        ok(localGuide.events(true).size()==3);
        localGuide.reset();
        for(var candidate:stale)ok(restart.forDispatch(candidate.getString("eventId"),p)==null);
        ok(restart.pending().isEmpty() && localGuide.events(true).size()==3);
        ok(queueDb.list(owner,"sync").stream().allMatch(rec ->
            rec.getValue().getString("state").equals("withdrawn") && rec.getValue().has("event")));
        queueDb.put(owner,"state","usage_settings",1,new JSONObject().put("tracking",false));
        rejects(()->restart.forDispatch(firstId,p));
        source.enqueue(new ProfileDelta(group,"progress",eid,eid,0,false),e.toString().getBytes(StandardCharsets.UTF_8));
        var pending=source.pending().get(0);
        ok(!pending.toString().contains(target) && !pending.toString().contains("exclude"));
        rejects(()->dest.receive(0,page(pending,2),true,(d,raw)->Unit.INSTANCE));
        rejects(()->dest.receive(0,page(pending,1),true,(d,raw)->{
            b.mergeExclusion(d.eventId,new JSONObject(new String(raw,StandardCharsets.UTF_8)),p,now);
            throw new IllegalStateException("interrupted");
        }));
        ok(b.exclusions(p).isEmpty() && dest.cursor()==0);
        dest.receive(0,page(pending,1),true,(d,raw)->{
            b.mergeExclusion(d.eventId,new JSONObject(new String(raw,StandardCharsets.UTF_8)),p,now);
            dest.rememberRemote(d.eventId);
            return Unit.INSTANCE;
        });
        ok(dest.cursor()==1 && dest.has(eid));
        var after=roles.ticket(owner);
        b.mergeExclusion(eid,e,p,now);
        ok(roles.accepts(owner,after));
        Collections.reverse(rows);
        for(var r:rows)b.mergeChoice(r,p);
        ok(b.rankAnswers(drinks).equals(drinks)&&b.explanation().isEmpty());
        ok(new PersonalGuide(right,owner).reviewChoices(p).size()==2);
        ok(new PersonalGuide(right,other).exclusions(p).isEmpty());
        var pick=new JSONObject().put("eventId",id()).put("at",4).put("proof",2).put("actor","patient")
                .put("context","media").put("track",id()).put("module","music").put("exercise","music").put("outcome","CHOSEN");
        b.mergeChoice(pick,p);
        ok(b.preferenceHistory().size()==1);
        b.exclude(pick.getString("eventId"),p);
        ok(b.preferenceHistory().isEmpty() && b.events(true).size()==4);
        b.reset();
        b.mergeExclusion(eid,e,p,now);
        ok(b.exclusions(p).isEmpty() && b.reviewChoices(p).isEmpty() && b.events(true).size()==4);
        left.put(owner,"state","usage_settings",1,new JSONObject().put("tracking",false));
        rejects(()->a.mergeExclusion(eid,e,p,now));
        rejects(()->a.exclude(rows.get(0).getString("eventId"),p));
        ok(a.reviewChoices(p).isEmpty());
        roles.end();
    }
    static void verifiedStars(){
        int before=checks;
        var db=new RehabDatabase();
        var roles=ChoiceOrigin.INSTANCE;
        var prefs=com.rehab2.music.MusicPreferences.INSTANCE;
        String owner=id(),old=id(),wanted=id(),late=id(),revoked=id();
        var player=new PersonalGuide(db,owner);
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var permission=player.permission();
        long ver=db.put(owner,"state","music_preferences",0,prefs.snapshot(owner,Set.of(old)));
        var manual=new LinkedHashSet<String>();
        manual.add(old);
        for(int i=0;i<100;i++){
            roles.begin(owner,i%2==0?"demo":"assistant");
            String id=id();
            var tap=roles.mediaTap(owner,permission,id);
            ok(tap==null);
            ver=prefs.edit(db,owner,id,true,ver,tap,()->true);
            manual.add(id);
        }
        roles.begin(owner,"patient");
        ok(prefs.favorites(owner,db.record(owner,"state","music_preferences").getValue()).equals(manual));
        ok(player.recommendations(new ArrayList<>(manual),manual).isEmpty());
        var expired=roles.mediaTap(owner,permission,late);
        roles.begin(owner,"patient");
        ver=prefs.edit(db,owner,late,true,ver,expired,()->true);
        manual.add(late);
        ver=prefs.edit(db,owner,wanted,true,ver,roles.mediaTap(owner,permission,wanted),()->true);
        manual.add(wanted);
        ok(player.recommendations(new ArrayList<>(manual),manual).equals(List.of(wanted)));
        var current=db.record(owner,"state","music_preferences");
        rejects(()->prefs.favorites(id(),current.getValue()));
        var count=new java.util.concurrent.atomic.AtomicInteger();
        var tap=roles.mediaTap(owner,permission,revoked);
        rejects(()->prefs.edit(db,owner,revoked,true,current.getRevision(),tap,()->{
            if(count.incrementAndGet()==2)roles.end();
            return true;
        }));
        ok(db.record(owner,"state","music_preferences").getRevision()==current.getRevision());
        roles.begin(owner,"patient");
        ok(player.recommendations(new ArrayList<>(manual),manual).equals(List.of(wanted)));
        player.reset();
        roles.begin(owner,"patient");
        ok(player.recommendations(new ArrayList<>(manual),manual).isEmpty());
        ok(prefs.favorites(owner,db.record(owner,"state","music_preferences").getValue()).equals(manual));
        ver=prefs.edit(db,owner,wanted,false,ver,null,()->true);
        ok(!prefs.favorites(owner,db.record(owner,"state","music_preferences").getValue()).contains(wanted));
        roles.end();
        System.out.println("Verified stars OK "+(checks-before)+" checks");
    }

    static void delayedPractice()throws Exception{
        int before=checks;
        var source=new RehabDatabase();
        String owner=id(),group=id(),other=id();
        var key=KeyGenerator.getInstance("AES").generateKey();
        var ledger=new ProfileJournal(source,owner,group,5,new OutboxScope("A",1,"catalog","A"),()->key);
        var roles=ChoiceOrigin.INSTANCE;
        var exchange=GuideExchange.INSTANCE;
        var rows=new ArrayList<JSONObject>();
        for(int i=1;i<=3;i++){
            String event=id();
            var value=new JSONObject().put("eventId",event).put("module","practice").put("exercise","lesson")
                .put("at",i).put("shared",true).put("language","uk").put("level",2).put("outcome","COMPLETED")
                .put("proof",2).put("actor","patient").put("context","joint").put("attempts",3).put("correct",3)
                .put("errors",0).put("durationMs",1234).put("help",0);
            var wire=exchange.practiceSummary(new JSONObject(value.toString()).put("privateText","not transmitted"));
            ok(exchange.same(value,wire));
            rows.add(wire);
            ledger.enqueue(new ProfileDelta(group,"aiMemory",event,event,0,false),wire.toString().getBytes(StandardCharsets.UTF_8));
        }
        var leaseDb=new RehabDatabase();
        leaseDb.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var listener=new PersonalGuide(leaseDb,owner);
        roles.begin(owner,"patient");
        rejects(()->listener.answer("tea","sl",listener.permission(),System.currentTimeMillis(),"call",
            ()->leaseDb.record(owner,"state","individual_guide")==null));
        ok(listener.events(true).isEmpty() && listener.explanation().isEmpty());
        ok(roles.previous(owner,"call",listener.permission().getRevision(),0).isEmpty());
        roles.end();
        var packets=ledger.pending();
        ok(packets.size()==3);
        for(boolean first:List.of(false,true)){
            var db=new RehabDatabase();
            db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
            var guide=new PersonalGuide(db,owner);
            var p=guide.permission();
            var dest=new ProfileJournal(db,owner,group,5,new OutboxScope("B",1,"catalog","B"),()->key);
            roles.begin(owner,"patient");
            if(first)guide.reset();
            rejects(()->dest.receive(0,page(packets.get(0),1),true,(delta,bytes)->{
                guide.mergeChoice(new JSONObject(new String(bytes,StandardCharsets.UTF_8)),p);
                throw new IllegalStateException("interrupt");
            }));
            ok(dest.cursor()==0 && exchange.report(db,owner,0,10).isEmpty());
            for(int i=0;i<3;i++)dest.receive(i,page(packets.get(i),i+1),true,(delta,bytes)->{
                var row=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
                ok(exchange.same(row,exchange.practiceSummary(row)));
                guide.mergeChoice(row,p);
                dest.rememberRemote(delta.eventId);
                return Unit.INSTANCE;
            });
            if(!first){ok(guide.levels("uk",true).getInt("lesson")==3);guide.reset();}
            var reopened=new PersonalGuide(db,owner);
            for(var row:rows)reopened.mergeChoice(row,p);
            ok(dest.cursor()==3 && dest.pending().isEmpty());
            ok(reopened.levels("uk",true).length()==0 && reopened.preferenceHistory().isEmpty());
            ok(!reopened.history(p,false).iterator().hasNext());
            ok(exchange.report(db,owner,0,10).size()==3 && exchange.report(db,owner,1,2).size()==1);
            ok(exchange.report(db,other,0,10).isEmpty());
            for(String field:List.of("privateText","attempts","shared"))
                rejects(()->reopened.mergeChoice(new JSONObject(rows.get(0).toString()).put("eventId",id()).put(field,"1"),p));
            rejects(()->reopened.mergeChoice(new JSONObject(rows.get(0).toString()).put("correct",2),p));
            db.put(owner,"state","usage_settings",1,new JSONObject().put("tracking",false));
            rejects(()->reopened.mergeChoice(rows.get(0),p));
            ok(exchange.report(db,owner,0,10).isEmpty());
            roles.end();
        }
        System.out.println("Delayed practice OK "+(checks-before)+" checks");
    }

    static void checkedProjection()throws Exception{
        int start=checks;
        var db=new RehabDatabase();
        String owner=id(),group=id(),track=id();
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var guide=new PersonalGuide(db,owner);
        var p=guide.permission();
        var key=KeyGenerator.getInstance("AES").generateKey();
        var scope=new OutboxScope("A",1,"catalog","A");
        var out=new ProfileJournal(db,owner,group,1,scope,()->key);
        var exchange=GuideExchange.INSTANCE;
        var source=new JSONObject().put("eventId",id()).put("at",1234).put("module","music")
            .put("exercise","music").put("outcome","PLAYED").put("track",track)
            .put("actor","automatic").put("context","media").put("proof",2);
        var projected=exchange.choice(new JSONObject(source.toString()).put("localPath","synthetic-extra"));
        ok(exchange.same(projected,source) && !projected.has("localPath"));
        for(Object bad:List.of("synthetic-title","/music/private.mp3","https://invalid.example",123,"0-0-0-0-0",true)){
            var invalid=new JSONObject(source.toString()).put("track",bad);
            rejects(()->exchange.choice(invalid));
        }
        var held=id();out.holdInvalid(held);out.holdInvalid(held);
        ok(out.has(held) && out.conflicted() && out.pending().isEmpty());
        for(int i=0;i<4;i++){
            String event=id();
            var value=new JSONObject(source.toString()).put("eventId",event);
            if(i==0)value.put("track","synthetic-title");
            if(i==1)value.put("unapproved","extra");
            String raw=value.toString()+(i==2?" trailing":"");
            out.enqueue(new ProfileDelta(group,"aiMemory",event,event,0,false),raw.getBytes(StandardCharsets.UTF_8));
            var again=new ProfileJournal(db,owner,group,1,scope,()->key);
            ok((again.forDispatch(event,p)!=null)==(i==3));
            ok(again.has(event) && again.pending().size()==(i==3?1:0));
        }
        ok(out.conflicted() && out.pending().size()==1);
        System.out.println("Strict preference projection OK "+(checks-start)+" checks");
    }
    static void verifiedRefinement(){
        int start=checks;
        var db=new RehabDatabase();
        var owner=id();
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var guide=new PersonalGuide(db,owner);
        var p=guide.permission();
        var role=ChoiceOrigin.INSTANCE;
        role.begin(owner,"patient");
        var actor=Objects.requireNonNull(role.ticket(owner));
        var request=new AnswerPolicy.Session(owner,p.getRevision(),guide.since(),true,true,true,true,"uk","call",actor);
        var ids=List.of("water","tea","coffee","juice");
        var preferred=List.of("tea","water","coffee","juice");
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        var reservations=new java.util.concurrent.atomic.AtomicInteger();
        AnswerPolicy.Tier provider=offered->{
            if(!offered.equals(List.of("water","tea")))throw new AssertionError("excess data");
            calls.incrementAndGet();
            return List.of("tea");
        };
        kotlin.jvm.functions.Function0<Boolean> reserve=()->{reservations.incrementAndGet();return true;};
        java.util.function.Supplier<AnswerPolicy.Refinement> one=()->
            new AnswerPolicy.Refinement(request,ids,()->true,provider,provider,reserve);
        var cold=one.get();
        ok(guide.rankAnswers(ids,"call","uk",cold).equals(ids) && calls.get()==0);
        // Equal confirmed scores, no last-transition tie break across channels.
        for(String id:List.of("water","tea","tea","water"))
            guide.answer(id,"uk",p,System.currentTimeMillis(),"ambient",()->true);
        ok(guide.rankAnswers(ids,"call","uk").equals(ids));
        ok(guide.rankAnswers(ids,"call","uk",cold).equals(ids) && calls.get()==0);
        // Exercise the same optional attachment used by ambient and call offers.
        var tiers=AnswerTierSession.INSTANCE;
        var build=new AnswerTierSession.Build("fixture","a".repeat(64),"b".repeat(64),"c".repeat(64));
        var system=new java.util.concurrent.atomic.AtomicReference<>(build);
        long now=android.os.SystemClock.elapsedRealtime();
        var report=new AnswerTierSession.Measurement(build,"uk","call",20,64,true,true,now+5000);
        var permit=new java.util.concurrent.atomic.AtomicBoolean(true);
        var localScope=new AnswerPolicy.Session(owner,p.getRevision(),guide.since(),true,false,false,false,"uk","call",actor);
        var paid=new java.util.concurrent.atomic.AtomicInteger();
        AnswerPolicy.Tier ready=v->List.of("tea");
        var attachment=new AnswerTierSession.Attachment(request,report,system::get,permit::get,ready,ready,()->paid.incrementAndGet()==1,now+5000);
        ok(!tiers.attach(new AnswerTierSession.Attachment(request,null,system::get,permit::get,ready,null,null,now+5000)));
        ok(!tiers.attach(new AnswerTierSession.Attachment(request,report,system::get,permit::get,null,ready,null,now+5000)));
        ok(tiers.attach(attachment));
        ok(tiers.forQuestion(localScope,ids,()->false)==null);
        ok(guide.rankAnswers(ids,"call","uk",tiers.forQuestion(localScope,ids,()->true)).equals(preferred));
        var stale=tiers.forQuestion(localScope,ids,()->true);
        system.set(new AnswerTierSession.Build("fixture","d".repeat(64),"b".repeat(64),"c".repeat(64)));
        ok(guide.rankAnswers(ids,"call","uk",stale).equals(ids) && !tiers.attached());
        system.set(build);
        ok(tiers.attach(new AnswerTierSession.Attachment(request,report,system::get,permit::get,v->null,ready,
            ()->paid.incrementAndGet()==1,now+5000)));
        ok(guide.rankAnswers(ids,"call","uk",tiers.forQuestion(localScope,ids,()->true)).equals(preferred));
        permit.set(false);
        ok(tiers.forQuestion(localScope,ids,()->true)==null && !tiers.attached() && paid.get()==1);
        permit.set(true);
        var ambient=new AnswerPolicy.Session(owner,p.getRevision(),guide.since(),true,true,true,false,"uk","ambient",actor);
        ok(!tiers.attach(new AnswerTierSession.Attachment(ambient,report,system::get,permit::get,ready,null,null,now+5000)));
        var ambientReport=new AnswerTierSession.Measurement(build,"uk","ambient",20,70,true,true,now+5000);
        ok(tiers.attach(new AnswerTierSession.Attachment(ambient,ambientReport,system::get,permit::get,ready,null,null,now+5000)));
        ok(tiers.forQuestion(localScope,ids,()->true)==null);
        var localAmbient=new AnswerPolicy.Session(owner,p.getRevision(),guide.since(),true,false,false,false,"uk","ambient",actor);
        ok(tiers.attach(attachment));
        ok(tiers.forQuestion(localScope,ids,()->true)!=null && tiers.forQuestion(localAmbient,ids,()->true)!=null);
        var cancelled=tiers.forQuestion(localScope,ids,()->true);
        tiers.clear();
        ok(tiers.attach(attachment));
        ok(guide.rankAnswers(ids,"call","uk",cancelled).equals(ids) && paid.get()==1);
        tiers.clear();
        ok(!tiers.attach(new AnswerTierSession.Attachment(request,report,system::get,()->{
            tiers.clear();return true;
        },ready,null,null,now+5000)));
        ok(!tiers.attached());
        var measured=one.get();
        ok(guide.rankAnswers(ids,"call","uk",measured).equals(preferred) && calls.get()==1 && reservations.get()==0);
        ok(guide.rankAnswers(ids,"call","uk",measured).equals(ids) && calls.get()==1);
        var approved=new AnswerPolicy.Refinement(request,ids,()->true,v->List.of("juice"),provider,reserve);
        ok(guide.rankAnswers(ids,"call","uk",approved).equals(preferred) && calls.get()==2 && reservations.get()==1);
        var over=new AnswerPolicy.Refinement(request,ids,()->true,null,provider,()->false);
        ok(guide.rankAnswers(ids,"call","uk",over).equals(ids));
        var missing=new AnswerPolicy.Refinement(request,ids,()->true,null,provider,null);
        ok(guide.rankAnswers(ids,"call","uk",missing).equals(ids));
        var pending=one.get();pending.cancel();
        ok(guide.rankAnswers(ids,"call","uk",pending).equals(ids));
        ok(guide.rankAnswers(ids,"ambient","uk",one.get()).equals(guide.rankAnswers(ids,"ambient","uk")) && calls.get()==2);
        ok(guide.rankAnswers(ids,"call","sl",one.get()).equals(ids));
        ok(guide.rankAnswers(ids.subList(0,3),"call","uk",one.get()).equals(ids.subList(0,3)));
        var expired=one.get();
        android.os.SystemClock.sleepForTest(501);
        ok(guide.rankAnswers(ids,"call","uk",expired).equals(ids));
        var active=new java.util.concurrent.atomic.AtomicBoolean(true);
        var during=new AnswerPolicy.Refinement(request,ids,active::get,v->{active.set(false);return List.of("tea");},provider,reserve);
        ok(guide.rankAnswers(ids,"call","uk",during).equals(ids) && !active.get());
        ok(calls.get()==2 && reservations.get()==1);
        var changed=one.get();
        role.begin(owner,"patient");
        ok(guide.rankAnswers(ids,"call","uk",changed).equals(ids));
        ok(new PersonalGuide(db,owner).rankAnswers(ids,"call","uk").equals(ids));
        ok(guide.events(false).size()==4);
        var fresh=new AnswerPolicy.Session(owner,p.getRevision(),guide.since(),true,true,true,true,
                "uk","call",role.ticket(owner));
        var clear=new AnswerPolicy.Refinement(fresh,ids,()->true,provider,provider,reserve);
        guide.answer("water","uk",p,System.currentTimeMillis(),"ambient",()->true);
        ok(guide.rankAnswers(ids,"call","uk",clear).equals(ids));
        ok(calls.get()==2 && reservations.get()==1);
        role.end();
        System.out.println("Scoped refinements OK "+(checks-start)+" checks");
    }
    static void verifiedPhotoApproval() {
        int start=checks;
        var patient=id();
        var address="https://synthetic.invalid/icons";
        var token=id();
        var ids=new ArrayList<>(List.of("drink","wash"));
        var photos=List.of(new byte[]{1,2},new byte[]{3,4},new byte[]{5,6});
        var approval=new com.rehab2.patient.PhotoConsent(patient,address,token,ids,photos);
        ids.add("unknown");
        var selected=approval.verified(patient,"drink",address,token,photos);
        for(int i=0;i<photos.size();i++) {
            var bytes=photos.get(i);
            bytes[1]++;
            ok(bytes[1]!=selected.get(i)[1]);
            rejects(()->approval.verified(patient,"wash",address,token,photos));
            bytes[1]--;
        }
        ok(approval.verified(patient,"wash",address,token,photos).size()==3);
        rejects(()->approval.verified(patient,"drink",address,token,List.of(photos.get(2),photos.get(1),photos.get(0))));
        rejects(()->approval.verified(patient,"drink",address,token,photos.subList(1,3)));
        rejects(()->approval.verified(patient,"unknown",address,token,photos));
        rejects(()->approval.verified(id(),"drink",address,token,photos));
        rejects(()->approval.verified(patient,"drink",address+"2",token,photos));
        rejects(()->approval.verified(patient,"drink",address,id(),photos));
        rejects(()->new com.rehab2.patient.PhotoConsent(patient,address,token,ids,List.of()));
        rejects(()->new com.rehab2.patient.PhotoConsent(patient,address,token,ids,List.of(new byte[0])));
        rejects(()->new com.rehab2.patient.PhotoConsent(patient,address,token,ids,List.of(new byte[8*1024*1024+1])));
        rejects(()->new com.rehab2.patient.PhotoConsent(patient,address,token,ids,List.of(new byte[1],new byte[1],new byte[1],new byte[1])));
        rejects(()->new com.rehab2.patient.PhotoConsent(patient,address,token,List.of("wash","wash"),photos));
        approval.revoke();
        rejects(()->approval.verified(patient,"wash",address,token,photos));
        rejects(()->approval.requireActive(patient,"drink",address,token));
        System.out.println("Photo scope OK "+(checks-start)+" checks");
    }
    static void answerPause(){
        int before=checks;
        var db=new RehabDatabase();
        String owner=id(),other=id();
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var guide=new PersonalGuide(db,owner);
        var roles=ChoiceOrigin.INSTANCE;
        roles.begin(owner,"patient");
        var p=guide.permission();
        var ticket=roles.ticket(owner);
        var initial=guide.answerSetting();
        for(int i=0;i<3;i++)guide.answer("tea","sl",p,System.currentTimeMillis());
        var ids=List.of("water","tea","coffee","juice");
        ok(initial.getEnabled() && guide.rankAnswers(ids).get(0).equals("tea"));
        var gate=new java.util.concurrent.atomic.AtomicInteger();
        rejects(()->guide.setAnswerSetting(initial,false,()->gate.incrementAndGet()==1));
        ok(guide.answerSetting().equals(initial));
        guide.setAnswerSetting(initial,false,()->true);
        ok(!roles.accepts(owner,ticket));
        var reopened=new PersonalGuide(db,owner);
        var paused=reopened.answerSetting();
        ok(!paused.getEnabled() && reopened.permission().equals(p));
        ok(new PersonalGuide(db,other).answerSetting().getEnabled());
        ok(reopened.explanation().isEmpty());
        for(int i=0;i<100;i++){
            String channel=i%2==0?"ambient":"call";
            reopened.answer("coffee","uk",p,System.currentTimeMillis(),channel);
            ok(reopened.rankAnswers(ids,channel,"uk").equals(ids));
        }
        ok(reopened.reviewChoices(p).size()==3 && reopened.events(false).size()==3);
        rejects(()->reopened.setAnswerSetting(initial,true,()->true));
        rejects(()->reopened.setAnswerSetting(paused,true,()->false));
        reopened.setAnswerSetting(paused,true,()->true);
        ok(guide.rankAnswers(ids).get(0).equals("tea") && !roles.accepts(owner,ticket));
        rejects(()->guide.setAnswerSetting(initial,false,()->true));
        ok(guide.answerSetting().getEnabled() && guide.events(false).size()==3);
        roles.end();
        System.out.println("Answer pause OK "+(checks-before)+" checks");
    }
    static void reviewedContacts(){
        int start=checks;
        var store=com.rehab2.calls.CallContactStore.INSTANCE;
        String owner=id(),other=id(),symbol="person_synthetic";
        var seen=new com.rehab2.calls.CallContactStore.Contact(symbol,"Example","friends",true,true,true,"","a@example.invalid","sl");
        var fields=ProfileFields.Companion;
        var field=store.identity(symbol);
        var label=new JSONArray(List.of("Revised","family","","","uk")).toString();
        ok(fields.mergeContact(field,label,seen,null)==null);
        ok(fields.mergeContact(field,label,seen,"")==null);
        var incomingOnly=seen.copy(symbol,"Example","friends",false,true,false,"","a@example.invalid","sl");
        ok(fields.mergeContact(field,label,seen,fields.guard(incomingOnly))==null);
        var merged=fields.mergeContact(field,label,incomingOnly,fields.guard(incomingOnly));
        ok(merged.getIncoming() && !merged.getOutgoing() && !merged.getShowSymbols() && merged.getIconId().equals(symbol));
        ok(merged.getName().equals("Revised") && merged.getLanguage().equals("uk"));
        var newRow=fields.mergeContact("other",label,null,null);
        ok(!newRow.getIncoming() && !newRow.getOutgoing());
        ok(store.ordered(List.of(incomingOnly,newRow),incomingOnly,merged).equals(List.of(merged,newRow)));
        rejects(()->store.ordered(List.of(incomingOnly,newRow),seen,merged));
        var rows=new com.rehab2.calls.CallContactStore.ReadResult(List.of(seen),0);
        var empty=new com.rehab2.calls.CallContactStore.ReadResult(List.of(),0);
        ok(store.unchanged(owner,owner,symbol,null,empty));
        ok(store.unchanged(owner,owner,symbol,seen,rows));
        ok(!store.unchanged(owner,other,symbol,seen,rows));
        ok(!store.unchanged(owner,other,symbol,null,empty));
        ok(!store.unchanged(owner,owner,symbol,null,rows));
        ok(!store.unchanged(owner,owner,symbol,seen,empty));
        ok(!store.unchanged(owner,owner,"person_other",seen,rows));
        ok(!store.unchanged(owner,owner,symbol,seen,new com.rehab2.calls.CallContactStore.ReadResult(List.of(seen),1)));
        ok(!store.unchanged(owner,owner,symbol,seen,new com.rehab2.calls.CallContactStore.ReadResult(List.of(seen,seen),0)));
        for(int mask=1;mask<256;mask++){
            var changed=new com.rehab2.calls.CallContactStore.Contact(symbol,(mask&1)==0?"Example":"Changed",
                (mask&2)==0?"friends":"family",(mask&4)==0,(mask&8)==0,(mask&16)==0,
                (mask&32)==0?"":"123",(mask&64)==0?"a@example.invalid":"b@example.invalid",(mask&128)==0?"sl":"uk");
            ok(!store.unchanged(owner,owner,symbol,seen,new com.rehab2.calls.CallContactStore.ReadResult(List.of(changed),0)));
        }
        System.out.println("Reviewed contact bindings OK "+(checks-start)+" checks");
    }

    static void restoredStars()throws Exception{
        int start=checks;
        for(int version:List.of(4,5,6)){
            boolean music=version!=4;
            String owner=id(),other=id(),shared=id(),source="f".repeat(64);
            var key=KeyGenerator.getInstance("AES").generateKey();
            var active=new RehabDatabase();
            active.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
            var permission=new PersonalGuide(active,owner).permission();
            var scope=new OutboxScope("first",permission.getRevision(),"scope","left");
            var out=new ProfileJournal(active,owner,shared,7,scope,()->key);
            var stars=new TvBookmarks(active,owner,shared,7,music);
            var mark=stars.read(source);
            for(int i=0;i<30;i++)mark=stars.edit(source,mark,!mark.getStarred(),out,()->true);
            var initial=out.pending().stream().map(row->row.getString("eventId")).toList();
            var records=active.list(owner,"sync");
            Collections.reverse(records);
            var restored=new RehabDatabase();
            restored.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
            for(var record:records)restored.put(owner,"sync",record.getId(),0,record.getValue());
            var queue=new ProfileJournal(restored,owner,shared,7,scope,()->key);
            ok(queue.pending().get(0).getString("eventId").equals(initial.get(29)));
            ok(queue.forDispatch(initial.get(29),permission,version)==null && !queue.conflicted());
            var target=new RehabDatabase();
            var receive=new ProfileJournal(target,other,shared,7,new OutboxScope("second",1,"scope","right"),()->key);
            var synced=new TvBookmarks(target,other,shared,7,music);
            int i=0;
            for(int size:List.of(24,6)){
                var window=queue.dispatchBatch();
                ok(window.size()==size);
                for(var candidate:window){
                    String event=candidate.getString("eventId");
                    ok(event.equals(initial.get(i)));
                    var row=queue.forDispatch(event,permission,version);
                    receive.receive(i,page(row,i+1),true,(delta,bytes)->{
                        synced.apply(delta.id,GuideExchange.INSTANCE.checkedActivity(delta.kind,delta.id,bytes,version,null));
                        receive.rememberRemote(delta.eventId);
                        return Unit.INSTANCE;
                    });
                    queue.finish(event,1L);
                    ok(synced.read(source).getStarred()==(i%2==0));
                    i++;
                }
            }
            ok(synced.read(source).equals(mark) && receive.cursor()==30 && queue.dispatchBatch().isEmpty());
            out.finish(initial.get(0),null);
            ok(out.forDispatch(initial.get(1),permission,version)==null && out.conflicted());
            ok(out.pending().size()==28);
        }
        System.out.println("Reordered offline bookmark queue OK "+(checks-start)+" checks");
    }

    static void musicBookmarks()throws Exception{
        int start=checks;
        var prefs=com.rehab2.music.MusicPreferences.INSTANCE;
        byte[] music=new byte[65539];new Random(321).nextBytes(music);
        String source=prefs.fingerprint(new java.io.ByteArrayInputStream(music),music.length,()->true);
        ok(source.matches("[0-9a-f]{64}"));
        ok(source.equals(prefs.fingerprint(new java.io.ByteArrayInputStream(music.clone()),music.length,()->true)));
        byte[] changed=music.clone();changed[changed.length-1]^=1;
        ok(!source.equals(prefs.fingerprint(new java.io.ByteArrayInputStream(changed),changed.length,()->true)));
        for(long n:new long[]{-1,0,music.length-1,music.length+1,128L*1024*1024+1})
            rejects(()->prefs.fingerprint(new java.io.ByteArrayInputStream(music),n,()->true));
        var blocks=new java.util.concurrent.atomic.AtomicInteger();
        rejects(()->prefs.fingerprint(new java.io.ByteArrayInputStream(music),music.length,()->blocks.incrementAndGet()<2));
        ok(blocks.get()==2);
        for(boolean tv:List.of(true,false))for(boolean audio:List.of(true,false)){
            int v=TvBookmarks.Companion.scope(tv,audio);
            ok(v==(tv?(audio?6:4):(audio?5:3)));
            ok(TvBookmarks.Companion.permitted(v,false)==tv && TvBookmarks.Companion.permitted(v,true)==audio);
        }
        String shared=id(),a=id(),b=id(),firstId=id(),secondId=id();
        var left=new RehabDatabase();var right=new RehabDatabase();
        for(String owner:List.of(a,b)){
            (owner.equals(a)?left:right).put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        }
        right.put(b,"state","music_preferences",0,prefs.snapshot(b,Set.of(secondId)));
        var pa=new PersonalGuide(left,a).permission();var pb=new PersonalGuide(right,b).permission();
        var key=KeyGenerator.getInstance("AES").generateKey();
        var la=new OutboxScope("first",pa.getRevision(),"scope","left");
        var lb=new OutboxScope("second",pb.getRevision(),"scope","right");
        var out=new ProfileJournal(left,a,shared,7,la,()->key);
        var in=new ProfileJournal(right,b,shared,7,lb,()->key);
        var first=new TvBookmarks(left,a,shared,7,true);
        var second=new TvBookmarks(right,b,shared,7,true);
        var tv=new TvBookmarks(right,b,shared,7);
        var initial=first.read(source);
        var added=first.edit(source,initial,true,out,()->true);
        var id=out.pending().get(0).getString("eventId");
        var sent=out.forDispatch(id,pa,5);
        ok(!sent.toString().contains(source) && !sent.has("media"));
        var transfer=GuideExchange.INSTANCE;
        for(int v:new int[]{1,2,3,4,7}){
            rejects(()->in.receive(0,page(sent,1),true,(delta,bytes)->{
                transfer.checkedActivity(delta.kind,delta.eventId,bytes,v,null);return Unit.INSTANCE;
            }));
            ok(in.cursor()==0 && second.read(source).equals(initial));
        }
        in.receive(0,page(sent,1),true,(delta,bytes)->{
            var payload=transfer.checkedActivity(delta.kind,delta.id,bytes,5,null);
            ok(payload.length()==5 && payload.get("media").equals("music") && !payload.toString().contains(firstId));
            rejects(()->tv.apply(delta.id,payload));
            rejects(()->transfer.checkedActivity(delta.kind,delta.id,encodeActivity(new JSONObject(payload.toString()).put("path","dummy")),6,null));
            rejects(()->transfer.checkedActivity(delta.kind,delta.id,encodeActivity(new JSONObject(payload.toString()).put("media","TV")),6,null));
            second.apply(delta.id,payload);
            in.rememberRemote(delta.eventId);
            return Unit.INSTANCE;
        });
        var restarted=new TvBookmarks(right,b,shared,7,true);
        ok(restarted.read(source).equals(added) && tv.read(source).equals(initial));
        ok(new TvBookmarks(right,b,shared,8,true).read(source).equals(initial));
        ok(new TvBookmarks(right,a,shared,7,true).read(source).equals(initial));
        var removed=restarted.edit(source,added,false,in,()->true);
        var undo=in.forDispatch(in.pending().get(0).getString("eventId"),pb,5);
        out.receive(0,page(undo,1),true,(delta,bytes)->{
            first.apply(delta.id,transfer.checkedActivity(delta.kind,delta.id,bytes,5,null));return Unit.INSTANCE;
        });
        ok(!removed.getStarred() && first.read(source).equals(removed));
        in.receive(1,page(sent,2),true,(delta,bytes)->{
            restarted.apply(delta.id,transfer.checkedActivity(delta.kind,delta.id,bytes,5,null));return Unit.INSTANCE;
        });
        ok(restarted.read(source).equals(removed));
        ok(prefs.favorites(b,right.record(b,"state","music_preferences").getValue()).equals(Set.of(secondId)));
        ok(new PersonalGuide(left,a).events(false).isEmpty() && new PersonalGuide(right,b).events(false).isEmpty());
        String concurrent=id();
        var vote=new JSONObject().put("eventId",concurrent).put("source",source).put("star",true).put("parents",new JSONArray());
        rejects(()->transfer.checkedActivity("favorite",concurrent,encodeActivity(vote),5,null));
        tv.apply(concurrent,transfer.checkedActivity("favorite",concurrent,encodeActivity(vote),6,null));
        restarted.apply(concurrent,transfer.checkedActivity("favorite",concurrent,encodeActivity(vote.put("media","music")),6,null));
        ok(restarted.conflicts()==1 && tv.conflicts()==0 && tv.read(source).getStarred());
        ok(restarted.edit(source,restarted.read(source),false,in,()->true).equals(restarted.read(source)));
        ok(restarted.conflicts()==0 && tv.read(source).getStarred());
        System.out.println("Music bookmark transactions OK "+(checks-start)+" checks");
    }
    static void tvBookmarks()throws Exception{
        int start=checks;
        String shared=id(),a=id(),b=id(),source="1".repeat(64),other="2".repeat(64);
        var left=new RehabDatabase();var right=new RehabDatabase();
        for(String owner:List.of(a,b)){
            (owner.equals(a)?left:right).put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        }
        var pa=new PersonalGuide(left,a).permission();var pb=new PersonalGuide(right,b).permission();
        var key=KeyGenerator.getInstance("AES").generateKey();
        var la=new OutboxScope("first",pa.getRevision(),"scope","left");
        var lb=new OutboxScope("second",pb.getRevision(),"scope","right");
        var out=new ProfileJournal(left,a,shared,7,la,()->key);
        var in=new ProfileJournal(right,b,shared,7,lb,()->key);
        var first=new TvBookmarks(left,a,shared,7);
        var second=new TvBookmarks(right,b,shared,7);
        var initial=first.read(source);
        var gate=new java.util.concurrent.atomic.AtomicInteger();
        rejects(()->first.edit(source,initial,true,out,()->gate.incrementAndGet()==1));
        ok(first.read(source).equals(initial) && out.pending().isEmpty());
        var add=first.edit(source,initial,true,out,()->true);
        rejects(()->first.edit(source,initial,true,out,()->true));
        ok(add.getStarred()&&!initial.getStarred()&&!add.getConflict());
        var event=out.pending().get(0);
        String added=event.getString("eventId");
        var sent=out.forDispatch(added,pa,4);
        ok(!sent.toString().contains(source) && !sent.has("parents") && !sent.has("star"));
        var transfer=GuideExchange.INSTANCE;
        var recv=new ProfileJournal(right,b,shared,7,lb,()->key);
        var check=new TvBookmarks(right,b,shared,7);
        rejects(()->recv.receive(0,page(sent,1),true,(delta,bytes)->{
            transfer.checkedActivity(delta.kind,delta.eventId,bytes,3,null);return Unit.INSTANCE;
        }));
        ok(in.cursor()==0 && check.read(source).equals(initial));
        rejects(()->recv.receive(0,page(sent,1),true,(delta,bytes)->{
            var value=transfer.checkedActivity(delta.kind,delta.id,bytes,4,null);
            check.apply(delta.id,value);
            throw new IllegalStateException("before cursor");
        }));
        ok(in.cursor()==0 && check.read(source).equals(initial));
        kotlin.jvm.functions.Function2<ProfileDelta,byte[],Unit> read=(delta,bytes)->{
            check.apply(delta.id,transfer.checkedActivity(delta.kind,delta.id,bytes,4,null));
            in.rememberRemote(delta.eventId);
            return Unit.INSTANCE;
        };
        in.receive(0,page(sent,1),true,read);
        ok(second.read(source).equals(add) && second.read(other).equals(initial));
        in.receive(1,page(sent,2),true,read);
        ok(second.read(source).equals(add) && in.cursor()==2);
        ok(new TvBookmarks(right,a,shared,7).read(source).equals(initial));
        ok(new TvBookmarks(right,b,id(),7).read(source).equals(initial));
        ok(new TvBookmarks(right,b,shared,8).read(source).equals(initial));
        out.finish(added,1L);
        var remove=second.edit(source,add,false,in,()->true);
        var removed=in.pending().get(0).getString("eventId");
        var unstar=in.forDispatch(removed,pb,4);
        out.receive(0,page(unstar,1),true,(delta,bytes)->{
            first.apply(delta.id,transfer.checkedActivity(delta.kind,delta.id,bytes,4,null));return Unit.INSTANCE;
        });
        ok(!first.read(source).getStarred() && first.read(source).equals(remove));
        in.receive(2,page(sent,3),true,read);
        ok(!second.read(source).getStarred());
        ok(new PersonalGuide(left,a).events(false).isEmpty() && new PersonalGuide(right,b).events(false).isEmpty());
        String concurrent=id();
        var independent=new JSONObject().put("eventId",concurrent).put("source",source).put("star",true).put("parents",new JSONArray());
        ok(second.conflicts()==0);
        rejects(()->right.atomic(()->{
            check.apply(concurrent,independent);
            if(check.conflicts()!=1)throw new AssertionError();
            throw new IllegalStateException("before commit");
        }));
        ok(check.conflicts()==0 && check.read(source).equals(remove));
        check.apply(concurrent,independent);
        ok(new TvBookmarks(right,b,shared,7).conflicts()==1);
        ok(new TvBookmarks(right,b,shared,8).conflicts()==0 && first.conflicts()==0);
        ok(check.read(source).getConflict() && !check.read(source).getStarred());
        rejects(()->check.apply(concurrent,new JSONObject(independent.toString()).put("star",false)));
        rejects(()->check.edit(source,remove,true,in,()->true));
        var resolved=check.edit(source,check.read(source),false,in,()->true);
        ok(!resolved.getStarred()&&!resolved.getConflict());
        ok(new TvBookmarks(right,b,shared,7).conflicts()==0);
        check.apply(concurrent,independent);
        ok(check.read(source).equals(resolved));
        for(var bad:List.of(new JSONObject(independent.toString()).put("url","synthetic"),
                new JSONObject(independent.toString()).put("source","synthetic"),
                new JSONObject(independent.toString()).put("star","true"),
                new JSONObject(independent.toString()).put("parents",new JSONArray().put(concurrent)),
                new JSONObject(independent.toString()).put("parents",new JSONArray().put(added).put(added)))){
            rejects(()->transfer.checkedActivity("favorite",concurrent,encodeActivity(bad),4,null));
        }
        var orphan=id();
        rejects(()->check.apply(orphan,new JSONObject(independent.toString()).put("eventId",orphan)
            .put("parents",new JSONArray().put(id()))));
        ok(check.read(source).equals(resolved));
        System.out.println("TV bookmark transactions OK "+(checks-start)+" checks");
    }
    static void verifiedGameHelp(){
        int start=checks;
        var guide=GuideExchange.INSTANCE;
        String owner=id(),other=id(),photo=id(),print="9".repeat(64);
        var roles=ChoiceOrigin.INSTANCE;
        roles.begin(owner,"patient");
        for(String lang:List.of("sl","uk")){
            for(String kind:List.of("garden","sorting","butterfly","bubbles","memory","blocks","memories","coffee","puzzle")){
                var attempts=new ArrayList<JSONObject>();
                for(int n=0;n<4;n++){
                    String uid=id();
                    var value=new JSONObject().put("eventId",uid).put("at",n+10).put("level",3)
                        .put("module","games").put("exercise",kind).put("outcome","COMPLETED")
                        .put("language",lang).put("proof",2).put("actor","patient").put("context","individual")
                        .put("help",n==0?0:1).put("pauses",0).put("correct",kind.equals("blocks")?0:3)
                        .put("incorrect",0).put("durationMs",2500);
                    if(kind.equals("puzzle")){
                        var game=new PhotoPuzzle(3,photo,print,n);
                        for(int i=0;i<game.getSize();i++){game.select(i);game.place(i);}
                        value.put("game",game.snapshot()).put("patient",owner).put("session",uid)
                            .put("sequence",1).put("generation",1);
                    }
                    attempts.add(value);
                }
                boolean voluntary=kind.equals("memories")||kind.equals("coffee");
                int expected=voluntary?3:2;
                ok(guide.withSupport(attempts,owner,kind,lang,3,3,photo,print)==expected);
                Collections.reverse(attempts);
                ok(guide.withSupport(attempts,owner,kind,lang,3,3,photo,print)==expected);
                ok(guide.withSupport(attempts,other,kind,lang,3,3,photo,print)==3);
                ok(guide.withSupport(attempts,owner,kind,lang.equals("sl")?"uk":"sl",3,3,photo,print)==3);
                ok(guide.withSupport(Collections.nCopies(4,attempts.get(0)),owner,kind,lang,3,3,photo,print)==3);
                if(kind.equals("puzzle")){
                    ok(guide.withSupport(attempts,owner,kind,lang,3,3,photo,"8".repeat(64))==3);
                    ok(guide.withSupport(attempts,owner,kind,lang,3,3,id(),print)==3);
                    ok(guide.withSupport(attempts,owner,kind,lang,3,3,null,null)==3);
                    ok(GameRecord.INSTANCE.puzzleProposal(attempts,owner,lang,3,photo,print)==3);
                }
                var late=new JSONObject(attempts.get(0).toString()).put("actor","assistant");
                attempts.add(late);
                ok(guide.withSupport(attempts,owner,kind,lang,3,3,photo,print)==3);
                attempts.remove(late);
                attempts.get(0).put("outcome","STOPPED");
                ok(guide.withSupport(attempts,owner,kind,lang,3,3,photo,print)==3);
                attempts.get(0).put("outcome","COMPLETED").put("help","1");
                ok(guide.withSupport(attempts,owner,kind,lang,3,3,photo,print)==3);
                attempts.forEach(row->row.put("help",0));
                if(kind.equals("puzzle")){
                    ok(GameRecord.INSTANCE.puzzleProposal(attempts,owner,lang,3,photo,print)==4);
                    ok(GameRecord.INSTANCE.puzzleProposal(attempts,owner,lang,3,photo,"8".repeat(64))==3);
                }else if(!voluntary&&!kind.equals("blocks")){
                    ok(guide.gameLevel(attempts,owner,kind,lang,3)==4);
                    var disputed=new ArrayList<>(attempts.subList(0,3));
                    disputed.add(late);
                    ok(guide.gameLevel(disputed,owner,kind,lang,3)==3);
                }
            }
        }
        roles.end();
        System.out.println("Game assistance and photo identity OK "+(checks-start)+" checks");
    }
    static void activeCommunication(){
        var db=new RehabDatabase();
        var api=com.rehab2.patient.CommunicationClock.Companion;
        String owner=id(),other=id(),run=id();
        var off=api.approval(db,owner);
        rejects(()->api.set(db,owner,off,true,()->true));
        db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var pending=api.approval(db,owner);
        ok(!pending.getEnabled());
        api.set(db,owner,pending,true,()->true);
        rejects(()->api.set(db,owner,pending,true,()->true));
        var on=api.approval(db,owner);
        ok(on.getEnabled() && !api.approval(db,other).getEnabled());
        var clock=new com.rehab2.patient.CommunicationClock(owner,on);
        var begin=new com.rehab2.patient.PatientUsage.Clock(10000L,1000L,run);
        var end=new com.rehab2.patient.PatientUsage.Clock(11000L,2000L,run);
        clock.start(begin);ok(clock.stop(end)==null);
        clock.select(900);clock.automatic();clock.start(begin);ok(clock.stop(end)==null);
        clock.select(900);clock.start(begin);clock.start(begin);
        var spoken=clock.stop(end);
        ok(spoken!=null && clock.stop(end)==null && clock.gesture(end,0)==null);
        var touched=clock.gesture(end,1500L);
        ok(touched!=null && touched.getSegment().length()==9);
        clock.persist(db,spoken,()->true);clock.persist(db,touched,()->true);clock.persist(db,touched,()->true);
        var intervals=new PersonalGuide(db,owner).intervals(1L,50000L).get("communication");
        ok(intervals.size()==2 && com.rehab2.patient.PatientDates.INSTANCE.union(intervals)==1500L);
        var extra=clock.gesture(end,120);
        rejects(()->clock.persist(db,extra,()->false));
        api.set(db,owner,on,false,()->true);
        rejects(()->clock.persist(db,extra,()->true));
        api.set(db,owner,api.approval(db,owner),true,()->true);
        rejects(()->clock.persist(db,extra,()->true));
        db.put(owner,"state","usage_settings",1,new JSONObject().put("tracking",false));
        db.put(owner,"state","usage_settings",2,new JSONObject().put("tracking",true));
        ok(!api.approval(db,owner).getEnabled());
        ok(new PersonalGuide(db,owner).intervals(1L,50000L).isEmpty());
    }
    public static void main(String[] args)throws Exception{
        LoadLanguagePacks.initialize(java.nio.file.Path.of("app/src/main/assets/localization"));
        InvitationRoundTrip.run();
        WorkspaceContractTest.run();
        AacCatalogueTest.run();
        AacTransferReviewTest.run();
        IconReferenceTest.run();
        ImageCopyTest.run();
        CaptureVisibilityTest.run();
        WakePlanTest.run();
        DiagnosticSnapshotTest.run();
        AdminWindowTest.run();
        AacReturnTest.run();
        activeCommunication();
        adaptationToggles();
        independentPractice();
        ProfileFieldsTest.run();
        for(String suffix:List.of("1","2","3")){
            String url="https://365.rtvslo.si/vzivo/tvs"+suffix;
            var first=new com.rehab2.video.VideoAttempt(url);
            ok(first.permits(url+"/") && first.permits(url+"#here"));
            for(String changed:List.of(url+"?payment",url+"//",url+"/subscribe",url.replace("365.","other."),url.replace("https","http"),"intent://example.invalid"))
                ok(!first.permits(changed));
            ok(!first.finish(url,false) && first.finish(url+"/",true) && !first.finish(url,true));
            var failed=new com.rehab2.video.VideoAttempt(url);
            failed.fail();ok(!failed.finish(url,true));
            var next=new com.rehab2.video.VideoAttempt(url);
            next.close();ok(!next.permits(url) && !next.finish(url,true));
        }
        ok(!new com.rehab2.video.VideoAttempt("https://example.invalid/a").permits("https://example.invalid/a/"));
        OriginEntryPoints.audit();
        verifiedGameHelp();
        tvBookmarks();
        musicBookmarks();
        restoredStars();
        reviewedContacts();
        answerPause();
        verifiedPhotoApproval();
        checkedProjection();
        verifiedRefinement();
        delayedPractice();
        verifiedStars();
        correctedPreference();
        projectionAndRanking();
        incomingSurfaces();
        tileBindings();
        callSymbolPolicy();
        resetWhileShowing();
        draftJournal();
        verifyUsageReplay();
        verifyActivityBoundary();
        verifyPromptEvidence();
        var visual=new com.rehab2.aac.CaptureEvidence("patient","session","camera");
        ok(visual.matches("patient","session")&&!visual.matches("other","session")&&!visual.matches("patient","new"));
        for(String code:List.of("smile","head_up_down","head_left_right","gaze_away","head_turn","expression_change")){
            ok(visual.event().equals("ai_visible")&&visual.description(code).equals(code)&&visual.transcript(code).isEmpty());
        }
        for(String value:List.of("yes","no","tak","так","NE","Kaj želiš piti?","review_confirmed","tap","")){
            ok(visual.transcript(value).isEmpty()&&visual.description(value).equals("noObservation"));
        }
        rejects(()->new com.rehab2.aac.CaptureEvidence("patient","session","tap"));
        var audioOnly=new com.rehab2.aac.CaptureEvidence("patient","session","audio");
        for(var sample:List.of(visual,audioOnly)){
            boolean isMic=sample==audioOnly;
            ok(sample.permits("patient","session",31,31,true,isMic,!isMic));
            ok(!sample.permits("patient","session",31,31,true,!isMic,isMic));
            ok(!sample.permits("patient","session",31,31,false,true,true));
            ok(!sample.permits("patient","later",31,31,true,true,true));
            ok(!sample.permits("other","session",31,31,true,true,true));
            ok(!sample.permits("patient","session",31,32,true,true,true));
        }
        ok(audioOnly.transcript("Чай?").equals("Чай?")&&audioOnly.event().equals("ai_transcript"));
        var paths=new com.rehab2.aac.ReviewRoutes(List.of("missing","need","no","drinks"),Map.of(
            "need",List.of("next","invisible"),"no",List.of("notViaNo"),
            "next",List.of("need","water","juice"),"drinks",List.of("water"),"notViaNo",List.of(),
            "water",List.of(),"juice",List.of(),"inactiveChild",List.of()));
        ok(paths.path("water").equals(List.of("drinks","water")));
        ok(paths.path("juice").equals(List.of("need","next","juice")));
        for(String id:List.of("missing","invisible","notViaNo","inactiveChild"))ok(paths.path(id)==null);
        ok(com.rehab2.aac.ReviewRoutes.ids("tea, water, tea").equals(List.of("tea","water")));
        ok(com.rehab2.aac.ReviewRoutes.ids("a question?").isEmpty());
        ok(com.rehab2.aac.ReviewRoutes.ids("x,".repeat(16)+"x").isEmpty());
        verifyTrainingScope();
        callImageBinding();
        var review=com.rehab2.calls.ReviewPermission.INSTANCE;
        for(String name:List.of("call-final-a","call-a-7")){
            ok(review.maySend(name,"initial","initial"));
            ok(!review.maySend(name,"initial",""));
            ok(!review.maySend(name,"initial","new-permission"));
            ok(!review.maySend(name,null,"initial"));
            ok(!review.maySend(name,"",""));
            ok(review.maySend(name,"metadata",""));
        }
        ok(!review.permits("original","original",true));
        ok(!review.permits("","",false));
        ok(review.maySend("missed-x",null,"") && review.maySend("call-test-a",null,""));
        ok(!review.maySend("other",null,"initial"));
        var grant=new com.rehab2.calls.CallCaptureScope("synthetic-session");
        ok(!grant.permits("synthetic-session",-1,true));
        ok(!grant.observe("synthetic-session",1,false,true));
        ok(!grant.observe("synthetic-session",1,true,true));
        ok(grant.observe("synthetic-session",2,true,true));
        ok(grant.permits("synthetic-session",2,true));
        ok(!grant.observe("synthetic-session",3,false,true));
        ok(!grant.permits("synthetic-session",2,true));
        ok(grant.observe("synthetic-session",4,true,true));
        ok(!grant.permits("synthetic-session",2,true));
        ok(!grant.permits("synthetic-session",4,false));
        ok(!grant.permits("synthetic-session",4,true));
        ok(grant.observe("synthetic-session",5,true,true));
        ok(!grant.permits("another-session",5,true));
        ok(!grant.permits("synthetic-session",5,true));
        ok(grant.observe("synthetic-session",6,true,true));
        grant.close();
        ok(!grant.permits("synthetic-session",6,true));
        ok(!grant.observe("synthetic-session",7,true,true));
        callLedger();
        answerOrderAfterSync();
        preferenceOrderAfterSync();
        MailShelfTest.run();
        SheetReviewTest.run();
        var timer=com.rehab2.aac.SuggestionTiming.INSTANCE;
        for(int i=1;i<=100;i++)timer.add(9,"uk",i,2*i,i%2);
        var metrics=timer.read(9,"uk");
        ok(metrics.getCount()==100&&metrics.getMedian()==50&&metrics.getP95()==95&&metrics.getInputP95()==190&&metrics.getHeld()==50);
        ok(timer.read(9,"sl")==null&&timer.read(10,"uk")==null);
        timer.add(10,"sl",10,0,0);
        ok(timer.read(9,"uk")==null&&timer.read(10,"sl").getCount()==1);
        timer.clear();
        ok(timer.read(10,"sl")==null);
        for(int i=1;i<=100;i++){
            var frame=timer.begin(11,"uk",1,1000);
            timer.finish(frame,i,true);
            timer.finish(frame,1,false);
        }
        timer.begin(11,"uk",1,0); // simulated missing bitmap
        timer.add(11,"uk",40000,1,0);
        metrics=timer.read(11,"uk");
        ok(metrics.getCount()==100&&metrics.getCommitted()==100&&metrics.getEstimated()==1);
        ok(metrics.getP95()==95&&metrics.getTotalP95()==1095&&metrics.getIncomplete()==1);
        var stale=timer.begin(11,"uk",1,0);
        for(int i=0;i<201;i++)timer.add(12,"sl",i,2,0);
        timer.finish(stale,500,true);
        ok(timer.begin(11,"uk",1,0)==null && timer.read(11,"uk")==null);
        ok(timer.read(12,"sl").getCount()==200&&timer.read(12,"sl").getMedian()==100);
        var incomplete=timer.begin(12,"uk",5,0);
        ok(timer.read(12,"uk").getCount()==0&&timer.read(12,"uk").getIncomplete()==1);
        ok(timer.begin(12,"uk",0,0,"unknown")==null);
        var poll=new com.rehab2.calls.CallCaptureScope("sim");
        ok(poll.observe("sim",7,true,true));
        var pendingCall=timer.begin(12,"uk",0,0,"call");
        ok(!poll.observe("sim",8,false,true));
        ok(poll.observe("sim",9,true,true));
        if(poll.permits("sim",7,true))timer.finish(pendingCall,1,true);
        ok(timer.read(12,"uk","call").getIncomplete()==1);
        for(int i=1;i<=100;i++){
            var frame=timer.begin(12,"uk",0,0,"call");
            if(poll.permits("sim",9,true))timer.finish(frame,i*3,true);
        }
        var calls=timer.read(12,"uk","call");
        ok(calls.getCount()==100 && calls.getMedian()==150 && calls.getP95()==285);
        ok(calls.getIncomplete()==1 && timer.read(12,"uk").getIncomplete()==1);
        ok(timer.read(12,"sl","call")==null && timer.read(12,"sl").getCount()==200);
        timer.clear();timer.finish(incomplete,40,true);
        timer.finish(pendingCall,300,true);
        ok(timer.read(12,"uk","call")==null);
        ok(timer.read(12,"uk")==null);
        var clock=new java.util.concurrent.atomic.AtomicLong(1000);
        testLocalAnswers();
        var panel=new com.rehab2.aac.QuestionChoiceState(clock::get);
        ok(com.rehab2.aac.QuestionChoiceState.currentAt(500,90499));
        ok(!com.rehab2.aac.QuestionChoiceState.currentAt(500,90500));
        ok(!com.rehab2.aac.QuestionChoiceState.currentAt(500,499));
        panel.reset("synthetic");
        var meanings=List.of("water","tea","juice","coffee");
        ok(panel.offer("synthetic","q1","sl",meanings,900,930));
        var bindings=new com.rehab2.aac.QuestionChoiceState.Bindings<String>(panel);
        var on=new java.util.concurrent.atomic.AtomicBoolean(true);
        var originalGrant=new com.rehab2.aac.QuestionChoiceState.Permission(on::get);
        var laterGrant=new com.rehab2.aac.QuestionChoiceState.Permission(()->true);
        bindings.attach(900,Map.of("coffee","first","water","original","outside","not offered"),originalGrant);
        ok(bindings.permission(panel.getCurrent())==originalGrant && originalGrant.active());
        ok(bindings.get("water").equals("original") && bindings.get("outside")==null);
        var batch=panel.getCurrent();
        ok(batch.getIds().size()==3&&!panel.isAnswering()&&panel.choose(batch.getSerial(),"tea")==null);
        ok(panel.more(batch.getSerial())&&!panel.down(batch.getSerial(),"tea"));
        batch=panel.getCurrent();
        ok(batch.getIds().equals(List.of("coffee"))&&!panel.isAnswering());
        clock.addAndGet(1000);
        ok(panel.offer("synthetic","q2","uk",meanings,1800,1900));
        bindings.attach(1800,Map.of("coffee","second","water","next"),laterGrant);
        ok(bindings.permission(batch)==originalGrant);
        on.set(false);
        ok(!bindings.permission(batch).active());
        on.set(true);
        bindings.attach(900,Map.of("coffee","renew"),laterGrant);
        ok(!bindings.permission(batch).active() && laterGrant.active());
        ok(!new com.rehab2.aac.QuestionChoiceState.Permission(()->{throw new IllegalStateException();}).active());
        ok(bindings.get("coffee").equals("first"));
        ok(panel.more(batch.getSerial()) && bindings.get("water").equals("original"));
        clock.addAndGet(19000);
        panel.tick();ok(bindings.permission(batch)==null);
        batch=panel.getCurrent();
        ok(bindings.permission(batch)==laterGrant && laterGrant.active());
        ok(bindings.get("water").equals("next"));
        bindings.attach(900,Map.of("water","stale"));
        ok(bindings.get("water").equals("next"));
        ok(batch.getReadyAt()-batch.getReceivedAt()==19000&&batch.getReceivedAt()-batch.getSubmittedAt()==100);
        ok(panel.down(batch.getSerial(),"tea"));
        clock.addAndGet(90001);
        ok(panel.choose(batch.getSerial(),"tea")==null&&!panel.isAnswering());
        panel.reset("other");
        bindings.clear();
        ok(bindings.get("water")==null);
        for(int i=0;i<100;i++){
            panel.reset("other");
            bindings.clear();
            long time=clock.incrementAndGet();
            ok(panel.offer("other","first","uk",meanings,time,time));
            bindings.attach(time,Map.of("tea","first tea","coffee","first coffee"));
            var old=panel.getCurrent();
            ok(panel.down(old.getSerial(),"tea"));
            time=clock.addAndGet(21000);
            ok(panel.offer("other","waiting","sl",meanings,time,time));
            bindings.attach(time,Map.of("tea","next tea"));
            ok(bindings.get("tea").equals("first tea"));
            panel.cancelTouch();
            panel.tick();
            ok(panel.choose(old.getSerial(),"tea")==null && !panel.isAnswering());
            ok(bindings.get("tea").equals("next tea") && bindings.get("coffee")==null);
        }
        ok(!panel.offer("synthetic","q3","sl",meanings,clock.get()));
        var db=new RehabDatabase();
        String a=id(),b=id(),other=id(),shared=id(),event=id();
        for(String owner:List.of(a,b,other))db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var one=new PersonalGuide(db,a);
        var two=new PersonalGuide(db,b);
        var p=two.permission();
        var key=KeyGenerator.getInstance("AES").generateKey();
        var left=new ProfileJournal(db,a,shared,1,new OutboxScope("A",1,"catalog","A"),()->key);
        var right=new ProfileJournal(db,b,shared,1,new OutboxScope("B",1,"catalog","B"),()->key);
        one.choice("music","uk",one.permission(),System.currentTimeMillis());
        var choice=one.events(false).get(0);
        String cid=choice.getString("eventId");
        left.enqueue(new ProfileDelta(shared,"aiMemory",cid,cid,0,false),choice.toString().getBytes(StandardCharsets.UTF_8));
        var packet=page(left.pending().get(0),1);
        ok(!packet.toString().contains("music"));
        rejects(()->right.receive(0,packet,(d,raw)->{
            two.mergeChoice(new JSONObject(new String(raw,StandardCharsets.UTF_8)),p);
            throw new IllegalStateException("interrupted");
        }));
        ok(two.events(false).isEmpty()&&right.cursor()==0);
        right.receive(0,packet,(d,raw)->{
            two.mergeChoice(new JSONObject(new String(raw,StandardCharsets.UTF_8)),p);
            right.rememberRemote(d.eventId);
            return Unit.INSTANCE;
        });
        ok(right.has(cid)&&right.cursor()==1);
        two.mergeChoice(choice,p);
        ok(two.events(false).size()==1&&new PersonalGuide(db,other).events(false).isEmpty());
        rejects(()->two.mergeChoice(new JSONObject(choice.toString()).put("exercise","games"),p));
        rejects(()->right.receive(0,packet,(d,raw)->Unit.INSTANCE));
        var practice=new JSONObject().put("eventId",id()).put("at",1L).put("durationMs",250L);
        ok(GuideExchange.INSTANCE.same(practice,new JSONObject(practice.toString())));
        two.reset();
        var reset=two.resetEvent(p);
        String rid=reset.getString("eventId");
        long now=System.currentTimeMillis();
        one.mergeReset(rid,reset,one.permission(),now);
        one.mergeReset(rid,reset,one.permission(),now);
        ok(one.events(false).isEmpty()&&one.events(true).size()==1&&one.resetEvent(one.permission())==null);
        one.mergeChoice(choice,one.permission());
        ok(one.events(false).isEmpty());
        rejects(()->one.mergeReset(rid,new JSONObject(reset.toString()).put("at",now+999999),p,now));
        var guide=GuideExchange.INSTANCE;
        var local=new JSONObject().put("module","learning").put("exercise","colors_spoken_image")
            .put("category","colors").put("at",now).put("language","uk").put("level",2)
            .put("guideRevision",1).put("outcome","COMPLETED").put("correct",3).put("incorrect",0)
            .put("repeats",0).put("help",0).put("pauses",0).put("durationMs",1000)
            .put("target","synthetic-private").put("photo","synthetic-private");
        var data=guide.local(a,event,local,p);
        ok(!data.toString().contains("private")&&!data.has("guideRevision"));
        guide.receive(db,b,event,data,p);guide.receive(db,b,event,data,p);
        ok(guide.imported(db,b).size()==1&&guide.imported(db,other).isEmpty());
        rejects(()->guide.receive(db,b,event,new JSONObject(data.toString()).put("correct",2),p));
        rejects(()->guide.receive(db,b,event,new JSONObject(data.toString()).put("photo","foreign"),p));
        ok(guide.report(db,b,now,now+1).size()==1 && guide.report(db,b,1,now).isEmpty());
        ok(guide.report(db,other,1,now+1).isEmpty());
        db.put(b,"result",event,0,local);
        ok(guide.report(db,b,1,now+1).size()==1);
        ok(guide.local(a,id(),local.put("outcome","PAUSED"),p)==null);
        ChoiceOrigin.INSTANCE.begin(b,"patient");
        var proof=ChoiceOrigin.INSTANCE.ticket(b);
        var before=ChoiceOrigin.INSTANCE.annotate(new JSONObject(),b,System.currentTimeMillis(),"individual",false);
        ChoiceOrigin.INSTANCE.finishEvidence(before,b,proof);
        ok(ChoiceOrigin.INSTANCE.personal(before));
        var study=new RehabDatabase();
        var copy=new RehabDatabase();
        for(var device:List.of(study,copy))device.put(b,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var settings=new JSONObject().put("level",2).put("maximum",6);
        String skill="colors_spoken_image";
        var lessons=new ArrayList<JSONObject>();
        for(int i=1;i<=3;i++){
            String uuid=id();
            var row=new JSONObject(local.toString()).put("outcome","COMPLETED").put("at",i)
                .put("actor","patient").put("proof",2).put("context","individual");
            study.put(b,"result",uuid,0,row);
            lessons.add(guide.local(b,uuid,row,p));
        }
        Collections.reverse(lessons);
        for(var row:lessons)for(int replay=0;replay<2;replay++)
            guide.receive(copy,b,row.getString("eventId"),row,p);
        for(var device:List.of(study,copy)){
            ok(guide.proposal(device,b,skill,"uk",settings).level==3);
            ok(guide.proposal(device,b,skill,"sl",settings).level==2);
            ok(guide.proposal(device,b,skill,"uk",new JSONObject(settings.toString()).put("manual",true)).level==2);
        }
        copy.put(b,"state","learning_level_"+skill+"_uk",0,new JSONObject().put("level",2)
            .put("restoreAt",5L).put("restoreLevel",2).put("permission",p.getRevision()));
        ok(guide.proposal(copy,b,skill,"uk",settings).level==2);
        ok(guide.proposal(study,b,skill,"uk",settings).level==3);
        new PersonalGuide(study,b).reset();
        ok(guide.proposal(study,b,skill,"uk",settings).level==2);
        ok(guide.report(study,b,0,10).size()==3);
        var training=new RehabDatabase();
        training.put(b,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var importedIds=new ArrayList<String>();
        for(int i=0;i<3;i++){
            String round=id();importedIds.add(round);
            var record=new JSONObject(before.toString()).put("eventId",round).put("at",100+i)
                .put("exercise","memory").put("module","games").put("outcome","COMPLETED")
                .put("language","uk").put("level",2).put("correct",2).put("incorrect",0)
                .put("durationMs",1000).put("help",0).put("pauses",0);
            guide.receive(training,b,round,record,p);
            guide.receive(training,b,round,record,p);
            var wrong=new JSONObject(record.toString()).put("context","joint");
            rejects(()->guide.summary(round,wrong));
        }
        var history=guide.evidence(training,b);
        ok(history.size()==3 && guide.gameLevel(history,b,"memory","uk",2)==3);
        ok(guide.gameLevel(history,b,"memory","sl",2)==2);
        ok(guide.gameLevel(history,b,"memory","uk",3)==3);
        ok(guide.gameLevel(history,other,"memory","uk",2)==2);
        history.get(2).put("help",1);
        ok(guide.gameLevel(history,b,"memory","uk",2)==2);
        ChoiceOrigin.INSTANCE.begin(b,"assistant");
        ChoiceOrigin.INSTANCE.finishEvidence(before,b,proof);
        ok(!ChoiceOrigin.INSTANCE.personal(before) && guide.evidence(training,b).isEmpty());
        ChoiceOrigin.INSTANCE.begin(b,"patient");
        ok(guide.evidence(training,b).size()==3);
        new PersonalGuide(training,b).reset();
        ok(guide.evidence(training,b).isEmpty() && guide.report(training,b,0,1000).size()==3);
        ChoiceOrigin.INSTANCE.end();
        var ids=com.rehab2.calls.CallQuestionIds.INSTANCE;
        var drinks=ids.topic("Kaj želiš piti?");
        ok(drinks.size()==4 && drinks.equals(ids.topic("Що ти хочеш пити?")));
        ok(ids.topic("Čaj ali vodo?").isEmpty() && ids.topic("Kaj želiš piti??").isEmpty());
        var picker=new PersonalGuide(db,other);
        ok(picker.rankAnswers(drinks).equals(drinks));
        var roles=ChoiceOrigin.INSTANCE;
        for(int i=0;i<100;i++){
            roles.begin(other,List.of("assistant","unknown","demo").get(i%3));
            picker.answer("coffee","sl",picker.permission(),System.currentTimeMillis());
            var playback=roles.annotate(new JSONObject().put("module","music").put("outcome","PLAYED"),
                other,System.currentTimeMillis(),"media",true);
            ok(!roles.confirmed(playback));
        }
        ok(picker.events(true).isEmpty());
        roles.begin(other,"patient");
        ok(!roles.confirmed(new JSONObject().put("module","answer").put("outcome","CHOSEN")));
        for(int i=0;i<100;i++){
            picker.answer("coffee",i%2==0?"sl":"uk",picker.permission(),System.currentTimeMillis());
            if(i<2)ok(picker.rankAnswers(drinks).equals(drinks));
        }
        ok(picker.events(false).size()==100);
        var why=picker.explain("ambient").get("coffee");
        ok(why.getFrequency()==24 && why.getRecent()==6 && why.getSequences()>=23 && why.getScore()==108+3*why.getSequences());
        ok(picker.explain("call").get("coffee").getScore()==108);
        ok(picker.explanation().get("coffee")==108);
        ok(picker.rankAnswers(drinks).get(0).equals("coffee"));
        // A leading question marker is not a request for two competing choices.
        var menu=new HashSet<>(drinks);
        menu.addAll(List.of("food","soup","bread","yes","no","not_this","repeat","dont_understand","thirsty"));
        for(String q:List.of("Ali želiš čaj in kavo?","Чи хочеш чай і каву?",
                "Želiš vodo in čaj ali mleko?","Хочеш воду і чай чи молоко?",
                "Želiš vodo ali čaj ali kavo?","Хочеш воду або чай чи каву?",
                "Želiš čaj ali ne kave?","Хочеш чай чи не каву?",
                "Ali želiš čaj? Želiš kavo?","Чи хочеш чай? Хочеш каву?")){
            ok(ids.options(q,menu).isEmpty());
            var fallback=ids.interpret(q,menu,Map.of());
            ok(fallback!=null && fallback.getIds().equals(List.of("repeat","dont_understand")));
        }
        for(String q:List.of("Ali želiš jesti juho ali kruh?","Чи хочеш їсти суп або хліб?",
                "Želiš jesti   juho ali kruh?", "Хочеш їсти суп чи хліб?")){
            ok(ids.options(q,menu).equals(List.of("soup","bread","not_this")));
        }
        for(String q:List.of("Ali želiš čaj ali kavo?","Чи хочеш чай чи каву?","Чай або каву?",
                "Želiš c\u030caj ali kavo?")){
            ok(ids.options(q,menu).equals(List.of("tea","coffee","not_this")));
        }
        for(String q:List.of("Ali želiš piti kavo?","Чи хочеш пити каву?"))
            ok(ids.options(q,menu).equals(List.of("yes","no","coffee")));
        for(String q:List.of("Ali želiš piti?","Чи хочеш пити?"))
            ok(ids.options(q,menu).equals(List.of("yes","no","thirsty")));
        for(String q:List.of("Ali želiš čaj?","Чи хочеш чай?"))
            ok(ids.options(q,menu).equals(List.of("yes","no","tea")));
        ok(picker.events(false).size()==100);
        System.out.println("AI04/19: 24 SL/UK compound, alternative and ambiguous prompts, no implicit choice");
        int followChecks=checks;
        for(var pair:Map.of("water","voda/води","tea","čaj/чаю","coffee","kava/кави",
                "juice","sok/соку","soup","juha/супу","bread","kruh/хліба").entrySet()){
            String[] words=pair.getValue().split("/");
            var expect=List.of("yes","no",pair.getKey());
            for(String q:List.of("Kaj pa "+words[0]+"?","Kaj pa  "+words[0]+" ?",
                    "А як щодо "+words[1]+"?","Як щодо "+words[1]+"?","А що щодо "+words[1]+"?")){
                ok(ids.options(q,menu).equals(expect));
                var subset=new HashSet<>(menu);subset.remove(pair.getKey());
                var blocked=ids.interpret(q,subset,Map.of());
                ok(blocked.getMissing().equals(List.of(pair.getKey())) && blocked.getIds().equals(List.of("repeat","dont_understand")));
                var collision=ids.interpret(q,menu,Map.of("person_example",List.of(words[0],words[1])));
                ok(collision.getIds().equals(List.of("repeat","dont_understand")));
            }
        }
        for(String q:List.of("Kaj pa čaj z limono?","А як щодо чаю з лимоном?",
            "Želiš čaj z medom?","Хочеш чай із медом?","Ali želiš kavo z mlekom?",
            "Чи хочеш каву з молоком?","Kaj pa prej?","Як щодо цього?",
            "Kaj pa čaj? Kaj pa kava?","А як щодо чаю? Як щодо кави?",
            "Kaj pa kruh namesto juhe?","А як щодо хліба замість супу?")){
            ok(ids.options(q,menu).isEmpty());
        }
        ok(picker.events(false).size()==100);
        System.out.println("Short SL/UK offers and qualifiers OK "+(checks-followChecks)+" checks");
        int siteChecks=checks;
        var body=new HashSet<>(menu);
        body.add("pain");
        var locations=Map.ofEntries(
            Map.entry("head","glava/голова"),Map.entry("belly","trebuh/живіт"),
            Map.entry("arm","roka/рука"),Map.entry("leg","noga/нога"),
            Map.entry("neck","vrat/шия"),Map.entry("throat","grlo/горло"),
            Map.entry("back","hrbet/спина"),Map.entry("chest","v prsih/груди"),
            Map.entry("tooth","zob/зуб"),Map.entry("nose","nos/ніс"),
            Map.entry("ear","uho/вухо"),Map.entry("eye","oko/око"),
            Map.entry("ear_left","levo uho/ліве вухо"),Map.entry("ear_right","desno uho/праве вухо"),
            Map.entry("eye_left","levo oko/ліве око"),Map.entry("eye_right","desno oko/праве око"),
            Map.entry("tooth_left","levi zob/лівий зуб"),Map.entry("tooth_right","desni zob/правий зуб"));
        body.addAll(locations.keySet());
        locations.forEach((meaning,words)->{
            var pair=words.split("/");
            for(String prompt:List.of("Ali te boli "+pair[0]+"?", "Чи у тебе "+(meaning.equals("chest")?"болять ":"болить ")+pair[1]+"?")){
                var expected=List.of("yes","no",meaning);
                ok(ids.options(prompt,body).equals(expected));
                ok(ids.interpret(prompt,body,Map.of()).getIds().equals(expected));
                var partial=new HashSet<>(body);partial.remove(meaning);
                ok(ids.options(prompt,partial).equals(List.of("repeat","dont_understand")) &&
                    ids.interpret(prompt,partial,Map.of()).getMissing().equals(List.of(meaning)));
            }
        });
        for(String q:List.of("Te boli levo oko ali desno oko?", "Болить ліве око чи праве око?"))
            ok(ids.options(q,body).equals(List.of("eye_left","eye_right","not_this")));
        for(String q:List.of("Te boli?", "Тобі болить?"))ok(ids.options(q,body).equals(List.of("yes","no","pain")));
        for(String q:List.of("Ali želiš dvigniti roko?","Хочеш підняти руку?","Želiš premakniti nogo ali roko?",
            "Хочеш підняти ногу чи руку?","Te boli po kavi?","Тобі болить після кави?",
            "Te boli levo ali desno oko?","Болить ліве чи праве око?","Te boli noga in roka?",
            "Тобі болить нога і рука?","Te boli glava ali glava?","Болить голова чи голова?",
            "Te ne boli glava?","Тобі не болить голова?","Te boli roka od včeraj?","Чи болить рука з учора?")){
            ok(ids.options(q,body).isEmpty());
            ok(ids.interpret(q,body,Map.of()).getIds().equals(List.of("repeat","dont_understand")));
        }
        System.out.println("Body and movement distinction OK "+(checks-siteChecks)+" checks");
        var care=new HashSet<>(List.of("yes","no","wc","diaper","wc_diaper_change","repeat","dont_understand"));
        var specificCare=Map.of(
                "wc",List.of("Ali želiš na stranišče?","Bi šla na toaleto?","Хочеш у туалет?","Чи хочеш до вбиральні?"),
                "wc_diaper_change",List.of("Ali želiš zamenjavo plenice?","Naj ti zamenjam plenico?","Чи хочеш змінити підгузок?","Тобі поміняти памперс?"));
        specificCare.forEach((meaning, prompts)->{
            for(String prompt:prompts){
                var expected=List.of("yes","no",meaning);
                ok(ids.options(prompt,care).equals(expected));
                ok(ids.interpret(prompt,care,Map.of()).getIds().equals(expected));
                var partial=new HashSet<>(care);partial.remove(meaning);
                var offered=ids.interpret(prompt,partial,Map.of());
                ok(offered.getMissing().equals(List.of(meaning)) && offered.getIds().equals(List.of("repeat","dont_understand")));
            }
        });
        for(String prompt:List.of("Želiš menjavo rjuhe?","Тобі поміняти простирадло?",
                "Želiš plenico?","Ti prinesem plenico?","Хочеш підгузок?","Тобі принести памперс?",
                "Te boli na stranišču?", "Чи болить у туалеті?",
                "Želiš plenico in WC?","Хочеш підгузок і туалет?")){
            ok(ids.options(prompt,care).isEmpty());
            ok(ids.interpret(prompt,care,Map.of()).getIds().equals(List.of("repeat","dont_understand")));
        }
        ok(ids.options("Kaj z\u030celis\u030c piti?",menu).equals(drinks));
        ok(ids.options("Що ти хочеш і\u0308сти?",menu).equals(List.of("soup","bread","food")));
        System.out.println("Care semantics: 44 call, ambient and missing-ID checks, plus 2 NFC prompts");
        // 96 distinct closed alternatives + 4 open questions per language.
        for(int language=0;language<2;language++){
            boolean uk=language==1;
            var questions=new HashSet<String>();
            var labels=uk ? List.of("воду","чай","сік","каву") : List.of("vodo","čaj","sok","kavo");
            var prompts=uk ? List.of("Хочеш ","Ти хочеш ","Ви хочете ","Хочете ","Що принести, ", "Тобі принести ","Що ти хочеш, ","Що бажаєш, ")
                       : List.of("Hočeš ","Želiš ","Bi ","Kaj želiš, ","Ti prinesem ","Želite ","Kaj ti ponudim, ","Kaj bi, ");
            var allowed=new LinkedHashSet<>(drinks);allowed.add("not_this");
            for(int i=0;i<4;i++)for(int j=0;j<4;j++)if(i!=j)for(String lead:prompts){
                String q=lead+labels.get(i)+(uk?" чи ":" ali ")+labels.get(j)+"?";
                var offered=ids.options(q,allowed);
                ok(questions.add(q)&&offered.equals(List.of(drinks.get(i),drinks.get(j),"not_this"))&&
                   picker.rankAnswers(offered).equals(offered));
            }
            for(String sentence:uk?List.of("Що ти хочеш пити?","Що будеш пити?","Що бажаєш випити?","Що тобі налити?")
                                 :List.of("Kaj želiš piti?","Kaj bi za pijačo?","Kaj boš pila?","Kaj ti lahko natočim?")){
                var offered=ids.options(sentence,allowed);
                var ranked=picker.rankAnswers(offered);
                ok(questions.add(sentence)&&ranked.get(0).equals("coffee") && offered.equals(drinks) && ranked.size()==4);
            }
            ok(questions.size()==100);
        }
        ok(picker.events(false).size()==100);
        var beforeSleep=roles.ticket(other);
        var previousOrigin=roles.activity(other);
        var beforeSleepReply=new ChoiceOrigin.Reply(other,beforeSleep,"tea");
        ok(roles.remainingMs(a)==0 && roles.remainingMs(other)==1800000);
        android.os.SystemClock.sleepForTest(1799999);
        ok(roles.accepts(other,beforeSleep) && roles.remainingMs(other)==1);
        android.os.SystemClock.sleepForTest(1);
        ok(!roles.accepts(other,beforeSleep) && roles.current(other).equals("unknown"));
        ok(!beforeSleepReply.completed("completed") && !previousOrigin.currentFor(other));
        roles.begin(other,"assistant");
        android.os.SystemClock.sleepForTest(2400000);
        ok(roles.current(other).equals("unknown") && roles.remainingMs(other)==0);
        roles.begin(other,"patient");
        ok(!roles.accepts(other,beforeSleep));
        var token=roles.ticket(other);
        ok(token!=null && roles.accepts(other,token) && !roles.accepts(a,token));
        // Explicit choices train only after successful speech, at most once.
        for(var result:List.of("cancelled","error","pending","")){
            var denied=new ChoiceOrigin.Reply(other,token,"tea");
            ok(!denied.completed(result)&&!denied.completed("completed"));
        }
        var spoken=new ChoiceOrigin.Reply(other,token,"tea");
        ok(spoken.completed("completed") && !spoken.completed("completed"));
        ok(!new ChoiceOrigin.Reply(other,token,"not_this").completed("completed"));
        ok(!new ChoiceOrigin.Reply(b,token,"tea").completed("completed"));
        var expired=new ChoiceOrigin.Reply(other,token,"tea");
        var foods=List.of("soup","bread","food");
        var places=List.of("home","outside","room","shop");
        var catalog=new HashSet<String>(foods);catalog.addAll(places);
        for(String lang:List.of("sl","uk")){
            boolean uk=lang.equals("uk");
            var list=new LinkedHashMap<List<String>,List<String>>();
            list.put(drinks,uk?List.of("Що ти хочеш пити","Що ти питимеш","Що хочете пити","Що тобі налити","Що ви будете пити","Що хотіла б випити","Що будемо пити","Що ти бажаєш випити"):
                List.of("Kaj želiš piti","Kaj bi rad popil","Kaj bi rada popila","Kaj bi radi pili","Kaj boste pili","Kaj boš pila","Kaj bi za pijačo","Kaj ti lahko natočim"));
            list.put(foods,uk?List.of("Що ти хочеш їсти","Що будеш їсти","Що ви будете їсти","Що ти їстимеш","Що хотіла б з’їсти","Що хочете їсти"):
                List.of("Kaj želiš jesti","Kaj bi za kosilo","Kaj boš jedel","Kaj bi rada jedla","Kaj bi radi pojedli","Kaj boste jedli"));
            list.put(places,uk?List.of("Куди підемо","Куди ти хочеш піти","Куди ти хотіла б піти","Куди ви хочете піти","Куди ми підемо","Куди нам піти"):
                List.of("Kam bi šla","Kam greva","Kam bi rad šel","Kam bi rada šla","Kam želite iti","Kam naj greva"));
            var when=uk?List.of("зараз","сьогодні","завтра","увечері","вранці"):List.of("zdaj","danes","jutri","zvečer","zjutraj");
            var corpus=new HashSet<String>();
            var available=new HashSet<>(catalog);available.addAll(drinks);
            for(var entry:list.entrySet())for(String stem:entry.getValue())for(String time:when){
                String question=stem+" "+time+"?";
                var answer=ids.interpret(question,available,Map.of());
                ok(corpus.add(question)&&answer!=null&&answer.getLanguage().equals(lang)&&answer.getReason().equals("open_choices")
                    &&answer.getMissing().isEmpty()&&answer.getIds().equals(entry.getKey())
                    &&ids.options(question,available).equals(answer.getIds())&&ids.find(question,available).size()<=3);
            }
            ok(corpus.size()==100);
        }
        ok(ids.interpret("Kaj želiš piti?",Set.of("tea"),Map.of()).getMissing().isEmpty());
        ok(ids.interpret("Що ти хочеш пити?",Set.of("repeat"),Map.of()).getMissing().equals(drinks));
        ok(ids.topic("Kaj želiš piti? Kam greva?").isEmpty());
        ok(ids.topic("Kaj želiš piti brez sladkorja?").isEmpty());
        ok(ids.topic("Що ти хочеш пити сьогодні чи завтра?").isEmpty());
        ok(picker.events(false).size()==100);
        System.out.println("AI19: 100 SL + 100 UK time-qualified open questions, ambient and call results agree");
        for(String q:List.of("Kaj želiš jesti?", "Що ти хочеш їсти?", "Kaj bi za kosilo?", "Що бажаєш на обід?")){
            ok(ids.options(q,catalog).equals(foods) && picker.rankAnswers(foods).equals(foods));
        }
        for(String q:List.of("Kam bi šla?", "Куди хочеш піти?", "Kam greva?", "Куди підемо?")){
            ok(ids.options(q,catalog).equals(places) && picker.rankAnswers(places,"call").equals(places));
            ok(ids.find(q,catalog).equals(places.subList(0,3)));
        }
        ok(ids.options("Kam greva? Kaj bi jedla?",catalog).isEmpty());
        ok(ids.options("Що ти хочеш їсти? Куди підемо?",catalog).isEmpty());
        ok(picker.events(false).size()==100);
        roles.end();
        ok(!roles.accepts(other,token) && roles.ticket(other)==null);
        roles.begin(other,"patient");
        ok(!roles.accepts(other,token) && !expired.completed("completed"));
        var late=new java.util.concurrent.atomic.AtomicInteger();
        picker.answer("tea","sl",picker.permission(),System.currentTimeMillis(),"ambient",()->late.incrementAndGet()<2);
        ok(late.get()>=2 && picker.events(false).size()==100);
        System.out.println("Offline alternative and open question coverage: SL=100 UK=100 unique per language, no implicit learning");
        var menus=com.rehab2.rehabilitation.DailyMenu.INSTANCE;
        menus.request(other,"video",5);
        ok(menus.pending() && menus.consume(other,5005,false).equals("video") && !menus.pending());
        ok(menus.consume(other,5005,false)==null);
        menus.request(other,"social",50);
        ok(menus.consume(other,50,true)==null && !menus.pending());
        menus.request(other,"video",5);
        ok(menus.consume(id(),6,false)==null && menus.consume(other,6,false)==null);
        menus.request(other,"social",50);
        ok(menus.consume(other,5051,false)==null);
        rejects(()->menus.request(other,"https://example.invalid",0));
        var planner=ActivityGuide.INSTANCE;
        long day=planner.since("day",System.currentTimeMillis())+60000;
        var options=List.of("objects","days","colors","communication");
        var selected=roles.annotate(new JSONObject().put("module","choice").put("exercise","objects")
            .put("outcome","CHOSEN").put("at",day-86400000L).put("language","uk"),other,System.currentTimeMillis(),"menu",false);
        var observed=roles.annotate(new JSONObject().put("module","learning").put("category","objects")
            .put("outcome","DECLINED").put("at",day).put("language","uk"),other,System.currentTimeMillis(),"individual",false);
        ok(planner.daily(options,List.of(selected),"uk",day).get(0).equals("objects"));
        ok(planner.daily(options,List.of(selected,observed),"uk",day).get(3).equals("objects"));
        ok(planner.daily(options,List.of(selected,observed),"sl",day).equals(planner.daily(options,List.of(),"sl",day)));
        var mediaList=List.of("objects","games","music","video");
        var tvPick=roles.annotate(new JSONObject().put("module","video").put("language","uk")
            .put("outcome","CHOSEN").put("at",day-86400000L),other,System.currentTimeMillis(),"media",false);
        ok(planner.daily(mediaList,List.of(tvPick),"uk",day).get(0).equals("video"));
        tvPick.put("actor","automatic");
        ok(planner.daily(mediaList,List.of(tvPick),"uk",day).equals(planner.daily(mediaList,List.of(),"uk",day)));
        observed.put("actor","demo");
        ok(planner.daily(options,List.of(selected,observed),"uk",day).get(0).equals("objects"));
        var policy=AnswerPolicy.INSTANCE;
        var liveActor=Objects.requireNonNull(roles.ticket(other));
        var scope=new AnswerPolicy.Session(other,1,1,true,true,true,true,"uk","ambient",liveActor);
        var stop=new AnswerPolicy.Session(other,2,1,false,false,false,false);
        var active=new java.util.concurrent.atomic.AtomicReference<>(scope);
        var spend=new java.util.concurrent.atomic.AtomicInteger();
        AnswerPolicy.Tier valid=v->List.of("tea"), invalid=v->List.of("outside"), unavailable=v->{throw new IllegalStateException();};
        ok(policy.rank(drinks,drinks,false,scope,active::get,invalid,unavailable,()->true).equals(drinks));
        ok(policy.rank(drinks,drinks,false,scope,active::get,unavailable,valid,()->false).equals(drinks));
        ok(policy.rank(drinks,drinks,false,scope,active::get,valid,valid,()->spend.incrementAndGet()==1).get(0).equals("tea")&&spend.get()==0);
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,valid,()->spend.incrementAndGet()==1).get(0).equals("tea"));
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,v->{active.set(stop);return List.of("coffee");},()->true).equals(drinks));
        active.set(scope);
        AnswerPolicy.Tier delayed=v->{
            try{Thread.sleep(1500);}catch(InterruptedException stopped){Thread.currentThread().interrupt();}
            return List.of("coffee");
        };
        var lateCharge=new java.util.concurrent.atomic.AtomicInteger();
        ok(policy.rank(drinks,drinks,false,scope,active::get,delayed,valid,()->lateCharge.incrementAndGet()==1).equals(drinks));
        ok(lateCharge.get()==0);
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,v->List.of("tea","tea"),()->true).equals(drinks));
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,valid,()->{active.set(stop);return true;}).equals(drinks));
        active.set(scope);
        var refused=new java.util.concurrent.atomic.AtomicInteger();
        AnswerPolicy.Tier unpaid=v->{refused.incrementAndGet();return List.of("tea");};
        ok(policy.rank(drinks,drinks,true,scope,active::get,null,unpaid,()->true).equals(drinks));
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,unpaid,()->{throw new IllegalStateException();}).equals(drinks));
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,unpaid,()->{active.set(stop);return true;}).equals(drinks));
        ok(refused.get()==0);
        active.set(scope);
        var restarted=new AnswerPolicy.Session(other,1,1,true,false,false,false);
        active.set(restarted);
        ok(policy.rank(drinks,drinks,false,restarted,active::get,valid,valid,()->{throw new AssertionError();}).equals(drinks));
        active.set(new AnswerPolicy.Session(b,1,1,true,true,true,true));
        ok(policy.rank(drinks,drinks,false,scope,active::get,valid,valid,()->true).equals(drinks));
        active.set(new AnswerPolicy.Session(other,1,2,true,true,true,true,"uk","ambient",liveActor));
        ok(policy.rank(drinks,drinks,false,scope,active::get,valid,valid,()->true).equals(drinks));
        for(var bad:List.of(
                new AnswerPolicy.Session(other,1,1,true,true,true,true),
                new AnswerPolicy.Session(other,1,1,true,true,true,true,"xx","call",liveActor),
                new AnswerPolicy.Session(other,1,1,true,true,true,true,"sl","unapproved",liveActor))){
            ok(policy.rank(drinks,drinks,false,bad,()->bad,unpaid,unpaid,()->true).equals(drinks));
        }
        active.set(scope);
        var changedIds=new ArrayList<>(drinks);
        var offeredIds=new java.util.concurrent.atomic.AtomicReference<List<String>>();
        var order=policy.rank(changedIds,changedIds,false,scope,active::get,null,
            proposed->{offeredIds.set(List.copyOf(proposed));return List.of("tea");},
            ()->{changedIds.set(0,"not-a-meaning");return true;});
        ok(drinks.equals(offeredIds.get())&&!order.contains("not-a-meaning")&&order.get(0).equals("tea"));
        var offlineIds=new ArrayList<>(drinks);
        var fallback=policy.rank(offlineIds,offlineIds,false,scope,active::get,null,unpaid,
            ()->{offlineIds.clear();return false;});
        ok(fallback.equals(drinks)&&refused.get()==0);
        var mixed=List.of("water","tea","room");
        ok(policy.rank(mixed,mixed,false,scope,active::get,unpaid,unpaid,()->true).equals(mixed));
        var different=new AnswerPolicy.Session(other,1,1,true,true,true,true,"sl","ambient",liveActor);
        ok(policy.rank(drinks,drinks,false,scope,active::get,v->{active.set(different);return List.of("tea");},unpaid,()->true).equals(drinks));
        active.set(scope);
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,unpaid,()->{roles.begin(other,"assistant");return true;}).equals(drinks));
        ok(refused.get()==0);
        roles.begin(other,"assistant");
        ok(picker.rankAnswers(drinks).equals(drinks));
        roles.begin(other,"patient");
        ok(picker.rankAnswers(List.of("yes","no","coffee")).get(0).equals("yes"));
        ok(one.rankAnswers(drinks).equals(drinks));
        rejects(()->picker.answer("person_private","sl",picker.permission(),now));
        var answer=picker.events(false).get(0);
        ok(!answer.has("question")&&!answer.has("text")&&roles.confirmed(answer));
        picker.reset();
        ok(picker.rankAnswers(drinks).equals(drinks));
        picker.answer("tea","sl",picker.permission(),1);
        ok(picker.events(false).isEmpty());
        db.put(other,"state","usage_settings",1,new JSONObject().put("tracking",false));
        picker.answer("tea","uk",p,System.currentTimeMillis());
        ok(picker.events(true).isEmpty());
        db.put(b,"state","usage_settings",1,new JSONObject().put("tracking",false));
        rejects(()->guide.receive(db,b,event,data,p));
        rejects(()->two.mergeChoice(choice,p));
        ok(guide.imported(db,b).isEmpty()&&two.events(false).isEmpty());
        db.put(b,"state","usage_settings",2,new JSONObject().put("tracking",true));
        ok(guide.imported(db,b).isEmpty()&&two.resetEvent(two.permission())==null);
        ok(one.events(true).size()==1);
        verifyOfflineHistory();
        var library=new RehabDatabase();
        String listener=id(),track=id(),station="b".repeat(64);
        library.put(listener,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var player=new PersonalGuide(library,listener);
        var allowedMedia=player.permission();
        roles.begin(listener,"assistant");
        ok(roles.mediaTap(listener,allowedMedia,track)==null);
        roles.begin(listener,"patient");
        var oldTap=roles.mediaTap(listener,allowedMedia,track);
        roles.begin(listener,"patient");
        player.selectedMusic(track,oldTap);
        player.selectedMusic(id(),roles.mediaTap(listener,allowedMedia,track));
        ok(player.events(false).isEmpty());
        var played=roles.mediaTap(listener,allowedMedia,track);
        player.selectedMusic(track,played);player.selectedMusic(track,played);
        var viewed=roles.mediaTap(listener,allowedMedia,station);
        player.video(station,"uk",viewed);player.video(station,"uk",viewed);
        ok(player.events(false).size()==2&&player.events(false).stream().allMatch(roles::confirmed));
        var revoked=roles.mediaTap(listener,allowedMedia,station);
        library.put(listener,"state","usage_settings",1,new JSONObject().put("tracking",false));
        library.put(listener,"state","usage_settings",2,new JSONObject().put("tracking",true));
        player.video(station,"uk",revoked);
        ok(player.events(false).isEmpty());
        roles.end();
        System.out.println("GuideSync OK "+checks+" checks with compiled Android logic and synthetic store");
    }
}
