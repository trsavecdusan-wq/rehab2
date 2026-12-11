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
        JSONObject corrections=new JSONObject(Files.readString(Path.of("tests/package-fg/sentence-intent-corrections.json")));
        for(String sequence:corrections.keySet())if(!rows.has(sequence))throw new AssertionError("Correction without original baseline: "+sequence);
        int translated=0;
        for(String sequence:rows.keySet()) {
            List<AacItem> selected=new ArrayList<>();for(String id:sequence.split(","))selected.add(icon(id));
            String actual=AacSentenceBuilder.INSTANCE.buildSlovenianSentence(selected);
            String uk=AacSentenceBuilder.INSTANCE.buildSentence(selected,"uk");
            if(corrections.has(sequence)) {
                JSONObject correction=corrections.getJSONObject(sequence),before=correction.getJSONObject("before"),after=correction.getJSONObject("after");
                if(!hash(before.getString("sl")).equals(rows.getString(sequence)))throw new AssertionError("Correction replaced original baseline: "+sequence);
                if(!actual.equals(after.getString("sl"))||!uk.equals(after.getString("uk")))throw new AssertionError("Reviewed intent correction changed: "+sequence);
                if(sequence.startsWith("dont_want,")) {
                    if(!(actual.startsWith("Nočem ")||actual.equals("Tega ne želim."))||!(uk.startsWith("Я не хочу ")||uk.equals("Я цього не хочу.")))throw new AssertionError("Rejection lost: "+sequence);
                } else if(!sequence.equals("miss_someone,pain")||!actual.isEmpty()||!uk.isEmpty())throw new AssertionError("Unreviewed intent change: "+sequence);
            } else if(!hash(actual).equals(rows.getString(sequence)))throw new AssertionError("SL semantic regression: "+sequence+" -> "+actual);
            if(!uk.isEmpty()) {
                translated++;
                if(!uk.matches("(?s).*[А-Яа-яІіЇїЄєҐґ].*")||uk.matches("(?s).*[ČŠŽčšž].*")||uk.contains("{p"))throw new AssertionError("Untranslated or mixed composition: "+sequence+" -> "+uk);
            }
            if(actual.isEmpty()!=uk.isEmpty())throw new AssertionError("Language changed supported meaning: "+sequence);
        }
        System.out.println("PASS: "+rows.length()+" original baselines, "+corrections.length()+" reviewed intent corrections and "+translated+" UK nonempty compositions");
    }
}
