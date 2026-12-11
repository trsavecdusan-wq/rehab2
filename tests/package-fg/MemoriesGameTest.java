import com.rehab2.rehabilitation.*;
import java.util.*;
import org.json.*;
public final class MemoriesGameTest {
 static int checks,plans;
 static final String owner="00000000-0000-0000-0000-000000000001",id="00000000-0000-0000-0000-000000000011",photo="00000000-0000-0000-0000-000000000022",hash="1".repeat(64);
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(Exception e){rejected=true;}check(rejected,"Invalid state accepted");}
 static JSONObject record(MemoriesGame g){return new JSONObject().put("module","games").put("patient",owner).put("session",id).put("generation",1).put("sequence",1)
  .put("exercise","memories").put("level",g.getLevel()).put("language","uk").put("at",1000).put("durationMs",500).put("help",0).put("pauses",0).put("outcome","COMPLETED").put("game",g.snapshot());}
 static void exercise(int level,int[] choices){
  plans++;MemoriesGame g=new MemoriesGame(level,photo,hash);int skipped=0;
  for(int step=0;step<level;step++){
   check(!g.next()&&!g.getComplete(),"Implicit progress");
   check(!g.choose(-1)&&!g.choose(g.options(step)),"Invalid option accepted");
   check(g.choose(choices[step])&&!g.choose(choices[step]),"Duplicate counted");
   if(choices[step]==g.options(step)-1)skipped++;
   check(g.getStep()==step&&!g.getComplete()&&g.getAwaitingNext(),"Selection advances without explicit Next");
   g=MemoriesGame.Companion.restore(new JSONObject(g.snapshot().toString()));
   check(g.answer(step)==choices[step]&&g.getSkipped()==skipped&&g.getResponses()==step+1-skipped,"Response/skip or unconfirmed choice lost");
   check(g.next(),"Next fails");
  }
  check(g.getComplete()&&!g.choose(0)&&!g.next(),"Terminal game changes");
  check(MemoriesGame.Companion.restore(g.snapshot()).getComplete(),"Completed game not restored");
  JSONObject v=record(g);String original=v.toString();ExerciseResult result=GameRecord.INSTANCE.validate(owner,id,v);
  check(result.getAttempts()==level&&result.getCorrect()==0&&result.getIncorrect()==0&&result.getIndependent()==0&&result.getPresentation().equals("voluntary_photo_response"),"Patient response treated as accuracy, emotion or recall");
  check(original.equals(v.toString()),"Validation mutates source");
  rejects(()->GameRecord.INSTANCE.validate("00000000-0000-0000-0000-000000000002",id,v));
  rejects(()->GameRecord.INSTANCE.validate(owner,id,new JSONObject(v.toString()).put("level",6)));
 }
 public static void main(String[] args){
  for(int a=0;a<3;a++){
   exercise(1,new int[]{a});
   for(int b=0;b<4;b++){
    exercise(2,new int[]{a,b});
    for(int c=0;c<4;c++)exercise(3,new int[]{a,b,c});
   }
  }
  MemoriesGame empty=new MemoriesGame(3,photo,hash);JSONObject source=empty.snapshot();
  rejects(()->new MemoriesGame(0,photo,hash));rejects(()->new MemoriesGame(4,photo,hash));rejects(()->new MemoriesGame(1,"not-a-uuid",hash));rejects(()->new MemoriesGame(1,photo,"bad"));
  rejects(()->MemoriesGame.Companion.restore(new JSONObject(source.toString()).put("schema",2)));
  rejects(()->MemoriesGame.Companion.restore(new JSONObject(source.toString()).put("step",3)));
  rejects(()->MemoriesGame.Companion.restore(new JSONObject(source.toString()).put("step",-1)));
  rejects(()->MemoriesGame.Companion.restore(new JSONObject(source.toString()).put("answers",new JSONArray(List.of(-1,0,-1)))));
  rejects(()->MemoriesGame.Companion.restore(new JSONObject(source.toString()).put("answers",new JSONArray(List.of(3,-1,-1)))));
  rejects(()->MemoriesGame.Companion.restore(new JSONObject(source.toString()).put("answers",new JSONArray(List.of(0,-1)))));
  rejects(()->GameRecord.INSTANCE.validate(owner,id,record(empty)));
  check(empty.choose(2)&&empty.next()&&empty.choose(3)&&empty.next()&&empty.choose(3)&&empty.next()&&empty.getResponses()==0&&empty.getSkipped()==3,"All skipped must be a valid voluntary completion");
  System.out.println("Memories: "+checks+" assertions, "+plans+" complete paths, explicit progress, skips, snapshots, isolation; no accuracy or inferred feeling");
 }
}
