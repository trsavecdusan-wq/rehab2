package com.rehab2

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import java.util.concurrent.Executors

/** Explicit, one-phrase repair; never a bulk cache deletion or overwrite of personal audio. */
class SpeechRepairActivity:AppCompatActivity(){
    private lateinit var player:AacAudioPlayer
    private val worker=Executors.newSingleThreadExecutor()
    private var busy=false
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);player=AacAudioPlayer(this)
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16) }
        fun text(value:String)=TextView(this).apply { text=value;textSize=18f;root.addView(this) }
        fun button(value:String,action:()->Unit)=Button(this).apply { text=value;minHeight=72;root.addView(this);setOnClickListener{action()} }
        text("CILJNI PREGLED GOVORA\nOsebni posnetki ostanejo nedotaknjeni. Ponovna izdelava zamenja samo izbrani generirani zapis po uspešnem dekodiranju. Prejšnja različica ostane v varnostni kopiji. Tehnično preverjanje ne potrdi naglasa ali zaznane glasnosti.")
        val language=Spinner(this).apply { adapter=ArrayAdapter(this@SpeechRepairActivity,android.R.layout.simple_spinner_dropdown_item,listOf("sl","uk"));root.addView(this) }
        val guide=CheckBox(this).apply { text="VPRAŠANJE / GLAS VODNIKA";root.addView(this) }
        val phrase=EditText(this).apply { hint="Točno besedilo";setText("Boli me.");root.addView(this) }
        val status=text("Nič še ni poslušano ali ponovno ustvarjeno.")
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
        button("PONOVNO IZDELAJ SAMO TA GENERIRANI POSNETEK") {
            if(!busy && phrase.text.isNotBlank()){
                val lang=language.selectedItem.toString();val utterance=AacPatientVoiceSettings.text(this,phrase.text.toString(),lang)
                val voice=AacPatientVoiceSettings.voice(this,guide.isChecked);val speed=AacSpeechApiConfig.read(this).normalizedSpeed()
                AlertDialog.Builder(this).setMessage("Storitev bo prejela to besedilo ($lang, $voice, $speed):\n$utterance\nStari posnetek ostane ob napaki. Osebnih posnetkov ne spreminjam.")
                    .setPositiveButton("IZDELAJ"){_,_->busy=true;status.text="Izdelujem izbrani posnetek …"
                        worker.execute { val result=AacSpeechCoordinator(AacSpeechCache(applicationContext),OpenAiAacSpeechApiClient(applicationContext)).regenerate(utterance,lang,voice,speed)
                            runOnUiThread { busy=false;if(!isFinishing)status.text=if(result!=null)"Nov posnetek je dekodiran in shranjen. Naglas in glasnost še poslušajte." else "Izdelava ni uspela. Stari posnetek ostaja; preverite storitev." }
                        }
                    }.setNegativeButton("NAZAJ",null).show()
            }
        }
        button("ZAPIŠI SVOJO OCENO POSLUŠANJA"){
            val note=EditText(this).apply { hint="Kdo je poslušal, naprava, glasnost, hitrost, naglas, morebitna napaka" }
            AlertDialog.Builder(this).setView(note).setPositiveButton("SHRANI OCENO"){_,_->if(note.text.isNotBlank())LivePatientNotes.add(this,"${language.selectedItem}: ${phrase.text}\n${note.text}","SKRBNIK: ocena poslušanja")}.setNegativeButton("NAZAJ",null).show()
        }
        button("NAZAJ"){finish()};setContentView(ScrollView(this).apply { addView(root) })
    }
    override fun onPause(){player.stopCurrentSpeech();super.onPause()}
    override fun onDestroy(){player.release();worker.shutdown();super.onDestroy()}
}
