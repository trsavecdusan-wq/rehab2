package com.rehab2.ui

import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.TextView
import androidx.core.widget.TextViewCompat

/** Shared presentation only. Never rewrites labels, speech, patient preferences or routes. */
object RehabDesign {
    private val groupTag = com.rehab2.R.id.rehab_design_group_listener
    const val SURFACE = 0xff34414d.toInt()
    const val TEXT = 0xfff4f7fa.toInt()
    const val NAVIGATION = 0xff31536b.toInt()
    const val MIN_TOUCH_DP = 48
    const val SPACE_DP = 4
    const val LABEL_FRACTION = .36f

    data class ReportAction(val label: String, val id: Int, val run: () -> Unit)

    /** Bounded scrollable report with a separate vertical action area. */
    fun report(activity: android.app.Activity, title: String, message: String, actions: List<ReportAction>) {
        val density = activity.resources.displayMetrics.density
        val body = android.widget.LinearLayout(activity).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            val padding = (16 * density).toInt();setPadding(padding,padding,padding,padding)
        }
        val text = TextView(activity).apply {
            this.text = message; textSize = 16f; setTextIsSelectable(true)
            com.rehab2.settings.SettingsAppearance.text(this)
        }
        body.addView(android.widget.ScrollView(activity).apply { addView(text) }, android.widget.LinearLayout.LayoutParams(-1,0,1f))
        val dialog = android.app.AlertDialog.Builder(activity).setTitle(title).setView(body).create()
        actions.forEach { action ->
            body.addView(android.widget.Button(activity).apply {
                id = action.id; this.text = action.label
                com.rehab2.settings.SettingsAppearance.button(this)
                setOnClickListener { dialog.dismiss(); action.run() }
            })
        }
        dialog.setOnShowListener {
            val metrics = activity.resources.displayMetrics
            dialog.window?.setLayout((metrics.widthPixels*.94f).toInt(),(metrics.heightPixels*.88f).toInt())
            body.layoutParams = body.layoutParams.apply { height = android.view.ViewGroup.LayoutParams.MATCH_PARENT }
        }
        dialog.show()
    }

    fun bindGroup(host: View, views: List<TextView>, maximumSp: Float) {
        (host.getTag(groupTag) as? View.OnLayoutChangeListener)?.let(host::removeOnLayoutChangeListener)
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitGroup(views, maximumSp) }
        host.setTag(groupTag, listener)
        host.addOnLayoutChangeListener(listener)
        host.post { fitGroup(views, maximumSp) }
    }

    fun label(view: TextView, lines: Int = 2) {
        TextViewCompat.setAutoSizeTextTypeWithDefaults(view, TextViewCompat.AUTO_SIZE_TEXT_TYPE_NONE)
        view.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        view.gravity = Gravity.CENTER
        view.includeFontPadding = false
        view.maxLines = lines
        view.ellipsize = null
        view.setAllCaps(true)
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            view.breakStrategy = Layout.BREAK_STRATEGY_SIMPLE
            view.hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
        }
    }

    /** One font size for the entire visible group, respecting real bounds and font scale.
     * Whole words must fit independently, so Android never has to split a word. */
    fun fitGroup(views: List<TextView>, maximumSp: Float) {
        val visible = views.filter { it.visibility == View.VISIBLE && it.text.isNotBlank() && it.width > 0 && it.height > 0 }
        if (visible.isEmpty()) return
        val scale = visible.first().resources.displayMetrics.scaledDensity
        var size = maximumSp * scale
        val floor = 6f * scale
        while (size > floor && visible.any { !fits(it, size) }) size = (size - .5f).coerceAtLeast(floor)
        visible.forEach { if (kotlin.math.abs(it.textSize - size) > .1f) it.setTextSize(TypedValue.COMPLEX_UNIT_PX, size) }
    }

    @Suppress("DEPRECATION")
    private fun fits(view: TextView, size: Float): Boolean {
        val width = view.width - view.compoundPaddingLeft - view.compoundPaddingRight
        val height = view.height - view.compoundPaddingTop - view.compoundPaddingBottom
        if (width <= 0 || height <= 0) return false
        val text = (view.transformationMethod?.getTransformation(view.text, view) ?: view.text).toString()
        val paint = TextPaint(view.paint).apply { textSize = size }
        if (text.split(Regex("\\s+")).any { paint.measureText(it) > width }) return false
        val layout = StaticLayout(text, paint, width, Layout.Alignment.ALIGN_CENTER, 1f, 0f, false)
        return layout.lineCount <= view.maxLines && layout.height <= height
    }
}
