package com.rehab2

import android.os.Bundle
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.rehab2.calls.CallDiagnostics

class CallDiagnosticsActivity:com.rehab2.settings.LocalizedActivity(){
    private fun t(k:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(this,k,*args)
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null)runCatching {contentResolver.openOutputStream(uri,"wt")!!.use{it.write(CallDiagnostics.report(this).toByteArray())}}
            .onSuccess{Toast.makeText(this,t("diagnostics.exported"),Toast.LENGTH_SHORT).show()}.onFailure{Toast.makeText(this,t("diagnostics.exportFailed"),Toast.LENGTH_LONG).show()}
    }
    override fun onCreate(state:Bundle?){super.onCreate(state);val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,12,20,12)}
        val report=TextView(this).apply{textSize=14f;setTextIsSelectable(true);text=CallDiagnostics.report(this@CallDiagnosticsActivity)}
        fun button(label:String,action:()->Unit){root.addView(Button(this).apply{text=label;minHeight=64;setOnClickListener{action()}})}
        button(t("call.back")){finish()}
        button(t("diagnostics.copy")){(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(t("diagnostics.title"),CallDiagnostics.report(this)));Toast.makeText(this,t("diagnostics.copied"),Toast.LENGTH_SHORT).show()}
        button(t("diagnostics.export")){export.launch("NovaRehab-klici-${System.currentTimeMillis()}.txt")}
        button(t("call.refresh")){report.text=CallDiagnostics.report(this)}
        root.addView(ScrollView(this).apply{addView(report)},LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
    }
}
