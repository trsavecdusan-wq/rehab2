package com.rehab2

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import java.util.concurrent.Executors

/** Explicit, one-phrase repair; never a bulk cache deletion or overwrite of personal audio. */
class SpeechRepairActivity:com.rehab2.settings.LocalizedActivity(){
    private lateinit var player:AacAudioPlayer
    private val worker=Executors.newSingleThreadExecutor()
    private var busy=false
    private val comparisonFiles=java.util.concurrent.CopyOnWriteArrayList<java.io.File>()
    @Volatile private var closed=false
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);player=AacAudioPlayer(this)
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16) }
        fun text(value:String)=TextView(this).apply { text=value;textSize=18f;root.addView(this) }
        fun button(value:String,action:()->Unit)=Button(this).apply { text=value;minHeight=72;root.addView(this);setOnClickListener{action()} }
        text("CILJNI PREGLED GOVORA\nNov posnetek najprej pripravite in poslušajte, nato ga posebej potrdite. Osebni posnetki ostanejo nedotaknjeni. Prejšnjo generirano različico lahko povrnete. Tehnično preverjanje ne potrdi naglasa ali zaznane glasnosti.")
        val language=Spinner(this).apply { adapter=ArrayAdapter(this@SpeechRepairActivity,android.R.layout.simple_spinner_dropdown_item,listOf("sl","uk"));root.addView(this) }
        val guide=CheckBox(this).apply { text="VPRAŠANJE / GLAS VODNIKA";root.addView(this) }
        val phrase=EditText(this).apply { hint="Točno besedilo";setText("Boli me.");root.addView(this) }
        val status=text("Nič še ni poslušano ali ponovno ustvarjeno.")
        text("PRIMERJAVA GLASOV: isti stavek, jezik, model in hitrost. Primerjava ne spremeni izbranega glasu ali aktivnega posnetka.")
        val comparisonVoice=Spinner(this).apply { adapter=ArrayAdapter(this@SpeechRepairActivity,android.R.layout.simple_spinner_dropdown_item,AacPatientVoiceSettings.voices);setSelection(AacPatientVoiceSettings.voices.indexOf("marin"));root.addView(this) }
        button("PRIPRAVI PRIMERJAVO TRENUTNEGA IN IZBRANEGA GLASU") {
            if(!busy && phrase.text.isNotBlank()) {
                val lang=language.selectedItem.toString()
                val utterance=AacPatientVoiceSettings.text(this,phrase.text.toString(),lang)
                val first=AacPatientVoiceSettings.voice(this,guide.isChecked)
                val second=comparisonVoice.selectedItem.toString()
                val speed=AacSpeechApiConfig.read(this).normalizedSpeed()
                val patient=AacPatientImages.store(this).currentPatientId()
                AlertDialog.Builder(this).setMessage("Izdelam dva začasna posnetka prek nastavljene storitve: $first / $second, $lang, hitrost $speed?\n$utterance\nPosnetka se ne potrdita samodejno.")
                    .setNegativeButton("NAZAJ",null).setPositiveButton("IZDELAJ"){_,_->
                        busy=true;status.text="Pripravljam primerjavo …"
                        worker.execute {
                            val result=runCatching {
                                listOf(first,second).map { voice->
                                    check(!closed && patient==AacPatientImages.store(applicationContext).currentPatientId())
                                    val bytes=OpenAiAacSpeechApiClient(applicationContext).generateSpeech(utterance,lang,voice,speed)?:error("Storitev ni vrnila posnetka.")
                                    val file=java.io.File.createTempFile("voice-review-",".mp3",cacheDir)
                                    comparisonFiles.add(file);file.writeBytes(bytes)
                                    SpeechPlaybackPreparation.prepare(applicationContext,file){!closed}
                                    voice to file
                                }
                            }
                            runOnUiThread {
                                busy=false
                                if(closed || isFinishing || patient!=AacPatientImages.store(this).currentPatientId()) {
                                    comparisonFiles.forEach{it.delete()};return@runOnUiThread
                                }
                                result.onSuccess { rows->
                                    status.text="Primerjava pripravljena: $lang • $utterance. Naglas še ni ocenjen."
                                    rows.forEach { (voice,file)->button("POSLUŠAJ PRIMERJAVO: $voice • $utterance") {player.playReviewFile(file)} }
                                }.onFailure {status.text="Primerjava ni uspela. Aktivni govor ostaja nespremenjen."}
                            }
                        }
                    }.show()
            }
        }
        button("IZBERI BESEDILO IZ KATALOGA"){
            val lang=language.selectedItem.toString()
            val rows=LiveSuggestions.catalog(this).mapNotNull{item->
                val value=if(guide.isChecked) item.questionByLanguage[lang]?:if(lang=="uk")item.questionUk else item.questionSl
                    else AacLocalizedTextResolver.resolveSpeakTextResult(item,lang).text
                value?.takeIf{it.isNotBlank()}?.let{item to AacPatientVoiceSettings.itemText(item,it,lang)}
            }.distinctBy { it.second }
            AlertDialog.Builder(this).setItems(rows.map { "${it.first.labelSl}: ${it.second}" }.toTypedArray()){_,i->phrase.setText(rows[i].second)}.show()
        }
        button("BOLI ME / KAJ TE BOLI") { phrase.setText(if(language.selectedItem=="uk")if(guide.isChecked)"Що в тебе болить?" else "У мене болить." else if(guide.isChecked)"Kaj te boli?" else "Boli me.") }
        button("POSLUŠAJ IZBRANO BESEDILO") { if(guide.isChecked)player.speakGuideText(phrase.text.toString(),language.selectedItem.toString())else player.speakPatientText(phrase.text.toString(),language.selectedItem.toString());status.text="Predvajanje zahtevano; poslušanje in oceno potrdite sami." }
        button("PRIPRAVI NOV POSNETEK ZA PREDOGLED") {
            if(!busy && phrase.text.isNotBlank()){
                val lang=language.selectedItem.toString();val utterance=AacPatientVoiceSettings.text(this,phrase.text.toString(),lang)
                val voice=AacPatientVoiceSettings.voice(this,guide.isChecked);val speed=AacSpeechApiConfig.read(this).normalizedSpeed()
                AlertDialog.Builder(this).setMessage("Storitev bo prejela to besedilo ($lang, $voice, $speed):\n$utterance\nStari posnetek ostane ob napaki. Osebnih posnetkov ne spreminjam.")
                    .setPositiveButton("IZDELAJ"){_,_->busy=true;status.text="Izdelujem izbrani posnetek …"
                        worker.execute { val result=SpeechRepairDraft.prepare(applicationContext,utterance,lang,voice,speed)
                            runOnUiThread { busy=false;if(!isFinishing)status.text=if(result!=null)"Predogled pripravljen. Aktivni posnetek je še star. Poslušajte in posebej potrdite zamenjavo." else "Izdelava ni uspela. Stari posnetek ostaja; preverite storitev." }
                        }
                    }.setNegativeButton("NAZAJ",null).show()
            }
        }
        button("POSLUŠAJ PRIPRAVLJENI PREDOGLED") {
            val row=SpeechRepairDraft.load(this)
            if(row==null)status.text="Ni pripravljenega predogleda za ta profil."
            else { status.text="Predogled: ${row.getString("language")} • ${row.getString("text")}";player.playReviewFile(SpeechRepairDraft.file(this,row)) }
        }
        button("POTRDI PRIPRAVLJENI POSNETEK") {
            val row=SpeechRepairDraft.load(this)
            if(row==null)status.text="Ni pripravljenega predogleda."
            else if(!busy)AlertDialog.Builder(this).setMessage("Zamenjam samo ta generirani posnetek?\n${row.getString("language")} • ${row.getString("text")}\nGlas: ${row.getString("voice")}, hitrost: ${row.getDouble("speed")}\nPotrdite po poslušanju. Prejšnja različica ostane za povrnitev.")
                .setPositiveButton("POTRDI"){_,_->busy=true;worker.execute {
                    val result=SpeechRepairDraft.approve(applicationContext,row)
                    runOnUiThread { busy=false;if(!isFinishing)status.text=if(result!=null)"Zamenjava potrjena; prejšnji posnetek je ohranjen." else "Zamenjava ni uspela ali so se nastavitve spremenile. Stari posnetek ostaja." }
                }}.setNegativeButton("NAZAJ",null).show()
        }
        button("POVRNI PREJŠNJI GENERIRANI POSNETEK IZBRANEGA BESEDILA") {
            val lang=language.selectedItem.toString();val utterance=AacPatientVoiceSettings.text(this,phrase.text.toString(),lang)
            val voice=AacPatientVoiceSettings.voice(this,guide.isChecked);val speed=AacSpeechApiConfig.read(this).normalizedSpeed()
            if(!busy)AlertDialog.Builder(this).setMessage("Povrnem prejšnjo različico za $lang: $utterance? Osebni posnetki ostanejo nedotaknjeni.")
                .setPositiveButton("POVRNI"){_,_->busy=true;worker.execute {
                    val result=AacSpeechCache(applicationContext).restorePrevious(utterance,lang,voice,speed)
                    runOnUiThread { busy=false;if(!isFinishing)status.text=if(result!=null)"Prejšnja različica povrnjena." else "Za te nastavitve ni veljavne prejšnje različice. Aktivni posnetek ostaja." }
                }}.setNegativeButton("NAZAJ",null).show()
        }
        button("ZAPIŠI SVOJO OCENO POSLUŠANJA"){
            val note=EditText(this).apply { hint="Kdo je poslušal, naprava, glasnost, hitrost, naglas, morebitna napaka" }
            AlertDialog.Builder(this).setView(note).setPositiveButton("SHRANI OCENO"){_,_->if(note.text.isNotBlank())LivePatientNotes.add(this,"${language.selectedItem}: ${phrase.text}\n${note.text}","SKRBNIK: ocena poslušanja")}.setNegativeButton("NAZAJ",null).show()
        }
        button("NAZAJ"){finish()};setContentView(ScrollView(this).apply { addView(root) })
        SettingsGuide.install(this, SettingsGuideTopics.repair)
    }
    override fun onPause(){player.stopCurrentSpeech();super.onPause()}
    override fun onDestroy(){closed=true;player.release();worker.shutdown();comparisonFiles.forEach{it.delete()};super.onDestroy()}
}
