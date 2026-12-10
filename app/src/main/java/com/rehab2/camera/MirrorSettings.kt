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
        val uk=com.rehab2.aac.AacLanguageResolver.readSelectedLanguageCode(a)=="uk"
        fun t(sl:String,ua:String)=if(uk)ua else sl
        val body=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL; setPadding(24,16,24,16) }
        fun toggle(key:String,label:String,default:Boolean)=Switch(a).apply { text=label; isChecked=p.getBoolean(key,default);body.addView(this) }
        val photo=toggle("photo",t("Dovoli fotografiranje","Дозволити фотографування"),true)
        val sound=toggle("sound",t("Zvok zaklopa","Звук затвора"),false)
        val delays=listOf(0,10,15,30,60,120,300)
        fun timer(label:String,key:String,default:Int):Spinner {
            body.addView(TextView(a).apply {text=label})
            return Spinner(a).apply { adapter=ArrayAdapter(a,android.R.layout.simple_spinner_dropdown_item,delays.map {if(it==0)t("Izključeno","Вимкнено") else "$it s"}); setSelection(delays.indexOf(p.getInt(key,default)).coerceAtLeast(0));body.addView(this) }
        }
        val rear=timer(t("Povratek zadnja → sprednja kamera","Повернення до передньої камери"),"rear_seconds",30)
        val idle=timer(t("Zapri ogledalo po nedejavnosti","Закрити дзеркало після бездіяльності"),"idle_seconds",0)
        body.addView(TextView(a).apply {text=t("Fotografije ostanejo zasebno v galeriji tega pacienta. Samodejnega pošiljanja ni. Položaj gumbov sledi nastavitvi upravljalne roke oziroma ročni izbiri položaja kontrol.","Фотографії залишаються у приватній галереї цього пацієнта. Автоматичного надсилання немає. Розташування кнопок відповідає налаштуванню робочої руки або ручному вибору.")})
        AlertDialog.Builder(a).setTitle(t("OGLEDALO","ДЗЕРКАЛО")).setView(body)
            .setPositiveButton(t("SHRANI","ЗБЕРЕГТИ")) {_,_-> if(owner==AacPatientImages.store(a).currentPatientId()) p.edit().putBoolean("photo",photo.isChecked).putBoolean("sound",sound.isChecked).putInt("rear_seconds",delays[rear.selectedItemPosition]).putInt("idle_seconds",delays[idle.selectedItemPosition]).apply() }
            .setNegativeButton(t("NAZAJ","НАЗАД"),null).show()
    }
}
