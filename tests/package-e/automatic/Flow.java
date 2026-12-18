package com.rehab2.autotest;
import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import android.view.*;
import java.util.*;
import java.lang.reflect.Field;
import org.json.JSONObject;

/** Install only with the debug APK on a fresh isolated, offline emulator. */
public class Flow extends Instrumentation {
    Activity a;
    String step="start";
    public void onCreate(Bundle args) {
        super.onCreate(args);
        if(!"1".equals(args.getString("disposable"))||!Build.MODEL.contains("sdk_gphone")||
          (getTargetContext().getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)==0){
            finish(0,new Bundle());return;
        }
        start();
    }
    Object field(Object o,String k){
        try{Field f=o.getClass().getDeclaredField(k);f.setAccessible(true);return f.get(o);}
        catch(Exception e){throw new AssertionError(k);}
    }
    View find(View v,String word){
        if(v instanceof Button&&word.equals(((Button)v).getText().toString()))return v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                View found=find(group.getChildAt(i),word);if(found!=null)return found;
            }
        }
        return null;
    }
    interface Probe { boolean getAsBoolean() throws Exception; }
    void waitUntil(String name,Probe ready){
        step=name;
        for(int i=0;i<150;i++){
            boolean[] ok={false};
            runOnMainSync(()->{try{ok[0]=ready.getAsBoolean();}catch(Throwable ignored){}});
            if(ok[0])return;
            SystemClock.sleep(120);
        }
        throw new AssertionError(step);
    }
    void tap(String name){
        waitUntil(name,()->{
            View v=find(a.getWindow().getDecorView(),name);
            return v!=null&&!((Boolean)field(a,"busy"))&&v.performClick();
        });
    }
    JSONObject record(){return (JSONObject)field(a,"record");}
    boolean question(int round){
        return Boolean.TRUE.equals(field(a,"automatic"))&&field(a,"target")!=null&&
           ((int)field(a,"round"))==round&&!(boolean)field(a,"answered")&&!(boolean)field(a,"busy");
    }
    public void onStart(){
        Bundle out=new Bundle();
        try{
            Context c=getTargetContext();
            a=startActivitySync(new Intent().setClassName(c,"com.rehab2.LearningActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            tap("ZAČNI UČENJE");
            waitUntil("first",()->question(0));
            SystemClock.sleep(2200);
            waitUntil("no timeout response",()->question(0)&&record().getJSONArray("responses").length()==0);
            tap("POMOČ");
            waitUntil("help",()->question(0)&&(boolean)field(a,"helped"));
            for(int i=0;i<3;i++){
                final int n=i;
                SystemClock.sleep(900);
                waitUntil("answer "+n,()->{
                    if(!question(n))return false;
                    Object target=field(a,"target");
                    String word=(String)target.getClass().getMethod("word",String.class).invoke(target,record().getString("language"));
                    ArrayList<View> list=new ArrayList<>();
                    a.getWindow().getDecorView().findViewsWithText(list,word,View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
                    for(View v:list)if(v.isClickable()&&word.equals(v.getContentDescription()))return v.performClick();
                    return false;
                });
                waitUntil("advance "+n,()->question((n+1)%3));
            }
            out.putString("automatic","PASS: start, idle, help, three choices and next category");
            finish(-1,out);
        }catch(Throwable failure){out.putString("failed",step+" "+failure.getClass().getSimpleName());finish(0,out);}
    }
}
