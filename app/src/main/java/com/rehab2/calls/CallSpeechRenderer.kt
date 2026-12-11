package com.rehab2.calls

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.rehab2.aac.*
import java.io.File
import java.util.concurrent.Executors

/** Tablet-owned speech/cache only. Never installs credentials or synthesizes meaning on the phone. */
class CallSpeechRenderer(private val context:Context, private val folder:File, private val ownerCurrent:()->Boolean) {
    private val ui=Handler(Looper.getMainLooper())
    private val delivery=CallSpeechDelivery()
    private val copyWorker=Executors.newSingleThreadExecutor()
    private val speechWorker=java.util.concurrent.ThreadPoolExecutor(1,1,0L,java.util.concurrent.TimeUnit.MILLISECONDS,
        java.util.concurrent.ArrayBlockingQueue<Runnable>(1),java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy())
    private val cache=AacSpeechCache(context)
    private val coordinator=AacSpeechCoordinator(cache,OpenAiAacSpeechApiClient(context))
    @Volatile private var closed=false
    private var sourceInput:java.io.InputStream?=null
    private val retainedSource=java.util.concurrent.atomic.AtomicReference<File?>()
    fun cancel(){delivery.cancel();ui.removeCallbacksAndMessages(null);runCatching{sourceInput?.close()};sourceInput=null;retainedSource.getAndSet(null)?.delete();speechWorker.queue.clear()}
    fun render(selection:CallSpeechSelection,guide:Boolean,target:String,original:File,originalRate:Float=1f,send:(File,CallSpeechSelection.Choice,Float)->Unit){
        cancel()
        if(closed||!ownerCurrent())return
        val token=delivery.begin()
        val settings=AacPatientVoiceSettings.selectionToken(context)
        val current={ !closed&&delivery.current(token)&&ownerCurrent()&&settings==AacPatientVoiceSettings.selectionToken(context) }
        val choice=selection.choose(target)
        val fallback=CallSpeechSelection.Choice(selection.original,selection.sourceLanguage,target!=selection.sourceLanguage)
        fun finish(file:File?,actual:CallSpeechSelection.Choice,rate:Float=originalRate){
            if(current()&&file!=null&&file.isFile&&file.length() in 45..8L*1024*1024&&delivery.claim(token)){
                val old=retainedSource.getAndSet(null);if(old!=file)old?.delete()
                send(file,actual,rate)
            }
        }
        if(choice.language==selection.sourceLanguage){finish(original,choice);return}
        // Keep the source descriptor alive while Android releases a temporary local TTS file.
        val input=runCatching{original.inputStream()}.getOrNull()?:return
        sourceInput=input
        val retained=java.util.concurrent.atomic.AtomicReference<File?>()
        val voice=AacPatientVoiceSettings.voice(context,guide)
        val speed=AacPatientVoiceSettings.speed(context)
        // This is a bounded wait for an already-known translation, never for a guessed meaning.
        ui.postDelayed({finish(retained.get(),fallback)},12000)
        copyWorker.execute {
            val saved=runCatching {
                input.use {
                    check(current());check(folder.isDirectory||folder.mkdirs())
                    val file=File(folder,"original-${java.util.UUID.randomUUID()}.wav")
                    try{file.outputStream().use{out->val buffer=ByteArray(32768);var size=0
                        while(true){check(current());val n=it.read(buffer);if(n<0)break;size+=n;check(size<=8*1024*1024);out.write(buffer,0,n)}
                    };check(current());file}catch(e:Exception){file.delete();throw e}
                }
            }.getOrNull()
            if(saved==null)return@execute
            ui.post {
                if(!current()){saved.delete();return@post}
                retained.set(saved);retainedSource.set(saved)
                speechWorker.execute render@{
                    if(!current())return@render
                    val prepared=runCatching {
                        val file=coordinator.getOrGenerateSpeechFile(choice.text,choice.language,voice,speed,allowLegacyFallback=false)?:return@runCatching null
                        check(current())
                        // Same single preparation as local speech; no new gain/speed adjustment.
                        SpeechPlaybackPreparation.prepare(context,file,current)
                    }.getOrNull()
                    ui.post { finish(prepared?:saved,if(prepared==null)fallback else choice,if(prepared==null)originalRate else 1f) }
                }
            }
        }
    }
    fun close(){closed=true;cancel();copyWorker.shutdownNow();speechWorker.shutdownNow()}
}
