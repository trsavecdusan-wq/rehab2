package com.rehab2.aac

import java.io.ByteArrayOutputStream
import kotlin.math.sqrt

/** Energy endpointing only, NOT speaker/TV recognition. Never submits silence or cut-off long speech. */
class CaptureUtteranceBuffer {
    data class Segment(val pcm:ByteArray,val startMs:Long,val endMs:Long,val speechEndMs:Long)
    private val data=ByteArrayOutputStream()
    private var start=0L
    private var voiced=0
    private var quiet=0
    private var overflow=false
    fun reset(){data.reset();voiced=0;quiet=0;overflow=false}
    fun add(bytes:ByteArray,count:Int,endMs:Long):Segment? {
        var energy=0.0
        for(i in 0 until count-1 step 2){val value=((bytes[i].toInt() and 255) or (bytes[i+1].toInt() shl 8)).toShort().toInt();energy+=value.toDouble()*value}
        val active=count>=2 && sqrt(energy/(count/2))>=450
        if(active)quiet=0 else quiet+=count
        if(overflow){if(quiet>=25600)reset();return null}
        if(data.size()==0 && !active)return null
        if(data.size()==0)start=endMs-count/32
        if(active)voiced+=count
        if(data.size()+count>384000){data.reset();overflow=true;return null}
        data.write(bytes,0,count)
        if(quiet<25600)return null // 800 ms at 16 kHz PCM16 mono.
        val result=if(voiced>=12800)Segment(data.toByteArray(),start,endMs,endMs-quiet/32)else null
        reset();return result
    }
}
