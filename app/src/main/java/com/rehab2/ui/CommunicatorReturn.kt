package com.rehab2.ui

import android.app.Activity
import android.widget.*

/** Preserve the spoken name while keeping the picture usable without reading. */
fun pictureCaption(view:TextView,symbol:String,caption:String,size:Int=32){
    view.contentDescription=caption
    view.gravity=android.view.Gravity.CENTER
    view.setAllCaps(false)
    view.setSingleLine(false)
    view.maxLines=2
    view.ellipsize=android.text.TextUtils.TruncateAt.END
    view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,11f)
    view.text=android.text.SpannableString(symbol+"\n"+caption).apply{
        setSpan(android.text.style.AbsoluteSizeSpan(size,true),0,symbol.length,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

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
