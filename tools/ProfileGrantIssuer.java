import com.rehab2.security.ProfileKeyEnvelope;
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
    static String id(String v){check(v.matches("[a-zA-Z0-9][a-zA-Z0-9_-]{0,79}"));return v;}
    static String digest(String v){check(v.matches("[a-f0-9]{64}"));return v;}
    static byte[] read(Path path)throws Exception{
        check(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&Files.size(path)<=65536);
        return Files.readAllBytes(path);
    }
    static JSONObject parse(byte[] packet){return new JSONObject(new String(packet,StandardCharsets.UTF_8));}
    static Map<String,byte[]> issue(JSONObject input,Map<String,byte[]> requests,long now)throws Exception{
        JSONObject g=new JSONObject(input.toString()),review=g.getJSONObject("review");
        String shared=id(g.getString("id")),catalog=digest(review.getString("catalog"));
        long epoch=g.getLong("epoch");
        check(epoch>=1 && epoch<=9007199254740991L && epoch==review.getLong("epoch") &&
            review.getBoolean("confirmed") && review.getInt("exchangeVersion")==2 &&
            (epoch==1 ? g.optLong("retiredThrough",0)==0 : g.getLong("retiredThrough")==epoch-1));
        JSONArray members=g.getJSONArray("members");
        check(members.length()>=2 && members.length()<=12 && requests.size()==members.length());
        Map<String,byte[]> output=new LinkedHashMap<>();
        Set<String> keys=new HashSet<>();
        byte[] secret=new byte[32];new SecureRandom().nextBytes(secret);
        try{
            for(int i=0;i<members.length();i++){
                JSONObject m=members.getJSONObject(i);
                String device=digest(m.getString("owner")),local=id(m.getString("profile"));
                check("tablet".equals(m.getString("role")) && !output.containsKey(device));
                JSONObject a=review.getJSONObject("approvals").getJSONObject(device);
                String inventory=digest(review.getJSONObject("inventories").getString(device));
                byte[] request=requests.get(device);
                check(request!=null && request.length<=8192 && a.getString("request").equals(ProfileKeyEnvelope.digest(request)));
                JSONObject r=parse(request);
                check(!a.has("enrollment") && a.getString("profile").equals(local) && a.getLong("epoch")==epoch &&
                    a.getString("catalog").equals(catalog) && a.getString("inventory").equals(inventory) &&
                    a.getLong("start")>=0 && a.getLong("start")<=now && now<a.getLong("end") &&
                    r.getInt("version")==1 && r.getString("device").equals(device) && r.getString("profile").equals(local) &&
                    r.getLong("permission")>0 && ((r.getLong("previous")==0 && r.getString("shared").isEmpty()) ||
                    (r.getLong("previous")==epoch-1 && shared.equals(r.getString("shared")))));
                byte[] spki=Base64.getDecoder().decode(r.getString("publicKey"));
                RSAPublicKey pub=(RSAPublicKey)KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(spki));
                String fingerprint=ProfileKeyEnvelope.digest(pub.getEncoded());
                check(pub.getModulus().bitLength()==3072 && pub.getPublicExponent().intValueExact()==65537 && keys.add(fingerprint));
                byte[] sealed=ProfileKeyEnvelope.cipher(pub,Cipher.ENCRYPT_MODE).doFinal(secret);
                JSONObject file=new JSONObject().put("version",1).put("profile",local).put("device",device)
                    .put("shared",shared).put("epoch",epoch).put("permission",r.getLong("permission"))
                    .put("inventory",inventory).put("catalog",catalog).put("recipient",fingerprint)
                    .put("start",a.getLong("start")).put("end",a.getLong("end"))
                    .put("sealed",Base64.getEncoder().encodeToString(sealed));
                byte[] encoded=file.toString().getBytes(StandardCharsets.UTF_8);
                a.put("enrollment",ProfileKeyEnvelope.digest(encoded));
                a.remove("request");
                output.put(device,encoded);
            }
            output.put("group",g.toString().getBytes(StandardCharsets.UTF_8));
            return output;
        }finally{Arrays.fill(secret,(byte)0);}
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
        var files=issue(g,requests,System.currentTimeMillis());
        Files.createDirectory(out);
        for(var e:files.entrySet()) Files.write(out.resolve(e.getKey()+".json"),e.getValue(),StandardOpenOption.CREATE_NEW);
    }
}
