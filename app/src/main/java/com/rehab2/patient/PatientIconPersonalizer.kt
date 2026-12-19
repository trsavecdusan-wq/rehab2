package com.rehab2.patient

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.rehab2.aac.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Private overlay on the 810 store, not a parallel patient catalog. */
class PatientIconPersonalizer(private val context: Context) {
    private fun fail(key:String,vararg arguments:Pair<String,Any>):Nothing = throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message(key,*arguments))
    private val client = OkHttpClient.Builder().retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(180, TimeUnit.SECONDS)
        .callTimeout(210, TimeUnit.SECONDS).build()
    @Volatile private var call: Call? = null
    fun cancel() { call?.cancel() }
    private fun directory(patient: String): File {
        require(UUID.fromString(patient).toString() == patient)
        return File(context.noBackupFilesDir, "personalization/$patient").apply { check(isDirectory || mkdirs()) }
    }
    fun reference(patient: String) = File(directory(patient), "reference.png")
    private fun checkPatient(patient: String) { check(AacPatientImages.store(context).currentPatientId() == patient) }

    /** Decode, orient and re-encode; original gallery file and EXIF are never uploaded. */
    private var additional:List<ByteArray> = emptyList()
    private var referenceOwner=""
    private fun clearAdditional(){
        additional.forEach { it.fill(0) }
        additional=emptyList()
        referenceOwner=""
    }
    @Synchronized private fun photos(patient: String): List<ByteArray> {
        checkPatient(patient)
        val reference = reference(patient)
        require(reference.isFile && reference.length() in 1L..8L*1024*1024)
        return listOf(reference.readBytes()) +
            if (referenceOwner == patient) additional.map { it.copyOf() } else emptyList()
    }
    fun prepare(patient: String, ids: List<String>): Pair<PhotoConsent,List<Bitmap>> {
        val config = configuration()
        val inputs = photos(patient)
        val consent = PhotoConsent(patient, config.getString("endpoint"), config.getString("token"), ids, inputs)
        val thumbnails = inputs.map { bytes ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            require(bounds.outMimeType=="image/png" && bounds.outWidth in 1..1024 && bounds.outHeight in 1..1024)
            val options = BitmapFactory.Options().apply {
                while(maxOf(bounds.outWidth,bounds.outHeight)/inSampleSize.coerceAtLeast(1)>256)
                    inSampleSize=inSampleSize.coerceAtLeast(1)*2
            }
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,options) ?: fail("personal.error.invalidImage")
        }
        checkPatient(patient)
        return consent to thumbnails
    }
    private fun requireUnbound(store: com.rehab2.patient.PatientImageStore, patient:String, id:String) {
        check(AacContactImageAliases.candidates(id).none { store.hasBinding(patient,it) })
    }
    fun importReference(patient:String,uri:Uri)=importReferences(patient,listOf(uri))
    @Synchronized fun importReferences(patient:String,uris:List<Uri>){
        require(uris.size in 1..3)
        checkPatient(patient)
        // Extra views belong only to this edit session, never the next patient.
        val normalized=uris.distinct().map { normalizeReference(patient,it) }
        require(normalized.sumOf{it.size}<=8*1024*1024)
        checkPatient(patient)
        val file=android.util.AtomicFile(reference(patient))
        val out=file.startWrite()
        try { out.write(normalized.first());file.finishWrite(out) }
        catch(e:Exception){file.failWrite(out);throw e}
        clearAdditional()
        referenceOwner=patient
        additional=normalized.drop(1)
    }
    private fun normalizeReference(patient: String, uri: Uri):ByteArray {
        checkPatient(patient)
        val source = File.createTempFile("reference-", ".tmp", directory(patient))
        val pending = File.createTempFile("normalized-", ".png", directory(patient))
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                source.outputStream().use { output ->
                    val buffer = ByteArray(8192); var total = 0
                    while (true) {
                        val count = input.read(buffer); if (count < 0) break
                        total += count; require(total <= 25 * 1024 * 1024) { fail("personal.error.photoTooLarge") }
                        output.write(buffer, 0, count)
                    }
                }
            } ?: fail("personal.error.photoOpen")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { fail("personal.error.invalidImage") }
            var sample = 1
            while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
            val bitmap = BitmapFactory.decodeFile(source.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: fail("personal.error.photoRead")
            var oriented = bitmap
            try {
                val orientation = runCatching { android.media.ExifInterface(source.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
                val matrix = android.graphics.Matrix().apply {
                    when (orientation) {
                        2 -> setScale(-1f, 1f); 3 -> setRotate(180f); 4 -> setScale(1f, -1f)
                        5 -> { setRotate(90f); postScale(-1f, 1f) }; 6 -> setRotate(90f)
                        7 -> { setRotate(-90f); postScale(-1f, 1f) }; 8 -> setRotate(-90f)
                    }
                }
                if (!matrix.isIdentity) oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                pending.outputStream().use { check(oriented.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { if (oriented !== bitmap) oriented.recycle(); bitmap.recycle() }
            checkPatient(patient)
            require(pending.length() in 1L..8L*1024*1024)
            return pending.readBytes()
        } finally { source.delete(); pending.delete() }
    }

    fun eligible(): List<AacItem> {
        val store=AacPatientImages.store(context)
        val patient=store.currentPatientId()
        val bound=store.imageBindings(patient).keys
        return AacEditorStorage.loadItems(context).filter {
            it.iconSource == IconSource.SYSTEM && AacContactImageAliases.candidates(it.id).none { id -> id in bound } &&
            it.id in personIds && !it.locked && !it.userEdited &&
                (it.fixedTopRowPosition == null || it.id in priorityIds)
        }
    }
    private fun systemImage(itemId: String): File {
        // Always use the reviewed SYSTEM reference, never an existing patient overlay.
        val item = AacStarterContentV1.items().single { it.id == itemId }
        val home = AacHomeLayout.systemImage(itemId).takeIf { AacHomeLayout.enabled(context) }
        val path = home?.takeIf { it.startsWith("system/home824_") }
            ?: AacAuditedIcons.variant(item, AacPatientVoiceSettings.male(context)) ?: home ?: item.imagePath
        return AacStoragePaths.resolveIconFile(context, path, item.iconSource)
            ?.takeIf { it.isFile } ?: fail("personal.error.systemMissing")
    }
    fun systemPreview(itemId: String): File = systemImage(itemId)
    private fun serviceStore()=com.rehab2.security.EncryptedSettingsStore(context,
        "rehab-personalization-service-v1","personalization-service-v1",File(context.noBackupFilesDir,"personalization-service.json"))
    fun configuration(): JSONObject = serviceStore().read() ?: JSONObject()
    fun configure(endpoint: String, token: String) {
        val uri = java.net.URI(endpoint.trim())
        require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null)
        require(token.isNotBlank() && token.length <= 8192 && token.none { it == '\r' || it == '\n' })
        serviceStore().save(JSONObject().put("endpoint",endpoint.trim()).put("token",token.trim()))
    }
    fun generate(patient: String, itemId: String, approval:PhotoConsent,cancelled: () -> Boolean = { false }): File {
        check(!cancelled()) { fail("personal.error.cancelled") }
        checkPatient(patient)
        val item = eligible().single { it.id == itemId }
        val reference = reference(patient); require(reference.isFile) { fail("personal.error.photoRequired") }
        val config = configuration()
        val endpoint = config.optString("endpoint"); val token = config.optString("token")
        require(endpoint.isNotBlank() && token.isNotBlank()) { fail("personal.error.serviceMissing") }
        val inputs=approval.verified(patient,itemId,endpoint,token,photos(patient))
        fun guard() {
            check(!cancelled())
            checkPatient(patient)
            val current=configuration()
            approval.requireActive(patient,itemId,current.getString("endpoint"),current.getString("token"))
            requireUnbound(AacPatientImages.store(context),patient,itemId)
        }
        val uri = java.net.URI(endpoint)
        require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null)
        require(token.length <= 8192 && token.none { it == '\r' || it == '\n' })
        val requestId = UUID.randomUUID().toString()
        val system = AacStarterContentV1.items().single { it.id == item.id }
        val metadata = JSONObject().put("requestId", requestId).put("itemId", item.id)
            .put("meaning", AacLocalizedTextResolver.resolveSpeakText(system, "sl"))
            .put("label", system.labelSl)
        metadata.put("referenceCount",inputs.size).put("style","realistic")
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("metadata", metadata.toString())
            .addFormDataPart("reference", "reference.png", inputs.first().toRequestBody("image/png".toMediaType()))
            .apply {
                inputs.drop(1).forEachIndexed { index,bytes ->
                    val name="reference"+(index+2)
                    addFormDataPart(name,"$name.png",bytes.toRequestBody("image/png".toMediaType()))
                }
            }
            .addFormDataPart("system", "system.png", systemImage(item.id).asRequestBody("image/png".toMediaType())).build()
        val request = Request.Builder().url(endpoint).header("Authorization", "Bearer $token")
            .header("Accept", "image/png").post(body).build()
        val active = client.newCall(request); call = active
        try {
            guard()
            if(!com.rehab2.rehabilitation.DirectSpeechUsage.illustration(context,patient))fail("cost.reached")
            guard()
            active.execute().use { response ->
                check(!cancelled()) { fail("personal.error.cancelled") }
                require(response.isSuccessful) { fail("personal.error.providerError", "code" to response.code) }
                require(response.header("X-Request-Id") == requestId && response.header("X-Item-Id") == item.id)
                require(response.header("Content-Type")?.substringBefore(';') == "image/png")
                val candidate = File.createTempFile("candidate-", ".png", directory(patient))
                try {
                    response.body?.byteStream()?.use { input ->
                        candidate.outputStream().use { output ->
                            val bytes = ByteArray(8192); var total = 0
                            while (true) {
                                val n = input.read(bytes); if (n < 0) break
                                total += n; require(total <= 8 * 1024 * 1024); output.write(bytes, 0, n)
                            }
                        }
                    } ?: fail("personal.error.emptyResponse")
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(candidate.path, bounds)
                    require(bounds.outMimeType == "image/png" && bounds.outWidth in 256..2048 && bounds.outHeight in 256..2048)
                    val bitmap = BitmapFactory.decodeFile(candidate.path) ?: fail("personal.error.invalidImage")
                    try {
                        require(bitmap.hasAlpha()); require(bitmap.width == bitmap.height)
                        var transparent = false; var nonempty = false
                        val row = IntArray(bitmap.width)
                        for (y in 0 until bitmap.height) {
                            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
                            for (pixel in row) { val alpha = pixel ushr 24; if (alpha == 0) transparent = true; if (alpha >= 128) nonempty = true }
                        }
                        require(transparent && nonempty)
                    } finally { bitmap.recycle() }
                    checkPatient(patient)
                    check(!cancelled()) { fail("personal.error.cancelled") }
                    guard()
                    return candidate
                } catch (error: Exception) { candidate.delete(); throw error }
            }
        } finally { if (call === active) call = null; inputs.forEach { it.fill(0) } }
    }
    fun approve(patient: String, itemId: String, candidate: File, approval: PhotoConsent, expected: ByteArray) {
        checkPatient(patient)
        require(candidate.canonicalFile.parentFile == directory(patient).canonicalFile && candidate.name.startsWith("candidate-"))
        eligible().single { it.id == itemId }
        val store = AacPatientImages.store(context)
        store.forCurrentPatient(patient) {
        requireUnbound(store,patient,itemId)
        val config = configuration()
        approval.requireActive(patient,itemId,config.getString("endpoint"),config.getString("token"))
        store.backupLegacy(patient, AacStoragePaths.getPatientProfileFile(context), AacStoragePaths.getAacItemsFile(context))
        candidate.inputStream().use { input -> store.importImage(patient, itemId, "png", input) { file ->
            if (file.length() !in 1L..8L*1024*1024 || !java.security.MessageDigest.isEqual(expected,java.security.MessageDigest.getInstance("SHA-256").digest(file.readBytes()))) return@importImage false
            val bitmap = BitmapFactory.decodeFile(file.path)
            if (bitmap == null) false else { bitmap.recycle(); true }
        } }
        candidate.delete()
        }
    }
    companion object {
        val priorityIds = listOf("thank_you", "understand", "dont_understand", "pain", "cold", "hot",
            "bad", "good", "tired", "sleepy", "angry")
        val personIds = priorityIds.toSet() + setOf("wash","wash_hands","shower","brush_teeth","hair","wc","dress","undress","clothes","shoes","food","eat","drink","water","breakfast","lunch","dinner","sleep","sit","stand","go_outside","tired", "walk", "rest", "sleepy", "need_rest", "sad", "happy", "afraid", "bad", "good",
            "feeling", "love_you", "rada_te_imam", "choose_myself", "show_you", "not_this", "not_here", "i_want",
            "cannot", "cannot_speak", "cannot_eat", "cannot_drink", "cannot_stand", "cannot_move", "cannot_understand",
            "pain", "head", "arm", "leg", "belly", "back", "chest", "throat", "chest_pain", "cannot_breathe",
            "stroke_info", "speech_difficulty", "i_understand", "give_me_time", "be_patient", "cold", "hot", "uncomfortable",
            "smoking", "music", "tv", "go_outside_with_wheelchair", "visit", "person_see", "need_help", "peace")
    }
}
