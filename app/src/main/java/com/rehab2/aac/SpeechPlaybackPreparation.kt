package com.rehab2.aac

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/** Private disposable playback derivatives. Never changes source recordings or their speed. */
object SpeechPlaybackPreparation {
    @Synchronized fun prepare(c: Context, source: File, current: () -> Boolean): File {
        check(current())
        val radioDb=com.rehab2.radio.RadioLevelReference.targetDb()
        // Equal active RMS remained too quiet in the user's SM-T575 listening test.
        // A bounded speech-only presence offset precedes the existing look-ahead
        // limiter; neither radio volume nor the shared system slider is changed.
        val targetDb=(radioDb+6).coerceIn(-10,-6)
        val hash = MessageDigest.getInstance("SHA-256")
        source.inputStream().use { input ->
            val bytes = ByteArray(32768)
            while (true) { check(current()); val count = input.read(bytes); if (count < 0) break; hash.update(bytes, 0, count) }
        }
        val name = "852_clarity6_headroom3_${targetDb}_" + hash.digest().joinToString("") { "%02x".format(it) }
        val directory = File(c.cacheDir, "speech-level-848").apply { check(isDirectory || mkdirs()) }
        val target = File(directory, "$name.wav")
        if (target.isFile && target.length() > 44) { target.setLastModified(System.currentTimeMillis()); return target }
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            extractor.setDataSource(source.absolutePath)
            val track = (0 until extractor.trackCount).first { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            decoder = codec; codec.configure(format, null, null, 0); codec.start()
            val samples = ArrayList<FloatArray>()
            var total = 0; var inputDone = false; var outputDone = false
            val info = MediaCodec.BufferInfo()
            val deadline = SystemClock.elapsedRealtime() + 15000
            while (!outputDone) {
                check(current() && SystemClock.elapsedRealtime() < deadline)
                if (!inputDone) {
                    val index = codec.dequeueInputBuffer(5000)
                    if (index >= 0) {
                        val buffer = codec.getInputBuffer(index)!!; buffer.clear()
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) { codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true }
                        else { codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0); extractor.advance() }
                    }
                }
                val index = codec.dequeueOutputBuffer(info, 5000)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val output = codec.outputFormat
                    rate = output.getInteger(MediaFormat.KEY_SAMPLE_RATE); channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    encoding = if (output.containsKey("pcm-encoding")) output.getInteger("pcm-encoding") else AudioFormat.ENCODING_PCM_16BIT
                    require(channels in 1..2 && encoding in setOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_PCM_FLOAT))
                } else if (index >= 0) {
                    val buffer = codec.getOutputBuffer(index)!!.order(ByteOrder.LITTLE_ENDIAN)
                    buffer.position(info.offset); buffer.limit(info.offset + info.size)
                    val values = FloatArray(info.size / if (encoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2) {
                        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) buffer.float else buffer.short / 32768f
                    }
                    total += values.size; check(total <= 8_000_000)
                    samples.add(values)
                    outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    codec.releaseOutputBuffer(index, false)
                }
            }
            check(current() && total > 0)
            val input = FloatArray(total); var position = 0
            samples.forEach { it.copyInto(input, position); position += it.size }
            val output = SpeechLeveling.process(input, rate, channels,targetDb)
            android.util.Log.d("AacAudioPlayer","level radioReferenceDb=$radioDb targetDb=$targetDb samples=$total; source unchanged")
            val wav = ByteBuffer.allocate(44 + output.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".toByteArray()).putInt(36 + output.size * 2).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(channels.toShort()).putInt(rate).putInt(rate * channels * 2)
                .putShort((channels * 2).toShort()).putShort(16).put("data".toByteArray()).putInt(output.size * 2)
            output.forEach { wav.putShort((it * 32767).toInt().toShort()) }
            check(current())
            val pending = File(directory, "$name.pending")
            pending.writeBytes(wav.array()); check(pending.renameTo(target))
            var size = directory.listFiles().orEmpty().sumOf { it.length() }
            directory.listFiles().orEmpty().filter { it != target }.sortedBy { it.lastModified() }.forEach {
                if (size > 64_000_000) { val length = it.length(); if (it.delete()) size -= length }
            }
            return target
        } finally { runCatching { decoder?.stop() }; decoder?.release(); extractor.release() }
    }
}
