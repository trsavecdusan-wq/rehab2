package com.rehab2.radio

import kotlin.math.*

/** Levels before player volume/ducking. No samples or recordings are retained. */
object RadioLevelReference {
    private val energy = DoubleArray(300)
    private var count = 0
    private var index = 0
    // Conservative initial reference from the SM-T575 output capture (radio
    // approximately -11 to -12 dBFS). Subsequent speech follows measured radio.
    private var lastTarget = -12
    @Synchronized fun reset() { count=0;index=0 }
    @Synchronized fun addBlock(meanSquare:Double) {
        if(!meanSquare.isFinite() || meanSquare<0)return
        energy[index]=meanSquare;index=(index+1)%energy.size;count=min(count+1,energy.size)
    }
    @Synchronized fun targetDb():Int {
        if(count<25)return lastTarget
        val peak=energy.take(count).maxOrNull()?:return lastTarget
        val active=energy.take(count).filter { it>=max(0.000009,peak*0.01) }
        if(active.isEmpty())return lastTarget
        // Match measured active radio energy within a conservative limiter envelope.
        // This is a sample-level reference, not a perceptual loudness measurement.
        lastTarget=(10*log10(active.average())).roundToInt().coerceIn(-16,-10)
        return lastTarget
    }
}
