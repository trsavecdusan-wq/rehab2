import com.rehab2.aac.*;
import com.rehab2.data.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import javax.crypto.KeyGenerator;
import org.json.*;

class AacTransferReviewTest extends GuideSyncTest {
    static JSONObject item(String id){
        return new JSONObject().put("id",id).put("media",new JSONObject().put("personal",false).put("builtin",id));
    }
    static void run() throws Exception{
        var review=AacTransferReview.INSTANCE;
        var ids=AacHomeLayout.INSTANCE.getIds();
        JSONArray rows=new JSONArray();
        for(String id:ids)rows.put(item(id));
        rows.getJSONObject(0).put("children",new JSONArray().put("more"));
        rows.put(item("more").put("actionType","open_page").put("targetPageId","detail"));
        rows.put(item("choice").put("placements",new JSONArray().put(new JSONObject()
            .put("pageId","detail").put("position5x5",6))));
        rows.put(item("last").put("iconSource","PATIENT_PHOTO").put("visibleUnderIds",new JSONArray().put("choice"))
            .put("media",new JSONObject().put("personal",true).put("image","photo")
                .put("speech",new JSONObject().put("sl","first").put("uk","second")).put("translation","labels")));
        JSONObject root=new JSONObject().put("reviewVersion",1).put("home",new JSONArray(ids)).put("items",rows);
        var assets=Map.of("photo","imageChunk","labels","translation","first","speechChunk","second","speechChunk");
        var files=new HashMap<String,byte[]>();
        for(String key:assets.keySet())files.put(key,("synthetic "+key).getBytes(StandardCharsets.UTF_8));
        files.put("grid",root.toString().getBytes(StandardCharsets.UTF_8));
        var selection=new TreeMap<>(assets);selection.put("grid","layout");
        ReviewedCatalog.Source source=key->new ByteArrayInputStream(files.get(key));
        var index=ReviewedCatalog.prepare(selection,source,review::verify);
        ok(Arrays.equals(index,ReviewedCatalog.prepare(selection.descendingMap(),source,review::verify)));
        ok(!new String(index,StandardCharsets.UTF_8).contains("synthetic"));
        ok(!review.verifiedGraph("[]".getBytes(StandardCharsets.UTF_8),Map.of()));
        var key=KeyGenerator.getInstance("AES").generateKey();
        var cache=Files.createTempDirectory("synthetic-layout");
        Map<String,byte[]> network=new HashMap<>();
        boolean[] consent={true};
        var transport=new ReviewedCatalog.Transport(){
            public byte[] fetch(ProfileDelta part){return network.get(part.id);}
            public void publish(ProfileDelta part,byte[] sealed){ok(network.putIfAbsent(part.id,sealed)==null);}
        };
        var client=new ReviewedCatalog(cache.toFile(),"synthetic",1,ReviewedCatalog.digest(index),()->{
            if(!consent[0])throw new IOException();return key;
        },transport);
        client.publish(index,source);
        int[] calls={0};byte[][] transientBytes={null};
        ok(!client.stage(2,(data,kinds)->calls[0]++));
        ok(calls[0]==0);
        ok(client.stage(4,(data,kinds)->{
            calls[0]++;transientBytes[0]=data;
            ok(review.verifiedGraph(data,kinds));
        }));
        ok(calls[0]==1 && Arrays.equals(transientBytes[0],new byte[files.get("grid").length]));
        AacCatalogueTest.denied(()->client.stage(0,(data,kinds)->consent[0]=false));
        consent[0]=true;
        for(int i=0;i<25;i++){
            var invalid=new JSONObject(root.toString());
            invalid.getJSONArray("home").put(i,"wrong");
            rejects(()->review.verify(invalid.toString().getBytes(StandardCharsets.UTF_8),assets));
        }
        for(int i=0;i<13;i++){
            var invalid=new JSONObject(root.toString());
            var items=invalid.getJSONArray("items");var last=items.getJSONObject(27);
            var media=last.getJSONObject("media");
            switch(i){
                case 0->last.put("id","more");
                case 1->last.put("visibleUnderIds",new JSONArray().put("missing"));
                case 2->last.put("visibleUnderIds",new JSONArray().put("last"));
                case 3->items.getJSONObject(25).put("targetPageId","unknown");
                case 4->items.getJSONObject(26).getJSONArray("placements").getJSONObject(0).put("position5x5",5);
                case 5->media.put("image","first");
                case 6->media.put("personal",false);
                case 7->media.put("builtin","last");
                case 8->media.put("image","../photo");
                case 9->media.getJSONObject("speech").remove("uk");
                case 10->invalid.put("reviewVersion",2);
                case 11->items.getJSONObject(0).put("fixedTopRowPosition",2);
                case 12->items.getJSONObject(0).getJSONArray("children").put("more");
            }
            rejects(()->review.verifiedGraph(invalid.toString().getBytes(StandardCharsets.UTF_8),assets));
        }
        var invalid=new HashMap<>(selection);invalid.put("extra","layout");
        AacCatalogueTest.denied(()->ReviewedCatalog.prepare(invalid,source,review::verify));
        AacCatalogueTest.denied(()->ReviewedCatalog.prepare(Map.of("../grid","layout"),source,review::verify));
        ok(client.stage(0,review::verify));
        List<byte[]> borrowed=new ArrayList<>();
        int[] bad={0};
        ok(client.stage(0,review::verify,(kind,head,length)->{
            borrowed.add(head);
            if(!review.matches(kind,head,length))bad[0]++;
        }));
        ok(borrowed.size()==4 && bad[0]==3);
        for(byte[] buf:borrowed)ok(Arrays.equals(buf,new byte[buf.length]));
        var picture=new byte[24];
        var header=java.nio.ByteBuffer.wrap(picture);
        header.putLong(0x89504E470D0A1A0AL).putInt(13).putInt(0x49484452).putInt(1024).putInt(1024);
        ok(review.matches("imageChunk",picture,picture.length));
        ok(!review.matches("speechChunk",picture,picture.length));
        header.putInt(16,0);
        ok(!review.matches("imageChunk",picture,picture.length));
        header.putInt(16,12000).putInt(20,12000);
        ok(!review.matches("imageChunk",picture,picture.length));
        var voice=new byte[ReviewedCatalog.CHUNK];
        System.arraycopy("RIFF0000WAVE".getBytes(StandardCharsets.US_ASCII),0,voice,0,12);
        ok(review.matches("speechChunk",voice,voice.length+1));
        ok(!review.matches("imageChunk",voice,voice.length+1));
        ok(!review.matches("translation",voice,voice.length+1));
        var label="Hvala Дякую".getBytes(StandardCharsets.UTF_8);
        ok(review.matches("translation",label,label.length));
        label[0]=(byte)255;
        ok(!review.matches("translation",label,label.length));
        for(int i=0;i<12;i++)
            ok(!review.matches("speechChunk",new byte[i],i));
        AacCatalogueTest.denied(()->client.stage(0,review::verify,(kind,head,length)->consent[0]=false));
    }
}
