package com.rehab2

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.calls.*
import org.json.JSONObject

/** Full-screen ringing surface; no camera/microphone until explicit acceptance. */
class CallIncomingActivity:com.rehab2.settings.LocalizedActivity(){
    private fun t(k:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(this,k,*args)
    private val handler=Handler(Looper.getMainLooper())
    private var done=false
    private var accepting=false
    private var ringtone:android.media.Ringtone?=null
    private lateinit var id:String
    private lateinit var status:TextView
    private lateinit var accept:Button
    private var offer:JSONObject?=null
    private lateinit var portrait:ImageView
    private var portraitStarted=false
    private val refresh=object:Runnable{override fun run(){
        if(done||accepting)return
        Thread{val r=runCatching{CallNetwork.request(this@CallIncomingActivity,"poll",JSONObject().put("id",id))}.getOrNull()
            runOnUiThread{
                if(done||isFinishing)return@runOnUiThread
                val role=if(CallNetwork.peer(this@CallIncomingActivity))"peer" else "patient"
                if(r==null){status.text=t("call.checkConnection");accept.isEnabled=false}
                else if(r.optString("id")!=id||r.optString("state")!="ringing"||r.optString("caller")==role){close();return@runOnUiThread}
                else {
                    val contact=runCatching{CallContactStore.contacts(this@CallIncomingActivity).firstOrNull{CallNetwork.key(this@CallIncomingActivity,it)==r.optString("contact")}}.getOrNull()
                    if(role=="patient"&&contact?.incoming!=true){close();return@runOnUiThread}
                    offer=r;status.text=t("call.incoming")+"\n"+CallIdentity.remote(this@CallIncomingActivity,r.optString("contact"),r);accept.isEnabled=true
                    if(!portraitStarted){portraitStarted=true;val owner=CallContactStore.patient(this@CallIncomingActivity)
                        Thread {fun displayCached(){val bitmap=runCatching{
                            CallPortrait.remote(this@CallIncomingActivity,owner,r.optString("contact"))?.let{file->
                                val b=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true};android.graphics.BitmapFactory.decodeFile(file.path,b);var sample=1
                                while(b.outWidth/sample>512||b.outHeight/sample>512)sample*=2
                                android.graphics.BitmapFactory.decodeFile(file.path,android.graphics.BitmapFactory.Options().apply{inSampleSize=sample})}
                        }.getOrNull();runOnUiThread{if(!done&&!isFinishing&&owner==CallContactStore.patient(this@CallIncomingActivity)){if(bitmap!=null)portrait.setImageBitmap(bitmap) else portrait.setImageResource(android.R.drawable.ic_menu_myplaces)} else bitmap?.recycle()}}
                            displayCached();if(CallNetwork.peer(this@CallIncomingActivity)&&runCatching{CallNetwork.request(this@CallIncomingActivity,"status")}.isSuccess)displayCached()
                        }.start()
                    }
                    if(intent.getBooleanExtra("accept",false)){intent.removeExtra("accept");answer()}
                }
                handler.postDelayed(this,2000)
            }
        }.start()
    }}
    override fun onCreate(state:Bundle?){
        super.onCreate(state);id=intent.getStringExtra("callId").orEmpty()
        if(!id.matches(Regex("[a-f0-9]{48}"))||!CallNetwork.enabled(this)){finish();return}
        CallPush.presentedId=id
        androidx.core.app.NotificationManagerCompat.from(this).cancel(id.hashCode())
        ringtone=runCatching{android.media.RingtoneManager.getRingtone(this,android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)).also{
            if(android.os.Build.VERSION.SDK_INT>=28)it.isLooping=true
            it.play()
        }}.getOrNull()
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,60,24,24)}
        status=TextView(this).apply{text=t("call.checkCall");textSize=28f};root.addView(status)
        portrait=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription=t("call.peer");setImageResource(android.R.drawable.ic_menu_myplaces)};root.addView(portrait,LinearLayout.LayoutParams(-1,(resources.displayMetrics.heightPixels*0.25).toInt()))
        accept=Button(this).apply{text=t("call.accept");textSize=24f;setTextColor(android.graphics.Color.WHITE);backgroundTintList=android.content.res.ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(android.graphics.Color.DKGRAY,android.graphics.Color.rgb(27,125,55)));isEnabled=false;minHeight=120;setOnClickListener{answer()}};root.addView(accept)
        root.addView(Button(this).apply{text=t("call.decline");textSize=24f;setTextColor(android.graphics.Color.WHITE);backgroundTintList=android.content.res.ColorStateList.valueOf(android.graphics.Color.rgb(179,38,30));minHeight=120;setOnClickListener{CallPushWork.schedule(this@CallIncomingActivity,"decline",this@CallIncomingActivity.id);close()}})
        setContentView(root);handler.post(refresh);handler.postDelayed({close()},45000)
    }
    private fun answer(){
        val r=offer?:return;if(done||accepting)return
        if(!CallNetwork.mediaPermissions(this))return
        accepting=true;accept.isEnabled=false
        Thread{val result=runCatching{CallNetwork.request(this,"accept",JSONObject().put("id",id).put("contact",r.optString("contact")))}
            runOnUiThread{
                if(done||isFinishing){if(result.getOrNull()?.optBoolean("accepted")==true)Thread{runCatching{CallNetwork.request(this,"end",JSONObject().put("id",id).put("contact",r.optString("contact")))}}.start();return@runOnUiThread}
                if(result.getOrNull()?.optBoolean("accepted")!=true){status.text=t("call.unavailable");accepting=false;handler.post(refresh);return@runOnUiThread}
                CallPush.cancel(this,id);ringtone?.stop();done=true;handler.removeCallbacksAndMessages(null)
                val role=if(CallNetwork.peer(this))"peer" else "patient"
                CallNetwork.begin(this,CallNetwork.Active(id,r.optString("contact"),CallIdentity.remote(this,r.optString("contact"),r),r.optString("caller"),role,CallContactStore.patient(this),r.optString("language","sl")))
                finish()
            }
        }.start()
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray){super.onRequestPermissionsResult(code,permissions,results);if(code==854&&results.isNotEmpty()&&results.all{it==android.content.pm.PackageManager.PERMISSION_GRANTED})answer()}
    private fun close(){if(done)return;done=true;handler.removeCallbacksAndMessages(null);if(::id.isInitialized)CallPush.cancel(this,id);finish()}
    override fun onNewIntent(value:android.content.Intent){
        super.onNewIntent(value)
        if(value.getStringExtra("callId")!=id){close();startActivity(value);return}
        if(value.getStringExtra("callId")==id && value.getBooleanExtra("accept",false)){
            intent=value
            if(offer!=null){intent.removeExtra("accept");answer()}
        }
    }
    override fun onDestroy(){handler.removeCallbacksAndMessages(null);ringtone?.stop();if(::id.isInitialized&&CallPush.presentedId==id)CallPush.presentedId=null;done=true;super.onDestroy()}
}
