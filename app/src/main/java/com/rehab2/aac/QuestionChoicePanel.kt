package com.rehab2.aac

import android.app.Activity
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Future

/** Fixed sibling of the existing grid. Never overlays/reorders patient tiles; no text-only answers. */
class QuestionChoicePanel(private val activity:Activity, private val grid:View,
    private val select:(AacItem,String)->Unit) {
    private fun t(key:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(activity,key,*args)
    private val handler=Handler(Looper.getMainLooper())
    private val loader=AacIconLoader()
    private val requests=ArrayList<Future<*>>()
    private val panel=LinearLayout(activity)
    private val status=TextView(activity)
    private val more=android.widget.Button(activity)
    private val cards=ArrayList<LinearLayout>()
    private val images=ArrayList<ImageView>()
    private val labels=ArrayList<TextView>()
    private var rendered=-1L
    private var language=""
    private var running=false
    private fun dp(value:Int)=(value*activity.resources.displayMetrics.density).toInt()
    init {
        val parent=grid.parent as LinearLayout
        val index=parent.indexOfChild(grid)
        val original=grid.layoutParams
        val wide=activity.resources.configuration.screenWidthDp>=720
        val wrapper=LinearLayout(activity).apply { orientation=if(wide)LinearLayout.HORIZONTAL else LinearLayout.VERTICAL }
        parent.removeView(grid);parent.addView(wrapper,index,original)
        wrapper.addView(grid,LinearLayout.LayoutParams(if(wide)0 else -1,if(wide)-1 else 0,1f))
        panel.orientation=LinearLayout.VERTICAL
        panel.setBackgroundColor(Color.rgb(20,43,56));panel.setPadding(dp(6),dp(4),dp(6),dp(4))
        wrapper.addView(panel,LinearLayout.LayoutParams(if(wide)dp(248) else -1,if(wide)-1 else dp(144)).apply { if(wide)marginStart=dp(8) else topMargin=dp(8) })
        status.setTextColor(Color.WHITE);status.textSize=13f;status.gravity=Gravity.CENTER;status.maxLines=3
        val commands=LinearLayout(activity).apply { orientation=LinearLayout.HORIZONTAL }
        status.setOnClickListener { LiveTestSession.stop() }
        status.setBackgroundColor(Color.rgb(146,34,40))
        commands.addView(status,LinearLayout.LayoutParams(0,-1,1f))
        more.text="↻"
        more.contentDescription=t("content.answer.more")
        more.setOnClickListener { if(LiveQuestionChoices.state.more(rendered))refreshSoon() }
        commands.addView(more,LinearLayout.LayoutParams(dp(54),-1))
        commands.addView(android.widget.Button(activity).apply{
            text="×";contentDescription=t("content.answer.dismiss")
            setOnClickListener { LiveQuestionChoices.clear("dismissed") }
        },LinearLayout.LayoutParams(dp(54),-1))
        panel.addView(commands,LinearLayout.LayoutParams(-1,dp(52)))
        val choices=LinearLayout(activity).apply { isMotionEventSplittingEnabled=false;orientation=if(wide)LinearLayout.VERTICAL else LinearLayout.HORIZONTAL }
        panel.addView(choices,LinearLayout.LayoutParams(-1,0,1f))
        repeat(3) {
            val card=LinearLayout(activity).apply {
                orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setBackgroundColor(Color.rgb(237,241,245))
                setPadding(dp(4),dp(4),dp(4),dp(4));visibility=View.INVISIBLE
            }
            val image=ImageView(activity).apply { scaleType=ImageView.ScaleType.FIT_CENTER;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO }
            val label=TextView(activity).apply { gravity=Gravity.CENTER;setTextColor(Color.BLACK);textSize=16f;maxLines=1 }
            card.addView(image,LinearLayout.LayoutParams(-1,0,1f));card.addView(label,LinearLayout.LayoutParams(-1,dp(22)))
            choices.addView(card,LinearLayout.LayoutParams(if(wide)-1 else 0,if(wide)0 else -1,1f).apply { setMargins(dp(2),dp(2),dp(2),dp(2)) })
            cards+=card;images+=image;labels+=label
        }
        panel.visibility=View.GONE
    }
    private val refresh=object:Runnable { override fun run() {
        if(!running)return
        val active=LiveCapture.questionsEnabled() && grid.visibility==View.VISIBLE && LiveCaptureSettings.load(activity).showAnswers
        panel.visibility=if(active)View.VISIBLE else View.GONE
        if(!active){handler.postDelayed(this,450);return}
        status.text=(if(LiveQuestionChoices.isCheck(LiveQuestionChoices.state.current))"👉 " else "")+t(if(LiveCapture.status.failed)"content.answer.stopFailed" else "content.answer.stop")+
            " · "+t("origin."+com.rehab2.rehabilitation.ChoiceOrigin.current(LiveQuestionChoices.state.patient))
        LiveQuestionChoices.state.tick()
        val batch=LiveQuestionChoices.state.current
        val selectedLanguage=AacLanguageResolver.displayLanguage(activity)
        if(batch!=null && (!LiveQuestionChoices.validSource(batch) || batch.patient!=AacPatientImages.store(activity).currentPatientId()))LiveQuestionChoices.clear("patient_changed")
        if(selectedLanguage!=language && rendered!=-1L)LiveQuestionChoices.clear("display_language_changed")
        val current=LiveQuestionChoices.state.current
        if((current?.serial ?: -1L)!=rendered)render(current,selectedLanguage)
        // Her own confirmed movement only frames a picture. She still chooses it herself.
        val hint=current?.let{ReactionLog.hint(it.patient)}
        cards.indices.forEach{i->
            val on=hint!=null && current.ids.getOrNull(i)==hint
            if(cards[i].isSelected!=on){cards[i].isSelected=on;cards[i].setBackgroundColor(if(on)Color.rgb(46,160,67) else Color.rgb(237,241,245))}
        }
        handler.postDelayed(this,250)
    } }
    private fun render(batch:QuestionChoiceState.Batch?,lang:String) {
        if(rendered>0 && rendered!=batch?.serial)LiveTestSession.record("question_display_closed","question=$rendered")
        requests.forEach { it.cancel(true) };requests.clear()
        rendered=batch?.serial ?: -1L;language=lang
        cards.indices.forEach { i -> cards[i].visibility=View.INVISIBLE;cards[i].setOnTouchListener(null);images[i].setImageDrawable(null) }
        more.visibility=if((batch?.options?.size?:0)>3)View.VISIBLE else View.GONE
        if(batch==null)return
        var displayRecorded=false
        var ready=0
        val observation=LiveQuestionChoices.observation(batch)
        val attempt=if(batch.offset==0 && observation!=null &&
            com.rehab2.aac.ai.AacObservation.stillEnabled(batch.patient,observation) &&
            LiveQuestionChoices.firstFrame(batch))
            SuggestionTiming.begin(observation,batch.language,batch.submittedAt-batch.endedAt,
                batch.readyAt-batch.receivedAt) else null
        batch.ids.forEachIndexed { index,id ->
            val item=LiveQuestionChoices.item(id) ?: return@forEachIndexed
            requests+=loader.load({AacPatientImages.resolve(activity,item)}) { bitmap ->
                if(!running || rendered!=batch.serial || !LiveQuestionChoices.validSource(batch) || LiveQuestionChoices.state.current?.serial!=batch.serial)return@load
                if(AacPatientImages.store(activity).currentPatientId()!=batch.patient)return@load
                if(bitmap==null){LiveTestSession.record("question_missing_image",id);return@load}
                images[index].setImageBitmap(bitmap)
                val label=if(id=="not_this")com.rehab2.settings.L10n.text("content.monitor.notThis",lang.takeIf { it in com.rehab2.settings.L10n.supported() } ?: com.rehab2.settings.L10n.ui(activity)) else AacLocalizedTextResolver.resolveLabel(item,lang)
                labels[index].text=label
                labels[index].visibility=if(AacIconPresentation.hidden(activity))View.GONE else View.VISIBLE
                cards[index].contentDescription=label
                cards[index].visibility=View.VISIBLE
                if(!displayRecorded){displayRecorded=true;LiveTestSession.record("question_displayed","question=${batch.serial}; ids=${batch.ids}; latencyMs=${SystemClock.elapsedRealtime()-batch.endedAt}")}
                LiveTestSession.record("question_image_ready","question=${batch.serial}; id=$id")
                if(++ready==batch.ids.size && attempt!=null && observation!=null && panel.isShown){
                    fun finish(committed:Boolean){
                        if(running && panel.isShown && rendered==batch.serial && LiveQuestionChoices.validSource(batch) &&
                            LiveQuestionChoices.state.current?.serial==batch.serial && LiveTestSession.active &&
                            LiveCapture.questionSessionValid(LiveTestSession.sessionId,batch.patient) &&
                            com.rehab2.aac.ai.AacObservation.stillEnabled(batch.patient,observation)){
                            val local=SystemClock.elapsedRealtime()-batch.submittedAt-(batch.readyAt-batch.receivedAt)
                            SuggestionTiming.finish(attempt,local,committed)
                        }
                    }
                    val tree=panel.viewTreeObserver
                    if(android.os.Build.VERSION.SDK_INT>=29 && panel.isHardwareAccelerated && tree.isAlive){
                        tree.registerFrameCommitCallback { finish(true) }
                        panel.invalidate()
                    }else panel.postOnAnimation{finish(false)}
                }
                val press=AacTilePress()
                cards[index].setOnTouchListener { view,event ->
                    val inside=event.x>=0f && event.x<view.width && event.y>=0f && event.y<view.height
                    val live=running && panel.isShown && rendered==batch.serial && LiveQuestionChoices.state.current?.serial==batch.serial
                    fun cancel(){
                        press.cancel()
                        view.isPressed=false
                        if(LiveQuestionChoices.state.current?.serial==batch.serial)LiveQuestionChoices.state.cancelTouch()
                    }
                    when(event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            if(live && inside && event.pointerCount==1 && LiveQuestionChoices.state.down(batch.serial,id)){
                                view.parent.requestDisallowInterceptTouchEvent(true)
                                press.begin(batch,event.getPointerId(0),event.rawX,event.rawY)
                                view.isPressed=true
                            }else cancel()
                        }
                        MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> cancel()
                        MotionEvent.ACTION_MOVE -> if(!live || !inside || event.pointerCount!=1)cancel()
                        MotionEvent.ACTION_UP -> {
                            view.isPressed=false
                            val owner=AacPatientImages.store(activity).currentPatientId()
                            val confirmed=press.finish(batch,event.getPointerId(0),event.rawX,event.rawY,inside,1,0f)
                            if(!live || confirmed!=AacTilePress.Action.SELECT || event.pointerCount!=1 || owner!=batch.patient ||
                                AacLanguageResolver.displayLanguage(activity)!=lang || !LiveQuestionChoices.validSource(batch) ||
                                !LiveCaptureSettings.load(activity).showAnswers || !LiveCapture.questionSessionValid(LiveTestSession.sessionId,owner)) {
                                cancel()
                            } else LiveQuestionChoices.state.choose(batch.serial,id)?.let {
                                if(LiveQuestionChoices.selected(it,id)){
                                    view.performClick()
                                    select(item,AacLanguageResolver.readSelectedLanguageCode(activity)) // Display and speech languages are independent.
                                }
                            }
                        }
                    }
                    true
                }
            }
        }
    }
    fun refreshSoon(){if(running){handler.removeCallbacks(refresh);handler.post(refresh)}}
    fun resume(){running=true;LiveQuestionChoices.observe(this,true);refreshSoon()}
    fun pause(){LiveQuestionChoices.observe(this,false);panel.visibility=View.GONE;running=false;handler.removeCallbacks(refresh);requests.forEach{it.cancel(true)};rendered=-2L;LiveQuestionChoices.state.cancelTouch()}
    fun close(){pause();loader.close()}
}
