package com.novarehab.ui850;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.*;
import android.widget.TextView;
import java.io.*;

/** Live-view actions in the isolated preview. Accessibility snapshots can be stale
 * after replacing the whole preview tree, so never use cached node IDs for clicks. */
public final class SocaPreviewUiTest {
    static int checks;
    static Instrumentation probe;
    static Instrumentation.ActivityMonitor monitor;
    static void check(boolean value)throws Exception{checks++;if(!value)throw new IOException("Preview check "+checks);}
    static View find(View view,String text){
        if(view instanceof TextView&&text.contentEquals(((TextView)view).getText()))return view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){View found=find(group.getChildAt(i),text);if(found!=null)return found;}}return null;
    }
    static View waitFor(final String text)throws Exception {
        final View[] result={null};long end=SystemClock.uptimeMillis()+10000;
        do{probe.runOnMainSync(new Runnable(){public void run(){Activity a=monitor.getLastActivity();result[0]=a==null?null:find(a.getWindow().getDecorView(),text);}});
            if(result[0]!=null)return result[0];SystemClock.sleep(100);}while(SystemClock.uptimeMillis()<end);
        throw new IOException("Preview state unavailable: "+text);
    }
    static void click(final String text)throws Exception{
        waitFor(text);final boolean[] clicked={false};
        probe.runOnMainSync(new Runnable(){public void run(){View v=find(monitor.getLastActivity().getWindow().getDecorView(),text);clicked[0]=v!=null&&v.isEnabled()&&v.performClick();}});
        check(clicked[0]);probe.waitForIdleSync();
    }
    static void state(final int page,final boolean uk,final boolean dark,final String style)throws Exception{
        final boolean[] matches={false};probe.runOnMainSync(new Runnable(){public void run(){SocaPreviewActivity a=(SocaPreviewActivity)monitor.getLastActivity();matches[0]=a.page==page-1&&a.uk==uk&&a.dark==dark&&a.style.equals(style);}});check(matches[0]);
    }
    static void touch(final String text)throws Exception {
        waitFor(text);probe.waitForIdleSync();final int[] point={-1,-1};
        probe.runOnMainSync(new Runnable(){public void run(){View v=find(monitor.getLastActivity().getWindow().getDecorView(),text);if(v!=null&&v.isEnabled()){
            int[] location=new int[2];v.getLocationOnScreen(location);point[0]=location[0]+v.getWidth()/2;point[1]=location[1]+v.getHeight()/2;}}});
        check(point[0]>=0&&point[1]>=0);long now=SystemClock.uptimeMillis();
        MotionEvent down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,point[0],point[1],0);
        MotionEvent up=MotionEvent.obtain(now,now+60,MotionEvent.ACTION_UP,point[0],point[1],0);
        try{probe.sendPointerSync(down);probe.sendPointerSync(up);}finally{down.recycle();up.recycle();}
        probe.waitForIdleSync();
    }
    static void capture(UiAutomation ui,String name)throws Exception {
        Bitmap image=ui.takeScreenshot();check(image!=null);
        File directory=new File(probe.getContext().getExternalFilesDir(null),"soca-ui-evidence");check(directory.isDirectory()||directory.mkdir());
        try(FileOutputStream output=new FileOutputStream(new File(directory,name))){check(image.compress(Bitmap.CompressFormat.PNG,100,output));}finally{image.recycle();}
    }
    public static String run(final Instrumentation instrument,String collection)throws Exception {
        probe=instrument;checks=0;check(collection!=null&&collection.matches("[a-f0-9]{64}"));
        monitor=probe.addMonitor(SocaPreviewActivity.class.getName(),null,false);
        try{
            final Activity activity=probe.startActivitySync(new Intent(probe.getContext(),SocaPreviewActivity.class)
                .putExtra("collection",collection).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
            UiAutomation ui=probe.getUiAutomation();waitFor("1 / 17");
            click("UK");waitFor("РЕАЛІСТИЧНІ");click("РЕАЛІСТИЧНІ");click("ТЕМНО");waitFor("СВІТЛО");
            capture(ui,"uk-b-dark-first.png");
            for(int page=1;page<=17;page++){waitFor(page+" / 17");waitFor("СВІТЛО");waitFor("РЕАЛІСТИЧНІ");state(page,true,true,"realistic");if(page<17)click("▶");}
            check(!waitFor("▶").isEnabled());capture(ui,"uk-b-dark-last.png");
            probe.runOnMainSync(new Runnable(){public void run(){activity.recreate();}});
            long end=SystemClock.uptimeMillis()+10000;while(monitor.getLastActivity()==activity&&SystemClock.uptimeMillis()<end)SystemClock.sleep(100);
            check(monitor.getLastActivity()!=activity);probe.waitForIdleSync();
            waitFor("17 / 17");waitFor("СВІТЛО");state(17,true,true,"realistic");
            click("МАЛЮНКИ");click("СВІТЛО");click("SL");waitFor("RISANE");
            for(int page=17;page>=1;page--){waitFor(page+" / 17");waitFor("TEMNO");state(page,false,false,"illustrated");if(page>1)click("◀");}
            check(!waitFor("◀").isEnabled());capture(ui,"sl-a-light-first.png");
            // Also use Android's actual pointer dispatch, resolving new screen bounds
            // only after layout settles. No reused accessibility node or old coordinates.
            for(int cycle=0;cycle<3;cycle++){
                touch("UK");state(1,true,false,"illustrated");touch("РЕАЛІСТИЧНІ");state(1,true,false,"realistic");
                touch("ТЕМНО");state(1,true,true,"realistic");touch("SL");state(1,false,true,"realistic");
                touch("RISANE");state(1,false,true,"illustrated");touch("SVETLO");state(1,false,false,"illustrated");
            }
            return "PASS "+checks+" isolated preview UI checks: 17 pages in UK/B/dark and SL/A/light; live-view clicks and 18 pointer taps; recreation preserves choices; no speech or patient activation";
        }finally{probe.removeMonitor(monitor);}
    }
}
