import com.rehab2.settings.*;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/** Local help may navigate, but cannot infer private data, execute questions or invent settings. */
public final class SettingsHelpTest {
    static int checks;
    static void check(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    static void topic(String query,String language,String expected){
        check(SettingsHelp.INSTANCE.search(query,language).stream().anyMatch(t->t.getId().equals(expected)),"No help for: "+query);
    }
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        Locale previous=Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            Set<String> categories=SettingsCatalog.INSTANCE.getAll().stream().map(SettingsCatalog.Spec::getCategory).collect(Collectors.toSet());
            Set<String> ids=new HashSet<>();
            for(SettingsHelp.Topic t:SettingsHelp.INSTANCE.getTopics()){
                check(ids.add(t.getId()),"Duplicate topic");
                check(t.getCategory()==null||categories.contains(t.getCategory()),"Invented category");
                check((t.getCategory()!=null)==(t.getDestination()==SettingsHelp.Destination.CATALOG),"Invalid route");
                for(String language:Arrays.asList("sl","uk")){
                    for(String part:Arrays.asList("title","body","keywords"))check(!t.text(part,language).isBlank(),"Missing help translation");
                    check(SettingsHelp.INSTANCE.search(t.text("title",language),language).contains(t),"Own title not found: "+language+"/"+t.getId());
                }
            }
            Set<String> routes=new HashSet<>();
            for(var t:SettingsHelp.INSTANCE.getTopics())if(t.getCategory()!=null)
                check(routes.add(t.getCategory()),"Duplicate category guidance");
            check(routes.equals(categories),"Category without an offline help route");
            topic("Čas uporabe","sl","usage");
            topic("nenamerni dotik","sl","access");
            topic("izbira glasu","sl","speech");
            topic("Час використання","uk","usage");
            topic("Випадковий дотик","uk","access");
            topic("Голос","uk","speech");
            topic("Kako spremenim jezik učenja?","sl","languages");
            topic("Kako nastavim ucenje?","sl","learning");
            topic("Kako pošljem PDF terapevtu?","sl","reports");
            topic("Kako prenesem predlogo CSV?","sl","templates");
            topic("Як змінити мову навчання?","uk","languages");
            topic("Як зберегти PDF?","uk","reports");
            topic("Де знайти історію змін?","uk","history");
            for(String language:Arrays.asList("sl","uk")){
                check(SettingsHelp.INSTANCE.search(" \u00a0\n",language).equals(SettingsHelp.INSTANCE.getTopics()),"Blank help order");
                for(String query:Arrays.asList("unknown_xxzz7788","API_KEY=secret_value","DROP TABLE xyz","diagnose NIHSS=5","../../../private")){
                    check(SettingsHelp.INSTANCE.search(query,language).isEmpty(),"Unverified answer: "+query);
                    check(SettingsHelp.INSTANCE.settings(query,language).isEmpty(),"Private input used as setting");
                }
                List<SettingsCatalog.Spec> result=SettingsHelp.INSTANCE.settings("LEARNING.ENABLED",language);
                check(result.size()==1&&result.get(0).getId().equals("learning.enabled"),"Lost real catalog route");
                check(SettingsHelp.INSTANCE.settings("",language).stream().allMatch(s->!s.getSensitive()&&s.getRoles().contains("local_pin")),"Unauthorized help field");
                try{SettingsHelp.INSTANCE.search("a".repeat(501),language);throw new AssertionError("Unbounded query");}catch(IllegalArgumentException expected){checks++;}
            }
        } finally {Locale.setDefault(previous);}
        System.out.println("PASS Settings help: "+checks+" real routes, SL/UK topics, unknown queries, private input exclusion and bounded search checks");
    }
}
