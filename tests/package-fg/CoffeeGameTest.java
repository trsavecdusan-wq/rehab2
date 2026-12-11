import com.rehab2.rehabilitation.*;
import java.util.*;
import org.json.*;
public final class CoffeeGameTest {
 static int checks;
 static String owner="00000000-0000-0000-0000-000000000001",id="00000000-0000-0000-0000-000000000011";
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(Exception e){rejected=true;}check(rejected,"Invalid state accepted");}
 static JSONObject record(CoffeeGame g){return new JSONObject().put("module","games").put("patient",owner).put("session",id).put("generation",1).put("sequence",1)
  .put("exercise","coffee").put("level",g.getLevel()).put("language","uk").put("at",1000).put("durationMs",500).put("help",0).put("pauses",0).put("outcome","COMPLETED").put("game",g.snapshot());}
 public static void main(String[] args){
  int plans=0;
  for(int level=1;level<=3;level++)for(int a=0;a<=level;a++)for(int b=0;b<=level;b++)for(int c=0;c<=level;c++){
   plans++;CoffeeGame g=new CoffeeGame(level);check(g.getOptions()==level+1&&!g.next()&&!g.confirm()&&!g.back(),"Implicit choice/confirmation");
   int[] choices={a,b,c};
   for(int step=0;step<3;step++){
    check(!g.choose(-1)&&!g.choose(level+1),"Invalid option accepted");
    check(g.choose(choices[step])&&!g.choose(choices[step]),"Duplicate counted");
    check(g.getStep()==step&&!g.getComplete(),"Selection advanced by itself");
    g=CoffeeGame.Companion.restore(new JSONObject(g.snapshot().toString()));
    check(g.choice(step)==choices[step]&&g.getStep()==step,"Restart loses unconfirmed choice");
    check(g.next(),"Chosen step not advanced explicitly");
   }
   check(g.getStep()==3&&!g.getComplete()&&!g.choose(0)&&!g.next(),"Review implicitly confirms");
   check(g.back()&&g.getStep()==2&&g.choose((c+1)%g.getOptions()),"Cannot revise own choice");
   check(g.getSelections()==4&&g.getRevisions()==1&&g.next(),"Revision counted as error");
   g=CoffeeGame.Companion.restore(new JSONObject(g.snapshot().toString()));
   check(g.getStep()==3&&g.choice(0)==a&&g.choice(1)==b&&g.choice(2)==(c+1)%g.getOptions(),"Review lost earlier options");
   check(g.confirm()&&g.getComplete()&&!g.confirm()&&!g.back()&&!g.choose(0)&&!g.next(),"Terminal game can change");
   JSONObject v=record(g);String original=v.toString();ExerciseResult result=GameRecord.INSTANCE.validate(owner,id,v);
   check(result.getAttempts()==4&&result.getCorrect()==0&&result.getIncorrect()==0&&result.getIndependent()==0&&result.getPresentation().equals("voluntary_cafe_plan"),"Personal choice scored as correct/incorrect or recall");
   check(v.toString().equals(original),"Validation mutates source");
   rejects(()->GameRecord.INSTANCE.validate("00000000-0000-0000-0000-000000000002",id,v));
   rejects(()->GameRecord.INSTANCE.validate(owner,id,new JSONObject(v.toString()).put("level",6)));
   check(CoffeeGame.Companion.restore(g.snapshot()).getComplete(),"Confirmed plan lost");
  }
  CoffeeGame empty=new CoffeeGame(1);JSONObject source=empty.snapshot();
  rejects(()->new CoffeeGame(0));rejects(()->new CoffeeGame(4));
  rejects(()->CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("schema",2)));
  rejects(()->CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("step",3)));
  rejects(()->CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("complete",true)));
  rejects(()->CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("selections",100001)));
  rejects(()->CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("revisions",-1)));
  rejects(()->CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("choices",new JSONArray(List.of(-1,0,-1))).put("selections",1)));
  rejects(()->CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("choices",new JSONArray(List.of(2,-1,-1))).put("selections",1)));
  rejects(()->CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("choices",new JSONArray(List.of(0,-1))).put("selections",1)));
  rejects(()->GameRecord.INSTANCE.validate(owner,id,record(empty)));
  CoffeeGame bounded=CoffeeGame.Companion.restore(new JSONObject(source.toString()).put("choices",new JSONArray(List.of(0,-1,-1))).put("selections",100000).put("revisions",99999));
  check(!bounded.choose(1)&&bounded.choice(0)==0&&bounded.next(),"Bounded history overflows or prevents explicit next");
  System.out.println("Coffee: "+checks+" assertions, "+plans+" complete plans, voluntary revision, explicit review, snapshots, bounds and isolation; no accuracy score");
 }
}
