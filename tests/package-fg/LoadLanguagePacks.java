import java.nio.file.*;
import java.util.*;
import org.json.*;

/** JVM-only fixture bootstrap; production loads these same packs from Android assets. */
public final class LoadLanguagePacks {
    public static void initialize(Path directory) throws Exception {
        JSONArray languages=new JSONObject(Files.readString(directory.resolve("manifest.json"))).getJSONArray("languages");
        Map<String,Map<String,String>> packs=new LinkedHashMap<>();
        for(int i=0;i<languages.length();i++) {
            String language=languages.getString(i);
            JSONObject json=new JSONObject(Files.readString(directory.resolve(language+".json")));
            Map<String,String> values=new LinkedHashMap<>();
            for(String key:json.keySet())values.put(key,json.getString(key));
            packs.put(language,values);
        }
        java.lang.reflect.Field field=Class.forName("com.rehab2.settings.L10n").getDeclaredField("packs");
        field.setAccessible(true);field.set(null,packs);
    }
}
