package com.rehab2.aac

import kotlin.math.*

/** Sample-domain leveling, not a claim of measured perceptual loudness on the tablet. */
object SpeechLeveling {
    const val CEILING = 0.89125094f // -1 dBFS, including after gain; no hard clipping.
    fun process(input: FloatArray, rate: Int, channels: Int, targetDb:Int = -16): FloatArray {
        require(rate in 8000..192000 && channels in 1..2 && input.size % channels == 0)
        if (input.isEmpty()) return input.copyOf()
        val frames = input.size / channels
        val block = max(1, rate / 50)
        val energies = (0 until frames step block).map { start ->
            var sum = 0.0
            val end = min(frames, start + block)
            for (i in start * channels until end * channels) {
                val value = input[i].takeIf { it.isFinite() } ?: 0f
                sum += value * value
            }
            sqrt(sum / ((end - start) * channels))
        }
        val loudest = energies.maxOrNull() ?: 0.0
        if (loudest < 0.00001) return FloatArray(input.size)
        val active = energies.filter { it >= max(0.003, loudest * 0.1) }
        val rms = sqrt(active.map { it * it }.average().takeIf { it.isFinite() } ?: (loudest * loudest))
        val target = 10.0.pow(targetDb.coerceIn(-16,-10)/20.0)
        val gain = (target / rms).coerceIn(0.1, 7.94328235) // measured reference, max +18 dB
        val lookAhead = max(1, rate / 200)
        val peaks = FloatArray(frames) { frame ->
            (0 until channels).maxOf { abs(input[frame * channels + it].takeIf { v -> v.isFinite() } ?: 0f) }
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
        val release = exp(-1.0 / (rate * 0.08))
        val result = FloatArray(input.size)
        for (frame in 0 until frames) {
            val required = min(1.0, CEILING / max(1e-12, future[frame] * gain))
            limiter = if (required < limiter) required else required + release * (limiter - required)
            val edge = min(1.0, min((frame + 1).toDouble(), (frames - frame).toDouble()) / lookAhead)
            for (channel in 0 until channels) {
                val i = frame * channels + channel
                result[i] = ((input[i].takeIf { it.isFinite() } ?: 0f) * gain * limiter * edge).toFloat()
            }
        }
        return result
    }
}
