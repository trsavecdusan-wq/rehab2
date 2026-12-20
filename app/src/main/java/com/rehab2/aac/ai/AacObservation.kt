package com.rehab2.aac.ai

import android.content.Context
import com.rehab2.aac.AacFixedTopRow
import java.io.File
import java.util.UUID
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Observation only. Bounded, nonblocking queue; all persistence and preference reads off UI. */
object AacObservation {
    private val worker = ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, ArrayBlockingQueue(256),
        { job -> Thread(job, "aac-observation").apply { isDaemon = true } }, ThreadPoolExecutor.DiscardPolicy())
    @Volatile var enabled = false
        private set
    @Volatile private var owner = ""
    @Volatile private var revision = 0L
    private fun key(context: Context) = "usage_observation." + com.rehab2.aac.AacPatientImages.store(context).currentPatientId()
    @Synchronized fun isEnabled(context: Context): Boolean {
        val id = com.rehab2.aac.AacPatientImages.store(context).currentPatientId()
        val prefs = context.getSharedPreferences("aac_ai_v1", Context.MODE_PRIVATE)
        val scoped = "usage_observation.$id"
        // Only the original profile may inherit the old device-wide choice.
        if (!prefs.contains(scoped)) prefs.edit().putBoolean(scoped,
            com.rehab2.aac.AacPatientImages.store(context).ownsLegacyImages(id) && prefs.getBoolean("usage_observation", false)).commit()
        val value = prefs.getBoolean(scoped, false)
        if (owner != id || enabled != value) {revision++;com.rehab2.aac.SuggestionTiming.clear()}
        owner = id; enabled = value
        return value
    }
    @Synchronized fun detach(){
        enabled=false
        owner=""
        revision++
        sessionId=UUID.randomUUID().toString()
        com.rehab2.rehabilitation.AnswerTierSession.clear()
        com.rehab2.aac.SuggestionTiming.clear()
        worker.queue.clear()
    }
    /** Capture the profile with its observation choice before taking the identity lock.
     * Writers must recheck this identity under PatientImageStore.forCurrentPatient. */
    @Synchronized fun enabledPatient(context: Context): String? =
        if (isEnabled(context)) owner else null
    @Synchronized fun snapshot(context:Context,profile:String):Long? =
        if(isEnabled(context) && owner==profile)revision else null
    fun stillEnabled(profile:String,stamp:Long)=revision==stamp && enabled && owner==profile

    /** Best-effort learning writes share the bounded worker; speech never waits for fsync.
     * A queued observation is dropped after a profile/permission change. */
    @Synchronized fun submit(context: Context, action: (Context) -> Unit) {
        if (!isEnabled(context)) return
        val app = context.applicationContext
        val expectedOwner = owner
        val expectedRevision = revision
        runCatching { worker.execute { runCatching { synchronized(this) {
            if (isEnabled(app) && owner == expectedOwner && revision == expectedRevision) action(app)
        } } } }
    }
    @Volatile private var sessionId = UUID.randomUUID().toString()
    fun directory(context: Context) = File(File(context.noBackupFilesDir, "aac_ai_v1"),
        com.rehab2.aac.AacPatientImages.store(context).currentPatientId())
    fun initialize(context: Context) {
        val app = context.applicationContext
        runCatching { worker.execute { runCatching {
            isEnabled(app)
            val dir = directory(app)
            if (dir.exists()) AacEventRepository(dir).deleteOlderThan(System.currentTimeMillis() - 30 * 86400000L)
        } } }
    }
    @Synchronized fun setEnabled(context: Context, value: Boolean) {
        context.getSharedPreferences("aac_ai_v1", Context.MODE_PRIVATE).edit().putBoolean(key(context), value).commit()
        revision++
        com.rehab2.rehabilitation.AnswerTierSession.clear()
        com.rehab2.aac.SuggestionTiming.clear()
        isEnabled(context)
    }
    @Synchronized fun record(context: Context, screen: String, type: AacEventType, itemId: String? = null,
               pageId: String, gridSize: Int, languageCode: String, sentenceIds: List<String> = emptyList()) {
        if (!isEnabled(context)) return
        com.rehab2.aac.LiveTestSession.record("communicator_event", "$screen $type item=$itemId page=$pageId language=$languageCode")
        runCatching {
            val app = context.applicationContext
            val patientDirectory = directory(app)
            val expectedRevision = revision
            val expectedOwner = owner
            val event = AacInteractionEvent(sessionId = sessionId, sourceScreen = screen, itemId = itemId,
                pageId = pageId, gridSize = gridSize, languageCode = languageCode,
                isFixedRow = itemId in AacFixedTopRow.rowIds(gridSize), eventType = type, itemIdsInSentence = sentenceIds.toList())
            worker.execute { runCatching { synchronized(this) {
                if (isEnabled(app) && owner == expectedOwner && revision == expectedRevision) AacEventRepository(patientDirectory).append(event)
            } } }
        }
    }
}
