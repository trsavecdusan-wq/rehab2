package com.rehab2

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.rehab2.data.RehabDatabase
import com.rehab2.settings.*
import org.json.JSONObject
import org.json.JSONArray

/** Protected catalog editor. Staging never writes until the full diff is confirmed. */
class SettingsCenterActivity:com.rehab2.settings.LocalizedActivity() {
    companion object {
        private data class Grant(val until:Long,val owner:String,val category:String?)
        private var grant:Grant?=null
        @Synchronized fun openAfterPin(c:Context,owner:String)=openCategoryAfterPin(c,owner,null)
        @Synchronized fun openCategoryAfterPin(c:Context,owner:String,category:String?){require(java.util.UUID.fromString(owner).toString()==owner);require(category==null||SettingsCatalog.all.any{it.category==category});grant=Grant(SystemClock.elapsedRealtime()+10000,owner,category);c.startActivity(Intent(c,SettingsCenterActivity::class.java))}
        @Synchronized private fun consume():Grant?{val g=grant;grant=null;return g?.takeIf{it.until>SystemClock.elapsedRealtime()}}
    }
    private var initialCategory:String?=null
    private lateinit var owner:String;private lateinit var store:SettingsStore;private lateinit var snapshot:SettingsStore.Snapshot
    private lateinit var root:LinearLayout;private lateinit var status:TextView
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val draft=linkedMapOf<String,String>();private var busy=false;private var closed=false
    private var pendingBytes:ByteArray?=null;private var templateImport=false
    private fun lang()=L10n.ui(this)
    private fun t(k:String)=L10n.text("ui.$k",lang())
    private fun message(value:String){if(!closed)Toast.makeText(this,value,Toast.LENGTH_LONG).show()}
    private val voiceQuestion=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        if(!closed&&com.rehab2.calls.CallNetwork.active==null&&result.resultCode==RESULT_OK){
            result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                ?.takeIf{it.isNotBlank()}?.let{help(it.take(500))}
        }
    }
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
        val bytes=pendingBytes;pendingBytes=null
        if(uri!=null&&bytes!=null)work({contentResolver.openOutputStream(uri,"wt")!!.use{it.write(bytes)}}){message(t("fileSaved"))}
    }
    private val importer=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)work({
            val bytes=contentResolver.openInputStream(uri)!!.use{input->val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);var count:Int
                while(input.read(buffer).also{count=it}!=-1){require(out.size()+count<=524288);out.write(buffer,0,count)};out.toByteArray()}
            SettingsCsv.preview(bytes,snapshot,templateImport)
        }){previewImport(it)}
    }
    override fun onCreate(state:Bundle?){super.onCreate(state);val access=consume()?:run{finish();return};owner=access.owner;initialCategory=access.category;L10n.init(this);store=SettingsStore(this,RehabDatabase(this));page("center");reload()}
    private fun dp(value:Int)=SettingsAppearance.dp(this,value)
    private fun page(title:String){
        val frame=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(SettingsAppearance.background);setPadding(dp(16),dp(8),dp(16),dp(8))}
        frame.addView(TextView(this).apply{text=t(title);textSize=24f;setPadding(0,dp(8),0,dp(8));SettingsAppearance.text(this,true)})
        // Navigation remains reachable while a long catalog/help/history is scrolled.
        frame.addView(Button(this).apply{text=t("back");contentDescription=t("back");SettingsAppearance.button(this);setOnClickListener{onBackPressed()}})
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,dp(4),0,dp(16))}
        frame.addView(ScrollView(this).apply{isFillViewport=true;addView(root)},LinearLayout.LayoutParams(-1,0,1f))
        setContentView(frame)
        status=TextView(this).apply{textSize=18f;SettingsAppearance.text(this)};root.addView(status)
    }
    private fun text(value:String,size:Float=18f){root.addView(TextView(this).apply{text=value;textSize=size;setPadding(0,dp(8),0,dp(8));SettingsAppearance.text(this,size>=21f)})}
    private fun button(label:String,category:String?=null,primary:Boolean=false,action:()->Unit){root.addView(Button(this).apply{text=label;SettingsAppearance.button(this,category,primary=primary);setOnClickListener{if(!busy)action()}})}
    private fun <T> work(run:()->T,done:(T)->Unit){if(busy||closed)return;busy=true
        worker.execute{val result=runCatching(run);runOnUiThread{busy=false;if(!closed)result.fold(done){e->message(if(e.message?.contains("CONFLICT")==true)t("conflict") else t("error"))}}}
    }
    private fun reload(){work({store.read(owner)}){snapshot=it;draft.clear();val category=initialCategory;initialCategory=null;if(category==null)home()else catalog(category)}}
    private fun chooseLanguage(title:String,current:String,done:(String)->Unit){val codes=L10n.supported();AlertDialog.Builder(this).setTitle(title)
        .setSingleChoiceItems(codes.map{L10n.text("ui.languageName",it)}.toTypedArray(),codes.indexOf(current)){dialog,i->dialog.dismiss();done(codes[i])}.setNegativeButton(t("cancel"),null).show()}
    private fun home(){page("center");text(t("scope"));text(t("applyNextSession"))
        button("? "+t("settingsHelp")){help()}
        button("🌐 "+t("interfaceLanguage")+": "+L10n.text("ui.languageName",lang())){chooseLanguage(t("interfaceLanguage"),lang()){L10n.setUi(this,it);home()}}
        button("🌐 "+t("professionalLanguage")+": "+L10n.text("ui.languageName",L10n.professional(this))){chooseLanguage(t("professionalLanguage"),L10n.professional(this)){L10n.setProfessional(this,it);home()}}
        button(t("professionalProfiles")){professionals()}
        button(L10n.uiText(this,"recovery.title")){startActivity(Intent(this,com.rehab2.RecoveryActivity::class.java))}
        button("✉ "+t("recipientLanguages")){recipients()}
        button("⚙ "+t("all")){catalog()}
        SettingsCatalog.all.map{it.category}.distinct().forEach{category->button("▦ "+SettingsCatalog.category(category,lang()),category){catalog(category)}}
        button("▤ "+t("export")){exports()};button("↶ "+t("history")){history()};button("◉ "+t("guide")){startGuide()}
        if(draft.isNotEmpty())button(t("save")){confirmSave()}
        button(t("reload")){if(draft.isEmpty())reload() else AlertDialog.Builder(this).setMessage(t("discard")).setPositiveButton(t("confirm")){_,_->reload()}.setNegativeButton(t("cancel"),null).show()}
    }
    private fun help(query:String=""){
        page("settingsHelp");text("REHAB "+BuildConfig.VERSION_NAME,21f);text(t("settingsHelpInfo"));button(t("menu")){home()}
        if(draft.isNotEmpty() && diff(draft).isNotBlank()){
            text(t("pendingChange"))
            button(t("save"),primary=true){confirmSave(after={help(query)})}
        }
        val question=EditText(this).apply{hint=t("settingsHelpQuestion");contentDescription=hint;minHeight=dp(64);maxLines=4
            isSaveEnabled=false
            if(android.os.Build.VERSION.SDK_INT>=26){
                importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO
                imeOptions=imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            }
            filters=arrayOf(android.text.InputFilter.LengthFilter(500));setText(query);setTextColor(SettingsAppearance.ink);setHintTextColor(SettingsAppearance.muted)}
        root.addView(question)
        button(t("settingsHelpFind"),primary=true){
            (getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)?.hideSoftInputFromWindow(question.windowToken,0)
            help(question.text.toString())
        }
        button(t("settingsHelpSpeak")){
            if(com.rehab2.calls.CallNetwork.active!=null){message(t("settingsHelpSpeechBusy"));return@button}
            AlertDialog.Builder(this).setMessage(t("settingsHelpSpeechNotice")).setPositiveButton(t("confirm")){_,_->
                if(com.rehab2.calls.CallNetwork.active!=null){message(t("settingsHelpSpeechBusy"));return@setPositiveButton}
                val intent=Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,lang())
                    .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,t("settingsHelpQuestion"))
                    .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS,1)
                try{voiceQuestion.launch(intent)}catch(_:android.content.ActivityNotFoundException){message(t("settingsHelpSpeechUnavailable"))}
                catch(_:SecurityException){message(t("settingsHelpSpeechUnavailable"))}
            }.setNegativeButton(t("cancel"),null).show()
        }
        val matches=SettingsHelp.search(query,lang());val fields=if(query.isBlank())emptyList()else SettingsHelp.settings(query,lang())
        if(matches.isEmpty()&&fields.isEmpty())text(t("settingsHelpUnknown"))
        matches.forEach{topic->button(topic.text("title",lang()),topic.category){helpTopic(topic,query)}}
        fields.forEach{spec->
            val pending=draft[spec.id]?.let{it!=spec.text(snapshot.values.get(spec.key))}==true
            button(spec.title.get(lang())+(if(pending)"\n"+t("pendingChange") else ""),spec.category,pending){
                edit(spec){help(query)}
            }
        }
    }
    private fun helpTopic(topic:SettingsHelp.Topic,query:String){
        page("settingsHelp");text(topic.text("title",lang()),22f);text(topic.text("body",lang()))
        button(t("settingsHelpReturn")){help(query)}
        button(t("settingsHelpOpen"),primary=true){when(topic.destination){
            SettingsHelp.Destination.CATALOG->catalog(topic.category)
            SettingsHelp.Destination.EXPORTS->exports()
            SettingsHelp.Destination.HISTORY->history()
            SettingsHelp.Destination.RECIPIENTS->recipients()
            SettingsHelp.Destination.GUIDE->startGuide()
            SettingsHelp.Destination.RECOVERY->startActivity(Intent(this,RecoveryActivity::class.java))
        }}
    }
    private fun recipients(){page("recipientLanguages");text(t("recipientHelp"));button(t("menu")){home()}
        val addresses=com.rehab2.aac.AacEmailRecipients.load(this).map{it.trim()}.filter{it.isNotBlank()}.distinct()
        if(addresses.isEmpty())text(t("none"))
        addresses.forEach{address->val current=L10n.recipient(this,address)?:L10n.professional(this)
            button(address+"\n"+L10n.text("ui.languageName",current)){chooseLanguage(t("recipientLanguage"),current){L10n.setRecipient(this,address,it);recipients()}}}
    }
    private fun professionals(){page("professionalProfiles");text(t("professionalProfilesHelp"));button(t("menu")){home()};button(t("localUser")){L10n.selectProfessional(this,"local");home()}
        L10n.professionals(this).forEach{p->button(p.getString("name")+" — "+t(p.getString("role"))){L10n.selectProfessional(this,p.getString("id"));home()}}
        button(t("addProfessional")){val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};val name=EditText(this).apply{hint=t("userName");filters=arrayOf(android.text.InputFilter.LengthFilter(100))};body.addView(name)
            val role=Spinner(this).apply{adapter=ArrayAdapter(this@SettingsCenterActivity,android.R.layout.simple_spinner_dropdown_item,listOf(t("therapist"),t("caregiver")))};body.addView(role)
            val dialog=AlertDialog.Builder(this).setTitle(t("addProfessional")).setView(body).setPositiveButton(t("confirm"),null).setNegativeButton(t("cancel"),null).create()
            dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{runCatching{L10n.createProfessional(this,name.text.toString(),if(role.selectedItemPosition==0)"therapist" else "caregiver",L10n.professional(this))}.onSuccess{dialog.dismiss();home()}.onFailure{message(t("error"))}}};dialog.show()}
    }
    private fun levelSuggestions(){
        if(snapshot.values.optBoolean("manual") || !snapshot.values.optBoolean("gamesEnabled"))return
        val panel=root
        val language=lang()
        val values=snapshot.values
        val output=TextView(this).apply{visibility=android.view.View.GONE;SettingsAppearance.text(this,true)}
        panel.addView(output)
        worker.execute{
            val rows=runCatching {
                val guide=com.rehab2.rehabilitation.PersonalGuide(store.db,owner)
                if(!guide.adaptation("games").enabled)return@execute
                val history=com.rehab2.rehabilitation.GuideExchange.evidence(store.db,owner)
                listOf("memory","sorting","garden","butterfly","bubbles").mapNotNull{kind->
                    val current=values.getInt(if(kind=="memory")"memoryPairs" else kind+"Level")
                    val next=com.rehab2.rehabilitation.GuideExchange.gameLevel(history,owner,kind,language,current)
                    if(next<=current)null else L10n.text("games.$kind.title",language)+"  "+current+" → "+next
                }
            }.getOrNull()?:return@execute
            runOnUiThread{
                if(!closed && panel===root && rows.isNotEmpty()){
                    output.text=L10n.text("workspace.games.levelProposal",language)+"\n"+rows.joinToString("\n")
                    output.visibility=android.view.View.VISIBLE
                }
            }
        }
    }
    private fun catalog(category:String?=null,initialQuery:String=""){page("all");button(t("menu")){home()};button(t("save"),primary=true){confirmSave()}
        category?.let{group->
            text(SettingsCatalog.category(group,lang()),22f)
            if(group=="games")levelSuggestions()
            SettingsHelp.topics.firstOrNull{it.category==group}?.let{topic->
                button("? "+topic.text("title",lang()),group){
                    AlertDialog.Builder(this).setTitle(topic.text("title",lang()))
                        .setMessage(topic.text("body",lang())).setPositiveButton(t("settingsHelpReturn"),null).show()
                }
            }
        }
        val search=EditText(this).apply{hint=t("search");contentDescription=t("search");isSingleLine=true;minHeight=dp(56);setTextColor(SettingsAppearance.ink);setHintTextColor(SettingsAppearance.muted)};root.addView(search)
        val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
        fun render(query:String){list.removeAllViews();val matches=SettingsCatalog.search(query,lang(),category)
            matches.forEach{s->
                val raw=draft[s.id]?:s.text(snapshot.values.get(s.key));val pending=raw!=s.text(snapshot.values.get(s.key))
                list.addView(Button(this).apply{contentDescription=s.title.get(lang());text=s.title.get(lang())+"\n"+SettingsReports.display(s,s.parse(raw),lang())+(if(pending)"\n"+t("pendingChange") else "");SettingsAppearance.button(this,s.category,pending);setOnClickListener{if(!busy)edit(s){catalog(category,search.text.toString())}}})}
            if(matches.isEmpty())list.addView(TextView(this).apply{text=t("noSearchResults");textSize=18f;setPadding(0,dp(12),0,dp(12));SettingsAppearance.text(this)})}
        search.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun afterTextChanged(e:android.text.Editable?){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){render(s.toString())}})
        if(initialQuery.isEmpty())render("") else search.setText(initialQuery)
    }
    private fun edit(s:SettingsCatalog.Spec,done:()->Unit){
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8)}
        body.addView(TextView(this).apply{text=s.help.get(lang())+"\n\n"+t("current")+": "+SettingsReports.display(s,snapshot.values.get(s.key),lang())+"\n"+t("default")+": "+SettingsReports.display(s,SettingsCatalog.defaults(this@SettingsCenterActivity,owner).get(s.key),lang())+"\n"+t("restoreHelp");textSize=18f})
        val raw=draft[s.id]?:s.text(snapshot.values.get(s.key));var read:()->String={raw}
        when(s.kind){
            SettingsCatalog.Kind.BOOLEAN->{val control=Switch(this).apply{text=s.title.get(lang());isChecked=raw=="true"};body.addView(control);read={control.isChecked.toString()}}
            SettingsCatalog.Kind.DATE->{val control=EditText(this).apply{hint=s.title.get(lang());contentDescription=s.title.get(lang());minHeight=64};body.addView(control)
                val field=CalendarDateField(this,control){lang()}.apply{pastOnly=true;setOriginal(raw)};read={field.value}}
            SettingsCatalog.Kind.ENUM->{val control=Spinner(this).apply{adapter=ArrayAdapter(this@SettingsCenterActivity,android.R.layout.simple_spinner_dropdown_item,s.choices.map{SettingsReports.display(s,it,lang())});setSelection(s.choices.indexOf(raw).coerceAtLeast(0))};body.addView(control);read={s.choices[control.selectedItemPosition]}}
            SettingsCatalog.Kind.SET->{val values=JSONArray(raw);val selected=(0 until values.length()).map{values.getString(it)}.toMutableSet();s.choices.forEach{choice->body.addView(CheckBox(this).apply{text=SettingsReports.choice(s,choice,lang());isChecked=choice in selected;setOnCheckedChangeListener{_,checked->if(checked)selected.add(choice) else selected.remove(choice)}})};read={JSONArray(s.choices.filter{it in selected}).toString()}}
            SettingsCatalog.Kind.ORDER->{val values=JSONArray(raw);val selected=(0 until values.length()).map{values.getString(it)}.toMutableList()
                val rows=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};body.addView(rows)
                fun render(){rows.removeAllViews();selected.forEachIndexed{i,id->
                    val label=SettingsReports.choice(s,id,lang())
                    rows.addView(LinearLayout(this).apply{
                        gravity=android.view.Gravity.CENTER_VERTICAL
                        addView(TextView(this@SettingsCenterActivity).apply{text=label;textSize=18f},LinearLayout.LayoutParams(0,-2,1f))
                        for(delta in listOf(-1,1))addView(Button(this@SettingsCenterActivity).apply{
                            text=if(delta<0)"↑" else "↓";contentDescription=label+" — "+t(if(delta<0)"orderUp" else "orderDown")
                            isEnabled=i+delta in selected.indices
                            setOnClickListener{java.util.Collections.swap(selected,i,i+delta);render()}
                        },LinearLayout.LayoutParams((64*resources.displayMetrics.density).toInt(),(64*resources.displayMetrics.density).toInt()))
                    })
                }};render();read={JSONArray(selected).toString()}}
            else->{val control=EditText(this).apply{setText(raw);isSingleLine=true;if(s.kind==SettingsCatalog.Kind.INTEGER)inputType=android.text.InputType.TYPE_CLASS_NUMBER};body.addView(control);read={control.text.toString()}}
        }
        val dialog=AlertDialog.Builder(this).setTitle(s.title.get(lang())).setView(ScrollView(this).apply{addView(body)}).setPositiveButton(t("confirm"),null).setNegativeButton(t("cancel"),null).create()
        body.addView(Button(this).apply{text=t("restore");isAllCaps=false;minHeight=64;setOnClickListener{draft[s.id]=s.text(SettingsCatalog.defaults(this@SettingsCenterActivity,owner).get(s.key));dialog.dismiss();done()}})
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{runCatching{s.parse(read())}.onSuccess{draft[s.id]=s.text(it);dialog.dismiss();done()}.onFailure{message(t("error"))}}};dialog.show()
    }
    private fun diff(values:Map<String,String>):String=values.mapNotNull{(id,value)->SettingsCatalog.byId[id]?.let{s->
        if(s.text(snapshot.values.get(s.key))==value)null else s.title.get(lang())+": "+SettingsReports.display(s,snapshot.values.get(s.key),lang())+" → "+SettingsReports.display(s,s.parse(value),lang())}}.joinToString("\n")
    private fun confirmSave(values:Map<String,String> = draft.toMap(),source:String="manual",after:()->Unit={home()}){
        val summary=diff(values);if(summary.isBlank()){message(t("noChanges"));after();return}
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8)};body.addView(TextView(this).apply{text=summary;textSize=18f});val reason=EditText(this).apply{hint=t("reason");filters=arrayOf(android.text.InputFilter.LengthFilter(1000))};body.addView(reason)
        AlertDialog.Builder(this).setTitle(t("save")).setView(ScrollView(this).apply{addView(body)}).setPositiveButton(t("confirm")){_,_->
            val revision=snapshot.revision;work({store.save(owner,revision,values,source,"local_pin",reason.text.toString());store.read(owner)}){snapshot=it;values.keys.forEach{draft.remove(it)};message(t("saved"));after()}
        }.setNegativeButton(t("cancel"),null).show()
    }
    private fun exports(){page("export");button(t("menu")){home()};text(t("exportPrivate"));text(t("csvRules"))
        button(t("pdfCurrent")){report()};button(t("csvExport")){prepareCsv(false)};button(t("csvImport")){templateImport=false;importer.launch(arrayOf("text/*","application/octet-stream"))}
        button(t("templateExport")){chooseTemplateFields()};button(t("templateImport")){templateImport=true;importer.launch(arrayOf("text/*","application/octet-stream"))}
        button(t("daily")){report(since=java.util.Calendar.getInstance().apply{set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)}.timeInMillis)}
        button(t("weekly")){report(since=System.currentTimeMillis()-7*86400000L)};button(t("comparison")){range()}
        button(t("mail")){AlertDialog.Builder(this).setMessage(t("mailUnavailable")).setPositiveButton(t("pdfCurrent")){_,_->report()}.setNegativeButton(t("cancel"),null).show()}
    }
    private fun chooseTemplateFields(){
        val selected=linkedSetOf<String>();var confirm:Button?=null
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        body.addView(TextView(this).apply{text=t("templateSelectionHelp");textSize=18f})
        SettingsCsv.templateSpecs().forEach{s->body.addView(CheckBox(this).apply{
            text=SettingsCatalog.category(s.category,lang())+" — "+s.title.get(lang());contentDescription=s.title.get(lang());textSize=18f;minHeight=dp(64)
            setOnCheckedChangeListener{_,checked->if(checked)selected.add(s.id)else selected.remove(s.id);confirm?.isEnabled=selected.isNotEmpty()}
        })}
        val dialog=AlertDialog.Builder(this).setTitle(t("templateSelection")).setView(ScrollView(this).apply{addView(body)})
            .setPositiveButton(t("confirm"),null).setNegativeButton(t("cancel"),null).create()
        dialog.setOnShowListener{confirm=dialog.getButton(AlertDialog.BUTTON_POSITIVE);confirm?.isEnabled=false
            confirm?.setOnClickListener{if(selected.isNotEmpty()){val ids=selected.toList();dialog.dismiss();prepareCsv(true,ids)}}}
        dialog.show()
    }
    private fun prepareCsv(template:Boolean,selected:List<String> = emptyList()){chooseLanguage(t("reportLanguage"),L10n.professional(this)){language->work({
        val current=store.read(owner);if(template)SettingsCsv.exportSelectedTemplate(current,language,selected)else SettingsCsv.export(current,language,false)
    }){pendingBytes=it;export.launch(if(template)"REHAB-template.csv" else "REHAB-settings.csv")}}}
    private fun previewImport(preview:SettingsCsv.Preview){page("importPreview");button(t("menu")){home()}
        text(t("changed")+": "+preview.changes.size+"\n"+t("unchanged")+": "+preview.unchanged+"\n"+t("invalid")+": "+preview.errors.size)
        if(preview.errors.isNotEmpty())text(preview.errors.joinToString("\n"))
        text(diff(preview.changes));if(preview.valid)button(t("confirm")){confirmSave(preview.changes,if(preview.template)"template" else "csv")}
    }
    private fun report(since:Long?=null,until:Long=System.currentTimeMillis()){
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8)}
        val languages=ReportLanguagePicker(this);body.addView(languages)
        val notes=EditText(this).apply{hint=t("reportNotes");filters=arrayOf(android.text.InputFilter.LengthFilter(2500))};body.addView(notes)
        AlertDialog.Builder(this).setTitle(t("report")).setView(ScrollView(this).apply{addView(body)}).setPositiveButton(t("confirm")){_,_->val code=languages.primary;val other=languages.secondary;val original=notes.text.toString()
            work({val current=store.read(owner);if(since==null)SettingsReports.currentInLanguages(this,store.db,current,code,other,original) else SettingsReports.changesInPeriod(this,store.db,current,store.history(owner).map{it.value},since,until,code,other,original)}){ReportPreviewActivity.open(this,it)}
        }.setNegativeButton(t("cancel"),null).show()
    }
    private fun range(){val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8)}
        val zone=java.util.TimeZone.getDefault()
        fun dateField(key:String,initial:Long):CalendarDateField {
            body.addView(TextView(this).apply{text=t(key)})
            val edit=EditText(this).apply{hint=t(key);contentDescription=t(key);minHeight=64;body.addView(this)}
            return CalendarDateField(this,edit){lang()}.apply{pastOnly=true;setOriginal(com.rehab2.patient.PatientDates.today(initial,zone))}
        }
        val first=dateField("from",java.util.Calendar.getInstance(zone).apply{add(java.util.Calendar.DAY_OF_MONTH,-7)}.timeInMillis)
        val last=dateField("to",System.currentTimeMillis())
        val dialog=AlertDialog.Builder(this).setTitle(t("comparison")).setView(body).setPositiveButton(t("confirm"),null).setNegativeButton(t("cancel"),null).create()
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{runCatching{
            val start=ReportDates.calendarDay(first.value,zone);val end=ReportDates.dayEnd(ReportDates.calendarDay(last.value,zone),zone);require(start<=end);start to end
        }.onSuccess{dialog.dismiss();report(it.first,it.second)}.onFailure{message(t("invalidDate"))}}};dialog.show()
    }
    private var historyFrom:Long?=null;private var historyUntil:Long?=null;private var historyCategory:String?=null
    private fun history(offset:Int=0){page("history");button(t("menu")){home()}
        button(t("historyPeriod")){historyPeriod()}
        button(t("historyCategory")+": "+(historyCategory?.let{SettingsCatalog.category(it,lang())}?:t("historyAllCategories"))){
            val categories=SettingsCatalog.all.map{it.category}.distinct()
            AlertDialog.Builder(this).setTitle(t("historyCategory")).setItems((listOf(t("historyAllCategories"))+categories.map{SettingsCatalog.category(it,lang())}).toTypedArray()){_,index->historyCategory=if(index==0)null else categories[index-1];history()}.setNegativeButton(t("cancel"),null).show()}
        if(historyFrom!=null)text(L10n.date(historyFrom!!,lang())+" — "+L10n.date(historyUntil!!,lang()))
        if(historyFrom!=null||historyCategory!=null)button(t("historyClearFilters")){historyFrom=null;historyUntil=null;historyCategory=null;history()}
        work({SettingsHistory.filter(store.history(owner).map{it.value},historyFrom,historyUntil,historyCategory)}){rows->
            if(rows.isEmpty())text(t("none"))
            rows.drop(offset).take(30).forEach{event->val source=event.getString("source")
                button(L10n.date(event.getLong("at"),lang())+"\n"+t("source.$source")+" · "+L10n.number(SettingsHistory.ids(event).size,lang())){historyEvent(event)}}
            if(offset>0)button(t("previous")){history((offset-30).coerceAtLeast(0))}
            if(offset+30<rows.size)button(t("next")){history(offset+30)}
        }
    }
    private fun historyPeriod(){val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8)};val zone=java.util.TimeZone.getDefault()
        fun field(key:String,value:Long):CalendarDateField{body.addView(TextView(this).apply{text=t(key)});val edit=EditText(this).apply{contentDescription=t(key);minHeight=64};body.addView(edit)
            return CalendarDateField(this,edit){lang()}.apply{pastOnly=true;setOriginal(com.rehab2.patient.PatientDates.today(value,zone))}}
        val first=field("from",historyFrom?:java.util.Calendar.getInstance(zone).apply{add(java.util.Calendar.DAY_OF_MONTH,-7)}.timeInMillis)
        val last=field("to",historyUntil?:System.currentTimeMillis())
        val dialog=AlertDialog.Builder(this).setTitle(t("historyPeriod")).setView(body).setPositiveButton(t("confirm"),null).setNegativeButton(t("cancel"),null).create()
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{runCatching{
            val from=ReportDates.calendarDay(first.value,zone);val until=ReportDates.dayEnd(ReportDates.calendarDay(last.value,zone),zone);require(from<=until);from to until
        }.onSuccess{(from,until)->historyFrom=from;historyUntil=until;dialog.dismiss();history()}.onFailure{message(t("invalidDate"))}}};dialog.show()
    }
    private fun historyEvent(event:JSONObject){page("historyDetail");button(t("history")){history()}
        text(L10n.date(event.getLong("at"),lang())+"\n"+t("source."+event.getString("source"))+"\n"+t("changeActor")+": "+t("unverifiedActor"))
        text(t("transaction")+": "+event.getString("transaction"),14f)
        val changes=event.getJSONArray("changes")
        for(i in 0 until changes.length()){val d=changes.getJSONObject(i);val s=SettingsCatalog.byId[d.getString("id")]?:continue
            text(s.title.get(lang()),20f);text(t("before")+": "+SettingsReports.display(s,d.get("before"),lang())+"\n"+t("after")+": "+SettingsReports.display(s,d.get("after"),lang()))}
        event.optString("reason").takeIf{it.isNotBlank()}?.let{text(t(if(event.optString("source")=="rollback")"restoredTransaction" else "original")+": "+it)}
        button(t("transactionPdf")){transactionPdf(event.getString("transaction"))}
        button(t("rollbackSelected")){if(draft.isNotEmpty())message(t("historyUnsaved"))else rollbackSelection(event)}
    }
    private fun rollbackSelection(event:JSONObject){work({store.read(owner)}){current->
        snapshot=current;val selected=linkedSetOf<String>();val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8)}
        body.addView(TextView(this).apply{text=t("rollbackSelectionHelp");textSize=18f})
        SettingsHistory.ids(event).forEach{id->val s=SettingsCatalog.byId[id]?:return@forEach
            val compatible=runCatching{SettingsHistory.rollbackPlan(event,current.values,listOf(id))}.isSuccess
            body.addView(CheckBox(this).apply{text=s.title.get(lang())+if(compatible)"" else " — "+t("conflict");contentDescription=s.title.get(lang());isEnabled=compatible;minHeight=64
                setOnCheckedChangeListener{_,checked->if(checked)selected.add(id)else selected.remove(id)}})}
        val dialog=AlertDialog.Builder(this).setTitle(t("rollbackSelected")).setView(ScrollView(this).apply{addView(body)}).setPositiveButton(t("confirm"),null).setNegativeButton(t("cancel"),null).create()
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            if(selected.isEmpty()){message(t("rollbackChoose"));return@setOnClickListener}
            val ids=selected.toList();val plan=runCatching{SettingsHistory.rollbackPlan(event,current.values,ids)}.getOrElse{message(t("conflict"));return@setOnClickListener}
            val diff=plan.entries.joinToString("\n\n"){(id,value)->val s=SettingsCatalog.byId.getValue(id);s.title.get(lang())+"\n"+SettingsReports.display(s,current.values.get(s.key),lang())+" → "+SettingsReports.display(s,s.parse(value),lang())}
            dialog.dismiss();val request=java.util.UUID.randomUUID().toString()
            AlertDialog.Builder(this).setTitle(t("rollbackSelected")).setMessage(diff).setPositiveButton(t("confirm")){_,_->
                work({store.rollbackSelected(owner,event.getString("transaction"),current.revision,ids,request);store.read(owner)}){snapshot=it;history()}
            }.setNegativeButton(t("cancel"),null).show()
        }};dialog.show()
    }}
    private fun transactionPdf(transaction:String){val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};val languages=ReportLanguagePicker(this);body.addView(languages)
        val original=CheckBox(this).apply{text=t("historyIncludeReason");isChecked=false};body.addView(original)
        AlertDialog.Builder(this).setTitle(t("transactionPdf")).setView(body).setPositiveButton(t("confirm")){_,_->val language=languages.primary;val secondary=languages.secondary;val include=original.isChecked
            work({val event=store.history(owner).first{it.value.getString("transaction")==transaction}.value;SettingsReports.transactionInLanguages(this,store.db,owner,event,language,secondary,include)}){ReportPreviewActivity.open(this,it)}
        }.setNegativeButton(t("cancel"),null).show()
    }
    private var review:SettingsReview?=null
    private fun startGuide(){
        if(draft.isNotEmpty()){AlertDialog.Builder(this).setMessage(t("discard")).setPositiveButton(t("confirm")){_,_->draft.clear();startGuide()}.setNegativeButton(t("cancel"),null).show();return}
        val reviewer=L10n.professionalId(this)
        work({Pair(SettingsReviewStore(store).load(owner,reviewer),store.read(owner))}){(loaded,current)->snapshot=current;review=loaded.progress
            if(loaded.reset)message(t("guideChanged"));if(loaded.progress.stopped)reviewSummary()else guide()}
    }
    private fun checkpointReview(index:Int,stopped:Boolean,done:()->Unit){val p=review?:return
        fun save(){work({SettingsReviewStore(store).checkpoint(p,index,stopped)}){review=it;draft.clear();done()}}
        if(draft.isEmpty())save() else AlertDialog.Builder(this).setMessage(t("discard")).setPositiveButton(t("confirm")){_,_->save()}.setNegativeButton(t("cancel"),null).show()
    }
    private fun advanceReview(skip:Boolean){val p=review?:return;val key=SettingsCatalog.all[p.index].id
        val values=if(skip)emptyMap() else draft[key]?.let{mapOf(key to it)}?:emptyMap()
        fun commit(reason:String){work({val next=SettingsReviewStore(store).advance(p,skip,values,reason);next to store.read(owner)}){(next,current)->review=next;snapshot=current;draft.clear();if(next.stopped)reviewSummary()else guide()}}
        val summary=diff(values)
        if(summary.isBlank()){if(skip&&draft.isNotEmpty())AlertDialog.Builder(this).setMessage(t("discard")).setPositiveButton(t("confirm")){_,_->commit("")}.setNegativeButton(t("cancel"),null).show() else commit("");return}
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,8,20,8)};body.addView(TextView(this).apply{text=summary;textSize=18f})
        val reason=EditText(this).apply{hint=t("reason");filters=arrayOf(android.text.InputFilter.LengthFilter(1000))};body.addView(reason)
        AlertDialog.Builder(this).setTitle(t("save")).setView(body).setPositiveButton(t("confirm")){_,_->commit(reason.text.toString())}.setNegativeButton(t("cancel"),null).show()
    }
    private fun guide(){val p=review?:return;page("guide");text(t("guideInfo"));val s=SettingsCatalog.all[p.index]
        root.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=SettingsCatalog.all.size;progress=p.reviewed.size+p.skipped.size;progressTintList=android.content.res.ColorStateList.valueOf(SettingsAppearance.accent(s.category));contentDescription=t("reviewReviewed")+": "+L10n.number(p.reviewed.size,lang())+", "+t("reviewSkipped")+": "+L10n.number(p.skipped.size,lang())},LinearLayout.LayoutParams(-1,dp(12)))
        text(L10n.number(p.index+1,lang())+" / "+L10n.number(SettingsCatalog.all.size,lang())+" — "+s.title.get(lang()),22f)
        text(s.help.get(lang()));text(t("current")+": "+SettingsReports.display(s,snapshot.values.get(s.key),lang()))
        text(t("default")+": "+SettingsReports.display(s,SettingsCatalog.defaults(this,owner).get(s.key),lang()))
        draft[s.id]?.let{text(t("new")+": "+SettingsReports.display(s,s.parse(it),lang()))}
        button(t("new")){edit(s){guide()}};button(t("next")){advanceReview(false)};button(t("skip")){advanceReview(true)}
        if(p.index>0)button(t("previous")){checkpointReview(p.index-1,false){guide()}}
        button(t("pause")){checkpointReview(p.index,false){home()}};button(t("finish")){checkpointReview(p.index,true){reviewSummary()}}
    }
    private fun reviewSummary(){val p=review?:return;page("reviewSummary")
        work({SettingsReviewReport.paragraphs(p,store.db.number(owner),store.history(owner).map{it.value},lang(),null)}){parts->
            parts.drop(2).forEach{text(it.text,if(it.bold)21f else 17f)}
            button(t("reviewResume")){checkpointReview(p.index,false){guide()}}
            button(t("reviewPdf")){reviewPdf()};button(t("menu")){home()}
        }
    }
    private fun reviewPdf(){val p=review?:return;val languages=ReportLanguagePicker(this)
        AlertDialog.Builder(this).setTitle(t("reviewPdf")).setView(languages).setPositiveButton(t("confirm")){_,_->val language=languages.primary;val secondary=languages.secondary
            work({val current=SettingsReviewStore(store).load(owner,p.reviewer);check(!current.reset&&current.progress==p){"REVIEW_CONFLICT"}
                ReportDocument.pdf(SettingsReviewReport.paragraphs(p,store.db.number(owner),store.history(owner).map{it.value},language,secondary),language,secondary)
            }){ReportPreviewActivity.open(this,it)}
        }.setNegativeButton(t("cancel"),null).show()
    }
    @Deprecated("Deprecated in Java") override fun onBackPressed(){if(busy)return;if(draft.isEmpty())finish() else AlertDialog.Builder(this).setMessage(t("discard")).setPositiveButton(t("confirm")){_,_->finish()}.setNegativeButton(t("cancel"),null).show()}
    override fun onDestroy(){closed=true;pendingBytes=null;worker.execute{if(::store.isInitialized)store.close()};worker.shutdown();super.onDestroy()}
}
