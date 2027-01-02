package com.rehab2

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.rehab2.rehabilitation.*
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

/** Entry only through an already PIN-verified clinical workspace; no remotely inferred role. */
class LearningSettingsActivity:com.rehab2.settings.LocalizedActivity() {
    companion object {
        private var grant:Pair<String,Long>?=null
        @Synchronized fun openAfterPin(c:Context,owner:String){UUID.fromString(owner);grant=owner to SystemClock.elapsedRealtime()+10000;c.startActivity(Intent(c,LearningSettingsActivity::class.java))}
        @Synchronized private fun consume():String?{val g=grant;grant=null;return g?.takeIf{it.second>SystemClock.elapsedRealtime()}?.first}
        fun reason(code:String,language:String)=com.rehab2.settings.L10n.text("content.learning.reason."+
            (code.takeIf{it in setOf("THREE_INDEPENDENT_SUCCESSES","HELP_OR_RETRIES_IN_TWO_OF_THREE","MANUAL_LEVEL","NEED_THREE_COMPLETED")}?:"KEEP_CURRENT"),language)
    }
    private lateinit var owner:String;private lateinit var repo:LearningRepository;private lateinit var root:LinearLayout;private lateinit var status:TextView
    private var data=JSONObject();private var busy=false;private var closed=false;private var screen=0L
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val sheet=SheetEditor(this,worker,{repo},{owner})
    private var audioItem:LearningCatalog.Item?=null;private var audioLanguage="sl"
    private lateinit var speech:LearningSpeech
    private fun userLanguage()=com.rehab2.settings.L10n.professional(this)
    private fun t(key:String)=com.rehab2.settings.L10n.text(key,com.rehab2.settings.L10n.professional(this))
    private val audioImport=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val item=audioItem;val language=audioLanguage
        if(uri!=null&&item!=null)work({
            val name="${UUID.randomUUID()}.audio";val file=java.io.File(repo.directory(owner),name)
            try {contentResolver.openInputStream(uri)!!.use{input->file.outputStream().use{out->val buffer=ByteArray(8192);var total=0;var n:Int
                while(input.read(buffer).also{n=it}!=-1){total+=n;require(total<=8*1024*1024);out.write(buffer,0,n)}}}
                val metadata=android.media.MediaMetadataRetriever();try{metadata.setDataSource(file.path);require((metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0) in 1..30000)}finally{metadata.release()}
                repo.write(owner,"content","audio_${item.id}_$language",JSONObject().put("module","learning_audio").put("file",name).put("language",language).put("explicitImport",true));Unit
            }catch(e:Exception){file.delete();throw e}
        }){status.text=t("screen.learningsettings.63221d848f9b")}
    }
    override fun onCreate(saved:Bundle?){super.onCreate(saved);owner=consume()?:run{finish();return};repo=LearningRepository(this)
        speech=LearningSpeech(this,owner,false){status.text=t("screen.learningsettings.471c13b7fd09")}
        page(t("screen.learningsettings.e83156e6cc7e"));work({repo.forLesson(owner)}){data=it;menu()}
    }
    private fun page(title:String){screen++;root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)};setContentView(ScrollView(this).apply{addView(root)})
        button(t("screen.learningsettings.6da5f92abbec")){finish()};label(title);status=TextView(this).apply{textSize=18f};root.addView(status)}
    private fun label(text:String){root.addView(TextView(this).apply{this.text=text;textSize=20f;setPadding(0,12,0,8)})}
    private fun button(label:String,action:()->Unit){root.addView(Button(this).apply{text=label;minHeight=64;setOnClickListener{if(!busy)action()}})}
    private fun <T> work(run:()->T,done:(T)->Unit){if(busy||closed)return;busy=true;val token=screen;worker.execute{val r=runCatching(run);runOnUiThread{busy=false;if(!closed&&token==screen)r.fold(done){status.text=t("screen.learningsettings.26945c8afa1e")}}}}
    private fun menu(){page(t("screen.learningsettings.b611f532aa81"))
        button(t("web.play.overview")){overview("day")}
        button(t("usage.communicationTitle")){communicationTiming()}
        button(t("lessons.custom")){temporarySet()}
        button(t("sheet.title")){sheet.open()}
        root.addView(Button(this).apply{
            minHeight=64
            bindOrigin(owner,t("origin.title"),true)
            setOnClickListener{if(!busy)originSettings()}
        })
        if(com.rehab2.aac.AacPatientImages.store(this).currentPatientId()==owner)button(t("web.play.budget")){budget()}
        button(t("web.play.reset")){
            AlertDialog.Builder(this).setMessage(t("web.play.confirmReset"))
                .setNegativeButton(t("web.play.no"),null)
                .setPositiveButton(t("web.play.reset")){_,_->
                    work({PersonalGuide(repo.db,owner).reset()}){menu()}
                }.show()
        }
        button(t("screen.learningsettings.a1cd79a51c77")){settings()}
        button(t("screen.learningsettings.e6cb3988ca94")){plan()}
        button(t("screen.learningsettings.68aaceefb1c9")){photos()}
        button(t("screen.learningsettings.d9389e9e64d9")){audio()}
        button(t("screen.learningsettings.2c93f8e17095")){results()}
        button(t("screen.learningsettings.f1293931a4bd")){work({repo.rollbackLevels(owner)}){status.text=t("screen.learningsettings.311a75e2205e")}}
        label(t("screen.learningsettings.66b0894228d0"))
    }
    private fun temporarySet(){
        page(t("lessons.custom"))
        label(t("lessons.session"))
        val all=LearningCatalog.categories
        val chosen=LessonCollections.groups(owner,all)["custom"].orEmpty().toMutableSet()
        all.forEach{id->root.addView(CheckBox(this).apply{
            text=LearningCatalog.category(id,userLanguage());textSize=21f
            isChecked=id in chosen
            setOnCheckedChangeListener{_,checked->if(checked)chosen.add(id) else chosen.remove(id)}
        })}
        button(t("ui.save")){LessonCollections.set(owner,chosen.toList());menu()}
        button(t("web.play.back")){menu()}
    }
    private fun reviewChoices(){
        page(t("origin.review"))
        button(t("web.play.back")){originSettings()}
        label(t("origin.reviewHint"))
        val shown=screen
        val origin=ChoiceOrigin.activity(owner)
        fun active()=!closed && shown==screen && origin.currentFor(owner) &&
            com.rehab2.aac.AacPatientImages.store(this).currentPatientId()==owner
        val guide=PersonalGuide(repo.db,owner)
        work({
            check(active())
            val permission=guide.permission()
            permission to guide.reviewChoices(permission)
        }){(permission,rows)->
            if(!active()){finish();return@work}
            root.watchRecommendation({active()}){if(!closed && screen==shown)finish()}
            if(rows.isEmpty())label(t("origin.noPicks"))
            val formatter=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
                java.text.DateFormat.MEDIUM,java.util.Locale.forLanguageTag(userLanguage()))
            rows.forEachIndexed{index,row->
                val key=row.optString("exercise")
                val name=when(row.optString("module")){
                    "answer"->t(if(key=="food")"origin.food" else "content.answer.$key")
                    "video"->t("tv.title")
                    "music"->t("music.title")
                    else->when(key){
                        "games","music","drawing"->t("$key.title")
                        "communication","puzzle","social"->t("web.play.$key")
                        in LearningCatalog.categories->LearningCatalog.category(key,userLanguage())
                        else->t("origin.title")
                    }
                }
                val time=formatter.format(java.util.Date(row.getLong("at")))
                val item=com.rehab2.settings.L10n.number(index+1,userLanguage())+" · "+name+" · "+time
                button(item){
                    if(!active())return@button
                    AlertDialog.Builder(this).setTitle(item).setMessage(t("origin.excludeHint"))
                        .setNegativeButton(t("web.play.no"),null)
                        .setPositiveButton(t("origin.exclude")){_,_->
                            if(active())work({
                                check(active())
                                guide.exclude(row.getString("eventId"),permission)
                            }){reviewChoices()}
                        }.show()
                }
            }
        }
    }
    private fun originSettings(){
        page(t("origin.title"))
        label(t("origin.info"))
        button(t("origin.review")){reviewChoices()}
        val monitor=com.rehab2.aac.ai.AacObservation
        val stamp=runCatching{monitor.snapshot(this,owner)}.getOrNull()
        if(stamp!=null){
            fun n(v:Number)=com.rehab2.settings.L10n.number(v,userLanguage())
            for(channel in listOf("ambient","call"))for(lang in listOf("sl","uk")){
                val stats=com.rehab2.aac.SuggestionTiming.read(stamp,lang,channel)?:continue
                val live=channel=="call"
                val timing=if(stats.count>0){
                    val source=t(if(stats.committed>0)"origin.presented" else "origin.estimate")
                    "\n"+source+" · "+n(stats.count)+" · P50 "+n(stats.median)+" ms · P95 "+n(stats.p95)+" ms"+
                        (if(live)"" else "\n"+t("origin.withWait")+" · P95 "+n(stats.totalP95)+" ms")
                }else ""
                label((if(live)t("call.videoTitle")+" · " else "")+lang.uppercase(java.util.Locale.ROOT)+" · "+t("origin.incomplete")+" "+n(stats.incomplete)+timing+
                    (if(live)"\n" else "\n"+t("origin.input")+" · P95 "+n(stats.inputP95)+" ms"+
                        "\n"+t("origin.held")+" "+n(stats.held)+" · ")+t("origin.estimate")+" "+n(stats.estimated))
            }
        }
        for(role in ChoiceOrigin.modes)button(t("origin."+role)){
            if(owner==com.rehab2.aac.AacPatientImages.store(this).currentPatientId()){
                ChoiceOrigin.begin(owner,role);menu()
            }
        }
        button(t("web.play.back")){menu()}
        val guide=PersonalGuide(repo.db,owner)
        val shown=screen
        val role=ChoiceOrigin.activity(owner)
        fun active()=!closed && screen==shown && role.currentFor(owner) &&
            com.rehab2.aac.AacPatientImages.store(this).currentPatientId()==owner
        work({
            val setting=guide.answerSetting()
            val call=guide.explain("call")
            val scores=if(call.values.any{it.sequences>0})call else guide.explain("ambient")
            check(setting==guide.answerSetting())
            Triple(setting,scores,PersonalGuide.adaptationKinds.associateWith{guide.adaptation(it)})
        }){(setting,scores,sections)->
            if(!active())return@work
            label(t("origin.rankingInfo"))
            button(t(if(setting.enabled)"origin.pauseRanking" else "origin.resumeRanking")){
                if(active())work({guide.setAnswerSetting(setting,!setting.enabled,::active)}){originSettings()}
            }
            label(t("origin.adaptInfo"))
            for((kind,previous) in sections){
                button(t("origin.adapt."+kind)+" · "+t(if(previous.enabled)"origin.adaptPause" else "origin.adaptResume")){
                    if(active())work({guide.setAdaptation(kind,previous,!previous.enabled,::active)}){originSettings()}
                }
            }
            if(!setting.enabled)return@work
            label(t("origin.weights"))
            fun number(n:Int)=com.rehab2.settings.L10n.number(n,userLanguage())
            scores.forEach{(id,why)->
                label(t(if(id=="food")"origin.food" else "content.answer.$id")+" · "+ number(why.score)+
                    "\n"+t("origin.frequency")+" "+number(why.frequency)+" × 4 · "+
                    t("origin.recent")+" "+number(why.recent)+" × 2 · "+
                    t("origin.sequence")+" "+number(why.sequences)+" × 3")
            }
        }
    }
    private fun choice(title:String,values:List<String>,selected:Int):Spinner {label(title);return Spinner(this).apply{adapter=ArrayAdapter(this@LearningSettingsActivity,android.R.layout.simple_spinner_dropdown_item,values);setSelection(selected.coerceIn(0,values.lastIndex));root.addView(this)}}
    private fun settings(){page(t("screen.learningsettings.0adaed1c603a"));button(t("screen.learningsettings.3801159ba416")){menu()}
        val enabled=CheckBox(this).apply{text=t("screen.learningsettings.73196b94eaab");isChecked=data.optBoolean("enabled",true);root.addView(this)}
        val languages=com.rehab2.settings.L10n.supported()
        val languageNames=languages.map{com.rehab2.settings.L10n.languageName(it,userLanguage())}
        val instructions=choice(t("screen.learningsettings.a6b303317f5e"),languageNames,languages.indexOf(data.getString("instructionLanguage")))
        val words=choice(t("screen.learningsettings.6ea9b9bfbb5f"),languageNames,languages.indexOf(data.getString("wordLanguage")))
        label(t("screen.learningsettings.68e793eaff41"))
        val starts=LessonCollections.settingsOptions(data.getInt("level"))
        val limits=LessonCollections.settingsOptions(data.getInt("maximum"))
        fun names(values:List<Int>)=values.map{
            val number=com.rehab2.settings.L10n.number(it,userLanguage())
            if(it>3)t("lessons.retained")+" ("+number+")" else number
        }
        label(t("lessons.choiceLimit"))
        val level=choice(t("screen.learningsettings.e7331f46229f"),names(starts),starts.indexOf(data.getInt("level")))
        val maximum=choice(t("screen.learningsettings.0293a2981f41"),names(limits),limits.indexOf(data.getInt("maximum")))
        val manual=CheckBox(this).apply{text=t("screen.learningsettings.fc49c259e49f");isChecked=data.optBoolean("manual");root.addView(this)}
        if("uk" in languages)button(t("web.play.ukProgram")){
            instructions.setSelection(languages.indexOf("uk"));words.setSelection(languages.indexOf("uk"))
            level.setSelection(0);maximum.setSelection(1);manual.isChecked=false
        }
        val rounds=choice(t("screen.learningsettings.98e5af662100"),(1..10).map{"$it"},data.getInt("rounds")-1)
        val minutes=choice(t("screen.learningsettings.57e630533d53"),(1..60).map{"$it"},data.getInt("minutes")-1)
        val seconds=listOf(5,8,10,15,20,30,45,60)
        val wait=choice(t("p005.timeout"),seconds.map{it.toString()},seconds.indexOf(data.optInt("answerSeconds",20)).coerceAtLeast(0))
        val delayValues=listOf(0,300,600,1000,2000,3000)
        val delay=choice(t("screen.learningsettings.19610c4206f5"),delayValues.map{"$it"},delayValues.indexOf(data.optInt("responseDelayMs",300)))
        val intervalValues=listOf(0,30,60,120,240)
        val interval=choice(t("screen.learningsettings.9880df46da06"),intervalValues.map{"$it"},intervalValues.indexOf(data.optInt("suggestionMinutes")))
        label(t("screen.learningsettings.49de11443017"))
        val allowed=data.optJSONArray("allowed")?:JSONArray(LearningCatalog.categories)
        val permissions=LearningCatalog.categories.associateWith{id->CheckBox(this).apply{text=LearningCatalog.category(id,userLanguage());isChecked=(0 until allowed.length()).any{allowed.optString(it)==id};root.addView(this)}}
        button(t("screen.learningsettings.a3d10ceb9091")){val new=JSONObject(data.toString()).put("enabled",enabled.isChecked).put("instructionLanguage",languages[instructions.selectedItemPosition])
            .put("wordLanguage",languages[words.selectedItemPosition]).put("level",starts[level.selectedItemPosition]).put("maximum",limits[maximum.selectedItemPosition]).put("manual",manual.isChecked)
            .put("rounds",rounds.selectedItemPosition+1).put("minutes",minutes.selectedItemPosition+1).put("responseDelayMs",delayValues[delay.selectedItemPosition]).put("suggestionMinutes",intervalValues[interval.selectedItemPosition])
            new.put("answerSeconds",seconds[wait.selectedItemPosition])
            new.put("allowed",JSONArray(permissions.filterValues{it.isChecked}.keys.toList()))
            val profile=com.rehab2.patient.ProfileDocument.read(this,owner)
            new.put("lessonLanguageAnchor",profile.optString("learningLanguage").ifBlank { profile.optString("speechLanguage") })
            work({repo.saveSettings(owner,new)}){data=new;menu()}
        }
    }
    private fun plan(){page(t("screen.learningsettings.e377ad730f12"));button(t("screen.learningsettings.3801159ba416")){menu()}
        val allowed=data.optJSONArray("allowed")?:JSONArray(LearningCatalog.categories)
        val permitted=LearningCatalog.categories.filter{id->(0 until allowed.length()).any{allowed.optString(it)==id}}
        work({val history=repo.samples(owner);val counts=history.filter{it.language==data.getString("wordLanguage")&&it.outcome=="COMPLETED"}.groupBy{it.kind.substringBefore('_')};val available=permitted.filter{it!="personal"||repo.photos(owner).size>=2}
            val preferred=data.optJSONArray("preferred")?:JSONArray();LearningPolicy.plan(owner,data.getString("wordLanguage"),available,(0 until preferred.length()).map{preferred.getString(it)},6,history) to counts}){(suggested,counts)->
            label(t("screen.learningsettings.fb16b1c9f0c0"))
            val order=suggested.toMutableList();val selected=order.associateWith{true}.toMutableMap();val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
            fun render(){list.removeAllViews();order.forEachIndexed{i,id->list.addView(LinearLayout(this).apply{
                addView(CheckBox(this@LearningSettingsActivity).apply{text=LearningCatalog.category(id,userLanguage())+" (${counts[id]?.size?:0})";isChecked=selected[id]==true;setOnCheckedChangeListener{_,v->selected[id]=v}},LinearLayout.LayoutParams(0,-2,1f))
                addView(Button(this@LearningSettingsActivity).apply{text="↑";isEnabled=i>0;setOnClickListener{java.util.Collections.swap(order,i,i-1);render()}})
            })}}
            render();button(t("screen.learningsettings.1ab7d56b2f3b")){val others=permitted.filter{it !in order};AlertDialog.Builder(this).setItems(others.map{LearningCatalog.category(it,userLanguage())}.toTypedArray()){_,i->order.add(others[i]);selected[others[i]]=true;render()}.show()}
            button(t("screen.learningsettings.38e40cc399b0")){val chosen=order.filter{selected[it]==true};if(chosen.isEmpty())return@button
                val date=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT).format(java.util.Date())
                work({repo.write(owner,"state","learning_plan",JSONObject().put("date",date).put("approved",true).put("items",JSONArray(chosen)).put("minutes",data.getInt("minutes")).put("reason","CAREGIVER_REVIEWED_INTERESTS_AND_AVAILABLE_CONTENT"))}){status.text=t("screen.learningsettings.81d899ae3483")}}
            button(t("screen.learningsettings.db989b9deb50")){data.put("preferred",JSONArray(order.filter{selected[it]==true}));work({repo.saveSettings(owner,data)}){menu()}}
            button(t("screen.learningsettings.4082a055edd0")){work({repo.write(owner,"state","learning_plan",JSONObject().put("approved",false))}){menu()}}
        }
    }
    private fun photos(){page(t("screen.learningsettings.68aaceefb1c9"));button(t("screen.learningsettings.3801159ba416")){menu()}
        button(t("screen.learningsettings.85cc3c495340")){
            val files=com.rehab2.camera.PatientGallery.folder(this,owner).listFiles().orEmpty().filter{it.extension=="jpg"}.sortedByDescending{it.lastModified()}
            if(files.isEmpty()){status.text=t("screen.learningsettings.9fcf4fb016b2");return@button}
            AlertDialog.Builder(this).setItems(files.map{com.rehab2.settings.L10n.date(it.lastModified(),userLanguage())}.toTypedArray()){_,index->
                val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
                val words=com.rehab2.settings.L10n.supported().associateWith{lang->EditText(this).apply{hint=com.rehab2.settings.L10n.languageName(lang,userLanguage());body.addView(this)}}
                val ref=Spinner(this).apply{adapter=ArrayAdapter(this@LearningSettingsActivity,android.R.layout.simple_spinner_dropdown_item,LearningCatalog.objects.map{it.word(userLanguage())});body.addView(this)}
                AlertDialog.Builder(this).setTitle(t("screen.learningsettings.a8755ea6efa4")).setView(body).setPositiveButton(t("screen.learningsettings.a0368ea902cc")){_,_->
                    work({repo.addPhoto(owner,files[index],words.mapValues{it.value.text.toString()},LearningCatalog.objects[ref.selectedItemPosition].id)}){photos()}
                }.setNegativeButton(t("screen.learningsettings.6da5f92abbec"),null).show()
            }.setNegativeButton(t("screen.learningsettings.6da5f92abbec"),null).show()
        }
        work({repo.photos(owner)}){list->list.forEach{item->button(LearningCatalog.personal(item.id,item.value).word(userLanguage()).ifBlank{item.id}){
            AlertDialog.Builder(this).setMessage(t("screen.learningsettings.4c89ae6f4f09")).setPositiveButton(t("screen.learningsettings.672bfefadd0a")){_,_->work({repo.removePhoto(owner,item.id)}){photos()}}.setNegativeButton(t("screen.learningsettings.6da5f92abbec"),null).show()
        }}}
    }
    private fun audio(){page(t("screen.learningsettings.d9389e9e64d9"));button(t("screen.learningsettings.3801159ba416")){speech.stop();menu()}
        val source=choice(t("screen.learningsettings.22331ef75d3a"),listOf(t("screen.learningsettings.dabbb96aebd1"),t("screen.learningsettings.7f9d7d15d8f3"),t("screen.learningsettings.55f601e39d81")),listOf("synth","recording","familiar").indexOf(data.optString("source","synth")))
        val voiceNames=listOf("")+speech.voices();val voices=choice(t("screen.learningsettings.5111b6ddca5b"),voiceNames,voiceNames.indexOf(data.optString("voice")))
        button(t("screen.learningsettings.e68b3c5473a8")){data.put("source",listOf("synth","recording","familiar")[source.selectedItemPosition]).put("voice",voiceNames[voices.selectedItemPosition]);work({repo.saveSettings(owner,data)}){status.text=t("screen.learningsettings.43afb329b058")}}
        work({repo.photos(owner)}){p->val personal=p.map{LearningCatalog.personal(it.id,it.value)};val all=LearningCatalog.categories.flatMap{LearningCatalog.items(it,data.getString("wordLanguage"),personal)}.distinctBy{it.id}
            all.forEach{item->button(item.word(data.getString("wordLanguage"))){val lang=data.getString("wordLanguage")
                AlertDialog.Builder(this).setItems(arrayOf(t("screen.learningsettings.e90c9851c408"),t("screen.learningsettings.784916211489"),t("screen.learningsettings.dde63217b258"))){_,i->when(i){
                    0->speech.play(item.word(lang),lang,data.optString("voice"))
                    1->work({repo.recording(owner,item.id,lang)?.let{repo.file(owner,it.getString("file"))}}){speech.play(item.word(lang),lang,"",it,true)}
                    2->{audioItem=item;audioLanguage=lang;audioImport.launch(arrayOf("audio/*"))}
                }}.show()
            }}
        }
        label(t("screen.learningsettings.808f1c4dba88"))
    }
    private fun communicationTiming(){
        page(t("usage.communicationTitle"))
        button(t("web.play.back")){menu()}
        label(t("usage.communicationHelp"))
        fun here()=com.rehab2.aac.AacPatientImages.store(this).currentPatientId()==owner
        work({check(here());com.rehab2.patient.CommunicationClock.approval(repo.db,owner)}){a->
            if(!here()){finish();return@work}
            if(!a.tracking.enabled){label(t("usage.requireTracking"));return@work}
            button(t(if(a.enabled)"usage.stopCommunication" else "usage.startCommunication")){
                work({com.rehab2.patient.CommunicationClock.set(repo.db,owner,a,!a.enabled,::here)}){communicationTiming()}
            }
        }
    }
    private fun limits(){
        page(t("cost.limits"))
        button(t("web.play.back")){budget()}
        label(t("cost.limitScope"))
        fun valid()=com.rehab2.aac.AacPatientImages.store(this).currentPatientId()==owner
        work({
            check(valid())
            DirectSpeechUsage.policy(repo.db,owner,DirectSpeechUsage.month(System.currentTimeMillis()))
        }){prior->
            if(!valid()){finish();return@work}
            fun field(key:String,value:Int,used:Long):EditText{
                val title=com.rehab2.settings.L10n.text("cost."+key,userLanguage(),
                    "used" to com.rehab2.settings.L10n.number(used,userLanguage()))
                label(title)
                return EditText(this).apply{
                    inputType=android.text.InputType.TYPE_CLASS_NUMBER
                    contentDescription=title
                    hint=t("cost.unlimited")
                    if(value>=0)setText(value.toString())
                    root.addView(this)
                }
            }
            val speechLimit=field("speechLimit",prior.speech,prior.usedSpeech)
            val imageLimit=field("imageLimit",prior.images,prior.usedImages)
            button(t("call.save")){
                val speech=speechLimit.text.toString()
                val images=imageLimit.text.toString()
                if(runCatching{DirectSpeechUsage.parseLimit(speech);DirectSpeechUsage.parseLimit(images)}.isFailure){
                    status.text=t("cost.invalid");return@button
                }
                work({DirectSpeechUsage.edit(repo.db,owner,prior,speech,images,::valid)}){budget()}
            }
        }
    }
    private fun budget(){
        page(t("web.play.budget"))
        button(t("web.play.back")){menu()}
        button(t("cost.limits")){limits()}
        label(t("cost.scope"))
        val token=screen
        worker.execute {
            val use=runCatching{DirectSpeechUsage.current(repo.db,owner)}.getOrNull()
            runOnUiThread {
                if(!closed&&screen==token&&use!=null&&com.rehab2.aac.AacPatientImages.store(this).currentPatientId()==owner){
                    label(com.rehab2.settings.L10n.text("web.play.directSpeech",userLanguage(),"requests" to com.rehab2.settings.L10n.number(use.getLong("requests"),userLanguage()),
                        "chars" to com.rehab2.settings.L10n.number(use.getLong("characters"),userLanguage())))
                    label(com.rehab2.settings.L10n.text("cost.personal",userLanguage(),
                        "requests" to com.rehab2.settings.L10n.number(use.optLong("illustrations"),userLanguage())))
                }
            }
        }
        work({runCatching{com.rehab2.aac.LiveBackend.request(this,"/v1/usage",track=false)}.getOrNull()}){v->
            if(v==null){label(t("web.play.unavailable"));return@work}
            fun fmt(n:Number)=com.rehab2.settings.L10n.number(n,userLanguage())
            label(v.getString("month")+" · "+fmt(v.getLong("count"))+" / "+fmt(v.getLong("limit")))
            for(key in listOf("audio","vision","review","image","unpriced"))label(t("web.play."+key)+"  "+fmt(v.optLong(key)))
            label(com.rehab2.settings.L10n.text("cost.audioSeconds",userLanguage(),
                "seconds" to fmt(v.optLong("audioMs")/1000.0)))
            if(v.optLong("unpriced")==0L){
                val euros=java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag(userLanguage())).apply{maximumFractionDigits=6}
                label(t("web.play.estimate")+"  "+euros.format(v.getLong("micro")/1000000.0)+" €"+
                    if(v.isNull("cap"))"" else " / "+euros.format(v.getLong("cap")/1000000.0)+" €")
            }
            if(!v.optBoolean("durable"))label(t("web.play.volatile"))
        }
    }
    private fun overview(period:String,until:Long=System.currentTimeMillis()){
        page(t("web.play.overview"))
        button(t("screen.learningsettings.3801159ba416")){menu()}
        listOf("day","week","month").forEach{key->button((if(key==period)"✓ " else "")+t("web.play."+key)){overview(key)}}
        val now=until
        val from=ActivityGuide.since(period,now)
        button("← "+t("web.play.previous")){overview(period,from-1)}
        button(t("web.play.current")){overview(period)}
        val lang=userLanguage()
        work({
            val guide=PersonalGuide(repo.db,owner)
            val cut=guide.since()
            val rows=(repo.db.list(owner,"result").map{it.value}.filter{it.optString("module") in setOf("learning","games","drawing")}+
                guide.history(guide.permission(),true).filter{it.optString("module")!="choice" && it.optLong("at") in from..now}
                    .toList()).filter{it.optLong("at") in from..now}
            val allowed=data.optJSONArray("allowed")
            val categories=LearningCatalog.categories.filter{key->(allowed==null||(0 until allowed.length()).any{allowed.optString(it)==key})&&
                (key!="personal"||repo.photos(owner).size>=2)}
            val ideas=if(com.rehab2.patient.UsageStore(repo.db).permission(owner).enabled)
                ActivityGuide.order(categories,"",rows.filter{it.optString("module")=="learning"&&it.optLong("at")>cut},data.optString("wordLanguage")).take(3) else emptyList()
            val measured=guide.intervals(from,now).mapValues{com.rehab2.patient.PatientDates.union(it.value)}
            Triple(rows,ideas,measured) to cut
        }){snapshot->
            val (rows,ideas,measured)=snapshot.first
            val cut=snapshot.second
            fun n(v:Number)=com.rehab2.settings.L10n.number(v,lang)
            label(com.rehab2.settings.L10n.date(from,lang)+" – "+com.rehab2.settings.L10n.date(now,lang))
            if(measured.isNotEmpty()){
                label(t("web.play.observed"))
                for((id,ms) in measured){
                    val key=when(id){"communication"->"web.play.communication";"game"->"games.title";"learning"->"screen.learning.071fcbfabca8";else->id+".title"}
                    label(t(key)+"  "+n(ms/60000.0))
                }
            }
            if(rows.isEmpty()&&measured.isEmpty())label(t("screen.learningsettings.ac41c5700878"))
            rows.groupBy{Triple(it.optString("module"),it.optString("exercise"),it.optString("language"))}.forEach{(kind,entries)->
                val title=when(kind.first){
                    "learning"->LearningCatalog.exercise(kind.second,lang)
                    "drawing","music"->t(kind.first+".title")
                    "practice"->t("web.play."+kind.second)
                    else->runCatching{t("games."+kind.second+".title")}.getOrDefault(kind.second)
                }
                val details=mutableListOf(title+" "+kind.third.uppercase())
                if(kind.first!="music")details+=t("web.play.time")+"  "+n(entries.sumOf{it.optLong("durationMs")}/60000.0)
                details+=t("web.play.finished")+"  "+n(entries.count{it.optString("outcome") in setOf("COMPLETED","WON","LOST","DRAW")})
                details+=t("web.play.stops")+"  "+n(entries.count{it.optString("outcome")=="STOPPED"})
                if(kind.first=="practice"){
                    details+=t("web.play.shared")+"  "+n(entries.count{it.optBoolean("shared")})
                    if(kind.second in listOf("easy","durak"))details+=t("web.play.wins")+"  "+n(entries.count{it.optString("outcome")=="WON"})
                    if(kind.second=="lesson")details+=t("web.play.independent")+"  "+n(entries.sumOf{it.optInt("correct")-it.optInt("help")})
                    details+=t("web.play.difficult")+"  "+n(entries.sumOf{it.optInt("errors")})
                    details+=t("web.play.helped")+"  "+n(entries.sumOf{it.optInt("help")})
                }
                if(kind.first=="games"){
                    details+=t("web.play.helped")+"  "+n(entries.sumOf{it.optInt("help")})
                    if(kind.second in setOf("sorting","memory","bubbles","butterfly","puzzle"))
                        details+=t("web.play.difficult")+"  "+n(entries.sumOf{it.optJSONObject("game")?.optInt("misses")?:0})
                }
                if(kind.first=="learning"){
                    val responses=entries.flatMap{val r=it.optJSONArray("responses")?:JSONArray()
                        (0 until r.length()).mapNotNull{r.optJSONObject(it)}}
                    details+=t("web.play.independent")+"  "+n(responses.count{it.optBoolean("correct")&&!it.optBoolean("help")})
                    details+=t("web.play.helped")+"  "+n(responses.count{it.optBoolean("help")&&it.optBoolean("correct")})
                    details+=t("web.play.corrections")+"  "+n(entries.sumOf{it.optInt("corrections")})
                    val times=responses.map{it.optLong("ms",-1)}.filter{it>=0}.sorted()
                    if(times.isNotEmpty())details+=t("web.play.latency")+"  "+n(times[(times.size-1)/2])
                    val last=entries.maxByOrNull{it.optLong("at")}
                    if(last!=null)details+=reason(last.optString("reason"),lang)
                    if(ideas.isNotEmpty()){
                        if(entries.sumOf{it.optInt("corrections")}>=3)details+=t("web.play.reviewTouches")
                        if(entries.count{it.optInt("help")>0}>=2)details+=t("web.play.reviewSupport")
                    }
                    details+=t("web.play.difficult")+"  "+n(responses.count{!it.optBoolean("correct")})
                }
                details+=t("web.play.declined")+"  "+n(entries.count{it.optString("outcome")=="DECLINED"})
                label(details.joinToString("\n"))
            }
            if(ideas.isNotEmpty()){
                label(t("web.play.suggest")+" · "+ideas.joinToString(" → "){LearningCatalog.category(it,lang)})
                for(k in ideas){
                    val history=rows.filter{it.optLong("at")>cut&&it.optString("category")==k&&it.optString("language")==data.optString("wordLanguage")&&it.optString("outcome")=="COMPLETED"}
                    val key=when{
                        history.count{it.optInt("help")>0||it.optInt("incorrect")>0}>=2->"repeatPractice"
                        history.count{it.optInt("correct")>0&&it.optInt("help")==0&&it.optInt("incorrect")==0}>=3->"confidence"
                        else->"newChoice"
                    }
                    label(LearningCatalog.category(k,lang)+" · "+t("web.play."+key))
                }
                label(t("web.play.reason"))
            }
        }
    }
    private fun results(){page(t("screen.learningsettings.42f80eb3b1ab"));button(t("screen.learningsettings.3801159ba416")){menu()}
        work({repo.results(owner) to repo.db.list(owner,"observation").filter{it.value.optString("module")=="learning"}}){(records,observations)->
            label(t("screen.learningsettings.84156c2c5471")+" "+records.count{it.value.optString("outcome")=="COMPLETED"})
            val filter=EditText(this).apply{hint=t("screen.learningsettings.dab67a39101f")};root.addView(filter)
            val list=TextView(this).apply{textSize=18f};root.addView(list)
            val rows=records.map{r->val v=r.value;val date=com.rehab2.settings.L10n.date(v.optLong("at"),userLanguage())
                "$date • ${LearningCatalog.exercise(v.optString("exercise"),userLanguage())} • ${v.optString("language")} • ${t("screen.learningsettings.f8006fb37578")} ${v.optInt("level")}\n${t("screen.learningsettings.9d38f484dfee")}: ${v.optInt("correct")} / ${v.optInt("incorrect")} / ${v.optInt("help")} / ${v.optInt("repeats")} • ${com.rehab2.settings.L10n.measure(v.optLong("durationMs")/1000,"s",userLanguage())} • ${LearningCatalog.outcome(v.optString("outcome"),userLanguage())}"}
            fun show(q:String){list.text=rows.filter{it.contains(q,true)}.joinToString("\n\n").ifBlank{t("screen.learningsettings.ac41c5700878")}}
            filter.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){show(s.toString())};override fun afterTextChanged(e:android.text.Editable?){}});show("")
            observations.forEach{label(com.rehab2.settings.L10n.date(it.value.optLong("at"),userLanguage())+"\n"+it.value.optString("text"))}
            button(t("screen.learningsettings.ba9a1a0892c4")){val field=EditText(this);AlertDialog.Builder(this).setTitle(t("screen.learningsettings.f607e64d4519")).setView(field).setPositiveButton(t("screen.learningsettings.a3d10ceb9091")){_,_->val text=field.text.toString().take(4000);work({repo.write(owner,"observation",UUID.randomUUID().toString(),JSONObject().put("module","learning").put("at",System.currentTimeMillis()).put("text",text))}){status.text=t("screen.learningsettings.0b1965e0befe")}}.setNegativeButton(t("screen.learningsettings.6da5f92abbec"),null).show()}
        }
    }
    override fun onPause(){sheet.pause();if(::speech.isInitialized)speech.stop();super.onPause()}
    override fun onDestroy(){closed=true;sheet.close();if(::speech.isInitialized)speech.close();worker.execute{if(::repo.isInitialized)repo.close()};worker.shutdown();super.onDestroy()}
}
