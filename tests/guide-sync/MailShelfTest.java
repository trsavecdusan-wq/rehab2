import com.rehab2.aac.MailShelf;
import com.rehab2.data.RehabDatabase;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.*;

final class MailShelfTest extends GuideSyncTest {
    private static final String recipient="sample@example.invalid";
    static JSONObject row(String owner,String id,String message){
        return new JSONObject().put("patient",owner).put("id",id).put("kind","call")
            .put("createdAt",1L).put("state","waiting")
            .put("to",new JSONArray().put(recipient)).put("text",message);
    }
    static void run(){
        int before=checks;
        String owner=id(),other=id(),name="mail-example.json",events="pending-events.json";
        String device="d".repeat(64), pin="a".repeat(64);
        var api=MailShelf.Companion;
        var local=api.route(owner,device,null);
        var route=new JSONObject().put("mailRoute",local);
        ok(api.matches(route,local));
        ok(!api.matches(new JSONObject(),local));
        ok(!api.matches(route,api.route(other,device,null)));
        ok(!api.matches(route,api.route(owner,pin,null)));
        for(long epoch=1;epoch<=3;epoch++){
            var grant=new com.rehab2.data.ProfileExchange.Grant(owner,"group",epoch,device,2L,pin,pin,pin,1L,Long.MAX_VALUE,3);
            var active=api.route(owner,device,grant);
            ok(!api.matches(route,active));
            route.put("mailRoute",active);
            ok(api.matches(route,api.route(owner,device,grant)));
            ok(!api.matches(route,local));
            rejects(()->api.route(other,device,grant));
        }
        var invalid=new com.rehab2.data.ProfileExchange.Grant(owner,"group",1L,device,2L,pin,pin,pin,1L,2L,3);
        rejects(()->api.route(owner,device,invalid));
        var db=new RehabDatabase();
        var box=new MailShelf(db,owner);
        var text="Ще čaj 🫖 ".repeat(60000);
        var first=row(owner,"example",text);
        box.save(name,first,()->true);
        var reopened=new MailShelf(db,owner);
        rejects(()->box.save(name,row(owner,"example","text").put("mailRoute",local),()->true));
        ok(reopened.read(name).getString("text").equals(text));
        ok(reopened.entries(false).size()==1 && new MailShelf(db,other).read(name)==null);
        rejects(()->box.save(name,row(other,"example",""),()->true));
        rejects(()->box.save(name,row(owner,"different",""),()->true));
        rejects(()->box.save("mail-../name.json",first,()->true));
        var attempt=new AtomicInteger();
        rejects(()->box.save(name,row(owner,"example","replacement"),()->attempt.incrementAndGet()<2));
        ok(attempt.get()==2 && reopened.read(name).getString("text").equals(text));
        var target=new JSONArray().put(recipient);
        var child=new JSONObject().put("id","example-a").put("to",target);
        var small=row(owner,"example","short").put("deliveries",new JSONArray().put(child));
        var allowed=List.of(recipient);
        ok(MailShelf.Companion.approvedDestinations(small,allowed));
        ok(!MailShelf.Companion.approvedDestinations(small,List.of()));
        target.put("wrong@example.invalid");
        ok(!MailShelf.Companion.approvedDestinations(small,allowed));
        target.remove(1);
        target.put(0,"wrong@example.invalid");
        ok(!MailShelf.Companion.approvedDestinations(small,allowed));
        target.put(0,recipient);
        child.put("id","different-b");
        ok(!MailShelf.Companion.approvedDestinations(small,allowed));
        child.put("id","example-b");
        box.save(name,small.put("state","accepted"),()->true);
        rejects(()->reopened.save(name,first,()->true));
        ok(reopened.read(name).getString("state").equals("accepted"));
        ok(box.entries(true).isEmpty());
        ok(db.record(owner,"archive","mail_v1_0_1").getValue().length()==0);
        rejects(()->box.retire(name,604800001L));
        var group=new JSONObject().put("events",new JSONArray()).put("id",id()).put("since",1L);
        var secondRecipient="other@example.invalid";
        var both=List.of(recipient,secondRecipient);
        var original=group.put("mailRoute",local).put("audience",api.audience(allowed));
        ok(api.sameAudience(original,local,allowed));
        ok(!api.sameAudience(original,local,both));
        ok(!api.sameAudience(original,local,List.of(secondRecipient)));
        ok(!api.sameAudience(original,local,List.of()));
        ok(!api.sameAudience(new JSONObject().put("mailRoute",local),local,allowed));
        ok(!api.sameAudience(original,api.route(owner,pin,null),allowed));
        rejects(()->api.audience(List.of(recipient,recipient)));
        ok(api.audience(both).equals(api.audience(List.of(secondRecipient,recipient))));
        var separate=new MailShelf(db,other);
        var oldId=original.getString("id");
        separate.saveEvents(original,null,()->true);
        var next=new JSONObject().put("events",new JSONArray()).put("id",id()).put("since",2L)
            .put("mailRoute",local).put("audience",api.audience(both));
        rejects(()->separate.saveEvents(next,id(),()->true));
        rejects(()->separate.save(events,next,()->true));
        for(int fail=1;fail<=5;fail++){
            var budget=new AtomicInteger(fail);
            rejects(()->separate.saveEvents(next,oldId,()->budget.decrementAndGet()>0));
            ok(separate.entries(false).size()==1 && separate.read(events).getString("id").equals(oldId));
        }
        separate.saveEvents(next,oldId,()->true);
        var checked=new MailShelf(db,other);
        ok(checked.entries(false).size()==2 && checked.entries(true).size()==1);
        ok(api.sameAudience(checked.read(events),local,both));
        String hold=checked.entries(false).keySet().stream().filter(n->n.startsWith("mail-held-")).findFirst().get();
        var held=checked.read(hold);
        ok(held.getString("state").equals("manual_review") && held.getJSONObject("group").getString("id").equals(oldId));
        ok(!api.approvedDestinations(held,both));
        rejects(()->checked.save(hold,held.put("state","waiting"),()->true));
        box.save(events,group,()->true);
        ok(reopened.entries(false).size()==2);
        box.retire(events,2L);
        ok(box.entries(false).size()==1 && reopened.read(events)==null);
        box.retire(name,604800002L);
        ok(box.entries(false).isEmpty() && reopened.read(name)==null);
        for(int i=0;i<50;i++)box.save("mail-"+i+".json",row(owner,""+i,"x"),()->true);
        rejects(()->box.save(name,first,()->true));
        box.save(events,group,()->true);
        ok(box.entries(false).size()==51);
        box.retire("mail-0.json",604800002L);
        box.save(name,first,()->true);
        ok(box.read("mail-0.json")==null && reopened.read(name).getString("text").equals(text));
        String key="mail_v1_0_1";
        var old=db.record(owner,"archive",key);
        db.put(owner,"archive",key,old.getRevision(),old.getValue().put("batch",0L));
        rejects(()->reopened.read(name));
        rejects(()->box.save(name,small,()->true));
        ok(box.read("mail-1.json").getString("text").equals("x"));
        System.out.println("MailShelf OK "+(checks-before)+" checks");
    }
}
