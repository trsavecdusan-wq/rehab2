import com.rehab2.content.ContentPackageStage;
import com.rehab2.rehabilitation.ActivitySession;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
public class ContentActivityTest {
    static int checks;
    static void check(boolean b){checks++;if(!b)throw new AssertionError();}
    static byte[] zip(String name,byte[] content)throws Exception {ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(bytes)){zip.putNextEntry(new ZipEntry(name));zip.write(content);zip.closeEntry();}return bytes.toByteArray();}
    static String hash(byte[] bytes)throws Exception {StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))s.append(String.format("%02x",b));return s.toString();}
    public static void main(String[] args)throws Exception {
        File parent=Files.createTempDirectory("rehab-content-synthetic-").toFile();byte[] image={1,2,3};
        File target=new File(parent,"ok");ContentPackageStage.verify(new ByteArrayInputStream(zip("images/icon.png",image)),target,Map.of("images/icon.png",hash(image)));check(Arrays.equals(Files.readAllBytes(new File(target,"images/icon.png").toPath()),image));
        for(String name:List.of("../escape.png","/escape.png","a\\b.png","script.exe","image.png")) {
            File stage=new File(parent,UUID.randomUUID().toString());try{ContentPackageStage.verify(new ByteArrayInputStream(zip(name,image)),stage,Map.of("images/icon.png",hash(image)));throw new AssertionError();}catch(IOException expected){check(!stage.exists());}
        }
        File bomb=new File(parent,"bomb");try{ContentPackageStage.verify(new ByteArrayInputStream(zip("big.png",new byte[(int)ContentPackageStage.FILE_LIMIT+1])),bomb,Map.of("big.png",hash(image)));throw new AssertionError();}catch(IOException expected){check(!bomb.exists());}
        String owner=UUID.randomUUID().toString();ActivitySession session=new ActivitySession(owner,"memory","uk");long old=session.generation();
        check(!session.resultAllowed(owner,old));check(session.accept(owner,old));check(!session.resultAllowed(owner,old));check(session.start(owner,session.generation()));
        long running=session.generation();session.incomingCall();check(!session.resultAllowed(owner,running));check(!session.resumeByPatient(UUID.randomUUID().toString()));check(session.resumeByPatient(owner));session.stop();check(!session.resultAllowed(owner,session.generation()));
        ActivitySession decline=new ActivitySession(owner,"memory","sl");decline.decline();check(!decline.accept(owner,decline.generation()));check(decline.state()==ActivitySession.State.DECLINED);
        System.out.println("VERIFIED: "+checks+" content staging and voluntary activity lifecycle checks.");
    }
}
