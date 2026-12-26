package com.rehab2.aac

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Device-scoped credential, never the provider's API key; excluded from backup. */
object LiveBackend {
    fun failure(error:Throwable):com.rehab2.settings.L10n.Message = when(error) {
        is com.rehab2.settings.L10n.Failure -> error.localized.copy(failed=true)
        is HttpFailure -> com.rehab2.settings.L10n.message("screen.monitor.httpFailure","code" to error.code.toString()).copy(failed=true)
        else -> com.rehab2.settings.L10n.message("screen.monitor.networkFailure").copy(failed=true)
    }
    private fun requireSetting(valid:Boolean,key:String) {if(!valid)throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message(key))}

    class HttpFailure(val code:Int): java.io.IOException("Backend HTTP $code")
    private const val ALIAS = "novarehab_live_device"
    private val client = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS).callTimeout(35, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    private val transfers = CaptureTransfers<Call> { it.cancel() }
    // Image drafts may take longer, without changing audio/signaling deadlines.
    private val reviewClient = client.newBuilder().readTimeout(155, TimeUnit.SECONDS).callTimeout(160, TimeUnit.SECONDS).build()
    private fun file(c: Context) = java.io.File(c.noBackupFilesDir, "live-backend.json")
    private fun settings(c:Context)=com.rehab2.security.EncryptedSettingsStore(c,
        "rehab-live-config-v1","live-backend-v1",file(c))
    private fun key(create: Boolean = true): SecretKey {
        requireSetting(Build.VERSION.SDK_INT >= 23, "screen.monitor.167c7e904f5b")
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        // A restored/missing decryption key must not be silently replaced by a new one.
        requireSetting(create, "screen.monitor.caa114206cf8")
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()); generateKey()
        }
    }
    private fun configuration(c:Context)=settings(c).read(retainForContactRollback=com.rehab2.calls.CallNetwork.peer(c))?:throw java.io.FileNotFoundException("BACKEND_NOT_CONFIGURED")
    private fun endpoint(url:String):String {
        val uri = java.net.URI(url.trim().trimEnd('/'))
        requireSetting(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null && (uri.path.isNullOrEmpty() || uri.path == "/"), "screen.monitor.c631197c6b19")
        return uri.toString().trimEnd('/')
    }
    fun url(c: Context): String = runCatching { endpoint(configuration(c).getString("url")) }.getOrDefault("")
    internal const val CALL_SERVER="https://novarehab-backend.onrender.com"
    // A data grant is independent of the call group and of the bearer credential.
    // The local key is held by AndroidKeyStore and never copied to settings.
    internal fun profileGrant(c:Context,profile:String):JSONObject? =
        settings(c).readSnapshot()?.optJSONObject("profileGrants")?.optJSONObject(profile)
    // Display only the verifier for operator enrollment. Never export the bearer credential.
    @Synchronized internal fun tabletFingerprint(c:Context,create:Boolean=false):String? {
        check(!com.rehab2.calls.CallNetwork.peer(c))
        val current=settings(c).readSnapshot()
        if(current==null){
            if(!create)return null
            val bytes=ByteArray(48).also{java.security.SecureRandom().nextBytes(it)}
            try{save(c,CALL_SERVER,Base64.encodeToString(bytes,Base64.NO_WRAP or Base64.URL_SAFE))}
            finally{bytes.fill(0)}
        }else check(!create)
        val cfg=current?:configuration(c)
        check(endpoint(cfg.getString("url"))==CALL_SERVER)
        val token=decryptToken(cfg)
        check(token.length in 32..256 && !token.startsWith("sk-") && '.' !in token)
        return java.security.MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).joinToString(""){"%02x".format(it)}
    }
    // In-memory work cannot survive process death. Invalidate queued captures
    // without decrypting an identity on the input thread.
    private val bindingChanges=java.util.concurrent.atomic.AtomicLong()
    internal fun bindingRevision()=bindingChanges.get()
    @Synchronized internal fun saveGrant(c:Context,profile:String,previous:Long,grant:JSONObject) {
        check(LiveReporting.owner(c)==profile && profile==grant.getString("profile"))
        check(tabletFingerprint(c)==grant.getString("device"))
        val cfg=configuration(c)
        val grants=if(cfg.has("profileGrants"))cfg.getJSONObject("profileGrants") else JSONObject()
        check((grants.optJSONObject(profile)?.getLong("epoch")?:0L)==previous && grant.getLong("epoch")>previous)
        for(other in grants.keys()){
            if(other!=profile)check(grants.getJSONObject(other).getString("shared")!=grant.getString("shared"))
        }
        bindingChanges.incrementAndGet()
        try { settings(c).save(cfg.put("profileGrants",grants.put(profile,grant))) }
        finally { bindingChanges.incrementAndGet() }
    }

    @Synchronized fun save(c: Context, url: String, token: String) {
        val base=endpoint(url)
        requireSetting(token.length in 32..256 && !token.startsWith("sk-"), "screen.monitor.64ffe67c2461")
        val previous=settings(c).readSnapshot()
        if(previous!=null && previous.has("profileGrants")){
            // Re-saving the same identity is a no-op. A credential change needs a separate reviewed migration.
            check(endpoint(previous.getString("url"))==base && decryptToken(previous)==token)
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        // Bind endpoint and encrypted device token in one authenticated, recoverable record.
        // The existing inner key/ciphertext format remains readable during migration.
        bindingChanges.incrementAndGet()
        try { settings(c).save(JSONObject().put("url",base).put("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP))
            .put("token",Base64.encodeToString(encrypted,Base64.NO_WRAP))) }
        finally { bindingChanges.incrementAndGet() }
    }
    fun deviceToken(c: Context): String {
        val json = try { configuration(c) } catch (_: java.io.FileNotFoundException) {
            throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("screen.monitor.caa114206cf8"))
        }
        return decryptToken(json)
    }
    private fun decryptToken(json:JSONObject):String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, Base64.decode(json.getString("iv"), Base64.NO_WRAP))) }
        return String(cipher.doFinal(Base64.decode(json.getString("token"), Base64.NO_WRAP)), Charsets.UTF_8)
    }
    fun cancel() { transfers.stop() }
    fun request(c: Context, path: String, body: JSONObject? = JSONObject(), token: String? = null, track: Boolean = true, onCall: ((Call) -> Unit)? = null, boundOrigin: String? = null): JSONObject {
        // One immutable read prevents a concurrent settings save pairing an old token
        // with a new endpoint. A session token must remain bound to its issuing origin,
        // including deletion after a concurrent settings change.
        val config=configuration(c);val base=endpoint(config.getString("url"))
        require(token==null || boundOrigin!=null){"BACKEND_SESSION_ORIGIN"}
        require(boundOrigin==null || endpoint(boundOrigin)==base){"BACKEND_SESSION_ORIGIN"}
        require(path.startsWith("/")&&!path.startsWith("//")&&path.none{it.isISOControl()||it=='\\'}){"BACKEND_PATH"}
        val credential=token?:decryptToken(config)
        val request = Request.Builder().url(base + path).header("Authorization", "Bearer $credential")
        if (body == null) request.delete() else request.post(body.toString().toRequestBody("application/json".toMediaType()))
        val selected = if(path in setOf("/v1/calls/review", "/v1/calls/finishReview", "/v1/calls/testReview", "/v1/drafts")) reviewClient else client
        val call = selected.newCall(request.build())
        if (track) transfers.begin(call)
        try {
            onCall?.invoke(call)
            return call.execute().use { response ->
            if(!response.isSuccessful)throw HttpFailure(response.code)
            JSONObject(response.body?.string() ?: "{}")
        } } finally { if (track) transfers.end(call) }
    }
}
