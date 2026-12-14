package com.novarehab.ui850;

import android.content.*;
import android.graphics.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Real resolver/validator and BitmapFactory; synthetic files in the inspector UID only. */
public final class IconPathsAndroidTest {
    static int checks;
    static void check(boolean b)throws IOException{checks++;if(!b)throw new IOException("Icon validator check "+checks);}
    static void png(File target)throws Exception {
        target.getParentFile().mkdirs();Bitmap bitmap=Bitmap.createBitmap(8,4,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xff4488cc);
        try(FileOutputStream output=new FileOutputStream(target)){check(bitmap.compress(Bitmap.CompressFormat.PNG,100,output));output.getFD().sync();}finally{bitmap.recycle();}
    }
    public static String run(final Context owner,ClassLoader loader,final File root)throws Exception {
        checks=0;check(root.mkdirs());
        Context c=new ContextWrapper(owner){@Override public File getExternalFilesDir(String type){return root;}};
        Class<?> paths=loader.loadClass("com.rehab2.aac.AacStoragePaths"),source=loader.loadClass("com.rehab2.aac.IconSource");
        Object api=paths.getField("INSTANCE").get(null),system=Enum.valueOf((Class)source,"SYSTEM");
        Method resolve=paths.getMethod("resolveIconFile",Context.class,String.class,source);
        File picture=new File(root,"NovaRehab/icons/system/Моя čšž.png");png(picture);byte[] original=S0AndroidTest.read(picture);
        for(String path:Arrays.asList("system/Моя čšž.png","icons/system/Моя čšž.png","NovaRehab/icons/system/Моя čšž.png",picture.getAbsolutePath()))
            check(((File)resolve.invoke(api,c,path,system)).getCanonicalFile().equals(picture.getCanonicalFile()));
        for(String path:Arrays.asList("../data/patient_profile.json","system/../../data/secret.json","/data/system/private.png","NovaRehab/icons/../data/token.json",root+"/not-icons.png"))check(resolve.invoke(api,c,path,system)==null);
        File linked=new File(root,"NovaRehab/icons/system/linked.png"),outside=new File(root,"outside.png");png(outside);
        android.system.Os.symlink(outside.getPath(),linked.getPath());check(resolve.invoke(api,c,linked.getPath(),system)==null);check(linked.delete());
        for(String dir:Arrays.asList("custom","soca","arasaac"))check(new File(root,"NovaRehab/icons/"+dir).mkdirs());
        File profile=new File(root,"NovaRehab/data/profiles/dom.json"),items=new File(root,"NovaRehab/data/aac_items.json");
        S0AndroidTest.write(profile,"{\"id\":\"dom\",\"itemIds\":[\"own\"]}");
        Class<?> validator=loader.loadClass("com.rehab2.aac.AacContentPackValidator");Object validation=validator.getField("INSTANCE").get(null);
        Method validate=validator.getMethod("validate",Context.class);
        String catalog="{\"items\":[{\"id\":\"own\",\"iconSource\":\"SYSTEM\",\"imagePath\":\"system/Моя čšž.png\"}]}";
        S0AndroidTest.write(items,catalog);Object good=validate.invoke(validation,c);check((Boolean)good.getClass().getMethod("getValid").invoke(good));
        check(picture.delete());Object missing=validate.invoke(validation,c);check(!(Boolean)missing.getClass().getMethod("getValid").invoke(missing));
        check(((List<?>)missing.getClass().getMethod("getMissingIconReferences").invoke(missing)).size()==1);
        S0AndroidTest.write(picture,"not a PNG");Object invalid=validate.invoke(validation,c);check(!(Boolean)invalid.getClass().getMethod("getValid").invoke(invalid));
        png(picture);S0AndroidTest.write(profile,"[{\"id\":\"dom\",\"itemIds\":[\"own\"]}]");
        good=validate.invoke(validation,c);check((Boolean)good.getClass().getMethod("getValid").invoke(good)); // supported legacy profile array
        S0AndroidTest.write(items,"{\"items\":[{\"id\":\"own\",\"imageRequired\":true}]}");
        invalid=validate.invoke(validation,c);check(!(Boolean)invalid.getClass().getMethod("getValid").invoke(invalid));
        S0AndroidTest.write(items,catalog+" trailing");invalid=validate.invoke(validation,c);check(!(Boolean)invalid.getClass().getMethod("getValid").invoke(invalid));
        check(Arrays.equals(original,S0AndroidTest.read(picture)));
        return "PASS "+checks+" native image path and declared-image validation checks; personal fixture preserved";
    }
}
