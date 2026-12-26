import com.rehab2.security.FirstOwnerTransfer;
import com.rehab2.security.FirstOwnerArchive;
import com.rehab2.data.ProtectedEnvelope;
import java.nio.file.*;
import java.util.*;

public final class FirstOwnerWindowsFixture {
    public static void main(String[] args) throws Exception {
        Path root=Path.of(args[0]).toRealPath();
        Path dir=Files.createDirectories(root.resolve("backup-v1/archives"));
        Path file=dir.resolve(UUID.randomUUID()+".rhb");
        char[] test="Az09_a-B".repeat(8).toCharArray();
        try(var out=Files.newOutputStream(file)){
            ProtectedEnvelope.exportStream(test,new java.io.ByteArrayInputStream(new byte[46000]),out);
        } finally {Arrays.fill(test,'\0');}
        long until=System.nanoTime()+45000000000L;
        try(FirstOwnerTransfer transfer=new FirstOwnerTransfer(root.toFile(),file.toFile(),0)){
            System.out.println(transfer.code());
            System.out.flush();
            while(System.nanoTime()<until){
                char[] received=transfer.receive(1);
                if(received==null){Thread.sleep(100);continue;}
                boolean ok=FirstOwnerArchive.authenticate(root.toFile(),file.toFile().lastModified()+10000,
                    file.getFileName().toString(),received);
                if(!ok||!Arrays.equals(received,new char[64]))throw new AssertionError();
                return;
            }
            throw new AssertionError("Timeout");
        }
    }
}
