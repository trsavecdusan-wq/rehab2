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
        fun reason(code:String,uk:Boolean)=when(code){
            "THREE_INDEPENDENT_SUCCESSES"->if(uk)"Три останні завдання цього типу виконано без допомоги й повторень." else "Zadnje tri naloge te vrste so rešene brez pomoči in ponovitev."
            "HELP_OR_RETRIES_IN_TWO_OF_THREE"->if(uk)"У двох із трьох завдань потрібна допомога або повтори. Пропонуємо простіше." else "Pri dveh od treh nalog je bila potrebna pomoč ali ponavljanje. Predlagana je lažja stopnja."
            "MANUAL_LEVEL"->if(uk)"Рівень визначив фахівець." else "Stopnjo je ročno določil strokovnjak."
            "NEED_THREE_COMPLETED"->if(uk)"Для зміни рівня потрібно більше завершених завдань цього типу та мови." else "Za spremembo potrebujemo več zaključenih nalog iste vrste in jezika."
            else->if(uk)"Поки зберігаємо поточний рівень." else "Za zdaj ohranimo trenutno stopnjo."
        }
    }
    private lateinit var owner:String;private lateinit var repo:LearningRepository;private lateinit var root:LinearLayout;private lateinit var status:TextView
    private var data=JSONObject();private var busy=false;private var closed=false;private var screen=0L
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var audioItem:LearningCatalog.Item?=null;private var audioLanguage="sl"
    private lateinit var speech:LearningSpeech
    private fun uk()=com.rehab2.settings.L10n.professional(this)=="uk"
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
        page(t("screen.learningsettings.e83156e6cc7e"));work({repo.settings(owner)}){data=it;menu()}
    }
    private fun page(title:String){screen++;root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)};setContentView(ScrollView(this).apply{addView(root)})
        button(t("screen.learningsettings.6da5f92abbec")){finish()};label(title);status=TextView(this).apply{textSize=18f};root.addView(status)}
    private fun label(text:String){root.addView(TextView(this).apply{this.text=text;textSize=20f;setPadding(0,12,0,8)})}
    private fun button(label:String,action:()->Unit){root.addView(Button(this).apply{text=label;minHeight=64;setOnClickListener{if(!busy)action()}})}
    private fun <T> work(run:()->T,done:(T)->Unit){if(busy||closed)return;busy=true;val token=screen;worker.execute{val r=runCatching(run);runOnUiThread{busy=false;if(!closed&&token==screen)r.fold(done){status.text=t("screen.learningsettings.26945c8afa1e")}}}}
    private fun menu(){page(t("screen.learningsettings.b611f532aa81"))
        button(t("screen.learningsettings.a1cd79a51c77")){settings()}
        button(t("screen.learningsettings.e6cb3988ca94")){plan()}
        button(t("screen.learningsettings.68aaceefb1c9")){photos()}
        button(t("screen.learningsettings.d9389e9e64d9")){audio()}
        button(t("screen.learningsettings.2c93f8e17095")){results()}
        button(t("screen.learningsettings.f1293931a4bd")){work({repo.rollbackLevels(owner)}){status.text=t("screen.learningsettings.311a75e2205e")}}
        label(t("screen.learningsettings.66b0894228d0"))
    }
    private fun choice(title:String,values:List<String>,selected:Int):Spinner {label(title);return Spinner(this).apply{adapter=ArrayAdapter(this@LearningSettingsActivity,android.R.layout.simple_spinner_dropdown_item,values);setSelection(selected.coerceIn(0,values.lastIndex));root.addView(this)}}
    private fun settings(){page(t("screen.learningsettings.0adaed1c603a"));button(t("screen.learningsettings.3801159ba416")){menu()}
        val enabled=CheckBox(this).apply{text=t("screen.learningsettings.73196b94eaab");isChecked=data.optBoolean("enabled",true);root.addView(this)}
        val instructions=choice(t("screen.learningsettings.a6b303317f5e"),listOf("Slovenščina","Українська"),if(data.getString("instructionLanguage")=="uk")1 else 0)
        val words=choice(t("screen.learningsettings.6ea9b9bfbb5f"),listOf("Slovenščina","Українська"),if(data.getString("wordLanguage")=="uk")1 else 0)
        label(t("screen.learningsettings.68e793eaff41"))
        val level=choice(t("screen.learningsettings.e7331f46229f"),(2..6).map{"$it"},data.getInt("level")-2)
        val maximum=choice(t("screen.learningsettings.0293a2981f41"),(2..6).map{"$it"},data.getInt("maximum")-2)
        val manual=CheckBox(this).apply{text=t("screen.learningsettings.fc49c259e49f");isChecked=data.optBoolean("manual");root.addView(this)}
        val rounds=choice(t("screen.learningsettings.98e5af662100"),(1..10).map{"$it"},data.getInt("rounds")-1)
        val minutes=choice(t("screen.learningsettings.57e630533d53"),(1..60).map{"$it"},data.getInt("minutes")-1)
        val delayValues=listOf(0,300,600,1000,2000,3000)
        val delay=choice(t("screen.learningsettings.19610c4206f5"),delayValues.map{"$it"},delayValues.indexOf(data.optInt("responseDelayMs",300)))
        val intervalValues=listOf(0,30,60,120,240)
        val interval=choice(t("screen.learningsettings.9880df46da06"),intervalValues.map{"$it"},intervalValues.indexOf(data.optInt("suggestionMinutes")))
        label(t("screen.learningsettings.49de11443017"))
        val allowed=data.optJSONArray("allowed")?:JSONArray(LearningCatalog.categories)
        val permissions=LearningCatalog.categories.associateWith{id->CheckBox(this).apply{text=LearningCatalog.category(id,uk());isChecked=(0 until allowed.length()).any{allowed.optString(it)==id};root.addView(this)}}
        button(t("screen.learningsettings.a3d10ceb9091")){val new=JSONObject(data.toString()).put("enabled",enabled.isChecked).put("instructionLanguage",if(instructions.selectedItemPosition==1)"uk" else "sl")
            .put("wordLanguage",if(words.selectedItemPosition==1)"uk" else "sl").put("level",level.selectedItemPosition+2).put("maximum",maximum.selectedItemPosition+2).put("manual",manual.isChecked)
            .put("rounds",rounds.selectedItemPosition+1).put("minutes",minutes.selectedItemPosition+1).put("responseDelayMs",delayValues[delay.selectedItemPosition]).put("suggestionMinutes",intervalValues[interval.selectedItemPosition])
            new.put("allowed",JSONArray(permissions.filterValues{it.isChecked}.keys.toList()))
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
                addView(CheckBox(this@LearningSettingsActivity).apply{text=LearningCatalog.category(id,uk())+" (${counts[id]?.size?:0})";isChecked=selected[id]==true;setOnCheckedChangeListener{_,v->selected[id]=v}},LinearLayout.LayoutParams(0,-2,1f))
                addView(Button(this@LearningSettingsActivity).apply{text="↑";isEnabled=i>0;setOnClickListener{java.util.Collections.swap(order,i,i-1);render()}})
            })}}
            render();button(t("screen.learningsettings.1ab7d56b2f3b")){val others=permitted.filter{it !in order};AlertDialog.Builder(this).setItems(others.map{LearningCatalog.category(it,uk())}.toTypedArray()){_,i->order.add(others[i]);selected[others[i]]=true;render()}.show()}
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
            AlertDialog.Builder(this).setItems(files.map{java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.lastModified()))}.toTypedArray()){_,index->
                val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};val sl=EditText(this).apply{hint="Slovenski pojem";body.addView(this)};val uk=EditText(this).apply{hint="Українське слово";body.addView(this)}
                val ref=Spinner(this).apply{adapter=ArrayAdapter(this@LearningSettingsActivity,android.R.layout.simple_spinner_dropdown_item,LearningCatalog.objects.map{it.word(if(uk())"uk" else "sl")});body.addView(this)}
                AlertDialog.Builder(this).setTitle(t("screen.learningsettings.a8755ea6efa4")).setView(body).setPositiveButton(t("screen.learningsettings.a0368ea902cc")){_,_->
                    work({repo.addPhoto(owner,files[index],sl.text.toString(),uk.text.toString(),LearningCatalog.objects[ref.selectedItemPosition].id)}){photos()}
                }.setNegativeButton(t("screen.learningsettings.6da5f92abbec"),null).show()
            }.setNegativeButton(t("screen.learningsettings.6da5f92abbec"),null).show()
        }
        work({repo.photos(owner)}){list->list.forEach{item->button(item.value.optString(if(uk())"uk" else "sl")){
            AlertDialog.Builder(this).setMessage(t("screen.learningsettings.4c89ae6f4f09")).setPositiveButton(t("screen.learningsettings.672bfefadd0a")){_,_->work({repo.removePhoto(owner,item.id)}){photos()}}.setNegativeButton(t("screen.learningsettings.6da5f92abbec"),null).show()
        }}}
    }
    private fun audio(){page(t("screen.learningsettings.d9389e9e64d9"));button(t("screen.learningsettings.3801159ba416")){speech.stop();menu()}
        val source=choice(t("screen.learningsettings.22331ef75d3a"),listOf(t("screen.learningsettings.dabbb96aebd1"),t("screen.learningsettings.7f9d7d15d8f3"),t("screen.learningsettings.55f601e39d81")),listOf("synth","recording","familiar").indexOf(data.optString("source","synth")))
        val voiceNames=listOf("")+speech.voices();val voices=choice(t("screen.learningsettings.5111b6ddca5b"),voiceNames,voiceNames.indexOf(data.optString("voice")))
        button(t("screen.learningsettings.e68b3c5473a8")){data.put("source",listOf("synth","recording","familiar")[source.selectedItemPosition]).put("voice",voiceNames[voices.selectedItemPosition]);work({repo.saveSettings(owner,data)}){status.text=t("screen.learningsettings.43afb329b058")}}
        work({repo.photos(owner)}){p->val personal=p.map{LearningCatalog.Item(it.id,it.value.getString("sl"),it.value.getString("uk"))};val all=LearningCatalog.categories.flatMap{LearningCatalog.items(it,data.getString("wordLanguage"),personal)}.distinctBy{it.id}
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
    private fun results(){page(t("screen.learningsettings.42f80eb3b1ab"));button(t("screen.learningsettings.3801159ba416")){menu()}
        work({repo.results(owner) to repo.db.list(owner,"observation").filter{it.value.optString("module")=="learning"}}){(records,observations)->
            label(t("screen.learningsettings.84156c2c5471")+" "+records.count{it.value.optString("outcome")=="COMPLETED"})
            val filter=EditText(this).apply{hint=t("screen.learningsettings.dab67a39101f")};root.addView(filter)
            val list=TextView(this).apply{textSize=18f};root.addView(list)
            val rows=records.map{r->val v=r.value;val date=java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.ROOT).format(java.util.Date(v.optLong("at")))
                "$date • ${v.optString("exercise")} • ${v.optString("language")} • ${t("screen.learningsettings.f8006fb37578")} ${v.optInt("level")}\n${t("screen.learningsettings.9d38f484dfee")}: ${v.optInt("correct")} / ${v.optInt("incorrect")} / ${v.optInt("help")} / ${v.optInt("repeats")} • ${v.optLong("durationMs")/1000}s • ${v.optString("outcome")}"}
            fun show(q:String){list.text=rows.filter{it.contains(q,true)}.joinToString("\n\n").ifBlank{t("screen.learningsettings.ac41c5700878")}}
            filter.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){show(s.toString())};override fun afterTextChanged(e:android.text.Editable?){}});show("")
            observations.forEach{label(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.value.optLong("at")))+"\n"+it.value.optString("text"))}
            button(t("screen.learningsettings.ba9a1a0892c4")){val field=EditText(this);AlertDialog.Builder(this).setTitle(t("screen.learningsettings.f607e64d4519")).setView(field).setPositiveButton(t("screen.learningsettings.a3d10ceb9091")){_,_->val text=field.text.toString().take(4000);work({repo.write(owner,"observation",UUID.randomUUID().toString(),JSONObject().put("module","learning").put("at",System.currentTimeMillis()).put("text",text))}){status.text=t("screen.learningsettings.0b1965e0befe")}}.setNegativeButton(t("screen.learningsettings.6da5f92abbec"),null).show()}
        }
    }
    override fun onPause(){if(::speech.isInitialized)speech.stop();super.onPause()}
    override fun onDestroy(){closed=true;if(::speech.isInitialized)speech.close();worker.execute{if(::repo.isInitialized)repo.close()};worker.shutdown();super.onDestroy()}
}
