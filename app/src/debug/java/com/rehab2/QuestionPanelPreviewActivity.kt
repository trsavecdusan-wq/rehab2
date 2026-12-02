package com.rehab2

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.rehab2.aac.*

/** Synthetic visual fixture only. No permissions, audio capture, backend or speaking enabled. */
class QuestionPanelPreviewActivity:Activity() {
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val question=intent.getStringExtra("question") ?: "Bi vodo ali čaj?"
        val secondary=intent.getBooleanExtra("secondary",false)
        LiveCaptureSettings.save(this,LiveCaptureSettings.Settings(microphone=true,sendAi=true))
        startActivity(Intent(this,if(secondary)AacCommunicatorActivity::class.java else MainActivity::class.java))
        val context=applicationContext
        Handler(Looper.getMainLooper()).postDelayed({
            LiveTestSession.stop() // Fixture deliberately remains marked STOPPED, never connected AI.
            val catalog=LiveSuggestions.catalog(context)
            val patient=AacPatientImages.store(context).currentPatientId()
            val result=QuestionAnswerEngine.analyze(question,catalog.map { it.id }.toSet()) ?: return@postDelayed
            LiveQuestionChoices.reset(patient,"debug-layout-only")
            LiveQuestionChoices::class.java.getDeclaredField("items").apply { isAccessible=true }.set(null,catalog.associateBy { it.id })
            LiveQuestionChoices.state.offer(patient,question,result.language,result.ids,SystemClock.elapsedRealtime())
        },3500)
        finish()
    }
}
