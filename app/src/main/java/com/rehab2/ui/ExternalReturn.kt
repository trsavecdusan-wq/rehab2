package com.rehab2.ui

import android.app.Activity
import android.content.*
import android.view.*
import android.widget.Button
import android.os.Build
import android.provider.Settings

/** Only attached for a launch that passed the catalogue or kiosk allow-list. */
object ExternalReturn {
    private var cleanup:(()->Unit)?=null
    fun hide(){cleanup?.invoke();cleanup=null}
    fun show(a:Activity,pkg:String){
        hide()
        if(Build.VERSION.SDK_INT<26 || !Settings.canDrawOverlays(a))return
        val c=a.applicationContext
        val wm=c.getSystemService(WindowManager::class.java)
        val density=c.resources.displayMetrics.density
        val p=WindowManager.LayoutParams((148*density).toInt(),(52*density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            android.graphics.PixelFormat.TRANSLUCENT)
        p.gravity=Gravity.TOP or Gravity.START
        val view=Button(c).apply{
            text=CommunicatorReturn.title(a);textSize=11f;maxLines=2
            setPadding(4,0,4,0);setBackgroundColor(0xe813665e.toInt());setTextColor(-1)
            setOnClickListener{
                hide()
                val pause=android.view.KeyEvent.KEYCODE_MEDIA_PAUSE
                for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP))
                    runCatching{c.sendOrderedBroadcast(Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg).putExtra(Intent.EXTRA_KEY_EVENT,KeyEvent(action,pause)),null)}
                runCatching{a.startActivity(Intent(a,com.rehab2.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))}
            }
            setOnLongClickListener{hide();true}
        }
        var x=0f;var y=0f;var dragged=false
        view.setOnTouchListener{v,e->
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{x=e.rawX-p.x;y=e.rawY-p.y;dragged=false}
                MotionEvent.ACTION_MOVE->{
                    if(kotlin.math.abs(e.rawX-x-p.x)>8*density || kotlin.math.abs(e.rawY-y-p.y)>8*density)dragged=true
                    if(dragged){
                        v.cancelLongPress()
                        p.x=(e.rawX-x).toInt().coerceIn(0,(c.resources.displayMetrics.widthPixels-p.width).coerceAtLeast(0))
                        p.y=(e.rawY-y).toInt().coerceIn(0,(c.resources.displayMetrics.heightPixels-p.height).coerceAtLeast(0))
                        runCatching{wm.updateViewLayout(v,p)}
                    }
                }
                MotionEvent.ACTION_UP->if(dragged){v.isPressed=false;return@setOnTouchListener true}
            };false
        }
        val screen=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){hide()}}
        cleanup={runCatching{wm.removeViewImmediate(view)};runCatching{c.unregisterReceiver(screen)};Unit}
        runCatching{
            c.registerReceiver(screen,IntentFilter(Intent.ACTION_SCREEN_OFF))
            wm.addView(view,p)
        }.onFailure{hide()}
    }
}
