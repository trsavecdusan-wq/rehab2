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
        if (kind == "tap") tap++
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
        // Only communicator screens replace the old stop overlay with a passive badge.
        // The caregiver screen must keep its fixed stop button and listener.
        if (activity.javaClass.simpleName !in setOf("MainActivity", "AacCommunicatorActivity")) return
        activity.findViewById<Button>(R.id.btnLiveTestStop)?.apply {
            visibility = View.GONE
            setOnClickListener(null)
        }
        val content = activity.findViewById<android.widget.FrameLayout>(android.R.id.content) ?: return
        val badge = content.findViewWithTag<android.widget.TextView>("monitoring_state_848")
            ?: android.widget.TextView(activity).apply {
                tag = "monitoring_state_848"
                textSize = 10f
                setTextColor(android.graphics.Color.WHITE)
                setBackgroundColor(0xE6203039.toInt())
                setPadding(6, 2, 6, 2)
                isClickable = false
                // Reserve layout space instead of covering flags or communication tiles.
                val host = content.getChildAt(0) as? android.widget.LinearLayout
                if (host != null) host.addView(this, 2.coerceAtMost(host.childCount), android.widget.LinearLayout.LayoutParams(-1, -2))
            }
        val state = LiveCapture.indicator(activity)
        badge.text = com.rehab2.settings.L10n.uiText(activity,"screen.monitor.d1ad7a9f79e5")
        badge.visibility = if (active) View.VISIBLE else View.GONE
        badge.setOnClickListener { stop(); attach(activity) }
        badge.isClickable = true
        badge.contentDescription = com.rehab2.settings.L10n.uiText(activity,"screen.monitor.a95638681e97","p0" to state)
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
