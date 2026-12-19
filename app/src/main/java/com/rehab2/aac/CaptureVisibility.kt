package com.rehab2.aac

/** Only the window containing the working stop control can own an ambient capture.
 * A WebRTC camera sample has a separate, explicit grant and cannot start this path. */
internal object CaptureVisibility {
    fun permits(resumed: Boolean, focus: Boolean, shown: Boolean, enabled: Boolean,
                attached: Boolean, activeCall: Boolean): Boolean =
        resumed && focus && shown && enabled && attached && !activeCall
}

/** Identity matters, including when a new call starts while another is being cancelled.
 * Do not hold the registry lock across transport callbacks. */
internal class CaptureTransfers<T:Any>(private val cancel:(T)->Unit) {
    private val pending = java.util.IdentityHashMap<T,Boolean>()
    fun begin(item:T) { synchronized(pending){ pending[item] = true } }
    fun end(item:T) { synchronized(pending){ pending.remove(item) } }
    fun stop() {
        val batch = synchronized(pending) {
            val values = pending.keys.toList()
            pending.clear()
            values
        }
        batch.forEach { runCatching { cancel(it) } }
    }
}
