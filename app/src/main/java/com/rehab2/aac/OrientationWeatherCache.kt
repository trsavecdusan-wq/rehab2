package com.rehab2.aac

import android.content.Context
import android.os.SystemClock
import java.util.Calendar
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Date taps never wait for weather. Only a fresh same-day/language/source snapshot is used. */
object OrientationWeatherCache {
    private val worker=Executors.newSingleThreadExecutor()
    private val busy=AtomicBoolean(false)
    @Volatile private var key=""
    @Volatile private var sentence:String?=null
    @Volatile private var fetched=0L
    @Volatile private var attempted=0L
    private fun key(url:String,lang:String):String {
        val now=Calendar.getInstance()
        return "$url|$lang|${now.timeZone.id}|${now.get(Calendar.YEAR)}|${now.get(Calendar.DAY_OF_YEAR)}"
    }
    fun fresh(c:Context,lang:String):String? {
        val s=StatusOrientationSettings.load(c)
        return sentence?.takeIf { s.speakWeather && key==key(s.weatherSourceUrl,lang) && SystemClock.elapsedRealtime()-fetched<600000 }
    }
    fun warm(c:Context,lang:String) {
        val s=StatusOrientationSettings.load(c)
        if(!s.enabled||!s.speakWeather||s.weatherSourceUrl.isBlank())return
        val requestedKey=key(s.weatherSourceUrl,lang);val now=SystemClock.elapsedRealtime()
        if(key==requestedKey&&now-attempted<if(sentence==null)60000 else 600000)return
        if(!busy.compareAndSet(false,true))return
        attempted=now
        worker.execute { try {
            val result=WeatherClient.fetchOrientationSentence(c.applicationContext,s.weatherSourceUrl,lang)
            sentence=result;fetched=SystemClock.elapsedRealtime();key=requestedKey
        }finally{busy.set(false)} }
    }
}
