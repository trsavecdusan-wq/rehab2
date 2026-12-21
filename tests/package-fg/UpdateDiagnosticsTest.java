import com.rehab2.update.GitHubUpdateClient;
import com.rehab2.update.GitHubUpdateClient.CheckFailure;
import com.rehab2.update.GitHubUpdateClient.UpdateCheckException;
import com.rehab2.settings.L10n;
import org.json.JSONArray;
import org.json.JSONObject;
import java.lang.reflect.*;

/** No network, installation or signed artifacts: real selection code with synthetic releases. */
public final class UpdateDiagnosticsTest {
    private static int checks;
    private static void check(boolean yes,String message){checks++;if(!yes)throw new AssertionError(message);}
    private static Object invoke(Object o,String name,Class<?>[] types,Object... args)throws Exception {
        Method m=o.getClass().getDeclaredMethod(name,types);m.setAccessible(true);
        try{return m.invoke(o,args);}catch(InvocationTargetException e){throw (Exception)e.getCause();}
    }
    private static JSONObject release(String tag,String code,boolean draft,boolean prerelease,boolean apk) {
        return new JSONObject().put("tag_name",tag).put("body",code==null?"Original ČŠŽ Ґґ":"VERSION_CODE = "+code)
            .put("draft",draft).put("prerelease",prerelease).put("assets",new JSONArray().put(new JSONObject()
            .put("name",apk?"rehab-release.apk":"report.txt").put("browser_download_url","https://example.invalid/synthetic.apk")));
    }
    private static void privateOffer() throws Exception {
        String source="a".repeat(64);
        JSONObject good=new JSONObject().put("from",11288).put("original",source)
            .put("to",11290).put("version","1.2.1102").put("receipt","b".repeat(64))
            .put("size",188000000).put("sha256","c".repeat(64));
        var parsed=com.rehab2.update.PrivateOffer.Companion.parse(good,11288L,source);
        check(!parsed.getExpected().getRollback() && parsed.getExpected().getVersionCode()==11290L,"private offer");
        Object[][] cases={{"from",11056},{"to",11291},{"to",11288},{"version","1.2.1100"},
            {"original","f".repeat(64)},{"receipt","bad"},{"size",536870913L},{"sha256",source},
            {"size",3.1},{"url","https://invalid.example/recovery-only.apk"}};
        for(Object[] test:cases){
            JSONObject changed=new JSONObject(good.toString()).put((String)test[0],test[1]);
            try {com.rehab2.update.PrivateOffer.Companion.parse(changed,11288L,source);}
            catch(IllegalArgumentException ex){continue;}
            throw new AssertionError("private offer accepted "+test[0]);
        }
        var roles=com.rehab2.calls.RolePolicy.INSTANCE;
        var patient=com.rehab2.calls.RolePolicy.Role.PATIENT;
        var contact=com.rehab2.calls.RolePolicy.Role.CONTACT;
        var setup=com.rehab2.calls.RolePolicy.Role.CONTACT_SETUP;
        check(roles.resolve(false,null,true,false)==com.rehab2.calls.RolePolicy.Role.CHOOSE,"clean install");
        check(roles.resolve(false,null,false,false)==patient,"existing tablet");
        check(roles.resolve(false,null,true,true)==patient,"existing data");
        check(roles.resolve(true,null,false,true)==contact,"868 peer preserved");
        check(roles.resolve(false,"contact_setup",false,true)==setup,"pending invitation");
        check(!roles.mayPair(patient,false,false) && roles.mayPair(patient,false,true),"admin only");
        check(!roles.mayPair(patient,true,true) && !roles.mayPair(contact,false,true),"bound identities locked");
        check(roles.mayPair(setup,false,false),"fresh contact");
        JSONObject undo=new JSONObject(good.toString()).put("from",11290).put("to",11291)
            .put("version","1.2.868").put("recoveryFrom",11056);
        check(com.rehab2.update.PrivateOffer.Companion.parse(undo,11290L,source,true).getExpected().getRollback(),"explicit return");
        try {com.rehab2.update.PrivateOffer.Companion.parse(undo,11290L,source,false); throw new AssertionError();}
        catch(IllegalArgumentException accepted){}
        try {com.rehab2.update.PrivateOffer.Companion.parse(undo.put("to",11293),11290L,source,true); throw new AssertionError();}
        catch(IllegalArgumentException accepted){}
        System.out.println("PASS: new and existing roles, protected pairing and separate recovery");
        System.out.println("Private offer: 1 exact match, 10 invalid offers rejected");
    }
    public static void main(String[] args)throws Exception {
        privateOffer();
        LoadLanguagePacks.initialize(java.nio.file.Path.of(args[0]));
        GitHubUpdateClient client=new GitHubUpdateClient();
        JSONArray rows=new JSONArray().put(release("v1.2.900","11088",false,false,true))
            .put(release("v1.2.904","11092",true,false,true)).put(release("v1.2.906","11094",false,true,true))
            .put(release("v1.2.902","11090",false,false,true)).put(release("v1.2.908","11095",false,false,true))
            .put(release("v1.2.999",null,false,false,true)).put(release("rollback-v1.2.910","11097",false,false,true));
        Object selected=invoke(client,"findLatestStableRelease",new Class<?>[]{JSONArray.class},rows);
        JSONObject root=(JSONObject)invoke(selected,"getRelease",new Class<?>[]{});
        check(root.getString("tag_name").equals("v1.2.902"),"OTA selection changed to draft, odd, fallback or rollback");
        check(invoke(selected,"getSkippedMissingVersionCode",new Class<?>[]{}).equals(1),"Missing code handling changed");
        check(invoke(selected,"getSkippedOddVersionCode",new Class<?>[]{}).equals(1),"Odd code handling changed");
        check(invoke(selected,"getSkippedDraftOrPrerelease",new Class<?>[]{}).equals(2),"Draft handling changed");
        JSONObject rollback=(JSONObject)invoke(client,"findLatestRollbackRelease",new Class<?>[]{JSONArray.class},rows);
        check(rollback.getString("tag_name").equals("rollback-v1.2.910"),"Rollback tag selection changed");
        GitHubUpdateClient.ReleaseInfo info=(GitHubUpdateClient.ReleaseInfo)invoke(client,"releaseInfoFromJson",new Class<?>[]{JSONObject.class,int.class},root,rows.length());
        check(info.getVersionCode()==11090L&&info.getVersionCodeSource().equals("release_body"),"Version code changed");
        check(info.getApkUrl().equals("https://example.invalid/synthetic.apk"),"APK selection changed");
        // Synthetic release envelopes only. The Android package manager and
        // actual signing certificates are deliberately outside this JVM suite.
        int previousChecks=checks;
        for(int installed:new int[]{932,1078,1082,1092}){
            String old="1.2."+installed;
            String next="1.2."+(installed+2);
            long code=10188L+installed+2;
            String hash="af".repeat(32);
            var upgrade=release("v"+next,Long.toString(code),false,false,true);
            upgrade.put("body",upgrade.getString("body")+"\nVERSION_NAME = "+next);
            upgrade.getJSONArray("assets").getJSONObject(0).put("digest","sha256:"+hash);
            var recovery=release("rollback-v"+next,Long.toString(code+1),false,true,true);
            recovery.put("body",recovery.getString("body")+"\nVERSION_NAME = "+old+"-rollback");
            recovery.getJSONArray("assets").getJSONObject(0).put("digest","sha256:"+hash);
            var sequence=new JSONArray().put(recovery).put(upgrade);
            Object regular=invoke(client,"findLatestStableRelease",new Class<?>[]{JSONArray.class},sequence);
            check(invoke(regular,"getRelease",new Class<?>[]{})==upgrade,"Recovery leaked into normal updates");
            var parsed=((GitHubUpdateClient.ReleaseInfo)invoke(client,"releaseInfoFromJson",new Class<?>[]{JSONObject.class,int.class},upgrade,2)).getExpectedApk();
            check(parsed!=null&&!parsed.getRollback()&&parsed.getVersionName().equals(next)&&parsed.getVersionCode()==code&&parsed.getSha256().equals(hash),"Wrong stable identity");
            var back=((GitHubUpdateClient.ReleaseInfo)invoke(client,"releaseInfoFromJson",new Class<?>[]{JSONObject.class,int.class},recovery,2)).getExpectedApk();
            check(back!=null&&back.getRollback()&&back.getVersionName().equals(old+"-rollback")&&back.getVersionCode()==code+1&&back.getSha256().equals(hash),"Wrong rollback identity");
            for(String invalid:new String[]{"","sha256:xyz","sha256:"+hash+"0"}){
                upgrade.getJSONArray("assets").getJSONObject(0).put("digest",invalid);
                check(((GitHubUpdateClient.ReleaseInfo)invoke(client,"releaseInfoFromJson",new Class<?>[]{JSONObject.class,int.class},upgrade,2)).getExpectedApk()==null,"Invalid digest usable");
            }
            upgrade.getJSONArray("assets").getJSONObject(0).put("digest","sha256:"+hash);
            upgrade.put("tag_name","v"+old);
            check(((GitHubUpdateClient.ReleaseInfo)invoke(client,"releaseInfoFromJson",new Class<?>[]{JSONObject.class,int.class},upgrade,2)).getExpectedApk()==null,"Mismatched tag accepted");
        }
        System.out.println("Synthetic OTA metadata checks: "+(checks-previousChecks));
        String sl=info.diagnosticText("sl"),uk=info.diagnosticText("uk");
        check(sl.contains("Pregledane izdaje")&&sl.contains("v1.2.902")&&sl.contains("11090"),"SL diagnostic lost fields");
        check(uk.contains("Перевірено випусків")&&uk.contains("11090")&&!uk.contains("Pregledane izdaje"),"UK diagnostic mixed languages");
        check(!sl.contains("Original")&&!uk.contains("Original"),"Release body incorrectly copied to diagnostics");
        try{invoke(client,"releaseInfoFromJson",new Class<?>[]{JSONObject.class,int.class},release("v1.2.902","11090",false,false,false),1);throw new AssertionError("Missing APK accepted");}
        catch(UpdateCheckException e){check(e.getReason()==CheckFailure.MISSING_APK,"Missing APK was identified by translated text");}
        try{invoke(client,"throwUpdateException",new Class<?>[]{CheckFailure.class,Exception.class},CheckFailure.IO,new java.io.IOException("PRIVATE_RESPONSE_WITH_TOKEN_AND_CONVERSATION"));throw new AssertionError("Expected failure");}
        catch(UpdateCheckException e){for(String lang:new String[]{"sl","uk"})check(!e.diagnosticText(lang).contains("PRIVATE_RESPONSE")&&e.diagnosticText(lang).contains("IOException"),"Sensitive provider error exposed");}
        for(CheckFailure reason:CheckFailure.values())for(String lang:new String[]{"sl","uk"})
            check(!L10n.INSTANCE.text(reason.getMessageKey(),lang,new kotlin.Pair[0]).trim().isEmpty(),"Missing failure translation");
        try{info.diagnosticText("de");throw new AssertionError("Unsupported diagnostic language silently accepted");}
        catch(IllegalArgumentException expected){checks++;}
        System.out.println("PASS: "+checks+" update selection, localized diagnostics and private error checks");
    }
}
