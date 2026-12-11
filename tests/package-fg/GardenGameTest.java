import com.rehab2.rehabilitation.*;
import java.util.*;
import org.json.*;

public final class GardenGameTest {
 static int checks;
 static String owner="00000000-0000-0000-0000-000000000001",other="00000000-0000-0000-0000-000000000002";
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(Exception e){rejected=true;}check(rejected,"Invalid state accepted");}
 static JSONObject record(GardenGame g,int serial){return new JSONObject().put("module","games").put("patient",owner).put("session",new UUID(0,100+serial).toString())
  .put("generation",1).put("sequence",1).put("exercise","garden").put("level",g.getLevel()).put("language","uk").put("at",1000+serial)
  .put("durationMs",500).put("help",0).put("pauses",0).put("outcome","COMPLETED").put("game",g.snapshot());}
 static GardenGame finish(GardenGame g){for(int i=0;i<g.getSize();i++){g.select(i);for(int step=g.stage(i);step<3;step++)g.care(step);}return g;}
 public static void main(String[] args){
  for(int level=1;level<=6;level++)for(int seed=0;seed<20;seed++){
   GardenGame g=new GardenGame(level);check(g.getSize()==level&&!g.getComplete()&&!g.care(0),"Implicit bed selection");
   check(!g.select(-1)&&!g.select(level)&&!g.care(3),"Invalid selection changed state");
   List<Integer> beds=new ArrayList<>();for(int i=0;i<level;i++)beds.add(i);Collections.shuffle(beds,new Random(seed));
   int expected=0,misses=0;
   for(int step=0;step<3;step++)for(int index:beds){
    check(g.select(index)&&g.getSelection()==index,"Patient bed order lost");
    check(g.care((step+1)%3)&&g.stage(index)==step,"Wrong care advanced bed");misses++;
    check(g.getOtherActions()==misses&&g.getSteps()==expected,"Incorrect measured sequence");
    GardenGame restored=GardenGame.Companion.restore(new JSONObject(g.snapshot().toString()));
    check(restored.snapshot().toString().equals(g.snapshot().toString()),"Bed or selected control lost on resume");
    check(restored.care(step)&&restored.stage(index)==step+1,"Expected care failed");expected++;
    check(restored.getSteps()==expected&&restored.getAttempts()==expected+misses,"Care count drift");g=restored;
   }
   check(g.getComplete()&&g.getBouquets()==level&&!g.care(0)&&!g.select(0),"Completed garden mutated");
   JSONObject row=record(g,level);ExerciseResult result=GameRecord.INSTANCE.validate(owner,row.getString("session"),row);
   check(result.getCorrect()==level*3&&result.getIncorrect()==level*3&&result.getActualDurationMs()==500,"Wrong result semantics");
  }
  GardenGame fresh=new GardenGame(2);JSONObject row=record(fresh,1);
  rejects(()->GameRecord.INSTANCE.validate(owner,row.getString("session"),row));
  for(String key:Arrays.asList("level","otherActions","schema"))rejects(()->GardenGame.Companion.restore(fresh.snapshot().put(key,-1)));
  rejects(()->GardenGame.Companion.restore(fresh.snapshot().put("selection",2)));
  rejects(()->GardenGame.Companion.restore(fresh.snapshot().put("selection",-2)));
  rejects(()->GardenGame.Companion.restore(fresh.snapshot().put("stages",new JSONArray(List.of(0,4)))));
  rejects(()->GardenGame.Companion.restore(fresh.snapshot().put("stages",new JSONArray(List.of(0)))));
  rejects(()->new GardenGame(0));rejects(()->new GardenGame(7));
  GardenGame partial=new GardenGame(2);partial.select(0);partial.care(0);partial.care(1);partial.care(2);
  check(!partial.care(0)&&!partial.getComplete()&&partial.stage(1)==0,"Completed bed restarted or other bed auto-selected");
  List<JSONObject> rows=new ArrayList<>();for(int i=0;i<3;i++)rows.add(record(finish(new GardenGame(3)),i));
  check(GameRecord.INSTANCE.gardenProposal(rows,owner,"uk",3)==4,"Comparable results do not suggest one more bed");
  check(GameRecord.INSTANCE.gardenProposal(rows.subList(0,2),owner,"uk",3)==3,"Too few results changed size");
  check(GameRecord.INSTANCE.gardenProposal(rows,other,"uk",3)==3&&GameRecord.INSTANCE.gardenProposal(rows,owner,"sl",3)==3,"Cross owner/language evidence");
  rows.get(2).put("help",1);check(GameRecord.INSTANCE.gardenProposal(rows,owner,"uk",3)==3,"Help represented as independent success");
  rows.get(2).put("help",0).put("outcome","STOPPED");check(GameRecord.INSTANCE.gardenProposal(rows,owner,"uk",3)==3,"Voluntary stop changes size");
  rows.get(2).put("outcome","COMPLETED");rows.get(2).getJSONObject("game").put("otherActions",1);check(GameRecord.INSTANCE.gardenProposal(rows,owner,"uk",3)==3,"Single error changes size");
  for(int i=0;i<2;i++)rows.get(i).getJSONObject("game").put("otherActions",100);check(GameRecord.INSTANCE.gardenProposal(rows,owner,"uk",3)==2,"Repeated difficulty not suggested");
  JSONObject valid=rows.get(0);rejects(()->GameRecord.INSTANCE.validate(other,valid.getString("session"),valid));
  System.out.println("Garden: "+checks+" assertions, 120 patient-ordered gardens, snapshots, cues and adaptation isolation passed");
 }
}
