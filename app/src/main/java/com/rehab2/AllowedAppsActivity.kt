package com.rehab2

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class AllowedAppsActivity:com.rehab2.settings.LocalizedActivity() {
    override fun onCreate(state:Bundle?){super.onCreate(state)}
    override fun onResume(){super.onResume();showApps()}
    private fun showApps() {
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        root.addView(TextView(this).apply{text="APLIKACIJE / ПРОГРАМИ";textSize=24f})
        for(pkg in KioskPolicy.packages(this).sorted())runCatching {
            val info=packageManager.getApplicationInfo(pkg,0)
            val icon=packageManager.getApplicationIcon(info).apply{setBounds(0,0,96,96)}
            root.addView(Button(this).apply{
                text=packageManager.getApplicationLabel(info);minHeight=120
                setCompoundDrawables(icon,null,null,null)
                setOnClickListener{runCatching{KioskPolicy.launch(this@AllowedAppsActivity,pkg)}.onFailure{Toast.makeText(context,it.message,Toast.LENGTH_LONG).show()}}
            })
        }
        root.addView(Button(this).apply{text="DOMOV / ДОДОМУ";setOnClickListener{finish()}})
        root.addView(Button(this).apply{text="SKRBNIK";setOnClickListener{caregiver()}})
        setContentView(ScrollView(this).apply{addView(root)})
    }
    private fun caregiver() {
        val input=EditText(this).apply{inputType=18;hint="PIN"}
        AlertDialog.Builder(this).setTitle("PIN SKRBNIKA").setView(input).setNegativeButton("NAZAJ",null)
            .setPositiveButton("ODPRI"){_,_->
                val pin=getSharedPreferences("rehab2_prefs",MODE_PRIVATE).getString("admin_pin","0416").orEmpty().ifBlank{"0416"}
                if(input.text.toString()==pin)startActivity(Intent(this,KioskSettingsActivity::class.java))
                else Toast.makeText(this,"Napačen PIN",Toast.LENGTH_SHORT).show()
            }.show()
    }
}
