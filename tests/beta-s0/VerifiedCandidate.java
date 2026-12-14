package com.novarehab.ui850;

import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import java.io.*;
import java.security.*;
import java.util.*;

/** Test-only: run candidate storage code in the inspector UID without replacing REHAB.
 * Requires exact caller-supplied SHA-256 AND the currently installed REHAB signing certificate.
 * This is not an app installer, PIN bypass, or production entry point. */
public final class VerifiedCandidate {
    private static Set<String> signers(PackageInfo info)throws Exception {
        android.content.pm.Signature[] signatures=Build.VERSION.SDK_INT>=28&&info.signingInfo!=null?info.signingInfo.getApkContentsSigners():info.signatures;
        if(signatures==null||signatures.length==0)throw new IOException("NO_SIGNER");
        Set<String> values=new HashSet<>();for(android.content.pm.Signature s:signatures)values.add(hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));return values;
    }
    private static String hex(byte[] value){StringBuilder s=new StringBuilder();for(byte b:value)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    public static ClassLoader load(Context context,String expected,File stage)throws Exception {
        File parent=context.getExternalFilesDir(null),source=new File(parent,"s0-candidate.apk");
        if(!source.isFile()||source.length()<=0||source.length()>512L*1024*1024||!source.getCanonicalFile().getParentFile().equals(parent.getCanonicalFile()))throw new IOException("CANDIDATE_PATH");
        return loadVerified(context,expected,stage,source);
    }
    /** After a signed emulator upgrade, test the exact installed APK. No second
     * root-owned external-storage transfer or relaxed file permissions are needed. */
    public static ClassLoader loadInstalled(Context context,String expected,File stage)throws Exception {
        File source=new File(context.getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir);
        if(!source.isFile()||source.length()<=0||source.length()>512L*1024*1024)throw new IOException("INSTALLED_CANDIDATE_PATH");
        return loadVerified(context,expected,stage,source);
    }
    private static ClassLoader loadVerified(Context context,String expected,File stage,File source)throws Exception {
        if(expected==null||!expected.matches("[a-f0-9]{64}"))throw new IOException("EXPECTED_CANDIDATE_HASH");
        File copy=new File(stage,"verified-candidate.apk");if(!copy.createNewFile())throw new IOException("CANDIDATE_STAGE_EXISTS");
        MessageDigest sha=MessageDigest.getInstance("SHA-256");long size=0;
        try(InputStream input=new FileInputStream(source);FileOutputStream output=new FileOutputStream(copy)) {
            byte[] bytes=new byte[65536];int n;while((n=input.read(bytes))!=-1){size+=n;if(size>512L*1024*1024)throw new IOException("CANDIDATE_SIZE");sha.update(bytes,0,n);output.write(bytes,0,n);}output.getFD().sync();
        }
        if(!hex(sha.digest()).equals(expected)||size!=source.length())throw new IOException("CANDIDATE_HASH");
        int flags=PackageManager.GET_SIGNATURES|(Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:0);
        PackageManager manager=context.getPackageManager();PackageInfo candidate=manager.getPackageArchiveInfo(copy.getPath(),flags),installed=manager.getPackageInfo("com.rehab2",flags);
        if(candidate==null||!candidate.packageName.equals("com.rehab2")||!signers(candidate).equals(signers(installed)))throw new IOException("CANDIDATE_SIGNATURE");
        if(!copy.setReadOnly())throw new IOException("CANDIDATE_READ_ONLY");
        return new dalvik.system.PathClassLoader(copy.getPath(),S0AndroidTest.class.getClassLoader());
    }
}
