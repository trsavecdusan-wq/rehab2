package com.novarehab.ui850;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.os.Bundle;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.util.Xml;
import org.xmlpull.v1.XmlSerializer;
import java.io.File;
import java.io.FileOutputStream;

/** Test-only APK: snapshots live accessibility without waiting for a ticking UI to idle. */
public class DumpInstrumentation extends Instrumentation {
    private boolean imageTest;
    @Override public void onCreate(Bundle args) { super.onCreate(args); imageTest=args!=null && args.containsKey("imageTest"); if(args!=null && args.containsKey("clipboard")) { ((android.content.ClipboardManager)getContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("NovaRehab synthetic invitation",args.getString("clipboard"))); } start(); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            if(imageTest){result.putString("imageTest",testImages());finish(-1,result);return;}
            UiAutomation automation=getUiAutomation();
            AccessibilityServiceInfo info=automation.getServiceInfo();
            info.flags|=AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
            automation.setServiceInfo(info);
            AccessibilityNodeInfo root=null;
            for(int i=0;i<20 && root==null;i++){Thread.sleep(100);root=automation.getRootInActiveWindow();}
            if(root==null)throw new IllegalStateException("No current accessibility root");
            File target=new File(getContext().getExternalFilesDir(null),"tree.xml");
            try(FileOutputStream output=new FileOutputStream(target)) {
                XmlSerializer xml=Xml.newSerializer();xml.setOutput(output,"UTF-8");xml.startDocument("UTF-8",true);
                xml.startTag(null,"hierarchy");node(xml,root,0);xml.endTag(null,"hierarchy");xml.endDocument();
            }
            root.recycle();result.putString("path",target.getAbsolutePath());finish(-1,result);
        }catch(Exception e){result.putString("error",e.toString());finish(1,result);}
    }
    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private byte[] digest(File file)throws Exception{
        java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256");
        try(java.io.InputStream in=new java.io.FileInputStream(file)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}return d.digest();
    }
    /** Executes the real installed APK implementation with Android codecs; synthetic files only. */
    private String testImages()throws Exception{
        String apk=getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir;
        ClassLoader loader=new dalvik.system.PathClassLoader(apk,getClass().getClassLoader());
        Class<?> type=loader.loadClass("com.rehab2.calls.CallImageTransport");Object target=type.getField("INSTANCE").get(null);
        java.lang.reflect.Method prepare=type.getMethod("prepare",File.class,File.class);
        File dir=new File(getContext().getCacheDir(),"synthetic-image-test");dir.mkdirs();
        int[] colors={0xffff0000,0xff00ff00,0xff0000ff,0xffffff00};
        int[][] expected={{0,1,2,3},{1,0,3,2},{3,2,1,0},{2,3,0,1},{0,2,1,3},{2,0,3,1},{3,1,2,0},{1,3,0,2}};
        android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(240,160,android.graphics.Bitmap.Config.ARGB_8888);
        for(int y=0;y<160;y++)for(int x=0;x<240;x++)b.setPixel(x,y,colors[(x>=120?1:0)+(y>=80?2:0)]);
        File source=new File(dir,"original.jpg"),copy=new File(dir,"transport.dat");
        try(FileOutputStream out=new FileOutputStream(source)){b.compress(android.graphics.Bitmap.CompressFormat.JPEG,100,out);}b.recycle();
        for(int orientation=1;orientation<=8;orientation++){
            android.media.ExifInterface exif=new android.media.ExifInterface(source.getPath());
            exif.setAttribute(android.media.ExifInterface.TAG_ORIENTATION,""+orientation);
            exif.setAttribute(android.media.ExifInterface.TAG_DATETIME,"2020:01:02 03:04:05");exif.saveAttributes();
            byte[] before=digest(source);prepare.invoke(target,source,copy);
            check(java.util.Arrays.equals(before,digest(source)),"Original modified");
            android.graphics.Bitmap image=android.graphics.BitmapFactory.decodeFile(copy.getPath());
            check(image!=null && image.getWidth()==(orientation>=5?160:240) && image.getHeight()==(orientation>=5?240:160),"EXIF dimensions");
            for(int corner=0;corner<4;corner++){
                int actual=image.getPixel((corner%2==0?1:3)*image.getWidth()/4,(corner<2?1:3)*image.getHeight()/4),want=colors[expected[orientation-1][corner]];
                for(int shift=0;shift<=16;shift+=8)check(Math.abs(((actual>>shift)&255)-((want>>shift)&255))<35,"EXIF corner "+orientation);
            }
            image.recycle();check(new android.media.ExifInterface(copy.getPath()).getAttribute(android.media.ExifInterface.TAG_DATETIME)==null,"Metadata leaked");
        }
        b=android.graphics.Bitmap.createBitmap(2200,1600,android.graphics.Bitmap.Config.ARGB_8888);java.util.Random random=new java.util.Random(23);
        int[] row=new int[2200];for(int y=0;y<1600;y++){for(int x=0;x<row.length;x++)row[x]=0xff000000|random.nextInt(0x1000000);b.setPixels(row,0,row.length,0,y,row.length,1);}
        try(FileOutputStream out=new FileOutputStream(source)){b.compress(android.graphics.Bitmap.CompressFormat.JPEG,100,out);}b.recycle();
        check(source.length()>2*1024*1024,"Fixture must exceed 2 MiB");byte[] before=digest(source);long started=android.os.SystemClock.elapsedRealtime();prepare.invoke(target,source,copy);long elapsed=android.os.SystemClock.elapsedRealtime()-started;
        check(java.util.Arrays.equals(before,digest(source)),"Large original modified");check(copy.length()<=240*1024,"Transport byte cap");
        android.graphics.Bitmap image=android.graphics.BitmapFactory.decodeFile(copy.getPath());check(Math.max(image.getWidth(),image.getHeight())<=512,"Dimension cap");check(Math.abs((double)image.getWidth()/image.getHeight()-2200.0/1600)<0.01,"Aspect ratio");image.recycle();
        boolean rejected=false;try{prepare.invoke(target,source,source);}catch(java.lang.reflect.InvocationTargetException e){rejected=true;}check(rejected&&java.util.Arrays.equals(before,digest(source)),"Same source rejected safely");
        try(FileOutputStream out=new FileOutputStream(source)){out.write(new byte[]{1,2,3});}rejected=false;
        try{prepare.invoke(target,source,new File(dir,"invalid.dat"));}catch(java.lang.reflect.InvocationTargetException e){rejected=true;}check(rejected,"Invalid image rejected");
        for(File f:dir.listFiles())f.delete();dir.delete();
        return "PASS: 8 EXIF orientations, metadata removal, >2 MiB source immutable, byte/dimension/aspect bounds, invalid and same-file rejection; single large decode ms="+elapsed;
    }
    private void attr(XmlSerializer x,String key,CharSequence value)throws Exception{x.attribute(null,key,value==null?"":value.toString());}
    private void node(XmlSerializer x,AccessibilityNodeInfo n,int index)throws Exception {
        x.startTag(null,"node");attr(x,"index",Integer.toString(index));attr(x,"text",n.getText());
        attr(x,"resource-id",n.getViewIdResourceName());attr(x,"content-desc",n.getContentDescription());
        attr(x,"hint",n.getHintText());
        attr(x,"class",n.getClassName());attr(x,"package",n.getPackageName());
        attr(x,"clickable",Boolean.toString(n.isClickable()));attr(x,"checked",Boolean.toString(n.isChecked()));
        attr(x,"scrollable",Boolean.toString(n.isScrollable()));attr(x,"enabled",Boolean.toString(n.isEnabled()));
        attr(x,"visible",Boolean.toString(n.isVisibleToUser()));
        Rect r=new Rect();n.getBoundsInScreen(r);attr(x,"bounds","["+r.left+","+r.top+"]["+r.right+","+r.bottom+"]");
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null){node(x,child,i);child.recycle();}}
        x.endTag(null,"node");
    }
}
