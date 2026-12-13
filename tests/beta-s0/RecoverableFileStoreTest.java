import com.rehab2.data.RecoverableFileStore;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class RecoverableFileStoreTest {
    static int checks;
    interface Action {void run()throws Exception;}
    static void check(boolean value)throws Exception {checks++;if(!value)throw new Exception("Check "+checks);}
    static void rejected(Action action)throws Exception {try{action.run();}catch(IOException expected){checks++;return;}throw new Exception("Expected rejection");}
    static byte[] bytes(String s){return s.getBytes(java.nio.charset.StandardCharsets.UTF_8);}
    static final RecoverableFileStore.Validator VALID = b->{if(b==null||!new String(b,"UTF-8").matches("v[0-9]+"))throw new IOException("Invalid synthetic content");};
    static final RecoverableFileStore.AtomicReplace MOVE = (s,t)->Files.move(s.toPath(),t.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    static RecoverableFileStore store(File f){return new RecoverableFileStore(f,128,VALID,MOVE);}
    public static void main(String[] args)throws Exception {
        if(args.length==1) {
            File target=new File(args[0]);
            new RecoverableFileStore(target,128,VALID,(a,b)->{
                MOVE.replace(a,b);
                if(b.getName().endsWith(".rehab-previous"))Runtime.getRuntime().halt(27);
            }).commit(bytes("v1"),bytes("v2"));
            throw new Exception("Crash injection did not execute");
        }
        Path root=Files.createTempDirectory("rehab-s0-synthetic-");
        try {
            File f=root.resolve("catalogue").toFile();RecoverableFileStore s=store(f);
            check(s.read()==null);s.commit(null,bytes("v1"));check(Arrays.equals(s.read(),bytes("v1")));
            s.commit(bytes("v1"),bytes("v2"));check(Arrays.equals(s.readPrevious(),bytes("v1")));
            rejected(()->s.commit(bytes("v1"),bytes("v3")));check(Arrays.equals(s.read(),bytes("v2")));
            rejected(()->s.commit(bytes("v2"),bytes("factory-bad")));check(Arrays.equals(s.readPrevious(),bytes("v1")));
            // Full storage/short write before publish keeps both known generations.
            RecoverableFileStore full=new RecoverableFileStore(f,128,VALID,MOVE,(p,b)->{try(FileOutputStream o=new FileOutputStream(p)){o.write(b[0]);}throw new IOException("Synthetic ENOSPC");});
            rejected(()->full.commit(bytes("v2"),bytes("v3")));check(Arrays.equals(s.read(),bytes("v2")));check(Arrays.equals(s.readPrevious(),bytes("v1")));
            RecoverableFileStore truncated=new RecoverableFileStore(f,128,VALID,MOVE,(p,b)->{try(FileOutputStream o=new FileOutputStream(p)){o.write(b[0]);o.getFD().sync();}});
            rejected(()->truncated.commit(bytes("v2"),bytes("v3")));check(Arrays.equals(s.read(),bytes("v2")));
            // Failure between preserving the previous generation and publishing the next.
            RecoverableFileStore interrupted=new RecoverableFileStore(f,128,VALID,(a,b)->{if(b.equals(f))throw new IOException("Synthetic interrupted commit");MOVE.replace(a,b);});
            rejected(()->interrupted.commit(bytes("v2"),bytes("v3")));check(Arrays.equals(s.read(),bytes("v2")));check(Arrays.equals(s.readPrevious(),bytes("v2")));
            // A process death can leave a temporary file; it must never be treated as authoritative.
            Files.write(root.resolve(".rehab-document-abandoned.pending"),bytes("v999"));check(Arrays.equals(store(f).read(),bytes("v2")));
            File crash=root.resolve("crash").toFile();store(crash).commit(null,bytes("v1"));
            Process process=new ProcessBuilder(new File(System.getProperty("java.home"),"bin/java").getPath(),"-cp",System.getProperty("java.class.path"),"RecoverableFileStoreTest",crash.getPath()).inheritIO().start();
            check(process.waitFor()==27);check(Arrays.equals(store(crash).read(),bytes("v1")));check(Arrays.equals(store(crash).readPrevious(),bytes("v1")));
            store(crash).commit(bytes("v1"),bytes("v3"));check(Arrays.equals(store(crash).read(),bytes("v3")));
            Files.write(f.toPath(),bytes("broken"));rejected(()->s.read());rejected(()->s.commit(null,bytes("v0")));check(Arrays.equals(Files.readAllBytes(f.toPath()),bytes("broken")));check(Arrays.equals(s.readPrevious(),bytes("v2")));
            Files.delete(f.toPath());rejected(()->s.commit(null,bytes("v0")));check(!f.exists());
            // Concurrent editors of the same captured generation: exactly one may commit.
            File c=root.resolve("concurrent").toFile();store(c).commit(null,bytes("v1"));
            CountDownLatch gate=new CountDownLatch(1);AtomicInteger success=new AtomicInteger(),conflict=new AtomicInteger();
            ExecutorService pool=Executors.newFixedThreadPool(8);List<Future<?>> work=new ArrayList<>();
            for(int i=2;i<10;i++){final int value=i;work.add(pool.submit(()->{try{gate.await();store(c).commit(bytes("v1"),bytes("v"+value));success.incrementAndGet();}catch(IOException expected){conflict.incrementAndGet();}catch(Exception e){throw new RuntimeException(e);}}));}
            gate.countDown();for(Future<?> job:work)job.get();pool.shutdown();check(success.get()==1&&conflict.get()==7);check(Arrays.equals(store(c).readPrevious(),bytes("v1")));
            // Fresh storage limits do not touch unrelated content.
            File huge=root.resolve("huge").toFile();Files.write(huge.toPath(),new byte[129]);rejected(()->store(huge).read());
            // Exactly one abandoned file from the deliberate process death plus our fixture.
            check(root.toFile().listFiles((p,n)->n.endsWith(".pending")).length==2);
            System.out.println("PASS "+checks+" recoverable document checks; full disk injected and child JVM terminated, not a physical power-loss test");
        } finally {try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
    }
}
