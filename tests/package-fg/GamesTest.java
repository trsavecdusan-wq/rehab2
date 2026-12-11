import com.rehab2.rehabilitation.*;
import java.util.*;
import org.json.*;

public final class GamesTest {
 static int checks;
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static void rejects(Runnable run){boolean rejected=false;try{run.run();}catch(Exception e){rejected=true;}check(rejected,"Invalid state accepted");}
 static String owner="00000000-0000-0000-0000-000000000001",other="00000000-0000-0000-0000-000000000002";
 static JSONObject record(MemoryGame g,int serial){return new JSONObject().put("module","games").put("patient",owner).put("session",new UUID(0,100+serial).toString())
  .put("generation",1).put("sequence",1).put("exercise","memory").put("level",g.getPairs()).put("language","uk").put("at",1000+serial)
  .put("durationMs",500).put("help",0).put("pauses",0).put("outcome","COMPLETED").put("game",g.snapshot());}
 static MemoryGame solved(int pairs,long seed){MemoryGame g=new MemoryGame(pairs,seed);for(int symbol=0;symbol<pairs;symbol++)for(int i=0;i<g.getSize();i++)if(g.symbol(i)==symbol)check(g.choose(i),"Valid pair choice");return g;}
 public static void main(String[] args){
  for(int pairs=2;pairs<=6;pairs++)for(long seed=0;seed<30;seed++){
   MemoryGame g=new MemoryGame(pairs,seed);check(g.getSize()==pairs*2,"Memory board size");
   check(g.choose(0)&&!g.choose(0),"Duplicate ignored");int mismatch=1;while(g.symbol(mismatch)==g.symbol(0))mismatch++;
   check(g.choose(mismatch)&&g.getAwaitingNext()&&g.getMisses()==1,"Mismatch waits for patient");
   for(int i=0;i<g.getSize();i++)check(!g.choose(i),"No third choice while pair visible");
   MemoryGame restored=MemoryGame.Companion.restore(new JSONObject(g.snapshot().toString()));
   check(restored.getAwaitingNext()&&restored.visible(0)&&restored.visible(mismatch),"Snapshot preserves pair");
   check(restored.next()&&!restored.next()&&!restored.visible(0),"Explicit next only");
   MemoryGame complete=solved(pairs,seed);check(complete.getComplete()&&complete.getAttempts()==pairs&&complete.getMisses()==0,"Pairs measured");
   check(!complete.choose(0)&&MemoryGame.Companion.restore(complete.snapshot()).getComplete(),"Terminal game immutable");
  }
  rejects(()->MemoryGame.Companion.restore(new JSONObject("{schema:1,pairs:99}")));
  MemoryGame one=new MemoryGame(2,5);JSONObject bad=one.snapshot().put("cards",new JSONArray(Arrays.asList(0,0,0,1)));rejects(()->MemoryGame.Companion.restore(bad));
  for(int level=1;level<=6;level++)for(long seed=0;seed<60;seed++){
   FallingBlocks g=new FallingBlocks(level,seed);check(g.getColumns()>=4&&g.getColumns()<=10&&g.getRows()>=6&&g.getRows()<=20,"Bounded board");
   Random r=new Random(seed);int count=0;
   while(!g.getFinished()&&count++<200){
    if(r.nextBoolean())g.rotate();g.move(r.nextInt(3)-1);
    JSONObject before=g.snapshot();FallingBlocks clone=FallingBlocks.Companion.restore(new JSONObject(before.toString()));
    check(g.landing()==clone.landing(),"Landing survives resume");
    if(r.nextBoolean()){g.drop();clone.drop();}else{g.down();clone.down();}
    check(g.snapshot().toString().equals(clone.snapshot().toString()),"Deterministic continuation");
    for(int row=0;row<g.getRows();row++)for(int col=0;col<g.getColumns();col++)check(g.cell(col,row)>=0&&g.cell(col,row)<=6,"Cell bounds");
   }
   check(g.getFinished()&&g.getPlaced()<=12,"Finite round");check(!g.drop()&&!g.down()&&!g.rotate()&&!g.move(1),"No changes after finish");
   check(FallingBlocks.Companion.restore(g.snapshot()).getFinished(),"Terminal blocks restore");
  }
  rejects(()->FallingBlocks.Companion.restore(new FallingBlocks(1,1).snapshot().put("x",-1)));
  rejects(()->FallingBlocks.Companion.restore(new FallingBlocks(1,1).snapshot().put("board",new JSONArray())));
  List<JSONObject> records=new ArrayList<>();for(int i=0;i<3;i++)records.add(record(solved(2,i),i));
  for(JSONObject v:records){ExerciseResult result=GameRecord.INSTANCE.validate(owner,v.getString("session"),v);check(result.getCorrect()==2&&result.getActualDurationMs()==500,"Shared result contract");}
  check(GameRecord.INSTANCE.memoryProposal(records,owner,"uk",2)==3,"Three comparable games suggest one step");
  check(GameRecord.INSTANCE.memoryProposal(records.subList(0,2),owner,"uk",2)==2,"Two games do not adapt");
  check(GameRecord.INSTANCE.memoryProposal(records,owner,"sl",2)==2&&GameRecord.INSTANCE.memoryProposal(records,other,"uk",2)==2,"Language/profile isolation");
  records.get(2).put("help",1);check(GameRecord.INSTANCE.memoryProposal(records,owner,"uk",2)==2,"Helped game not independent evidence");
  records.get(2).put("help",0).put("outcome","STOPPED");check(GameRecord.INSTANCE.memoryProposal(records,owner,"uk",2)==2,"Voluntary stop does not lower level");
  JSONObject rec=records.get(0);rejects(()->GameRecord.INSTANCE.validate(other,rec.getString("session"),rec));
  rejects(()->GameRecord.INSTANCE.validate(owner,new UUID(0,999).toString(),rec));
  rejects(()->GameRecord.INSTANCE.validate(owner,rec.getString("session"),new JSONObject(rec.toString()).put("module","learning")));
  ActivitySession session=new ActivitySession(owner,UUID.randomUUID().toString(),"uk");long old=session.generation();
  check(session.accept(owner,old)&&session.start(owner,session.generation()),"Explicit start");old=session.generation();session.incomingCall();
  check(!session.resultAllowed(owner,old)&&session.state()==ActivitySession.State.PAUSED,"Call invalidates old controls");
  check(!session.resumeByPatient(other)&&session.resumeByPatient(owner),"Patient-owned resume");session.stop();check(!session.resumeByPatient(owner),"Stop terminal");
  System.out.println("Games: "+checks+" checks passed");
 }
}
