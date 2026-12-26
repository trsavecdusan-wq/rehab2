import com.rehab2.aac.AacItem;
import com.rehab2.aac.DraftContent;
import org.json.*;
import java.nio.file.Path;
import java.util.*;

/** Exercises the compiled APK adapter, including legacy journals and unbundled languages. */
public final class DraftContentTest {
    private static final DraftContent content=DraftContent.INSTANCE;
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    private static JSONObject fields(String label,String speech) {
        return new JSONObject().put("label",label).put("speech",speech).put("reason","Razlog / Причина")
            .put("motif","ČŠŽ — Її Єє Ґґ 🙂").put("meaning","Pomen / Значення").put("placement","Mesto / Розміщення");
    }
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        String question="Izvirno vprašanje / Початкове запитання {label} 🙂";
        JSONObject legacy=new JSONObject().put("id","draft_test").put("question",question).put("labelSl","Želim čaj")
            .put("speechSl","Želim čaj.").put("labelUk","Хочу чай").put("speechUk","Я хочу чаю.")
            .put("reason","Izvirni razlog").put("motif","Čaj").put("meaningSl","Prošnja").put("placementSl","Želim")
            .put("image","personal.img").put("extension",new JSONObject().put("keep",true)).put("parent","please");
        String before=legacy.toString();
        check(content.value(legacy,"uk","speech").equals("Я хочу чаю."),"Legacy Ukrainian speech lost");
        check(content.canonical(legacy).getJSONObject("sl").getString("reason").equals("Izvirni razlog"),"Legacy original reason lost");
        check(content.value(legacy,"uk","reason").isEmpty(),"SL original presented as UK translation");
        check(legacy.toString().equals(before),"Reading a legacy journal rewrote it");
        check(content.complete(legacy,content.approvedLanguages(legacy)),"Old approval invalidated");

        JSONObject incoming=new JSONObject().put("baseLanguage","uk").put("content",new JSONObject()
            .put("sl",fields("Čaj","Želim čaj.")).put("uk",fields("Чай","Я хочу чаю."))
            .put("de",fields("Tee","Ich möchte Tee.")));
        legacy.put("baseLanguage","uk");content.copyIncoming(legacy,incoming);
        for(String language:Arrays.asList("sl","uk","de"))for(String field:content.getFields())
            check(content.value(legacy,language,field).equals(incoming.getJSONObject("content").getJSONObject(language).getString(field)),"Lost translated draft field: "+language+"/"+field);
        check(legacy.getString("question").equals(question),"Replaced original question");
        check(legacy.getString("image").equals("personal.img")&&legacy.getJSONObject("extension").getBoolean("keep"),"Lost image or extension");
        check(legacy.getString("reason").equals(content.value(legacy,"uk","reason")),"Wrong legacy alias language");

        String german=legacy.getJSONObject("content").getJSONObject("de").toString();
        content.set(legacy,"uk","label","Новий підпис");
        check(legacy.getString("labelUk").equals("Новий підпис"),"Compatibility alias not updated");
        check(legacy.getJSONObject("content").getJSONObject("de").toString().equals(german),"Editing UK changed another language");
        content.set(legacy,"sl","speech","");
        check(content.canonical(legacy).getJSONObject("sl").getString("speech").isEmpty()&&legacy.getString("speechSl").isEmpty(),"Cleared text restored from old alias");
        check(!content.complete(legacy,Arrays.asList("sl","uk")),"Incomplete draft falsely ready");
        content.set(legacy,"sl","speech","Želim čaj.");content.markApprovedLanguages(legacy,Arrays.asList("sl","uk"));
        content.set(legacy,"fr","label","Thé");
        check(content.complete(legacy,content.approvedLanguages(legacy)),"New incomplete translation invalidated prior approval");
        AacItem item=content.toItem(legacy);
        check(item.getBaseLanguage().equals("uk")&&item.getSpeechText().equals("Я хочу чаю."),"Generic speech assigned wrong language");
        check(item.getLabelByLanguage().get("de").equals("Tee")&&item.getSpeechTextByLanguage().get("de").equals("Ich möchte Tee."),"Additional language lost on approval");
        check(item.getParentId().equals("please")&&item.getVisibleUnderIds().equals(Arrays.asList("please"))&&!item.isRootItem()&&item.isHiddenUntilParent(),"Approval changed placement");
        check(item.getId().equals("draft_test")&&item.getUserEdited()&&!item.getAddsToSentence()&&item.getSpeaksImmediately(),"Approval changed behavior");

        JSONObject onlyGerman=new JSONObject().put("id","draft_german").put("baseLanguage","de").put("content",new JSONObject().put("de",fields("Tee","Ich möchte Tee.")));
        content.markApprovedLanguages(onlyGerman,Arrays.asList("de"));AacItem germanItem=content.toItem(onlyGerman);
        check(germanItem.getLabelSl().isEmpty()&&germanItem.getSpeechText().equals("Ich möchte Tee."),"Non-SL base falsely translated into SL");
        check(content.complete(onlyGerman,content.approvedLanguages(onlyGerman)),"Content adapter requires fixed language pair");
        for(Object bad:new Object[]{42,JSONObject.NULL,"x".repeat(2001)}) {
            String saved=legacy.toString();
            JSONObject badInput=new JSONObject().put("content",new JSONObject().put("uk",new JSONObject().put("label",bad)));
            try{content.copyIncoming(legacy,badInput);throw new AssertionError("Accepted invalid field");}catch(IllegalArgumentException expected){checks++;}
            check(legacy.toString().equals(saved),"Invalid import partially rewrote journal");
        }
        // New icons may only be added. Everything the patient already knows stays byte for byte the same.
        List<AacItem> known=new ArrayList<>();
        for(String[] v:new String[][]{{"yes",""},{"food",""},{"soup","food"},{"bread","food"}})
            known.add(content.toItem(new JSONObject().put("id",v[0]).put("labelSl",v[0]).put("speechSl",v[0]).put("parent",v[1])));
        known=content.append(known.subList(0,2),known.subList(2,4));
        check(content.isMenu(known.get(1))&&!content.isMenu(known.get(0)),"Menu or speaking icon misread");
        List<AacItem> extra=new ArrayList<>();
        extra.add(content.toItem(new JSONObject().put("id","draft_a").put("labelSl","Jogurt").put("speechSl","Jogurt.").put("parent","food")));
        extra.add(content.toItem(new JSONObject().put("id","draft_b").put("labelSl","Odeja").put("speechSl","Odejo.").put("parent","")));
        extra.add(content.toItem(new JSONObject().put("id","yes").put("labelSl","Zamenjava").put("speechSl","Zamenjava.").put("parent","")));
        List<AacItem> after=content.append(known,extra);
        check(after.size()==known.size()+2,"An existing icon was replaced or lost");
        for(int i=0;i<known.size();i++)if(i!=1)check(after.get(i).equals(known.get(i)),"Existing icon changed");
        check(after.get(1).getChildren().equals(Arrays.asList("soup","bread","draft_a")),"Existing sub-icons moved");
        check(after.get(1).getLabelSl().equals("food")&&after.get(1).getOpensSubicons()==known.get(1).getOpensSubicons(),"Menu itself changed");
        check(extra.get(1).getPriority()==Integer.MAX_VALUE&&extra.get(1).isRootItem(),"New main icon is not last");
        System.out.println("PASS: "+checks+" multilingual draft storage, original evidence and approval checks");
    }
}
