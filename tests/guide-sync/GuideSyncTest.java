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
    static String id(){return UUID.randomUUID().toString();}
    static void ok(boolean v){checks++;if(!v)throw new AssertionError("case "+checks);}
    static void rejects(Runnable block){
        try{block.run();}catch(RuntimeException e){checks++;return;}
        throw new AssertionError("unexpected acceptance "+checks);
    }
    static JSONObject page(JSONObject event,long seq){
        var entry=new JSONObject(event.toString()).put("revision",1).put("sequence",seq);
        return new JSONObject().put("next",seq).put("records",new JSONArray().put(entry));
    }
    public static void main(String[] args)throws Exception{
        SheetReviewTest.run();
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
        ok(picker.rankAnswers(drinks).get(0).equals("coffee"));
        for(int i=0;i<100;i++){
            for(String sentence:List.of("Kaj želiš piti?","Що ти хочеш пити?")){
                var offered=ids.options(sentence,new LinkedHashSet<>(drinks));
                var ranked=picker.rankAnswers(offered);
                ok(ranked.get(0).equals("coffee") && offered.equals(drinks) && ranked.size()==4);
            }
        }
        var policy=AnswerPolicy.INSTANCE;
        var scope=new AnswerPolicy.Session(other,1,1,true,true,true,true);
        var stop=new AnswerPolicy.Session(other,2,1,false,false,false,false);
        var active=new java.util.concurrent.atomic.AtomicReference<>(scope);
        var spend=new java.util.concurrent.atomic.AtomicInteger();
        AnswerPolicy.Tier valid=v->List.of("tea"), invalid=v->List.of("outside"), unavailable=v->{throw new IllegalStateException();};
        ok(policy.rank(drinks,drinks,false,scope,active::get,invalid,unavailable,()->true).equals(drinks));
        ok(policy.rank(drinks,drinks,false,scope,active::get,unavailable,valid,()->false).equals(drinks));
        ok(policy.rank(drinks,drinks,false,scope,active::get,valid,valid,()->spend.incrementAndGet()==1).get(0).equals("tea")&&spend.get()==0);
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,valid,()->spend.incrementAndGet()==1).get(0).equals("tea"));
        ok(policy.rank(drinks,drinks,false,scope,active::get,null,v->{active.set(stop);return List.of("coffee");},()->true).equals(drinks));
        active.set(new AnswerPolicy.Session(b,1,1,true,true,true,true));
        ok(policy.rank(drinks,drinks,false,scope,active::get,valid,valid,()->true).equals(drinks));
        active.set(new AnswerPolicy.Session(other,1,2,true,true,true,true));
        ok(policy.rank(drinks,drinks,false,scope,active::get,valid,valid,()->true).equals(drinks));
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
        System.out.println("GuideSync OK "+checks+" checks with compiled Android logic and synthetic store");
    }
}
