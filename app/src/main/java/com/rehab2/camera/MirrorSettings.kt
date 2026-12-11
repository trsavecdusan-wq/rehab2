package com.rehab2.camera

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.widget.*
import com.rehab2.aac.AacPatientImages

object MirrorSettings {
    fun prefs(c: Context, owner: String = AacPatientImages.store(c).currentPatientId()) =
        c.getSharedPreferences("mirror_$owner", Context.MODE_PRIVATE)
    fun show(a: Activity) {
        val owner=AacPatientImages.store(a).currentPatientId(); val p=prefs(a,owner)
        fun t(key:String)=com.rehab2.settings.L10n.uiText(a,key)
        val body=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL; setPadding(24,16,24,16) }
        fun toggle(key:String,label:String,default:Boolean)=Switch(a).apply { text=label; isChecked=p.getBoolean(key,default);body.addView(this) }
        val photo=toggle("photo",t("screen.camera.290c2d148bc7"),true)
        val sound=toggle("sound",t("screen.camera.4b4445a0dc99"),false)
        val delays=listOf(0,10,15,30,60,120,300)
        fun timer(label:String,key:String,default:Int):Spinner {
            body.addView(TextView(a).apply {text=label})
            return Spinner(a).apply { adapter=ArrayAdapter(a,android.R.layout.simple_spinner_dropdown_item,delays.map {if(it==0)t("screen.camera.db0af7d65df9") else com.rehab2.settings.L10n.measure(it,"s",com.rehab2.settings.L10n.ui(a))}); setSelection(delays.indexOf(p.getInt(key,default)).coerceAtLeast(0));body.addView(this) }
        }
        val rear=timer(t("screen.camera.ac8b6945c448"),"rear_seconds",30)
        val idle=timer(t("screen.camera.3013f039b5fb"),"idle_seconds",0)
        body.addView(TextView(a).apply {text=t("screen.camera.6aa19a4ef78e")})
        AlertDialog.Builder(a).setTitle(t("screen.camera.f97dd3c7426e")).setView(body)
            .setPositiveButton(t("screen.camera.4c8cd7d9b5c7")) {_,_-> if(owner==AacPatientImages.store(a).currentPatientId()) p.edit().putBoolean("photo",photo.isChecked).putBoolean("sound",sound.isChecked).putInt("rear_seconds",delays[rear.selectedItemPosition]).putInt("idle_seconds",delays[idle.selectedItemPosition]).apply() }
            .setNegativeButton(t("screen.camera.0d434e303c42"),null).show()
    }
}
