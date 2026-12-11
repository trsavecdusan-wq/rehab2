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
        for(String lang:List.of("sl","uk"))for(String key:List.of("historyPeriod","historyDetail","rollbackSelected","rollbackSelectionHelp","reportTransactionTitle","unverifiedActor","source.manual","source.csv","source.rollback")){
            check(!L10n.INSTANCE.text("ui."+key,lang,new kotlin.Pair[0]).equals("ui."+key),"Missing history translation");
        }
        System.out.println("PASS: "+checks+" history period/category, exact partial rollback, conflicts, source immutability and language checks");
    }
}
