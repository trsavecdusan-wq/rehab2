import com.rehab2.content.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Synthetic content only. Exercises the same immutable store shipped in the app. */
public class SocaCollectionTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    interface Task {void run()throws Exception;}
    static void reject(Task task)throws Exception {try{task.run();throw new AssertionError("accepted invalid collection");}catch(IOException expected){checks++;}}
    static String hash(byte[] bytes)throws Exception {StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))s.append(String.format(Locale.ROOT,"%02x",b));return s.toString();}
    static Map<String,String> hashes(Map<String,byte[]> files)throws Exception {Map<String,String> m=new LinkedHashMap<>();for(var e:files.entrySet())m.put(e.getKey(),hash(e.getValue()));return m;}
    static byte[] zip(Map<String,byte[]> files)throws Exception {ByteArrayOutputStream b=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(b)){for(var e:files.entrySet()){z.putNextEntry(new ZipEntry(e.getKey()));z.write(e.getValue());z.closeEntry();}}return b.toByteArray();}
    static InputStream input(Map<String,byte[]> f)throws Exception{return new ByteArrayInputStream(zip(f));}
    public static void main(String[] args)throws Exception {
        Path temp=Files.createTempDirectory("rehab-soca-synthetic-");
        try {
            byte[] image=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Wl6BAAAAAAASUVORK5CYII=");
            Map<String,byte[]> files=new LinkedHashMap<>();
            for(int i=0;i<413;i++)files.put("Original/soca_synthetic_"+i+".png",image);
            files.put("Corrected/soca_synthetic_0.png",image);files.put("catalog.json","{\"activation\":\"PREVIEW_ONLY\"}".getBytes());
            Map<String,String> manifest=hashes(files);
            File root=temp.resolve("ContentPacks/URI_SOCA").toFile();
            Path patient=temp.resolve("patient-photo.png");Files.write(patient,image);
            File result=SocaCollectionStore.importCollection(input(files),root,manifest);
            check(result.getName().equals(SocaCollectionStore.collectionId(manifest)));
            check(result.toPath().getParent().equals(root.toPath()));
            SocaCollectionStore.verifyStored(result,manifest);checks++;
            File repeat=SocaCollectionStore.importCollection(input(files),root,new TreeMap<>(manifest));
            check(result.equals(repeat));check(Arrays.equals(Files.readAllBytes(patient),image));
            check(!new File(root,"active.json").exists());
            // Restart/reopen and ZIP ordering do not create a second version.
            Map<String,byte[]> reverse=new LinkedHashMap<>();List<String> names=new ArrayList<>(files.keySet());Collections.reverse(names);for(String n:names)reverse.put(n,files.get(n));
            check(result.equals(SocaCollectionStore.importCollection(input(reverse),root,manifest)));
            check(root.listFiles().length==1);
            File independent=temp.resolve("content-updates").toFile();
            var update=new LinkedHashMap<>(files);
            update.put("catalog.json","{\"activation\":\"PREVIEW_ONLY\",\"revision\":2}".getBytes());
            var upgraded=hashes(update);
            var prior=SocaCollectionStore.importCollection(input(files),independent,manifest);
            var next=SocaCollectionStore.importCollection(input(update),independent,upgraded);
            check(!prior.equals(next));
            check(SocaCollectionStore.reopen(independent,next.getName(),1,upgraded,d->{}).equals(next));
            reject(()->SocaCollectionStore.reopen(independent,prior.getName(),1,upgraded,d->{}));
            reject(()->SocaCollectionStore.reopen(independent,next.getName(),2,upgraded,d->{}));
            Files.write(next.toPath().resolve("catalog.json"),new byte[]{9});
            reject(()->SocaCollectionStore.reopen(independent,next.getName(),1,upgraded,d->{}));
            check(SocaCollectionStore.reopen(independent,prior.getName(),1,manifest,d->{}).equals(prior));
            check(Arrays.equals(Files.readAllBytes(patient),image));
            // A corrupted version is refused, never silently replaced from a new download.
            Path original=result.toPath().resolve("Original/soca_synthetic_0.png");Files.write(original,new byte[]{9});
            reject(()->SocaCollectionStore.importCollection(input(files),root,manifest));
            check(Arrays.equals(Files.readAllBytes(original),new byte[]{9}));
            // Every failure leaves an older unrelated collection/photo alone and no pending tree.
            Map<String,byte[]> corrupt=new LinkedHashMap<>(files);corrupt.put("Original/soca_synthetic_1.png",new byte[]{3});
            File other=temp.resolve("other").toFile();
            reject(()->SocaCollectionStore.importCollection(input(corrupt),other,manifest));check(other.listFiles().length==0);
            Map<String,byte[]> missing=new LinkedHashMap<>(files);missing.remove("Original/soca_synthetic_2.png");
            reject(()->SocaCollectionStore.importCollection(input(missing),other,manifest));check(other.listFiles().length==0);
            for(String n:List.of("../patient-photo.png","Original/script.exe","Reference/soca_test.png","Corrected/soca_unknown.png")) {
                Map<String,byte[]> invalid=new LinkedHashMap<>(files);invalid.put(n,image);
                reject(()->SocaCollectionStore.importCollection(input(invalid),other,hashes(invalid)));
                check(Arrays.equals(Files.readAllBytes(patient),image));
            }
            Map<String,String> collision=new LinkedHashMap<>(manifest);collision.put("Original/SOCA_SYNTHETIC_0.png",hash(image));
            reject(()->SocaCollectionStore.collectionId(collision));
            Map<String,String> tooMany=new LinkedHashMap<>(manifest);tooMany.put("Original/soca_extra.png",hash(image));
            reject(()->SocaCollectionStore.collectionId(tooMany));
            // General importer keeps its original 256-entry bound.
            reject(()->ContentPackageStage.verify(input(files),temp.resolve("general").toFile(),manifest));
            // Interrupted archive is not promoted, and staging is removed.
            byte[] archive=zip(files);
            InputStream failing=new InputStream(){int pos;public int read()throws IOException{if(pos>100)throw new IOException("synthetic disconnect");return pos<archive.length?archive[pos++]&255:-1;}};
            reject(()->SocaCollectionStore.importCollection(failing,other,manifest));check(other.listFiles().length==0);
            Map<String,byte[]> bomb=Map.of("Original/soca_bomb.png",new byte[(int)ContentPackageStage.FILE_LIMIT+1],"catalog.json",new byte[]{1});
            reject(()->SocaCollectionStore.importCollection(input(bomb),other,hashes(bomb)));check(other.listFiles().length==0);
            Map<String,byte[]> second=new LinkedHashMap<>(files);second.put("catalog.json","{\"revision\":2}".getBytes());
            File v2=SocaCollectionStore.importCollection(input(second),root,hashes(second));
            check(!v2.equals(result));check(Files.exists(original));check(root.listFiles().length==2);
            // Version 0.6 keeps 413 meanings/references but only 378 shared A/B pairs.
            Map<String,byte[]> styled=new LinkedHashMap<>();
            for(int i=0;i<413;i++)styled.put("REFERENCES/soca_synthetic_"+i+".png",image);
            for(int i=0;i<378;i++)for(String style:List.of("ILLUSTRATED","REALISTIC"))styled.put(style+"/soca_synthetic_"+i+".png",image);
            styled.put("catalog.json","{\"schema\":2,\"activation\":\"PREVIEW_ONLY\"}".getBytes());
            File modern=temp.resolve("modern").toFile();Map<String,String> modernManifest=hashes(styled);
            File v06=SocaCollectionStore.importCollection(input(styled),modern,modernManifest);
            check(new File(v06,"ILLUSTRATED/soca_synthetic_0.png").isFile());
            check(SocaCollectionStore.importCollection(input(styled),modern,modernManifest).equals(v06));
            check(Arrays.equals(Files.readAllBytes(patient),image));
            for(String removed:List.of("REALISTIC/soca_synthetic_0.png","REFERENCES/soca_synthetic_0.png")) {
                Map<String,byte[]> invalid=new LinkedHashMap<>(styled);invalid.remove(removed);
                reject(()->SocaCollectionStore.importCollection(input(invalid),modern,hashes(invalid)));
                check(modern.listFiles().length==1);
            }
            Map<String,byte[]> mixed=new LinkedHashMap<>(styled);mixed.put("Original/soca_synthetic_0.png",image);
            reject(()->SocaCollectionStore.importCollection(input(mixed),modern,hashes(mixed)));
            Map<String,byte[]> broken=new LinkedHashMap<>(styled);broken.put("REALISTIC/soca_synthetic_0.png",new byte[]{7});
            // Different root forces streaming validation instead of trusting an existing identical version.
            File interrupted=temp.resolve("styled-incomplete").toFile();
            reject(()->SocaCollectionStore.importCollection(input(broken),interrupted,modernManifest));
            check(interrupted.listFiles().length==0);check(modern.listFiles().length==1);
            System.out.println("VERIFIED: "+checks+" immutable collection checks; 413 originals, no activation, no patient mutation.");
        } finally {
            try(var paths=Files.walk(temp)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}
        }
    }
}
