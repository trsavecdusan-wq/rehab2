package com.novarehab.ui850;
import android.content.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;

/** Synthetic endpoint/token only. No HTTP, real configuration, user key or patient access. */
public final class BackendCredentialsAndroidTest {
    static int checks;
    static void check(boolean b)throws Exception{checks++;if(!b)throw new IOException("Backend credential check "+checks);}
    static Context sandbox(Context owner,final File root){return new ContextWrapper(owner){@Override public File getNoBackupFilesDir(){return root;}};}
    static void reject(Method method,Object receiver,Object... args)throws Exception {
        try{method.invoke(receiver,args);}catch(InvocationTargetException expected){checks++;return;}throw new IOException("Expected credential refusal");
    }
    public static String run(Context owner,ClassLoader loader,File root)throws Exception {
        checks=0;check(root.mkdirs());Context c=sandbox(owner,root);
        Class<?> type=loader.loadClass("com.rehab2.aac.LiveBackend");Object api=type.getField("INSTANCE").get(null);
        Method save=type.getMethod("save",Context.class,String.class,String.class),url=type.getMethod("url",Context.class),token=type.getMethod("deviceToken",Context.class);
        Method configuration=type.getDeclaredMethod("configuration",Context.class);configuration.setAccessible(true);
        String first="synthetic-test-token-AAAAAAAAAAAAAAAA",second="synthetic-test-token-BBBBBBBBBBBBBBBB";
        save.invoke(api,c,"https://example.invalid",first);
        check(token.invoke(api,c).equals(first));check(url.invoke(api,c).equals("https://example.invalid"));
        JSONObject legacy=(JSONObject)configuration.invoke(api,c);
        File protectedFile=new File(root,"security/live-backend-v1.bin");check(protectedFile.isFile());
        byte[] before=S0AndroidTest.read(protectedFile);String bytes=new String(before,"ISO-8859-1");
        check(!bytes.contains(first)&&!bytes.contains("example.invalid"));check(!new File(root,"live-backend.json").exists());
        for(String invalid:Arrays.asList("http://example.invalid","https://user:password@example.invalid","https://example.invalid?value=1","https://example.invalid/a"))
            reject(save,api,c,invalid,second);
        check(Arrays.equals(before,S0AndroidTest.read(protectedFile)));
        save.invoke(api,c,"https://second.invalid",second);check(token.invoke(api,c).equals(second));check(url.invoke(api,c).equals("https://second.invalid"));
        File previous=new File(protectedFile.getPath()+".rehab-previous");check(Arrays.equals(before,S0AndroidTest.read(previous)));
        Method request=null;for(Method m:type.getDeclaredMethods())if(m.getName().equals("request")&&m.getParameterTypes().length==7)request=m;
        check(request!=null);
        // A session obtained at the old origin must never be sent to a replacement
        // endpoint. All refusals occur before constructing/executing a network call.
        for(Object[] attempt:new Object[][]{
            {c,"/v1/sessions/synthetic/audio",new JSONObject(),first,false,null,"https://example.invalid"},
            {c,"/v1/sessions/synthetic",null,first,false,null,"https://example.invalid"},
            {c,"/v1/sessions/synthetic/audio",new JSONObject(),first,false,null,null},
            {c,"/v1/sessions",new JSONObject(),null,false,null,"https://example.invalid"}
        }) {
            try{request.invoke(api,attempt);throw new IOException("Session origin accepted");}
            catch(InvocationTargetException refusal){check("BACKEND_SESSION_ORIGIN".equals(refusal.getCause().getMessage()));}
        }
        check(token.invoke(api,c).equals(second));check(url.invoke(api,c).equals("https://second.invalid"));
        File migration=new File(root,"migration");check(migration.mkdir());Context old=sandbox(owner,migration);
        S0AndroidTest.write(new File(migration,"live-backend.json"),legacy.toString());
        check(token.invoke(api,old).equals(first));check(url.invoke(api,old).equals("https://example.invalid"));
        check(!new File(migration,"live-backend.json").exists());check(new File(migration,"security/live-backend-v1.bin").isFile());
        // Old paired phones must still work when the authentic 868 reader is restored.
        final File peerDir=new File(root,"paired");check(peerDir.mkdir());
        final SharedPreferences role=owner.getSharedPreferences("synthetic_contact_868",Context.MODE_PRIVATE);
        check(role.edit().putBoolean("peer",true).commit());
        Context contact=new ContextWrapper(owner){
            @Override public File getNoBackupFilesDir(){return peerDir;}
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return name.equals("call_role")?role:super.getSharedPreferences(name,mode);
            }
        };
        File source=new File(peerDir,"live-backend.json");
        S0AndroidTest.write(source,legacy.toString());byte[] original=S0AndroidTest.read(source);
        for(int i=0;i<2;i++){
            check(token.invoke(api,contact).equals(first));check(url.invoke(api,contact).equals("https://example.invalid"));
            check(Arrays.equals(original,S0AndroidTest.read(source)));
            check(new File(peerDir,"security/live-backend-v1.bin").isFile());
        }
        S0AndroidTest.write(source,"{}");reject(token,api,contact);
        check(new String(S0AndroidTest.read(source),"UTF-8").equals("{}"));
        S0AndroidTest.write(protectedFile,"damaged synthetic encrypted configuration");byte[] damaged=S0AndroidTest.read(protectedFile);
        reject(token,api,c);reject(save,api,c,"https://example.invalid",first);
        check(Arrays.equals(damaged,S0AndroidTest.read(protectedFile)));check(Arrays.equals(before,S0AndroidTest.read(previous)));
        return "PASS "+checks+" isolated encrypted endpoint/token migration, previous generation and refusal checks; no network request";
    }
}
