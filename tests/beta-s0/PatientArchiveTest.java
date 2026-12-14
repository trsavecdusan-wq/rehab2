import com.rehab2.data.PatientArchive;
import com.rehab2.data.ProtectedEnvelope;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Host tests use a synthetic prepared snapshot. This does not claim complete app inventory. */
public final class PatientArchiveTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("Archive check "+checks);}
    interface Action{void run()throws Exception;}
    static void denied(Action action)throws Exception{try{action.run();}catch(Exception expected){checks++;return;}throw new AssertionError("Expected refusal");}
    static void write(File root,String path,byte[] bytes)throws Exception {File f=new File(root,path);f.getParentFile().mkdirs();try(FileOutputStream s=new FileOutputStream(f)){s.write(bytes);s.getFD().sync();}}
    static byte[] hash(File f)throws Exception{MessageDigest d=MessageDigest.getInstance("SHA-256");try(InputStream s=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=s.read(b))!=-1)d.update(b,0,n);}return d.digest();}
    static Map<String,String> inventory(File root)throws Exception {
        Map<String,String> out=new TreeMap<>();try(java.util.stream.Stream<Path> paths=Files.walk(root.toPath())) {
            for(Path path:(Iterable<Path>)paths::iterator)if(Files.isRegularFile(path))out.put(root.toPath().relativize(path).toString(),Base64.getEncoder().encodeToString(hash(path.toFile())));
        }return out;
    }
    static void encrypted(File target,char[] password,byte[] body)throws Exception{try(OutputStream out=new FileOutputStream(target)){ProtectedEnvelope.exportStream(password,new ByteArrayInputStream(body),out);}}
    static byte[] entry(String path,long length,byte[] hash,byte[] content)throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        out.writeInt(0x52484131);out.writeInt(1);out.writeByte(1);byte[] name=path.getBytes("UTF-8");out.writeInt(name.length);out.write(name);out.writeLong(length);out.write(hash);out.write(content);out.writeInt(0x454e4431);return bytes.toByteArray();
    }
    public static void main(String[] args)throws Exception {
        File root=Files.createTempDirectory("rehab-archive-synthetic-").toFile(),source=new File(root,"source");check(source.mkdir());
        char[] password="synthetic-test-password-2026".toCharArray();
        write(source,"private/identity.properties","patientId=11111111-2222-4333-8444-555555555555".getBytes("UTF-8"));
        write(source,"external/catalog.json","{\"items\":[{\"id\":\"water\",\"label\":\"ВОДА / VODA\",\"position\":7}]}".getBytes("UTF-8"));
        write(source,"private/photographs/Čšž Їжак.png",new byte[]{(byte)137,80,78,71});
        write(source,"database/clinical.bin",new byte[]{1,2,3,4});write(source,"preferences/contacts.json","[{\"name\":\"Test only\"}]".getBytes("UTF-8"));
        write(source,"private/audio/empty.marker",new byte[0]);check(new File(source,"private/empty-directory").mkdir());
        File media=new File(source,"private/audio/generated.mp3");
        try(FileOutputStream output=new FileOutputStream(media)){byte[] buffer=new byte[65536];new Random(7).nextBytes(buffer);for(int i=0;i<768;i++)output.write(buffer);}
        Map<String,String> before=inventory(source);File archive=new File(root,"copy.rhb");
        PatientArchive.Result made=PatientArchive.create(source,archive,password);check(made.files==7&&made.bytes>48*1024*1024);
        check(before.equals(inventory(source)));check(archive.length()>media.length());
        File stage=new File(root,"restored");PatientArchive.Result restored=PatientArchive.restore(archive,stage,password);
        check(made.files==restored.files&&made.bytes==restored.bytes);check(before.equals(inventory(new File(stage,"tree"))));
        check(new File(stage,"tree/private/empty-directory").isDirectory());check(!new File(stage,"authenticated.bin").exists());
        byte[] previous=hash(archive);denied(()->PatientArchive.create(source,archive,password));check(Arrays.equals(previous,hash(archive)));
        denied(()->PatientArchive.restore(archive,stage,password));check(before.equals(inventory(new File(stage,"tree"))));
        File wrong=new File(root,"wrong");denied(()->PatientArchive.restore(archive,wrong,"wrong-password-2026".toCharArray()));check(!wrong.exists());
        File unsafe=new File(source,"backup.rhb");denied(()->PatientArchive.create(source,unsafe,password));check(!unsafe.exists());
        // Authenticated but malicious archive bodies must still be rejected before activation.
        File malformed=new File(root,"malformed.rhb");byte[] content={1,2,3},digest=MessageDigest.getInstance("SHA-256").digest(content);
        for(String path:new String[]{"../escape","/absolute","C:/absolute","private\\escape","private/../escape","private//empty","private/\u0000bad","private/end."}) {
            encrypted(malformed,password,entry(path,content.length,digest,content));File bad=new File(root,"bad-"+checks);
            denied(()->PatientArchive.restore(malformed,bad,password));check(!bad.exists());
        }
        for(byte[] body:new byte[][]{entry("value",3,new byte[32],content),entry("value",4,digest,content),entry("value",-1,digest,content),entry("undeclared/value",3,digest,content),new byte[]{0,0,0,0}}) {
            encrypted(malformed,password,body);File bad=new File(root,"bad-"+checks);denied(()->PatientArchive.restore(malformed,bad,password));check(!bad.exists());
        }
        // Empty files survive; a truncated valid encrypted stream leaves no usable stage.
        File truncated=new File(root,"truncated.rhb");try(InputStream in=new FileInputStream(archive);OutputStream out=new FileOutputStream(truncated)){byte[] b=new byte[1024];check(in.read(b)==1024);out.write(b);}
        File bad=new File(root,"truncated-stage");denied(()->PatientArchive.restore(truncated,bad,password));check(!bad.exists());
        // A nested symlink must never export material outside the prepared snapshot.
        if(!System.getProperty("os.name").startsWith("Windows")) {
            File outside=new File(root,"outside");write(root,"outside",new byte[]{7});Path link=source.toPath().resolve("private/link");Files.createSymbolicLink(link,outside.toPath());
            denied(()->PatientArchive.create(source,new File(root,"link.rhb"),password));Files.delete(link);check(before.equals(inventory(source)));
        }
        Arrays.fill(password,'\0');
        System.out.println("PASS "+checks+" encrypted bundle checks, 48 MiB with bounded heap; no live profile or complete inventory claim");
    }
}
