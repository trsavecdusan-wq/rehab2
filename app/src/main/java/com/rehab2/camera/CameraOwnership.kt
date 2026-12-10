package com.rehab2.camera

import android.os.Handler
import android.os.Looper

/** All application camera clients arbitrate on the main thread. Capture within a mirror shares its lease. */
object CameraOwnership {
    const val OBSERVATION = 10
    const val EVENT = 15
    const val MIRROR = 20
    const val CALL = 100
    private val main = Handler(Looper.getMainLooper())
    private val arbiter = CameraArbiter()
    fun request(priority: Int, granted: (Long) -> Unit, revoked: (Long, () -> Unit) -> Unit): CameraArbiter.Ticket {
        check(Looper.myLooper() == Looper.getMainLooper())
        val ticket = arbiter.request(priority, object : CameraArbiter.Client {
            override fun granted(generation: Long) = granted(generation)
            override fun revoked(generation: Long, released: Runnable) = revoked(generation) { main.post { released.run() } }
        })
        main.post { arbiter.reconcile() }
        return ticket
    }
    fun cancel(ticket: CameraArbiter.Ticket?) { main.post { ticket?.cancel() } }
}
