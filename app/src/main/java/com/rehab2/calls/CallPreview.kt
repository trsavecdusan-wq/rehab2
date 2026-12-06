package com.rehab2.calls

import android.content.Context
import android.os.SystemClock

/** One-use in-process preview; an exported intent cannot activate this mode. No media capture. */
object CallPreview {
    private var patient = ""
    private var expires = 0L
    @Synchronized fun prepare(c: Context) { patient=CallContactStore.patient(c); expires=SystemClock.elapsedRealtime()+10000 }
    @Synchronized fun consume(c: Context): Boolean {
        val ok=expires>SystemClock.elapsedRealtime() && patient==CallContactStore.patient(c)
        expires=0; patient=""; return ok
    }
}
