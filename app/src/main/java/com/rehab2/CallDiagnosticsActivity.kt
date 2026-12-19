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
    private var displayed:com.rehab2.calls.DiagnosticSnapshot?=null
    private var pending:com.rehab2.calls.DiagnosticSnapshot?=null
    private fun reviewed()=requireNotNull(displayed).display(CallDiagnostics.scope(this))
    private fun invalid(){
        pending=null
        displayed=null
        Toast.makeText(this,t("diagnostics.exportFailed"),Toast.LENGTH_LONG).show()
        finish()
    }
    override fun onResume(){
        super.onResume()
        if(!isFinishing && runCatching{reviewed()}.isFailure)invalid()
    }
    override fun onDestroy(){pending=null;displayed=null;super.onDestroy()}
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val selected=pending
        pending=null
        if(uri!=null)runCatching {
            check(!isDestroyed && !isFinishing && selected!=null && selected===displayed)
            val bytes=selected.display(CallDiagnostics.scope(this)).toByteArray()
            try { requireNotNull(contentResolver.openOutputStream(uri,"wt")).use {
                selected.display(CallDiagnostics.scope(this))
                it.write(bytes)
            } } finally { bytes.fill(0) }
        }
            .onSuccess{Toast.makeText(this,t("diagnostics.exported"),Toast.LENGTH_SHORT).show()}.onFailure{Toast.makeText(this,t("diagnostics.exportFailed"),Toast.LENGTH_LONG).show()}
    }
    override fun onCreate(state:Bundle?){super.onCreate(state)
        displayed=runCatching { CallDiagnostics.review(this) }.getOrElse { invalid();return }
        val textShown=runCatching{reviewed()}.getOrElse { invalid();return }
        val padding=RehabDesign.dp(this,16)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(padding,padding,padding,padding);setBackgroundColor(RehabDesign.background)}
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val report=TextView(this).apply{textSize=16f;setTextIsSelectable(true);text=textShown;RehabDesign.text(this)}
        body.addView(TextView(this).apply{text=t("diagnostics.title");textSize=22f;RehabDesign.text(this,true);setPadding(0,0,0,padding)})
        // Human-readable local device label only. Never display or export a credential.
        val device=android.os.Build.MODEL
        body.addView(TextView(this).apply{text=device;textSize=18f;RehabDesign.text(this,true)})
        fun button(label:String,action:()->Unit){body.addView(Button(this).apply{text=label;RehabDesign.button(this);setOnClickListener{action()}})}
        button(t("diagnostics.copy")){
            runCatching {
                val clip=ClipData.newPlainText(t("diagnostics.title"),reviewed())
                if (android.os.Build.VERSION.SDK_INT>=33) clip.description.extras=android.os.PersistableBundle().apply {
                    putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true)
                }
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                Toast.makeText(this,t("diagnostics.copied"),Toast.LENGTH_SHORT).show()
            }.onFailure { invalid() }
        }
        button(t("diagnostics.export")){
            if(pending==null)runCatching {
                reviewed()
                pending=displayed
                export.launch("REHAB-${System.currentTimeMillis()}.txt")
            }.onFailure { invalid() }
        }
        button(t("call.refresh")){
            runCatching {
                reviewed()
                displayed=CallDiagnostics.review(this)
                report.text=reviewed()
            }.onFailure { invalid() }
        }
        body.addView(report)
        root.addView(ScrollView(this).apply{isFillViewport=true;addView(body)},LinearLayout.LayoutParams(-1,0,1f))
        // Keep exit outside the report scroll, including on narrow screens with large text.
        root.addView(Button(this).apply{text=t("call.back");RehabDesign.button(this,"calls");setOnClickListener{finish()}})
        setContentView(root)
    }
}
