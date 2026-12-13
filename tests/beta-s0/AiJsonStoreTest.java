import com.rehab2.aac.ai.AiJsonStore;
import com.rehab2.data.RecoverableFileStore;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import org.json.*;

/** Compiled Kotlin + real JSON parser, injected desktop atomic rename, synthetic files only. */
public final class AiJsonStoreTest {
    static int checks;
    interface Action { void run() throws Exception; }
    static void check(boolean value) {checks++; if(!value)throw new AssertionError("AI check " + checks);}
    static void rejected(Action action) throws Exception {
        try {action.run();} catch(Exception expected) {checks++;return;} throw new AssertionError("Expected rejection");
    }
    static final RecoverableFileStore.AtomicReplace MOVE = (a,b) -> Files.move(a.toPath(), b.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    static AiJsonStore store(Path file) {return new AiJsonStore(file.toFile(), MOVE);}
    static JSONArray rows(String value) {return new JSONArray().put(new JSONObject().put("text",value));}
    public static void main(String[] args) throws Exception {
        Path root=Files.createTempDirectory("rehab-ai-synthetic-");
        try {
            Path file=root.resolve("events.json"); AiJsonStore first=store(file);
            rejected(() -> first.write(rows("unread"))); check(!Files.exists(file));
            check(first.read().length()==0); first.write(rows("Слава / pomoč"));
            byte[] original=Files.readAllBytes(file);
            AiJsonStore second=store(file); second.read();
            first.write(rows("next"));
            check(Arrays.equals(original, Files.readAllBytes(root.resolve("events.json.rehab-previous"))));
            rejected(() -> second.write(rows("stale")));
            check(store(file).read().getJSONObject(0).getString("text").equals("next"));
            second.read();second.write(rows("fresh"));
            byte[] previous=Files.readAllBytes(root.resolve("events.json.rehab-previous"));
            for(String corrupt:List.of("", "{broken", "{}", "[null]", "[] trailing")) {
                Files.writeString(file,corrupt);
                rejected(() -> first.read()); rejected(() -> first.write(rows("do not replace")));
                check(Files.readString(file).equals(corrupt));
                check(Arrays.equals(previous,Files.readAllBytes(root.resolve("events.json.rehab-previous"))));
            }
            Files.delete(file); rejected(() -> store(file).read()); check(!Files.exists(file));
            Path legacy=root.resolve("legacy.json"), backup=root.resolve("legacy.json.bak");
            Files.writeString(backup,rows("legacy").toString());
            check(store(legacy).read().getJSONObject(0).getString("text").equals("legacy"));
            check(Files.exists(root.resolve("legacy.json.legacy-preserved")) && !Files.exists(backup));
            AiJsonStore migrated=store(legacy);migrated.read();migrated.write(rows("changed"));
            check(store(legacy).read().getJSONObject(0).getString("text").equals("changed"));
            // Ambiguous old transaction never deletes either version, unlike the former reader.
            Path ambiguous=root.resolve("ambiguous.json"), old=root.resolve("ambiguous.json.bak");
            Files.writeString(ambiguous, rows("new").toString());Files.writeString(old,rows("old").toString());
            rejected(() -> store(ambiguous).read());
            check(Files.readString(ambiguous).contains("new") && Files.readString(old).contains("old"));
            Files.writeString(old, "broken");rejected(() -> store(ambiguous).read());check(Files.readString(old).equals("broken"));
            // Interrupted legacy promotion retains the only valid copy and retries safely.
            Path retry=root.resolve("retry.json"), retryBackup=root.resolve("retry.json.bak");
            Files.writeString(retryBackup, rows("retry").toString());
            AiJsonStore interrupted=new AiJsonStore(retry.toFile(), (a,b)->{
                if(b.getName().endsWith(".legacy-preserved"))throw new IOException("Injected rename failure");
                MOVE.replace(a,b);
            });
            rejected(() -> interrupted.read());check(Files.exists(retryBackup));
            check(store(retry).read().getJSONObject(0).getString("text").equals("retry"));
            System.out.println("PASS " + checks + " compiled AI storage checks; no real patient files");
        } finally {try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
    }
}
