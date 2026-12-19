package com.rehab2

import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import org.json.JSONObject

/** Internal activity: reachable only from the existing caregiver/PIN settings route. */
class DevelopmentReviewActivity:com.rehab2.settings.LocalizedActivity() {
    private fun userError(error:Throwable?)=com.rehab2.settings.L10n.userErrorForUi(this,error)

    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    private lateinit var owner:String
    private var selected:JSONObject?=null
    private val picker=registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val prior=selected
        selected=null
        if(owner!=AacPatientImages.store(this).currentPatientId()){finish();return@registerForActivityResult}
        if(uri!=null && prior!=null)runCatching { DevelopmentDrafts.importReviewed(this,owner,prior,uri) }
            .onSuccess { toast(t("screen.review.96e9a11d6e64")) }.onFailure { toast(userError(it)) }
        render()
    }
    override fun onCreate(state:Bundle?) { super.onCreate(state);owner=state?.getString("owner")?:AacPatientImages.store(this).currentPatientId();render() }
    private fun render() {
        if(owner!=AacPatientImages.store(this).currentPatientId()){finish();return}
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16) }
        fun button(label:String,action:()->Unit){root.addView(Button(this).apply { text=label;minHeight=72;setOnClickListener { action() } })}
        root.addView(TextView(this).apply { text=t("screen.review.90aced788c12");textSize=18f })
        root.addView(Button(this).apply {
            text=t("screen.review.d91aea65b33a");minHeight=72
            setOnClickListener {
                isEnabled=false;text=t("screen.review.7d57e11436e5")
                Thread {
                    val result=runCatching { com.rehab2.calls.CallReview.syntheticTest(applicationContext) }
                    runOnUiThread {
                        if(!isFinishing) {
                            text=result.fold({t("screen.review.d8d8e1551b74", "p0" to (it).toString())},{t("screen.review.2141ba62c199", "p0" to userError(it))})
                            isEnabled=true
                        }
                    }
                }.start()
            }
        })
        button(t("screen.review.554c4265ea32")) {
            val input=EditText(this).apply { hint=t("screen.review.ab3ed77c67e4") }
            AlertDialog.Builder(this).setTitle(t("screen.review.97f52805b62b")).setView(input).setPositiveButton(t("screen.review.72045a5bbfe4")) { _,_->
                // The caregiver entered text explicitly. This is not a capture session.
                runCatching {
                    val patient=owner
                    fun activeEditor() = !isFinishing && !isDestroyed &&
                        lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
                        patient==AacPatientImages.store(this).currentPatientId()
                    require(input.text.isNotBlank() && activeEditor())
                    DevelopmentDrafts.propose(this,patient,input.text.toString(),"",t("screen.review.9c9af457f0cb"),
                        "",LiveTestSession.sessionId,LiveTestSession.elapsedMs(),::activeEditor)
                    render()
                }.onFailure { toast(t("screen.review.75f2cadf1979")) }
            }.setNegativeButton(t("screen.review.0d434e303c42"),null).show()
        }
        val rows=runCatching { DevelopmentDrafts.rows(this,owner) }.getOrElse { toast(t("screen.review.bff4cb7fc224"));emptyList() }
        for(row in rows.reversed()) {
            val state=row.optString("state").takeIf{it in setOf("pending","approved","rejected")}?:"unknown"
            val language=com.rehab2.settings.L10n.ui(this)
            val labels=DraftContent.values(row,"label")
            val original=labels[language].orEmpty().ifBlank{row.optString("question")}.take(100)
            button("${t("screen.draft.state.$state")} • $original") { edit(row) }
        }
        button(t("screen.review.a634d0191603")) {
            AlertDialog.Builder(this).setMessage(t("screen.review.3ee717170b08")).setPositiveButton(t("screen.review.7f7f140330d9")) { _,_->
                runCatching { DevelopmentDrafts.restore(this,owner);render() }.onFailure { toast(t("screen.review.06c5bb01610f")) }
            }.setNegativeButton(t("screen.review.0d434e303c42"),null).show()
        }
        button(t("screen.review.0d434e303c42")) { finish() };setContentView(ScrollView(this).apply { addView(root) })
        SettingsGuide.install(this, SettingsGuideTopics.drafts)
    }
    private fun edit(original:JSONObject) {
        val row=JSONObject(original.toString());val form=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8) }
        val fields=linkedMapOf("missing" to t("draft.field.missing"), "nearest" to t("screen.review.13b00d1a8e5b"), "parent" to t("screen.review.7a66eb43404b"))
        val edits=fields.mapValues { (key,label)->EditText(this).apply { hint=label;setText(row.optString(key));form.addView(this) } }
        val contentEdits=linkedMapOf<Pair<String,String>,EditText>()
        for(language in DraftContent.languages(row)) {
            form.addView(TextView(this).apply { text=com.rehab2.settings.L10n.languageName(language,com.rehab2.settings.L10n.ui(this@DevelopmentReviewActivity));textSize=20f;setPadding(0,20,0,6) })
            for(field in DraftContent.fields) {
                val input=EditText(this).apply { hint=t("draft.field.$field");setText(DraftContent.value(row,language,field));form.addView(this) }
                contentEdits[language to field]=input
            }
        }
        form.addView(TextView(this).apply { text=t("screen.review.bd1d52ce2fd4", "p0" to (row.optString("question")).toString(), "p1" to (row.optString("session")).toString(), "p2" to (row.optLong("elapsedMs")).toString()) })
        DevelopmentDrafts.image(this,owner,row.getString("id"))?.let { file->form.addView(ImageView(this).apply { setImageURI(android.net.Uri.fromFile(file));adjustViewBounds=true;maxHeight=240 }) }
        lateinit var dialog:AlertDialog
        fun save(approve:Boolean=false):JSONObject{
            edits.forEach { (key,input)->row.put(key,input.text.toString().trim()) }
            contentEdits.forEach { (identity,input)->DraftContent.set(row,identity.first,identity.second,input.text.toString().trim()) }
            return DevelopmentDrafts.saveReviewed(this,owner,original,row,approve)
        }
        form.addView(Button(this).apply { text=t("screen.review.a1b95cc15ea5");setOnClickListener { runCatching { selected=save();dialog.dismiss();render();picker.launch("image/*") }.onFailure { toast(userError(it)) } } })
        form.addView(Button(this).apply { text=t("screen.review.a0fef8cedafb");setOnClickListener { runCatching { row.put("state","rejected");save();dialog.dismiss();render();toast(t("screen.review.b3882e950e81")) }.onFailure { toast(userError(it)) } } })
        dialog=AlertDialog.Builder(this).setTitle(t("screen.review.a6dc3ee548f9")).setView(ScrollView(this).apply { addView(form) })
            .setPositiveButton(t("screen.review.254e7b677684"),null).setNeutralButton(t("screen.review.72045a5bbfe4"),null).setNegativeButton(t("screen.review.0d434e303c42"),null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                runCatching { save(true) }.onSuccess { dialog.dismiss();render();toast(t("screen.review.ca8deff4b044")) }.onFailure { toast(userError(it)) }
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                runCatching { if(row.optString("state")=="approved")row.put("state","pending");save() }.onSuccess { dialog.dismiss();render() }.onFailure { toast(userError(it)) }
            }
        };dialog.show()
    }
    private fun toast(value:String)=Toast.makeText(this,value,Toast.LENGTH_LONG).show()
    override fun onSaveInstanceState(out:Bundle){out.putString("owner",owner);super.onSaveInstanceState(out)}
}
