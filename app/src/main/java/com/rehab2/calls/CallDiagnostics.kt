package com.rehab2.calls

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import org.json.JSONObject
import java.io.File

/** Fixed-schema technical events only. Never SDP, candidates, URLs, credentials or conversation text. */
object CallDiagnostics {
    private val fields=setOf("state","signaling","ice","gathering","stage","error","attempt","ms","audio","video","turn","relay","local","remote","rtt","bytesSent","bytesReceived","frames","width","height","protocol","code","configured","version","generation","packetsLost","jitterMs","concealedSamples","totalSamplesReceived","sampleRate","channels","samples","peakPpm","rmsPpm","dcPpm","clippedSamples","volumePermille","ratePermille")
    private val words=setOf("new","checking","connected","completed","failed","disconnected","closed","stable","have-local-offer","have-remote-offer","gathering","complete","host","srflx","prflx","relay","udp","tcp","tls","unknown","live","ended","muted","off","on","patient","peer","poll","signal","ice","consent","transcribe","review","selection","offer","answer","restart","media","audio","video","permission","page","stats","start","accept","end","idle","ringing","accepted","all","local-test","NotAllowedError","NotReadableError","NotFoundError","OverconstrainedError","SecurityError","AbortError","InvalidStateError","OperationError","ReferenceError","SyntaxError","InvalidAccessError","RTCError","TypeError","TimeoutError","SocketTimeoutException","UnknownHostException","ConnectException","SSLHandshakeException","IOException","CancellationException","UNKNOWN","AUDIO_SOURCE_START_FAILED","MEDIA_UNAVAILABLE","RETRY_LIMIT","CONNECT_TIMEOUT","SESSION_MISMATCH","PROTOCOL_MISMATCH","WEBVIEW_ERROR","ICE_CONFIG_INVALID","BACKEND_FAILURE","NETWORK_TIMEOUT","SIGNAL_FAILURE")
    internal fun scope(c:Context)=DiagnosticSnapshot.Scope(CallContactStore.patient(c),CallNetwork.peer(c),
        com.rehab2.aac.LiveBackend.bindingRevision())
    internal fun review(c:Context):DiagnosticSnapshot {
        val expected=scope(c)
        val snapshot=DiagnosticSnapshot(expected,report(c,expected.profile))
        snapshot.display(scope(c))
        return snapshot
    }
    private fun file(c:Context,expected:String?=null):File {
        val store=com.rehab2.aac.AacPatientImages.store(c)
        val owner=store.currentPatientId()
        check(expected==null || expected==owner)
        // Historical diagnostics belong only to the original patient, never to a new profile.
        if(store.ownsLegacyImages(owner))return File(c.noBackupFilesDir,"call-diagnostics.jsonl")
        return File(c.noBackupFilesDir,"aac-patients/$owner/call-diagnostics.jsonl").also { it.parentFile?.mkdirs() }
    }
    fun network(c:Context):String=runCatching {
        val m=c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        if(Build.VERSION.SDK_INT>=23){val n=m.getNetworkCapabilities(m.activeNetwork)?:return@runCatching "OFFLINE"
            when{n.hasTransport(NetworkCapabilities.TRANSPORT_VPN)->"VPN";n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)->"WIFI";n.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)->"MOBILE";n.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)->"ETHERNET";else->"OTHER"}
        }else if(m.activeNetworkInfo?.isConnected==true)"ONLINE" else "OFFLINE"
    }.getOrDefault("UNKNOWN")
    @Synchronized fun event(c:Context,event:String,values:JSONObject=JSONObject()) {
        if(DiagnosticSnapshot.event(event)==null)return
        val safe=JSONObject()
        for(key in values.keys())if(key in fields){val v=values.opt(key)
            when(v){is Boolean->safe.put(key,v);is Number->if(v.toDouble().isFinite()&&v.toDouble() in 0.0..1.0e15)safe.put(key,v)
                is String->if(v in words||DiagnosticSnapshot.code(key,v))safe.put(key,v)}
        }
        runCatching {
            val now=java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX",java.util.Locale.ROOT).format(java.util.Date())
            val row=JSONObject().put("time",now).put("elapsedMs",android.os.SystemClock.elapsedRealtime()).put("app",com.rehab2.BuildConfig.VERSION_NAME).put("code",com.rehab2.BuildConfig.VERSION_CODE).put("network",network(c)).put("event",event).put("details",safe)
            val f=file(c);val lines=if(f.isFile)f.readLines().takeLast(399)else emptyList()
            val atomic=android.util.AtomicFile(f);val out=atomic.startWrite()
            try{out.write((lines.plus(row.toString()).joinToString("\n")+"\n").toByteArray());atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}
        }
    }
    fun failure(c:Context,stage:String,e:Throwable){val error=if(e is com.rehab2.aac.LiveBackend.HttpFailure)"HTTP_${e.code}" else e.javaClass.simpleName
        event(c,"REQUEST_FAILED",JSONObject().put("stage",stage).put("error",if(error in words||error.startsWith("HTTP_"))error else "UNKNOWN"))}
    @Synchronized fun report(c:Context,expected:String=CallContactStore.patient(c)):String {
        fun permission(p:String)=androidx.core.content.ContextCompat.checkSelfPermission(c,p)==PackageManager.PERMISSION_GRANTED
        val language=com.rehab2.settings.L10n.ui(c)
        fun t(key:String)=com.rehab2.settings.L10n.text("diagnostics.$key",language)
        fun granted(p:String)=t(if(permission(p))"allowed" else "denied")
        fun net(value:String)=t("network."+value.takeIf{it in setOf("OFFLINE","MOBILE","OTHER","ONLINE","UNKNOWN","WIFI","ETHERNET","VPN")}.orEmpty().ifEmpty{"UNKNOWN"})
        val web=if(Build.VERSION.SDK_INT>=26)android.webkit.WebView.getCurrentWebViewPackage()?.versionName else null
        val rows=runCatching{file(c,expected).readLines().takeLast(400)}.getOrDefault(emptyList()).mapNotNull{line->runCatching{JSONObject(line)}.getOrNull()}
        return buildString {
            append("REHAB — ").append(t("title")).append('\n')
            append(t("version")).append(": ${com.rehab2.BuildConfig.VERSION_NAME} / ${com.rehab2.BuildConfig.VERSION_CODE}; Android ${Build.VERSION.SDK_INT}; WebView ${web?:t("unknown")}\n")
            append(t("network")).append(": ").append(net(network(c))).append('\n')
            append(t("camera")).append(": ").append(granted(android.Manifest.permission.CAMERA)).append('\n')
            append(t("microphone")).append(": ").append(granted(android.Manifest.permission.RECORD_AUDIO)).append('\n')
            append(t("audioSettings")).append(": ").append(granted(android.Manifest.permission.MODIFY_AUDIO_SETTINGS)).append('\n')
            append(t("reports")).append(": ").append(CallReportQueue.status(c,expected)).append('\n')
            append(t("privacy")).append("\n\n")
            if(rows.isEmpty())append(t("empty"))
            rows.forEach { row->
                val date=runCatching{java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX",java.util.Locale.ROOT).parse(row.optString("time"))}.getOrNull()
                append(t("time")).append(": ").append(date?.let{com.rehab2.settings.L10n.date(it.time,language)}?:t("unknown"))
                append(" · ").append(t("network")).append(": ").append(net(row.optString("network"))).append('\n')
                append(t("event")).append(": ").append(DiagnosticSnapshot.event(row.optString("event"))?:"UNKNOWN").append('\n')
                val details=row.optJSONObject("details")?:JSONObject()
                for(key in details.keys())if(key in fields){val value=details.opt(key)
                    // Same allowlist as storage; machine error/state codes remain exact for remote support.
                    val display=when(value){is Boolean->com.rehab2.settings.L10n.text(if(value)"value.on" else "value.off",language)
                        is Number->if(value.toDouble().isFinite()&&value.toDouble() in 0.0..1.0e15)com.rehab2.settings.L10n.number(value,language) else null
                        is String->value.takeIf{it in words||DiagnosticSnapshot.code(key,it)}
                        else->null}
                    if(display!=null)append(t("field.$key")).append(" [$key]: ").append(display).append('\n')
                }
                append('\n')
            }
        }
    }
}
