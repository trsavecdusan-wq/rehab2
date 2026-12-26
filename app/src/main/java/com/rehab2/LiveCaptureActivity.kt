package com.rehab2

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.*
import android.text.InputType
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.rehab2.aac.*
import org.json.JSONObject

/** Entered through PIN-protected caregiver settings. Consent precedes each new capture permission. */
class LiveCaptureActivity:com.rehab2.settings.LocalizedActivity(){
    private fun t(key:String,vararg arguments:Pair<String,String>)=com.rehab2.settings.L10n.uiText(this,key,*arguments)
    private lateinit var root:LinearLayout
    private lateinit var status:TextView
    private lateinit var mic:Switch
    private lateinit var cam:Switch
    private lateinit var ai:Switch
    private lateinit var raw:Switch
    private lateinit var answers:Switch
    private lateinit var callCamera:Switch
    private lateinit var checkAnswers:Switch
    private var proposalMail:Switch?=null
    private lateinit var galleryCamera:Switch
    private lateinit var activityCamera:Switch
    private lateinit var discover:Switch
    private lateinit var callMail:Switch
    private lateinit var callImages:Switch
    private var reportEvents:Switch?=null
    private var clips:Switch?=null
    private var clipSharing:Switch?=null
    private var videoClips:Switch?=null
    private var binding=false
    private var pendingPermission=""
    private var pendingPatient=""
    private val handler=Handler(Looper.getMainLooper())
    private val permissions=registerForActivityResult(ActivityResultContracts.RequestPermission()){ granted ->
        if(pendingPatient==AacPatientImages.store(this).currentPatientId()){
            val s=LiveCaptureSettings.load(this)
            LiveCaptureSettings.save(this,if(pendingPermission==Manifest.permission.RECORD_AUDIO)s.copy(microphone=granted) else s.copy(camera=granted))
            sync();if(!granted)toast(t("screen.monitor.0829259f3e6a"))
        }
    }
    private var exportText=""
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null)runCatching{contentResolver.openOutputStream(uri)?.use{it.write(exportText.toByteArray(Charsets.UTF_8))}}.onFailure{toast(t("screen.monitor.f2413c607a50"))}
        exportText=""
    }
    private val refresh=object:Runnable{override fun run(){
        LiveTestSession.validate(this@LiveCaptureActivity)
        status.text=LiveCapture.status.render(this@LiveCaptureActivity)+"\n"+(if(LiveTestSession.active)t("screen.monitor.50d9a6acf2b1", "p0" to (LiveTestSession.elapsedMs()/1000).toString()) else t("screen.monitor.97249346fa99"))+"\n"+LiveReporting.status.render(this@LiveCaptureActivity)+"\n"+EventClips.status.render(this@LiveCaptureActivity)
        handler.postDelayed(this,1000)
    }}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        pendingPermission=savedInstanceState?.getString("permission").orEmpty();pendingPatient=savedInstanceState?.getString("patient").orEmpty()
        exportText=savedInstanceState?.getString("exportText").orEmpty()
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        text(t("screen.monitor.23e91863b48f", "p0" to (BuildConfig.VERSION_NAME).toString()))
        button(t("screen.monitor.df6a3f63a65c")){LiveTestSession.stop()}
        status=text("")
        text(t("screen.monitor.ce0cec5da54a"))
        mic=toggle(t("screen.monitor.3a65ba814cf1")){enabled->captureChoice(true,enabled)}
        cam=toggle(t("screen.monitor.c5ed52569370")){enabled->captureChoice(false,enabled)}
        ai=toggle(t("screen.monitor.3a95a3de6197")){enabled->
            choice(enabled,t("screen.monitor.22785848fc1b")){
                LiveCaptureSettings.save(this,LiveCaptureSettings.load(this).copy(sendAi=enabled));LiveCapture.settingsChanged(this);sync()
            }
        }
        activityCamera=toggle(t("content.answer.camera")) { enabled ->
            choice(enabled,t("content.answer.cameraConsent")){
                LiveCaptureSettings.save(this,LiveCaptureSettings.load(this).copy(activityCamera=enabled))
                LiveCapture.settingsChanged(this)
                sync()
            }
        }
        galleryCamera=toggle(t("content.answer.galleryCamera")) { enabled ->
            choice(enabled,t("content.answer.galleryConsent")){
                LiveCaptureSettings.save(this,LiveCaptureSettings.load(this).copy(galleryCamera=enabled))
                LiveCapture.settingsChanged(this)
                sync()
            }
        }
        callCamera=toggle(t("content.answer.callCamera")) { enabled ->
            val owner=AacPatientImages.store(this).currentPatientId()
            choice(enabled,t("content.answer.callConsent")){
                if(owner.isNotBlank() && owner==AacPatientImages.store(this).currentPatientId()){
                    LiveCaptureSettings.save(this,LiveCaptureSettings.load(this).copy(callCamera=enabled))
                    LiveCapture.settingsChanged(this)
                }
                sync()
            }
        }
        discover=toggle(t("summary.discover")) { enabled ->
            choice(enabled,t("summary.discoverConsent")){
                LiveCaptureSettings.save(this,LiveCaptureSettings.load(this).copy(discover=enabled))
                sync()
            }
        }
        answers=toggle(t("content.answer.enable")) { enabled ->
            LiveCaptureSettings.save(this,LiveCaptureSettings.load(this).copy(showAnswers=enabled))
            LiveQuestionChoices.clear("settings_changed")
            sync()
        }
        checkAnswers=toggle(t("content.answer.check")) { enabled ->
            LiveCaptureSettings.save(this,LiveCaptureSettings.load(this).copy(checkAnswers=enabled))
            LiveQuestionChoices.clear("settings_changed")
            sync()
        }
        raw=toggle(t("screen.monitor.1bdb8225ec29")){enabled->
            choice(enabled,t("screen.monitor.b0e9792a40a4")){
                LiveCaptureSettings.save(this,LiveCaptureSettings.load(this).copy(keepRaw=enabled));LiveCapture.settingsChanged(this);sync()
            }
        }
        sync()
        text(t("screen.monitor.0199c67b29fe"))
        text(t("screen.monitor.f3241e1c0130"))
        button(t("screen.monitor.53e2ef8c83d8")){consentStart()}
        button(t("screen.monitor.1baf330253cc")){startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));finish()}
        text(t("screen.monitor.618bd5abd186"))
        val address=edit(t("screen.monitor.c539cab3c398"),LiveBackend.url(this))
        val token=edit(t("screen.monitor.b8429d37d3c8"),"").apply{inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD}
        button(t("screen.monitor.6bc78159c188")){
            LiveTestSession.stop()
            runCatching{LiveBackend.save(this,address.text.toString(),token.text.toString())}.onSuccess{token.text.clear();toast(t("screen.monitor.319a05300795"))}.onFailure{toast(if(it is com.rehab2.settings.L10n.Failure)it.localized.render(this) else t("screen.monitor.66d89744c064"))}
        }
        button(t("screen.monitor.527e3161e8ec")){LiveCapture.check(this){toast(it)}}
        text(t("screen.monitor.6e3e8404a85d"))
        val reportPrefs=LiveReporting.prefs(this)
        callMail=toggle(t("summary.call")){enabled->
            choice(enabled,t("summary.callConsent")){
                reportPrefs.edit().putBoolean("callMail",enabled).apply()
                if(!enabled)reportPrefs.edit().putBoolean("callImages",false).apply()
                sync()
            }
        }
        callImages=toggle(t("summary.images")){enabled->
            choice(enabled,t("summary.imageConsent")){
                reportPrefs.edit().putBoolean("callImages",enabled).apply()
                sync()
            }
        }
        proposalMail=toggle(t("proposalMail.enable")){enabled->
            choice(enabled,t("proposalMail.consent")){
                reportPrefs.edit().putBoolean("proposalMail",enabled).apply()
                if(!enabled)LiveReporting.stopProposalDelivery()
                sync()
            }
        }
        text(t("summary.help"))
        for(kind in ScheduledReports.defaults.keys){
            button(t("summary.$kind")){schedule(kind)}
        }
        button(t("summary.preview")) {
            val owner=LiveReporting.owner(this)
            val now=System.currentTimeMillis()
            val lang=com.rehab2.settings.L10n.ui(this)
            Thread{
                val body=runCatching{ScheduledReports.digest(applicationContext,owner,"weekly",now-604800000,now)[lang]}.getOrNull()
                runOnUiThread{
                    if(!isFinishing && !isDestroyed && owner==LiveReporting.owner(this))
                        show(t("summary.preview"),body?:t("screen.monitor.425532bfd936"))
                }
            }.start()
        }
        toggle(t("screen.monitor.306153c41032")) { enabled ->
            reportPrefs.edit().putBoolean("startup",enabled).apply()
        }.isChecked=reportPrefs.getBoolean("startup",false)
        reportEvents=toggle(t("screen.monitor.b979d10d92f7")) { enabled ->
            choice(enabled,t("screen.monitor.0e96c7a5bf4c")) { reportPrefs.edit().putBoolean("events",enabled).apply();sync() }
        }.also { binding=true;it.isChecked=reportPrefs.getBoolean("events",false);binding=false }
        val interval=edit(t("screen.monitor.5a8a45a9d67b"),reportPrefs.getInt("minutes",5).toString()).apply { inputType=InputType.TYPE_CLASS_NUMBER }
        button(t("screen.monitor.e4d2a2d9e241")) { val value=interval.text.toString().toIntOrNull();if(value in 1..60){reportPrefs.edit().putInt("minutes",value!!).apply();toast(t("screen.monitor.b92ef980dcd0"))}else toast(t("screen.monitor.0afc23bd0821")) }
        button(t("screen.monitor.a39d03c30dfd")) {
            AlertDialog.Builder(this).setTitle(t("screen.monitor.4134dd0ca230")).setMessage(t("screen.monitor.f801ad700c01"))
                .setNegativeButton(t("screen.monitor.245fb6f29e34"),null).setPositiveButton(t("screen.monitor.fcf8705974ad")) { _,_->LiveReporting.enqueue(this) }.show()
        }
        button(t("screen.monitor.6890f9cf8ef1")) { LiveReporting.cancelPending(this) }
        text(t("screen.monitor.b12da6bcc13e"))
        clips=toggle(t("screen.monitor.098a67bdfab5")) { enabled->choice(enabled,t("screen.monitor.0aa3d25cc879")) { EventClips.prefs(this).edit().putBoolean("capture",enabled).apply();if(!enabled){EventClips.forget();EventVideo.cancel()};sync() } }
        videoClips=toggle(t("screen.monitor.83e9af0c1c67")) { enabled->choice(enabled,t("screen.monitor.07ece59949a9")) { EventClips.prefs(this).edit().putBoolean("video",enabled).apply();if(!enabled)EventVideo.cancel();sync() } }
        clipSharing=toggle(t("screen.monitor.60eabfbfdaf7")) { enabled->choice(enabled,t("screen.monitor.f9ceb0f08b01")) { EventClips.prefs(this).edit().putBoolean("share",enabled).apply();if(!enabled)EventClips.cancel(this);sync() } }
        sync()
        button(t("screen.monitor.978c65af15c9")) { clipList() }
        button(t("screen.monitor.c950bb82ca7a")) {
            AlertDialog.Builder(this).setMessage(t("screen.monitor.3ef3464ea792"))
                .setPositiveButton(t("screen.monitor.53f180049718")){_,_->EventClips.testVideo(this)}.setNegativeButton(t("screen.monitor.245fb6f29e34"),null).show()
        }
        button(t("screen.monitor.425886791f4b")) { EventClips.cancel(this) }
        button(t("screen.monitor.5a14c5f51e26")) { EventClips.delete(this) }
        text(t("screen.monitor.362ac8e0ccbd"))
        val note=edit(t("screen.monitor.4e952ef556f0"),"")
        button(t("screen.monitor.7338d8aa6d89")){
            val sources=arrayOf(t("screen.monitor.78c3680d91b7"),t("screen.monitor.8a003172f58c"),t("screen.monitor.a401a02b227a"),t("screen.monitor.c85076b9ef3e"))
            AlertDialog.Builder(this).setTitle(t("screen.monitor.40b98e4314a6")).setItems(sources){_,i->
                runCatching{LivePatientNotes.add(this,note.text.toString(),LivePatientNotes.sourceCodes[i])}.onSuccess{note.text.clear();toast(t("screen.monitor.e277fcd71dc8"))}.onFailure{toast(if(it is com.rehab2.settings.L10n.Failure)it.localized.render(this) else t("screen.monitor.66d89744c064"))}
            }.show()
        }
        button(t("screen.monitor.aa1d133daa0c")){profile()}
        text(t("screen.monitor.bf4410fcc518"))
        button(t("screen.monitor.40a68709b017")){review()}
        button(t("screen.monitor.1402aef3f002")){suggestions()}
        button(t("screen.monitor.360c5c026f9c")){startActivity(Intent(this,DevelopmentReviewActivity::class.java))}
        button(t("screen.monitor.f252000383b7")){startActivity(Intent(this,SpeechRepairActivity::class.java))}
        button(t("screen.monitor.863314ccbf52")){show(t("screen.monitor.4fbfa315f737"),LiveTestSession.report(this@LiveCaptureActivity))}
        button(t("screen.monitor.0ef9c71f21ef")){
            AlertDialog.Builder(this).setTitle(t("screen.monitor.19c7dcdadf60")).setItems(arrayOf(t("screen.monitor.adbc4d3ceed5"),t("screen.monitor.6eb0433150d7"),t("screen.monitor.090796f598ec"))){_,i->
                if(i>0)LivePatientNotes.saveReport(this,if(i==1)7 else 30,LiveTestSession.report(this@LiveCaptureActivity));toast(t("screen.monitor.3c68f6cd8e6f"))
            }.show()
        }
        button(t("screen.monitor.fb797a205e9b")){
            val files=LivePatientNotes.reports(this)
            AlertDialog.Builder(this).setTitle(t("screen.monitor.e69cb7ed02e1")).setItems(files.map{it.name}.toTypedArray()){_,i->show(t("screen.monitor.4fbfa315f737"),JSONObject(files[i].readText()).optString("report"))}.show()
        }
        button(t("screen.monitor.6b350ebdc6bf")){
            exportText=LiveTestSession.report(this@LiveCaptureActivity);export.launch("NovaRehab-preizkus.txt")
        }
        button(t("screen.monitor.6d82c7c0c2f5")){
            LiveCaptureSettings.save(this,LiveCaptureSettings.Settings());LiveTestSession.stop();LiveTestSession.clear()
            LiveReporting.prefs(this).edit().putBoolean("callMail",false).putBoolean("callImages",false).apply()
            ScheduledReports.defaults.keys.forEach { LiveReporting.prefs(this).edit().remove("enabled.$it").remove("to.$it").apply() }
            ReportWakeWork.refresh(this)
            LiveReporting.prefs(this).edit().putBoolean("events",false).putBoolean("startup",false).apply();LiveReporting.cancelPending(this)
            EventClips.prefs(this).edit().putBoolean("capture",false).putBoolean("share",false).putBoolean("video",false).apply();EventVideo.cancel();EventClips.delete(this)
            LivePatientNotes.deleteReports(this);LivePatientNotes.deleteRaw(this);sync();toast(t("screen.monitor.d73c54a7527b"))
        }
        button(t("screen.monitor.23b4ed1e90ec")){LivePatientNotes.deleteRaw(this);toast(t("screen.monitor.e49c9d412537"))}
        button(t("screen.monitor.0d434e303c42")){finish()}
        val outer=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        outer.addView(Button(this).apply{
            id=R.id.btnLiveTestStop;text=t("screen.monitor.df6a3f63a65c");textSize=18f
            minHeight=(72*resources.displayMetrics.density).toInt();setOnClickListener{LiveTestSession.stop()}
        })
        outer.addView(ScrollView(this).apply{addView(root)},LinearLayout.LayoutParams(-1,0,1f))
        setContentView(outer)
        SettingsGuide.install(this, SettingsGuideTopics.capture)
    }
    private fun schedule(kind:String) {
        val owner=LiveReporting.owner(this)
        val p=LiveReporting.reportingPrefs(this,owner)
        val originalTimes=p.getString("times.$kind",null)
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(32,12,32,12)}
        val times=EditText(this).apply{
            setText(originalTimes?:ScheduledReports.defaults.getValue(kind))
            hint=t("summary.help")
            panel.addView(this)
        }
        val before=ScheduledReports.scope(this,kind)
        val boxes=ScheduledReports.addresses(this).associateWith{address->
            CheckBox(this).apply {
                text=address+" · "+(com.rehab2.settings.L10n.recipient(this@LiveCaptureActivity,address)
                    ?:com.rehab2.settings.L10n.professional(this@LiveCaptureActivity))
                isChecked=address in before
                panel.addView(this)
            }
        }
        if(boxes.isEmpty())panel.addView(TextView(this).apply{text=t("screen.monitor.09e147cb0ca0")})
        val dialog=AlertDialog.Builder(this).setTitle(t("summary.$kind")).setMessage(t("summary.help"))
            .setView(ScrollView(this).apply{addView(panel)})
            .setNegativeButton(t("screen.monitor.245fb6f29e34"),null)
            .setNeutralButton(t("summary.off")){_,_->
                if(owner==LiveReporting.owner(this)){
                    p.edit().remove("enabled.$kind").remove("to.$kind").apply()
                    ReportWakeWork.refresh(this)
                }
            }.setPositiveButton(t("summary.on"),null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(owner!=LiveReporting.owner(this)){dialog.dismiss();return@setOnClickListener}
            val value=times.text.toString().trim()
            val chosen=boxes.filterValues{it.isChecked}.keys
            if(chosen.isEmpty() || !ScheduledReports.addresses(this).containsAll(chosen) ||
                runCatching{ReportClock.parse(value,if(kind=="interim")6 else 1)}.isFailure){
                times.error=t("summary.invalid");return@setOnClickListener
            }
            synchronized(p){
                if(originalTimes!=p.getString("times.$kind",null) || owner!=LiveReporting.owner(this)){
                    times.error=t("profile.sync.changed")
                    return@setOnClickListener
                }
                val changed=chosen!=before.toSet() || value!=originalTimes
                if(changed || p.getLong("enabled.$kind",0)==0L) {
                    p.edit().putString("times.$kind",value).putLong("enabled.$kind",System.currentTimeMillis())
                        .putStringSet("to.$kind",chosen.map{com.rehab2.settings.L10n.recipientKey(it)}.toSet()).apply()
                }
            }
            ReportWakeWork.refresh(this)
            dialog.dismiss()
        }
    }
    private fun sync(){binding=true;val s=LiveCaptureSettings.load(this);mic.isChecked=s.microphone;cam.isChecked=s.camera;ai.isChecked=s.sendAi;raw.isChecked=s.keepRaw;answers.isChecked=s.showAnswers;activityCamera.isChecked=s.activityCamera;galleryCamera.isChecked=s.galleryCamera;callCamera.isChecked=s.callCamera;checkAnswers.isChecked=s.checkAnswers;proposalMail?.isChecked=LiveReporting.prefs(this).getBoolean("proposalMail",false);discover.isChecked=s.discover;callMail.isChecked=LiveReporting.callMail(this);callImages.isChecked=LiveReporting.callImages(this);callImages.isEnabled=callMail.isChecked;reportEvents?.isChecked=LiveReporting.prefs(this).getBoolean("events",false);clips?.isChecked=EventClips.prefs(this).getBoolean("capture",false);clipSharing?.isChecked=EventClips.prefs(this).getBoolean("share",false);videoClips?.isChecked=EventClips.prefs(this).getBoolean("video",false);binding=false}
    private fun clipList(){
        val rows=EventClips.rows(this)
        AlertDialog.Builder(this).setTitle(t("screen.monitor.2afdd0574851")).setItems(rows.map { "${EventClips.stateLabel(this,it)} • ${EventClips.formatLabel(this,it)} • ${EventClips.questionLabel(this,it)}" }.toTypedArray()){_,i->
            val row=rows[i];val id=row.getString("id")
            AlertDialog.Builder(this).setMessage(t("screen.monitor.185120ea856e", "p0" to EventClips.formatLabel(this,row), "p1" to EventClips.questionLabel(this,row)))
                .setPositiveButton(t("screen.monitor.4601aab6d5b0")){_,_->EventClips.share(this,id)}
                .setNegativeButton(t("screen.monitor.6c7066c601c7")){_,_->EventClips.delete(this,id)}
                .setNeutralButton(t("screen.monitor.981b7f039813")){_,_->EventClips.link(this,id){url->if(url==null)toast(t("screen.monitor.79bdaa69308c"))else show(t("screen.monitor.a063f475f832"),url)}}.show()
        }.show()
    }
    private fun captureChoice(microphone:Boolean,enabled:Boolean){
        if(!enabled){val s=LiveCaptureSettings.load(this);LiveCaptureSettings.save(this,if(microphone)s.copy(microphone=false)else s.copy(camera=false));LiveCapture.settingsChanged(this);return}
        choice(true,t("screen.monitor.80c7e66c8986", "p0" to (if(microphone)t("screen.monitor.e11bdd8108bc") else t("screen.monitor.dd68e5bbf322")).toString())){
            val permission=if(microphone)Manifest.permission.RECORD_AUDIO else Manifest.permission.CAMERA
            if(ContextCompat.checkSelfPermission(this,permission)==PackageManager.PERMISSION_GRANTED){
                val s=LiveCaptureSettings.load(this);LiveCaptureSettings.save(this,if(microphone)s.copy(microphone=true)else s.copy(camera=true));sync()
            }else{pendingPermission=permission;pendingPatient=AacPatientImages.store(this).currentPatientId();permissions.launch(permission)}
        }
    }
    private fun choice(enabled:Boolean,message:String,action:()->Unit){
        if(!enabled){action();return}
        sync()
        AlertDialog.Builder(this).setTitle(t("screen.monitor.01e1a57cb222")).setMessage(message)
            .setNegativeButton(t("screen.monitor.b417d12e8818")){_,_->sync()}.setNeutralButton(t("screen.monitor.096b7b445732")){_,_->sync()}
            .setPositiveButton(t("screen.monitor.c174f6f68027")){_,_->action()}.setOnCancelListener{sync()}.show()
    }
    private fun consentStart(){
        AlertDialog.Builder(this).setTitle(t("screen.monitor.3e7a57b63fd2")).setMessage(t("screen.monitor.d3de9e9032f2"))
            .setNegativeButton(t("screen.monitor.b417d12e8818"),null).setNeutralButton(t("screen.monitor.096b7b445732"),null).setPositiveButton(t("screen.monitor.c174f6f68027")){_,_->
                val s=LiveCaptureSettings.load(this)
                val m=s.microphone && ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
                val c=s.camera && ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED
                LiveCapture.start(this,m,c){toast(if(it)t("screen.monitor.52ac85837f1d") else t("screen.monitor.efa1bfd4bfcd"))}
            }.show()
    }
    private fun profile(){
        val rows=LivePatientNotes.load(this)
        AlertDialog.Builder(this).setTitle(t("screen.monitor.ddfc346900cd")).setItems((0 until rows.length()).map{rows.getJSONObject(it).let{j->"${LivePatientNotes.sourceLabel(this,j.optString("source"))}: ${j.optString("text")}"}}.toTypedArray()){_,i->
            val input=EditText(this).apply{setText(rows.getJSONObject(i).optString("text"))}
            AlertDialog.Builder(this).setTitle(t("screen.monitor.1b60704e974f")).setView(input).setPositiveButton(t("screen.monitor.4c8cd7d9b5c7")){_,_->LivePatientNotes.replace(this,i,input.text.toString())}
                .setNeutralButton(t("screen.monitor.64ee8abd0ccd")){_,_->LivePatientNotes.replace(this,i,null)}.setNegativeButton(t("screen.monitor.0d434e303c42"),null).show()
        }.show()
    }
    private fun review(){
        val rows=LiveTestSession.snapshot().filter{it.kind.startsWith("ai_") || it.kind=="note_observed"}.takeLast(50)
        AlertDialog.Builder(this).setTitle(t("screen.monitor.5ab66487cd15")).setItems(rows.map{com.rehab2.settings.MonitoringText.line(it.kind,it.elapsedMs,it.detail,it.presentation,com.rehab2.settings.L10n.ui(this))}.toTypedArray()){_,i->
            val event=rows[i];val form=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            val meaning=EditText(this).apply{hint=t("screen.monitor.c824a0f75d7e");form.addView(this)}
            val source=Spinner(this).apply{adapter=ArrayAdapter(this@LiveCaptureActivity,android.R.layout.simple_spinner_dropdown_item,listOf(t("screen.monitor.ed17cf4268b6"),t("screen.monitor.b0fe5cab7ae6"),t("screen.monitor.f250121e78c4")));form.addView(this)}
            AlertDialog.Builder(this).setTitle(t("screen.monitor.48a523c36bf2")).setMessage(com.rehab2.settings.MonitoringText.detail(event.detail,event.presentation,com.rehab2.settings.L10n.ui(this))).setView(form)
                .setPositiveButton(t("screen.monitor.8bc60eccdf06")){_,_->
                    val detail=t("screen.monitor.4439a4bf917c", "p0" to (event.elapsedMs).toString(), "p1" to (source.selectedItem).toString(), "p2" to (meaning.text).toString())
                    LiveTestSession.annotate(if(source.selectedItemPosition==0)"review_unknown" else "review_confirmed",detail,event.elapsedMs)
                }.setNeutralButton(t("screen.monitor.0d84ddf10da4")){_,_->
                    if(source.selectedItemPosition==0 || meaning.text.isBlank())toast(t("screen.monitor.f633fd385b9c"))
                    else LivePatientNotes.add(this,meaning.text.toString(),listOf("observed_unknown","patient_confirmed","caregiver_confirmed")[source.selectedItemPosition],t("screen.monitor.d6d8ad2d3719", "p0" to (LiveTestSession.sessionId).toString(), "p1" to (event.elapsedMs).toString(), "p2" to com.rehab2.settings.MonitoringText.detail(event.detail,event.presentation,com.rehab2.settings.L10n.ui(this))))
                }.setNegativeButton(t("screen.monitor.0d434e303c42"),null).show()
        }.show()
    }
    private fun suggestions(){
        val rows=LiveSuggestions.review(this)
        if(rows.isEmpty()){show(t("screen.monitor.fc3a685e0c7f"),t("screen.monitor.bb05546b8756"));return}
        AlertDialog.Builder(this).setTitle(t("screen.monitor.7873e9aadaf6")).setItems(rows.map{it.text}.toTypedArray()){_,i->
            val p=rows[i]
            AlertDialog.Builder(this).setTitle(t("screen.monitor.bbadc6c32d2f")).setMessage(t("screen.monitor.266607347412", "p0" to (p.text).toString(), "p1" to (p.existingPath).toString(), "p2" to (p.evidence).toString()))
                .setPositiveButton(t("screen.monitor.1a772742bd1e")){_,_->LiveTestSession.annotate("review_proposal",p.text+" "+p.evidence);LiveTestSession.stop();startActivity(Intent(this,AacEditorActivity::class.java))}
                .setNegativeButton(t("screen.monitor.8fdd579b7b46"),null).show()
        }.show()
    }
    private fun toggle(label:String,changed:(Boolean)->Unit)=Switch(this).apply{text=label;textSize=18f;minHeight=72;root.addView(this);setOnCheckedChangeListener{_,checked->if(!binding)changed(checked)}}
    private fun text(value:String)=TextView(this).apply{text=value;textSize=18f;setPadding(0,16,0,12);root.addView(this)}
    private fun edit(hintText:String,value:String)=EditText(this).apply{hint=hintText;setText(value);root.addView(this)}
    private fun button(label:String,action:()->Unit)=Button(this).apply{text=label;textSize=18f;minHeight=80;root.addView(this);setOnClickListener{action()}}
    private fun show(title:String,body:String){AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton(t("screen.monitor.e9f0f9850b98"),null).show()}
    private fun toast(value:String){Toast.makeText(this,value,Toast.LENGTH_LONG).show()}
    override fun onResume(){super.onResume();handler.post(refresh)}
    override fun onPause(){handler.removeCallbacks(refresh);super.onPause()}
    override fun onSaveInstanceState(outState:Bundle){outState.putString("permission",pendingPermission);outState.putString("patient",pendingPatient);outState.putString("exportText",exportText);super.onSaveInstanceState(outState)}
}
