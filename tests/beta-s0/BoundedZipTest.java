import com.rehab2.data.BoundedZipInputStream;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public class BoundedZipTest {
    static int checks;
    static void check(boolean b)throws Exception{checks++;if(!b)throw new Exception("ZIP check "+checks);}
    interface Action{void run()throws Exception;}
    static void reject(Action action)throws Exception{try{action.run();}catch(IOException expected){checks++;return;}throw new Exception("Expected ZIP refusal");}
    static byte[] zip(String[] names,int size)throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(out)) {for(String name:names){zip.putNextEntry(new ZipEntry(name));zip.write(new byte[size]);zip.closeEntry();}}
        return out.toByteArray();
    }
    static BoundedZipInputStream open(byte[] bytes,int count,long one,long total,long compressed){return new BoundedZipInputStream(new ByteArrayInputStream(bytes),count,one,total,compressed);}
    public static void main(String[] args)throws Exception {
        byte[] valid=zip(new String[]{"icons/Моя čšž.png","data/a.json"},16);
        try(BoundedZipInputStream in=open(valid,3,32,64,1000)) {
            check(in.getNextEntry().getName().equals("icons/Моя čšž.png"));check(in.read()==0);check(in.skip(5)==5);
            in.closeEntry();check(in.getNextEntry().getName().equals("data/a.json"));in.closeEntry();check(in.getNextEntry()==null);
        }
        byte[] bomb=zip(new String[]{"ignored.bin","next.png"},128);
        try(BoundedZipInputStream in=open(bomb,3,32,64,1000)) {
            in.getNextEntry();reject(()->in.closeEntry());reject(()->in.getNextEntry());reject(()->in.read());
        }
        try(BoundedZipInputStream in=open(bomb,3,32,64,1000)) {in.getNextEntry();reject(()->in.getNextEntry());}
        try(BoundedZipInputStream in=open(bomb,3,32,64,1000)) {in.getNextEntry();reject(()->in.skip(1000));}
        try(BoundedZipInputStream in=open(valid,3,20,25,1000)) {in.getNextEntry();in.closeEntry();in.getNextEntry();reject(()->in.closeEntry());}
        try(BoundedZipInputStream in=open(valid,1,32,64,1000)) {in.getNextEntry();reject(()->in.getNextEntry());}
        try(BoundedZipInputStream in=open(valid,3,32,64,20)) {reject(()->in.getNextEntry());}
        for(String bad:Arrays.asList("../secret","a/../secret","/absolute","C:/secret","a\\b","a//b","a/./b","a\u0001b")) {
            try(BoundedZipInputStream in=open(zip(new String[]{bad},1),3,32,64,1000)){reject(()->in.getNextEntry());}
        }
        for(String[] pair:new String[][]{{"A.png","a.png"},{"é.png","e\u0301.png"},{"folder/","folder"}}) {
            try(BoundedZipInputStream in=open(zip(pair,1),3,32,64,1000)){in.getNextEntry();reject(()->in.getNextEntry());}
        }
        // A directory entry cannot hide an unbounded payload.
        try(BoundedZipInputStream in=open(zip(new String[]{"folder/"},128),3,32,64,1000)){in.getNextEntry();reject(()->in.closeEntry());}
        byte[] broken=Arrays.copyOf(bomb,38); // truncated compressed stream, not just missing central directory
        try(BoundedZipInputStream in=open(broken,3,1024,2048,1000)){reject(()->{while(in.getNextEntry()!=null)in.closeEntry();});}
        System.out.println("PASS "+checks+" bounded ZIP checks (read, skip, close, next, limits, paths, duplicates and failed-state persistence)");
    }
}
