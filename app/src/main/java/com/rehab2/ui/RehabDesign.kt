package com.rehab2.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.TextViewCompat

/** Central presentation components. No patient data, routing or persisted settings. */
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
            id = android.R.id.message
            this.text = message; textSize = 16f; setTextIsSelectable(true)
            RehabDesign.text(this)
        }
        body.addView(android.widget.ScrollView(activity).apply { addView(text) }, android.widget.LinearLayout.LayoutParams(-1,0,1f))
        val dialog = android.app.AlertDialog.Builder(activity).setTitle(title).setView(body).create()
        actions.forEach { action ->
            body.addView(android.widget.Button(activity).apply {
                id = action.id; this.text = action.label
                RehabDesign.button(this)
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

    /** Keep the usual image area until a whole-word caption needs a third line.
     * All cells keep equal image/text bands. This uses actual width and font scale,
     * never rewrites the caption or speech, and is recomputed for each page.
     */
    fun gridLabelFraction(views: List<TextView>): Float {
        val visible = views.filter { it.visibility == View.VISIBLE && it.text.isNotBlank() && it.width > 0 }
        val threeLines = visible.any { view ->
            val width = view.width - view.compoundPaddingLeft - view.compoundPaddingRight
            if (width <= 0) false else {
                val text = (view.transformationMethod?.getTransformation(view.text, view) ?: view.text).toString()
                val paint = TextPaint(view.paint).apply { textSize = 6f * view.resources.displayMetrics.scaledDensity }
                @Suppress("DEPRECATION")
                val layout = StaticLayout(text, paint, width, Layout.Alignment.ALIGN_CENTER, 1f, 0f, false)
                layout.lineCount > 2
            }
        }
        val lines = if (threeLines) 3 else 2
        views.forEach { if (it.maxLines != lines) it.maxLines = lines }
        return if (threeLines) .46f else LABEL_FRACTION
    }

    /** One font size for the entire visible group, respecting real bounds and font scale.
     * Whole words must fit independently, so Android never has to split a word. */
    fun fitGroup(views: List<TextView>, maximumSp: Float) {
        val visible = views.filter { it.visibility == View.VISIBLE && it.text.isNotBlank() && it.width > 0 && it.height > 0 }
        if (visible.isEmpty()) return
        val scale = visible.first().resources.displayMetrics.scaledDensity
        var size = maximumSp * scale
        // The normal minimum must never force an unbroken word outside its cell.
        // Fit that word first (including explicit hyphens), then keep one size for
        // the whole visible page. Persisted captions and accessibility text stay intact.
        val floor = visible.fold(6f * scale) { limit, view ->
            val width = view.width - view.compoundPaddingLeft - view.compoundPaddingRight
            if (width <= 0) limit else {
                val text = (view.transformationMethod?.getTransformation(view.text, view) ?: view.text).toString()
                val paint = TextPaint(view.paint).apply { textSize = limit }
                val longest = text.split(Regex("\\s+")).maxOfOrNull { paint.measureText(it) } ?: 0f
                if (longest > width) (limit * width / longest - .5f).coerceAtLeast(1f) else limit
            }
        }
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


    val ink = Color.rgb(24, 42, 59)
    val background = Color.rgb(244, 247, 251)
    val muted = Color.rgb(68, 87, 105)
    fun dp(c: Context, value: Int) = (value * c.resources.displayMetrics.density + 0.5f).toInt()
    fun accent(category: String?) = Color.parseColor(when (category) {
        "learning" -> "#235FA6"
        "languages" -> "#5C4596"
        "speech" -> "#006B70"
        "access" -> "#7A4B18"
        "usage" -> "#465A76"
        "games" -> "#316D3B"
        "drawing" -> "#8A3D65"
        "mirror" -> "#156879"
        "modules" -> "#605138"
        "patient" -> "#235FA6"
        "communicator" -> "#316D3B"
        "icons" -> "#8A3D65"
        "calls" -> "#5C4596"
        "callAccept" -> "#1B7D37"
        "callEnd" -> "#B3261E"
        "orientation" -> "#156879"
        "backup" -> "#605138"
        "advanced" -> "#465A76"
        "exit" -> "#873939"
        else -> "#235FA6"
    })
    fun text(view: TextView, heading: Boolean = false) {
        view.setTextColor(ink)
        view.setLineSpacing(dp(view.context, 3).toFloat(), 1f)
        if (heading) {
            view.setTypeface(view.typeface, Typeface.BOLD)
            view.isAccessibilityHeadingCompat()
        }
    }
    /** Patient actions retain case (e.g. learning letters) and wrap whole words. */
    fun patientButton(view: Button) {
        button(view)
        // Some activities supply their own weighted LayoutParams. Keep the visual
        // gap inside the drawable so those layouts cannot discard shared margins.
        val padding = intArrayOf(view.paddingLeft, view.paddingTop, view.paddingRight, view.paddingBottom)
        view.background = android.graphics.drawable.InsetDrawable(view.background, 0, dp(view.context, 4), 0, dp(view.context, 4))
        view.setPadding(padding[0], padding[1], padding[2], padding[3])
        view.textSize = 21f
        view.gravity = Gravity.CENTER
        view.setTypeface(Typeface.create("sans-serif", Typeface.BOLD))
        view.minHeight = dp(view.context, 64)
        view.ellipsize = null
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            view.breakStrategy = Layout.BREAK_STRATEGY_SIMPLE
            view.hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
        }
    }
    private fun TextView.isAccessibilityHeadingCompat() {
        if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }
    /** Picture-only patient action. Uses the measured card width, not a tiny fixed icon.
     * The drawable preserves its own aspect ratio; no source bitmap is changed.
     */
    fun pictureAction(view: Button, picture: android.graphics.drawable.Drawable) {
        view.text = ""
        view.textSize = 0f // An empty scaled text line must not reserve half the card.
        view.setPadding(dp(view.context, 8), dp(view.context, 12), dp(view.context, 8), dp(view.context, 12))
        view.minHeight = dp(view.context, 152)
        view.minimumHeight = view.minHeight
        view.compoundDrawablePadding = 0
        val height = dp(view.context, 128)
        fun resize() {
            val width = (view.width - view.paddingLeft - view.paddingRight).coerceAtLeast(1)
            if (picture.bounds.width() == width && picture.bounds.height() == height) return
            picture.setBounds(0, 0, width, height)
            view.setCompoundDrawables(null, picture, null, null)
        }
        view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> resize() }
        picture.setBounds(0, 0, 1, height)
        view.setCompoundDrawables(null, picture, null, null)
    }
    fun button(view: Button, category: String? = null, pending: Boolean = false, primary: Boolean = false) {
        val c = view.context
        val color = accent(category)
        view.isAllCaps = false
        view.textSize = 18f
        view.minHeight = dp(c, 64)
        view.minimumHeight = dp(c, 64)
        view.setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14))
        view.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        view.setTextColor(ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
            intArrayOf(Color.rgb(104, 119, 133), if (primary) Color.WHITE else ink)))
        view.setLineSpacing(dp(c, 3).toFloat(), 1f)
        view.setTypeface(view.typeface, if (primary || pending) Typeface.BOLD else Typeface.NORMAL)
        val shape = GradientDrawable().apply {
            cornerRadius = dp(c, 14).toFloat()
            setColor(if (primary) color else Color.WHITE)
            setStroke(dp(c, if (pending) 3 else 1), if (category != null || pending) color else Color.rgb(195, 207, 220))
        }
        view.backgroundTintList = null
        val disabled = GradientDrawable().apply {
            cornerRadius = dp(c, 14).toFloat()
            setColor(Color.rgb(228, 234, 240))
            setStroke(dp(c, 1), Color.rgb(195, 207, 220))
        }
        val states = android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), disabled)
            addState(intArrayOf(), shape)
        }
        view.background = RippleDrawable(ColorStateList.valueOf(Color.argb(35, 35, 95, 166)), states, null)
        view.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(c, 8) }
        if (category != null) {
            val resource = when (category) {
                "learning" -> android.R.drawable.ic_menu_edit
                "languages" -> android.R.drawable.ic_menu_sort_alphabetically
                "speech" -> android.R.drawable.ic_btn_speak_now
                "access" -> android.R.drawable.ic_menu_manage
                "usage" -> android.R.drawable.ic_menu_recent_history
                "games" -> android.R.drawable.ic_menu_compass
                "drawing" -> android.R.drawable.ic_menu_edit
                "mirror" -> android.R.drawable.ic_menu_camera
                else -> android.R.drawable.ic_menu_agenda
            }
            val icon = c.getDrawable(resource)?.mutate()
            icon?.setTintList(ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                intArrayOf(Color.rgb(104, 119, 133), if (primary) Color.WHITE else color)))
            icon?.setBounds(0, 0, dp(c, 28), dp(c, 28))
            view.setCompoundDrawablesRelative(icon, null, null, null)
            view.compoundDrawablePadding = dp(c, 14)
        }
    }

}
