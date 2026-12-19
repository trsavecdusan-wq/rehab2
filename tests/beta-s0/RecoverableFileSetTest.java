import com.rehab2.data.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class RecoverableFileSetTest {
    static int checks;
    interface Action {void run()throws Exception;}
    static void check(boolean value)throws Exception {checks++;if(!value)throw new Exception("Set check "+checks);}
    static void denied(Action action)throws Exception {try{action.run();}catch(Exception expected){checks++;return;}throw new AssertionError("Expected failure");}
    static byte[] bytes(String value){return value.getBytes(java.nio.charset.StandardCharsets.UTF_8);}
    static Map<String,byte[]> values(String a,String b){Map<String,byte[]> out=new HashMap<>();out.put("a",a==null?null:bytes(a));out.put("b",b==null?null:bytes(b));return out;}
    static RecoverableFileStore.Validator valid=b->{if(!new String(b,"UTF-8").matches("v[0-9]+"))throw new IOException("Invalid synthetic value");};
    static RecoverableFileStore.AtomicReplace move=(a,b)->Files.move(a.toPath(),b.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    static Map<String,RecoverableFileStore> stores(File root,RecoverableFileStore.AtomicReplace operation) {
        Map<String,RecoverableFileStore> stores=new HashMap<>();for(String key:List.of("a","b"))stores.put(key,new RecoverableFileStore(new File(root,key),1024,valid,operation));return stores;
    }
    static RecoverableFileSet set(File root,RecoverableFileStore.AtomicReplace operation) {return new RecoverableFileSet(new File(root,"journal"),stores(root,operation),operation);}
    static String value(File root,String key)throws Exception{return new String(stores(root,move).get(key).read(),"UTF-8");}
    public static void main(String[] args)throws Exception {
        if(args.length>0) {
            File root=new File(args[0]);set(root,(a,b)->{move.replace(a,b);if(b.getName().equals("a"))Runtime.getRuntime().halt(29);}).commit(values("v1","v1"),values("v2","v2"));
            throw new Exception("Crash not reached");
        }
        Path top=Files.createTempDirectory("rehab-file-set-");
        try {
            File root=top.resolve("normal").toFile();check(root.mkdir());RecoverableFileSet set=set(root,move);
            set.commit(values(null,null),values("v1","v1"));check(value(root,"a").equals("v1")&&value(root,"b").equals("v1"));
            set.commit(values("v1","v1"),values("v2","v2"));check(value(root,"a").equals("v2")&&value(root,"b").equals("v2"));
            check(Arrays.equals(stores(root,move).get("a").readPrevious(),bytes("v1")));
            denied(()->set.commit(values("v1","v2"),values("v3","v3")));check(value(root,"a").equals("v2"));
            denied(()->set.commit(values("v2","v2"),values("v3","bad")));check(value(root,"b").equals("v2"));
            byte[] journal=Files.readAllBytes(new File(root,"journal").toPath());
            denied(()->set.commit(values("v2","v2"),Collections.singletonMap("a",bytes("v3"))));
            check(Arrays.equals(journal,Files.readAllBytes(new File(root,"journal").toPath())));
            // Failure on the second document retains a complete journal and both known versions.
            RecoverableFileSet fail=set(root,(a,b)->{if(b.getName().equals("b"))throw new IOException("Injected publish failure");move.replace(a,b);});
            denied(()->fail.commit(values("v2","v2"),values("v3","v3")));
            check(value(root,"a").equals("v3")&&value(root,"b").equals("v2"));
            set.recover();check(value(root,"a").equals("v3")&&value(root,"b").equals("v3"));
            set.recover();check(value(root,"a").equals("v3"));
            // The editor is already open when another writer crashes. Never offer
            // the editor a mixed pair, or let it publish over an outstanding journal.
            for(String operation:List.of("read","legacy","previous","commit")) {
                File dir=top.resolve(operation).toFile();check(dir.mkdir());
                RecoverableFileSet pair=set(dir,move);
                pair.commit(values(null,null),values("v1","v1"));
                RecoverableFileStore editor=RecoverableFileStore.guarded(new File(dir,"b"),1024,valid,move,pair::recover);
                byte[] original=editor.read();
                denied(()->set(dir,(a,b)->{
                    if(b.getName().equals("b"))throw new IOException("Synthetic interruption");
                    move.replace(a,b);
                }).commit(values("v1","v1"),values("v2","v2")));
                check(value(dir,"b").equals("v1"));
                switch(operation) {
                    case "read":check(Arrays.equals(editor.read(),bytes("v2")));break;
                    case "legacy":check(Arrays.equals(editor.readWithLegacyBackup(),bytes("v2")));break;
                    case "previous":check(Arrays.equals(editor.readPrevious(),original));break;
                    case "commit":denied(()->editor.commit(original,bytes("v9")));break;
                }
                check(value(dir,"a").equals("v2")&&value(dir,"b").equals("v2"));
                pair.recover();check(value(dir,"b").equals("v2"));
            }
            // A real child process dies after the first rename. Recovery is independently reopened.
            File crash=top.resolve("crash").toFile();check(crash.mkdir());set(crash,move).commit(values(null,null),values("v1","v1"));
            Process child=new ProcessBuilder(new File(System.getProperty("java.home"),"bin/java").getPath(),"-cp",System.getProperty("java.class.path"),"RecoverableFileSetTest",crash.getPath()).inheritIO().start();
            check(child.waitFor()==29);check(value(crash,"a").equals("v2")&&value(crash,"b").equals("v1"));
            set(crash,move).recover();check(value(crash,"a").equals("v2")&&value(crash,"b").equals("v2"));
            // Corrupt journal never authorizes empty replacement.
            File corrupt=new File(root,"journal");Files.write(corrupt.toPath(),new byte[]{0});
            denied(()->set.recover());denied(()->set.commit(values("v3","v3"),values("v4","v4")));
            check(value(root,"a").equals("v3")&&value(root,"b").equals("v3"));check(Files.size(corrupt.toPath())==1);
            RecoverableFileStore blocked=RecoverableFileStore.guarded(new File(root,"a"),1024,valid,move,set::recover);
            denied(blocked::read);denied(blocked::readWithLegacyBackup);denied(blocked::readPrevious);
            denied(()->blocked.commit(bytes("v3"),bytes("v4")));
            check(value(root,"a").equals("v3")&&Files.size(corrupt.toPath())==1);
            // External/uncoordinated edits require review; recovery must preserve those bytes.
            File conflict=top.resolve("conflict").toFile();check(conflict.mkdir());set(conflict,move).commit(values(null,null),values("v1","v1"));
            RecoverableFileSet interrupted=set(conflict,(a,b)->{if(b.getName().equals("b"))throw new IOException("Injected full disk");move.replace(a,b);});
            denied(()->interrupted.commit(values("v1","v1"),values("v2","v2")));
            stores(conflict,move).get("b").commit(bytes("v1"),bytes("v999"));
            denied(()->set(conflict,move).recover());check(value(conflict,"a").equals("v2")&&value(conflict,"b").equals("v999"));
            // Failure before publishing a journal leaves both original documents intact.
            File early=top.resolve("early").toFile();check(early.mkdir());set(early,move).commit(values(null,null),values("v1","v1"));
            denied(()->set(early,(a,b)->{if(b.getName().equals("journal"))throw new IOException("Injected journal full disk");move.replace(a,b);}).commit(values("v1","v1"),values("v2","v2")));
            set(early,move).recover();check(value(early,"a").equals("v1")&&value(early,"b").equals("v1"));
            System.out.println("PASS "+checks+" document-set checks; deterministic faults and terminated child JVM; no physical power-loss claim");
        } finally {try(var paths=Files.walk(top)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
    }
}
