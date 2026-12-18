package com.rehab2.ownerprobe;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.UUID;
import java.io.*;

/** Fresh offline emulator only. The first run seeds an encrypted backup.
 * Reinstall the same debug app with -r before running the second stage.
 * Never pass a production password or read any non-fixture data. */
public class OwnerTest extends Instrumentation {
    private String mode;
    public void onCreate(Bundle args) {
        super.onCreate(args);
        mode=args.getString("mode","");
        if(!"1".equals(args.getString("disposable"))||!Build.MODEL.contains("sdk_gphone")||
           (getTargetContext().getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)==0){
            finish(0,new Bundle());return;
        }
        start();
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public void onStart(){
        String phase="guard";
        Bundle report=new Bundle();
        try{
            Context c=getTargetContext();
            check(!((KeyguardManager)c.getSystemService(Context.KEYGUARD_SERVICE)).isDeviceSecure());
            File marker=new File(getContext().getFilesDir(),"synthetic");
            ClassLoader l=c.getClassLoader();
            Class<?> type=l.loadClass("com.rehab2.security.AdminPinStore");
            Object store=type.getConstructor(Context.class).newInstance(c);
            if("seed".equals(mode)){
                phase="fresh";
                check(!marker.exists()&&!new File(c.getNoBackupFilesDir(),"backup-v1").exists());
                String secret=(UUID.randomUUID().toString()+UUID.randomUUID()).replace("-","");
                phase="create-restore-check";
                Class<?> b=l.loadClass("com.rehab2.data.PatientBackups");
                Object r=b.getMethod("create",Context.class,char[].class).invoke(b.getField("INSTANCE").get(null),c,secret.toCharArray());
                File archive=(File)r.getClass().getMethod("getArchive").invoke(r);
                check(archive.length()>0);
                check(type.getMethod("firstArchive").invoke(store)==null);
                try(DataOutputStream out=new DataOutputStream(new FileOutputStream(marker))){
                    out.writeUTF(archive.getName());out.writeUTF(secret);
                }
            }else{
                check("verify".equals(mode)&&marker.isFile());
                String id,secret;
                try(DataInputStream in=new DataInputStream(new FileInputStream(marker))){id=in.readUTF();secret=in.readUTF();}
                phase="original-after-upgrade";
                check(id.equals(type.getMethod("firstArchive").invoke(store)));
                java.lang.reflect.Method prove=type.getMethod("verifyFirstOwner",String.class,char[].class);
                phase="wrong-key";
                check(Boolean.FALSE.equals(prove.invoke(store,id,new StringBuilder(secret).reverse().toString().toCharArray())));
                check(Boolean.FALSE.equals(type.getMethod("initialized").invoke(store)));
                phase="proof";
                check(Boolean.TRUE.equals(prove.invoke(store,id,secret.toCharArray())));
                phase="initial-pin";
                char[] synthetic="79246153".toCharArray();
                type.getMethod("enrollFirst",char[].class).invoke(store,(Object)synthetic);
                check(Boolean.TRUE.equals(type.getMethod("initialized").invoke(store)));
                phase="existing-pin-not-replaceable";
                check(type.getMethod("firstArchive").invoke(store)==null);
                check(Boolean.FALSE.equals(prove.invoke(store,id,secret.toCharArray())));
                for(String role:new String[]{"admin","advanced"}){
                    Object answer=type.getMethod("verify",String.class,char[].class).invoke(store,role,"79246153".toCharArray());
                    check(Boolean.TRUE.equals(answer.getClass().getMethod("getAccepted").invoke(answer)));
                }
                check(!((KeyguardManager)c.getSystemService(Context.KEYGUARD_SERVICE)).isDeviceSecure());
            }
            report.putString("result","PASS_"+mode);
        }catch(Throwable failure){
            while(failure.getCause()!=null)failure=failure.getCause();
            report.putString("result","FAIL_"+phase+"_"+failure.getClass().getSimpleName());
            report.putString("at",failure.getStackTrace()[0].toString());
        }
        finish(Activity.RESULT_OK,report);
    }
}
