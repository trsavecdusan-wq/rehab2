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
    void verifyGuide() throws Exception {
        step="isolated encrypted guide";
        Object db=field(field(a,"repo"),"db");
        Class<?> database=db.getClass(),guide=Class.forName("com.rehab2.rehabilitation.PersonalGuide");
        String owner=UUID.randomUUID().toString(),another=UUID.randomUUID().toString();
        Object instance=guide.getConstructor(database,String.class).newInstance(db,owner);
        Object other=guide.getConstructor(database,String.class).newInstance(db,another);
        java.lang.reflect.Method put=database.getMethod("put",String.class,String.class,String.class,long.class,JSONObject.class);
        java.lang.reflect.Method read=guide.getMethod("events",boolean.class);
        java.lang.reflect.Method permit=guide.getMethod("permission");
        Object denied=permit.invoke(instance);
        java.lang.reflect.Method add=guide.getMethod("practice",String.class,String.class,boolean.class,denied.getClass(),long.class);
        String event=new JSONObject().put("kind","durak").put("level",2).put("ms",2000).put("outcome","WON")
            .put("untrusted","never persist this").toString();
        long start=System.currentTimeMillis();
        add.invoke(instance,event,"uk",false,denied,start);
        JSONObject flags=new JSONObject().put("tracking",true);
        put.invoke(db,owner,"state","usage_settings",0L,flags);
        put.invoke(db,another,"state","usage_settings",0L,flags);
        Object enabled=permit.invoke(instance);
        for(int i=0;i<3;i++)add.invoke(instance,event,"uk",false,enabled,start);
        List<?> entries=(List<?>)read.invoke(instance,false);
        if(entries.size()!=3||entries.toString().contains("untrusted")||!((List<?>)read.invoke(other,false)).isEmpty())throw new AssertionError(step);
        if(((JSONObject)guide.getMethod("levels",String.class,boolean.class).invoke(instance,"uk",false)).getInt("durak")!=3)throw new AssertionError(step);
        step="snapshot and duplicate restore";
        JSONObject snapshot=(JSONObject)database.getMethod("snapshot",String.class).invoke(db,owner);
        if(!snapshot.toString().contains("individual_guide"))throw new AssertionError(step);
        database.getMethod("restore",JSONObject.class).invoke(db,snapshot);
        if(((List<?>)read.invoke(instance,false)).size()!=3)throw new AssertionError(step);
        step="reset and delayed permission callback";
        guide.getMethod("reset").invoke(instance);
        add.invoke(instance,event,"uk",false,enabled,start);
        if(!((List<?>)read.invoke(instance,false)).isEmpty()||((List<?>)read.invoke(instance,true)).size()!=3)throw new AssertionError(step);
        put.invoke(db,owner,"state","usage_settings",1L,new JSONObject().put("tracking",false));
        put.invoke(db,owner,"state","usage_settings",2L,flags);
        add.invoke(instance,event,"uk",false,enabled,System.currentTimeMillis()+1);
        if(!((List<?>)read.invoke(instance,true)).isEmpty())throw new AssertionError(step);
    }
    public void onStart(){
        Bundle out=new Bundle();
        try{
            Context c=getTargetContext();
            a=startActivitySync(new Intent().setClassName(c,"com.rehab2.LearningActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitUntil("initial menu",()->!((boolean)field(a,"busy"))&&find(a.getWindow().getDecorView(),"DANAŠNJI PREDLOGI")!=null);
            verifyGuide();
            out.putString("privacy","PASS: isolated profiles, history, snapshot replay, reset, revoked permission");
            tap("DANAŠNJI PREDLOGI");
            waitUntil("daily options",()->!((boolean)field(a,"busy"))&&((LinearLayout)field(a,"root")).getChildCount()>=7);
            tap("NAZAJ");
            tap("ZAČNI UČENJE");
            waitUntil("first",()->question(0));
            SystemClock.sleep(2200);
            waitUntil("no timeout response",()->question(0)&&record().getJSONArray("responses").length()==0);
            tap("POMOČ");
            waitUntil("help",()->question(0)&&(boolean)field(a,"helped"));
            SystemClock.sleep(900);
            waitUntil("correct an accidental selection",()->{
                if(!question(0))return false;
                Object item=field(a,"target");
                String word=(String)item.getClass().getMethod("word",String.class).invoke(item,record().getString("language"));
                ArrayList<View> buttons=new ArrayList<>();
                a.getWindow().getDecorView().findViewsWithText(buttons,word,View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
                for(View v:buttons)if(v.isClickable()&&word.equals(v.getContentDescription())&&v.performClick()){
                    View undo=find(a.getWindow().getDecorView(),"Pomoten dotik – ponovi");
                    return undo!=null&&undo.performClick();
                }
                return false;
            });
            SystemClock.sleep(1400);
            waitUntil("undo invalidates timer",()->question(0)&&record().optInt("corrections")==1&&
                record().getJSONArray("responses").length()==0&&record().getInt("correct")==0);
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
            out.putString("automatic","PASS: daily menu, start, idle, help, undo, three choices and next category");
            finish(-1,out);
        }catch(Throwable failure){out.putString("failed",step+" "+failure.getClass().getSimpleName());finish(0,out);}
    }
}
