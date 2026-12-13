package com.rehab2.ui

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/** Scalable fallback only; a contact's photograph always takes precedence. */
class ContactPlaceholder : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var opacity = 255
    override fun draw(canvas: Canvas) {
        val size = minOf(bounds.width(), bounds.height()).toFloat()
        if (size <= 0f) return
        val saved = canvas.save()
        canvas.translate(bounds.exactCenterX() - size / 2, bounds.exactCenterY() - size / 2)
        canvas.scale(size / 100, size / 100)
        paint.color = RehabDesign.SURFACE
        paint.alpha = opacity
        canvas.drawCircle(50f, 50f, 47f, paint)
        paint.color = RehabDesign.TEXT
        paint.alpha = opacity
        canvas.drawCircle(50f, 34f, 14f, paint)
        canvas.drawRoundRect(RectF(24f, 53f, 76f, 82f), 14f, 14f, paint)
        canvas.restoreToCount(saved)
    }
    override fun setAlpha(alpha: Int) { opacity = alpha.coerceIn(0, 255); invalidateSelf() }
    override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter; invalidateSelf() }
    @Suppress("DEPRECATION") override fun getOpacity() = PixelFormat.TRANSLUCENT
    override fun getIntrinsicWidth() = 100
    override fun getIntrinsicHeight() = 100
}
