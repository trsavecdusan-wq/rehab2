import com.rehab2.security.FirstOwnerArchive;
import com.rehab2.data.ProtectedEnvelope;
import java.io.*;
import java.util.*;
import java.nio.file.*;

public final class FirstOwnerArchiveTest {
    static void check(boolean value){ if(!value)throw new AssertionError(); }
    static void archive(File f,String key,long time)throws Exception{
        try(OutputStream out=new FileOutputStream(f)){
            ProtectedEnvelope.exportStream(key.toCharArray(),new ByteArrayInputStream(new byte[380000]),out);
        }
        check(f.setLastModified(time));
    }
    public static void main(String[] args)throws Exception {
        File base=Files.createTempDirectory("rehab-owner-").toFile();
        File dir=new File(base,"backup-v1/archives");
        long now=System.currentTimeMillis();
        check(FirstOwnerArchive.oldest(base,now)==null);
        check(dir.mkdirs());
        String key=UUID.randomUUID().toString().replace("-","")+UUID.randomUUID().toString().replace("-","");
        String other=new StringBuilder(key).reverse().toString();
        File a=new File(dir,UUID.randomUUID()+".rhb"), b=new File(dir,UUID.randomUUID()+".rhb");
        archive(a,key,now-30000);
        check(FirstOwnerArchive.oldest(base,now-60000)==null);
        archive(b,other,now-10000);
        check(!FirstOwnerArchive.authenticate(base,now,b.getName(),other.toCharArray()));
        check(!FirstOwnerArchive.authenticate(base,now,a.getName(),other.toCharArray()));
        check(!FirstOwnerArchive.authenticate(base,now,"../"+a.getName(),key.toCharArray()));
        char[] input=key.toCharArray();
        check(FirstOwnerArchive.authenticate(base,now,a.getName(),input));
        check(Arrays.equals(input,new char[64]));
        check(b.setLastModified(a.lastModified()));
        check(FirstOwnerArchive.oldest(base,now)==null);
        Files.delete(b.toPath());
        try(RandomAccessFile r=new RandomAccessFile(a,"rw")){r.setLength(r.length()-1);}
        check(a.setLastModified(now-30000));
        check(!FirstOwnerArchive.authenticate(base,now,a.getName(),key.toCharArray()));
        Files.delete(a.toPath());Files.delete(dir.toPath());Files.delete(dir.getParentFile().toPath());Files.delete(base.toPath());
        System.out.println("PASS first enrollment archive, separate key, date, traversal, tamper, cleanup");
    }
}
