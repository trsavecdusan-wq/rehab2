package com.rehab2

import com.rehab2.ui.RehabDesign

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.widget.*
import com.rehab2.aac.AacPatientImages
import com.rehab2.calls.CallLobby
import com.rehab2.calls.CallNetwork
import com.rehab2.rehabilitation.*
import com.rehab2.settings.L10n
import com.rehab2.settings.SettingsStore
import org.json.JSONObject
import java.util.UUID

/** Local, voluntary activities. No microphone, generated speech, ads or parallel patient database. */
class GamesActivity:com.rehab2.settings.LocalizedActivity() {
    private lateinit var owner:String
    private lateinit var repo:LearningRepository
    private lateinit var root:LinearLayout
    private lateinit var message:TextView
    private var settings=JSONObject()
    private var session:ActivitySession?=null
    private var actorTicket:Long?=null
    private var record=JSONObject()
    private var memory:MemoryGame?=null
    private var blocks:FallingBlocks?=null
    private var target:TargetGame?=null
    private var sorting:SortingGame?=null
    private var garden:GardenGame?=null
    private var coffee:CoffeeGame?=null
    private var memories:MemoriesGame?=null
    private var puzzle:PhotoPuzzle?=null
    private var puzzlePhoto:PuzzlePhoto.Source?=null
    private var history=emptyList<JSONObject>()
    private var historyOrigin:ChoiceOrigin.Activity?=null
    private var gamesAdaptation=false
    private fun canAdapt()=gamesAdaptation && historyOrigin?.personalized(owner,usagePermission.enabled,settings.optBoolean("manual"))==true
    private var preferences=emptyMap<String,JSONObject>()
    private var settingsRevision=0L
    private var closed=false
    private var foreground=false
    private var busy=false
    private var screen=0L
    private var activeAt=0L
    private var duration=0L
    private var helpShowing=false
    private var lobby:CallLobby?=null
    private var boardView:View?=null
    private var usagePermission=com.rehab2.patient.UsageStore.Permission(false,0)
    private var usage:com.rehab2.patient.PatientUsage.Collector?=null
    private val usageRun=UUID.randomUUID().toString()
    private var usageUnavailable=false
    private var usageNotice:TextView?=null
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val handler=Handler(Looper.getMainLooper())
    private val heartbeat=object:Runnable {override fun run(){
        if(active()){saveUsage(true);handler.postDelayed(this,30000)}else saveUsage(false)
    }}
    private fun clock()=com.rehab2.patient.PatientUsage.Clock(System.currentTimeMillis(),SystemClock.elapsedRealtime(),usageRun)
    private fun beginUsage(){val s=session?:return
        if(!active()||!usagePermission.enabled||usageUnavailable)return
        if(usage==null)usage=com.rehab2.patient.PatientUsage.Collector(owner,"game",s.activity(),usagePermission.revision)
        if(usage?.begin(clock())==true){handler.removeCallbacks(heartbeat);handler.postDelayed(heartbeat,30000)}
    }
    private fun saveUsage(keep:Boolean){val collector=usage?:return
        if(!keep)handler.removeCallbacks(heartbeat)
        val segment=if(keep)collector.checkpoint(clock())else collector.pause(clock())
        if(segment!=null)worker.execute{
            val stored=runCatching{if(AacPatientImages.store(this).currentPatientId()==owner)com.rehab2.patient.UsageStore(repo.db).append(owner,"game",collector.session,segment)else false}.getOrDefault(false)
            if(!stored)runOnUiThread{if(current()){usageUnavailable=true;usage=null;handler.removeCallbacks(heartbeat);usageNotice?.text=L10n.uiText(this,"usage.unavailable")}}
        }
    }
    private data class HomeData(val snapshot:SettingsStore.Snapshot,val records:List<JSONObject>,val preferences:Map<String,JSONObject>,val permission:com.rehab2.patient.UsageStore.Permission,val evidence:List<JSONObject>,val adapt:Boolean)
    private val fall=object:Runnable {override fun run(){
        val g=blocks
        if(!active()||g==null||!settings.optBoolean("automaticFall")||g.level==1)return
        g.down();persist("ACTIVE");if(g.finished)complete() else {boardView?.invalidate();scheduleFall()}
    }}
    private fun current()=::owner.isInitialized&&!closed&&owner==AacPatientImages.store(this).currentPatientId()
    private fun active()=current()&&foreground&&CallNetwork.active==null&&session?.state()==ActivitySession.State.ACTIVE
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    private fun t(key:String,vararg args:Pair<String,String>)=L10n.text("games.$key",L10n.ui(this),*args)
    private fun number(n:Int)=L10n.number(n,L10n.ui(this))
    override fun onCreate(saved:Bundle?){super.onCreate(saved)
        if(android.os.Build.VERSION.SDK_INT<26||CallNetwork.peer(this)||CallNetwork.active!=null){finish();return}
        owner=AacPatientImages.store(this).currentPatientId();repo=LearningRepository(this)
        page(t("title"));loadHome()
    }
    private fun page(title:String){screen++;boardView=null
        val shell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(8),dp(10),dp(8));setBackgroundColor(RehabDesign.background)}
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        shell.addView(ScrollView(this).apply{isFillViewport=true;addView(root)},LinearLayout.LayoutParams(-1,0,1f));shell.addView(com.rehab2.aac.LiveTestSession.cameraStop(this),0);shell.addView(com.rehab2.ui.CommunicatorReturn.bar(this){exit()});setContentView(shell);com.rehab2.aac.LiveTestSession.attach(this)
        // The patient does not read. Titles and instructions stay in the model for
        // accessibility and evidence; only pictures and caregiver notices are visible.
        setTitle(title)
        root.addView(TextView(this).apply{bindOrigin(owner,title);textSize=26f;com.rehab2.ui.RehabDesign.text(this,true);visibility=View.GONE})
        message=TextView(this).apply{RehabDesign.text(this);textSize=19f;setPadding(0,dp(8),0,dp(8));visibility=View.GONE};root.addView(message)
        usageNotice=if(usagePermission.enabled)TextView(this).apply{RehabDesign.text(this);text=L10n.uiText(this@GamesActivity,if(usageUnavailable)"usage.unavailable" else "usage.visibleNotice");textSize=16f;root.addView(this)}else null
    }
    private fun button(label:String,parent:LinearLayout=root,action:()->Unit):Button {
        val token=screen
        return Button(this).apply{text=label;com.rehab2.ui.RehabDesign.patientButton(this)
            setOnClickListener{if(current()&&this@GamesActivity.foreground&&!busy&&token==screen&&CallNetwork.active==null)action()}
            parent.addView(this,if(parent==root)LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(0,-2,1f))}
    }
    /** Text for the caregiver only: a missing permission or an error. */
    private fun note(text:String){message.textSize=19f;message.gravity=android.view.Gravity.START;message.text=text;message.contentDescription=null;message.visibility=View.VISIBLE}
    /** Neutral picture feedback. It is never a red cross or a penalty. */
    private fun cue(symbol:String,label:String){message.textSize=44f;message.gravity=android.view.Gravity.CENTER;message.text=symbol;message.contentDescription=label;message.visibility=View.VISIBLE}
    private fun icon(symbol:String,label:String,parent:LinearLayout=root,height:Int=88,action:()->Unit)=button(symbol,parent,action).apply{
        contentDescription=label;textSize=40f;minHeight=dp(height);setPadding(dp(4),dp(4),dp(4),dp(4))}
    private fun fill(row:LinearLayout){root.addView(row,LinearLayout.LayoutParams(-1,0,1f))}
    private fun tile(row:LinearLayout,kind:String,label:String,action:()->Unit){
        icon(pictures[kind].orEmpty(),label,row,if(resources.configuration.screenHeightDp<780)86 else 118,action).apply{
            textSize=if(resources.configuration.screenHeightDp<780)42f else 56f;layoutParams=LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(dp(5),dp(5),dp(5),dp(5))}
            if(kind=="blocks")RehabDesign.pictureAction(this,BlocksPicture())
        }
    }
    private fun <T> work(run:()->T,done:(T)->Unit){busy=true;val token=screen
        worker.execute{val result=runCatching(run);runOnUiThread{busy=false;if(current()&&token==screen)result.fold(done){note(t("storageError"))}}}
    }
    private var solo:SoloPlayView?=null
    private fun openSolo(){
        val lang=L10n.ui(this)
        val opened=System.currentTimeMillis()
        val actor=ChoiceOrigin.ticket(owner)
        val guide=PersonalGuide(repo.db,owner)
        val permission=usagePermission
        work({
            val saved=repo.db.list(owner,"state").firstOrNull{it.id=="solo_cards"}?.value?.optString("position")?:"null"
            saved to if(settings.optBoolean("manual"))JSONObject() else guide.levels(lang,false)
        }){(saved,levels)->
            if(!foreground||CallNetwork.active!=null)return@work
            val layout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            val back=Button(this).apply{text="🎮";contentDescription=t("home");RehabDesign.patientButton(this);textSize=32f;setOnClickListener{leaveSolo()}}
            val currentLevels=if(actor!=null && ChoiceOrigin.accepts(owner,actor))levels else JSONObject()
            solo=SoloPlayView(this,saved,currentLevels,{
                actor!=null && ChoiceOrigin.accepts(owner,actor) && CallNetwork.active==null
            },{event->
                if(current()&&permission.enabled)worker.execute{runCatching{if(current())guide.practice(event,lang,false,permission,opened,actor)}}
            }){raw->
                if(current()&&foreground&&CallNetwork.active==null)worker.execute{
                    runCatching{repo.write(owner,"state","solo_cards",JSONObject().put("position",raw))}.onFailure{
                        runOnUiThread{if(current())Toast.makeText(this,t("storageError"),Toast.LENGTH_LONG).show()}
                    }
                }
            }
            layout.addView(solo!!.view,LinearLayout.LayoutParams(-1,0,1f));layout.addView(com.rehab2.ui.CommunicatorReturn.bar(this,listOf(back)){exit()});layout.addView(com.rehab2.aac.LiveTestSession.cameraStop(this),0);setContentView(layout);com.rehab2.aac.LiveTestSession.attach(this)
        }
    }
    private fun leaveSolo(){solo?.close();solo=null;loadHome()}
    private fun loadHome(){session=null;memory=null;blocks=null;target=null;sorting=null;garden=null;coffee=null;memories=null;puzzle=null;puzzlePhoto=null;page(t("title"));message.text=t("loading")
        val origin=ChoiceOrigin.activity(owner)
        work({repo.db.atomic{
            val guide=PersonalGuide(repo.db,owner)
            val cut=guide.since()
            val adapt=guide.adaptation("games").enabled
            HomeData(SettingsStore(this,repo.db).read(owner),repo.gameResults(owner).map{it.value},
            if(!adapt)emptyMap() else repo.db.list(owner,"state").filter{it.id.startsWith("games_preference_")&&it.value.optLong("at")>cut}.associate{it.id.removePrefix("games_preference_") to it.value},com.rehab2.patient.UsageStore(repo.db).permission(owner),if(!adapt)emptyList() else repo.evidence(owner).filter{it.optString("module")=="games"},adapt)}}){data->
            val snapshot=data.snapshot;val records=data.records;val values=snapshot.values;settings=values;settingsRevision=snapshot.revision
            gamesAdaptation=data.adapt
            historyOrigin=origin
            usagePermission=data.permission
            history=if(canAdapt())data.evidence else emptyList()
            preferences=if(canAdapt())data.preferences else emptyMap()
            if(!values.optBoolean("gamesEnabled")){note(t("disabled"));return@work}
            if(intent.getBooleanExtra("suggestPuzzle",false)&&values.optBoolean("puzzlePhotosEnabled")){
                intent.removeExtra("suggestPuzzle")
                choosePhotos("puzzle",0);return@work
            }
            message.text=t("homeHelp")
            if(canAdapt() && history.isNotEmpty()){
                val shown=screen
                root.watchRecommendation({shown==screen && canAdapt()}){
                    if(current() && shown==screen){
                        message.text=t("homeHelp")
                        history=emptyList();preferences=emptyMap()
                    }
                }
                val ideas=ActivityGuide.order(listOf("memory","sorting","garden","coffee","butterfly","bubbles","blocks"),"",history,L10n.ui(this))
                message.text=listOf(message.text,L10n.uiText(this,"web.play.suggest"),ideas.take(2).joinToString(" · "){t(it+".title")}).joinToString("\n")
            }
            records.lastOrNull{it.optString("outcome") in listOf("ACTIVE","PAUSED","INTERRUPTED_BY_CALL")}?.let{value->
                val row=LinearLayout(this);fill(row)
                icon("▶  "+pictures[value.optString("exercise")].orEmpty(),t("resumeSaved"),row,112){restore(value)}.apply{
                    textSize=52f;layoutParams=LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(dp(5),dp(5),dp(5),dp(5))}}
            }
            // Photo activities appear only after the caregiver allowed photos, so a
            // picture never leads the patient to a text-only refusal.
            val shown=buildList {
                add("cards");add("blocks");add("memory");add("butterfly");add("bubbles");add("sorting");add("garden");add("coffee")
                if(values.optBoolean("puzzlePhotosEnabled"))add("puzzle")
                if(values.optBoolean("memoriesPhotosEnabled"))add("memories")
            }
            shown.chunked(2).forEach{pair->
                val row=LinearLayout(this);fill(row)
                pair.forEach{kind->tile(row,kind,if(kind=="cards")L10n.uiText(this,"web.play.solo") else t("$kind.title")){
                    when(kind){"cards"->openSolo();"puzzle","memories"->choosePhotos(kind,0);else->choose(kind)}
                }}
            }
        }
    }
    private fun readPhoto(kind:String,id:String,expected:String?=null):PuzzlePhoto.Source = when(kind){
        "puzzle"->PuzzlePhoto.read(this,repo,owner,id,expected)
        "memories"->PuzzlePhoto.readMemories(this,repo,owner,id,expected)
        else->error("UNKNOWN_PHOTO_ACTIVITY")
    }
    private fun choosePhotos(kind:String,offset:Int){require(kind in listOf("puzzle","memories"));page(t("$kind.title"));message.text=t("loading")
        work({
            val allowed=SettingsStore(this,repo.db).read(owner).values.getBoolean("${kind}PhotosEnabled")
            val ids=if(allowed)repo.photos(owner).map{it.id}else emptyList()
            Triple(allowed,ids.size,ids.drop(offset).take(4).mapIndexedNotNull{index,id->runCatching{(offset+index+1) to readPhoto(kind,id)}.getOrNull()})
        }){(allowed,count,photos)->
            if(photos.isEmpty())note(t(if(!allowed)"$kind.permission" else if(count==0)"$kind.empty" else "$kind.missing"))
            photos.forEach{(index,photo)->
                root.addView(ImageView(this).apply{setImageBitmap(photo.image);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription=t("$kind.photo","count" to number(index))
                    isFocusable=true;setOnClickListener{if(!busy&&current()){puzzlePhoto=photo;choose(kind)}}
                },LinearLayout.LayoutParams(-1,dp(170)).apply{setMargins(0,dp(6),0,dp(6))})
            }
            if(offset>0)icon("◀",t("$kind.previousPhotos")){choosePhotos(kind,(offset-4).coerceAtLeast(0))}
            if(offset+4<count)icon("▶",t("$kind.nextPhotos")){choosePhotos(kind,offset+4)}
            icon("🎲",t("home")){loadHome()}
        }
    }
    /** One touch starts the caregiver's configured level. Levels are changed in settings, never by the patient. */
    private fun choose(kind:String){
        val levels=when(kind){"memory"->(2..6).toList();"coffee","memories"->(1..3).toList();else->(1..6).toList()}
        val configured=settings.getInt(if(kind=="memory")"memoryPairs" else "${kind}Level")
        val origin=ChoiceOrigin.activity(owner)
        val level=preferences[kind]?.takeIf{canAdapt() && it.optString("selection") in setOf("patient","continuation") &&
            it.optLong("permission")==usagePermission.revision && it.optString("language")==L10n.ui(this) &&
            it.optLong("settingsRevision",-1)==settingsRevision}?.optInt("level")?.takeIf{it in levels}?:configured
        start(kind,level,origin,false)
    }
    private fun start(kind:String,level:Int,origin:ChoiceOrigin.Activity,explicit:Boolean){
        if(kind in listOf("puzzle","memories")){
            val photo=puzzlePhoto?:return
            work({runCatching{readPhoto(kind,photo.id,photo.fingerprint)}.getOrNull()}){fresh->
                if(fresh==null)note(t("$kind.missing")) else {puzzlePhoto=fresh;startReady(kind,level,origin,explicit)}
            }
        }else startReady(kind,level,origin,explicit)
    }
    private fun startReady(kind:String,level:Int,origin:ChoiceOrigin.Activity,explicit:Boolean){
        if(!current()||!foreground||CallNetwork.active!=null)return
        if(!origin.currentFor(owner)){loadHome();return}
        val id=UUID.randomUUID().toString();val language=L10n.ui(this)
        session=ActivitySession(owner,id,language).also{check(it.accept(owner,it.generation()));check(it.start(owner,it.generation()))}
        memory=if(kind=="memory")MemoryGame(level,java.security.SecureRandom().nextLong())else null
        blocks=if(kind=="blocks")FallingBlocks(level,java.security.SecureRandom().nextLong())else null
        target=if(kind in TargetGame.kinds)TargetGame(kind,level,java.security.SecureRandom().nextLong())else null
        sorting=if(kind=="sorting")SortingGame(level,java.security.SecureRandom().nextLong())else null
        garden=if(kind=="garden")GardenGame(level)else null
        coffee=if(kind=="coffee")CoffeeGame(level)else null
        memories=if(kind=="memories")puzzlePhoto!!.let{MemoriesGame(level,it.id,it.fingerprint)}else null
        puzzle=if(kind=="puzzle")puzzlePhoto!!.let{PhotoPuzzle(level,it.id,it.fingerprint,java.security.SecureRandom().nextLong())}else null
        duration=0;activeAt=SystemClock.elapsedRealtime();helpShowing=false;usage=null
        actorTicket=ChoiceOrigin.ticket(owner)
        record=com.rehab2.rehabilitation.ChoiceOrigin.annotate(JSONObject(),owner,System.currentTimeMillis(),"individual").put("guideRevision",if(usagePermission.enabled)usagePermission.revision else 0L).put("module","games").put("patient",owner).put("session",id).put("exercise",kind).put("language",language)
            .put("level",level).put("at",System.currentTimeMillis()).put("help",0).put("pauses",0).put("sequence",0)
        val captured=actorTicket
        val consent=usagePermission
        if(captured!=null && canAdapt() && origin.personalized(owner,consent.enabled,settings.optBoolean("manual"))){
            // Remember the level for continuity. A preselected level is never a preference signal.
            val preference=JSONObject().put("level",level).put("settingsRevision",settingsRevision)
                .put("selection",if(explicit)"patient" else "continuation")
                .put("at",System.currentTimeMillis()).put("permission",consent.revision).put("language",language)
            worker.execute{runCatching{repo.db.atomic{
                if(current() && ChoiceOrigin.accepts(owner,captured) && PersonalGuide(repo.db,owner).run{permission()==consent && adaptation("games").enabled})
                    repo.write(owner,"state","games_preference_$kind",preference)
            }}}
        }
        persist("ACTIVE");render()
    }
    private fun restore(value:JSONObject){runCatching {
        GameRecord.validate(owner,value.getString("session"),value)
        actorTicket=null
        record=JSONObject(value.toString());val kind=value.getString("exercise")
        memory=if(kind=="memory")MemoryGame.restore(value.getJSONObject("game"))else null
        blocks=if(kind=="blocks")FallingBlocks.restore(value.getJSONObject("game"))else null
        target=if(kind in TargetGame.kinds)TargetGame.restore(value.getJSONObject("game"))else null
        sorting=if(kind=="sorting")SortingGame.restore(value.getJSONObject("game"))else null
        garden=if(kind=="garden")GardenGame.restore(value.getJSONObject("game"))else null
        coffee=if(kind=="coffee")CoffeeGame.restore(value.getJSONObject("game"))else null
        memories=if(kind=="memories")MemoriesGame.restore(value.getJSONObject("game"))else null
        puzzle=if(kind=="puzzle")PhotoPuzzle.restore(value.getJSONObject("game"))else null;puzzlePhoto=null
        session=ActivitySession.restorePaused(owner,value.getString("session"),value.getString("language"),value.getLong("generation"))
        duration=value.getLong("durationMs");activeAt=0;helpShowing=value.optBoolean("helpShowing");usage=null
        persist("PAUSED");pausedPage()
    }.onFailure{note(t("storageError"))}}
    private fun render(){if(!active())return
        val kind=record.getString("exercise");page(t("$kind.title"))
        memory?.let{g->
            message.text=when{helpShowing->t("helpVisible");g.awaitingNext->t("memory.nextHelp");else->t("memory.choose")}
            (0 until g.size).toList().chunked(if(g.pairs<=3)2 else 3).forEach{indices->
                val row=LinearLayout(this);root.addView(row)
                indices.forEach{i->button(if(g.visible(i)||helpShowing)glyphs[g.symbol(i)] else "?",row){
                    if(active()&&!helpShowing&&g.choose(i)){persist("ACTIVE");if(g.complete)complete() else render()}
                }.apply{minHeight=dp(84);textSize=38f;contentDescription=if(g.visible(i)||helpShowing)t("symbol.${g.symbol(i)}") else t("hiddenCard","count" to number(i+1));isEnabled=!g.visible(i)&&!g.awaitingNext&&!helpShowing}}
            }
            if(g.awaitingNext||helpShowing)icon("▶",t("next")){if(active()){g.next();helpShowing=false;persist("ACTIVE");render()}}
        }
        blocks?.let{g->
            message.text=t(if(settings.optBoolean("automaticFall")&&g.level>1)"blocks.autoHelp" else "blocks.manualHelp")
            boardView=object:View(this){private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
                override fun onDraw(canvas:Canvas){super.onDraw(canvas)
                    val cell=minOf(width.toFloat()/g.columns,height.toFloat()/g.rows);val offset=(width-cell*g.columns)/2
                    fun tile(col:Int,row:Int,color:Int,outline:Boolean=false){paint.color=color;paint.style=if(outline)Paint.Style.STROKE else Paint.Style.FILL;paint.strokeWidth=dp(2).toFloat()
                        canvas.drawRoundRect(offset+col*cell+2,row*cell+2,offset+(col+1)*cell-2,(row+1)*cell-2,4f,4f,paint)}
                    for(r in 0 until g.rows)for(c in 0 until g.columns)tile(c,r,if(g.cell(c,r)==0)0xffe6edf2.toInt() else colors[(g.cell(c,r)-1)%colors.size])
                    if(!g.finished){g.cells().forEach{(dx,dy)->tile(g.x+dx,g.landing()+dy,0xff293a48.toInt(),true)};g.cells().forEach{(dx,dy)->tile(g.x+dx,g.y+dy,colors[g.shape])}}
                }
            }.apply{contentDescription=t("blocks.board");importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES}
            root.addView(boardView,LinearLayout.LayoutParams(-1,dp(if(g.level<=2)300 else 390)))
            val row=LinearLayout(this);root.addView(row)
            button("←",row){if(active()){g.move(-1);persist("ACTIVE");boardView?.invalidate()}}.apply{contentDescription=t("left");textSize=44f;minHeight=dp(88)}
            button("↻",row){if(active()){g.rotate();persist("ACTIVE");boardView?.invalidate()}}.apply{contentDescription=t("rotate");textSize=44f;minHeight=dp(88)}
            button("→",row){if(active()){g.move(1);persist("ACTIVE");boardView?.invalidate()}}.apply{contentDescription=t("right");textSize=44f;minHeight=dp(88)}
            val lower=LinearLayout(this);root.addView(lower)
            icon("⬇",t("down"),lower){if(active()){g.down();persist("ACTIVE");if(g.finished)complete() else boardView?.invalidate()}}
            icon("⏬",t("drop"),lower){if(active()){g.drop();persist("ACTIVE");if(g.finished)complete() else boardView?.invalidate()}}
            scheduleFall()
        }
        target?.let{g->
            message.text=t("target.round","current" to number(g.stage+1),"total" to number(g.rounds))+"\n"+
                t(if(helpShowing)"helpVisible" else if(g.awaitingNext)"target.nextHelp" else "${g.kind}.choose")
            if(g.kind=="bubbles")root.addView(TextView(this).apply{RehabDesign.text(this);
                contentDescription=L10n.text("content.learning.word.${targetColors[g.target]}",L10n.ui(this@GamesActivity))
                setBackgroundColor(0xfff0f3f5.toInt());gravity=android.view.Gravity.CENTER;minHeight=dp(100)
                setPadding(dp(16),dp(8),dp(16),dp(8))
                setCompoundDrawables(null,targetSwatch(g.target,84),null,null)
            })
            (0 until g.size).toList().chunked(g.columns).forEach{indices->
                val row=LinearLayout(this);root.addView(row)
                indices.forEach{i->
                    val chosen=g.selected(i);val symbol=g.symbol(i)
                    val label=if(g.kind=="butterfly"){if(symbol==0)t("butterfly.target") else t("target.empty")}else L10n.text("content.learning.word.${targetColors[symbol]}",L10n.ui(this))
                    button(if(chosen)"✓" else if(g.kind=="butterfly"){if(symbol==0)"🦋" else "·"}else "",row){
                        if(active()&&!helpShowing&&g.choose(i)){persist("ACTIVE");if(g.complete)complete() else {render();if(!g.isTarget(i))cue("↻",t("target.another"))}}
                    }.apply{
                        textSize=if(g.kind=="butterfly")32f else 42f;minHeight=dp(72)
                        contentDescription=t("target.cell","count" to number(i+1),"label" to label)
                        if(g.kind=="bubbles"&&!chosen)setCompoundDrawables(null,targetSwatch(symbol),null,null)
                        if(helpShowing&&g.isTarget(i))setBackgroundColor(0xfff7dc82.toInt())
                        isEnabled=!chosen&&!g.awaitingNext&&!helpShowing
                    }
                }
            }
            if(g.awaitingNext||helpShowing)icon("▶",t("next")){if(active()){g.next();helpShowing=false;persist("ACTIVE");render()}}
        }
        sorting?.let{g->
            message.text=t("sorting.round","current" to number(g.stage+1),"total" to number(g.rounds))+"\n"+
                t(if(helpShowing)"helpVisible" else if(g.awaitingNext)"target.nextHelp" else "sorting.choose")
            root.addView(TextView(this).apply{RehabDesign.text(this);gravity=android.view.Gravity.CENTER
                contentDescription=t("sorting.card","label" to sortingLabel(g.card));setCompoundDrawables(null,SortingToken(g.card,dp(130)),null,null)
                setPadding(dp(8),dp(10),dp(8),dp(10))})
            g.baskets.indices.toList().chunked(2).forEach{indices->val row=LinearLayout(this);root.addView(row)
                indices.forEach{i->button("",row){
                    if(active()&&!helpShowing&&g.choose(i)){persist("ACTIVE");if(g.complete)complete()else{render();if(!g.solved)cue("↻",t("sorting.another"))}}
                }.apply{minHeight=dp(106);contentDescription=t("sorting.basket","label" to sortingLabel(g.baskets[i]))
                    setCompoundDrawables(null,SortingToken(g.baskets[i],dp(84)),null,null);isEnabled=!g.solved&&!helpShowing
                    if(helpShowing&&i==g.target)setBackgroundColor(0xfff7dc82.toInt())}}
            }
            if(g.awaitingNext||helpShowing)icon("▶",t("next")){if(active()){g.next();helpShowing=false;persist("ACTIVE");render()}}
        }
        garden?.let{g->
            if(g.size==1&&g.selection<0)g.select(0)
            val selected=g.selection
            message.text=if(selected<0)t("garden.chooseBed")else if(g.stage(selected)==3)t("garden.finishedBed")else
                t("garden.nextAction","action" to t("garden.action.${g.stage(selected)}"))
            (0 until g.size).toList().chunked(2).forEach{indices->val row=LinearLayout(this);root.addView(row)
                indices.forEach{i->button("",row){
                    if(active()&&!helpShowing&&g.select(i)){persist("ACTIVE");render()}
                }.apply{minHeight=dp(114);contentDescription=t("garden.bed","count" to number(i+1))+"\n"+t("garden.stage.${g.stage(i)}");isEnabled=!helpShowing
                    setCompoundDrawables(null,GardenPicture(g.stage(i),dp(96)),null,null)
                    if(i==selected)background=android.graphics.drawable.GradientDrawable().apply{setColor(0xffe4efe1.toInt());setStroke(dp(3),0xff315b35.toInt())}
                }}
            }
            val care=LinearLayout(this);root.addView(care)
            for(action in 0..2)icon(listOf("🌱","💧","💐")[action],t("garden.action.$action"),care,104){
                if(active()&&!helpShowing){val before=g.steps;if(g.care(action)){persist("ACTIVE");if(g.complete)complete()else{render();if(g.steps==before)cue("↻",t("garden.other"))}}}
            }.apply{isEnabled=selected>=0&&g.stage(selected)<3&&!helpShowing
                if(helpShowing&&selected>=0&&g.stage(selected)==action)setBackgroundColor(0xfff7dc82.toInt())}
            if(helpShowing)icon("▶",t("next")){helpShowing=false;persist("ACTIVE");render()}
        }
        coffee?.let{g->
            message.text=t(if(helpShowing)"coffee.help" else if(g.step==3)"coffee.reviewHelp" else "coffee.question.${g.step}")
            if(g.step<3){
                val rows=(0 until g.options).chunked(2).flatMap{pair->val row=LinearLayout(this);root.addView(row);pair.map{it to row}}
                for((option,row) in rows)button("",row){
                    if(active()&&!helpShowing&&g.choose(option)){persist("ACTIVE");render()}
                }.apply{minHeight=dp(150);contentDescription=t("coffee.option.${g.step}.$option");setCompoundDrawables(null,CoffeePicture(g.step,option,dp(120)),null,null)
                    isEnabled=!helpShowing
                    if(g.choice(g.step)==option)background=android.graphics.drawable.GradientDrawable().apply{setColor(0xffe3edf4.toInt());setStroke(dp(3),0xff315b76.toInt())}}
                icon("▶",t("next")){if(active()&&!helpShowing&&g.next()){persist("ACTIVE");render()}}.isEnabled=g.choice(g.step)>=0&&!helpShowing
            }else{
                coffeePlan(g)
                icon("✅",t("coffee.confirm")){if(active()&&!helpShowing&&g.confirm())complete()}.isEnabled=!helpShowing
            }
            if(g.step>0)icon("◀",t("coffee.back")){if(active()&&!helpShowing&&g.back()){persist("ACTIVE");render()}}.isEnabled=!helpShowing
            if(helpShowing)icon("▶",t("next")){helpShowing=false;persist("ACTIVE");render()}
        }
        memories?.let{g->
            val photo=puzzlePhoto?:return
            // Personal photo questions are done together with a caregiver who reads them.
            cue(if(helpShowing)"💡" else listOf("💭","🤔","💗")[g.step],t(if(helpShowing)"memories.help" else "memories.question.${g.step}"))
            root.addView(ImageView(this).apply{setImageBitmap(photo.image);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription=t("memories.reference")},LinearLayout.LayoutParams(-1,dp(260)))
            for(option in 0 until g.options(g.step))button(t("memories.answer.${g.step}.$option")){
                if(active()&&!helpShowing&&g.choose(option)){persist("ACTIVE");render()}
            }.apply{
                val symbols=listOf(listOf("🗣️","👀","⏭"),listOf("👍","👎","🤷","⏭"),listOf("🙂","🙁","🤷","⏭"))
                com.rehab2.ui.pictureCaption(this,symbols[g.step][option],text.toString(),38)
                isEnabled=!helpShowing&&!g.awaitingNext
                if(g.answer(g.step)==option)background=android.graphics.drawable.GradientDrawable().apply{setColor(0xffe3edf4.toInt());setStroke(dp(3),0xff315b76.toInt())}}
            if(g.awaitingNext||helpShowing)icon("▶",t("next")){if(active()){
                if(helpShowing)helpShowing=false else g.next()
                persist("ACTIVE");if(g.complete)complete()else render()
            }}
        }
        puzzle?.let{g->
            val photo=puzzlePhoto?:return
            message.text=t(if(helpShowing)"helpVisible" else if(g.selection<0)"puzzle.choosePiece" else "puzzle.chooseSlot")
            root.addView(ImageView(this).apply{setImageBitmap(photo.image);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription=t("puzzle.reference")},LinearLayout.LayoutParams(-1,dp(140)))
            root.addView(View(this),LinearLayout.LayoutParams(-1,dp(14)))
            (0 until g.size).toList().chunked(g.columns).forEach{indices->val row=LinearLayout(this);root.addView(row)
                indices.forEach{i->button(if(g.placed(i)||helpShowing)"" else number(i+1),row){
                    if(active()&&!helpShowing&&g.place(i)){persist("ACTIVE");if(g.complete)complete() else {render();if(!g.placed(i))cue("↻",t("puzzle.another"))}}
                }.apply{minHeight=dp(90);contentDescription=t("puzzle.slot","count" to number(i+1));isEnabled=!g.placed(i)&&g.selection>=0&&!helpShowing
                    if(g.placed(i)||helpShowing)RehabDesign.pictureAction(this,PuzzleTile(photo.image,g,i))} }
            }
            root.addView(View(this),LinearLayout.LayoutParams(-1,dp(14)))
            g.order.filter{!g.placed(it)}.chunked(g.columns).forEach{indices->val row=LinearLayout(this);root.addView(row)
                indices.forEach{i->button("",row){if(active()&&!helpShowing&&g.select(i)){persist("ACTIVE");render()}}.apply{
                    minHeight=dp(90);contentDescription=t("puzzle.piece","count" to number(i+1));isEnabled=!helpShowing
                    RehabDesign.pictureAction(this,PuzzleTile(photo.image,g,i))
                    if(g.selection==i)background=android.graphics.drawable.GradientDrawable().apply{setColor(0xffddeaf4.toInt());setStroke(dp(3),0xff234e75.toInt())}
                }}
            }
            if(helpShowing)icon("▶",t("next")){helpShowing=false;persist("ACTIVE");render()}
        }
        val controls=LinearLayout(this);root.addView(controls)
        if(blocks==null)icon("💡",t("help"),controls){if(active()){record.put("help",record.getInt("help")+1);helpShowing=memory!=null||target!=null||puzzle!=null||sorting!=null||garden!=null||coffee!=null||memories!=null;persist("ACTIVE");if(helpShowing)render()}}
        icon("⏸",t("pause"),controls){pause()}
        icon("🎲",t("stop"),controls){stop();loadHome()}
        beginUsage()
    }
    private fun scheduleFall(){handler.removeCallbacks(fall);if(active()&&blocks?.level?.let{it>1}==true&&settings.optBoolean("automaticFall"))handler.postDelayed(fall,settings.getInt("fallIntervalMs").toLong())}
    private fun targetSwatch(index:Int,size:Int=40)=android.graphics.drawable.GradientDrawable().apply{
        shape=android.graphics.drawable.GradientDrawable.OVAL;setColor(targetPaints[index]);setStroke(dp(2),0xff202020.toInt());setBounds(0,0,dp(size),dp(size))
    }
    private fun account(){saveUsage(false);handler.removeCallbacks(fall);if(activeAt>0){duration+=(SystemClock.elapsedRealtime()-activeAt).coerceAtLeast(0);activeAt=0}}
    private fun pause(){val s=session?:return
        if(s.state()==ActivitySession.State.ACTIVE){account();s.incomingCall();record.put("pauses",record.getInt("pauses")+1);persist("PAUSED")}
        if(foreground&&s.state()==ActivitySession.State.PAUSED)pausedPage()
    }
    private fun pausedPage(){page(t("pause"));message.text=t("pausedHelp")
        icon("▶",t("resume"),root,220){
            val kind=record.getString("exercise");val id=puzzle?.photo?:memories?.photo;val hash=puzzle?.fingerprint?:memories?.fingerprint
            if(id==null)resumeReady()else work({runCatching{readPhoto(kind,id,hash)}.getOrNull()}){photo->
                if(photo==null)note(t("$kind.missing"))else {puzzlePhoto=photo;resumeReady()}
            }
        }
        icon("🎲",t("stop"),root,130){stop();loadHome()}
    }
    private fun resumeReady(){if(current()&&foreground&&CallNetwork.active==null&&session?.resumeByPatient(owner)==true){activeAt=SystemClock.elapsedRealtime();persist("ACTIVE");if(memory?.complete==true||blocks?.finished==true||target?.complete==true||puzzle?.complete==true||sorting?.complete==true||garden?.complete==true||coffee?.complete==true||memories?.complete==true)complete() else render()}}
    private fun persist(outcome:String){val s=session?:return
        ChoiceOrigin.finishEvidence(record,owner,actorTicket)
        record.put("sequence",record.optLong("sequence")+1)
        val value=JSONObject(record.toString()).put("outcome",outcome).put("generation",s.generation()).put("game",memory?.snapshot()?:blocks?.snapshot()?:target?.snapshot()?:sorting?.snapshot()?:garden?.snapshot()?:coffee?.snapshot()?:memories?.snapshot()?:puzzle!!.snapshot())
            .put("updatedAt",System.currentTimeMillis()).put("helpShowing",helpShowing).put("durationMs",duration+if(activeAt>0)(SystemClock.elapsedRealtime()-activeAt).coerceAtLeast(0)else 0)
        GameRecord.validate(owner,s.activity(),value)
        worker.execute{val ok=runCatching{repo.writeGameResult(owner,s.activity(),value)}.getOrDefault(false)
            if(!ok)runOnUiThread{if(current())note(t("storageError"))}}
    }
    private fun complete(){account();session?.complete();persist("COMPLETED");page(t("complete"))
        // Counts stay in the saved record and caregiver reports. The patient sees no score.
        cue("🎉",t("complete"));message.textSize=96f
        garden?.let{root.addView(ImageView(this).apply{setImageDrawable(GardenPicture(3,dp(180)));contentDescription=t("garden.stage.3")},LinearLayout.LayoutParams(-1,dp(180)))}
        coffee?.let{coffeePlan(it)}
        if(puzzle!=null)puzzlePhoto?.let{photo->root.addView(ImageView(this).apply{setImageBitmap(photo.image);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription=t("puzzle.reference")},LinearLayout.LayoutParams(-1,dp(240)))}
        val kind=record.getString("exercise")
        val row=LinearLayout(this);root.addView(row)
        icon("🔁",t("start"),row,150){choose(kind)}
        icon("🎲",t("home"),row,150){loadHome()}
    }
    private fun coffeePlan(game:CoffeeGame){val row=LinearLayout(this);root.addView(row)
        for(category in 0..2)row.addView(ImageView(this).apply{setImageDrawable(CoffeePicture(category,game.choice(category),dp(110)))
            scaleType=ImageView.ScaleType.CENTER;contentDescription=t("coffee.option.$category.${game.choice(category)}")
        },LinearLayout.LayoutParams(0,dp(140),1f))
    }
    private fun stop(){account();session?.let{if(it.state() in listOf(ActivitySession.State.ACTIVE,ActivitySession.State.PAUSED)){it.stop();persist("STOPPED")}}}
    private fun exit(){if(::repo.isInitialized)pause();finish()}
    override fun onBackPressed(){if(solo!=null)leaveSolo() else exit()}
    override fun onResume(){super.onResume();foreground=true
        if(::owner.isInitialized&&!current()){finish();return}
        if(::repo.isInitialized){if(session?.state()==ActivitySession.State.PAUSED)pausedPage();if(CallNetwork.enabled(this))lobby=CallLobby(this){pause()}}
    }
    override fun onPause(){foreground=false;if(solo!=null)leaveSolo();if(::repo.isInitialized)pause();lobby?.close();lobby=null;super.onPause()}
    override fun onDestroy(){solo?.close();handler.removeCallbacksAndMessages(null);if(::repo.isInitialized){pause();closed=true;worker.execute{repo.close()}}else closed=true
        worker.shutdown();super.onDestroy()}
    private fun sortingLabel(token:SortingGame.Token)=L10n.text("content.learning.word.${targetColors[token.color]}",L10n.ui(this))+" · "+t("sorting.shape.${token.shape}")
    private class BlocksPicture:android.graphics.drawable.Drawable(){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun draw(canvas:Canvas){
            val cell=minOf(bounds.width()/4f,bounds.height()/3f);val x=bounds.exactCenterX()-cell*2;val y=bounds.exactCenterY()-cell*1.5f
            for((column,row,color) in listOf(Triple(1,0,3),Triple(0,1,0),Triple(1,1,3),Triple(2,1,3),Triple(0,2,0),Triple(1,2,0),Triple(2,2,1),Triple(3,2,1),Triple(3,1,1))){
                paint.color=colors[color]
                canvas.drawRoundRect(x+column*cell+2,y+row*cell+2,x+(column+1)*cell-2,y+(row+1)*cell-2,cell*.12f,cell*.12f,paint)
            }
        }
        override fun setAlpha(alpha:Int){paint.alpha=alpha}
        override fun setColorFilter(filter:android.graphics.ColorFilter?){paint.colorFilter=filter}
        @Deprecated("Drawable opacity") override fun getOpacity()=android.graphics.PixelFormat.TRANSLUCENT
    }
    private class SortingToken(private val token:SortingGame.Token,size:Int):android.graphics.drawable.Drawable(){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        init{setBounds(0,0,size,size)}
        override fun draw(canvas:Canvas){
            val r=android.graphics.RectF(bounds);r.inset(r.width()*.12f,r.height()*.12f)
            fun shape(){when(token.shape){
                0->canvas.drawOval(r,paint)
                1->canvas.drawRect(r,paint)
                else->{val path=android.graphics.Path();path.moveTo(r.centerX(),r.top);path.lineTo(r.right,r.bottom);path.lineTo(r.left,r.bottom);path.close();canvas.drawPath(path,paint)}
            }}
            paint.style=Paint.Style.FILL;paint.color=targetPaints[token.color];shape()
            paint.style=Paint.Style.STROKE;paint.color=0xff252525.toInt();paint.strokeWidth=(bounds.width()*.035f).coerceAtLeast(1f);shape()
        }
        override fun setAlpha(alpha:Int){paint.alpha=alpha}
        override fun setColorFilter(filter:android.graphics.ColorFilter?){paint.colorFilter=filter}
        @Deprecated("Drawable opacity") override fun getOpacity()=android.graphics.PixelFormat.TRANSLUCENT
    }
    private class PuzzleTile(private val image:android.graphics.Bitmap,game:PhotoPuzzle,index:Int):android.graphics.drawable.Drawable(){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val source=android.graphics.Rect(index%game.columns*image.width/game.columns,index/game.columns*image.height/game.rows,
            (index%game.columns+1)*image.width/game.columns,(index/game.columns+1)*image.height/game.rows)
        override fun draw(canvas:Canvas){val scale=minOf(bounds.width().toFloat()/source.width(),bounds.height().toFloat()/source.height())
            val width=source.width()*scale;val height=source.height()*scale;val x=bounds.exactCenterX()-width/2;val y=bounds.exactCenterY()-height/2
            canvas.drawBitmap(image,source,android.graphics.RectF(x,y,x+width,y+height),paint)}
        override fun setAlpha(alpha:Int){paint.alpha=alpha}
        override fun setColorFilter(filter:android.graphics.ColorFilter?){paint.colorFilter=filter}
        @Deprecated("Drawable opacity") override fun getOpacity()=android.graphics.PixelFormat.TRANSLUCENT
    }
    companion object {
        private val pictures=mapOf("cards" to "🃏","memory" to "⭐ ⭐","butterfly" to "🦋","bubbles" to "🎈","sorting" to "🔴 🔵","garden" to "🌷","coffee" to "☕","puzzle" to "🧩","memories" to "📷","blocks" to "▦")
        private val glyphs=listOf("●","■","▲","◆","✚","★")
        private val colors=listOf(0xff2671a5.toInt(),0xffb76b26.toInt(),0xff38805d.toInt(),0xff8a55a0.toInt(),0xffb04152.toInt(),0xff52718b.toInt())
        private val targetColors=listOf("red","blue","green","yellow","white","black")
        private val targetPaints=listOf(0xffc72d42.toInt(),0xff2166ab.toInt(),0xff24734c.toInt(),0xffffda43.toInt(),0xffffffff.toInt(),0xff202020.toInt())
    }
}
