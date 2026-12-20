import java.io.*;
import java.util.UUID;
import java.nio.file.*;
import com.rehab2.aac.ProfilePaths;

public class ProfilePathsTest {
    static int checks;
    static void ok(boolean test){if(!test)throw new AssertionError("Profile boundary "+checks);checks++;}
    public static void main(String[] args) throws Exception {
        File root=Files.createTempDirectory("profiles").toFile();
        String id=UUID.randomUUID().toString();
        ProfilePaths owner=new ProfilePaths(root,UUID.randomUUID().toString(),true);
        ProfilePaths second=new ProfilePaths(root,id,false);
        for(String suffix:new String[]{"data/aac_items.json","data/profiles/dom.json","icons/patient/p.jpg",
                    "icons/places/x.png","icons/custom/x.png","data/translations/uk.json",
                    "data/audio/a.mp3","audio/tts_cache/cache.wav","import/plan.csv"}){
            String path="NovaRehab/"+suffix;
            File one=owner.privatePath(path),two=second.privatePath(path);
            ok(one.equals(new File(root,path))&&!two.equals(one));
            Files.createDirectories(one.getParentFile().toPath());Files.write(one.toPath(),new byte[]{5});
            ok(!two.exists());
            if(suffix.startsWith("icons/")){
                ok(two.equals(second.image(path)));
                ok(second.image(one.getAbsolutePath())==null);
                ok(owner.image(two.getAbsolutePath())==null);
            }
            Files.createDirectories(two.getParentFile().toPath());Files.write(two.toPath(),new byte[]{7});
            ok(Files.readAllBytes(one.toPath())[0]==5);
            ok(Files.readAllBytes(new ProfilePaths(root,id,false).privatePath(path).toPath())[0]==7);
        }
        ok(second.image("NovaRehab/icons/patient/../x.png")==null);
        for(String name:new String[]{"system","arasaac","soca"}){
            String path="NovaRehab/icons/"+name+"/one.png";
            ok(second.image(path).equals(owner.image(path)));
        }
        Files.createSymbolicLink(second.privatePath("NovaRehab/icons/places/link").toPath(),
            owner.privatePath("NovaRehab/icons/patient").toPath());
        ok(second.image("NovaRehab/icons/places/link/p.jpg")==null);
        try{second.privatePath("NovaRehab/../data");throw new AssertionError();}catch(IOException expected){checks++;}
        System.out.println("PASS "+checks+" legacy and isolated profile path assertions");
    }
}
