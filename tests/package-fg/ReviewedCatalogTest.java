import com.rehab2.data.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import org.json.*;

public final class ReviewedCatalogTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    interface Run {void run()throws Exception;}
    static void reject(Run run)throws Exception{
        try{run.run();}catch(Exception ok){return;}throw new AssertionError("Should reject");
    }
    static class Network implements ReviewedCatalog.Transport{
        final Map<String,byte[]> delivered=new LinkedHashMap<>();
        boolean lost;
        int reads;
        public byte[] fetch(ProfileDelta part){reads++;return delivered.get(part.id);}
        public void publish(ProfileDelta part,byte[] encrypted)throws IOException{
            check(delivered.putIfAbsent(part.id,encrypted)==null);
            if(lost){lost=false;throw new IOException("lost response");}
        }
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory(Paths.get("build"),"catalog-").toFile();
        final SecretKeySpec key=new SecretKeySpec(new byte[32],"AES");
        Network n=new Network();
        Map<String,byte[]> files=new LinkedHashMap<>();
        files.put("grid","{\"id\":\"Hvala Дякую\",\"position\":7}".getBytes(StandardCharsets.UTF_8));
        files.put("label","SL UK".getBytes(StandardCharsets.UTF_8));
        byte[] image=new byte[2200000];new Random(17).nextBytes(image);files.put("photo",image);
        files.put("speech",new byte[ReviewedCatalog.CHUNK+1]);
        String[] kinds={"layout","translation","imageChunk","speechChunk"};
        JSONArray items=new JSONArray();int i=0;
        for(var pair:files.entrySet())items.put(new JSONArray().put(pair.getKey()).put(kinds[i++])
            .put(pair.getValue().length).put(ReviewedCatalog.digest(pair.getValue())));
        byte[] index=new JSONObject().put("v",1).put("items",items).toString().getBytes(StandardCharsets.UTF_8);
        String approved=ReviewedCatalog.digest(index);
        var source=new ReviewedCatalog(root,"profile",1,approved,()->key,n);
        var allowed=(ReviewedCatalog.Source)(id->new ByteArrayInputStream(files.get(id)));
        reject(()->source.publish(index,id->new ByteArrayInputStream(new byte[]{1})));
        int[] read={0};
        reject(()->source.publish(index,id->++read[0]==5?new ByteArrayInputStream(new byte[files.get(id).length]):allowed.open(id)));
        check(n.delivered.isEmpty());
        n.lost=true;reject(()->source.publish(index,allowed));
        check(n.delivered.size()==1&&!source.stage(1));
        source.publish(index,allowed);int count=n.delivered.size();check(count==22);
        source.publish(index,allowed);check(n.delivered.size()==count);
        n.reads=0;
        check(!source.stage(4)&&n.reads==4);
        var resumed=new ReviewedCatalog(root,"profile",1,approved,()->key,n);
        check(resumed.stage(32)&&n.reads==count);
        check(resumed.stage(0)&&n.reads==count);
        // Four downloads per wake, process restart, and same-length damage:
        // neither an existing name nor a completed earlier pass proves integrity.
        File slow=new File(root,"slow");
        int[] checks={0};
        var wake=new ReviewedCatalog(slow,"profile",1,approved,()->{checks[0]++;return key;},n);
        int startReads=n.reads;
        for(int pass=0;pass<5;pass++){
            checks[0]=0;
            check(!wake.stage(4));
            check(n.reads-startReads==4*(pass+1));
            // An authenticated index and up to four fresh pieces per incomplete pass.
            check(checks[0]<=10);
        }
        var slowRestart=new ReviewedCatalog(slow,"profile",1,approved,()->key,n);
        check(slowRestart.stage(4)&&n.reads-startReads==count);
        Path damaged=new File(new File(slow,"review-"+new ArrayList<>(n.delivered.keySet()).get(count-1)),
                n.delivered.keySet().iterator().next()).toPath();
        byte[] altered=Files.readAllBytes(damaged);altered[14]^=1;Files.write(damaged,altered);
        check(!slowRestart.stage(0));
        check(slowRestart.stage(1)&&n.reads-startReads==count+1);
        n.reads=startReads;
        var proof=new ReviewedCatalog.Verification();
        check(!proof.fresh("profile",100));
        proof.record("profile",100);
        check(proof.fresh("profile",101)&&!proof.fresh("other",101));
        check(!proof.fresh("profile",99)&&!proof.fresh("profile",100+86400000L));
        check(!new ReviewedCatalog.Verification().fresh("profile",101));
        proof.clear();check(!proof.fresh("profile",101));
        check(!new ReviewedCatalog(root,"other",1,approved,()->key,n).stage(2));
        check(!new ReviewedCatalog(root,"profile",2,approved,()->key,n).stage(2));
        reject(()->new ReviewedCatalog(root,"profile",1,approved,()->{throw new SecurityException();},n).stage(0));
        File[] staged=Objects.requireNonNull(new File(root,"review-"+new ArrayList<>(n.delivered.keySet()).get(count-1)).listFiles());
        check(staged.length==count);
        Files.write(staged[0].toPath(),new byte[]{1,2});
        check(!resumed.stage(0)&&resumed.stage(1)&&n.reads==count+3);
        // Eviction of an encrypted entry between two processes must not be a success.
        Files.delete(staged[0].toPath());
        var restarted=new ReviewedCatalog(root,"profile",1,approved,()->key,n);
        check(!restarted.stage(0)&&restarted.stage(1)&&n.reads==count+4);
        byte[] first=n.delivered.values().iterator().next();
        first[14]^=1;
        reject(()->new ReviewedCatalog(new File(root,"second"),"profile",1,approved,()->key,n).stage(32));
        first[14]^=1;
        // A caller reusing its index buffer must never poison the immutable remote manifest.
        var frozen=new Network();
        byte[] input=index.clone();
        var isolated=new ReviewedCatalog(new File(root,"frozen"),"profile",1,approved,()->key,frozen);
        isolated.publish(input,id->{Arrays.fill(input,(byte)0);return allowed.open(id);});
        check(isolated.stage(32)&&frozen.delivered.size()==count);
        var denied=new Network();
        var closed=new ReviewedCatalog(new File(root,"denied"),"profile",1,approved,()->{throw new SecurityException();},denied);
        reject(()->closed.stage(1));
        reject(()->closed.publish(index,id->{throw new AssertionError("opened source after revocation");}));
        check(denied.reads==0 && denied.delivered.isEmpty());
        for(Object value:List.of("1",1.01,0,-1)){
            JSONArray badItems=new JSONArray(items.toString());
            badItems.getJSONArray(0).put(2,value);
            byte[] bad=new JSONObject().put("v",1).put("items",badItems).toString().getBytes(StandardCharsets.UTF_8);
            reject(()->new ReviewedCatalog(root,"profile",1,ReviewedCatalog.digest(bad),()->key,denied)
                .publish(bad,id->{throw new AssertionError("opened malformed input");}));
        }
        byte[] extra=Arrays.copyOf(index,index.length+1);extra[extra.length-1]='x';
        reject(()->new ReviewedCatalog(root,"profile",1,ReviewedCatalog.digest(extra),()->key,denied)
            .publish(extra,id->{throw new AssertionError("read after trailing data");}));
        check(denied.reads==0);
        items.getJSONArray(1).put(0,"grid");
        byte[] duplicate=new JSONObject().put("v",1).put("items",items).toString().getBytes(StandardCharsets.UTF_8);
        reject(()->new ReviewedCatalog(root,"profile",1,ReviewedCatalog.digest(duplicate),()->key,n).publish(duplicate,allowed));
        reject(()->source.publish(duplicate,allowed));
        System.out.println("PASS catalog: 22 sealed records, >2 MiB image, restart, duplicate, lost response, changed input, immutable manifest, typed lengths, tamper, revocation before read, scope.");
    }
}
