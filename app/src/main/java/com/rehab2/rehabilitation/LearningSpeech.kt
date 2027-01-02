package com.rehab2.rehabilitation

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.rehab2.aac.*
import java.io.File

/** Local-only learning audio; imported voices never leave the device, communicator cache is read-only. */
class LearningSpeech(private val c:Context,private val owner:String,private val requireActivePatient:Boolean=true,private val error:()->Unit) {
    private val ui=android.os.Handler(android.os.Looper.getMainLooper())
    private var generation=0L;private var closed=false;private var ready=false;private var player:MediaPlayer?=null
    private var pending:(()->Unit)?=null
    private var initialized=false
    private val audio=c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focus=AudioManager.OnAudioFocusChangeListener{if(it<0)stop()}
    private var held=false
    private var selectedSettings=""
    private lateinit var tts:TextToSpeech
    init {tts=TextToSpeech(c){state->ui.post {initialized=true;ready=state==TextToSpeech.SUCCESS;if(!closed){val action=pending;pending=null;action?.invoke()}}}}
    private fun valid(token:Long)=!closed&&token==generation&&(!requireActivePatient||AacPatientImages.store(c).currentPatientId()==owner)&&com.rehab2.calls.CallNetwork.active==null&&selectedSettings==AacPatientVoiceSettings.selectionToken(c)
    fun stop(){generation++;pending=null;tts.stop();player?.release();player=null;if(held){audio.abandonAudioFocus(focus);held=false}}
    fun voices()=if(ready)tts.voices.orEmpty().filter{!it.isNetworkConnectionRequired}.map{it.name}.sorted() else emptyList()
    fun play(text:String,language:String,voice:String,recording:File?=null,recordingRequired:Boolean=false,guide:Boolean=false,completed:()->Unit={}) {
        stop();val token=generation;selectedSettings=AacPatientVoiceSettings.selectionToken(c)
        fun fail(){if(valid(token))error()}
        val config=if(AacPatientImages.store(c).currentPatientId()==owner) AacPatientVoiceSettings.configuration(c,guide)
            else AacSpeechApiConfig.read(c).copy(speed=AacPatientVoiceSettings.speedFor(c,owner))
        fun playFile(file:File,rate:Float=1f,actualVoice:String=config.normalizedVoiceId(),encodedSpeed:Double?=config.normalizedSpeed(),source:String="cache_verified"){if(!valid(token))return
            held=audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if(!held){fail();return}
            runCatching {player=MediaPlayer().also {p->p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                p.setDataSource(file.path);p.setOnPreparedListener{if(valid(token)){try{
                    if(rate!=1f)it.playbackParams=android.media.PlaybackParams().allowDefaults().setAudioFallbackMode(android.media.PlaybackParams.AUDIO_FALLBACK_MODE_FAIL).setPitch(1f).setSpeed(rate)
                    it.start()
                    if(AacPatientImages.store(c).currentPatientId()==owner) SpeechPlaybackDiagnostic.record(c,config.normalizedVoiceId(),actualVoice,config.normalizedSpeed(),encodedSpeed,rate,language,source)
                }catch(_:Exception){stop();error()}} else it.release()}
                p.setOnCompletionListener{if(valid(token)){stop();completed()}};p.setOnErrorListener{_,_,_->if(valid(token)){stop();error()};true};p.prepareAsync()}}
                .onFailure{stop();error()}
        }
        if(recording!=null){playFile(recording,config.normalizedSpeed().toFloat(),"unknown",null,"retained_unknown");return}
        if(recordingRequired){fail();return}
        val requestedLocal=voice.ifBlank { AacPatientVoiceSettings.local(c,guide,language).orEmpty() }
        val existing=if(requestedLocal.isBlank()&&AacPatientImages.store(c).currentPatientId()==owner)AacSpeechCache(c).getGeneratedSpeechFile(text,language,config.normalizedVoiceId(),config.normalizedSpeed()) else null
        if(existing!=null){playFile(existing);return}
        val generate:()->Unit = cue@{
            if(valid(token)) {
                if(!ready){fail();return@cue}
                try {
                    val local=tts.voices.orEmpty().filter{!it.isNetworkConnectionRequired&&it.locale.language==language}
                    val selected=local.firstOrNull{it.name==requestedLocal}?:local.sortedBy{it.name}.firstOrNull()
                    if(selected==null)fail() else {
                        val identity=listOf("learning-local-v3",tts.defaultEngine,selected.name,language,config.normalizedSpeed().toString(),text).joinToString("\u001f")
                        val hash=java.security.MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString(""){"%02x".format(it)}
                        val directory=File(c.noBackupFilesDir,"learning/$owner/speech").apply{mkdirs()}
                        val file=File(directory,"$hash.wav")
                        if(file.isFile&&file.length()>44)playFile(file,actualVoice=selected.name,source="android_tts") else {
                            if(tts.setVoice(selected)!=TextToSpeech.SUCCESS){fail();return@cue}
                            val actual=tts.voice
                            if(!LessonCollections.verifiedVoice(language,selected.name,actual?.locale?.language,
                                    actual?.name,actual?.isNetworkConnectionRequired!=false) ||
                                tts.setSpeechRate(config.normalizedSpeed().toFloat())!=TextToSpeech.SUCCESS ||
                                tts.setPitch(1f)!=TextToSpeech.SUCCESS){fail();return@cue}
                            if(!valid(token))return@cue
                            val part=File(directory,"$hash-${java.util.UUID.randomUUID()}.pending")
                            val utterance="learning-$token"
                            tts.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                                override fun onStart(id:String?){}
                                override fun onError(id:String?){if(id!=utterance)return;part.delete();ui.post{fail()}}
                                override fun onDone(id:String?){if(id!=utterance)return;ui.post{if(!valid(token))part.delete()
                                    else if(part.length()>44 && part.renameTo(file))playFile(file,actualVoice=selected.name,source="android_tts")
                                    else {part.delete();fail()}}}
                            })
                            if(tts.synthesizeToFile(text,android.os.Bundle(),part,utterance)!=TextToSpeech.SUCCESS){part.delete();fail()}
                        }
                    }
                }catch(_:Exception){fail()}
            };Unit
        }
        if(initialized)generate() else {pending=generate;ui.postDelayed({if(valid(token)&&pending!=null){pending=null;fail()}},5000)}
    }
    fun close(){stop();closed=true;tts.shutdown();ui.removeCallbacksAndMessages(null)}
}
