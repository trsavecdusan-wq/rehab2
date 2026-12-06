package com.rehab2.radio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Bit-identical passthrough; measurement happens before ExoPlayer's volume/focus gain. */
class RadioLevelProcessor:BaseAudioProcessor() {
    private var blockSize=960
    private var samples=0
    private var sum=0.0
    override fun onConfigure(input:AudioFormat):AudioFormat {
        blockSize=(input.sampleRate/50).coerceAtLeast(1)*input.channelCount
        return if(input.encoding==C.ENCODING_PCM_16BIT) input else AudioFormat.NOT_SET
    }
    override fun queueInput(input:ByteBuffer) {
        // Media3 drains the pipeline with its shared EMPTY_BUFFER. Do not copy
        // that singleton into itself through replaceOutputBuffer(0).
        if(!input.hasRemaining())return
        val measure=input.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        while(measure.remaining()>=2) {
            val v=measure.short/32768.0;sum+=v*v;samples++
            if(samples>=blockSize){RadioLevelReference.addBlock(sum/samples);samples=0;sum=0.0}
        }
        replaceOutputBuffer(input.remaining()).put(input).flip()
    }
    override fun onFlush(){samples=0;sum=0.0}
}
