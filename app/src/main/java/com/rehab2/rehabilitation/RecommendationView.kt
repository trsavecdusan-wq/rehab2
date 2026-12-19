package com.rehab2.rehabilitation

import android.view.View

/** Check an in-memory ticket only while this panel is attached. Clicks check it
 * independently. No database polling or work after the panel is gone. */
internal fun View.watchRecommendation(current:()->Boolean,withdraw:()->Unit){
    val view=this
    view.post(object:Runnable{
        override fun run(){
            if(!view.isAttachedToWindow)return
            if(!current())withdraw() else view.postDelayed(this,250L)
        }
    })
}
