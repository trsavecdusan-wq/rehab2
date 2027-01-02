package com.rehab2

import android.app.*
import android.content.Intent
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*
import com.rehab2.aac.*
import com.rehab2.calls.CallNetwork
import com.rehab2.camera.*
import com.rehab2.patient.*
import com.rehab2.rehabilitation.lessonLanguages
import com.rehab2.settings.L10n
import org.json.JSONObject
import java.util.concurrent.FutureTask
import java.nio.ByteBuffer
import java.nio.ByteOrder

class CorrectionHost : Activity()
class CorrectionProbe : Instrumentation(){
    override fun onCreate(arguments:Bundle?){super.onCreate(arguments);start()}
    override fun onStart(){
        val result=Bundle()
        val failure=runCatching {
            check(BuildConfig.DEBUG && android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
            val c=targetContext
            L10n.init(c)
            val a=startActivitySync(Intent(c,CorrectionHost::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            val size=Point()
            a.windowManager.defaultDisplay.getRealSize(size)
            val w=size.x
            val h=size.y
            val d=a.resources.displayMetrics.density
            val values=JSONObject().put("wordLanguage","sl").put("instructionLanguage","sl")
            val drink=AacItem(id="drink",labelSl="",imagePath="",actionType="speak",targetPageId="",isRootItem=false)
            val errors=mutableListOf<String>()
            fun section(name:String,block:()->Unit){
                runCatching(block).onFailure{
                    val cause=it.cause?:it
                    errors.add(name+" "+cause.stackTraceToString().take(640))
                }.onSuccess{result.putString(name,"OK")}
            }
            var planned=0
            val cache=AacSpeechCache(c)
            val metrics=mutableListOf<Long>()
            val elapsed=android.os.SystemClock::elapsedRealtime
            section("lessonDeadline"){
                var now=1000L
                val deadline=LessonDeadline{now}
                deadline.start(1)
                val callbacks=mutableListOf<Long>()
                var expired=0
                fun resume(timer:LessonDeadline)=timer.resume({callbacks.add(it)},{expired++})
                check(resume(deadline))
                // No callback runs while Games is in the foreground.
                now+=45000L
                check(resume(deadline))
                val recreated=LessonDeadline{now}
                recreated.start(1,deadline.end)
                check(resume(recreated))
                check(callbacks==listOf(60000L,15000L,15000L))
                now+=15000L
                check(!resume(deadline))
                now+=10000L
                check(!resume(recreated))
                check(expired==2 && callbacks.size==3)
            }
            section("branchSpeech"){
                val grid=AacGridV4.previewCatalog(c,AacStarterContentV1.items()+AacHomeLayout.additions())
                val tired=grid.single{it.id=="tired"}
                val modes=AacGridV4.nodes(c).associate{it.getString("id") to it.getString("speech_mode")}
                val mode=modes.getValue("tired")
                check(modes.filterValues{it=="speak_once_then_open_children"}.keys==setOf("tired","dont_understand"))
                val direct=grid.single{it.id=="dont_understand"}
                check(direct.children.isEmpty() && !direct.guidedQuestionsEnabled)
                check(mode=="speak_once_then_open_children" && "sleepy" in tired.children)
                for(lang in listOf("sl","uk")){
                    val statement=if(lang=="sl")"Utrujena sem." else "Я втомлена."
                    for(guided in listOf(true,false)){
                        val opening=AacGuidedPromptEngine.opening(tired,lang,mode,true,guided,{error("legacy")},{""})
                        check(opening.statement==statement && opening.question.isNotBlank()==guided && !opening.translate)
                        val nav=AacGuidedPromptEngine.opening(grid.single{it.id=="need"},lang,"navigate_only",true,guided,{error("legacy")},{""})
                        check(nav.statement.isEmpty() && nav.question.isNotBlank()==guided)
                        for((id,key) in listOf("drink" to "chooseDrink","pain" to "painPart")){
                            val legacy=AacGuidedPromptEngine.opening(drink.copy(id=id),lang,null,true,guided,{"fixture"},{""})
                            check(legacy.statement=="fixture" && !legacy.translate)
                            check(legacy.question==if(guided)L10n.text("content.guide."+key,lang) else "")
                        }
                        check(AacGuidedPromptEngine.branch(direct,lang).isEmpty())
                    }
                    val quiet=AacGuidedPromptEngine.opening(tired,lang,mode,false,true,{""},{""})
                    check(quiet.statement.isEmpty() && quiet.question.isNotBlank())
                    val missing=drink.copy(id="fixture_missing")
                    check(AacGuidedPromptEngine.opening(missing,lang,null,true,true,{""},{""}).translate)
                    check(!AacGuidedPromptEngine.opening(missing.copy(locked=true),lang,null,true,true,{""},{""}).translate)
                }
            }
            section("callLanguages"){
                val owner=AacPatientImages.store(c).currentPatientId()
                for(home in listOf("sl","uk")){
                    val other=if(home=="sl")"uk" else "sl"
                    check(PatientProfileStore.save(c,PatientProfile(speechLanguage=home,displayLanguage=other,learningLanguage=home)))
                    check(CallNetwork.initialLanguage(null,"",home)==home)
                    check(CallNetwork.initialLanguage("unknown","xx",home)==home)
                    for(caller in listOf("patient","peer"))for(contact in listOf(other,home)){
                        val first=CallNetwork.initialLanguage(contact,home,home)
                        check(first==contact)
                        val call=CallNetwork.Active("fixture","peer","test",caller,"patient",owner,first)
                        try {
                            CallNetwork.active=call
                            check(AacLanguageResolver.readSelectedLanguageCode(c)==contact)
                            call.transcriptStopped=true
                            for(next in listOf("sl","uk","sl")){
                                call.language=next
                                check(AacLanguageResolver.readSelectedLanguageCode(c)==next)
                                check(AacLanguageResolver.displayLanguage(c)==other && AacLanguageResolver.learningLanguage(c)==home)
                                check(CallNetwork.active?.transcriptStopped==true)
                            }
                        } finally { CallNetwork.active=null }
                        check(AacLanguageResolver.readSelectedLanguageCode(c)==home)
                    }
                }
            }
            section("speech"){
                val plan=AacSpeechPreparation.plan(c,"sl","coral","onyx")
                planned=plan.size
                check(plan.distinct().size==plan.size && plan.size>100)
                for(lang in listOf("sl","uk","sl")){
                    lessonLanguages(values,lang)
                    check(values.getString("wordLanguage")==lang && values.getString("instructionLanguage")==lang)
                    check(AacGuidedPromptEngine.branch(drink,lang)==L10n.text("content.guide.chooseDrink",lang))
                    check(AacGuidedPromptEngine.branch(drink.copy(guidedQuestionsEnabled=false),lang).isEmpty())
                    check(AacGuidedPromptEngine.branch(drink.copy(id="no"),lang).isEmpty())
                    val help=AacGuidedPromptEngine.helpText(drink.copy(id="help"),lang)
                    check(help==L10n.text("help.urgent.urgent_help.speech",lang))
                    check(AacSpeechPreparation.Phrase(help,lang,"coral") in plan)
                    for(id in listOf("drink","hungry","pain","lets_go","need")){
                        val question=AacGuidedPromptEngine.branch(drink.copy(id=id),lang)
                        check(question.endsWith("?") && AacSpeechPreparation.Phrase(AacPatientVoiceSettings.text(c,question,lang),lang,"onyx") in plan)
                    }
                    val bytes=ByteBuffer.allocate(16044).order(ByteOrder.LITTLE_ENDIAN).apply {
                        put("RIFF".toByteArray());putInt(16036);put("WAVEfmt ".toByteArray());putInt(16)
                        putShort(1);putShort(1);putInt(8000);putInt(16000);putShort(2);putShort(16)
                        put("data".toByteArray());putInt(16000);repeat(8000){putShort((if(it%20<10)400 else -400).toShort())}
                    }.array()
                    // Synthetic test tone stored only in this throwaway emulator.
                    val voice=AacPatientVoiceSettings.voice(c,false)
                    val speed=AacPatientVoiceSettings.speed(c)
                    val key=help
                    val old=cache.getGeneratedSpeechFile(key,lang,voice,speed)
                    if(c.filesDir.resolve("offline-fixture").exists())check(old!=null)
                    if(old==null)checkNotNull(cache.saveGeneratedSpeech(key,lang,voice,speed,bytes))
                    check(cache.getGeneratedSpeechFile(key,if(lang=="uk")"sl" else "uk",voice,speed)==null)
                    val start=elapsed()
                    val file=checkNotNull(cache.getGeneratedSpeechFile(key,lang,voice,speed))
                    val p=android.media.MediaPlayer()
                    try {
                        p.setDataSource(file.path);p.prepare();p.start()
                        // Android may report -1 before its first timestamp. Sample once per poll.
                        var position=p.currentPosition
                        while(position<=0 && elapsed()-start<5000){
                            Thread.sleep(5)
                            position=p.currentPosition
                        }
                        check(position>0){"no audio clock position=$position duration=${p.duration}"}
                        metrics.add(elapsed()-start)
                    } finally { p.release() }
                    val done=java.util.concurrent.CountDownLatch(1)
                    var completed=false
                    var started=false
                    lateinit var player:AacAudioPlayer
                    runOnMainSync {
                        player=AacAudioPlayer(a)
                        player.setSpeechListener(object:AacAudioPlayer.SpeechListener{
                            override fun onSpeechStarted(){started=true}
                            override fun onSpeechCompleted(){completed=true;done.countDown()}
                            override fun onSpeechCancelled(){}
                            override fun onSpeechError(){done.countDown()}
                        })
                        player.speakUrgentText(help,lang)
                    }
                    check(done.await(10,java.util.concurrent.TimeUnit.SECONDS) && started && completed){"offline SOS $lang"}
                    runOnMainSync {player.release()}
                    // The throwaway AVD is offline. Verify the actual source and voice, not sound quality.
                    if(w==1200 && h==1920){
                        fun playFixture(raw:String,chosen:String){
                            val cue=AacPatientVoiceSettings.text(c,raw,lang).trim()
                            val original=checkNotNull(cache.saveGeneratedSpeech(cue,lang,chosen,speed,bytes))
                            val end=java.util.concurrent.CountDownLatch(1)
                            var success=false
                            runOnMainSync {
                                player=AacAudioPlayer(a)
                                player.setSpeechListener(object:AacAudioPlayer.SpeechListener{
                                    override fun onSpeechStarted(){}
                                    override fun onSpeechCompleted(){success=true;end.countDown()}
                                    override fun onSpeechCancelled(){}
                                    override fun onSpeechError(){end.countDown()}
                                })
                                player.speakPatientText(raw,lang)
                            }
                            try {
                                check(end.await(10,java.util.concurrent.TimeUnit.SECONDS) && success){"offline statement $lang"}
                                val playback=JSONObject(SpeechPlaybackDiagnostic.read(c))
                                check(playback.getString("language")==lang && playback.getString("actualVoice")==chosen)
                                val source=if(chosen==voice)"cache_verified" else "previous_voice"
                                check(playback.getString("source")==source && original.isFile)
                            } finally {runOnMainSync{player.release()}}
                        }
                        val tired=if(lang=="sl")"Utrujena sem." else "Я втомлена."
                        check(AacSpeechPreparation.Phrase(AacPatientVoiceSettings.text(c,tired,lang),lang,"coral") in plan)
                        playFixture(tired,voice)
                        val owner=AacPatientImages.store(c).currentPatientId()
                        val role=owner+".patient."+if(AacPatientVoiceSettings.male(c))"male" else "female"
                        val prefs=c.getSharedPreferences("patient_voice_roles",0)
                        val previous=AacPatientVoiceSettings.voices.first{it!=voice}
                        check(prefs.edit().putString(role+".previous",previous).commit())
                        check(previous in AacPatientVoiceSettings.previousVoices(c,false))
                        playFixture(L10n.text("content.aac.dontUnderstand",lang),previous)
                        check(prefs.edit().putBoolean(role+".explicit",true).commit())
                        check(AacPatientVoiceSettings.previousVoices(c,false).isEmpty())
                        check(prefs.edit().putBoolean(role+".explicit",false).commit())
                    }
                }
                c.filesDir.resolve("offline-fixture").writeText("fixture")
                lessonLanguages(values.put("wordLanguage","uk"),"sl")
                check(values.getString("wordLanguage")=="uk" && values.getString("instructionLanguage")=="sl")
            }
            section("cameras"){
                val cameras=c.getSystemService(android.hardware.camera2.CameraManager::class.java)
                check(cameras.cameraIdList.size>=2)
                val jpeg=java.io.ByteArrayOutputStream()
                Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG,90,jpeg)
                val owner=AacPatientImages.store(c).currentPatientId()
                check(runCatching{PatientGallery.save(c,java.util.UUID.randomUUID().toString(),jpeg.toByteArray())}.isFailure)
                check(PatientGallery.save(c,owner,jpeg.toByteArray()).length()>0)
                if(w==1200 && h==1920){
                    lateinit var mirror:MirrorPanel
                    runOnMainSync{
                        mirror=MirrorPanel(a){}
                        a.setContentView(mirror)
                        mirror.resume()
                    }
                    val gallery=PatientGallery.folder(c,owner)
                    fun pictures()=gallery.listFiles().orEmpty().count{it.extension=="jpg"}
                    fun tap(symbol:String){
                        repeat(200){
                            var done=false
                            runOnMainSync{
                                val bar=mirror.getChildAt(mirror.childCount-1) as LinearLayout
                                val b=(0 until bar.childCount).map{bar.getChildAt(it) as Button}.single{it.text.toString()==symbol}
                                if(b.isEnabled && (symbol!="🔄" || (0 until bar.childCount).map{bar.getChildAt(it) as Button}.any{it.text=="📷" && it.isEnabled}))done=b.performClick()
                            }
                            if(done)return
                            Thread.sleep(100)
                        }
                        error("Unavailable camera control $symbol")
                    }
                    try {
                        repeat(2){lens->
                            if(lens==1)tap("🔄")
                            val initial=pictures()
                            tap("📷")
                            val end=elapsed()+10000
                            while(pictures()==initial && elapsed()<end)Thread.sleep(100)
                            check(pictures()==initial+1){"capture $lens"}
                        }
                    } finally {runOnMainSync {mirror.destroy();a.setContentView(FrameLayout(a))}}
                }
            }
            section("layout"){
                val ui=FutureTask<Unit>{
                    fun draw(v:View) {
                        repeat(3){
                            v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
                            v.layout(0,0,w,h)
                        }
                        val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
                        v.draw(Canvas(bitmap));bitmap.recycle()
                    }
                    for(lang in listOf("sl","uk")) for(side in listOf("left","right")){
                        check(PatientProfileStore.save(c,PatientProfile(displayLanguage=lang,speechLanguage=lang,controlsSide=side)))
                        val panel=MirrorPanel(a){}
                        draw(panel)
                        val bar=panel.getChildAt(panel.childCount-1) as LinearLayout
                        check(bar.bottom==h && bar.childCount==3)
                        val exit=bar.getChildAt(if(side=="left")0 else 2) as Button
                        check(exit.text.contains("🏠") && (if(side=="left")exit.left==0 else exit.right==w))
                        for(i in 0..2)check(bar.getChildAt(i).width>=48*d && bar.getChildAt(i).height>=48*d)
                        panel.destroy()
                        val root=a.layoutInflater.inflate(R.layout.activity_main,FrameLayout(a),false)
                        com.rehab2.ui.fitStatus(root)
                        val rows=mapOf(R.id.txtStatusWeather to "☀ 24°C",R.id.txtStatusDay to if(lang=="uk")"Понеділок" else "Ponedeljek",
                            R.id.txtStatusDate to "31. 12.", R.id.txtStatusYearTime to "2027\n23:59",R.id.txtStatusSpeed to "12 km/h",
                            R.id.txtStatusTodayDistance to "123 km",R.id.txtStatusBatteryNetwork to "100% Wi-Fi")
                        for((id,value) in rows)root.findViewById<TextView>(id).apply{visibility=View.VISIBLE;text=value}
                        draw(root)
                        for(id in rows.keys){
                            val v=root.findViewById<TextView>(id)
                            val l=checkNotNull(v.layout)
                            check(l.lineCount>0 && l.height<=v.height && l.getLineEnd(l.lineCount-1)==v.text.length &&
                                (0 until l.lineCount).all{l.getEllipsisCount(it)==0 && l.getLineWidth(it)<=v.width+1}){
                                "clipped ${v.resources.getResourceEntryName(id)} ${v.width}x${v.height} layout=${l.width}x${l.height}"
                            }
                        }
                        check(root.findViewById<View>(R.id.statusHelp).height>=48*d)
                    }
                    a.finish()
                }
                runOnMainSync(ui);ui.get()
            }
            check(errors.isEmpty()){errors.joinToString("\n")}
            result.putString("result","PASS_1114_${w}x${h} planned=$planned offline_media_position_ms=$metrics")
        }.exceptionOrNull()
        if(failure!=null)result.putString("error",failure.stackTraceToString().take(2400))
        finish(if(failure==null) Activity.RESULT_OK else Activity.RESULT_CANCELED,result)
    }
}
