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
    public static void main(String[] args)throws Exception {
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
