package com.rehab2.calls

/** Only the report already on screen may leave the activity. No persistence across recreation. */
internal class DiagnosticSnapshot(private val scope:Scope, private val view:String) {
    data class Scope(val profile:String,val peer:Boolean,val revision:Long)
    init { require(scope.profile.isNotBlank() && scope.revision % 2L == 0L) }
    fun display(now:Scope):String {
        check(now==scope)
        return view
    }

    companion object {
        // The WebView bridge must not turn a free-form event name into a log channel.
        private val events=setOf(
            "AAC_AUDIO_OFFER","AAC_HEARD_LANGUAGE_CHANGED","AAC_IMAGE_READY","AAC_IMAGE_UNAVAILABLE",
            "AAC_MIC_GATE","AAC_MIC_RELEASE","AAC_OUTPUT_RESTORED","ASSET_QUEUE_FULL","ASSET_SEND_FAILED",
            "ASSET_SEND_TIMEOUT","AUDIO_ROUTE","AUDIO_ROUTE_FAILED","AUDIO_ROUTE_RESTORE_FAILED","BOOT",
            "CALL_ERROR","CALL_STATE","CONNECTED","FINAL_REPORT_PENDING","FIRST_REMOTE_VIDEO_FRAME",
            "HISTORY_WRITE_FAILED","ICE_CONFIG","ICE_ERROR","ICE_GATHERING","ICE_REFRESH_FAILED",
            "ICE_REJECTED","ICE_STATE","LOCAL_CANDIDATE","LOCAL_MEDIA","LOCAL_TRACK_ENDED","MEDIA_RELEASED",
            "MEDIA_REQUEST","MEDIA_VIEW_CLOSED","MEDIA_VIEW_CREATED","NATIVE_GATE_ACK",
            "NATIVE_GATE_DECISION","NATIVE_GATE_FAILED","NATIVE_GATE_TIMEOUT","NETWORK_CHANGED","PAGE_READY",
            "PEER_STATE","PLAYBACK_ERROR","PREVIEW_ERROR","PUSH_ALREADY_PRESENTED",
            "PUSH_NOTIFICATIONS_DISABLED","PUSH_NOTIFICATION_FAILED","PUSH_NOTIFICATION_POSTED",
            "PUSH_RECEIVED","RECEIVED_MEDIA","RECONNECT","REMOTE_AAC_FINISHED","REMOTE_AAC_PCM",
            "REMOTE_AAC_STARTED","REMOTE_AUDIO_FAILED","REMOTE_TRACK","REQUEST_FAILED","REQUEST_OK",
            "SDP_RECEIVED","SDP_SENT","SELECTED_PAIR","SIGNALING_STATE","SIGNAL_ERROR","SIGNAL_REJECTED",
            "STALE_ICE","STATS_ERROR","TERMINAL_ERROR","TRANSCRIPTION_ERROR","UNKNOWN","WEBVIEW_ERROR",
            "WEB_PERMISSION"
        )
        fun event(name:String)=name.takeIf{it in events}
        fun code(field:String,value:String)=when(field){
            "version" -> value.matches(Regex("[0-9]{1,3}([.][0-9]{1,6}){1,2}"))
            "code","error" -> value.matches(Regex("HTTP_[1-5][0-9]{2}|ICE_[0-9]{3}"))
            else -> false
        }
    }
}
