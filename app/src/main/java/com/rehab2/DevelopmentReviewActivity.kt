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
    private fun aiAllowed()=LiveCaptureSettings.load(this).let{it.sendAi && it.discover}
    /** A remark or a press of the button is an explicit request; the owner check stays. */
    private fun assist(){
        val patient=owner
        DraftAssistant.run(this,patient,{patient==AacPatientImages.store(applicationContext).currentPatientId() && LiveCaptureSettings.load(applicationContext).sendAi}){
            if(!isFinishing && !isDestroyed && dialogs==0)render()
        }
    }
    private var dialogs=0
    private var extra=false
    override fun onResume(){super.onResume();if(aiAllowed())assist()}

    private fun card(root:LinearLayout)=LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL;setPadding(20,20,20,20);setBackgroundColor(0xFFF2F5F7.toInt())
        root.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=24})
    }
    private fun line(parent:LinearLayout,value:String,size:Float){parent.addView(TextView(this).apply{text=value;textSize=size;setTextColor(0xFF16242C.toInt());setPadding(0,4,0,4)})}
    private fun answers(parent:LinearLayout,vararg items:Triple<String,Int,()->Unit>){
        val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        for((label,color,action) in items)row.addView(Button(this).apply{
            text=label;minHeight=96;setTextColor(android.graphics.Color.WHITE);setBackgroundColor(color);setOnClickListener{action()}
        },LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(6,12,6,0)})
        parent.addView(row)
    }
    private fun render() {
        if(owner!=AacPatientImages.store(this).currentPatientId()){finish();return}
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16) }
        fun button(label:String,action:()->Unit){root.addView(Button(this).apply { text=label;minHeight=72;setOnClickListener { action() } })}
        val rows=runCatching { DevelopmentDrafts.rows(this,owner) }.getOrElse { toast(t("screen.review.bff4cb7fc224"));emptyList() }
        val open=rows.reversed().filter{it.optString("state")=="pending"}.associateWith{DraftAssistant.stage(this,owner,it)}
        val ready=open.filterValues{it==DraftAssistant.Stage.READY}.keys
        val rules=reactions()
        val count=ready.size+rules.size
        root.addView(TextView(this).apply{text=if(count==0)t("screen.review.none") else t("screen.review.count","count" to count.toString());textSize=26f;setPadding(0,8,0,20)})
        val learned=runCatching{com.rehab2.rehabilitation.LearningRepository(this).use{ReactionStore(it.db,owner).state()}}.getOrNull()
        if(learned!=null)ScheduledReports.learning(learned,System.currentTimeMillis()-604800000L,Long.MAX_VALUE,com.rehab2.settings.L10n.ui(this)).trim()
            .takeIf{it.isNotEmpty()}?.let{line(card(root),t("screen.review.week")+"\n"+it,16f)}
        for(rule in rules)reaction(root,rule)
        for(row in ready)proposal(root,row)
        val waiting=open.filterValues{it==DraftAssistant.Stage.WORKING || it==DraftAssistant.Stage.WAITING}
        for((row,stage) in waiting) {
            val name=row.optString("missing").ifBlank{row.optString("question")}.take(80)
            root.addView(Button(this).apply{isAllCaps=false;text=t(if(stage==DraftAssistant.Stage.WORKING)"screen.review.working" else "screen.review.waiting","text" to name);setOnClickListener{edit(row)}})
        }
        if(waiting.isNotEmpty() && waiting.values.none{it==DraftAssistant.Stage.WORKING})button(t("screen.review.prepare")){
            if(LiveCaptureSettings.load(this).sendAi){assist();render()} else toast(t("screen.review.needAi"))
        }
        button(t("screen.review.more")){extra=!extra;render()}
        if(extra)more(root,rows)
        button(t("screen.review.0d434e303c42")) { finish() };setContentView(ScrollView(this).apply { addView(root) })
        SettingsGuide.install(this, SettingsGuideTopics.drafts)
    }
    private fun reactions():List<ReactionRules.Rule> = runCatching{
        com.rehab2.rehabilitation.LearningRepository(this).use{ReactionStore(it.db,owner).state()?.let(ReactionRules::suggestions)}
    }.getOrNull().orEmpty()
    private fun reaction(root:LinearLayout,rule:ReactionRules.Rule) {
        val language=com.rehab2.settings.L10n.ui(this)
        val item=runCatching{LiveSuggestions.answerCatalogue(this)[rule.answer]}.getOrNull()?:return
        val box=card(root)
        AacPatientImages.resolve(this,item)?.let{file->picture(box,file)}
        line(box,t("screen.review.reaction","movement" to t("screen.review.movement."+rule.movement),
            "answer" to AacLocalizedTextResolver.resolveLabel(item,language),"hits" to rule.hits.toString(),"total" to rule.total.toString()),18f)
        fun decide(approve:Boolean){
            val patient=owner
            runCatching{com.rehab2.rehabilitation.LearningRepository(this).use{
                ReactionStore(it.db,patient).change({patient==AacPatientImages.store(this).currentPatientId()}){s->
                    // Evidence may have changed while the card was open.
                    check(rule.movement in ReactionRules.suggestions(s).map{r->r.movement} && ReactionRules.rule(s,rule.movement)?.answer==rule.answer)
                    ReactionRules.decide(s,rule,approve)
                }
            }}.onFailure{toast(userError(it))}
            render()
        }
        answers(box,Triple(t("screen.review.approve"),0xFF1F7A3A.toInt()){decide(true)},Triple(t("screen.review.reject"),0xFF9B2626.toInt()){decide(false)})
    }
    private fun picture(box:LinearLayout,file:java.io.File){
        val size=(260*resources.displayMetrics.density).toInt()
        val bounds=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
        android.graphics.BitmapFactory.decodeFile(file.path,bounds)
        var sample=1;while(maxOf(bounds.outWidth,bounds.outHeight)/(sample*2)>=size)sample*=2
        val bitmap=android.graphics.BitmapFactory.decodeFile(file.path,android.graphics.BitmapFactory.Options().apply{inSampleSize=sample})?:return
        box.addView(ImageView(this).apply{setImageBitmap(bitmap);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(-1,size))
    }
    /** One card holds everything the caregiver must judge. Nothing appears for the patient before ✓. */
    private fun proposal(root:LinearLayout,row:JSONObject) {
        val language=com.rehab2.settings.L10n.ui(this)
        val box=card(root)
        DevelopmentDrafts.image(this,owner,row.getString("id"))?.let{picture(box,it)}
        line(box,DraftContent.values(row,"label").values.joinToString("  ·  "),26f)
        line(box,t("screen.review.says","text" to DraftContent.values(row,"speech").values.joinToString("  ·  ")),18f)
        val parent=row.optString("parent").takeIf{it.isNotBlank()}?.let{id->LiveSuggestions.catalog(this).firstOrNull{it.id==id}}
        line(box,t("screen.review.place","text" to (parent?.let{AacLocalizedTextResolver.resolveLabel(it,language)}?:t("screen.review.placeNew"))),16f)
        if(row.optString("question").isNotBlank())line(box,t("screen.review.heard","text" to row.optString("question").take(300)),14f)
        answers(box,
            Triple(t("screen.review.approve"),0xFF1F7A3A.toInt()){
                runCatching{DevelopmentDrafts.saveReviewed(this,owner,row,JSONObject(row.toString()),true)}
                    .onSuccess{toast(t("screen.review.ca8deff4b044"))}.onFailure{toast(userError(it))}
                render()
            },
            Triple(t("screen.review.remark"),0xFF285A8C.toInt()){remark(row)},
            Triple(t("screen.review.reject"),0xFF9B2626.toInt()){
                runCatching{DevelopmentDrafts.saveReviewed(this,owner,row,JSONObject(row.toString()).put("state","rejected"),false)}.onFailure{toast(userError(it))}
                render()
            })
        box.addView(Button(this).apply{text=t("screen.review.manual");setOnClickListener{edit(row)}})
    }
    private fun remark(row:JSONObject) {
        if(!LiveCaptureSettings.load(this).sendAi){toast(t("screen.review.needAi"));return}
        val input=EditText(this).apply{hint=t("screen.review.remarkHint");minLines=2;filters=arrayOf(android.text.InputFilter.LengthFilter(1000))}
        dialogs++
        AlertDialog.Builder(this).setTitle(t("screen.review.remark")).setView(input)
            .setPositiveButton(t("screen.review.remarkSend")){_,_->
                if(input.text.isNotBlank())runCatching{DevelopmentDrafts.remark(this,owner,row,input.text.toString());assist()}.onFailure{toast(userError(it))}
            }.setNegativeButton(t("screen.review.0d434e303c42"),null)
            .setOnDismissListener{dialogs--;if(!isFinishing && !isDestroyed)render()}.show()
    }
    private fun more(root:LinearLayout,rows:List<JSONObject>) {
        fun button(label:String,action:()->Unit){root.addView(Button(this).apply { text=label;minHeight=72;setOnClickListener { action() } })}
        root.addView(TextView(this).apply { text=t("screen.review.90aced788c12");textSize=16f })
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
                    if(LiveCaptureSettings.load(this).sendAi)assist()
                    render()
                }.onFailure { toast(t("screen.review.75f2cadf1979")) }
            }.setNegativeButton(t("screen.review.0d434e303c42"),null).show()
        }
        root.addView(TextView(this).apply{text=t("screen.review.done");textSize=20f;setPadding(0,20,0,6)})
        for(row in rows.reversed().filter{it.optString("state")!="pending" || it.optBoolean("aiNothing")}) {
            val state=row.optString("state").takeIf{it in setOf("pending","approved","rejected")}?:"unknown"
            val original=DraftContent.values(row,"label")[com.rehab2.settings.L10n.ui(this)].orEmpty().ifBlank{row.optString("question")}.take(100)
            button("${t("screen.draft.state.$state")} • $original") { edit(row) }
        }
        button(t("screen.review.a634d0191603")) {
            AlertDialog.Builder(this).setMessage(t("screen.review.3ee717170b08")).setPositiveButton(t("screen.review.7f7f140330d9")) { _,_->
                runCatching { DevelopmentDrafts.restore(this,owner);render() }.onFailure { toast(t("screen.review.06c5bb01610f")) }
            }.setNegativeButton(t("screen.review.0d434e303c42"),null).show()
        }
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
        dialogs++
        dialog.setOnDismissListener{dialogs--}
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
