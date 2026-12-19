import com.rehab2.aac.*;
import java.nio.file.*;
import java.io.File;
import java.util.*;
import org.json.*;

class AacCatalogueTest extends GuideSyncTest {
    interface Fault { void apply() throws Exception; }
    static void denied(Fault action) throws Exception {
        try { action.apply(); } catch(Exception expected) { ok(true); return; }
        throw new AssertionError("Invalid catalogue accepted");
    }
    static File part(Path root,String value)throws Exception{
        return Files.writeString(Files.createTempFile(root,"entry",".tmp"),value).toFile();
    }
    static void run() throws Exception {
        Path top=Files.createTempDirectory("synthetic-aac-pair");
        try {
            File dir=Files.createDirectories(top.resolve("data/profiles")).getParent().toFile();
            File items=new File(dir,"aac_items.json"),dom=new File(dir,"profiles/dom.json");
            String name="data/aac_items.json",profile="data/profiles/dom.json";
            String tree=new JSONObject().put("items",new JSONArray().put(new JSONObject().put("id","a")
                .put("label","Вода").put("personalRef","synthetic-only")).put(new JSONObject().put("id","b")))
                .put("extra","x".repeat(530000)).toString();
            String home="{\"id\":\"dom\",\"itemIds\":[\"a\",\"b\"]}";
            var first=new AacHomeImport(dir);
            ok(first.stage(name,part(top,tree)));
            ok(!items.exists()&&!dom.exists());
            denied(()->first.stage(name,part(top,tree)));
            denied(()->first.stage("data/profiles/DOM.json",part(top,home)));
            denied(()->first.stage(profile,part(top,"broken")));
            ok(first.stage(profile,part(top,home.replace("\"b\"","\"missing\""))));
            denied(first::publish);
            ok(!items.exists()&&!dom.exists());
            var second=new AacHomeImport(dir);
            ok(second.stage(profile,part(top,home)));
            ok(second.stage(name,part(top,tree)));
            second.publish();
            ok(Files.readString(items.toPath()).equals(tree)&&Files.readString(dom.toPath()).equals(home));
            var edit=new AacCatalogueEdit(items);
            var stale=new AacCatalogueEdit(items);
            var stored=new JSONObject(edit.getText());
            var entry=stored.getJSONArray("items").getJSONObject(0);
            String loaded=entry.toString();
            AacCatalogueEdit.Companion.checkTarget("a",entry,loaded);
            denied(()->AacCatalogueEdit.Companion.checkTarget("a",entry,null));
            denied(()->AacCatalogueEdit.Companion.checkTarget("a",null,loaded));
            entry.put("label","Voda");
            denied(()->AacCatalogueEdit.Companion.checkTarget("a",entry,loaded));
            edit.commit(stored.toString());
            denied(()->stale.commit(tree));
            denied(second::publish);
            denied(()->new AacCatalogueEdit(items).commit("[]"));
            var after=new JSONObject(new AacCatalogueEdit(items).getText());
            ok(after.getString("extra").length()==530000 && after.getJSONArray("items").length()==2);
            var saved=after.getJSONArray("items").getJSONObject(0);
            ok(saved.getString("label").equals("Voda")&&saved.getString("personalRef").equals("synthetic-only"));
            ok(Files.readString(dom.toPath()).equals(home));
            // No fallback to a new catalogue for an unreadable document.
            Files.writeString(items.toPath(),"bad");
            denied(()->new AacCatalogueEdit(items));
            ok(Files.readString(items.toPath()).equals("bad"));
        } finally {
            try(var paths=Files.walk(top)){
                for(var path:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(path);
            }
        }
    }
}
