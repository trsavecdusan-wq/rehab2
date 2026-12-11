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
    public static void main(String[] args)throws Exception {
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
