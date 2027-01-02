package com.rehab2.aac

import android.content.Context
import java.util.concurrent.atomic.AtomicBoolean

/** User-initiated bounded warmup, never playback. A second start cannot duplicate a batch. */
object AacSpeechPreparation {
    private val running = AtomicBoolean(false)
    @Volatile private var cancelled = false
    @Volatile var status = com.rehab2.settings.L10n.message("screen.monitor.b19633ac3326")
        private set
    fun cancel() { cancelled = true; status = com.rehab2.settings.L10n.message("screen.monitor.a8d37f3278cc") }
    internal data class Phrase(val text:String,val language:String,val voice:String)
    internal fun plan(app:Context,language:String,patient:String,guide:String):List<Phrase> {
        val languages=listOf(language,"sl","uk").distinct().filter { it in com.rehab2.settings.L10n.supported() }
        val result=linkedSetOf<Phrase>()
        val male=AacPatientVoiceSettings.male(app)
        fun add(raw:String,lang:String,voice:String,lesson:Boolean=false){
            val text=if(lesson)raw else com.rehab2.patient.PatientSpeechGrammar.resolve(raw,lang,male)
            if(text.isNotBlank())result.add(Phrase(text.trim(),lang,voice))
        }
        // Only packaged, non-personal vocabulary can enter an unattended batch.
        // Never derive remote requests from the active tree, recordings or calculated profile values.
        val defaults=(AacStarterContentV1.items()+AacHomeLayout.additions()).distinctBy { it.id }
        val decorated=defaults.map(AacHomeLayout::decorate)
        val home=AacHomeLayout.ordered(decorated)
        val grid=AacGridV4.previewCatalog(app,decorated)
        val modes=AacGridV4.nodes(app).associate{ it.getString("id") to it.getString("speech_mode") }
        for(lang in languages) {
            fun phrase(key:String)=com.rehab2.settings.L10n.text(key,lang)
            for(id in listOf("urgent_help","cannot_breathe","chest_pain","call_nurse","call_doctor","emergency"))
                add(phrase("help.urgent.$id.speech"),lang,patient)
            add(phrase("content.aac.helpRequest"),lang,patient)
            add(phrase("content.aac.dontUnderstand"),lang,patient)
            for(key in listOf("chooseDrink","chooseFood","painPart","goWhere"))
                add(phrase("content.guide.$key"),lang,guide)
            add(phrase("content.starter.need.question"),lang,guide)
            add(phrase("content.learning.choose"),lang,guide,true)
        }
        for(item in home+grid+defaults) for(lang in languages){
            if(item.id.startsWith("person_") || item.userEdited || item.locked || item.translationManualOverride ||
                AacPatientVoiceSettings.usesCalculatedAge(item))continue
            if(modes[item.id]=="speak_label")add(AacLocalizedTextResolver.resolveLabel(item,lang),lang,patient)
            val speech=AacLocalizedTextResolver.resolveSpeakTextResult(item,lang)
            if(speech.languageCode==lang && !speech.usedLanguageFallback){
                add(speech.text,lang,patient)
                AacDrinkVocabulary.tile(speech.text,lang)?.let{add(it,lang,patient)}
            }
            add(AacGuidedPromptEngine.branch(item,lang),lang,guide)
        }
        val lessons=com.rehab2.rehabilitation.LearningCatalog
        for(lang in languages) for(category in lessons.categories.filterNot { it=="personal" }){
            for(item in lessons.items(category,lang,emptyList())){
                val word=item.word(lang)
                add(word,lang,patient,true)
                if(category=="sequence")add(com.rehab2.settings.L10n.text("content.learning.next",lang,"word" to word),lang,guide,true)
            }
        }
        // Only immutable packaged phrases, never expansion with names, dates or contact data.
        for(lang in languages){
            val pack=app.assets.open("localization/$lang.json").bufferedReader().use{org.json.JSONObject(it.readText())}
            for(key in pack.keys().asSequence().sorted()){
                val text=pack.getString(key)
                if('{' in text || '}' in text)continue
                when {
                    key.startsWith("content.guide.") -> add(text,lang,guide)
                    key.startsWith("content.sentence.") || key.startsWith("content.composition.") ->
                        add(text,lang,patient)
                }
            }
        }
        return result.toList()
    }

    fun start(context: Context, language: String, inspectOnly:Boolean=false): Boolean {
        if (!running.compareAndSet(false, true)) return false
        cancelled = false
        val app = context.applicationContext
        val patientId = AacPatientImages.store(app).currentPatientId()
        val selected = AacPatientVoiceSettings.selectionToken(app)
        Thread {
            try {
                fun valid()=!cancelled && patientId==AacPatientImages.store(app).currentPatientId() &&
                    selected==AacPatientVoiceSettings.selectionToken(app)
                val speed=AacPatientVoiceSettings.speed(app)
                val phrases=plan(app,language,AacPatientVoiceSettings.voice(app,false),AacPatientVoiceSettings.voice(app,true))
                val cache=AacSpeechCache(app)
                val coordinator by lazy { AacSpeechCoordinator(cache,OpenAiAacSpeechApiClient(app)) }
                val missing=mutableListOf<Phrase>()
                var ready=0
                for(phrase in phrases){
                    if(!valid())return@Thread
                    if(cache.getGeneratedSpeechFile(phrase.text,phrase.language,phrase.voice,speed)!=null)ready++
                    else missing.add(phrase)
                }
                // A fresh cache scan on every confirmed invocation skips completed work after restart.
                if(!inspectOnly)for((index,phrase) in missing.take(50).withIndex()){
                    if(!valid())return@Thread
                    status=com.rehab2.settings.L10n.message("screen.monitor.0883f306875c","p0" to (index+1),"p1" to minOf(50,missing.size),"p2" to ready)
                    coordinator.getOrGenerateSpeechFile(phrase.text,phrase.language,phrase.voice,speed,allowLegacyFallback=false)
                    if(cache.getGeneratedSpeechFile(phrase.text,phrase.language,phrase.voice,speed)!=null)ready++
                }
                if(valid())status=com.rehab2.settings.L10n.message("screen.monitor.bf2d1bd7f75c",
                    "p0" to com.rehab2.settings.L10n.message("screen.monitor.cd8307698936"),"p1" to ready,"p2" to phrases.size)
            } catch (_: Exception) { status = com.rehab2.settings.L10n.message("screen.monitor.b8f6c9511390") }
            finally { running.set(false) }
        }.start()
        return true
    }
}
