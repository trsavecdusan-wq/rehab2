package com.rehab2.calls

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.MotionEvent
import android.widget.*
import com.rehab2.aac.*
import com.rehab2.rehabilitation.LearningRepository
import com.rehab2.settings.L10n
import com.rehab2.settings.SettingsStore
import java.util.concurrent.ExecutorService
import java.io.ByteArrayOutputStream

/** UI thread only. No command from the peer can select a photo or speak an AAC reply. */
internal class CallActivities(
    private val a:Activity,private val call:CallNetwork.Active,private val io:ExecutorService,
    private val js:(String)->Unit,private val reply:(AacItem,String)->Unit,private val asked:()->Unit
) {
    private companion object{const val HEARD_LATE=8000L}
    @Volatile private var closed=false
    private var enabled=false
    private var expanded=false
    private var permission:com.rehab2.patient.UsageStore.Permission?=null
    private val opened=System.currentTimeMillis()
    private val player=com.rehab2.rehabilitation.ChoiceOrigin.ticket(call.patient)
    private var instruction=""
    private fun photoAllowed()=runCatching{LearningRepository(a).use{repo->
        val s=SettingsStore(a,repo.db).read(call.patient).values
        s.optBoolean("gamesEnabled")&&s.optBoolean("puzzlePhotosEnabled")
    }}.getOrDefault(false)
    fun mayAdapt()=!closed && call.role=="patient" && CallNetwork.active?.id==call.id &&
        player!=null && com.rehab2.rehabilitation.ChoiceOrigin.accepts(call.patient,player)
    fun practice(raw:String){
        val p=permission?:return
        if(!valid()||!enabled||!p.enabled||raw.length>512)return
        val lang=instruction
        io.execute{runCatching{LearningRepository(a).use{
            if(CallContactStore.patient(a)==call.patient)
                com.rehab2.rehabilitation.PersonalGuide(it.db,call.patient).practice(raw,lang,true,p,opened,player)
                    ?.let{ref->CallMissed.timeline(a,call,"PRACTICE",ref)}
        }}}
    }
    private var tts:TextToSpeech?=null
    private var voice=0L
    private var priorAllowed:(()->Boolean)?=null
    private var previousOffer:CallQuestionIds.Offer?=null
    private var answers:LinearLayout?=null
    private var attribution:TextView?=null
    private val loader=AacIconLoader()
    private var revision=0L
    private var dialog:android.app.AlertDialog?=null
    private fun valid()=!closed&&!a.isFinishing&&call.role=="patient"&&
        CallNetwork.active?.id==call.id&&CallContactStore.patient(a)==call.patient
    private fun text(key:String)=L10n.uiText(a,"web.play."+key)
    private fun header()=a.findViewById<LinearLayout>(com.rehab2.R.id.callPreviewHeader)
    private fun dp(value:Int)=(value*a.resources.displayMetrics.density).toInt()
    fun init(){
        if(!valid())return
        io.execute {
            runCatching { LearningRepository(a).use {
                val s=SettingsStore(a,it.db).read(call.patient).values
                val games=s.optBoolean("gamesEnabled")
                val lesson=s.optBoolean("enabled")&&s.optJSONArray("allowed")?.let{ids->
                    (0 until ids.length()).any{i->ids.optString(i)=="objects"}
                }==true
                val photos=games&&s.optBoolean("puzzlePhotosEnabled")
                val lang=s.optString("instructionLanguage").takeIf{l->l in L10n.supported()}?:L10n.ui(a)
                val guide=com.rehab2.rehabilitation.PersonalGuide(it.db,call.patient)
                val p=guide.permission()
                val levels=if(s.optBoolean("manual")||s.optInt("maximum",2)<3)"{}" else guide.levels(lang,true).toString()
                a.runOnUiThread { if(valid()&&(games||lesson)){
                    val currentLevels=if(player!=null && com.rehab2.rehabilitation.ChoiceOrigin.accepts(call.patient,player))levels else "{}"
                    permission=p;instruction=lang;enabled=true;js("RehabPlay.allow($games,$lesson,$photos,$currentLevels)")
                }}
            }}
        }
    }
    fun area(on:Boolean){
        if(!valid()||!enabled)return
        expanded=on
        layout()
    }
    private fun layout(){
        val h=header()?:return
        answers?.visibility=if(expanded)View.GONE else View.VISIBLE
        attribution?.visibility=if(expanded)View.GONE else View.VISIBLE
        val height=a.resources.displayMetrics.heightPixels
        h.layoutParams=h.layoutParams.apply{
            this.height=if(expanded)(height*.82).toInt() else (height*.32).toInt()+if(answers==null)0 else dp(116)
        }
    }
    fun silence(){
        tts?.stop();tts?.shutdown();tts=null
        if(voice!=0L)js("RehabPlay.voiceDone($voice)")
        voice=0
    }
    fun invite(kind:String,token:Long){
        if(!valid()||!enabled||token<=0||(!kind.matches(Regex("item([0-9]|1[0-9]|2[0-3])"))&&kind !in setOf("durak","easy","objects","shapes","sorting","routine","puzzle","memory","lesson"))){
            js("RehabPlay.voiceDone($token)");return
        }
        silence();voice=token
        val lang=instruction.takeIf{it in L10n.supported()}?:L10n.ui(a)
        val message=if(kind.startsWith("item"))textForLesson(kind,lang) else listOf("invite",kind,"explain").joinToString(". "){L10n.text("web.play."+it,lang)}
        fun done(){a.runOnUiThread{if(voice==token)silence()}}
        header()?.postDelayed({done()},12000L)
        runCatching {
            tts=TextToSpeech(a){status->a.runOnUiThread{
                if(voice!=token)return@runOnUiThread
                val engine=tts
                val v=engine?.voices?.firstOrNull{!it.isNetworkConnectionRequired&&it.locale.language==lang}
                if(status!=TextToSpeech.SUCCESS||!valid()||engine==null||v==null){done();return@runOnUiThread}
                engine.voice=v
                engine.setOnUtteranceProgressListener(object:android.speech.tts.UtteranceProgressListener(){
                    override fun onStart(id:String?){}
                    override fun onDone(id:String?){done()}
                    override fun onError(id:String?){done()}
                })
                if(engine.speak(message,TextToSpeech.QUEUE_FLUSH,null,"game")!=TextToSpeech.SUCCESS)done()
            }}
        }.onFailure{done()}
    }
    private fun textForLesson(kind:String,lang:String)=L10n.text("web.play."+kind,lang)
    fun photos(id:Int){
        if(!valid()||!enabled||!expanded||dialog!=null)return
        io.execute {
            val choices=runCatching{LearningRepository(a).use{repo->
                check(photoAllowed())
                repo.photos(call.patient).mapNotNull{row->
                    val label=row.value.optJSONObject("words")?.optString(L10n.ui(a)).orEmpty().ifBlank{row.value.optString(L10n.ui(a))}
                    repo.file(call.patient,row.value.optString("file"))?.takeIf{label.isNotBlank()&&it.isFile}?.let{label to it}
                }
            }}.getOrDefault(emptyList())
            a.runOnUiThread {
                if(!valid()||!expanded||dialog!=null)return@runOnUiThread
                if(choices.isEmpty()){Toast.makeText(a,text("noPhotos"),Toast.LENGTH_LONG).show();return@runOnUiThread}
                dialog=android.app.AlertDialog.Builder(a).setTitle(text("choose"))
                    .setItems(choices.map{it.first}.toTypedArray()){_,index->
                        io.execute{
                            val bytes=runCatching{
                                val path=choices[index].second.path
                                val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                                BitmapFactory.decodeFile(path,opts)
                                while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize>512)opts.inSampleSize*=2
                                opts.inJustDecodeBounds=false
                                val src=requireNotNull(BitmapFactory.decodeFile(path,opts))
                                val scale=240.0/maxOf(src.width,src.height)
                                val small=Bitmap.createScaledBitmap(src,maxOf(1,(src.width*scale).toInt()),maxOf(1,(src.height*scale).toInt()),true)
                                val out=ByteArrayOutputStream()
                                for(q in listOf(80,60,40,25)){out.reset();check(small.compress(Bitmap.CompressFormat.JPEG,q,out));if(out.size()<=14000)break}
                                check(out.size()<=14000);out.toByteArray()
                            }.getOrNull()
                            a.runOnUiThread preview@{
                                if(!valid()||!expanded||dialog!=null)return@preview
                                if(bytes==null){Toast.makeText(a,text("noPhotos"),Toast.LENGTH_LONG).show();return@preview}
                                dialog=android.app.AlertDialog.Builder(a).setTitle(text("share"))
                                    .setView(ImageView(a).apply{setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.size))})
                                    .setPositiveButton(text("send")){_,_->
                                        if(valid()&&expanded)io.execute{
                                            if(photoAllowed())a.runOnUiThread{
                                                if(valid()&&expanded)js("RehabPlay.setPhoto($id,'"+android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP)+"')")
                                            }
                                        }
                                    }.setNegativeButton(text("no"),null).setOnDismissListener{dialog=null}.show()
                            }
                        }
                    }.setOnDismissListener{dialog=null}.show()
            }
        }
    }
    @Volatile private var replyEpoch=0L
    private var completion:((String)->Unit)?=null
    fun answerOutcome(kind:String){
        val delivery=completion
        completion=null
        if(valid() && kind=="completed" && CallTranscription.enabled(a))delivery?.invoke(kind)
    }
    // Keep the original poll epoch and both participants' permission through
    // image loading, selection, and the final preference transaction.
    fun question(raw:String,allowed:()->Boolean){
        if(!valid())return
        val submitted=android.os.SystemClock.elapsedRealtime()
        if(raw.isBlank()||!allowed()){replyEpoch++;completion=null;clearAnswers();return}
        val prior=previousOffer?.takeIf{answers?.isShown==true && !expanded && priorAllowed?.invoke()==true}
        // Invalidate the previous row synchronously, before reading any
        // new catalog data. An old callback cannot cancel the pending offer.
        clearAnswers()
        val token=revision
        val actor=com.rehab2.rehabilitation.ChoiceOrigin.ticket(call.patient)
        io.execute {
            if(!allowed())return@execute
            val lang=if(raw.any{it in 'А'..'я'||it in "ієґїІЄҐЇ"})"uk" else "sl"
            val monitor=com.rehab2.aac.ai.AacObservation
            val stamp=runCatching{monitor.snapshot(a,call.patient)}.getOrNull()
            var memory:com.rehab2.aac.AnswerMemory?=null
            var offer:CallQuestionIds.Offer?=null
            val items=runCatching{
                val catalog=LiveSuggestions.answerCatalogue(a)
                val decision=CallQuestionIds.contextual(raw,catalog.keys,emptyMap(),prior,submitted)?:return@runCatching emptyList<AacItem>()
                val ids=CallQuestionIds.options(decision,catalog.keys)
                offer=CallQuestionIds.offer(ids,lang,submitted)
                // Speech reaches the tablet as a finished segment, so her reply may already be visible.
                if(!allowed())return@execute
                ReactionLog.question(a,call.patient,submitted-HEARD_LATE)
                a.runOnUiThread{if(valid())asked()}
                if(decision.reason=="open_choices"){
                    if(!allowed())return@execute
                    memory=com.rehab2.aac.AnswerMemory.offer(a,call.patient,lang,ids,actor,"call"){allowed()}
                }
                (memory?.ids?:ids).mapNotNull{catalog[it]}.filter{item->AacPatientImages.resolve(a,item)?.isFile==true}
            }.getOrDefault(emptyList())
            a.runOnUiThread{
                if(!valid()||revision!=token||!allowed())return@runOnUiThread
                if(items.isEmpty()||memory?.active()==false)return@runOnUiThread
                previousOffer=offer?.takeIf{items.size==3}
                priorAllowed=allowed
                val row=LinearLayout(a).apply{isMotionEventSplittingEnabled=false};answers=row
                val shown=android.os.SystemClock.elapsedRealtime()
                fun currentRow()=revision==token && row===answers && allowed() && QuestionChoiceState.currentAt(shown,android.os.SystemClock.elapsedRealtime())
                val expiry=object:Runnable {
                    override fun run(){
                        if(row!==answers)return
                        if(!currentRow() || memory?.active()==false || !valid() || !CallTranscription.enabled(a))
                            clearAnswers()
                        else {
                            mark(row)
                            row.postDelayed(this,250L)
                        }
                    }
                }
                row.postDelayed(expiry,250L)
                attribution=TextView(a).apply{
                    gravity=android.view.Gravity.CENTER
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setTextColor(android.graphics.Color.WHITE)
                    textSize=16f
                    val role=if(memory==null)"unknown" else com.rehab2.rehabilitation.ChoiceOrigin.current(call.patient)
                    text=L10n.uiText(a,"origin."+role)
                    header()?.addView(this,LinearLayout.LayoutParams(-1,dp(28)))
                }
                header()?.addView(row,LinearLayout.LayoutParams(-1,dp(88)))
                layout()
                var start=0
                val more=Button(a).apply{text="↻";contentDescription=L10n.uiText(a,"content.answer.more")}
                var firstPage=true
                fun renderOptions(){
                row.removeAllViews()
                val page=items.drop(start).take(3)
                val attempt=if(firstPage && stamp!=null && monitor.stillEnabled(call.patient,stamp))
                    SuggestionTiming.begin(stamp,lang,0,0,"call") else null
                firstPage=false
                val loaded=mutableSetOf<ImageButton>()
                fun presented(committed:Boolean){
                    if(attempt==null || stamp==null || !valid() || !currentRow() || expanded ||
                        !monitor.stillEnabled(call.patient,stamp) || memory?.active()==false ||
                        !row.isShown || !row.hasWindowFocus() || loaded.size!=page.size ||
                        loaded.any{it.parent!==row || !it.isShown || it.width<=0 || it.height<=0})return
                    SuggestionTiming.finish(attempt,android.os.SystemClock.elapsedRealtime()-submitted,committed)
                }
                page.forEach{item->
                    val b=ImageButton(a).apply{
                        scaleType=ImageView.ScaleType.FIT_CENTER
                        contentDescription=AacLocalizedTextResolver.resolveLabel(item,L10n.ui(a))
                        tag=item.id
                        isEnabled=false
                        val press=AacTilePress()
                        setOnTouchListener { v,event->
                            val action=event.actionMasked
                            val inside=event.x>=0f && event.y>=0f && event.x<v.width && event.y<v.height
                            val live=currentRow() && v.isEnabled && v.isShown && v.parent===row &&
                                !expanded && memory?.active()!=false &&
                                (action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_MOVE || action==MotionEvent.ACTION_UP)
                            val tapped=press.answer(v,event.getPointerId(0),event.pointerCount,event.rawX,event.rawY,
                                inside,live,action==MotionEvent.ACTION_DOWN,action==MotionEvent.ACTION_UP)
                            if(!live || !inside || event.pointerCount!=1 || action==MotionEvent.ACTION_UP)v.isPressed=false
                            else if(action==MotionEvent.ACTION_DOWN)v.isPressed=true
                            if(tapped)v.performClick()
                            true
                        }
                        setOnClickListener {
                            if(!isEnabled || !isShown)return@setOnClickListener
                            if(!currentRow()||memory?.active()==false){if(row===answers)clearAnswers();return@setOnClickListener}
                            if(valid()&&row===answers&&parent===row&&!expanded&&CallTranscription.enabled(a)){
                                val epoch=replyEpoch
                                completion=null
                                clearAnswers()
                                // reply interrupts the previous utterance synchronously. Install
                                // the new receipt only after any cancellation callback has returned.
                                reply(item,CallNetwork.active?.language?:call.language)
                                memory?.let{learning->learning.pending(item.id)?.let{receipt->
                                    completion={kind->io.execute{
                                        learning.delivered(receipt,kind){replyEpoch==epoch && allowed()}
                                    }}
                                }}
                            }
                        }
                    }
                    row.addView(b,LinearLayout.LayoutParams(0,-1,1f))
                    loader.load({AacPatientImages.resolve(a,item)}) { bitmap->
                        if(valid()&&currentRow()&&b.parent===row&&memory?.active()!=false&&bitmap!=null){
                            b.setImageBitmap(bitmap)
                            b.isEnabled=true
                            if(attempt!=null && loaded.add(b) && loaded.size==page.size && row.isShown){
                                val tree=row.viewTreeObserver
                                if(android.os.Build.VERSION.SDK_INT>=29 && row.isHardwareAccelerated && tree.isAlive){
                                    tree.registerFrameCommitCallback { presented(true) }
                                    row.invalidate()
                                }else row.postOnAnimation{presented(false)}
                            }
                        }
                    }
                }
                if(items.size>3)row.addView(more,LinearLayout.LayoutParams(dp(58),-1))
                row.addView(Button(a).apply{text="×";contentDescription=L10n.uiText(a,"content.answer.dismiss");setOnClickListener{if(currentRow())clearAnswers()}},LinearLayout.LayoutParams(dp(58),-1))
                }
                more.setOnClickListener {
                    if(!currentRow()||memory?.active()==false){if(row===answers)clearAnswers();return@setOnClickListener}
                    if(valid()&&row===answers&&!expanded&&CallTranscription.enabled(a)){
                        start=if(start+3<items.size)start+3 else 0
                        renderOptions()
                    }
                }
                renderOptions()
            }
        }
    }
    /** Her own confirmed movement only frames a picture. She still chooses it herself. */
    private fun mark(row:LinearLayout){
        val hint=ReactionLog.hint(call.patient)
        for(i in 0 until row.childCount)(row.getChildAt(i) as? ImageButton)?.let{b->
            val on=hint!=null && b.tag==hint
            if(b.isSelected!=on){b.isSelected=on;b.setBackgroundColor(android.graphics.Color.rgb(if(on)46 else 214,if(on)160 else 215,if(on)67 else 215))}
        }
    }
    private fun clearAnswers(){
        previousOffer=null
        priorAllowed=null
        revision++
        attribution?.let{header()?.removeView(it);attribution=null}
        answers?.let{header()?.removeView(it);answers=null;layout()}
    }
    fun close(){replyEpoch++;completion=null;com.rehab2.rehabilitation.ChoiceOrigin.forget();closed=true;silence();dialog?.dismiss();clearAnswers();loader.close()}
}
