package com.rehab2.aac

import com.rehab2.settings.L10n

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Executors

/** Patient/session-bound bridge from LiveCapture to BOTH existing communicator screens. */
object LiveQuestionChoices {
    val state = QuestionChoiceState { SystemClock.elapsedRealtime() }
    private val main=Handler(Looper.getMainLooper())
    private val observers=java.util.WeakHashMap<QuestionChoicePanel,Boolean>()
    fun observe(panel:QuestionChoicePanel,enabled:Boolean){
        if(enabled)observers[panel]=true else observers.remove(panel)
    }
    private fun changed(){observers.keys.toList().forEach{it.refreshSoon()}}
    private val io=Executors.newSingleThreadExecutor()
    private var revision=0L
    private var cutoff=0L
    private var previousUtterance=-1L
    private val items=QuestionChoiceState.Bindings<AacItem>(state)
    private var session=""
    // Keep distinct bindings for a visible batch and a pending one, including pagination.
    private val samples=mutableMapOf<Long,Long>()
    fun observation(batch:QuestionChoiceState.Batch)=samples[batch.endedAt]
    fun firstFrame(batch:QuestionChoiceState.Batch)=samples.remove(batch.endedAt)!=null
    private val learning=mutableMapOf<Long,AnswerMemory>()
    @Volatile private var replyEpoch=0L
    private var completion:((String)->Unit)?=null
    private class Check(val answer:String,val subject:String,val language:String,val actor:Long,val permit:QuestionChoiceState.Permission,val at:Long)
    private var planned:Check?=null
    private var checking:Pair<Long,Check>?=null
    private val checks=ArrayDeque<Long>()
    private var source:Context?=null
    fun isCheck(batch:QuestionChoiceState.Batch?)=batch!=null && batch.endedAt==checking?.first
    fun reset(patient:String="",sessionId:String="") {
        check(Looper.myLooper()==Looper.getMainLooper())
        completion=null;replyEpoch++;planned=null;checking=null
        previousUtterance=-1L;samples.clear();learning.clear();revision++;cutoff=SystemClock.elapsedRealtime();items.clear();session=sessionId;state.reset(patient)
        com.rehab2.rehabilitation.ChoiceOrigin.forget()
    }
    fun stop() { if(Looper.myLooper()==Looper.getMainLooper()) reset() else main.post { reset() } }
    fun clear(reason:String) {
        if(reason!="answer_completed")replyEpoch++
        if(state.current!=null)LiveTestSession.record("question_dismissed",reason)
        planned=null;checking=null
        completion=null
        previousUtterance=-1L;samples.clear();learning.clear();revision++;cutoff=SystemClock.elapsedRealtime();state.clear();items.clear()
    }
    fun validSource(batch:QuestionChoiceState.Batch)=
        items.permission(batch)?.active()==true && learning[batch.endedAt]?.active()!=false
    fun item(id:String)=items.get(id)
    fun questionActive()=state.current!=null
    fun transcript(c:Context,text:String,startMs:Long,endMs:Long,owner:String,sessionId:String,audio:org.json.JSONObject?,permitted:()->Boolean) {
        // Called on main only after capture-generation, foreground and speech-overlap checks.
        source=c.applicationContext
        val endedAt=SystemClock.elapsedRealtime()-(LiveTestSession.elapsedMs()-endMs)
        val startedAt=SystemClock.elapsedRealtime()-(LiveTestSession.elapsedMs()-startMs)
        if(owner!=state.patient || sessionId!=session || startedAt<cutoff || endedAt<=cutoff || state.isAnswering()) {
            LiveTestSession.recordSystem("question_stale",L10n.message("monitor.system.staleSelection"));return
        }
        val prior=state.current?.takeIf{it.endedAt==previousUtterance && validSource(it)}?.let{
            com.rehab2.calls.CallQuestionIds.offer(it.ids,it.language,it.endedAt)
        }
        previousUtterance=endedAt
        val submittedAt=SystemClock.elapsedRealtime()
        val epoch=revision
        val actor=com.rehab2.rehabilitation.ChoiceOrigin.ticket(owner)
        // Re-use the exact capture authorization (including its original
        // generation, server session, local owner and OS permission). Merely
        // re-enabling discovery cannot authorize a previous question.
        fun authorized()=runCatching{permitted() && LiveCapture.questionSessionValid(sessionId,owner)}.getOrDefault(false)
        fun discover()=runCatching{LiveCaptureSettings.load(c).discover && authorized()}.getOrDefault(false)
        io.execute {
            if(!authorized())return@execute
            val stamp=runCatching{com.rehab2.aac.ai.AacObservation.snapshot(c,owner)}.getOrNull()
            val catalog=runCatching { LiveSuggestions.answerCatalogue(c) }.getOrDefault(emptyMap())
            if(catalog.isEmpty() || !authorized())return@execute
            val names=catalog.values.filter { it.id.startsWith("person_") && it.id !in setOf("person_other","person_see","person_come","person_where_is","person_tell") }
                .associate { it.id to listOf(it.labelSl,it.labelUk.orEmpty()) }
            val available=catalog.keys
            val decision=com.rehab2.calls.CallQuestionIds.contextual(text,available,names,prior,endedAt)
            val memory=if(decision?.reason=="open_choices")
                AnswerMemory.offer(c,owner,decision.language,decision.ids,actor,capture=::authorized) else null
            val ranked=memory?.ids ?: decision?.ids.orEmpty()
            main.post {
                if(epoch!=revision || !authorized() ||
                    runCatching { AacPatientImages.store(c).currentPatientId() }.getOrNull()!=owner) {
                    LiveTestSession.recordSystem("question_stale",L10n.message("monitor.system.invalidated"));return@post
                }
                if(decision==null || memory?.active()==false)return@post // Ordinary conversation never replaces a pending question.
                LiveTestSession.observationWithContext("question_recognized",text,startMs,L10n.message("monitor.system.recognized","language" to decision.language))
                ReactionLog.question(c,owner,endedAt)
                LiveCapture.lookNow()
                LiveTestSession.observationWithContext("question_ended","",endMs,L10n.message("monitor.system.questionEnded","start" to startMs,"end" to endMs))
                if(decision.missing.isNotEmpty())LiveTestSession.record("question_missing_concept",decision.missing.joinToString())
                if(decision.reason !in setOf("explicit_two_options","specific_question","open_choices"))
                    LiveTestSession.record("question_review_needed","${decision.reason}; $text")
                // Suggestions only. Speech requires a validated down/up on the same batch.
                if(LiveCaptureSettings.load(c).showAnswers && ranked.isNotEmpty() && state.offer(owner,text,decision.language,ranked,endedAt,submittedAt)){
                    // Capture only the authorization predicate, never the audio request.
                    items.attach(endedAt,catalog,QuestionChoiceState.Permission(::authorized))
                    learning.keys.retainAll(setOfNotNull(state.current?.endedAt))
                    samples.keys.retainAll(setOfNotNull(state.current?.endedAt))
                    if(stamp!=null)samples[endedAt]=stamp
                    if(memory!=null)learning[endedAt]=memory
                    changed()
                }
                LiveTestSession.record("question_candidates", decision.ids.joinToString())
                if(audio!=null)EventClips.capture(c,owner,sessionId,text,audio)
                if(discover() && (decision.missing.isNotEmpty() || decision.reason !in setOf("explicit_two_options","specific_question","open_choices"))) io.execute {
                    runCatching { DevelopmentDrafts.propose(c,owner,text,decision.missing.joinToString(),decision.reason,decision.ids.joinToString(),sessionId,startMs,::discover) }
                    DraftAssistant.run(c,owner,::discover)
                }
            }
        }
    }
    fun selected(batch:QuestionChoiceState.Batch,id:String):Boolean {
        val permit=items.permission(batch)
        if(permit==null || !validSource(batch) || !state.isAnswering() || batch.patient!=state.patient || id !in batch.ids){
            clear("selection_invalidated")
            return false
        }
        revision++;cutoff=SystemClock.elapsedRealtime()
        verify(batch,id,permit)
        val memory=learning[batch.endedAt]
        learning.clear()
        if(memory!=null)
            memory.pending(id)?.let{reply->
                val epoch=replyEpoch
                completion={kind->io.execute{memory.delivered(reply,kind){epoch==replyEpoch && permit.active()}}}
            }
        LiveTestSession.record("tap",id)
        LiveTestSession.record(if(id=="not_this")"question_rejected" else "question_selected",
            "question=${batch.serial}; id=$id; patient=${batch.patient}; selectionMs=${SystemClock.elapsedRealtime()-batch.endedAt}")
        return true
    }
    fun answerFinished(kind:String) {
        if(!state.isAnswering())return
        completion?.invoke(kind)
        LiveTestSession.record("question_answer_$kind", "id=${state.current?.serial}")
        val next=planned.takeIf{kind=="completed"}
        planned=null
        clear("answer_$kind")
        if(next!=null)offerCheck(next)
    }
    private fun verify(batch:QuestionChoiceState.Batch,id:String,permit:QuestionChoiceState.Permission) {
        val c=source
        val running=checking
        planned=null;checking=null
        if(c==null)return
        if(running!=null && running.first==batch.endedAt){
            val check=running.second
            val ok=AnswerCheck.agrees(check.answer,check.subject,id)
            ReactionLog.checked(c,batch.patient,check.actor,check.answer,ok,check.at)
            LiveTestSession.record("answer_checked","answer=${check.answer}; subject=${check.subject}; picked=$id; agrees=$ok")
            return
        }
        val subject=AnswerCheck.subject(batch.options)?:return
        if(id !in setOf("yes","no") || !LiveCaptureSettings.load(c).checkAnswers || !AnswerCheck.due(checks.toList(),SystemClock.elapsedRealtime()))return
        val actor=com.rehab2.rehabilitation.ChoiceOrigin.ticket(batch.patient)?:return
        planned=Check(id,subject,batch.language,actor,permit,System.currentTimeMillis())
    }
    /** Two pictures of the same kind. Any new question, stop or change of person takes precedence. */
    private fun offerCheck(check:Check) {
        val c=source?:return
        val epoch=revision
        val patient=state.patient
        main.postDelayed({
            if(epoch!=revision || state.current!=null)return@postDelayed
            io.execute {
                val catalog=runCatching{LiveSuggestions.answerCatalogue(c)}.getOrDefault(emptyMap())
                main.post offer@{
                    val ids=AnswerCheck.options(check.subject,catalog.keys,checks.size)?:return@offer
                    if(epoch!=revision || state.current!=null || state.patient!=patient || !check.permit.active() ||
                        !com.rehab2.rehabilitation.ChoiceOrigin.accepts(patient,check.actor) ||
                        !LiveCaptureSettings.load(c).let{it.showAnswers && it.checkAnswers})return@offer
                    val now=SystemClock.elapsedRealtime()
                    if(!state.offer(patient,"check:"+now,check.language,ids,now))return@offer
                    items.attach(now,catalog,QuestionChoiceState.Permission{check.permit.active()})
                    checking=now to check
                    while(checks.size>=64)checks.removeFirst()
                    checks.addLast(now)
                    changed()
                }
            }
        },1200L)
    }
    fun speechText(item:AacItem,language:String):String? {
        if(language !in setOf("sl","uk") || language !in L10n.supported())return null
        if(item.translationManualOverride || item.userEdited || item.locked || item.audioSl.isNotBlank())return null
        if(item.id in setOf("water","tea","coffee","juice","bread","soup","outside","home","room","shop")){
            // Preserve personal sentences and hand-edited translations.
            val speech=AacLocalizedTextResolver.resolveSpeakText(item,language).trim().trimEnd('.')
            val label=AacLocalizedTextResolver.resolveLabel(item,language).trim()
            if(!speech.equals(label,true))return null
        }else if(item.id !in setOf("no","yes","not_this"))return null
        return L10n.text("content.answer.${item.id}",language)
    }
}
