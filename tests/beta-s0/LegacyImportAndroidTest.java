package com.novarehab.ui850;

import android.content.*;
import android.net.Uri;
import android.graphics.Bitmap;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.zip.*;

/** Both actual public import entry points, inspector-owned files and external storage. */
public final class LegacyImportAndroidTest {
    static int checks;
    static void check(boolean value)throws Exception{checks++;if(!value)throw new IOException("ZIP import check "+checks);}
    static void zip(File file,String[] names,byte[] image)throws Exception {
        try(ZipOutputStream output=new ZipOutputStream(new FileOutputStream(file))){for(String name:names){output.putNextEntry(new ZipEntry(name));output.write(image);output.closeEntry();}}
    }
    public static String run(Context owner,ClassLoader loader,File root)throws Exception {
        checks=0;check(root.mkdir());
        Bitmap bitmap=Bitmap.createBitmap(8,8,Bitmap.Config.ARGB_8888);bitmap.eraseColor(0xff00aaff);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes);bitmap.recycle();byte[] image=bytes.toByteArray();
        for(String importer:Arrays.asList("AacIconZipImporter","AacPackImporter")) {
            final File cache=new File(root,importer+"-cache");check(cache.mkdir());
            final File external=new File(owner.getExternalFilesDir(null),"legacy-import-"+UUID.randomUUID());check(external.mkdir());
            Context context=new ContextWrapper(owner){@Override public File getCacheDir(){return cache;}@Override public File getExternalFilesDir(String ignored){return external;}};
            try {
                Class<?> type=loader.loadClass("com.rehab2.aac."+importer);Object api=type.getField("INSTANCE").get(null);
                Method entry=type.getMethod("importNoOverwrite",Context.class,Uri.class);
                String prefix=importer.equals("AacIconZipImporter")?"custom/":"icons/custom/";
                File input=new File(root,importer+".zip"),target=new File(external,"NovaRehab/icons/custom/first.png");
                for(String[] names:new String[][]{{prefix+"first.png","../bad.png"},{prefix+"first.png",prefix+"FIRST.PNG"}}) {
                    zip(input,names,image);Object result=entry.invoke(api,context,Uri.fromFile(input));
                    check(!result.getClass().getSimpleName().equals("Success"));check(!target.exists());check(external.list().length==0);check(cache.list().length==0);
                }
                zip(input,new String[]{prefix+"first.png"},image);
                try(RandomAccessFile truncate=new RandomAccessFile(input,"rw")){truncate.setLength(input.length()-22);}
                Object broken=entry.invoke(api,context,Uri.fromFile(input));check(!broken.getClass().getSimpleName().equals("Success"));check(!target.exists());check(cache.list().length==0);
                zip(input,new String[]{prefix+"first.png"},image);
                Object result=entry.invoke(api,context,Uri.fromFile(input));check(result.getClass().getSimpleName().equals("Success"));
                check(((Integer)result.getClass().getMethod("getImportedCount").invoke(result))==1);check(Arrays.equals(image,S0AndroidTest.read(target)));check(cache.list().length==0);
                byte[] original=S0AndroidTest.read(target);result=entry.invoke(api,context,Uri.fromFile(input));
                check(((Integer)result.getClass().getMethod("getImportedCount").invoke(result))==0);check(Arrays.equals(original,S0AndroidTest.read(target)));check(cache.list().length==0);
            }finally{S0AndroidTest.cleanup(external);}
        }
        return "PASS "+checks+" native legacy ZIP entry-point checks: late traversal/duplicate/truncation refuse before first file, valid PNG, no overwrite, private snapshot cleanup";
    }
}
