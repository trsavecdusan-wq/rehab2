import com.rehab2.rehabilitation.*;
import java.util.*;
import org.json.*;

/** Deterministic boards, snapshot corruption, terminal behavior and explicit adaptation. */
public final class TargetGamesTest {
 static int checks;
 static String owner="00000000-0000-0000-0000-000000000001",other="00000000-0000-0000-0000-000000000002";
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(Exception e){rejected=true;}check(rejected,"Invalid state accepted");}
 static JSONObject record(TargetGame g,int serial){return new JSONObject().put("module","games").put("patient",owner).put("session",new UUID(0,100+serial).toString())
  .put("generation",1).put("sequence",1).put("exercise",g.getKind()).put("level",g.getLevel()).put("language","uk").put("at",1000+serial)
  .put("durationMs",500).put("help",0).put("pauses",0).put("outcome","COMPLETED").put("game",g.snapshot());}
 static TargetGame finish(TargetGame g){while(!g.getComplete()){for(int i=0;i<g.getSize();i++)if(g.isTarget(i)&&!g.selected(i))check(g.choose(i),"Valid target");if(g.getAwaitingNext())g.next();}return g;}
 public static void main(String[] args){
  for(String kind:Arrays.asList("bubbles","butterfly"))for(int level=1;level<=6;level++)for(long seed=0;seed<12;seed++){
   TargetGame g=new TargetGame(kind,level,seed);check(g.getSize()>=4&&g.getSize()<=20,"Board bounds");check(!g.next()&&!g.choose(-1)&&!g.choose(g.getSize()),"Invalid controls mutate state");
   int expected=kind.equals("butterfly")?1:level<=2?1:level<=4?2:3;
   for(int stage=0;stage<8;stage++){
    check(g.getStage()==stage,"Skipped or automatic stage");int count=0,miss=-1;
    for(int i=0;i<g.getSize();i++){if(g.isTarget(i))count++;else miss=i;}
    check(count==expected&&miss>=0,"Impossible board");check(g.choose(miss)&&g.getMisses()==stage+1,"Non-target choice count");
    for(int i=0;i<g.getSize();i++)if(g.isTarget(i)){check(g.choose(i)&&!g.choose(i),"Duplicate target counted");}
    check(g.getHits()==(stage+1)*expected&&g.getAttempts()==g.getHits()+g.getMisses(),"Counts disagree");
    TargetGame resumed=TargetGame.Companion.restore(new JSONObject(g.snapshot().toString()));
    check(resumed.snapshot().toString().equals(g.snapshot().toString()),"Snapshot state lost");
    for(int i=0;i<g.getSize();i++){check(g.symbol(i)==resumed.symbol(i),"Random board changed on resume");check(!resumed.choose(i),"Choice while waiting for Next");}
    check(g.next()==(stage<7)&&resumed.next()==(stage<7),"Explicit next or terminal changed");
    check(g.snapshot().toString().equals(resumed.snapshot().toString()),"Continuation differs");g=resumed;
   }
   check(g.getComplete()&&!g.next()&&!g.choose(0),"Terminal immutability");JSONObject row=record(g,level);
   ExerciseResult result=GameRecord.INSTANCE.validate(owner,row.getString("session"),row);
   check(result.getCorrect()==expected*8&&result.getIncorrect()==8&&result.getActualDurationMs()==500,"Shared result metrics");
  }
  for(String kind:Arrays.asList("bubbles","butterfly")){
   TargetGame fresh=new TargetGame(kind,3,7);JSONObject row=record(fresh,1);
   rejects(()->GameRecord.INSTANCE.validate(owner,row.getString("session"),row));
   rejects(()->TargetGame.Companion.restore(fresh.snapshot().put("stage",8)));
   rejects(()->TargetGame.Companion.restore(fresh.snapshot().put("misses",-1)));
   rejects(()->TargetGame.Companion.restore(fresh.snapshot().put("picked",new JSONArray(Arrays.asList(99)))));
   rejects(()->TargetGame.Companion.restore(fresh.snapshot().put("picked",new JSONArray(Arrays.asList(0,0)))));
   List<JSONObject> rows=new ArrayList<>();for(int i=0;i<3;i++)rows.add(record(finish(new TargetGame(kind,3,i)),i));
   check(GameRecord.INSTANCE.targetProposal(rows,owner,kind,"uk",3)==4,"Three comparable rounds do not suggest one step");
   check(GameRecord.INSTANCE.targetProposal(rows.subList(0,2),owner,kind,"uk",3)==3,"Too few rounds changed difficulty");
   check(GameRecord.INSTANCE.targetProposal(rows,other,kind,"uk",3)==3&&GameRecord.INSTANCE.targetProposal(rows,owner,kind,"sl",3)==3,"Cross profile/language evidence");
   check(GameRecord.INSTANCE.targetProposal(rows,owner,kind.equals("bubbles")?"butterfly":"bubbles","uk",3)==3,"Different activity evidence");
   rows.get(2).put("help",1);check(GameRecord.INSTANCE.targetProposal(rows,owner,kind,"uk",3)==3,"Help represented as independent success");
   rows.get(2).put("help",0).put("outcome","STOPPED");check(GameRecord.INSTANCE.targetProposal(rows,owner,kind,"uk",3)==3,"Voluntary stop changes level");
   rows.get(2).put("outcome","COMPLETED");rows.get(2).getJSONObject("game").put("misses",1);check(GameRecord.INSTANCE.targetProposal(rows,owner,kind,"uk",3)==3,"One wrong choice changes level");
   for(int i=0;i<2;i++)rows.get(i).getJSONObject("game").put("misses",100);check(GameRecord.INSTANCE.targetProposal(rows,owner,kind,"uk",3)==2,"Repeated difficulty not suggested");
   JSONObject valid=rows.get(0);rejects(()->GameRecord.INSTANCE.validate(other,valid.getString("session"),valid));
   rejects(()->GameRecord.INSTANCE.validate(owner,valid.getString("session"),new JSONObject(valid.toString()).put("module","learning")));
  }
  rejects(()->new TargetGame("unknown",1,0));rejects(()->new TargetGame("bubbles",7,0));
  System.out.println("Target games: "+checks+" deterministic assertions across 144 eight-board runs and adaptation/isolation cases passed");
 }
}
