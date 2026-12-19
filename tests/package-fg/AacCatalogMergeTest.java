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
        // All pages, arbitrary depth, shared visibleUnder links, cycles and true orphans.
        List<AacItem> tree=new ArrayList<>();
        for(int i=0;i<500;i++) {
            JSONObject row=new JSONObject().put("id","node_"+i).put("isRootItem",false)
                .put("children",new JSONArray(i<499?List.of("node_"+(i+1)):List.of("node_1")));
            if(i==0)row.put("placements",new JSONArray().put(new JSONObject().put("pageId","page_9").put("position5x5",8)));
            tree.add(parse(row));
        }
        AacItem shared=parse(new JSONObject().put("id","shared").put("isRootItem",false).put("visibleUnderIds",new JSONArray(List.of("node_2","node_490"))));
        AacItem orphan=parse(new JSONObject().put("id","orphan").put("isRootItem",false));tree.add(shared);tree.add(orphan);
        var graph=ReviewRoutes.build(tree,List.of("node_0"));
        check(graph.path("shared").equals(List.of("node_0","node_1","node_2","shared")),"Shortest shared path");
        check(graph.path("node_499").size()==500 && graph.path("orphan")==null,"Deep tree, cycle and orphan");
        var reordered=new ArrayList<>(tree);
        Collections.reverse(reordered);
        check(ReviewRoutes.build(reordered,List.of("node_0")).path("shared").equals(graph.path("shared")),"Stable shortest path");
        var later=parse(new JSONObject().put("id","later").put("targetPageId","custom"));
        var placed=parse(new JSONObject().put("id","placed").put("isRootItem",false).put("placements",
            new JSONArray().put(new JSONObject().put("pageId","custom").put("position5x5",6))));
        var hidden=parse(new JSONObject().put("id","disabled").put("activeForPatient",false));
        var exit=parse(new JSONObject().put("id","no").put("targetPageId","custom"));
        var catalog=List.of(later,placed,hidden,exit);
        var linked=ReviewRoutes.build(catalog,List.of("later","disabled","no"));
        check(linked.path("placed").equals(List.of("later","placed")) && linked.path("disabled")==null,"Second page and inactive item");
        check(ReviewRoutes.build(catalog,List.of("no")).path("placed")==null,"NE is not a page entrance");
        check(ReviewRoutes.build(List.of(later,placed,placed),List.of("later")).path("placed")==null,"Ambiguous target held");
        check(tree.size()==502 && tree.get(500).equals(shared),"Review leaves original tree intact");
        Set<String> reachable=AacCatalogGraph.INSTANCE.reachable(tree);
        check(reachable.size()==501&&reachable.contains("shared")&&!reachable.contains("orphan"),"All later pages/deep/shared routes; cycles terminate; orphan remains explicit");
        check(AacCatalogGraph.INSTANCE.storedChildren(tree.get(2),tree).contains(shared),"Shared child first route");
        check(AacCatalogGraph.INSTANCE.storedChildren(tree.get(490),tree).contains(shared),"Shared child second route");
        check(AacCatalogGraph.INSTANCE.withStoredRoutes(List.of(tree.get(1)),List.of(tree.get(1),shared)).equals(List.of(tree.get(1),shared)),"Default drink choices retain extra personal child without duplication");
        check(AacCatalogGraph.INSTANCE.withStoredRoutes(Collections.emptyList(),List.of(shared)).equals(List.of(shared)),"Legacy terminal cannot hide a saved child");
        for(String id:List.of("wc","please")) {
            List<String> old=id.equals("wc")?List.of("wc_wet","wc_dirty","wc_wet_and_dirty","nurse_help"):
                List.of("help","wait","repeat","slower","come_to_me","look_at_me","turn_me","fix_me","pogovor","socialno");
            JSONObject raw=new JSONObject().put("id",id).put("children",new JSONArray(old)).put("imagePath","system/test.png");
            AacItem original=parse(raw);
            AacItem diaper=AacStarterContentV1.INSTANCE.items().stream().filter(i->i.getId().equals("wc_diaper_change")).findFirst().orElseThrow();
            AacItem legacyDiaper=parse(new JSONObject().put("id","wc_diaper_change").put("visibleUnderIds",new JSONArray()));
            AacItem mergedDiaper=AacCatalogMerge.INSTANCE.merge(diaper,legacyDiaper,Collections.emptyList());
            check(AacCatalogGraph.INSTANCE.storedChildren(original,List.of(original,mergedDiaper)).contains(mergedDiaper),"Existing merged child already supplies shared diaper route: "+id);
            check(original.getChildren().equals(old),"Shared route does not rewrite parent: "+id);
        }
        JSONObject spec=new JSONObject(java.nio.file.Files.readString(Path.of(args[0]).getParent().resolve("lana-grid-v4.json")));
        Method overlay=AacGridV4.class.getDeclaredMethod("overlaySpec",JSONObject.class,Collection.class);overlay.setAccessible(true);
        for(String flag:List.of("userEdited","locked","translationManualOverride")) {
            AacItem personal=parse(saved("thirsty").put(flag,true));
            List<?> shown=(List<?>)overlay.invoke(AacGridV4.INSTANCE,spec,List.of(personal));
            AacItem retained=(AacItem)shown.stream().filter(x->((AacItem)x).getId().equals("thirsty")).findFirst().orElseThrow();
            check(retained.equals(personal),"V4 preserves entire protected page route and empty children: "+flag);
        }
        AacItem omitted=parse(new JSONObject().put("id","hungry").put("imagePath",""));
        AacItem custom=parse(saved("private-extra").put("locked",true));
        List<AacItem> filled=AacCatalogMerge.INSTANCE.withDefaults(List.of(fallback),List.of(omitted,custom));
        check(filled.size()==2,"Diagnostic catalogue retains unknown personal records");
        check(filled.get(0).getImagePath().equals(fallback.getImagePath()),"Missing old path uses the same known default as runtime merge");
        check(filled.get(1).equals(custom),"Diagnostic merge preserves complete personal record");
        check(omitted.getImagePath().isEmpty(),"Diagnostic merge does not mutate saved object");
        AacItem protectedBlank=parse(new JSONObject().put("id","hungry").put("imagePath","").put("userEdited",true));
        check(AacCatalogMerge.INSTANCE.withDefaults(List.of(fallback),List.of(protectedBlank)).get(0).getImagePath().isEmpty(),"Explicit text-only choice remains text-only");
        Map<String,List<String>> deep=new HashMap<>();
        for(int i=0;i<9999;i++)deep.put("s"+i,List.of("s"+(i+1),"s0"));
        deep.put("s9999",List.of("s1"));
        check(AacCatalogGraph.INSTANCE.reaches(deep,"s0","s9999"),"deep route without VM stack growth");
        check(AacCatalogGraph.INSTANCE.reaches(deep,"s9999","s0"),"back edge after deep route");
        check(!AacCatalogGraph.INSTANCE.reaches(deep,"s0","absent"),"terminate on unrelated shared cycle");
        check(AacCatalogGraph.INSTANCE.reaches(deep,"s1","s1"),"direct loop");
        System.out.println("PASS: "+checks+" AAC catalogue preservation checks");
    }
}
