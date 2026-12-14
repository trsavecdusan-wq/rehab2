import com.rehab2.content.GraphicStyleStore;
import com.rehab2.content.GraphicStyleStore.*;
import com.rehab2.content.GraphicStylePolicy.*;
import com.rehab2.data.RecoverableFileStore;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

public final class GraphicStyleStoreTest {
    static int checks;
    static final String PATIENT="11111111-2222-4333-8444-555555555555",OTHER="22222222-2222-4333-8444-555555555555",PACK="a".repeat(64);
    static final RecoverableFileStore.AtomicReplace MOVE=(a,b)->Files.move(a.toPath(),b.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    interface Action {void run()throws Exception;}
    static void check(boolean value){checks++;if(!value)throw new AssertionError("Graphic store check "+checks);}
    static void denied(Action action)throws Exception{try{action.run();}catch(IOException|IllegalArgumentException expected){checks++;return;}throw new AssertionError("Expected rejection");}
    static String hash(byte[] bytes)throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    static State state(boolean enabled,Preferences prefs,Binding...bindings){return new State(PATIENT,PACK,enabled,prefs,Arrays.asList(bindings));}
    public static void main(String[] args)throws Exception {
        Path root=Files.createTempDirectory("graphic-style-synthetic-");
        try {
            byte[] a={1,2,3},b={4,5,6}; // Digest/path fixtures, not a PNG decode claim.
            Path library=root.resolve("library");Files.createDirectories(library.resolve(PACK+"/ILLUSTRATED"));Files.createDirectories(library.resolve(PACK+"/REALISTIC"));
            Path imageA=library.resolve(PACK+"/ILLUSTRATED/soca_apple.png"),imageB=library.resolve(PACK+"/REALISTIC/soca_apple.png");Files.write(imageA,a);Files.write(imageB,b);
            String shaA=hash(a),shaB=hash(b);Binding binding=new Binding("apple","soca_reference","soca_apple",shaA,shaB);
            ReviewVerifier reviewed=(collection,entry)->{if(!collection.equals(PACK)||!entry.concept.equals("apple")||!entry.source.equals("soca_reference")||!entry.image.equals("soca_apple")||!entry.illustratedHash.equals(shaA)||!entry.realisticHash.equals(shaB))throw new IOException("Unreviewed");};
            File file=root.resolve("graphic-styles.bin").toFile();GraphicStyleStore store=new GraphicStyleStore(file,PATIENT,MOVE,reviewed);
            Snapshot empty=store.read();check(!empty.state.enabled);check(!file.exists());
            Preferences drawn=new Preferences(Style.SOCA_DRAWN_A,Map.of(),Map.of());
            GraphicStyleStore beta=new GraphicStyleStore(root.resolve("beta.bin").toFile(),PATIENT,MOVE,reviewed);
            State initial=state(true,new Preferences(Style.SOCA_PHOTO_B,Map.of(),Map.of()));
            Snapshot defaults=beta.read(initial);
            check(defaults.state.preferences.profile==Style.SOCA_PHOTO_B);
            denied(()->beta.read(State.unchanged(OTHER)));
            Snapshot manual=beta.save(defaults,state(true,drawn));
            check(beta.read(initial).state.preferences.profile==Style.SOCA_DRAWN_A);
            check(beta.restorePrevious(manual).state.preferences.profile==Style.SOCA_PHOTO_B);
            Snapshot active=store.save(empty,state(true,drawn,binding));check(file.isFile());
            Snapshot initialUndo=store.restorePrevious(active);check(!initialUndo.state.enabled&&initialUndo.state.bindings.isEmpty());
            check(initialUndo.state.preferences.profile==Style.EXISTING);
            active=store.save(initialUndo,state(true,drawn,binding));
            final Snapshot reviewedActive=active;
            State read=new GraphicStyleStore(file,PATIENT,MOVE,reviewed).read().state;
            check(read.enabled&&read.preferences.profile==Style.SOCA_DRAWN_A&&read.bindings.size()==1);
            check(GraphicStyleStore.resolve(read,"apple",List.of(),false,false,library.toFile()).equals(imageA.toFile().getCanonicalFile()));
            check(GraphicStyleStore.resolve(read,"apple",List.of(),true,false,root.resolve("absent").toFile())==null);
            check(GraphicStyleStore.resolve(read,"apple",List.of(),false,true,root.resolve("absent").toFile())==null);
            check(GraphicStyleStore.resolve(read,"pear",List.of(),false,false,library.toFile())==null);
            denied(()->store.save(empty,state(false,drawn,binding)));check(store.read().state.enabled);
            denied(()->new GraphicStyleStore(file,OTHER,MOVE,reviewed).read());
            denied(()->store.save(reviewedActive,new State(OTHER,PACK,true,drawn,List.of(binding))));
            Binding bad=new Binding("apple","soca_wrong","soca_apple",shaA,shaB);denied(()->store.save(reviewedActive,state(true,drawn,bad)));
            check(store.read().state.bindings.get("apple").source.equals("soca_reference"));
            Preferences category=new Preferences(Style.SOCA_DRAWN_A,Map.of("fruit",Style.SOCA_PHOTO_B),Map.of());
            Snapshot byCategory=store.save(active,state(true,category,binding));
            check(GraphicStyleStore.resolve(byCategory.state,"apple",List.of("fruit","food"),false,false,library.toFile()).equals(imageB.toFile().getCanonicalFile()));
            check(GraphicStyleStore.resolve(byCategory.state,"apple",List.of("food"),false,false,library.toFile()).equals(imageA.toFile().getCanonicalFile()));
            Preferences icon=new Preferences(Style.SOCA_DRAWN_A,Map.of("fruit",Style.SOCA_PHOTO_B),Map.of("apple",Style.EXISTING));
            Snapshot byIcon=store.save(byCategory,state(true,icon,binding));
            check(GraphicStyleStore.resolve(byIcon.state,"apple",List.of("fruit"),false,false,library.toFile())==null);
            Snapshot back=store.restorePrevious(byIcon);check(back.state.preferences.categories.equals(category.categories)&&back.state.preferences.icons.isEmpty());
            Snapshot disabled=store.save(back,state(false,category,binding));check(!disabled.state.enabled&&disabled.state.bindings.size()==1);
            check(GraphicStyleStore.resolve(disabled.state,"apple",List.of("fruit"),false,false,library.toFile())==null);
            Snapshot enabled=store.restorePrevious(disabled);check(enabled.state.enabled);
            // A fault between retaining the initial baseline and enabling the first
            // style leaves existing graphics selected; retry uses the current snapshot.
            File initialFile=root.resolve("first-interrupted.bin").toFile();int[] publishes={0};
            GraphicStyleStore firstInterrupted=new GraphicStyleStore(initialFile,PATIENT,(from,to)->{
                if(to.equals(initialFile)&&++publishes[0]==2)throw new IOException("Synthetic first activation interrupted");MOVE.replace(from,to);
            },reviewed);
            denied(()->firstInterrupted.save(firstInterrupted.read(),state(true,drawn,binding)));
            GraphicStyleStore retry=new GraphicStyleStore(initialFile,PATIENT,MOVE,reviewed);
            check(!retry.read().state.enabled);Snapshot retried=retry.save(retry.read(),state(true,drawn,binding));check(retried.state.enabled);
            check(!retry.restorePrevious(retried).state.enabled);
            // A missing/unapproved B never silently substitutes A or changes the meaning.
            Binding onlyA=new Binding("apple","soca_reference","soca_apple",shaA,"");
            check(GraphicStyleStore.resolve(state(true,category,onlyA),"apple",List.of("fruit"),false,false,library.toFile())==null);
            Files.write(imageB,new byte[]{9});check(GraphicStyleStore.resolve(enabled.state,"apple",List.of("fruit"),false,false,library.toFile())==null);Files.write(imageB,b);
            Files.delete(imageB);check(GraphicStyleStore.resolve(enabled.state,"apple",List.of("fruit"),false,false,library.toFile())==null);Files.write(imageB,b);
            // Interrupted publication retains the complete prior choice; never a partial binding set.
            byte[] before=Files.readAllBytes(file.toPath());
            GraphicStyleStore interrupted=new GraphicStyleStore(file,PATIENT,(from,to)->{if(to.equals(file))throw new IOException("Synthetic interrupted publish");MOVE.replace(from,to);},reviewed);
            denied(()->interrupted.save(interrupted.read(),state(false,drawn,binding)));check(Arrays.equals(before,Files.readAllBytes(file.toPath())));
            check(new GraphicStyleStore(file,PATIENT,MOVE,reviewed).read().state.enabled);
            Files.write(file.toPath(),new byte[]{7});denied(store::read);check(Files.readAllBytes(file.toPath())[0]==7);
            denied(()->new Binding("../bad","soca_reference","soca_apple",shaA,shaB));
            denied(()->new Binding("apple","soca_reference","../soca_apple",shaA,shaB));
            denied(()->state(true,drawn,binding,binding));
            denied(()->new Binding("apple","soca_reference","soca_apple","",""));
            check(Arrays.equals(Files.readAllBytes(imageA),a)&&Arrays.equals(Files.readAllBytes(imageB),b));
            System.out.println("PASS "+checks+" graphic overlay checks; synthetic storage; runtime UI activation not claimed");
        }finally{try(var files=Files.walk(root)){for(Path p:files.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
    }
}
