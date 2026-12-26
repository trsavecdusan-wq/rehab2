package com.rehab2.aac

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.view.View
import android.widget.Button
import com.rehab2.R
import com.rehab2.settings.L10n
import com.rehab2.settings.MonitoringText

/** Bounded session timeline. Capture consent and lifecycle are owned by LiveCapture. */
object LiveTestSession {
    data class Event @JvmOverloads constructor(val elapsedMs: Long, val kind: String, val detail: String, val tap: Int, val referenceMs:Long? = null, val presentation:L10n.Message? = null)
    private val events = ArrayList<Event>()
    private var started = 0L
    private var tap = 0
    private var patient = ""
    private var expires = 0L
    private var app: Context? = null
    var sessionId = ""
        private set
    @Volatile var active = false
        private set
    @Synchronized fun start(context: Context) {
        clear()
        app = context.applicationContext
        patient = AacPatientImages.store(context).currentPatientId()
        sessionId = java.util.UUID.randomUUID().toString()
        started = SystemClock.elapsedRealtime()
        expires = started + 24 * 60 * 60 * 1000L
        active = true
        recordSystem("session_start", L10n.message("monitor.system.start"))
    }
    @Synchronized fun stop() { record("session_stop"); active = false; LiveCapture.manualStop() }
    @Synchronized fun clear() { active = false; LiveCapture.stop(); events.clear(); tap = 0; patient = ""; expires = 0L }
    @Synchronized fun elapsedMs():Long = if(started==0L)0L else SystemClock.elapsedRealtime()-started
    @Synchronized fun annotate(kind:String,detail:String,referenceMs:Long? = null) {
        app?.let { validate(it) }
        if(patient.isEmpty() || SystemClock.elapsedRealtime()>=expires)return
        if(events.size>=2000)events.removeAt(0)
        append(Event(elapsedMs(),kind,detail.take(2000),tap,referenceMs?.takeIf { it in 0..elapsedMs() }))
    }
    @Synchronized fun observation(kind:String,detail:String,startMs:Long) {
        observationWithContext(kind,detail,startMs,null)
    }
    /** Validate and append under one lock. A new session cannot receive an old callback. */
    @Synchronized internal fun acceptCapture(scope:CaptureEvidence,startMs:Long,detail:String,
                                             presentation:L10n.Message,allowed:()->Boolean):Boolean {
        app?.let{validate(it)}
        if(!active || startMs<0 || startMs>elapsedMs() || !scope.matches(patient,sessionId) || !allowed())return false
        if(events.size>=2000)events.removeAt(0)
        append(Event(startMs,scope.event(),scope.transcript(detail).take(2000),tap,presentation=presentation))
        return true
    }
    @Synchronized fun observationWithContext(kind:String,detail:String,startMs:Long,presentation:L10n.Message?) {
        app?.let { validate(it) }
        if(!active || startMs<0 || startMs>elapsedMs())return
        if(events.size>=2000)events.removeAt(0)
        append(Event(startMs,kind,detail.take(2000),tap,presentation=presentation))
    }
    @Synchronized fun validate(context: Context) {
        if (expires > 0 && (SystemClock.elapsedRealtime() >= expires ||
                runCatching { AacPatientImages.store(context).currentPatientId() }.getOrNull() != patient)) clear()
    }
    @Synchronized fun record(kind: String, detail: String = "") {
        recordEvent(kind,detail,null)
    }
    @Synchronized internal fun recordCapture(scope:CaptureEvidence,kind:String,presentation:L10n.Message){
        if(active && scope.matches(patient,sessionId))recordEvent(kind,"",presentation)
    }
    @Synchronized fun recordSystem(kind:String,presentation:L10n.Message) { recordEvent(kind,"",presentation) }
    private fun recordEvent(kind:String,detail:String,presentation:L10n.Message?) {
        LiveCapture.speechEvent(kind)
        if (!active) return
        val context = app ?: return
        validate(context)
        if (!active) return
        if ((kind in setOf("tap", "communicator_event", "page_shown", "input_ready", "question_selected", "question_rejected") || kind.startsWith("question_answer_")) &&
            !com.rehab2.aac.ai.AacObservation.isEnabled(context)) return
        if (SystemClock.elapsedRealtime() >= expires) { clear(); return }
        if (kind == "tap") { tap++; ReactionLog.answer(context,patient,detail) }
        if (events.size >= 2000) events.removeAt(0)
        append(Event(SystemClock.elapsedRealtime() - started, kind, detail.take(2000), tap,presentation=presentation))
    }
    private fun append(event: Event) { events += event; LiveReporting.record(patient, sessionId, event) }
    @Synchronized fun snapshot(): List<Event> {
        app?.let { validate(it) }
        if (expires > 0 && SystemClock.elapsedRealtime() >= expires) clear()
        return events.sortedBy { it.elapsedMs }
    }
    fun attach(activity: Activity) {
        validate(activity)
        val control=activity.findViewById<Button>(R.id.btnLiveTestStop) ?: return
        if(activity.javaClass.simpleName=="LiveCaptureActivity")return
        val extended=activity.javaClass.simpleName in setOf("LearningActivity","GamesActivity")
        control.visibility=if(active && (!extended || LiveCapture.extendedCamera(activity))) View.VISIBLE else View.GONE
        if(control.visibility!=View.VISIBLE)return
        val label=L10n.uiText(activity,"screen.monitor.df6a3f63a65c")+" · "+LiveCapture.indicator(activity)
        if(control.text!=label)control.text=label
        control.setOnClickListener { stop(); attach(activity) }
    }
    fun cameraStop(activity:Activity)=Button(activity).apply {
        id=R.id.btnLiveTestStop
        visibility=View.GONE
        minHeight=(52*resources.displayMetrics.density).toInt()
        setBackgroundColor(0xFF992B17.toInt())
        setTextColor(android.graphics.Color.WHITE)
        setOnClickListener { stop(); attach(activity) }
    }
    fun report(c:Context,language:String=com.rehab2.settings.L10n.professional(c)): String {
        com.rehab2.settings.L10n.init(c)
        fun t(key:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.text(key,language,*args)
        val rows = snapshot()
        if (rows.isEmpty()) return t("screen.monitor.e5da369031f2")
        return buildString {
            appendLine(t("screen.monitor.5003d4a8c09c"))
            appendLine(t("screen.monitor.41d610d7e6f2", "p0" to (sessionId).toString(), "p1" to (patient).toString()))
            appendLine(t("screen.monitor.b05225023b56"))
            rows.filter { it.kind=="question_ended" }.takeLast(30).forEach { question ->
                val selection=rows.firstOrNull { it.kind=="tap" && it.elapsedMs>=question.elapsedMs && it.elapsedMs-question.elapsedMs<=120000 }
                val visible=rows.filter { it.kind=="ai_visible" && kotlin.math.abs(it.elapsedMs-question.elapsedMs)<=20000 }
                appendLine(t("screen.monitor.d63ea1490782", "p0" to (question.elapsedMs).toString(), "p1" to (selection?.detail?:t("screen.monitor.debe489a21db")).toString(), "p2" to (selection?.let { com.rehab2.settings.L10n.measure(it.elapsedMs-question.elapsedMs,"ms",language) }?:"—").toString(), "p3" to (visible.joinToString { MonitoringText.line(it.kind,it.elapsedMs,it.detail,it.presentation,language) }.ifBlank { t("screen.monitor.none") }).toString()))
            }
            rows.filter { it.kind == "tap" }.takeLast(50).forEach { t ->
                val group = rows.filter { it.tap == t.tap }
                fun delta(kind: String) = group.firstOrNull { it.kind == kind && (kind != "input_ready" || it.elapsedMs >= (group.firstOrNull { e -> e.kind == "playback_end" }?.elapsedMs ?: Long.MAX_VALUE)) }?.let { com.rehab2.settings.L10n.measure(it.elapsedMs-t.elapsedMs,"ms",language) } ?: "—"
                appendLine(t("screen.monitor.e3ebfc0e7920", "p0" to (t.detail).toString(), "p1" to (delta("page_shown")).toString(), "p2" to (delta("sound_start")).toString(), "p3" to (delta("playback_end")).toString(), "p4" to (delta("input_ready")).toString()))
            }
            val corrections = rows.count { it.kind == "correction" || it.detail in setOf("correct_message", "not_this", "dont_understand") }
            if (corrections > 0) appendLine(t("screen.monitor.d674ef33aa00", "p0" to (corrections).toString()))
            appendLine(t("screen.monitor.5ac066829c5c"))
            appendLine(t("screen.monitor.originalEvidence"))
            rows.takeLast(200).forEach { appendLine(MonitoringText.line(it.kind,it.elapsedMs,it.detail,it.presentation,language)) }
            appendLine(t("screen.monitor.765181408ef6"))
        }
    }
}

/** A camera observation cannot carry a transcript, recommendation, tap or answer. */
internal class CaptureEvidence(private val owner:String,private val session:String,private val kind:String) {
    init {require(owner.isNotBlank() && session.isNotBlank() && kind in setOf("camera","audio"))}
    fun matches(patient:String,id:String)=owner==patient && session==id
    fun permits(patient:String,id:String,epoch:Int,current:Int,granted:Boolean,mic:Boolean,camera:Boolean)=
        matches(patient,id) && epoch==current && granted && (if(kind=="camera")camera else mic)
    fun event()=if(kind=="audio")"ai_transcript" else "ai_visible"
    fun transcript(value:String)=if(kind=="audio")value else ""
    fun description(value:String)=when{
        kind=="audio"->"noSpeech"
        value in setOf("head_up_down","head_left_right","head_turn","gaze_away","smile","expression_change")->value
        else->"noObservation"
    }
}
