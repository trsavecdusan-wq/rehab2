import com.rehab2.calls.*;
import java.nio.file.*;
import java.io.*;
import java.security.*;

public class CallFoundationTest {
    static void check(boolean value) { if(!value)throw new AssertionError(); }
    static String hash(byte[] bytes)throws Exception {StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))s.append(String.format("%02x",b));return s.toString();}
    public static void main(String[] args)throws Exception {
        CallSession s=new CallSession();
        check(!s.start("one","person",false,false,true,0));
        check(!s.start("one","person",false,true,false,0));
        check(s.start("one","person",false,true,true,0));
        check(!s.start("two","stranger",true,true,true,1));
        check(s.end("one"));check(!s.answer("one",2));check(!s.connected("one",3));
        check(s.start("two","person",true,true,true,4));
        check(!s.answer("one",5));check(s.answer("two",5));check(s.connected("two",6));
        check(!s.receiveSelection("two","stranger",0));check(s.receiveSelection("two","person",0));
        check(!s.receiveSelection("two","person",0));check(s.receiveSelection("two","person",2));
        check(!s.receiveSelection("two","person",1));check(!s.receiveSelection("one","person",3));
        s.permissionsChanged(false,true);check(!s.receiveSelection("two","person",3));check(s.state()==CallSession.State.ENDED);
        check(s.start("three","person",false,true,true,10));s.expire(45010);check(!s.answer("three",45011));
        check(s.start("four","person",true,true,true,50000));check(s.answer("four",50001));check(!s.connected("four",80001));
        Path root=Files.createTempDirectory("novarehab-calls-test");
        CallAssetCache cache=new CallAssetCache(root.toFile(),"pairA");
        byte[] old="original audio".getBytes(), next="new verified audio".getBytes();
        String oldHash=hash(old), nextHash=hash(next);
        cache.receive(oldHash,old.length,new ByteArrayInputStream(old));
        try {cache.receive(nextHash,next.length,new ByteArrayInputStream(old));throw new AssertionError();}catch(IOException expected){}
        check(cache.resolve(oldHash)!=null);check(cache.resolve(nextHash)==null);
        cache.receive(nextHash,next.length,new ByteArrayInputStream(next));
        check(new CallAssetCache(root.toFile(),"pairA").resolve(nextHash)!=null);
        check(new CallAssetCache(root.toFile(),"pairB").resolve(nextHash)==null);
        check(cache.resolve(oldHash)!=null);
        try {cache.resolve("../outside");throw new AssertionError();}catch(IOException expected){}
        try {cache.receive(nextHash,9L*1024*1024,new ByteArrayInputStream(next));throw new AssertionError();}catch(IOException expected){}
        Files.write(cache.resolve(nextHash).toPath(),old);check(cache.resolve(nextHash)==null);
        System.out.println("PASS: authorization, busy/cancel/timeout/revocation, stale and duplicate selections, verified assets, interrupted replacement, restart and pairing isolation");
    }
}
