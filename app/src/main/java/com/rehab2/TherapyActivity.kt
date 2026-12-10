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
class TherapyActivity:AppCompatActivity() {
    companion object {
        private var grantUntil=0L
        @Synchronized fun openAfterPin(c:Context){grantUntil=SystemClock.elapsedRealtime()+10000;c.startActivity(Intent(c,TherapyActivity::class.java))}
        @Synchronized private fun consume():Boolean {val ok=grantUntil>SystemClock.elapsedRealtime();grantUntil=0;return ok}
    }
    private fun t(sl:String,uk:String)=if(com.rehab2.aac.AacLanguageResolver.readSelectedLanguageCode(this)=="uk")uk else sl
    private fun stateLabel(value:String)=when(value){"active"->t("aktivno","активний");"complete"->t("zaključeno","завершено");else->value}
    private fun tr(value:String):String {
        if(com.rehab2.aac.AacLanguageResolver.readSelectedLanguageCode(this)!="uk")return value
        return mapOf(
            "IZBERI / POIŠČI PACIENTA" to "ВИБРАТИ / ЗНАЙТИ ПАЦІЄНТА", "DODAJ PACIENTA" to "ДОДАТИ ПАЦІЄНТА",
            "UREDI IME IN ROJSTNI DATUM" to "ЗМІНИТИ ІМ’Я ТА ДАТУ НАРОДЖЕННЯ", "PONOVNO AKTIVIRAJ PACIENTA" to "ВІДНОВИТИ ПАЦІЄНТА",
            "ARHIVIRAJ PACIENTA" to "АРХІВУВАТИ ПАЦІЄНТА", "ZAČNI TERAPEVTSKO OBDOBJE" to "ПОЧАТИ ПЕРІОД ТЕРАПІЇ",
            "Načrtovano trajanje v dnevih" to "Запланована тривалість у днях", "OBDOBJA IN OBISKI" to "ПЕРІОДИ ТА ЗАНЯТТЯ",
            "ŠIFRIRANA KOPIJA TERAPEVTSKIH ZAPISOV" to "ЗАШИФРОВАНА КОПІЯ ЗАПИСІВ ТЕРАПІЇ",
            "OBNOVI TERAPEVTSKE ZAPISE TEGA PACIENTA" to "ВІДНОВИТИ ЗАПИСИ ЦЬОГО ПАЦІЄНТА",
            "ARHIV PACIENTOV" to "АРХІВ ПАЦІЄНТІВ", "AKTIVNI PACIENTI" to "АКТИВНІ ПАЦІЄНТИ",
            "Poišči po imenu ali evidenčni številki" to "Пошук за ім’ям або обліковим номером", "POKAŽI AKTIVNE" to "ПОКАЗАТИ АКТИВНИХ", "POKAŽI ARHIV" to "ПОКАЗАТИ АРХІВ",
            "PACIENT" to "ПАЦІЄНТ", "Ime" to "Ім’я", "Priimek" to "Прізвище", "Datum rojstva (neobvezno, YYYY-MM-DD)" to "Дата народження (необов’язково, YYYY-MM-DD)",
            "SHRANI" to "ЗБЕРЕГТИ", "NAZAJ" to "НАЗАД", "NADALJUJ" to "ПРОДОВЖИТИ", "TERAPEVTSKO OBDOBJE" to "ПЕРІОД ТЕРАПІЇ",
            "VSA OBDOBJA" to "УСІ ПЕРІОДИ", "ZAČNI OBISK" to "ПОЧАТИ ЗАНЯТТЯ", "KONČAJ OBISK" to "ЗАКІНЧИТИ ЗАНЯТТЯ",
            "Opombe obiska (zasebne)" to "Приватні нотатки заняття", "ZAKLJUČI OBDOBJE" to "ЗАВЕРШИТИ ПЕРІОД",
            "PREGLED IN IZVOZ POROČILA" to "ПЕРЕГЛЯД ТА ЕКСПОРТ ЗВІТУ", "PREGLED POROČILA" to "ПЕРЕГЛЯД ЗВІТУ",
            "POTRDI IN IZVOZI PDF" to "ПІДТВЕРДИТИ ТА ЕКСПОРТУВАТИ PDF", "POTRDI IN IZVOZI CSV" to "ПІДТВЕРДИТИ ТА ЕКСПОРТУВАТИ CSV",
            "GESLO VARNOSTNE KOPIJE" to "ПАРОЛЬ РЕЗЕРВНОЇ КОПІЇ", "GESLO NOVE VARNOSTNE KOPIJE" to "ПАРОЛЬ НОВОЇ КОПІЇ", "Najmanj 12 znakov" to "Щонайменше 12 символів",
            "Geslo potrebujete za obnovitev. Aplikacija ga ne shrani." to "Пароль потрібен для відновлення. Додаток його не зберігає.",
            "Geslo mora imeti najmanj 12 znakov." to "Пароль має містити щонайменше 12 символів.", "Preverite datum." to "Перевірте дату.",
            "Obdelujem …" to "Обробка …", "Vnesite 1–3650 dni." to "Введіть 1–3650 днів.", "Obdobij še ni." to "Періодів ще немає.",
            "Izbira za evidenco ne preklopi pacientovega komunikatorja." to "Вибір для обліку не перемикає комунікатор пацієнта.",
            "Arhiv ne izbriše zgodovine." to "Архівування не видаляє історію.",
            "Prostovoljna prekinitev ni napačen odgovor. Ta evidenca ne ocenjuje zdravstvenega okrevanja." to "Добровільна зупинка не є неправильною відповіддю. Ці записи не оцінюють медичне одужання.",
            "Dejanje ni uspelo. Podatki so ohranjeni. Preverite vnos, prostor ali geslo; pri uvozu je možen konflikt." to "Не вдалося виконати дію. Дані збережено. Перевірте введення, місце або пароль; під час імпорту можливий конфлікт.",
            "Izvoz shranjen. Hranite ga zasebno." to "Експорт збережено. Зберігайте його приватно.",
            "Terapevtski zapisi so obnovljeni. Obstoječi različni zapisi se ne prepišejo." to "Записи терапії відновлено. Наявні відмінні записи не перезаписуються.",
            "Zapisi so lokalni. Ta kopija še ne vključuje osebnih fotografij, govora ali celotne mreže. Samodejnega pošiljanja ni." to "Записи локальні. Копія ще не містить особистих фото, мовлення чи всієї сітки. Автоматичного надсилання немає."
        )[value]?:value
    }
    private lateinit var db:RehabDatabase
    private lateinit var root:LinearLayout
    private lateinit var status:TextView
    private var selected=""
    private var busy=false
    private var closed=false
    private var archived=false
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var pendingExport:ByteArray?=null
    private var pendingPassword:CharArray?=null
    private var importOwner=""
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val bytes=pendingExport;pendingExport=null
        if(uri!=null&&bytes!=null)work({contentResolver.openOutputStream(uri,"wt")!!.use{it.write(bytes)};"Izvoz shranjen. Hranite ga zasebno."}){status.text=tr(it)}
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
            db.restore(snapshot);"Terapevtski zapisi so obnovljeni. Obstoječi različni zapisi se ne prepišejo."
        }finally{password.fill('\u0000')}}){renderPatient(it)}
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        if(!consume()){finish();return}
        if(android.os.Build.VERSION.SDK_INT<26){setContentView(TextView(this).apply{text="Za šifrirano terapevtsko evidenco potrebujete Android 8 ali novejši."});return}
        db=RehabDatabase(this);selected=AacPatientImages.store(this).currentPatientId();renderPatient()
    }
    private fun title(value:String){root.addView(TextView(this).apply{text=tr(value);textSize=22f;setPadding(8,12,8,12)})}
    private fun button(value:String,action:()->Unit){root.addView(Button(this).apply{text=tr(value);minHeight=64;setOnClickListener{if(!busy)action()}})}
    private fun page(label:String){root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)};setContentView(ScrollView(this).apply{addView(root)});title(label);button("NAZAJ / НАЗАД"){finish()};status=TextView(this).apply{textSize=18f};root.addView(status)}
    private fun <T> work(run:()->T,done:(T)->Unit) {
        if(busy||closed)return;busy=true;status.text=tr("Obdelujem …")
        worker.execute {val result=runCatching(run);runOnUiThread {
            busy=false;if(!closed)result.fold(done){status.text=tr("Dejanje ni uspelo. Podatki so ohranjeni. Preverite vnos, prostor ali geslo; pri uvozu je možen konflikt.")}
        }}
    }
    private fun state(owner:String)=db.list(owner,"state").firstOrNull{it.id=="patient"}
    private fun name(owner:String):String {val p=com.rehab2.patient.ProfileDocument.read(this,owner);return listOf(p.optString("firstName"),p.optString("lastName")).filter{it.isNotBlank()}.joinToString(" ").ifBlank{t("Neimenovan pacient","Пацієнт без імені")}}
    private fun renderPatient(info:String="") {
        page("TERAPEVTSKA EVIDENCA / ТЕРАПІЯ")
        val owner=selected
        work({Triple(name(owner),db.number(owner),state(owner)?.value?.optBoolean("archived")==true)}) {data->
            title("${data.first} • ${t("evidenčna št.","обліковий №")} ${data.second}")
            status.text=tr(info)
            button("IZBERI / POIŠČI PACIENTA"){patients()}
            button("DODAJ PACIENTA"){editPatient(null)}
            button("UREDI IME IN ROJSTNI DATUM"){editPatient(owner)}
            button(if(data.third)"PONOVNO AKTIVIRAJ PACIENTA" else "ARHIVIRAJ PACIENTA") {
                work({db.atomic {
                    check(db.list(owner,"session").none{it.value.optString("state")=="active"})
                    check(db.list(owner,"period").none{it.value.optString("state")=="active"})
                    val old=state(owner);db.put(owner,"state","patient",old?.revision?:0,(old?.value?:JSONObject()).put("archived",!data.third));Unit
                }}){renderPatient("Arhiv ne izbriše zgodovine.")}
            }
            if(!data.third)button("ZAČNI TERAPEVTSKO OBDOBJE"){input("Načrtovano trajanje v dnevih","30"){value->
                val days=value.toIntOrNull();if(days==null||days !in 1..3650){status.text=tr("Vnesite 1–3650 dni.");return@input}
                work({db.atomic {check(state(owner)?.value?.optBoolean("archived")!=true);check(db.list(owner,"period").none{it.value.optString("state")=="active"});db.put(owner,"period",UUID.randomUUID().toString(),0,JSONObject().put("state","active").put("start",System.currentTimeMillis()).put("plannedDays",days));Unit}}){periods()}
            }}
            button("OBDOBJA IN OBISKI"){periods()}
            button(t("UČENJE — NASTAVITVE IN REZULTATI","НАВЧАННЯ — НАЛАШТУВАННЯ ТА РЕЗУЛЬТАТИ")){LearningSettingsActivity.openAfterPin(this,owner)}
            button("ŠIFRIRANA KOPIJA TERAPEVTSKIH ZAPISOV"){password(false)}
            button("OBNOVI TERAPEVTSKE ZAPISE TEGA PACIENTA"){password(true)}
            title("Zapisi so lokalni. Ta kopija še ne vključuje osebnih fotografij, govora ali celotne mreže. Samodejnega pošiljanja ni.")
        }
    }
    private fun patients() {
        page(if(archived)"ARHIV PACIENTOV" else "AKTIVNI PACIENTI")
        val search=EditText(this).apply{hint=tr("Poišči po imenu ali evidenčni številki")};root.addView(search)
        val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
        button(if(archived)"POKAŽI AKTIVNE" else "POKAŽI ARHIV"){archived=!archived;patients()}
        work({AacPatientImages.profiles(this).listPatients().filter{(state(it)?.value?.optBoolean("archived")==true)==archived}.map{Triple(it,name(it),db.number(it))}}){items->
            fun display(filter:String){list.removeAllViews();items.filter{"${it.second} ${it.third}".contains(filter,true)}.forEach{item->list.addView(Button(this).apply{text="${item.second} • ${item.third}";setOnClickListener{selected=item.first;renderPatient()}})}}
            search.addTextChangedListener(object:android.text.TextWatcher {override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){display(s.toString())};override fun afterTextChanged(e:android.text.Editable?){}})
            status.text=tr("Izbira za evidenco ne preklopi pacientovega komunikatorja.");display("")
        }
    }
    private fun input(label:String,current:String="",done:(String)->Unit) {
        val edit=EditText(this).apply{setText(current)}
        AlertDialog.Builder(this).setTitle(tr(label)).setView(edit).setPositiveButton(tr("SHRANI")){_,_->done(edit.text.toString().trim())}.setNegativeButton(tr("NAZAJ"),null).show()
    }
    private fun editPatient(owner:String?) {
        work({if(owner==null)JSONObject() else com.rehab2.patient.ProfileDocument.read(this,owner)}){p->
            val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            fun field(h:String,k:String)=EditText(this).apply{hint=tr(h);setText(p.optString(k));body.addView(this)}
            val first=field("Ime","firstName");val last=field("Priimek","lastName");val dob=field("Datum rojstva (neobvezno, YYYY-MM-DD)","birthDate")
            AlertDialog.Builder(this).setTitle(tr("PACIENT")).setView(body).setPositiveButton(tr("SHRANI")){_,_->
                val birth=dob.text.toString().trim()
                if(birth.isNotEmpty()&&!runCatching{java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT).apply{isLenient=false}.parse(birth)!!.let{birth.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))}}.getOrDefault(false)){status.text=tr("Preverite datum.");return@setPositiveButton}
                work({
                    fun change(j:JSONObject){j.put("firstName",first.text.toString().trim().take(100)).put("lastName",last.text.toString().trim().take(100)).put("birthDate",birth)}
                    if(owner==null){val j=JSONObject();change(j);selected=AacPatientImages.profiles(this).createPatient(j.toString().toByteArray(Charsets.UTF_8))}
                    else com.rehab2.patient.ProfileDocument.update(this,owner,false,::change)
                    db.number(selected);Unit
                }){renderPatient()}
            }.setNegativeButton(tr("NAZAJ"),null).show()
        }
    }
    private fun periods() {
        page("OBDOBJA IN OBISKI");val owner=selected
        button("PACIENT"){renderPatient()}
        work({db.list(owner,"period")}){items->status.text=if(items.isEmpty())tr("Obdobij še ni.") else ""
            items.reversed().forEach{period->button("${date(period.value.optLong("start"))} • ${stateLabel(period.value.optString("state"))} • ${period.value.optInt("plannedDays")} ${t("dni","днів")}"){period(period.id)}}
        }
    }
    private fun boot()=if(android.os.Build.VERSION.SDK_INT>=24)android.provider.Settings.Global.getInt(contentResolver,"boot_count",-1) else -1
    private fun date(time:Long)=java.text.DateFormat.getDateTimeInstance().format(java.util.Date(time))
    private fun period(id:String) {
        page("TERAPEVTSKO OBDOBJE");val owner=selected
        button("VSA OBDOBJA"){periods()}
        work({Pair(db.list(owner,"period").first{it.id==id},db.list(owner,"session").filter{it.value.optString("period")==id})}){(p,sessions)->
            title("${t("Začetek","Початок")}: ${date(p.value.getLong("start"))}; ${t("načrt","план")}: ${p.value.optInt("plannedDays")} ${t("dni","днів")}")
            val active=sessions.firstOrNull{it.value.optString("state")=="active"}
            if(p.value.optString("state")=="active") {
                if(active==null)button("ZAČNI OBISK") {work({db.atomic {check(db.list(owner,"period").first{it.id==id}.value.optString("state")=="active");check(db.list(owner,"session").none{it.value.optString("state")=="active"});db.put(owner,"session",UUID.randomUUID().toString(),0,JSONObject().put("period",id).put("state","active").put("start",System.currentTimeMillis()).put("elapsedStart",SystemClock.elapsedRealtime()).put("boot",boot()));Unit}}){period(id)}}
                else button("KONČAJ OBISK") {input("Opombe obiska (zasebne)"){notes->work({
                    val value=active.value.put("end",System.currentTimeMillis()).put("state","complete").put("notes",notes.take(4000))
                    if(value.optInt("boot",-1)==boot()&&boot()!=-1)value.put("actualMs",(SystemClock.elapsedRealtime()-value.getLong("elapsedStart")).coerceAtLeast(0))
                    else value.put("actualMs",JSONObject.NULL).put("durationNeedsReview",true)
                    db.put(owner,"session",active.id,active.revision,value);Unit
                }){period(id)}}}
                if(active==null)button("ZAKLJUČI OBDOBJE"){work({db.atomic {check(db.list(owner,"session").none{it.value.optString("period")==id&&it.value.optString("state")=="active"});db.put(owner,"period",id,p.revision,p.value.put("state","complete").put("end",System.currentTimeMillis()));Unit}}){period(id)}}
            }
            sessions.forEach{title("${date(it.value.optLong("start"))} • ${stateLabel(it.value.optString("state"))} • ${if(it.value.has("actualMs")&&!it.value.isNull("actualMs"))"${it.value.optLong("actualMs")/1000} s" else t("trajanje še ni potrjeno","тривалість ще не підтверджено")}")}
            if(p.value.optString("state")=="complete")button("PREGLED IN IZVOZ POROČILA"){report(p,sessions)}
            status.text=tr("Prostovoljna prekinitev ni napačen odgovor. Ta evidenca ne ocenjuje zdravstvenega okrevanja.")
        }
    }
    private fun password(restore:Boolean) {
        val edit=EditText(this).apply{hint=tr("Najmanj 12 znakov");inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD}
        AlertDialog.Builder(this).setTitle(tr(if(restore)"GESLO VARNOSTNE KOPIJE" else "GESLO NOVE VARNOSTNE KOPIJE")).setMessage(tr("Geslo potrebujete za obnovitev. Aplikacija ga ne shrani.")).setView(edit)
            .setPositiveButton(tr("NADALJUJ")){_,_->val password=edit.text.toString().toCharArray();edit.text.clear()
                if(password.size<12){password.fill('\u0000');status.text=tr("Geslo mora imeti najmanj 12 znakov.");return@setPositiveButton}
                if(restore){pendingPassword=password;importOwner=selected;importer.launch(arrayOf("application/octet-stream","*/*"))}
                else {val owner=selected;work({try{ProtectedEnvelope.export(password,db.snapshot(owner).toString().toByteArray(Charsets.UTF_8))}finally{password.fill('\u0000')}}){pendingExport=it;export.launch("REHAB-terapija.rhb")}}
            }.setNegativeButton(tr("NAZAJ"),null).show()
    }
    private fun report(period:RehabDatabase.Record,sessions:List<RehabDatabase.Record>) {
        val number=db.number(selected)
        val lines=listOf("REHAB • ${t("evidenčna št.","обліковий №")} $number","${t("Začetek","Початок")}: ${date(period.value.getLong("start"))}","${t("Načrt","План")}: ${period.value.optInt("plannedDays")} ${t("dni","днів")}","${t("Obiskov","Занять")}: ${sessions.size}")+sessions.map{"${date(it.value.optLong("start"))}: ${if(it.value.has("actualMs")&&!it.value.isNull("actualMs"))"${it.value.optLong("actualMs")/1000} s" else t("nepotrjeno","не підтверджено")}"}
        AlertDialog.Builder(this).setTitle(tr("PREGLED POROČILA")).setMessage(lines.joinToString("\n")+"\n\n"+t("Brez imen, rojstnih datumov, fotografij in prostih opomb. Še vedno zasebno. Prejemnika in prenos morate preveriti sami; e-pošta ni vključena.","Без імен, дат народження, фотографій і довільних нотаток. Інформація все ще приватна. Перевірте одержувача та спосіб передачі; електронне надсилання не включено."))
            .setPositiveButton(tr("POTRDI IN IZVOZI PDF")){_,_->work({
                val document=android.graphics.pdf.PdfDocument();val out=java.io.ByteArrayOutputStream()
                try {lines.chunked(35).forEachIndexed{i,pageLines->val page=document.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595,842,i+1).create());val paint=android.graphics.Paint().apply{textSize=14f};pageLines.forEachIndexed{row,line->page.canvas.drawText(line,32f,48f+row*21,paint)};document.finishPage(page)};document.writeTo(out);out.toByteArray()}finally{document.close()}
            }){pendingExport=it;export.launch("REHAB-$number-porocilo.pdf")}}
            .setNeutralButton(tr("POTRDI IN IZVOZI CSV")){_,_->
                val csv="record_number,start_epoch_ms,actual_ms,status\r\n"+sessions.joinToString("\r\n"){"$number,${it.value.optLong("start")},${if(!it.value.has("actualMs")||it.value.isNull("actualMs"))"" else it.value.optLong("actualMs")},${if(it.value.optString("state")=="complete")"complete" else "active"}"}
                pendingExport=csv.toByteArray(Charsets.UTF_8);export.launch("REHAB-$number-porocilo.csv")
            }.setNegativeButton(tr("NAZAJ"),null).show()
    }
    override fun onDestroy(){closed=true;pendingPassword?.fill('\u0000');pendingExport=null;worker.execute{if(::db.isInitialized)db.close()};worker.shutdown();super.onDestroy()}
}
