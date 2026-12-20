package com.rehab2.aac;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

/** The original installation retains its original paths. Additional owners
 * have independent catalogues. ProfileDocument alone uses the switch journal. */
public final class ProfilePaths {
    private final File shared, personal;
    public ProfilePaths(File external,String id,boolean legacy) throws IOException {
        if(!UUID.fromString(id).toString().equals(id))throw new IOException("Invalid owner");
        shared=new File(external,"NovaRehab");
        personal=legacy?shared:new File(new File(shared,"by-profile"),id);
        if(!legacy&&!personal.getCanonicalFile().equals(new File(shared.getCanonicalFile(),"by-profile/"+id)))
            throw new IOException("Unexpected profile directory");
    }

    public File privatePath(String path) throws IOException {
        if(path.contains("..") || path.contains("\\") || !path.startsWith("NovaRehab/"))throw new IOException("Expected application path");
        File out=new File(personal,path.substring("NovaRehab/".length()));
        if(!out.getCanonicalFile().equals(new File(personal.getCanonicalFile(),path.substring("NovaRehab/".length()))))
            throw new IOException("Unexpected path alias");
        if(!out.getCanonicalPath().startsWith(personal.getCanonicalPath()+File.separator))
            throw new IOException("Outside profile");
        return out;
    }
    public File image(String path){
        File ownerRoot=new File(personal,"icons");
        File globalRoot=new File(shared,"icons");
        File supplied=new File(path);
        String relative=path.startsWith("NovaRehab/icons/")?path.substring("NovaRehab/icons/".length()):path;
        File candidate=supplied.isAbsolute()?supplied:new File(ownerRoot,relative);
        File global=supplied.isAbsolute()?supplied:new File(globalRoot,relative);
        for(String name:new String[]{"system","soca","arasaac"}){
            File dir=new File(globalRoot,name);
            try{
                if(!dir.getCanonicalFile().equals(new File(shared.getCanonicalFile(),"icons/"+name)))continue;
                File known=IconPathBoundary.resolve(dir,global);
                if(known!=null)return known;
            }catch(IOException ignored){return null;}
        }
        try{
            if(!ownerRoot.getCanonicalFile().equals(new File(personal.getCanonicalFile(),"icons")))return null;
        }catch(IOException ignored){return null;}
        return IconPathBoundary.resolve(ownerRoot,candidate);
    }
}
