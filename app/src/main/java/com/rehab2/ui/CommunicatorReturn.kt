package com.rehab2.ui

import android.app.Activity
import android.widget.*

object CommunicatorReturn {
    fun title(a:Activity)=when(com.rehab2.settings.L10n.ui(a)){
        "uk"->"НАЗАД ДО КОМУНІКАТОРА"
        "sl"->"NAZAJ V KOMUNIKATOR"
        else->com.rehab2.settings.L10n.uiText(a,"ui.back")
    }
    fun button(a:Activity,action:()->Unit)=Button(a).apply {
        text=title(a)
        setBackgroundColor(0xff13665e.toInt())
        setTextColor(android.graphics.Color.WHITE)
        minHeight=(60*resources.displayMetrics.density).toInt()
        textSize=19f
        setOnClickListener{action()}
    }
    fun shell(a:Activity,content:android.view.View,action:()->Unit)=LinearLayout(a).apply{
        orientation=LinearLayout.VERTICAL
        addView(button(a,action),LinearLayout.LayoutParams(-1,-2))
        addView(content,LinearLayout.LayoutParams(-1,0,1f))
    }
}
