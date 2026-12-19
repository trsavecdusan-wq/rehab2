package com.rehab2

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import com.rehab2.patient.PatientIconPersonalizer
import java.io.File

/** Caregiver flow. Existing UUID, IDs, fixed row and system assets remain unchanged. */
class PatientPersonalizationActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    private fun failure(error:Throwable)=if(error is com.rehab2.settings.L10n.Failure)error.localized.render(this) else t("ui.error")
    private lateinit var service: PatientIconPersonalizer
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private lateinit var preview: ImageView
    private lateinit var audio: AacAudioPlayer
    private var pickerPatient: String? = null
    private var candidate: File? = null
    private var candidateItem: String? = null
    private var systemSample:ByteArray?=null
    private var candidatePatient: String? = null
    private var queue = ArrayDeque<String>()
    private var batchPatient: String? = null
    private var approval: com.rehab2.patient.PhotoConsent? = null
    private var photoDialog: AlertDialog? = null
    private var preparing = false
    private fun stopSending() {
        approval?.revoke()
        approval = null
        photoDialog?.dismiss()
        photoDialog = null
        preparing = false
        generationSerial++
        service.cancel()
        queue.clear()
        busy = false
        clearCandidate()
        status.text = t("screen.personal.6183de5eb2cc")
    }
    private var busy = false
    @Volatile private var generationSerial = 0
    @Volatile private var closed = false
    private val picker = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val patient = pickerPatient; pickerPatient = null
        if (uris.isNotEmpty() && patient != null) {
            if(uris.size>3){status.text=t("personal.maxPhotos");return@registerForActivityResult}
            busy = true; status.text = t("screen.personal.856a7058e4f6")
            Thread {
                val result = runCatching { service.importReferences(patient, uris) }
                runOnUiThread {
                    if (!closed) {
                        busy = false
                        result.fold({ status.text = t("screen.personal.68d875155cd7"); showReference() }, { status.text = t("screen.personal.f3775538c71a", "p0" to failure(it)) })
                    }
                }
            }.start()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        AacPatientVoiceSettings.bind(this)
        pickerPatient = savedInstanceState?.getString("pickerPatient")
        service = PatientIconPersonalizer(this)
        audio = AacAudioPlayer(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 16, 24, 24) }
        setContentView(ScrollView(this).apply { addView(content) })
        SettingsGuide.install(this, SettingsGuideTopics.personal)
        text(t("screen.personal.cb3cf5e8d4b9"), 24f)
        button(t("screen.personal.0d434e303c42")) { finish() }
        button(t("screen.personal.6825b5570ae3")) { if (!busy && candidate == null) choosePatient() }
        button(t("screen.personal.ae59e5654031")) {
            if (!busy && candidate == null) startActivity(android.content.Intent(this, PersonalIconImportActivity::class.java))
        }
        button(t("screen.personal.38aea7b0f2a5")) { if (!busy && candidate == null) startActivity(android.content.Intent(this, PersonalIconDisplayActivity::class.java)) }
        text(t("screen.personal.e863a0c4ab84", "p0" to (patientId().take(8)).toString()))
        text(t("screen.personal.5c378e8df175"))
        button(t("screen.personal.361f28840e99", "p0" to (if (AacPatientVoiceSettings.male(this)) t("screen.personal.83ed367eaf38") else t("screen.personal.0d312bf56b4e")).toString())) {
            if (busy) return@button
            secureDialog().setTitle(t("screen.personal.6363a36c9a83"))
                .setItems(arrayOf(t("screen.personal.4aeadb75e400"), t("screen.personal.f2d0837678ca"))) { _, selected ->
                    val profile = PatientProfileSettings.load(this)
                    if (PatientProfileSettings.save(this, profile.copy(gender = if (selected == 0) "FEMALE" else "MALE"))) recreate()
                    else status.text = t("screen.personal.4dd89926835f")
                }.show()
        }
        text(t("screen.personal.dafb44fd1f51"))
        voiceButton(false)
        voiceButton(true)
        button(t("screen.personal.9fa2b47ac14e")) { if (!busy) com.rehab2.patient.PatientAccessSettings.show(this) }
        text(t("screen.personal.29188defa15d"))
        button(t("screen.personal.8537540e2eb4")) {
            if (!busy) { clearCandidate(); queue.clear(); pickerPatient = patientId(); picker.launch("image/*") }
        }
        preview = ImageView(this).apply { adjustViewBounds = true; maxHeight = 360 }
        content.addView(preview, LinearLayout.LayoutParams(-1, 360))
        status = text("")
        button(t("screen.personal.572ee411f853")) { if (!busy && candidate == null) useThankYouReference() }
        text(t("screen.personal.3147ea1b6415"))
        button(t("screen.personal.2075126733d5")) { if (!busy && candidate == null) chooseIcons() }
        button(t("screen.personal.43df73f86d45")) { if (approval != null || preparing) stopSending() }
        button(t("screen.personal.b69907fa5bc9")) { if (!busy) configureService() }
        showReference()
        if (service.configuration().optString("endpoint").isBlank()) status.text = t("screen.personal.3c63a9444625")
    }
    private fun patientId() = AacPatientImages.store(this).currentPatientId()
    private fun choosePatient() {
        runCatching {
            val profiles = AacPatientImages.profiles(this)
            val ids = profiles.listPatients()
            val current = patientId()
            val labels = ids.map { id ->
                val data = org.json.JSONObject(String(profiles.profileFor(id), Charsets.UTF_8))
                val name = listOf(data.optString("firstName"), data.optString("lastName")).filter { it.isNotBlank() }.joinToString(" ")
                "${name.ifBlank { t("screen.personal.1590a197a469") }} · ${id.take(8)}${if (id == current) t("screen.personal.48664627b3f8") else ""}"
            }
            secureDialog().setTitle(t("screen.personal.1590a197a469"))
                .setItems(labels.toTypedArray()) { _, which ->
                    if (ids[which] != current) secureDialog().setTitle(t("screen.personal.4df77ebd7714"))
                        .setMessage(t("screen.personal.d4c92a9263ca", "p0" to (labels[which]).toString()))
                        .setPositiveButton(t("screen.personal.3f5c80555983")) { _, _ -> switchPatient(ids[which], null) }
                        .setNegativeButton(t("screen.personal.245fb6f29e34"), null).show()
                }
                .setNeutralButton(t("screen.personal.041bd09f6106")) { _, _ ->
                    val name = EditText(this).apply { hint = t("screen.personal.738c5dada633"); maxLines = 1; filters = arrayOf(android.text.InputFilter.LengthFilter(100)) }
                    secureDialog().setTitle(t("screen.personal.ee43f0d3c911")).setView(name)
                        .setMessage(t("screen.personal.75ec00d92a76"))
                        .setPositiveButton(t("screen.personal.0d96b70d84d3")) { _, _ -> switchPatient(null, name.text.toString().trim()) }
                        .setNegativeButton(t("screen.personal.245fb6f29e34"), null).show()
                }.setNegativeButton(t("screen.personal.e9f0f9850b98"), null).show()
        }.onFailure { status.text = t("screen.personal.c763b8f576e5", "p0" to failure(it)) }
    }
    private fun switchPatient(id: String?, name: String?) {
        com.rehab2.rehabilitation.ChoiceOrigin.end()
        com.rehab2.rehabilitation.LessonCollections.clear()
        LiveTestSession.stop()
        generationSerial++; service.cancel(); queue.clear(); clearCandidate(); audio.release()
        busy = true; status.text = t("screen.personal.e6d92aadd3a8")
        Thread {
            val result = runCatching {
                val profiles = AacPatientImages.profiles(this)
                val selected = id ?: profiles.createPatient(org.json.JSONObject().put("firstName", name.orEmpty())
                    .put("gender", "FEMALE").toString().toByteArray(Charsets.UTF_8))
                profiles.selectPatient(selected)
            }
            runOnUiThread {
                if (!closed) {
                    busy = false
                    result.fold({
                        startActivity(android.content.Intent(this, MainActivity::class.java)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
                        finish()
                    }, { audio = AacAudioPlayer(this); status.text = t("screen.personal.ab340634aeaa", "p0" to failure(it)) })
                }
            }
        }.start()
    }
    private fun text(value: String, size: Float = 17f): TextView = TextView(this).apply {
        text = value; textSize = size; setPadding(0, 12, 0, 12); content.addView(this)
    }
    private fun button(label: String, action: () -> Unit) {
        content.addView(Button(this).apply { text = label; minHeight = 64; setOnClickListener { action() } })
    }
    private fun voiceButton(guide: Boolean) {
        button(if (guide) t("screen.personal.68833f130410") else t("screen.personal.43df90efc790")) {
            audio.stopCurrentSpeech()
            com.rehab2.aac.SpeechPreferencesDialog.show(this, guide)
        }
    }
    private fun showReference() { preview.setImageDrawable(null);preview.setImageURI(android.net.Uri.fromFile(service.reference(patientId()))) }
    private fun useThankYouReference() {
        val patient = patientId()
        val source = AacPatientImages.personalFile(this, "thank_you", includeAliases = false)
        if (source == null) {
            status.text = t("screen.personal.7adb9eb61dc9")
            return
        }
        val image = ImageView(this).apply { adjustViewBounds = true; setImageURI(android.net.Uri.fromFile(source)) }
        secureDialog().setTitle(t("screen.personal.51f28a051cf6")).setView(image)
            .setMessage(t("screen.personal.f9d1a4a684a5"))
            .setPositiveButton(t("screen.personal.34f774089144")) { _, _ ->
                if (patient != patientId()) { status.text = t("screen.personal.45d7f5cf5302"); return@setPositiveButton }
                busy = true
                Thread {
                    val result = runCatching { service.importReference(patient, android.net.Uri.fromFile(source)) }
                    runOnUiThread {
                        if (!closed) {
                            busy = false
                            result.fold({ status.text = t("screen.personal.cb2679766568"); showReference() },
                                { status.text = t("screen.personal.4c90ed5633ac", "p0" to failure(it)) })
                        }
                    }
                }.start()
            }.setNegativeButton(t("screen.personal.245fb6f29e34"), null).show()
    }
    private fun chooseIcons() {
        if (!service.reference(patientId()).isFile) { status.text = t("screen.personal.44b909f46db5"); return }
        if (service.configuration().optString("endpoint").isBlank()) { status.text = t("screen.personal.fd35d2e2a1f5"); return }
        val patient = patientId()
        val items = runCatching { service.eligible() }.getOrElse { status.text = failure(it);return }.sortedWith(compareBy<AacItem> {
            PatientIconPersonalizer.priorityIds.indexOf(it.id).let { index -> if (index < 0) Int.MAX_VALUE else index }
        }.thenBy { AacLocalizedTextResolver.resolveLabel(it, com.rehab2.settings.L10n.ui(this)) })
        val selected = BooleanArray(items.size)
        secureDialog().setTitle(t("screen.personal.cb2d70489a90"))
            .setMultiChoiceItems(items.map { AacLocalizedTextResolver.resolveLabel(it, com.rehab2.settings.L10n.ui(this)) }.toTypedArray(), selected) { _, which, checked -> selected[which] = checked }
            .setNeutralButton(t("screen.personal.3356eccbbc14")) { _, _ -> confirmGeneration(patient, items.map { it.id }) }
            .setPositiveButton(t("screen.personal.f96f3856be79")) { _, _ -> confirmGeneration(patient, items.filterIndexed { i, _ -> selected[i] }.map { it.id }) }
            .setNegativeButton(t("screen.personal.245fb6f29e34"), null).show()
    }
    private fun confirmGeneration(patient: String, ids: List<String>) {
        if (patient != patientId()) { status.text = t("screen.personal.93e6e7ae7381"); return }
        if (ids.isEmpty()) return
        val serial=++generationSerial
        busy=true
        preparing=true
        Thread {
            val result=runCatching { service.prepare(patient,ids) }
            runOnUiThread {
                if (closed || serial!=generationSerial) return@runOnUiThread
                if (patient!=patientId()) { stopSending();return@runOnUiThread }
                result.fold({ (review, thumbnails) ->
                    val host=java.net.URI(review.endpoint).host
                    val strip=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
                    thumbnails.forEach { bitmap ->
                        strip.addView(ImageView(this).apply { setImageBitmap(bitmap) },
                            LinearLayout.LayoutParams(0,(128*resources.displayMetrics.density).toInt(),1f))
                    }
                    photoDialog=secureDialog().setTitle(t("screen.personal.0425f6b4424b","p0" to ids.size.toString()))
                        .setMessage(t("personal.photoConsent","count" to thumbnails.size.toString(),"host" to host))
                        .setView(strip)
                        .setPositiveButton(t("screen.personal.5b18a1a5284c")) { _, _ ->
                            if (!closed && serial==generationSerial && patient==patientId()) {
                                preparing=false
                                approval=review
                                batchPatient=patient
                                queue=ArrayDeque(ids)
                                next()
                            } else review.revoke()
                        }
                        .setNegativeButton(t("screen.personal.245fb6f29e34")) { _,_->stopSending() }
                        .setOnCancelListener { stopSending() }.show()
                }, { stopSending();status.text=t("screen.personal.b05fb69ed37d","p0" to failure(it)) })
            }
        }.start()
    }
    private fun next() {
        if (queue.isEmpty()) { stopSending(); status.text = t("screen.personal.30eb0af2a744"); return }
        val patient = batchPatient
        if (patient == null || patient != patientId()) {
            stopSending(); status.text = t("screen.personal.3395879b3bb1"); return
        }
        val consent = approval ?: return
        val item = queue.removeFirst()
        val serial = ++generationSerial
        busy = true; status.text = t("screen.personal.cdfeffb575b8", "p0" to (item).toString(), "p1" to (queue.size).toString())
        Thread {
            val result = runCatching { service.generate(patient, item,consent) { closed || serial != generationSerial } }
            runOnUiThread {
                if (closed || serial != generationSerial) { result.getOrNull()?.file?.delete(); return@runOnUiThread }
                if (patient != patientId()) {
                    result.getOrNull()?.file?.delete(); stopSending()
                    status.text = t("screen.personal.cb8c4b249e5d"); return@runOnUiThread
                }
                busy = false
                result.fold({ generated ->
                    val file=generated.file
                    systemSample=generated.reference
                    candidate = file; candidateItem = item; candidatePatient = patient
                    preview.setImageURI(android.net.Uri.fromFile(file))
                    review()
                }, { stopSending(); status.text = t("screen.personal.b05fb69ed37d", "p0" to failure(it)) })
            }
        }.start()
    }
    private fun review() {
        val file = candidate ?: return
        val consent=approval ?: return
        val bytes=runCatching { require(file.length() in 1L..8L*1024*1024);file.readBytes() }.getOrNull()
            ?: return stopSending()
        val expected=java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        val shown=try{android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)}
            finally{bytes.fill(0)} ?: return stopSending()
        val sample=systemSample ?: return stopSending()
        val reference=android.graphics.BitmapFactory.decodeByteArray(sample,0,sample.size) ?: return stopSending()
        val serial=generationSerial
        val owner=candidatePatient ?: return stopSending()
        val item=candidateItem ?: return stopSending()
        fun current()=!closed && !isFinishing && !isDestroyed && serial==generationSerial &&
            approval===consent && candidate===file && candidateItem==item && candidatePatient==owner && patientId()==owner
        val image = ImageView(this).apply { adjustViewBounds = true; setImageBitmap(shown) }
        val comparison = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val original = ImageView(this).apply {
            adjustViewBounds = true; contentDescription = t("screen.personal.79a1df0e01e7")
            setImageBitmap(reference)
        }
        image.contentDescription = t("screen.personal.90fa34cae913")
        comparison.addView(original, LinearLayout.LayoutParams(0, 320, 1f))
        comparison.addView(image, LinearLayout.LayoutParams(0, 320, 1f))
        photoDialog=secureDialog().setTitle(t("screen.personal.0f957b7cb5af", "p0" to (candidateItem).toString())).setView(comparison)
            .setMessage(t("screen.personal.df606ee9fbbd"))
            .setPositiveButton(t("screen.personal.e43d010065cb")) { _, _ ->
                if(!current())return@setPositiveButton
                runCatching { service.approve(owner,item,file,consent,expected) }
                    .fold({ clearCandidate(); next() }, { stopSending(); status.text = t("screen.personal.2cd2bfdd01ec", "p0" to failure(it)) })
            }.setNeutralButton(t("screen.personal.d4358850b90a")) { _, _ ->
                if(current()){queue.addFirst(item);clearCandidate();next()}
            }.setNegativeButton(t("screen.personal.f743d006ca20")) { _, _ -> if(current()){clearCandidate();next()} }
            .setOnCancelListener { stopSending() }.show()
    }
    private fun clearCandidate() { if (candidate != null) preview.setImageDrawable(null); candidate?.delete(); candidate = null; systemSample=null; candidateItem = null; candidatePatient = null }
    private fun secureDialog()=object: AlertDialog.Builder(this@PatientPersonalizationActivity){
        override fun show():AlertDialog=create().apply{
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            show()
        }
    }
    private fun configureService() {
        val config = service.configuration()
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val endpoint = EditText(this).apply { hint = t("screen.personal.7f7232f72b3c"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI; setText(config.optString("endpoint")) }
        val token = EditText(this).apply { isSaveEnabled=false;hint = t("screen.personal.586284121695"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        layout.addView(endpoint); layout.addView(token)
        secureDialog().setTitle(t("screen.personal.160ab8803b31")).setView(layout)
            .setMessage(t("screen.personal.57b8f46b4d2f"))
            .setPositiveButton(t("screen.personal.4c8cd7d9b5c7")) { _, _ ->
                runCatching {
                    val address = endpoint.text.toString().trim()
                    val access = token.text.toString().ifBlank { if (address == config.optString("endpoint")) config.optString("token") else "" }
                    service.configure(address, access)
                }
                    .fold({ status.text = t("screen.personal.e98a52a39e74") }, { status.text = t("screen.personal.3e499b04402e") })
            }.setNegativeButton(t("screen.personal.245fb6f29e34"), null).show()
    }
    override fun onSaveInstanceState(outState: Bundle) { outState.putString("pickerPatient", pickerPatient); super.onSaveInstanceState(outState) }
    override fun onStop() {
        if (preparing || approval != null) stopSending()
        super.onStop()
    }
    override fun onDestroy() { closed = true; approval?.revoke(); generationSerial++; service.cancel(); service.endSession(); clearCandidate(); audio.release(); super.onDestroy() }
}
