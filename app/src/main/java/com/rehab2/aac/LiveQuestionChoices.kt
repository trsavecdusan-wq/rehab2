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
    private val io=Executors.newSingleThreadExecutor()
    private var revision=0L
    private var cutoff=0L
    private var items=emptyMap<String,AacItem>()
    private var session=""
    fun reset(patient:String="",sessionId:String="") {
        check(Looper.myLooper()==Looper.getMainLooper())
        revision++;cutoff=SystemClock.elapsedRealtime();items=emptyMap();session=sessionId;state.reset(patient)
    }
    fun stop() { if(Looper.myLooper()==Looper.getMainLooper()) reset() else main.post { reset() } }
    fun clear(reason:String) {
        if(state.current!=null)LiveTestSession.record("question_dismissed",reason)
        revision++;cutoff=SystemClock.elapsedRealtime();state.clear();items=emptyMap()
    }
    fun item(id:String)=items[id]
    fun questionActive()=state.current!=null
    fun transcript(c:Context,text:String,startMs:Long,endMs:Long,owner:String,sessionId:String,audio:org.json.JSONObject?=null) {
        // Called on main only after capture-generation, foreground and speech-overlap checks.
        val endedAt=SystemClock.elapsedRealtime()-(LiveTestSession.elapsedMs()-endMs)
        val startedAt=SystemClock.elapsedRealtime()-(LiveTestSession.elapsedMs()-startMs)
        if(owner!=state.patient || sessionId!=session || startedAt<cutoff || endedAt<=cutoff || state.isAnswering()) {
            LiveTestSession.recordSystem("question_stale",L10n.message("monitor.system.staleSelection"));return
        }
        val epoch=revision
        io.execute {
            val catalog=runCatching { LiveSuggestions.catalog(c).filter { it.activeForPatient } }.getOrDefault(emptyList())
            val names=catalog.filter { it.id.startsWith("person_") && it.id !in setOf("person_other","person_see","person_come","person_where_is","person_tell") }
                .associate { it.id to listOf(it.labelSl,it.labelUk.orEmpty()) }
            val available=catalog.map { it.id }.toSet()
            val choices=com.rehab2.calls.CallQuestionIds.options(text,available)
            val decision=QuestionAnswerEngine.analyze(text,available,names)?.let {
                if(choices.isNotEmpty() && it.reason=="open_question_needs_manual_choice")
                    it.copy(ids=choices,reason="open_choices") else it
            }
            val ranked=decision?.ids.orEmpty().let { ids ->
                if(decision?.reason=="open_choices" && com.rehab2.aac.ai.AacObservation.enabledPatient(c)==owner){
                    val favorite=runCatching { AacUsageStats.topSuggestion(c,ids) }.getOrNull()
                    ids.sortedByDescending{it==favorite}
                }else ids
            }
            main.post {
                if(epoch!=revision || !LiveCapture.questionSessionValid(sessionId,owner) ||
                    runCatching { AacPatientImages.store(c).currentPatientId() }.getOrNull()!=owner) {
                    LiveTestSession.recordSystem("question_stale",L10n.message("monitor.system.invalidated"));return@post
                }
                if(decision==null)return@post // Ordinary conversation never replaces a pending question.
                LiveTestSession.observationWithContext("question_recognized",text,startMs,L10n.message("monitor.system.recognized","language" to decision.language))
                LiveTestSession.observationWithContext("question_ended","",endMs,L10n.message("monitor.system.questionEnded","start" to startMs,"end" to endMs))
                if(decision.missing.isNotEmpty())LiveTestSession.record("question_missing_concept",decision.missing.joinToString())
                if(decision.reason !in setOf("explicit_two_options","specific_question","open_choices"))
                    LiveTestSession.record("question_review_needed","${decision.reason}; $text")
                // Suggestions only. Speech requires a validated down/up on the same batch.
                if(LiveCaptureSettings.load(c).showAnswers && ranked.isNotEmpty() && state.offer(owner,text,decision.language,ranked,endedAt)){
                    items=catalog.associateBy { it.id }
                }
                LiveTestSession.record("question_candidates", decision.ids.joinToString())
                if(audio!=null)EventClips.capture(c,owner,sessionId,text,audio)
                if(LiveCaptureSettings.load(c).discover && (decision.missing.isNotEmpty() || decision.reason !in setOf("explicit_two_options","specific_question","open_choices"))) io.execute {
                    if(!LiveCaptureSettings.load(c).discover || !LiveCapture.questionSessionValid(sessionId,owner))return@execute
                    runCatching { DevelopmentDrafts.propose(c,owner,text,decision.missing.joinToString(),decision.reason,decision.ids.joinToString(),sessionId,startMs) }
                }
            }
        }
    }
    fun selected(batch:QuestionChoiceState.Batch,id:String) {
        revision++;cutoff=SystemClock.elapsedRealtime()
        LiveTestSession.record("tap",id)
        LiveTestSession.record(if(id=="not_this")"question_rejected" else "question_selected",
            "question=${batch.serial}; id=$id; patient=${batch.patient}; selectionMs=${SystemClock.elapsedRealtime()-batch.endedAt}")
    }
    fun answerFinished(kind:String) {
        if(!state.isAnswering())return
        LiveTestSession.record("question_answer_$kind", "id=${state.current?.serial}")
        clear("answer_$kind")
    }
    fun speechText(item:AacItem,language:String):String? {
        if(language !in L10n.supported())return null
        if(item.id in setOf("water","tea","coffee","juice","bread","soup","outside","home","room","shop")){
            // Preserve personal sentences and hand-edited translations.
            val speech=AacLocalizedTextResolver.resolveSpeakText(item,language).trim().trimEnd('.')
            val label=AacLocalizedTextResolver.resolveLabel(item,language).trim()
            if(item.translationManualOverride || !speech.equals(label,true) || language !in setOf("sl","uk"))return null
        }else if(item.id !in setOf("no","yes","not_this"))return null
        return L10n.text("content.answer.${item.id}",language)
    }
}
