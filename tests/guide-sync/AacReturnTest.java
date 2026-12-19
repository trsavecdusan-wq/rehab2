import com.rehab2.aac.*;
import java.util.*;

final class AacReturnTest extends GuideSyncTest {
    static void run() throws Exception{
        var row=AacFixedTopRow.INSTANCE;
        boolean initial=row.getReviewedLayout();
        try{
            var all=AacStarterContentV1.INSTANCE.items();
            var help=HelpEntry.INSTANCE;
            ok(help.entry(true)==HelpEntry.Entry.FULL && help.entry(false)==HelpEntry.Entry.COMPACT);
            ok(help.getIds().equals(List.of("urgent_help","call_nurse","cannot_breathe","chest_pain","call_doctor","emergency")));
            var root=java.nio.file.Path.of("app/src/main/assets/NovaRehab/icons").toRealPath();
            for(String id:help.getIds()){
                var item=all.stream().filter(it->it.getId().equals(id)).findFirst().orElseThrow();
                var path=root.resolve(item.getImagePath()).toRealPath();
                ok(path.startsWith(root) && java.nio.file.Files.isRegularFile(path));
                var image=javax.imageio.ImageIO.read(path.toFile());
                ok(image!=null && image.getWidth()>1 && image.getHeight()>1);
                for(String locale:List.of("sl","uk")){
                    var file=java.nio.file.Path.of("app/src/main/assets/localization/"+locale+".json");
                    var pack=new org.json.JSONObject(java.nio.file.Files.readString(file));
                    for(String key:List.of(id+".label",id+".speech","notice","voiceUnavailable","back"))
                        ok(!pack.getString("help.urgent."+key).isBlank());
                }
            }
            var player=java.nio.file.Files.readString(java.nio.file.Path.of("app/src/main/java/com/rehab2/aac/AacAudioPlayer.kt"));
            for(String k:List.of("audio.direct","audio.cache","audio.local","audio.preparing"))
                ok(!player.contains("\""+k+"\""));
            var urgent=player.substring(player.indexOf("fun speakUrgentText"),player.indexOf("private fun speakTextWithGenerationTimeout"));
            ok(urgent.contains("requestedLocalOnly = true") && !urgent.contains("playGeneratedSpeechOrFallback"));
            System.out.println("PASS emergency local resources SL/UK and protected speech status messages");
            for(boolean reviewed:List.of(true,false)){
                row.setReviewedLayout(reviewed);
                var catalog=new LinkedHashMap<String,AacItem>();
                for(var item:all)catalog.putIfAbsent(item.getId(),item);
                var expected=reviewed ? List.of("yes","no","thank_you","understand","dont_understand")
                                     : List.of("yes","dont_understand","no","thank_you","help");
                ok(row.getIds().equals(expected));
                for(int size=3;size<=6;size++){
                    var history=new kotlin.collections.ArrayDeque<AacFixedTopRow.Page>();
                    var list=new ArrayList<>(catalog.values());
                    var seen=new LinkedHashSet<String>();
                    int pages=row.page(list,all,size,Integer.MAX_VALUE).getCount();
                    ok(pages>1 && row.page(list,all,size,-1).getIndex()==0);
                    var fixed=row.rowIds(size);
                    for(int i=0;i<pages;i++){
                        var page=row.page(list,all,size,i);
                        ok(page.getIndex()==i && page.getCount()==pages);
                        var ids=page.getItems().stream().map(AacItem::getId).toList();
                        ok(ids.size()<=size*size && ids.subList(0,size).equals(fixed) && ids.contains("no"));
                        for(String id:ids.subList(size,ids.size()))ok(!fixed.contains(id) && seen.add(id));
                        history.addLast(page);
                    }
                    var dynamic=new LinkedHashSet<>(expected);
                    dynamic.addAll(catalog.keySet());dynamic.removeAll(fixed);
                    ok(new ArrayList<>(seen).equals(new ArrayList<>(dynamic)));
                    for(int i=pages-1;i>=0;i--){
                        var page=row.previous(history);
                        ok(history.size()==i && page.equals(row.page(list,all,size,i)));
                        var slots=new ArrayList<>(page.getItems());
                        while(slots.size()<size*size)slots.add(null);
                        Collections.reverse(slots.subList(size,slots.size()));
                        ok(row.compatible(slots,page,size));
                        Collections.swap(slots,0,1);
                        ok(!row.compatible(slots,page,size));
                        Collections.swap(slots,0,1);
                        slots.set(size,slots.get(0));
                        ok(!row.compatible(slots,page,size));
                    }
                    ok(row.previous(history)==null);
                    var missing=row.page(List.of(),List.of(),size,3);
                    ok(missing.getIndex()==0 && missing.getItems().stream().map(AacItem::getId).toList().containsAll(expected));
                }
            }
        }finally{row.setReviewedLayout(initial);}
        System.out.println("PASS bundled AAC paging and one-level return, protected rows, mixed grid sizes and stale slot recovery");
    }
}
