package com.rehab2.aac

import kotlin.math.*

/** Sample-domain leveling, not a claim of measured perceptual loudness on the tablet. */
object SpeechLeveling {
    // SM-T575 output capture exposed an inter-sample overshoot with -1.5 dBFS.
    // Keep additional headroom for Android's reconstruction/resampling filter.
    const val CEILING = 0.70794576f // -3 dBFS sample ceiling.
    fun process(input: FloatArray, rate: Int, channels: Int, targetDb:Int = -16): FloatArray {
        require(rate in 8000..192000 && channels in 1..2 && input.size % channels == 0)
        if (input.isEmpty()) return input.copyOf()
        val source = speechTone(input, rate, channels)
        val frames = input.size / channels
        val block = max(1, rate / 50)
        val energies = (0 until frames step block).map { start ->
            var sum = 0.0
            val end = min(frames, start + block)
            for (i in start * channels until end * channels) {
                val value = source[i]
                sum += value * value
            }
            sqrt(sum / ((end - start) * channels))
        }
        val loudest = energies.maxOrNull() ?: 0.0
        if (loudest < 0.00001) return FloatArray(input.size)
        val active = energies.filter { it >= max(0.003, loudest * 0.1) }
        val rms = sqrt(active.map { it * it }.average().takeIf { it.isFinite() } ?: (loudest * loudest))
        val target = 10.0.pow(targetDb.coerceIn(-16,-6)/20.0)
        val gain = (target / rms).coerceIn(0.1, 7.94328235) // measured reference, max +18 dB
        val lookAhead = max(1, rate / 200)
        val peaks = FloatArray(frames) { frame ->
            (0 until channels).maxOf { abs(source[frame * channels + it]) }
        }
        // Monotonic queue: the limiter sees the next 5ms before applying gain.
        val queue = java.util.ArrayDeque<Int>()
        val future = FloatArray(frames)
        for (frame in frames - 1 downTo 0) {
            while (queue.isNotEmpty() && queue.first > frame + lookAhead) queue.removeFirst()
            while (queue.isNotEmpty() && peaks[queue.last] <= peaks[frame]) queue.removeLast()
            queue.addLast(frame)
            future[frame] = peaks[queue.first]
        }
        var limiter = 1.0
        val release = exp(-1.0 / (rate * 0.02))
        val result = FloatArray(input.size)
        for (frame in 0 until frames) {
            val required = min(1.0, CEILING / max(1e-12, future[frame] * gain))
            limiter = if (required < limiter) required else required + release * (limiter - required)
            val edge = min(1.0, min((frame + 1).toDouble(), (frames - frame).toDouble()) / lookAhead)
            for (channel in 0 until channels) {
                val i = frame * channels + channel
                result[i] = (source[i] * gain * limiter * edge).toFloat()
            }
        }
        return result
    }

    /** Linear speech shaping before gain/limiting; source files and duration stay intact.
     * RBJ biquads: https://www.w3.org/TR/audio-eq-cookbook/
     * 120 Hz high-pass removes low-frequency energy; a gentle 1.2 kHz +6 dB
     * shelf improves audibility on the SM-T575 (caregiver auditioned the prototype).
     */
    private fun speechTone(input: FloatArray, rate: Int, channels: Int): FloatArray {
        val data = FloatArray(input.size) { input[it].takeIf { v -> v.isFinite() } ?: 0f }
        fun filter(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) {
            val z1 = DoubleArray(channels); val z2 = DoubleArray(channels)
            for (i in data.indices) {
                val channel = i % channels; val x = data[i].toDouble()
                val y = b0 / a0 * x + z1[channel]
                z1[channel] = b1 / a0 * x - a1 / a0 * y + z2[channel]
                z2[channel] = b2 / a0 * x - a2 / a0 * y
                data[i] = y.toFloat().takeIf { it.isFinite() } ?: 0f
            }
        }
        val hp = 2 * PI * 120 / rate; val c = cos(hp); val alpha = sin(hp) / sqrt(2.0)
        filter((1+c)/2, -(1+c), (1+c)/2, 1+alpha, -2*c, 1-alpha)
        val a = 10.0.pow(6.0/40); val shelf = 2 * PI * 1200 / rate
        val cs = cos(shelf); val t = 2 * sqrt(a) * sin(shelf) / sqrt(2.0)
        filter(a*((a+1)+(a-1)*cs+t), -2*a*((a-1)+(a+1)*cs), a*((a+1)+(a-1)*cs-t),
            (a+1)-(a-1)*cs+t, 2*((a-1)-(a+1)*cs), (a+1)-(a-1)*cs-t)
        return data
    }
}
