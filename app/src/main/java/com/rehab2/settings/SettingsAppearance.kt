package com.rehab2.settings

import android.content.Context
import android.widget.Button
import android.widget.TextView
import com.rehab2.ui.RehabDesign

/** Compatibility facade: every settings surface shares the central design system. */
object SettingsAppearance {
    val ink get() = RehabDesign.ink
    val background get() = RehabDesign.background
    val muted get() = RehabDesign.muted
    fun dp(c:Context,value:Int) = RehabDesign.dp(c,value)
    fun accent(category:String?) = RehabDesign.accent(category)
    fun text(view:TextView,heading:Boolean=false) = RehabDesign.text(view,heading)
    fun button(view:Button,category:String?=null,pending:Boolean=false,primary:Boolean=false) = RehabDesign.button(view,category,pending,primary)
}
