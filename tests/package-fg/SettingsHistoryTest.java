import com.rehab2.settings.*;
import java.util.*;
import java.nio.file.Path;
import org.json.*;

public final class SettingsHistoryTest {
    static int checks;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    static void fails(Runnable task){boolean failed=false;try{task.run();}catch(IllegalArgumentException|IllegalStateException|JSONException expected){failed=true;}check(failed,"Invalid history request accepted");}
    static JSONObject change(String id,Object before,Object after){return new JSONObject().put("id",id).put("before",before).put("after",after);}
    static JSONObject event(long at,JSONObject... rows){return new JSONObject().put("module","settings_audit").put("at",at).put("changes",new JSONArray(Arrays.asList(rows)));}
    static JSONObject audit(long at,long before,long after,JSONObject... rows){return event(at,rows).put("transaction",UUID.randomUUID().toString()).put("beforeRevision",before).put("afterRevision",after);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));SettingsHistory model=SettingsHistory.INSTANCE;
        JSONObject source=event(200,change("learning.rounds",3,5),change("games.gamesEnabled",false,true));
        JSONObject current=new JSONObject().put("rounds",5).put("gamesEnabled",true);String original=source.toString(),values=current.toString();
        check(model.rollbackPlan(source,current,List.of("learning.rounds")).equals(Map.of("learning.rounds","3")),"Partial rollback touched unselected field");
        check(model.rollbackPlan(source,current,List.of("learning.rounds","games.gamesEnabled")).size()==2,"Group rollback lost field");
        current.put("gamesEnabled",false);
        check(model.rollbackPlan(source,current,List.of("learning.rounds")).size()==1,"Unselected conflict blocked valid choice");
        fails(()->model.rollbackPlan(source,current,List.of("learning.rounds","games.gamesEnabled")));
        fails(()->model.rollbackPlan(source,current,List.of()));fails(()->model.rollbackPlan(source,current,List.of("learning.rounds","learning.rounds")));
        fails(()->model.rollbackPlan(source,current,List.of("usage.tracking")));
        fails(()->model.rollbackPlan(event(2,change("unknown.secret","x","y")),new JSONObject().put("secret","y"),List.of("unknown.secret")));
        fails(()->model.rollbackPlan(event(2,change("learning.rounds",999,5)),current,List.of("learning.rounds")));
        fails(()->model.ids(event(2,change("learning.rounds",3,5),change("learning.rounds",3,5))));
        check(original.equals(source.toString()),"Historical source mutated");current.put("gamesEnabled",true);check(values.equals(current.toString()),"Current source mutated");
        JSONObject older=event(100,change("learning.rounds",2,3)),later=event(300,change("mirror.mirrorPhoto",true,false));
        List<JSONObject> events=List.of(source,older,later);
        check(model.filter(events,null,null,null).equals(List.of(later,source,older)),"History not newest first");
        check(model.filter(events,100L,200L,null).equals(List.of(source,older)),"Inclusive time boundary incorrect");
        check(model.filter(events,201L,299L,null).isEmpty(),"Outside period retained");
        check(model.filter(events,null,null,"games").equals(List.of(source)),"Category filter missed multi-category transaction");
        check(model.filter(events,null,null,"learning").equals(List.of(source,older)),"Learning category filter incorrect");
        fails(()->model.filter(events,300L,100L,null));fails(()->model.filter(events,-1L,null,null));fails(()->model.filter(events,null,null,"missing"));
        JSONObject one=audit(200,0,1,change("learning.rounds",3,5));
        JSONObject two=audit(100,1,2,change("learning.rounds",5,3));
        String sourceOne=one.toString(),sourceTwo=two.toString();
        SettingsHistory.Summary summary=model.summarize(List.of(two,one));
        check(summary.getClockReversed()&&!summary.getRevisionGaps(),"Clock rollback not distinguished from revision gap");
        check(summary.getTransactions()==2&&summary.getChanges().size()==1,"Return-to-original history disappeared");
        SettingsHistory.Change merged=summary.getChanges().get(0);
        check(merged.getBefore().equals("3")&&merged.getAfter().equals("3")&&merged.getCount()==2&&merged.getContinuous(),"Revision order or count wrong");
        check(sourceOne.equals(one.toString())&&sourceTwo.equals(two.toString()),"Summary mutated audit");
        JSONObject gap=audit(300,4,5,change("learning.rounds",4,2));
        summary=model.summarize(List.of(one,gap));
        check(summary.getRevisionGaps()&&!summary.getClockReversed()&&!summary.getChanges().get(0).getContinuous(),"Missing history fabricated continuity");
        JSONObject omitted=audit(400,5,6,change("unknown.secret","PRIVATE_OLD","PRIVATE_NEW"));
        summary=model.summarize(List.of(omitted));check(summary.getOmitted()==1&&summary.getChanges().isEmpty(),"Unknown content exported");
        check(model.summarize(List.of()).getTransactions()==0,"Empty period fabricated history");
        check(model.summarize(model.filter(List.of(one,two),100L,100L,null)).getChanges().get(0).getBefore().equals("5"),"Period extrapolated state outside selected events");
        fails(()->model.summarize(List.of(one,one)));fails(()->model.summarize(List.of(one,audit(250,0,2,change("learning.rounds",3,4)))));
        fails(()->model.summarize(List.of(audit(1,2,2,change("learning.rounds",3,4)))));
        fails(()->model.summarize(List.of(audit(1,0,1,change("learning.rounds",3,999)))));
        fails(()->model.summarize(List.of(audit(1,0,1,change("learning.rounds",3,4)).put("transaction","PRIVATE_INVALID"))));
        for(String lang:List.of("sl","uk"))for(String key:List.of("historyPeriod","historyDetail","rollbackSelected","rollbackSelectionHelp","reportTransactionTitle","unverifiedActor","source.manual","source.csv","source.rollback","historyPeriodScope","historyReturned","historyDiscontinuity","historyClockReversed","historyNoExportableChanges")){
            check(!L10n.INSTANCE.text("ui."+key,lang,new kotlin.Pair[0]).equals("ui."+key),"Missing history translation");
        }
        System.out.println("PASS: "+checks+" history period/category, exact partial rollback, conflicts, source immutability and language checks");
    }
}
