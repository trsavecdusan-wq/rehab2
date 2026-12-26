import com.rehab2.aac.ReactionRules;
import org.json.JSONObject;

/** Synthetic movements only. */
public class ReactionRulesTest {
    static int n;
    static void check(boolean v){n++;if(!v)throw new AssertionError("Check "+n);}
    static void add(JSONObject s,String m,String a,int times){for(int i=0;i<times;i++)ReactionRules.add(s,m,a,1000+i);}
    public static void main(String[] args){
        check(ReactionRules.belongs(1000,1000));check(!ReactionRules.belongs(1000,999));
        check(!ReactionRules.belongs(1000,21001));check(!ReactionRules.belongs(0,10));
        JSONObject s=new JSONObject();
        add(s,"head_left_right","no",4);check(ReactionRules.suggestions(s).isEmpty());
        add(s,"head_left_right","no",1);check(ReactionRules.suggestions(s).size()==1);
        ReactionRules.Rule r=ReactionRules.suggestions(s).get(0);
        check(r.getAnswer().equals("no")&&r.getHits()==5&&r.getTotal()==5);
        // Nothing is used before the caregiver decides.
        check(ReactionRules.confirmed(s,"head_left_right")==null);
        ReactionRules.decide(s,r,false);
        check(ReactionRules.suggestions(s).isEmpty()&&ReactionRules.confirmed(s,"head_left_right")==null);
        add(s,"head_left_right","no",4);check(ReactionRules.suggestions(s).isEmpty());
        add(s,"head_left_right","no",1);check(ReactionRules.suggestions(s).size()==1);
        ReactionRules.decide(s,ReactionRules.suggestions(s).get(0),true);
        check("no".equals(ReactionRules.confirmed(s,"head_left_right"))&&ReactionRules.suggestions(s).isEmpty());
        check(ReactionRules.confirmed(s,"head_up_down")==null);
        // Her own later answers withdraw a confirmed meaning.
        add(s,"head_left_right","yes",3);check(ReactionRules.confirmed(s,"head_left_right")==null);
        // For this patient a nod may mean something else than for other people.
        JSONObject own=new JSONObject();add(own,"head_up_down","no",9);add(own,"head_up_down","yes",1);
        check(ReactionRules.suggestions(own).get(0).getAnswer().equals("no"));
        JSONObject mixed=new JSONObject();add(mixed,"smile","yes",3);add(mixed,"smile","no",3);
        check(ReactionRules.suggestions(mixed).isEmpty());
        JSONObject many=new JSONObject();add(many,"smile","yes",ReactionRules.KEEP+50);
        check(many.optJSONArray("pairs").length()==ReactionRules.KEEP);
        for(String bad:new String[]{"pain","no_clear_event",""})try{ReactionRules.add(s,bad,"no",1);check(false);}catch(IllegalArgumentException expected){n++;}
        try{ReactionRules.add(s,"smile","water",1);check(false);}catch(IllegalArgumentException expected){n++;}
        System.out.println("ReactionRulesTest "+n);
    }
}
