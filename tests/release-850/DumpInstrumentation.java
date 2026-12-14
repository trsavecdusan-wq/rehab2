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
    private boolean snapshotImport;
    private boolean snapshotOnly;
    private boolean statisticsOnly;
    private boolean graphicReview;
    private boolean snapshotInstalled;
    private boolean otaSafetyTest, s0SafetyTest, socaCollectionTest, legacyContextTest, legacyRouteTest, aacRecoveryTest, mirrorGeometryTest, designSystemTest;
    private boolean mirrorSettingsTest, imageTest, databaseTest, mirrorCycles, learningTest, localizationTest, callSpeechTest, gamesTest, drawingTest, musicTest;
    private String documentTap;
    private String socaPreviewUi;
    private String s0CandidateHash;
    private String socaPreviewHash;
    private boolean settingsReviewTest, selectedTemplateTest, orientationStorageTest;
    @Override public void onCreate(Bundle args) { super.onCreate(args); graphicReview=args!=null&&args.containsKey("graphicReview"); snapshotInstalled=args!=null&&args.containsKey("snapshotInstalled"); statisticsOnly=args!=null&&args.containsKey("statisticsOnly"); snapshotOnly=args!=null&&args.containsKey("snapshotOnly"); socaPreviewUi=args==null?null:args.getString("socaPreviewUi"); socaPreviewHash=args==null?null:args.getString("socaPreviewHash"); snapshotImport=args!=null&&args.containsKey("snapshotImport"); SnapshotAndroidTest.exportFixture=args!=null&&args.containsKey("snapshotExport"); s0CandidateHash=args==null?null:args.getString("s0CandidateHash"); otaSafetyTest=args!=null&&args.containsKey("otaSafetyTest"); s0SafetyTest=args!=null&&args.containsKey("s0SafetyTest"); socaCollectionTest=args!=null&&args.containsKey("socaCollectionTest"); legacyContextTest=args!=null&&args.containsKey("legacyContextTest"); legacyRouteTest=args!=null&&args.containsKey("legacyRouteTest"); designSystemTest=args!=null&&args.containsKey("designSystemTest"); mirrorGeometryTest=args!=null&&args.containsKey("mirrorGeometryTest"); aacRecoveryTest=args!=null&&args.containsKey("aacRecoveryTest"); orientationStorageTest=args!=null&&args.containsKey("orientationStorageTest"); selectedTemplateTest=args!=null&&args.containsKey("selectedTemplateTest"); settingsReviewTest=args!=null&&args.containsKey("settingsReviewTest"); mirrorSettingsTest=args!=null&&args.containsKey("mirrorSettingsTest"); musicTest=args!=null&&args.containsKey("musicTest"); drawingTest=args!=null&&args.containsKey("drawingTest"); gamesTest=args!=null&&args.containsKey("gamesTest"); callSpeechTest=args!=null&&args.containsKey("callSpeechTest"); localizationTest=args!=null&&args.containsKey("localizationTest"); learningTest=args!=null&&args.containsKey("learningTest"); documentTap=args==null?null:args.getString("documentTap"); imageTest=args!=null && args.containsKey("imageTest"); databaseTest=args!=null && args.containsKey("databaseTest"); mirrorCycles=args!=null && args.containsKey("mirrorCycles"); if(args!=null && args.containsKey("clipboard")) { ((android.content.ClipboardManager)getContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("NovaRehab synthetic invitation",args.getString("clipboard"))); } start(); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            if(graphicReview){result.putString("graphicReview",SocaAndroidTest.reviewDocument(getContext(),s0CandidateHash));finish(-1,result);return;}
            if(statisticsOnly){result.putString("statisticsOnly",S0AndroidTest.statisticsOnly(getContext(),s0CandidateHash));finish(-1,result);return;}
            if(snapshotOnly){result.putString("snapshotOnly",SnapshotAndroidTest.candidate(getContext(),s0CandidateHash,snapshotInstalled));finish(-1,result);return;}
            if(socaPreviewUi!=null){result.putString("socaPreviewUi",SocaPreviewUiTest.run(this,socaPreviewUi));finish(-1,result);return;}
            if(snapshotImport){result.putString("snapshotImport",SnapshotAndroidTest.imported(getContext(),s0CandidateHash));finish(-1,result);return;}
            if(otaSafetyTest){result.putString("otaSafetyTest",OtaAndroidTest.run(getContext(),s0CandidateHash));finish(-1,result);return;}
            if(s0SafetyTest){result.putString("s0SafetyTest",S0AndroidTest.run(getContext(),s0CandidateHash));finish(-1,result);return;}
            if(socaPreviewHash!=null){result.putString("socaPreview",SocaAndroidTest.importPreview(getContext(),s0CandidateHash,socaPreviewHash));finish(-1,result);return;}
            if(socaCollectionTest){result.putString("socaCollectionTest",SocaAndroidTest.run(getContext(),s0CandidateHash));finish(-1,result);return;}
            if(legacyContextTest){result.putString("legacyContextTest",testLegacyContext());finish(-1,result);return;}
            if(legacyRouteTest){result.putString("legacyRouteTest",testLegacyRoutes());finish(-1,result);return;}
            if(designSystemTest){result.putString("designSystemTest",testDesignSystem());finish(-1,result);return;}
            if(mirrorGeometryTest){result.putString("mirrorGeometryTest",testMirrorGeometry());finish(-1,result);return;}
            if(aacRecoveryTest){result.putString("aacRecoveryTest",testAacRecovery());finish(-1,result);return;}
            if(orientationStorageTest){result.putString("orientationStorageTest",testOrientationStorage());finish(-1,result);return;}
            if(selectedTemplateTest){result.putString("selectedTemplateTest",testSelectedTemplate());finish(-1,result);return;}
            if(settingsReviewTest){result.putString("settingsReviewTest",testSettingsReview());finish(-1,result);return;}
            if(mirrorSettingsTest){result.putString("mirrorSettingsTest",testMirrorSettings());finish(-1,result);return;}
            if(musicTest){result.putString("musicTest",testMusic());finish(-1,result);return;}
            if(drawingTest){result.putString("drawingTest",testDrawing());finish(-1,result);return;}
            if(gamesTest){result.putString("gamesTest",testGames());finish(-1,result);return;}
            if(callSpeechTest){result.putString("callSpeechTest",testCallSpeech());finish(-1,result);return;}
            if(localizationTest){result.putString("localizationTest",testLocalization());finish(-1,result);return;}
            if(learningTest){result.putString("learningTest",testLearning());finish(-1,result);return;}
            if(databaseTest){result.putString("databaseTest",testDatabase());finish(-1,result);return;}
            if(imageTest){result.putString("imageTest",testImages());finish(-1,result);return;}
            UiAutomation automation=getUiAutomation();
            AccessibilityServiceInfo info=automation.getServiceInfo();
            info.flags|=AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
            automation.setServiceInfo(info);
            if(mirrorCycles){result.putString("mirrorCycles",testMirrorCycles(automation));finish(-1,result);return;}
            AccessibilityNodeInfo root=null;
            for(int i=0;i<20 && root==null;i++){Thread.sleep(100);root=automation.getRootInActiveWindow();}
            if(root==null)throw new IllegalStateException("No current accessibility root");
            if(documentTap!=null) {
                check(root.getPackageName().toString().endsWith(".documentsui"),"Not DocumentsUI");
                String[] xy=documentTap.split(",");check(xy.length==2,"Coordinates");
                float x=Float.parseFloat(xy[0]),y=Float.parseFloat(xy[1]);
                Rect bounds=new Rect();root.getBoundsInScreen(bounds);check(bounds.contains((int)x,(int)y),"Outside picker");
                // DocumentsUI SelectionTracker filters gesture tool types. Match AOSP's
                // DirectoryListBot.openDocument: SOURCE_TOUCHSCREEN alone does not set FINGER.
                android.view.MotionEvent.PointerProperties p=new android.view.MotionEvent.PointerProperties();p.id=0;p.toolType=android.view.MotionEvent.TOOL_TYPE_FINGER;
                android.view.MotionEvent.PointerCoords c=new android.view.MotionEvent.PointerCoords();c.x=x;c.y=y;c.pressure=1;c.size=1;
                long down=android.os.SystemClock.uptimeMillis();
                for(int action:new int[]{android.view.MotionEvent.ACTION_DOWN,android.view.MotionEvent.ACTION_UP}) {
                    android.view.MotionEvent event=android.view.MotionEvent.obtain(down,android.os.SystemClock.uptimeMillis(),action,1,new android.view.MotionEvent.PointerProperties[]{p},new android.view.MotionEvent.PointerCoords[]{c},0,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);
                    try{check(automation.injectInputEvent(event,true),"Finger event not delivered");}finally{event.recycle();}
                    if(action==android.view.MotionEvent.ACTION_DOWN)Thread.sleep(60);
                }
                root.recycle();result.putString("documentTap","PASS");finish(-1,result);return;
            }
            File target=new File(getContext().getExternalFilesDir(null),"tree.xml");
            try(FileOutputStream output=new FileOutputStream(target)) {
                XmlSerializer xml=Xml.newSerializer();xml.setOutput(output,"UTF-8");xml.startDocument("UTF-8",true);
                xml.startTag(null,"hierarchy");node(xml,root,0);xml.endTag(null,"hierarchy");xml.endDocument();
            }
            root.recycle();result.putString("path",target.getAbsolutePath());finish(-1,result);
        }catch(Throwable e){Throwable cause=e;while(cause.getCause()!=null)cause=cause.getCause();result.putString("error",cause.toString());finish(1,result);}
    }
    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}

    private String testDesignSystem()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Isolated UID required");
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Object design=loader.loadClass("com.rehab2.ui.RehabDesign").getField("INSTANCE").get(null);
        java.util.concurrent.atomic.AtomicReference<Throwable> failed=new java.util.concurrent.atomic.AtomicReference<>();
        runOnMainSync(new Runnable(){public void run(){try{
            for(float scale:new float[]{1f,1.3f,1.45f,2f})for(String[] labels:new String[][]{{"BOLI ME","NE RAZUMEM","HVALA"},{"БОЛИТЬ","НЕ РОЗУМІЮ","ДЯКУЮ"}}){
                android.content.res.Configuration config=new android.content.res.Configuration(getContext().getResources().getConfiguration());config.fontScale=scale;
                android.content.Context c=getContext().createConfigurationContext(config);
                java.util.List<android.widget.TextView> views=new java.util.ArrayList<>();
                for(String label:labels){android.widget.TextView v=new android.widget.TextView(c);v.setText(label);invoke(design,"label",v,2);v.layout(0,0,220,90);views.add(v);}
                invoke(design,"fitGroup",views,14f);
                float size=views.get(0).getTextSize();
                for(android.widget.TextView v:views){
                    check(v.getTextSize()==size&&v.getEllipsize()==null&&v.getTypeface().isBold(),"Unequal/clipped typography");
                    v.measure(android.view.View.MeasureSpec.makeMeasureSpec(220,1073741824),android.view.View.MeasureSpec.makeMeasureSpec(90,1073741824));v.layout(0,0,220,90);
                    check(v.getLayout().getLineCount()<=2&&v.getLayout().getHeight()<=90,"Text overflow");
                    for(String word:v.getText().toString().split(" "))check(v.getPaint().measureText(word)<=220,"Word split");
                }
                // Reproduced on SM-X306B: a valid three-word label lost the final word at 2x.
                for(String longCaption:new String[]{"POKLIČI MEDICINSKO SESTRO","ПОКЛИЧТЕ МЕДИЧНУ СЕСТРУ","ПО-МАЛЕНЬКОМУ"}) {
                    java.util.List<android.widget.TextView> gridLabels=new java.util.ArrayList<>();
                    for(String caption:new String[]{longCaption,labels[0]}) {
                        android.widget.TextView v=new android.widget.TextView(c);v.setText(caption);
                        invoke(design,"label",v,2);v.layout(0,0,208,84);gridLabels.add(v);
                    }
                    float fraction=((Number)invoke(design,"gridLabelFraction",gridLabels)).floatValue();
                    int band=(int)(234*fraction);
                    for(android.widget.TextView v:gridLabels)v.layout(0,0,208,band);
                    invoke(design,"fitGroup",gridLabels,14f);
                    float common=gridLabels.get(0).getTextSize();
                    for(android.widget.TextView v:gridLabels) {
                        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(208,1073741824),android.view.View.MeasureSpec.makeMeasureSpec(band,1073741824));v.layout(0,0,208,band);
                        android.text.StaticLayout complete=new android.text.StaticLayout(v.getText(),v.getPaint(),208,android.text.Layout.Alignment.ALIGN_CENTER,1f,0f,false);
                        for(String word:v.getText().toString().split(" "))check(v.getPaint().measureText(word)<=208,"Long grid word split");
                        check(complete.getLineCount()<=v.getMaxLines()&&complete.getHeight()<=band,"Long AAC caption truncated");
                        check(v.getLayout().getLineEnd(v.getLayout().getLineCount()-1)==v.getText().length()&&v.getTextSize()==common,"Incomplete or unequal grid text");
                    }
                }
                android.widget.LinearLayout host=new android.widget.LinearLayout(c);
                invoke(design,"bindGroup",host,views,14f);invoke(design,"bindGroup",host,views,14f);
                android.widget.Button action=new android.widget.Button(c);action.setText(labels[0]);
                invoke(design,"patientButton",action);int enabledColor=action.getCurrentTextColor();
                action.setEnabled(false);check(action.getCurrentTextColor()!=enabledColor,"Disabled action lacks distinct text state");
                action.setEnabled(true);check(action.getCurrentTextColor()==enabledColor,"Enabled action color not restored");
                for(int cardWidth:new int[]{160,320,720}) {
                    android.widget.Button pictureAction=new android.widget.Button(c);
                    invoke(design,"patientButton",pictureAction);
                    pictureAction.setContentDescription("Synthetic photo piece");
                    android.graphics.drawable.Drawable picture=new android.graphics.drawable.ColorDrawable(android.graphics.Color.BLUE);
                    invoke(design,"pictureAction",pictureAction,picture);
                    pictureAction.measure(android.view.View.MeasureSpec.makeMeasureSpec(cardWidth,1073741824),android.view.View.MeasureSpec.makeMeasureSpec(0,0));
                    pictureAction.layout(0,0,cardWidth,pictureAction.getMeasuredHeight());
                    check(picture.getBounds().width()==cardWidth-pictureAction.getPaddingLeft()-pictureAction.getPaddingRight(),"Picture ignores actual card width");
                    check(picture.getBounds().height()>=127*c.getResources().getDisplayMetrics().density,"Tiny fixed picture");
                    check(pictureAction.getTextSize()==0f&&pictureAction.getContentDescription().equals("Synthetic photo piece"),"Empty text or accessibility regression");
                    check(pictureAction.getMeasuredHeight()>=picture.getBounds().height()+pictureAction.getPaddingTop()+pictureAction.getPaddingBottom(),"Picture clipped vertically");
                }
            }
        }catch(Throwable e){failed.set(e);}}});
        if(failed.get()!=null)throw new AssertionError(failed.get());
        android.content.SharedPreferences prefs=getContext().getSharedPreferences("rehab2_prefs",0);
        prefs.edit().clear().commit();
        Object companion=loader.loadClass("com.rehab2.aac.AacSpeechTimingSettings").getField("Companion").get(null);
        Object value=invoke(companion,"read",getContext());
        for(String key:new String[]{"getMainIconSpeakDelayMs","getSubIconSpeakDelayMs","getFixedTopRowSpeakDelayMs"})check(invoke(value,key).equals(0L),"Nonzero initial pause");
        prefs.edit().putLong("aac_main_icon_speak_delay_ms",250).putLong("aac_single_icon_speak_delay_ms",700).commit();
        value=invoke(companion,"read",getContext());check(invoke(value,"getMainIconSpeakDelayMs").equals(250L)&&invoke(value,"getSubIconSpeakDelayMs").equals(700L),"Legacy pause changed");
        prefs.edit().putLong("aac_sub_icon_speak_delay_ms",0).commit();value=invoke(companion,"read",getContext());
        check(invoke(value,"getSubIconSpeakDelayMs").equals(0L),"Explicit zero lost to legacy pause");
        prefs.edit().clear().commit();
        return "PASS installed APK: shared label size, whole words, bounds and repeat binding in SL/UK at 1/1.3/1.45/2 font scale; zero initial speech pause and preserved legacy/explicit preferences. Synthetic UID only.";
    }
    /** Installed APK geometry and JPEG saving; fixtures stay in the inspector's UID. */
    private String testMirrorGeometry()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test sandbox required");
        final File sandbox=new File(getContext().getExternalFilesDir(null),"mirror-geometry-"+java.util.UUID.randomUUID());
        check(sandbox.mkdirs(),"Fixture directory");
        android.content.Context isolated=new android.content.ContextWrapper(getContext()) {
            @Override public File getNoBackupFilesDir(){return sandbox;}
        };
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Class<?> geometry=loader.loadClass("com.rehab2.camera.MirrorGeometry");
        int combinations=0;
        for(int[] view:new int[][]{{1104,1112},{1200,1920},{1920,1200}})for(int sensor:new int[]{0,90,180,270})for(int display:new int[]{0,90,180,270}) {
            int bw=1440,bh=1080,nw=sensor%180==0?bw:bh,nh=sensor%180==0?bh:bw;
            Object g=geometry.getMethod("texture",int.class,int.class,int.class,int.class,int.class,int.class).invoke(null,view[0],view[1],bw,bh,sensor,display);
            Class<?> type=g.getClass();float fill=type.getField("fillScale").getFloat(g);
            android.graphics.Matrix m=new android.graphics.Matrix();m.setTranslate(-view[0]/2f,-view[1]/2f);
            m.postScale(type.getField("unscaleX").getFloat(g),type.getField("unscaleY").getFloat(g));
            m.postRotate(type.getField("displayCorrection").getInt(g));m.postScale(fill,fill);m.postTranslate(view[0]/2f,view[1]/2f);
            float[] p={view[0]/2f,view[1]/2f,view[0]/2f+view[0]/(float)nw,view[1]/2f,view[0]/2f,view[1]/2f+view[1]/(float)nh};
            m.mapPoints(p);check(Math.abs(p[0]-view[0]/2f)<0.002&&Math.abs(p[1]-view[1]/2f)<0.002,"Off-center preview");
            double dx=p[2]-p[0],dy=p[3]-p[1],ex=p[4]-p[0],ey=p[5]-p[1];
            check(Math.abs(Math.hypot(dx,dy)-Math.hypot(ex,ey))<0.002,"Android Matrix stretches source");
            check(Math.abs(dx*ex+dy*ey)<0.002&&dx*ey-dy*ex>0,"Shear or duplicate mirror");
            android.graphics.RectF bounds=new android.graphics.RectF(0,0,view[0],view[1]);m.mapRect(bounds);
            check(bounds.left<=0.002&&bounds.top<=0.002&&bounds.right>=view[0]-0.002&&bounds.bottom>=view[1]-0.002,"Black preview bars");
            if(display==0)check(dx>0&&ey>0&&Math.abs(dy)<0.002&&Math.abs(ex)<0.002,"Sensor rotated twice");
            combinations++;
        }
        Object images=loader.loadClass("com.rehab2.aac.AacPatientImages").getField("INSTANCE").get(null);
        Object store=invoke(images,"store",isolated);String owner=(String)invoke(store,"currentPatientId");
        Object gallery=loader.loadClass("com.rehab2.camera.PatientGallery").getField("INSTANCE").get(null);
        File folder=(File)invoke(gallery,"folder",isolated,owner);
        int[] colors={0xffff0000,0xff00ff00,0xff0000ff,0xffffff00};
        int[][] expected={{0,1,2,3},{1,0,3,2},{3,2,1,0},{2,3,0,1},{0,2,1,3},{2,0,3,1},{3,1,2,0},{1,3,0,2}};
        android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(240,160,android.graphics.Bitmap.Config.ARGB_8888);
        for(int y=0;y<160;y++)for(int x=0;x<240;x++)b.setPixel(x,y,colors[(x>=120?1:0)+(y>=80?2:0)]);
        File source=new File(sandbox,"source.jpg");
        try(FileOutputStream output=new FileOutputStream(source)){b.compress(android.graphics.Bitmap.CompressFormat.JPEG,100,output);}b.recycle();
        for(int orientation=1;orientation<=8;orientation++) {
            android.media.ExifInterface exif=new android.media.ExifInterface(source.getPath());exif.setAttribute(android.media.ExifInterface.TAG_ORIENTATION,""+orientation);
            exif.setAttribute(android.media.ExifInterface.TAG_DATETIME,"2020:01:02 03:04:05");
            exif.setAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE,"0/1,0/1,0/1");
            exif.setAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE_REF,"N");exif.saveAttributes();
            byte[] hash=digest(source),bytes=java.nio.file.Files.readAllBytes(source.toPath());
            File saved=(File)invoke(gallery,"save",isolated,owner,bytes);
            check(saved.getCanonicalPath().startsWith(folder.getCanonicalPath()+File.separator),"Photo left isolated profile");
            check(java.util.Arrays.equals(hash,digest(source)),"Original modified");
            android.graphics.Bitmap image=android.graphics.BitmapFactory.decodeFile(saved.getPath());
            check(image!=null&&image.getWidth()==(orientation>=5?160:240)&&image.getHeight()==(orientation>=5?240:160),"Saved EXIF dimensions");
            for(int corner=0;corner<4;corner++) {
                int actual=image.getPixel((corner%2==0?1:3)*image.getWidth()/4,(corner<2?1:3)*image.getHeight()/4),want=colors[expected[orientation-1][corner]];
                for(int shift=0;shift<=16;shift+=8)check(Math.abs(((actual>>shift)&255)-((want>>shift)&255))<35,"Saved EXIF corner "+orientation);
            }
            image.recycle();exif=new android.media.ExifInterface(saved.getPath());
            check(exif.getAttribute(android.media.ExifInterface.TAG_DATETIME)==null&&exif.getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE)==null,"Photo metadata leaked");
            int remainingOrientation=exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,0);
            // Android may expose undefined (0) for a JPEG without EXIF; both 0
            // and normal (1) require no transform. Pixels above are the oracle.
            check(remainingOrientation==0||remainingOrientation==1,"Saved image still needs EXIF turn: "+remainingOrientation);
        }
        check(folder.listFiles().length==8,"Unexpected pending photo");
        boolean rejected=false;try{invoke(gallery,"save",isolated,owner,new byte[]{1,2,3});}catch(Exception e){rejected=true;}
        check(rejected&&folder.listFiles().length==8,"Corrupt photo retained");
        String otherOwner=(String)invoke(store,"createPatient");
        invoke(store,"selectPatient",otherOwner);rejected=false;
        try{invoke(gallery,"save",isolated,owner,java.nio.file.Files.readAllBytes(source.toPath()));}catch(Exception e){rejected=true;}
        check(rejected&&folder.listFiles().length==8,"Stale patient capture retained");
        return "PASS installed APK: "+combinations+" real Android Matrix combinations; 8 saved JPEG EXIF orientations/corner colors, metadata removal, immutable source, corrupt and stale-profile rejection. Synthetic inspector UID only; no patient gallery writes.";
    }
    /** Same installed resolver and Android decoder, only synthetic fixtures in the inspector UID. */
    /** Read-only fixture diagnosis; neither activity is started and app data is not accessed. */
    private String testLegacyContext()throws Exception {
        final android.content.Context owner=getContext();
        final android.content.Context resources=owner.createPackageContext("com.rehab2",0);
        final File sandbox=new File(owner.getExternalFilesDir(null),"context-probe");
        android.content.Context isolated=new android.content.ContextWrapper(owner){
            @Override public File getExternalFilesDir(String type){return sandbox;}
            @Override public File getNoBackupFilesDir(){return new File(sandbox,"private");}
            @Override public android.content.res.AssetManager getAssets(){return resources.getAssets();}
            @Override public android.content.res.Resources getResources(){return resources.getResources();}
            @Override public android.content.Context createConfigurationContext(android.content.res.Configuration config){return this;}
        };
        ClassLoader loader=new dalvik.system.PathClassLoader(resources.getApplicationInfo().sourceDir,getClass().getClassLoader());
        final android.content.Context[] activity=new android.content.Context[1];final Throwable[] error=new Throwable[1];
        runOnMainSync(new Runnable(){public void run(){try{
            activity[0]=(android.content.Context)loader.loadClass("com.rehab2.MainActivity").getDeclaredConstructor().newInstance();
            java.lang.reflect.Method attach=android.content.ContextWrapper.class.getDeclaredMethod("attachBaseContext",android.content.Context.class);
            attach.setAccessible(true);attach.invoke(activity[0],isolated);
        }catch(Throwable failure){error[0]=failure;}}});
        if(error[0]!=null)throw new Exception("Context probe",error[0]);
        boolean baseAsset=false,activityAsset=false;
        try(java.io.InputStream in=isolated.getAssets().open("lana-grid-v4.json")){baseAsset=true;}
        try(java.io.InputStream in=activity[0].getAssets().open("lana-grid-v4.json")){activityAsset=true;}catch(java.io.IOException missing){}
        return "baseAsset="+baseAsset+" activityAsset="+activityAsset+" externalSame="+sandbox.equals(activity[0].getExternalFilesDir(null))+" privateSame="+isolated.getNoBackupFilesDir().equals(activity[0].getNoBackupFilesDir());
    }
    private String testLegacyRoutes()throws Exception {
        return testLegacyRoutes(false)+"\n"+testLegacyRoutes(true);
    }
    private String testLegacyRoutes(boolean gridV4)throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test UID required");
        final File sandbox=new File(getContext().getExternalFilesDir(null),"legacy-routes-"+java.util.UUID.randomUUID());
        check(sandbox.mkdirs(),"Fixture directory");
        final android.content.res.Resources resources=getContext().createPackageContext("com.rehab2",0).getResources();
        final android.content.res.AssetManager assets=resources.getAssets();
        android.content.Context isolated=new android.content.ContextWrapper(getContext()) {
            @Override public File getExternalFilesDir(String type){return sandbox;}
            @Override public File getNoBackupFilesDir(){File f=new File(sandbox,"private");f.mkdirs();return f;}
            @Override public File getCacheDir(){File f=new File(sandbox,"cache");f.mkdirs();return f;}
            @Override public android.content.res.AssetManager getAssets(){return assets;}
            @Override public android.content.res.Resources getResources(){return resources;}
            // LocalizedActivity wraps its base for locale resources. Keep this graph-only
            // test in the same private sandbox instead of falling back to the inspector UID's root.
            @Override public android.content.Context createConfigurationContext(android.content.res.Configuration config){return this;}
        };
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Object l10n=loader.loadClass("com.rehab2.settings.L10n").getField("INSTANCE").get(null);invoke(l10n,"init",isolated);
        Object images=loader.loadClass("com.rehab2.aac.AacPatientImages").getField("INSTANCE").get(null);
        Object store=invoke(images,"store",isolated);String patient=(String)invoke(store,"currentPatientId");
        File catalog=new File(sandbox,"NovaRehab/data/aac_items.json");catalog.getParentFile().mkdirs();
        byte[] source;try(java.io.InputStream in=getContext().getAssets().open("legacy-route-fixture.json");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);source=out.toByteArray();}
        try(FileOutputStream out=new FileOutputStream(catalog)){out.write(source);}
        File original=new File(isolated.getNoBackupFilesDir(),"aac-patients/"+patient+"/originals/00000000-0000-4000-8000-000000000001.png");original.getParentFile().mkdirs();
        try(FileOutputStream out=new FileOutputStream(original)){out.write(new byte[]{1,2,3,4});}
        File index=new File(original.getParentFile().getParentFile(),"images.properties");
        try(FileOutputStream out=new FileOutputStream(index)){out.write("_version=1\nthank_you=00000000-0000-4000-8000-000000000001.png\n".getBytes("UTF-8"));}
        File gridFile=new File(index.getParentFile(),"grid-v4.properties");
        byte[] gridBytes=("_version=1\nenabled="+gridV4+"\n").getBytes("UTF-8");
        try(FileOutputStream out=new FileOutputStream(gridFile)){out.write(gridBytes);}
        check(((Boolean)invoke(store,"gridV4",patient))==gridV4,"Fixture grid mode mismatch");
        byte[] originalHash=digest(original),indexBytes=readAll(index);
        Object recovery=loader.loadClass("com.rehab2.aac.AacLegacyRouteRecovery").getField("INSTANCE").get(null);
        Object review=invoke(recovery,"prepare",isolated),plan=invoke(review,"getPlan");
        int linkCount=((java.util.List<?>)plan.getClass().getField("additions").get(plan)).size();
        check(linkCount>0&&linkCount<=19,"Expected bounded missing links only");
        check(((java.util.Set<?>)plan.getClass().getField("unresolved").get(plan)).isEmpty(),"Review leaves unresolved routes");
        java.util.List<?> base=(java.util.List<?>)invoke(review,"getCatalogue");
        invoke(recovery,"activate",isolated,review);
        check(java.util.Arrays.equals(source,readAll(catalog)),"Activation rewrote original catalogue");
        java.util.List<?> applied=(java.util.List<?>)invoke(recovery,"apply",isolated,base);
        check(applied.size()==base.size()&&!applied.equals(base),"No overlay or duplicate entries");
        Object graph=loader.loadClass("com.rehab2.aac.AacCatalogGraph").getField("INSTANCE").get(null);
        java.util.Set<?> reached=(java.util.Set<?>)invoke(graph,"reachable",applied);
        org.json.JSONArray historical;try(java.io.InputStream in=assets.open("NovaRehab/data/legacy-route-review.json");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);historical=new org.json.JSONObject(out.toString("UTF-8")).getJSONArray("ids");}
        for(int i=0;i<historical.length();i++)check(reached.contains(historical.getString(i)),"Historical route missing: "+historical.getString(i));
        // The editor and MainActivity have historically used different fallback catalogues.
        // Exercise the real main merge, not only the review's own graph.
        final Object[] main=new Object[1];final Throwable[] mainFailure=new Throwable[1];
        runOnMainSync(new Runnable(){public void run(){try{
            main[0]=loader.loadClass("com.rehab2.MainActivity").getDeclaredConstructor().newInstance();
            java.lang.reflect.Method attach=android.content.ContextWrapper.class.getDeclaredMethod("attachBaseContext",android.content.Context.class);
            attach.setAccessible(true);attach.invoke(main[0],isolated);
        }catch(Throwable failure){mainFailure[0]=failure;}}});
        if(mainFailure[0]!=null)throw new Exception("Main recovery fixture",mainFailure[0]);
        check(((android.content.Context)main[0]).getExternalFilesDir(null).equals(sandbox),"Main fixture escaped sandbox");
        check(((android.content.Context)main[0]).getNoBackupFilesDir().equals(isolated.getNoBackupFilesDir()),"Main private fixture escaped sandbox");
        try(java.io.InputStream in=((android.content.Context)main[0]).getAssets().open("NovaRehab/data/legacy-route-review.json")){check(in.read()>=0,"Main fixture assets missing");}
        java.lang.reflect.Method defaultsMethod=main[0].getClass().getDeclaredMethod("buildMainAacItems");defaultsMethod.setAccessible(true);
        java.util.List<?> defaults=(java.util.List<?>)defaultsMethod.invoke(main[0]);
        Object jsonLoader=loader.loadClass("com.rehab2.aac.AacLocalJsonLoader").getField("INSTANCE").get(null);
        java.util.List<?> loaded=(java.util.List<?>)invoke(jsonLoader,"loadItems",isolated,defaults);
        java.lang.reflect.Method mergeMain=main[0].getClass().getDeclaredMethod("mergeMainAacFallbackItems",java.util.List.class,java.util.List.class);mergeMain.setAccessible(true);
        java.util.List<?> mainCatalogue=(java.util.List<?>)mergeMain.invoke(main[0],defaults,loaded);
        java.util.Set<?> mainReached=(java.util.Set<?>)invoke(graph,"reachable",mainCatalogue);
        for(int i=0;i<historical.length();i++)check(mainReached.contains(historical.getString(i)),"Main fallback route missing: "+historical.getString(i));
        Object audit=loader.loadClass("com.rehab2.aac.AacEditorAudit").getField("INSTANCE").get(null);
        Object auditReport=invoke(audit,"report",isolated,"sl");
        java.util.List<?> auditProblems=(java.util.List<?>)invoke(auditReport,"getProblems");
        Object l10nAudit=loader.loadClass("com.rehab2.settings.L10n").getField("INSTANCE").get(null);
        String unreachableText=(String)invoke(l10nAudit,"text","screen.editor.60e7d6678f14","sl",java.lang.reflect.Array.newInstance(loader.loadClass("kotlin.Pair"),0));
        for(Object problem:auditProblems)check(!unreachableText.equals(invoke(problem,"getProblem"))||!mainReached.contains(invoke(problem,"getItemId")),"Audit reports a reachable item as lost");
        File state=new File(index.getParentFile(),"legacy-routes-v1.json");byte[] approved=readAll(state);
        org.json.JSONObject marker=new org.json.JSONObject(new String(approved,"UTF-8"));
        File backup=new File(index.getParentFile(),"backups/"+marker.getString("backup"));
        check(java.util.Arrays.equals(source,readAll(new File(backup,"0-aac_items.json"))),"Backup is not byte exact");
        boolean imageSaved=false;for(File f:backup.listFiles())if(f.getName().endsWith(original.getName()))imageSaved=java.util.Arrays.equals(digest(f),originalHash);
        check(imageSaved&&java.util.Arrays.equals(originalHash,digest(original))&&java.util.Arrays.equals(indexBytes,readAll(index)),"Personal source not backed up/preserved");
        // A changed layout mode must not inherit approval from another presentation graph.
        try(FileOutputStream out=new FileOutputStream(gridFile)){out.write(("_version=1\nenabled="+(!gridV4)+"\n").getBytes("UTF-8"));}
        check(base.equals(invoke(recovery,"apply",isolated,base)),"Changed grid accepted old approval");
        try(FileOutputStream out=new FileOutputStream(gridFile)){out.write(gridBytes);}
        check(applied.equals(invoke(recovery,"apply",isolated,base)),"Original grid approval did not recover");
        // A later edit invalidates approval instead of being overwritten.
        try(FileOutputStream out=new FileOutputStream(catalog)){out.write((new String(source,"UTF-8")+" ").getBytes("UTF-8"));}
        check(base.equals(invoke(recovery,"apply",isolated,base)),"Changed source accepted");
        boolean rejected=false;try{invoke(recovery,"activate",isolated,review);}catch(java.lang.reflect.InvocationTargetException expected){rejected=true;}
        check(rejected,"Stale review accepted");
        try(FileOutputStream out=new FileOutputStream(catalog)){out.write(source);}
        File backupCatalog=new File(backup,"0-aac_items.json");try(FileOutputStream out=new FileOutputStream(backupCatalog)){out.write(new byte[]{9});}
        check(base.equals(invoke(recovery,"apply",isolated,base)),"Corrupt backup accepted");
        try(FileOutputStream out=new FileOutputStream(backupCatalog)){out.write(source);}
        String other=(String)invoke(store,"createPatient");invoke(store,"selectPatient",other);
        check(base.equals(invoke(recovery,"apply",isolated,base)),"Another patient inherited routes");
        rejected=false;try{invoke(recovery,"activate",isolated,review);}catch(java.lang.reflect.InvocationTargetException expected){rejected=true;}
        check(rejected,"Another profile accepted old review");invoke(store,"selectPatient",patient);
        check(applied.equals(invoke(recovery,"apply",isolated,base)),"Approval not retained after return to patient");
        invoke(recovery,"disable",isolated);check(base.equals(invoke(recovery,"apply",isolated,base))&&!state.exists(),"Disable did not restore original routes");
        check(java.util.Arrays.equals(source,readAll(catalog))&&java.util.Arrays.equals(indexBytes,readAll(index))&&java.util.Arrays.equals(originalHash,digest(original)),"Rollback changed personal data");
        return "PASS installed APK: 58 routes, "+linkCount+" missing links, gridV4="+gridV4+", real main fallback graph and audit, verified private copies, immutable catalogue/images, stale source, corrupt backup, grid/patient switch and disable; isolated synthetic UID only";
    }
    private String testAacRecovery()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test sandbox required");
        final File sandbox=new File(getContext().getExternalFilesDir(null),"aac-recovery-"+java.util.UUID.randomUUID());
        check(sandbox.mkdirs(),"Cannot create own fixture");
        final android.content.res.AssetManager assets=getContext().createPackageContext("com.rehab2",0).getAssets();
        android.content.Context isolated=new android.content.ContextWrapper(getContext()) {
            @Override public File getExternalFilesDir(String type){return sandbox;}
            @Override public File getNoBackupFilesDir(){File f=new File(sandbox,"private");f.mkdirs();return f;}
            @Override public File getCacheDir(){File f=new File(sandbox,"cache");f.mkdirs();return f;}
            @Override public android.content.res.AssetManager getAssets(){return assets;}
        };
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Object l10n=loader.loadClass("com.rehab2.settings.L10n").getField("INSTANCE").get(null);invoke(l10n,"init",isolated);
        Object images=loader.loadClass("com.rehab2.aac.AacPatientImages").getField("INSTANCE").get(null);
        Object parser=loader.loadClass("com.rehab2.aac.AacLocalJsonLoader").getField("INSTANCE").get(null);
        java.lang.reflect.Method parse=parser.getClass().getDeclaredMethod("parseItem",org.json.JSONObject.class,int.class);parse.setAccessible(true);
        File legacy=new File(sandbox,"NovaRehab/icons/system/pain.png");check(legacy.getParentFile().mkdirs(),"Fixture icon directory");
        try(java.io.InputStream in=assets.open("NovaRehab/icons/system/pain.png");FileOutputStream out=new FileOutputStream(legacy)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
        byte[] before=digest(legacy);java.util.Set<String> used=new java.util.HashSet<>();Object eye=null;
        for(String id:new String[]{"eye","ear"}) {
            Object item=parse.invoke(parser,new org.json.JSONObject().put("id",id).put("labelSl",id).put("imagePath","system/pain.png").put("iconSource","SYSTEM"),0);
            if(id.equals("eye"))eye=item;
            File chosen=(File)invoke(images,"resolve",isolated,item);
            check(chosen!=null&&!chosen.equals(legacy)&&chosen.getCanonicalPath().startsWith(sandbox.getCanonicalPath()+File.separator),"Reviewed source not resolved safely: "+id);
            android.graphics.Bitmap decoded=android.graphics.BitmapFactory.decodeFile(chosen.getPath());
            check(decoded!=null&&decoded.getWidth()>0&&decoded.getHeight()>0,"Actual Android decoding failed: "+id);decoded.recycle();
            check(used.add(java.util.Arrays.toString(digest(chosen))),"Different concepts use same image");
            byte[] repaired=digest(chosen);check(chosen.delete(),"Cannot remove own derived fixture");
            File again=(File)invoke(images,"resolve",isolated,item);
            check(again!=null&&java.util.Arrays.equals(repaired,digest(again)),"Missing derived file not recovered in same process");
            check(java.util.Arrays.equals(before,digest(legacy)),"Legacy original changed");
            for(String flag:new String[]{"userEdited","locked","translationManualOverride"}) {
                Object protectedItem=parse.invoke(parser,new org.json.JSONObject().put("id",id).put("imagePath","system/pain.png").put("iconSource","SYSTEM").put(flag,true),0);
                Object recovery=loader.loadClass("com.rehab2.aac.AacSystemImageRecovery").getField("INSTANCE").get(null);
                check(invoke(recovery,"reviewed",isolated,protectedItem)==null,"Protected image changed: "+flag);
            }
        }
        // Old catalogues also predate the paths accepted by the gender selector.
        // Verify every eligible legacy mapping in both patient settings, in our UID only.
        String recoveryJson;
        try(java.io.InputStream in=assets.open("NovaRehab/data/aac_verified_recovery.json");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()) {
            byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);recoveryJson=out.toString("UTF-8");
        }
        org.json.JSONObject recoveryRows=new org.json.JSONObject(recoveryJson).getJSONObject("entries");
        Object voiceSettings=loader.loadClass("com.rehab2.aac.AacPatientVoiceSettings").getField("INSTANCE").get(null);
        Object homeLayout=loader.loadClass("com.rehab2.aac.AacHomeLayout").getField("INSTANCE").get(null);
        java.util.Collection<?> homeIds=(java.util.Collection<?>)invoke(homeLayout,"getIds");int historicalCount=0;
        for(String gender:new String[]{"FEMALE","MALE"}) {
            invoke(voiceSettings,"saveGender",isolated,gender);
            check(Boolean.valueOf(gender.equals("MALE")).equals(invoke(voiceSettings,"male",isolated)),"Fixture gender not applied");
            java.util.Iterator<String> keys=recoveryRows.keys();
            while(keys.hasNext()) {
                String id=keys.next();if(homeIds.contains(id))continue;
                org.json.JSONObject row=recoveryRows.getJSONObject(id);
                java.util.Iterator<String> paths=row.getJSONObject("legacySources").keys();
                while(paths.hasNext()) {
                String oldPath=paths.next();
                File old=new File(sandbox,"NovaRehab/icons/"+oldPath);
                if(!old.isFile())try(java.io.InputStream in=assets.open("NovaRehab/icons/"+oldPath);FileOutputStream out=new FileOutputStream(old)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
                byte[] originalHash=digest(old);
                Object item=parse.invoke(parser,new org.json.JSONObject().put("id",id).put("imagePath",oldPath).put("iconSource","SYSTEM"),0);
                File chosen=(File)invoke(images,"resolve",isolated,item);
                org.json.JSONObject variant=row.has("genderVariants")?row.getJSONObject("genderVariants").getJSONObject(gender.toLowerCase(java.util.Locale.ROOT)):null;
                String expected=variant==null?row.getString("reviewedSha256"):variant.getString("sha256");
                check(chosen!=null,"Missing legacy recovery: "+id);
                StringBuilder hex=new StringBuilder();for(byte b:digest(chosen))hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                check(expected.equals(hex.toString()),"Wrong legacy/gender image: "+id+" "+gender);
                android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inSampleSize=8;
                android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeFile(chosen.getPath(),options);
                check(bitmap!=null,"Unreadable recovered image: "+id);bitmap.recycle();
                check(java.util.Arrays.equals(originalHash,digest(old)),"Legacy source modified: "+id);historicalCount++;
                }
            }
        }
        invoke(voiceSettings,"saveGender",isolated,"FEMALE");
        check(historicalCount>600,"Historical mappings not fully tested");
        // A private binding must remain first priority over every reviewed system fallback.
        Object store=invoke(images,"store",isolated);String patient=(String)invoke(store,"currentPatientId");
        android.graphics.Bitmap photo=android.graphics.Bitmap.createBitmap(40,40,android.graphics.Bitmap.Config.ARGB_8888);photo.eraseColor(0xff336699);
        java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();check(photo.compress(android.graphics.Bitmap.CompressFormat.PNG,100,data),"Synthetic photo");photo.recycle();
        Class<?> validatorType=loader.loadClass("com.rehab2.patient.PatientImageStore$Validator");
        Object validator=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{validatorType},new java.lang.reflect.InvocationHandler(){
            @Override public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] arguments){return true;}
        });
        File original=(File)invoke(store,"importImage",patient,"eye","png",new java.io.ByteArrayInputStream(data.toByteArray()),validator);
        byte[] personalBefore=digest(original);File selected=(File)invoke(images,"resolve",isolated,eye);
        android.graphics.Bitmap selectedBitmap=android.graphics.BitmapFactory.decodeFile(selected.getPath());
        check(selectedBitmap!=null&&selectedBitmap.getPixel(selectedBitmap.getWidth()/2,selectedBitmap.getHeight()/2)==0xff336699,"Private photo lost priority");selectedBitmap.recycle();
        check(java.util.Arrays.equals(personalBefore,digest(original)),"Private original changed");
        // Decode the complete installed starter catalogue, not just the two reported examples.
        Object starter=loader.loadClass("com.rehab2.aac.AacStarterContentV1").getField("INSTANCE").get(null);
        java.util.List<?> catalogue=(java.util.List<?>)invoke(starter,"items");int decodedCount=0;
        for(Object item:catalogue){
            File chosen=(File)invoke(images,"resolve",isolated,item);
            check(chosen!=null&&chosen.isFile(),"Missing starter image: "+invoke(item,"getId"));
            android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inSampleSize=8;
            android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeFile(chosen.getPath(),options);
            check(bitmap!=null,"Undecodable starter image: "+invoke(item,"getId"));bitmap.recycle();decodedCount++;
        }
        check(decodedCount>=479,"Incomplete catalogue audit");
        Object audit=loader.loadClass("com.rehab2.aac.AacImageAudit").getField("INSTANCE").get(null);
        Object textOnly=parse.invoke(parser,new org.json.JSONObject().put("id","synthetic_text_only").put("imagePath","").put("userEdited",true),0);
        check(((java.util.Set<?>)invoke(audit,"inspect",isolated,textOnly)).isEmpty(),"Intentional text-only icon diagnosed as missing source");
        File invalid=new File(sandbox,"invalid.png");try(FileOutputStream output=new FileOutputStream(invalid)){output.write(new byte[]{1,2,3});}
        check(Boolean.FALSE.equals(invoke(audit,"readable",invalid)),"Invalid image accepted");
        check(original.delete(),"Remove synthetic private source fixture only");
        java.util.Set<?> issues=(java.util.Set<?>)invoke(audit,"inspect",isolated,eye);
        check(issues.toString().contains("PERSONAL_SOURCE_UNAVAILABLE"),"Missing personal source was concealed by system fallback");
        Object editorAudit=loader.loadClass("com.rehab2.aac.AacEditorAudit").getField("INSTANCE").get(null);
        Object report=invoke(editorAudit,"report",isolated,"sl");
        check(invoke(report,"getPersonalCount")==null,"Missing private original falsely reported as a complete index");
        check(invoke(report,"getProblems").toString().contains("PERSONAL_INDEX_UNAVAILABLE"),"Incomplete private index hidden from audit");
        return "PASS: installed resolver, Android decoding of "+decodedCount+" starter images, "+historicalCount+" historical/gender recovery checks, distinct eye/ear, same-process recovery, edit guards, personal priority, immutable originals, corrupt-image detection and missing personal-source diagnosis. Synthetic fixtures in own UID only.";
    }
    private byte[] digest(File file)throws Exception{
        java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256");
        try(java.io.InputStream in=new java.io.FileInputStream(file)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}return d.digest();
    }
    private byte[] syntheticWav(int frequency){
        int rate=16000,count=3200;java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(44+count*2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        try{b.put("RIFF".getBytes("US-ASCII")).putInt(36+count*2).put("WAVEfmt ".getBytes("US-ASCII")).putInt(16).putShort((short)1).putShort((short)1)
            .putInt(rate).putInt(rate*2).putShort((short)2).putShort((short)16).put("data".getBytes("US-ASCII")).putInt(count*2);
        }catch(Exception e){throw new RuntimeException(e);}
        for(int i=0;i<count;i++)b.putShort((short)(Math.sin(i*2*Math.PI*frequency/rate)*3000));return b.array();
    }
    /** Real installed renderer and codecs, but only synthetic files in the inspector's private UID. */
    private String testCallSpeech()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test sandbox required");
        final ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        final Object unit=loader.loadClass("kotlin.Unit").getField("INSTANCE").get(null);
        Class<?> f0=loader.loadClass("kotlin.jvm.functions.Function0");final Class<?> f3=loader.loadClass("kotlin.jvm.functions.Function3");
        final java.util.concurrent.atomic.AtomicBoolean owner=new java.util.concurrent.atomic.AtomicBoolean(true);
        Object current=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{f0},new java.lang.reflect.InvocationHandler(){public Object invoke(Object p,java.lang.reflect.Method m,Object[] a){return owner.get();}});
        Object always=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{f0},new java.lang.reflect.InvocationHandler(){public Object invoke(Object p,java.lang.reflect.Method m,Object[] a){return true;}});
        Object l10n=loader.loadClass("com.rehab2.settings.L10n").getField("INSTANCE").get(null);invoke(l10n,"init",getContext());
        Object voiceSettings=loader.loadClass("com.rehab2.aac.AacPatientVoiceSettings").getField("INSTANCE").get(null);invoke(voiceSettings,"bind",getContext());
        String voice=(String)invoke(voiceSettings,"voice",getContext(),false);
        Object config=invoke(loader.loadClass("com.rehab2.aac.AacSpeechApiConfig").getField("Companion").get(null),"read",getContext());
        check(!(Boolean)invoke(config,"isOpenAiEnabled"),"Synthetic renderer test must not use a real API key");
        double speed=(Double)invoke(voiceSettings,"speed",getContext());
        Object cache=loader.loadClass("com.rehab2.aac.AacSpeechCache").getConstructor(android.content.Context.class).newInstance(getContext());
        Object prepare=loader.loadClass("com.rehab2.aac.SpeechPlaybackPreparation").getField("INSTANCE").get(null);
        Object factory=loader.loadClass("com.rehab2.aac.DraftContent").getField("INSTANCE").get(null);
        final Object item=invoke(factory,"toItem",new org.json.JSONObject().put("id","water").put("labelSl","VODA"));
        for(String key:new String[]{"userEdited","locked","translationManualOverride"}){java.lang.reflect.Field f=item.getClass().getDeclaredField(key);f.setAccessible(true);f.set(item,false);}
        java.lang.reflect.Field meaning=item.getClass().getDeclaredField("meaningId");meaning.setAccessible(true);meaning.set(item,"drink.water");
        Object selections=loader.loadClass("com.rehab2.calls.CallSpeechSelection").getField("Companion").get(null);
        final java.util.Map<String,String> words=new java.util.HashMap<>();final java.util.Map<String,File> audio=new java.util.HashMap<>();final java.util.Map<String,byte[]> fingerprints=new java.util.HashMap<>();
        android.content.Context resources=getContext().createPackageContext("com.rehab2",0);
        for(String lang:new String[]{"sl","uk"}){
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();try(java.io.InputStream in=resources.getAssets().open("localization/"+lang+".json")){byte[] b=new byte[8192];int n;while((n=in.read(b))>0)bytes.write(b,0,n);}
            String text=new org.json.JSONObject(bytes.toString("UTF-8")).getString("content.starter.water.speech");words.put(lang,text);
            File source=(File)invoke(cache,"saveGeneratedSpeech",text,lang,voice,speed,syntheticWav(lang.equals("sl")?440:660),false);check(source!=null,"Synthetic cached audio rejected");
            File ready=(File)invoke(prepare,"prepare",getContext(),source,always);audio.put(lang,ready);fingerprints.put(lang,digest(ready));
        }
        check(!java.util.Arrays.equals(fingerprints.get("sl"),fingerprints.get("uk")),"Test assets must differ, not only labels");
        final Object renderer=loader.loadClass("com.rehab2.calls.CallSpeechRenderer").getConstructor(android.content.Context.class,File.class,f0)
            .newInstance(getContext(),new File(getContext().getCacheDir(),"synthetic-call-speech"),current);
        final java.util.List<Object[]> received=java.util.Collections.synchronizedList(new java.util.ArrayList<Object[]>());
        final Throwable[] error=new Throwable[1];
        try {
            for(String source:new String[]{"sl","uk"})for(String heard:new String[]{"sl","uk"}){
                final Object selection=invoke(selections,"create",words.get(source),source,item);
                received.clear();final java.util.concurrent.CountDownLatch latch=new java.util.concurrent.CountDownLatch(1);
                final Object callback=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{f3},new java.lang.reflect.InvocationHandler(){public Object invoke(Object p,java.lang.reflect.Method m,Object[] a){received.add(a);latch.countDown();return unit;}});
                final String target=heard;final File original=audio.get(source);
                runOnMainSync(new Runnable(){public void run(){try{invoke(renderer,"render",selection,false,target,original,.75f,callback);}catch(Throwable e){error[0]=e;latch.countDown();}}});
                check(latch.await(10,java.util.concurrent.TimeUnit.SECONDS),"Cached translated speech timed out");if(error[0]!=null)throw new RuntimeException(error[0]);
                Thread.sleep(100);check(received.size()==1,"Duplicate render delivery");Object[] value=received.get(0);
                check(invoke(value[1],"getLanguage").equals(heard)&&invoke(value[1],"getText").equals(words.get(heard)),"Actual remote speech has wrong language/text");
                check(!(Boolean)invoke(value[1],"getOriginalFallback"),"Known cached language fell back");
                check(Math.abs(((Number)value[2]).floatValue()-(source.equals(heard)?.75f:1f))<.001f,"Original rate lost or translated rate applied twice");
                check(java.util.Arrays.equals(digest((File)value[0]),fingerprints.get(heard)),"Flag changed but actual audio did not");
                check(java.util.Arrays.equals(digest(original),fingerprints.get(source)),"Source speech modified");
            }
            final Object personal=invoke(selections,"create","Ім’я лишається оригінальним.","uk",null);
            received.clear();final Object capture=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{f3},new java.lang.reflect.InvocationHandler(){public Object invoke(Object p,java.lang.reflect.Method m,Object[] a){received.add(a);return unit;}});
            runOnMainSync(new Runnable(){public void run(){try{invoke(renderer,"render",personal,false,"sl",audio.get("uk"),1.25f,capture);}catch(Throwable e){error[0]=e;}}});
            check(error[0]==null&&received.size()==1,"Missing personal translation did not retain original");
            check(invoke(received.get(0)[1],"getLanguage").equals("uk")&&(Boolean)invoke(received.get(0)[1],"getOriginalFallback"),"Personal original mislabeled");
            check(Math.abs(((Number)received.get(0)[2]).floatValue()-1.25f)<.001f,"Personal original fallback lost speed");
            final Object selected=invoke(selections,"create",words.get("sl"),"sl",item);received.clear();
            runOnMainSync(new Runnable(){public void run(){try{invoke(renderer,"render",selected,false,"uk",audio.get("sl"),.75f,capture);invoke(renderer,"cancel");}catch(Throwable e){error[0]=e;}}});
            Thread.sleep(700);check(error[0]==null&&received.isEmpty(),"Cancelled translated file still delivered");
            owner.set(false);runOnMainSync(new Runnable(){public void run(){try{invoke(renderer,"render",selected,false,"sl",audio.get("sl"),.75f,capture);}catch(Throwable e){error[0]=e;}}});
            check(error[0]==null&&received.isEmpty(),"Old patient/profile delivered speech");
        }finally{runOnMainSync(new Runnable(){public void run(){try{invoke(renderer,"close");}catch(Exception ignored){}}});}
        return "PASS: actual Android renderer, SL/SL SL/UK UK/SL UK/UK with distinct cached synthetic waveforms; selected file hashes, original/fallback rate preserved, translated rate 1 (no double speed), one delivery, cancellation and profile guard. No real voice, credentials, microphone or patient data used; pronunciation and physical sound remain unverified.";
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
    /** Uses only this test APK's sandbox and Keystore, never the patient's application data. */
    private String testDatabase()throws Exception {
        check((getContext().getPackageName().equals("com.novarehab.ui850")||getContext().getPackageName().equals("com.rehab2.cdprobe")),"Test sandbox required");
        String apk=getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir;
        ClassLoader loader=new dalvik.system.PathClassLoader(apk,getClass().getClassLoader());
        Class<?> type=loader.loadClass("com.rehab2.data.RehabDatabase");
        Object db=type.getConstructor(android.content.Context.class).newInstance(getContext());
        java.lang.reflect.Method number=type.getMethod("number",String.class), list=type.getMethod("list",String.class,String.class),
            put=type.getMethod("put",String.class,String.class,String.class,long.class,org.json.JSONObject.class),
            snapshot=type.getMethod("snapshot",String.class),restore=type.getMethod("restore",org.json.JSONObject.class);
        String a=java.util.UUID.randomUUID().toString(),b=java.util.UUID.randomUUID().toString();
        long n=((Number)number.invoke(db,a)).longValue();check(n==((Number)number.invoke(db,a)).longValue(),"Stable number");
        check(((Number)number.invoke(db,b)).longValue()==n+1,"Sequential stable numbers without gaps on read");
        org.json.JSONObject value=new org.json.JSONObject().put("synthetic_secret","TEST_ONLY_NO_PATIENT").put("actualMs",1234);
        check(((Number)put.invoke(db,a,"session","s1",0L,value)).longValue()==1,"First revision");
        check(((java.util.List<?>)list.invoke(db,b,"session")).isEmpty(),"Cross-patient leak");
        boolean rejected=false;try{put.invoke(db,a,"session","s1",0L,value);}catch(java.lang.reflect.InvocationTargetException e){rejected=true;}check(rejected,"Stale revision rejected");
        org.json.JSONObject saved=(org.json.JSONObject)snapshot.invoke(db,a);restore.invoke(db,saved);check(((java.util.List<?>)list.invoke(db,a,"session")).size()==1,"Idempotent restore");
        org.json.JSONObject conflict=new org.json.JSONObject(saved.toString());conflict.getJSONArray("session").getJSONObject(0).getJSONObject("value").put("actualMs",9999);
        rejected=false;try{restore.invoke(db,conflict);}catch(java.lang.reflect.InvocationTargetException e){rejected=true;}check(rejected,"Conflicting restore rejected");
        check(((org.json.JSONObject)snapshot.invoke(db,a)).toString().equals(saved.toString()),"Failed restore rolls back");
        ((android.database.sqlite.SQLiteOpenHelper)db).close();
        File file=new File(getContext().getNoBackupFilesDir(),"rehab-private-v1.db");
        byte[] raw=new byte[(int)file.length()];try(java.io.FileInputStream in=new java.io.FileInputStream(file)){int offset=0,r;while(offset<raw.length&&(r=in.read(raw,offset,raw.length-offset))>0)offset+=r;}
        check(!new String(raw,"ISO-8859-1").contains("TEST_ONLY_NO_PATIENT"),"Plaintext payload leaked to database");
        db=type.getConstructor(android.content.Context.class).newInstance(getContext());
        check(((org.json.JSONObject)snapshot.invoke(db,a)).toString().equals(saved.toString()),"Reopen/decrypt failed");
        ((android.database.sqlite.SQLiteOpenHelper)db).close();
        return "PASS: real Android Keystore AES-GCM, encrypted SQLite, stable numbers, profile isolation, stale revisions, idempotent and transactional restore, reopen. Synthetic inspector sandbox only.";
    }
    /** Real installed learning repository, two synthetic patients, inspector's own UID and Keystore. */
    private String syntheticProfile(ClassLoader loader,String language)throws Exception {
        // Settings defaults read the existing profile document. Register a real synthetic profile
        // in this inspector's UID, not an arbitrary unregistered UUID or the patient's storage.
        Object images=loader.loadClass("com.rehab2.aac.AacPatientImages").getField("INSTANCE").get(null);
        Object profiles=images.getClass().getMethod("profiles",android.content.Context.class).invoke(images,getContext());
        byte[] data=new org.json.JSONObject().put("firstName","SYNTHETIC").put("primaryLanguage",language).toString().getBytes("UTF-8");
        return (String)profiles.getClass().getMethod("createPatient",byte[].class).invoke(profiles,(Object)data);
    }
    private String testLearning()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850")||getContext().getPackageName().equals("com.rehab2.cdprobe"),"Test sandbox required");
        String apk=getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir;
        ClassLoader loader=new dalvik.system.PathClassLoader(apk,getClass().getClassLoader());
        Class<?> type=loader.loadClass("com.rehab2.rehabilitation.LearningRepository");Object repo=type.getConstructor(android.content.Context.class).newInstance(getContext());
        java.lang.reflect.Method save=type.getMethod("saveSettings",String.class,org.json.JSONObject.class),settings=type.getMethod("settings",String.class),
            write=type.getMethod("writeResult",String.class,String.class,org.json.JSONObject.class),results=type.getMethod("results",String.class),
            proposal=type.getMethod("proposal",String.class,String.class,String.class,org.json.JSONObject.class),close=type.getMethod("close");
        String a=syntheticProfile(loader,"sl"),b=syntheticProfile(loader,"sl");
        org.json.JSONObject cfg=new org.json.JSONObject().put("enabled",true).put("instructionLanguage","uk").put("wordLanguage","uk").put("level",2).put("maximum",4).put("rounds",3).put("minutes",10).put("manual",false).put("responseDelayMs",300).put("suggestionMinutes",0).put("source","synth").put("voice","").put("controlHand","left");
        save.invoke(repo,a,cfg);org.json.JSONObject cfgB=new org.json.JSONObject(cfg.toString()).put("wordLanguage","sl").put("instructionLanguage","sl").put("controlHand","right");save.invoke(repo,b,cfgB);
        check(((org.json.JSONObject)settings.invoke(repo,a)).getString("wordLanguage").equals("uk"),"A language");check(((org.json.JSONObject)settings.invoke(repo,b)).getString("wordLanguage").equals("sl"),"B language");
        org.json.JSONObject event=new org.json.JSONObject().put("module","learning").put("exercise","objects_same_image").put("language","uk").put("level",2).put("correct",3).put("incorrect",0).put("help",0).put("repeats",0).put("outcome","ACTIVE").put("generation",4).put("sequence",1).put("at",1000);
        for(int i=0;i<3;i++){org.json.JSONObject done=new org.json.JSONObject(event.toString()).put("outcome","COMPLETED").put("at",1000+i);check((Boolean)write.invoke(repo,a,"finished_"+i,done),"Save result");check((Boolean)write.invoke(repo,a,"finished_"+i,done),"Idempotent result");check(!(Boolean)write.invoke(repo,a,"finished_"+i,event),"Terminal replay blocked");}
        check(((java.util.List<?>)results.invoke(repo,a)).size()==3,"Duplicate results");check(((java.util.List<?>)results.invoke(repo,b)).isEmpty(),"Cross-patient results");
        Object p=proposal.invoke(repo,a,"objects_same_image","uk",cfg);check(p.getClass().getField("level").getInt(p)==3,"Independent progress");
        p=proposal.invoke(repo,a,"objects_same_image","sl",cfg);check(p.getClass().getField("level").getInt(p)==2,"Cross-language progress");p=proposal.invoke(repo,b,"objects_same_image","sl",cfgB);check(p.getClass().getField("level").getInt(p)==2,"Cross-patient progress");
        check((Boolean)write.invoke(repo,a,"paused",event),"Active write");org.json.JSONObject paused=new org.json.JSONObject(event.toString()).put("outcome","PAUSED").put("generation",5).put("sequence",2);
        check((Boolean)write.invoke(repo,a,"paused",paused),"Pause write");check(!(Boolean)write.invoke(repo,a,"paused",event),"Stale generation blocked");
        org.json.JSONObject newer=new org.json.JSONObject(paused.toString()).put("sequence",3);check((Boolean)write.invoke(repo,a,"paused",newer),"New sequence");check(!(Boolean)write.invoke(repo,a,"paused",paused),"Stale sequence blocked");
        type.getMethod("recover",String.class).invoke(repo,a);check(((java.util.List<?>)results.invoke(repo,a)).size()==4,"Pause retained");
        File gallery=new File(getContext().getNoBackupFilesDir(),"patient-gallery/"+a);gallery.mkdirs();File source=new File(gallery,"synthetic.jpg");
        android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(120,80,android.graphics.Bitmap.Config.ARGB_8888);image.eraseColor(0xff336699);try(FileOutputStream out=new FileOutputStream(source)){image.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,out);}image.recycle();byte[] before=digest(source);
        java.lang.reflect.Method add=type.getMethod("addPhoto",String.class,File.class,String.class,String.class,String.class),photos=type.getMethod("photos",String.class);
        String photo=(String)add.invoke(repo,a,source,"TEST_PRIVATE_PHOTO","ТЕСТ","water");check(java.util.Arrays.equals(before,digest(source)),"Gallery original changed");check(((java.util.List<?>)photos.invoke(repo,b)).isEmpty(),"Cross-patient photo");
        boolean rejected=false;try{add.invoke(repo,b,source,"test","test","water");}catch(java.lang.reflect.InvocationTargetException e){rejected=true;}check(rejected,"Wrong gallery owner accepted");
        type.getMethod("removePhoto",String.class,String.class).invoke(repo,a,photo);check(((java.util.List<?>)photos.invoke(repo,a)).isEmpty()&&source.isFile()&&java.util.Arrays.equals(before,digest(source)),"Removal must retain original");
        close.invoke(repo);repo=type.getConstructor(android.content.Context.class).newInstance(getContext());check(((java.util.List<?>)results.invoke(repo,a)).size()==4,"Offline reopen lost results");check(((org.json.JSONObject)settings.invoke(repo,b)).getString("controlHand").equals("right"),"Profile configuration changed");close.invoke(repo);
        File db=new File(getContext().getNoBackupFilesDir(),"rehab-private-v1.db");byte[] raw=new byte[(int)db.length()];try(java.io.FileInputStream in=new java.io.FileInputStream(db)){int offset=0,n;while(offset<raw.length&&(n=in.read(raw,offset,raw.length-offset))>0)offset+=n;}check(!new String(raw,"ISO-8859-1").contains("TEST_PRIVATE_PHOTO"),"Unencrypted content");
        return "PASS: installed learning repository; two synthetic SL/UK profiles, left/right configuration, separate progress, adaptation, idempotent/terminal/stale writes, pause, offline reopen, immutable private-gallery work copy, owner rejection and encrypted content. No real patient records accessed.";
    }
    private String testGames()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test sandbox required");
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Object repo=loader.loadClass("com.rehab2.rehabilitation.LearningRepository").getConstructor(android.content.Context.class).newInstance(getContext());
        String a=syntheticProfile(loader,"sl"),b=syntheticProfile(loader,"uk"),id=java.util.UUID.randomUUID().toString();
        Object db=invoke(repo,"getDb");Object store=loader.loadClass("com.rehab2.settings.SettingsStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        Object snapshot=invoke(store,"read",a);org.json.JSONObject defaults=(org.json.JSONObject)invoke(snapshot,"getValues");
        check(!defaults.getBoolean("gamesEnabled")&&defaults.getInt("memoryPairs")==2&&!defaults.getBoolean("automaticFall"),"Game defaults must be voluntary and untimed");
        java.util.Map<String,String> values=new java.util.LinkedHashMap<>();values.put("games.gamesEnabled","true");values.put("games.memoryPairs","4");values.put("learning.level","3");
        String transaction=java.util.UUID.randomUUID().toString();invoke(store,"save",a,invoke(snapshot,"getRevision"),values,"manual","local_pin","",transaction);
        check(((java.util.List<?>)invoke(store,"history",a)).size()==1,"Atomic game settings history");
        Object after=invoke(store,"read",a);check(((org.json.JSONObject)invoke(after,"getValues")).getInt("memoryPairs")==4,"Game setting lost");
        check(!((org.json.JSONObject)invoke(invoke(store,"read",b),"getValues")).getBoolean("gamesEnabled"),"Other patient enabled");
        invoke(store,"rollback",a,transaction,invoke(after,"getRevision"));
        check(!((org.json.JSONObject)invoke(invoke(store,"read",a),"getValues")).getBoolean("gamesEnabled"),"Rollback game settings");
        Object game=loader.loadClass("com.rehab2.rehabilitation.MemoryGame").getConstructor(int.class,long.class).newInstance(2,7L);
        invoke(game,"choose",0);
        org.json.JSONObject event=new org.json.JSONObject().put("module","games").put("patient",a).put("session",id).put("exercise","memory").put("language","sl")
            .put("level",2).put("at",1000).put("help",0).put("pauses",0).put("durationMs",1200).put("outcome","ACTIVE").put("sequence",1).put("generation",3).put("game",invoke(game,"snapshot"));
        check((Boolean)invoke(repo,"writeGameResult",a,id,event),"Game save");check((Boolean)invoke(repo,"writeGameResult",a,id,event),"Idempotent game save");
        check(((java.util.List<?>)invoke(repo,"results",a)).isEmpty(),"Games contaminated learning adaptation");
        check(((java.util.List<?>)invoke(repo,"gameResults",b)).isEmpty(),"Cross-patient game results");
        org.json.JSONObject paused=new org.json.JSONObject(event.toString()).put("outcome","PAUSED").put("sequence",2).put("generation",4).put("pauses",1);
        check((Boolean)invoke(repo,"writeGameResult",a,id,paused),"Game pause");check(!(Boolean)invoke(repo,"writeGameResult",a,id,event),"Old game writer accepted");
        invoke(repo,"close");repo=loader.loadClass("com.rehab2.rehabilitation.LearningRepository").getConstructor(android.content.Context.class).newInstance(getContext());
        java.util.List<?> rows=(java.util.List<?>)invoke(repo,"gameResults",a);check(rows.size()==1,"Offline reopen game count");
        org.json.JSONObject saved=(org.json.JSONObject)invoke(rows.get(0),"getValue");check(saved.getLong("durationMs")==1200&&saved.getJSONObject("game").getJSONArray("open").getInt(0)==0,"Paused progress lost");
        org.json.JSONObject stopped=new org.json.JSONObject(saved.toString()).put("outcome","STOPPED").put("sequence",3).put("generation",5);
        check((Boolean)invoke(repo,"writeGameResult",a,id,stopped),"Stop recorded");check(!(Boolean)invoke(repo,"writeGameResult",a,id,paused),"Stopped game reopened by stale callback");
        boolean rejected=false;try{invoke(repo,"writeGameResult",b,id,stopped);}catch(Exception e){rejected=true;}check(rejected,"Wrong game owner accepted");
        rejected=false;try{invoke(repo,"writeResult",a,id,new org.json.JSONObject(stopped.toString()).put("module","learning"));}catch(Exception e){rejected=true;}check(rejected,"Result module collision accepted");
        String sortingId=java.util.UUID.randomUUID().toString();
        Object sorting=loader.loadClass("com.rehab2.rehabilitation.SortingGame").getConstructor(int.class,long.class).newInstance(2,7L);
        invoke(sorting,"choose",invoke(sorting,"getTarget"));
        org.json.JSONObject sortingValue=new org.json.JSONObject(event.toString()).put("session",sortingId).put("exercise","sorting").put("game",invoke(sorting,"snapshot"));
        check((Boolean)invoke(repo,"writeGameResult",a,sortingId,sortingValue),"Sorting save");
        invoke(repo,"close");repo=loader.loadClass("com.rehab2.rehabilitation.LearningRepository").getConstructor(android.content.Context.class).newInstance(getContext());
        rows=(java.util.List<?>)invoke(repo,"gameResults",a);check(rows.size()==2,"Sorting offline reopen count");
        boolean foundSorting=false;for(Object row:rows){org.json.JSONObject v=(org.json.JSONObject)invoke(row,"getValue");if(v.optString("exercise").equals("sorting")){foundSorting=true;check(v.getJSONObject("game").getBoolean("solved")&&v.getJSONObject("game").getInt("stage")==0,"Sorting lost explicit Next barrier");}}
        check(foundSorting,"Sorting missing after reopen");
        org.json.JSONObject sortingStop=new org.json.JSONObject(sortingValue.toString()).put("sequence",2).put("generation",4).put("outcome","STOPPED");
        check((Boolean)invoke(repo,"writeGameResult",a,sortingId,sortingStop)&&!(Boolean)invoke(repo,"writeGameResult",a,sortingId,sortingValue),"Sorting terminal callback");
        check(((java.util.List<?>)invoke(repo,"gameResults",b)).isEmpty()&&((java.util.List<?>)invoke(repo,"results",a)).isEmpty(),"Sorting mixed owners or learning evidence");
        String gardenId=java.util.UUID.randomUUID().toString();
        Object garden=loader.loadClass("com.rehab2.rehabilitation.GardenGame").getConstructor(int.class).newInstance(2);
        invoke(garden,"select",1);invoke(garden,"care",1);invoke(garden,"care",0);
        org.json.JSONObject gardenValue=new org.json.JSONObject(event.toString()).put("session",gardenId).put("exercise","garden").put("game",invoke(garden,"snapshot"));
        check((Boolean)invoke(repo,"writeGameResult",a,gardenId,gardenValue),"Garden save");
        invoke(repo,"close");repo=loader.loadClass("com.rehab2.rehabilitation.LearningRepository").getConstructor(android.content.Context.class).newInstance(getContext());
        rows=(java.util.List<?>)invoke(repo,"gameResults",a);check(rows.size()==3,"Garden offline count");
        boolean foundGarden=false;for(Object row:rows){org.json.JSONObject v=(org.json.JSONObject)invoke(row,"getValue");if(v.optString("exercise").equals("garden")){foundGarden=true;org.json.JSONObject state=v.getJSONObject("game");check(state.getInt("selection")==1&&state.getJSONArray("stages").getInt(1)==1&&state.getJSONArray("stages").getInt(0)==0&&state.getInt("otherActions")==1,"Garden sequence lost");}}
        check(foundGarden,"Garden not persisted");
        org.json.JSONObject gardenStop=new org.json.JSONObject(gardenValue.toString()).put("sequence",2).put("generation",4).put("outcome","STOPPED");
        check((Boolean)invoke(repo,"writeGameResult",a,gardenId,gardenStop)&&!(Boolean)invoke(repo,"writeGameResult",a,gardenId,gardenValue),"Garden terminal writer");
        check(((java.util.List<?>)invoke(repo,"gameResults",b)).isEmpty()&&((java.util.List<?>)invoke(repo,"results",a)).isEmpty(),"Garden polluted owner/learning results");
        String coffeeId=java.util.UUID.randomUUID().toString();
        Object coffee=loader.loadClass("com.rehab2.rehabilitation.CoffeeGame").getConstructor(int.class).newInstance(2);
        invoke(coffee,"choose",0);invoke(coffee,"choose",1);invoke(coffee,"next");
        org.json.JSONObject coffeeValue=new org.json.JSONObject(event.toString()).put("session",coffeeId).put("exercise","coffee").put("game",invoke(coffee,"snapshot"));
        check((Boolean)invoke(repo,"writeGameResult",a,coffeeId,coffeeValue),"Coffee plan save");
        invoke(repo,"close");repo=loader.loadClass("com.rehab2.rehabilitation.LearningRepository").getConstructor(android.content.Context.class).newInstance(getContext());
        rows=(java.util.List<?>)invoke(repo,"gameResults",a);check(rows.size()==4,"Coffee plan offline count");
        boolean foundCoffee=false;for(Object row:rows){org.json.JSONObject v=(org.json.JSONObject)invoke(row,"getValue");if(v.optString("exercise").equals("coffee")){foundCoffee=true;org.json.JSONObject state=v.getJSONObject("game");check(state.getInt("step")==1&&state.getJSONArray("choices").getInt(0)==1&&state.getInt("selections")==2&&state.getInt("revisions")==1&&!state.getBoolean("complete"),"Coffee plan changed after restart");}}
        check(foundCoffee,"Coffee plan missing");
        org.json.JSONObject coffeeStop=new org.json.JSONObject(coffeeValue.toString()).put("sequence",2).put("generation",4).put("outcome","STOPPED");
        check((Boolean)invoke(repo,"writeGameResult",a,coffeeId,coffeeStop)&&!(Boolean)invoke(repo,"writeGameResult",a,coffeeId,coffeeValue),"Coffee terminal writer");
        check(((java.util.List<?>)invoke(repo,"gameResults",b)).isEmpty()&&((java.util.List<?>)invoke(repo,"results",a)).isEmpty(),"Coffee plan polluted other owner/learning results");
        String memoriesId=java.util.UUID.randomUUID().toString();
        Object memories=loader.loadClass("com.rehab2.rehabilitation.MemoriesGame").getConstructor(int.class,String.class,String.class).newInstance(2,java.util.UUID.randomUUID().toString(),"1111111111111111111111111111111111111111111111111111111111111111");
        invoke(memories,"choose",2);invoke(memories,"next");invoke(memories,"choose",0);
        org.json.JSONObject memoriesValue=new org.json.JSONObject(event.toString()).put("session",memoriesId).put("exercise","memories").put("game",invoke(memories,"snapshot"));
        check((Boolean)invoke(repo,"writeGameResult",a,memoriesId,memoriesValue),"Memories save");
        invoke(repo,"close");repo=loader.loadClass("com.rehab2.rehabilitation.LearningRepository").getConstructor(android.content.Context.class).newInstance(getContext());
        rows=(java.util.List<?>)invoke(repo,"gameResults",a);check(rows.size()==5,"Memories offline count");
        boolean foundMemories=false;for(Object row:rows){org.json.JSONObject v=(org.json.JSONObject)invoke(row,"getValue");if(v.optString("exercise").equals("memories")){foundMemories=true;org.json.JSONObject state=v.getJSONObject("game");check(state.getInt("step")==1&&state.getJSONArray("answers").getInt(0)==2&&state.getJSONArray("answers").getInt(1)==0,"Memories skip or pending answer lost");}}
        check(foundMemories,"Memories missing");
        org.json.JSONObject memoriesStop=new org.json.JSONObject(memoriesValue.toString()).put("sequence",2).put("generation",4).put("outcome","STOPPED");
        check((Boolean)invoke(repo,"writeGameResult",a,memoriesId,memoriesStop)&&!(Boolean)invoke(repo,"writeGameResult",a,memoriesId,memoriesValue),"Memories terminal writer");
        check(((java.util.List<?>)invoke(repo,"gameResults",b)).isEmpty()&&((java.util.List<?>)invoke(repo,"results",a)).isEmpty(),"Memories polluted other patient/learning results");
        testPuzzlePhotos(loader,repo,a,b);
        testGameReports(loader,invoke(repo,"getDb"));
        invoke(repo,"close");return "PASS: actual signed games repository, common encrypted database, atomic mixed-module settings and rollback, owner separation, learning isolation, offline resume, idempotent and stale/terminal rejection, explicit usage and multilingual reports; synthetic UID only";
    }
    private void testPuzzlePhotos(ClassLoader loader,Object repo,String a,String b)throws Exception {
        File gallery=new File(getContext().getNoBackupFilesDir(),"patient-gallery/"+a);check(gallery.isDirectory()||gallery.mkdirs(),"Synthetic gallery");
        File source=new File(gallery,"puzzle-source.jpg");android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(160,120,android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);android.graphics.Paint paint=new android.graphics.Paint();
        paint.setColor(0xff2671a5);canvas.drawRect(0,0,80,60,paint);paint.setColor(0xffdfb628);canvas.drawRect(80,0,160,60,paint);
        paint.setColor(0xff37825c);canvas.drawRect(0,60,80,120,paint);paint.setColor(0xffa74750);canvas.drawRect(80,60,160,120,paint);
        try(FileOutputStream file=new FileOutputStream(source)){check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,92,file),"Synthetic JPEG");}bitmap.recycle();byte[] before=digest(source);
        try(java.io.FileInputStream in=new java.io.FileInputStream(source);FileOutputStream out=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-puzzle-source.jpg"))){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))>0)out.write(buffer,0,n);}
        String id=(String)invoke(repo,"addPhoto",a,source,"CI PHOTO","CI PHOTO","water");
        Object photos=loader.loadClass("com.rehab2.rehabilitation.PuzzlePhoto").getField("INSTANCE").get(null),db=invoke(repo,"getDb");
        Object store=loader.loadClass("com.rehab2.settings.SettingsStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        boolean rejected=false;try{invoke(photos,"read",getContext(),repo,a,id,null);}catch(Exception e){rejected=true;}check(rejected,"Personal puzzle photo allowed without games permission");
        java.util.Map<String,String> allow=new java.util.LinkedHashMap<>();allow.put("games.puzzlePhotosEnabled","true");
        invoke(store,"save",a,invoke(invoke(store,"read",a),"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        Object loaded=invoke(photos,"read",getContext(),repo,a,id,null);String fingerprint=(String)invoke(loaded,"getFingerprint");
        android.graphics.Bitmap decoded=(android.graphics.Bitmap)invoke(loaded,"getImage");check(decoded.getWidth()==160&&decoded.getHeight()==120,"Photo aspect or decode changed");decoded.recycle();
        rejected=false;try{invoke(photos,"read",getContext(),repo,b,id,null);}catch(Exception e){rejected=true;}check(rejected,"Wrong patient permission accepted");
        invoke(store,"save",b,invoke(invoke(store,"read",b),"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        rejected=false;try{invoke(photos,"read",getContext(),repo,b,id,null);}catch(Exception e){rejected=true;}check(rejected,"Cross-patient photo accepted with own permission");
        allow.put("games.puzzlePhotosEnabled","false");invoke(store,"save",a,invoke(invoke(store,"read",a),"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        rejected=false;try{invoke(photos,"read",getContext(),repo,a,id,fingerprint);}catch(Exception e){rejected=true;}check(rejected,"Revoked photo permission ignored");
        allow.put("games.puzzlePhotosEnabled","true");invoke(store,"save",a,invoke(invoke(store,"read",a),"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        rejected=false;try{invoke(photos,"readMemories",getContext(),repo,a,id,null);}catch(Exception e){rejected=true;}check(rejected,"Puzzle permission silently grants memories access");
        allow.clear();allow.put("games.memoriesPhotosEnabled","true");invoke(store,"save",a,invoke(invoke(store,"read",a),"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        Object memoryPhoto=invoke(photos,"readMemories",getContext(),repo,a,id,fingerprint);check(invoke(memoryPhoto,"getFingerprint").equals(fingerprint),"Memories changed permitted copy");((android.graphics.Bitmap)invoke(memoryPhoto,"getImage")).recycle();
        invoke(store,"save",b,invoke(invoke(store,"read",b),"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        rejected=false;try{invoke(photos,"readMemories",getContext(),repo,b,id,null);}catch(Exception e){rejected=true;}check(rejected,"Memories cross-patient photo accepted");
        allow.put("games.memoriesPhotosEnabled","false");invoke(store,"save",a,invoke(invoke(store,"read",a),"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        rejected=false;try{invoke(photos,"readMemories",getContext(),repo,a,id,fingerprint);}catch(Exception e){rejected=true;}check(rejected,"Memories revoked permission ignored");
        allow.put("games.memoriesPhotosEnabled","true");invoke(store,"save",a,invoke(invoke(store,"read",a),"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        File work=(File)invoke(repo,"file",a,id+".jpg");try(FileOutputStream out=new FileOutputStream(work,true)){out.write(0);}
        rejected=false;try{invoke(photos,"read",getContext(),repo,a,id,fingerprint);}catch(Exception e){rejected=true;}check(rejected,"Changed work copy used in old puzzle");
        rejected=false;try{invoke(photos,"readMemories",getContext(),repo,a,id,fingerprint);}catch(Exception e){rejected=true;}check(rejected,"Memories accepted changed work copy");
        invoke(repo,"removePhoto",a,id);rejected=false;try{invoke(photos,"read",getContext(),repo,a,id,null);}catch(Exception e){rejected=true;}check(rejected,"Removed photo still offered");
        rejected=false;try{invoke(photos,"readMemories",getContext(),repo,a,id,null);}catch(Exception e){rejected=true;}check(rejected,"Memories removed photo still offered");
        check(java.util.Arrays.equals(before,digest(source)),"Personal gallery original modified");
    }
    private String testSettingsReview()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test sandbox required");
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Object db=loader.loadClass("com.rehab2.data.RehabDatabase").getConstructor(android.content.Context.class).newInstance(getContext());
        Object store=loader.loadClass("com.rehab2.settings.SettingsStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        Object reviews=loader.loadClass("com.rehab2.settings.SettingsReviewStore").getConstructor(store.getClass()).newInstance(store);
        String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"uk"),reviewer=java.util.UUID.randomUUID().toString();
        java.util.List<String> ids=new java.util.ArrayList<>();Object catalog=loader.loadClass("com.rehab2.settings.SettingsCatalog").getField("INSTANCE").get(null);
        for(Object spec:(java.util.List<?>)invoke(catalog,"getAll"))ids.add((String)invoke(spec,"getId"));
        Object p=invoke(invoke(reviews,"load",owner,"local"),"getProgress");
        check(invoke(p,"getSequence").equals(0L)&&invoke(p,"getIndex").equals(0),"Fresh review mutated source");
        java.util.Map<String,String> edit=new java.util.LinkedHashMap<>();edit.put("learning.enabled","false");
        Object next=invoke(reviews,"advance",p,false,edit,"PRIVATE_REVIEW_NOTE");
        check(invoke(next,"getIndex").equals(1)&&invoke(next,"getRevision").equals(1L)&&invoke(next,"getSequence").equals(1L),"Settings/review did not advance atomically");
        check(!((org.json.JSONObject)invoke(invoke(store,"read",owner),"getValues")).getBoolean("enabled"),"Guided value not saved");
        check(((java.util.List<?>)invoke(store,"history",owner)).size()==1,"Audit missing");
        boolean rejected=false;try{invoke(reviews,"advance",p,false,edit,"");}catch(Exception expected){rejected=true;}check(rejected&&((java.util.List<?>)invoke(store,"history",owner)).size()==1,"Stale event applied twice");
        Object fromDisk=invoke(invoke(reviews,"load",owner,"local"),"getProgress");check(fromDisk.equals(next),"Reopen lost progress");
        check(invoke(invoke(invoke(reviews,"load",other,"local"),"getProgress"),"getIndex").equals(0),"Cross-patient review leak");
        check(((java.util.Set<?>)invoke(invoke(invoke(reviews,"load",owner,reviewer),"getProgress"),"getReviewed")).isEmpty(),"Cross-reviewer leak");
        next=invoke(reviews,"advance",next,true,java.util.Collections.emptyMap(),"");
        next=invoke(reviews,"checkpoint",next,0,false);next=invoke(reviews,"advance",next,true,java.util.Collections.emptyMap(),"");
        check(((java.util.Set<?>)invoke(next,"getReviewed")).isEmpty()&&((java.util.Set<?>)invoke(next,"getSkipped")).size()==2,"Review and skip overlap");
        next=invoke(reviews,"checkpoint",next,1,true);
        java.util.List<org.json.JSONObject> events=new java.util.ArrayList<>();for(Object row:(java.util.List<?>)invoke(store,"history",owner))events.add((org.json.JSONObject)invoke(row,"getValue"));
        Object reports=loader.loadClass("com.rehab2.settings.SettingsReviewReport").getField("INSTANCE").get(null),renderer=loader.loadClass("com.rehab2.settings.ReportDocument").getField("INSTANCE").get(null);
        for(String language:new String[]{"sl","uk","bilingual"}){String primary=language.equals("uk")?"uk":"sl",secondary=language.equals("bilingual")?"uk":null;
            Object paragraphs=invoke(reports,"paragraphs",next,invoke(db,"number",owner),events,primary,secondary);
            byte[] pdf=(byte[])invoke(renderer,"pdf",paragraphs,primary,secondary);
            try(FileOutputStream file=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-review-"+language+".pdf"))){file.write(pdf);}
        }
        // Force a failure AFTER the settings write. The outer database transaction must undo all three writes.
        org.json.JSONObject full=(org.json.JSONObject)invoke(next,"json");full.put("stopped",false).put("index",0);
        org.json.JSONArray transactions=new org.json.JSONArray();for(int i=0;i<1000;i++)transactions.put(java.util.UUID.randomUUID().toString());full.put("transactions",transactions);
        Object companion=loader.loadClass("com.rehab2.settings.SettingsReview").getField("Companion").get(null);
        Object limit=invoke(companion,"read",full,owner,"local",ids);limit=invoke(reviews,"checkpoint",limit,0,false);
        long before=((Number)invoke(invoke(store,"read",owner),"getRevision")).longValue();int audits=((java.util.List<?>)invoke(store,"history",owner)).size();
        edit.put("learning.enabled","true");rejected=false;try{invoke(reviews,"advance",limit,false,edit,"");}catch(Exception expected){rejected=true;}
        check(rejected&&invoke(invoke(store,"read",owner),"getRevision").equals(before)&&((java.util.List<?>)invoke(store,"history",owner)).size()==audits,"Failed cursor write did not roll back value/audit");
        String tx=java.util.UUID.randomUUID().toString();invoke(store,"save",owner,before,edit,"manual","local_pin","",tx);
        Object changed=invoke(reviews,"load",owner,"local");check(invoke(changed,"getReset").equals(true)&&invoke(invoke(changed,"getProgress"),"getIndex").equals(0),"Changed settings reused stale progress");
        testSettingsHistory(loader,db,store);
        invoke(store,"close");return "PASS: atomic value/audit/cursor, stale retry rejected, owner/reviewer isolation, restart, exclusive review/skip, partial summary, rollback on cursor failure, revision reset, selective audit restoration and Unicode PDFs";
    }
    private void testSettingsHistory(final ClassLoader loader,final Object db,final Object store)throws Exception {
        final String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"uk"),transaction=java.util.UUID.randomUUID().toString();
        java.util.Map<String,String> edits=new java.util.LinkedHashMap<>();edits.put("learning.rounds","5");edits.put("games.gamesEnabled","true");
        invoke(store,"save",owner,0L,edits,"manual","local_pin","PRIVATE_HISTORY_NOTE ČŠŽ Її Ґґ",transaction);
        final org.json.JSONObject event=(org.json.JSONObject)invoke(((java.util.List<?>)invoke(store,"history",owner)).get(0),"getValue");String original=event.toString();
        final String request=java.util.UUID.randomUUID().toString();final java.util.List<String> selected=java.util.Collections.singletonList("learning.rounds");
        invoke(store,"rollbackSelected",owner,transaction,2L,selected,request);invoke(store,"rollbackSelected",owner,transaction,2L,selected,request);
        Object current=invoke(store,"read",owner);org.json.JSONObject values=(org.json.JSONObject)invoke(current,"getValues");
        check(values.getInt("rounds")==3&&values.getBoolean("gamesEnabled")&&invoke(current,"getRevision").equals(3L),"Partial restore touched another value or replay changed revision");
        check(((java.util.List<?>)invoke(store,"history",owner)).size()==2,"Partial rollback duplicate or missing audit");
        boolean failed=false;try{invoke(store,"rollbackSelected",owner,transaction,3L,java.util.Collections.singletonList("games.gamesEnabled"),request);}catch(Exception e){failed=true;}check(failed,"Rollback request ID reused for different selection");
        failed=false;try{invoke(store,"rollbackSelected",other,transaction,0L,selected,java.util.UUID.randomUUID().toString());}catch(Exception e){failed=true;}check(failed&&((java.util.List<?>)invoke(store,"history",other)).isEmpty(),"Cross-patient rollback accepted");
        failed=false;try{invoke(store,"rollbackSelected",owner,transaction,3L,java.util.Arrays.asList("learning.rounds","games.gamesEnabled"),java.util.UUID.randomUUID().toString());}catch(Exception e){failed=true;}
        check(failed&&((org.json.JSONObject)invoke(invoke(store,"read",owner),"getValues")).getBoolean("gamesEnabled"),"Conflict partially restored other setting");
        failed=false;try{invoke(store,"rollbackSelected",owner,transaction,2L,java.util.Collections.singletonList("games.gamesEnabled"),java.util.UUID.randomUUID().toString());}catch(Exception e){failed=true;}check(failed,"Stale revision restored a value");
        final Class<?> function=loader.loadClass("kotlin.jvm.functions.Function0");
        Object abort=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{function},new java.lang.reflect.InvocationHandler(){
            public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] arguments)throws Throwable {
                if(method.getName().equals("invoke")){DumpInstrumentation.invoke(store,"rollbackSelected",owner,transaction,3L,java.util.Collections.singletonList("games.gamesEnabled"),java.util.UUID.randomUUID().toString());throw new IllegalStateException("SYNTHETIC_HISTORY_ABORT");}return null;
            }
        });
        failed=false;try{invoke(db,"atomic",abort);}catch(Exception e){failed=true;}
        check(failed&&invoke(invoke(store,"read",owner),"getRevision").equals(3L)&&((java.util.List<?>)invoke(store,"history",owner)).size()==2,"Failed selective restore did not roll back audit/value");
        invoke(db,"close");check(((org.json.JSONObject)invoke(invoke(store,"read",owner),"getValues")).getInt("rounds")==3,"Selected rollback lost on reopen");
        Object reports=loader.loadClass("com.rehab2.settings.SettingsReports").getField("INSTANCE").get(null);
        for(String language:new String[]{"sl","uk","bilingual","original"}){
            String primary=language.equals("sl")?"sl":"uk",secondary=language.equals("bilingual")?"sl":null;
            byte[] pdf=(byte[])invoke(reports,"transactionInLanguages",getContext(),db,owner,event,primary,secondary,language.equals("original"));
            try(FileOutputStream file=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-history-"+language+".pdf"))){file.write(pdf);}
        }
        java.util.List<org.json.JSONObject> periodEvents=new java.util.ArrayList<>();
        for(Object record:(java.util.List<?>)invoke(store,"history",owner))periodEvents.add((org.json.JSONObject)invoke(record,"getValue"));
        for(String language:new String[]{"sl","uk","bilingual","empty"}){
            String primary=language.equals("sl")?"sl":"uk",secondary=language.equals("bilingual")?"sl":null;
            byte[] pdf=(byte[])invoke(reports,"changesInPeriod",getContext(),db,invoke(store,"read",owner),periodEvents,0L,language.equals("empty")?1L:System.currentTimeMillis()+1000L,primary,secondary,"");
            try(FileOutputStream file=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-period-"+language+".pdf"))){file.write(pdf);}
        }
        check(original.equals(((org.json.JSONObject)invoke(((java.util.List<?>)invoke(store,"history",owner)).get(0),"getValue")).toString()),"Historical source changed after restore/report");
    }
    private String testMirrorSettings()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test sandbox required");
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Object db=loader.loadClass("com.rehab2.data.RehabDatabase").getConstructor(android.content.Context.class).newInstance(getContext());
        Object store=loader.loadClass("com.rehab2.settings.SettingsStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        try{testMirrorSettings(loader,db,store);testModuleSettings(loader,db,store);}finally{invoke(store,"close");}
        return "PASS: mirror and bottom-menu legacy preferences preserved, canonical readers, no duplicate migrations, patient isolation, atomic save/rollback, invalid migration leaves source intact and can retry";
    }
    private void testModuleSettings(ClassLoader loader,Object db,Object store)throws Exception {
        String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"sl");
        android.content.SharedPreferences prefs=getContext().getSharedPreferences("modules_"+owner,0);
        check(prefs.edit().putString("order","mirror,video,obsolete,mirror").putInt("height",80).putBoolean("gallery",false).putBoolean("music",true).putString("unknown","PRIVATE_MODULE_SECRET").commit(),"Module fixture write");
        Object config=loader.loadClass("com.rehab2.settings.ModuleConfiguration").getField("INSTANCE").get(null);
        Object snapshot=invoke(store,"read",owner);org.json.JSONObject v=(org.json.JSONObject)invoke(snapshot,"getValues");
        check(v.getJSONArray("moduleOrder").length()==8&&v.getJSONArray("moduleOrder").getString(0).equals("mirror")&&v.getJSONArray("moduleOrder").getString(1).equals("video"),"Existing module order lost");
        check(v.getInt("moduleHeight")==80&&!v.getBoolean("moduleGallery")&&v.getBoolean("moduleMusic")&&!v.toString().contains("PRIVATE_MODULE_SECRET"),"Visibility/height/secret migration");
        check(invoke(snapshot,"getRevision").equals(1L)&&((java.util.List<?>)invoke(store,"history",owner)).isEmpty(),"Migration falsely claimed user edit");
        check(prefs.edit().putBoolean("gallery",true).commit(),"Stale source write");
        Object actual=invoke(config,"load",getContext(),owner);check(!((java.util.Set<?>)invoke(actual,"getVisible")).contains("gallery"),"Stale preferences shadow catalog");
        check(((java.util.Set<?>)invoke(invoke(config,"load",getContext(),other),"getVisible")).contains("gallery"),"Another patient's menu changed");
        java.util.Map<String,String> edit=new java.util.LinkedHashMap<>();edit.put("modules.moduleGallery","true");edit.put("modules.moduleHeight","96");
        String tx=java.util.UUID.randomUUID().toString();invoke(store,"save",owner,1L,edit,"manual","local_pin","",tx);
        actual=invoke(config,"load",getContext(),owner);check(((java.util.Set<?>)invoke(actual,"getVisible")).contains("gallery")&&invoke(actual,"getHeight").equals(96),"Renderer misses confirmed settings");
        invoke(store,"rollback",owner,tx,2L);actual=invoke(config,"load",getContext(),owner);
        check(!((java.util.Set<?>)invoke(actual,"getVisible")).contains("gallery")&&invoke(actual,"getHeight").equals(80),"Menu rollback failed");
        edit.clear();edit.put("modules.moduleOrder","[\"video\",\"video\"]");boolean rejected=false;
        try{invoke(store,"save",owner,3L,edit,"manual","local_pin","",java.util.UUID.randomUUID().toString());}catch(Exception e){rejected=true;}
        check(rejected&&invoke(invoke(store,"read",owner),"getRevision").equals(3L),"Invalid order partly saved");
        check(prefs.getString("order","").equals("mirror,video,obsolete,mirror")&&prefs.getString("unknown","").equals("PRIVATE_MODULE_SECRET"),"Migration modified source");
        int count=0;for(Object row:(java.util.List<?>)invoke(db,"list",owner,"observation"))if(invoke(row,"getId").equals("module_settings_migration"))count++;check(count==1,"Duplicate module migration");
        String invalid=syntheticProfile(loader,"sl");android.content.SharedPreferences bad=getContext().getSharedPreferences("modules_"+invalid,0);check(bad.edit().putString("height","oops").commit(),"Bad fixture");rejected=false;
        try{invoke(store,"read",invalid);}catch(Exception e){rejected=true;}
        check(rejected&&((java.util.List<?>)invoke(db,"list",invalid,"state")).isEmpty()&&((java.util.List<?>)invoke(db,"list",invalid,"observation")).isEmpty(),"Invalid module migration left partial state");
        check(bad.edit().putInt("height",80).commit(),"Repair fixture");check(invoke(invoke(store,"read",invalid),"getRevision").equals(1L),"Migration cannot retry");
    }
    private void testMirrorSettings(ClassLoader loader,Object db,Object store)throws Exception {
        String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"sl");
        android.content.SharedPreferences prefs=getContext().getSharedPreferences("mirror_"+owner,0);
        check(prefs.edit().putBoolean("photo",false).putBoolean("sound",true).putInt("rear_seconds",60).putInt("idle_seconds",120).putString("unknown","DO_NOT_EXPORT").commit(),"Legacy fixture write");
        Object migrated=invoke(store,"read",owner);org.json.JSONObject values=(org.json.JSONObject)invoke(migrated,"getValues");
        check(!values.getBoolean("mirrorPhoto")&&values.getBoolean("mirrorSound")&&values.getString("mirrorRearSeconds").equals("60")&&values.getString("mirrorIdleSeconds").equals("120"),"Existing mirror values changed");
        check(!values.toString().contains("DO_NOT_EXPORT")&&invoke(migrated,"getRevision").equals(1L),"Migration imports unregistered value or wrong revision");
        invoke(store,"read",owner);int count=0;for(Object row:(java.util.List<?>)invoke(db,"list",owner,"observation"))if(invoke(row,"getId").equals("mirror_settings_migration"))count++;
        check(count==1&&((java.util.List<?>)invoke(store,"history",owner)).isEmpty(),"Migration duplicated or falsely claimed value edit");
        check(prefs.getInt("rear_seconds",0)==60&&!prefs.getBoolean("photo",true)&&prefs.getString("unknown","").equals("DO_NOT_EXPORT"),"Legacy source modified");
        check(prefs.edit().putInt("rear_seconds",10).commit(),"Legacy stale fixture write");
        check(((org.json.JSONObject)invoke(invoke(store,"read",owner),"getValues")).getString("mirrorRearSeconds").equals("60"),"Legacy source overwrites canonical state");
        check(((org.json.JSONObject)invoke(invoke(store,"read",other),"getValues")).getBoolean("mirrorPhoto"),"Mirror preferences leak between patients");
        java.util.Map<String,String> edits=new java.util.LinkedHashMap<>();edits.put("mirror.mirrorPhoto","true");edits.put("mirror.mirrorRearSeconds","15");
        String tx=java.util.UUID.randomUUID().toString();invoke(store,"save",owner,1L,edits,"manual","local_pin","",tx);
        Object configuration=loader.loadClass("com.rehab2.settings.MirrorConfiguration").getField("INSTANCE").get(null);
        Object actual=invoke(configuration,"load",getContext(),owner);check((Boolean)invoke(actual,"getPhoto")&&invoke(actual,"getRearSeconds").equals(15),"Camera reader does not use catalog");
        invoke(store,"rollback",owner,tx,2L);actual=invoke(configuration,"load",getContext(),owner);
        check(!(Boolean)invoke(actual,"getPhoto")&&invoke(actual,"getRearSeconds").equals(60)&&((java.util.List<?>)invoke(store,"history",owner)).size()==2,"Mirror rollback not atomic/audited");
        String invalid=syntheticProfile(loader,"sl");android.content.SharedPreferences bad=getContext().getSharedPreferences("mirror_"+invalid,0);check(bad.edit().putInt("rear_seconds",7).commit(),"Invalid fixture write");
        boolean rejected=false;try{invoke(store,"read",invalid);}catch(Exception e){rejected=true;}check(rejected,"Invalid legacy delay silently migrated");
        check(((java.util.List<?>)invoke(db,"list",invalid,"state")).isEmpty()&&((java.util.List<?>)invoke(db,"list",invalid,"observation")).isEmpty()&&bad.getInt("rear_seconds",0)==7,"Rejected migration changed source or left partial marker");
        check(bad.edit().putInt("rear_seconds",30).commit(),"Repair fixture write");invoke(store,"read",invalid);
        check(invoke(invoke(store,"read",invalid),"getRevision").equals(1L),"Failed migration cannot retry");
    }
    private void testReportPagination(ClassLoader loader)throws Exception {
        Object document=loader.loadClass("com.rehab2.settings.ReportDocument").getField("INSTANCE").get(null);
        java.lang.reflect.Constructor<?> paragraph=loader.loadClass("com.rehab2.settings.ReportDocument$Paragraph").getConstructor(String.class,float.class,boolean.class,String.class);
        java.util.List<Object> rows=new java.util.ArrayList<>();StringBuilder filler=new StringBuilder();
        for(int i=0;i<30;i++)filler.append(String.format(java.util.Locale.ROOT,"FILLER%02d\n",i));
        rows.add(paragraph.newInstance(filler.toString(),11f,false,""));
        rows.add(paragraph.newInstance("SECTION_START",15f,true,""));
        rows.add(paragraph.newInstance("GROUP_START",13f,true,"bounded"));
        for(int i=0;i<12;i++)rows.add(paragraph.newInstance(String.format(java.util.Locale.ROOT,"FIELD%02d",i),11f,false,"bounded"));
        StringBuilder longText=new StringBuilder();for(int i=0;i<80;i++)longText.append(String.format(java.util.Locale.ROOT,"LONG%02d\n",i));
        rows.add(paragraph.newInstance("OVERSIZE_START",13f,true,"oversize"));
        rows.add(paragraph.newInstance(longText.toString(),11f,false,"oversize"));
        rows.add(paragraph.newInstance("FINAL_ЇҐČŠŽ",11f,false,""));
        byte[] pdf=(byte[])invoke(document,"pdf",rows,"sl",null);
        try(FileOutputStream stream=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-pagination.pdf"))){stream.write(pdf);}
    }
    private void testGameReports(ClassLoader loader,Object db)throws Exception {
        testReportPagination(loader);
        String owner=syntheticProfile(loader,"uk"),id=java.util.UUID.randomUUID().toString();
        Object game=loader.loadClass("com.rehab2.rehabilitation.MemoryGame").getConstructor(int.class,long.class).newInstance(2,7L);invoke(game,"choose",0);
        org.json.JSONObject value=new org.json.JSONObject().put("module","games").put("patient",owner).put("session",id).put("exercise","memory").put("language","uk")
            .put("generation",4).put("sequence",2).put("level",2).put("at",1582502400000L).put("updatedAt",1582588800000L).put("durationMs",12000)
            .put("help",1).put("pauses",1).put("outcome","PAUSED").put("game",invoke(game,"snapshot")).put("notes","PRIVATE_GAME_SOURCE");
        invoke(db,"put",owner,"result",id,0L,value);
        for(String kind:new String[]{"bubbles","butterfly"}){
            Object target=loader.loadClass("com.rehab2.rehabilitation.TargetGame").getConstructor(String.class,int.class,long.class).newInstance(kind,2,7L);
            int right=-1,wrong=-1;for(int i=0;i<((Number)invoke(target,"getSize")).intValue();i++){if((Boolean)invoke(target,"isTarget",i))right=i;else wrong=i;}
            invoke(target,"choose",wrong);invoke(target,"choose",right);String targetId=java.util.UUID.randomUUID().toString();
            org.json.JSONObject targetValue=new org.json.JSONObject(value.toString()).put("session",targetId).put("exercise",kind).put("game",invoke(target,"snapshot"));
            invoke(db,"put",owner,"result",targetId,0L,targetValue);
        }
        String photoId=java.util.UUID.randomUUID().toString(),puzzleId=java.util.UUID.randomUUID().toString();
        Object puzzle=loader.loadClass("com.rehab2.rehabilitation.PhotoPuzzle").getConstructor(int.class,String.class,String.class,long.class).newInstance(1,photoId,"1111111111111111111111111111111111111111111111111111111111111111",7L);
        invoke(puzzle,"select",0);invoke(puzzle,"place",1);invoke(puzzle,"place",0);
        invoke(db,"put",owner,"result",puzzleId,0L,new org.json.JSONObject(value.toString()).put("session",puzzleId).put("exercise","puzzle").put("level",1).put("game",invoke(puzzle,"snapshot")));
        Object sorting=loader.loadClass("com.rehab2.rehabilitation.SortingGame").getConstructor(int.class,long.class).newInstance(2,7L);
        int sortingTarget=((Number)invoke(sorting,"getTarget")).intValue();invoke(sorting,"choose",1-sortingTarget);invoke(sorting,"choose",sortingTarget);
        String sortingId=java.util.UUID.randomUUID().toString();
        invoke(db,"put",owner,"result",sortingId,0L,new org.json.JSONObject(value.toString()).put("session",sortingId).put("exercise","sorting").put("game",invoke(sorting,"snapshot")));
        Object garden=loader.loadClass("com.rehab2.rehabilitation.GardenGame").getConstructor(int.class).newInstance(2);
        invoke(garden,"select",1);invoke(garden,"care",1);invoke(garden,"care",0);String gardenId=java.util.UUID.randomUUID().toString();
        invoke(db,"put",owner,"result",gardenId,0L,new org.json.JSONObject(value.toString()).put("session",gardenId).put("exercise","garden").put("game",invoke(garden,"snapshot")));
        Object coffee=loader.loadClass("com.rehab2.rehabilitation.CoffeeGame").getConstructor(int.class).newInstance(2);
        invoke(coffee,"choose",0);invoke(coffee,"choose",1);invoke(coffee,"next");String coffeeId=java.util.UUID.randomUUID().toString();
        invoke(db,"put",owner,"result",coffeeId,0L,new org.json.JSONObject(value.toString()).put("session",coffeeId).put("exercise","coffee").put("game",invoke(coffee,"snapshot")));
        Object settings=loader.loadClass("com.rehab2.settings.SettingsStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        Object usage=loader.loadClass("com.rehab2.patient.UsageStore").getConstructor(db.getClass()).newInstance(db);
        Object memories=loader.loadClass("com.rehab2.rehabilitation.MemoriesGame").getConstructor(int.class,String.class,String.class).newInstance(3,photoId,"1111111111111111111111111111111111111111111111111111111111111111");
        invoke(memories,"choose",0);invoke(memories,"next");invoke(memories,"choose",3);invoke(memories,"next");String memoriesId=java.util.UUID.randomUUID().toString();
        invoke(db,"put",owner,"result",memoriesId,0L,new org.json.JSONObject(value.toString()).put("session",memoriesId).put("exercise","memories").put("level",3).put("game",invoke(memories,"snapshot")));
        Object initial=invoke(settings,"read",owner);java.util.Map<String,String> allow=new java.util.LinkedHashMap<>();allow.put("usage.tracking","true");
        invoke(settings,"save",owner,invoke(initial,"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        long permission=((Number)invoke(invoke(usage,"permission",owner),"getRevision")).longValue();String run=java.util.UUID.randomUUID().toString();
        org.json.JSONObject segment=new org.json.JSONObject().put("id",java.util.UUID.randomUUID().toString()).put("permissionRevision",permission)
            .put("start",1582502400000L).put("observedEnd",1582502402000L).put("elapsedStart",100L).put("elapsedEnd",2100L).put("run",run).put("endRun",run).put("state","measured");
        check((Boolean)invoke(usage,"append",owner,"game",id,segment)&&(Boolean)invoke(usage,"append",owner,"game",id,segment),"Game usage append/idempotency");
        Object current=invoke(settings,"read",owner);allow.put("usage.tracking","false");invoke(settings,"save",owner,invoke(current,"getRevision"),allow,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        check(!(Boolean)invoke(usage,"append",owner,"game",id,new org.json.JSONObject(segment.toString()).put("id",java.util.UUID.randomUUID().toString())),"Game usage permission revocation ignored");
        Object projection=loader.loadClass("com.rehab2.patient.PatientOverview").getField("INSTANCE").get(null);
        Object reports=loader.loadClass("com.rehab2.settings.PatientOverviewReports").getField("INSTANCE").get(null),games=loader.loadClass("com.rehab2.settings.GameReports").getField("INSTANCE").get(null);
        Object source=invoke(projection,"source",owner,invoke(db,"snapshot",owner),"");Object view=invoke(projection,"view",source,"2020-02-25","","",false,java.util.TimeZone.getTimeZone("UTC"));
        Object previous=invoke(projection,"view",source,"2020-02-24","","",false,java.util.TimeZone.getTimeZone("UTC"));
        check(((java.util.List<?>)invoke(games,"rows",source,previous)).isEmpty(),"Future game metrics in historical report");
        check(((Number)invoke(invoke(view,"getUsage"),"getTotalMs")).longValue()==2000L,"Result duration double counted as usage");
        for(String language:new String[]{"sl","uk","bilingual"}){
            String code=language.equals("bilingual")?"sl":language;
            byte[] pdf=(byte[])invoke(reports,"pdf",source,view,null,code,language.equals("bilingual")?"uk":null,false,false);
            byte[] csv=(byte[])invoke(games,"csv",source,view,code);
            check(!new String(csv,"UTF-8").contains("PRIVATE_GAME_SOURCE"),"Private game fields exported");
            check(!new String(csv,"UTF-8").contains(photoId),"Private photo ID exported");
            try(FileOutputStream file=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-games-"+language+".pdf"))){file.write(pdf);}
            try(FileOutputStream file=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-games-"+language+".csv"))){file.write(csv);}
        }
    }
    private Object musicOnMain(final Object target,final String name,final Object... args)throws Exception {
        final Object[] answer=new Object[1];final Exception[] error=new Exception[1];
        runOnMainSync(new Runnable(){public void run(){try{
            for(java.lang.reflect.Method method:target.getClass().getMethods())if(method.getName().equals(name)&&method.getParameterTypes().length==args.length){method.setAccessible(true);answer[0]=method.invoke(target,args);return;}
            throw new NoSuchMethodException(name);
        }catch(Exception e){error[0]=e;}}});
        if(error[0]!=null)throw error[0];return answer[0];
    }
    private String testMusic()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Synthetic sandbox required");
        final ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Object library=loader.loadClass("com.rehab2.music.LocalMusicStore").getConstructor(android.content.Context.class).newInstance(getContext());
        final File wav=(File)invoke(library,"createUniqueLibraryFile","CI-synthetic.wav");
        int frames=16000*30;java.nio.ByteBuffer bytes=java.nio.ByteBuffer.allocate(44+frames*2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        bytes.put("RIFF".getBytes("US-ASCII")).putInt(36+frames*2).put("WAVEfmt ".getBytes("US-ASCII")).putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000).putShort((short)2).putShort((short)16).put("data".getBytes("US-ASCII")).putInt(frames*2);
        for(int i=0;i<frames;i++)bytes.putShort((short)(1500*Math.sin(i*2*Math.PI*440/16000)));
        try(FileOutputStream file=new FileOutputStream(wav)){file.write(bytes.array());}
        Object track=invoke(library,"createTrack","CI synthetic",wav.getName(),wav.getPath(),"CI synthetic",wav.length(),"audio/wav");
        invoke(library,"addImportedTrack",track);check(wav.getCanonicalFile().equals(invoke(library,"resolveTrack",track)),"Library path not preserved");
        File foreign=new File(getContext().getFilesDir(),"private.bin");try(FileOutputStream file=new FileOutputStream(foreign)){file.write(new byte[]{1,2,3});}
        Object invalid=invoke(library,"createTrack","Private",foreign.getName(),foreign.getPath(),"Private",3L,"audio/wav");
        boolean rejected=false;try{invoke(library,"resolveTrack",invalid);}catch(Exception e){rejected=true;}check(rejected,"Non-library private file accepted");
        File index=new File(wav.getParentFile().getParentFile(),"index.json");byte[] original=java.nio.file.Files.readAllBytes(index.toPath());
        try{
            try(FileOutputStream file=new FileOutputStream(index)){file.write("{broken".getBytes("UTF-8"));}
            rejected=false;try{invoke(library,"addImportedTrack",track);}catch(Exception e){rejected=true;}
            check(rejected&&new String(java.nio.file.Files.readAllBytes(index.toPath()),"UTF-8").equals("{broken"),"Corrupt library overwritten");
        }finally{try(FileOutputStream file=new FileOutputStream(index)){file.write(original);}}
        final Object[] control=new Object[1];final Exception[] creation=new Exception[1];
        final Object unit=loader.loadClass("kotlin.Unit").getField("INSTANCE").get(null);
        final java.lang.reflect.InvocationHandler callback=new java.lang.reflect.InvocationHandler(){public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] args){return unit;}};
        final Class<?> one=loader.loadClass("kotlin.jvm.functions.Function1"),two=loader.loadClass("kotlin.jvm.functions.Function2");
        final Object oneCallback=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{one},callback),twoCallback=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{two},callback);
        runOnMainSync(new Runnable(){public void run(){try{control[0]=loader.loadClass("com.rehab2.radio.RadioPlayerController").getConstructor(android.content.Context.class,one,one,two).newInstance(getContext(),oneCallback,oneCallback,twoCallback);}catch(Exception e){creation[0]=e;}}});
        if(creation[0]!=null)throw creation[0];
        try {
            java.lang.reflect.Field field=control[0].getClass().getDeclaredField("player");field.setAccessible(true);Object nativePlayer=field.get(control[0]);
            musicOnMain(control[0],"playLocal",wav);
            long deadline=android.os.SystemClock.elapsedRealtime()+12000;
            while(!(Boolean)musicOnMain(control[0],"isPlaying")){check(android.os.SystemClock.elapsedRealtime()<deadline,"Native local playback never started");Thread.sleep(100);}
            for(int i=0;i<3;i++){
                Thread.sleep(250);musicOnMain(control[0],"pause");long position=((Number)musicOnMain(nativePlayer,"getCurrentPosition")).longValue();Thread.sleep(250);
                check(!(Boolean)musicOnMain(control[0],"isPlaying"),"Pause ignored");
                check(Math.abs(((Number)musicOnMain(nativePlayer,"getCurrentPosition")).longValue()-position)<100,"Position advanced while paused");
                musicOnMain(control[0],"resume");Thread.sleep(350);check((Boolean)musicOnMain(control[0],"isPlaying"),"Resume failed");
                check(((Number)musicOnMain(nativePlayer,"getCurrentPosition")).longValue()>position,"Resume restarted/wedged track");
            }
            float initial=((Number)musicOnMain(nativePlayer,"getVolume")).floatValue();musicOnMain(control[0],"applyDucking",40);
            check(Math.abs(((Number)musicOnMain(nativePlayer,"getVolume")).floatValue()-initial*.6)<.001,"Existing duck path changed");
            musicOnMain(control[0],"restoreDucking");check(((Number)musicOnMain(nativePlayer,"getVolume")).floatValue()==initial,"Ducking volume not restored");
            musicOnMain(control[0],"stop");check(!(Boolean)musicOnMain(control[0],"isPlaying"),"Stop ignored");
        }finally{musicOnMain(control[0],"release");}
        Object db=loader.loadClass("com.rehab2.data.RehabDatabase").getConstructor(android.content.Context.class).newInstance(getContext());
        String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"uk");
        Object preferences=loader.loadClass("com.rehab2.music.MusicPreferences").getField("INSTANCE").get(null);
        org.json.JSONObject favorite=(org.json.JSONObject)invoke(preferences,"snapshot",owner,java.util.Collections.singleton((String)invoke(track,"getId")));
        invoke(db,"put",owner,"state","music_preferences",0L,favorite);invoke(db,"close");
        db=loader.loadClass("com.rehab2.data.RehabDatabase").getConstructor(android.content.Context.class).newInstance(getContext());
        java.util.List<?> rows=(java.util.List<?>)invoke(db,"list",owner,"state");check(rows.size()==1&&invoke(rows.get(0),"getValue").toString().equals(favorite.toString()),"Favourite did not survive reopen");
        check(((java.util.List<?>)invoke(db,"list",other,"state")).isEmpty(),"Favourite crossed patient");invoke(db,"close");
        return "PASS: signed native Media3 local PCM playback, three pause/resume cycles preserve position, existing duck/restore volume, stop/release; private-path rejection, corrupt index not overwritten, encrypted patient favourites survive reopen and remain isolated. Synthetic audio only; perceived quality and physical focus remain unverified.";
    }
    private String testDrawing()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Synthetic sandbox required");
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Object repo=loader.loadClass("com.rehab2.rehabilitation.LearningRepository").getConstructor(android.content.Context.class).newInstance(getContext());
        String owner=syntheticProfile(loader,"uk"),other=syntheticProfile(loader,"sl"),id=java.util.UUID.randomUUID().toString();
        Object db=invoke(repo,"getDb");Object store=loader.loadClass("com.rehab2.settings.SettingsStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        Object initial=invoke(store,"read",owner);check(!((org.json.JSONObject)invoke(initial,"getValues")).getBoolean("drawingEnabled"),"Drawing enabled without choice");
        java.util.Map<String,String> allow=new java.util.LinkedHashMap<>();allow.put("drawing.drawingEnabled","true");allow.put("drawing.drawingWidth","12");
        String transaction=java.util.UUID.randomUUID().toString();invoke(store,"save",owner,invoke(initial,"getRevision"),allow,"manual","local_pin","",transaction);
        check(!((org.json.JSONObject)invoke(invoke(store,"read",other),"getValues")).getBoolean("drawingEnabled"),"Drawing preference crossed patient");
        invoke(store,"rollback",owner,transaction,invoke(invoke(store,"read",owner),"getRevision"));
        check(!((org.json.JSONObject)invoke(invoke(store,"read",owner),"getValues")).getBoolean("drawingEnabled"),"Drawing settings rollback failed");
        org.json.JSONObject stroke=new org.json.JSONObject().put("tool","pen").put("color","blue").put("width",8).put("points",new org.json.JSONArray("[[2000,3000],[7000,8000]]"));
        org.json.JSONObject drawing=new org.json.JSONObject().put("schema",1).put("motif","letter").put("mode","copy").put("character","Ї")
            .put("strokes",new org.json.JSONArray().put(stroke)).put("undone",new org.json.JSONArray().put(stroke)).put("undoCount",1).put("redoCount",0);
        org.json.JSONObject value=new org.json.JSONObject().put("module","drawing").put("patient",owner).put("session",id).put("language","uk")
            .put("generation",3).put("sequence",1).put("at",1582502400000L).put("updatedAt",1582588800000L).put("durationMs",12000)
            .put("pauses",1).put("help",0).put("outcome","PAUSED").put("drawing",drawing).put("notes","PRIVATE_DRAWING_SOURCE");
        check((Boolean)invoke(repo,"writeDrawingResult",owner,id,value)&&(Boolean)invoke(repo,"writeDrawingResult",owner,id,value),"Drawing save or idempotency failed");
        check(((java.util.List<?>)invoke(repo,"results",owner)).isEmpty()&&((java.util.List<?>)invoke(repo,"drawings",other)).isEmpty(),"Drawing contaminated another module or profile");
        boolean rejected=false;try{invoke(repo,"writeDrawingResult",other,id,value);}catch(Exception e){rejected=true;}check(rejected,"Wrong drawing owner accepted");
        invoke(repo,"close");repo=loader.loadClass("com.rehab2.rehabilitation.LearningRepository").getConstructor(android.content.Context.class).newInstance(getContext());db=invoke(repo,"getDb");
        java.util.List<?> records=(java.util.List<?>)invoke(repo,"drawings",owner);check(records.size()==1,"Offline drawing lost or duplicated");
        org.json.JSONObject saved=(org.json.JSONObject)invoke(records.get(0),"getValue");check(saved.getJSONObject("drawing").toString().equals(drawing.toString()),"Drawing/redo data changed after reopen");
        check(!(Boolean)invoke(repo,"writeDrawingResult",owner,id,new org.json.JSONObject(value.toString()).put("sequence",1).put("generation",2)),"Old writer unexpectedly accepted");
        Object projection=loader.loadClass("com.rehab2.patient.PatientOverview").getField("INSTANCE").get(null),reports=loader.loadClass("com.rehab2.settings.PatientOverviewReports").getField("INSTANCE").get(null);
        Object drawingReports=loader.loadClass("com.rehab2.settings.DrawingReports").getField("INSTANCE").get(null);
        Object source=invoke(projection,"source",owner,invoke(db,"snapshot",owner),""),view=invoke(projection,"view",source,"2020-02-25","","",false,java.util.TimeZone.getTimeZone("UTC"));
        check(invoke(invoke(view,"getUsage"),"getTotalMs")==null,"Drawing duration invented measured use");
        check(((java.util.List<?>)invoke(drawingReports,"rows",source,invoke(projection,"view",source,"2020-02-24","","",false,java.util.TimeZone.getTimeZone("UTC")))).isEmpty(),"Future drawing metrics leaked");
        for(String language:new String[]{"sl","uk","bilingual"}){
            String code=language.equals("bilingual")?"sl":language;
            byte[] pdf=(byte[])invoke(reports,"pdf",source,view,null,code,language.equals("bilingual")?"uk":null,false,false),csv=(byte[])invoke(drawingReports,"csv",source,view,code);
            check(!new String(csv,"UTF-8").contains("PRIVATE_DRAWING_SOURCE")&&!new String(csv,"UTF-8").contains("[[2000"),"Handwriting exported as metadata");
            try(FileOutputStream file=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-drawing-"+language+".pdf"))){file.write(pdf);}
            try(FileOutputStream file=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-drawing-"+language+".csv"))){file.write(csv);}
        }
        check((Boolean)invoke(repo,"writeDrawingResult",owner,id,new org.json.JSONObject(value.toString()).put("sequence",2).put("generation",4).put("outcome","COMPLETED")),"Drawing completion lost");
        check(!(Boolean)invoke(repo,"writeDrawingResult",owner,id,value),"Completed drawing overwritten");
        invoke(repo,"close");return "PASS: actual signed encrypted drawing/redo restart, module and patient isolation, settings audit/rollback, idempotency, stale and terminal guards, separate historical metrics and three language exports; synthetic UID";
    }
    private static Object invoke(Object target,String name,Object... arguments)throws Exception {
        for(java.lang.reflect.Method method:target.getClass().getMethods())if(method.getName().equals(name)&&method.getParameterTypes().length==arguments.length){
            boolean compatible=true;Class<?>[] types=method.getParameterTypes();
            for(int i=0;i<types.length;i++){
                Class<?> type=types[i];Object value=arguments[i];
                if(value==null){compatible&=!type.isPrimitive();continue;}
                compatible&=type.isInstance(value)||(type==boolean.class&&value instanceof Boolean)||(type==int.class&&value instanceof Integer)||
                    (type==long.class&&value instanceof Long)||(type==double.class&&value instanceof Double)||(type==float.class&&value instanceof Float);
            }
            if(compatible)return method.invoke(target,arguments);
        }
        throw new NoSuchMethodException(name);
    }
    private void testLocalizedEditor(ClassLoader loader,Object l10n)throws Exception {
        // The entire synthetic catalog is inside the inspector UID, never com.rehab2's data.
        File catalog=new File(getContext().getExternalFilesDir(null),"NovaRehab/data/aac_items.json");
        catalog.getParentFile().mkdirs();byte[] before=catalog.exists()?readAll(catalog):null;
        Object editor=loader.loadClass("com.rehab2.aac.AacEditorStorage").getField("INSTANCE").get(null);
        org.json.JSONObject draft=new org.json.JSONObject().put("id","synthetic_draft").put("baseLanguage","uk")
            .put("speechText","Хочу чаю.").put("speakTextSl","Želim čaj.")
            .put("labelSl","ČAJ").put("labelByLanguage",new org.json.JSONObject().put("sl","ČAJ").put("de","TEE"))
            .put("audioSl","KEEP.mp3").put("imagePath","custom/KEEP.png");
        String originalDraft=draft.toString();
        org.json.JSONObject speechDraft=(org.json.JSONObject)invoke(editor,"draftSpeechTexts",draft);
        check(speechDraft.getString("uk").equals("Хочу чаю.")&&speechDraft.getString("sl").equals("Želim čaj."),"Generic speech assigned to wrong language");
        check(originalDraft.equals(draft.toString()),"Opening text draft rewrote original");
        java.util.Map<String,String> labels=new java.util.LinkedHashMap<>();labels.put("sl","");labels.put("uk","ЧАЙ");labels.put("fr","THÉ");
        invoke(editor,"applyDraftLabels",draft,labels);
        check(!draft.has("labelSl")&&!draft.getJSONObject("labelByLanguage").has("sl")&&draft.getString("labelUk").equals("ЧАЙ"),"Cleared translation revived or UK label mislabeled");
        check(draft.getJSONObject("labelByLanguage").getString("de").equals("TEE")&&draft.getJSONObject("labelByLanguage").getString("fr").equals("THÉ")&&draft.getString("audioSl").equals("KEEP.mp3")&&draft.getString("imagePath").equals("custom/KEEP.png"),"Draft changed unedited language or media");
        Object jsonLoader=loader.loadClass("com.rehab2.aac.AacLocalJsonLoader").getField("INSTANCE").get(null);
        java.lang.reflect.Method parseItem=jsonLoader.getClass().getDeclaredMethod("parseItem",org.json.JSONObject.class,int.class);parseItem.setAccessible(true);
        Object resolver=loader.loadClass("com.rehab2.aac.AacLocalizedTextResolver").getField("INSTANCE").get(null);
        org.json.JSONObject ukOnly=new org.json.JSONObject().put("id","synthetic_uk_only").put("baseLanguage","uk").put("speechText","Мій оригінал.").put("label","ЧАЙ");
        Object parsed=parseItem.invoke(jsonLoader,ukOnly,0);
        check(invoke(resolver,"resolveSpeakText",parsed,"uk").equals("Мій оригінал."),"Generic speech lost its base language");
        check(invoke(resolver,"resolveSpeakText",parsed,"sl").equals(""),"Ukrainian original spoken as Slovenian");
        check(invoke(editor,"storedSpeech",parsed,"sl").equals(""),"Editor treats UK original as stored SL");
        Object home=loader.loadClass("com.rehab2.aac.AacHomeLayout").getField("INSTANCE").get(null);
        for(String protection:new String[]{"userEdited","locked","translationManualOverride"}) {
            org.json.JSONObject personal=new org.json.JSONObject().put("id","need").put(protection,true)
                .put("labelSl","MOJ NAPIS").put("labelUk","МІЙ НАПИС").put("speakTextSl","Moja izjava.").put("speakTextUk","Моя фраза.")
                .put("labelByLanguage",new org.json.JSONObject().put("sl","MOJ NAPIS").put("uk","МІЙ НАПИС").put("de","MEIN TEXT"))
                .put("imagePath","custom/KEEP.png").put("audioSl","KEEP.mp3");
            Object decorated=invoke(home,"decorate",parseItem.invoke(jsonLoader,personal,0));
            check(invoke(resolver,"resolveLabel",decorated,"sl").equals("MOJ NAPIS")&&invoke(resolver,"resolveLabel",decorated,"uk").equals("МІЙ НАПИС"),"Factory home replaced protected labels: "+protection);
            check(((java.util.Map<?,?>)invoke(decorated,"getLabelByLanguage")).get("de").equals("MEIN TEXT")&&invoke(decorated,"getImagePath").equals("custom/KEEP.png")&&invoke(decorated,"getAudioSl").equals("KEEP.mp3"),"Factory home changed personal media/extra language");
        }
        org.json.JSONObject icon=new org.json.JSONObject().put("id","synthetic_word").put("labelSl","Žlica").put("speakTextSl","Želim žlico.")
            .put("speechText","Želim žlico.").put("labelUk","Ложка").put("speakTextUk","Я хочу ложку.")
            .put("labelByLanguage",new org.json.JSONObject().put("sl","Žlica").put("uk","Ложка").put("de","Löffel"))
            .put("speechTextByLanguage",new org.json.JSONObject().put("sl","Želim žlico.").put("uk","Я хочу ложку.").put("de","Ich möchte einen Löffel."))
            .put("imagePath","custom/KEEP.png").put("audioSl","KEEP.mp3").put("iconSource","CUSTOM")
            .put("privateExtension",new org.json.JSONObject().put("unchanged",true));
        org.json.JSONObject parent=new org.json.JSONObject().put("id","synthetic_parent").put("labelSl","Hrana").put("labelUk","Їжа")
            .put("children",new org.json.JSONArray().put("synthetic_word")).put("placements",new org.json.JSONArray().put(new org.json.JSONObject().put("pageId","page_2").put("position5x5",7)));
        org.json.JSONObject root=new org.json.JSONObject().put("format","SYNTHETIC_KEEP").put("items",new org.json.JSONArray().put(parent).put(icon));
        try {
            try(FileOutputStream out=new FileOutputStream(catalog)){out.write(root.toString().getBytes("UTF-8"));}
            check((Boolean)invoke(editor,"updateLabel",getContext(),"synthetic_word","uk","Їжа Ґанна"),"UK label edit failed");
            check((Boolean)invoke(editor,"updateSpeechText",getContext(),"synthetic_word","uk","Я хочу їсти. {source}"),"UK speech edit failed");
            org.json.JSONObject saved=new org.json.JSONObject(new String(readAll(catalog),"UTF-8"));org.json.JSONObject word=saved.getJSONArray("items").getJSONObject(1);
            check(word.getString("labelSl").equals("Žlica")&&word.getString("speakTextSl").equals("Želim žlico.")&&word.getString("speechText").equals("Želim žlico."),"UK edit rewrote SL original");
            check(word.getJSONObject("labelByLanguage").getString("de").equals("Löffel")&&word.getJSONObject("speechTextByLanguage").getString("uk").equals("Я хочу їсти. {source}"),"Other language lost or text interpolated");
            check(word.getString("imagePath").equals("custom/KEEP.png")&&word.getString("audioSl").equals("KEEP.mp3")&&word.getJSONObject("privateExtension").getBoolean("unchanged"),"Edit lost image, recording or extension");
            check(saved.getString("format").equals("SYNTHETIC_KEEP")&&saved.getJSONArray("items").getJSONObject(0).toString().equals(parent.toString()),"Editor changed placement or root format");
            byte[] unchanged=digest(catalog);
            check(!(Boolean)invoke(editor,"updateLabel",getContext(),"synthetic_word","zz","invalid")&&!(Boolean)invoke(editor,"updateSpeechText",getContext(),"synthetic_word","uk"," "),"Invalid language or empty speech accepted");
            check(java.util.Arrays.equals(unchanged,digest(catalog)),"Rejected edit changed data");
            check((Boolean)invoke(editor,"updateLabelSl",getContext(),"synthetic_word","Nova žlica"),"Legacy edit failed");
            word=new org.json.JSONObject(new String(readAll(catalog),"UTF-8")).getJSONArray("items").getJSONObject(1);
            check(word.getJSONObject("labelByLanguage").getString("sl").equals("Nova žlica")&&word.getString("labelUk").equals("Їжа Ґанна"),"Legacy edit left stale map or lost UK");
            Class<?> sourceType=loader.loadClass("com.rehab2.aac.IconSource");Object source=java.lang.Enum.valueOf((Class)sourceType,"CUSTOM");
            Class<?> newType=loader.loadClass("com.rehab2.aac.AacEditorStorage$NewIcon"),copyType=loader.loadClass("com.rehab2.aac.AacEditorStorage$CopyIcon");
            Class<?>[] args={String.class,String.class,String.class,String.class,sourceType,String.class,String.class};
            Object fresh=newType.getConstructor(args).newInstance("synthetic_uk","synthetic_parent","Вода","Хочу води.",source,"custom/KEEP.png","uk");
            check((Boolean)invoke(editor,"addNewChildIcon",getContext(),fresh),"UK child creation failed");
            Object copy=copyType.getConstructor(args).newInstance("synthetic_word","synthetic_copy","Чай","Хочу чаю.",source,"custom/KEEP.png","uk");
            check((Boolean)invoke(editor,"copyIconAsSibling",getContext(),copy),"UK copy creation failed");
            saved=new org.json.JSONObject(new String(readAll(catalog),"UTF-8"));org.json.JSONArray all=saved.getJSONArray("items");
            for(int i=2;i<4;i++){org.json.JSONObject added=all.getJSONObject(i);check(added.getString("baseLanguage").equals("uk")&&added.optString("labelSl").isEmpty()&&added.getJSONObject("speechTextByLanguage").has("uk")&&!added.getJSONObject("speechTextByLanguage").has("sl"),"UK creation inherited false SL translation");}
            check(!all.getJSONObject(3).has("audioSl")&&all.getJSONObject(1).getString("audioSl").equals("KEEP.mp3"),"Copy reused source speech or deleted original recording");
            check(all.getJSONObject(0).getJSONArray("children").length()==3&&all.getJSONObject(0).getJSONArray("placements").getJSONObject(0).getInt("position5x5")==7,"Creation moved icons or lost links");
            check(invoke(editor,"workflowStatusCode","DELA").equals("PASS")&&invoke(editor,"workflowStatusCode","NE DELA").equals("FAIL")&&invoke(editor,"workflowStatusCode","unknown").equals("NOT_TESTED"),"Legacy workflow meaning changed");
        } finally {
            if(before!=null){try(FileOutputStream out=new FileOutputStream(catalog)){out.write(before);}}
            else check(catalog.delete(),"Synthetic catalog cleanup failed");
        }
    }
    private static byte[] readAll(File file)throws Exception {
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
        try(java.io.FileInputStream in=new java.io.FileInputStream(file)){byte[] buffer=new byte[8192];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);}
        return out.toByteArray();
    }
    private void testZipMessages(ClassLoader loader,Object l10n)throws Exception {
        Object preflight=loader.loadClass("com.rehab2.aac.AacPackImportPreflight").getField("INSTANCE").get(null);
        java.lang.reflect.Method inspect=preflight.getClass().getDeclaredMethod("inspect",java.util.zip.ZipInputStream.class);inspect.setAccessible(true);
        for(String path:new String[]{"data/aac_items.json","../outside.json","icons/custom/../../outside.png"}) {
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(bytes)) {
                zip.putNextEntry(new java.util.zip.ZipEntry(path));zip.write("{\"items\":[]}".getBytes("UTF-8"));zip.closeEntry();
            }
            Object result;try(java.util.zip.ZipInputStream zip=new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray()))){result=inspect.invoke(preflight,zip);}
            if(path.equals("data/aac_items.json")) {
                check(result.getClass().getSimpleName().equals("Success"),"Valid ZIP rejected after localization");
                java.util.List<?> warnings=(java.util.List<?>)invoke(result,"getIntegrityWarnings");check(!warnings.isEmpty(),"Missing profiles warning lost");
                for(Object message:warnings) {
                    Object stored=invoke(l10n,"messageToJson",message),restored=invoke(l10n,"messageFromJson",stored);
                    check(invoke(restored,"render","sl").equals(invoke(message,"render","sl"))&&invoke(restored,"render","uk").equals(invoke(message,"render","uk")),"ZIP warning persisted display language instead of identity");
                }
            } else {
                check(result.getClass().getSimpleName().equals("Rejected"),"Unsafe ZIP path accepted after localization");
                Object reason=invoke(result,"getReason"),restored=invoke(l10n,"messageFromJson",invoke(l10n,"messageToJson",reason));
                String sl=(String)invoke(restored,"render","sl"),uk=(String)invoke(restored,"render","uk");
                check(sl.contains("Nevarna pot")&&uk.contains("Небезпечний шлях")&&sl.contains(path)&&uk.contains(path),"Technical path changed or error language mixed");
            }
        }
    }
    /** Real installed storage code; all fixtures live beneath this test APK's own UID. */
    private String testOrientationStorage()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test sandbox required");
        final File sandbox=new File(getContext().getExternalFilesDir(null),"orientation-storage-"+java.util.UUID.randomUUID());
        check(sandbox.mkdirs(),"Could not create isolated fixture");
        android.content.Context isolated=new android.content.ContextWrapper(getContext()) {
            @Override public File getExternalFilesDir(String type){return sandbox;}
        };
        ClassLoader loader=new dalvik.system.PathClassLoader(getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir,getClass().getClassLoader());
        Class<?> settingsClass=loader.loadClass("com.rehab2.aac.StatusOrientationSettings");
        Object api=settingsClass.getField("Companion").get(null);
        File file=(File)invoke(api,"settingsFile",isolated);check(file.getCanonicalPath().startsWith(sandbox.getCanonicalPath()+File.separator),"Fixture escaped sandbox");
        check(file.getParentFile().mkdirs(),"Fixture directory missing");
        byte[] corrupt="{\"enabled\":false,\"unfinished\":".getBytes("UTF-8");
        try(FileOutputStream output=new FileOutputStream(file)){output.write(corrupt);}
        invoke(api,"load",isolated);
        check(java.util.Arrays.equals(corrupt,readAll(file)),"Reading corrupt orientation settings overwrote original bytes");
        check(file.delete(),"Cannot remove own corrupt fixture");
        invoke(api,"load",isolated);check(!file.exists(),"Reading missing orientation settings wrote defaults");
        String legacy="{\"enabled\":false,\"speakGreeting\":false,\"speakDate\":true,\"speakTime\":false,\"weatherEnabled\":true,\"weatherSourceUrl\":\"  https://example.invalid/weather  \",\"selectedWeatherSourceName\":\"Мій vir čšž\",\"lastUpdatedAt\":17,\"futureExtension\":{\"value\":42}}";
        try(FileOutputStream output=new FileOutputStream(file)){output.write(legacy.getBytes("UTF-8"));}
        Object loaded=invoke(api,"load",isolated);
        check(Boolean.FALSE.equals(invoke(loaded,"getEnabled"))&&Boolean.TRUE.equals(invoke(loaded,"getSpeakWeather")),"Legacy toggles changed");
        check(invoke(loaded,"getWeatherSourceUrl").equals("https://example.invalid/weather")&&invoke(loaded,"getSelectedWeatherSourceName").equals("Мій vir čšž"),"Legacy source normalization failed");
        check(java.util.Arrays.equals(legacy.getBytes("UTF-8"),readAll(file)),"Read normalization rewrote legacy file");
        Object changed=settingsClass.getConstructor(boolean.class,boolean.class,boolean.class,boolean.class,boolean.class,String.class,String.class,long.class,String.class)
            .newInstance(true,false,false,true,false,"https://example.invalid/changed","Особистий čšž",19L,"custom");
        check(Boolean.TRUE.equals(invoke(api,"save",isolated,changed)),"Explicit save failed");
        org.json.JSONObject saved=new org.json.JSONObject(new String(readAll(file),"UTF-8"));
        check(saved.getJSONObject("futureExtension").getInt("value")==42,"Save lost unknown legacy extension");
        check(saved.getString("selectedWeatherSourceName").equals("Особистий čšž")&&!saved.getBoolean("speakDate"),"Save changed requested values");
        byte[] complete=readAll(file);
        // A killed staged writer must not make readers choose its incomplete bytes.
        File interruptedFile=new File(file+".rehab-pending");
        try(FileOutputStream interrupted=new FileOutputStream(interruptedFile)){interrupted.write("{\"partial\":".getBytes("UTF-8"));}
        Object restored=invoke(api,"load",isolated);
        check(java.util.Arrays.equals(complete,readAll(file))&&Boolean.FALSE.equals(invoke(restored,"getSpeakDate")),"Interrupted save lost last completed settings");
        check(interruptedFile.delete(),"Cannot remove synthetic pending write");
        byte[] oversized=new byte[131072];java.util.Arrays.fill(oversized,(byte)'x');
        try(FileOutputStream output=new FileOutputStream(file)){output.write(oversized);}
        invoke(api,"load",isolated);check(java.util.Arrays.equals(oversized,readAll(file)),"Oversized input overwritten");
        check(Boolean.FALSE.equals(invoke(api,"save",isolated,changed))&&java.util.Arrays.equals(oversized,readAll(file)),"Explicit save silently replaced unreadable original");
        try(FileOutputStream output=new FileOutputStream(file)){output.write(corrupt);}
        check(Boolean.FALSE.equals(invoke(api,"save",isolated,changed))&&java.util.Arrays.equals(corrupt,readAll(file)),"Corrupt source was silently overwritten on save");
        java.io.ByteArrayOutputStream invalidUtf=new java.io.ByteArrayOutputStream();
        invalidUtf.write("{\"selectedWeatherSourceName\":\"".getBytes("UTF-8"));invalidUtf.write(255);invalidUtf.write("\"}".getBytes("UTF-8"));
        byte[] invalidEncoding=invalidUtf.toByteArray();try(FileOutputStream output=new FileOutputStream(file)){output.write(invalidEncoding);}
        invoke(api,"load",isolated);
        check(Boolean.FALSE.equals(invoke(api,"save",isolated,changed))&&java.util.Arrays.equals(invalidEncoding,readAll(file)),"Invalid UTF-8 was silently converted and overwritten");
        check(file.delete(),"Cannot remove own invalid fixture after rejection");
        check(Boolean.FALSE.equals(invoke(api,"save",isolated,changed))&&!file.exists(),"Lost current file with recovery history was silently seeded");
        check(new File(file+".rehab-previous").delete(),"Cannot remove synthetic previous generation before fresh-store test");
        check(Boolean.TRUE.equals(invoke(api,"save",isolated,changed))&&changed.equals(invoke(api,"load",isolated)),"Explicit fresh save or subsequent read failed");
        android.content.Context unavailable=new android.content.ContextWrapper(getContext()) {@Override public File getExternalFilesDir(String type){return null;}};
        check(invoke(api,"load",unavailable)!=null&&Boolean.FALSE.equals(invoke(api,"save",unavailable,changed)),"Unavailable storage did not fail safely");
        return "PASS installed APK: corrupt/missing/legacy/oversized read preserves original, explicit atomic save preserves extensions and Unicode, interrupted write recovers last complete file, invalid-source save and unavailable storage rejected; inspector UID only";
    }
    private void testOrientationLanguages(ClassLoader loader,Object l10n)throws Exception {
        Object speaker=loader.loadClass("com.rehab2.aac.StatusOrientationSpeaker").getField("INSTANCE").get(null);
        File settings=new File(getContext().getExternalFilesDir(null),"NovaRehab/data/status_orientation_settings.json");
        byte[] previous=settings.exists()?readAll(settings):null;settings.getParentFile().mkdirs();
        String oldUi=(String)invoke(l10n,"ui",getContext());
        try {
            org.json.JSONObject enabled=new org.json.JSONObject().put("enabled",true).put("speakGreeting",true).put("speakDate",true).put("speakTime",true)
                .put("speakWeather",false).put("weatherSourceUrl","https://example.invalid").put("selectedWeatherSourceName","synthetic");
            try(FileOutputStream file=new FileOutputStream(settings)){file.write(enabled.toString().getBytes("UTF-8"));}
            java.util.Calendar c=java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));c.clear();c.set(2026,11,11,9,5);
            invoke(l10n,"setUi",getContext(),"sl");
            String uk=(String)invoke(speaker,"buildBaseSpeechText",getContext(),c,"uk");
            check(uk.startsWith("Доброго ранку. Сьогодні п'ятниця, 11 грудня.")&&uk.contains("09:05")&&!uk.contains("Danes"),"Spoken orientation follows UI instead of patient language");
            invoke(l10n,"setUi",getContext(),"uk");
            String sl=(String)invoke(speaker,"buildBaseSpeechText",getContext(),c,"sl");
            check(sl.startsWith("Dobro jutro. Danes je petek, enajsti december.")&&sl.contains("09:05")&&!sl.contains("Сьогодні"),"Slovenian date speech changed or mixed languages");
            check(invoke(speaker,"buildBaseSpeechText",getContext(),c,"zz").equals(""),"Unsupported patient language silently speaks Slovenian");
            for(int month=0;month<12;month++)for(int day=1;day<=28;day++) {
                c.set(2026,month,day,19,4);
                for(String language:new String[]{"sl","uk"}) {
                    String text=(String)invoke(speaker,"buildBaseSpeechText",getContext(),c,language);
                    check(!text.contains("{")&&text.contains("19:04")&&!text.contains("content.orientation"),"Missing calendar translation");
                }
            }
            for(int day=29;day<=31;day++) {
                c.set(2026,0,day,0,1);
                for(String language:new String[]{"sl","uk"})check(!((String)invoke(speaker,"buildBaseSpeechText",getContext(),c,language)).contains("{"),"Missing late-month ordinal");
            }
            enabled.put("enabled",false);try(FileOutputStream file=new FileOutputStream(settings)){file.write(enabled.toString().getBytes("UTF-8"));}
            check(invoke(speaker,"buildBaseSpeechText",getContext(),c,"uk").equals(""),"Disabled date speech became enabled");
        } finally {
            invoke(l10n,"setUi",getContext(),oldUi);
            if(previous==null)settings.delete();else try(FileOutputStream file=new FileOutputStream(settings)){file.write(previous);}
        }
        Object weather=loader.loadClass("com.rehab2.aac.WeatherClient").getField("INSTANCE").get(null);
        java.lang.reflect.Method parse=weather.getClass().getDeclaredMethod("parseOpenMeteo",String.class,String.class);parse.setAccessible(true);
        for(String body:new String[]{"{\"current\":{\"temperature_2m\":-2,\"weather_code\":71}}","{\"current_weather\":{\"temperature\":-2,\"weathercode\":71}}"}) {
            String sl=(String)parse.invoke(weather,body,"sl"),uk=(String)parse.invoke(weather,body,"uk");
            check(sl.equals("Zunaj je približno "+java.text.NumberFormat.getInstance(new java.util.Locale("sl")).format(-2)+" stopinj, sneg."),"Slovenian weather changed: "+sl);
            check(uk.equals("Надворі приблизно "+java.text.NumberFormat.getInstance(new java.util.Locale("uk")).format(-2)+" градусів, сніг."),"Ukrainian weather mixed languages: "+uk);
            check(parse.invoke(weather,body,"zz")==null,"Unsupported weather language silently translated");
        }
        check(parse.invoke(weather,"{\"current\":{}}","uk")==null,"Missing temperature invented");
    }
    /** Read-only helper checks on an unattached instance using this inspector's own UID.
     * Does not start a screen, bypass a PIN, or read the installed patient's files. */
    private void testPackDiagnosticRendering(ClassLoader loader,Object l10n)throws Exception {
        final Object[] holder=new Object[1];final Throwable[] failure=new Throwable[1];
        runOnMainSync(new Runnable(){public void run(){try {
            holder[0]=loader.loadClass("com.rehab2.AacPackSettingsActivity").getConstructor().newInstance();
            java.lang.reflect.Method attach=android.content.ContextWrapper.class.getDeclaredMethod("attachBaseContext",android.content.Context.class);
            attach.setAccessible(true);attach.invoke(holder[0],getContext());
        }catch(Throwable e){failure[0]=e;}}});
        if(failure[0]!=null)throw new RuntimeException(failure[0]);Object activity=holder[0];
        java.lang.reflect.Method inspect=activity.getClass().getDeclaredMethod("readLocalProfileSummary",File.class);inspect.setAccessible(true);
        java.lang.reflect.Method report=activity.getClass().getDeclaredMethod("renderImportReport",String.class);report.setAccessible(true);
        java.lang.reflect.Method label=activity.getClass().getDeclaredMethod("itemLabel",org.json.JSONObject.class);label.setAccessible(true);
        java.lang.reflect.Method storedLabel=activity.getClass().getDeclaredMethod("storedItemLabel",org.json.JSONObject.class,String.class);storedLabel.setAccessible(true);
        java.lang.reflect.Method hasText=activity.getClass().getDeclaredMethod("itemHasLabelOrText",org.json.JSONObject.class);hasText.setAccessible(true);
        File synthetic=new File(getContext().getCacheDir(),"synthetic-localized-profile.json");
        String oldUi=(String)invoke(l10n,"ui",getContext());
        try {
            String originalName="ČŠŽ — Оригінал: Її Ґґ";
            String[] records={"","   ","{broken","{}",new org.json.JSONObject().put("id","synthetic-owner").put("name",originalName).toString(),new String(new char[65537]).replace('\0','x')};
            boolean[] invalid={true,true,true,false,false,false};
            for(String language:new String[]{"sl","uk"}) {
                invoke(l10n,"setUi",getContext(),language);
                org.json.JSONObject icon=new org.json.JSONObject().put("id","synthetic-icon").put("labelSl","VODA").put("labelUk","ВОДА")
                    .put("labelByLanguage",new org.json.JSONObject().put("de","WASSER"));
                String beforeIcon=icon.toString();
                check(label.invoke(activity,icon).equals(language.equals("sl")?"VODA":"ВОДА"),"Library label ignores selected UI language");
                check(storedLabel.invoke(activity,icon,"sl").equals("VODA")&&storedLabel.invoke(activity,icon,"de").equals("WASSER"),"Editor language reads display fallback");
                check(storedLabel.invoke(activity,icon,"fr").equals(""),"Missing translation invented");
                check(beforeIcon.equals(icon.toString()),"Library read modified translations");
                org.json.JSONObject onlyUk=new org.json.JSONObject().put("baseLanguage","uk").put("labelByLanguage",new org.json.JSONObject().put("uk","ВОДА"));
                check((Boolean)hasText.invoke(activity,onlyUk),"Valid non-Slovenian content considered empty");
                check(storedLabel.invoke(activity,onlyUk,"sl").equals(""),"Ukrainian-only label copied to Slovenian field");
                for(int index=0;index<records.length;index++) {
                    try(FileOutputStream file=new FileOutputStream(synthetic)){file.write(records[index].getBytes("UTF-8"));}
                    byte[] before=digest(synthetic);Object result=inspect.invoke(activity,synthetic);
                    java.lang.reflect.Method bad=result.getClass().getDeclaredMethod("isEmptyOrInvalid");bad.setAccessible(true);
                    check((Boolean)bad.invoke(result)==invalid[index],"Profile validity depends on warning language");
                    check(java.util.Arrays.equals(before,digest(synthetic)),"Diagnostic rewrote original profile");
                    java.lang.reflect.Method warnings=result.getClass().getDeclaredMethod("getWarnings");warnings.setAccessible(true);
                    if(index==0)check(warnings.invoke(result).toString().contains(language.equals("uk")?"порожній":"prazen"),"Profile warning has wrong language");
                    if(index==4){java.lang.reflect.Method name=result.getClass().getDeclaredMethod("getDisplayName");name.setAccessible(true);check(name.invoke(result).equals(originalName),"Original profile name translated");}
                }
                String legacy="Izvirno poročilo / оригінал {state}";
                check(((String)report.invoke(activity,legacy)).contains(legacy),"Legacy report rewritten");
                org.json.JSONObject record=new org.json.JSONObject().put("reportVersion",1).put("at",1796947200000L).put("state","success")
                    .put("imported",1234).put("skipped",2).put("importedCounts",new org.json.JSONArray("[1,2,3,4,5,6]"))
                    .put("skippedCounts",new org.json.JSONArray("[0,0,0,0,0,0]"));
                String rendered=(String)report.invoke(activity,record.toString());
                check(!rendered.startsWith("{")&&rendered.contains((String)invoke(l10n,"number",1234,language)),"Import history exposed JSON or wrong number locale");
                check(!rendered.contains(language.equals("uk")?"Uvoženo":"Імпортовано"),"Import history mixed languages");
                testRepairReportRendering(loader,l10n,activity,language);
            }
        } finally {synthetic.delete();invoke(l10n,"setUi",getContext(),oldUi);}
    }
    private void testRepairReportRendering(ClassLoader loader,Object l10n,Object activity,String language)throws Exception {
        // Render synthetic outcomes only. Never invoke the layout repair operation.
        Class<?> resultType=loader.loadClass("com.rehab2.aac.AacCoreV2HomeRepair$Result");
        java.lang.reflect.Method render=activity.getClass().getDeclaredMethod("buildCoreV2HomeRepairResultMessage",resultType);render.setAccessible(true);
        org.json.JSONObject issue=new org.json.JSONObject().put("messageVersion",1).put("key","screen.repair.missingItems")
            .put("arguments",new org.json.JSONObject().put("ids","synthetic_KEEP")).put("failed",true);
        Object reason=invoke(l10n,"messageFromJson",issue);
        Class<?> failureType=loader.loadClass("com.rehab2.aac.AacCoreV2HomeRepair$Result$Failure");
        Object failure=failureType.getConstructor(reason.getClass(),String.class).newInstance(reason,"/synthetic/KEEP");
        String text=(String)render.invoke(activity,failure);
        check(text.contains(language.equals("uk")?"Відсутні захищені":"Manjkajo zaščitene")&&text.contains("synthetic_KEEP")&&text.contains("/synthetic/KEEP"),"Repair failure mixed language or lost technical reference");
        check(!text.contains("Report path:")&&!text.contains("executed:"),"Repair failure left English headings");
        java.lang.reflect.Constructor<?> ctor=loader.loadClass("com.rehab2.aac.AacCoreV2HomeRepair$Result$Success").getConstructors()[0];
        Class<?>[] types=ctor.getParameterTypes();Object[] args=new Object[types.length];
        for(int i=0;i<types.length;i++) {
            if(types[i]==int.class)args[i]=0;
            else if(types[i]==boolean.class)args[i]=true;
            else if(types[i]==File.class)args[i]=new File("/synthetic/KEEP");
            else if(types[i]==String.class)args[i]=i==types.length-1?"screen.repair.alreadyMatched":"synthetic_KEEP";
            else if(java.util.List.class.isAssignableFrom(types[i]))args[i]=java.util.Collections.singletonList("synthetic_KEEP");
            else throw new AssertionError("Unrecognized repair fixture field");
        }
        text=(String)render.invoke(activity,ctor.newInstance(args));
        check(text.contains(language.equals("uk")?"БЕЗ ЗМІН":"BREZ SPREMEMB")&&text.contains(language.equals("uk")?"Виконано: Так":"Izvedeno: Da"),"Repair success has wrong locale");
        check(!text.contains("fixed row changed:")&&!text.contains("Reason:"),"Repair success mixed languages");
    }
    private void testMailReportLanguages(ClassLoader loader,Object l10n)throws Exception {
        Object reports=loader.loadClass("com.rehab2.settings.MailReports").getField("INSTANCE").get(null);
        String original="No coffee? Її čšž {language}";
        org.json.JSONObject contentSl=new org.json.JSONObject().put("label","KAVA").put("speech","Prosim kavo.")
            .put("motif","Skodelica kave.").put("reason","Kava je izrecno omenjena.").put("placement","Predlog pod PIJAČA.").put("meaning","Lahko bi prosila za kavo.");
        org.json.JSONObject contentUk=new org.json.JSONObject().put("label","КАВА").put("speech","Прошу каву.")
            .put("motif","Чашка кави.").put("reason","Каву прямо згадано.").put("placement","Пропозиція до меню НАПОЇ.").put("meaning","Можна попросити каву.");
        org.json.JSONObject draft=new org.json.JSONObject().put("question",original)
            .put("labelSl","KAVA").put("speechSl","Prosim kavo.").put("meaningSl","Lahko bi prosila za kavo.")
            .put("content",new org.json.JSONObject().put("sl",contentSl).put("uk",contentUk));
        org.json.JSONObject row=new org.json.JSONObject().put("source","peer_microphone").put("language","en").put("text",original)
            .put("translations",new org.json.JSONObject().put("sl","Brez kave?").put("uk","Без кави?"));
        String before=row.toString()+draft.toString();
        String previous=(String)invoke(l10n,"ui",getContext());
        try {
            invoke(l10n,"setUi",getContext(),"sl");
            String uk=(String)invoke(reports,"callBody","uk",java.util.Arrays.asList(row),new org.json.JSONArray().put(draft),false,false);
            invoke(l10n,"setUi",getContext(),"uk");
            String sl=(String)invoke(reports,"callBody","sl",java.util.Arrays.asList(row),new org.json.JSONArray().put(draft),false,false);
            check(uk.contains("Каву прямо згадано.")&&uk.contains("Без кави?")&&!uk.contains("Kava je izrecno omenjena.")&&!uk.contains("Brez kave?"),"UK recipient received SL draft or translation");
            check(sl.contains("Kava je izrecno omenjena.")&&sl.contains("Brez kave?")&&!sl.contains("Каву прямо згадано.")&&!sl.contains("Без кави?"),"SL recipient received UK draft or translation");
            check(sl.contains(original)&&uk.contains(original),"Original call quote rewritten");
            check(!uk.contains("Невідомий мовець"),"Known microphone source became unknown");
            check(before.equals(row.toString()+draft.toString()),"Rendering changed stored report evidence");
            org.json.JSONObject legacy=new org.json.JSONObject(draft.toString());legacy.remove("content");
            org.json.JSONObject oldRow=new org.json.JSONObject(row.toString());oldRow.remove("translations");oldRow.put("translationSl","Brez kave?");
            String legacyUk=(String)invoke(reports,"callBody","uk",java.util.Arrays.asList(oldRow),new org.json.JSONArray().put(legacy),false,false);
            check(legacyUk.contains("Lahko bi prosila za kavo.")&&legacyUk.contains(original),"Legacy source evidence lost");
            check(legacyUk.contains("Переклад недоступний")&&!legacyUk.contains("Brez kave?"),"Legacy Slovenian translation mislabeled as Ukrainian");
            org.json.JSONObject sameLanguage=new org.json.JSONObject(row.toString()).put("language","uk").put("text","Не хочу кави.");
            String same=(String)invoke(reports,"callBody","uk",java.util.Arrays.asList(sameLanguage),new org.json.JSONArray(),false,false);
            check(same.contains("Не хочу кави.")&&!same.contains("Без кави?"),"Same-language original replaced or duplicated by translation");
        } finally {invoke(l10n,"setUi",getContext(),previous);}
    }
    private String testSelectedTemplate()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850"),"Test sandbox required");
        String apk=getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir;
        ClassLoader loader=new dalvik.system.PathClassLoader(apk,getClass().getClassLoader());
        Class<?> dbType=loader.loadClass("com.rehab2.data.RehabDatabase");
        Class<?> storeType=loader.loadClass("com.rehab2.settings.SettingsStore");
        Object store=storeType.getConstructor(android.content.Context.class,dbType).newInstance(getContext(),dbType.getConstructor(android.content.Context.class).newInstance(getContext()));
        Object csv=loader.loadClass("com.rehab2.settings.SettingsCsv").getField("INSTANCE").get(null);
        String source=syntheticProfile(loader,"sl");
        java.util.Map<String,String> values=new java.util.LinkedHashMap<>();
        values.put("learning.level","4");values.put("games.memoryPairs","3");values.put("learning.rounds","9");
        invoke(store,"save",source,invoke(invoke(store,"read",source),"getRevision"),values,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        try {
            for(String language:new String[]{"sl","uk"}) {
                String target=syntheticProfile(loader,language.equals("sl")?"uk":"sl");
                Object from=invoke(store,"read",source),before=invoke(store,"read",target);
                String prior=((org.json.JSONObject)invoke(before,"getValues")).toString();
                long revision=(Long)invoke(before,"getRevision");
                int history=((java.util.List<?>)invoke(store,"history",target)).size();
                byte[] bytes=(byte[])invoke(csv,"exportSelectedTemplate",from,language,java.util.Arrays.asList("learning.level","games.memoryPairs"));
                File file=new File(getContext().getExternalFilesDir(null),"fg-selected-template-"+language+".csv");
                try(java.io.FileOutputStream output=new java.io.FileOutputStream(file)){output.write(bytes);}
                bytes=java.nio.file.Files.readAllBytes(file.toPath());
                String content=new String(bytes,"UTF-8");
                check(!content.contains(source)&&!content.contains(target)&&!content.contains("learning.rounds"),"Selected export leaked identity or unselected field");
                Object preview=invoke(csv,"preview",bytes,before,true);
                java.util.Map<?,?> changes=(java.util.Map<?,?>)invoke(preview,"getChanges");
                check((Boolean)invoke(preview,"getValid")&&changes.size()==2&&"4".equals(changes.get("learning.level"))&&"3".equals(changes.get("games.memoryPairs")),"Selected template lost fields or stable values");
                check(!(Boolean)invoke(invoke(csv,"preview",bytes,before,false),"getValid"),"Template accepted without explicit mode");
                check(((org.json.JSONObject)invoke(invoke(store,"read",target),"getValues")).toString().equals(prior),"Preview wrote settings");
                String transaction=(String)invoke(preview,"getExportId");
                invoke(store,"save",target,revision,changes,"template","local_pin","",transaction);
                invoke(store,"save",target,revision,changes,"template","local_pin","",transaction);
                Object after=invoke(store,"read",target);org.json.JSONObject actual=(org.json.JSONObject)invoke(after,"getValues");
                check(actual.getInt("level")==4&&actual.getInt("memoryPairs")==3&&actual.getInt("rounds")==new org.json.JSONObject(prior).getInt("rounds"),"Import changed an unselected value");
                org.json.JSONObject original=new org.json.JSONObject(prior);
                check(original.length()==actual.length(),"Template changed snapshot shape");
                for(java.util.Iterator<String> keys=original.keys();keys.hasNext();){String key=keys.next();
                    if(!key.equals("level")&&!key.equals("memoryPairs"))check(original.get(key).toString().equals(actual.get(key).toString()),"Template changed another setting");
                }
                Object sourceAfter=invoke(store,"read",source);
                check(invoke(sourceAfter,"getRevision").equals(invoke(from,"getRevision"))&&((org.json.JSONObject)invoke(sourceAfter,"getValues")).toString().equals(((org.json.JSONObject)invoke(from,"getValues")).toString()),"Target import changed source patient");
                check(((java.util.List<?>)invoke(store,"history",target)).size()==history+1,"Replayed import duplicated history");
                for(String forbidden:new String[]{"learning.voice","games.puzzlePhotosEnabled","usage.tracking","mirror.mirrorPhoto","modules.moduleOrder"}) {
                    boolean denied=false;try{invoke(csv,"exportSelectedTemplate",from,language,java.util.Arrays.asList(forbidden));}catch(java.lang.reflect.InvocationTargetException expected){denied=true;}
                    check(denied,"Unsafe selected template accepted");
                }
                check(java.util.Arrays.equals(bytes,java.nio.file.Files.readAllBytes(file.toPath())),"Import modified original template");
                long finalRevision=(Long)invoke(after,"getRevision");
                invoke(store,"close");
                store=storeType.getConstructor(android.content.Context.class,dbType).newInstance(getContext(),dbType.getConstructor(android.content.Context.class).newInstance(getContext()));
                Object reopened=invoke(store,"read",target);
                check(invoke(reopened,"getRevision").equals(finalRevision)&&((org.json.JSONObject)invoke(reopened,"getValues")).toString().equals(actual.toString()),"Reopen lost selected import");
            }
        } finally {invoke(store,"close");}
        return "PASS installed APK: selected SL/UK CSV disk round-trip, opposite-language synthetic owner, explicit mode, preview no-write, subset-only atomic import, idempotent audit, forbidden fields, immutable source and encrypted reopen; inspector UID only";
    }
    private String testLocalization()throws Exception {
        check(getContext().getPackageName().equals("com.novarehab.ui850")||getContext().getPackageName().equals("com.rehab2.cdprobe"),"Test sandbox required");
        String apk=getContext().getPackageManager().getApplicationInfo("com.rehab2",0).sourceDir;
        ClassLoader loader=new dalvik.system.PathClassLoader(apk,getClass().getClassLoader());
        Class<?> dbType=loader.loadClass("com.rehab2.data.RehabDatabase");Object db=dbType.getConstructor(android.content.Context.class).newInstance(getContext());
        Object store=loader.loadClass("com.rehab2.settings.SettingsStore").getConstructor(android.content.Context.class,dbType).newInstance(getContext(),db);
        Object csv=loader.loadClass("com.rehab2.settings.SettingsCsv").getField("INSTANCE").get(null);
        Object l10n=loader.loadClass("com.rehab2.settings.L10n").getField("INSTANCE").get(null);
        Object reports=loader.loadClass("com.rehab2.settings.SettingsReports").getField("INSTANCE").get(null);
        Object delivery=loader.loadClass("com.rehab2.settings.RecipientDelivery").getField("INSTANCE").get(null);
        invoke(l10n,"init",getContext());
        testCalendarDates(loader,l10n);
        testHistoricalAgeReport(loader);
        testReportUiLanguage(loader,l10n);
        Object reportDates=loader.loadClass("com.rehab2.settings.ReportDates").getField("INSTANCE").get(null);
        java.util.TimeZone ljubljana=java.util.TimeZone.getTimeZone("Europe/Ljubljana");
        for(int[] day:new int[][]{{2026,2,29,23},{2026,9,25,25},{2026,11,11,24}}){
            java.util.Calendar date=java.util.Calendar.getInstance(ljubljana);date.clear();date.set(day[0],day[1],day[2],12,0);
            long start=(Long)invoke(reportDates,"dayStart",date.getTimeInMillis(),ljubljana),end=(Long)invoke(reportDates,"dayEnd",date.getTimeInMillis(),ljubljana);
            String iso=String.format(java.util.Locale.ROOT,"%04d-%02d-%02d",day[0],day[1]+1,day[2]);
            check(((Long)invoke(reportDates,"calendarDay",iso,ljubljana)).longValue()==start,"Calendar report selection interpreted as UTC");
            check(end-start+1==day[3]*3600000L,"Local report day lost or included an extra DST hour");
            date.setTimeInMillis(end);check(date.get(java.util.Calendar.DAY_OF_MONTH)==day[2]&&date.get(java.util.Calendar.HOUR_OF_DAY)==23,"Report range includes following local day");
        }
        boolean skippedDay=false;try{invoke(reportDates,"calendarDay","2011-12-30",java.util.TimeZone.getTimeZone("Pacific/Apia"));}catch(java.lang.reflect.InvocationTargetException expected){skippedDay=true;}
        check(skippedDay,"A wholly skipped civil date was silently shifted");
        for(String[] item:new String[][]{{"2018-11-04","America/Sao_Paulo","23"},{"2015-11-01","America/Havana","25"},{"2011-12-29","Pacific/Apia","24"}}) {
            java.util.TimeZone zone=java.util.TimeZone.getTimeZone(item[1]);
            long start=(Long)invoke(reportDates,"calendarDay",item[0],zone),end=(Long)invoke(reportDates,"dayEnd",start,zone);
            check(end-start+1==Long.parseLong(item[2])*3600000L,"Midnight gap/fold/skipped following date changed selected report period");
            check(((Long)invoke(reportDates,"dayStart",start+3600000L,zone)).longValue()==start,"Repeated midnight omitted earlier report records");
        }
        Object invitation=loader.loadClass("com.rehab2.calls.CallInvitationLink").getField("INSTANCE").get(null);
        String code=new String(new char[64]).replace('\0','a')+"."+new String(new char[48]).replace('\0','b');
        org.json.JSONObject issued=new org.json.JSONObject().put("invite",code);
        check(((String)invoke(invitation,"create",issued,"uk")).equals("https://novarehab-backend.onrender.com/call#"+code),"Old backend invitation incompatible");
        issued.put("localizedPages",1);
        for(String lang:new String[]{"sl","uk"}) {
            android.net.Uri link=android.net.Uri.parse((String)invoke(invitation,"create",issued,lang));
            check(link.getPath().equals("/call")&&link.getFragment().equals(code)&&link.getQueryParameter("lang").equals(lang),"Localized invitation lost private token or language");
        }
        check(!((String)invoke(invitation,"create",issued,"de")).contains("?"),"Unsupported invitation language advertised");
        testLocalizedEditor(loader,l10n);
        testProfileSpeechLanguages(loader);
        testMainFallbackLanguages(loader);
        testSuggestionLanguages(loader);
        testZipMessages(loader,l10n);
        testOrientationLanguages(loader,l10n);
        testPackDiagnosticRendering(loader,l10n);
        testMailReportLanguages(loader,l10n);
        Object starter=loader.loadClass("com.rehab2.aac.AacStarterContentV1").getField("INSTANCE").get(null);
        java.util.List<?> factoryItems=(java.util.List<?>)invoke(starter,"items");
        check(factoryItems.size()==490,"Localization added or removed factory icons");
        for(Object item:factoryItems)for(Object language:(java.util.List<?>)invoke(l10n,"supported")) {
            String id=(String)invoke(item,"getId");
            java.util.Map<?,?> labels=(java.util.Map<?,?>)invoke(item,"getLabelByLanguage"),speech=(java.util.Map<?,?>)invoke(item,"getSpeechTextByLanguage");
            check(labels.get(language)!=null&&!labels.get(language).toString().trim().isEmpty(),"Missing factory label: "+id+"/"+language);
            check(speech.get(language)!=null&&!speech.get(language).toString().trim().equals("."),"Invalid factory speech: "+id+"/"+language);
        }
        testGuidedLanguages(loader,l10n,starter);
        Object water=null;for(Object item:(java.util.List<?>)invoke(starter,"items"))if(invoke(item,"getId").equals("water")){water=item;break;}
        check(water!=null,"Synthetic reference concept missing");
        Object vending=loader.loadClass("com.rehab2.aac.AacVendingScenario").getField("INSTANCE").get(null);
        String oldUi=(String)invoke(l10n,"ui",getContext());
        try {
            invoke(l10n,"setUi",getContext(),"sl");
            String ukVending=(String)invoke(vending,"speechFor",getContext(),water,"uk");
            String slVending=(String)invoke(vending,"speechFor",getContext(),water,"sl");
            check(ukVending.startsWith("Будь ласка,")&&ukVending.contains("воду")&&!ukVending.contains("Prosim"),"Patient speech follows caregiver UI language");
            check(slVending.startsWith("Prosim,")&&slVending.contains("vodo")&&!slVending.contains("Будь ласка"),"Vending speech mixed languages");
            Object config=invoke(vending,"loadConfig",getContext());
            Object location=((java.util.List<?>)invoke(config,"getLocations")).get(0);
            Object machine=((java.util.List<?>)invoke(location,"getMachines")).get(0);
            check(!invoke(vending,"locationLabel",location,"uk").equals(invoke(location,"getLabelSl")),"Factory location stayed Slovenian");
            check(!invoke(vending,"machineLabel",machine,"uk").equals(invoke(machine,"getLabelSl")),"Factory machine stayed Slovenian");
            Object customMachine=machine.getClass().getConstructor(String.class,String.class,String.class,java.util.Map.class).newInstance(invoke(machine,"getId"),"Оригінал ČŠŽ",invoke(machine,"getType"),invoke(machine,"getCodes"));
            check(invoke(vending,"machineLabel",customMachine,"sl").equals("Оригінал ČŠŽ"),"Personal machine name translated");
            Object customLocation=location.getClass().getConstructor(String.class,String.class,String.class,java.util.List.class).newInstance(invoke(location,"getId"),"Моє місце",invoke(location,"getActiveMachineId"),invoke(location,"getMachines"));
            check(invoke(vending,"locationLabel",customLocation,"sl").equals("Моє місце"),"Personal location name translated");
        } finally {invoke(l10n,"setUi",getContext(),oldUi);}
        Class<?> messageType=loader.loadClass("com.rehab2.settings.L10n$Message"),pairType=loader.loadClass("kotlin.Pair");
        Object nested=messageType.getConstructor(String.class,java.util.List.class,boolean.class).newInstance("value.yes",java.util.Collections.emptyList(),false);
        java.util.List<Object> messageArguments=new java.util.ArrayList<>();
        messageArguments.add(pairType.getConstructor(Object.class,Object.class).newInstance("p0",nested));
        messageArguments.add(pairType.getConstructor(Object.class,Object.class).newInstance("p1",false));
        Object statusMessage=messageType.getConstructor(String.class,java.util.List.class,boolean.class).newInstance("screen.monitor.3e3ad9c0fc2b",messageArguments,true);
        String ukrainianStatus=(String)invoke(statusMessage,"render","uk"),slovenianStatus=(String)invoke(statusMessage,"render","sl");
        check(ukrainianStatus.contains("Так")&&ukrainianStatus.contains("Ні")&&!ukrainianStatus.contains("preverjen"),"Nested async status mixed languages");
        check(slovenianStatus.contains("Da")&&slovenianStatus.contains("Ne")&&!slovenianStatus.contains("перевірено"),"Status retained previous language");
        check((Boolean)invoke(statusMessage,"getFailed"),"Translated status changed failure state");
        Object persistedStatus=invoke(l10n,"messageFromJson",invoke(l10n,"messageToJson",statusMessage));
        check(invoke(persistedStatus,"render","uk").equals(ukrainianStatus)&&(Boolean)invoke(persistedStatus,"getFailed"),"Stored nested status lost language or failure identity");
        org.json.JSONObject statusJson=(org.json.JSONObject)invoke(l10n,"messageToJson",statusMessage);
        for(String invalidKey:new String[]{"missing.message.key","screen.monitor.3e3ad9c0fc2b.invalid"}) {
            org.json.JSONObject invalid=new org.json.JSONObject(statusJson.toString()).put("key",invalidKey);
            boolean rejected=false;try{invoke(l10n,"messageFromJson",invalid);}catch(Exception expected){rejected=true;}
            check(rejected,"Unknown persisted message silently accepted");
        }
        String verbatim="ČŠŽ — Оригінал: Її Єє Ґґ; {p0}";
        org.json.JSONObject withOriginal=new org.json.JSONObject(statusJson.toString());
        withOriginal.getJSONObject("arguments").put("p0",verbatim);
        check(((String)invoke(invoke(l10n,"messageFromJson",withOriginal),"render","uk")).contains(verbatim),"Persisted source text was translated or interpolated");
        java.util.TimeZone oldZone=java.util.TimeZone.getDefault();
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Ljubljana"));
            for(String language:new String[]{"sl","uk"}) {
                check(invoke(l10n,"timestamp","2026-12-11T00:00:00Z",language).equals(invoke(l10n,"date",1796947200000L,language)),"UTC manifest timestamp has wrong locale or zone");
                check(invoke(l10n,"timestamp","2026-12-11T01:00:00",language).equals(invoke(l10n,"date",1796947200000L,language)),"Legacy wall-clock timestamp shifted");
                check(invoke(l10n,"timestamp","2026-02-31T12:00:00Z",language).equals("2026-02-31T12:00:00Z"),"Invalid original timestamp silently rewritten");
                check(invoke(l10n,"timestamp",verbatim,language).equals(verbatim),"Unknown original timestamp rewritten");
            }
        } finally {java.util.TimeZone.setDefault(oldZone);}
        Object notes=loader.loadClass("com.rehab2.aac.LivePatientNotes").getField("INSTANCE").get(null);
        check(!(Boolean)invoke(notes,"confirmedSource","observed_unknown")&&!(Boolean)invoke(notes,"confirmedSource","OPAŽANJE: nepotrjeno / NE VEM"),"Unconfirmed observation became confirmed");
        check((Boolean)invoke(notes,"confirmedSource","PACIENT: izrecno potrjeno")&&(Boolean)invoke(notes,"confirmedSource","patient_confirmed"),"Legacy source lost its stable meaning");
        Class<?> eventType=loader.loadClass("com.rehab2.aac.LiveTestSession$Event");
        Object confirmation=eventType.getConstructor(long.class,String.class,String.class,int.class,Long.class).newInstance(6000L,"review_confirmed","Підтверджено: оригінальний запис",1,5000L);
        Object suggestions=loader.loadClass("com.rehab2.aac.LiveSuggestions").getField("INSTANCE").get(null);
        check((Boolean)invoke(suggestions,"confirms",confirmation,5000L)&&!(Boolean)invoke(suggestions,"confirms",confirmation,500L),"Confirmation depends on translated text or partial timestamp");
        Object backend=loader.loadClass("com.rehab2.aac.LiveBackend").getField("INSTANCE").get(null);
        Object safeFailure=invoke(backend,"failure",new java.io.IOException("SYNTHETIC_SECRET_MUST_NOT_BE_SHOWN"));
        check(!((String)invoke(safeFailure,"render","uk")).contains("SYNTHETIC_SECRET"),"Exception details leaked to localized error");
        Object draftContent=loader.loadClass("com.rehab2.aac.DraftContent").getField("INSTANCE").get(null);
        org.json.JSONObject draft=new org.json.JSONObject().put("id","draft_synthetic").put("baseLanguage","uk").put("question","Із запису: ČŠŽ {label}").put("image","unchanged.img");
        org.json.JSONObject multilingual=new org.json.JSONObject().put("content",new org.json.JSONObject()
            .put("sl",new org.json.JSONObject().put("label","Čaj").put("speech","Želim čaj."))
            .put("uk",new org.json.JSONObject().put("label","Чай").put("speech","Я хочу чаю.").put("meaning","Прохання").put("placement","Бажання"))
            .put("de",new org.json.JSONObject().put("label","Tee").put("speech","Ich möchte Tee.")));
        invoke(draftContent,"copyIncoming",draft,multilingual);
        invoke(draftContent,"set",draft,"uk","label","Новий підпис");
        check(draft.getJSONObject("content").getJSONObject("de").getString("speech").equals("Ich möchte Tee."),"Draft review lost extra language");
        check(draft.getJSONObject("content").getJSONObject("uk").getString("meaning").equals("Прохання")&&draft.getString("question").equals("Із запису: ČŠŽ {label}")&&draft.getString("image").equals("unchanged.img"),"Draft review lost original evidence, meaning or media");
        invoke(draftContent,"markApprovedLanguages",draft,java.util.Arrays.asList("sl","uk"));
        Object approvedDraft=invoke(draftContent,"toItem",draft);
        check(invoke(approvedDraft,"getSpeechText").equals("Я хочу чаю.")&&((java.util.Map<?,?>)invoke(approvedDraft,"getLabelByLanguage")).get("uk").equals("Новий підпис"),"Approved draft has wrong original language");
        // Provider results are synthetic; use the installed cache writer in the inspector's UID only.
        Object cache=loader.loadClass("com.rehab2.aac.AacStoredTranslationCache").getField("INSTANCE").get(null);
        Object imageStore=invoke(loader.loadClass("com.rehab2.aac.AacPatientImages").getField("INSTANCE").get(null),"store",getContext());
        String cacheOwner=(String)invoke(imageStore,"currentPatientId");
        Object paths=loader.loadClass("com.rehab2.aac.AacStoragePaths").getField("INSTANCE").get(null);
        File cacheFile=(File)invoke(paths,"getAacItemsFile",getContext());cacheFile.getParentFile().mkdirs();
        byte[] cacheBefore=cacheFile.isFile()?readAll(cacheFile):null;
        Class<?> cacheType=cache.getClass(),itemType=loader.loadClass("com.rehab2.aac.AacItem"),snapshotType=loader.loadClass("com.rehab2.aac.AacStoredTranslationCache$Snapshot"),translationType=loader.loadClass("com.rehab2.aac.AacStoredTranslationCache$Translation"),entryType=loader.loadClass("com.rehab2.aac.AacTranslationCacheEntry");
        java.lang.reflect.Method snapshotMethod=cacheType.getDeclaredMethod("captureSnapshot",android.content.Context.class,itemType,String.class);snapshotMethod.setAccessible(true);
        java.lang.reflect.Method saveTranslation=cacheType.getDeclaredMethod("saveTranslation",android.content.Context.class,itemType,String.class,translationType,snapshotType);saveTranslation.setAccessible(true);
        try {
            org.json.JSONObject sourceRow=new org.json.JSONObject().put("id","synthetic_translation").put("baseLanguage","uk").put("labelUk","Чай").put("speakTextUk","Я хочу чаю.").put("imagePath","custom/KEEP.png").put("audioSl","KEEP.mp3").put("privateExtension",42)
                .put("labelByLanguage",new org.json.JSONObject().put("uk","Чай").put("de","Tee")).put("speechTextByLanguage",new org.json.JSONObject().put("uk","Я хочу чаю.").put("de","Ich möchte Tee."));
            String cacheJson=new org.json.JSONObject().put("items",new org.json.JSONArray().put(sourceRow)).toString();
            try(FileOutputStream out=new FileOutputStream(cacheFile)){out.write(cacheJson.getBytes("UTF-8"));}
            Object jsonLoader=loader.loadClass("com.rehab2.aac.AacLocalJsonLoader").getField("INSTANCE").get(null);
            Object sourceItem=((java.util.List<?>)invoke(jsonLoader,"loadItems",getContext(),java.util.Collections.emptyList())).get(0);
            Object requestSnapshot=snapshotMethod.invoke(cache,getContext(),sourceItem,"sl");check(requestSnapshot!=null,"No legacy owner translation snapshot");
            Object translated=translationType.getConstructor(String.class,String.class,String.class,entryType).newInstance("Čaj","Želim čaj.",null,null);
            try(FileOutputStream out=new FileOutputStream(cacheFile)){out.write((cacheJson+" ").getBytes("UTF-8"));}
            byte[] edited=digest(cacheFile);
            check(!(Boolean)saveTranslation.invoke(cache,getContext(),sourceItem,"sl",translated,requestSnapshot),"Provider response overwrote intervening edit");
            check(java.util.Arrays.equals(edited,digest(cacheFile)),"Rejected translation changed file");
            requestSnapshot=snapshotMethod.invoke(cache,getContext(),sourceItem,"sl");
            String otherOwner=(String)invoke(imageStore,"createPatient");invoke(imageStore,"selectPatient",otherOwner);
            check(!(Boolean)saveTranslation.invoke(cache,getContext(),sourceItem,"sl",translated,requestSnapshot),"Translation crossed patient switch");
            check(snapshotMethod.invoke(cache,getContext(),sourceItem,"sl")==null,"Another patient can write legacy catalog");
            invoke(imageStore,"selectPatient",cacheOwner);
            check((Boolean)saveTranslation.invoke(cache,getContext(),sourceItem,"sl",translated,requestSnapshot),"Unchanged translation did not save");
            org.json.JSONObject savedTranslation=new org.json.JSONObject(new String(readAll(cacheFile),"UTF-8")).getJSONArray("items").getJSONObject(0);
            check(savedTranslation.getJSONObject("speechTextByLanguage").getString("sl").equals("Želim čaj.")&&savedTranslation.getJSONObject("speechTextByLanguage").getString("uk").equals("Я хочу чаю.")&&savedTranslation.getJSONObject("speechTextByLanguage").getString("de").equals("Ich möchte Tee."),"Translation replaced originals or other language");
            check(savedTranslation.getString("imagePath").equals("custom/KEEP.png")&&savedTranslation.getString("audioSl").equals("KEEP.mp3")&&savedTranslation.getInt("privateExtension")==42,"Translation damaged media or extension");
        } finally {
            invoke(imageStore,"selectPatient",cacheOwner);
            if(cacheBefore!=null){try(FileOutputStream out=new FileOutputStream(cacheFile)){out.write(cacheBefore);}}else check(cacheFile.delete(),"Translation test cleanup failed");
        }
        Object naturalComposition=loader.loadClass("com.rehab2.aac.AacNaturalSentenceBuilder").getField("INSTANCE").get(null);
        check(invoke(naturalComposition,"buildSentence",java.util.Arrays.asList("want","cold_water","sparkling_water"),"uk").equals("Я хочу холодної газованої води."),"UK water composition still SL or labels only");
        check(invoke(naturalComposition,"buildSentence",java.util.Arrays.asList("want","cold_water","sparkling_water"),"sl").equals("Rada bi mrzlo gazirano vodo."),"SL water composition changed");
        check(invoke(naturalComposition,"buildSentence",java.util.Arrays.asList("want","unknown"),"uk").equals(""),"Stable identifiers spoken as UK");
        Object completeComposition=loader.loadClass("com.rehab2.aac.AacSentenceBuilder").getField("INSTANCE").get(null);
        Object compositionPain=invoke(draftContent,"toItem",new org.json.JSONObject().put("id","pain").put("labelSl","pain"));
        Object compositionHead=invoke(draftContent,"toItem",new org.json.JSONObject().put("id","head").put("labelSl","head"));
        java.util.List<Object> composedItems=java.util.Arrays.asList(compositionPain,compositionHead);
        check(invoke(completeComposition,"buildSentence",composedItems,"uk").equals("У мене болить голова."),"Complete composition uses wrong language/verb");
        check(invoke(completeComposition,"buildSentence",composedItems,"sl").equals("Boli me glava."),"Complete SL composition changed");
        check(invoke(completeComposition,"buildFactorySentence",composedItems,"uk").equals(""),"Factory sentence overwrote caregiver-edited content");
        Object compositionNegative=invoke(draftContent,"toItem",new org.json.JSONObject().put("id","dont_want").put("baseLanguage","uk").put("content",new org.json.JSONObject().put("uk",new org.json.JSONObject().put("label","НЕ ХОЧУ"))));
        Object compositionWater=invoke(draftContent,"toItem",new org.json.JSONObject().put("id","water").put("labelSl","water"));
        check(invoke(completeComposition,"buildSentence",java.util.Arrays.asList(compositionNegative,compositionWater),"uk").equals("Я не хочу води."),"Stable negative meaning became affirmative without SL caption");
        check(invoke(completeComposition,"buildSentence",java.util.Arrays.asList(compositionNegative,compositionWater),"sl").equals("Nočem vode."),"SL rejection became an affirmative request");
        Object compositionMeal=invoke(draftContent,"toItem",new org.json.JSONObject().put("id","hungry_apple").put("labelSl","hungry_apple"));
        check(invoke(completeComposition,"buildSentence",java.util.Arrays.asList(compositionNegative,compositionMeal),"uk").equals("Я цього не хочу."),"Food shortcut overrode the rejection");
        Object drinkVocabulary=loader.loadClass("com.rehab2.aac.AacDrinkVocabulary").getField("INSTANCE").get(null);
        check(invoke(drinkVocabulary,"tile","ЧАЙ","uk").equals("Я хочу випити чаю."),"UK reserve drink phrase missing");
        check(invoke(drinkVocabulary,"tile","ČAJ","sl").equals("Želim piti čaj."),"SL reserve drink phrase changed");
        Object sentenceState=loader.loadClass("com.rehab2.aac.AacSentenceStateManager").getConstructor().newInstance();
        Class<?> sentenceItem=loader.loadClass("com.rehab2.aac.AacSentenceItem");
        invoke(sentenceState,"addItem",sentenceItem.getConstructor(String.class,String.class,String.class,boolean.class).newInstance("water","ВОДА",null,false));
        check(invoke(sentenceState,"getSpeakText","uk").equals("Вода."),"Protected phrase replaced by factory drink sentence");
        Object clipText=loader.loadClass("com.rehab2.settings.EventClipText").getField("INSTANCE").get(null);
        org.json.JSONObject technicalClip=new org.json.JSONObject().put("questionKind","technical_test").put("question","");
        check(((String)invoke(clipText,"question",technicalClip,"uk")).startsWith("РУЧНИЙ ТЕХНІЧНИЙ ТЕСТ"),"Technical test question still SL");
        String pageOriginal="  ОРИГІНАЛ Її Єє Ґґ — ČŠŽ {p0}  ";
        org.json.JSONObject languageNode=new org.json.JSONObject().put("id","custom_page_item").put("baseLanguage","uk").put("title",pageOriginal).put("label",pageOriginal).put("speechText",pageOriginal).put("children",new org.json.JSONArray())
            .put("labelByLanguage",new org.json.JSONObject().put("sl","").put("de","Deutsch"))
            .put("speechTextByLanguage",new org.json.JSONObject().put("de","Meine Aussage."))
            .put("questionByLanguage",new org.json.JSONObject().put("fr","Quelle?"))
            .put("imagePath","custom/KEEP.png").put("audioSl","KEEP.mp3").put("actionType","open_page").put("targetPageId","KEEP_PAGE").put("userEdited",true);
        Object oldPageRepository=loader.loadClass("com.rehab2.aac.AacRepository").getConstructor(android.content.Context.class).newInstance(getContext());
        java.lang.reflect.Method parseLegacyPage=oldPageRepository.getClass().getDeclaredMethod("parsePage",org.json.JSONObject.class);parseLegacyPage.setAccessible(true);
        Object parsedLegacyPage=parseLegacyPage.invoke(oldPageRepository,new org.json.JSONObject().put("pageId","test").put("title","Test").put("items",new org.json.JSONArray().put(languageNode)));
        Object parsedLegacyItem=((java.util.List<?>)invoke(parsedLegacyPage,"getItems")).get(0);
        check(invoke(parsedLegacyItem,"getLabelSl").equals("")&&((java.util.Map<?,?>)invoke(parsedLegacyItem,"getLabelByLanguage")).get("uk").equals(pageOriginal),"V1 parser misclassified UK original");
        check(invoke(parsedLegacyItem,"getImagePath").equals("custom/KEEP.png")&&invoke(parsedLegacyItem,"getAudioSl").equals("KEEP.mp3")&&invoke(parsedLegacyItem,"getTargetPageId").equals("KEEP_PAGE"),"V1 localization changed media/navigation");
        Object legacyLoader=loader.loadClass("com.rehab2.aac.AacLocalJsonLoader").getField("INSTANCE").get(null);
        java.lang.reflect.Method parseStoredIcon=legacyLoader.getClass().getDeclaredMethod("parseItem",org.json.JSONObject.class,int.class);parseStoredIcon.setAccessible(true);
        Object storedIcon=parseStoredIcon.invoke(legacyLoader,languageNode,0);
        check(((java.util.Map<?,?>)invoke(storedIcon,"getLabelByLanguage")).get("uk").equals(pageOriginal)&&((java.util.Map<?,?>)invoke(storedIcon,"getLabelByLanguage")).get("sl").equals(""),"Stored language map trimmed original or revived explicit blank");
        Object v2Parser=loader.loadClass("com.rehab2.aac.AacV2JsonParser").getField("INSTANCE").get(null);
        Object v2Adapter=loader.loadClass("com.rehab2.aac.AacV2PageAdapter").getField("INSTANCE").get(null);
        Object multilingualPage=invoke(v2Adapter,"toAacPage",invoke(v2Parser,"parse",new org.json.JSONObject().put("version",2).put("pageId","test").put("title","Test").put("titleByLanguage",new org.json.JSONObject().put("uk","Сторінка")).put("nodes",new org.json.JSONArray().put(languageNode))));
        Object multilingualItem=((java.util.List<?>)invoke(multilingualPage,"getItems")).get(0);
        check(invoke(multilingualPage,"titleFor","uk").equals("Сторінка")&&((java.util.Map<?,?>)invoke(multilingualItem,"getSpeechTextByLanguage")).get("de").equals("Meine Aussage."),"V2 page lost additional language");
        Object anatomyContext=loader.loadClass("com.rehab2.aac.AacAnatomy848").getField("INSTANCE").get(null);
        Object anatomyParent=parseStoredIcon.invoke(legacyLoader,new org.json.JSONObject().put("id","left_arm").put("labelSl","factory"),0);
        Object anatomyChild=parseStoredIcon.invoke(legacyLoader,new org.json.JSONObject().put("id","arm_wrist").put("labelSl","factory").put("imagePath","KEEP.png"),0);
        Object anatomyResult=((java.util.List<?>)invoke(anatomyContext,"children",anatomyParent,java.util.Collections.singletonList(anatomyChild))).get(0);
        check(((java.util.Map<?,?>)invoke(anatomyResult,"getSpeechTextByLanguage")).get("uk").equals("У мене болить ліве зап'ястя."),"Anatomy context still tied to SL or wrong side");
        check(invoke(anatomyResult,"getImagePath").equals("KEEP.png"),"Language changed anatomy media");
        Object weatherLanguage=loader.loadClass("com.rehab2.aac.StatusOrientationSettings").getConstructor(boolean.class,boolean.class,boolean.class,boolean.class,boolean.class,String.class,String.class,long.class,String.class)
            .newInstance(true,true,true,true,false,"https://example.invalid","Ročni vir",0L,"");
        check(invoke(weatherLanguage,"sourceName","uk").equals("Власне джерело")&&invoke(weatherLanguage,"getSelectedWeatherSourceName").equals("Ročni vir"),"Weather source original overwritten or untranslated");
        final File sampleRoot=new File(getContext().getCacheDir(),"synthetic-sample-"+java.util.UUID.randomUUID());
        final android.content.res.AssetManager sampleAssets=getContext().createPackageContext("com.rehab2",0).getAssets();
        android.content.Context sampleContext=new android.content.ContextWrapper(getContext()) {
            @Override public File getExternalFilesDir(String type){return sampleRoot;}
            @Override public android.content.res.AssetManager getAssets(){return sampleAssets;}
        };
        Object sampleCreator=loader.loadClass("com.rehab2.aac.AacSampleContentCreator").getField("INSTANCE").get(null);
        Object createdSamples=invoke(sampleCreator,"createIfMissing",sampleContext);
        check(!(Boolean)invoke(createdSamples,"getFailed")&&((java.util.List<?>)invoke(createdSamples,"getCreatedFiles")).size()==4,"Localized sample creation failed");
        File sampleItems=new File(sampleRoot,"NovaRehab/data/aac_items.json");
        org.json.JSONArray sampleRows=new org.json.JSONObject(new String(readAll(sampleItems),"UTF-8")).getJSONArray("items");
        check(sampleRows.length()==38&&sampleRows.getJSONObject(3).getJSONObject("labelByLanguage").getString("uk").equals("ДЯКУЮ"),"Sample labels are not fully UK");
        java.util.List<File> existingSamples=new java.util.ArrayList<File>();
        for(Object path:(java.util.List<?>)invoke(createdSamples,"getCreatedFiles"))existingSamples.add(new File((String)path));
        byte[] keepSample="  ОРИГІНАЛ Її Єє Ґґ — ČŠŽ {p0}  ".getBytes("UTF-8");
        for(File file:existingSamples){try(FileOutputStream output=new FileOutputStream(file)){output.write(keepSample);}}
        Object skippedSamples=invoke(sampleCreator,"createIfMissing",sampleContext);
        check(!(Boolean)invoke(skippedSamples,"getFailed")&&((java.util.List<?>)invoke(skippedSamples,"getCreatedFiles")).isEmpty()&&((java.util.List<?>)invoke(skippedSamples,"getSkippedFiles")).size()==4,"Existing samples not skipped");
        for(File file:existingSamples)check(java.util.Arrays.equals(readAll(file),keepSample),"Sample creation overwrote a personal file");
        Object timeline=loader.loadClass("com.rehab2.aac.LiveTestSession").getField("INSTANCE").get(null);
        java.lang.reflect.Field eventsField=timeline.getClass().getDeclaredField("events");eventsField.setAccessible(true);
        java.util.List<Object> events=(java.util.List<Object>)eventsField.get(timeline);
        String originalObservation="ČŠŽ — ОРИГІНАЛ: Її Єє Ґґ; {p0}";
        try {
            events.clear();events.add(eventType.getConstructor(long.class,String.class,String.class,int.class,Long.class).newInstance(1000L,"note_observed",originalObservation,0,null));
            Object central=loader.loadClass("com.rehab2.settings.L10n").getField("INSTANCE").get(null);
            Object metadata=invoke(central,"messageFromJson",new org.json.JSONObject().put("messageVersion",1).put("key","monitor.system.questionEnded").put("failed",false).put("arguments",new org.json.JSONObject().put("start",1000).put("end",1500)));
            events.add(eventType.getConstructor(long.class,String.class,String.class,int.class,Long.class,loader.loadClass("com.rehab2.settings.L10n$Message")).newInstance(1500L,"question_ended","",0,null,metadata));
            String slReport=(String)invoke(timeline,"report",getContext(),"sl"),ukReport=(String)invoke(timeline,"report",getContext(),"uk");
            check(slReport.contains("Dogodki seje")&&ukReport.contains("Події сеансу")&&!ukReport.contains("Dogodki seje"),"Session report has wrong language");
            check(slReport.contains("Konec vprašanja")&&ukReport.contains("Кінець запитання")&&ukReport.contains("Початок:")&&!ukReport.contains("Začetek:"),"Stored system event was not localized for the report recipient");
            check(slReport.contains(originalObservation)&&ukReport.contains(originalObservation),"Original observation translated or interpolated");
        } finally {events.clear();}
        for(String language:new String[]{"sl","uk"}) {
            check(Math.abs((Double)invoke(l10n,"parseNumber","0,88",language)-0.88)<0.00001,"Localized speech speed misread");
            check(Math.abs((Double)invoke(l10n,"parseNumber","1.10",language)-1.10)<0.00001,"Canonical speed rejected");
            check(invoke(l10n,"parseNumber","0,88 invalid",language)==null,"Partial numeric input accepted");
            check(invoke(l10n,"parseNumber","NaN",language)==null,"Non-finite input accepted");
            check(invoke(l10n,"number",0.88,language).equals("0,88"),"Decimal separator not localized");
        }
        check(invoke(l10n,"measure",500,"ms","uk").equals("500 мс"),"Unit not localized");
        Object catalog=loader.loadClass("com.rehab2.rehabilitation.LearningCatalog").getField("INSTANCE").get(null);
        for(String language:new String[]{"sl","uk"}) {
            java.util.List<?> concepts=(java.util.List<?>)invoke(catalog,"items","objects",language,java.util.Collections.emptyList());
            check(invoke(concepts.get(0),"word",language).equals(language.equals("uk")?"вода":"voda"),"Learning word not from selected pack");
            java.util.List<?> days=(java.util.List<?>)invoke(catalog,"items","days",language,java.util.Collections.emptyList());
            check(days.size()==7&&invoke(days.get(0),"getId").equals("day_0"),"Localized days changed stable IDs");
            check(invoke(days.get(0),"word",language).equals(language.equals("uk")?"понеділок":"ponedeljek"),"Week starts on incorrect day or language");
            java.util.List<?> letters=(java.util.List<?>)invoke(catalog,"items","letters",language,java.util.Collections.emptyList());
            check(letters.size()>=6&&invoke(letters.get(0),"word",language).equals(language.equals("uk")?"А":"A"),"Alphabet not localized");
        }
        org.json.JSONObject photo=new org.json.JSONObject().put("sl","IZVIRNA FOTOGRAFIJA").put("uk","ОРИГІНАЛЬНЕ ФОТО").put("words",new org.json.JSONObject().put("de","ORIGINALFOTO"));
        String originalPhoto=photo.toString();Object personal=invoke(catalog,"personal","synthetic",photo);
        check(invoke(personal,"word","sl").equals("IZVIRNA FOTOGRAFIJA")&&invoke(personal,"word","uk").equals("ОРИГІНАЛЬНЕ ФОТО"),"Legacy personal words overwritten");
        check(invoke(personal,"word","de").equals("ORIGINALFOTO")&&photo.toString().equals(originalPhoto),"Additional personal language damaged originals");
        check(invoke(personal,"word","fr").equals(""),"Unknown personal language silently replaced by Slovenian");
        invoke(l10n,"selectProfessional",getContext(),"local");
        invoke(l10n,"setProfessional",getContext(),"sl");
        invoke(l10n,"createProfessional",getContext(),"SYNTHETIC THERAPIST","therapist","uk");
        java.util.List<org.json.JSONObject> professionals=(java.util.List<org.json.JSONObject>)invoke(l10n,"professionals",getContext());
        String therapist=professionals.get(professionals.size()-1).getString("id");
        invoke(l10n,"setUi",getContext(),"sl");
        check(invoke(l10n,"professional",getContext()).equals("uk"),"UI language overwrote therapist preference");
        invoke(l10n,"setRecipient",getContext(),"synthetic-a@example.invalid","sl");
        invoke(l10n,"setRecipient",getContext(),"synthetic-b@example.invalid","uk");
        invoke(l10n,"selectProfessional",getContext(),"local");invoke(l10n,"setUi",getContext(),"uk");
        check(invoke(l10n,"professional",getContext()).equals("sl"),"Caregiver language lost");
        invoke(l10n,"selectProfessional",getContext(),therapist);
        check(invoke(l10n,"professional",getContext()).equals("uk"),"Therapist preference lost on user switch");
        check(invoke(l10n,"recipient",getContext(),"SYNTHETIC-A@example.invalid").equals("sl"),"First recipient language changed");
        check(invoke(l10n,"recipient",getContext(),"synthetic-b@example.invalid").equals("uk"),"Second recipient language changed");
        org.json.JSONObject first=new org.json.JSONObject().put("id","first").put("language","sl"),second=new org.json.JSONObject().put("id","second").put("language","uk");
        org.json.JSONObject mail=new org.json.JSONObject().put("deliveries",new org.json.JSONArray().put(first).put(second));
        invoke(delivery,"failed",mail,first,1000L,true);check(invoke(delivery,"next",mail,1000L)==second,"One recipient failure blocks another");
        invoke(delivery,"accepted",mail,second,"synthetic-receipt");check(mail.getString("state").equals("manual_review"),"Partial delivery claimed complete");
        mail=new org.json.JSONObject(mail.toString());check(invoke(delivery,"next",mail,999999L)==null,"Restart replays accepted or uncertain mail");
        Class<?> safe=loader.loadClass("com.rehab2.settings.SafeCsv");
        String a=syntheticProfile(loader,"sl"),b=syntheticProfile(loader,"sl");
        Object initial=invoke(store,"read",a);long rev=(Long)invoke(initial,"getRevision");
        testPatientEventTransactions(loader,db);
        testRehabilitationTransactions(loader,db);
        testTherapyCourses(loader,db);
        testPatientOverview(loader,db);
        testUsageTransactions(loader,db,store);
        testMirrorSettings(loader,db,store);
        java.util.Map<String,String> values=new java.util.LinkedHashMap<>();values.put("learning.level","3");values.put("learning.voice","ČŠŽ Її Єє Ґґ — ORIGINAL");
        String transaction=java.util.UUID.randomUUID().toString();invoke(store,"save",a,rev,values,"manual","local_pin","SYNTHETIC ORIGINAL NOTE",transaction);
        invoke(store,"save",a,rev,values,"manual","local_pin","SYNTHETIC ORIGINAL NOTE",transaction);
        check(((java.util.List<?>)invoke(store,"history",a)).size()==1,"Duplicate settings history");
        Object current=invoke(store,"read",a);check(((org.json.JSONObject)invoke(current,"getValues")).getInt("level")==3,"Settings not applied");
        check(((org.json.JSONObject)invoke(invoke(store,"read",b),"getValues")).getInt("level")==2,"Cross-patient settings leak");
        java.util.Map<String,String> invalid=new java.util.LinkedHashMap<>();invalid.put("learning.level","4");invalid.put("learning.maximum","99");boolean rejected=false;
        try{invoke(store,"save",a,invoke(current,"getRevision"),invalid,"manual","local_pin","",java.util.UUID.randomUUID().toString());}catch(java.lang.reflect.InvocationTargetException e){rejected=true;}check(rejected,"Invalid multi-write accepted");
        check(invoke(invoke(store,"read",a),"getRevision").equals(invoke(current,"getRevision")),"Partial settings transaction");
        for(String language:new String[]{"sl","uk"}) {
            invoke(l10n,"setUi",getContext(),language.equals("sl")?"uk":"sl");
            byte[] data=(byte[])invoke(csv,"export",current,language,false);
            java.util.List<java.util.List<String>> rows=(java.util.List<java.util.List<String>>)safe.getMethod("read",String.class).invoke(null,new String(data,"UTF-8"));
            for(java.util.List<String> row:rows)if(!row.isEmpty()&&row.get(0).equals("learning.rounds"))row.set(4,"5");
            byte[] changed=((String)safe.getMethod("write",java.util.List.class).invoke(null,rows)).getBytes("UTF-8");
            Object preview=invoke(csv,"preview",changed,current,false);check((Boolean)invoke(preview,"getValid"),"Cross-language CSV rejected");
            java.util.Map<String,String> changes=(java.util.Map<String,String>)invoke(preview,"getChanges");check(changes.size()==1&&changes.get("learning.rounds").equals("5"),"Cross-language value changed");
            Object wrong=invoke(csv,"preview",changed,invoke(store,"read",b),false);check(!(Boolean)invoke(wrong,"getValid"),"Wrong owner CSV accepted");
            byte[] pdf=(byte[])invoke(reports,"current",getContext(),db,current,language,false,"ČŠŽ čšž; Її Єє Ґґ — ORIGINAL {do_not_translate}");
            File output=new File(getContext().getExternalFilesDir(null),"fg-settings-"+language+".pdf");try(FileOutputStream stream=new FileOutputStream(output)){stream.write(pdf);}
            android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(output,android.os.ParcelFileDescriptor.MODE_READ_ONLY));
            check(renderer.getPageCount()>0,"PDF empty");android.graphics.pdf.PdfRenderer.Page page=renderer.openPage(0);check(page.getWidth()==595&&page.getHeight()==842,"Not A4");page.close();renderer.close();
        }
        byte[] both=(byte[])invoke(reports,"currentInLanguages",getContext(),db,current,"uk","sl","Izvirnik / Оригінал: ČŠŽ Її Ґґ");try(FileOutputStream stream=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-settings-bilingual.pdf"))){stream.write(both);}
        for(String invalidLanguage:new String[]{"uk","de"}) {
            boolean invalidDocument=false;try{invoke(reports,"currentInLanguages",getContext(),db,current,"uk",invalidLanguage,"");}catch(java.lang.reflect.InvocationTargetException expected){invalidDocument=true;}
            check(invalidDocument,"Duplicate or unsupported secondary language silently rendered");
        }
        invoke(store,"rollback",a,transaction,invoke(current,"getRevision"));check(((org.json.JSONObject)invoke(invoke(store,"read",a),"getValues")).getInt("level")==2,"Rollback failed");
        check(((java.util.List<?>)invoke(store,"history",a)).size()==2,"Rollback overwrote history");
        invoke(store,"close");
        return "PASS: actual Android encrypted settings transactions, two synthetic owners, no partial invalid commit, duplicate replay, rollback, SL/UK CSV import independent of UI language, Unicode A4 PDF rendering. Original notes retained. No real patient records accessed.";
    }
    private void testUsageTransactions(final ClassLoader loader,final Object db,final Object settings)throws Exception {
        final String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"uk");
        final Object usage=loader.loadClass("com.rehab2.patient.UsageStore").getConstructor(db.getClass()).newInstance(db);
        check(!(Boolean)invoke(invoke(usage,"permission",owner),"getEnabled"),"New usage tracking must be explicitly enabled");
        final java.util.Map<String,String> values=new java.util.LinkedHashMap<>();values.put("learning.rounds","4");values.put("usage.tracking","true");values.put("usage.startedOn","2020-02-25");
        final String tx=java.util.UUID.randomUUID().toString();
        invoke(settings,"save",owner,0L,values,"manual","local_pin","",tx);invoke(settings,"save",owner,0L,values,"manual","local_pin","",tx);
        Object current=invoke(settings,"read",owner);
        check(invoke(current,"getRevision").equals(2L)&&((java.util.List<?>)invoke(settings,"history",owner)).size()==1,"Cross-record save/replay duplicated history or wrong catalog revision");
        org.json.JSONObject snapshot=(org.json.JSONObject)invoke(db,"snapshot",owner),legacy=null;
        org.json.JSONArray states=snapshot.getJSONArray("state");
        for(int i=0;i<states.length();i++)if(states.getJSONObject(i).getString("id").equals("learning_settings"))legacy=states.getJSONObject(i).getJSONObject("value");
        check(legacy!=null&&!legacy.has("tracking")&&!legacy.has("startedOn"),"Usage settings duplicated in learning source");
        legacy.put("rounds",5).put("tracking",false).put("startedOn","").put("legacy_private_extension","KEEP_PRIVATE");
        invoke(settings,"saveLegacy",owner,legacy);
        check((Boolean)invoke(invoke(usage,"permission",owner),"getEnabled"),"Legacy learning editor revoked unrelated usage permission");
        check(((org.json.JSONObject)invoke(invoke(settings,"read",owner),"getValues")).getString("startedOn").equals("2020-02-25"),"Legacy editor reset known start");
        final long revision=(Long)invoke(invoke(settings,"read",owner),"getRevision");
        final Class<?> function=loader.loadClass("kotlin.jvm.functions.Function0");
        Object abort=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{function},new java.lang.reflect.InvocationHandler(){
            public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] arguments)throws Throwable {
                if(method.getName().equals("invoke")) {
                    java.util.Map<String,String> edits=new java.util.LinkedHashMap<>();edits.put("learning.rounds","6");edits.put("usage.tracking","false");
                    DumpInstrumentation.invoke(settings,"save",owner,revision,edits,"manual","local_pin","",java.util.UUID.randomUUID().toString());
                    throw new IllegalStateException("SYNTHETIC_ATOMIC_ABORT");
                }return null;
            }
        });
        boolean failed=false;try{invoke(db,"atomic",abort);}catch(java.lang.reflect.InvocationTargetException expected){failed=true;}
        check(failed&&invoke(invoke(settings,"read",owner),"getRevision").equals(revision)&&(Boolean)invoke(invoke(usage,"permission",owner),"getEnabled"),"Aborted catalog save partially changed permission");
        final String session=java.util.UUID.randomUUID().toString(),run=java.util.UUID.randomUUID().toString();
        Class<?> clock=loader.loadClass("com.rehab2.patient.PatientUsage$Clock");
        Object collector=loader.loadClass("com.rehab2.patient.PatientUsage$Collector").getConstructor(String.class,String.class,String.class,long.class).newInstance(owner,"learning",session,1L);
        long start=1582675190000L; // 2020-02-25 23:59:50 UTC, synthetic; crosses midnight.
        invoke(collector,"begin",clock.getConstructor(long.class,long.class,String.class).newInstance(start,100L,run));
        org.json.JSONObject segment=(org.json.JSONObject)invoke(collector,"pause",clock.getConstructor(long.class,long.class,String.class).newInstance(start+60000L,60100L,run));
        check((Boolean)invoke(usage,"append",owner,"learning",session,segment),"Enabled foreground segment rejected");
        check((Boolean)invoke(usage,"append",owner,"learning",session,segment),"Identical segment replay not idempotent");
        org.json.JSONObject reordered=new org.json.JSONObject();java.util.List<String> keys=new java.util.ArrayList<>();java.util.Iterator<String> sourceKeys=segment.keys();
        while(sourceKeys.hasNext())keys.add(sourceKeys.next());java.util.Collections.reverse(keys);for(String key:keys)reordered.put(key,segment.get(key));
        check((Boolean)invoke(usage,"append",owner,"learning",session,reordered),"Object field order broke idempotent segment replay");
        boolean conflict=false;try{invoke(usage,"append",owner,"learning",session,new org.json.JSONObject(segment.toString()).put("elapsedEnd",60099L));}catch(java.lang.reflect.InvocationTargetException expected){conflict=true;}
        check(conflict,"Conflicting interval ID silently overwrote original");
        check(!(Boolean)invoke(usage,"append",other,"learning",session,segment),"Unconsented patient accepted segment");
        String rollbackOwner=syntheticProfile(loader,"sl"),rollbackTx=java.util.UUID.randomUUID().toString();
        Object beforeRollback=invoke(settings,"read",rollbackOwner);
        invoke(settings,"save",rollbackOwner,0L,values,"manual","local_pin","",rollbackTx);
        invoke(settings,"rollback",rollbackOwner,rollbackTx,2L);
        org.json.JSONObject rollbackValues=(org.json.JSONObject)invoke(invoke(settings,"read",rollbackOwner),"getValues");
        org.json.JSONObject baselineValues=(org.json.JSONObject)invoke(beforeRollback,"getValues");
        check(rollbackValues.getInt("rounds")==baselineValues.getInt("rounds")&&!rollbackValues.getBoolean("tracking")&&rollbackValues.getString("startedOn").isEmpty(),"Cross-record rollback failed");
        check(invoke(invoke(settings,"read",rollbackOwner),"getRevision").equals(4L)&&((java.util.List<?>)invoke(settings,"history",rollbackOwner)).size()==2,"Rollback lost monotonic revision/audit");
        Object projection=loader.loadClass("com.rehab2.patient.PatientOverview").getField("INSTANCE").get(null);
        Object reports=loader.loadClass("com.rehab2.settings.PatientOverviewReports").getField("INSTANCE").get(null);
        Object csv=loader.loadClass("com.rehab2.settings.PatientUsageReports").getField("INSTANCE").get(null);
        org.json.JSONObject full=(org.json.JSONObject)invoke(db,"snapshot",owner);String unchanged=full.toString();
        Object source=invoke(projection,"source",owner,full,"");
        Object view=invoke(projection,"view",source,"2020-02-26","","",false,java.util.TimeZone.getTimeZone("UTC"));
        Object earlier=invoke(projection,"view",source,"2020-02-25","","",false,java.util.TimeZone.getTimeZone("UTC"));
        Object metrics=invoke(view,"getUsage");
        check(invoke(metrics,"getTotalMs").equals(60000L)&&invoke(metrics,"getActiveDays").equals(2)&&invoke(metrics,"getAverageMs").equals(30000L),"Stored usage totals/count/replay incorrect");
        check(invoke(invoke(earlier,"getUsage"),"getTotalMs").equals(10000L),"Historical usage included next day");
        for(String language:new String[]{"sl","uk","bilingual"}) {
            String primary=language.equals("sl")?"sl":"uk",secondary=language.equals("bilingual")?"sl":null;
            byte[] pdf=(byte[])invoke(reports,"pdf",source,view,earlier,primary,secondary,false,false);
            try(FileOutputStream output=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-usage-"+language+".pdf"))){output.write(pdf);}
            String data=new String((byte[])invoke(csv,"csv",source,view,primary),"UTF-8");
            check(data.contains("#REHAB_PATIENT_USAGE")&&data.contains("60000")&&data.contains("learning")&&!data.contains("KEEP_PRIVATE")&&!data.contains(owner),"Usage CSV leaked private values or localized machine values");
            try(FileOutputStream output=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-usage-"+language+".csv"))){output.write(data.getBytes("UTF-8"));}
        }
        check(((org.json.JSONObject)invoke(db,"snapshot",owner)).toString().equals(unchanged),"Usage report modified original evidence");
        java.util.Map<String,String> disable=java.util.Collections.singletonMap("usage.tracking","false");
        invoke(settings,"save",owner,invoke(invoke(settings,"read",owner),"getRevision"),disable,"manual","local_pin","",java.util.UUID.randomUUID().toString());
        org.json.JSONObject next=new org.json.JSONObject(segment.toString()).put("id",java.util.UUID.randomUUID().toString());
        check(!(Boolean)invoke(usage,"append",owner,"learning",session,next),"Revoked permission accepted queued interval");
        invoke(settings,"save",owner,invoke(invoke(settings,"read",owner),"getRevision"),java.util.Collections.singletonMap("usage.tracking","true"),"manual","local_pin","",java.util.UUID.randomUUID().toString());
        check(!(Boolean)invoke(usage,"append",owner,"learning",session,next),"Old interval revived after off/on permission change");
        invoke(db,"close"); // Reopen the same helper/Keystore after committed data.
        Object reopened=invoke(projection,"source",owner,invoke(db,"snapshot",owner),"");
        check(invoke(invoke(invoke(projection,"view",reopened,"2020-02-26","","",false,java.util.TimeZone.getTimeZone("UTC")),"getUsage"),"getTotalMs").equals(60000L),"Usage lost after database reopen");
    }
    private void testReportUiLanguage(final ClassLoader loader,final Object l10n)throws Exception {
        final Throwable[] problem=new Throwable[1];
        final String oldUi=(String)invoke(l10n,"ui",getContext());
        try {runOnMainSync(new Runnable(){public void run(){try {
            invoke(l10n,"setUi",getContext(),"sl");
            android.widget.LinearLayout picker=(android.widget.LinearLayout)loader.loadClass("com.rehab2.settings.ReportLanguagePicker").getConstructor(android.content.Context.class,String.class).newInstance(getContext(),"uk");
            Object noArguments=java.lang.reflect.Array.newInstance(loader.loadClass("kotlin.Pair"),0);
            check(((android.widget.TextView)picker.getChildAt(0)).getText().toString().equals(invoke(l10n,"text","ui.reportLanguage","uk",noArguments)),"Professional report picker mixed with device UI language");
            check(((android.widget.CheckBox)picker.getChildAt(2)).getText().toString().equals(invoke(l10n,"text","ui.bilingual","uk",noArguments)),"Bilingual label has wrong UI language");
            final android.content.Intent[] launched=new android.content.Intent[1];
            android.content.Context context=new android.content.ContextWrapper(getContext()) {
                @Override public void startActivity(android.content.Intent intent){launched[0]=intent;}
            };
            Object preview=loader.loadClass("com.rehab2.ReportPreviewActivity").getField("Companion").get(null);
            byte[] original=new byte[]{37,80,68,70};invoke(preview,"open",context,original,"uk");original[0]=0;
            java.lang.reflect.Method consume=preview.getClass().getDeclaredMethod("consume");consume.setAccessible(true);
            Object grant=consume.invoke(preview);check(grant!=null&&launched[0]!=null,"Report preview handoff missing");
            java.lang.reflect.Method language=grant.getClass().getDeclaredMethod("getLanguage");language.setAccessible(true);
            java.lang.reflect.Method bytes=grant.getClass().getDeclaredMethod("getBytes");bytes.setAccessible(true);
            check(language.invoke(grant).equals("uk")&&((byte[])bytes.invoke(grant))[0]==37,"Preview lost professional language or immutable document");
            check(consume.invoke(preview)==null,"Report preview grant reused");
            check(invoke(l10n,"ui",getContext()).equals("sl"),"Professional report changed device language");
        }catch(Throwable failure){problem[0]=failure;}}});}
        finally {invoke(l10n,"setUi",getContext(),oldUi);}
        if(problem[0]!=null)throw new Exception("Professional report UI language",problem[0]);
    }
    private void testPatientEventTransactions(final ClassLoader loader,final Object db)throws Exception {
        final Object events=loader.loadClass("com.rehab2.patient.PatientEventStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        final String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"uk");
        final String id=java.util.UUID.randomUUID().toString(),transaction=java.util.UUID.randomUUID().toString();
        final org.json.JSONObject source=new org.json.JSONObject().put("type","operation").put("date","2020-02-29").put("time","").put("zone","")
            .put("description","SYNTHETIC — ČŠŽ Її Ґґ").put("notes","Original {value}").put("provider","TEST").put("archived",false);
        check(invoke(events,"save",owner,id,0L,source,transaction,"local_pin").equals(1L),"Clinical event save failed");
        invoke(events,"save",owner,id,0L,source,transaction,"local_pin");
        check(((java.util.List<?>)invoke(events,"history",owner)).size()==1,"Duplicate clinical audit");
        check(((java.util.List<?>)invoke(events,"list",other)).isEmpty(),"Cross-patient clinical event leak");
        for(String failure:new String[]{"stale","invalid","permission","replay"}) {
            org.json.JSONObject body=new org.json.JSONObject(source.toString()).put("date",failure.equals("invalid")?"2027-99-99":"2020-03-01");
            boolean rejected=false;try{invoke(events,"save",owner,id,failure.equals("stale")||failure.equals("replay")?0L:1L,body,
                failure.equals("replay")?transaction:java.util.UUID.randomUUID().toString(),failure.equals("permission")?"remote_unknown":"local_pin");}
            catch(java.lang.reflect.InvocationTargetException expected){rejected=true;}
            check(rejected,"Invalid clinical write accepted: "+failure);
        }
        check(((java.util.List<?>)invoke(events,"history",owner)).size()==1,"Rejected save changed history");
        final Class<?> function=loader.loadClass("kotlin.jvm.functions.Function0");
        Object failing=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{function},new java.lang.reflect.InvocationHandler(){
            public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] arguments)throws Throwable {
                if(method.getName().equals("invoke")) {
                    DumpInstrumentation.invoke(events,"save",owner,id,1L,new org.json.JSONObject(source.toString()).put("date","2020-03-02"),java.util.UUID.randomUUID().toString(),"local_pin");
                    throw new IllegalStateException("SYNTHETIC_TRANSACTION_ABORT");
                }return null;
            }
        });
        boolean aborted=false;try{invoke(db,"atomic",failing);}catch(java.lang.reflect.InvocationTargetException expected){aborted=true;}
        check(aborted&&((java.util.List<?>)invoke(events,"history",owner)).size()==1,"Outer rollback left an audit row");
        Object row=((java.util.List<?>)invoke(events,"list",owner)).get(0);
        check(invoke(row,"getRevision").equals(1L)&&((org.json.JSONObject)invoke(row,"getValue")).getString("date").equals("2020-02-29"),"Outer rollback left partial source change");
        invoke(events,"save",owner,id,1L,new org.json.JSONObject(source.toString()).put("date","2020-03-01").put("archived",true),java.util.UUID.randomUUID().toString(),"local_pin");
        Object audit=((java.util.List<?>)invoke(events,"history",owner)).get(0);
        org.json.JSONObject auditValue=(org.json.JSONObject)invoke(audit,"getValue");
        check(auditValue.getJSONObject("before").getString("date").equals("2020-02-29")&&auditValue.getJSONObject("after").getString("date").equals("2020-03-01"),"Date correction has no exact prior source");
        invoke(events,"save",owner,java.util.UUID.randomUUID().toString(),0L,source,java.util.UUID.randomUUID().toString(),"local_pin");
        check(((java.util.List<?>)invoke(events,"list",owner)).size()==2,"Multiple operations not retained");
        org.json.JSONObject backup=(org.json.JSONObject)invoke(db,"snapshot",owner);
        invoke(db,"restore",backup);invoke(db,"restore",backup);
        check(((java.util.List<?>)invoke(events,"history",owner)).size()==3&&((java.util.List<?>)invoke(events,"list",owner)).size()==2,"Protected restore duplicated clinical records");
        Object report=loader.loadClass("com.rehab2.settings.PatientEventReports").getField("INSTANCE").get(null);
        for(String language:new String[]{"sl","uk","bilingual","private"}) {
            byte[] pdf=(byte[])invoke(report,"pdf",999999L,invoke(events,"list",owner),language.equals("sl")?"sl":"uk",
                language.equals("bilingual")?"sl":null,"2020-03-01",!language.equals("private"));
            File output=new File(getContext().getExternalFilesDir(null),"fg-events-"+language+".pdf");
            try(FileOutputStream stream=new FileOutputStream(output)){stream.write(pdf);}
            android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(output,android.os.ParcelFileDescriptor.MODE_READ_ONLY));
            check(renderer.getPageCount()>0,"Event PDF empty");renderer.close();
        }
    }
    private void testRehabilitationTransactions(final ClassLoader loader,final Object db)throws Exception {
        final Object store=loader.loadClass("com.rehab2.patient.RehabilitationStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        final String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"uk"),id=java.util.UUID.randomUUID().toString(),transaction=java.util.UUID.randomUUID().toString();
        final org.json.JSONObject value=new org.json.JSONObject().put("startDate","2020-02-20").put("endDate","2020-03-11")
            .put("pauses",new org.json.JSONArray().put(new org.json.JSONObject().put("start","2020-02-22").put("end","2020-02-28")))
            .put("provider","SYNTHETIC").put("notes","REHAB_ORIGINAL ČŠŽ Її Ґґ {value}").put("archived",false);
        invoke(db,"put",owner,"period","legacy_therapy",0L,new org.json.JSONObject().put("state","complete").put("start",1575979200000L).put("plannedDays",3));
        check(invoke(store,"save",owner,id,0L,value,transaction,"local_pin").equals(1L),"Rehabilitation save failed");
        invoke(store,"save",owner,id,0L,value,transaction,"local_pin");
        check(((java.util.List<?>)invoke(store,"list",owner)).size()==1&&((java.util.List<?>)invoke(store,"history",owner)).size()==1,"Rehabilitation duplicated or captured legacy visit period");
        check(((java.util.List<?>)invoke(store,"list",other)).isEmpty(),"Cross-patient rehabilitation data");
        for(String failure:new String[]{"stale","invalid","permission","replay"}) {
            org.json.JSONObject next=new org.json.JSONObject(value.toString()).put("endDate",failure.equals("invalid")?"2020-01-01":"2020-03-12");
            boolean rejected=false;try{invoke(store,"save",owner,id,failure.equals("stale")||failure.equals("replay")?0L:1L,next,
                failure.equals("replay")?transaction:java.util.UUID.randomUUID().toString(),failure.equals("permission")?"remote_unknown":"local_pin");}
            catch(java.lang.reflect.InvocationTargetException expected){rejected=true;}check(rejected,"Invalid rehabilitation save accepted: "+failure);
        }
        final Class<?> function=loader.loadClass("kotlin.jvm.functions.Function0");
        Object failing=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{function},new java.lang.reflect.InvocationHandler(){
            public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] arguments)throws Throwable {
                if(method.getName().equals("invoke")) {
                    DumpInstrumentation.invoke(store,"save",owner,id,1L,new org.json.JSONObject(value.toString()).put("endDate","2020-03-12"),java.util.UUID.randomUUID().toString(),"local_pin");
                    throw new IllegalStateException("SYNTHETIC_REHAB_ABORT");
                }return null;
            }
        });
        boolean aborted=false;try{invoke(db,"atomic",failing);}catch(java.lang.reflect.InvocationTargetException expected){aborted=true;}
        Object row=((java.util.List<?>)invoke(store,"list",owner)).get(0);
        check(aborted&&invoke(row,"getRevision").equals(1L)&&((java.util.List<?>)invoke(store,"history",owner)).size()==1,"Rehabilitation rollback left partial source or audit");
        Object reports=loader.loadClass("com.rehab2.settings.RehabilitationReports").getField("INSTANCE").get(null);
        for(String language:new String[]{"sl","uk","bilingual","private"}) {
            byte[] pdf=(byte[])invoke(reports,"pdf",999999L,invoke(store,"list",owner),language.equals("sl")?"sl":"uk",language.equals("bilingual")?"sl":null,"2020-02-25",!language.equals("private"));
            File output=new File(getContext().getExternalFilesDir(null),"fg-rehabilitation-"+language+".pdf");try(FileOutputStream stream=new FileOutputStream(output)){stream.write(pdf);}
            android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(output,android.os.ParcelFileDescriptor.MODE_READ_ONLY));
            check(renderer.getPageCount()>0,"Rehabilitation PDF empty");renderer.close();
        }
        invoke(store,"save",owner,id,1L,new org.json.JSONObject(value.toString()).put("endDate","2020-03-12"),java.util.UUID.randomUUID().toString(),"local_pin");
        Object audit=((java.util.List<?>)invoke(store,"history",owner)).get(0);org.json.JSONObject history=(org.json.JSONObject)invoke(audit,"getValue");
        check(history.getJSONObject("before").getString("endDate").equals("2020-03-11")&&history.getJSONObject("after").getString("endDate").equals("2020-03-12"),"Original rehab date lost in correction");
        org.json.JSONObject backup=(org.json.JSONObject)invoke(db,"snapshot",owner);invoke(db,"restore",backup);invoke(db,"restore",backup);
        check(((java.util.List<?>)invoke(store,"history",owner)).size()==2&&((java.util.List<?>)invoke(db,"list",owner,"period")).size()==2,"Restore changed therapy or rehabilitation identities");
        // Empty synthetic destination exercises the new-record branch, not only no-op replay.
        org.json.JSONObject copy=new org.json.JSONObject(backup.toString()).put("patient",other);invoke(db,"restore",copy);invoke(db,"restore",copy);
        Object restored=((java.util.List<?>)invoke(store,"list",other)).get(0);
        check(invoke(restored,"getRevision").equals(2L),"Fresh restore reset source revision and detached audit");
        invoke(store,"save",other,id,2L,new org.json.JSONObject(value.toString()).put("endDate","2020-03-13"),java.util.UUID.randomUUID().toString(),"local_pin");
        check(invoke(((java.util.List<?>)invoke(store,"list",owner)).get(0),"getRevision").equals(2L),"Editing restored synthetic owner changed source owner");
        String invalidOwner=syntheticProfile(loader,"sl");org.json.JSONObject invalid=new org.json.JSONObject(backup.toString()).put("patient",invalidOwner);
        invalid.getJSONArray("observation").getJSONObject(0).put("revision",0);
        boolean invalidRejected=false;try{invoke(db,"restore",invalid);}catch(java.lang.reflect.InvocationTargetException expected){invalidRejected=true;}
        check(invalidRejected&&((java.util.List<?>)invoke(db,"list",invalidOwner,"period")).isEmpty(),"Invalid import left partial earlier-kind rows");
    }
    private void testPatientOverview(final ClassLoader loader,final Object db)throws Exception {
        String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"uk");
        org.json.JSONObject event=new org.json.JSONObject().put("module","patient_health_event").put("type","operation").put("date","2020-02-21")
            .put("description","OVERVIEW_ORIGINAL ČŠŽ Її Ґґ {value}").put("notes","PRIVATE_OVERVIEW_NOTE").put("archived",false);
        invoke(db,"put",owner,"observation","event_one",0L,event);
        org.json.JSONObject rehab=new org.json.JSONObject().put("module","rehabilitation").put("startDate","2020-02-20").put("endDate","")
            .put("pauses",new org.json.JSONArray().put(new org.json.JSONObject().put("start","2020-02-22").put("end","2020-02-24")))
            .put("provider","").put("notes","").put("archived",false);
        invoke(db,"put",owner,"period","rehab_one",0L,rehab);
        invoke(db,"put",owner,"observation","settings_one",0L,new org.json.JSONObject().put("module","settings_audit").put("at",1582459200000L).put("request","SECRET_DO_NOT_EXPORT"));
        invoke(db,"put",other,"observation","foreign",0L,new org.json.JSONObject(event.toString()).put("description","OTHER_PATIENT_SECRET"));
        org.json.JSONObject snapshot=(org.json.JSONObject)invoke(db,"snapshot",owner);String before=snapshot.toString();
        Object projection=loader.loadClass("com.rehab2.patient.PatientOverview").getField("INSTANCE").get(null);
        Object reports=loader.loadClass("com.rehab2.settings.PatientOverviewReports").getField("INSTANCE").get(null);
        Object source=invoke(projection,"source",owner,snapshot,"1990-02-25");
        Object view=invoke(projection,"view",source,"2020-02-25","","",false,java.util.TimeZone.getTimeZone("UTC"));
        Object previous=invoke(projection,"view",source,"2020-02-21","","",false,java.util.TimeZone.getTimeZone("UTC"));
        check(((Number)invoke(view,"getAge")).intValue()==30&&((Number)invoke(previous,"getAge")).intValue()==29,"Overview uses today's age for historical reference");
        check(((Number)invoke(view,"getRehabilitationDays")).longValue()==3L,"Overview rehabilitation pause calculation");
        boolean rejected=false;try{invoke(projection,"source",other,snapshot,"");}catch(java.lang.reflect.InvocationTargetException expected){rejected=true;}
        check(rejected,"Overview accepts another patient snapshot");
        for(String language:new String[]{"sl","uk","bilingual","private"}) {
            String code=language.equals("private")?"uk":language.equals("bilingual")?"sl":language;boolean originals=!language.equals("private");
            byte[] pdf=(byte[])invoke(reports,"pdf",source,view,previous,code,language.equals("bilingual")?"uk":null,originals,originals);
            try(FileOutputStream stream=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-overview-"+language+".pdf"))){stream.write(pdf);}
            String csv=new String((byte[])invoke(reports,"csv",source,view,code,originals),java.nio.charset.StandardCharsets.UTF_8);
            check(!csv.contains("SECRET_DO_NOT_EXPORT")&&!csv.contains("OTHER_PATIENT_SECRET")&&!csv.contains("1990-02-25"),"Overview export leaked another scope or secret");
            check(csv.contains("PRIVATE_OVERVIEW_NOTE")==originals,"Overview original opt-in broken");
        }
        check(before.equals(((org.json.JSONObject)invoke(db,"snapshot",owner)).toString()),"Viewing/exporting caused source/audit writes");
    }
    private void testTherapyCourses(final ClassLoader loader,final Object db)throws Exception {
        final Object store=loader.loadClass("com.rehab2.patient.TherapyCourseStore").getConstructor(android.content.Context.class,db.getClass()).newInstance(getContext(),db);
        final String owner=syntheticProfile(loader,"sl"),other=syntheticProfile(loader,"uk"),first=java.util.UUID.randomUUID().toString(),second=java.util.UUID.randomUUID().toString();
        final org.json.JSONObject value=new org.json.JSONObject().put("startDate","2020-02-20").put("endDate","").put("plannedEndDate","2027-01-15")
            .put("type","speech").put("pauses",new org.json.JSONArray()).put("provider","SYNTHETIC_CLINICIAN").put("goals","THERAPY_GOALS ČŠŽ Її Ґґ {value}").put("notes","THERAPY_NOTES").put("archived",false);
        org.json.JSONObject legacy=new org.json.JSONObject().put("state","complete").put("start",1575979200000L).put("plannedDays",3).put("legacy_extension","KEEP");
        invoke(db,"put",owner,"period","legacy_period",0L,legacy);
        String transaction=java.util.UUID.randomUUID().toString();invoke(store,"save",owner,first,0L,value,transaction,"local_pin");invoke(store,"save",owner,first,0L,value,transaction,"local_pin");
        invoke(store,"save",owner,second,0L,new org.json.JSONObject(value.toString()).put("type","physical"),java.util.UUID.randomUUID().toString(),"local_pin");
        check(((java.util.List<?>)invoke(store,"list",owner)).size()==2&&((java.util.List<?>)invoke(store,"history",owner,first)).size()==1,"Parallel therapy courses lost or replay duplicated audit");
        check(((java.util.List<?>)invoke(store,"list",other)).isEmpty(),"Cross-patient therapy leak");
        final String visit=java.util.UUID.randomUUID().toString();long at=1582459200000L; // 23-Feb-2020 noon UTC, synthetic.
        invoke(store,"startVisit",owner,first,visit,at,1000L,12,"local_pin");
        for(String failure:new String[]{"concurrent","edit","role"}) {
            boolean rejected=false;try {
                if(failure.equals("edit"))invoke(store,"save",owner,first,1L,new org.json.JSONObject(value.toString()).put("notes","changed"),java.util.UUID.randomUUID().toString(),"local_pin");
                else invoke(store,"startVisit",owner,second,java.util.UUID.randomUUID().toString(),at,1000L,12,failure.equals("role")?"remote_unknown":"local_pin");
            }catch(java.lang.reflect.InvocationTargetException expected){rejected=true;}check(rejected,"Unsafe therapy transition accepted: "+failure);
        }
        invoke(store,"finishVisit",owner,visit,1L,"  VISIT_ORIGINAL  ",at+60000L,61000L,12,"local_pin");
        boolean repeat=false;try{invoke(store,"finishVisit",owner,visit,1L,"  VISIT_ORIGINAL  ",at+60000L,61000L,12,"local_pin");}catch(java.lang.reflect.InvocationTargetException expected){repeat=true;}check(repeat,"Repeated visit stop accepted");
        Object saved=((java.util.List<?>)invoke(db,"list",owner,"session")).get(0);org.json.JSONObject savedValue=(org.json.JSONObject)invoke(saved,"getValue");
        check(savedValue.getLong("actualMs")==60000L&&savedValue.getString("notes").equals("  VISIT_ORIGINAL  "),"Monotonic actual duration or original notes changed");
        String rebooted=java.util.UUID.randomUUID().toString();invoke(store,"startVisit",owner,second,rebooted,at,2000L,12,"local_pin");
        invoke(store,"finishVisit",owner,rebooted,1L,"",at+60000L,100L,13,"local_pin");
        Object rebootedRow=((java.util.List<?>)invoke(db,"list",owner,"session")).get(1);
        check(((org.json.JSONObject)invoke(rebootedRow,"getValue")).isNull("actualMs"),"Reboot invented therapy duration");
        int auditCount=0;for(Object row:(java.util.List<?>)invoke(db,"list",owner,"observation"))if(((org.json.JSONObject)invoke(row,"getValue")).optString("module").equals("therapy_visit_audit"))auditCount++;
        check(auditCount==4,"Visit audit duplicated or absent");
        final Class<?> function=loader.loadClass("kotlin.jvm.functions.Function0");
        Object failing=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{function},new java.lang.reflect.InvocationHandler(){
            public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] arguments)throws Throwable {
                if(method.getName().equals("invoke")) {DumpInstrumentation.invoke(store,"save",owner,first,1L,new org.json.JSONObject(value.toString()).put("startDate","2020-02-21"),java.util.UUID.randomUUID().toString(),"local_pin");throw new IllegalStateException("SYNTHETIC_THERAPY_ABORT");}return null;
            }
        });
        boolean aborted=false;try{invoke(db,"atomic",failing);}catch(java.lang.reflect.InvocationTargetException expected){aborted=true;}
        Object record=((java.util.List<?>)invoke(store,"list",owner)).get(0);
        check(aborted&&invoke(record,"getRevision").equals(1L)&&((java.util.List<?>)invoke(store,"history",owner,first)).size()==1,"Source correction rollback left partial therapy audit");
        Object reports=loader.loadClass("com.rehab2.settings.TherapyCourseReports").getField("INSTANCE").get(null);
        for(String language:new String[]{"sl","uk","bilingual","private"}) {
            byte[] pdf=(byte[])invoke(reports,"pdf",999999L,record,invoke(db,"list",owner,"session"),language.equals("sl")?"sl":"uk",language.equals("bilingual")?"sl":null,"2020-02-25",!language.equals("private"),java.util.TimeZone.getTimeZone("UTC"));
            File output=new File(getContext().getExternalFilesDir(null),"fg-therapy-"+language+".pdf");try(FileOutputStream stream=new FileOutputStream(output)){stream.write(pdf);}
            android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(output,android.os.ParcelFileDescriptor.MODE_READ_ONLY));check(renderer.getPageCount()>0,"Therapy course PDF empty");renderer.close();
        }
        org.json.JSONObject backup=(org.json.JSONObject)invoke(db,"snapshot",owner);invoke(db,"restore",backup);invoke(db,"restore",backup);
        check(((java.util.List<?>)invoke(store,"list",owner)).size()==2&&((java.util.List<?>)invoke(db,"list",owner,"session")).size()==2,"Restore duplicated courses or visits");
        Object legacyRow=((java.util.List<?>)invoke(db,"list",owner,"period")).get(0);
        check(invoke(legacyRow,"getId").equals("legacy_period")&&invoke(legacyRow,"getRevision").equals(1L)&&invoke(legacyRow,"getValue").toString().equals(legacy.toString()),"Legacy period was migrated or overwritten");
    }
    private void testHistoricalAgeReport(ClassLoader loader)throws Exception {
        Object reports=loader.loadClass("com.rehab2.settings.ClinicalReports").getField("INSTANCE").get(null);
        org.json.JSONObject period=new org.json.JSONObject().put("start",1575806400000L).put("end",1575979200000L).put("plannedDays",2);
        // Noon 10-Dec-2019 UTC, synthetic birth 11-Dec-1990 => age 28, never today's age.
        java.util.TimeZone original=java.util.TimeZone.getDefault();
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
            for(String language:new String[]{"sl","uk"}) {
                byte[] pdf=(byte[])invoke(reports,"pdf",999999L,period,java.util.Collections.emptyList(),language,null,false,"1990-12-11");
                File output=new File(getContext().getExternalFilesDir(null),"fg-patient-age-"+language+".pdf");
                try(FileOutputStream stream=new FileOutputStream(output)){stream.write(pdf);}
                android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(output,android.os.ParcelFileDescriptor.MODE_READ_ONLY));
                check(renderer.getPageCount()>0,"Historical patient PDF empty");renderer.close();
                byte[] privatePdf=(byte[])invoke(reports,"pdf",999999L,period,java.util.Collections.emptyList(),language,null,false);
                try(FileOutputStream stream=new FileOutputStream(new File(getContext().getExternalFilesDir(null),"fg-patient-no-age-"+language+".pdf"))){stream.write(privatePdf);}
            }
        }finally{java.util.TimeZone.setDefault(original);}
    }
    private void testCalendarDates(final ClassLoader loader,final Object l10n)throws Exception {
        final Throwable[] problem=new Throwable[1];
        runOnMainSync(new Runnable(){public void run(){try {
            final Class<?> function=loader.loadClass("kotlin.jvm.functions.Function0");
            for(final String language:new String[]{"sl","uk"}) {
                Object preference=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{function},new java.lang.reflect.InvocationHandler(){
                    public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] args){return language;}
                });
                android.widget.EditText edit=new android.widget.EditText(getContext());
                Object field=loader.loadClass("com.rehab2.settings.CalendarDateField").getConstructor(android.content.Context.class,android.widget.EditText.class,function).newInstance(getContext(),edit,preference);
                invoke(field,"setOriginal","1990-12-11");
                check(invoke(field,"getValue").equals("1990-12-11"),"Rendered calendar date changed storage value");
                check(edit.getText().toString().equals(invoke(l10n,"calendarDate","1990-12-11",language)),"Date field used device UI instead of selected language");
                check(!edit.getText().toString().equals("1990-12-11")&&!edit.isFocusable()&&edit.isClickable(),"Date field still requires technical input");
                String original="  Izvirnik — Оригінал: 11. 12. 1990  ";
                invoke(field,"setOriginal",original);
                check(invoke(field,"getValue").equals(original)&&edit.getText().toString().equals(original),"Legacy date original lost");
                invoke(field,"setOriginal","");check(invoke(field,"getValue").equals("")&&edit.getText().length()==0,"Cleared optional date not empty");
            }
        }catch(Throwable failure){problem[0]=failure;}}});
        if(problem[0]!=null)throw new Exception("Localized calendar field",problem[0]);
    }
    private void testSuggestionLanguages(final ClassLoader loader)throws Exception {
        final Object l10n=loader.loadClass("com.rehab2.settings.L10n").getField("INSTANCE").get(null);
        final Object renderer=loader.loadClass("com.rehab2.aac.ai.TemporaryIconRenderer").getField("INSTANCE").get(null);
        final String previous=(String)invoke(l10n,"ui",getContext());
        java.lang.reflect.Constructor<?> constructor=null;
        for(java.lang.reflect.Constructor<?> candidate:loader.loadClass("com.rehab2.aac.ai.AacSuggestion").getConstructors())if(candidate.getParameterTypes().length==19)constructor=candidate;
        check(constructor!=null,"Missing multilingual suggestion model");
        Object status=java.lang.Enum.valueOf((Class)loader.loadClass("com.rehab2.aac.ai.SuggestionStatus"),"DETECTED");
        Object category=java.lang.Enum.valueOf((Class)loader.loadClass("com.rehab2.aac.ai.TemporaryCategory"),"OTHER");
        Object draft=constructor.newInstance("synthetic",1L,1L,"unique","","","","",null,java.util.Collections.emptyList(),"fixture","Original context",0.8,status,category,null,"","sl",java.util.Collections.emptyMap());
        final Object translated=invoke(draft,"withContent",new org.json.JSONObject().put("baseLanguage","uk").put("content",new org.json.JSONObject()
            .put("uk",new org.json.JSONObject().put("label","Їжак ґанок").put("speech","Оригінальний голос."))
            .put("fr",new org.json.JSONObject().put("label","  texte conservé  "))));
        check(invoke(translated,"label","sl").equals("")&&invoke(translated,"label","fr").equals("  texte conservé  "),"Original draft language was overwritten");
        final Throwable[] problem=new Throwable[1];
        try {runOnMainSync(new Runnable(){public void run(){try {
            for(String language:new String[]{"sl","uk"}) {
                invoke(l10n,"setUi",getContext(),language);
                android.widget.LinearLayout view=(android.widget.LinearLayout)invoke(renderer,"create",getContext(),translated,null);
                check(((android.widget.TextView)view.getChildAt(1)).getText().toString().equals("Їжак ґанок"),"Draft preview changed original");
                if(language.equals("sl"))check(view.getChildCount()==4&&((android.widget.TextView)view.getChildAt(2)).getText().toString().contains("Izvirno besedilo"),"Missing translation was not marked as original");
                else check(view.getChildCount()==3&&((android.widget.TextView)view.getChildAt(2)).getText().toString().contains("ТИМЧАСОВО"),"UK preview is mixed or mislabeled");
            }
        }catch(Throwable failure){problem[0]=failure;}}});}
        finally {invoke(l10n,"setUi",getContext(),previous);}
        if(problem[0]!=null)throw new Exception("Suggestion language preview",problem[0]);
    }
    private void testMainFallbackLanguages(final ClassLoader loader)throws Exception {
        final Throwable[] problem=new Throwable[1];
        runOnMainSync(new Runnable(){public void run(){try {
            Object activity=loader.loadClass("com.rehab2.MainActivity").getDeclaredConstructor().newInstance();
            java.lang.reflect.Method method=activity.getClass().getDeclaredMethod("buildMainAacItems");method.setAccessible(true);
            java.util.List<?> items=(java.util.List<?>)method.invoke(activity);
            Object l10n=loader.loadClass("com.rehab2.settings.L10n").getField("INSTANCE").get(null);
            Object resolver=loader.loadClass("com.rehab2.aac.AacLocalizedTextResolver").getField("INSTANCE").get(null);
            boolean stop=false;
            for(Object item:items) {
                String id=(String)invoke(item,"getId");
                for(Object language:(java.util.List<?>)invoke(l10n,"supported")) {
                    check(!((String)invoke(resolver,"resolveLabel",item,language)).trim().isEmpty(),"Fallback label missing: "+id);
                    check(!((String)invoke(resolver,"resolveSpeakText",item,language)).trim().isEmpty(),"Fallback speech missing: "+id);
                }
                if(id.equals("stop")){stop=true;check(invoke(resolver,"resolveLabel",item,"uk").equals("ЗУПИНИ"),"Fallback stop not Ukrainian");}
                if(id.equals("people"))check(((java.util.Map<?,?>)invoke(item,"getQuestionByLanguage")).get("uk").equals("Про кого ти хочеш говорити?"),"Fallback people question not localized");
            }
            check(stop,"Fallback-only stop icon removed");
        }catch(Throwable failure){problem[0]=failure;}}});
        if(problem[0]!=null)throw new Exception("Main fallback language test",problem[0]);
    }
    private void testProfileSpeechLanguages(ClassLoader loader)throws Exception {
        Class<?> profileType=loader.loadClass("com.rehab2.aac.PatientProfileSettings");
        Class<?>[] types=new Class<?>[11];java.util.Arrays.fill(types,String.class);
        java.lang.reflect.Constructor<?> constructor=profileType.getConstructor(types);
        Object before=constructor.newInstance("ČŠŽ","Ґґ","FEMALE","42","11. 12. 1990","Ljubljana","Slovenija","sl","Опікун","Терапевт","Оригінал: ČŠŽ {value}.");
        Object after=constructor.newInstance("Novo","Ім’я","MALE","43","12. 12. 1990","Kyiv","Ukrajina","uk","Опікун","Терапевт","Оригінал: ČŠŽ {value}.");
        check(invoke(before,"speechForItem","my_name","uk").equals("Мене звати ČŠŽ Ґґ."),"Profile speech has wrong language or changed name");
        check(invoke(before,"speechForItem","my_age","sl","2026-12-11").equals("Moja starost: 36 let.")&&invoke(after,"speechForItem","my_age","sl","2026-12-11").equals("Moja starost: 35 let."),"Age must be calculated at explicit reference");
        check(invoke(before,"speechForItem","my_birth_date","uk").equals("Я народилася 11. 12. 1990.")&&invoke(after,"speechForItem","my_birth_date","uk").equals("Я народився 12. 12. 1990."),"UK grammatical gender lost");
        check(invoke(before,"speechForItem","about_me","sl").equals("Оригінал: ČŠŽ {value}."),"Personal original was translated or interpolated");
        check(invoke(before,"speechForItem","my_name","de").equals(""),"Unsupported profile language fell back to SL");
        Object editor=loader.loadClass("com.rehab2.aac.AacEditorStorage").getField("INSTANCE").get(null);
        org.json.JSONObject item=new org.json.JSONObject().put("id","my_name").put("baseLanguage","sl")
            .put("speechTextByLanguage",new org.json.JSONObject().put("sl",invoke(before,"speechForItem","my_name","sl")).put("uk","МОЯ ВЛАСНА ФРАЗА").put("de","MEIN ORIGINAL"))
            .put("imagePath","custom/KEEP.png").put("audioSl","KEEP.mp3").put("privateExtension",42);
        invoke(editor,"applyProfileSpeech",item,before,after);
        check(item.getJSONObject("speechTextByLanguage").getString("sl").equals("Ime mi je Novo Ім’я."),"Generated profile speech not updated");
        check(item.getJSONObject("speechTextByLanguage").getString("uk").equals("МОЯ ВЛАСНА ФРАЗА")&&item.getJSONObject("speechTextByLanguage").getString("de").equals("MEIN ORIGINAL"),"Profile save replaced manually edited/extra language");
        check(item.getString("imagePath").equals("custom/KEEP.png")&&item.getString("audioSl").equals("KEEP.mp3")&&item.getInt("privateExtension")==42,"Profile save changed personal media/metadata");
        item.getJSONObject("speechTextByLanguage").put("sl","Ročna izjava.");
        invoke(editor,"applyProfileSpeech",item,after,before);
        check(item.getJSONObject("speechTextByLanguage").getString("sl").equals("Ročna izjava."),"Later manual edit replaced by stale generated marker");
        for(String flag:new String[]{"locked","translationManualOverride"}) {
            org.json.JSONObject protectedItem=new org.json.JSONObject(item.toString()).put(flag,true);
            String original=protectedItem.toString();invoke(editor,"applyProfileSpeech",protectedItem,before,after);
            check(protectedItem.toString().equals(original),"Protected profile icon changed: "+flag);
        }
        org.json.JSONObject empty=new org.json.JSONObject().put("id","my_name");
        invoke(editor,"applyProfileSpeech",empty,before,after);
        check(empty.getJSONObject("speechTextByLanguage").getString("uk").equals("Мене звати Novo Ім’я."),"New profile did not receive UK speech");
    }
    private void testGuidedLanguages(ClassLoader loader,Object l10n,Object starter)throws Exception {
        Object guides=loader.loadClass("com.rehab2.aac.AacGuidedPromptEngine").getField("INSTANCE").get(null);
        Object questions=loader.loadClass("com.rehab2.aac.AacQuestionEngine").getField("INSTANCE").get(null);
        java.util.Map<String,Object> items=new java.util.HashMap<>();
        for(Object item:(java.util.List<?>)invoke(starter,"items"))items.put((String)invoke(item,"getId"),item);
        String oldUi=(String)invoke(l10n,"ui",getContext());java.util.Locale previous=java.util.Locale.getDefault();
        try {
            invoke(l10n,"setUi",getContext(),"sl");
            check(invoke(guides,"questionFor",items.get("pain"),"uk").equals("Що в тебе болить?"),"Guide follows UI instead of patient language");
            check(invoke(guides,"questionFor",items.get("hungry"),"uk").equals("Що ти хочеш їсти?"),"Food guide missing UK");
            check(invoke(guides,"questionFor",items.get("pain"),"de").equals(""),"Missing guide language silently speaks SL");
            invoke(l10n,"setUi",getContext(),"uk");
            check(invoke(guides,"questionFor",items.get("pain"),"sl").equals("Kaj te boli?"),"SL guide changed");
            Object follow=invoke(guides,"followUpFor",java.util.Arrays.asList(items.get("pain")),items.get("head"));
            check(invoke(follow,"getChildIds").equals(java.util.Arrays.asList("pain_light","pain_medium","pain_strong","pain_very_strong")),"Localization changed existing follow-up IDs/order");
            check(invoke(follow,"question","uk").equals("Наскільки сильно?"),"Follow-up uses original language");
            check(invoke(follow,"question","sl").equals("Kako močno?"),"SL follow-up changed");
            java.util.Locale.setDefault(new java.util.Locale("tr","TR"));
            check(invoke(questions,"nextQuestion",java.util.Arrays.asList("PAIN","HEAD"),"uk").equals("Наскільки сильно болить?"),"Device locale changes token identity");
            check(invoke(questions,"nextQuestion",java.util.Arrays.asList("want","water"),"sl").equals("Kakšno vodo?"),"Water question changed");
            check(invoke(questions,"nextQuestion",java.util.Arrays.asList("want","water"),"uk").equals("Яку воду?"),"UK water question missing");
            check(invoke(questions,"nextQuestion",java.util.Arrays.asList("pain"),"de")==null,"Unsupported question language falls back");
        } finally {java.util.Locale.setDefault(previous);invoke(l10n,"setUi",getContext(),oldUi);}
    }
    private AccessibilityNodeInfo find(AccessibilityNodeInfo root,String value) {
        if(root==null)return null;
        if(root.isVisibleToUser()&&(value.equals(root.getViewIdResourceName())||value.contentEquals(root.getText()==null?"":root.getText())||value.contentEquals(root.getContentDescription()==null?"":root.getContentDescription())))return root;
        for(int i=0;i<root.getChildCount();i++){AccessibilityNodeInfo result=find(root.getChild(i),value);if(result!=null)return result;}
        return null;
    }
    private AccessibilityNodeInfo waitNode(UiAutomation ui,String value)throws Exception {
        long until=android.os.SystemClock.elapsedRealtime()+8000;
        do {AccessibilityNodeInfo n=find(ui.getRootInActiveWindow(),value);if(n!=null&&n.isEnabled())return n;Thread.sleep(100);}while(android.os.SystemClock.elapsedRealtime()<until);
        throw new IllegalStateException("Expected mirror control not ready: "+value);
    }
    private String testMirrorCycles(UiAutomation ui)throws Exception {
        int opened=0,switched=0;
        try {
            for(int i=0;i<100;i++) {
                check(waitNode(ui,"com.rehab2:id/btnMirror").performAction(AccessibilityNodeInfo.ACTION_CLICK),"Open click failed");
                waitNode(ui,"↻ KAMERA");opened++;
                check(waitNode(ui,"◀ NAZAJ").performAction(AccessibilityNodeInfo.ACTION_CLICK),"Back click failed");
                waitNode(ui,"com.rehab2:id/mainAacGridContainer");Thread.sleep(100);
            }
            check(waitNode(ui,"com.rehab2:id/btnMirror").performAction(AccessibilityNodeInfo.ACTION_CLICK),"Last open failed");
            for(int i=0;i<100;i++) {
                check(waitNode(ui,"↻ KAMERA").performAction(AccessibilityNodeInfo.ACTION_CLICK),"Lens click failed");
                Thread.sleep(700);waitNode(ui,"↻ KAMERA");switched++;
            }
            return "PASS: openClose="+opened+", lensSwitch="+switched+"; camera session ready each cycle. No photographs, microphone, speech or network requests by this test.";
        }finally {
            AccessibilityNodeInfo back=find(ui.getRootInActiveWindow(),"◀ NAZAJ");if(back!=null)back.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }
    }
    private void attr(XmlSerializer x,String key,CharSequence value)throws Exception{x.attribute(null,key,value==null?"":value.toString());}
    private void node(XmlSerializer x,AccessibilityNodeInfo n,int index)throws Exception {
        x.startTag(null,"node");attr(x,"index",Integer.toString(index));attr(x,"text",n.isPassword()?"":n.getText());
        attr(x,"resource-id",n.getViewIdResourceName());attr(x,"content-desc",n.getContentDescription());
        attr(x,"hint",n.getHintText());
        attr(x,"class",n.getClassName());attr(x,"package",n.getPackageName());
        attr(x,"clickable",Boolean.toString(n.isClickable()));attr(x,"checked",Boolean.toString(n.isChecked()));
        attr(x,"scrollable",Boolean.toString(n.isScrollable()));attr(x,"enabled",Boolean.toString(n.isEnabled()));
        attr(x,"focusable",Boolean.toString(n.isFocusable()));attr(x,"editable",Boolean.toString(n.isEditable()));
        attr(x,"password",Boolean.toString(n.isPassword()));attr(x,"selected",Boolean.toString(n.isSelected()));
        attr(x,"visible",Boolean.toString(n.isVisibleToUser()));
        Rect r=new Rect();n.getBoundsInScreen(r);attr(x,"bounds","["+r.left+","+r.top+"]["+r.right+","+r.bottom+"]");
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null){node(x,child,i);child.recycle();}}
        x.endTag(null,"node");
    }
}
