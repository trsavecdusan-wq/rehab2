import com.rehab2.aac.*;
import com.rehab2.data.ProfileDelta;
import com.rehab2.data.ReviewedCatalog;
import javax.crypto.KeyGenerator;
import java.io.ByteArrayInputStream;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static com.rehab2.aac.AacV10Preview.Decision.*;

public class AacV10PreviewTest {
    static final AacV10Preview preview = AacV10Preview.INSTANCE;
    static final List<String> home = AacHomeLayout.INSTANCE.getIds();
    static final byte[] png = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static ReviewedCatalog cache(JSONObject proposal) throws Exception {
        JSONArray rows = new JSONArray();
        for (String id : home) rows.put(new JSONObject().put("id",id)
            .put("media",new JSONObject().put("personal",false).put("builtin",id)));
        rows.put(proposal);
        JSONObject root = new JSONObject().put("reviewVersion",1).put("contentVersion",10)
            .put("items",rows).put("home",new JSONArray(home));
        byte[] layout = root.toString().getBytes(UTF_8);
        ReviewedCatalog.Source source = id -> new ByteArrayInputStream(id.equals("grid") ? layout : png);
        byte[] index = ReviewedCatalog.prepare(Map.of("grid","layout","photo","imageChunk"),
            source,AacTransferReview.INSTANCE::verify);
        var key = KeyGenerator.getInstance("AES").generateKey();
        var dir = Files.createTempDirectory("preview").toFile();
        var wire = new HashMap<String,byte[]>();
        var transport = new ReviewedCatalog.Transport() {
            public byte[] fetch(ProfileDelta part) { return wire.get(part.id); }
            public void publish(ProfileDelta part,byte[] value) { wire.put(part.id,value); }
        };
        var client = new ReviewedCatalog(dir,"fixture",1,ReviewedCatalog.digest(index),()->key,transport);
        check(preview.read(client,List.of(),Set.of(),Set.of(),Set.of()) == null);
        client.publish(index,source);
        check(client.stage(4));
        wire.clear();
        return new ReviewedCatalog(dir,"fixture",1,ReviewedCatalog.digest(index),()->key,transport);
    }
    public static void main(String[] args) throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        var active = new ArrayList<AacItem>();
        for (String id : home) active.add(AacCatalogMergeTest.parse(new JSONObject().put("id",id)));
        String sha = ReviewedCatalog.digest(png);
        var approved = Set.of(sha);
        var row = new JSONObject().put("id","fixture").put("preview",true).put("meaningId","test.cup")
            .put("visibleUnderIds",new JSONArray().put("thirsty"))
            .put("placements",new JSONArray().put(new JSONObject().put("pageId","detail").put("position5x5",6)))
            .put("media",new JSONObject().put("personal",false).put("image","photo")).put("imageSha256",sha)
            .put("labelSl","Lonček").put("labelUk","Чашка").put("speakTextSl","Želim lonček.").put("speakTextUk","Хочу чашку.");
        var catalog = cache(row);
        check(preview.read(catalog,active,Set.of(),Set.of(),approved).get(0).getDecision() == HOLD_RIGHTS);
        check(preview.read(catalog,active,Set.of(),approved,Set.of()).get(0).getDecision() == HOLD_QUALITY);
        var option = preview.read(catalog,active,Set.of(),approved,approved).get(0);
        check(option.getDecision() == NEW_OPTION && option.getPlace().getPosition5x5() == 6);
        check(option.getLabelSl().equals("Lonček") && option.getSpeakTextUk().equals("Хочу чашку."));
        active.add(AacCatalogMergeTest.parse(new JSONObject().put("id","old").put("meaningId","test.cup")));
        var original = List.copyOf(active);
        var match = preview.read(catalog,active,Set.of(),approved,approved).get(0);
        check(match.getDecision() == IMAGE_OPTION && match.getTarget().equals("old"));
        check(preview.read(catalog,active,Set.of("old"),approved,approved).get(0).getDecision() == KEEP_PERSONAL);
        check(active.equals(original));
        var bad = cache(row.put("imageSha256","0".repeat(64)));
        try { preview.read(bad,active,Set.of(),approved,approved); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        active.add(AacCatalogMergeTest.parse(new JSONObject().put("id","second").put("meaningId","test.cup")));
        try { preview.read(catalog,active,Set.of(),approved,approved); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        System.out.println("PASS V10 offline, restart, rights, quality, bilingual preview, personal image, digest, conflict");
    }
}
