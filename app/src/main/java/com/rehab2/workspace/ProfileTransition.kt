package com.rehab2.workspace

import android.app.Activity
import android.content.Intent
import com.rehab2.aac.AacPatientImages
import com.rehab2.aac.LiveTestSession
import com.rehab2.calls.CallContactStore
import com.rehab2.calls.CallNetwork

internal object ProfileTransition {
    fun prepare(host:Activity,previous:String):Boolean {
        if(host.isFinishing || host.isDestroyed || CallNetwork.active!=null ||
           CallNetwork.peer(host) || CallContactStore.patient(host)!=previous) return false
        com.rehab2.rehabilitation.ChoiceOrigin.end()
        com.rehab2.aac.ai.AacObservation.detach()
        com.rehab2.aac.LiveQuestionChoices.stop()
        com.rehab2.rehabilitation.LessonCollections.clear()
        LiveTestSession.stop()
        com.rehab2.aac.LiveBackend.cancel()
        return true
    }

    /** Invoked on the main thread only after fresh remote and local approval.
     * Hold the UI until the journal selects exactly one existing local profile. */
    fun select(host:Activity,previous:String,target:String) {
        check(prepare(host,previous))
        val profiles=AacPatientImages.profiles(host)
        check(target in profiles.listPatients() && CallNetwork.active==null)
        profiles.selectIfCurrent(previous,target)
        check(CallContactStore.patient(host)==target)
        host.startActivity(Intent(host,com.rehab2.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        host.finish()
    }
}
