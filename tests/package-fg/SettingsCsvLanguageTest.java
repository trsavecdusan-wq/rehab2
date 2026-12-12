import com.rehab2.settings.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.json.*;

/** Actual compiled importer: localized human labels never decide identity, type or permission. */
public final class SettingsCsvLanguageTest {
    static int checks;
    static final SettingsCsv CSV=SettingsCsv.INSTANCE;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    static byte[] bytes(List<List<String>> rows){return SafeCsv.write(rows).getBytes(StandardCharsets.UTF_8);}
    static List<List<String>> rows(byte[] bytes){return SafeCsv.read(new String(bytes,StandardCharsets.UTF_8));}
    static List<String> item(List<List<String>> rows,String id){return rows.stream().filter(r->r.get(0).equals(id)).findFirst().orElseThrow();}
    static void invalid(List<List<String>> rows,SettingsStore.Snapshot snapshot){
        boolean failed=false;
        try{failed=!CSV.preview(bytes(rows),snapshot,false).getValid();}catch(IllegalArgumentException|IllegalStateException expected){failed=true;}
        check(failed,"Invalid import accepted");
    }
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        JSONObject values=new JSONObject();
        for(SettingsCatalog.Spec spec:SettingsCatalog.INSTANCE.getAll())values.put(spec.getKey(),spec.getDefaultValue());
        values.put("voice","=ORIGINAL; ČŠŽ Її Ґґ");
        String owner="00000000-0000-4000-8000-000000000001";
        SettingsStore.Snapshot snapshot=new SettingsStore.Snapshot(owner,7L,values);
        String original=values.toString();
        for(String language:Arrays.asList("sl","uk")){
            byte[] data=CSV.export(snapshot,language,false);List<List<String>> rows=rows(data);
            check(rows.get(0).get(1).equals("2")&&rows.get(1).equals(CSV.getColumns()),"Missing stable machine header");
            check(CSV.preview(data,snapshot,false).getValid()&&CSV.preview(data,snapshot,false).getChanges().isEmpty(),"Same-value roundtrip");
            check(item(rows,"learning.voice").get(4).equals("=ORIGINAL; ČŠŽ Її Ґґ"),"Original or CSV escaping lost");
            item(rows,"learning.rounds").set(4,"5");
            check(CSV.preview(bytes(rows),snapshot,false).getChanges().equals(Collections.singletonMap("learning.rounds","5")),"Wrong canonical change");
            // A newer language pack can rename all titles; none of those labels are machine fields.
            for(int i=0;i<rows.get(2).size();i++)rows.get(2).set(i,"Оновлений заголовок "+i);
            rows.get(0).set(3,"de-DE");
            check(CSV.preview(bytes(rows),snapshot,false).getValid(),"Missing/changed display language rejected valid identifiers");
            List<List<String>> old=rows(data);old.get(0).set(1,"1");old.remove(1);
            check(CSV.preview(bytes(old),snapshot,false).getValid(),"Existing v1 export no longer readable");
            for(String previous:Arrays.asList("fg-learning-1","fg-catalog-2","fg-catalog-3","fg-catalog-4","fg-catalog-5","fg-catalog-6","fg-catalog-7","fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11")){
                old=rows(data);old.get(0).set(2,previous);
                Set<String> namespaces=new HashSet<>(Arrays.asList("learning"));
                if(!previous.equals("fg-learning-1"))namespaces.add("usage");
                if(!previous.equals("fg-learning-1")&&!previous.equals("fg-catalog-2"))namespaces.add("games");
                if(Arrays.asList("fg-catalog-4","fg-catalog-5","fg-catalog-6","fg-catalog-7","fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11").contains(previous))namespaces.add("drawing");
                if(Arrays.asList("fg-catalog-7","fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11").contains(previous))namespaces.add("mirror");
                if(Arrays.asList("fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11").contains(previous))namespaces.add("modules");
                Set<String> excluded=new HashSet<>(List.of("games.memoriesLevel","games.memoriesPhotosEnabled"));
                if(!previous.equals("fg-catalog-11"))excluded.add("games.coffeeLevel");
                if(!Arrays.asList("fg-catalog-10","fg-catalog-11").contains(previous))excluded.add("games.gardenLevel");
                if(!Arrays.asList("fg-catalog-9","fg-catalog-10","fg-catalog-11").contains(previous))excluded.add("games.sortingLevel");
                if(!Arrays.asList("fg-catalog-6","fg-catalog-7","fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11").contains(previous))excluded.addAll(Arrays.asList("games.puzzleLevel","games.puzzlePhotosEnabled"));
                if(!Arrays.asList("fg-catalog-5","fg-catalog-6","fg-catalog-7","fg-catalog-8","fg-catalog-9","fg-catalog-10","fg-catalog-11").contains(previous))excluded.addAll(Arrays.asList("games.bubblesLevel","games.butterflyLevel"));
                for(int i=old.size()-1;i>=3;i--){String id=old.get(i).get(0);if(!namespaces.contains(id.split("\\.")[0])||excluded.contains(id))old.remove(i);}
                for(int i=3;i<old.size();i++)old.get(i).set(12,previous);
                check(CSV.preview(bytes(old),snapshot,false).getValid(),"Previous catalog CSV no longer readable");
                String injection=previous.equals("fg-catalog-11")?"games.memoriesLevel":previous.equals("fg-catalog-10")?"games.coffeeLevel":previous.equals("fg-catalog-9")?"games.gardenLevel":previous.equals("fg-catalog-8")?"games.sortingLevel":previous.equals("fg-catalog-7")?"modules.moduleOrder":previous.equals("fg-catalog-6")?"mirror.mirrorPhoto":previous.equals("fg-catalog-5")?"games.puzzleLevel":previous.equals("fg-catalog-4")?"games.bubblesLevel":"drawing.drawingEnabled";
                List<String> injected=new ArrayList<>(item(rows(data),injection));injected.set(12,previous);old.add(injected);invalid(old,snapshot);
            }
            for(int column:new int[]{0,3,5,6,7,8,9,10,11,12,13,14}){
                List<List<String>> bad=rows(data);item(bad,"learning.rounds").set(column,"tampered");invalid(bad,snapshot);
            }
            List<List<String>> bad=rows(data);item(bad,"learning.rounds").set(4,"999");invalid(bad,snapshot);
            bad=rows(data);bad.add(new ArrayList<>(item(bad,"learning.rounds")));invalid(bad,snapshot);
            bad=rows(data);item(bad,"learning.rounds").set(0,"patient.age");invalid(bad,snapshot);
            bad=rows(data);Collections.swap(bad.get(1),3,4);invalid(bad,snapshot);
            bad=rows(data);bad.get(0).set(1,"999");invalid(bad,snapshot);
            bad=rows(data);bad.get(0).set(3,"../../private");invalid(bad,snapshot);
            SettingsStore.Snapshot newer=new SettingsStore.Snapshot(owner,8L,values);
            check(!CSV.preview(data,newer,false).getValid(),"Stale revision accepted");
            SettingsStore.Snapshot other=new SettingsStore.Snapshot("00000000-0000-4000-8000-000000000002",7L,values);
            check(!CSV.preview(data,other,false).getValid(),"Another patient's export accepted");
            byte[] template=CSV.export(snapshot,language,true);
            check(CSV.preview(template,other,true).getValid()&&!CSV.preview(template,other,false).getValid(),"Template acceptance not explicit");
            byte[] selected=CSV.exportSelectedTemplate(snapshot,language,Arrays.asList("learning.level","games.memoryPairs"));
            List<List<String>> selectedRows=rows(selected);
            check(selectedRows.size()==5&&selectedRows.subList(3,5).stream().map(r->r.get(0)).collect(java.util.stream.Collectors.toSet()).equals(new HashSet<>(Arrays.asList("learning.level","games.memoryPairs"))),"Selected template exported unselected fields");
            check(CSV.preview(selected,other,true).getValid()&&!CSV.preview(selected,other,false).getValid(),"Selected template bypassed explicit template import");
            check(!new String(selected,StandardCharsets.UTF_8).contains(owner)&&!new String(selected,StandardCharsets.UTF_8).contains("ORIGINAL"),"Template leaked identity or personal voice");
            for(List<String> rejected:Arrays.asList(Collections.<String>emptyList(),Arrays.asList("learning.level","learning.level"),Arrays.asList("learning.level","unknown.field"),Arrays.asList("learning.voice"),Arrays.asList("learning.source"),Arrays.asList("usage.tracking"),Arrays.asList("usage.startedOn"),Arrays.asList("games.puzzlePhotosEnabled"),Arrays.asList("games.memoriesPhotosEnabled"),Arrays.asList("modules.moduleOrder"),Arrays.asList("mirror.mirrorPhoto"))){
                boolean denied=false;try{CSV.exportSelectedTemplate(snapshot,language,rejected);}catch(IllegalArgumentException expected){denied=true;}
                check(denied,"Unsafe/empty/duplicate selected template accepted: "+rejected);
            }
            check(rows(template).stream().noneMatch(r->r.get(0).startsWith("modules.")||r.get(0).startsWith("mirror.")||r.get(0).startsWith("usage.")||r.get(0).equals("games.puzzlePhotosEnabled")||r.get(0).equals("games.memoriesPhotosEnabled")),"Template transferred device choices, tracking permission or personal start date");
            List<String> order=new ArrayList<>(ModuleConfiguration.INSTANCE.getIds());Collections.reverse(order);
            bad=rows(data);item(bad,"modules.moduleOrder").set(4,new JSONArray(order).toString());
            check(CSV.preview(bytes(bad),snapshot,false).getChanges().get("modules.moduleOrder").equals(new JSONArray(order).toString()),"Order was sorted or lost in CSV");
            order.set(0,order.get(1));item(bad,"modules.moduleOrder").set(4,new JSONArray(order).toString());invalid(bad,snapshot);
            order=new ArrayList<>(ModuleConfiguration.INSTANCE.getIds());order.remove(0);item(bad,"modules.moduleOrder").set(4,new JSONArray(order).toString());invalid(bad,snapshot);
            bad=rows(data);item(bad,"modules.moduleHeight").set(4,"57");invalid(bad,snapshot);
            bad=rows(data);item(bad,"usage.startedOn").set(4,"2026-02-29");invalid(bad,snapshot);
        }
        check(original.equals(values.toString()),"Preview mutated settings");
        System.out.println("PASS: "+checks+" multilingual CSV v1/v2, stable identifiers, immutable previews and rejection checks");
    }
}
