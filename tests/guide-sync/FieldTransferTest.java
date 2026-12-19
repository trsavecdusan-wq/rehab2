import com.rehab2.data.*;
import com.rehab2.rehabilitation.*;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.util.*;
import kotlin.Unit;
import org.json.*;

class FieldTransferTest extends GuideSyncTest {
    static final class Tablet {
        final RehabDatabase db=new RehabDatabase();
        final String owner=id();
        final ProfileFields fields;
        final ProfileJournal journal;
        final Map<ProfileFields.Ref,String> values=new HashMap<>();
        boolean approved=true,allow=true,stuck=false,interrupt=false;
        int writes;
        Tablet(String profile,SecretKey key){
            db.put(owner,"state","usage_settings",0,new JSONObject().put("tracking",true));
            fields=new ProfileFields(db,owner,profile,3,258);
            journal=new ProfileJournal(db,owner,profile,3,new OutboxScope(owner,permission(),"scope",owner),()->key);
        }
        long permission(){return new PersonalGuide(db,owner).permission().getRevision();}
        FieldCoordinator open(){return open(fields,journal);}
        FieldCoordinator open(ProfileFields scope,ProfileJournal outbox){
            return new FieldCoordinator(db,scope,outbox,()->{
                if(!allow)throw new IllegalStateException();return Unit.INSTANCE;
            },()->new HashMap<>(values),ref->approved && ref.getKind().equals("reportLocale")?"local":"", (view,before,data,guard)->{
                if(stuck || !values.getOrDefault(view.getRef(),"").equals(before))return false;
                values.put(view.getRef(),data);writes++;
                if(interrupt)throw new IllegalStateException("restarted before marker");
                return true;
            });
        }
        void deliver(Tablet to){
            for(var record:journal.dispatchBatch()){
                String id=record.getString("eventId");
                var packet=journal.forDispatch(id,new PersonalGuide(db,owner).permission(),258);
                long n=to.journal.cursor();
                to.journal.receive(n,page(packet,n+1),true,(delta,bytes)->{
                    var wire=GuideExchange.INSTANCE.checkedActivity(delta.kind,delta.id,bytes,258,null);
                    to.journal.reconcile(delta,wire,258,to.permission());
                    to.fields.receive(delta.kind,delta.id,wire);
                    to.journal.rememberRemote(delta.eventId);
                    return Unit.INSTANCE;
                });
                journal.finish(id,1L);
            }
        }
    }
    static void run() throws Exception{
        SecretKey key=KeyGenerator.getInstance("AES").generateKey();
        String patient=id();
        var a=new Tablet(patient,key);var b=new Tablet(patient,key);
        var setting=new ProfileFields.Ref("profile","games.memoryPairs");
        var schedule=new ProfileFields.Ref("reporting","weekly");
        var contact=new ProfileFields.Ref("contact","demo");
        var lang=new ProfileFields.Ref("language","speechLanguage");
        var rules=ProfileFields.Companion;
        ok(!rules.enabled(66,"language") && rules.enabled(67,"language") && !rules.enabled(67,"contact"));
        rejects(()->rules.validate("language","controlsSide","sl"));
        rejects(()->rules.validate("language","speechLanguage",""));
        var doc=new JSONObject().put("displayLanguage","uk").put("other","keep");
        rules.applyLanguage(doc,"speechLanguage","","sl");
        rejects(()->rules.applyLanguage(doc,"speechLanguage","","uk"));
        ok(doc.getString("speechLanguage").equals("sl") && doc.getString("displayLanguage").equals("uk") &&
            doc.getString("other").equals("keep"));
        var draft=new ProfileFields.Ref("proposal","draft_"+id().replace("-",""));
        a.values.put(setting,"3");a.values.put(contact,new JSONArray(List.of("Демо","friends","","","uk")).toString());
        b.values.put(schedule,"10:25");b.values.put(lang,"uk");
        b.values.put(draft,new JSONArray(List.of("pending","uk","ČAJ","Čaj, prosim.","ЧАЙ","Хочу чаю.")).toString());
        a.open().capture();b.open().capture();a.open().capture();
        ok(a.journal.pending().size()==2 && b.journal.pending().size()==3);
        a.deliver(b);b.deliver(a);
        b.interrupt=true;
        rejects(()->b.open().drain());
        b.interrupt=false;
        ok(b.open().drain() && a.open().drain() && b.writes==2 && a.writes==3);
        ok(a.values.equals(b.values) && a.values.size()==5);
        a.open().capture();b.open().capture();
        ok(a.journal.pending().isEmpty() && b.journal.pending().isEmpty());
        a.values.put(setting,"4");b.values.put(setting,"6");
        a.open().capture();b.open().capture();b.deliver(a);a.deliver(b);
        ok(!a.open().drain() && !b.open().drain());
        var decision=b.open().decisions().get(0);
        ok(decision.getLocal().equals("6") && decision.getView().getChoices().equals(List.of("4","6")));
        b.allow=false;
        rejects(()->b.open().choose(decision,"4"));
        b.allow=true;b.values.put(setting,"5");
        rejects(()->b.open().choose(decision,"4"));
        var latest=b.open().decisions().get(0);
        rejects(()->b.open().choose(latest,"2"));
        b.open().choose(latest,"5");
        b.deliver(a);ok(a.open().drain() && a.values.equals(b.values));
        a.values.put(schedule,"12:00");a.open().capture();a.deliver(b);
        b.values.put(schedule,"08:00");
        ok(!b.open().drain() && b.values.get(schedule).equals("08:00"));
        b.stuck=true;
        rejects(()->b.open().choose(b.open().decisions().get(0),"12:00"));
        b.stuck=false;
        b.open().choose(b.open().decisions().get(0),"12:00");
        b.deliver(a);ok(a.open().drain() && b.open().drain() && a.values.equals(b.values));
        String recipient="b".repeat(64);
        String code=rules.localeRef(patient,recipient);
        ok(!code.equals(recipient) && !code.equals(rules.localeRef(id(),recipient)));
        ok(!rules.enabled(130,"reportLocale") && rules.enabled(131,"reportLocale") && !rules.enabled(131,"language"));
        rejects(()->rules.validate("reportLocale","test@example.invalid","uk"));
        rejects(()->rules.validate("reportLocale",code,"uk:enabled"));
        var store=new ReportLocales(a.db,a.owner);
        store.write(recipient,null,"uk",()->Unit.INSTANCE);
        rejects(()->store.write(recipient,null,"sl",()->Unit.INSTANCE));
        int[] checks={0};
        rejects(()->store.write(recipient,"uk","sl",()->{if(++checks[0]==2)throw new IllegalStateException();return Unit.INSTANCE;}));
        ok(store.read(recipient).equals("uk") && new ReportLocales(a.db,b.owner).read(recipient)==null);
        var locale=new ProfileFields.Ref("reportLocale",code);
        a.values.put(locale,"sl");a.open().capture();a.deliver(b);
        b.approved=false;
        ok(b.open().drain() && !b.values.containsKey(locale) && b.open().decisions().isEmpty());
        b.approved=true;
        ok(b.open().drain() && "sl".equals(b.values.get(locale)));
        b.values.put(locale,"uk");b.open().capture();b.deliver(a);
        ok(a.open().drain() && "uk".equals(a.values.get(locale)));
        b.values.remove(contact);b.open().capture();
        ok(b.journal.pending().isEmpty() && a.values.containsKey(contact));
        // Simulate simultaneous edits on old grants, then rotate without
        // transmitting the unreviewed values or reusing the old stream IDs.
        a.values.put(setting,"3");b.values.put(setting,"4");
        a.open().capture();b.open().capture();a.deliver(b);b.deliver(a);
        ok(!a.open().drain());
        var next=new ProfileFields(a.db,a.owner,patient,4,258);
        var restricted=new ProfileFields(a.db,a.owner,patient,4,7);
        var alien=new ProfileFields(a.db,a.owner,id(),4,258);
        restricted.retainForReview(258,()->Unit.INSTANCE);
        alien.retainForReview(258,()->Unit.INSTANCE);
        ok(restricted.unsettled().isEmpty() && alien.unsettled().isEmpty());
        next.retainForReview(0,()->Unit.INSTANCE);
        ok(next.unsettled().isEmpty());
        int[] gate={0};
        rejects(()->next.retainForReview(258,()->{
            if(++gate[0]==2)throw new IllegalStateException();
            return Unit.INSTANCE;
        }));
        ok(next.unsettled().isEmpty());
        next.retainForReview(258,()->Unit.INSTANCE);
        var retained=next.read(setting);
        ok(retained.getChoices().equals(List.of("3","4")) && retained.getHeads().isEmpty());
        next.retainForReview(258,()->Unit.INSTANCE);
        ok(retained.equals(next.read(setting)));
        var freshKey=KeyGenerator.getInstance("AES").generateKey();
        var outbox=new ProfileJournal(a.db,a.owner,patient,4,new OutboxScope(a.owner,a.permission(),"rotated",a.owner),()->freshKey);
        var control=a.open(next,outbox);
        a.values.clear();a.values.put(setting,"3");
        control.capture();
        ok(outbox.pending().isEmpty() && !control.drain());
        var oldReview=control.decisions().get(0);
        String incoming=id();
        next.receive("profile",incoming,new JSONObject().put("eventId",incoming).put("field","games.memoryPairs")
            .put("data","5").put("parents",new JSONArray()));
        rejects(()->control.choose(oldReview,"3"));
        var options=control.decisions().get(0);
        ok(options.getView().getChoices().equals(List.of("3","4","5")));
        control.choose(options,"4");
        ok(outbox.pending().size()==1 && control.drain() && a.values.get(setting).equals("4"));
        next.retainForReview(258,()->Unit.INSTANCE);
        ok(next.unsettled().isEmpty() && next.read(setting).getChoices().equals(List.of("4")));
        ok(a.fields.read(setting).getChoices().equals(List.of("3","4")));
        System.out.println("PASS encrypted local review across grant rotation without inherited publication or authority");
        System.out.println("PASS two synthetic field adapters, offline concurrent edits, interrupted projection and reviewed conflict");
    }
}
