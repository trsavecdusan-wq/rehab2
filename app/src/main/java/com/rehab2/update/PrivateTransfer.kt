package com.rehab2.update

import android.content.Context
import com.rehab2.aac.LiveBackend
import com.rehab2.calls.CallContactStore
import com.rehab2.calls.CallNetwork
import com.rehab2.recovery.StartupRecovery
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** Same device credential as calls. Only the pinned host sees it. No cookies or redirects. */
internal class PrivateTransfer(private val c: Context, private val code: Long, private val label: String, private val recovery:Boolean) {
    private val isPeer = CallNetwork.peer(c)
    private val profile = if (isPeer) null else CallContactStore.patient(c)
    private fun hash(value: String) = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    private fun identity(token:String) = hash("rehab-ota-v1:"+hash(token))
    private fun credential():String {
        check(CallNetwork.active==null && !StartupRecovery.needed(c) && !StartupRecovery.isolated(c))
        check(CallNetwork.peer(c)==isPeer && (isPeer || profile==CallContactStore.patient(c)))
        check(LiveBackend.url(c)==LiveBackend.CALL_SERVER && c.packageName=="com.rehab2")
        return LiveBackend.deviceToken(c)
    }
    val id=identity(credential())
    private val original=File(c.applicationInfo.sourceDir)
    private val baseline by lazy {
        check(c.applicationInfo.splitSourceDirs.isNullOrEmpty() && label=="1.2."+(code-10188))
        ApkTrust.sha256(original)
    }
    private fun body()=JSONObject().put("from",code).put("version",label)
        .put("original",baseline).apply { if (profile!=null) put("profile",profile); if(recovery)put("mode","recovery") }

    fun current(): Boolean = runCatching { identity(credential())==id }.getOrDefault(false)
    fun checkOffer(): PrivateOffer? {
        val token=credential()
        check(identity(token)==id)
        val info=try {
            LiveBackend.request(c,"/v1/calls/privateUpdate",body(),token=token,
                boundOrigin=LiveBackend.CALL_SERVER,track=false)
        } catch (failure:LiveBackend.HttpFailure) {
            // 1530d937 latestApproved: no matching release for this origin.
            if (!recovery && failure.code==404 && current()) return null
            throw failure
        }
        check(current())
        if(!recovery && info.length()==3 && info.opt("status")=="current" &&
            info.opt("original")==baseline && info.opt("from").let{ (it is Int || it is Long) && (it as Number).toLong()==code })return null
        return PrivateOffer.parse(info,code,baseline,recovery)
    }

    fun download(offer:PrivateOffer):File {
        val token=credential()
        check(identity(token)==id)
        val dir=File(c.filesDir,"updates")
        check(dir.isDirectory || dir.mkdirs())
        check(dir.usableSpace > offer.size + original.length() + 33554432L)
        val request=Request.Builder().url(LiveBackend.CALL_SERVER+"/v1/calls/privateApk")
            .header("Authorization","Bearer "+token).header("Accept-Encoding","identity")
            .post(body().put("receipt",offer.receipt).toString().toRequestBody("application/json".toMediaType())).build()
        val tmp=File.createTempFile("private-", ".apk",dir)
        try {
            client.newCall(request).execute().use { r ->
                check(r.code==200 && r.header("Content-Type")=="application/octet-stream")
                val payload=checkNotNull(r.body)
                check(payload.contentLength()==offer.size)
                payload.byteStream().use { input -> FileOutputStream(tmp).use { output ->
                    val buffer=ByteArray(65536)
                    var left=offer.size
                    while(left>0) {
                        check(CallNetwork.active==null)
                        val n=input.read(buffer)
                        check(n>0 && n<=left)
                        output.write(buffer,0,n)
                        left-=n
                    }
                    check(input.read()==-1)
                    output.fd.sync()
                } }
            }
            ApkTrust.verify(c,tmp,offer.expected)
            check(checkOffer()==offer)
            val file=File(dir,if(recovery)"private-recovery.apk" else "private-regular.apk")
            android.system.Os.rename(tmp.absolutePath,file.absolutePath)
            return file
        } finally { tmp.delete() }
    }

    companion object {
        private val client=okhttp3.OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .connectTimeout(15,TimeUnit.SECONDS).readTimeout(60,TimeUnit.SECONDS)
            .callTimeout(10,TimeUnit.MINUTES).retryOnConnectionFailure(false).build()
    }
}
