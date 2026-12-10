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
    private val words=setOf("new","checking","connected","completed","failed","disconnected","closed","stable","have-local-offer","have-remote-offer","gathering","complete","host","srflx","prflx","relay","udp","tcp","tls","unknown","live","ended","muted","off","on","patient","peer","poll","signal","ice","consent","transcribe","review","selection","offer","answer","restart","media","audio","video","permission","page","stats","start","accept","end","idle","ringing","accepted","all","local-test","NotAllowedError","NotReadableError","NotFoundError","OverconstrainedError","SecurityError","AbortError","InvalidStateError","OperationError","TypeError","TimeoutError","SocketTimeoutException","UnknownHostException","ConnectException","SSLHandshakeException","IOException","CancellationException","UNKNOWN","AUDIO_SOURCE_START_FAILED","MEDIA_UNAVAILABLE","RETRY_LIMIT","CONNECT_TIMEOUT","SESSION_MISMATCH","PROTOCOL_MISMATCH","WEBVIEW_ERROR","ICE_CONFIG_INVALID","BACKEND_FAILURE","NETWORK_TIMEOUT","SIGNAL_FAILURE")
    private fun file(c:Context):File {
        val store=com.rehab2.aac.AacPatientImages.store(c)
        val owner=store.currentPatientId()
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
        if(!event.matches(Regex("[A-Z_]{1,48}")))return
        val safe=JSONObject()
        for(key in values.keys())if(key in fields){val v=values.opt(key)
            when(v){is Boolean->safe.put(key,v);is Number->if(v.toDouble().isFinite()&&v.toDouble() in 0.0..1.0e15)safe.put(key,v)
                is String->if(v in words||v.matches(Regex("HTTP_[1-5][0-9]{2}|ICE_[0-9]{3}|[0-9]{1,3}(\\.[0-9]{1,6}){1,4}")))safe.put(key,v)}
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
    @Synchronized fun report(c:Context):String {
        fun permission(p:String)=androidx.core.content.ContextCompat.checkSelfPermission(c,p)==PackageManager.PERMISSION_GRANTED
        val web=if(Build.VERSION.SDK_INT>=26)android.webkit.WebView.getCurrentWebViewPackage()?.versionName else "unavailable"
        return "NovaRehab — DIAGNOSTIKA KLICEV\nApp ${com.rehab2.BuildConfig.VERSION_NAME} / ${com.rehab2.BuildConfig.VERSION_CODE}; Android ${Build.VERSION.SDK_INT}; WebView $web\nNetwork ${network(c)}\nCAMERA=${permission(android.Manifest.permission.CAMERA)} RECORD_AUDIO=${permission(android.Manifest.permission.RECORD_AUDIO)} MODIFY_AUDIO_SETTINGS=${permission(android.Manifest.permission.MODIFY_AUDIO_SETTINGS)}\nPoročila: ${CallReportQueue.status}\nSamo tehnični dogodki; brez posnetkov, prepisov, imen, naslovov in ključev. Zadnjih največ 400 dogodkov.\n\n"+runCatching{file(c).readText()}.getOrDefault("Ni dogodkov klica.")
    }
}
