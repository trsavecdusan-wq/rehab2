package com.rehab2

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import java.util.concurrent.Executors

/** Explicit, one-phrase repair; never a bulk cache deletion or overwrite of personal audio. */
class SpeechRepairActivity:com.rehab2.settings.LocalizedActivity(){
    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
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
        text(t("screen.review.ee6c77048f85"))
        val language=Spinner(this).apply { adapter=ArrayAdapter(this@SpeechRepairActivity,android.R.layout.simple_spinner_dropdown_item,com.rehab2.settings.L10n.supported());setSelection(com.rehab2.settings.L10n.supported().indexOf(com.rehab2.settings.L10n.ui(this@SpeechRepairActivity)));root.addView(this) }
        val guide=CheckBox(this).apply { text=t("screen.review.4e8875b96978");root.addView(this) }
        val phrase=EditText(this).apply { hint=t("screen.review.e72acd317f76");setText(t("screen.speech.sampleStatement"));root.addView(this) }
        val status=text(t("screen.review.fbe006535994"))
        text(t("screen.review.14f61dbdb510"))
        val comparisonVoice=Spinner(this).apply { adapter=ArrayAdapter(this@SpeechRepairActivity,android.R.layout.simple_spinner_dropdown_item,AacPatientVoiceSettings.voices);setSelection(AacPatientVoiceSettings.voices.indexOf("marin"));root.addView(this) }
        button(t("screen.review.f72a64659113")) {
            if(!busy && phrase.text.isNotBlank()) {
                val lang=language.selectedItem.toString()
                val utterance=AacPatientVoiceSettings.text(this,phrase.text.toString(),lang)
                val first=AacPatientVoiceSettings.voice(this,guide.isChecked)
                val second=comparisonVoice.selectedItem.toString()
                val speed=AacSpeechApiConfig.read(this).normalizedSpeed()
                val patient=AacPatientImages.store(this).currentPatientId()
                AlertDialog.Builder(this).setMessage(t("screen.review.f0d382d308c2", "p0" to (first).toString(), "p1" to (second).toString(), "p2" to (lang).toString(), "p3" to com.rehab2.settings.L10n.number(speed,com.rehab2.settings.L10n.ui(this)), "p4" to (utterance).toString()))
                    .setNegativeButton(t("screen.review.0d434e303c42"),null).setPositiveButton(t("screen.review.5b18a1a5284c")){_,_->
                        busy=true;status.text=t("screen.review.287babfe77ec")
                        worker.execute {
                            val result=runCatching {
                                listOf(first,second).map { voice->
                                    check(!closed && patient==AacPatientImages.store(applicationContext).currentPatientId())
                                    val bytes=OpenAiAacSpeechApiClient(applicationContext).generateSpeech(utterance,lang,voice,speed)?:error(t("screen.review.3e3895cd2b21"))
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
                                    status.text=t("screen.review.66221f3afba4", "p0" to (lang).toString(), "p1" to (utterance).toString())
                                    rows.forEach { (voice,file)->button(t("screen.review.3423e4d55260", "p0" to (voice).toString(), "p1" to (utterance).toString())) {player.playReviewFile(file)} }
                                }.onFailure {status.text=t("screen.review.28d581b4156d")}
                            }
                        }
                    }.show()
            }
        }
        button(t("screen.review.c5a340cd9901")){
            val lang=language.selectedItem.toString()
            val rows=LiveSuggestions.catalog(this).mapNotNull{item->
                val value=if(guide.isChecked) item.questionByLanguage[lang]?:if(lang=="uk")item.questionUk else item.questionSl
                    else AacLocalizedTextResolver.resolveSpeakTextResult(item,lang).text
                value?.takeIf{it.isNotBlank()}?.let{item to AacPatientVoiceSettings.itemText(item,it,lang)}
            }.distinctBy { it.second }
            AlertDialog.Builder(this).setItems(rows.map { "${AacLocalizedTextResolver.resolveLabel(it.first,lang)}: ${it.second}" }.toTypedArray()){_,i->phrase.setText(rows[i].second)}.show()
        }
        button(t("screen.review.374d0e13afd9")) { phrase.setText(com.rehab2.settings.L10n.text(if(guide.isChecked) "screen.speech.sampleQuestion" else "screen.speech.sampleStatement",language.selectedItem.toString())) }
        button(t("screen.review.a31fae688a54")) { if(guide.isChecked)player.speakGuideText(phrase.text.toString(),language.selectedItem.toString())else player.speakPatientText(phrase.text.toString(),language.selectedItem.toString());status.text=t("screen.review.d3647fc655aa") }
        button(t("screen.review.61b427097d5a")) {
            if(!busy && phrase.text.isNotBlank()){
                val lang=language.selectedItem.toString();val utterance=AacPatientVoiceSettings.text(this,phrase.text.toString(),lang)
                val voice=AacPatientVoiceSettings.voice(this,guide.isChecked);val speed=AacSpeechApiConfig.read(this).normalizedSpeed()
                AlertDialog.Builder(this).setMessage(t("screen.review.092f43d6af27", "p0" to (lang).toString(), "p1" to (voice).toString(), "p2" to com.rehab2.settings.L10n.number(speed,com.rehab2.settings.L10n.ui(this)), "p3" to (utterance).toString()))
                    .setPositiveButton(t("screen.review.5b18a1a5284c")){_,_->busy=true;status.text=t("screen.review.a04c7ee71eac")
                        worker.execute { val result=SpeechRepairDraft.prepare(applicationContext,utterance,lang,voice,speed)
                            runOnUiThread { busy=false;if(!isFinishing)status.text=if(result!=null)t("screen.review.0b539999ace8") else t("screen.review.4d87a6a2c0ab") }
                        }
                    }.setNegativeButton(t("screen.review.0d434e303c42"),null).show()
            }
        }
        button(t("screen.review.6b25a8e3f1ad")) {
            val row=SpeechRepairDraft.load(this)
            if(row==null)status.text=t("screen.review.ef1c158ede93")
            else { status.text=t("screen.review.7573a90f135f", "p0" to (row.getString("language")).toString(), "p1" to (row.getString("text")).toString());player.playReviewFile(SpeechRepairDraft.file(this,row)) }
        }
        button(t("screen.review.203f07662bbe")) {
            val row=SpeechRepairDraft.load(this)
            if(row==null)status.text=t("screen.review.e1018c147a09")
            else if(!busy)AlertDialog.Builder(this).setMessage(t("screen.review.581f6d1f91a6", "p0" to (row.getString("language")).toString(), "p1" to (row.getString("text")).toString(), "p2" to (row.getString("voice")).toString(), "p3" to com.rehab2.settings.L10n.number(row.getDouble("speed"),com.rehab2.settings.L10n.ui(this))))
                .setPositiveButton(t("screen.review.a9a9ba69ba4d")){_,_->busy=true;worker.execute {
                    val result=SpeechRepairDraft.approve(applicationContext,row)
                    runOnUiThread { busy=false;if(!isFinishing)status.text=if(result!=null)t("screen.review.3c78838b89d9") else t("screen.review.e8b9c272e3d4") }
                }}.setNegativeButton(t("screen.review.0d434e303c42"),null).show()
        }
        button(t("screen.review.b0122f270db8")) {
            val lang=language.selectedItem.toString();val utterance=AacPatientVoiceSettings.text(this,phrase.text.toString(),lang)
            val voice=AacPatientVoiceSettings.voice(this,guide.isChecked);val speed=AacSpeechApiConfig.read(this).normalizedSpeed()
            if(!busy)AlertDialog.Builder(this).setMessage(t("screen.review.6b15be56cb94", "p0" to (lang).toString(), "p1" to (utterance).toString()))
                .setPositiveButton(t("screen.review.9c5bfed4f575")){_,_->busy=true;worker.execute {
                    val result=AacSpeechCache(applicationContext).restorePrevious(utterance,lang,voice,speed)
                    runOnUiThread { busy=false;if(!isFinishing)status.text=if(result!=null)t("screen.review.fa7b4c37bb79") else t("screen.review.297757697f8c") }
                }}.setNegativeButton(t("screen.review.0d434e303c42"),null).show()
        }
        button(t("screen.review.9911c0d7b9de")){
            val note=EditText(this).apply { hint=t("screen.review.ca5d3400dd5c") }
            AlertDialog.Builder(this).setView(note).setPositiveButton(t("screen.review.c8b8e9391acc")){_,_->if(note.text.isNotBlank())LivePatientNotes.add(this,"${language.selectedItem}: ${phrase.text}\n${note.text}",t("screen.review.ec6e192a15b8"))}.setNegativeButton(t("screen.review.0d434e303c42"),null).show()
        }
        button(t("screen.review.0d434e303c42")){finish()};setContentView(ScrollView(this).apply { addView(root) })
        SettingsGuide.install(this, SettingsGuideTopics.repair)
    }
    override fun onPause(){player.stopCurrentSpeech();super.onPause()}
    override fun onDestroy(){closed=true;player.release();worker.shutdown();comparisonFiles.forEach{it.delete()};super.onDestroy()}
}
