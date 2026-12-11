package com.rehab2

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class AllowedAppsActivity:com.rehab2.settings.LocalizedActivity() {
    private fun userError(error:Throwable?)=com.rehab2.settings.L10n.userErrorForUi(this,error)

    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    override fun onCreate(state:Bundle?){super.onCreate(state)}
    override fun onResume(){super.onResume();showApps()}
    private fun showApps() {
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        root.addView(TextView(this).apply{text=t("screen.system.6e3102bdaf82");textSize=24f})
        for(pkg in KioskPolicy.packages(this).sorted())runCatching {
            val info=packageManager.getApplicationInfo(pkg,0)
            val icon=packageManager.getApplicationIcon(info).apply{setBounds(0,0,96,96)}
            root.addView(Button(this).apply{
                text=packageManager.getApplicationLabel(info);minHeight=120
                setCompoundDrawables(icon,null,null,null)
                setOnClickListener{runCatching{KioskPolicy.launch(this@AllowedAppsActivity,pkg)}.onFailure{Toast.makeText(context,userError(it),Toast.LENGTH_LONG).show()}}
            })
        }
        root.addView(Button(this).apply{text=t("screen.system.b454ab3cad9b");setOnClickListener{finish()}})
        root.addView(Button(this).apply{text=t("screen.system.0903763dd7d3");setOnClickListener{caregiver()}})
        setContentView(ScrollView(this).apply{addView(root)})
    }
    private fun caregiver() {
        val input=EditText(this).apply{inputType=18;hint="PIN"}
        AlertDialog.Builder(this).setTitle(t("screen.system.e396afb5d2a1")).setView(input).setNegativeButton(t("screen.system.0d434e303c42"),null)
            .setPositiveButton(t("screen.system.a4d508c2c5f2")){_,_->
                val pin=getSharedPreferences("rehab2_prefs",MODE_PRIVATE).getString("admin_pin","0416").orEmpty().ifBlank{"0416"}
                if(input.text.toString()==pin)startActivity(Intent(this,KioskSettingsActivity::class.java))
                else Toast.makeText(this,t("screen.system.d483d27a9466"),Toast.LENGTH_SHORT).show()
            }.show()
    }
}
