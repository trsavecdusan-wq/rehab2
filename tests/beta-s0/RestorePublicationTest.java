import com.rehab2.data.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Cold synthetic roots only. A terminated child tests durable rename boundaries. */
public final class RestorePublicationTest {
    static int checks;
    interface Action{void run()throws Exception;}
    static void check(boolean b)throws Exception{checks++;if(!b)throw new IOException("Restore publication check "+checks);}
    static void rejected(Action action)throws Exception{try{action.run();}catch(Exception expected){checks++;return;}throw new AssertionError("Expected restore refusal");}
    static void write(File root,String path,String text)throws Exception {File f=new File(root,path);f.getParentFile().mkdirs();Files.writeString(f.toPath(),text);}
    static Map<String,File> targets(File root){Map<String,File> m=new TreeMap<>();for(String key:List.of("a","b","c","d"))m.put(key,new File(root,"live/"+key));return m;}
    static Map<String,File> prepared(File root){Map<String,File> m=new TreeMap<>();for(String key:List.of("a","b","c"))m.put(key,new File(root,"prepared/"+key));m.put("d",null);return m;}
    static RestorePublication engine(File root,RecoverableFileStore.AtomicReplace move)throws Exception{return new RestorePublication(new File(root,"journal"),targets(root),move);}
    static void fixture(File root)throws Exception {
        check(root.mkdir());write(root,"live/a/personal/own.txt","original photo placeholder");write(root,"live/b","old preferences");write(root,"live/d","retained obsolete value");
        write(root,"prepared/a/personal/Мій čšž.txt","restored photo placeholder");write(root,"prepared/b","new preferences");check(new File(root,"prepared/c").mkdirs());
    }
    static Map<String,String> proposedHashes(File root)throws Exception{Map<String,String> m=new TreeMap<>();for(var e:prepared(root).entrySet())m.put(e.getKey(),e.getValue()==null?"absent":PatientArchive.fingerprint(e.getValue()));return m;}
    static void verify(File root,Map<String,String> before)throws Exception {
        RestorePublication e=engine(root,PlatformAtomicFiles::replace);check(!e.pending());check(e.inventory().equals(proposedHashes(root)));
        File[] list=new File(root,"live").listFiles();check(list!=null);
        for(String key:List.of("a","b","d")) {
            List<File> copies=Arrays.stream(list).filter(f->f.getName().endsWith("-"+key+".before")).toList();check(copies.size()==1);check(PatientArchive.fingerprint(copies.get(0)).equals(before.get(key)));
        }
        check(Arrays.stream(list).noneMatch(f->f.getName().endsWith(".new")));
        byte[] journal=Files.readAllBytes(new File(root,"journal").toPath());e.recover();check(Arrays.equals(journal,Files.readAllBytes(new File(root,"journal").toPath())));
    }
    public static void main(String[] args)throws Exception {
        if(args.length>0) {
            File root=new File(args[0]);int stop=Integer.parseInt(args[1]);int[] count={0};
            RestorePublication e=engine(root,(a,b)->{PlatformAtomicFiles.replace(a,b);if(++count[0]==stop)Runtime.getRuntime().halt(27);});e.publish(e.inventory(),prepared(root));throw new IOException("Crash boundary not reached");
        }
        Path top=Files.createTempDirectory("rehab-cold-restore-");
        try {
            File normal=top.resolve("normal").toFile();fixture(normal);RestorePublication e=engine(normal,PlatformAtomicFiles::replace);Map<String,String> before=e.inventory();e.publish(before,prepared(normal));verify(normal,before);
            // Every move can fail immediately before or after it, including removal and addition.
            for(boolean after:List.of(false,true))for(int stop=1;stop<=6;stop++) {
                File root=top.resolve("fault-"+after+stop).toFile();fixture(root);Map<String,String> old=engine(root,PlatformAtomicFiles::replace).inventory();int at=stop;int[] count={0};
                RestorePublication broken=engine(root,(a,b)->{count[0]++;if(!after&&count[0]==at)throw new IOException("Injected move failure");PlatformAtomicFiles.replace(a,b);if(after&&count[0]==at)throw new IOException("Injected sync failure after rename");});
                rejected(()->broken.publish(old,prepared(root)));check(broken.pending());engine(root,PlatformAtomicFiles::replace).recover();verify(root,old);
            }
            for(int stop:List.of(1,2,5,6)) {
                File root=top.resolve("process-"+stop).toFile();fixture(root);Map<String,String> old=engine(root,PlatformAtomicFiles::replace).inventory();
                Process child=new ProcessBuilder(new File(System.getProperty("java.home"),"bin/java").getPath(),"-cp",System.getProperty("java.class.path"),"RestorePublicationTest",root.getPath(),""+stop).inheritIO().start();
                check(child.waitFor()==27);engine(root,PlatformAtomicFiles::replace).recover();verify(root,old);
            }
            File stale=top.resolve("stale").toFile();fixture(stale);RestorePublication s=engine(stale,PlatformAtomicFiles::replace);Map<String,String> old=s.inventory();write(stale,"live/b","later user edit");
            rejected(()->s.publish(old,prepared(stale)));check(Files.readString(new File(stale,"live/b").toPath()).equals("later user edit"));check(!new File(stale,"journal").exists());
            // Conflicting destination after a crash stops ALL further promotion.
            File conflict=top.resolve("conflict").toFile();fixture(conflict);RestorePublication fault=engine(conflict,(a,b)->{PlatformAtomicFiles.replace(a,b);throw new IOException("Interrupted");});
            rejected(()->fault.publish(fault.inventory(),prepared(conflict)));write(conflict,"live/a/unrelated.txt","preserve external edit");
            rejected(()->engine(conflict,PlatformAtomicFiles::replace).recover());check(Files.readString(new File(conflict,"live/b").toPath()).equals("old preferences"));
            check(Files.readString(new File(conflict,"live/a/unrelated.txt").toPath()).equals("preserve external edit"));
            File bad=top.resolve("journal-corrupt").toFile();fixture(bad);write(bad,"journal","bad");rejected(()->engine(bad,PlatformAtomicFiles::replace).recover());check(Files.readString(new File(bad,"live/b").toPath()).equals("old preferences"));
            File nested=top.resolve("nested").toFile();fixture(nested);Map<String,File> sources=prepared(nested);sources.put("a",new File(nested,"live"));RestorePublication n=engine(nested,PlatformAtomicFiles::replace);Map<String,String> expected=n.inventory();
            rejected(()->n.publish(expected,sources));check(n.inventory().equals(expected));
            Map<String,File> overlap=targets(nested);overlap.put("nested",new File(nested,"live/a/personal"));rejected(()->new RestorePublication(new File(nested,"journal"),overlap,PlatformAtomicFiles::replace));
            if(!System.getProperty("os.name").startsWith("Windows")) {
                Path link=new File(nested,"prepared/a/link").toPath();Files.createSymbolicLink(link,new File(nested,"live/b").toPath());rejected(()->n.publish(expected,prepared(nested)));Files.delete(link);check(n.inventory().equals(expected));
            }
            System.out.println("PASS "+checks+" cold publication checks; 12 rename/sync fault points and 4 terminated child processes; no live app activation claim");
        } finally {try(var paths=Files.walk(top)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
    }
}
