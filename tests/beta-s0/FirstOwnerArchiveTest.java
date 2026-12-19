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
        String key="aAZz-0_1"+UUID.randomUUID().toString().replace("-","")+UUID.randomUUID().toString().replace("-","").substring(0,24);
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
        StringBuilder grouped=new StringBuilder();
        for(int i=0;i<64;i+=8){
            if(i>0)grouped.append(' ');
            grouped.append(key,i,i+8);
        }
        char[] formatted=grouped.toString().toCharArray();
        check(FirstOwnerArchive.verify(base,now,a.getName(),formatted)==FirstOwnerArchive.Result.VERIFIED);
        check(Arrays.equals(formatted,new char[71]));
        for(String bad:new String[]{"",key.substring(1),key+"a",grouped.substring(0,65)}){
            char[] chars=bad.toCharArray();
            check(FirstOwnerArchive.verify(base,now,a.getName(),chars)==FirstOwnerArchive.Result.LENGTH);
            check(Arrays.equals(chars,new char[chars.length]));
        }
        for(String bad:new String[]{" "+key,key+" ",key.substring(0,4)+" "+key.substring(4),
            grouped.toString().replace(" ","  "),key.replace(key.charAt(0),'!')}){
            check(FirstOwnerArchive.verify(base,now,a.getName(),bad.toCharArray())==FirstOwnerArchive.Result.FORMAT);
        }
        check(FirstOwnerArchive.verify(base,now,b.getName(),key.toCharArray())==FirstOwnerArchive.Result.ARCHIVE_CHANGED);
        check(FirstOwnerArchive.verify(base,now,a.getName(),other.toCharArray())==FirstOwnerArchive.Result.REJECTED);
        check(FirstOwnerArchive.verify(base,now,a.getName(),key.toUpperCase(Locale.ROOT).toCharArray())==FirstOwnerArchive.Result.REJECTED);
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
