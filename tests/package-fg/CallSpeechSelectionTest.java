import com.rehab2.aac.*;
import com.rehab2.calls.CallSpeechSelection;
import com.rehab2.settings.L10n;
import java.nio.file.Path;
import java.util.*;
import org.json.*;
public final class CallSpeechSelectionTest {
    private static int n;
    private static void check(boolean value,String why){n++;if(!value)throw new AssertionError(why);}
    private static void field(AacItem item,String key,Object value)throws Exception {var f=AacItem.class.getDeclaredField(key);f.setAccessible(true);f.set(item,value);}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        AacItem factory=DraftContent.INSTANCE.toItem(new JSONObject().put("id","water").put("labelSl","VODA"));
        field(factory,"userEdited",false);field(factory,"meaningId","drink.water");
        for(String source:List.of("sl","uk")){
            String original=L10n.INSTANCE.text("content.starter.water.speech",source);
            var selection=CallSpeechSelection.Companion.create(original,source,factory);
            check(selection.getSemantic().equals("content.starter.water.speech"),"Missing semantic key");
            for(String target:List.of("sl","uk")){
                var choice=selection.choose(target);
                check(choice.getText().equals(L10n.INSTANCE.text("content.starter.water.speech",target)),"Wrong heard language");
                check(choice.getLanguage().equals(target)&&!choice.getOriginalFallback(),"Wrong language metadata");
            }
            check(selection.choose("de").getText().equals(original)&&selection.choose("de").getOriginalFallback(),"Missing language fabricated");
            check(selection.getCatalogRevision().equals(CallSpeechSelection.Companion.create(original,source,factory).getCatalogRevision()),"Unstable version");
            for(String protectedFlag:List.of("locked","userEdited","translationManualOverride")){
                field(factory,protectedFlag,true);
                check(CallSpeechSelection.Companion.create(original,source,factory).getVariants().size()==1,"Protected content translated by ID");
                field(factory,protectedFlag,false);
            }
            check(CallSpeechSelection.Companion.create("Čisto osebna druga vsebina",source,factory).getVariants().size()==1,"Changed text translated by ID");
            field(factory,"meaningId",null);
            check(CallSpeechSelection.Companion.create(original,source,factory).getVariants().size()==1,"Unverified meaning used");
            field(factory,"meaningId","drink.water");
        }
        for(String id:List.of("yes","no","not_this","water","tea","coffee","juice","bread","soup","outside","home","room","shop")){
            var option=DraftContent.INSTANCE.toItem(new JSONObject().put("id",id).put("labelSl","TEST"));
            field(option,"userEdited",false);field(option,"meaningId","test."+id);
            String key="content.answer."+id;
            for(String src:List.of("sl","uk")){
                String original=L10n.INSTANCE.text(key,src);
                String dst=src.equals("sl")?"uk":"sl";
                var phrase=CallSpeechSelection.Companion.create(original,src,option);
                check(phrase.getSemantic().equals(key),"Wrong answer meaning");
                check(phrase.choose(dst).getText().equals(L10n.INSTANCE.text(key,dst)),"Changed answer in transfer");
                field(option,"userEdited",true);
                check(CallSpeechSelection.Companion.create(original,src,option).choose(dst).getOriginalFallback(),"Personal response translated by ID");
                field(option,"userEdited",false);
            }
        }
        var free=CallSpeechSelection.Companion.create("Не перекладайте моє ім’я.","uk",null);
        check(free.choose("sl").getText().equals(free.getOriginal())&&free.choose("sl").getLanguage().equals("uk"),"Original altered");
        check(!free.getCatalogRevision().equals(CallSpeechSelection.Companion.create(free.getOriginal()+"!","uk",null).getCatalogRevision()),"Changed source shared version");
        AacItem personal=DraftContent.INSTANCE.toItem(new JSONObject().put("id","water").put("baseLanguage","sl").put("content",new JSONObject()
            .put("sl",new JSONObject().put("label","Osebno").put("speech","Moje osebno sporočilo."))
            .put("uk",new JSONObject().put("label","Особисте").put("speech","Моє особисте повідомлення."))));
        var source=AacTranslationSource.Companion.from(personal);
        check(CallSpeechSelection.Companion.create(source.getSpeech(),"sl",personal).getVariants().size()==1,"Unstamped inherited translation trusted");
        field(personal,"translationCacheMeta",Map.of("uk",new AacTranslationCacheEntry("sl",source.getText(),source.getFingerprint(),"uk","test","test","test")));
        var valid=CallSpeechSelection.Companion.create(source.getSpeech(),"sl",personal);
        check(valid.choose("uk").getText().equals("Моє особисте повідомлення.")&&!valid.choose("uk").getOriginalFallback(),"Current personal translation rejected");
        field(personal,"speechTextByLanguage",Map.of("sl","Popravljeno osebno sporočilo.","uk","Моє особисте повідомлення."));
        check(CallSpeechSelection.Companion.create("Popravljeno osebno sporočilo.","sl",personal).getVariants().size()==1,"Stale personal translation accepted");
        System.out.println("VERIFIED "+n+" speech snapshot checks: SL/SL, SL/UK, UK/SL, UK/UK, exact semantic provenance, personal fingerprints, stale translations and original fallback");
    }
}
