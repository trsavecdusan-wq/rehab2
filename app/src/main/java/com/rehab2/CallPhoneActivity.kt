package com.rehab2

import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*
import com.rehab2.calls.*
import com.rehab2.settings.L10n

/** One existing verified pairing. Home never fabricates another patient or online presence. */
class CallPhoneActivity:com.rehab2.settings.LocalizedActivity(){
    private fun t(k:String,vararg args:Pair<String,String>)=L10n.uiText(this,k,*args)
    private var requestedBinding:String?=null
    private val selectPhoto=registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()){ result->
        val binding=requestedBinding
        requestedBinding=null
        val uri=result.data?.data
        if(result.resultCode==RESULT_OK && uri?.scheme=="content" && binding!=null){
            window.decorView.post{
                if(foreground && !destroyed && !settingsOpen && CallNetwork.active==null)
                    GalleryExchange.send(this,binding,uri)
            }
        }
    }
    private var media:CallMediaView?=null;private var lobby:CallLobby?=null
    private lateinit var root:LinearLayout;private lateinit var host:FrameLayout
    private val optionalWindows=CallPrompts<android.app.Dialog>()
    internal fun rememberPrompt(window:android.app.Dialog){
        if(destroyed || CallNetwork.active!=null)window.dismiss() else optionalWindows.remember(window)
    }
    private var noticeOpen=false;private var settingsOpen=false;private var pageGeneration=0L
    private var destroyed=false;private var starting=false;private var foreground=false
    private val ink=0xff183344.toInt();private val green=0xff176845.toInt();private val paper=0xfff0f5f8.toInt()
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    private fun surface(color:Int,radius:Int=18)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat()}
    private fun button(parent:LinearLayout,label:String,action:()->Unit):Button=Button(this).apply{
        text=label;contentDescription=label;isAllCaps=false;textSize=18f;minHeight=dp(56)
        setTextColor(ink);background=surface(Color.WHITE);setPadding(dp(16),dp(10),dp(16),dp(10))
        layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)}
        setOnClickListener{action()};parent.addView(this)
    }
    private fun text(parent:LinearLayout,value:String,size:Float=18f)=TextView(this).apply{
        text=value;textSize=size;setTextColor(ink);setPadding(dp(8),dp(8),dp(8),dp(8));parent.addView(this)
    }
    private var recoveryRouted=false
    override fun onCreate(b:Bundle?){super.onCreate(if(com.rehab2.recovery.StartupRecovery.needed(this))null else b)
        recoveryRouted=com.rehab2.recovery.StartupRecovery.route(this);if(recoveryRouted)return
        settingsOpen=b?.getBoolean("phoneSettings",false)?:false
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(12),dp(16),dp(16))}
        host=FrameLayout(this);setContentView(host)
    }
    override fun onSaveInstanceState(out:Bundle){out.putBoolean("phoneSettings",settingsOpen);super.onSaveInstanceState(out)}
    override fun onResume(){super.onResume();if(recoveryRouted)return;com.rehab2.update.UpdateReturn.clear(this);com.rehab2.recovery.StartupRecovery.begin("calls");foreground=true;if(!CallNetwork.peer(this)){finish();return};render();lobby?.close();if(CallNetwork.enabled(this))lobby=CallLobby(this){render()};CallUpdates.check(this);com.rehab2.recovery.StartupRecovery.healthy(this)}
    override fun onPause(){com.rehab2.recovery.StartupRecovery.suspendWatch();foreground=false;lobby?.close();lobby=null;super.onPause()}
    override fun onStop(){if(media!=null){media?.close();media=null;CallNetwork.stop(this)};super.onStop()}
    override fun onDestroy(){destroyed=true;pageGeneration++;super.onDestroy()}
    override fun onNewIntent(i:Intent){super.onNewIntent(i);render()}
    override fun onBackPressed(){exitPhone()}
    private fun exitPhone(){
        if(media!=null){androidx.appcompat.app.AlertDialog.Builder(this).setMessage(t("call.confirmEnd")).setPositiveButton(t("call.end")){_,_->media?.close();media=null;CallNetwork.stop(this);render()}.setNegativeButton(t("call.cancel"),null).show();return}
        if(settingsOpen){settingsOpen=false;render();return}
        if(KioskPolicy.enabled(this)||KioskPolicy.home(this)){Toast.makeText(this,t("call.kioskExit"),Toast.LENGTH_LONG).show();return}
        finishAndRemoveTask()
    }
    private fun initialPermissions(){
        val p=getSharedPreferences("call_role",MODE_PRIVATE)
        if(p.getBoolean("initial_permissions_requested",false))return
        p.edit().putBoolean("initial_permissions_requested",true).apply()
        val permissions=mutableListOf(android.Manifest.permission.CAMERA,android.Manifest.permission.RECORD_AUDIO)
        if(android.os.Build.VERSION.SDK_INT>=33)permissions.add(android.Manifest.permission.POST_NOTIFICATIONS)
        val missing=permissions.filter{checkSelfPermission(it)!=android.content.pm.PackageManager.PERMISSION_GRANTED}
        if(missing.isNotEmpty())requestPermissions(missing.toTypedArray(),874)else CallPush.setup(this)
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray){
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==874)CallPush.setup(this)
    }
    private fun chooseLanguage(){
        val languages=L10n.supported()
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle(t("ui.interfaceLanguage"))
            .setSingleChoiceItems(languages.map{L10n.text("ui.languageName",it)}.toTypedArray(),languages.indexOf(L10n.ui(this))){dialog,i->
                L10n.setUi(this,languages[i]);dialog.dismiss();render()
            }.setNegativeButton(t("call.cancel"),null).show().also(::rememberPrompt)
    }
    private fun render(){
        if(media!=null||destroyed)return
        val generation=++pageGeneration
        (root.parent as? android.view.ViewGroup)?.removeView(root)
        host.removeAllViews();root.removeAllViews();host.setBackgroundColor(paper)
        val active=CallNetwork.active
        if(android.os.Build.VERSION.SDK_INT>=27)setShowWhenLocked(active!=null)
        if(active!=null){
            optionalWindows.clear{if(it.isShowing)it.dismiss()}
            // Dismissing a notice is not acknowledgement. It will be shown
            // again on return, and transcription remains off until confirmed.
            noticeOpen=false
            host.addView(root);media=CallMediaView(this,active){media?.close();media=null;CallNetwork.stop(this);render()};root.addView(media!!.view,LinearLayout.LayoutParams(-1,-1));return}
        val scroll=ScrollView(this).apply{isFillViewport=true;addView(root)}
        val actions=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            setPadding(dp(16),0,dp(16),dp(12))
        }
        if(settingsOpen)host.addView(scroll) else host.addView(LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
            addView(actions,LinearLayout.LayoutParams(-1,-2))
        },FrameLayout.LayoutParams(-1,-1))
        if(!CallTranscription.noticeShown(this)&&!noticeOpen){
            noticeOpen=true
            androidx.appcompat.app.AlertDialog.Builder(this).setTitle(t("call.transcription"))
                .setMessage(CallTranscription.notice(this)+"\n"+t("call.transcriptionDefault"))
                .setPositiveButton(t("call.ok")){_,_->
                    if(CallNetwork.active!=null || !foreground)return@setPositiveButton
                    if(!CallTranscription.markNoticeShown(this))Toast.makeText(this,t("call.noticeFailed"),Toast.LENGTH_LONG).show()
                    noticeOpen=false;render();initialPermissions()
                }.setCancelable(false).show().also(::rememberPrompt)
        }
        if(settingsOpen){settings();return}
        home(generation,actions)
        lobby?.refreshUi()
    }
    private fun home(generation:Long,actions:LinearLayout){
        val bar=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;root.addView(this)}
        text(bar,"REHAB",24f).layoutParams=LinearLayout.LayoutParams(0,-2,1f)
        button(bar,t("phone.flag")){chooseLanguage()}.apply{id=R.id.phoneLanguage;contentDescription=t("ui.interfaceLanguage");layoutParams=LinearLayout.LayoutParams(dp(60),dp(56))}
        bar.addView(ImageButton(this).apply{id=R.id.phoneSettings;contentDescription=t("phone.settings");setImageResource(R.drawable.phone_settings)
            scaleType=ImageView.ScaleType.FIT_CENTER;background=surface(Color.WHITE);setPadding(dp(16),dp(14),dp(16),dp(14))
            layoutParams=LinearLayout.LayoutParams(dp(60),dp(56)).apply{marginStart=dp(8)};setOnClickListener{settingsOpen=true;render()}})
        val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL;background=surface(Color.WHITE)
            setPadding(dp(12),dp(16),dp(12),dp(16));root.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(20)})}
        val portrait=ImageView(this).apply{id=R.id.phonePatientPhoto;scaleType=ImageView.ScaleType.FIT_CENTER;adjustViewBounds=true;contentDescription=t("phone.patientPhoto")
            setImageResource(android.R.drawable.ic_menu_myplaces);background=surface(0xffe6eef4.toInt());card.addView(this,LinearLayout.LayoutParams(-1,minOf(dp(220),(resources.displayMetrics.heightPixels*.22).toInt())))}
        val name=text(card,CallIdentity.remote(this),24f).apply{id=R.id.phonePatientName;gravity=Gravity.CENTER}
        val status=text(card,t("phone.checking"),16f).apply{id=R.id.phoneConnectionStatus;gravity=Gravity.CENTER;accessibilityLiveRegion=android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE}
        // Keep the primary action reachable when large text makes the identity/status scroll.
        val call=button(actions,t("phone.startCall")){}.apply{id=R.id.phoneStartCall;minHeight=dp(88);textSize=25f;setTextColor(Color.WHITE)
            setSingleLine(false);maxLines=2
            background=surface(green);isEnabled=false;alpha=.55f
            setCompoundDrawablesWithIntrinsicBounds(R.drawable.phone_video_call,0,0,0);compoundDrawablePadding=dp(12)}
        val missed=LinearLayout(this).apply{id=R.id.missedCalls;orientation=LinearLayout.VERTICAL;root.addView(this)}
        text(missed,t("call.history"),16f)
        button(root,"🔔 "+t("phone.notifications")){
            val enabled=androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()
            androidx.appcompat.app.AlertDialog.Builder(this).setTitle(t("phone.notifications"))
                .setMessage(t(if(enabled)"phone.notificationsEnabled" else "phone.notificationsDisabled"))
                .setPositiveButton(t("call.background")){_,_->CallPush.setup(this)}.setNegativeButton(t("call.close"),null).show().also(::rememberPrompt)
        }.apply{id=R.id.phoneNotifications}
        val bottom=LinearLayout(this).apply{root.addView(this)}
        button(bottom,"↻ "+t("call.refresh")){render()}.apply{layoutParams=LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(6);topMargin=dp(12)}}
        button(bottom,"‹ "+t("call.exit")){exitPhone()}.apply{id=R.id.phoneExit;layoutParams=LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(6);topMargin=dp(12)}}
        fun credential()=runCatching{com.rehab2.aac.LiveBackend.deviceToken(this)}.getOrDefault("")
        val binding=credential()
        fun current()=foreground&&!destroyed&&!isFinishing&&generation==pageGeneration&&CallNetwork.active==null&&binding==credential()
        fun loadPortrait(){Thread{
            val bitmap=runCatching{CallPortrait.remote(this,CallContactStore.patient(this),"")?.let{file->
                val options=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true};android.graphics.BitmapFactory.decodeFile(file.path,options)
                if(file.length()>1024*1024||options.outWidth !in 1..256||options.outHeight !in 1..256)null else android.graphics.BitmapFactory.decodeFile(file.path)
            }}.getOrNull()
            runOnUiThread{if(current()){if(bitmap!=null)portrait.setImageBitmap(bitmap);name.text=CallIdentity.remote(this)}else bitmap?.recycle()}
        }.start()}
        loadPortrait()
        Thread{val response=runCatching{CallNetwork.request(this,"status")}.getOrNull();runOnUiThread{
            if(!current())return@runOnUiThread
            val ready=response?.optBoolean("approved")==true&&response.optBoolean("canCall")
            status.text=when{response==null->t("phone.unavailable");!response.optBoolean("approved")->t("call.awaitingApproval","code" to response.optString("confirmation"))
                ready->t("phone.ready");else->t("phone.incomingOnly")}
            if(ready && android.os.Build.VERSION.SDK_INT>=24 && response?.optBoolean("galleryExchange")==true){
                button(root,t("gallery.exchange.send")){
                    if(current() && requestedBinding==null){
                        val selectedBinding=GalleryExchange.bindingId(this)
                        if(selectedBinding.isBlank()||!current())return@button
                        requestedBinding=selectedBinding
                        runCatching {selectPhoto.launch(Intent(Intent.ACTION_GET_CONTENT).apply{
                            type="image/*";addCategory(Intent.CATEGORY_OPENABLE);putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                        })}.onFailure{requestedBinding=null;Toast.makeText(this,t("gallery.exchange.failed"),Toast.LENGTH_LONG).show()}
                    }
                }
            }
            call.isEnabled=ready&&!starting;call.alpha=if(call.isEnabled)1f else .55f;loadPortrait()
        }}.start()
        call.setOnClickListener{
            if(starting||!current()||!CallNetwork.mediaPermissions(this))return@setOnClickListener
            starting=true;call.isEnabled=false;call.alpha=.55f;status.text=t("phone.starting")
            Thread{val result=runCatching{
                val value=CallNetwork.request(this,"start")
                require(value.getString("id").matches(Regex("[a-f0-9]{48}"))&&value.getString("caller")=="peer")
                CallNetwork.Active(value.getString("id"),"",CallIdentity.remote(this),"peer","peer",CallContactStore.patient(this),value.optString("language","sl"))
            };runOnUiThread{
                starting=false
                result.fold({value->when(PhoneStartPolicy.decide(value.id,binding==credential(),current(),CallNetwork.active?.id)){
                    PhoneStartPolicy.Action.OPEN->{CallNetwork.active=value;settingsOpen=false;render()}
                    PhoneStartPolicy.Action.END_STALE->{Thread{runCatching{CallNetwork.request(this,"end",org.json.JSONObject().put("id",value.id))}}.start();if(foreground&&!destroyed&&!isFinishing&&media==null)render()}
                    PhoneStartPolicy.Action.KEEP_ACTIVE,PhoneStartPolicy.Action.IGNORE->Unit
                }},{if(current()){call.isEnabled=true;call.alpha=1f;status.text=t("call.startFailed")}
                    else if(foreground&&!destroyed&&!isFinishing&&media==null)render()})
            }}.start()
        }
    }
    private fun settings(){
        button(root,"‹ "+t("phone.backHome")){settingsOpen=false;render()}.id=R.id.phoneBackHome
        text(root,t("phone.settings"),26f)
        button(root,t("ui.interfaceLanguage")+": "+t("ui.languageName")){chooseLanguage()}
        button(root,t("diagnostics.title")){startActivity(Intent(this,CallDiagnosticsActivity::class.java))}
        if (com.rehab2.workspace.WorkspaceActivity.available(this)) {
            button(root,t("workspace.title")) { startActivity(Intent(this, com.rehab2.workspace.WorkspaceActivity::class.java)) }
        }
        button(root,t("call.privacyAndTranscript")){androidx.appcompat.app.AlertDialog.Builder(this).setTitle(t("call.privacy")).setMessage(CallTranscription.notice(this)).setPositiveButton(t("call.close"),null).show().also(::rememberPrompt)}
        button(root,t("call.background")){CallPush.setup(this)}
        button(root,t("call.update")){CallUpdates.check(this,true)}
        root.addView(Switch(this).apply{
            text=t("call.automaticTranscript");textSize=18f;setTextColor(ink);minHeight=dp(64);isChecked=CallTranscription.enabled(this@CallPhoneActivity)
            setOnCheckedChangeListener{_,checked->if(!CallTranscription.save(this@CallPhoneActivity,checked)){Toast.makeText(this@CallPhoneActivity,t("call.settingFailed"),Toast.LENGTH_LONG).show();render()}}
        })
        val preferences=getSharedPreferences("call_role",MODE_PRIVATE)
        root.addView(Switch(this).apply{
            text=t("call.showSymbols");textSize=18f;setTextColor(ink);minHeight=dp(64);isChecked=preferences.getBoolean("show_received_symbols",true)
            setOnCheckedChangeListener{_,checked->if(!preferences.edit().putBoolean("show_received_symbols",checked).commit()){Toast.makeText(this@CallPhoneActivity,t("call.settingFailed"),Toast.LENGTH_LONG).show();render()}}
        })
        text(root,t("call.symbolHelp"));text(root,t("phone.onePairingHelp"),16f)
    }
}
