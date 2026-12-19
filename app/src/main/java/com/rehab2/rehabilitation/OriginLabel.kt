package com.rehab2.rehabilitation

import android.view.View
import android.view.ViewTreeObserver
import android.widget.TextView
import com.rehab2.settings.L10n

/** Keep the existing title and controls. Relabel on expiry, including the
 * first frame after sleep (Handler deadlines alone use awake time). */
internal fun TextView.bindOrigin(profile:String,title:String,professional:Boolean=false) {
    val label=this
    val binding=object:View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener, Runnable {
        private var shown=""
        override fun run(){
            label.removeCallbacks(this)
            shown=ChoiceOrigin.current(profile)
            val role=if(professional)L10n.text("origin."+shown,L10n.professional(label.context))
                else L10n.uiText(label.context,"origin."+shown)
            label.text=title+" · "+role
            if(label.isAttachedToWindow && shown!="unknown")
                label.postDelayed(this,ChoiceOrigin.remainingMs(profile).coerceAtLeast(1L))
        }
        override fun onPreDraw():Boolean {
            if(shown!=ChoiceOrigin.current(profile))run()
            return true
        }
        override fun onViewAttachedToWindow(v:View){
            v.viewTreeObserver.addOnPreDrawListener(this)
            run()
        }
        override fun onViewDetachedFromWindow(v:View){
            v.removeCallbacks(this)
            if(v.viewTreeObserver.isAlive)v.viewTreeObserver.removeOnPreDrawListener(this)
        }
    }
    addOnAttachStateChangeListener(binding)
    if(isAttachedToWindow)binding.onViewAttachedToWindow(this) else binding.run()
}
