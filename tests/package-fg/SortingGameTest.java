import com.rehab2.rehabilitation.*;
import java.util.*;
import org.json.*;

public final class SortingGameTest {
 static int checks;
 static String owner="00000000-0000-0000-0000-000000000001",other="00000000-0000-0000-0000-000000000002";
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(Exception e){rejected=true;}check(rejected,"Invalid state accepted");}
 static JSONObject record(SortingGame g,int serial){return new JSONObject().put("module","games").put("patient",owner).put("session",new UUID(0,100+serial).toString())
  .put("generation",1).put("sequence",1).put("exercise","sorting").put("level",g.getLevel()).put("language","uk").put("at",1000+serial)
  .put("durationMs",500).put("help",0).put("pauses",0).put("outcome","COMPLETED").put("game",g.snapshot());}
 static SortingGame finish(SortingGame g){while(!g.getComplete()){g.choose(g.getTarget());g.next();}return g;}
 public static void main(String[] args){
  int[] counts={2,2,3,4,4,6};
  for(int level=1;level<=6;level++)for(long seed=0;seed<20;seed++){
   SortingGame g=new SortingGame(level,seed);List<SortingGame.Token> baskets=new ArrayList<>(g.getBaskets());
   check(baskets.size()==counts[level-1]&&new HashSet<>(baskets).size()==baskets.size(),"Missing/duplicate baskets");
   check(!g.next()&&!g.choose(-1)&&!g.choose(baskets.size()),"Invalid controls mutate state");
   int previous=-1;
   for(int stage=0;stage<8;stage++){
    check(g.getStage()==stage&&g.getBaskets().equals(baskets),"Automatic advance or moved baskets");
    check(g.getTarget()!=previous&&g.getCard().equals(baskets.get(g.getTarget())),"Wrong/immediately repeated target");previous=g.getTarget();
    check(g.choose((g.getTarget()+1)%baskets.size())&&g.getMisses()==stage+1&&!g.getSolved(),"Wrong basket changed card");
    SortingGame unfinished=SortingGame.Companion.restore(new JSONObject(g.snapshot().toString()));
    check(unfinished.getCard().equals(g.getCard())&&unfinished.getBaskets().equals(baskets),"Unfinished card lost on restart");
    check(g.choose(g.getTarget())&&g.getSolved()&&!g.choose(g.getTarget()),"Duplicate correct selection");
    check(g.getHits()==stage+1&&g.getAttempts()==2*(stage+1),"Counts disagree");
    SortingGame resumed=SortingGame.Companion.restore(new JSONObject(g.snapshot().toString()));
    check(resumed.snapshot().toString().equals(g.snapshot().toString())&&resumed.getBaskets().equals(baskets),"Solved state lost");
    for(int i=0;i<baskets.size();i++)check(!resumed.choose(i),"Choice before explicit Next");
    check(g.next()==(stage<7)&&resumed.next()==(stage<7),"Next barrier or terminal state");
    check(resumed.snapshot().toString().equals(g.snapshot().toString()),"Continuation differs");g=resumed;
   }
   check(g.getComplete()&&!g.next()&&!g.choose(0),"Terminal immutability");JSONObject row=record(g,level);
   ExerciseResult result=GameRecord.INSTANCE.validate(owner,row.getString("session"),row);
   check(result.getCorrect()==8&&result.getIncorrect()==8&&result.getActualDurationMs()==500,"Shared measured result");
  }
  SortingGame fresh=new SortingGame(3,7);JSONObject row=record(fresh,1);
  rejects(()->GameRecord.INSTANCE.validate(owner,row.getString("session"),row));
  for(String key:Arrays.asList("level","stage","misses","schema"))rejects(()->SortingGame.Companion.restore(fresh.snapshot().put(key,-1)));
  rejects(()->SortingGame.Companion.restore(fresh.snapshot().put("stage",8)));
  rejects(()->SortingGame.Companion.restore(fresh.snapshot().put("misses",100001)));
  rejects(()->new SortingGame(0,0));rejects(()->new SortingGame(7,0));
  List<JSONObject> rows=new ArrayList<>();for(int i=0;i<3;i++)rows.add(record(finish(new SortingGame(3,i)),i));
  check(GameRecord.INSTANCE.sortingProposal(rows,owner,"uk",3)==4,"Three comparable results do not suggest one step");
  check(GameRecord.INSTANCE.sortingProposal(rows.subList(0,2),owner,"uk",3)==3,"Too few results changed level");
  check(GameRecord.INSTANCE.sortingProposal(rows,other,"uk",3)==3&&GameRecord.INSTANCE.sortingProposal(rows,owner,"sl",3)==3,"Cross owner/language evidence");
  check(GameRecord.INSTANCE.sortingProposal(rows,owner,"uk",2)==2,"Different level evidence");
  rows.get(2).put("help",1);check(GameRecord.INSTANCE.sortingProposal(rows,owner,"uk",3)==3,"Help represented as independent success");
  rows.get(2).put("help",0).put("outcome","STOPPED");check(GameRecord.INSTANCE.sortingProposal(rows,owner,"uk",3)==3,"Voluntary stop changes level");
  rows.get(2).put("outcome","COMPLETED");rows.get(2).getJSONObject("game").put("misses",1);check(GameRecord.INSTANCE.sortingProposal(rows,owner,"uk",3)==3,"Single error changes level");
  for(int i=0;i<2;i++)rows.get(i).getJSONObject("game").put("misses",100);check(GameRecord.INSTANCE.sortingProposal(rows,owner,"uk",3)==2,"Repeated difficulty not suggested");
  JSONObject valid=rows.get(0);rejects(()->GameRecord.INSTANCE.validate(other,valid.getString("session"),valid));
  rejects(()->GameRecord.INSTANCE.validate(owner,valid.getString("session"),new JSONObject(valid.toString()).put("module","learning")));
  System.out.println("Sorting: "+checks+" assertions, 120 eight-card runs, resume, explicit Next, adaptation and isolation passed");
 }
}
