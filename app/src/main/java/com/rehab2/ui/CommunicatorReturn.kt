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
        maxLines=1
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this,16,30,1,android.util.TypedValue.COMPLEX_UNIT_DIP)
        setOnClickListener{action()}
    }
    fun left(a:Activity):Boolean {
        val profile=com.rehab2.patient.PatientProfileStore.load(a)
        return profile.controlsSide.takeIf { it=="left" || it=="right" }?.let { it=="left" }
            ?: (profile.controlHand=="left")
    }
    fun bar(a:Activity,actions:List<android.view.View> = emptyList(),exit:()->Unit)=LinearLayout(a).apply {
        orientation=LinearLayout.HORIZONTAL
        layoutDirection=android.view.View.LAYOUT_DIRECTION_LTR
        val onLeft=left(a)
        gravity=if(onLeft)android.view.Gravity.LEFT else android.view.Gravity.RIGHT
        val controls=listOf(button(a,exit))+actions
        val width=(112*resources.displayMetrics.density).toInt()
        weightSum=controls.size.toFloat()
        for(control in if(onLeft)controls else controls.reversed()){
            control.minimumWidth=0
            control.setPadding(0,0,0,0)
            addView(control,LinearLayout.LayoutParams(0,-1,1f))
        }
        layoutParams=LinearLayout.LayoutParams(-1,(72*resources.displayMetrics.density).toInt())
        // Keep all actions in the near corner, including on wide screens.
        addOnLayoutChangeListener { _,l,_,r,_,_,_,_,_ ->
            val w=minOf(width,(r-l)/controls.size)
            if(w>0)for(control in controls)if(control.layoutParams.width!=w){
                control.layoutParams=LinearLayout.LayoutParams(w,-1)
            }
        }
    }
    fun shell(a:Activity,content:android.view.View,action:()->Unit)=LinearLayout(a).apply{
        orientation=LinearLayout.VERTICAL
        addView(content,LinearLayout.LayoutParams(-1,0,1f))
        addView(bar(a,exit=action))
    }
}

fun fitStatus(root:android.view.View){
        for(id in intArrayOf(com.rehab2.R.id.txtStatusDay,com.rehab2.R.id.txtStatusDate,com.rehab2.R.id.txtStatusYearTime,com.rehab2.R.id.txtStatusWeather,
            com.rehab2.R.id.txtStatusBatteryNetwork,com.rehab2.R.id.txtStatusSpeed,com.rehab2.R.id.txtStatusTodayDistance)){
            val v=root.findViewById<TextView>(id)
            val max=if(id==com.rehab2.R.id.txtStatusSpeed)24 else 16
            androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(v,8,max,1,android.util.TypedValue.COMPLEX_UNIT_DIP)
        }
}
