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
    @Override public void onCreate(Bundle args) { super.onCreate(args); if(args!=null && args.containsKey("clipboard")) { ((android.content.ClipboardManager)getContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("NovaRehab synthetic invitation",args.getString("clipboard"))); } start(); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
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
