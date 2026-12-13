package com.rehab2

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.AacPatientImages
import com.rehab2.data.ProtectedEnvelope
import com.rehab2.data.RehabDatabase
import org.json.JSONObject
import java.util.UUID

/** Local protected clinician workspace. No remote role is inferred from this UI or from a call invitation. */
class TherapyActivity:com.rehab2.settings.LocalizedActivity() {
    companion object {
        private var grantUntil=0L
        @Synchronized fun openAfterPin(c:Context){grantUntil=SystemClock.elapsedRealtime()+10000;c.startActivity(Intent(c,TherapyActivity::class.java))}
        @Synchronized private fun consume():Boolean {val ok=grantUntil>SystemClock.elapsedRealtime();grantUntil=0;return ok}
    }
    private fun t(key:String)=com.rehab2.settings.L10n.text(key,com.rehab2.settings.L10n.professional(this))
    private fun stateLabel(value:String)=when(value){"active"->t("screen.therapy.b830e24a863f");"complete"->t("screen.therapy.8f7855ef6825");else->value}
    private fun tr(value:String)=value
    private lateinit var db:RehabDatabase
    private lateinit var root:LinearLayout
    private lateinit var status:TextView
    private var selected=""
    private var busy=false
    private var closed=false
    private var archived=false
    private val ageHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private var ageView:TextView?=null
    private var ageBirth=""
    private var refreshCalendarView:(()->Unit)?=null
    private val refreshAge=object:Runnable {
        override fun run() {
            val language=com.rehab2.settings.L10n.professional(this@TherapyActivity)
            val age=com.rehab2.patient.PatientDates.age(ageBirth)
            ageView?.text=t("patient.ageCalculated")+": "+(age?.let{com.rehab2.settings.L10n.quantity("patient.years",it.toLong(),language)}?:t("ui.unknown"))
            refreshCalendarView?.invoke()
            ageHandler.postDelayed(this,60000)
        }
    }
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var pendingExport:ByteArray?=null
    private var pendingPassword:CharArray?=null
    private var importOwner=""
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val bytes=pendingExport;pendingExport=null
        if(uri!=null&&bytes!=null)work({contentResolver.openOutputStream(uri,"wt")!!.use{it.write(bytes)};t("screen.therapy.369b30cd05c2")}){status.text=tr(it)}
    }
    private val importer=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val password=pendingPassword;pendingPassword=null;val owner=importOwner
        if(uri==null||password==null){password?.fill('\u0000');return@registerForActivityResult}
        work({try {
            val bytes=contentResolver.openInputStream(uri)!!.use {input->
                val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);var count:Int
                while(input.read(buffer).also{count=it}!=-1){check(out.size()+count<=ProtectedEnvelope.LIMIT+49);out.write(buffer,0,count)};out.toByteArray()
            }
            val snapshot=JSONObject(String(ProtectedEnvelope.restore(password,bytes),Charsets.UTF_8))
            check(snapshot.getString("patient")==owner){"PATIENT_MISMATCH"}
            db.restore(snapshot);t("screen.therapy.fc27dbb412b8")
        }finally{password.fill('\u0000')}}){renderPatient(it)}
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        if(!consume()){finish();return}
        if(android.os.Build.VERSION.SDK_INT<26){setContentView(TextView(this).apply{text=com.rehab2.settings.L10n.uiText(this@TherapyActivity, "clinical.androidMinimum")});return}
        db=RehabDatabase(this);selected=AacPatientImages.store(this).currentPatientId();renderPatient()
    }
    private fun title(value:String){root.addView(TextView(this).apply{
        text=tr(value);textSize=22f;com.rehab2.ui.RehabDesign.text(this,true)
        val pad=com.rehab2.ui.RehabDesign.dp(context,8);setPadding(pad,pad,pad,pad)
    })}
    private fun button(value:String,action:()->Unit){root.addView(Button(this).apply{
        text=tr(value);contentDescription=tr(value);com.rehab2.ui.RehabDesign.button(this)
        setOnClickListener{if(!busy)action()}
    })}
    private fun page(label:String){
        ageView=null;refreshCalendarView=null
        val padding=com.rehab2.ui.RehabDesign.dp(this,12)
        val frame=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;setPadding(padding,padding,padding,padding)
            setBackgroundColor(com.rehab2.ui.RehabDesign.background)
        }
        frame.addView(Button(this).apply{
            text=t("ui.back");contentDescription=text;com.rehab2.ui.RehabDesign.button(this)
            setOnClickListener{finish()}
        })
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        frame.addView(ScrollView(this).apply{addView(root)},LinearLayout.LayoutParams(-1,0,1f))
        setContentView(frame);title(label)
        status=TextView(this).apply{textSize=18f;com.rehab2.ui.RehabDesign.text(this)};root.addView(status)
    }
    private fun <T> work(run:()->T,done:(T)->Unit) {
        if(busy||closed)return;busy=true;status.text=tr(t("screen.therapy.3cd3d804d60a"))
        worker.execute {val result=runCatching(run);runOnUiThread {
            busy=false;if(!closed)result.fold(done){status.text=tr(t("screen.therapy.1e8a6261d3a7"))}
        }}
    }
    private fun state(owner:String)=db.list(owner,"state").firstOrNull{it.id=="patient"}
    private fun name(owner:String):String {val p=com.rehab2.patient.ProfileDocument.read(this,owner);return listOf(p.optString("firstName"),p.optString("lastName")).filter{it.isNotBlank()}.joinToString(" ").ifBlank{t("screen.therapy.bce32160106a")}}
    private fun renderPatient(info:String="") {
        page(t("screen.therapy.b0e68101a167"))
        val owner=selected
        work({Triple(name(owner),db.number(owner),state(owner)?.value?.optBoolean("archived")==true)}) {data->
            title("${data.first} • ${t("screen.therapy.e196f26d5de3")} ${data.second}")
            status.text=tr(info)
            button(t("overview.title")){overview()}
            ageBirth=com.rehab2.patient.ProfileDocument.read(this,owner).optString("birthDate")
            ageView=TextView(this).apply {
                textSize=20f;setPadding(8,20,8,20)
                setOnClickListener {AlertDialog.Builder(this@TherapyActivity).setTitle(t("patient.ageCalculated")).setMessage(t("patient.ageHelp")).setPositiveButton(t("ui.back"),null).show()}
            }.also{root.addView(it)}
            ageHandler.removeCallbacks(refreshAge);refreshAge.run()
            button(t("screen.therapy.b64dacc6e634")){patients()}
            button(t("screen.therapy.227a170571cc")){editPatient(null)}
            button(t("screen.therapy.e006e6d0bc85")){editPatient(owner)}
            button(if(data.third)t("screen.therapy.7e3a8aab14c4") else t("screen.therapy.be3c3a111de7")) {
                work({db.atomic {
                    check(db.list(owner,"session").none{it.value.optString("state")=="active"})
                    check(db.list(owner,"period").none{it.value.optString("state")=="active"})
                    val old=state(owner);db.put(owner,"state","patient",old?.revision?:0,(old?.value?:JSONObject()).put("archived",!data.third));Unit
                }}){renderPatient(t("screen.therapy.be230c1e5763"))}
            }
            if(!data.third)button(t("therapy.add")){editCourse(null)}
            button(t("screen.therapy.30dc56d1d847")){periods()}
            button(t("patient.timeline")){timeline()}
            button(t("rehab.courses")){rehabilitation()}
            button(com.rehab2.settings.L10n.text("ui.center",com.rehab2.settings.L10n.ui(this))){SettingsCenterActivity.openAfterPin(this,owner)}
            button(t("screen.therapy.7f90df2f62fa")){LearningSettingsActivity.openAfterPin(this,owner)}
            button(t("screen.therapy.a1d45b49a51f")){password(false)}
            button(t("screen.therapy.334ac026a1c5")){password(true)}
            title(t("screen.therapy.0636390d6204"))
        }
    }
    private fun patients() {
        page(if(archived)t("screen.therapy.78ac98a4d252") else t("screen.therapy.f98e89d17935"))
        val search=EditText(this).apply{hint=tr(t("screen.therapy.b58476dccc8e"))};root.addView(search)
        val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
        button(if(archived)t("screen.therapy.e7ae5c5be53a") else t("screen.therapy.664a07fc0d45")){archived=!archived;patients()}
        work({AacPatientImages.profiles(this).listPatients().filter{(state(it)?.value?.optBoolean("archived")==true)==archived}.map{Triple(it,name(it),db.number(it))}}){items->
            fun display(filter:String){list.removeAllViews();items.filter{"${it.second} ${it.third}".contains(filter,true)}.forEach{item->list.addView(Button(this).apply{text="${item.second} • ${item.third}";setOnClickListener{selected=item.first;renderPatient()}})}}
            search.addTextChangedListener(object:android.text.TextWatcher {override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){display(s.toString())};override fun afterTextChanged(e:android.text.Editable?){}})
            status.text=tr(t("screen.therapy.0818e39951d3"));display("")
        }
    }
    private fun input(label:String,current:String="",done:(String)->Unit) {
        val edit=EditText(this).apply{setText(current)}
        AlertDialog.Builder(this).setTitle(tr(label)).setView(edit).setPositiveButton(tr(t("screen.therapy.a3d10ceb9091"))){_,_->done(edit.text.toString().trim())}.setNegativeButton(tr(t("screen.therapy.6da5f92abbec")),null).show()
    }
    private fun editPatient(owner:String?) {
        work({if(owner==null)JSONObject() else com.rehab2.patient.ProfileDocument.read(this,owner)}){p->
            val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            fun field(h:String,k:String)=EditText(this).apply{hint=tr(h);setText(p.optString(k));body.addView(this)}
            val first=field(t("screen.therapy.749dfe8f0d28"),"firstName");val last=field(t("screen.therapy.4a8f0b3d5a77"),"lastName");val dob=field(t("screen.therapy.86df32c32f1c"),"birthDate")
            val dateField=com.rehab2.settings.CalendarDateField(this,dob) {com.rehab2.settings.L10n.professional(this)}.apply {setOriginal(p.optString("birthDate"))}
            dateField.pastOnly=true
            val calculated=TextView(this).apply{textSize=18f;body.addView(this)}
            dateField.changed={calculated.text=t("patient.ageCalculated")+": "+(com.rehab2.patient.PatientDates.age(dateField.value)?.let{
                com.rehab2.settings.L10n.quantity("patient.years",it.toLong(),com.rehab2.settings.L10n.professional(this))}?:t("ui.unknown"))}
            dateField.changed()
            AlertDialog.Builder(this).setTitle(tr(t("screen.therapy.50a459bc1dd0"))).setView(body).setPositiveButton(tr(t("screen.therapy.a3d10ceb9091"))){_,_->
                val birth=dateField.value
                if(birth!=p.optString("birthDate")&&birth.isNotEmpty()&&!com.rehab2.patient.PatientDates.validBirthDate(birth)) {
                    status.text=t("patient.invalidBirthDate");return@setPositiveButton
                }
                work({
                    fun change(j:JSONObject){j.put("firstName",first.text.toString().trim().take(100)).put("lastName",last.text.toString().trim().take(100)).put("birthDate",birth)}
                    if(owner==null){val j=JSONObject();change(j);selected=AacPatientImages.profiles(this).createPatient(j.toString().toByteArray(Charsets.UTF_8))}
                    else com.rehab2.patient.ProfileDocument.update(this,owner,false,::change)
                    db.number(selected);Unit
                }){renderPatient()}
            }.setNegativeButton(tr(t("screen.therapy.6da5f92abbec")),null).show()
        }
    }
    private fun periods() {
        page(t("screen.therapy.30dc56d1d847"));val owner=selected
        button(t("screen.therapy.50a459bc1dd0")){renderPatient()}
        work({therapyPeriods(owner)}){items->status.text=if(items.isEmpty())tr(t("screen.therapy.a48b131c617f")) else ""
            items.reversed().forEach{period->
                val value=period.value
                if(value.optString("module")==com.rehab2.patient.TherapyCourseStore.MODULE)
                    button(t("therapy.type."+value.getString("type"))+" • "+com.rehab2.settings.L10n.calendarDate(value.getString("startDate"),com.rehab2.settings.L10n.professional(this))+"\n"+value.getString("provider")+
                        if(value.optBoolean("archived"))" • "+t("patient.eventCsv.archived") else ""){course(period.id)}
                else button("${date(value.optLong("start"))} • ${stateLabel(value.optString("state"))} • ${com.rehab2.settings.L10n.number(value.optInt("plannedDays"),com.rehab2.settings.L10n.professional(this))} ${t("screen.therapy.325dcebd5cbf")}"){period(period.id)}
            }
        }
    }
    private fun editCourse(record:RehabDatabase.Record?) {
        val owner=selected;val value=record?.value?:JSONObject();val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        body.addView(TextView(this).apply{text=t("therapy.type")})
        val types=com.rehab2.patient.TherapyCourseStore.types
        val type=Spinner(this).apply{adapter=ArrayAdapter(this@TherapyActivity,android.R.layout.simple_spinner_dropdown_item,types.map{t("therapy.type.$it")});setSelection(types.indexOf(value.optString("type","other")));body.addView(this)}
        fun date(key:String,original:String,parent:LinearLayout=body,past:Boolean=true):com.rehab2.settings.CalendarDateField {
            val edit=EditText(this).apply{hint=t(key);contentDescription=t(key);parent.addView(this)}
            return com.rehab2.settings.CalendarDateField(this,edit){com.rehab2.settings.L10n.professional(this)}.apply{pastOnly=past;setOriginal(original)}
        }
        val start=date("therapy.start",value.optString("startDate"));val planned=date("therapy.plannedEnd",value.optString("plannedEndDate"),past=false)
        val end=date("therapy.end",value.optString("endDate"))
        fun original(key:String,field:String,limit:Int)=EditText(this).apply{hint=t(key);contentDescription=t(key);filters=arrayOf(android.text.InputFilter.LengthFilter(limit));setText(value.optString(field));body.addView(this)}
        val provider=original("therapy.provider","provider",200);val goals=original("therapy.goals","goals",4000);val notes=original("patient.eventField.notes","notes",4000)
        body.addView(TextView(this).apply{text=t("rehab.pauseHelp")})
        val pauses=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;body.addView(this)}
        val fields=mutableListOf<Pair<com.rehab2.settings.CalendarDateField,com.rehab2.settings.CalendarDateField>>()
        fun addPause(a:String="",b:String="") {
            if(fields.size>=100)return
            val row=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;pauses.addView(this)}
            val pair=date("rehab.pauseStart",a,row) to date("rehab.pauseEnd",b,row);fields.add(pair)
            row.addView(Button(this).apply{text=t("rehab.removePause");setOnClickListener{fields.remove(pair);pauses.removeView(row)}})
        }
        val existing=value.optJSONArray("pauses")?:org.json.JSONArray()
        for(i in 0 until existing.length()){val p=existing.getJSONObject(i);addPause(p.getString("start"),p.getString("end"))}
        body.addView(Button(this).apply{text=t("rehab.addPause");contentDescription=t("rehab.addPause");setOnClickListener{addPause()}})
        val archive=CheckBox(this).apply{text=t("patient.archiveEvent");isChecked=value.optBoolean("archived");body.addView(this)}
        val error=TextView(this).apply{body.addView(this)}
        val dialog=AlertDialog.Builder(this).setTitle(t(if(record==null)"therapy.add" else "therapy.edit")).setView(ScrollView(this).apply{addView(body)})
            .setPositiveButton(t("screen.therapy.a3d10ceb9091"),null).setNegativeButton(t("ui.back"),null).create()
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(busy)return@setOnClickListener
            val source=JSONObject().put("startDate",start.value).put("endDate",end.value).put("plannedEndDate",planned.value).put("type",types[type.selectedItemPosition])
                .put("provider",provider.text.toString()).put("goals",goals.text.toString()).put("notes",notes.text.toString()).put("archived",archive.isChecked)
                .put("pauses",org.json.JSONArray().also{p->fields.forEach{p.put(JSONObject().put("start",it.first.value).put("end",it.second.value))}})
            if(runCatching{com.rehab2.patient.TherapyCourseStore.validated(source,com.rehab2.patient.PatientDates.today())}.isFailure){error.text=t("therapy.invalid");return@setOnClickListener}
            val id=record?.id?:UUID.randomUUID().toString();busy=true;dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
            worker.execute {
                val result=runCatching{com.rehab2.patient.TherapyCourseStore(this,db).save(owner,id,record?.revision?:0,source,UUID.randomUUID().toString(),"local_pin")}
                runOnUiThread{busy=false;if(!closed)result.fold({dialog.dismiss();course(id)}){error.text=t("patient.eventSaveFailed");dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=true}}
            }
        }};dialog.show()
    }
    private fun course(id:String) {
        page(t("therapy.courses"));val owner=selected
        button(t("screen.therapy.04614f1af043")){periods()}
        work({Pair(com.rehab2.patient.TherapyCourseStore(this,db).list(owner).first{it.id==id},db.list(owner,"session").filter{it.value.optString("period")==id})}){(record,visits)->
            val value=record.value;val code=com.rehab2.settings.L10n.professional(this)
            title(t("therapy.type."+value.getString("type")));title(value.getString("provider"))
            if(value.getString("goals").isNotEmpty())title(t("therapy.goals")+": "+value.getString("goals"))
            val edit=EditText(this).apply{hint=t("patient.referenceDate");root.addView(this)}
            val reference=com.rehab2.settings.CalendarDateField(this,edit){code}.apply{pastOnly=true;setOriginal(value.getString("endDate"))}
            val summary=TextView(this).apply{textSize=18f;setPadding(12,16,12,16);setBackgroundColor(android.graphics.Color.rgb(226,237,248));root.addView(this)}
            fun display() {val at=reference.value.ifEmpty{com.rehab2.patient.PatientDates.today()}
                val metrics=com.rehab2.patient.TherapyCourseStore.metrics(id,value,visits,at,java.util.TimeZone.getDefault())
                summary.text=t("patient.referenceDate")+": "+com.rehab2.settings.L10n.calendarDate(at,code)+"\n"+
                    com.rehab2.settings.TherapyCourseReports.summary(metrics,code).joinToString("\n"){t(it.first)+": "+it.second}
            }
            reference.changed={display()};refreshCalendarView={display()};display()
            button("? "+t("rehab.duration")){AlertDialog.Builder(this).setTitle(t("therapy.courses")).setMessage(t("therapy.help")).setPositiveButton(t("ui.back"),null).show()}
            val active=visits.firstOrNull{it.value.optString("state")=="active"}
            if(active!=null)button(t("screen.therapy.0dd26f880865")) {
                val at=System.currentTimeMillis();val elapsed=SystemClock.elapsedRealtime();val bootCount=boot()
                val notes=EditText(this).apply{hint=t("patient.eventField.notes");filters=arrayOf(android.text.InputFilter.LengthFilter(4000))}
                AlertDialog.Builder(this).setTitle(t("screen.therapy.930d0147fe87")).setView(notes).setNegativeButton(t("ui.back"),null)
                    .setPositiveButton(t("screen.therapy.a3d10ceb9091")){_,_->val original=notes.text.toString()
                        work({com.rehab2.patient.TherapyCourseStore(this,db).finishVisit(owner,active.id,active.revision,original,at,elapsed,bootCount,"local_pin")}){course(id)}}.show()
            }else if(com.rehab2.patient.TherapyCourseStore.canStart(value,com.rehab2.patient.PatientDates.today()))button(t("screen.therapy.9a6dc6717c2c")) {
                work({com.rehab2.patient.TherapyCourseStore(this,db).startVisit(owner,id,UUID.randomUUID().toString(),System.currentTimeMillis(),SystemClock.elapsedRealtime(),boot(),"local_pin")}){course(id)}
            }else title(t("therapy.paused"))
            if(active==null)button(t("therapy.edit")){editCourse(record)}
            button(t("patient.eventHistory")){courseHistory(id)}
            button(t("ui.report")){courseReport(record,visits,reference.value.ifEmpty{com.rehab2.patient.PatientDates.today()})}
            title(t("therapy.visitHistory"))
            if(visits.isEmpty())title(t("therapy.noVisits"))
            visits.forEach{title(date(it.value.getLong("start"))+" • "+stateLabel(it.value.getString("state")))}
        }
    }
    private fun courseHistory(id:String) {
        page(t("patient.eventHistory"));val owner=selected;button(t("therapy.courses")){course(id)}
        work({com.rehab2.patient.TherapyCourseStore(this,db).history(owner,id)}){records->
            records.forEach{record->val value=record.value;title(date(value.getLong("at")));title(t("patient.localActor"))
                for((source,key) in listOf(value.optJSONObject("before") to "rehab.before",value.getJSONObject("after") to "rehab.after"))if(source!=null) {
                    title(t(key));title(t("therapy.type."+source.getString("type")))
                    for((field,label) in listOf("startDate" to "therapy.start","endDate" to "therapy.end","plannedEndDate" to "therapy.plannedEnd"))
                        title(t(label)+": "+if(source.getString(field).isEmpty())t("ui.unknown") else com.rehab2.settings.L10n.calendarDate(source.getString(field),com.rehab2.settings.L10n.professional(this)))
                    for((field,label) in listOf("provider" to "therapy.provider","goals" to "therapy.goals","notes" to "patient.eventField.notes"))if(source.getString(field).isNotEmpty())title(t(label)+": "+source.getString(field))
                    val pauses=source.getJSONArray("pauses");for(i in 0 until pauses.length()){val p=pauses.getJSONObject(i);title(t("rehab.paused")+": "+com.rehab2.settings.L10n.calendarDate(p.getString("start"),com.rehab2.settings.L10n.professional(this))+" → "+if(p.getString("end").isEmpty())t("rehab.ongoing") else com.rehab2.settings.L10n.calendarDate(p.getString("end"),com.rehab2.settings.L10n.professional(this)))}
                    title(t("patient.eventCsv.archived")+": "+t(if(source.getBoolean("archived"))"value.yes" else "value.no"))
                }
            }
        }
    }
    private fun courseReport(record:RehabDatabase.Record,visits:List<RehabDatabase.Record>,reference:String) {
        val owner=selected;val language=com.rehab2.settings.L10n.professional(this);val zone=java.util.TimeZone.getDefault()
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        val languages=com.rehab2.settings.ReportLanguagePicker(this,language);body.addView(languages)
        val originals=CheckBox(this).apply{text=t("patient.includeEventOriginals");body.addView(this)}
        AlertDialog.Builder(this).setTitle(t("therapy.courses")).setView(ScrollView(this).apply{addView(body)})
            .setPositiveButton(t("clinical.pdf")){_,_->val code=languages.primary;val secondary=languages.secondary;val source=originals.isChecked
                work({com.rehab2.settings.TherapyCourseReports.pdf(db.number(owner),record,visits,code,secondary,reference,source,zone)}){ReportPreviewActivity.open(this,it,language)}}
            .setNeutralButton(t("clinical.csv")){_,_->val code=languages.primary;val source=originals.isChecked
                work({com.rehab2.settings.TherapyCourseReports.csv(db.number(owner),record,visits,code,reference,source,zone)}){pendingExport=it;export.launch("REHAB-therapy-course.csv")}}
            .setNegativeButton(t("ui.back"),null).show()
    }
    private fun overview() {
        page(t("overview.title"));val owner=selected;val language=com.rehab2.settings.L10n.professional(this)
        button(t("screen.therapy.50a459bc1dd0")){renderPatient()}
        button("? "+t("overview.title")){AlertDialog.Builder(this).setTitle(t("overview.title")).setMessage(t("overview.help")+"\n\n"+t("overview.usageUnknown")).setPositiveButton(t("ui.back"),null).show()}
        work({com.rehab2.patient.PatientOverview.source(owner,db.snapshot(owner),com.rehab2.patient.ProfileDocument.read(this,owner).optString("birthDate"))}){source->
            fun field(key:String)=com.rehab2.settings.CalendarDateField(this,EditText(this).apply{hint=t(key);contentDescription=t(key);root.addView(this)}){language}.apply{pastOnly=true}
            val reference=field("patient.referenceDate");val from=field("overview.from")
            val categories=listOf("")+com.rehab2.patient.PatientOverview.categories
            val category=Spinner(this).apply{contentDescription=t("overview.csv.category");adapter=ArrayAdapter(this@TherapyActivity,android.R.layout.simple_spinner_dropdown_item,
                categories.map{t(if(it.isEmpty())"overview.allCategories" else "overview.category.$it")});root.addView(this)}
            val archive=CheckBox(this).apply{text=t("patient.showArchived");root.addView(this)}
            val summary=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;root.addView(this)}
            val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            var current:com.rehab2.patient.PatientOverview.View?=null;var count=40;var request=0L
            fun color(cat:String)=when(cat){"health"->0xfffce9e7.toInt();"rehabilitation"->0xffe6f4ea.toInt();"therapy"->0xffe3eefb.toInt();"activity"->0xfffff2d9.toInt();else->0xffeeebf7.toInt()}
            fun card(parent:LinearLayout,textValue:String,cat:String,help:String?=null) {
                parent.addView(TextView(this).apply{text=textValue;textSize=18f;setTextColor(android.graphics.Color.BLACK);setPadding(18,18,18,18);setBackgroundColor(color(cat))
                    layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=10}
                    if(help!=null){contentDescription=textValue+". "+t("overview.helpButton");isClickable=true;isFocusable=true;setOnClickListener{AlertDialog.Builder(this@TherapyActivity).setMessage(t(help)).setPositiveButton(t("ui.back"),null).show()}}})
            }
            fun renderEntries() {
                list.removeAllViews();val view=current?:return
                if(view.entries.isEmpty())card(list,t("overview.empty"),"")
                for(entry in view.entries.take(count)) {
                    var entryText="● "+com.rehab2.settings.PatientOverviewReports.date(entry,language)+"\n"+t("overview.category."+entry.category)+"\n"+com.rehab2.settings.PatientOverviewReports.title(entry,language)
                    if(entry.archived)entryText+="\n"+t("patient.eventCsv.archived")
                    if(entry.category=="health")entryText+="\n"+com.rehab2.settings.L10n.measure(com.rehab2.patient.PatientDates.daysBetween(entry.date,view.reference)?:0,"days",language)
                    if(entry.sourceKind=="session"||entry.actualMs!=null)entryText+="\n"+(entry.actualMs?.let{com.rehab2.settings.L10n.measure(it/1000,"s",language)}?:t("clinical.unconfirmed"))
                    card(list,entryText,entry.category,"overview.help")
                    if(entry.sourceKind=="result"&&entry.title.startsWith("games."))list.addView(Button(this).apply{text=t("gameReport.detail");isAllCaps=false;minHeight=64;setOnClickListener{
                        val game=com.rehab2.settings.GameReports.rows(source,view).firstOrNull{it.id==entry.sourceId}
                        val detail=if(game==null)t("gameReport.historyUnknown") else com.rehab2.settings.GameReports.summary(game,language,java.util.TimeZone.getTimeZone(view.zone)).joinToString("\n"){t(it.first)+": "+it.second}
                        AlertDialog.Builder(this@TherapyActivity).setTitle(t(entry.title)).setMessage(detail+"\n\n"+t("gameReport.meaning")).setPositiveButton(t("ui.back"),null).show()
                    }})
                    if(entry.originals.isNotEmpty())list.addView(Button(this).apply{text=t("ui.original");contentDescription=text;isAllCaps=false;minHeight=64;setOnClickListener {
                        AlertDialog.Builder(this@TherapyActivity).setTitle(t("ui.original")).setMessage(entry.originals.joinToString("\n\n"){t(it.first)+": "+it.second}).setPositiveButton(t("ui.back"),null).show()
                    }})
                    if(entry.sourceKind=="result"&&entry.title=="drawing.title")list.addView(Button(this).apply{text=t("drawingReport.detail");isAllCaps=false;minHeight=64;setOnClickListener{
                        val drawing=com.rehab2.settings.DrawingReports.rows(source,view).firstOrNull{it.id==entry.sourceId}
                        val detail=if(drawing==null)t("gameReport.historyUnknown") else com.rehab2.settings.DrawingReports.summary(drawing,language,java.util.TimeZone.getTimeZone(view.zone)).joinToString("\n"){t(it.first)+": "+it.second}
                        AlertDialog.Builder(this@TherapyActivity).setTitle(t("drawingReport.title")).setMessage(detail+"\n\n"+t("drawing.meaning")).setPositiveButton(t("ui.back"),null).show()
                    }})
                }
                if(view.entries.size>count)list.addView(Button(this).apply{text=t("overview.more");contentDescription=text;isAllCaps=false;minHeight=64;setOnClickListener{count+=40;renderEntries()}})
            }
            fun display() {
                val ticket=++request;val at=reference.value.ifEmpty{com.rehab2.patient.PatientDates.today()};val first=from.value;val cat=categories[category.selectedItemPosition];val archived=archive.isChecked
                if(com.rehab2.patient.PatientDates.parse(at)==null||(first.isNotEmpty()&&com.rehab2.patient.PatientDates.daysBetween(first,at)==null)){current=null;summary.removeAllViews();list.removeAllViews();status.text=t("overview.invalidRange");return}
                // Large timelines are projected away from the UI; obsolete filter completions cannot repaint a newer screen.
                current=null;status.text=t("screen.therapy.3cd3d804d60a")
                val parent=root;worker.execute{val result=runCatching{com.rehab2.patient.PatientOverview.view(source,at,first,cat,archived,java.util.TimeZone.getDefault())}
                    runOnUiThread{if(!closed&&root===parent&&ticket==request)result.fold({view->
                        current=view;count=40;summary.removeAllViews();status.text=t("patient.referenceDate")+": "+com.rehab2.settings.L10n.calendarDate(at,language)
                        com.rehab2.settings.PatientOverviewReports.summary(view,language,true).forEach{(key,value)->card(summary,t(key)+": "+value,if(key=="overview.rehabilitationUnion")"rehabilitation" else "activity",if(key=="patient.ageAtReference")"patient.ageHelp" else "overview.help")}
                        for(course in view.courses){val v=course.record.value
                            card(summary,t("therapy.type."+v.getString("type"))+" • "+com.rehab2.settings.L10n.calendarDate(v.getString("startDate"),language)+"\n"+
                                com.rehab2.settings.TherapyCourseReports.summary(course.metrics,language).joinToString("\n"){t(it.first)+": "+it.second},"therapy","therapy.help")
                            if(v.optString("goals").isNotEmpty())card(summary,t("therapy.goals")+" • "+t("ui.original")+": "+v.getString("goals"),"therapy")
                        }
                        if(view.invalidSources>0)card(summary,t("overview.invalidSources")+": "+com.rehab2.settings.L10n.number(view.invalidSources,language),"")
                        renderEntries()
                    }){current=null;status.text=t("screen.therapy.1e8a6261d3a7")}}
                }
            }
            button(t("overview.export")){current?.let{overviewReport(source,it)}}
            button(t("overview.refresh")){overview()}
            title(t("overview.timeline"));root.addView(list)
            reference.changed={display()};from.changed={display()};archive.setOnCheckedChangeListener{_,_->display()}
            category.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p:android.widget.AdapterView<*>?,v:android.view.View?,position:Int,id:Long){display()}
                override fun onNothingSelected(p:android.widget.AdapterView<*>?){}
            }
            refreshCalendarView={display()};display()
        }
    }
    private fun overviewReport(source:com.rehab2.patient.PatientOverview.Source,view:com.rehab2.patient.PatientOverview.View) {
        val language=com.rehab2.settings.L10n.professional(this)
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        val languages=com.rehab2.settings.ReportLanguagePicker(this,language);body.addView(languages)
        val originals=CheckBox(this).apply{text=t("patient.includeEventOriginals");body.addView(this)}
        val age=CheckBox(this).apply{text=t("overview.includeAge");body.addView(this)}
        val compare=com.rehab2.settings.CalendarDateField(this,EditText(this).apply{hint=t("overview.compareDate");contentDescription=t("overview.compareDate");body.addView(this)}){language}.apply{pastOnly=true}
        val usageCsv=Button(this).apply{text=t("usage.exportCsv");minHeight=64;body.addView(this)}
        val gamesCsv=Button(this).apply{text=t("gameReport.exportCsv");minHeight=64;body.addView(this)}
        val drawingCsv=Button(this).apply{text=t("drawingReport.exportCsv");minHeight=64;body.addView(this)}
        val error=TextView(this).apply{body.addView(this)}
        val dialog=AlertDialog.Builder(this).setTitle(t("overview.export")).setView(ScrollView(this).apply{addView(body)})
            .setPositiveButton(t("clinical.pdf"),null).setNeutralButton(t("clinical.csv"),null).setNegativeButton(t("ui.back"),null).create()
        dialog.setOnShowListener {
            drawingCsv.setOnClickListener {
                if(busy)return@setOnClickListener
                val code=languages.primary;dialog.dismiss()
                work({com.rehab2.settings.DrawingReports.csv(source,view,code)}){pendingExport=it;export.launch("REHAB-drawing.csv")}
            }
            gamesCsv.setOnClickListener {
                if(busy)return@setOnClickListener
                val code=languages.primary;dialog.dismiss()
                work({com.rehab2.settings.GameReports.csv(source,view,code)}){pendingExport=it;export.launch("REHAB-games.csv")}
            }
            usageCsv.setOnClickListener {
                if(busy)return@setOnClickListener
                val code=languages.primary;dialog.dismiss()
                work({com.rehab2.settings.PatientUsageReports.csv(source,view,code)}){pendingExport=it;export.launch("REHAB-usage.csv")}
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if(busy)return@setOnClickListener
                val at=compare.value;if(at.isNotEmpty()&&com.rehab2.patient.PatientDates.daysBetween(at,view.reference)==null){error.text=t("overview.invalidRange");return@setOnClickListener}
                val code=languages.primary;val secondary=languages.secondary;val include=originals.isChecked;val includeAge=age.isChecked;dialog.dismiss()
                work({val earlier=at.takeIf{it.isNotEmpty()}?.let{com.rehab2.patient.PatientOverview.view(source,it,"","",view.includeArchived,java.util.TimeZone.getTimeZone(view.zone))}
                    com.rehab2.settings.PatientOverviewReports.pdf(source,view,earlier,code,secondary,include,includeAge)}){ReportPreviewActivity.open(this,it,language)}
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                if(busy)return@setOnClickListener
                val code=languages.primary;val include=originals.isChecked;dialog.dismiss()
                work({com.rehab2.settings.PatientOverviewReports.csv(source,view,code,include)}){pendingExport=it;export.launch("REHAB-timeline.csv")}
            }
        };dialog.show()
    }
    private fun therapyPeriods(owner:String)=db.list(owner,"period").filter{it.value.optString("module")!=com.rehab2.patient.RehabilitationStore.MODULE}
    private fun rehabilitation() {
        page(t("rehab.courses"));val owner=selected
        button(t("screen.therapy.50a459bc1dd0")){renderPatient()}
        button(t("rehab.add")){editRehabilitation(null)}
        button(t("patient.eventHistory")){rehabilitationHistory()}
        button("? "+t("rehab.duration")){AlertDialog.Builder(this).setTitle(t("rehab.duration")).setMessage(t("rehab.help")).setPositiveButton(t("ui.back"),null).show()}
        val referenceEdit=EditText(this).apply{hint=t("patient.referenceDate");root.addView(this)}
        val reference=com.rehab2.settings.CalendarDateField(this,referenceEdit){com.rehab2.settings.L10n.professional(this)}.apply{pastOnly=true}
        val archived=CheckBox(this).apply{text=t("patient.showArchived");root.addView(this)}
        val summary=TextView(this).apply{textSize=20f;root.addView(this)}
        val cards=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;root.addView(this)}
        work({com.rehab2.patient.RehabilitationStore(this,db).list(owner)}){records->
            var displayed:List<RehabDatabase.Record> = emptyList()
            button(t("ui.report")){rehabilitationReport(owner,displayed,reference.value.ifEmpty{com.rehab2.patient.PatientDates.today()})}
            fun display() {
                val code=com.rehab2.settings.L10n.professional(this);val at=reference.value.ifEmpty{com.rehab2.patient.PatientDates.today()}
                val rows=records.filter{(archived.isChecked||!it.value.optBoolean("archived"))&&it.value.optString("startDate")<=at}
                displayed=rows
                cards.removeAllViews()
                summary.text=t("patient.referenceDate")+": "+com.rehab2.settings.L10n.calendarDate(at,code)+"\n"+t("rehab.totalActive")+": "+
                    com.rehab2.settings.L10n.measure(com.rehab2.patient.RehabilitationStore.totalActive(rows,at),"days",code)
                status.text=if(rows.isEmpty())t("rehab.empty") else t("rehab.shortHelp")
                rows.forEach {record->
                    val v=record.value;val duration=com.rehab2.patient.RehabilitationStore.duration(v,at)
                    fun days(n:Long)=com.rehab2.settings.L10n.measure(n,"days",code)
                    cards.addView(Button(this).apply {
                        isAllCaps=false;gravity=android.view.Gravity.START;minHeight=100;setPadding(24,18,24,18)
                        setTextColor(android.graphics.Color.WHITE);backgroundTintList=android.content.res.ColorStateList.valueOf(android.graphics.Color.rgb(53,92,55))
                        text=com.rehab2.settings.L10n.calendarDate(v.getString("startDate"),code)+" → "+(v.optString("endDate").takeIf{it.isNotEmpty()}?.let{com.rehab2.settings.L10n.calendarDate(it,code)}?:t("rehab.ongoing"))+"\n"+
                            t("rehab.duration")+": "+days(duration.elapsed)+" • "+t("rehab.active")+": "+days(duration.active)+" • "+t("rehab.paused")+": "+days(duration.paused)+
                            (duration.sinceEnd?.let{"\n"+t("rehab.sinceEnd")+": "+days(it)}?:"")+"\n"+v.optString("provider")+
                            (if(v.optBoolean("archived"))"\n"+t("patient.eventCsv.archived") else "")
                        setOnClickListener{if(!busy)editRehabilitation(record)}
                    })
                }
            }
            archived.setOnCheckedChangeListener{_,_->display()};reference.changed={display()};refreshCalendarView={display()};display()
        }
    }
    private fun rehabilitationReport(owner:String,records:List<RehabDatabase.Record>,reference:String) {
        val language=com.rehab2.settings.L10n.professional(this)
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        val languages=com.rehab2.settings.ReportLanguagePicker(this,language);body.addView(languages)
        val originals=CheckBox(this).apply{text=t("patient.includeEventOriginals");body.addView(this)}
        AlertDialog.Builder(this).setTitle(t("rehab.courses")).setView(ScrollView(this).apply{addView(body)})
            .setPositiveButton(t("clinical.pdf")){_,_->val code=languages.primary;val secondary=languages.secondary;val source=originals.isChecked
                work({com.rehab2.settings.RehabilitationReports.pdf(db.number(owner),records,code,secondary,reference,source)}){ReportPreviewActivity.open(this,it,language)}}
            .setNeutralButton(t("clinical.csv")){_,_->val code=languages.primary;val source=originals.isChecked
                work({com.rehab2.settings.RehabilitationReports.csv(db.number(owner),records,code,reference,source)}){pendingExport=it;export.launch("REHAB-rehabilitation.csv")}}
            .setNegativeButton(t("ui.back"),null).show()
    }
    private fun editRehabilitation(record:RehabDatabase.Record?) {
        val owner=selected;val value=record?.value?:JSONObject();val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        fun date(key:String,original:String,parent:LinearLayout=body):com.rehab2.settings.CalendarDateField {
            val edit=EditText(this).apply{hint=t(key);parent.addView(this)}
            return com.rehab2.settings.CalendarDateField(this,edit){com.rehab2.settings.L10n.professional(this)}.apply{pastOnly=true;setOriginal(original)}
        }
        val start=date("rehab.start",value.optString("startDate"));val end=date("rehab.end",value.optString("endDate"))
        val provider=EditText(this).apply{hint=t("patient.eventField.provider");setText(value.optString("provider"));filters=arrayOf(android.text.InputFilter.LengthFilter(200));body.addView(this)}
        val notes=EditText(this).apply{hint=t("patient.eventField.notes");setText(value.optString("notes"));filters=arrayOf(android.text.InputFilter.LengthFilter(4000));body.addView(this)}
        body.addView(TextView(this).apply{text=t("rehab.pauseHelp");textSize=16f})
        val pauses=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;body.addView(this)}
        val fields=mutableListOf<Pair<com.rehab2.settings.CalendarDateField,com.rehab2.settings.CalendarDateField>>()
        fun addPause(from:String="",until:String="") {
            if(fields.size>=100)return
            val row=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;pauses.addView(this)}
            val a=date("rehab.pauseStart",from,row);val b=date("rehab.pauseEnd",until,row);val pair=a to b;fields.add(pair)
            row.addView(Button(this).apply{text=t("rehab.removePause");setOnClickListener{fields.remove(pair);pauses.removeView(row)}})
        }
        val existing=value.optJSONArray("pauses")?:org.json.JSONArray()
        for(i in 0 until existing.length()){val pause=existing.getJSONObject(i);addPause(pause.getString("start"),pause.getString("end"))}
        body.addView(Button(this).apply{text=t("rehab.addPause");setOnClickListener{addPause()}})
        val archived=CheckBox(this).apply{text=t("patient.archiveEvent");isChecked=value.optBoolean("archived");body.addView(this)}
        val error=TextView(this).apply{textSize=16f;body.addView(this)}
        val dialog=AlertDialog.Builder(this).setTitle(t(if(record==null)"rehab.add" else "rehab.edit"))
            .setView(ScrollView(this).apply{addView(body)}).setPositiveButton(t("screen.therapy.a3d10ceb9091"),null).setNegativeButton(t("ui.back"),null).create()
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(busy)return@setOnClickListener
            val pausesJson=org.json.JSONArray();fields.forEach{pausesJson.put(JSONObject().put("start",it.first.value).put("end",it.second.value))}
            val source=JSONObject().put("startDate",start.value).put("endDate",end.value).put("pauses",pausesJson).put("provider",provider.text.toString()).put("notes",notes.text.toString()).put("archived",archived.isChecked)
            if(runCatching{com.rehab2.patient.RehabilitationStore.validated(source,com.rehab2.patient.PatientDates.today())}.isFailure){error.text=t("rehab.invalid");return@setOnClickListener}
            busy=true;dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
            worker.execute {
                val result=runCatching{com.rehab2.patient.RehabilitationStore(this,db).save(owner,record?.id?.removePrefix("rehab_")?:UUID.randomUUID().toString(),record?.revision?:0,source,UUID.randomUUID().toString(),"local_pin")}
                runOnUiThread {busy=false;if(!closed)result.fold({dialog.dismiss();rehabilitation()}){error.text=t("patient.eventSaveFailed");dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=true}}
            }
        }};dialog.show()
    }
    private fun rehabilitationHistory() {
        page(t("patient.eventHistory"));val owner=selected;button(t("rehab.courses")){rehabilitation()}
        work({com.rehab2.patient.RehabilitationStore(this,db).history(owner)}){records->
            if(records.isEmpty())status.text=t("patient.noEvents")
            records.forEach {record->
                val v=record.value;title(date(v.getLong("at")));title(t("patient.localActor"))
                for((source,key) in listOf(v.optJSONObject("before") to "rehab.before",v.getJSONObject("after") to "rehab.after")) {
                    if(source==null)continue
                    title(t(key));val code=com.rehab2.settings.L10n.professional(this)
                    fun day(value:String)=if(value.isEmpty())t("rehab.ongoing") else com.rehab2.settings.L10n.calendarDate(value,code)
                    title(t("rehab.start")+": "+day(source.getString("startDate"))+" → "+t("rehab.end")+": "+day(source.getString("endDate")))
                    val pauses=source.getJSONArray("pauses")
                    for(i in 0 until pauses.length()){val p=pauses.getJSONObject(i);title(t("rehab.paused")+": "+day(p.getString("start"))+" → "+day(p.getString("end")))}
                    title(t("patient.eventCsv.archived")+": "+t(if(source.getBoolean("archived"))"value.yes" else "value.no"))
                    for(field in listOf("provider","notes"))if(source.optString(field).isNotEmpty())title(t("patient.eventField.$field")+": "+source.getString(field))
                }
            }
        }
    }
    private fun timeline() {
        page(t("patient.timeline"));val owner=selected
        button(t("ui.back")){renderPatient()}
        button(t("patient.addEvent")){editEvent(null)}
        button(t("patient.eventHistory")){eventHistory()}
        val filter=Spinner(this);val types=listOf("")+com.rehab2.patient.PatientEventStore.types
        filter.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,types.map{if(it.isEmpty())t("patient.allEvents") else t("patient.eventType.$it")});root.addView(filter)
        val includeArchived=CheckBox(this).apply{text=t("patient.showArchived")};root.addView(includeArchived)
        val dates=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL};root.addView(dates)
        fun range(key:String):com.rehab2.settings.CalendarDateField {
            val edit=EditText(this).apply{hint=t(key)};dates.addView(edit,LinearLayout.LayoutParams(0,-2,1f))
            return com.rehab2.settings.CalendarDateField(this,edit){com.rehab2.settings.L10n.professional(this)}
        }
        val from=range("patient.fromDate");val until=range("patient.untilDate")
        val cards=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(cards)
        work({com.rehab2.patient.PatientEventStore(this,db).list(owner)}){records->
            var displayed:List<RehabDatabase.Record> = emptyList()
            button(t("ui.report")){eventReport(owner,displayed,until.value.ifEmpty{com.rehab2.patient.PatientDates.today()})}
            fun display() {
                cards.removeAllViews()
                displayed=emptyList()
                if(from.value.isNotEmpty()&&until.value.isNotEmpty()&&com.rehab2.patient.PatientDates.daysBetween(from.value,until.value)==null){status.text=t("patient.invalidPeriod");return}
                val type=types[filter.selectedItemPosition]
                val matches=records.filter{(type.isEmpty()||it.value.optString("type")==type)&&
                    (includeArchived.isChecked||!it.value.optBoolean("archived"))&&
                    (from.value.isEmpty()||it.value.optString("date")>=from.value)&&(until.value.isEmpty()||it.value.optString("date")<=until.value)}
                displayed=matches
                status.text=if(matches.isEmpty())t("patient.noEvents") else t("patient.eventPrivacy")
                matches.forEach {record->
                    val value=record.value;val code=com.rehab2.settings.L10n.professional(this)
                    val date=value.optString("date");val elapsed=com.rehab2.patient.PatientDates.daysBetween(date,com.rehab2.patient.PatientDates.today())
                    cards.addView(Button(this).apply {
                        isAllCaps=false;gravity=android.view.Gravity.START;minHeight=100;setPadding(24,18,24,18)
                        setTextColor(android.graphics.Color.WHITE);backgroundTintList=android.content.res.ColorStateList.valueOf(android.graphics.Color.rgb(35,75,92))
                        text=t("patient.eventType."+value.optString("type"))+(if(value.optBoolean("archived"))" • "+t("patient.eventCsv.archived") else "")+"\n"+com.rehab2.settings.L10n.calendarDate(date,code)+
                            (value.optString("time").takeIf{it.isNotEmpty()}?.let{" • "+it+" ("+value.optString("zone")+")"}?:"")+"\n"+
                            (elapsed?.let{com.rehab2.settings.L10n.text("patient.daysSince",code,"value" to com.rehab2.settings.L10n.number(it,code))}?:t("ui.unknown"))+"\n"+value.optString("description")
                        setOnClickListener{if(!busy)editEvent(record)}
                    })
                }
            }
            filter.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p:AdapterView<*>?,v:android.view.View?,position:Int,id:Long){display()}
                override fun onNothingSelected(p:AdapterView<*>?){}
            }
            includeArchived.setOnCheckedChangeListener{_,_->display()};from.changed={display()};until.changed={display()};display()
        }
    }
    private fun eventReport(owner:String,records:List<RehabDatabase.Record>,reference:String) {
        val language=com.rehab2.settings.L10n.professional(this)
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        val languages=com.rehab2.settings.ReportLanguagePicker(this,language);body.addView(languages)
        val originals=CheckBox(this).apply{text=t("patient.includeEventOriginals");body.addView(this)}
        AlertDialog.Builder(this).setTitle(t("patient.timeline")).setView(ScrollView(this).apply{addView(body)})
            .setPositiveButton(t("clinical.pdf")){_,_->val code=languages.primary;val secondary=languages.secondary;val source=originals.isChecked
                work({com.rehab2.settings.PatientEventReports.pdf(db.number(owner),records,code,secondary,reference,source)}){ReportPreviewActivity.open(this,it,language)}}
            .setNeutralButton(t("clinical.csv")){_,_->val code=languages.primary;val source=originals.isChecked
                work({com.rehab2.settings.PatientEventReports.csv(db.number(owner),records,code,reference,source)}){pendingExport=it;export.launch("REHAB-events.csv")}}
            .setNegativeButton(t("ui.back"),null).show()
    }
    private fun editEvent(record:RehabDatabase.Record?) {
        val owner=selected;val value=record?.value?:JSONObject();val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        val types=com.rehab2.patient.PatientEventStore.types;val type=Spinner(this).apply {
            adapter=ArrayAdapter(this@TherapyActivity,android.R.layout.simple_spinner_dropdown_item,types.map{t("patient.eventType.$it")})
            setSelection(types.indexOf(value.optString("type")).takeIf{it>=0}?:types.indexOf("other"));body.addView(this)
        }
        fun field(key:String,limit:Int):EditText=EditText(this).apply {
            hint=t("patient.eventField.$key");setText(value.optString(key));filters=arrayOf(android.text.InputFilter.LengthFilter(limit));body.addView(this)
        }
        val dateEdit=field("date",20)
        val date=com.rehab2.settings.CalendarDateField(this,dateEdit){com.rehab2.settings.L10n.professional(this)}.apply {pastOnly=true;setOriginal(value.optString("date"))}
        val time=field("time",5);time.inputType=InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME
        val zone=field("zone",100).apply{if(text.isEmpty())setText(java.util.TimeZone.getDefault().id)}
        val description=field("description",500);val notes=field("notes",4000);val provider=field("provider",200)
        val archive=CheckBox(this).apply{text=t("patient.archiveEvent");isChecked=value.optBoolean("archived");body.addView(this)}
        val error=TextView(this).apply{body.addView(this);textSize=16f}
        val dialog=AlertDialog.Builder(this).setTitle(t(if(record==null)"patient.addEvent" else "patient.editEvent"))
            .setView(ScrollView(this).apply{addView(body)}).setPositiveButton(t("screen.therapy.a3d10ceb9091"),null).setNegativeButton(t("ui.back"),null).create()
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(busy)return@setOnClickListener
            val source=JSONObject().put("type",types[type.selectedItemPosition]).put("date",date.value).put("time",time.text.toString()).put("zone",zone.text.toString())
                .put("description",description.text.toString()).put("notes",notes.text.toString()).put("provider",provider.text.toString()).put("archived",archive.isChecked)
            if(runCatching{com.rehab2.patient.PatientEventStore.validated(source,com.rehab2.patient.PatientDates.today())}.isFailure){error.text=t("patient.invalidEvent");return@setOnClickListener}
            val id=record?.id?.removePrefix("event_")?:UUID.randomUUID().toString();val transaction=UUID.randomUUID().toString()
            busy=true;dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
            worker.execute {
                val result=runCatching{com.rehab2.patient.PatientEventStore(this,db).save(owner,id,record?.revision?:0,source,transaction,"local_pin")}
                runOnUiThread {
                    busy=false
                    if(!closed)result.fold({dialog.dismiss();timeline()}){
                        error.text=t("patient.eventSaveFailed");dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=true
                    }
                }
            }
        }};dialog.show()
    }
    private fun eventHistory() {
        page(t("patient.eventHistory"));val owner=selected;button(t("ui.back")){timeline()}
        work({com.rehab2.patient.PatientEventStore(this,db).history(owner)}){rows->
            if(rows.isEmpty())status.text=t("patient.noEvents")
            rows.forEach {row->
                val value=row.value;val after=value.getJSONObject("after");val before=value.optJSONObject("before");val code=com.rehab2.settings.L10n.professional(this)
                title(date(value.getLong("at"))+" • "+t("patient.eventType."+after.getString("type")))
                listOf("type","date","time","zone","description","notes","provider","archived").filter{before?.optString(it).orEmpty()!=after.optString(it)}.forEach {key->
                    val old=before?.optString(key).orEmpty();val next=after.optString(key)
                    fun shown(s:String)=when {s.isEmpty()->"—";key=="date"->com.rehab2.settings.L10n.calendarDate(s,code)
                        key=="type"->t("patient.eventType.$s");key=="archived"->t(if(s=="true")"value.yes" else "value.no");else->s}
                    title(t("patient.eventField.$key")+": "+shown(old)+" → "+shown(next))
                }
                title(t("patient.localActor"))
            }
        }
    }
    private fun boot()=if(android.os.Build.VERSION.SDK_INT>=24)android.provider.Settings.Global.getInt(contentResolver,"boot_count",-1) else -1
    private fun date(time:Long)=com.rehab2.settings.L10n.date(time,com.rehab2.settings.L10n.professional(this))
    private fun period(id:String) {
        page(t("screen.therapy.b3a0dc6704df"));val owner=selected
        button(t("screen.therapy.04614f1af043")){periods()}
        work({Pair(db.list(owner,"period").first{it.id==id},db.list(owner,"session").filter{it.value.optString("period")==id})}){(p,sessions)->
            title("${t("screen.therapy.2e19c4fefa72")}: ${date(p.value.getLong("start"))}; ${t("screen.therapy.1e4c8a0c8104")}: ${com.rehab2.settings.L10n.number(p.value.optInt("plannedDays"),com.rehab2.settings.L10n.professional(this))} ${t("screen.therapy.325dcebd5cbf")}")
            val active=sessions.firstOrNull{it.value.optString("state")=="active"}
            if(p.value.optString("state")=="active") {
                if(active==null)button(t("screen.therapy.9a6dc6717c2c")) {work({db.atomic {check(db.list(owner,"period").first{it.id==id}.value.optString("state")=="active");check(db.list(owner,"session").none{it.value.optString("state")=="active"});db.put(owner,"session",UUID.randomUUID().toString(),0,JSONObject().put("period",id).put("state","active").put("start",System.currentTimeMillis()).put("elapsedStart",SystemClock.elapsedRealtime()).put("boot",boot()));Unit}}){period(id)}}
                else button(t("screen.therapy.0dd26f880865")) {input(t("screen.therapy.930d0147fe87")){notes->work({
                    val value=active.value.put("end",System.currentTimeMillis()).put("state","complete").put("notes",notes.take(4000))
                    if(value.optInt("boot",-1)==boot()&&boot()!=-1)value.put("actualMs",(SystemClock.elapsedRealtime()-value.getLong("elapsedStart")).coerceAtLeast(0))
                    else value.put("actualMs",JSONObject.NULL).put("durationNeedsReview",true)
                    db.put(owner,"session",active.id,active.revision,value);Unit
                }){period(id)}}}
                if(active==null)button(t("screen.therapy.553d6eebf017")){work({db.atomic {check(db.list(owner,"session").none{it.value.optString("period")==id&&it.value.optString("state")=="active"});db.put(owner,"period",id,p.revision,p.value.put("state","complete").put("end",System.currentTimeMillis()));Unit}}){period(id)}}
            }
            sessions.forEach{title("${date(it.value.optLong("start"))} • ${stateLabel(it.value.optString("state"))} • ${if(it.value.has("actualMs")&&!it.value.isNull("actualMs"))com.rehab2.settings.L10n.measure(it.value.optLong("actualMs")/1000,"s",com.rehab2.settings.L10n.professional(this)) else t("screen.therapy.90195d804a23")}")}
            if(p.value.optString("state")=="complete")button(t("screen.therapy.7b7ff297ab7f")){report(p,sessions)}
            status.text=tr(t("screen.therapy.9d323b3318f8"))
        }
    }
    private fun password(restore:Boolean) {
        val edit=EditText(this).apply{hint=tr(t("screen.therapy.8ad80d1dbcd5"));inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD}
        AlertDialog.Builder(this).setTitle(tr(if(restore)t("screen.therapy.7c4897e3cb8d") else t("screen.therapy.8f33b7e9a87c"))).setMessage(tr(t("screen.therapy.0c20a5357885"))).setView(edit)
            .setPositiveButton(tr(t("screen.therapy.a7753802b39b"))){_,_->val password=edit.text.toString().toCharArray();edit.text.clear()
                if(password.size<12){password.fill('\u0000');status.text=tr(t("screen.therapy.6348c3cd7e84"));return@setPositiveButton}
                if(restore){pendingPassword=password;importOwner=selected;importer.launch(arrayOf("application/octet-stream","*/*"))}
                else {val owner=selected;work({try{ProtectedEnvelope.export(password,db.snapshot(owner).toString().toByteArray(Charsets.UTF_8))}finally{password.fill('\u0000')}}){pendingExport=it;export.launch("REHAB-terapija.rhb")}}
            }.setNegativeButton(tr(t("screen.therapy.6da5f92abbec")),null).show()
    }
    private fun report(period:RehabDatabase.Record,sessions:List<RehabDatabase.Record>) {
        val number=db.number(selected)
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        val language=com.rehab2.settings.L10n.professional(this)
        val languages=com.rehab2.settings.ReportLanguagePicker(this,language);body.addView(languages)
        val original=CheckBox(this).apply{text=t("clinical.includeNotes")};body.addView(original)
        val age=CheckBox(this).apply{text=t("patient.includeAge")};body.addView(age)
        AlertDialog.Builder(this).setTitle(t("ui.report")).setView(ScrollView(this).apply{addView(body)})
            .setPositiveButton(t("clinical.pdf")){_,_->val code=languages.primary;val other=languages.secondary;val notes=original.isChecked
                val owner=selected;val includeAge=age.isChecked
                work({val birth=if(includeAge)com.rehab2.patient.ProfileDocument.read(this,owner).optString("birthDate") else null
                    com.rehab2.settings.ClinicalReports.pdf(number,period.value,sessions,code,other,notes,birth)}){ReportPreviewActivity.open(this,it,language)}}
            .setNeutralButton(t("clinical.csv")){_,_->val code=languages.primary;work({com.rehab2.settings.ClinicalReports.csv(number,sessions,code)}){pendingExport=it;export.launch("REHAB-$number-report.csv")}}
            .setNegativeButton(t("ui.back"),null).show()
    }
    override fun onResume(){super.onResume();ageHandler.removeCallbacks(refreshAge);refreshAge.run()}
    override fun onPause(){ageHandler.removeCallbacks(refreshAge);super.onPause()}
    override fun onDestroy(){ageHandler.removeCallbacks(refreshAge);closed=true;pendingPassword?.fill('\u0000');pendingExport=null;worker.execute{if(::db.isInitialized)db.close()};worker.shutdown();super.onDestroy()}
}
