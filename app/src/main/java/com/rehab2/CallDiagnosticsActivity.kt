package com.rehab2

import android.os.Bundle
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.rehab2.calls.CallDiagnostics
import com.rehab2.ui.RehabDesign

class CallDiagnosticsActivity:com.rehab2.settings.LocalizedActivity(){
    private fun t(k:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(this,k,*args)
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null)runCatching {contentResolver.openOutputStream(uri,"wt")!!.use{it.write(CallDiagnostics.report(this).toByteArray())}}
            .onSuccess{Toast.makeText(this,t("diagnostics.exported"),Toast.LENGTH_SHORT).show()}.onFailure{Toast.makeText(this,t("diagnostics.exportFailed"),Toast.LENGTH_LONG).show()}
    }
    override fun onCreate(state:Bundle?){super.onCreate(state)
        val padding=RehabDesign.dp(this,16)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(padding,padding,padding,padding);setBackgroundColor(RehabDesign.background)}
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val report=TextView(this).apply{textSize=16f;setTextIsSelectable(true);text=CallDiagnostics.report(this@CallDiagnosticsActivity);RehabDesign.text(this)}
        body.addView(TextView(this).apply{text=t("diagnostics.title");textSize=22f;RehabDesign.text(this,true);setPadding(0,0,0,padding)})
        // Human-readable local device label only. Never display or export a credential.
        val device=android.os.Build.MODEL
        body.addView(TextView(this).apply{text=device;textSize=18f;RehabDesign.text(this,true)})
        fun button(label:String,action:()->Unit){body.addView(Button(this).apply{text=label;RehabDesign.button(this);setOnClickListener{action()}})}
        button(t("diagnostics.copy")){(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(t("diagnostics.title"),CallDiagnostics.report(this)));Toast.makeText(this,t("diagnostics.copied"),Toast.LENGTH_SHORT).show()}
        button(t("diagnostics.export")){export.launch("NovaRehab-klici-${System.currentTimeMillis()}.txt")}
        button(t("call.refresh")){report.text=CallDiagnostics.report(this)}
        body.addView(report)
        root.addView(ScrollView(this).apply{isFillViewport=true;addView(body)},LinearLayout.LayoutParams(-1,0,1f))
        // Keep exit outside the report scroll, including on narrow screens with large text.
        root.addView(Button(this).apply{text=t("call.back");RehabDesign.button(this,"calls");setOnClickListener{finish()}})
        setContentView(root)
    }
}
