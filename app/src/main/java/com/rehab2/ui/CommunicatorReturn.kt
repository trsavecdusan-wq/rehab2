package com.rehab2.ui

import android.app.Activity
import android.widget.*

object CommunicatorReturn {
    fun title(a:Activity)=com.rehab2.settings.L10n.uiText(a,"p005.back")
    fun button(a:Activity,action:()->Unit)=Button(a).apply {
        text="⬅  🏠";contentDescription=title(a)
        setBackgroundColor(0xff13665e.toInt())
        setTextColor(android.graphics.Color.WHITE)
        minHeight=(60*resources.displayMetrics.density).toInt()
        textSize=30f
        setOnClickListener{action()}
    }
    fun shell(a:Activity,content:android.view.View,action:()->Unit)=LinearLayout(a).apply{
        orientation=LinearLayout.VERTICAL
        addView(button(a,action),LinearLayout.LayoutParams(-1,-2))
        addView(content,LinearLayout.LayoutParams(-1,0,1f))
    }
}
