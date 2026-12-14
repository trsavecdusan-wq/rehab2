package com.novarehab.ui850;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;

/** Local, isolated visual acceptance surface. No REHAB context, network, speech,
 * patient settings or activation. The native importer must have verified the pack first. */
public final class SocaPreviewActivity extends Activity {
    File collection; JSONArray rows; int page; String style="illustrated"; boolean dark,uk;
    LinearLayout root; final ArrayList<Bitmap> bitmaps=new ArrayList<>();
    int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        String id=getIntent().getStringExtra("collection");
        try {
            if(id==null||!id.matches("[a-f0-9]{64}"))throw new IOException();
            File base=new File(getExternalFilesDir(null),"soca06-isolated-preview/NovaRehab/ContentPacks/URI_SOCA_06").getCanonicalFile();
            collection=new File(base,id);
            if(!collection.getCanonicalFile().equals(collection))throw new IOException();
            File file=new File(collection,"catalog.json");if(!file.isFile()||file.length()>2*1024*1024)throw new IOException();
            ByteArrayOutputStream data=new ByteArrayOutputStream();try(InputStream input=new FileInputStream(file)){byte[] b=new byte[8192];int n;while((n=input.read(b))!=-1){if(data.size()+n>2*1024*1024)throw new IOException();data.write(b,0,n);}}
            JSONObject catalog=new JSONObject(new String(data.toByteArray(),"UTF-8"));
            if(catalog.getInt("schema")!=2||!catalog.getString("activation").equals("PREVIEW_ONLY"))throw new IOException();
            rows=catalog.getJSONArray("symbols");if(rows.length()!=413)throw new IOException();
            if(state!=null){page=Math.max(0,Math.min(16,state.getInt("page",0)));uk=state.getBoolean("uk",false);dark=state.getBoolean("dark",false);
                String saved=state.getString("style");if(Arrays.asList("illustrated","realistic","reference").contains(saved))style=saved;}
            render();
        }catch(Exception e){TextView message=new TextView(this);message.setText("Predogled ni na voljo / Перегляд недоступний");message.setTextSize(24);setContentView(message);}
    }
    Button button(String text,View.OnClickListener action){Button b=new Button(this);b.setText(text);b.setMinHeight(dp(48));b.setMaxLines(2);b.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);b.setOnClickListener(action);return b;}
    void addButton(LinearLayout bar,String text,View.OnClickListener action){bar.addView(button(text,action),new LinearLayout.LayoutParams(0,-2,1));}
    void render(){
        // Remove old views before releasing only the bitmaps owned by this preview.
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(6),dp(6),dp(6),dp(6));root.setBackgroundColor(dark?0xff182536:Color.WHITE);setContentView(root);
        for(Bitmap b:bitmaps)b.recycle();bitmaps.clear();
        TextView warning=new TextView(this);warning.setText(uk?"ТЕСТОВИЙ ПЕРЕГЛЯД — НЕ АКТИВОВАНО\nЗображення потребують перевірки. Без мовлення.":"TESTNI PREDOGLED — NI AKTIVIRANO\nSlike še potrebujejo pregled. Brez govora.");warning.setMaxLines(3);warning.setAutoSizeTextTypeUniformWithConfiguration(12,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);warning.setTextColor(dark?Color.WHITE:Color.BLACK);root.addView(warning,new LinearLayout.LayoutParams(-1,dp(72)));
        LinearLayout tools=new LinearLayout(this);root.addView(tools);
        addButton(tools,uk?"НАЗАД":"NAZAJ",new View.OnClickListener(){public void onClick(View v){finish();}});
        addButton(tools,uk?"SL":"UK",new View.OnClickListener(){public void onClick(View v){uk=!uk;render();}});
        addButton(tools,dark?(uk?"СВІТЛО":"SVETLO"):(uk?"ТЕМНО":"TEMNO"),new View.OnClickListener(){public void onClick(View v){dark=!dark;render();}});
        LinearLayout styles=new LinearLayout(this);root.addView(styles);
        addButton(styles,uk?"МАЛЮНКИ":"RISANE",new View.OnClickListener(){public void onClick(View v){style="illustrated";render();}});
        addButton(styles,uk?"РЕАЛІСТИЧНІ":"REALISTIČNE",new View.OnClickListener(){public void onClick(View v){style="realistic";render();}});
        addButton(styles,uk?"ОРИГІНАЛИ":"ORIGINALI",new View.OnClickListener(){public void onClick(View v){style="reference";render();}});
        ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        GridLayout grid=new GridLayout(this);int columns=Math.max(2,Math.min(5,(int)(getResources().getConfiguration().screenWidthDp/(140*Math.max(1,getResources().getConfiguration().fontScale)))));grid.setColumnCount(columns);scroll.addView(grid);
        int width=(getResources().getDisplayMetrics().widthPixels-dp(12))/columns;
        for(int i=page*25;i<Math.min(rows.length(),page*25+25);i++){
            try {
                final JSONObject item=rows.getJSONObject(i);final String id=item.getString("id");
                String field=style+"_path",path=item.getString(field);
                if(!path.matches("(ILLUSTRATED|REALISTIC|REFERENCES)/soca_[a-z0-9_]+\\.png"))throw new IOException();
                File image=new File(collection,path);if(!image.getCanonicalPath().startsWith(collection.getPath()+File.separator)||!image.isFile())throw new IOException();
                LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(3),dp(3),dp(3),dp(3));
                ImageView view=new ImageView(this);view.setScaleType(ImageView.ScaleType.FIT_CENTER);view.setContentDescription(id+" "+style);
                BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(image.getPath(),bounds);
                if(bounds.outWidth<=0||bounds.outHeight<=0||bounds.outWidth>2048||bounds.outHeight>2048)throw new IOException();
                BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=2;Bitmap bitmap=BitmapFactory.decodeFile(image.getPath(),options);if(bitmap==null)throw new IOException();
                bitmaps.add(bitmap);view.setImageBitmap(bitmap);tile.addView(view,new LinearLayout.LayoutParams(-1,width-dp(8)));
                TextView label=new TextView(this);label.setText((i+1)+". "+item.getJSONObject("labels").getString(uk?"uk":"sl"));label.setMaxLines(4);label.setHyphenationFrequency(0);label.setBreakStrategy(0);label.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);label.setTextColor(dark?Color.WHITE:Color.BLACK);label.setGravity(17);tile.addView(label,new LinearLayout.LayoutParams(-1,dp(84)));
                tile.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                    ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Soča ID",id));
                    Toast.makeText(SocaPreviewActivity.this,(uk?"ID скопійовано: ":"ID kopiran: ")+id,Toast.LENGTH_SHORT).show();
                }});
                grid.addView(tile,new GridLayout.LayoutParams(new android.view.ViewGroup.LayoutParams(width,-2)));
            }catch(Exception ignored){TextView failure=new TextView(this);failure.setText("×");grid.addView(failure);}
        }
        LinearLayout navigation=new LinearLayout(this);root.addView(navigation);
        Button previous=button("◀",new View.OnClickListener(){public void onClick(View v){if(page>0){page--;render();}}});previous.setEnabled(page>0);navigation.addView(previous,new LinearLayout.LayoutParams(0,-2,1));
        TextView count=new TextView(this);count.setText((page+1)+" / "+((rows.length()+24)/25));count.setTextSize(22);count.setGravity(17);count.setTextColor(dark?Color.WHITE:Color.BLACK);navigation.addView(count,new LinearLayout.LayoutParams(0,-1,1));
        Button next=button("▶",new View.OnClickListener(){public void onClick(View v){if((page+1)*25<rows.length()){page++;render();}}});next.setEnabled((page+1)*25<rows.length());navigation.addView(next,new LinearLayout.LayoutParams(0,-2,1));
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putInt("page",page);state.putString("style",style);state.putBoolean("uk",uk);state.putBoolean("dark",dark);}
    @Override protected void onDestroy(){super.onDestroy();for(Bitmap b:bitmaps)b.recycle();bitmaps.clear();}
}
