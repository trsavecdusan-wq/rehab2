import com.rehab2.patient.PatientImageStore;
import com.rehab2.patient.PatientProfileSwitcher;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class PatientProfileSwitcherTest {
    static int checks;
    static void check(boolean ok) { checks++; if (!ok) throw new AssertionError("Check "+checks); }
    public static void main(String[] args) throws Exception {
        File dir=Files.createTempDirectory("patient-profile-switch-").toFile();
        File root=new File(dir,"private"), profile=new File(dir,"patient.json");
        byte[] first="{\"firstName\":\"A\",\"communicationLevel\":\"confirmed\",\"custom\":42}".getBytes("UTF-8");
        byte[] second="{\"firstName\":\"B\"}".getBytes("UTF-8");
        Files.write(profile.toPath(),first);
        PatientImageStore images=new PatientImageStore(root);
        String a=images.currentPatientId();
        File original=images.importImage(a,"thank_you","png",new ByteArrayInputStream(new byte[]{10,20,30}),f->true);
        boolean[] fail={false};
        PatientProfileSwitcher manager=new PatientProfileSwitcher(root,profile,(from,to)->{
            if (fail[0] && to.equals(profile)) throw new IOException("Simulated write failure");
            Files.move(from.toPath(),to.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        },bytes->{
            String text=new String(bytes,"UTF-8");org.json.JSONTokener tokener=new org.json.JSONTokener(text);
            if(!Arrays.equals(bytes,text.getBytes("UTF-8"))||!(tokener.nextValue() instanceof org.json.JSONObject)||tokener.nextClean()!=0)throw new IOException("Invalid synthetic profile");
        });
        String b=manager.createPatient(second);
        check(!a.equals(b));check(images.currentPatientId().equals(a));
        manager.selectIfCurrent(a,b);
        try { manager.selectIfCurrent(a,a); throw new AssertionError(); }
        catch (IOException stale) { check(images.currentPatientId().equals(b)); }
        try { manager.selectIfCurrent(b,"../unknown"); throw new AssertionError(); }
        catch (IOException invalid) { check(images.currentPatientId().equals(b)); }
        check(images.currentPatientId().equals(b));check(Arrays.equals(Files.readAllBytes(profile.toPath()),second));
        check(!images.hasBinding(b,"thank_you"));check(images.hasBinding(a,"thank_you"));
        check(!images.ownsLegacyImages(b));check(images.ownsLegacyImages(a));
        manager.selectPatient(a);
        check(Arrays.equals(Files.readAllBytes(profile.toPath()),first));
        check(images.resolve(a,"thank_you").equals(original));
        check(manager.listPatients().size()==2);
        byte[] edited="{\"firstName\":\"A edited\",\"custom\":43}".getBytes("UTF-8");
        Files.write(profile.toPath(),edited);manager.selectPatient(b);manager.selectPatient(a);
        check(Arrays.equals(Files.readAllBytes(profile.toPath()),edited));
        // Crash before UUID commit restores the previous profile.
        File journal=new File(root,"profile-switch.pending");
        Files.write(journal.toPath(),new byte[]{1});Files.write(profile.toPath(),second);
        manager.recover();check(images.currentPatientId().equals(a));
        check(Arrays.equals(Files.readAllBytes(profile.toPath()),edited));check(Arrays.equals(Files.readAllBytes(journal.toPath()),new byte[]{0}));
        // Crash after UUID commit restores the selected profile.
        images.selectPatient(b);Files.write(journal.toPath(),new byte[]{1});
        manager.recover();check(Arrays.equals(Files.readAllBytes(profile.toPath()),second));
        check(Arrays.equals(Files.readAllBytes(journal.toPath()),new byte[]{0}));
        try { manager.selectPatient("../invalid");throw new AssertionError(); } catch(IOException expected) { check(images.currentPatientId().equals(b)); }
        fail[0]=true;
        try { manager.selectPatient(a);throw new AssertionError(); } catch(IOException expected) { check(images.currentPatientId().equals(b)); }
        fail[0]=false;manager.recover();
        check(Arrays.equals(Files.readAllBytes(profile.toPath()),second));check(Arrays.equals(Files.readAllBytes(journal.toPath()),new byte[]{0}));
        check(Arrays.equals(Files.readAllBytes(original.toPath()),new byte[]{10,20,30}));
        for(int i=0;i<100;i++){manager.selectPatient(a);check(images.resolve(a,"thank_you").equals(original));manager.selectPatient(b);check(images.resolve(b,"thank_you")==null);}
        manager.updateProfile(b,true,bytes->"{\"synthetic\":2}".getBytes("UTF-8"));
        check(new String(manager.profileFor(b),"UTF-8").contains("synthetic"));
        try {manager.updateProfile(a,true,bytes->new byte[]{0});throw new AssertionError();} catch(IOException expected){check(images.currentPatientId().equals(b));}
        byte[] before=manager.profileFor(b);fail[0]=true;
        try {manager.updateProfile(b,true,bytes->"{\"synthetic\":3}".getBytes("UTF-8"));throw new AssertionError();}catch(IOException expected){check(Arrays.equals(before,manager.profileFor(b)));}
        fail[0]=false;
        try {manager.updateProfile(b,true,bytes->new byte[]{0});throw new AssertionError();}catch(Exception expected){check(Arrays.equals(before,manager.profileFor(b)));}
        // A previous Android AtomicFile writer may have died after preserving .bak.
        File legacyBackup=new File(profile.getPath()+".bak");
        Files.write(legacyBackup.toPath(),before);Files.write(profile.toPath(),new byte[]{0});
        try{manager.profileFor(b);throw new AssertionError();}catch(Exception expected){checks++;}
        check(Arrays.equals(Files.readAllBytes(profile.toPath()),new byte[]{0}));
        check(Arrays.equals(before,Files.readAllBytes(legacyBackup.toPath())));
        Files.delete(profile.toPath());Files.deleteIfExists(Path.of(profile.getPath()+".rehab-previous"));
        check(Arrays.equals(before,manager.profileFor(b)));check(!legacyBackup.exists());
        check(Arrays.equals(before,Files.readAllBytes(Path.of(profile.getPath()+".legacy-preserved"))));
        System.out.println("PASS: "+checks+" patient switch, new profile, image isolation and recovery assertions");
    }
}
