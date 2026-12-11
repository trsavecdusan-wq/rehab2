package com.rehab2
import android.os.Bundle
import android.content.Intent
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.calls.*

class CallPhoneActivity:com.rehab2.settings.LocalizedActivity(){
    private fun t(k:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(this,k,*args)
    private var media:CallMediaView?=null;private var lobby:CallLobby?=null
    private lateinit var root:LinearLayout
    private lateinit var host:FrameLayout
    private var noticeOpen=false
    override fun onCreate(b:Bundle?){super.onCreate(b);root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(12,12,12,12)};host=FrameLayout(this);setContentView(host);render()}
    override fun onResume(){super.onResume();if(!CallNetwork.peer(this)){finish();return};render();lobby?.close();lobby=CallLobby(this){render()};CallUpdates.check(this)}
    override fun onPause(){lobby?.close();lobby=null;super.onPause()}
    override fun onStop(){if(media!=null){media?.close();media=null;CallNetwork.stop(this)};super.onStop()}
    override fun onNewIntent(i:Intent){super.onNewIntent(i);render()}
    override fun onBackPressed(){exitPhone()}
    private fun exitPhone(){
        if(media!=null){androidx.appcompat.app.AlertDialog.Builder(this).setMessage(t("call.confirmEnd")).setPositiveButton(t("call.end")){_,_->media?.close();media=null;CallNetwork.stop(this);render()}.setNegativeButton(t("call.cancel"),null).show();return}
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
    private fun render(){
        if(media!=null)return
        (root.parent as? android.view.ViewGroup)?.removeView(root)
        host.removeAllViews();root.removeAllViews()
        val active=CallNetwork.active
        if(android.os.Build.VERSION.SDK_INT>=27)setShowWhenLocked(active!=null)
        if(active!=null){host.addView(root);media=CallMediaView(this,active){media?.close();media=null;CallNetwork.stop(this);render()};root.addView(media!!.view,LinearLayout.LayoutParams(-1,-1));return}
        host.addView(ScrollView(this).apply { addView(root) })
        if(!CallTranscription.noticeShown(this) && !noticeOpen) {
            noticeOpen=true
            androidx.appcompat.app.AlertDialog.Builder(this).setTitle(t("call.transcription"))
                .setMessage(CallTranscription.notice(this)+"\n"+t("call.transcriptionDefault"))
                .setPositiveButton(t("call.ok")) { _,_->
                    if(!CallTranscription.markNoticeShown(this)) Toast.makeText(this,t("call.noticeFailed"),Toast.LENGTH_LONG).show()
                    noticeOpen=false;render();initialPermissions()
                }.setCancelable(false).show()
        }
        val status=TextView(this).apply{text=t("call.phoneTitle");textSize=21f};root.addView(status)
        root.addView(Button(this).apply{
            text="🌐 "+t("ui.interfaceLanguage")+": "+t("ui.languageName")
            setOnClickListener{
                val languages=com.rehab2.settings.L10n.supported()
                androidx.appcompat.app.AlertDialog.Builder(this@CallPhoneActivity).setTitle(t("ui.interfaceLanguage"))
                    .setSingleChoiceItems(languages.map{com.rehab2.settings.L10n.text("ui.languageName",it)}.toTypedArray(),languages.indexOf(com.rehab2.settings.L10n.ui(this@CallPhoneActivity))){dialog,i->
                        com.rehab2.settings.L10n.setUi(this@CallPhoneActivity,languages[i]);dialog.dismiss();render()
                    }.setNegativeButton(t("call.cancel"),null).show()
            }
        })
        root.addView(LinearLayout(this).apply{id=com.rehab2.R.id.missedCalls;orientation=LinearLayout.VERTICAL})
        root.addView(Button(this).apply{text=t("call.exit");minHeight=64;setOnClickListener{exitPhone()}})
        root.addView(Button(this).apply{text=t("diagnostics.title");setOnClickListener{startActivity(Intent(this@CallPhoneActivity,CallDiagnosticsActivity::class.java))}})
        root.addView(Button(this).apply{text=t("call.privacyAndTranscript");setOnClickListener{androidx.appcompat.app.AlertDialog.Builder(this@CallPhoneActivity).setTitle(t("call.privacy")).setMessage(CallTranscription.notice(this@CallPhoneActivity)).setPositiveButton(t("call.close"),null).show()}})
        root.addView(Button(this).apply{text=t("call.background");setOnClickListener{CallPush.setup(this@CallPhoneActivity)}})
        root.addView(Button(this).apply{text=t("call.update");setOnClickListener{CallUpdates.check(this@CallPhoneActivity,true)}})
        root.addView(Switch(this).apply {
            text=t("call.automaticTranscript")
            isChecked=CallTranscription.enabled(this@CallPhoneActivity)
            setOnCheckedChangeListener { _, checked ->
                if(!CallTranscription.save(this@CallPhoneActivity,checked)) { Toast.makeText(this@CallPhoneActivity,t("call.settingFailed"),Toast.LENGTH_LONG).show();render() }
            }
        })
        val preferences=getSharedPreferences("call_role",MODE_PRIVATE)
        root.addView(Switch(this).apply {
            text=t("call.showSymbols")
            isChecked=preferences.getBoolean("show_received_symbols",true)
            setOnCheckedChangeListener { _, checked ->
                if(!preferences.edit().putBoolean("show_received_symbols",checked).commit())
                    Toast.makeText(this@CallPhoneActivity,t("call.settingFailed"),Toast.LENGTH_LONG).show()
            }
        })
        root.addView(TextView(this).apply { text=t("call.symbolHelp") })
        val call=Button(this).apply{text=t("call.start");isEnabled=false;minHeight=96};root.addView(call,2)
        Thread {val r=runCatching{CallNetwork.request(this,"status")}.getOrNull();runOnUiThread{
            if(isFinishing)return@runOnUiThread
            if(r!=null)preferences.edit().putString("language",r.optString("language","sl")).apply()
            status.append("\n"+if(r?.optBoolean("approved")==true)t("call.approved") else t("call.awaitingApproval","code" to r?.optString("confirmation").orEmpty()))
            call.isEnabled=r?.optBoolean("approved")==true&&r.optBoolean("canCall")
        }}.start()
        call.setOnClickListener{if(!CallNetwork.mediaPermissions(this))return@setOnClickListener;call.isEnabled=false
            Thread{val r=runCatching{CallNetwork.request(this,"start")};runOnUiThread{if(r.isSuccess){val v=r.getOrThrow();CallNetwork.active=CallNetwork.Active(v.getString("id"),"",CallIdentity.remote(this),v.getString("caller"),"peer",CallContactStore.patient(this),v.optString("language","sl"));render()}else{call.isEnabled=true;Toast.makeText(this,t("call.failed"),Toast.LENGTH_LONG).show()}}}.start()
        }
        root.addView(Button(this).apply{text=t("call.refresh");setOnClickListener{render()}})
    }
}
