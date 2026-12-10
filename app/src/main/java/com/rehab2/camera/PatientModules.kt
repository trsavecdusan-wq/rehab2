package com.rehab2.camera

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.*
import com.rehab2.R
import com.rehab2.aac.AacPatientImages

/** Registry exposes implemented modules only. Drawing/games stay hidden until usable. */
object PatientModules {
    private val ids=listOf("video","gallery","mirror","apps","music","learning")
    private val labels=mapOf("video" to "VIDEO","gallery" to "GALERIJA","mirror" to "OGLEDALO","apps" to "APLIKACIJE","music" to "GLASBA","learning" to "UČENJE")
    private val ukrainian=mapOf("video" to "ВІДЕО","gallery" to "ГАЛЕРЕЯ","mirror" to "ДЗЕРКАЛО","apps" to "ДОДАТКИ","music" to "МУЗИКА","learning" to "НАВЧАННЯ")
    private fun prefs(a:Context,owner:String)=a.getSharedPreferences("modules_$owner",Context.MODE_PRIVATE)
    private fun order(a:Context,owner:String):List<String> =
        (prefs(a,owner).getString("order",ids.joinToString(",")).orEmpty().split(",").filter{it in ids}+ids).distinct()
    fun apply(a:Activity) {
        val video=a.findViewById<View>(R.id.btnVideoCalls)
        val host=video.parent as? LinearLayout?:return
        val owner=AacPatientImages.store(a).currentPatientId();val p=prefs(a,owner)
        val uk=com.rehab2.aac.AacLanguageResolver.readSelectedLanguageCode(a)=="uk"
        val views=mapOf("video" to video,"gallery" to a.findViewById(R.id.btnPatientGallery),"mirror" to a.findViewById(R.id.btnMirror),"apps" to a.findViewById<View>(R.id.btnAllowedApps),
            "music" to Button(a).apply {setOnClickListener{a.startActivity(Intent(a,com.rehab2.LocalMusicActivity::class.java))}},
            "learning" to Button(a).apply {setOnClickListener{if(com.rehab2.calls.CallNetwork.active==null)a.startActivity(Intent(a,com.rehab2.LearningActivity::class.java)) else Toast.makeText(a,if(uk)"Навчання доступне після дзвінка." else "Učenje je na voljo po klicu.",Toast.LENGTH_SHORT).show()}})
        val height=p.getInt("height",58).coerceIn(58,96)
        host.layoutParams=host.layoutParams.apply{this.height=(height*a.resources.displayMetrics.density).toInt()}
        val visible=order(a,owner).filter{p.getBoolean(it,it!="music")&&(it!="learning"||android.os.Build.VERSION.SDK_INT>=26)}
        val capacity=(a.resources.displayMetrics.widthPixels/a.resources.displayMetrics.density/96).toInt().coerceIn(2,6)
        val direct=if(visible.size>capacity)visible.take(capacity-1) else visible
        host.removeAllViews()
        // Keep all ID-bearing controls attached even in overflow, so existing call code still resolves them.
        for(id in ids) {
            val v=views.getValue(id)
            if(v is TextView){v.text=(if(uk)ukrainian else labels)[id];v.textSize=14f;v.gravity=android.view.Gravity.CENTER;v.setTextColor(android.graphics.Color.WHITE);v.setBackgroundColor(0xff31536b.toInt())}
            host.addView(v,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(2,0,2,0)})
            v.visibility=View.GONE
        }
        direct.forEach {id->val v=views.getValue(id);host.removeView(v);host.addView(v);v.visibility=View.VISIBLE}
        if(visible.size>direct.size) host.addView(Button(a).apply {text=if(uk)"ЩЕ …" else "VEČ …";setOnClickListener {
            val other=visible.drop(direct.size)
            AlertDialog.Builder(a).setItems(other.map{(if(uk)ukrainian else labels)[it].orEmpty()}.toTypedArray()){_,i->views.getValue(other[i]).performClick()}.setNegativeButton(if(uk)"НАЗАД" else "NAZAJ",null).show()
        }},LinearLayout.LayoutParams(0,-1,1f))
    }
    fun show(a:Activity) {
        val owner=AacPatientImages.store(a).currentPatientId();val p=prefs(a,owner)
        val uk=com.rehab2.aac.AacLanguageResolver.readSelectedLanguageCode(a)=="uk"
        val values=order(a,owner).toMutableList()
        val body=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        body.addView(TextView(a).apply{text=if(uk)"Увімкніть модулі. Стрілка піднімає модуль у списку. Недоступні модулі приховані." else "Vključite module. Puščica premakne modul višje. Nedokončani moduli ostanejo skriti."})
        val enabled=ids.associateWith{p.getBoolean(it,it!="music")}.toMutableMap()
        val rows=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};body.addView(rows)
        fun render() {
            rows.removeAllViews()
            values.forEachIndexed {i,id->rows.addView(LinearLayout(a).apply{
                addView(CheckBox(a).apply{text=(if(uk)ukrainian else labels)[id];isChecked=enabled.getValue(id);setOnCheckedChangeListener{_,v->enabled[id]=v}},LinearLayout.LayoutParams(0,64,1f))
                addView(Button(a).apply{text="↑";contentDescription=if(uk)"Вище" else "Premakni višje";isEnabled=i>0;setOnClickListener{java.util.Collections.swap(values,i,i-1);render()}})
            })}
        }
        render()
        body.addView(TextView(a).apply{text=if(uk)"Висота кнопок" else "Višina gumbov"})
        val heights=listOf(58,80,96)
        val size=Spinner(a).apply{adapter=ArrayAdapter(a,android.R.layout.simple_spinner_dropdown_item,heights.map{"$it dp"});setSelection(heights.indexOf(p.getInt("height",58)).coerceAtLeast(0))};body.addView(size)
        AlertDialog.Builder(a).setTitle(if(uk)"МОДУЛІ" else "MODULI").setView(ScrollView(a).apply{addView(body)})
            .setPositiveButton(if(uk)"ЗБЕРЕГТИ" else "SHRANI"){_,_->if(owner==AacPatientImages.store(a).currentPatientId()){
                val edit=p.edit().putString("order",values.joinToString(",")).putInt("height",heights[size.selectedItemPosition]);enabled.forEach{(k,v)->edit.putBoolean(k,v)};edit.apply()
            }}.setNegativeButton(if(uk)"НАЗАД" else "NAZAJ",null).show()
    }
}
