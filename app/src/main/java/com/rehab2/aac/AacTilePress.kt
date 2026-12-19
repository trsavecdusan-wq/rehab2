package com.rehab2.aac

/** One finger, one currently bound tile, one release. Each render creates fresh
 * bindings even when the new tile has the same semantic ID as the old one. */
class AacTilePress {
    enum class Action { IGNORE, SELECT, NEXT, PREVIOUS }
    private var target: Any? = null
    private var finger = -1
    private var x = 0f
    private var y = 0f
    fun cancel() { target = null; finger = -1 }

    fun begin(binding: Any, pointer: Int, rawX: Float, rawY: Float) {
        cancel()
        if (pointer < 0 || !rawX.isFinite() || !rawY.isFinite()) return
        target = binding
        finger = pointer
        x = rawX
        y = rawY
    }

    fun finish(binding: Any, pointer: Int, rawX: Float, rawY: Float,
               inside: Boolean, pages: Int, threshold: Float): Action {
        val matches = target === binding && finger == pointer
        cancel()
        val dx = rawX - x
        val dy = rawY - y
        if (!matches || !dx.isFinite() || !dy.isFinite()) return Action.IGNORE
        if (pages > 1 && kotlin.math.abs(dx) >= threshold && kotlin.math.abs(dx) > kotlin.math.abs(dy))
            return if (dx < 0) Action.NEXT else Action.PREVIOUS
        return if (inside) Action.SELECT else Action.IGNORE
    }
}
