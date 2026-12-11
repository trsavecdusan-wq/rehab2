import com.rehab2.rehabilitation.*;
import com.rehab2.settings.*;
import com.rehab2.patient.*;
import org.json.*;
import java.util.*;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

public final class GameReportsTest {
 static int checks;
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static String owner="00000000-0000-0000-0000-000000000001",id="00000000-0000-0000-0000-000000000005";
 static JSONObject snapshot(JSONObject game){JSONObject s=new JSONObject().put("schema",1).put("patient",owner).put("number",99);
  for(String kind:new String[]{"state","period","session","result","observation","report","archive"})s.put(kind,new JSONArray());
  s.getJSONArray("result").put(new JSONObject().put("id",id).put("revision",1).put("value",game));return s;}
 static PatientOverview.View view(PatientOverview.Source s,String date,String category){return PatientOverview.INSTANCE.view(s,date,"",category,false,TimeZone.getTimeZone("UTC"));}
 public static void main(String[] args)throws Exception {
  LoadLanguagePacks.initialize(Path.of(args[0]));MemoryGame m=new MemoryGame(2,7);m.choose(0);
  JSONObject rec=new JSONObject().put("module","games").put("patient",owner).put("session",id).put("exercise","memory").put("language","uk")
   .put("generation",3).put("sequence",1).put("level",2).put("at",1582502400000L).put("updatedAt",1582588800000L).put("durationMs",1234)
   .put("help",0).put("pauses",1).put("outcome","PAUSED").put("game",m.snapshot()).put("notes","PRIVATE_NOTE").put("token","DO_NOT_EXPORT");
  var source=PatientOverview.INSTANCE.source(owner,snapshot(rec),"");var before=view(source,"2020-02-24","");var after=view(source,"2020-02-25","");
  check(before.getEntries().size()==1&&before.getEntries().get(0).getActualMs()==null,"Future duration leaked into historical timeline");
  check(GameReports.INSTANCE.rows(source,before).isEmpty(),"Future stored metrics included");
  var rows=GameReports.INSTANCE.rows(source,after);check(rows.size()==1&&rows.get(0).getDuration()==1234L,"Known snapshot omitted");
  check(after.getUsage().getTotalMs()==null,"Game duration invented measured use");
  check(after.getEntries().get(0).getActualMs()==1234L,"Known game duration missing from timeline");
  check(GameReports.INSTANCE.rows(source,view(source,"2020-02-25","health")).isEmpty(),"Activity ignores category filter");
  var legacy=PatientOverview.INSTANCE.source(owner,snapshot(new JSONObject(rec.toString()).put("updatedAt",JSONObject.NULL)),"");
  check(GameReports.INSTANCE.rows(legacy,view(legacy,"2026-01-01","")).isEmpty(),"Unknown 908 snapshot chronology invented");
  check(view(legacy,"2026-01-01","").getEntries().get(0).getActualMs()==null,"Unknown chronology counted duration");
  for(String language:Arrays.asList("sl","uk")){
   String csv=new String(GameReports.INSTANCE.csv(source,after,language),StandardCharsets.UTF_8);var data=SafeCsv.read(csv);var fields=data.get(1);
   check(data.size()==4&&data.get(3).get(fields.indexOf("duration_ms")).equals("1234"),"Stable machine duration");
   check(data.get(3).get(fields.indexOf("outcome_id")).equals("PAUSED")&&data.get(3).get(fields.indexOf("language")).equals("uk"),"Stable outcome/language");
   check(!csv.contains("PRIVATE_NOTE")&&!csv.contains("DO_NOT_EXPORT")&&!fields.contains("cards")&&!csv.contains("seed"),"Private payload leaked");
   var summary=GameReports.INSTANCE.summary(rows.get(0),language,TimeZone.getTimeZone("UTC"));
   check(!summary.isEmpty(),"Localized detail empty");
   String languageLabel=summary.stream().filter(x->x.getFirst().equals("gameReport.language")).findFirst().orElseThrow().getSecond();
   check(languageLabel.equals(L10n.INSTANCE.languageName("uk",language)),"Game language label ignores document language");
   if(language.equals("sl"))check(languageLabel.codePoints().noneMatch(c->c>=0x0400&&c<=0x04ff),"Cyrillic language label leaked into Slovenian report");
  }
  JSONObject invalid=new JSONObject(rec.toString()).put("patient",UUID.randomUUID().toString());var bad=PatientOverview.INSTANCE.source(owner,snapshot(invalid),"");
  check(view(bad,"2020-02-25","").getInvalidSources()==1&&GameReports.INSTANCE.rows(bad,view(bad,"2020-02-25","")).isEmpty(),"Wrong patient game included");
  invalid=new JSONObject(rec.toString()).put("exercise","unknown");bad=PatientOverview.INSTANCE.source(owner,snapshot(invalid),"");check(view(bad,"2020-02-25","").getInvalidSources()==1,"Malformed game blocks whole overview");
  for(String kind:Arrays.asList("bubbles","butterfly")){
   TargetGame target=new TargetGame(kind,2,7);int correct=-1,wrong=-1;for(int i=0;i<target.getSize();i++){if(target.isTarget(i))correct=i;else wrong=i;}
   target.choose(wrong);target.choose(correct);
   JSONObject targetRow=new JSONObject(rec.toString()).put("exercise",kind).put("game",target.snapshot());
   var targetSource=PatientOverview.INSTANCE.source(owner,snapshot(targetRow),"");var targetView=view(targetSource,"2020-02-25","");
   check(GameReports.INSTANCE.rows(targetSource,targetView).size()==1,"Target activity omitted");
   for(String language:Arrays.asList("sl","uk")){
    var data=SafeCsv.read(new String(GameReports.INSTANCE.csv(targetSource,targetView,language),StandardCharsets.UTF_8));var fields=data.get(1);var row=data.get(3);
    check(data.get(0).get(1).equals("7"),"New column contract not versioned");
    check(row.get(fields.indexOf("target_hits")).equals("1")&&row.get(fields.indexOf("non_target_choices")).equals("1"),"Target metrics lost");
    check(row.get(fields.indexOf("matched_pairs")).isEmpty()&&row.get(fields.indexOf("mismatched_pairs")).isEmpty()&&row.get(fields.indexOf("placed_shapes")).isEmpty(),"Mixed task metrics");
    var labels=GameReports.INSTANCE.summary(GameReports.INSTANCE.rows(targetSource,targetView).get(0),language,TimeZone.getTimeZone("UTC"));
    check(labels.stream().anyMatch(x->x.getFirst().equals("gameReport.targetHits"))&&labels.stream().noneMatch(x->x.getFirst().equals("gameReport.pairs")),"Wrong task presented");
   }
  }
  SortingGame sorting=new SortingGame(2,7);sorting.choose((sorting.getTarget()+1)%sorting.getBaskets().size());sorting.choose(sorting.getTarget());
  JSONObject sortingRow=new JSONObject(rec.toString()).put("exercise","sorting").put("game",sorting.snapshot());
  var sorted=PatientOverview.INSTANCE.source(owner,snapshot(sortingRow),"");var sortedView=view(sorted,"2020-02-25","");
  for(String language:Arrays.asList("sl","uk")){
   var data=SafeCsv.read(new String(GameReports.INSTANCE.csv(sorted,sortedView,language),StandardCharsets.UTF_8));var fields=data.get(1);var row=data.get(3);
   check(data.get(0).get(1).equals("7"),"Sorting CSV not versioned");
   check(row.get(fields.indexOf("sorted_cards")).equals("1")&&row.get(fields.indexOf("other_basket_choices")).equals("1"),"Sorting metrics lost");
   for(String field:Arrays.asList("matched_pairs","target_hits","placed_photo_tiles","placed_shapes"))check(row.get(fields.indexOf(field)).isEmpty(),"Different activity metric invented");
   var labels=GameReports.INSTANCE.summary(GameReports.INSTANCE.rows(sorted,sortedView).get(0),language,TimeZone.getTimeZone("UTC"));
   check(labels.stream().anyMatch(x->x.getFirst().equals("gameReport.sortedCards"))&&labels.stream().anyMatch(x->x.getFirst().equals("gameReport.otherBaskets")),"Sorting detail missing");
  }
  GardenGame garden=new GardenGame(2);garden.select(1);garden.care(1);garden.care(0);
  JSONObject gardenRow=new JSONObject(rec.toString()).put("exercise","garden").put("game",garden.snapshot());
  var grown=PatientOverview.INSTANCE.source(owner,snapshot(gardenRow),"");var grownView=view(grown,"2020-02-25","");
  for(String language:Arrays.asList("sl","uk")){
   var data=SafeCsv.read(new String(GameReports.INSTANCE.csv(grown,grownView,language),StandardCharsets.UTF_8));var fields=data.get(1);var row=data.get(3);
   check(data.get(0).get(1).equals("7"),"Garden CSV not versioned");
   check(row.get(fields.indexOf("garden_care_steps")).equals("1")&&row.get(fields.indexOf("garden_other_actions")).equals("1"),"Garden metrics lost");
   for(String field:Arrays.asList("matched_pairs","target_hits","sorted_cards","placed_photo_tiles","placed_shapes"))check(row.get(fields.indexOf(field)).isEmpty(),"Invented independent task result");
   var labels=GameReports.INSTANCE.summary(GameReports.INSTANCE.rows(grown,grownView).get(0),language,TimeZone.getTimeZone("UTC"));
   check(labels.stream().anyMatch(x->x.getFirst().equals("gameReport.gardenSteps"))&&labels.stream().anyMatch(x->x.getFirst().equals("gameReport.gardenOther")),"Garden detail missing");
  }
  CoffeeGame coffee=new CoffeeGame(2);coffee.choose(0);coffee.choose(1);coffee.next();
  JSONObject coffeeRow=new JSONObject(rec.toString()).put("exercise","coffee").put("game",coffee.snapshot());
  var planned=PatientOverview.INSTANCE.source(owner,snapshot(coffeeRow),"");var plannedView=view(planned,"2020-02-25","");
  for(String language:Arrays.asList("sl","uk")){
   var data=SafeCsv.read(new String(GameReports.INSTANCE.csv(planned,plannedView,language),StandardCharsets.UTF_8));var fields=data.get(1);var row=data.get(3);
   check(data.get(0).get(1).equals("7")&&row.get(fields.indexOf("plan_selections")).equals("2")&&row.get(fields.indexOf("plan_revisions")).equals("1"),"Planning metrics lost");
   for(String field:Arrays.asList("matched_pairs","mismatched_pairs","target_hits","sorted_cards","placed_photo_tiles","placed_shapes","garden_care_steps","garden_other_actions"))check(row.get(fields.indexOf(field)).isEmpty(),"Personal choice scored as correct/incorrect");
   var labels=GameReports.INSTANCE.summary(GameReports.INSTANCE.rows(planned,plannedView).get(0),language,TimeZone.getTimeZone("UTC"));
   check(labels.stream().anyMatch(x->x.getFirst().equals("gameReport.planSelections"))&&labels.stream().anyMatch(x->x.getFirst().equals("gameReport.planRevisions")),"Planning detail missing");
   check(labels.stream().noneMatch(x->x.getFirst().equals("gameReport.targetHits")||x.getFirst().equals("gameReport.pairs")),"Accuracy label invented");
   check(fields.stream().noneMatch(x->x.equals("choices")||x.equals("place")||x.equals("drink")),"Private chosen plan exported");
  }
  MemoriesGame memories=new MemoriesGame(3,"00000000-0000-0000-0000-000000000022","1".repeat(64));memories.choose(0);memories.next();memories.choose(3);memories.next();
  JSONObject memoriesRow=new JSONObject(rec.toString()).put("exercise","memories").put("level",3).put("game",memories.snapshot());
  var remembered=PatientOverview.INSTANCE.source(owner,snapshot(memoriesRow),"");var rememberedView=view(remembered,"2020-02-25","");
  for(String language:Arrays.asList("sl","uk")){
   String csv=new String(GameReports.INSTANCE.csv(remembered,rememberedView,language),StandardCharsets.UTF_8);var data=SafeCsv.read(csv);var fields=data.get(1);var row=data.get(3);
   check(data.get(0).get(1).equals("7")&&row.get(fields.indexOf("photo_responses")).equals("1")&&row.get(fields.indexOf("photo_skipped")).equals("1"),"Voluntary response/skip lost");
   for(String field:Arrays.asList("matched_pairs","mismatched_pairs","target_hits","sorted_cards","placed_photo_tiles","placed_shapes","garden_care_steps","garden_other_actions","plan_selections","plan_revisions"))check(row.get(fields.indexOf(field)).isEmpty(),"Photo response scored as correct/incorrect or plan");
   var labels=GameReports.INSTANCE.summary(GameReports.INSTANCE.rows(remembered,rememberedView).get(0),language,TimeZone.getTimeZone("UTC"));
   check(labels.stream().anyMatch(x->x.getFirst().equals("gameReport.photoResponses"))&&labels.stream().anyMatch(x->x.getFirst().equals("gameReport.photoSkipped")),"Photo detail missing");
   check(!csv.contains(memories.getPhoto())&&!csv.contains(memories.getFingerprint())&&!fields.contains("answers"),"Private photo identity or response exported");
   check(labels.stream().noneMatch(x->x.getFirst().equals("gameReport.targetHits")||x.getFirst().equals("gameReport.misses")||x.getFirst().equals("gameReport.pairs")),"Unrequested ability/accuracy claim");
  }
  System.out.println("Game reports: "+checks+" historical, privacy, localization and measured-use separation checks passed");
 }
}
