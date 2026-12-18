import com.rehab2.rehabilitation.ActivityGuide;
import com.rehab2.rehabilitation.LearningPolicy;
import java.util.*;
import org.json.*;

public class IndividualGuideTest {
    static JSONObject game(String k,String result){
        return new JSONObject().put("language","uk").put("module","practice")
            .put("exercise",k).put("outcome",result).put("errors",0);
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        ActivityGuide g=ActivityGuide.INSTANCE;
        List<JSONObject> log=new ArrayList<>(Collections.nCopies(3,game("durak","WON")));
        check(g.levels(log,"uk",false).getInt("durak")==3);
        check(!g.levels(log,"sl",false).has("durak"));
        check(!g.levels(log,"uk",true).has("durak"));
        log.add(game("durak","LOST"));log.add(game("durak","LOST"));
        check(!g.levels(log,"uk",false).has("durak"));
        JSONObject lesson=game("lesson","COMPLETED").put("shared",true);
        check(g.levels(Collections.nCopies(3,lesson),"uk",true).getInt("lesson")==3);
        lesson.put("help",1);
        check(!g.levels(Collections.nCopies(3,lesson),"uk",true).has("lesson"));
        JSONObject music=new JSONObject().put("module","music").put("track","b").put("outcome","COMPLETED");
        check(g.recommendations(Collections.nCopies(5,music),List.of("a","b"),Set.of("a")).get(0).equals("b"));
        check(g.recommendations(List.of(music),List.of("a"),Set.of()).isEmpty());
        JSONObject row=game("objects","COMPLETED").put("module","learning").put("category","objects")
            .put("responses",new JSONArray().put(new JSONObject().put("item","b").put("help",true))
                .put(new JSONObject().put("item","b").put("help",true))
                .put(new JSONObject().put("item","a").put("correct",true).put("ms",9999999)));
        check(g.item(List.of("a","c","b"),List.of(row),"objects","uk")==2);
        check(g.item(List.of("a","c","b"),List.of(row),"objects","sl")==0);
        long now=1770000000000L;
        row.put("at",now-172800000L);
        check(g.daily(List.of("objects","music"),List.of(row),"uk",now).get(0).equals("objects"));
        row.put("outcome","DECLINED");
        check(g.daily(List.of("objects","music"),List.of(row),"uk",now).get(0).equals("music"));
        var responses=Collections.nCopies(3,new LearningPolicy.Sample("A","objects","uk",2,3,0,0,0,"COMPLETED"));
        check(LearningPolicy.propose("A","objects","uk",2,3,false,responses).level==3);
        check(LearningPolicy.propose("B","objects","uk",2,3,false,responses).level==2);
        check(LearningPolicy.propose("A","objects","uk",2,3,true,responses).level==2);
        System.out.println("PASS individual guide: 15 checks");
    }
}
