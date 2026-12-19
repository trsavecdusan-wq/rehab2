import com.rehab2.aac.LegacyRoutePlan;
import com.rehab2.aac.LegacyRoutePatch;
import org.json.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class LegacyRoutePatchTest {
    static int checks;
    static final String PATIENT="11111111-2222-3333-4444-555555555555";
    static final String SNAPSHOT="a".repeat(64);
    static void check(boolean ok,String name){checks++;if(!ok)throw new AssertionError(name);}
    interface Attempt {void run() throws Exception;}
    static void rejects(String name,Attempt operation)throws Exception {
        try { operation.run(); } catch(IllegalStateException|IllegalArgumentException|JSONException|java.nio.charset.CharacterCodingException expected){checks++;return;}
        throw new AssertionError(name);
    }
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    static LegacyRoutePlan.Result plan() {
        return LegacyRoutePlan.preview(List.of(new LegacyRoutePlan.Node("need",List.of("existing"),false,true),
            new LegacyRoutePlan.Node("care",List.of(),false,true)), List.of("need"),Set.of(),Set.of("care"));
    }
    static LegacyRoutePatch.Prepared prepare(byte[] data)throws Exception {
        return LegacyRoutePatch.prepare(PATIENT,SNAPSHOT,data,LegacyRoutePatch.sha(data),plan());
    }
    static LegacyRoutePlan.Result preview(JSONArray rows,List<String> roots,Set<String> historical){
        var nodes=new ArrayList<LegacyRoutePlan.Node>();
        for(int i=0;i<rows.length();i++){
            var row=rows.getJSONObject(i);
            var children=row.getJSONArray("children");
            var list=new ArrayList<String>();
            for(int j=0;j<children.length();j++)list.add(children.getString(j));
            nodes.add(new LegacyRoutePlan.Node(row.getString("id"),list,row.optBoolean("locked"),true));
        }
        return LegacyRoutePlan.preview(nodes,roots,Set.of(),historical);
    }
    static void syntheticTree()throws Exception{
        var roots=new ArrayList<>(List.of("yes","no","repeat","help","wait","need","pogovor","i_want","feeling","wc"));
        while(roots.size()<25)roots.add("root_"+roots.size());
        var ids=new LinkedHashSet<String>();
        for(var edge:LegacyRoutePlan.proposals())ids.add(edge.child);
        for(int i=0;i<39;i++)ids.add("below_"+i);
        var all=new ArrayList<>(roots);all.addAll(ids);
        var rows=new JSONArray();
        for(String id:all){
            var links=new JSONArray();
            if(id.equals("care"))links.put("below_0");
            if(id.equals("health"))links.put("below_18");
            if(id.startsWith("below_")){
                int n=Integer.parseInt(id.substring(6));
                if(n<38)links.put("below_"+(n+1));
            }
            var item=new JSONObject().put("id",id).put("children",links)
                .put("imagePath","synthetic/"+id+".png").put("audioSl","synthetic/"+id+".wav")
                .put("labelSl","Čaj "+id).put("labelUk","Чай "+id);
            if(roots.contains(id))item.put("placements",new JSONArray().put(new JSONObject()
                .put("pageId","synthetic").put("position5x5",roots.indexOf(id)+1)));
            if(id.startsWith("below_"))item.put("locked",true);
            rows.put(item);
        }
        var plan=preview(rows,roots,ids);
        check(ids.size()==58 && plan.additions.size()==19 && plan.unresolved.isEmpty(),"19 links reach 58 synthetic meanings");
        byte[] source=bytes(new JSONObject().put("items",rows).toString());
        var patch=LegacyRoutePatch.prepare(PATIENT,SNAPSHOT,source,LegacyRoutePatch.sha(source),plan);
        byte[] current=patch.replacement(PATIENT,SNAPSHOT,source,patch.backupBytes());
        var actual=new JSONObject(new String(current,StandardCharsets.UTF_8)).getJSONArray("items");
        check(actual.length()==rows.length(),"no new nodes");
        for(int i=0;i<rows.length();i++){
            var expected=new JSONObject(rows.getJSONObject(i).toString());
            for(var e:plan.additions)if(e.parent.equals(expected.getString("id"))){
                expected.getJSONArray("children").put(e.child);
                expected.put("opensSubicons",true);
            }
            check(actual.getJSONObject(i).similar(expected),"only reviewed links changed, index "+i);
        }
        var again=preview(actual,roots,ids);
        check(again.additions.isEmpty() && again.unresolved.isEmpty() && again.conflicts.isEmpty(),"repeat is empty");
        var second=LegacyRoutePatch.prepare(PATIENT,SNAPSHOT,current,LegacyRoutePatch.sha(current),again);
        check(Arrays.equals(current,second.replacement(PATIENT,SNAPSHOT,current,second.backupBytes())),"second pass preserves exact bytes");
        check(Arrays.equals(source,patch.rollback(PATIENT,current)),"original bytes restored");
        var cut=actual.getJSONObject(all.indexOf("below_37"));
        cut.put("children",new JSONArray());
        var missing=preview(actual,roots,ids);
        check(missing.unresolved.equals(Set.of("below_38")),"one missing descendant cannot pass");
        rejects("unresolved descendant",()->LegacyRoutePatch.prepare(PATIENT,SNAPSHOT,current,LegacyRoutePatch.sha(current),missing));
        System.out.println("Synthetic routes: 25 home positions, 19 links, 58 reachable, no change on second pass");
    }
    public static void main(String[] args)throws Exception {
        syntheticTree();
        String raw="{\n\"schema\":7,\"future\":{\"x\":[1,null,true]},\"items\":["+
            "{\"id\":\"need\",\"children\":[\"existing\"],\"placements\":[{\"position5x5\":21}],\"imagePath\":\"personal/photo.jpg\",\"customFuture\":42},"+
            "{\"id\":\"care\",\"labelByLanguage\":{\"uk\":\"ДОГЛЯД\"},\"audioSl\":\"offline.mp3\"},"+
            "{\"id\":\"existing\",\"userEdited\":true,\"speechText\":\"Moja osebna izbira.\"}]}";
        byte[] before=bytes(raw);var p=prepare(before);byte[] changed=p.replacement(PATIENT,SNAPSHOT,before,p.backupBytes());
        JSONObject old=new JSONObject(raw),next=new JSONObject(new String(changed,StandardCharsets.UTF_8));
        check(next.getJSONObject("future").similar(old.getJSONObject("future")),"future wrapper preserved");
        JSONArray rows=next.getJSONArray("items");JSONObject parent=rows.getJSONObject(0);
        check(parent.getJSONArray("children").similar(new JSONArray("[\"existing\",\"care\"]")),"append order");
        check(parent.getBoolean("opensSubicons"),"parent opens children");
        JSONObject expected=new JSONObject(old.getJSONArray("items").getJSONObject(0).toString());
        expected.put("children",new JSONArray("[\"existing\",\"care\"]")).put("opensSubicons",true);
        check(parent.similar(expected),"only reviewed navigation fields changed");
        check(rows.getJSONObject(1).similar(old.getJSONArray("items").getJSONObject(1)),"target text/audio unchanged");
        check(rows.getJSONObject(2).similar(old.getJSONArray("items").getJSONObject(2)),"unrelated personal item unchanged");
        check(Arrays.equals(p.rollback(PATIENT,changed),before),"rollback original bytes including whitespace");
        rejects("no backup",()->p.replacement(PATIENT,SNAPSHOT,before,new byte[0]));
        rejects("profile switch",()->p.replacement("other",SNAPSHOT,before,p.backupBytes()));
        rejects("settings switch",()->p.replacement(PATIENT,"b".repeat(64),before,p.backupBytes()));
        rejects("late catalogue edit",()->p.replacement(PATIENT,SNAPSHOT,bytes(raw+" "),p.backupBytes()));
        rejects("rollback must not erase later edit",()->p.rollback(PATIENT,bytes(new String(changed,StandardCharsets.UTF_8)+" ")));
        rejects("rollback wrong profile",()->p.rollback("other",changed));
        byte[] exposed=p.backupBytes();exposed[0]=0;check(Arrays.equals(p.backupBytes(),before),"backup defensively copied");
        for(String flag:List.of("hidden","userEdited","locked","translationManualOverride","protectedPlacement")) {
            var edit=new JSONObject(raw);edit.getJSONArray("items").getJSONObject(0).put(flag,true);
            byte[] protectedParent=bytes(edit.toString());rejects("parent "+flag,()->prepare(protectedParent));
            edit=new JSONObject(raw);edit.getJSONArray("items").getJSONObject(1).put(flag,true);
            byte[] protectedChild=bytes(edit.toString());rejects("child "+flag,()->prepare(protectedChild));
        }
        var inactive=new JSONObject(raw);inactive.getJSONArray("items").getJSONObject(1).put("activeForPatient",false);
        rejects("inactive",()->prepare(bytes(inactive.toString())));
        rejects("empty",()->prepare(new byte[0]));rejects("malformed",()->prepare(bytes("not JSON")));
        rejects("wrong wrapper",()->prepare(bytes("{}")));
        rejects("trailing bytes",()->prepare(bytes(raw+" invalid suffix")));
        rejects("invalid UTF8",()->prepare(new byte[]{(byte)0xc3,(byte)0x28}));
        var cycle=new JSONObject(raw);cycle.getJSONArray("items").getJSONObject(1).put("children",new JSONArray("[\"need\"]"));
        rejects("stale plan cycle",()->prepare(bytes(cycle.toString())));
        var aliasCycle=new JSONObject(raw);aliasCycle.getJSONArray("items").getJSONObject(0).put("visibleUnderIds",new JSONArray("[\"care\"]"));
        rejects("visibility cycle",()->prepare(bytes(aliasCycle.toString())));
        var duplicate=new JSONObject(raw);duplicate.getJSONArray("items").put(new JSONObject("{\"id\":\"care\"}"));
        rejects("duplicate",()->prepare(bytes(duplicate.toString())));
        byte[] array=bytes(old.getJSONArray("items").toString());var arrayPatch=prepare(array);
        check(new String(arrayPatch.replacement(PATIENT,SNAPSHOT,array,arrayPatch.backupBytes()),StandardCharsets.UTF_8).startsWith("["),"array wrapper preserved");
        var noChange=LegacyRoutePlan.preview(List.of(),List.of(),Set.of(),Set.of());
        var empty=LegacyRoutePatch.prepare(PATIENT,SNAPSHOT,before,LegacyRoutePatch.sha(before),noChange);
        check(Arrays.equals(empty.replacement(PATIENT,SNAPSHOT,before,empty.backupBytes()),before),"empty plan exact bytes");
        System.out.println("Legacy route patch: "+checks+" PASS; prepare only, no patient write");
    }
}
