package com.rehab2.patient

import android.content.Context
import com.rehab2.aac.AacPatientImages
import org.json.JSONObject

/** Compatibility document remains authoritative; updates share the switcher's transaction lock. */
object ProfileDocument {
    val revision=java.util.concurrent.atomic.AtomicLong()
    fun read(c:Context,owner:String=AacPatientImages.store(c).currentPatientId()) =
        JSONObject(String(AacPatientImages.profiles(c).profileFor(owner),Charsets.UTF_8))
    fun update(c:Context,owner:String=AacPatientImages.store(c).currentPatientId(),activeOnly:Boolean=true,change:(JSONObject)->Unit) {
        AacPatientImages.profiles(c).updateProfile(owner,activeOnly) { bytes->
            val json=JSONObject(String(bytes,Charsets.UTF_8));change(json);json.toString(2).toByteArray(Charsets.UTF_8)
        }
        revision.incrementAndGet()
    }
}
