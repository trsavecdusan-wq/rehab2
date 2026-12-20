import com.rehab2.workspace.InvitationFormat;

public final class InvitationFormatTest {
    static int checks;
    static void ok(boolean v){checks++;if(!v)throw new AssertionError(checks);}
    public static void main(String[] args){
        String code="a".repeat(64)+"."+"b".repeat(48);
        String web="https://novarehab-backend.onrender.com/call";
        String app="novarehab://pair?invite="+code;
        for(String url:new String[]{web+"#"+code,web+"?lang=uk#"+code,app})
            ok(code.equals(InvitationFormat.contact(url)));
        for(String url:new String[]{web+"/#"+code,web+"?next=b#"+code,"https://wrong.invalid/call#"+code,
                app+"&invite="+code,app+"\n",app+"#"+code,app+"x",web.replace("https:","http:")+"#"+code})
            ok(InvitationFormat.contact(url)==null);
        String origin="https://test.invalid:8443",token="Q".repeat(43),qr=InvitationFormat.link(origin,token);
        ok(InvitationFormat.device(qr,origin).equals(token));
        ok(InvitationFormat.device(qr,"https://test.invalid")==null);
        for(String url:new String[]{qr+"#",qr+" ",web+"#"+code,app,qr.replace("test","foo@test")})
            ok(InvitationFormat.device(url,origin)==null);
        ok(InvitationFormat.contact(qr)==null);
        System.out.println("PASS "+checks+" invitation format assertions");
    }
}
