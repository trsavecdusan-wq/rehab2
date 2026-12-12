import com.rehab2.aac.*;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.*;
import org.json.*;

/** Use the production parser and merge, including fields omitted by the old UI overlay. */
public final class AacCatalogMergeTest {
    static int checks;
    static void check(boolean value, String why) { checks++; if (!value) throw new AssertionError(why); }
    static AacItem parse(JSONObject json) throws Exception {
        Method method=AacLocalJsonLoader.class.getDeclaredMethod("parseItem",JSONObject.class,int.class);
        method.setAccessible(true);
        return (AacItem)method.invoke(AacLocalJsonLoader.INSTANCE,json,0);
    }
    static JSONObject saved(String id) {
        return new JSONObject().put("id",id).put("labelSl","Osebni napis").put("labelUk","Мій напис")
            .put("speakTextSl","Moj osebni stavek.").put("speakTextUk","Моя фраза.")
            .put("imagePath","custom/my-photo.jpg").put("iconSource","CUSTOM_PHOTO")
            .put("audioSl","audio/own-recording.mp3").put("meaningId","personal.meaning")
            .put("meaning","Personal meaning").put("meaningType","BODY_PART").put("meaningGroup","personal")
            .put("semanticTags",new JSONArray(List.of("personal-tag")))
            .put("learningModeEnabled",false).put("guidedQuestionsEnabled",false)
            .put("children",new JSONArray()).put("visibleUnderIds",new JSONArray(List.of("personal_parent")))
            .put("actionType","open_page").put("targetPageId","personal_page").put("isRootItem",false)
            .put("placements",new JSONArray().put(new JSONObject().put("pageId","personal_page").put("position5x5",17)))
            .put("opensSubicons",true).put("canAppearInMultipleParents",false).put("protectedPlacement",true);
    }
    public static void main(String[] args) throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        AacItem fallback=parse(new JSONObject().put("id","hungry").put("labelSl","System label")
            .put("imagePath","system/hungry.png").put("children",new JSONArray(List.of("default_child")))
            .put("meaningId","system.meaning"));
        for(String flag:List.of("userEdited","locked","translationManualOverride","modifiedByTherapist")) {
            AacItem personal=parse(saved("hungry").put(flag,true));
            AacItem merged=AacCatalogMerge.INSTANCE.merge(fallback,personal,Collections.emptyList());
            check(merged.equals(personal),"Protected whole object preserved: "+flag);
            AacItem shown=AacHomeLayout.INSTANCE.decorate(merged);
            check(shown.getLabelSl().equals("Osebni napis"),"Home overlay cannot undo edit: "+flag);
            check(shown.getImagePath().equals(personal.getImagePath()),"Photo path: "+flag);
            check(shown.getAudioSl().equals(personal.getAudioSl()),"Recorded voice: "+flag);
            check(shown.getChildren().isEmpty(),"Intentional empty links: "+flag);
        }
        AacItem plain=parse(saved("hungry"));
        AacItem merged=AacCatalogMerge.INSTANCE.merge(fallback,plain,plain.getPlacements());
        check(merged.getAudioSl().equals(plain.getAudioSl()),"Legacy audio not dropped");
        check(merged.getMeaningId().equals(plain.getMeaningId()),"Semantic ID not replaced");
        check(merged.getSemanticTags().equals(plain.getSemanticTags()),"Semantic tags retained");
        check(!merged.getLearningModeEnabled()&&!merged.getGuidedQuestionsEnabled(),"Explicit mode choices retained");
        check(merged.getActionType().equals("open_page")&&merged.getTargetPageId().equals("personal_page"),"Page route retained");
        check(!merged.getCanAppearInMultipleParents()&&merged.getProtectedPlacement(),"Placement metadata retained");
        check(merged.getChildren().equals(List.of("default_child")),"Unedited legacy omission keeps compatibility fallback");
        AacItem absent=parse(new JSONObject().put("id","hungry"));
        check(AacCatalogMerge.INSTANCE.merge(fallback,absent,Collections.emptyList()).getMeaningId().equals("system.meaning"),"Missing legacy semantics filled");
        check(plain.getChildren().isEmpty(),"Stored object never mutated");
        try { AacCatalogMerge.INSTANCE.merge(fallback,parse(saved("eye")),Collections.emptyList()); throw new AssertionError("Different IDs accepted"); }
        catch(IllegalArgumentException expected) {checks++;}
        System.out.println("PASS: "+checks+" AAC catalogue preservation checks");
    }
}
