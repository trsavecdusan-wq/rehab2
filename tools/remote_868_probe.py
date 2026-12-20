"""A signed test-only Android instrument for the empty, network-isolated CI guest."""
from pathlib import Path
import subprocess as sp
import zipfile

MANIFEST = """<manifest xmlns:android="http://schemas.android.com/apk/res/android"
 package="org.example.rehearsal">
 <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>
 <application android:testOnly="true"/>
 <instrumentation android:name=".Check" android:targetPackage="com.rehab2"/>
</manifest>"""

JAVA = """
package org.example.rehearsal;
import android.content.Context;
import android.os.Bundle;
import java.io.File;
public final class Check extends android.app.Instrumentation {
  private boolean contact;
  public void onCreate(Bundle args) {
    super.onCreate(args);
    contact=args!=null && "contact".equals(args.getString("role"));
    start();
  }
  public void onStart() {
    Bundle out = new Bundle();
    try {
      Context c=getTargetContext();
      int code=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;
      if (android.os.Build.VERSION.SDK_INT!=34 ||
          !android.os.Build.HARDWARE.startsWith("ranchu"))
          throw new Exception();
      Class<?> cl=c.getClassLoader().loadClass("com.rehab2.aac.LiveBackend");
      Object api=cl.getField("INSTANCE").get(null);
      String url="https://synthetic.invalid";
      String value="synthetic-non-credential-fixture";
      File legacy=new File(c.getNoBackupFilesDir(),"live-backend.json");
      File encrypted=new File(c.getNoBackupFilesDir(),"security/live-backend-v1.bin");
      android.content.SharedPreferences prefs=c.getSharedPreferences("call_role",0);
      boolean old=code==11046 || code==11056;
      if (old && !legacy.exists() && !encrypted.exists() && !prefs.contains("testMarker")) {
        cl.getMethod("save",Context.class,String.class,String.class).invoke(api,c,url,value);
        if (contact && (code!=11056 ||
            !prefs.edit().putBoolean("peer",true).putString("patient_name","Fixture A").commit() ||
            !c.getSharedPreferences("call_transcription",0).edit().putBoolean("peer",false)
                .putBoolean("peer_notice_v1",true).commit())) throw new Exception();
        if (!prefs.edit().putString("testMarker","fixture").putString("language","uk").commit())
          throw new Exception();
      }
      if (contact && (!prefs.getBoolean("peer",false) || !"Fixture A".equals(prefs.getString("patient_name","")) ||
          c.getSharedPreferences("call_transcription",0).getBoolean("peer",true))) throw new Exception();
      if (!"fixture".equals(prefs.getString("testMarker","")) ||
          !"uk".equals(prefs.getString("language","")) ||
          !url.equals(cl.getMethod("url",Context.class).invoke(api,c)) ||
          !value.equals(cl.getMethod("deviceToken",Context.class).invoke(api,c)) ||
          legacy.exists()!=old || encrypted.exists()==old)
        throw new Exception();
      out.putString("result","verified"+code);
      finish(-1,out);
    } catch (Throwable ignored) { out.putString("result","blocked"); finish(0,out); }
  }
}
"""


def build(work, sdk, ks, env, target):
    jar = sdk.parents[1]/"platforms/android-34/android.jar"
    def run(*cmd):
        sp.run(cmd,env=env,cwd=work,check=True)
    (work/"AndroidManifest.xml").write_text(MANIFEST)
    (work/"Check.java").write_text(JAVA)
    run("javac","--release","8","-cp",jar,"Check.java")
    run(sdk/"d8","--min-api","26","--lib",jar,"Check.class")
    run(sdk/"aapt","package","-M","AndroidManifest.xml","-I",jar,"-F","probe.apk")
    with zipfile.ZipFile(work/"probe.apk","a") as z:
        z.write(work/"classes.dex","classes.dex")
    run(sdk/"zipalign","4","probe.apk","aligned.apk")
    run(sdk/"apksigner","sign","--ks",ks,"--ks-key-alias","fixture",
        "--ks-pass","env:ANDROID_KEYSTORE_PASSWORD","--key-pass","env:ANDROID_KEY_PASSWORD",
        "--out",target,"aligned.apk")
    run(sdk/"apksigner","verify",target)
