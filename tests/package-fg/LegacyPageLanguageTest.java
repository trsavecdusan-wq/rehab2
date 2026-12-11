import com.rehab2.aac.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;

public final class LegacyPageLanguageTest {
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    private static String nullable(JSONObject row,String field){return row.isNull(field)?null:row.optString(field).trim().isEmpty()?null:row.optString(field).trim();}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        // Existing, checked-in V2 page graph and legacy content must remain identical.
        for(String file:Arrays.asList("drinks_v2.json","drinks_v2_test.json")) {
            JSONObject raw=new JSONObject(Files.readString(Path.of("app/src/main/assets/aac/pages/"+file)));
            AacPage page=AacV2PageAdapter.INSTANCE.toAacPage(AacV2JsonParser.INSTANCE.parse(raw));
            JSONArray nodes=raw.getJSONArray("nodes");check(page.getItems().size()==nodes.length(),"Node loss");
            Set<String> children=new HashSet<>();
            for(int i=0;i<nodes.length();i++){JSONArray ids=nodes.getJSONObject(i).getJSONArray("children");for(int n=0;n<ids.length();n++)children.add(ids.getString(n));}
            for(int i=0;i<nodes.length();i++) {
                JSONObject before=nodes.getJSONObject(i);AacItem after=page.getItems().get(i);
                check(after.getId().equals(before.getString("id")),"Node identity changed");
                check(after.getLabelSl().equals(before.getString("title")),"SL title changed");
                check(Objects.equals(after.getSpeakTextSl(),nullable(before,"speakTextSl")),"SL speech changed");
                check(Objects.equals(after.getSpeakTextUk(),nullable(before,"speakTextUk")),"UK speech changed");
                check(Objects.equals(after.getQuestionSl(),nullable(before,"questionSl")),"SL question changed");
                check(Objects.equals(after.getQuestionUk(),nullable(before,"questionUk")),"UK question changed");
                List<String> expected=new ArrayList<>();JSONArray ids=before.getJSONArray("children");for(int n=0;n<ids.length();n++)expected.add(ids.getString(n));
                check(after.getChildren().equals(expected)&&after.getPriority()==i,"Navigation/order changed");
                check(after.isRootItem()!=children.contains(after.getId())&&after.isHiddenUntilParent()==children.contains(after.getId()),"Visibility changed");
            }
        }
        String original="  Її Єє Ґґ — ČŠŽ {p0}  ";
        JSONObject node=new JSONObject().put("id","custom").put("baseLanguage","uk").put("title",original).put("titleUk","")
            .put("speechText",original).put("question",original).put("children",new JSONArray()).put("locked",true).put("userEdited",true)
            .put("labelByLanguage",new JSONObject().put("de","Deutsch").put("fr","Français").put("sl",""))
            .put("speechTextByLanguage",new JSONObject().put("de","Meine Aussage.").put("fr","Mon texte."))
            .put("questionByLanguage",new JSONObject().put("de","Welche?"));
        JSONObject raw=new JSONObject().put("version",2).put("pageId","custom_page").put("baseLanguage","uk").put("title",original)
            .put("titleByLanguage",new JSONObject().put("de","Meine Seite")).put("nodes",new JSONArray().put(node));
        String snapshot=raw.toString();AacPage page=AacV2PageAdapter.INSTANCE.toAacPage(AacV2JsonParser.INSTANCE.parse(raw));AacItem item=page.getItems().get(0);
        check(item.getBaseLanguage().equals("uk")&&item.getLabelSl().isEmpty()&&item.getSpeakTextSl()==null,"UK original falsely labelled SL");
        check(item.getLabelByLanguage().get("uk").equals(original)&&item.getSpeechTextByLanguage().get("uk").equals(original)&&item.getQuestionByLanguage().get("uk").equals(original),"Original altered/trimmed/interpolated");
        check(item.getLabelByLanguage().get("fr").equals("Français")&&item.getSpeechTextByLanguage().get("de").equals("Meine Aussage.")&&item.getQuestionByLanguage().get("de").equals("Welche?"),"Additional language lost");
        check(item.getLocked()&&item.getUserEdited(),"Protected content lost its flags");
        check(page.titleFor("de").equals("Meine Seite")&&page.titleFor("uk").equals(original)&&page.titleFor("sl").equals(original),"Page title overwrote or guessed an original");
        check(raw.toString().equals(snapshot),"Parsing mutated original JSON");
        JSONObject map=new JSONObject().put("sl","").put("ua_UA",original).put("fr",42).put("",original).put("invalid_!",original);
        Map<String,String> normalized=AacLanguageFields.Companion.textMap(map);
        check(normalized.size()==2&&normalized.get("sl").isEmpty()&&normalized.get("uk").equals(original),"Language map accepted invalid values or revived cleared text");
        JSONObject precedence=new JSONObject().put("labelSl","OLD").put("labelByLanguage",new JSONObject().put("sl",""));
        check(AacLanguageFields.Companion.read(precedence,false).getLabels().get("sl").isEmpty(),"Cleared map entry revived legacy text");
        AacProfile builtIn=new AacProfile("dom","DOM",null,AacCommunicationContext.NORMAL_COMMUNICATION,Collections.emptyList(),true,Collections.emptyMap(),false);
        check(builtIn.localizedName("uk").equals("ДІМ")&&builtIn.localizedName("sl").equals("DOM"),"Factory profile not localized");
        AacProfile personal=new AacProfile("dom",original,null,AacCommunicationContext.NORMAL_COMMUNICATION,Collections.emptyList(),true,Collections.emptyMap(),true);
        check(personal.localizedName("uk").equals(original)&&personal.localizedName("sl").equals(original),"Personal profile name replaced");
        AacProfile lockedName=new AacProfile("dom","DOM",null,AacCommunicationContext.NORMAL_COMMUNICATION,Collections.emptyList(),true,Collections.emptyMap(),true);
        check(lockedName.localizedName("uk").equals("DOM"),"Explicitly edited name translated as factory label");
        System.out.println("PASS: "+checks+" legacy page graph, language maps and original-content checks");
    }
}
