import com.rehab2.data.ProtectedEnvelope;
import java.io.*;
import java.util.Arrays;

/** Input consists of exactly 64 bytes on a local anonymous pipe. Nothing is extracted. */
public final class VerifyEscrowStream {
    public static void main(String[] args) {
        char[] key=new char[64];
        boolean ok=false;
        try(InputStream input=new BufferedInputStream(new FileInputStream(args[0]))) {
            for(int i=0;i<key.length;i++){
                int b=System.in.read();
                if(b<0||b>127)throw new IOException();
                key[i]=(char)b;
            }
            if(System.in.read()!=-1)throw new IOException();
            ok=ProtectedEnvelope.verifyStream(key,input)>0;
        }catch(Exception invalid){
            ok=false;
        }finally{
            Arrays.fill(key,(char)0);
        }
        if(!ok)System.exit(1);
    }
}
