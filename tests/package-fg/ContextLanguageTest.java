import com.rehab2.aac.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;

public final class ContextLanguageTest {
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    private static AacItem factory(JSONObject row)throws Exception {
        AacItem item=DraftContent.INSTANCE.toItem(row);
        java.lang.reflect.Field field=AacItem.class.getDeclaredField("userEdited");field.setAccessible(true);field.setBoolean(item,false);
        for(String name:Arrays.asList("imagePath","audioSl")) {
            field=AacItem.class.getDeclaredField(name);field.setAccessible(true);field.set(item,row.optString(name,""));
        }
        return item;
    }
    private static AacItem item(String id)throws Exception{return factory(new JSONObject().put("id",id).put("labelSl","original").put("imagePath","private/image.png").put("audioSl","private/voice.mp3"));}
    private static StatusOrientationSettings weather(String name,String url,String kind){return new StatusOrientationSettings(true,true,true,true,false,url,name,17L,kind);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        JSONObject baseline=new JSONObject(Files.readString(Path.of("tests/package-fg/anatomy-language-baseline.json")));
        for(String context:baseline.keySet()) {
            String[] path=context.split("\\.");String id=path[0],side=path[1];
            AacItem parent=item(side+(id.startsWith("arm_")?"_arm":"_leg")),original=item(id);
            AacItem result=AacAnatomy848.INSTANCE.children(parent,Collections.singletonList(original)).get(0);
            JSONObject expected=baseline.getJSONObject(context);
            for(String language:Arrays.asList("sl","uk")) {
                check(result.getLabelByLanguage().get(language).equals(expected.getString(language+".label")),"Anatomy caption changed: "+context);
                check(result.getSpeechTextByLanguage().get(language).equals(expected.getString(language+".speech")),"Anatomy speech changed: "+context);
            }
            check(result.getId().equals(original.getId())&&result.getChildren().equals(original.getChildren())&&result.getImagePath().equals(original.getImagePath())&&result.getAudioSl().equals(original.getAudioSl()),"Context changed identity, navigation or media");
            check(original.getLabelSl().equals("original")&&original.getSemanticTags().isEmpty(),"Context mutated source icon");
            AacItem nested=AacAnatomy848.INSTANCE.children(result,Collections.singletonList(original)).get(0);
            check(nested.getLabelByLanguage().equals(result.getLabelByLanguage()),"Nested route lost body side");
        }
        for(String flag:Arrays.asList("userEdited","locked","translationManualOverride")) {
            AacItem custom=factory(new JSONObject().put("id","arm_wrist").put("labelSl","ČŠŽ — Її Єє Ґґ {p0}"));
            java.lang.reflect.Field field=AacItem.class.getDeclaredField(flag);field.setAccessible(true);field.setBoolean(custom,true);
            check(AacAnatomy848.INSTANCE.children(item("left_arm"),Collections.singletonList(custom)).get(0)==custom,"Protected original replaced");
        }
        AacItem uk=factory(new JSONObject().put("id","arm_wrist").put("baseLanguage","uk").put("content",new JSONObject().put("uk",new JSONObject().put("label","Зап’ястя")).put("de",new JSONObject().put("label","Handgelenk"))));
        AacItem mapped=AacAnatomy848.INSTANCE.children(item("right_arm"),Collections.singletonList(uk)).get(0);
        check(mapped.getSpeechText().equals(mapped.getSpeechTextByLanguage().get("uk")),"Generic speech assigned wrong original language");
        check(mapped.getLabelByLanguage().get("de").equals("Handgelenk"),"Additional language lost");
        check(AacAnatomy848.INSTANCE.children(item("other"),Collections.singletonList(uk)).get(0)==uk,"Unrelated page changed");
        StatusOrientationSettings legacy=weather("Ročni vir","https://example.invalid/weather","");
        check(legacy.sourceName("sl").equals("Ročni vir")&&legacy.sourceName("uk").equals("Власне джерело"),"Legacy source not localized");
        check(legacy.getSelectedWeatherSourceName().equals("Ročni vir")&&legacy.editableSourceName().isEmpty(),"Presentation overwrote persisted source or would save a placeholder");
        StatusOrientationSettings personal=weather("Ročni vir","https://example.invalid/weather","custom");
        check(personal.sourceName("uk").equals("Ročni vir")&&personal.editableSourceName().equals("Ročni vir"),"Explicit personal source name translated");
        String original="  Її Єє Ґґ — ČŠŽ {p0}  ";
        check(weather(original,"https://example.invalid/weather","").sourceName("uk").equals(original),"Personal weather source changed");
        check(weather("","https://example.invalid/weather","manual").sourceName("uk").equals(legacy.sourceName("uk")),"New neutral source differs from old source");
        check(weather("","","").sourceName("uk").equals("Open-Meteo — тест"),"Default source unlocalized");
        System.out.println("PASS: "+checks+" body contexts, protected originals and source-language checks");
    }
}
