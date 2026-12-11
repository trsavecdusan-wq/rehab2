import com.rehab2.rehabilitation.*;
import com.rehab2.settings.*;
import com.rehab2.patient.*;
import java.util.*;
import org.json.*;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

public final class PhotoPuzzleTest {
 static int checks;
 static final String owner="00000000-0000-0000-0000-000000000001",photo="00000000-0000-0000-0000-000000000002",hash="1".repeat(64);
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(Exception e){rejected=true;}check(rejected,"Invalid state accepted");}
 static PhotoPuzzle finish(PhotoPuzzle g){for(int i:g.getOrder())if(!g.placed(i)){check(g.select(i)&&g.place(i),"Valid placement");}return g;}
 static JSONObject record(PhotoPuzzle g,int serial){return new JSONObject().put("module","games").put("patient",owner).put("session",new UUID(0,100+serial).toString())
  .put("generation",1).put("sequence",1).put("exercise","puzzle").put("level",g.getLevel()).put("language","uk").put("at",1000+serial).put("updatedAt",2000+serial)
  .put("durationMs",500).put("help",0).put("pauses",0).put("outcome","COMPLETED").put("game",g.snapshot());}
 public static void main(String[] args)throws Exception {
  LoadLanguagePacks.initialize(Path.of(args[0]));int[] sizes={2,4,6,9,12,16};
  for(int level=1;level<=6;level++)for(long seed=0;seed<20;seed++){
   PhotoPuzzle g=new PhotoPuzzle(level,photo,hash,seed);check(g.getSize()==sizes[level-1]&&new HashSet<>(g.getOrder()).size()==g.getSize(),"Grid or pieces invalid");
   check(!g.place(0)&&!g.select(-1)&&!g.select(g.getSize()),"Invalid selection changed model");
   check(g.select(0)&&!g.select(0)&&g.place(1)&&g.getSelection()==0&&g.getMisses()==1,"Wrong placement must keep piece");
   PhotoPuzzle resumed=PhotoPuzzle.Companion.restore(new JSONObject(g.snapshot().toString()));
   check(resumed.getSelection()==0&&resumed.getOrder().equals(g.getOrder()),"Selection/order lost on reopen");
   check(resumed.place(0)&&resumed.getSelection()==-1&&!resumed.select(0),"Duplicate placed piece");
   g=finish(resumed);check(g.getHits()==g.getSize()&&g.getAttempts()==g.getSize()+1&&g.getComplete(),"Metrics or completion");
   check(!g.select(0)&&!g.place(0)&&PhotoPuzzle.Companion.restore(g.snapshot()).getComplete(),"Terminal state changed");
   JSONObject v=record(g,level);ExerciseResult result=GameRecord.INSTANCE.validate(owner,v.getString("session"),v);
   check(result.getCorrect()==g.getSize()&&result.getIncorrect()==1&&result.getPresentation().equals("photo_tile_placement"),"Misclassified result");
  }
  PhotoPuzzle fresh=new PhotoPuzzle(1,photo,hash,1);
  rejects(()->PhotoPuzzle.Companion.restore(fresh.snapshot().put("placed",new JSONArray(Arrays.asList(0,0)))));
  rejects(()->PhotoPuzzle.Companion.restore(fresh.snapshot().put("placed",new JSONArray(Arrays.asList(4)))));
  rejects(()->PhotoPuzzle.Companion.restore(fresh.snapshot().put("selection",2)));
  rejects(()->PhotoPuzzle.Companion.restore(fresh.snapshot().put("photo","../../private")));
  rejects(()->PhotoPuzzle.Companion.restore(fresh.snapshot().put("fingerprint","raw filename")));
  JSONObject unfinished=record(fresh,1);rejects(()->GameRecord.INSTANCE.validate(owner,unfinished.getString("session"),unfinished));
  List<JSONObject> rows=new ArrayList<>();for(int i=0;i<3;i++)rows.add(record(finish(new PhotoPuzzle(2,photo,hash,i)),i));
  check(GameRecord.INSTANCE.puzzleProposal(rows,owner,"uk",2,photo,hash)==3,"Comparable results do not suggest one step");
  check(GameRecord.INSTANCE.puzzleProposal(rows,photo,"uk",2,photo,hash)==2&&GameRecord.INSTANCE.puzzleProposal(rows,owner,"sl",2,photo,hash)==2,"Owner/language crossed");
  check(GameRecord.INSTANCE.puzzleProposal(rows,owner,"uk",2,owner,hash)==2&&GameRecord.INSTANCE.puzzleProposal(rows,owner,"uk",2,photo,"2".repeat(64))==2,"Changed photo evidence reused");
  rows.get(2).put("help",1);check(GameRecord.INSTANCE.puzzleProposal(rows,owner,"uk",2,photo,hash)==2,"Helped task treated as independent");
  rows.get(2).put("help",0).put("outcome","STOPPED");check(GameRecord.INSTANCE.puzzleProposal(rows,owner,"uk",2,photo,hash)==2,"Refusal changes level");
  rows.get(2).put("outcome","COMPLETED").getJSONObject("game").put("misses",1);check(GameRecord.INSTANCE.puzzleProposal(rows,owner,"uk",2,photo,hash)==2,"One error changed level");
  for(int i=0;i<2;i++)rows.get(i).getJSONObject("game").put("misses",5);check(GameRecord.INSTANCE.puzzleProposal(rows,owner,"uk",2,photo,hash)==1,"Repeated difficulty not suggested");
  JSONObject value=rows.get(0);String id=value.getString("session");JSONObject snapshot=new JSONObject().put("schema",1).put("patient",owner).put("number",99);
  for(String kind:new String[]{"state","period","session","result","observation","report","archive"})snapshot.put(kind,new JSONArray());
  snapshot.getJSONArray("result").put(new JSONObject().put("id",id).put("revision",1).put("value",value));
  var source=PatientOverview.INSTANCE.source(owner,snapshot,"");var view=PatientOverview.INSTANCE.view(source,"2026-01-01","","",false,TimeZone.getTimeZone("UTC"));
  for(String language:Arrays.asList("sl","uk")){
   String csv=new String(GameReports.INSTANCE.csv(source,view,language),StandardCharsets.UTF_8);var data=SafeCsv.read(csv);var fields=data.get(1);var row=data.get(3);
   check(data.get(0).get(1).equals("7")&&row.get(fields.indexOf("placed_photo_tiles")).equals("4")&&row.get(fields.indexOf("other_tile_placements")).equals("5"),"Wrong puzzle fields");
   check(row.get(fields.indexOf("matched_pairs")).isEmpty()&&row.get(fields.indexOf("target_hits")).isEmpty(),"Task metrics mixed");
   check(!csv.contains(photo)&&!csv.contains(hash)&&!csv.contains("seed"),"Private photo metadata exported");
  }
  System.out.println("Photo puzzle: "+checks+" assertions across 120 deterministic games, persistence, task semantics, adaptation and private export checks passed");
 }
}
