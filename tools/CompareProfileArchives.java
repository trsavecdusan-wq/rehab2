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
    static final class Inventory {
        final Map<String,JSONObject> entries=new LinkedHashMap<>();
        final Map<String,byte[]> files=new HashMap<>();
        final Map<String,Map<String,byte[]>> preferenceGroups=new TreeMap<>();
        boolean hasPreferences;

        // Snapshot output is sorted by file and entry key. Retain one digest per
        // document. No values, filenames, profile identifiers or hashes go to stdout.
        void preferences(byte[] bytes)throws Exception{
            var input=new JSONTokener(StandardCharsets.UTF_8.newDecoder()
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString());
            JSONObject root=new JSONObject(input);
            check(!hasPreferences && input.nextClean()==0 && root.getInt("schema")==1);
            JSONArray docs=root.getJSONArray("documents");
            check(docs.length()<=2000);
            Set<String> names=new HashSet<>();
            for(int i=0;i<docs.length();i++){
                JSONObject doc=docs.getJSONObject(i);
                String name=doc.getString("name");
                check(!name.isBlank() && names.add(name));
                String category=name.startsWith("aac_usage_")?"usage":
                    name.startsWith("call_history_")?"calls":
                    name.equals("patient_voice_roles")||name.equals("aac_language_settings")?"voice":
                    name.equals("aac_grid_settings")||name.equals("aac_home_layout")||
                    name.equals("aac_patient_pages")||name.equals("patient_icon_presentation")?"presentation":"other";
                JSONArray rows=doc.getJSONArray("entries");
                check(rows.length()<=20000);
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                String previous=null;
                for(int j=0;j<rows.length();j++){
                    JSONObject row=rows.getJSONObject(j);
                    String key=row.getString("key");
                    check(previous==null || previous.compareTo(key)<0);
                    previous=key;
                    String type=row.getString("type");
                    check(Set.of("string","int","long","float","boolean","strings").contains(type)&&!row.isNull("value"));
                    byte[] data=new JSONArray().put(key).put(type).put(row.get("value")).toString()
                            .getBytes(StandardCharsets.UTF_8);
                    try{hash.update(data);hash.update((byte)0);}finally{Arrays.fill(data,(byte)0);}
                }
                preferenceGroups.computeIfAbsent(category,k->new HashMap<>()).put(name,hash.digest());
            }
            hasPreferences=true;
        }
        int missingLinks,duplicateLinks,slotConflicts,missingPages,invalidPositions;
        final Map<String,Map<Integer,Set<String>>> positions=new HashMap<>();
        // Inspect only declared paths inside the already verified archive. A fallback
        // image, profile override or style overlay may differ on the actual device.
        static String declaredPath(JSONObject item) {
            String name=item.optString("imagePath","").trim().replace('\\','/');
            if(name.isEmpty() || name.startsWith("/") || name.contains(":"))return null;
            if(name.startsWith("NovaRehab/icons/"))name=name.substring("NovaRehab/icons/".length());
            else if(name.startsWith("icons/"))name=name.substring(6);
            else if(!name.matches("(system|arasaac|custom|patient|places|soca)/.*")){
                String dir=switch(item.optString("iconSource","SYSTEM")){
                    case "CUSTOM","CUSTOM_PHOTO" -> "custom";
                    case "PATIENT","PATIENT_PHOTO" -> "patient";
                    case "PLACE_PHOTO" -> "places";
                    case "SYSTEM" -> "system";
                    case "SOCA" -> "soca";
                    case "ARASAAC" -> "arasaac";
                    default -> null;
                };
                if(dir==null)return null;
                name=dir+"/"+name;
            }
            try{path(name);}catch(IOException invalid){return null;}
            return "external-0/NovaRehab/icons/"+name;
        }
        byte[] declared(String id){
            String key=declaredPath(entries.get(id));
            return key==null?null:files.get(key);
        }
        int reusedImages(){
            Map<String,Integer> seen=new HashMap<>();
            for(String id:entries.keySet()){
                byte[] hash=declared(id);
                if(hash!=null)seen.merge(Base64.getEncoder().encodeToString(hash),1,Integer::sum);
            }
            return (int)seen.values().stream().filter(n->n>1).count();
        }
        void index(byte[] bytes)throws Exception{
            var input=new JSONTokener(StandardCharsets.UTF_8.newDecoder()
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString());
            Object raw=input.nextValue();
            check(input.nextClean()==0);
            JSONArray rows=raw instanceof JSONArray?(JSONArray)raw:((JSONObject)raw).getJSONArray("items");
            check(rows.length()>0 && rows.length()<=100000);
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.getJSONObject(i);
                String id=row.getString("id");
                check(!id.isBlank() && id.equals(id.trim()) && entries.put(id,row)==null);
            }
            Set<String> pages=new HashSet<>();
            Map<String,Set<Integer>> slots=new HashMap<>();
            for(JSONObject row:entries.values()){
                for(String key:List.of("children","visibleUnderIds")){
                    if(row.isNull(key))continue;
                    JSONArray links=row.getJSONArray(key);
                    Set<String> seen=new HashSet<>();
                    for(int i=0;i<links.length();i++){
                        String id=links.getString(i);
                        if(!entries.containsKey(id))missingLinks++;
                        if(!seen.add(id))duplicateLinks++;
                    }
                }
                if(row.isNull("placements"))continue;
                JSONArray placements=row.getJSONArray("placements");
                for(int i=0;i<placements.length();i++){
                    JSONObject p=placements.getJSONObject(i);
                    String page=p.getString("pageId").trim();
                    Object position=p.get("position5x5");
                    if(page.isEmpty()||!(position instanceof Integer)||((Integer)position)<1||((Integer)position)>25){
                        invalidPositions++;continue;
                    }
                    pages.add(page);
                    positions.computeIfAbsent(page,x->new HashMap<>())
                        .computeIfAbsent((Integer)position,x->new HashSet<>()).add(row.getString("id"));
                    if(!slots.computeIfAbsent(page,x->new HashSet<>()).add((Integer)position))slotConflicts++;
                }
            }
            for(JSONObject row:entries.values())if("open_page".equals(row.optString("actionType")) &&
                !pages.contains(row.optString("targetPageId").trim()))missingPages++;
        }
        String counts(){
            return "missingLinks="+missingLinks+" duplicateLinks="+duplicateLinks+" missingPages="+missingPages+
                " slotConflicts="+slotConflicts+" invalidPositions="+invalidPositions;
        }
    }
    static void path(String name)throws IOException{
        check(!name.isEmpty() && name.length()<=1024 && !name.contains("\\") && !name.contains(":"));
        String[] parts=name.split("/",-1);
        check(parts.length<=32);
        for(String part:parts)check(!part.isEmpty()&&!part.endsWith(".")&&!part.endsWith(" ")&&
            part.chars().noneMatch(Character::isISOControl));
    }
    static Inventory readItems(InputStream stream)throws Exception {
        DataInputStream in=new DataInputStream(new BufferedInputStream(stream));
        check(in.readInt()==0x52484131);
        int count=in.readInt();check(count>0&&count<=100000);
        Inventory inventory=new Inventory();
        Set<String> seen=new HashSet<>(),dirs=new HashSet<>();
        dirs.add("");
        int metadata=0;
        long total=0;
        byte[] buffer=new byte[65536];
        try{
        for(int i=0;i<count;i++){
            int kind=in.readUnsignedByte(),n=in.readInt();
            check((kind==0||kind==1)&&n>0&&n<=4096);
            check((metadata+=n+64)<=16*1024*1024);
            byte[] raw=in.readNBytes(n);
            String path=new String(raw,StandardCharsets.UTF_8);
            path(path);
            check(raw.length==n && Arrays.equals(raw,path.getBytes(StandardCharsets.UTF_8)) &&
                seen.add(path.toLowerCase(Locale.ROOT)) &&
                dirs.contains(path.substring(0,Math.max(0,path.lastIndexOf('/')))));
            long length=in.readLong();check(length>=0&&length<=8L*1024*1024*1024);
            check((total+=length)<=ProtectedEnvelope.STREAM_LIMIT-16*1024*1024);
            byte[] expected=in.readNBytes(32);
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            if(kind==0){
                check(length==0 && MessageDigest.isEqual(expected,hash.digest()));
                dirs.add(path);continue;
            }
            if(path.equals("external-0/NovaRehab/data/aac_items.json") || path.equals("preferences.json")){
                check(length>0&&length<=16777216);
                byte[] selected=in.readNBytes((int)length);
                try{
                    check(selected.length==length && MessageDigest.isEqual(expected,hash.digest(selected)));
                    if(path.equals("preferences.json"))inventory.preferences(selected);
                    else inventory.index(selected);
                }finally{Arrays.fill(selected,(byte)0);}
            }else{
                for(long remaining=length;remaining>0;){
                    int bytes=in.read(buffer,0,(int)Math.min(buffer.length,remaining));
                    check(bytes>0);hash.update(buffer,0,bytes);remaining-=bytes;
                }
                check(MessageDigest.isEqual(expected,hash.digest()));
            }
            inventory.files.put(path,expected);
        }
        check(in.readInt()==0x454e4431 && in.read()==-1 && !inventory.entries.isEmpty());
        return inventory;
        }finally{Arrays.fill(buffer,(byte)0);}
    }
    static Inventory load(String file)throws Exception{
        char[] key=new char[64];
        try(InputStream encrypted=new BufferedInputStream(new FileInputStream(file));
            PipedInputStream input=new PipedInputStream(256*1024);
            PipedOutputStream pipe=new PipedOutputStream(input)){
            for(int i=0;i<64;i++){int b=System.in.read();check(b>=0&&b<=127);key[i]=(char)b;}
            FutureTask<Inventory> task=new FutureTask<>(()->{try(input){return readItems(input);}});
            Thread worker=new Thread(task);worker.setDaemon(true);worker.start();
            check(ProtectedEnvelope.readStream(key,encrypted,pipe)>0);
            pipe.close();
            return task.get();
        }finally{Arrays.fill(key,'\0');}
    }
    // These are declarations in the two files, not a reconstruction of the
    // currently rendered tree. A link can occur in either direction and the
    // same child can be attached to many parents. Compare each list locally.
    static boolean reordered(JSONObject a,JSONObject b,String key){
        JSONArray x=a.optJSONArray(key),y=b.optJSONArray(key);
        if(x==null || y==null || x.length()!=y.length() || x.similar(y))return false;
        Map<String,Integer> counts=new HashMap<>();
        for(int i=0;i<x.length();i++)counts.merge(x.getString(i),1,Integer::sum);
        for(int i=0;i<y.length();i++){
            String id=y.getString(i);
            Integer n=counts.get(id);
            if(n==null)return false;
            if(n==1)counts.remove(id);else counts.put(id,n-1);
        }
        return counts.isEmpty();
    }
    static void countGroup(String label,Map<String,byte[]> first,Map<String,byte[]> second){
        int same=0,changed=0;
        for(var e:first.entrySet()){
            byte[] other=second.get(e.getKey());
            if(other==null)continue;
            if(MessageDigest.isEqual(e.getValue(),other))same++;else changed++;
        }
        System.out.printf("%s onlyFirst=%d onlySecond=%d same=%d changed=%d%n",
                label,first.size()-same-changed,second.size()-same-changed,same,changed);
    }
    static String fileGroup(String path){
        String lower=path.toLowerCase(Locale.ROOT);
        if(path.equals("speech-settings.json"))return "speechSettings";
        if(path.equals("clinical.rdb"))return "database";
        if(lower.matches(".*[.](ogg|mp3|wav|aac|m4a|opus|flac)"))return "soundFiles";
        if(lower.matches(".*[.](png|webp|jpg|jpeg|heic)"))return "imageFiles";
        return "remaining";
    }
    static void compare(Inventory left,Inventory right){
        Map<String,Map<String,byte[]>> leftGroups=new HashMap<>(),rightGroups=new HashMap<>();
        left.files.forEach((name,hash)->leftGroups.computeIfAbsent(fileGroup(name),k->new HashMap<>()).put(name,hash));
        right.files.forEach((name,hash)->rightGroups.computeIfAbsent(fileGroup(name),k->new HashMap<>()).put(name,hash));
        for(String kind:List.of("speechSettings","database","soundFiles","imageFiles","remaining"))
            countGroup(kind,leftGroups.getOrDefault(kind,Map.of()),rightGroups.getOrDefault(kind,Map.of()));
        if(left.hasPreferences && right.hasPreferences){
            for(String kind:List.of("usage","calls","voice","presentation","other")){
                countGroup("settings."+kind,left.preferenceGroups.getOrDefault(kind,Map.of()),
                    right.preferenceGroups.getOrDefault(kind,Map.of()));
            }
        }else System.out.println("settings=NOT_VERIFIED");
        System.out.println("statisticsEvents=NOT_VERIFIED automaticMerge=false");
        var a=left.entries;var b=right.entries;
        int changedFiles=0,commonFiles=0;
        int verifiedPairs=0,imageMismatch=0,oneSideOnly=0,unresolved=0;
        for(String id:a.keySet()){
            if(!b.containsKey(id))continue;
            byte[] x=left.declared(id), y=right.declared(id);
            if(x==null && y==null)unresolved++;
            else if(x==null || y==null)oneSideOnly++;
            else if(MessageDigest.isEqual(x,y))verifiedPairs++;
            else imageMismatch++;
        }
        var pages=new HashSet<>(left.positions.keySet());
        pages.addAll(right.positions.keySet());
        int differingSlots=0,firstRow=0;
        for(var page:pages){
            var x=left.positions.getOrDefault(page,Collections.emptyMap());
            var y=right.positions.getOrDefault(page,Collections.emptyMap());
            for(int i=1;i<=25;i++)if(!Objects.equals(x.get(i),y.get(i))){
                differingSlots++;if(i<=5)firstRow++;
            }
        }
        System.out.printf("declaredImageSame=%d declaredImageDifferent=%d resolvedOnOne=%d unresolvedOnBoth=%d%n",
            verifiedPairs,imageMismatch,oneSideOnly,unresolved);
        System.out.printf("reusedImageGroupsFirst=%d reusedImageGroupsSecond=%d differingSlots=%d differingTopSlots=%d%n",
            left.reusedImages(),right.reusedImages(),differingSlots,firstRow);
        for(var e:left.files.entrySet()){
            byte[] other=right.files.get(e.getKey());
            if(other==null)continue;
            commonFiles++;
            if(!MessageDigest.isEqual(e.getValue(),other))changedFiles++;
        }
        System.out.printf("filesOnlyFirst=%d filesOnlySecond=%d filesChanged=%d sameItemOrder=%b%n",
            left.files.size()-commonFiles,right.files.size()-commonFiles,changedFiles,
            new ArrayList<>(a.keySet()).equals(new ArrayList<>(b.keySet())));
        System.out.println("first "+left.counts());
        System.out.println("second "+right.counts());
        System.out.println("activation=false rendered=NOT_TESTED privateBindings=NOT_VERIFIED");
        int changed=0,common=0,childrenReordered=0,visibilityReordered=0,activeChanges=0,submenuChanges=0;
        Map<String,Integer> categories=new TreeMap<>();
        for(String id:a.keySet()){
            if(!b.containsKey(id))continue;
            common++;
            JSONObject x=a.get(id),y=b.get(id);
            if(x.similar(y))continue;
            changed++;
            if(reordered(x,y,"children"))childrenReordered++;
            if(reordered(x,y,"visibleUnderIds"))visibilityReordered++;
            if(x.has("activeForPatient")!=y.has("activeForPatient") || !Objects.equals(x.opt("activeForPatient"),y.opt("activeForPatient")))activeChanges++;
            if(x.has("opensSubicons")!=y.has("opensSubicons") || !Objects.equals(x.opt("opensSubicons"),y.opt("opensSubicons")))submenuChanges++;
            Set<String> names=new HashSet<>(x.keySet());names.addAll(y.keySet());
            Set<String> groups=new HashSet<>();
            for(String k:names){
                if(new JSONObject().put("v",x.opt(k)).similar(new JSONObject().put("v",y.opt(k))))continue;
                String field=k.toLowerCase(Locale.ROOT);
                groups.add(field.matches(".*(label|translation|caption|title).*")?"labels":
                    field.matches(".*(children|visibleunder|placement|priority|parent|target|action|position|order|hidden|page|activeforpatient|openssubicons).*")?"navigation":
                    field.matches(".*(speech|audio|speak|voice).*")?"speech":
                    field.matches(".*(image|photo|icon).*")?"images":"other");
            }
            for(String category:groups)categories.merge(category,1,Integer::sum);
        }
        System.out.printf("reorderedChildren=%d reorderedVisibility=%d changedActiveFlags=%d changedSubmenuFlags=%d%n",
            childrenReordered,visibilityReordered,activeChanges,submenuChanges);
        System.out.printf("first=%d second=%d onlyFirst=%d onlySecond=%d identical=%d changed=%d groups=%s%n",
            a.size(),b.size(),a.size()-common,b.size()-common,common-changed,changed,categories);
    }
    public static void main(String[] args) {
        try{
            check(args.length==2 && !java.nio.file.Files.isSameFile(java.nio.file.Path.of(args[0]),java.nio.file.Path.of(args[1])));
            Inventory left=load(args[0]),right=load(args[1]);
            check(System.in.read()==-1);compare(left,right);
        }catch(Exception e){System.err.println("Comparison blocked: "+e.getClass().getSimpleName()+" at "+
            Arrays.stream(e.getStackTrace()).filter(x->x.getClassName().equals(CompareProfileArchives.class.getName()))
                .mapToInt(StackTraceElement::getLineNumber).findFirst().orElse(0));System.exit(1);}
    }
}
