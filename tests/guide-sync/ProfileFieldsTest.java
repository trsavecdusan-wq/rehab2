import com.rehab2.data.*;
import com.rehab2.calls.CallContactStore;
import com.rehab2.rehabilitation.*;
import javax.crypto.KeyGenerator;
import java.util.*;
import kotlin.Unit;
import org.json.*;

class ProfileFieldsTest extends GuideSyncTest {
    static JSONObject change(String field,String data,String id,String... parents){
        return new JSONObject().put("eventId",id).put("field",field).put("data",data)
            .put("parents",new JSONArray(Arrays.asList(parents)));
    }
    static void run() throws Exception {
        var policy=ProfileFields.Companion;
        var item=new CallContactStore.Contact("demo","Приклад","friends",true,true,false,"+000000","test@example.invalid","uk");
        String raw=policy.contact(item);
        var decoded=policy.decode("demo",raw);
        ok(!decoded.getIncoming() && !decoded.getOutgoing() && decoded.getShowSymbols() && decoded.getName().equals(item.getName()));
        ok(!raw.contains("true") && !raw.contains("demo"));
        String id=id();
        var sample=change("demo",raw,id);
        for(int v=1;v<=67;v++){
            final int version=v;
            for(String kind:List.of("contact","profile","reporting")){
                int bit=kind.equals("contact")?4:kind.equals("profile")?8:16;
                var wire=bit==4?sample:bit==8?change("learning.rounds","5",id):change("weekly","09:15",id);
                if(v>=3 && v<=66 && ((v-3)&bit)!=0)policy.checkWire(kind,id,wire,v);
                else rejects(()->policy.checkWire(kind,id,wire,version));
            }
        }
        rejects(()->policy.checkWire("contact",id,new JSONObject(sample.toString()).put("incoming",true),7));
        rejects(()->policy.decode("demo",new JSONArray(raw).put(true).toString()));
        rejects(()->policy.validate("contact","demo",new JSONArray(raw).put(0,"A\nB").toString()));
        for(String bad:List.of("games.gamesEnabled","mirror.camera","usage.tracking","learning.pin","games.puzzlePhotosEnabled","games.memoriesPhotosEnabled"))
            rejects(()->policy.validate("profile",bad,"1"));
        for(String bad:List.of("0","03","61","4.1","true"))rejects(()->policy.validate("profile","learning.rounds",bad));
        rejects(()->policy.validate("reporting","weekly","03:15,04:16"));
        rejects(()->policy.validate("reporting","to.evening","a@example.invalid"));
        ok(policy.schedule("interim","17:00, 12:00").equals("12:00,17:00"));
        var proposals=com.rehab2.aac.SharedProposal.INSTANCE;
        String draft="draft_"+id().replace("-","");
        var row=new JSONObject().put("id",draft).put("question","private").put("session","private")
            .put("state","approved").put("image","private").put("parent","private").put("baseLanguage","sl")
            .put("labelSl","ČAJ").put("speechSl","Želim čaj.").put("labelUk","ЧАЙ").put("speechUk","Хочу чаю.");
        String words=proposals.encode(row);
        ok(!words.contains("private") && !words.contains("approved") && words.contains("ЧАЙ"));
        var proposal=change(draft,words,id);
        for(int i=1;i<=67;i++){
            int v=i;
            if(v>=35 && v<=66)policy.checkWire("proposal",id,proposal,v);
            else rejects(()->policy.checkWire("proposal",id,proposal,v));
        }
        rejects(()->policy.validate("proposal",draft,new JSONArray(words).put("private").toString()));
        rejects(()->policy.validate("proposal",draft,new JSONArray(words).put(0,"approved").toString()));
        var imported=proposals.project(List.of(),draft,"",words);
        var local=imported.get(0);
        ok(!local.has("image") && local.getString("question").isEmpty() && local.getString("state").equals("pending"));
        String rejected=proposals.encode(row.put("state","rejected"));
        ok(proposals.project(List.of(row),draft,rejected,words)==null);
        ok(proposals.project(imported,draft,"",rejected)==null);
        ok(proposals.project(imported,draft,words,rejected).get(0).getString("state").equals("rejected"));
        ok(proposals.project(imported,"draft_"+id().replace("-",""),"",words)==null);
        local.put("image","private");
        ok(proposals.project(imported,draft,words,rejected)==null);
        ok(proposals.encode(row.put("speechSl",""))==null);
        var a=new RehabDatabase();var b=new RehabDatabase();
        String x=id(),y=id(),shared=id();
        for(String patient:List.of(x,y))(patient.equals(x)?a:b).put(patient,"state","usage_settings",0,new JSONObject().put("tracking",true));
        var key=KeyGenerator.getInstance("AES").generateKey();
        var pa=new PersonalGuide(a,x).permission();var pb=new PersonalGuide(b,y).permission();
        var left=new ProfileFields(a,x,shared,7,34);
        var right=new ProfileFields(b,y,shared,7,34);
        var out=new ProfileJournal(a,x,shared,7,new OutboxScope("A",pa.getRevision(),"scope","left"),()->key);
        var in=new ProfileJournal(b,y,shared,7,new OutboxScope("B",pb.getRevision(),"scope","right"),()->key);
        var ref=new ProfileFields.Ref("profile","learning.rounds");
        var first=left.read(ref);
        rejects(()->a.atomic(()->{left.publish(first,"3",out,false);throw new IllegalStateException();}));
        ok(out.pending().isEmpty() && left.read(ref).equals(first));
        var one=left.publish(first,"3",out,false);
        rejects(()->left.publish(first,"4",out,false));
        var two=left.publish(left.read(ref),"4",out,false);
        ok(out.forDispatch(two,pa,34)==null);
        var p=page(out.forDispatch(one,pa,34),1);
        out.finish(one,1L);
        var q=page(out.forDispatch(two,pa,34),2);
        kotlin.jvm.functions.Function2<ProfileDelta,byte[],Unit> read=(d,bytes)->{
            var wire=GuideExchange.INSTANCE.checkedActivity(d.kind,d.id,bytes,34,null);
            right.receive(d.kind,d.id,wire);in.rememberRemote(d.eventId);
            return Unit.INSTANCE;
        };
        rejects(()->in.receive(0,p,true,(d,bytes)->{read.invoke(d,bytes);throw new IllegalStateException();}));
        ok(in.cursor()==0 && right.unsettled().isEmpty());
        in.receive(0,p,true,read);
        var pending=right.read(ref);
        ok(!pending.getSettled() && pending.getBase().isEmpty());
        rejects(()->right.publish(pending,"6",in,false));
        right.applied(pending,"3");
        var other=right.publish(right.read(ref),"5",in,false);
        in.receive(1,q,true,read);
        var restart=new ProfileFields(b,y,shared,7,34);
        var both=restart.unsettled().get(0);
        ok(both.getChoices().equals(List.of("4","5")));
        rejects(()->restart.applied(both,"4"));
        rejects(()->restart.receive("profile",two,change("learning.rounds","10",two,one)));
        rejects(()->restart.receive("profile",id,change("learning.minutes","20",id,one)));
        rejects(()->restart.publish(both,"6",in,false));
        var resolved=restart.publish(both,"5",in,true);
        ok(restart.unsettled().isEmpty() && restart.read(ref).getBase().equals("5"));
        rejects(()->restart.publish(both,"4",in,true));
        restart.receive("profile",two,change("learning.rounds","4",two,one));
        ok(restart.read(ref).getHeads().keySet().equals(Set.of(resolved)));
        ok(in.forDispatch(resolved,pb,34)==null);
        var incoming=in.forDispatch(other,pb,34);in.finish(other,1L);
        ok(incoming!=null && in.forDispatch(resolved,pb,34)!=null);
        ok(new ProfileFields(b,x,shared,7,34).read(ref).getRevision()==0);
        ok(new ProfileFields(b,y,shared,8,34).read(ref).getRevision()==0);
        System.out.println("PASS typed profile fields, exact grants, interrupted writes, stale review, concurrent edits and replay");
    }
}
