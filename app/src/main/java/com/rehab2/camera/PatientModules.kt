package com.rehab2.camera

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.*
import com.rehab2.R
import com.rehab2.aac.AacPatientImages

/** Registry exposes implemented modules only. New games require explicit central-settings opt-in. */
object PatientModules {
    private val ids=com.rehab2.settings.ModuleConfiguration.ids
    private fun t(a:Context,key:String)=com.rehab2.settings.L10n.uiText(a,"screen.modules.$key")
    private val counts=java.util.WeakHashMap<Activity,Int>()
    private val symbols=mapOf("video" to "📞","gallery" to "🖼️","mirror" to "🪞","apps" to "📱","music" to "🎵","learning" to "📚","games" to "🎮","drawing" to "🎨","more" to "•••")
    private fun picture(v:TextView,a:Activity,id:String){
        val n=if(id=="video")counts[a]?:0 else 0
        val symbol=symbols.getValue(id)+if(n>0)" $n" else ""
        com.rehab2.ui.pictureCaption(v,symbol,if(id=="more")t(a,"more") else t(a,"label.$id"),26)
        if(n>0)v.contentDescription=label(a,id)
    }
    fun refreshLabels(a:Activity){
        val host=a.findViewById<View>(R.id.btnVideoCalls)?.parent as? LinearLayout?:return
        for(i in 0 until host.childCount){
            val v=host.getChildAt(i) as? TextView?:continue
            val id=v.getTag(R.id.btnVideoCalls) as? String?:continue
            picture(v,a,id)
        }
    }
    fun badge(a:Activity,count:Int){
        counts[a]=count
        a.findViewById<TextView>(R.id.btnVideoCalls)?.let {
            picture(it,a,"video")
        }
    }
    private fun label(a:Context,id:String):String {
        val n=if(id=="video" && a is Activity)counts[a]?:0 else 0
        return t(a,"label.$id") + if(n>0)"  $n" else ""
    }
    private fun prefs(a:Context,owner:String)=a.getSharedPreferences("modules_$owner",Context.MODE_PRIVATE)
    private fun order(a:Context,owner:String):List<String> =
        (prefs(a,owner).getString("order",ids.joinToString(",")).orEmpty().split(",").filter{it in ids}+ids).distinct()
    fun apply(a:Activity) {
        val video=a.findViewById<View>(R.id.btnVideoCalls)
        val host=video.parent as? LinearLayout?:return
        val owner=AacPatientImages.store(a).currentPatientId();val p=prefs(a,owner)
        val configuration=if(android.os.Build.VERSION.SDK_INT>=26)runCatching{com.rehab2.settings.ModuleConfiguration.load(a,owner)}.getOrElse{
            Toast.makeText(a,com.rehab2.settings.L10n.uiText(a,"ui.error"),Toast.LENGTH_LONG).show();return
        } else null
        val views=mapOf("video" to video,"gallery" to a.findViewById(R.id.btnPatientGallery),"mirror" to a.findViewById(R.id.btnMirror),"apps" to a.findViewById<View>(R.id.btnAllowedApps),
            "music" to Button(a).apply {setOnClickListener{if(com.rehab2.calls.CallNetwork.active==null){(a as? com.rehab2.MainActivity)?.traceMusicModuleEntry();a.startActivity(Intent(a,com.rehab2.MusicActivity::class.java))} else Toast.makeText(a,t(a,"afterCall"),Toast.LENGTH_SHORT).show()}},
            "learning" to Button(a).apply {setOnClickListener{if(com.rehab2.calls.CallNetwork.active==null)a.startActivity(Intent(a,com.rehab2.LearningActivity::class.java)) else Toast.makeText(a,t(a,"afterCall"),Toast.LENGTH_SHORT).show()}},
            "games" to Button(a).apply {setOnClickListener{if(com.rehab2.calls.CallNetwork.active==null)a.startActivity(Intent(a,com.rehab2.GamesActivity::class.java)) else Toast.makeText(a,t(a,"afterCall"),Toast.LENGTH_SHORT).show()}},
            "drawing" to Button(a).apply {setOnClickListener{if(com.rehab2.calls.CallNetwork.active==null)a.startActivity(Intent(a,com.rehab2.DrawingActivity::class.java)) else Toast.makeText(a,t(a,"afterCall"),Toast.LENGTH_SHORT).show()}})
        val height=configuration?.height?:p.getInt("height",58).coerceIn(58,96)
        host.layoutParams=host.layoutParams.apply{this.height=(height*a.resources.displayMetrics.density).toInt()}
        val visible=(configuration?.order?:order(a,owner)).filter{(configuration?.visible?.contains(it)?: (it !in listOf("games","drawing")&&p.getBoolean(it,it!="music")))&&(it!="learning"||android.os.Build.VERSION.SDK_INT>=26)}
        val capacity=(a.resources.displayMetrics.widthPixels/a.resources.displayMetrics.density/96).toInt().coerceIn(2,6)
        val direct=if(visible.size>capacity && "games" in visible && capacity>=3)
            (visible.filterNot{it=="games"}.take(capacity-2)+"games")
        else if(visible.size>capacity)visible.take(capacity-1) else visible
        host.removeAllViews()
        // Keep all ID-bearing controls attached even in overflow, so existing call code still resolves them.
        for(id in ids) {
            val v=views.getValue(id)
            if(v is TextView){v.setTag(R.id.btnVideoCalls,id);v.textSize=11f;v.gravity=android.view.Gravity.CENTER;v.setTextColor(com.rehab2.ui.RehabDesign.TEXT);v.setBackgroundColor(com.rehab2.ui.RehabDesign.NAVIGATION);com.rehab2.ui.RehabDesign.label(v,1);v.setPadding(4,0,4,0)}
            host.addView(v,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(2,0,2,0)})
            v.visibility=View.GONE
        }
        direct.forEach {id->val v=views.getValue(id);host.removeView(v);host.addView(v);v.visibility=View.VISIBLE}
        if(visible.size>direct.size) host.addView(Button(a).apply {setTag(R.id.btnVideoCalls,"more");setOnClickListener {
            val other=visible.filterNot{it in direct}
            val list=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL}
            val dialog=AlertDialog.Builder(a).create()
            dialog.setView(com.rehab2.ui.CommunicatorReturn.shell(a,ScrollView(a).apply{addView(list)}){dialog.dismiss()})
            for(key in other)list.addView(Button(a).apply{
                picture(this,a,key);setOnClickListener{dialog.dismiss();views.getValue(key).performClick()}
            })

            dialog.show()
        }},LinearLayout.LayoutParams(0,-1,1f))
        val labels=(0 until host.childCount).mapNotNull{host.getChildAt(it) as? TextView}
        labels.forEach{com.rehab2.ui.RehabDesign.label(it,2);it.setPadding(2,0,2,0)}
        refreshLabels(a)
    }
    fun show(a:Activity) {
        if(android.os.Build.VERSION.SDK_INT>=26){com.rehab2.SettingsCenterActivity.openCategoryAfterPin(a,AacPatientImages.store(a).currentPatientId(),"modules");return}
        // Android 21–25 retain the existing editor: encrypted clinical storage is API 26+.
        val owner=AacPatientImages.store(a).currentPatientId();val p=prefs(a,owner)
        val values=order(a,owner).toMutableList()
        val body=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        body.addView(TextView(a).apply{text=t(a,"help")})
        val enabled=ids.filter{it !in listOf("games","drawing")}.associateWith{p.getBoolean(it,it!="music")}.toMutableMap()
        val rows=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};body.addView(rows)
        fun render() {
            rows.removeAllViews()
            values.forEachIndexed {i,id->rows.addView(LinearLayout(a).apply{
                if(id in listOf("games","drawing"))addView(TextView(a).apply{text=t(a,"${id}Settings")},LinearLayout.LayoutParams(0,-2,1f))
                else addView(CheckBox(a).apply{text=label(a,id);isChecked=enabled.getValue(id);setOnCheckedChangeListener{_,v->enabled[id]=v}},LinearLayout.LayoutParams(0,64,1f))
                addView(Button(a).apply{text="↑";contentDescription=t(a,"moveUp");isEnabled=i>0;setOnClickListener{java.util.Collections.swap(values,i,i-1);render()}})
            })}
        }
        render()
        body.addView(TextView(a).apply{text=t(a,"height")})
        val heights=listOf(58,80,96)
        val size=Spinner(a).apply{adapter=ArrayAdapter(a,android.R.layout.simple_spinner_dropdown_item,heights.map{com.rehab2.settings.L10n.measure(it,"dp",com.rehab2.settings.L10n.ui(a))});setSelection(heights.indexOf(p.getInt("height",58)).coerceAtLeast(0))};body.addView(size)
        AlertDialog.Builder(a).setTitle(t(a,"title")).setView(ScrollView(a).apply{addView(body)})
            .setPositiveButton(t(a,"save")){_,_->if(owner==AacPatientImages.store(a).currentPatientId()){
                val edit=p.edit().putString("order",values.joinToString(",")).putInt("height",heights[size.selectedItemPosition]);enabled.forEach{(k,v)->edit.putBoolean(k,v)};edit.apply()
            }}.setNegativeButton(t(a,"back"),null).show()
    }
}
