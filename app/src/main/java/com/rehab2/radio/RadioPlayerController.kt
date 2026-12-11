package com.rehab2.radio

import android.content.Context
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray
import org.json.JSONObject

class RadioPlayerController(
    private val context: Context,
    private val onStatusChanged: (Status) -> Unit,
    private val onDebug: (String) -> Unit = {},
    private val onPlaybackChanged: (Boolean, Boolean) -> Unit = { _, _ -> }
) {
    enum class Status { LOADING, PLAYING, ERROR;
        fun label(context: Context) = com.rehab2.settings.L10n.uiText(context, "screen.radio.status.$name")
    }
    private var volumeBeforeDucking: Float? = null

    private val renderers = object:androidx.media3.exoplayer.DefaultRenderersFactory(context) {
        override fun buildAudioSink(c:Context, floatOutput:Boolean, playbackParams:Boolean):androidx.media3.exoplayer.audio.AudioSink =
            androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(c)
                .setAudioProcessors(arrayOf(RadioLevelProcessor())).build()
    }
    private val player: ExoPlayer = ExoPlayer.Builder(context,renderers).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                onPlaybackChanged(isPlaying, playbackState == Player.STATE_ENDED)
                trace("player state=$playbackState playWhenReady=$playWhenReady isPlaying=$isPlaying")
                when (playbackState) {
                    Player.STATE_BUFFERING -> onStatusChanged(Status.LOADING)
                    Player.STATE_READY -> {
                        if (isPlaying) {
                            onStatusChanged(Status.PLAYING)
                        }
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onPlaybackChanged(isPlaying, playbackState == Player.STATE_ENDED)
                trace("isPlaying=$isPlaying")
                if (isPlaying) {
                    onStatusChanged(Status.PLAYING)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                trace("player error=${error.errorCodeName}: ${error.message}")
                onStatusChanged(Status.ERROR)
            }
        })
    }

    init {
        RadioDuckingCoordinator.register(this)
    }

    fun play(url: String) {
        RadioLevelReference.reset()
        trace("play request url=${url.take(120)}")
        onStatusChanged(Status.LOADING)
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
        trace("playWhenReady=true state=${player.playbackState}")
    }

    fun stop() {
        trace("stop request isPlaying=${player.isPlaying}")
        restoreDucking()
        player.stop()
    }

    /** Same focus, media stream and ducking path; never log a personal local filename. */
    fun playLocal(file: java.io.File) {
        require(file.isFile && file.canRead())
        RadioLevelReference.reset()
        trace("play local media")
        onStatusChanged(Status.LOADING)
        player.setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(file)))
        player.prepare()
        player.playWhenReady = true
    }

    fun pause() { player.pause() }
    fun resume() {
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.play()
    }

    fun release() {
        RadioDuckingCoordinator.unregister(this)
        restoreDucking()
        player.release()
    }

    fun isPlaying(): Boolean {
        return player.isPlaying
    }

    fun applyDucking(duckingPercent: Int) {
        // Also duck buffering/new stations before their first audible sample.
        val normalizedPercent = duckingPercent.coerceIn(0, 100)
        if (normalizedPercent <= 0) return
        if (volumeBeforeDucking == null) {
            volumeBeforeDucking = player.volume
        }
        val duckedVolume = (volumeBeforeDucking ?: player.volume) * (100 - normalizedPercent) / 100f
        player.volume = duckedVolume.coerceIn(0f, 1f)
        trace("ducking applied percent=$normalizedPercent volume=${player.volume}")
    }

    fun restoreDucking() {
        val previousVolume = volumeBeforeDucking ?: return
        player.volume = previousVolume.coerceIn(0f, 1f)
        volumeBeforeDucking = null
        trace("ducking restored volume=${player.volume}")
    }

    private fun trace(message: String) {
        Log.d(TAG, message)
        val event = "RADIO $message"
        appendAudioDiagnosticEvent(event)
        onDebug(event)
    }

    private fun appendAudioDiagnosticEvent(event: String) {
        val prefs = context.getSharedPreferences(PREFS_AUDIO_DIAGNOSTICS, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_AUDIO_EVENTS, "[]").orEmpty()
        val sourceArray = runCatching { JSONArray(existing) }.getOrElse { JSONArray() }
        val events = mutableListOf<JSONObject>()
        for (index in 0 until sourceArray.length()) {
            sourceArray.optJSONObject(index)?.let(events::add)
        }
        events += JSONObject()
            .put("timestamp", System.currentTimeMillis())
            .put("event", event.take(180))
        val targetArray = JSONArray()
        events.takeLast(AUDIO_EVENT_LIMIT).forEach { targetArray.put(it) }
        prefs.edit().putString(KEY_AUDIO_EVENTS, targetArray.toString()).apply()
    }

    private companion object {
        const val TAG = "RadioPlayerController"
        const val PREFS_AUDIO_DIAGNOSTICS = "audio_diagnostics"
        const val KEY_AUDIO_EVENTS = "audio_events"
        const val AUDIO_EVENT_LIMIT = 20
    }
}
