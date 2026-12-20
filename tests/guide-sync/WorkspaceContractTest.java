import com.rehab2.workspace.WorkspaceMenu;
import com.rehab2.data.CatalogTransport;
import com.rehab2.data.ProfileDelta;
import java.util.*;
import javax.crypto.KeyGenerator;
import org.json.*;

final class WorkspaceContractTest {
    private static void ok(boolean v){if(!v)throw new AssertionError();}
    private static void deny(Runnable r){
        try{r.run();throw new AssertionError();}
        catch(IllegalArgumentException|IllegalStateException expected){}
    }
    static void run() throws Exception {
        var menu=WorkspaceMenu.INSTANCE;
        var view=new JSONObject().put("role","patient").put("localMatch",true).put("ward",true);
        view.put("capabilities",new JSONArray(List.of("communicate","call","devices","invite","manageProfile")));
        ok(menu.allowed("patient",view,false).equals(Set.of("communicate","department","inbox")));
        ok(menu.allowed("patient",view,true).isEmpty());
        deny(()->menu.allowed("caregiver",view,false));
        view.put("role","caregiver");
        ok(menu.allowed("caregiver",view,false).equals(Set.of("devices","invite","setup")));
        ok(!menu.allowed("caregiver",view,true).contains("setup"));
        view.put("localMatch",false);
        ok(menu.allowed("caregiver",view,false).contains("switch"));
        view.put("capabilities",new JSONArray(List.of("invite")));
        ok(menu.allowed("caregiver",view,false).isEmpty());
        view.put("role","therapist").put("capabilities",new JSONArray(List.of("lesson","call")));
        ok(menu.allowed("therapist",view,true).equals(Set.of("lesson","inbox")));
        ok(menu.allowed("contact",view.put("role","contact"),true).equals(Set.of("callback","inbox")));
        view.put("capabilities",new JSONArray(List.of("call","call")));
        deny(()->menu.allowed("contact",view,true));

        var key=KeyGenerator.getInstance("AES").generateKey();
        var id="a".repeat(64);
        var delta=new ProfileDelta("profile","imageChunk",id,id,0,false);
        byte[] plain={1,2,3,4}, cipher=delta.seal(key,plain);
        JSONObject packet=new JSONObject();
        var writer=new CatalogTransport(true,extra->{
            var b=new JSONObject();extra.invoke(b);
            ok("publish".equals(b.getString("operation")));
            var event=b.getJSONObject("event");
            ok(!event.has("patient") && id.equals(event.getString("eventId")));
            packet.put("value",event.getJSONObject("value"));
            return new JSONObject().put("revision",1);
        });
        var reader=new CatalogTransport(false,extra->{
            var b=new JSONObject();extra.invoke(b);
            ok("read".equals(b.getString("operation")) && id.equals(b.getString("id")));
            return packet;
        });
        deny(()->reader.publish(delta,cipher));
        writer.publish(delta,cipher);
        ok(Arrays.equals(plain,delta.open(key,reader.fetch(delta))));
        packet.getJSONObject("value").put("nonce","AAA");
        deny(()->reader.fetch(delta));
        System.out.println("PASS role UI boundaries and Android encrypted catalogue wire");
    }
}
