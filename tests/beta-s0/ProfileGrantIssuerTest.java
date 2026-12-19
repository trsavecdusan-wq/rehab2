import com.rehab2.security.ProfileKeyEnvelope;
import java.security.*;
import java.util.*;
import java.nio.file.*;
import org.json.*;
import java.nio.charset.StandardCharsets;

public class ProfileGrantIssuerTest {
    interface Attempt {void run()throws Exception;}
    static void denied(Attempt x)throws Exception{
        try{x.run();}catch(GeneralSecurityException|IllegalArgumentException|JSONException e){return;}
        throw new AssertionError("Expected refusal");
    }
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void reviewFiles(JSONObject input,Map<String,byte[]> requests)throws Exception{
        Path dir=Files.createTempDirectory("synthetic-profile-");
        Path evidence=Files.createDirectory(dir.resolve("reviewed"));
        JSONObject g=new JSONObject(input.toString()),r=g.getJSONObject("review");
        Path assets=Files.createDirectory(evidence.resolve("assets"));
        JSONArray home=new JSONArray(),rows=new JSONArray();
        for(int i=0;i<25;i++){
            String id="s"+i;
            home.put(id);
            JSONObject media=new JSONObject().put("personal",i==0);
            if(i==0)media.put("image","photo");else media.put("builtin",id);
            rows.put(new JSONObject().put("id",id).put("media",media));
        }
        JSONObject layout=new JSONObject().put("reviewVersion",1).put("home",home).put("items",rows);
        Files.writeString(assets.resolve("grid"),layout.toString());
        Path photo=Files.writeString(assets.resolve("photo"),"synthetic photo");
        byte[] prepared=com.rehab2.data.ReviewedCatalog.prepare(Map.of("grid","layout","photo","imageChunk"),
            key->Files.newInputStream(assets.resolve(key)),(data,refs)->check(refs.size()==1));
        Path index=Files.write(evidence.resolve("catalog.json"),prepared);
        String hash=ProfileKeyEnvelope.digest(Files.readAllBytes(index));
        r.put("catalog",hash);
        for(var e:requests.entrySet()){
            Files.write(dir.resolve(e.getKey()+".json"),e.getValue());
            byte[] data=("synthetic inventory "+e.getKey()).getBytes(StandardCharsets.UTF_8);
            Files.write(evidence.resolve(e.getKey()+".inventory"),data);
            String d=ProfileKeyEnvelope.digest(data);
            r.getJSONObject("inventories").put(e.getKey(),d);
            r.getJSONObject("approvals").getJSONObject(e.getKey())
                .put("catalog",hash).put("inventory",d).put("end",System.currentTimeMillis()+60000);
        }
        Path manifest=Files.writeString(dir.resolve("manifest"),g.toString());
        Path out=dir.resolve("output");
        String[] args={manifest.toString(),dir.toString(),out.toString()};
        ProfileGrantIssuer.reviewed(g,evidence);
        Path a=evidence.resolve("0".repeat(64)+".inventory"),b=evidence.resolve("1".repeat(64)+".inventory");
        byte[] before=Files.readAllBytes(b);
        Files.writeString(b,"new inventory");
        denied(()->ProfileGrantIssuer.main(args));
        check(!Files.exists(out));
        Files.write(b,before);
        Files.writeString(index,"new index");
        denied(()->ProfileGrantIssuer.main(args));
        check(!Files.exists(out));
        Files.write(index,prepared);
        Files.writeString(photo,"changed");
        denied(()->ProfileGrantIssuer.main(args));
        check(!Files.exists(out));
        Files.writeString(photo,"synthetic photo");
        ProfileGrantIssuer.main(args);
        check(Files.isRegularFile(out.resolve("group.json")));
        Path separate=Files.createDirectory(dir.resolve("aliased"));
        Files.createLink(separate.resolve("catalog.json"),index);
        Path extra=Files.createDirectory(separate.resolve("assets"));
        Files.createLink(extra.resolve("grid"),assets.resolve("grid"));
        Files.createLink(extra.resolve("photo"),photo);
        Files.createLink(separate.resolve(a.getFileName()),a);
        Files.createLink(separate.resolve(b.getFileName()),a);
        JSONObject inv=r.getJSONObject("inventories");
        inv.put("1".repeat(64),inv.getString("0".repeat(64)));
        denied(()->ProfileGrantIssuer.reviewed(g,separate));
        Files.write(b,new byte[0]);
        inv.put("1".repeat(64),ProfileKeyEnvelope.digest(new byte[0]));
        denied(()->ProfileGrantIssuer.reviewed(g,evidence));
        System.out.println("PASS reviewed input files, changed inventory, changed index, aliased or empty inputs");
    }
    public static void main(String[] args)throws Exception{
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(3072);
        var keys=List.of(generator.generateKeyPair(),generator.generateKeyPair());
        JSONObject g=new JSONObject().put("id","demo").put("epoch",1);
        JSONArray members=new JSONArray();g.put("members",members);
        var catalog="c".repeat(64);
        JSONObject approvals=new JSONObject(),inventory=new JSONObject();
        var review=new JSONObject().put("confirmed",true).put("exchangeVersion",2).put("epoch",1)
            .put("catalog",catalog).put("approvals",approvals).put("inventories",inventory);
        g.put("review",review);
        Map<String,byte[]> requests=new LinkedHashMap<>();
        for(int i=0;i<2;i++){
            String device=(""+i).repeat(64),profile="p"+i,inv=(""+(3+i)).repeat(64);
            inventory.put(device,inv);
            members.put(new JSONObject().put("owner",device).put("profile",profile).put("role","tablet"));
            var request=new JSONObject().put("version",1).put("device",device).put("profile",profile).put("permission",2)
                .put("previous",0).put("shared","").put("publicKey",Base64.getEncoder().encodeToString(keys.get(i).getPublic().getEncoded()));
            byte[] data=request.toString().getBytes(StandardCharsets.UTF_8);requests.put(device,data);
            approvals.put(device,new JSONObject().put("epoch",1).put("profile",profile).put("inventory",inv)
                .put("catalog",catalog).put("request",ProfileKeyEnvelope.digest(data)).put("start",1).put("end",100));
        }
        reviewFiles(g,requests);
        var files=ProfileGrantIssuer.issue(g,requests,50);
        var group=ProfileGrantIssuer.parse(files.get("group"));
        check(!group.toString().contains("sealed") && !group.toString().contains("publicKey"));
        byte[][] recovered=new byte[2][];
        for(int i=0;i<2;i++){
            String device=(""+i).repeat(64);
            var pin=group.getJSONObject("review").getJSONObject("approvals").getJSONObject(device).getString("enrollment");
            check(pin.equals(ProfileKeyEnvelope.digest(files.get(device))));
            var packageData=ProfileGrantIssuer.parse(files.get(device));
            byte[] sealed=Base64.getDecoder().decode(packageData.getString("sealed"));
            recovered[i]=ProfileKeyEnvelope.open(keys.get(i).getPrivate(),sealed);
            final int other=1-i;
            denied(()->ProfileKeyEnvelope.open(keys.get(other).getPrivate(),sealed));
        }
        check(recovered[0].length==32 && Arrays.equals(recovered[0],recovered[1]));
        denied(()->ProfileGrantIssuer.issue(g,requests,100));
        denied(()->ProfileGrantIssuer.issue(group,requests,2));
        review.put("confirmed",false);denied(()->ProfileGrantIssuer.issue(g,requests,2));
        review.put("confirmed",true);
        members.getJSONObject(0).put("role","phone");denied(()->ProfileGrantIssuer.issue(g,requests,2));
        members.getJSONObject(0).put("role","tablet");
        var first=approvals.getJSONObject("0".repeat(64));
        first.put("notes","synthetic-extra");denied(()->ProfileGrantIssuer.issue(g,requests,2));first.remove("notes");
        inventory.put("f".repeat(64),catalog);denied(()->ProfileGrantIssuer.issue(g,requests,2));inventory.remove("f".repeat(64));
        first.put("end","100");denied(()->ProfileGrantIssuer.issue(g,requests,2));first.put("end",100);
        review.put("confirmed","true");denied(()->ProfileGrantIssuer.issue(g,requests,2));review.put("confirmed",true);
        review.put("publisher","3".repeat(64));denied(()->ProfileGrantIssuer.issue(g,requests,2));review.remove("publisher");
        check(ProfileGrantIssuer.issue(g,requests,2).size()==3);
        review.put("exchangeVersion",3);
        denied(()->ProfileGrantIssuer.issue(g,requests,2));
        for(int i=0;i<2;i++){
            String device=(""+i).repeat(64);
            var upgraded=ProfileGrantIssuer.parse(requests.get(device)).put("maxExchange",3);
            byte[] updated=upgraded.toString().getBytes(StandardCharsets.UTF_8);
            requests.put(device,updated);
            approvals.getJSONObject(device).put("request",ProfileKeyEnvelope.digest(updated));
            if(i==0)denied(()->ProfileGrantIssuer.issue(g,requests,2));
        }
        var corrections=ProfileGrantIssuer.issue(g,requests,2);
        for(String device:requests.keySet()){
            check(ProfileGrantIssuer.parse(corrections.get(device)).getInt("exchangeVersion")==3);
            check(!ProfileGrantIssuer.parse(files.get(device)).has("exchangeVersion"));
        }
        review.put("exchangeVersion",4);denied(()->ProfileGrantIssuer.issue(g,requests,2));
        review.put("tvBookmarks",true);
        denied(()->ProfileGrantIssuer.issue(g,requests,2));
        for(int i=0;i<2;i++){
            String device=(""+i).repeat(64);
            var upgraded=ProfileGrantIssuer.parse(requests.get(device)).put("maxExchange",4);
            byte[] updated=upgraded.toString().getBytes(StandardCharsets.UTF_8);
            requests.put(device,updated);
            approvals.getJSONObject(device).put("request",ProfileKeyEnvelope.digest(updated));
            if(i==0)denied(()->ProfileGrantIssuer.issue(g,requests,2));
        }
        var bookmarks=ProfileGrantIssuer.issue(g,requests,2);
        for(String device:requests.keySet()){
            var packet=ProfileGrantIssuer.parse(bookmarks.get(device));
            check(packet.getInt("exchangeVersion")==4 && Boolean.TRUE.equals(packet.get("tvBookmarks")));
            check(!ProfileGrantIssuer.parse(corrections.get(device)).has("tvBookmarks"));
        }
        for(int v:new int[]{5,6}){
            review.put("exchangeVersion",v);
            if(v==5)review.remove("tvBookmarks");
            else review.put("tvBookmarks",true);
            denied(()->ProfileGrantIssuer.issue(g,requests,2));
            review.put("musicBookmarks",true);
            denied(()->ProfileGrantIssuer.issue(g,requests,2));
            for(int i=0;i<2;i++){
                String device=(""+i).repeat(64);
                byte[] updated=ProfileGrantIssuer.parse(requests.get(device)).put("maxExchange",v)
                    .toString().getBytes(StandardCharsets.UTF_8);
                requests.put(device,updated);
                approvals.getJSONObject(device).put("request",ProfileKeyEnvelope.digest(updated));
                if(i==0)denied(()->ProfileGrantIssuer.issue(g,requests,2));
            }
            var music=ProfileGrantIssuer.issue(g,requests,2);
            for(String device:requests.keySet()){
                var packet=ProfileGrantIssuer.parse(music.get(device));
                check(packet.getInt("exchangeVersion")==v && Boolean.TRUE.equals(packet.get("musicBookmarks")));
                check(v==5?!packet.has("tvBookmarks"):Boolean.TRUE.equals(packet.get("tvBookmarks")));
            }
            review.put("musicBookmarks","true");denied(()->ProfileGrantIssuer.issue(g,requests,2));
            review.remove("musicBookmarks");denied(()->ProfileGrantIssuer.issue(g,requests,2));
        }
        String[] flags={"tvBookmarks","musicBookmarks","contactDirectory","profilePreferences","reportSchedule","proposalText","patientLanguages","reportLanguages","learningPlan","lessonResets"};
        for(int v:new int[]{7,11,19,34,35,66,67,130,131,258,259,514,515,1026}){
            review.put("exchangeVersion",v);
            for(int j=0;j<flags.length;j++){
                review.remove(flags[j]);
                if(((v-3)&(1<<j))!=0)review.put(flags[j],true);
            }
            for(String device:requests.keySet()){
                denied(()->ProfileGrantIssuer.issue(g,requests,2));
                byte[] updated=ProfileGrantIssuer.parse(requests.get(device)).put("maxExchange",v)
                    .toString().getBytes(StandardCharsets.UTF_8);
                requests.put(device,updated);
                approvals.getJSONObject(device).put("request",ProfileKeyEnvelope.digest(updated));
            }
            var packets=ProfileGrantIssuer.issue(g,requests,2);
            for(String device:requests.keySet()){
                var packet=ProfileGrantIssuer.parse(packets.get(device));
                for(String f:flags)check(review.has(f)?Boolean.TRUE.equals(packet.get(f)):!packet.has(f));
            }
            review.remove(flags[Integer.numberOfTrailingZeros(v-3)]);
            denied(()->ProfileGrantIssuer.issue(g,requests,2));
        }
        for(String f:flags)review.remove(f);
        review.put("exchangeVersion",4);
        review.put("tvBookmarks","true");denied(()->ProfileGrantIssuer.issue(g,requests,2));
        review.remove("tvBookmarks");denied(()->ProfileGrantIssuer.issue(g,requests,2));
        review.put("exchangeVersion",3);denied(()->ProfileGrantIssuer.issue(g,requests,2));
        for(String device:requests.keySet()){
            var older=ProfileGrantIssuer.parse(requests.get(device)).put("maxExchange",3);
            byte[] updated=older.toString().getBytes(StandardCharsets.UTF_8);
            requests.put(device,updated);
            approvals.getJSONObject(device).put("request",ProfileKeyEnvelope.digest(updated));
        }
        review.put("exchangeVersion",2);
        requests.put("1".repeat(64),requests.get("0".repeat(64)));denied(()->ProfileGrantIssuer.issue(g,requests,2));
        System.out.println("PASS offline enrollment, two recipients, device isolation, operator review, expiry, role, replay");
    }
}
