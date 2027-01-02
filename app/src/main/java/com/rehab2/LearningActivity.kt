package com.rehab2

import com.rehab2.ui.RehabDesign

import android.os.Bundle
import android.os.SystemClock
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.rehabilitation.*
import com.rehab2.aac.AacPatientImages
import com.rehab2.calls.*
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

/** Elapsed time keeps running while the user is playing or the screen is in the background. */
internal class LessonDeadline(private val now:()->Long=SystemClock::elapsedRealtime){
    var end=0L
        private set
    fun start(minutes:Int, restored:Long=0L){
        val limit=now()+minutes.coerceIn(1,60)*60_000L
        end=if(restored>0)minOf(restored,limit) else limit
    }
    fun resume(schedule:(Long)->Unit, expire:()->Unit):Boolean {
        val remaining=end-now()
        if(remaining<=0){expire();return false}
        schedule(remaining)
        return true
    }
}

/** The configured automatic programme has one deadline across all exercise blocks. */
class LearningActivity:com.rehab2.settings.LocalizedActivity() {
    private lateinit var owner:String;private lateinit var repo:LearningRepository;private lateinit var speech:LearningSpeech
    private lateinit var root:LinearLayout;private lateinit var message:TextView
    private var settings=JSONObject();private var personal=emptyList<LearningCatalog.Item>();private var session:ActivitySession?=null
    private var actorTicket:Long?=null
    private var record=JSONObject();private var category="objects";private var mode="word_image";private var level=2
    private var items=emptyList<LearningCatalog.Item>();private var target:LearningCatalog.Item?=null;private var choices=emptyList<LearningCatalog.Item>()
    private var round=0;private var helped=false;private var answered=false;private var wordPlayed=false;private var shown=0L;private var activeAt=0L
    private var duration=0L;private var responseElapsed=0L;private var closed=false;private var foreground=false;private var screen=0L;private var pendingPlan=emptyList<String>()
    private var lobby:CallLobby?=null;private var busy=false;private var programSpent=0L
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var usagePermission=com.rehab2.patient.UsageStore.Permission(false,0)
    private var usageCollector:com.rehab2.patient.PatientUsage.Collector?=null
    private val usageRun=UUID.randomUUID().toString()
    private val usageHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private var usageNotice:TextView?=null;private var usageUnavailable=false
    private val usageHeartbeat=object:Runnable {override fun run(){
        if(foreground&&current()&&session?.state()==ActivitySession.State.ACTIVE) {
            saveUsage(true);usageHandler.postDelayed(this,30000)
        }else saveUsage(false)
    }}
    private fun usageClock()=com.rehab2.patient.PatientUsage.Clock(System.currentTimeMillis(),SystemClock.elapsedRealtime(),usageRun)
    private fun beginUsage() {
        val s=session?:return
        if(!foreground||!current()||!usagePermission.enabled||usageUnavailable||s.state()!=ActivitySession.State.ACTIVE)return
        if(usageCollector==null)usageCollector=com.rehab2.patient.PatientUsage.Collector(owner,"learning",s.activity(),usagePermission.revision)
        if(usageCollector?.begin(usageClock())==true){usageHandler.removeCallbacks(usageHeartbeat);usageHandler.postDelayed(usageHeartbeat,30000)}
    }
    private fun saveUsage(keep:Boolean) {
        val collector=usageCollector?:return
        if(!keep)usageHandler.removeCallbacks(usageHeartbeat)
        val segment=if(keep)collector.checkpoint(usageClock()) else collector.pause(usageClock())
        if(segment!=null)worker.execute {
            val stored=runCatching{if(AacPatientImages.store(this).currentPatientId()==owner)com.rehab2.patient.UsageStore(repo.db).append(owner,"learning",collector.session,segment) else false}.getOrDefault(false)
            if(!stored)runOnUiThread{if(current()){
                usageUnavailable=true;usageCollector=null;usageHandler.removeCallbacks(usageHeartbeat);usageNotice?.text=t("usage.unavailable")
            }}
        }
    }
    private fun uiLanguage()=com.rehab2.settings.L10n.ui(this)
    private fun wordLanguage()=session?.language()?:settings.getString("wordLanguage")
    private fun instruction(key:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.text(key,if(session!=null)record.getString("instructionLanguage") else settings.getString("instructionLanguage"),*args)
    private fun t(key:String)=com.rehab2.settings.L10n.text(key,com.rehab2.settings.L10n.ui(this))
    private fun current()=::owner.isInitialized&&owner==AacPatientImages.store(this).currentPatientId()&&!closed
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    override fun onCreate(saved:Bundle?) {super.onCreate(saved)
        if(android.os.Build.VERSION.SDK_INT<26||CallNetwork.peer(this)||CallNetwork.active!=null){finish();return}
        owner=AacPatientImages.store(this).currentPatientId();repo=LearningRepository(this)
        speech=LearningSpeech(this,owner){if(current()){
            if(automatic && target!=null)message.text="🔇 "+target!!.word(wordLanguage())
            else message.text=t("screen.learning.2595ebf7fba0")
            if(!answered && foreground && session?.state()==ActivitySession.State.ACTIVE){
                // Do not turn a missing spoken cue into an assistance request
                // or an independent success. Preserve actual responses.
                record.put("promptUnavailable",true)
                if(automatic){
                    if(cueDelivered!=null){helped=true;cueDelivered?.invoke()}
                } else if(mode=="spoken_image" && !helped){
                    helped=true
                    target?.let{visualCue(it)}
                }
            }
        }}
        page(t("screen.learning.071fcbfabca8"));work({repo.recover(owner);Triple(lessonSettings(),repo.photos(owner),com.rehab2.patient.UsageStore(repo.db).permission(owner))}){(s,p,permission)->
            settings=s;gamesAllowed=s.optBoolean("showGames");personal=p.map{LearningCatalog.personal(it.id,it.value)};usagePermission=permission
            if(!s.optBoolean("enabled",true)||!foreground||CallNetwork.active!=null)finish()
            else {
                if(beginAutomatic(saved?.getLong("lessonEnd") ?: 0L))nextBlock()
            }
        }
    }
    private var cueDelivered:(()->Unit)?=null
    private var parentMenu:(()->Unit)?=null
    private fun backTo(action:()->Unit){
        parentMenu=action
        button(t("web.play.back")){speech.stop();action()}
    }
    private fun page(title:String){cueDelivered=null;speech.stop();parentMenu=null;screen++;root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(12));setBackgroundColor(RehabDesign.background)}
        setContentView(android.widget.LinearLayout(this).apply{
            orientation=android.widget.LinearLayout.VERTICAL
            addView(com.rehab2.aac.LiveTestSession.cameraStop(this@LearningActivity))
            addView(ScrollView(this@LearningActivity).apply{isFillViewport=true;addView(root)},android.widget.LinearLayout.LayoutParams(-1,0,1f))
            val games=if(gamesAllowed)listOf(Button(this@LearningActivity).apply {
                com.rehab2.ui.pictureCaption(this,"🎮",t("games.title"))
                setOnClickListener {
                    if(current() && this@LearningActivity.foreground && !busy && CallNetwork.active==null && gamesAllowed){
                        speech.stop()
                        startActivity(Intent(this@LearningActivity,GamesActivity::class.java))
                    }
                }
            }) else emptyList()
            addView(com.rehab2.ui.CommunicatorReturn.bar(this@LearningActivity,games){finishActivity()})
        })
        if(!automatic)root.addView(TextView(this).apply{bindOrigin(owner,title);textSize=26f;com.rehab2.ui.RehabDesign.text(this,true)})
        message=TextView(this).apply{RehabDesign.text(this);textSize=if(automatic)40f else 20f;gravity=android.view.Gravity.CENTER;setPadding(0,dp(8),0,dp(8))};root.addView(message)
        usageNotice=if(usagePermission.enabled)TextView(this).apply{RehabDesign.text(this);text=t(if(usageUnavailable)"usage.unavailable" else "usage.visibleNotice");textSize=16f;root.addView(this)} else null
    }
    private fun button(label:String,action:()->Unit):Button{
        val pageId=screen
        return Button(this).apply{
            text=label;com.rehab2.ui.RehabDesign.patientButton(this)
            setOnClickListener{if(current()&&this@LearningActivity.foreground&&!busy&&screen==pageId)action()}
            root.addView(this,LinearLayout.LayoutParams(-1,-2))
        }
    }
    private fun <T> work(run:()->T,done:(T)->Unit){if(closed)return;busy=true;val token=screen
        worker.execute{val result=runCatching(run);runOnUiThread{busy=false;if(current()&&token==screen)result.fold(done){message.text=t("screen.learning.5cc94d6b1bb3")}}}
    }
    private var gamesAllowed=false
    private var automatic=false
    private val deadline=LessonDeadline()
    private val expiry=Runnable{checkDeadline()}
    private fun beginAutomatic(restored:Long=0L):Boolean {
        automatic=true
        deadline.start(settings.optInt("minutes",5),restored)
        return checkDeadline()
    }
    private fun checkDeadline():Boolean {
        usageHandler.removeCallbacks(expiry)
        if(!automatic)return true
        if(!foreground || !current() || isFinishing)return false
        return deadline.resume({usageHandler.postDelayed(expiry,it)},::finishActivity)
    }
    override fun onSaveInstanceState(outState:Bundle){
        super.onSaveInstanceState(outState)
        if(automatic)outState.putLong("lessonEnd",deadline.end)
    }
    private fun lessonSettings():JSONObject=repo.forLesson(owner).apply {
        put("showGames",com.rehab2.settings.SettingsStore(this@LearningActivity,repo.db).read(owner).values.optBoolean("gamesEnabled"))
    }
    private var previousCategory=""
    private var offset=0
    private fun nextBlock(){
        if(!current()||!foreground||CallNetwork.active!=null){finishActivity();return}
        val allowed=settings.optJSONArray("allowed")?:JSONArray(LearningCatalog.categories)
        val choices=listOf("personal","objects","shapes","colors").filter{key->
            (0 until allowed.length()).any{allowed.optString(it)==key}&&
              LearningCatalog.items(key,settings.getString("wordLanguage"),personal).size>=2
        }
        if(choices.isEmpty()){automatic=false;message.text=t("screen.learning.111ddb3020c0");return}
        val scope=ChoiceOrigin.training(owner,usagePermission)
        val guide=PersonalGuide(repo.db,owner)
        work({
            val history=if(settings.optBoolean("manual")||!scope.permits(owner,guide)) emptyList() else repo.evidence(owner).filter{it.optString("module")=="learning"}
            val lang=settings.getString("wordLanguage")
            val k=ActivityGuide.order(choices,previousCategory,history,lang).first()
            val ids=LearningCatalog.items(k,lang,personal).map{it.id}
            val start=if(history.isEmpty())ids.indices.random() else ActivityGuide.item(ids,history,k,lang)
            Triple(k,start,history.isNotEmpty())
        }){(id,start,adapted)->
            if(!foreground||CallNetwork.active!=null||adapted&&!scope.permits(owner,guide)){home();return@work}
            category=id;previousCategory=id;mode="spoken_image"
            offset=start
            propose()
        }
    }
    private fun guidance(s:ActivitySession){
        val pageId=screen
        val generation=s.generation()
        fun valid()=current()&&foreground&&automatic&&session===s&&screen==pageId&&
            CallNetwork.active==null&&s.resultAllowed(owner,generation)
        if(answered){
            root.postDelayed({if(valid()&&answered){round++;nextQuestion()}},1500L)
        }else target?.let{item->
            root.post{if(valid()&&!answered){
                if(mode=="sequence_next")speakSequencePrompt(item)
                else {wordPlayed=true;speak(item)}
            }}
        }
    }

    private fun permitted(category:String,language:String):Boolean{
        val allowed=settings.optJSONArray("allowed")?:JSONArray(LearningCatalog.categories)
        return category in LearningCatalog.categories && (0 until allowed.length()).any{allowed.optString(it)==category} &&
            (category!="personal" || personal.count{it.word(language).isNotBlank()}>=2)
    }
    private fun home(){if(automatic){finishActivity();return};pendingPlan=emptyList();programSpent=0;automatic=false;previousCategory="";session=null;speech.stop();page(t("screen.learning.071fcbfabca8"));message.text=t("screen.learning.f1f2e2f36a69")
        button(t("web.play.auto")){pendingPlan=emptyList();programSpent=0;if(beginAutomatic())nextBlock()}
        button(t("web.play.daily")){daily()}
        work({repo.results(owner).lastOrNull{it.value.optString("outcome")=="PAUSED"}}){saved->if(saved!=null)button(t("screen.learning.b6c6240f7924")){restorePaused(saved.id,saved.value)}}
        val interval=settings.optInt("suggestionMinutes")*60000L
        if(interval>0)work({val old=repo.db.list(owner,"state").firstOrNull{it.id=="learning_suggestion"}?.value?:JSONObject();val now=System.currentTimeMillis()
            val offer=LearningPolicy.canSuggest(now,old.optLong("last"),old.optLong("deferredUntil"),interval)
            if(offer)repo.write(owner,"state","learning_suggestion",old.put("last",now));offer}){if(it)message.text=t("screen.learning.4340ca4f378a")}
        button(t("screen.learning.e377ad730f12")){work({repo.plan(owner)}){p->
            val date=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT).format(java.util.Date())
            if(p==null||!p.optBoolean("approved")||p.optString("date")!=date){message.text=t("screen.learning.bfc2a9ae723e")}else {
                val plan=p.getJSONArray("items")
                val steps=(0 until plan.length()).map{plan.optString(it)}
                if(steps.isEmpty() || !steps.all{permitted(it,wordLanguage())}){
                    message.text=t("screen.learning.111ddb3020c0")
                }else{pendingPlan=steps;programChoice()}
            }
        }}
        val groups=LessonCollections.groups(owner,LearningCatalog.categories.filter{permitted(it,wordLanguage())})
        if(groups.isNotEmpty())button(t("lessons.title")){sections(groups,0)}
        button(t("screen.learning.a516a8d6c1a9")){startActivity(Intent(this,LocalMusicActivity::class.java))}
        button(t("screen.learning.3ba8d22778d9")){defer();finishActivity()}
    }
    private fun illustrated(key:String,title:String,spoken:String,valid:()->Boolean={true},action:()->Unit){
        val sourcePage=screen
        val symbol=when(key){
            "objects"->"🍎";"routine"->"📆";"symbols"->"🔢";"all"->"▦";"custom"->"⭐"
            "personal"->"🖼";"shapes"->"▲ ●";"colors"->"🎨";"clock"->"🕒";"days","date"->"📅"
            "sequence","sequence_next"->"① ② ③";"letters"->com.rehab2.settings.L10n.text("content.learning.letters",wordLanguage()).split('|').take(3).joinToString(" ")
            "numbers"->"123";"spoken_image"->"🔊 → 🖼";"same_image"->"🖼 = 🖼";"object_photo"->"📷"
            "word_image"->"💬 → 🖼";"image_word"->"🖼 → 💬"
            "video"->"📺";"music"->"♫";"games"->"🎲";"drawing"->"🖌";"social"->"📞";"communication"->"💬";"puzzle"->"🧩"
            else->""
        }
        val text=android.text.SpannableString(if(symbol.isBlank())title else "$symbol  $title")
        if(symbol.isNotBlank())text.setSpan(android.text.style.RelativeSizeSpan(1.45f),0,symbol.length,0)
        val card=button(title){
            if(foreground && CallNetwork.active==null && sourcePage==screen && valid()){speech.stop();action()}
        }
        card.text=text;card.contentDescription=title;card.minHeight=dp(88)
        card.setOnLongClickListener{
            if(current() && foreground && CallNetwork.active==null && !busy && sourcePage==screen && valid())
                speech.play(spoken,wordLanguage(),settings.optString("voice"))
            true
        }
    }
    private fun sections(groups:Map<String,List<String>>,index:Int){
        page(t("lessons.title"))
        LessonCollections.window(groups.keys.toList(),index).forEach{id->
            illustrated(id,t("lessons.$id"),com.rehab2.settings.L10n.text("lessons.$id",wordLanguage())){categories(groups,index,id,0)}
        }
        if(groups.size>3)button(t("content.answer.more")){sections(groups,LessonCollections.nextPage(groups.size,index))}
        backTo{home()}
    }
    private fun categories(groups:Map<String,List<String>>,section:Int,id:String,index:Int){
        page(t("lessons.$id"))
        val values=groups.getValue(id)
        LessonCollections.window(values,index).forEach{key->
            illustrated(key,LearningCatalog.category(key,uiLanguage()),LearningCatalog.category(key,wordLanguage())){
                category=key;chooseMode{categories(groups,section,id,index)}
            }
        }
        if(values.size>3)button(t("content.answer.more")){
            categories(groups,section,id,LessonCollections.nextPage(values.size,index))
        }
        backTo{sections(groups,section)}
    }
    private fun daily(){
        page(t("web.play.daily"))
        button(t("web.play.back")){home()}
        val lang=settings.getString("wordLanguage")
        val scope=ChoiceOrigin.training(owner,usagePermission)
        val started=scope.started
        val guide=PersonalGuide(repo.db,owner)
        work({
            val p=guide.permission()
            val s=com.rehab2.settings.SettingsStore(this,repo.db).read(owner).values
            val allowed=s.optJSONArray("allowed")?:JSONArray()
            val options=LearningCatalog.categories.filter{k->(0 until allowed.length()).any{allowed.optString(it)==k}&&
                LearningCatalog.items(k,lang,personal).size>=2}.toMutableList()
            if(s.optBoolean("gamesEnabled")){
                options.add("games")
                if(s.optBoolean("puzzlePhotosEnabled")&&personal.isNotEmpty())options.add("puzzle")
            }
            if(s.optBoolean("drawingEnabled"))options.add("drawing")
            options.add("communication")
            options.add("music")
            options.add("video")
            if(CallNetwork.enabled(this))options.add("social")
            val log=if(s.optBoolean("manual")||!scope.permits(owner,guide)||!guide.adaptation("daily").enabled)emptyList() else guide.dailyHistory()+repo.evidence(owner)
            Triple(ActivityGuide.daily(options,log,lang,started),p,log.isNotEmpty())
        }){(ordered,p,adapted)->
            fun show(index:Int){
                if(adapted&&!scope.permits(owner,guide)){home();return}
                page(t("web.play.daily"))
                message.text=t("web.play.optional")
                val shown=screen
                fun valid()=!adapted || scope.token?.let{ChoiceOrigin.accepts(owner,it)}==true
                if(adapted)root.watchRecommendation({shown==screen && !closed && valid()}){
                    if(current() && screen==shown){speech.stop();home()}
                }
                button(t("web.play.back")){home()}
                LessonCollections.window(ordered,index).forEach{k->
                    val title=when(k){
                        "video"->t("tv.title")
                        "music","drawing","games"->t(k+".title")
                        "social","communication"->t("web.play."+k)
                        "puzzle"->t("games.puzzle.title")
                        else->LearningCatalog.category(k,uiLanguage())
                    }
                    val spoken=when(k){
                        "video"->com.rehab2.settings.L10n.text("tv.title",lang)
                        "music","drawing","games"->com.rehab2.settings.L10n.text(k+".title",lang)
                        "social","communication"->com.rehab2.settings.L10n.text("web.play."+k,lang)
                        "puzzle"->com.rehab2.settings.L10n.text("games.puzzle.title",lang)
                        else->LearningCatalog.category(k,lang)
                    }
                    illustrated(k,title,spoken,::valid){
                        if(adapted&&!scope.permits(owner,guide)){home();return@illustrated}
                        if(k!="video" && scope.token!=null && p.enabled)worker.execute{runCatching{
                            if(current() && scope.permits(owner,guide))
                                guide.choice(k,lang,p,started){current() && scope.permits(owner,guide)}
                        }}
                        when(k){
                            "music"->startActivity(Intent(this,MusicActivity::class.java))
                            "games","puzzle"->startActivity(Intent(this,GamesActivity::class.java).putExtra("suggestPuzzle",k=="puzzle"))
                            "drawing"->startActivity(Intent(this,DrawingActivity::class.java))
                            "communication"->finishActivity()
                            "social","video"->{
                                // Opening the menu alone does not count as a TV choice.
                                DailyMenu.request(owner,k,SystemClock.elapsedRealtime())
                                startActivity(Intent(this,MainActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                                finishActivity()
                            }
                            else->{
                                category=k;previousCategory=k;offset=0;pendingPlan=emptyList();programSpent=0
                                mode=if(k=="sequence")"sequence_next" else "spoken_image"
                                if(beginAutomatic())propose()
                            }
                        }
                    }
                }
                if(ordered.size>3)button(t("content.answer.more")){show(if((index+1)*3<ordered.size)index+1 else 0)}
            }
            show(0)
        }
    }
    private fun defer(){val data=JSONObject().put("last",System.currentTimeMillis()).put("deferredUntil",System.currentTimeMillis()+4*60*60*1000L)
        worker.execute{runCatching{repo.write(owner,"state","learning_suggestion",data)}}}
    private fun programChoice(){page(t("screen.learning.e377ad730f12"));message.text=pendingPlan.joinToString(" → "){LearningCatalog.category(it,uiLanguage())}
        button(t("screen.learning.5646775cec59")){programSpent=0;nextProgram()};button(t("screen.learning.8777a9d57be7")){pendingPlan=emptyList();defer();home()}}
    private fun nextProgram(){if(pendingPlan.isEmpty()){home();return};category=pendingPlan.first();pendingPlan=pendingPlan.drop(1);chooseMode()}
    private fun chooseMode(index:Int=0,back:()->Unit={home()}){
        page(LearningCatalog.category(category,uiLanguage()))
        val photos=if(category=="personal")LessonCollections.matchingPhotos(LearningCatalog.items(category,wordLanguage(),personal)).size else 0
        val values=LessonCollections.modes(category,photos)
        LessonCollections.window(values,index).forEach{id->
            illustrated(id,LearningCatalog.mode(id,uiLanguage()),LearningCatalog.mode(id,wordLanguage())){mode=id;propose()}
        }
        if(values.size>3)button(t("content.answer.more")){chooseMode(LessonCollections.nextPage(values.size,index),back)}
        backTo(back)
    }
    private fun propose(){val kind="${category}_$mode";val lang=settings.getString("wordLanguage")
        val scope=ChoiceOrigin.training(owner,usagePermission)
        val guide=PersonalGuide(repo.db,owner)
        val evidence=ChoiceOrigin.annotate(JSONObject(),owner,scope.started,"individual")
        work({
            val adapt=!settings.optBoolean("manual") && scope.permits(owner,guide) && guide.adaptation("learning").enabled
            repo.proposal(owner,kind,lang,if(adapt)settings else JSONObject(settings.toString()).put("manual",true)) to adapt
        }){(proposal,adapt)->
            if(adapt&&!scope.permits(owner,guide)){home();return@work}
            duration=0;activeAt=0;responseElapsed=0;round=0;target=null;choices=emptyList();items=emptyList();helped=false;answered=false;wordPlayed=false;usageCollector=null
            if(automatic&&(!foreground||CallNetwork.active!=null)){home();return@work}
            level=if(automatic)2 else proposal.level.coerceAtMost(3);session=ActivitySession(owner,UUID.randomUUID().toString(),lang).also{it.waitForChoice(owner,it.generation())}
            actorTicket=scope.token
            ChoiceOrigin.finishEvidence(evidence,owner,scope.token)
            record=evidence.put("guideRevision",if(usagePermission.enabled)usagePermission.revision else 0L).put("module","learning").put("exercise",kind).put("language",lang).put("instructionLanguage",settings.getString("instructionLanguage"))
                .put("level",level).put("at",System.currentTimeMillis()).put("outcome","ACTIVE").put("correct",0).put("incorrect",0).put("help",0).put("repeats",0).put("pauses",0)
                .put("responses",JSONArray()).put("transitions",JSONArray()).put("reason",proposal.reason).put("presentation",mode).put("recognition",true)
            transition();page(LearningCatalog.mode(mode,uiLanguage()));message.text="${t("screen.learning.f9c974511ec8")}: $level\n"+LearningSettingsActivity.reason(proposal.reason,uiLanguage())
            record.put("automatic",automatic)
            val offered=session
            val offeredPage=screen
            if(adapt && !automatic)root.watchRecommendation({offeredPage==screen && scope.token?.let{ChoiceOrigin.accepts(owner,it)}==true}){
                if(current() && screen==offeredPage && session===offered)home()
            }
            fun begin(){val s=session?:return
                if(s!==offered || !foreground || CallNetwork.active!=null)return
                if(adapt&&!scope.permits(owner,guide)){home();return}
                if(s.accept(owner,s.generation())){transition();s.start(owner,s.generation());transition();duration=0;activeAt=SystemClock.elapsedRealtime();round=0
                    if(adapt && proposal.level==level && ChoiceOrigin.personal(record)){
                        worker.execute{runCatching{repo.db.atomic{
                            if(current() && scope.permits(owner,guide)){
                                repo.acceptLevel(owner,kind,lang,proposal)
                                check(current() && scope.permits(owner,guide))
                            }
                        }}}
                    }
                    nextQuestion()
                }
            }
            if(automatic){begin();return@work}
            button(t("screen.learning.8b4a9d6f2c45")){begin()}
            button(t("screen.learning.8777a9d57be7")){session?.decline();transition();persist("DECLINED");defer();home()}
        }
    }
    private fun transition(){val s=session?:return;record.optJSONArray("transitions")?.put(JSONObject().put("state",s.state().name).put("generation",s.generation()).put("at",System.currentTimeMillis()))}
    private fun restorePaused(id:String,value:JSONObject){runCatching {
        category=value.getString("category");mode=value.getString("mode");level=value.getInt("level");check(level<=settings.getInt("maximum"))
        val language=value.getString("language")
        check(permitted(category,language))
        items=LearningCatalog.items(category,language,personal)
        if(mode=="object_photo")items=LessonCollections.matchingPhotos(items)
        check(mode in LessonCollections.modes(category,items.size))
        target=items.first{it.id==value.getString("target")}
        val ids=value.getJSONArray("choices")
        check(ids.length() in 2..6)
        val original=(0 until ids.length()).map{ids.getString(it)}
        val visible=LessonCollections.resumedIds(original,checkNotNull(target).id)
        choices=original.map{id->items.single{it.id==id}}
        check(value.optString("contentStamp")==contentStamp())
        choices=choices.filter{it.id in visible}
        level=choices.size
        round=value.getInt("round");helped=value.optBoolean("helped");answered=value.optBoolean("answered");wordPlayed=value.optBoolean("wordPlayed");duration=value.getLong("durationMs");responseElapsed=value.optLong("responseElapsed");activeAt=0
        automatic=value.optBoolean("automatic")
        if(automatic && !beginAutomatic())return
        previousCategory=category;offset=value.optInt("offset")
        if(!automatic)offset=0
        check(offset in items.indices && round in 0..9)
        actorTicket=null
        record=JSONObject(value.toString()).put("level",level);session=ActivitySession.restorePaused(owner,id,language,value.getLong("generation"));transition();pausedPage()
    }.onFailure{message.text=t("screen.learning.b558be38ea3d")}}
    private fun nextQuestion(){val s=session?:return;if(s.state()!=ActivitySession.State.ACTIVE)return
        if(round>=settings.getInt("rounds")){complete();return}
        items=LearningCatalog.items(category,wordLanguage(),personal)
        if(mode=="object_photo")items=LessonCollections.matchingPhotos(items)
        if(items.size<2){message.text=t("screen.learning.111ddb3020c0");stopSession();return}
        level=level.coerceAtMost(items.size);record.put("level",level)
        target=items[(round+(if(automatic)offset else 0)+if(mode=="sequence_next")1 else 0)%items.size];choices=(listOf(target!!)+items.filter{it.id!=target!!.id}.shuffled().take(level-1)).shuffled()
        helped=false;answered=false;wordPlayed=false;responseElapsed=0;shown=0
        if(automatic){
            val item=target?:return
            page("")
            val frame=screen
            message.text=item.word(wordLanguage())
            image(item,root)
            speakThen(item,{current() && screen==frame && session===s && foreground && CallNetwork.active==null &&
                s.state()==ActivitySession.State.ACTIVE}){renderQuestion()}
        }else renderQuestion()
        persist("ACTIVE")
    }
    private fun sequencePrompt(item:LearningCatalog.Item):LearningCatalog.Item =
        items[LessonCollections.sequencePrompt(items.size,items.indexOfFirst{it.id==item.id})]
    private fun speakSequencePrompt(item:LearningCatalog.Item) {
        val lang=record.getString("instructionLanguage")
        val previous=sequencePrompt(item)
        speech.play(instruction("content.learning.next","word" to previous.word(lang)),lang,settings.optString("voice"),guide=true)
    }
    private fun image(item:LearningCatalog.Item,parent:LinearLayout,loaded:(Boolean)->Unit={}){
        if(category=="personal" && item.file.isBlank() && item.asset.isBlank() && item.glyph.isBlank()){
            loaded(false);return
        }
        if(item.asset.isBlank()&&item.file.isBlank()){parent.addView(TextView(this).apply{RehabDesign.text(this);text=item.glyph.ifBlank{item.word(wordLanguage())};textSize=if(automatic)96f else 40f;gravity=android.view.Gravity.CENTER},if(automatic)LinearLayout.LayoutParams(-1,0,1f) else LinearLayout.LayoutParams(-1,dp(96)));loaded(true);return}
        val image=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER;importantForAccessibility=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO};parent.addView(image,if(automatic)LinearLayout.LayoutParams(-1,0,1f) else LinearLayout.LayoutParams(-1,dp(if(choices.size<=2)192 else 148)))
        val token=screen;worker.execute{val bitmap=runCatching {
            val options=BitmapFactory.Options().apply{inSampleSize=if(automatic)1 else 2}
            if(item.file.isNotBlank())repo.file(owner,item.file)?.let{file->
                options.inJustDecodeBounds=true
                BitmapFactory.decodeFile(file.path,options)
                val sample=LessonCollections.photoSample(options.outWidth,options.outHeight)?:return@let null
                options.inSampleSize=sample
                options.inJustDecodeBounds=false
                BitmapFactory.decodeFile(file.path,options)
            } else assets.open("NovaRehab/icons/system/${item.asset}").use{BitmapFactory.decodeStream(it,null,options)}
        }.getOrNull();runOnUiThread{if(current()&&screen==token){
            image.setImageBitmap(bitmap)
            loaded(bitmap!=null)
        } else bitmap?.recycle()}}
    }
    private fun visualCue(item:LearningCatalog.Item){
        val delivered=cueDelivered
        image(item,root){loaded->if(loaded)delivered?.invoke()}
    }
    private fun renderQuestion(){val s=session?:return;val item=target?:return;val token=s.generation();val index=round
        page("${LearningCatalog.category(category,uiLanguage())} • ${round+1}/${settings.getInt("rounds")}")
        val pageId=screen
        message.text=instruction("content.learning.choose")
        val reference=mode in listOf("sequence_next","same_image","image_word","object_photo")
        shown=0L
        val presentation=LessonCollections.Presentation(pageId,choices.size+if(reference)1 else 0)
        val tiles=mutableListOf<LinearLayout>()
        val cue=LessonCollections.Cue(pageId,mode=="spoken_image" && !answered)
        val answerHost=root
        var waiting=false
        fun startAnswerTime(){
            if(!automatic || answered || waiting)return
            waiting=true
            answerHost.postDelayed({
                if(current() && foreground && screen==pageId && session===s && !answered &&
                    CallNetwork.active==null && s.resultAllowed(owner,token)){
                    record.put("skipped",record.optInt("skipped")+1)
                    solution(item,s,index)
                }
            },settings.optInt("answerSeconds",20).coerceIn(5,60)*1000L)
        }
        fun enable(){
            tiles.forEach{it.isEnabled=true}
            if(!answered)shown=SystemClock.elapsedRealtime()
            startAnswerTime()
        }
        if(mode=="spoken_image" && !answered){
            message.text=t("screen.learning.4900a261670e")
            cueDelivered={
                if(current() && foreground && screen==pageId && session===s && !answered &&
                    CallNetwork.active==null && s.resultAllowed(owner,token) && cue.delivered(screen))enable()
            }
        }
        fun visible(slot:Int,ok:Boolean) {
            if(!current() || screen!=pageId || session!==s || !s.resultAllowed(owner,token))return
            if(!ok)message.text=t("web.play.noPhotos")
            if(presentation.loaded(screen,slot,ok)){
                if(cue.pictures(screen))enable()
                if(automatic && !answered)guidance(s)
            }
        }
        if(mode=="sequence_next"){
            val previous=sequencePrompt(item);image(previous,root){visible(choices.size,it)}
            message.text=instruction("content.learning.next","word" to previous.word(wordLanguage()))
        }else if(mode in listOf("same_image","image_word","object_photo"))image(if(mode=="object_photo")LearningCatalog.objects.first{it.id==item.reference} else item,root){visible(choices.size,it)}
        else if(mode!="spoken_image")root.addView(TextView(this).apply{RehabDesign.text(this);text=item.word(wordLanguage());textSize=38f;gravity=android.view.Gravity.CENTER})
        if(automatic){
            // No timer on disabled choices. If the engine never calls back,
            // supply a visible cue and let the same two-image gate enable them.
            answerHost.postDelayed({
                if(current() && foreground && screen==pageId && session===s && !waiting && !answered &&
                    CallNetwork.active==null && s.resultAllowed(owner,token)){
                    if(presentation.ready(screen)){
                        helped=true
                        message.text=item.word(wordLanguage())
                        cueDelivered?.invoke()
                    }else finishActivity()
                }
            },12_000L)
        }
        if(!automatic && !answered)button(t("ui.skip")){
            if(!answered && foreground && index==round && s.resultAllowed(owner,token)){
                speech.stop();record.put("skipped",record.optInt("skipped")+1)
                round++;nextQuestion()
            }
        }
        val grid=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(grid,if(automatic)LinearLayout.LayoutParams(-1,0,1f) else LinearLayout.LayoutParams(-1,-2))
        val left=com.rehab2.ui.CommunicatorReturn.left(this)
        choices.chunked(2).forEach {rowItems->val row=LinearLayout(this);grid.addView(row,if(automatic)LinearLayout.LayoutParams(-1,0,1f) else LinearLayout.LayoutParams(-1,-2))
            (if(left)rowItems else rowItems.reversed()).forEach{option->val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(6),dp(6),dp(6),dp(6));setBackgroundColor(0xffe6eef4.toInt());minimumHeight=dp(140);isClickable=true;isFocusable=true}
                row.addView(card,LinearLayout.LayoutParams(0,if(automatic)-1 else -2,1f).apply{setMargins(dp(4),dp(4),dp(4),dp(4))})
                val slot=tiles.size
                tiles.add(card)
                card.isEnabled=false
                if(mode=="image_word"){
                    card.addView(TextView(this).apply{RehabDesign.text(this);text=option.word(wordLanguage());textSize=28f;gravity=android.view.Gravity.CENTER;minHeight=dp(120)})
                    visible(slot,option.word(wordLanguage()).isNotBlank())
                } else image(option,card){visible(slot,it)}
                card.contentDescription=option.word(wordLanguage())
                card.setOnClickListener{if(!presentation.ready(screen)||!cue.ready(screen)||CallNetwork.active!=null||!current()||!foreground||busy||screen!=pageId||session!==s||answered||round!=index||!s.resultAllowed(owner,token)||SystemClock.elapsedRealtime()-shown<settings.getInt("responseDelayMs"))return@setOnClickListener
                    speech.stop();answered=true;val correct=option.id==item.id;val key=if(correct)"correct" else "incorrect";record.put(key,record.getInt(key)+1)
                    record.getJSONArray("responses").put(JSONObject().put("correct",correct).put("help",helped).put("ms",responseElapsed+SystemClock.elapsedRealtime()-shown).put("item",item.id))
                    message.text=if(correct)t("screen.learning.d9d26d5e4662")else t("screen.learning.eb1574bd99ed")
                    persist("ACTIVE")
                    if(automatic){
                    if(correct){message.text="✓  "+item.word(wordLanguage());guidance(s)}
                    else solution(item,s,index)
                    return@setOnClickListener
                    }
                    if(!correct)button(t("screen.learning.9bd64563470a")){record.put("repeats",record.getInt("repeats")+1);answered=false;responseElapsed=0;shown=SystemClock.elapsedRealtime();renderQuestion()}
                    button(t("screen.learning.c3528155a310")){if(round==index&&s.resultAllowed(owner,token)){round++;nextQuestion()}}
                }
            }
        }
        if(automatic){beginUsage();if(answered)guidance(s);return}
        button(t("screen.learning.48d25c032261")){if(!answered&&s.resultAllowed(owner,token)){helped=true;record.put("help",record.getInt("help")+1);message.text=t("screen.learning.50f673359e39")+" "+item.word(wordLanguage());visualCue(item)}}
        button(t("screen.learning.dc77e25e8459")){if(s.resultAllowed(owner,token)){
            record.put("repeats",record.getInt("repeats")+1)
            val language=record.getString("instructionLanguage")
            if(mode=="sequence_next")speakSequencePrompt(item)
            else speech.play(com.rehab2.settings.L10n.text("content.learning.choose",language),language,settings.optString("voice"),guide=true)
        }}
        if(answered)button(t("screen.learning.c3528155a310")){if(round==index&&s.resultAllowed(owner,token)){round++;nextQuestion()}}
        button(t("screen.learning.7d03e278e7bb")){pauseSession()};button(t("screen.learning.9a8b424098c6")){stopSession();home()}
        beginUsage()
    }
    private fun solution(item:LearningCatalog.Item,s:ActivitySession,index:Int){
        page("")
        val frame=screen
        message.text=item.word(wordLanguage())
        image(item,root)
        speakThen(item,{current() && foreground && screen==frame && session===s && round==index &&
            CallNetwork.active==null && s.state()==ActivitySession.State.ACTIVE}){round++;nextQuestion()}
    }
    /** Continue only after the word was heard. A failed or missing voice has a bounded wait. */
    private fun speakThen(item:LearningCatalog.Item,valid:()->Boolean,next:()->Unit){
        val host=root
        val begun=SystemClock.elapsedRealtime()
        var used=false
        fun go(){if(!used){used=true;if(valid())next()}}
        host.postDelayed({go()},8000L)
        speak(item){host.postDelayed({go()},maxOf(700L,2400L-(SystemClock.elapsedRealtime()-begun)))}
    }
    private fun speak(item:LearningCatalog.Item,finished:()->Unit={}){val token=session?.generation();val s=session?:return;val lang=wordLanguage()
        val delivered=cueDelivered
        work({repo.recording(owner,item.id,lang)?.let{repo.file(owner,it.optString("file"))}}){file->if(foreground && CallNetwork.active==null && session===s && s.resultAllowed(owner,token?:-1))speech.play(item.word(lang),lang,settings.optString("voice"),if(settings.optString("source")=="synth")null else file,settings.optString("source")!="synth"){delivered?.invoke();finished()}}
    }
    private fun accountTime(){saveUsage(false);if(activeAt>0){duration+=SystemClock.elapsedRealtime()-activeAt;activeAt=0}}
    private fun contentStamp()=java.security.MessageDigest.getInstance("SHA-256").digest(choices.joinToString("\u001f"){"${it.id}\u001e${it.sl}\u001e${it.uk}\u001e${it.file}"}.toByteArray()).joinToString(""){"%02x".format(it)}
    private fun pauseSession(){speech.stop();val s=session?:return;if(s.state()==ActivitySession.State.ACTIVE){accountTime();if(!answered&&shown>0)responseElapsed+=SystemClock.elapsedRealtime()-shown;shown=0;s.incomingCall();transition();record.put("pauses",record.getInt("pauses")+1);persist("PAUSED")};if(foreground&&s.state()==ActivitySession.State.PAUSED){if(automatic)finishActivity() else pausedPage()}}
    private fun pausedPage(){page(t("screen.learning.7d03e278e7bb"));message.text=t("screen.learning.64cf5733ffbd")
        button(t("screen.learning.a7753802b39b")){if(CallNetwork.active==null&&session?.resumeByPatient(owner)==true){transition();activeAt=SystemClock.elapsedRealtime();shown=activeAt;renderQuestion()}}
        button(t("screen.learning.9a8b424098c6")){stopSession();home()}}
    private fun persist(outcome:String){val s=session?:return
        ChoiceOrigin.finishEvidence(record,owner,actorTicket)
        record.put("sequence",record.optLong("sequence")+1);val value=JSONObject(record.toString()).put("outcome",outcome).put("durationMs",duration+if(activeAt>0)SystemClock.elapsedRealtime()-activeAt else 0)
        value.put("offset",offset).put("category",category).put("mode",mode).put("round",round).put("target",target?.id.orEmpty()).put("choices",JSONArray(choices.map{it.id}))
            .put("generation",s.generation()).put("helped",helped).put("answered",answered).put("wordPlayed",wordPlayed).put("responseElapsed",responseElapsed).put("contentStamp",contentStamp())
        val responses=value.getJSONArray("responses");val correct=value.getInt("correct");val incorrect=value.getInt("incorrect")
        // Shared result contract guards all persisted summaries; refusal is never an incorrect answer.
        ExerciseResult(s.activity(),owner,s.activity(),value.getString("exercise"),s.language(),level,System.currentTimeMillis(),null,value.getLong("durationMs"),correct+incorrect,correct,incorrect,
            (0 until responses.length()).count{!responses.getJSONObject(it).getBoolean("help")},(0 until responses.length()).count{responses.getJSONObject(it).getBoolean("help")},
            (0 until responses.length()).map{responses.getJSONObject(it).getLong("ms")},value.getInt("pauses"),outcome=="STOPPED",ExerciseResult.Outcome.valueOf(outcome),settings.getString("instructionLanguage"),mode,value.getInt("repeats"),if(helped)"image" else "none")
        worker.execute{val result=runCatching{check(repo.writeResult(owner,s.activity(),value))};if(result.isFailure)runOnUiThread{if(current())message.text=t("screen.learning.cd1d36a3ec33")}}
    }
    private fun complete(){accountTime();session?.complete();transition();persist("COMPLETED");programSpent+=duration;if(programSpent>=settings.getInt("minutes")*60000L)pendingPlan=emptyList();speech.stop();page(t("screen.learning.66d85a7d0ce4"));message.text=t("screen.learning.36982e39d25e")
        if(automatic){
            val frame=screen
            root.postDelayed({
                if(current()&&screen==frame&&foreground&&CallNetwork.active==null){
                    if(programSpent<settings.getInt("minutes")*60000L)nextBlock() else finish()
                }
            },900L)
            return
        }
        if(pendingPlan.isNotEmpty())button(t("screen.learning.3f795436e873")){nextProgram()}
        button(t("screen.learning.e0aff8356872")){home()}}
    private fun stopSession(){accountTime();session?.let{if(it.state() !in listOf(ActivitySession.State.COMPLETE,ActivitySession.State.DECLINED,ActivitySession.State.STOPPED)){it.stop();transition();persist("STOPPED")}};speech.stop()}
    private fun finishActivity(){stopSession();finish()}
    override fun onBackPressed(){
        val back=parentMenu
        if(back==null || !current()){finishActivity();return}
        if(!busy){speech.stop();back()}
    }
    override fun onResume(){
        super.onResume();foreground=true
        if(!::owner.isInitialized || !current()){finish();return}
        if(!checkDeadline())return
        if(CallNetwork.enabled(this))lobby=CallLobby(this){pauseSession()}
        val paused=session?:return
        if(paused.state()!=ActivitySession.State.PAUSED)return
        work({lessonSettings()}){fresh->
            if(!foreground || session!==paused || CallNetwork.active!=null)return@work
            if(!checkDeadline())return@work
            if(!fresh.optBoolean("enabled",true)){finishActivity();return@work}
            val changed=paused.language()!=fresh.getString("wordLanguage") ||
                record.getString("instructionLanguage")!=fresh.getString("instructionLanguage")
            settings=fresh;gamesAllowed=fresh.optBoolean("showGames")
            if(changed || !permitted(category,paused.language())){
                stopSession();session=null
                if(automatic)nextBlock() else home()
            }else if(!automatic)pausedPage()
            else if(paused.resumeByPatient(owner)){
                transition();activeAt=SystemClock.elapsedRealtime()
                if(answered){round++;nextQuestion()}else renderQuestion()
            }
        }
    }
    override fun onPause(){foreground=false;usageHandler.removeCallbacks(expiry);if(::speech.isInitialized)pauseSession();lobby?.close();lobby=null;super.onPause()}
    override fun onDestroy(){usageHandler.removeCallbacksAndMessages(null);if(::speech.isInitialized){if(session?.state()!=ActivitySession.State.PAUSED)stopSession();speech.close()};closed=true;worker.execute{if(::repo.isInitialized)repo.close()};worker.shutdown();super.onDestroy()}
}
