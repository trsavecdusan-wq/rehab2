import com.rehab2.rehabilitation.ActivityGuide;
import com.rehab2.rehabilitation.LearningPolicy;
import java.util.*;
import org.json.*;

public class IndividualGuideTest {
    static JSONObject game(String k,String result){
        return new JSONObject().put("eventId",UUID.randomUUID().toString()).put("help",0).put("language","uk").put("module","practice").put("shared",false)
            .put("exercise",k).put("outcome",result).put("errors",0)
            .put("proof",2).put("actor","patient").put("context","individual")
            .put("correct",Set.of("durak","easy").contains(k)?0:6).put("attempts",6);
    }
    static List<JSONObject> separate(JSONObject sample){
        var result=new ArrayList<JSONObject>();
        for(int i=0;i<3;i++)result.add(new JSONObject(sample.toString()).put("eventId",UUID.randomUUID().toString()));
        return result;
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        ActivityGuide g=ActivityGuide.INSTANCE;
        int contracts=0;
        for(var kind:List.of("durak","easy","objects","sorting","shapes","routine","lesson","memory","puzzle")){
            boolean card=kind.equals("durak")||kind.equals("easy");
            for(boolean shared:List.of(true,false)){
                for(String outcome:List.of("WON","LOST","DRAW","COMPLETED","STOPPED","DECLINED")){
                    var sample=game(kind,outcome).put("shared",shared).put("context",shared?"joint":"individual");
                    boolean valid=(shared||!kind.equals("lesson")) &&
                        (card?Set.of("WON","LOST","DRAW").contains(outcome):outcome.equals("COMPLETED"));
                    check(g.scoredPractice(sample)==valid);
                    if(!valid)check(!g.levels(separate(sample),"uk",shared).has(kind));
                    sample.put("correct",card?1:7);
                    check(!g.scoredPractice(sample));
                    sample.put("correct",card?0:6).put("errors",1);
                    check(!g.scoredPractice(sample));
                    contracts++;
                }
            }
        }
        System.out.println("Practice: "+contracts+" outcome/role combinations and inconsistent counters");
        var ambiguous=game("durak","WON");ambiguous.remove("shared");
        check(!g.levels(separate(ambiguous),"uk",false).has("durak"));
        ambiguous.put("shared","false");
        check(!g.levels(separate(ambiguous),"uk",false).has("durak"));
        var same=game("durak","WON");
        check(!g.levels(Collections.nCopies(3,same),"uk",false).has("durak"));
        var conflicts=separate(same);
        conflicts.add(new JSONObject(conflicts.get(0).toString()).put("actor","assistant"));
        check(!g.levels(conflicts,"uk",false).has("durak"));
        Collections.reverse(conflicts);
        check(!g.levels(conflicts,"uk",false).has("durak"));
        var valid=separate(same);
        valid.add(new JSONObject(valid.get(0).toString()));
        check(g.levels(valid,"uk",false).getInt("durak")==3);
        for(String field:List.of("proof","help","attempts","correct","errors")){
            var partial=separate(same);
            partial.get(0).remove(field);
            check(!g.levels(partial,"uk",false).has("durak"));
            for(Object invalid:List.of("2",2.5,true,-2,2000)){
                partial.get(0).put(field,invalid);
                check(!g.levels(partial,"uk",false).has("durak"));
            }
        }
        List<JSONObject> log=separate(game("durak","WON"));
        check(g.levels(log,"uk",false).getInt("durak")==3);
        check(!g.levels(log,"sl",false).has("durak"));
        check(!g.levels(log,"uk",true).has("durak"));
        log.add(game("durak","LOST"));log.add(game("durak","LOST"));
        check(!g.levels(log,"uk",false).has("durak"));
        JSONObject lesson=game("lesson","COMPLETED").put("shared",true).put("context","joint");
        check(g.levels(separate(lesson),"uk",true).getInt("lesson")==3);
        lesson.put("help",1);
        check(!g.levels(separate(lesson),"uk",true).has("lesson"));
        JSONObject memory=game("memory","COMPLETED").put("shared",true).put("context","joint").put("correct",4).put("attempts",0);
        check(!g.levels(separate(memory),"uk",true).has("memory"));
        memory.put("attempts",1).put("correct",0).put("errors",1);
        check(!g.levels(separate(memory),"uk",true).has("memory"));
        memory.put("attempts",4).put("correct",3).put("help",1);
        check(!g.levels(separate(memory),"uk",true).has("memory"));
        memory.put("help",0);
        check(g.levels(separate(memory),"uk",true).getInt("memory")==3);
        check(!g.levels(separate(memory),"uk",false).has("memory"));
        memory.put("attempts",9);
        check(!g.levels(separate(memory),"uk",true).has("memory"));
        JSONObject puzzle=game("puzzle","COMPLETED").put("correct",2).put("attempts",2).put("errors",0);
        check(g.levels(separate(puzzle),"uk",false).getInt("puzzle")==3);
        puzzle.put("attempts",0);
        check(!g.levels(separate(puzzle),"uk",false).has("puzzle"));
        puzzle.put("attempts",2).put("errors",1);
        check(!g.levels(separate(puzzle),"uk",false).has("puzzle"));
        JSONObject music=new JSONObject().put("module","music").put("track","b").put("outcome","COMPLETED");
        check(g.recommendations(Collections.nCopies(5,music),List.of("a","b"),Set.of("a")).equals(List.of("a")));
        music.put("proof",2).put("actor","patient").put("context","media").put("outcome","CHOSEN");
        check(g.recommendations(Collections.nCopies(5,music),List.of("a","b"),Set.of()).equals(List.of("b")));
        check(g.recommendations(List.of(music),List.of("a"),Set.of()).isEmpty());
        JSONObject row=game("objects","COMPLETED").put("module","learning").put("category","objects")
            .put("responses",new JSONArray().put(new JSONObject().put("item","b").put("help",true))
                .put(new JSONObject().put("item","b").put("help",true))
                .put(new JSONObject().put("item","a").put("correct",true).put("ms",9999999)));
        check(g.item(List.of("a","c","b"),List.of(row),"objects","uk")==2);
        check(g.item(List.of("a","c","b"),List.of(row),"objects","sl")==0);
        long now=1770000000000L;
        var choice=new JSONObject().put("proof",2).put("actor","patient").put("context","menu").put("module","choice")
            .put("language","uk").put("exercise","objects").put("outcome","CHOSEN").put("at",now-172800000L);
        row.put("at",now-172800000L);
        check(g.daily(List.of("objects","music"),List.of(row),"uk",now)
                .equals(g.daily(List.of("objects","music"),List.of(),"uk",now)));
        check(g.daily(List.of("objects","music"),List.of(row,choice),"uk",now).get(0).equals("objects"));
        // A refusal is a deferral for the current day only. It must not be
        // remembered as a negative preference two days later.
        var baseline=g.daily(List.of("objects","music"),List.of(),"uk",now);
        row.put("outcome","DECLINED");
        check(g.daily(List.of("objects","music"),List.of(row),"uk",now).equals(baseline));
        row.put("at",now);
        for(String actor:List.of("demo","assistant","unknown","automatic")){
            row.put("actor",actor);
            check(g.daily(List.of("objects","music"),List.of(row),"uk",now).equals(baseline));
        }
        row.put("actor","patient");
        check(g.daily(List.of("objects","music"),List.of(row),"uk",now).get(0).equals("music"));
        // Regardless of the day's rotation, rejecting the leading offer moves it back.
        row.put("category",baseline.get(0));
        check(g.daily(List.of("objects","music"),List.of(row),"uk",now).get(1).equals(baseline.get(0)));
        check(g.daily(List.of("objects","music"),List.of(row),"sl",now)
                .equals(g.daily(List.of("objects","music"),List.of(),"sl",now)));
        var responses=Collections.nCopies(3,new LearningPolicy.Sample("A","objects","uk",2,3,0,0,0,"COMPLETED"));
        check(LearningPolicy.propose("A","objects","uk",2,3,false,responses).level==3);
        check(LearningPolicy.propose("B","objects","uk",2,3,false,responses).level==2);
        check(LearningPolicy.propose("A","objects","uk",2,3,true,responses).level==2);
        var meter=com.rehab2.rehabilitation.DirectSpeechUsage.INSTANCE;
        JSONObject first=meter.add(null,"2026-12",2,4);
        JSONObject again=meter.add(first,"2026-12",2,6);
        check(again.getLong("requests")==2&&again.getLong("characters")==10);
        check(meter.add(again,"2027-01",2,4).getLong("requests")==1);
        check(meter.add(again,"2026-12",3,4).getLong("characters")==4);
        // The real policy receives separate per-patient histories. Alternate them
        // to expose leaked state, shared/local confusion and language contamination.
        List<JSONObject> alpha=new ArrayList<>(), beta=new ArrayList<>();
        for(int i=0;i<5;i++){
            alpha.add(game("durak","WON"));
            beta.add(game("durak","LOST").put("help",2));
        }
        check(g.levels(alpha,"uk",false).getInt("durak")==3);
        check(!g.levels(beta,"uk",false).has("durak"));
        check(!g.levels(alpha,"sl",false).has("durak"));
        check(!g.levels(alpha,"uk",true).has("durak"));
        beta.clear();
        check(g.levels(alpha,"uk",false).getInt("durak")==3);
        check(!g.levels(beta,"uk",false).has("durak"));
        for(String actor:List.of("demo","joint","automatic","unknown","assistant")){
            memory.put("actor",actor).put("attempts",4);
            check(!g.levels(separate(memory),"uk",true).has("memory"));
        }
        System.out.println("PASS individual guide, separate histories, actor proof and cost counters");
    }
}
