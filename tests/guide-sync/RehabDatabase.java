package com.rehab2.data;
import java.util.*;
import kotlin.jvm.functions.Function0;
import org.json.JSONObject;

/** Host-only transactional double. Values cross a JSON serialization boundary. */
public final class RehabDatabase {
    public static final class Record {
        private final String id;
        private final long revision;
        private final String json;
        Record(String id,long revision,JSONObject value){this.id=id;this.revision=revision;json=value.toString();}
        public String getId(){return id;}
        public long getRevision(){return revision;}
        public JSONObject getValue(){return new JSONObject(json);}
    }
    private Map<List<String>,Record> rows=new LinkedHashMap<>();
    public synchronized <T> T atomic(Function0<T> block){
        var old=new LinkedHashMap<>(rows);
        try{return block.invoke();}catch(Throwable t){rows=old;throw t;}
    }
    public Record record(String owner,String kind,String id){return rows.get(List.of(owner,kind,id));}
    public List<Record> list(String owner,String kind){
        var result=new ArrayList<Record>();
        rows.forEach((key,row)->{if(key.get(0).equals(owner)&&key.get(1).equals(kind))result.add(row);});
        return result;
    }
    public long put(String owner,String kind,String id,long expected,JSONObject value){
        var old=record(owner,kind,id);
        if((old==null?0:old.revision)!=expected)throw new IllegalStateException();
        if(kind.equals("state") && id.equals("usage_settings"))
            com.rehab2.rehabilitation.ChoiceOrigin.INSTANCE.invalidate(owner);
        rows.put(List.of(owner,kind,id),new Record(id,expected+1,value));
        return expected+1;
    }
}
