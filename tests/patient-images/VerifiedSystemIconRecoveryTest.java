import com.rehab2.aac.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class VerifiedSystemIconRecoveryTest {
    static int checks;
    static void check(boolean value, String why) { checks++; if (!value) throw new AssertionError(why); }
    public static void main(String[] args) throws Exception {
        File root = Files.createTempDirectory("verified-aac-recovery-").toFile();
        File legacy = new File(root,"system/pain.png"); legacy.getParentFile().mkdirs();
        File eye = new File(root,"system/eye.png");
        byte[] old={1,2,3}, fresh={4,5,6}, personal={7,8,9};
        String oldHash=SystemIconUpgrade.sha256(old), newHash=SystemIconUpgrade.sha256(fresh);
        SystemIconUpgrade.AtomicReplace rename=(a,b)->Files.move(a.toPath(),b.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        for(String source:List.of("CUSTOM","CUSTOM_PHOTO","PATIENT","PATIENT_PHOTO","PLACE_PHOTO","ARASAAC","SOCA"))
            check(!VerifiedSystemIconRecovery.eligible(source,false,false,false),"Personal/source boundary "+source);
        check(VerifiedSystemIconRecovery.eligible("SYSTEM",false,false,false),"Known system eligibility");
        check(!VerifiedSystemIconRecovery.eligible("SYSTEM",true,false,false),"Edited preserved");
        check(!VerifiedSystemIconRecovery.eligible("SYSTEM",false,true,false),"Locked preserved");
        check(!VerifiedSystemIconRecovery.eligible("SYSTEM",false,false,true),"Manual translation preserved");
        Files.write(legacy.toPath(),old);
        check(eye.getCanonicalFile().equals(VerifiedSystemIconRecovery.reviewed(root,"system/pain.png",Collections.singleton(oldHash),"system/eye.png",newHash,fresh,rename)),"Reviewed artwork recovered");
        check(Arrays.equals(old,Files.readAllBytes(legacy.toPath())),"Legacy source untouched");
        check(Arrays.equals(fresh,Files.readAllBytes(eye.toPath())),"Exact verified target");
        check(eye.getCanonicalFile().equals(VerifiedSystemIconRecovery.reviewed(root,"system/pain.png",Collections.singleton(oldHash),"system/eye.png",newHash,fresh,(a,b)->{throw new AssertionError("Should not write twice");})),"Idempotent");
        Files.write(legacy.toPath(),personal);
        check(VerifiedSystemIconRecovery.reviewed(root,"system/pain.png",Collections.singleton(oldHash),"system/eye.png",newHash,fresh,rename)==null,"Unknown legacy photograph preserved");
        check(Arrays.equals(personal,Files.readAllBytes(legacy.toPath())),"Personal bytes intact");
        Files.write(legacy.toPath(),old); Files.write(eye.toPath(),personal);
        check(VerifiedSystemIconRecovery.reviewed(root,"system/pain.png",Collections.singleton(oldHash),"system/eye.png",newHash,fresh,rename)==null,"Unknown target preserved");
        check(Arrays.equals(personal,Files.readAllBytes(eye.toPath())),"Target bytes intact");
        Files.delete(eye.toPath()); Files.delete(legacy.toPath());
        check(eye.getCanonicalFile().equals(VerifiedSystemIconRecovery.reviewed(root,"system/pain.png",Collections.singleton(oldHash),"system/eye.png",newHash,fresh,rename)),"Missing legacy system copy recovers");
        Files.delete(eye.toPath());
        try { VerifiedSystemIconRecovery.missing(root,"system/eye.png",newHash,fresh,(a,b)->{throw new IOException("Simulated interrupted rename");});throw new AssertionError("Expected failure"); }
        catch(IOException expected) {check(!eye.exists(),"Failed copy not exposed");check(eye.getParentFile().list().length==0,"Temporary file cleaned");}
        check(VerifiedSystemIconRecovery.missing(root,"system/eye.png",newHash,personal,rename)==null,"Wrong bundled bytes rejected");
        for(String path:List.of("system/../custom/a.png","../a.png","custom/a.png","/system/eye.png","system/sub/a.png"))
            check(VerifiedSystemIconRecovery.missing(root,path,newHash,fresh,rename)==null,"Path boundary "+path);
        Files.write(eye.toPath(),new byte[0]);
        check(VerifiedSystemIconRecovery.missing(root,"system/eye.png",newHash,fresh,rename)==null,"Unknown empty existing file preserved");
        check(eye.length()==0,"Damaged original untouched");
        // A personal file at the destination must win over the missing-file recovery.
        Files.delete(eye.toPath());
        Files.write(eye.toPath(),personal);
        check(VerifiedSystemIconRecovery.missing(root,"system/eye.png",newHash,fresh,rename)==null,"Existing destination cannot be overwritten");
        System.out.println("PASS: "+checks+" verified system image recovery checks");
    }
}
