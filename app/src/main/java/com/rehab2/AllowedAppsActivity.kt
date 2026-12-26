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
    override fun onResume(){super.onResume();com.rehab2.ui.ExternalReturn.hide();showApps()}
    private fun showApps() {
        val root=GridLayout(this).apply{columnCount=3}
        for(pkg in KioskPolicy.packages(this).sorted())runCatching {
            val info=packageManager.getApplicationInfo(pkg,0)
            val icon=packageManager.getApplicationIcon(info)
            root.addView(ImageButton(this).apply{
                contentDescription=packageManager.getApplicationLabel(info)
                setImageDrawable(icon);scaleType=ImageView.ScaleType.FIT_CENTER
                setPadding(16,16,16,16)
                setOnClickListener{runCatching{KioskPolicy.launch(this@AllowedAppsActivity,pkg)}.onFailure{Toast.makeText(context,userError(it),Toast.LENGTH_LONG).show()}}
            },GridLayout.LayoutParams().apply{width=resources.displayMetrics.widthPixels/3;height=(124*resources.displayMetrics.density).toInt()})
        }
        val content=if(root.childCount>0) ScrollView(this).apply{addView(root)}
            else TextView(this).apply{text=if(com.rehab2.settings.L10n.ui(context)=="uk")"Немає дозволених програм" else "Ni dovoljenih aplikacij";gravity=android.view.Gravity.CENTER;textSize=22f}
        setContentView(com.rehab2.ui.CommunicatorReturn.shell(this,content){finish()})
    }

}
