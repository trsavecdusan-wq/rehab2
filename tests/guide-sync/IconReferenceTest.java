import com.rehab2.aac.*;
import com.rehab2.patient.IconReference;
import java.nio.file.*;
import java.util.*;
import java.io.*;

class IconReferenceTest extends GuideSyncTest {
    static void run() throws Exception{
        var assets=Path.of("app/src/main/assets").toRealPath();
        var reference=IconReference.INSTANCE;
        for(var id:List.of("../water","file:///tmp/private.png","custom/photo","unknown","patient/a"))
            ok(reference.candidates(id,false,true).isEmpty());
        for(var bytes:List.of(new byte[8],new byte[200],new byte[8*1024*1024+1]))
            rejects(()->reference.read(new ByteArrayInputStream(bytes)));
        var starter=AacStarterContentV1.INSTANCE.items();
        var allowed=new LinkedHashSet<String>();
        for(var item:starter)if(reference.hasReference(item.getId()))allowed.add(item.getId());
        ok(allowed.size()>25);
        var tested=new HashSet<String>();
        for(var id:allowed)for(var male:List.of(false,true))for(var reviewed:List.of(false,true)){
            for(var name:reference.candidates(id,male,reviewed)){
                Path file=assets.resolve(name);
                ok(file.normalize().startsWith(assets.resolve("NovaRehab/icons/system")));
                if(!Files.isRegularFile(file))continue;
                ok(file.toRealPath().startsWith(assets.resolve("NovaRehab/icons/system")));
                if(tested.add(name)){
                    byte[] data=reference.read(Files.newInputStream(file));
                    ok(data.length==Files.size(file));
                }
                break;
            }
        }
        for(String id:List.of("thank_you","pain","hungry","thirsty","cold","hot","angry","sleepy")){
            if(!allowed.contains(id))throw new AssertionError("Unexpected filter for "+id);
            ok(reference.candidates(id,false,true).stream().anyMatch(tested::contains));
        }
        var src=Files.readString(Path.of("app/src/main/java/com/rehab2/patient/PatientIconPersonalizer.kt"));
        ok(!src.contains("asRequestBody(") && !src.contains("resolveIconFile(") && src.contains("context.assets.open(path)"));
        System.out.println("PASS checked packaged system PNGs for personalization: "+tested.size()+" distinct resources");
    }
}
