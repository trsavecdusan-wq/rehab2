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
        val p=WindowManager.LayoutParams((228*density).toInt(),(84*density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            android.graphics.PixelFormat.TRANSLUCENT)
        p.gravity=Gravity.BOTTOM or (if(CommunicatorReturn.left(a)) Gravity.LEFT else Gravity.RIGHT)
        val view=Button(c).apply{
            text="⬅  🏠";contentDescription=CommunicatorReturn.title(a);textSize=34f;maxLines=1
            setPadding(4,0,4,0);setBackgroundColor(0xe813665e.toInt());setTextColor(-1)
            setOnClickListener{
                hide()
                val pause=android.view.KeyEvent.KEYCODE_MEDIA_PAUSE
                for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP))
                    runCatching{c.sendOrderedBroadcast(Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg).putExtra(Intent.EXTRA_KEY_EVENT,KeyEvent(action,pause)),null)}
                runCatching{a.startActivity(Intent(a,com.rehab2.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))}
            }
            isLongClickable=false
        }
        view.setOnTouchListener{v,e->
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->v.isPressed=true
                MotionEvent.ACTION_UP->{
                    v.isPressed=false
                    if(e.x>=0 && e.y>=0 && e.x<v.width && e.y<v.height)v.performClick()
                }
                MotionEvent.ACTION_CANCEL->v.isPressed=false
            }
            true
        }
        val screen=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){hide()}}
        cleanup={runCatching{wm.removeViewImmediate(view)};runCatching{c.unregisterReceiver(screen)};Unit}
        runCatching{
            c.registerReceiver(screen,IntentFilter(Intent.ACTION_SCREEN_OFF))
            wm.addView(view,p)
        }.onFailure{hide()}
    }
}
