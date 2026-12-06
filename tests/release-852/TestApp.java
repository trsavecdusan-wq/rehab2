package com.novarehab.kiosktest;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.widget.*;
public class TestApp extends Activity {
 public void onCreate(Bundle b) {
  super.onCreate(b);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);
  TextView title=new TextView(this);title.setText("Synthetic allowed application");root.addView(title);
  Button external=new Button(this);external.setText("OPEN FORBIDDEN SETTINGS");
  external.setOnClickListener(new android.view.View.OnClickListener() {
   public void onClick(android.view.View v) {try {startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));} catch(Exception e) {title.setText("External activity blocked");}}
  });
  root.addView(external);setContentView(root);
 }
}
