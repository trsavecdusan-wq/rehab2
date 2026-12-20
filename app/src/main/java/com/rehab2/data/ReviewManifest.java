package com.rehab2.data;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Shared preflight for the offline issuer and the isolated Android staging area.
 * Checks declared types and graph reachability. No file or live profile access. */
public final class ReviewManifest {
    private ReviewManifest() {}
    public static final List<String> HOME=Collections.unmodifiableList(Arrays.asList(
        "yes", "no", "thank_you", "understand", "dont_understand",
        "wc", "pain", "cold", "bad", "tired", "thirsty", "hungry", "hot", "good", "sleepy",
        "family_group", "friends_group", "wait", "slower", "faster", "need", "i_want",
        "correct_message", "lets_go", "angry"));
    private static void require(boolean ok){
        if(!ok)throw new IllegalArgumentException("Invalid reviewed catalogue");
    }
    private static String token(Object raw){
        require(raw instanceof String);
        String s=(String)raw;
        require(!s.isEmpty() && s.length()<=160 && !".".equals(s) && !"..".equals(s));
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            require(!Character.isISOControl(c) && "/\\:".indexOf(c)<0);
            if(i==0 || i==s.length()-1)require(!Character.isWhitespace(c) && !Character.isSpaceChar(c));
        }
        return s;
    }
    private static List<String> tokens(JSONArray items)throws JSONException{
        require(items.length()<=10000);
        Set<String> ids=new LinkedHashSet<>();
        for(int i=0;i<items.length();i++)require(ids.add(token(items.get(i))));
        return new ArrayList<>(ids);
    }
    private static int position(Object raw,int max){
        require(raw instanceof Integer && (int)raw>0 && (int)raw<=max);
        return (int)raw;
    }
    private static void reference(Map<String,String> refs,Set<String> used,Object value,String type){
        String key=token(value);
        require(type.equals(refs.get(key)));
        used.add(key);
    }
    private static void media(JSONObject item,String id,Map<String,String> refs,Set<String> used,
                              Map<String,Boolean> imageOwners)throws JSONException{
        JSONObject m=item.getJSONObject("media");
        Object personal=m.get("personal");
        require(personal instanceof Boolean && m.has("image")!=m.has("builtin"));
        String origin=item.has("iconSource")?token(item.get("iconSource")):"SYSTEM";
        if(!Arrays.asList("SYSTEM","SOCA","ARASAAC").contains(origin)){
            require(Arrays.asList("CUSTOM","CUSTOM_PHOTO","PATIENT","PATIENT_PHOTO","PLACE_PHOTO").contains(origin));
            require((boolean)personal);
        }
        // A legacy SYSTEM marker does not establish that its local file
        // belongs to the public set. Cross-device lookups use opaque IDs only.
        if(item.has("imagePath") && !item.isNull("imagePath")){
            Object raw=item.get("imagePath");
            require(raw instanceof String);
            String path=(String)raw;
            if(!path.isEmpty()){
                require(path.length()<=512 && !path.startsWith("/") && !path.contains("\\") && !path.contains(":"));
                for(String part:path.split("/",-1))token(part);
                if(!path.startsWith("system/") && !path.startsWith("soca/") && !path.startsWith("arasaac/"))
                    require((boolean)personal);
            }
        }
        if(m.has("image")){
            String ref=token(m.get("image"));
            reference(refs,used,ref,"imageChunk");
            Boolean prior=imageOwners.put(ref,(Boolean)personal);
            require(prior==null || prior.equals(personal));
        }else require(!(boolean)personal && id.equals(m.get("builtin")));
        if(m.has("translation"))reference(refs,used,m.get("translation"),"translation");
        if(m.has("speech")){
            JSONObject speech=m.getJSONObject("speech");
            for(Iterator<String> it=speech.keys();it.hasNext();){
                String lang=it.next();
                require(lang.equals("sl") || lang.equals("uk"));
                reference(refs,used,speech.get(lang),"speechChunk");
            }
        }
    }
    private static final class Graph {
        int count;
        final Map<String,Set<String>> links=new HashMap<>();
        void edge(String a,String b){
            require(++count<=100000);
            links.computeIfAbsent(a,x->new HashSet<>()).add(b);
        }
        void check(Set<String> ids){
            require(ids.containsAll(HOME) && ids.containsAll(links.keySet()));
            for(Set<String> children:links.values())require(ids.containsAll(children));
            Deque<String> queue=new ArrayDeque<>(HOME);
            Set<String> seen=new HashSet<>();
            while(!queue.isEmpty()){
                String id=queue.removeFirst();
                if(seen.add(id) && links.containsKey(id))queue.addAll(links.get(id));
            }
            require(seen.equals(ids));
        }
    }
    public static void verify(byte[] bytes,Map<String,String> resources)throws JSONException{
        require(bytes.length>0 && bytes.length<=4194304);
        String text=new String(bytes,StandardCharsets.UTF_8);
        require(text.indexOf(0)<0 && Arrays.equals(bytes,text.getBytes(StandardCharsets.UTF_8)));
        JSONTokener input=new JSONTokener(text);
        Object value=input.nextValue();
        require(value instanceof JSONObject && input.nextClean()==0);
        JSONObject root=(JSONObject)value;
        require(Integer.valueOf(1).equals(root.get("reviewVersion")) && HOME.equals(tokens(root.getJSONArray("home"))));
        JSONArray rows=root.getJSONArray("items");
        require(rows.length()>=25 && rows.length()<=10000);
        Map<String,Boolean> imageOwners=new HashMap<>();
        Graph graph=new Graph();
        Map<String,Map<Integer,String>> pages=new HashMap<>();
        Map<String,String> jumps=new HashMap<>();
        Set<String> ids=new HashSet<>(),used=new HashSet<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            String id=token(row.get("id"));
            require(ids.add(id));
            if(row.has("children"))for(String child:tokens(row.getJSONArray("children")))graph.edge(id,child);
            if(row.has("visibleUnderIds"))for(String parent:tokens(row.getJSONArray("visibleUnderIds")))graph.edge(parent,id);
            if(row.has("fixedTopRowPosition"))require(id.equals(HOME.get(position(row.get("fixedTopRowPosition"),5)-1)));
            if(row.has("placements")){
                JSONArray a=row.getJSONArray("placements");
                for(int j=0;j<a.length();j++){
                    JSONObject p=a.getJSONObject(j);
                    String page=token(p.get("pageId"));
                    int slot=position(p.get("position5x5"),25);
                    if(page.equals("page_1") || slot<=5)require(id.equals(HOME.get(slot-1)));
                    require(pages.computeIfAbsent(page,x->new HashMap<>()).put(slot,id)==null);
                }
            }
            if("open_page".equals(row.optString("actionType")))jumps.put(id,token(row.get("targetPageId")));
            media(row,id,resources,used,imageOwners);
        }
        require(used.equals(resources.keySet()));
        for(Map.Entry<String,String> jump:jumps.entrySet()){
            require(pages.containsKey(jump.getValue()));
            for(String target:pages.get(jump.getValue()).values())graph.edge(jump.getKey(),target);
        }
        graph.check(ids);
    }

    private static boolean magic(byte[] data,int at,String prefix){
        if(data.length<at+prefix.length())return false;
        for(int i=0;i<prefix.length();i++)if((data[at+i]&255)!=prefix.charAt(i))return false;
        return true;
    }
    public static boolean matches(String kind,byte[] b,int length){
        if(length<=0 || b.length!=Math.min(length,ReviewedCatalog.CHUNK))return false;
        if("translation".equals(kind)){
            if(length>65536)return false;
            String s=new String(b,StandardCharsets.UTF_8);
            boolean visible=false;
            for(int i=0;i<s.length();i++){
                char c=s.charAt(i);
                if(Character.isISOControl(c) && "\r\n\t".indexOf(c)<0)return false;
                if(!Character.isWhitespace(c) && !Character.isSpaceChar(c))visible=true;
            }
            return visible && Arrays.equals(s.getBytes(StandardCharsets.UTF_8),b);
        }
        if("imageChunk".equals(kind) && length>=24){
            if(magic(b,0,"\211PNG\r\n\032\n") && magic(b,12,"IHDR")){
                ByteBuffer h=ByteBuffer.wrap(b);
                int w=h.getInt(16),height=h.getInt(20);
                return w>0 && height>0 && w<=16384 && height<=16384 && (long)w*height<=64000000;
            }
            if(magic(b,0,"RIFF"))return magic(b,8,"WEBP") && magic(b,12,"VP8");
            if(magic(b,4,"ftyp"))return magic(b,8,"heic")||magic(b,8,"heix")||magic(b,8,"avif")||magic(b,8,"mif1");
            return magic(b,0,"\377\330\377") || magic(b,0,"GIF87a") || magic(b,0,"GIF89a");
        }
        return "speechChunk".equals(kind) && length>=12 && (magic(b,0,"ID3") || magic(b,0,"OggS") ||
            magic(b,0,"fLaC") || (magic(b,0,"RIFF") && magic(b,8,"WAVE")) ||
            (magic(b,4,"ftyp") && (magic(b,8,"M4A ")||magic(b,8,"mp42")||magic(b,8,"mp41")||magic(b,8,"isom")||magic(b,8,"3gp"))) ||
            ((b[0]&255)==255 && (b[1]&224)==224 && (b[1]&24)!=8));
    }
}
