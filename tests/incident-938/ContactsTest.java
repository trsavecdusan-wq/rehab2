import com.rehab2.calls.CallContactStore;
import org.json.*;

public class ContactsTest {
    private static int checks;
    static void check(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
    static JSONObject contact(String id)throws Exception{return new JSONObject().put("iconId",id).put("name","Synthetic / Тест").put("outgoing",false).put("incoming",false);}
    public static void main(String[] args)throws Exception {
        CallContactStore s=CallContactStore.INSTANCE;
        check(s.decode("[]").getRejected()==0,"Empty collection");
        for(String bad:new String[]{"", "broken", "{}", "null", "[null]", "[1]", "[{}]"})check(s.decode(bad).getDamaged(),"Invalid JSON/data accepted");
        for(String phone:new String[]{"", "+386 (31) 123-456", "00380 50 123 4567", "123"})check(s.validPhone(phone),"Valid phone refused");
        for(String phone:new String[]{"+", "12", "1234567890123456", "123;456", "abc", "123\n456"})check(!s.validPhone(phone),"Bad phone accepted");
        JSONObject a=contact("first"),b=contact("second");
        check(s.decode(new JSONArray().put(a).put(b).toString()).getContacts().size()==2,"Two contacts");
        check(s.decode(new JSONArray().put(a).put(a).put(b).toString()).getContacts().size()==1,"Duplicate identity must exclude both");
        check(!s.decode(new JSONArray().put(b).toString()).getContacts().get(0).getIncoming(),"Default permission");
        for(String field:new String[]{"iconId","name","phone","email","language","group"}){
            JSONObject v=contact("bad").put(field,17);
            CallContactStore.ReadResult r=s.decode(new JSONArray().put(v).put(b).toString());
            check(r.getRejected()==1&&r.getContacts().size()==1,"Typed string corruption: "+field);
        }
        for(String field:new String[]{"incoming","outgoing","showSymbols"}){
            JSONObject v=contact("bad").put(field,"true");
            check(s.decode(new JSONArray().put(v).toString()).getContacts().isEmpty(),"String permission coerced");
        }
        check(s.decode(new JSONArray().put(contact("bad/id")).toString()).getDamaged(),"Path identity");
        check(s.decode(new JSONArray().put(contact("bad").put("phone","invalid")).toString()).getDamaged(),"Invalid stored phone");
        check(s.decode(new JSONArray().put(contact("bad").put("name","")).toString()).getDamaged(),"Empty name");
        System.out.println("PASS "+checks+" contact decoding/permission checks");
    }
}
