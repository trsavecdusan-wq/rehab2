package com.rehab2.data;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.*;

/** Read-only, memory-only comparison. Never print filenames, IDs, labels, keys or JSON. */
public final class CompareProfileArchives {
    static void check(boolean valid)throws IOException { if(!valid)throw new IOException(); }
    static byte[] readItems(InputStream stream)throws Exception {
        DataInputStream in=new DataInputStream(new BufferedInputStream(stream));
        check(in.readInt()==0x52484131);
        int count=in.readInt();check(count>0&&count<=100000);
        byte[] selected=null;
        for(int i=0;i<count;i++){
            int kind=in.readUnsignedByte(),n=in.readInt();
            check((kind==0||kind==1)&&n>0&&n<=4096);
            String path=new String(in.readNBytes(n),StandardCharsets.UTF_8);
            long length=in.readLong();check(length>=0&&length<=8L*1024*1024*1024);
            byte[] expected=in.readNBytes(32);
            if(path.equals("external-0/NovaRehab/data/aac_items.json")){
                check(selected==null&&kind==1&&length>0&&length<=16777216);
                selected=in.readNBytes((int)length);
                check(selected.length==length&&MessageDigest.isEqual(expected,MessageDigest.getInstance("SHA-256").digest(selected)));
            }else in.skipNBytes(length);
        }
        check(in.readInt()==0x454e4431 && in.read()==-1 && selected!=null);
        return selected;
    }
    static Map<String,JSONObject> load(String file)throws Exception{
        char[] key=new char[64];
        byte[] bytes=null;
        try(InputStream encrypted=new BufferedInputStream(new FileInputStream(file));
            PipedInputStream input=new PipedInputStream(256*1024);
            PipedOutputStream pipe=new PipedOutputStream(input)){
            for(int i=0;i<64;i++){int b=System.in.read();check(b>=0&&b<=127);key[i]=(char)b;}
            FutureTask<byte[]> task=new FutureTask<>(()->{try(input){return readItems(input);}});
            Thread worker=new Thread(task);worker.setDaemon(true);worker.start();
            check(ProtectedEnvelope.readStream(key,encrypted,pipe)>0);
            pipe.close();
            bytes=task.get();
            Object raw=new JSONTokener(new String(bytes,StandardCharsets.UTF_8)).nextValue();
            JSONArray rows=raw instanceof JSONArray?(JSONArray)raw:((JSONObject)raw).getJSONArray("items");
            Map<String,JSONObject> entries=new HashMap<>();
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.getJSONObject(i);
                String id=row.getString("id");
                check(!id.isBlank()&&entries.put(id,row)==null);
            }
            return entries;
        }finally{Arrays.fill(key,'\0');if(bytes!=null)Arrays.fill(bytes,(byte)0);}
    }
    static void compare(Map<String,JSONObject>a,Map<String,JSONObject>b){
        int changed=0,common=0;
        Map<String,Integer> categories=new TreeMap<>();
        for(String id:a.keySet()){
            if(!b.containsKey(id))continue;
            common++;
            JSONObject x=a.get(id),y=b.get(id);
            if(x.similar(y))continue;
            changed++;
            Set<String> names=new HashSet<>(x.keySet());names.addAll(y.keySet());
            Set<String> groups=new HashSet<>();
            for(String k:names){
                if(new JSONObject().put("v",x.opt(k)).similar(new JSONObject().put("v",y.opt(k))))continue;
                String field=k.toLowerCase(Locale.ROOT);
                groups.add(field.matches(".*(label|translation|caption|title).*")?"labels":
                    field.matches(".*(children|parent|target|action|position|order|hidden|page).*")?"navigation":
                    field.matches(".*(speech|audio|speak|voice).*")?"speech":
                    field.matches(".*(image|photo|icon).*")?"images":"other");
            }
            for(String category:groups)categories.merge(category,1,Integer::sum);
        }
        System.out.printf("first=%d second=%d onlyFirst=%d onlySecond=%d identical=%d changed=%d groups=%s%n",
            a.size(),b.size(),a.size()-common,b.size()-common,common-changed,changed,categories);
    }
    public static void main(String[] args) {
        try{
            Map<String,JSONObject> left=load(args[0]),right=load(args[1]);
            check(System.in.read()==-1);compare(left,right);
        }catch(Exception e){System.err.println("Comparison blocked: "+e.getClass().getSimpleName()+" at "+
            Arrays.stream(e.getStackTrace()).filter(x->x.getClassName().equals(CompareProfileArchives.class.getName()))
                .mapToInt(StackTraceElement::getLineNumber).findFirst().orElse(0));System.exit(1);}
    }
}
