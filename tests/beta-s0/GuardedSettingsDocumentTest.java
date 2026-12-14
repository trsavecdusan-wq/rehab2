import com.rehab2.data.GuardedSettingsDocument;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Tests the compiled Kotlin adapter, not a second model of the implementation. */
public final class GuardedSettingsDocumentTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("Settings check "+checks);}
    interface Action{void run()throws Exception;}
    static void denied(Action a)throws Exception{try{a.run();}catch(Exception good){checks++;return;}throw new AssertionError("Expected refusal");}
    static void write(File f,String value)throws Exception{Files.write(f.toPath(),value.getBytes("UTF-8"));}
    public static void main(String[] args)throws Exception {
        GuardedSettingsDocument store=GuardedSettingsDocument.INSTANCE;
        File root=Files.createTempDirectory("rehab-settings-synthetic-").toFile(),file=new File(root,"settings.json"),previous=new File(file+".rehab-previous");
        check(store.read(file).length()==0);check(!file.exists());
        store.update(file,new JSONObject().put("personalExtension",new JSONObject().put("language","uk")).put("enabled",false));
        byte[] old=Files.readAllBytes(file.toPath());store.update(file,new JSONObject().put("enabled",true));
        check(store.read(file).getJSONObject("personalExtension").getString("language").equals("uk"));check(store.read(file).getBoolean("enabled"));
        check(Arrays.equals(old,Files.readAllBytes(previous.toPath())));
        // All independent concurrent settings updates survive; the read/merge/commit is one operation.
        ExecutorService workers=Executors.newFixedThreadPool(8);List<Future<?>> work=new ArrayList<>();
        for(int i=0;i<8;i++){final int index=i;work.add(workers.submit(()->{store.update(file,new JSONObject().put("field"+index,index));}));}
        for(Future<?> f:work)f.get();workers.shutdown();
        for(int i=0;i<8;i++)check(store.read(file).getInt("field"+i)==i);
        byte[] prior=Files.readAllBytes(previous.toPath());
        for(String bad:new String[]{"", "{broken", "[]", "{}trailing"}) {
            write(file,bad);denied(()->store.read(file));denied(()->store.update(file,new JSONObject().put("enabled",false)));
            check(new String(Files.readAllBytes(file.toPath()),"UTF-8").equals(bad));check(Arrays.equals(prior,Files.readAllBytes(previous.toPath())));
        }
        Files.write(file.toPath(),new byte[]{(byte)0xFF});denied(()->store.read(file));
        Files.write(file.toPath(),new byte[65537]);denied(()->store.update(file,new JSONObject()));
        Files.delete(file.toPath());denied(()->store.read(file));denied(()->store.update(file,new JSONObject()));check(!file.exists());
        File migrated=new File(root,"legacy.json"),legacy=new File(migrated+".bak");write(legacy,"{\"custom\":9}");
        check(store.read(migrated).getInt("custom")==9);check(new File(migrated+".legacy-preserved").isFile());
        store.update(migrated,new JSONObject().put("enabled",true));check(store.read(migrated).getInt("custom")==9);
        write(legacy,"{\"custom\":8}");byte[] current=Files.readAllBytes(migrated.toPath());
        denied(()->store.update(migrated,new JSONObject()));check(Arrays.equals(current,Files.readAllBytes(migrated.toPath())));check(legacy.isFile());
        System.out.println("PASS "+checks+" compiled settings adapter checks; defaults never persisted, extension retention, concurrent edits and recovery refusal");
    }
}
