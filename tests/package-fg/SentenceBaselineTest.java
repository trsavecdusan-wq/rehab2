import com.rehab2.aac.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/** Captured outputs of the pre-migration builder: preserve SL semantics while moving its lexicon. */
public final class SentenceBaselineTest {
    private static AacItem icon(String id){return DraftContent.INSTANCE.toItem(new JSONObject().put("id",id).put("labelSl",id));}
    private static String hash(String text)throws Exception {
        StringBuilder out=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)))out.append(String.format(Locale.ROOT,"%02x",b));return out.toString();
    }
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));Path path=Path.of("tests/package-fg/sentence-sl-baseline.json");
        JSONObject rows=new JSONObject(Files.readString(path));
        int translated=0;
        for(String sequence:rows.keySet()) {
            List<AacItem> selected=new ArrayList<>();for(String id:sequence.split(","))selected.add(icon(id));
            String actual=AacSentenceBuilder.INSTANCE.buildSlovenianSentence(selected);
            if(!hash(actual).equals(rows.getString(sequence)))throw new AssertionError("SL semantic regression: "+sequence+" -> "+actual);
            String uk=AacSentenceBuilder.INSTANCE.buildSentence(selected,"uk");
            if(!uk.isEmpty()) {
                translated++;
                if(!uk.matches("(?s).*[А-Яа-яІіЇїЄєҐґ].*")||uk.matches("(?s).*[ČŠŽčšž].*")||uk.contains("{p"))throw new AssertionError("Untranslated or mixed composition: "+sequence+" -> "+uk);
            }
            if(actual.isEmpty()!=uk.isEmpty())throw new AssertionError("Language changed supported meaning: "+sequence);
        }
        System.out.println("PASS: "+rows.length()+" pre-migration SL output hashes and "+translated+" UK nonempty compositions");
    }
}
