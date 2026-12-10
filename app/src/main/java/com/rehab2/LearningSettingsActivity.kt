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
class LearningSettingsActivity:AppCompatActivity() {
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
    private fun uk()=com.rehab2.aac.AacLanguageResolver.displayLanguage(this)=="uk"
    private fun t(sl:String,uk:String)=if(uk())uk else sl
    private val audioImport=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val item=audioItem;val language=audioLanguage
        if(uri!=null&&item!=null)work({
            val name="${UUID.randomUUID()}.audio";val file=java.io.File(repo.directory(owner),name)
            try {contentResolver.openInputStream(uri)!!.use{input->file.outputStream().use{out->val buffer=ByteArray(8192);var total=0;var n:Int
                while(input.read(buffer).also{n=it}!=-1){total+=n;require(total<=8*1024*1024);out.write(buffer,0,n)}}}
                val metadata=android.media.MediaMetadataRetriever();try{metadata.setDataSource(file.path);require((metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0) in 1..30000)}finally{metadata.release()}
                repo.write(owner,"content","audio_${item.id}_$language",JSONObject().put("module","learning_audio").put("file",name).put("language",language).put("explicitImport",true));Unit
            }catch(e:Exception){file.delete();throw e}
        }){status.text=t("Posnetek je shranjen samo na tej napravi. Izvirnik je ohranjen.","Запис збережено лише на цьому пристрої. Оригінал не змінено.")}
    }
    override fun onCreate(saved:Bundle?){super.onCreate(saved);owner=consume()?:run{finish();return};repo=LearningRepository(this)
        speech=LearningSpeech(this,owner,false){status.text=t("Lokalni govor ni na voljo. Uvozite posnetek ali namestite ustrezni glas Android.","Локальне мовлення недоступне. Додайте запис або відповідний голос Android.")}
        page(t("UČENJE — NASTAVITVE","НАВЧАННЯ — НАЛАШТУВАННЯ"));work({repo.settings(owner)}){data=it;menu()}
    }
    private fun page(title:String){screen++;root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)};setContentView(ScrollView(this).apply{addView(root)})
        button(t("NAZAJ","НАЗАД")){finish()};label(title);status=TextView(this).apply{textSize=18f};root.addView(status)}
    private fun label(text:String){root.addView(TextView(this).apply{this.text=text;textSize=20f;setPadding(0,12,0,8)})}
    private fun button(label:String,action:()->Unit){root.addView(Button(this).apply{text=label;minHeight=64;setOnClickListener{if(!busy)action()}})}
    private fun <T> work(run:()->T,done:(T)->Unit){if(busy||closed)return;busy=true;val token=screen;worker.execute{val r=runCatching(run);runOnUiThread{busy=false;if(!closed&&token==screen)r.fold(done){status.text=t("Dejanje ni uspelo. Preverite vnos, datoteko in prostor. Podatki niso prepisani.","Не вдалося виконати дію. Перевірте дані, файл і вільне місце. Дані не перезаписані.")}}}}
    private fun menu(){page(t("UČENJE — ZAŠČITENE NASTAVITVE","НАВЧАННЯ — ЗАХИЩЕНІ НАЛАШТУВАННЯ"))
        button(t("JEZIKI, STOPNJA IN DOSTOPNOST","МОВИ, РІВЕНЬ І ДОСТУПНІСТЬ")){settings()}
        button(t("DNEVNI PROGRAM IN INTERESI","ПРОГРАМА НА ДЕНЬ ТА ІНТЕРЕСИ")){plan()}
        button(t("OSEBNE FOTOGRAFIJE","ОСОБИСТІ ФОТОГРАФІЇ")){photos()}
        button(t("GOVOR IN POSNETKI","МОВЛЕННЯ ТА ЗАПИСИ")){audio()}
        button(t("REZULTATI IN OPAŽANJA","РЕЗУЛЬТАТИ ТА СПОСТЕРЕЖЕННЯ")){results()}
        button(t("POVRNI PREJŠNJE STOPNJE","ВІДНОВИТИ ПОПЕРЕДНІ РІВНІ")){work({repo.rollbackLevels(owner)}){status.text=t("Prejšnje stopnje obnovljene.","Попередні рівні відновлено.")}}
        label(t("Podatki ostanejo v isti zaščiteni terapevtski bazi. Statistika ni ocena zdravstvenega okrevanja.","Дані залишаються в тій самій захищеній базі. Статистика не є оцінкою медичного одужання."))
    }
    private fun choice(title:String,values:List<String>,selected:Int):Spinner {label(title);return Spinner(this).apply{adapter=ArrayAdapter(this@LearningSettingsActivity,android.R.layout.simple_spinner_dropdown_item,values);setSelection(selected.coerceIn(0,values.lastIndex));root.addView(this)}}
    private fun settings(){page(t("JEZIKI IN ZAHTEVNOST","МОВИ ТА СКЛАДНІСТЬ"));button(t("MENI","МЕНЮ")){menu()}
        val enabled=CheckBox(this).apply{text=t("Učenje omogočeno","Навчання дозволено");isChecked=data.optBoolean("enabled",true);root.addView(this)}
        val instructions=choice(t("Jezik navodil","Мова інструкцій"),listOf("Slovenščina","Українська"),if(data.getString("instructionLanguage")=="uk")1 else 0)
        val words=choice(t("Jezik učne besede in rezultatov","Мова слова та результатів"),listOf("Slovenščina","Українська"),if(data.getString("wordLanguage")=="uk")1 else 0)
        label(t("Jezik napisov in komunikacijskega govora ostaneta v pacientovem profilu.","Мови інтерфейсу та комунікаційного мовлення залишаються в профілі пацієнта."))
        val level=choice(t("Začetna stopnja / število možnosti","Початковий рівень / кількість варіантів"),(2..6).map{"$it"},data.getInt("level")-2)
        val maximum=choice(t("Največ možnosti","Максимальна кількість варіантів"),(2..6).map{"$it"},data.getInt("maximum")-2)
        val manual=CheckBox(this).apply{text=t("Stalna ročna stopnja (brez samodejnih predlogov)","Фіксований рівень (без автоматичних пропозицій)");isChecked=data.optBoolean("manual");root.addView(this)}
        val rounds=choice(t("Naloge v kratki aktivnosti","Завдань у короткій активності"),(1..10).map{"$it"},data.getInt("rounds")-1)
        val minutes=choice(t("Omejitev programa v minutah (brez časovne kazni)","Тривалість програми у хвилинах (без покарання за час)"),(1..60).map{"$it"},data.getInt("minutes")-1)
        val delayValues=listOf(0,300,600,1000,2000,3000)
        val delay=choice(t("Zaščita pred nenamernim dvojnim dotikom (ms)","Захист від випадкового подвійного дотику (мс)"),delayValues.map{"$it"},delayValues.indexOf(data.optInt("responseDelayMs",300)))
        val intervalValues=listOf(0,30,60,120,240)
        val interval=choice(t("Predlog ob odprtju učenja; najmanj minut med predlogi (0 = izključeno)","Пропозиція при відкритті навчання; інтервал у хвилинах (0 = вимкнено)"),intervalValues.map{"$it"},intervalValues.indexOf(data.optInt("suggestionMinutes")))
        label(t("Dovoljene učne vsebine","Дозволені навчальні матеріали"))
        val allowed=data.optJSONArray("allowed")?:JSONArray(LearningCatalog.categories)
        val permissions=LearningCatalog.categories.associateWith{id->CheckBox(this).apply{text=LearningCatalog.category(id,uk());isChecked=(0 until allowed.length()).any{allowed.optString(it)==id};root.addView(this)}}
        button(t("SHRANI","ЗБЕРЕГТИ")){val new=JSONObject(data.toString()).put("enabled",enabled.isChecked).put("instructionLanguage",if(instructions.selectedItemPosition==1)"uk" else "sl")
            .put("wordLanguage",if(words.selectedItemPosition==1)"uk" else "sl").put("level",level.selectedItemPosition+2).put("maximum",maximum.selectedItemPosition+2).put("manual",manual.isChecked)
            .put("rounds",rounds.selectedItemPosition+1).put("minutes",minutes.selectedItemPosition+1).put("responseDelayMs",delayValues[delay.selectedItemPosition]).put("suggestionMinutes",intervalValues[interval.selectedItemPosition])
            new.put("allowed",JSONArray(permissions.filterValues{it.isChecked}.keys.toList()))
            work({repo.saveSettings(owner,new)}){data=new;menu()}
        }
    }
    private fun plan(){page(t("DNEVNI PROGRAM","ПРОГРАМА НА ДЕНЬ"));button(t("MENI","МЕНЮ")){menu()}
        val allowed=data.optJSONArray("allowed")?:JSONArray(LearningCatalog.categories)
        val permitted=LearningCatalog.categories.filter{id->(0 until allowed.length()).any{allowed.optString(it)==id}}
        work({val history=repo.samples(owner);val counts=history.filter{it.language==data.getString("wordLanguage")&&it.outcome=="COMPLETED"}.groupBy{it.kind.substringBefore('_')};val available=permitted.filter{it!="personal"||repo.photos(owner).size>=2}
            val preferred=data.optJSONArray("preferred")?:JSONArray();LearningPolicy.plan(owner,data.getString("wordLanguage"),available,(0 until preferred.length()).map{preferred.getString(it)},6,history) to counts}){(suggested,counts)->
            label(t("Predlog: najprej izbrani cilji/interesi, nato najmanj vadene dovoljene vsebine v učnem jeziku. Število v oklepaju pomeni zaključene aktivnosti. Pacient vsako sprejme sam.","Спочатку цілі та інтереси, потім найменш практиковані дозволені теми мовою навчання. У дужках — завершені заняття. Пацієнт сам обирає кожне заняття."))
            val order=suggested.toMutableList();val selected=order.associateWith{true}.toMutableMap();val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
            fun render(){list.removeAllViews();order.forEachIndexed{i,id->list.addView(LinearLayout(this).apply{
                addView(CheckBox(this@LearningSettingsActivity).apply{text=LearningCatalog.category(id,uk())+" (${counts[id]?.size?:0})";isChecked=selected[id]==true;setOnCheckedChangeListener{_,v->selected[id]=v}},LinearLayout.LayoutParams(0,-2,1f))
                addView(Button(this@LearningSettingsActivity).apply{text="↑";isEnabled=i>0;setOnClickListener{java.util.Collections.swap(order,i,i-1);render()}})
            })}}
            render();button(t("DODAJ VRSTO NALOGE","ДОДАТИ ТИП ЗАВДАННЯ")){val others=permitted.filter{it !in order};AlertDialog.Builder(this).setItems(others.map{LearningCatalog.category(it,uk())}.toTypedArray()){_,i->order.add(others[i]);selected[others[i]]=true;render()}.show()}
            button(t("POTRDI ZA DANES","ПІДТВЕРДИТИ НА СЬОГОДНІ")){val chosen=order.filter{selected[it]==true};if(chosen.isEmpty())return@button
                val date=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT).format(java.util.Date())
                work({repo.write(owner,"state","learning_plan",JSONObject().put("date",date).put("approved",true).put("items",JSONArray(chosen)).put("minutes",data.getInt("minutes")).put("reason","CAREGIVER_REVIEWED_INTERESTS_AND_AVAILABLE_CONTENT"))}){status.text=t("Program potrjen. Pacient ga lahko zavrne ali odloži.","Програму підтверджено. Пацієнт може відмовитися або відкласти.")}}
            button(t("SHRANI IZBRANO KOT INTERESE / CILJE","ЗБЕРЕГТИ ОБРАНЕ ЯК ІНТЕРЕСИ / ЦІЛІ")){data.put("preferred",JSONArray(order.filter{selected[it]==true}));work({repo.saveSettings(owner,data)}){menu()}}
            button(t("PREKLIČI DANAŠNJI PROGRAM","СКАСУВАТИ ПРОГРАМУ НА СЬОГОДНІ")){work({repo.write(owner,"state","learning_plan",JSONObject().put("approved",false))}){menu()}}
        }
    }
    private fun photos(){page(t("OSEBNE FOTOGRAFIJE","ОСОБИСТІ ФОТОГРАФІЇ"));button(t("MENI","МЕНЮ")){menu()}
        button(t("DODAJ IZ ZASEBNE GALERIJE","ДОДАТИ З ПРИВАТНОЇ ГАЛЕРЕЇ")){
            val files=com.rehab2.camera.PatientGallery.folder(this,owner).listFiles().orEmpty().filter{it.extension=="jpg"}.sortedByDescending{it.lastModified()}
            if(files.isEmpty()){status.text=t("Najprej posnemite fotografijo z ogledalom.","Спочатку зробіть фото в дзеркалі.");return@button}
            AlertDialog.Builder(this).setItems(files.map{java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.lastModified()))}.toTypedArray()){_,index->
                val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};val sl=EditText(this).apply{hint="Slovenski pojem";body.addView(this)};val uk=EditText(this).apply{hint="Українське слово";body.addView(this)}
                val ref=Spinner(this).apply{adapter=ArrayAdapter(this@LearningSettingsActivity,android.R.layout.simple_spinner_dropdown_item,LearningCatalog.objects.map{it.word(if(uk())"uk" else "sl")});body.addView(this)}
                AlertDialog.Builder(this).setTitle(t("Preverite oba napisa in ustrezni predmet","Перевірте обидва слова та предмет")).setView(body).setPositiveButton(t("DODAJ","ДОДАТИ")){_,_->
                    work({repo.addPhoto(owner,files[index],sl.text.toString(),uk.text.toString(),LearningCatalog.objects[ref.selectedItemPosition].id)}){photos()}
                }.setNegativeButton(t("NAZAJ","НАЗАД"),null).show()
            }.setNegativeButton(t("NAZAJ","НАЗАД"),null).show()
        }
        work({repo.photos(owner)}){list->list.forEach{item->button(item.value.optString(if(uk())"uk" else "sl")){
            AlertDialog.Builder(this).setMessage(t("Odstranim iz učnih nalog? Izvirna fotografija ostane v galeriji.","Вилучити із завдань? Оригінал залишиться в галереї.")).setPositiveButton(t("ODSTRANI","ВИЛУЧИТИ")){_,_->work({repo.removePhoto(owner,item.id)}){photos()}}.setNegativeButton(t("NAZAJ","НАЗАД"),null).show()
        }}}
    }
    private fun audio(){page(t("GOVOR IN POSNETKI","МОВЛЕННЯ ТА ЗАПИСИ"));button(t("MENI","МЕНЮ")){speech.stop();menu()}
        val source=choice(t("Vir govora","Джерело мовлення"),listOf(t("Obstoječi sintetizirani / lokalni glas","Синтезоване / локальне мовлення"),t("Dodan lokalni posnetek","Доданий локальний запис"),t("Izrecno dodan glas znane osebe","Доданий голос знайомої людини")),listOf("synth","recording","familiar").indexOf(data.optString("source","synth")))
        val voiceNames=listOf("")+speech.voices();val voices=choice(t("Lokalni glas (prazno = privzeti)","Локальний голос (порожнє = типовий)"),voiceNames,voiceNames.indexOf(data.optString("voice")))
        button(t("SHRANI VIR IN GLAS","ЗБЕРЕГТИ ДЖЕРЕЛО ТА ГОЛОС")){data.put("source",listOf("synth","recording","familiar")[source.selectedItemPosition]).put("voice",voiceNames[voices.selectedItemPosition]);work({repo.saveSettings(owner,data)}){status.text=t("Shranjeno. Komunikacijski govor ni spremenjen.","Збережено. Комунікаційне мовлення не змінено.")}}
        work({repo.photos(owner)}){p->val personal=p.map{LearningCatalog.Item(it.id,it.value.getString("sl"),it.value.getString("uk"))};val all=LearningCatalog.categories.flatMap{LearningCatalog.items(it,data.getString("wordLanguage"),personal)}.distinctBy{it.id}
            all.forEach{item->button(item.word(data.getString("wordLanguage"))){val lang=data.getString("wordLanguage")
                AlertDialog.Builder(this).setItems(arrayOf(t("POSLUŠAJ SINTETIZIRANO","СЛУХАТИ СИНТЕЗОВАНЕ"),t("POSLUŠAJ POSNETEK","СЛУХАТИ ЗАПИС"),t("DODAJ / ZAMENJAJ POSNETEK","ДОДАТИ / ЗАМІНИТИ ЗАПИС"))){_,i->when(i){
                    0->speech.play(item.word(lang),lang,data.optString("voice"))
                    1->work({repo.recording(owner,item.id,lang)?.let{repo.file(owner,it.getString("file"))}}){speech.play(item.word(lang),lang,"",it,true)}
                    2->{audioItem=item;audioLanguage=lang;audioImport.launch(arrayOf("audio/*"))}
                }}.show()
            }}
        }
        label(t("Dodan posnetek se ne pošilja v oblak. Največ 30 sekund in 8 MiB. Za nov jezik ga dodajte posebej.","Додані записи не надсилаються в хмару. До 30 секунд і 8 МіБ. Для іншої мови додайте окремий запис."))
    }
    private fun results(){page(t("UČNI REZULTATI","РЕЗУЛЬТАТИ НАВЧАННЯ"));button(t("MENI","МЕНЮ")){menu()}
        work({repo.results(owner) to repo.db.list(owner,"observation").filter{it.value.optString("module")=="learning"}}){(records,observations)->
            label(t("Izvedene aktivnosti:","Виконані заняття:")+" "+records.count{it.value.optString("outcome")=="COMPLETED"})
            val filter=EditText(this).apply{hint=t("Filter: datum, vrsta, sl/uk, stopnja, pomoč","Фільтр: дата, тип, sl/uk, рівень, допомога")};root.addView(filter)
            val list=TextView(this).apply{textSize=18f};root.addView(list)
            val rows=records.map{r->val v=r.value;val date=java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.ROOT).format(java.util.Date(v.optLong("at")))
                "$date • ${v.optString("exercise")} • ${v.optString("language")} • ${t("stopnja","рівень")} ${v.optInt("level")}\n${t("Pravilno / napačno / pomoč / ponovitve","Правильно / неправильно / допомога / повтори")}: ${v.optInt("correct")} / ${v.optInt("incorrect")} / ${v.optInt("help")} / ${v.optInt("repeats")} • ${v.optLong("durationMs")/1000}s • ${v.optString("outcome")}"}
            fun show(q:String){list.text=rows.filter{it.contains(q,true)}.joinToString("\n\n").ifBlank{t("Zapisov še ni.","Записів ще немає.")}}
            filter.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){show(s.toString())};override fun afterTextChanged(e:android.text.Editable?){}});show("")
            observations.forEach{label(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.value.optLong("at")))+"\n"+it.value.optString("text"))}
            button(t("DODAJ STROKOVNO OPAŽANJE","ДОДАТИ СПОСТЕРЕЖЕННЯ ФАХІВЦЯ")){val field=EditText(this);AlertDialog.Builder(this).setTitle(t("Zasebno opažanje","Приватне спостереження")).setView(field).setPositiveButton(t("SHRANI","ЗБЕРЕГТИ")){_,_->val text=field.text.toString().take(4000);work({repo.write(owner,"observation",UUID.randomUUID().toString(),JSONObject().put("module","learning").put("at",System.currentTimeMillis()).put("text",text))}){status.text=t("Opažanje shranjeno v zaščiteni evidenci.","Спостереження збережено в захищених записах.")}}.setNegativeButton(t("NAZAJ","НАЗАД"),null).show()}
        }
    }
    override fun onPause(){if(::speech.isInitialized)speech.stop();super.onPause()}
    override fun onDestroy(){closed=true;if(::speech.isInitialized)speech.close();worker.execute{if(::repo.isInitialized)repo.close()};worker.shutdown();super.onDestroy()}
}
