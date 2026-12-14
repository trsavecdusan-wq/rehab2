import com.rehab2.data.ProtectedEnvelope;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Synthetic only. Run with -Xmx64m to detect whole-media buffering. */
public final class ProtectedStreamTest {
    static int checks;
    static final char[] PASSWORD="synthetic-stream-test-password".toCharArray();
    static void check(boolean value){checks++;if(!value)throw new AssertionError("Stream check "+checks);}
    static byte[] hash(File file)throws Exception {
        MessageDigest d=MessageDigest.getInstance("SHA-256");
        try(InputStream s=new FileInputStream(file)){byte[] b=new byte[8192];int n;while((n=s.read(b))!=-1)d.update(b,0,n);}
        return d.digest();
    }
    static byte[] export(byte[] plain)throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        ProtectedEnvelope.exportStream(PASSWORD,new ByteArrayInputStream(plain),out);return out.toByteArray();
    }
    static void reject(File root,byte[] encrypted,char[] password)throws Exception {
        File stage=new File(root,"invalid.stage");check(!stage.exists());
        try {ProtectedEnvelope.restoreStream(password,new ByteArrayInputStream(encrypted),stage);throw new AssertionError("Invalid backup accepted");}
        catch(IOException|GeneralSecurityException expected){checks++;}
        check(!stage.exists());
    }
    static List<byte[]> records(byte[] file)throws Exception {
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(file,21,file.length-21));List<byte[]> result=new ArrayList<>();
        while(in.available()>0){int n=in.readInt();byte[] value=new byte[n+4];
            value[0]=(byte)(n>>>24);value[1]=(byte)(n>>>16);value[2]=(byte)(n>>>8);value[3]=(byte)n;in.readFully(value,4,n);result.add(value);}
        return result;
    }
    static byte[] assemble(byte[] header,List<byte[]> records)throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(header,0,21);for(byte[] record:records)out.write(record);return out.toByteArray();
    }
    public static void main(String[] args)throws Exception {
        File root=Files.createTempDirectory("rehab-stream-test-").toFile();
        try {
            for(int size:new int[]{0,1,262143,262144,262145,800000}) {
                byte[] plain=new byte[size];new Random(88).nextBytes(plain);byte[] encrypted=export(plain);
                check(ProtectedEnvelope.verifyStream(PASSWORD,new ByteArrayInputStream(encrypted))==size);
                File stage=new File(root,"roundtrip-"+size);
                check(ProtectedEnvelope.restoreStream(PASSWORD,new ByteArrayInputStream(encrypted),stage)==size);
                check(Arrays.equals(plain,Files.readAllBytes(stage.toPath())));
            }
            byte[] plain=new byte[800000];new Random(77).nextBytes(plain);byte[] good=export(plain);
            check(!Arrays.equals(good,export(plain)));
            for(int pos:new int[]{0,4,5,20,21,24,40,262200,good.length-1}) {byte[] bad=good.clone();bad[pos]^=1;reject(root,bad,PASSWORD);}
            for(int cut:new int[]{0,4,20,24,40,good.length-1})reject(root,Arrays.copyOf(good,cut),PASSWORD);
            reject(root,good,"wrong-synthetic-password".toCharArray());
            reject(root,Arrays.copyOf(good,good.length+1),PASSWORD);
            List<byte[]> chunks=records(good);List<byte[]> changed=new ArrayList<>(chunks);
            Collections.swap(changed,0,1);reject(root,assemble(good,changed),PASSWORD);
            changed=new ArrayList<>(chunks);changed.add(1,chunks.get(0));reject(root,assemble(good,changed),PASSWORD);
            changed=new ArrayList<>(chunks);changed.remove(1);reject(root,assemble(good,changed),PASSWORD);
            changed=new ArrayList<>(chunks);changed.remove(changed.size()-1);reject(root,assemble(good,changed),PASSWORD);
            // Same password and same source do not permit transplanting another archive's record.
            changed=new ArrayList<>(chunks);changed.set(1,records(export(plain)).get(1));reject(root,assemble(good,changed),PASSWORD);
            File existing=new File(root,"patient-original");byte[] original="original stays".getBytes("UTF-8");Files.write(existing.toPath(),original);
            try{ProtectedEnvelope.restoreStream(PASSWORD,new ByteArrayInputStream(good),existing);throw new AssertionError();}catch(IOException expected){checks++;}
            check(Arrays.equals(original,Files.readAllBytes(existing.toPath())));
            // Large file exceeds the old 16 MiB limit and must work under a 64 MiB JVM heap.
            long length=40L*1024*1024+7;File large=new File(root,"source"),archive=new File(root,"encrypted"),restored=new File(root,"restored");
            try(OutputStream out=new FileOutputStream(large)){byte[] b=new byte[8192];new Random(1).nextBytes(b);long left=length;while(left>0){int n=(int)Math.min(left,b.length);out.write(b,0,n);left-=n;}}
            byte[] sourceHash=hash(large);
            try(InputStream in=new FileInputStream(large);OutputStream out=new FileOutputStream(archive)){ProtectedEnvelope.exportStream(PASSWORD,in,out);}
            try(InputStream in=new FileInputStream(archive)){check(ProtectedEnvelope.verifyStream(PASSWORD,in)==length);}
            try(InputStream in=new FileInputStream(archive)){check(ProtectedEnvelope.restoreStream(PASSWORD,in,restored)==length);}
            check(Arrays.equals(sourceHash,hash(restored)));check(Arrays.equals(sourceHash,hash(large)));
            System.out.println("PASS "+checks+" authenticated streaming backup checks; 40 MiB roundtrip under 64 MiB heap. Not a complete patient backup or physical restore.");
        } finally {
            Arrays.fill(PASSWORD,'\0');
            File[] files=root.listFiles();if(files!=null)for(File file:files)if(file.isFile())Files.delete(file.toPath());Files.delete(root.toPath());
        }
    }
}
