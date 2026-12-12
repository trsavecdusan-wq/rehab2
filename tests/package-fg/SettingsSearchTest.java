import com.rehab2.settings.*;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/** Queries use the actual shared metadata, independently of any patient snapshot. */
public final class SettingsSearchTest {
    static int checks;
    static void check(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    static List<String> ids(List<SettingsCatalog.Spec> result){return result.stream().map(SettingsCatalog.Spec::getId).collect(Collectors.toList());}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        SettingsCatalog catalog=SettingsCatalog.INSTANCE;
        List<SettingsCatalog.Spec> all=catalog.getAll();
        Locale old=Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR")); // Device locale must not corrupt ASCII IDs.
            for(String language:Arrays.asList("sl","uk")) {
                check(ids(catalog.search(" \u00a0\t",language,null)).equals(ids(all)),"Blank query reordered catalog");
                check(ids(catalog.search("LEARNING.ENABLED",language,null)).equals(Arrays.asList("learning.enabled")),"Stable ID case handling");
                check(catalog.search("nonexistent_synthetic_setting",language,null).isEmpty(),"Unknown query returned items");
                check(catalog.search("",language,"nonexistent").isEmpty(),"Unknown category escaped filter");
                for(String category:all.stream().map(SettingsCatalog.Spec::getCategory).distinct().collect(Collectors.toList())) {
                    List<String> expected=ids(all.stream().filter(s->s.getCategory().equals(category)).collect(Collectors.toList()));
                    String translated=catalog.category(category,language);
                    check(ids(catalog.search(translated,language,null)).containsAll(expected),"Localized category absent: "+category);
                    check(ids(catalog.search("",language,category)).equals(expected),"Category filter/order: "+category);
                    check(ids(catalog.search(translated.toUpperCase(Locale.ROOT),language,category)).equals(expected),"Unicode case/category");
                }
                for(SettingsCatalog.Spec spec:all) {
                    check(ids(catalog.search(spec.getTitle().get(language),language,spec.getCategory())).contains(spec.getId()),"Localized title missing");
                    check(ids(catalog.search(spec.getHelp().get(language),language,null)).contains(spec.getId()),"Help missing");
                    String query=catalog.category(spec.getCategory(),language)+"\u00a0"+spec.getId();
                    check(ids(catalog.search(query,language,spec.getCategory())).contains(spec.getId()),"Combined category/identifier missing");
                    check(catalog.search(query+" no_such_extra_term",language,null).isEmpty(),"Terms matched with OR rather than AND");
                }
            }
        } finally { Locale.setDefault(old); }
        System.out.println("PASS Settings search: "+checks+" translated category/title/help/identifier, whitespace, locale and stable ordering checks");
    }
}
