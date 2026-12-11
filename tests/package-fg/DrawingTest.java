import com.rehab2.rehabilitation.*;
import com.rehab2.settings.*;
import org.json.*;
import java.util.*;
import java.nio.file.Path;

/** Tests document/lifecycle boundaries; no similarity score or patient capability is inferred. */
public final class DrawingTest {
 static int checks;
 static void check(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
 static void invalid(Runnable run){boolean rejected=false;try{run.run();}catch(IllegalArgumentException|IllegalStateException|JSONException expected){rejected=true;}check(rejected,"Invalid drawing accepted");}
 static DrawingDocument.Point point(int x,int y){return new DrawingDocument.Point(x,y);}
 static DrawingDocument.Stroke stroke(String tool,List<DrawingDocument.Point> pts){return new DrawingDocument.Stroke(tool,"blue",8,pts);}
 public static void main(String[] args)throws Exception {
  LoadLanguagePacks.initialize(Path.of(args[0]));
  for(String motif:DrawingDocument.Companion.getMotifs())for(String mode:DrawingDocument.Companion.getModes()){
   DrawingDocument d=new DrawingDocument(motif,mode,motif.equals("letter")?"Ї":"");
   List<DrawingDocument.Point> caller=new ArrayList<>(Arrays.asList(point(0,0),point(10000,10000)));
   check(d.add(stroke("pen",caller)),"Valid stroke rejected");caller.clear();check(d.getPoints()==2,"Caller mutated stored stroke");
   String snapshot=d.snapshot().toString();check(d.undo()&&d.getStrokes().isEmpty()&&d.getCanRedo(),"Undo failed");
   d=DrawingDocument.Companion.restore(d.snapshot());check(d.redo()&&d.getPoints()==2,"Redo lost after restart");
   check(d.getUndoCount()==1&&d.getRedoCount()==1,"Action counts lost");
   check(d.undo()&&d.add(stroke("line",Arrays.asList(point(10,20),point(30,40))))&&!d.getCanRedo(),"New stroke did not discard only redo branch");
   DrawingDocument restored=DrawingDocument.Companion.restore(new JSONObject(snapshot));check(restored.getStrokes().get(0).getPoints().get(1).equals(point(10000,10000)),"Coordinates changed after restore");
   for(List<DrawingDocument.Point> line:DrawingDocument.Companion.guide(motif))for(DrawingDocument.Point p:line)check(p.getX()>=0&&p.getX()<=10000&&p.getY()>=0&&p.getY()<=10000,"Guide bounds");
  }
  Random random=new Random(31);
  for(int n=0;n<100;n++)for(String tool:DrawingDocument.Companion.getTools()){
   var s=stroke(tool,Arrays.asList(point(random.nextInt(10001),random.nextInt(10001)),point(random.nextInt(10001),random.nextInt(10001))));
   for(var p:DrawingDocument.Companion.path(s))check(p.getX()>=0&&p.getX()<=10000&&p.getY()>=0&&p.getY()<=10000,"Shape path out of bounds");
  }
  DrawingDocument limit=new DrawingDocument("free","free","");var dot=stroke("pen",List.of(point(100,200)));
  for(int i=0;i<200;i++)check(limit.add(dot),"Premature stroke limit");check(!limit.add(dot),"Stroke cap not enforced");
  check(limit.undo()&&limit.add(dot),"Undo did not release stroke capacity");
  var boundedSnapshot=limit.snapshot();var tooMany=new JSONObject(boundedSnapshot.toString());tooMany.getJSONArray("strokes").put(tooMany.getJSONArray("strokes").get(0));invalid(()->DrawingDocument.Companion.restore(tooMany));
  invalid(()->new DrawingDocument("unknown","free",""));invalid(()->new DrawingDocument("letter","copy","AB"));invalid(()->new DrawingDocument.Point(-1,500));
  invalid(()->stroke("camera",List.of(point(1,1))));invalid(()->new DrawingDocument.Stroke("pen","blue",100,List.of(point(1,1))));
  var many=new ArrayList<DrawingDocument.Point>();for(int i=0;i<513;i++)many.add(point(i,i));invalid(()->stroke("pen",many));many.remove(512);
  DrawingDocument points=new DrawingDocument("line","trace","");for(int i=0;i<31;i++)check(points.add(stroke("pen",many)),"Premature point limit");check(!points.add(stroke("pen",many)),"Point limit not enforced");
  check(DrawingDocument.Companion.restore(points.snapshot()).getPoints()==15872,"Bounded document lost points");
  String owner=UUID.randomUUID().toString(),id=UUID.randomUUID().toString();
  JSONObject rec=new JSONObject().put("module","drawing").put("patient",owner).put("session",id).put("generation",3).put("sequence",1).put("at",1000)
   .put("help",0).put("pauses",1).put("outcome","PAUSED").put("durationMs",1200).put("language","uk").put("drawing",points.snapshot());
  ExerciseResult result=DrawingRecord.INSTANCE.validate(owner,id,rec);check(result.getAttempts()==0&&result.getCorrect()==0&&result.getIncorrect()==0,"Stroke count presented as language accuracy");
  check(result.getPresentation().equals("trace")&&result.getActualDurationMs()==1200,"Mode or duration lost");
  invalid(()->DrawingRecord.INSTANCE.validate(UUID.randomUUID().toString(),id,rec));
  invalid(()->DrawingRecord.INSTANCE.validate(owner,id,new JSONObject(rec.toString()).put("module","games")));
  ActivitySession session=ActivitySession.restorePaused(owner,id,"uk",3);check(session.state()==ActivitySession.State.PAUSED&&!session.resumeByPatient(UUID.randomUUID().toString()),"Unauthorized/automatic resume");
  check(session.resumeByPatient(owner),"Patient cannot resume");session.incomingCall();check(session.state()==ActivitySession.State.PAUSED,"Call did not pause activity");
  for(String language:Arrays.asList("sl","uk")){
   for(SettingsCatalog.Spec spec:SettingsCatalog.INSTANCE.getAll())if(spec.getNamespace().equals("drawing")){
    check(!SettingsReports.INSTANCE.display(spec,spec.getDefaultValue(),language,false).isBlank(),"Settings display missing");
    check(!spec.getHelp().get(language).isBlank(),"Settings help missing");
   }
  }
  JSONObject snapshot=new JSONObject().put("schema",1).put("patient",owner).put("number",99);
  for(String kind:new String[]{"state","period","session","result","observation","report","archive"})snapshot.put(kind,new JSONArray());
  rec.put("at",1582502400000L).put("updatedAt",1582588800000L).put("notes","PRIVATE_STROKES");
  snapshot.getJSONArray("result").put(new JSONObject().put("id",id).put("revision",1).put("value",rec));
  var source=com.rehab2.patient.PatientOverview.INSTANCE.source(owner,snapshot,"");
  var before=com.rehab2.patient.PatientOverview.INSTANCE.view(source,"2020-02-24","","",false,TimeZone.getTimeZone("UTC"));
  var after=com.rehab2.patient.PatientOverview.INSTANCE.view(source,"2020-02-25","","",false,TimeZone.getTimeZone("UTC"));
  check(DrawingReports.INSTANCE.rows(source,before).isEmpty()&&before.getEntries().get(0).getActualMs()==null,"Future drawing metrics in historical report");
  check(after.getUsage().getTotalMs()==null&&DrawingReports.INSTANCE.rows(source,after).size()==1,"Drawing result misrepresented as measured use");
  for(String language:Arrays.asList("sl","uk")){
   String csv=new String(DrawingReports.INSTANCE.csv(source,after,language),java.nio.charset.StandardCharsets.UTF_8);var rows=SafeCsv.read(csv);
   check(rows.size()==4&&rows.get(3).get(rows.get(1).indexOf("mode_id")).equals("trace"),"Drawing mode confused with recognition");
   check(!csv.contains("PRIVATE_STROKES")&&!rows.get(1).contains("points")&&!rows.get(1).contains("character"),"Original handwriting exported without choice");
  }
  System.out.println("Drawing: "+checks+" document, bounds, undo/redo, geometric, privacy, separate-mode and lifecycle checks passed");
 }
}
