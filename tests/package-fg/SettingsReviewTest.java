import com.rehab2.settings.*;
import java.util.*;
import java.nio.file.Path;
import org.json.*;

public final class SettingsReviewTest {
 static int checks;
 static void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
 static void rejected(Runnable action){boolean failed=false;try{action.run();}catch(RuntimeException expected){failed=true;}check(failed,"Invalid progress accepted");}
 public static void main(String[] args)throws Exception {
  LoadLanguagePacks.initialize(Path.of(args[0]));
  String owner="00000000-0000-4000-8000-000000000001",other="00000000-0000-4000-8000-000000000002";
  List<String> ids=new ArrayList<>();for(SettingsCatalog.Spec spec:SettingsCatalog.INSTANCE.getAll())ids.add(spec.getId());
  SettingsReview fresh=SettingsReview.Companion.fresh(owner,"local",SettingsCatalog.VERSION,7L,0L);
  SettingsReview p=fresh.mark(ids,false,8L,other);
  check(fresh.getReviewed().isEmpty()&&fresh.getIndex()==0,"Mutated previous snapshot");
  check(p.getReviewed().equals(Collections.singleton(ids.get(0)))&&p.getTransactions().equals(Collections.singletonList(other)),"Lost reviewed transaction");
  p=p.mark(ids,true,8L,"");check(p.getSkipped().equals(Collections.singleton(ids.get(1))),"Skip not separate");
  JSONObject saved=p.json();saved.put("index",0);
  p=SettingsReview.Companion.read(saved,owner,"local",ids).mark(ids,true,8L,"");
  check(p.getReviewed().isEmpty()&&p.getSkipped().contains(ids.get(0)),"Revisited reviewed item was not unmarked on skip");
  saved=p.json();saved.put("index",1);p=SettingsReview.Companion.read(saved,owner,"local",ids).mark(ids,false,8L,"");
  check(!p.getSkipped().contains(ids.get(1))&&p.getReviewed().contains(ids.get(1)),"Skip survives explicit review");
  check(p.remaining(ids).size()==ids.size()-2,"Incorrect remaining count");
  JSONObject last=p.json();last.put("index",ids.size()-1);
  SettingsReview stopped=SettingsReview.Companion.read(last,owner,"local",ids).mark(ids,true,8L,"");
  check(stopped.getStopped()&&!stopped.remaining(ids).isEmpty(),"Early finish falsely marks whole review complete");
  check(SettingsReview.Companion.read(stopped.json(),owner,"local",ids).equals(stopped),"Process restart changes review");
  final JSONObject snapshot=stopped.json();
  rejected(()->SettingsReview.Companion.read(snapshot,other,"local",ids));
  rejected(()->SettingsReview.Companion.read(snapshot,owner,other,ids));
  for(String key:Arrays.asList("reviewed","skipped")){
   JSONObject bad=new JSONObject(snapshot.toString());bad.put(key,new JSONArray().put("unknown"));rejected(()->SettingsReview.Companion.read(bad,owner,"local",ids));
  }
  JSONObject overlap=new JSONObject(snapshot.toString()).put("reviewed",new JSONArray().put(ids.get(0))).put("skipped",new JSONArray().put(ids.get(0)));
  rejected(()->SettingsReview.Companion.read(overlap,owner,"local",ids));
  JSONObject duplicate=new JSONObject(snapshot.toString()).put("transactions",new JSONArray().put(other).put(other));
  rejected(()->SettingsReview.Companion.read(duplicate,owner,"local",ids));
  for(int index:new int[]{-1,ids.size(),Integer.MAX_VALUE}){
   JSONObject bad=new JSONObject(snapshot.toString()).put("index",index);rejected(()->SettingsReview.Companion.read(bad,owner,"local",ids));
  }
  JSONObject bad=new JSONObject(snapshot.toString()).put("sequence",-1);rejected(()->SettingsReview.Companion.read(bad,owner,"local",ids));
  JSONObject event=new JSONObject().put("module","settings_audit").put("source","guide").put("transaction",other)
    .put("reason","PRIVATE_NOTE").put("actor","PRIVATE_PERSON").put("changes",new JSONArray().put(new JSONObject().put("id",ids.get(0)).put("before","PRIVATE_BEFORE").put("after","PRIVATE_AFTER")));
  for(String lang:Arrays.asList("sl","uk")){
   List<ReportDocument.Paragraph> report=SettingsReviewReport.INSTANCE.paragraphs(stopped,25L,Collections.singletonList(event),lang,null);
   String text=report.toString();check(!text.contains("PRIVATE_")&&!text.contains(owner)&&!text.contains(other),"Private report content leaked");
   check(text.contains(L10n.INSTANCE.text("ui.reviewSummary",lang,new kotlin.Pair[0]))&&text.contains(L10n.INSTANCE.text("ui.reviewSkipped",lang,new kotlin.Pair[0])),"Wrong document language");
   check(text.contains(SettingsCatalog.INSTANCE.getAll().get(0).getTitle().get(lang)),"Changed title missing");
  }
  System.out.println("PASS: "+checks+" guided review state, restart, exclusive outcomes, context, bounds and SL/UK private-field exclusion checks");
 }
}
