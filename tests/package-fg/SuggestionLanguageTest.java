import com.rehab2.aac.*;
import com.rehab2.aac.ai.*;
import com.rehab2.settings.L10n;
import java.nio.file.*;
import java.util.*;
import org.json.*;

/** Real draft storage/duplicate detection, synthetic originals, no patient catalog writer. */
public final class SuggestionLanguageTest {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static com.rehab2.aac.ai.AacSuggestion suggestion(String id,JSONObject content) {
        return new com.rehab2.aac.ai.AacSuggestion(id,10L,10L,"meaning_"+id,"","","","",null,Collections.emptyList(),
            "fixture","  „Я хочу.“ — izvirnik\n\uD83C\uDF3B  ",.75,SuggestionStatus.DETECTED,TemporaryCategory.OTHER,null,"  clinical original  ","sl",Collections.emptyMap()).withContent(content);
    }
    private static JSONObject fields(String label,String speech){return new JSONObject().put("label",label).put("speech",speech);}
    private static void rejects(Runnable action,String key) {
        try {action.run();throw new AssertionError("Expected rejection: "+key);}
        catch(L10n.Failure e) {
            check(e.getLocalized().getKey().equals(key),"Wrong localized validation");
            check(!L10n.INSTANCE.userError(e,"sl").equals(L10n.INSTANCE.userError(e,"uk")),"Validation language ignored");
        }
    }
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        Path root=Files.createTempDirectory("rehab-suggestion-language-");
        JSONObject old=new JSONObject().put("id","legacy").put("createdAt",1).put("updatedAt",2)
            .put("normalizedMeaning","legacy_only").put("labelSl","  Stari napis  ").put("labelUk","  Старий напис  ")
            .put("speechSl","Izvirni govor.").put("speechUk","Первинне мовлення.").put("suggestedParentId","parent")
            .put("semanticTags",new JSONArray()).put("sourceType","LOCAL").put("sourceContext","Original context")
            .put("confidence",.5).put("status","ADMIN_REVIEW").put("temporaryCategory","OTHER").put("duplicateOfItemId","").put("adminNote","Original note");
        Path file=root.resolve("suggestions.json");Files.writeString(file,new JSONArray().put(old).toString());byte[] before=Files.readAllBytes(file);
        AacItem catalogItem=DraftContent.INSTANCE.toItem(new JSONObject().put("id","catalog_fr").put("baseLanguage","fr")
            .put("content",new JSONObject().put("fr",fields("Une pomme","Une pomme."))));
        AacSuggestionRepository repo=new AacSuggestionRepository(root.toFile(),()->Collections.singletonList(catalogItem));
        com.rehab2.aac.ai.AacSuggestion legacy=repo.listAll().get(0);
        check(legacy.label("sl").equals("  Stari napis  ")&&legacy.label("uk").equals("  Старий напис  "),"Legacy originals changed");
        check(Arrays.equals(before,Files.readAllBytes(file)),"Reading rewrote old storage");
        check(legacy.getBaseLanguage().equals("sl")&&legacy.getSuggestedParentId().equals("parent"),"Legacy structure lost");
        JSONObject content=new JSONObject().put("baseLanguage","uk").put("labelSl","obsolete fallback")
            .put("content",new JSONObject().put("uk",fields("Їжак ґанок","Оригінальний голос."))
                .put("sl",fields("","")) .put("fr",fields("  texte conservé  ","  parole originale  ")));
        com.rehab2.aac.ai.AacSuggestion original=suggestion("uk_only",content),saved=repo.create(original);
        check(saved.getBaseLanguage().equals("uk")&&saved.label("sl").isEmpty()&&saved.getLabelSl().isEmpty(),"SL became mandatory or explicit blank lost");
        check(saved.label("uk").equals("Їжак ґанок"),"Cyrillic changed");
        check(saved.label("fr").equals("  texte conservé  ")&&saved.speech("fr").equals("  parole originale  "),"Unsupported-pack original lost");
        check(saved.getSourceContext().equals(original.getSourceContext())&&saved.getAdminNote().equals(original.getAdminNote()),"Clinical evidence changed");
        JSONObject edit=saved.contentJson();DraftContent.INSTANCE.set(edit,"uk","label","Новий напис");
        repo.update(saved.withContent(edit));
        com.rehab2.aac.ai.AacSuggestion loaded=repo.listAll().stream().filter(s->s.getId().equals("uk_only")).findFirst().get();
        check(loaded.label("uk").equals("Новий напис")&&loaded.label("fr").equals(saved.label("fr")),"Edit discarded another language");
        check(loaded.getCreatedAt()==10&&loaded.getSourceContext().equals(saved.getSourceContext()),"Edit changed original metadata");
        repo.approve("uk_only",false);
        check(repo.listAll().stream().filter(s->s.getId().equals("uk_only")).findFirst().get().getStatus()==SuggestionStatus.APPROVED,"UK-only approval failed");
        check(!root.resolve("aac_items.json").toFile().exists(),"Review wrote production catalog");
        com.rehab2.aac.ai.AacSuggestion duplicate=suggestion("fr_duplicate",new JSONObject().put("baseLanguage","fr").put("content",new JSONObject().put("fr",fields("Une pomme","Autre phrase."))));
        check(repo.duplicate(duplicate).getKind()==DuplicateKind.EXACT_DUPLICATE,"Duplicate matcher ignored language outside SL/UK");
        repo.create(duplicate);byte[] beforeRejected=Files.readAllBytes(file);
        rejects(()->repo.approve("fr_duplicate",false),"screen.ai.error.exactDuplicate");
        check(Arrays.equals(beforeRejected,Files.readAllBytes(file)),"Rejected approval changed file");
        rejects(()->repo.create(suggestion("missing_base",new JSONObject().put("baseLanguage","uk").put("content",new JSONObject().put("fr",fields("Texte","Texte."))))),"screen.ai.error.required");
        check(Arrays.equals(beforeRejected,Files.readAllBytes(file)),"Invalid draft changed file");
        AacSuggestionRepository second=new AacSuggestionRepository(root.resolve("other-patient").toFile(),Collections::emptyList);
        check(second.listAll().isEmpty(),"Another profile inherited originals");
        // A new language pack adds edit fields without rewriting any stored original.
        check(loaded.languages().containsAll(Arrays.asList("sl","uk","fr")),"Editor omitted stored or supported language");
        check(new JSONArray(Files.readString(file)).getJSONObject(1).getJSONObject("content").getJSONObject("sl").getString("label").isEmpty(),"Stored explicit blank resurrected legacy alias");
        System.out.println("PASS: "+checks+" multilingual AI review, original storage and duplicate checks");
    }
}
