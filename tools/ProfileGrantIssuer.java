import com.rehab2.security.ProfileKeyEnvelope;
import com.rehab2.data.ReviewedCatalog;
import com.rehab2.data.ReviewManifest;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import javax.crypto.Cipher;
import org.json.*;

/** Offline only. Input is an independently authorized, NEW epoch manifest and
 * the approved tablets' public requests. The server receives only output group.json. */
public final class ProfileGrantIssuer {
    private static void check(boolean ok){if(!ok)throw new IllegalArgumentException("Invalid or unreviewed issuance");}
    private static void fields(JSONObject v,String... allowed){
        check(new HashSet<>(Arrays.asList(allowed)).containsAll(v.keySet()));
    }
    private static long number(JSONObject v,String k){
        Object raw=v.get(k);
        check(raw instanceof Long || raw instanceof Integer);
        long value=((Number)raw).longValue();
        check(value>=0 && value<=9007199254740991L);
        return value;
    }
    static String id(String v){check(v.matches("[a-zA-Z0-9][a-zA-Z0-9_-]{0,79}"));return v;}
    static String digest(String v){check(v.matches("[a-f0-9]{64}"));return v;}
    static byte[] read(Path path)throws Exception{
        check(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&Files.size(path)<=65536);
        return Files.readAllBytes(path);
    }
    static JSONObject parse(byte[] packet){return new JSONObject(new String(packet,StandardCharsets.UTF_8));}
    private interface ParcelWriter{void prepare(byte[] secret)throws Exception;}
    static Map<String,byte[]> issue(JSONObject input,Map<String,byte[]> requests,long now)throws Exception{
        return issue(input,requests,now,null);
    }
    private static Map<String,byte[]> issue(JSONObject input,Map<String,byte[]> requests,long now,ParcelWriter parcel)throws Exception{
        JSONObject g=new JSONObject(input.toString()),review=g.getJSONObject("review");
        // Only the transport contract may leave the offline review. Suppress
        // accidental annotations or unrelated configuration in operator input.
        fields(g,"id","epoch","retiredThrough","members","review");
        fields(review,"catalog","confirmed","epoch","approvals","inventories","exchangeVersion","publisher","tvBookmarks","musicBookmarks","contactDirectory","profilePreferences","reportSchedule","proposalText","patientLanguages","reportLanguages","learningPlan","lessonResets");
        String shared=id(g.getString("id")),catalog=digest(review.getString("catalog"));
        long epoch=number(g,"epoch"), exchange=number(review,"exchangeVersion");
        String[] flags={"tvBookmarks","musicBookmarks","contactDirectory","profilePreferences","reportSchedule","proposalText","patientLanguages","reportLanguages","learningPlan","lessonResets"};
        int mask=exchange>=3?(int)exchange-3:0;
        for(int i=0;i<flags.length;i++){
            if((mask & (1<<i))!=0)check(Boolean.TRUE.equals(review.get(flags[i])));
            else check(!review.has(flags[i]));
        }
        check(epoch>=1 && epoch<=9007199254740991L && epoch==number(review,"epoch") &&
            Boolean.TRUE.equals(review.get("confirmed")) && (exchange>=2 && exchange<=1026) &&
            (epoch==1 ? (!g.has("retiredThrough") || number(g,"retiredThrough")==0) : number(g,"retiredThrough")==epoch-1));
        JSONArray members=g.getJSONArray("members");
        check(members.length()>=2 && requests.size()==members.length());
        check(requests.keySet().equals(review.getJSONObject("approvals").keySet()) &&
              requests.keySet().equals(review.getJSONObject("inventories").keySet()));
        if(review.has("publisher"))check(requests.containsKey(digest(review.getString("publisher"))));
        Map<String,byte[]> output=new LinkedHashMap<>();
        Set<String> keys=new HashSet<>();
        byte[] secret=new byte[32];new SecureRandom().nextBytes(secret);
        try{
            for(int i=0;i<members.length();i++){
                JSONObject m=members.getJSONObject(i);
                fields(m,"owner","profile","role");
                String device=digest(m.getString("owner")),local=id(m.getString("profile"));
                check("tablet".equals(m.getString("role")) && !output.containsKey(device));
                JSONObject a=review.getJSONObject("approvals").getJSONObject(device);
                fields(a,"inventory","profile","catalog","epoch","start","end","request");
                String inventory=digest(review.getJSONObject("inventories").getString(device));
                byte[] request=requests.get(device);
                check(request!=null && request.length<=8192 && a.getString("request").equals(ProfileKeyEnvelope.digest(request)));
                JSONObject r=parse(request);
                fields(r,"version","profile","device","permission","shared","previous","publicKey","maxExchange");
                if(exchange>=3 || r.has("maxExchange")){
                    long supported=number(r,"maxExchange");
                    check(supported==Math.max(3,exchange));
                }
                check(!a.has("enrollment") && a.getString("profile").equals(local) && number(a,"epoch")==epoch &&
                    a.getString("catalog").equals(catalog) && a.getString("inventory").equals(inventory) &&
                    number(a,"start")>=0 && number(a,"start")<=now && now<number(a,"end") &&
                    number(r,"version")==1 && r.getString("device").equals(device) && r.getString("profile").equals(local) &&
                    number(r,"permission")>0 && ((number(r,"previous")==0 && r.getString("shared").isEmpty()) ||
                    (epoch>1 && number(r,"previous")==epoch-1 && shared.equals(r.getString("shared")))));
                byte[] spki=Base64.getDecoder().decode(r.getString("publicKey"));
                RSAPublicKey pub=(RSAPublicKey)KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(spki));
                String fingerprint=ProfileKeyEnvelope.digest(pub.getEncoded());
                check(pub.getModulus().bitLength()==3072 && pub.getPublicExponent().intValueExact()==65537 && keys.add(fingerprint));
                byte[] sealed=ProfileKeyEnvelope.cipher(pub,Cipher.ENCRYPT_MODE).doFinal(secret);
                JSONObject file=new JSONObject().put("version",1).put("profile",local).put("device",device)
                    .put("shared",shared).put("epoch",epoch).put("permission",number(r,"permission"))
                    .put("inventory",inventory).put("catalog",catalog).put("recipient",fingerprint)
                    .put("start",number(a,"start")).put("end",number(a,"end"))
                    .put("sealed",Base64.getEncoder().encodeToString(sealed));
                if(exchange>=3)file.put("exchangeVersion",exchange);
                for(String flag:flags)if(review.has(flag))file.put(flag,true);
                byte[] encoded=file.toString().getBytes(StandardCharsets.UTF_8);
                a.put("enrollment",ProfileKeyEnvelope.digest(encoded));
                a.remove("request");
                output.put(device,encoded);
            }
            if(review.has("publisher") && parcel!=null)parcel.prepare(secret);
            output.put("group",g.toString().getBytes(StandardCharsets.UTF_8));
            return output;
        }finally{Arrays.fill(secret,(byte)0);}
    }
    // Bind offline approvals to the exact reviewed bytes. A second check after
    // envelope generation catches files changed while the requests were processed.
    static void reviewed(JSONObject group,Path directory)throws Exception{
        check(Files.isDirectory(directory,LinkOption.NOFOLLOW_LINKS));
        JSONObject review=group.getJSONObject("review");
        JSONObject inventories=review.getJSONObject("inventories");
        check(inventories.length()>=2);
        List<Path> distinct=new ArrayList<>();
        Path catalog=directory.resolve("catalog.json");
        verifyFile(catalog,review.getString("catalog"),180*1024,distinct);
        // Recreate the Android index from the independently reviewed resources.
        // Never follow a path supplied in a layout, enumerate user files or choose a publisher.
        Path assets=directory.resolve("assets");
        check(Files.isDirectory(assets,LinkOption.NOFOLLOW_LINKS));
        byte[] manifest;
        try(var stream=Files.newInputStream(catalog,LinkOption.NOFOLLOW_LINKS)){
            manifest=stream.readNBytes(180*1024+1);
        }
        check(manifest.length<=180*1024 && ReviewedCatalog.digest(manifest).equals(review.getString("catalog")));
        JSONArray entries=parse(manifest).getJSONArray("items");
        Map<String,String> selected=new HashMap<>();
        check(entries.length()>0 && entries.length()<=1600);
        for(int i=0;i<entries.length();i++){
            JSONArray row=entries.getJSONArray(i);
            check(selected.put(row.getString(0),row.getString(1))==null);
        }
        // prepare validates opaque IDs and sizes before opening a resource.
        byte[] rebuilt=ReviewedCatalog.prepare(selected,key->{
            Path file=assets.resolve(key);
            check(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS));
            return Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS);
        },ReviewManifest::verify,(kind,head,length)->check(ReviewManifest.matches(kind,head,length)));
        check(MessageDigest.isEqual(manifest,rebuilt));
        for(String owner:inventories.keySet()){
            Path inventory=directory.resolve(digest(owner)+".inventory");
            String expected=digest(inventories.getString(owner));
            verifyFile(inventory,expected,64*1024*1024,distinct);
            verifyInventory(inventory,expected);
        }
    }
    // Same sha256sum format as compare_profile_inventory.py. The hash and
    // parsed rows come from the same stream. Never resolve, log or return a path.
    static void verifyInventory(Path inventory,String expected)throws Exception{
        var hasher=MessageDigest.getInstance("SHA-256");
        Set<String> names=new HashSet<>();
        boolean tree=false;
        try(var raw=Files.newInputStream(inventory,LinkOption.NOFOLLOW_LINKS);
            var input=new java.io.BufferedReader(new java.io.InputStreamReader(
                 new DigestInputStream(raw,hasher),StandardCharsets.UTF_8.newDecoder()))){
            var row=new StringBuilder();
            long total=0;
            while(true){
                int c=input.read();
                if(c!='\n' && c!=-1){
                    check(++total<=64L*1024*1024 && row.length()<8192);
                    row.append((char)c);continue;
                }
                if(c==-1 && row.length()==0)break;
                if(row.length()>0 && row.charAt(row.length()-1)=='\r')row.setLength(row.length()-1);
                if(names.isEmpty() && row.length()>0 && row.charAt(0)=='\ufeff')row.deleteCharAt(0);
                check(row.length()>66 && row.substring(0,64).matches("[a-fA-F0-9]{64}") &&
                    row.charAt(64)==' ' && " *".indexOf(row.charAt(65))>=0);
                String name=row.substring(66);
                if(name.startsWith("./"))name=name.substring(2);
                check(!name.contains("\\") && !name.contains(":") && name.chars().noneMatch(Character::isISOControl));
                for(String part:name.split("/",-1))check(!part.isEmpty()&&!part.equals(".")&&!part.equals(".."));
                String key=java.text.Normalizer.normalize(name,java.text.Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
                check(names.add(key) && names.size()<=250000);
                if(key.equals("novarehab/data/aac_items.json"))tree=true;
                row.setLength(0);
                if(c==-1)break;
            }
        }catch(java.nio.charset.CharacterCodingException bad){throw new IllegalArgumentException("Invalid inventory encoding");}
        check(tree && HexFormat.of().formatHex(hasher.digest()).equals(expected));
    }
    private static void verifyFile(Path p,String expected,int limit,List<Path> distinct)throws Exception{
        check(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS));
        for(Path previous:distinct) check(!Files.isSameFile(p,previous));
        distinct.add(p);
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        byte[] buffer=new byte[32768];
        int total=0;
        try(var stream=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){
            for(int n;(n=stream.read(buffer))!=-1;){
                check(n>0 && (total+=n)<=limit);
                sha.update(buffer,0,n);
            }
            check(total>0 && HexFormat.of().formatHex(sha.digest()).equals(digest(expected)));
        }finally{Arrays.fill(buffer,(byte)0);}
    }
    public static void main(String[] args)throws Exception{
        check(args.length==3);
        JSONObject g=parse(read(Path.of(args[0])));
        Path directory=Path.of(args[1]),out=Path.of(args[2]);
        Map<String,byte[]> requests=new LinkedHashMap<>();
        for(Object entry:g.getJSONArray("members")){
            String device=digest(((JSONObject)entry).getString("owner"));
            requests.put(device,read(directory.resolve(device+".json")));
        }
        Path evidence=directory.resolve("reviewed");
        reviewed(g,evidence);
        boolean parcel=g.getJSONObject("review").has("publisher");
        Path pendingParcel=out.resolve(".catalog.pending");
        var files=issue(g,requests,System.currentTimeMillis(),secret->{
            Files.createDirectory(out);
            String hash=g.getJSONObject("review").getString("catalog");
            var bundle=new com.rehab2.data.CatalogParcel(g.getString("id"),number(g,"epoch"),hash);
            try(var in=Files.newInputStream(evidence.resolve("catalog.json"),LinkOption.NOFOLLOW_LINKS);
                var stream=Files.newOutputStream(pendingParcel,StandardOpenOption.CREATE_NEW,StandardOpenOption.SYNC)){
                byte[] manifest=in.readNBytes(180*1024+1);
                try{
                    bundle.pack(manifest,key->Files.newInputStream(evidence.resolve("assets").resolve(key),
                        LinkOption.NOFOLLOW_LINKS),new javax.crypto.spec.SecretKeySpec(secret,"AES"),stream);
                }finally{Arrays.fill(manifest,(byte)0);}
            }
        });
        long now=System.currentTimeMillis();
        for(String device:requests.keySet()){
            JSONObject a=g.getJSONObject("review").getJSONObject("approvals").getJSONObject(device);
            check(number(a,"start")<=now && now<number(a,"end"));
        }
        if(!parcel)Files.createDirectory(out);
        // Publish the server manifest only after every recipient file is durable.
        for(var e:files.entrySet())if(!"group".equals(e.getKey()))
            writeNew(out.resolve(e.getKey()+".json"),e.getValue());
        reviewed(g,evidence);
        if(parcel){
            Files.createLink(out.resolve("catalog.nrc"),pendingParcel);
            Files.delete(pendingParcel);
        }
        for(String device:requests.keySet()){
            JSONObject a=g.getJSONObject("review").getJSONObject("approvals").getJSONObject(device);
            check(System.currentTimeMillis()<number(a,"end"));
        }
        Path pending=out.resolve(".group.pending");
        writeNew(pending,files.get("group"));
        Files.createLink(out.resolve("group.json"),pending);
        Files.delete(pending);
    }
    private static void writeNew(Path destination,byte[] data)throws Exception{
        try(var channel=java.nio.channels.FileChannel.open(destination,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
            var bytes=java.nio.ByteBuffer.wrap(data);
            while(bytes.hasRemaining())channel.write(bytes);
            channel.force(true);
        }
    }
}
