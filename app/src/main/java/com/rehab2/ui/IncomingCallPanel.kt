package com.rehab2.ui

import android.content.Context
import android.widget.*

/** Shared presentation only. The caller retains permission, signalling and lifecycle ownership. */
object IncomingCallPanel {
    data class Views(val root: LinearLayout, val status: TextView, val portrait: ImageView,
                     val accept: Button, val decline: Button)

    fun create(context: Context, initialStatus: String, peerLabel: String,
               acceptLabel: String, declineLabel: String): Views {
        val padding = RehabDesign.dp(context, 12)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
            setBackgroundColor(RehabDesign.background)
        }
        val content = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val status = TextView(context).apply {
            text = initialStatus; textSize = 26f; RehabDesign.text(this, true)
            setPadding(0, 0, 0, padding)
        }
        content.addView(status)
        val portrait = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = peerLabel
            setImageResource(android.R.drawable.ic_menu_myplaces)
        }
        content.addView(portrait, LinearLayout.LayoutParams(-1,
            minOf(RehabDesign.dp(context, 240), (context.resources.displayMetrics.heightPixels * .25f).toInt())))
        root.addView(ScrollView(context).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        fun action(label: String, category: String) = Button(context).apply {
            text = label; RehabDesign.button(this, category, primary = true)
            gravity = android.view.Gravity.CENTER
            // Text already identifies these two critical actions.
            setCompoundDrawablesRelative(null, null, null, null)
            textSize = 24f
            root.addView(this)
        }
        val accept = action(acceptLabel, "callAccept").apply { isEnabled = false }
        return Views(root, status, portrait, accept, action(declineLabel, "callEnd"))
    }
}
