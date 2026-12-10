package com.rehab2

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

/** Patient-controlled local recognition tasks; opening the module never starts speech or an exercise. */
class LearningActivity:AppCompatActivity() {
    private lateinit var owner:String;private lateinit var repo:LearningRepository;private lateinit var speech:LearningSpeech
    private lateinit var root:LinearLayout;private lateinit var message:TextView
    private var settings=JSONObject();private var personal=emptyList<LearningCatalog.Item>();private var session:ActivitySession?=null
    private var record=JSONObject();private var category="objects";private var mode="word_image";private var level=2
    private var items=emptyList<LearningCatalog.Item>();private var target:LearningCatalog.Item?=null;private var choices=emptyList<LearningCatalog.Item>()
    private var round=0;private var helped=false;private var answered=false;private var wordPlayed=false;private var shown=0L;private var activeAt=0L
    private var duration=0L;private var responseElapsed=0L;private var closed=false;private var foreground=false;private var screen=0L;private var pendingPlan=emptyList<String>()
    private var lobby:CallLobby?=null;private var busy=false;private var programSpent=0L
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private fun uk()=com.rehab2.aac.AacLanguageResolver.displayLanguage(this)=="uk"
    private fun wordLanguage()=session?.language()?:settings.getString("wordLanguage")
    private fun instruction(sl:String,uk:String)=if((if(session!=null)record.optString("instructionLanguage") else settings.optString("instructionLanguage"))=="uk")uk else sl
    private fun t(sl:String,uk:String)=if(uk())uk else sl
    private fun current()=::owner.isInitialized&&owner==AacPatientImages.store(this).currentPatientId()&&!closed
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    override fun onCreate(saved:Bundle?) {super.onCreate(saved)
        if(android.os.Build.VERSION.SDK_INT<26||CallNetwork.peer(this)||CallNetwork.active!=null){finish();return}
        owner=AacPatientImages.store(this).currentPatientId();repo=LearningRepository(this)
        speech=LearningSpeech(this,owner){if(current())message.text=t("Govor ni na voljo brez povezave. Izberite pisno nalogo ali naj skrbnik doda posnetek.","Мовлення недоступне офлайн. Оберіть письмове завдання або додайте запис у налаштуваннях.")}
        page("UČENJE / НАВЧАННЯ");work({repo.recover(owner);Pair(repo.settings(owner),repo.photos(owner))}){(s,p)->
            settings=s;personal=p.map{LearningCatalog.Item(it.id,it.value.getString("sl"),it.value.getString("uk"),file=it.value.getString("file"),reference=it.value.getString("reference"))}
            if(!s.optBoolean("enabled",true))finish() else home()
        }
    }
    private fun page(title:String){screen++;root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(12))}
        setContentView(ScrollView(this).apply{addView(root)})
        // Full-width exit remains reachable with either hand, independent of right/left answer placement.
        button(t("◀ NAZAJ — KOMUNIKATOR","◀ НАЗАД — КОМУНІКАТОР")){finishActivity()}
        root.addView(TextView(this).apply{text=title;textSize=26f})
        message=TextView(this).apply{textSize=20f;setPadding(0,dp(8),0,dp(8))};root.addView(message)
    }
    private fun button(label:String,action:()->Unit):Button=Button(this).apply{text=label;textSize=21f;minHeight=dp(64);isAllCaps=false;setOnClickListener{if(current()&&!busy)action()};root.addView(this,LinearLayout.LayoutParams(-1,-2))}
    private fun <T> work(run:()->T,done:(T)->Unit){if(closed)return;busy=true;val token=screen
        worker.execute{val result=runCatching(run);runOnUiThread{busy=false;if(current()&&token==screen)result.fold(done){message.text=t("Shranjevanje ni uspelo. Poskusite znova; komunikator ostaja na voljo.","Не вдалося зберегти. Спробуйте ще раз; комунікатор доступний.")}}}
    }
    private fun home(){session=null;speech.stop();page(t("UČENJE","НАВЧАННЯ"));message.text=t("Izberite. Lahko tudi počivate ali končate.","Оберіть. Можна відпочити або завершити.")
        work({repo.results(owner).lastOrNull{it.value.optString("outcome")=="PAUSED"}}){saved->if(saved!=null)button(t("NADALJUJ PREKINJENO UČENJE","ПРОДОВЖИТИ ПРИЗУПИНЕНЕ НАВЧАННЯ")){restorePaused(saved.id,saved.value)}}
        val interval=settings.optInt("suggestionMinutes")*60000L
        if(interval>0)work({val old=repo.db.list(owner,"state").firstOrNull{it.id=="learning_suggestion"}?.value?:JSONObject();val now=System.currentTimeMillis()
            val offer=LearningPolicy.canSuggest(now,old.optLong("last"),old.optLong("deferredUntil"),interval)
            if(offer)repo.write(owner,"state","learning_suggestion",old.put("last",now));offer}){if(it)message.text=t("Bi izbrali kratko učenje, glasbo ali počitek? Lahko izberete tudi NE ZDAJ.","Бажаєте трохи повчитися, послухати музику чи відпочити? Можна обрати НЕ ЗАРАЗ.")}
        button(t("DNEVNI PROGRAM","ПРОГРАМА НА ДЕНЬ")){work({repo.plan(owner)}){p->
            val date=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT).format(java.util.Date())
            if(p==null||!p.optBoolean("approved")||p.optString("date")!=date){message.text=t("Za danes ni potrjenega programa. Nalogo lahko izberete sami.","На сьогодні немає підтвердженої програми. Можна обрати завдання самостійно.")}else {
                pendingPlan=(0 until p.getJSONArray("items").length()).map{p.getJSONArray("items").getString(it)}
                programChoice()
            }
        }}
        val allowed=settings.optJSONArray("allowed")?:JSONArray(LearningCatalog.categories)
        LearningCatalog.categories.filter{id->(0 until allowed.length()).any{allowed.optString(it)==id}}.forEach{id->
            if(id!="personal"||personal.size>=2)button(LearningCatalog.category(id,uk())){category=id;chooseMode()}
        }
        button(t("♫ GLASBA","♫ МУЗИКА")){startActivity(Intent(this,LocalMusicActivity::class.java))}
        button(t("POČITEK / NE ZDAJ","ВІДПОЧИНОК / НЕ ЗАРАЗ")){defer();finishActivity()}
    }
    private fun defer(){val data=JSONObject().put("last",System.currentTimeMillis()).put("deferredUntil",System.currentTimeMillis()+4*60*60*1000L)
        worker.execute{runCatching{repo.write(owner,"state","learning_suggestion",data)}}}
    private fun programChoice(){page(t("DNEVNI PROGRAM","ПРОГРАМА НА ДЕНЬ"));message.text=pendingPlan.joinToString(" → "){LearningCatalog.category(it,uk())}
        button(t("SPREJMEM","ПОГОДЖУЮСЯ")){programSpent=0;nextProgram()};button(t("NE ZDAJ","НЕ ЗАРАЗ")){pendingPlan=emptyList();defer();home()}}
    private fun nextProgram(){if(pendingPlan.isEmpty()){home();return};category=pendingPlan.first();pendingPlan=pendingPlan.drop(1);chooseMode()}
    private fun chooseMode(){page(LearningCatalog.category(category,uk()));(if(category=="sequence")listOf("sequence_next") else LearningCatalog.modes).filter{it!="object_photo"||category=="personal"}.forEach{id->
        button(LearningCatalog.mode(id,uk())){mode=id;propose()}
    }}
    private fun propose(){val kind="${category}_$mode";val lang=settings.getString("wordLanguage")
        work({repo.proposal(owner,kind,lang,settings)}){proposal->
            duration=0;activeAt=0;responseElapsed=0;round=0;target=null;choices=emptyList();items=emptyList();helped=false;answered=false;wordPlayed=false
            level=proposal.level;session=ActivitySession(owner,UUID.randomUUID().toString(),lang).also{it.waitForChoice(owner,it.generation())}
            record=JSONObject().put("module","learning").put("exercise",kind).put("language",lang).put("instructionLanguage",settings.getString("instructionLanguage"))
                .put("level",level).put("at",System.currentTimeMillis()).put("outcome","ACTIVE").put("correct",0).put("incorrect",0).put("help",0).put("repeats",0).put("pauses",0)
                .put("responses",JSONArray()).put("transitions",JSONArray()).put("reason",proposal.reason).put("presentation",mode).put("recognition",true)
            transition();page(LearningCatalog.mode(mode,uk()));message.text="${t("Možnosti","Варіанти")}: $level\n"+LearningSettingsActivity.reason(proposal.reason,uk())
            button(t("ZAČNI","ПОЧАТИ")){val s=session?:return@button
                if(s.accept(owner,s.generation())){transition();s.start(owner,s.generation());transition();duration=0;activeAt=SystemClock.elapsedRealtime();round=0
                    work({repo.acceptLevel(owner,kind,lang,proposal)}){nextQuestion()}}
            }
            button(t("NE ZDAJ","НЕ ЗАРАЗ")){session?.decline();transition();persist("DECLINED");defer();home()}
        }
    }
    private fun transition(){val s=session?:return;record.optJSONArray("transitions")?.put(JSONObject().put("state",s.state().name).put("generation",s.generation()).put("at",System.currentTimeMillis()))}
    private fun restorePaused(id:String,value:JSONObject){runCatching {
        category=value.getString("category");mode=value.getString("mode");level=value.getInt("level");check(level<=settings.getInt("maximum"))
        val language=value.getString("language")
        items=LearningCatalog.items(category,language,personal);target=items.first{it.id==value.getString("target")}
        val ids=value.getJSONArray("choices");choices=(0 until ids.length()).map{i->items.first{it.id==ids.getString(i)}}
        check(value.optString("contentStamp")==contentStamp())
        round=value.getInt("round");helped=value.optBoolean("helped");answered=value.optBoolean("answered");wordPlayed=value.optBoolean("wordPlayed");duration=value.getLong("durationMs");responseElapsed=value.optLong("responseElapsed");activeAt=0
        record=JSONObject(value.toString());session=ActivitySession.restorePaused(owner,id,language,value.getLong("generation"));transition();pausedPage()
    }.onFailure{message.text=t("Ta naloga se je spremenila. Izberite novo; prejšnji rezultati so ohranjeni.","Завдання змінилося. Оберіть нове; попередні результати збережено.")}}
    private fun nextQuestion(){val s=session?:return;if(s.state()!=ActivitySession.State.ACTIVE)return
        if(round>=settings.getInt("rounds")){complete();return}
        items=LearningCatalog.items(category,wordLanguage(),personal)
        if(mode=="object_photo")items=items.distinctBy{it.reference}
        if(items.size<2){message.text=t("Potrebni sta vsaj dve različni vsebini. Doda ju skrbnik.","Потрібні принаймні два різні матеріали. Їх додає опікун.");stopSession();return}
        level=level.coerceAtMost(items.size);record.put("level",level)
        target=items[(round+if(mode=="sequence_next")1 else 0)%items.size];choices=(listOf(target!!)+items.filter{it.id!=target!!.id}.shuffled().take(level-1)).shuffled()
        helped=false;answered=false;wordPlayed=false;responseElapsed=0;shown=SystemClock.elapsedRealtime();renderQuestion();persist("ACTIVE")
    }
    private fun image(item:LearningCatalog.Item,parent:LinearLayout){
        if(item.asset.isBlank()&&item.file.isBlank()){parent.addView(TextView(this).apply{text=item.glyph.ifBlank{item.word(wordLanguage())};textSize=40f;gravity=android.view.Gravity.CENTER},LinearLayout.LayoutParams(-1,dp(96)));return}
        val image=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER;importantForAccessibility=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO};parent.addView(image,LinearLayout.LayoutParams(-1,dp(120)))
        val token=screen;worker.execute{val bitmap=runCatching {
            val options=BitmapFactory.Options().apply{inSampleSize=2}
            if(item.file.isNotBlank())repo.file(owner,item.file)?.let{BitmapFactory.decodeFile(it.path,options)} else assets.open("NovaRehab/icons/system/${item.asset}").use{BitmapFactory.decodeStream(it,null,options)}
        }.getOrNull();runOnUiThread{if(current()&&screen==token)image.setImageBitmap(bitmap) else bitmap?.recycle()}}
    }
    private fun renderQuestion(){val s=session?:return;val item=target?:return;val token=s.generation();val index=round
        page("${LearningCatalog.category(category,uk())} • ${round+1}/${settings.getInt("rounds")}")
        message.text=instruction("Izberite ustrezno možnost. Ni časovne omejitve.","Оберіть відповідний варіант. Обмеження часу немає.")
        if(mode=="sequence_next"){
            val previous=items[round%items.size];image(previous,root)
            message.text=instruction("Kaj sledi za: ","Що настає після: ")+previous.word(wordLanguage())+"?"
        }else if(mode in listOf("same_image","image_word","object_photo"))image(if(mode=="object_photo")LearningCatalog.objects.first{it.id==item.reference} else item,root)
        else if(mode!="spoken_image")root.addView(TextView(this).apply{text=item.word(wordLanguage());textSize=38f;gravity=android.view.Gravity.CENTER})
        button(t("🔊 POSLUŠAJ / PONOVI BESEDO","🔊 СЛУХАТИ / ПОВТОРИТИ СЛОВО")){if(s.resultAllowed(owner,token)){if(wordPlayed)record.put("repeats",record.getInt("repeats")+1);if(mode!="spoken_image"){helped=true;record.put("help",record.getInt("help")+1)};wordPlayed=true;speak(item)}}
        val grid=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(grid)
        val left=com.rehab2.patient.PatientProfileStore.load(this).controlHand=="left"
        choices.chunked(2).forEach {rowItems->val row=LinearLayout(this);grid.addView(row)
            (if(left)rowItems else rowItems.reversed()).forEach{option->val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(6),dp(6),dp(6),dp(6));setBackgroundColor(0xffe6eef4.toInt());minimumHeight=dp(140);isClickable=true;isFocusable=true}
                row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(4),dp(4),dp(4),dp(4))})
                if(mode=="image_word")card.addView(TextView(this).apply{text=option.word(wordLanguage());textSize=28f;gravity=android.view.Gravity.CENTER;minHeight=dp(120)})else image(option,card)
                card.contentDescription=option.word(wordLanguage())
                card.setOnClickListener{if(!current()||!foreground||busy||answered||round!=index||!s.resultAllowed(owner,token)||SystemClock.elapsedRealtime()-shown<settings.getInt("responseDelayMs"))return@setOnClickListener
                    speech.stop();answered=true;val correct=option.id==item.id;val key=if(correct)"correct" else "incorrect";record.put(key,record.getInt(key)+1)
                    record.getJSONArray("responses").put(JSONObject().put("correct",correct).put("help",helped).put("ms",responseElapsed+SystemClock.elapsedRealtime()-shown).put("item",item.id))
                    message.text=if(correct)t("Ustreza. Nadaljujete lahko, ko želite.","Правильно. Продовжуйте, коли будете готові.")else t("Ta možnost ne ustreza. Lahko poskusite znova ali nadaljujete.","Цей варіант не підходить. Можна спробувати ще раз або продовжити.")
                    persist("ACTIVE");if(!correct)button(t("POSKUSI ZNOVA","СПРОБУВАТИ ЩЕ")){record.put("repeats",record.getInt("repeats")+1);answered=false;responseElapsed=0;shown=SystemClock.elapsedRealtime();renderQuestion()}
                    button(t("NAPREJ","ДАЛІ")){if(round==index&&s.resultAllowed(owner,token)){round++;nextQuestion()}}
                }
            }
        }
        button(t("POMOČ","ДОПОМОГА")){if(!answered&&s.resultAllowed(owner,token)){helped=true;record.put("help",record.getInt("help")+1);message.text=t("Poiščite:","Знайдіть:")+" "+item.word(wordLanguage());image(item,root)}}
        button(t("🔊 PONOVI NAVODILO","🔊 ПОВТОРИТИ ІНСТРУКЦІЮ")){if(s.resultAllowed(owner,token)){
            record.put("repeats",record.getInt("repeats")+1)
            val language=record.getString("instructionLanguage")
            speech.play(if(language=="uk")"Оберіть відповідний варіант. Обмеження часу немає." else "Izberite ustrezno možnost. Ni časovne omejitve.",language,settings.optString("voice"))
        }}
        if(answered)button(t("NAPREJ","ДАЛІ")){if(round==index&&s.resultAllowed(owner,token)){round++;nextQuestion()}}
        button(t("PREMOR","ПАУЗА")){pauseSession()};button(t("KONČAJ","ЗАВЕРШИТИ")){stopSession();home()}
    }
    private fun speak(item:LearningCatalog.Item){val token=session?.generation();val s=session?:return;val lang=wordLanguage()
        work({repo.recording(owner,item.id,lang)?.let{repo.file(owner,it.optString("file"))}}){file->if(foreground&&s.resultAllowed(owner,token?:-1))speech.play(item.word(lang),lang,settings.optString("voice"),if(settings.optString("source")=="synth")null else file,settings.optString("source")!="synth")}
    }
    private fun accountTime(){if(activeAt>0){duration+=SystemClock.elapsedRealtime()-activeAt;activeAt=0}}
    private fun contentStamp()=java.security.MessageDigest.getInstance("SHA-256").digest(choices.joinToString("\u001f"){"${it.id}\u001e${it.sl}\u001e${it.uk}\u001e${it.file}"}.toByteArray()).joinToString(""){"%02x".format(it)}
    private fun pauseSession(){val s=session?:return;if(s.state()==ActivitySession.State.ACTIVE){accountTime();if(!answered&&shown>0)responseElapsed+=SystemClock.elapsedRealtime()-shown;shown=0;s.incomingCall();transition();record.put("pauses",record.getInt("pauses")+1);speech.stop();persist("PAUSED")};if(foreground&&s.state()==ActivitySession.State.PAUSED)pausedPage()}
    private fun pausedPage(){page(t("PREMOR","ПАУЗА"));message.text=t("Nadaljevanje izberete sami.","Ви самі обираєте, коли продовжити.")
        button(t("NADALJUJ","ПРОДОВЖИТИ")){if(CallNetwork.active==null&&session?.resumeByPatient(owner)==true){transition();activeAt=SystemClock.elapsedRealtime();shown=activeAt;renderQuestion()}}
        button(t("KONČAJ","ЗАВЕРШИТИ")){stopSession();home()}}
    private fun persist(outcome:String){val s=session?:return;record.put("sequence",record.optLong("sequence")+1);val value=JSONObject(record.toString()).put("outcome",outcome).put("durationMs",duration+if(activeAt>0)SystemClock.elapsedRealtime()-activeAt else 0)
        value.put("category",category).put("mode",mode).put("round",round).put("target",target?.id.orEmpty()).put("choices",JSONArray(choices.map{it.id}))
            .put("generation",s.generation()).put("helped",helped).put("answered",answered).put("wordPlayed",wordPlayed).put("responseElapsed",responseElapsed).put("contentStamp",contentStamp())
        val responses=value.getJSONArray("responses");val correct=value.getInt("correct");val incorrect=value.getInt("incorrect")
        // Shared result contract guards all persisted summaries; refusal is never an incorrect answer.
        ExerciseResult(s.activity(),owner,s.activity(),value.getString("exercise"),s.language(),level,System.currentTimeMillis(),null,value.getLong("durationMs"),correct+incorrect,correct,incorrect,
            (0 until responses.length()).count{!responses.getJSONObject(it).getBoolean("help")},(0 until responses.length()).count{responses.getJSONObject(it).getBoolean("help")},
            (0 until responses.length()).map{responses.getJSONObject(it).getLong("ms")},value.getInt("pauses"),outcome=="STOPPED",ExerciseResult.Outcome.valueOf(outcome),settings.getString("instructionLanguage"),mode,value.getInt("repeats"),if(helped)"image" else "none")
        worker.execute{val result=runCatching{check(repo.writeResult(owner,s.activity(),value))};if(result.isFailure)runOnUiThread{if(current())message.text=t("Rezultat ni shranjen; ne šteje v napredek.","Результат не збережено; його не враховано.")}}
    }
    private fun complete(){accountTime();session?.complete();transition();persist("COMPLETED");programSpent+=duration;if(programSpent>=settings.getInt("minutes")*60000L)pendingPlan=emptyList();speech.stop();page(t("ZAKLJUČENO","ЗАВЕРШЕНО"));message.text=t("Hvala za sodelovanje. Izberite naslednji korak.","Дякуємо за участь. Оберіть наступний крок.")
        if(pendingPlan.isNotEmpty())button(t("NASLEDNJA AKTIVNOST","НАСТУПНА АКТИВНІСТЬ")){nextProgram()}
        button(t("IZBERI DRUGO NALOGO","ОБРАТИ ІНШЕ ЗАВДАННЯ")){home()}}
    private fun stopSession(){accountTime();session?.let{if(it.state() !in listOf(ActivitySession.State.COMPLETE,ActivitySession.State.DECLINED,ActivitySession.State.STOPPED)){it.stop();transition();persist("STOPPED")}};speech.stop()}
    private fun finishActivity(){stopSession();finish()}
    override fun onBackPressed(){finishActivity()}
    override fun onResume(){super.onResume();foreground=true;if(::owner.isInitialized&&!current()){finish();return};if(::repo.isInitialized){if(session?.state()==ActivitySession.State.PAUSED)pausedPage();if(CallNetwork.enabled(this))lobby=CallLobby(this){pauseSession()}}}
    override fun onPause(){foreground=false;if(::speech.isInitialized)pauseSession();lobby?.close();lobby=null;super.onPause()}
    override fun onDestroy(){if(::speech.isInitialized){if(session?.state()!=ActivitySession.State.PAUSED)stopSession();speech.close()};closed=true;worker.execute{if(::repo.isInitialized)repo.close()};worker.shutdown();super.onDestroy()}
}
