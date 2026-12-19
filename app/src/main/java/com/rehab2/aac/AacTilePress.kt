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

    /** Single tap on a transient answer. A second pointer, leaving the
     * card or a replacement offer permanently cancels this gesture. */
    fun answer(binding:Any,pointer:Int,count:Int,rawX:Float,rawY:Float,
               inside:Boolean,live:Boolean,down:Boolean,up:Boolean):Boolean {
        if(!live || !inside || count!=1 || !rawX.isFinite() || !rawY.isFinite() || (down && up)){
            cancel()
            return false
        }
        if(down)begin(binding,pointer,rawX,rawY)
        if(target!==binding || pointer!=finger){cancel();return false}
        return up && finish(binding,pointer,rawX,rawY,true,1,0f)==Action.SELECT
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
