package com.rehab2.aac;

import java.io.*;

/** Legacy catalogue references may address only the app-owned icon tree.
 * Private patient overlays have their own UUID-bound resolver and never pass through here.
 * Canonical containment covers Android /sdcard aliases without changing stored paths.
 */
public final class IconPathBoundary {
    public static File resolve(File iconRoot,File candidate) {
        try {
            if(iconRoot==null||candidate==null)return null;
            String path=candidate.getPath().replace('\\','/');
            if(File.separatorChar=='\\'&&path.matches("^[A-Za-z]:/.*"))path=path.substring(3); // host regression tests only
            for(String part:path.split("/",-1)) {
                if(part.equals(".")||part.equals("..")||part.indexOf(':')>=0)return null;
                for(int i=0;i<part.length();i++)if(Character.isISOControl(part.charAt(i)))return null;
            }
            File root=iconRoot.getCanonicalFile(),file=candidate.getCanonicalFile();
            return file.getPath().startsWith(root.getPath()+File.separator)?file:null;
        } catch(IOException|SecurityException invalid){return null;}
    }
}
