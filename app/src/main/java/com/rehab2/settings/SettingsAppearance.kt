package com.rehab2.settings

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Presentation only: does not read settings, grant access, or persist a value. */
object SettingsAppearance {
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
    private fun TextView.isAccessibilityHeadingCompat() {
        if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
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
        view.setTextColor(if (primary) Color.WHITE else ink)
        view.setLineSpacing(dp(c, 3).toFloat(), 1f)
        view.setTypeface(view.typeface, if (primary || pending) Typeface.BOLD else Typeface.NORMAL)
        val shape = GradientDrawable().apply {
            cornerRadius = dp(c, 14).toFloat()
            setColor(if (primary) color else Color.WHITE)
            setStroke(dp(c, if (pending) 3 else 1), if (category != null || pending) color else Color.rgb(195, 207, 220))
        }
        view.backgroundTintList = null
        view.background = RippleDrawable(ColorStateList.valueOf(Color.argb(35, 35, 95, 166)), shape, null)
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
            icon?.setTint(if (primary) Color.WHITE else color)
            icon?.setBounds(0, 0, dp(c, 28), dp(c, 28))
            view.setCompoundDrawablesRelative(icon, null, null, null)
            view.compoundDrawablePadding = dp(c, 14)
        }
    }
}
