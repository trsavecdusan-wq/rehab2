package com.rehab2.recovery

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Last-resort local speech for the native recovery screen. Does not open patient files,
 * caches, credentials, calls or a network provider. Latest selection always wins. */
internal class RecoverySpeech(context:Context,private val unavailable:()->Unit) {
    private val main=Handler(Looper.getMainLooper())
    private val audio=context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var engine:TextToSpeech?=null
    private var ready=false
    private var failed=false
    private var closed=false
    private var generation=0L
    private var pending:Pair<String,String>?=null
    private var focus=false
    private val focusListener=AudioManager.OnAudioFocusChangeListener { change ->
        if(change==AudioManager.AUDIOFOCUS_LOSS||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)main.post{stop()}
    }
    init {
        engine=TextToSpeech(context.applicationContext) { status -> main.post {
            if(!closed) {
                ready=status==TextToSpeech.SUCCESS;failed=!ready
                if(ready)pending?.let{play(it.first,it.second)} else if(pending!=null){stop();unavailable()}
            }
        }}
        engine?.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
            override fun onStart(id:String?) {}
            override fun onDone(id:String?){finish(id,false)}
            @Deprecated("TTS compatibility") override fun onError(id:String?){finish(id,true)}
            override fun onError(id:String?,errorCode:Int){finish(id,true)}
            override fun onStop(id:String?,interrupted:Boolean){finish(id,false)}
        })
    }
    fun speak(text:String,language:String) {
        if(closed)return
        stop();pending=text to language
        when {failed->{pending=null;unavailable()};ready->play(text,language)}
    }
    private fun play(text:String,language:String) {
        if(closed)return
        val tts=engine?:return
        val token=generation
        val result=runCatching {
            val locale=Locale.forLanguageTag(language)
            val voice=tts.voices?.filter{!it.isNetworkConnectionRequired&&it.locale.language==locale.language}?.sortedBy{it.name}?.firstOrNull()
                ?: error("LOCAL_VOICE_UNAVAILABLE")
            check(tts.setVoice(voice)==TextToSpeech.SUCCESS)
            tts.setSpeechRate(1f)
            tts.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            @Suppress("DEPRECATION") val granted=audio.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            check(granted==AudioManager.AUDIOFOCUS_REQUEST_GRANTED);focus=true
            check(tts.speak(text,TextToSpeech.QUEUE_FLUSH,Bundle(),token.toString())==TextToSpeech.SUCCESS)
        }
        if(result.isFailure){stop();unavailable();return}
        main.postDelayed({if(!closed&&generation==token&&pending!=null){stop();unavailable()}},15000)
    }
    private fun finish(id:String?,error:Boolean)=main.post {
        if(!closed&&id==generation.toString()) {stop();if(error)unavailable()}
    }
    private fun stop() {
        generation++;pending=null
        engine?.stop()
        if(focus){@Suppress("DEPRECATION") audio.abandonAudioFocus(focusListener);focus=false}
    }
    fun close(){if(closed)return;closed=true;stop();main.removeCallbacksAndMessages(null);engine?.shutdown();engine=null}
}
