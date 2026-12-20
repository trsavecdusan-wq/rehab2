import com.rehab2.aac.AacHomeLayout;
import com.rehab2.aac.AacTransferReview;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import org.json.*;

public final class ReviewTransferTest {
    static final AacTransferReview review=AacTransferReview.INSTANCE;
    static final Map<String,String> assets=Map.of("photo","imageChunk","slVoice","speechChunk","ukVoice","speechChunk","words","translation");
    static void check(boolean value){ if(!value)throw new AssertionError(); }
    static void rejected(String json, Map<String,String> index){
        try { review.verifiedGraph(json.getBytes(UTF_8),index); }
        catch (RuntimeException expected) {return;}
        throw new AssertionError("Invalid graph accepted");
    }
    public static void main(String[] args){
        var photo=com.rehab2.patient.PhotoDraft.Companion;
        check(photo.outputSlot("image/png","jpg",28,240,480).equals("jpg"));
        check(photo.outputSlot("image/webp",null,21,80,40).equals("webp"));
        check(photo.outputSlot("image/jpeg","jpg",21,80,40).equals("jpg"));
        for(Runnable invalid:List.<Runnable>of(
            ()->photo.outputSlot("image/png","jpg",27,64,64),
            ()->photo.outputSlot("image/png","../jpeg",30,64,64),
            ()->photo.outputSlot("image/svg+xml",null,34,32,32),
            ()->photo.outputSlot("image/png",null,34,32768,32768))){
            try{invalid.run();throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
        List<String> home=AacHomeLayout.INSTANCE.getIds();
        JSONArray items=new JSONArray();
        for(String id:home) items.put(new JSONObject().put("id",id)
            .put("media",new JSONObject().put("builtin",id).put("personal",false)));
        JSONObject root=new JSONObject().put("reviewVersion",1).put("items",items).put("home",new JSONArray(home));
        JSONObject child=new JSONObject().put("id","fixture").put("iconSource","CUSTOM_PHOTO")
            .put("visibleUnderIds",new JSONArray().put(home.get(7)))
            .put("media",new JSONObject().put("personal",true).put("image","photo").put("translation","words")
                .put("speech",new JSONObject().put("sl","slVoice").put("uk","ukVoice")));
        items.put(child);
        String valid=root.toString();
        check(review.verifiedGraph(valid.getBytes(UTF_8),assets));
        check(!review.verifiedGraph("[]".getBytes(UTF_8),Map.of()));
        rejected("[]{}",Map.of());
        rejected(valid+"{}",assets);
        var alternate=items.getJSONObject(0);
        alternate.put("imagePath","system/item.png");
        check(review.verifiedGraph(root.toString().getBytes(UTF_8),assets));
        for(String path:List.of("custom/person.jpg","system/../custom/a","file:///ignored","/sdcard/item")){
            alternate.put("imagePath",path);
            rejected(root.toString(),assets);
        }
        alternate.remove("imagePath");
        alternate.put("iconSource","unknown");
        rejected(root.toString(),assets);
        alternate.remove("iconSource");
        var firstMedia=alternate.getJSONObject("media");
        alternate.put("media",new JSONObject().put("image","photo").put("personal",false));
        rejected(root.toString(),assets);
        alternate.put("media",firstMedia);
        rejected(valid,Map.of());
        var wrong=new HashMap<>(assets); wrong.put("photo","translation");
        rejected(valid,wrong);
        child.getJSONObject("media").put("personal",false);
        rejected(root.toString(),assets);
        child.getJSONObject("media").put("personal",true);
        child.put("visibleUnderIds",new JSONArray().put("fixture"));
        rejected(root.toString(),assets);
        rejected(new JSONObject(valid).put("home",new JSONArray(home.subList(1,home.size()))).toString(),assets);
        check(!review.matches("speechChunk","RIFF0000WEBPVP8 ".getBytes(UTF_8),16));
        System.out.println("AAC02/SYNC03 transfer review passed");
    }
}
