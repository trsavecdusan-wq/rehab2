package com.rehab2

import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import com.rehab2.patient.PersonalIconZip
import java.io.File

/** Private review; optional consented HTTPS package download. No generator or catalogue writes. */
class PersonalIconImportActivity : com.rehab2.settings.LocalizedActivity() {
    private fun userError(error:Throwable?)=com.rehab2.settings.L10n.userErrorForUi(this,error)

    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    private fun label(item: AacItem) = AacLocalizedTextResolver.resolveLabel(item, com.rehab2.settings.L10n.ui(this))
    private lateinit var patient: String
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private var pack: PersonalIconZip? = null
    private var busy = false
    private var pickerPending = false
    @Volatile private var closed = false
    @Volatile private var cancelled = false
    private val choices = linkedMapOf<CheckBox, Pair<String, PersonalIconZip.Entry>>()
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pickerPending = false
        if (uri != null && !busy) prepare {
            applicationContext.contentResolver.openInputStream(uri)!!.use { readPackage(it) }
        }
    }
    private fun readPackage(input: java.io.InputStream): PersonalIconZip = PersonalIconZip.read(input,
        File(applicationContext.noBackupFilesDir, "aac-patients/$patient/import-staging"))
    private fun prepare(load: () -> PersonalIconZip) {
        busy = true; cancelled = false; status.text = t("screen.personal.8d0016b2fbe9")
        val app = applicationContext
        Thread {
            val result = runCatching {
                check(AacPatientImages.store(app).currentPatientId() == patient) { t("screen.personal.d41aea2197ba") }
                val prepared = load()
                try {
                    check(prepared.archiveSha256 !in LanaGridImportActivity.HASHES) { t("screen.personal.73682faa10f9") }
                    prepared.entries.forEach { entry ->
                        check(!closed && !cancelled) { t("screen.personal.02b50724b80d") }
                        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(entry.file.path, options)
                        check(options.outMimeType == "image/png" && options.outWidth == entry.width && options.outHeight == entry.height) { t("screen.personal.5bc9dc2c8ec0", "p0" to (entry.motif).toString()) }
                        val bitmap = BitmapFactory.decodeFile(entry.file.path, BitmapFactory.Options().apply { inSampleSize = 4 })
                        check(bitmap != null) { t("screen.personal.12facc63bb29", "p0" to (entry.motif).toString()) }
                        if (prepared.archiveSha256 == com.rehab2.patient.VerifiedPackageDownload.LANA_SHA256) {
                            check(bitmap.hasAlpha()) { t("screen.personal.908525648d71") }
                            val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
                            check(pixels.any { (it ushr 24)==0 }) { t("screen.personal.78303af3a577") }
                        }
                        bitmap.recycle()
                    }
                    check(AacPatientImages.store(app).currentPatientId() == patient) { t("screen.personal.211837593d08") }
                    if (prepared.archiveSha256 == com.rehab2.patient.VerifiedPackageDownload.LANA_SHA256) {
                        check(prepared.entries.map { it.candidates.singleOrNull() } == AacHomeLayout.ids) { t("screen.personal.fe306a19a9c7") }
                        checkLanaOwner()
                    }
                    prepared
                } catch (e: Exception) { prepared.close(); throw e }
            }
            runOnUiThread {
                busy = false
                if (closed) result.getOrNull()?.close()
                else result.fold({ pack?.close(); pack = it; review() }, { status.text = t("screen.personal.6c3c5d721395", "p0" to userError(it)) })
            }
        }.start()
    }
    private fun lanaOwner(): String? {
        val store=AacPatientImages.store(applicationContext)
        return store.confirmedSeedPatient(com.rehab2.patient.VerifiedPackageDownload.LANA_SHA256)
            ?: store.confirmedSeedPatient(com.rehab2.patient.VerifiedPackageDownload.PREVIOUS_LANA_SHA256)
    }
    private fun checkLanaOwner() {
        val owner=lanaOwner()
        check(owner==null || owner==patient) { t("screen.personal.899ed125a0df") }
    }
    private fun downloadLana() {
        if (busy || pickerPending || !samePatient()) return
        val store = AacPatientImages.store(this)
        val hash = com.rehab2.patient.VerifiedPackageDownload.LANA_SHA256
        val owner = lanaOwner()
        if (owner != null && owner != patient) {
            status.text = t("screen.personal.aa40bd57619d")
            return
        }
        val profile = org.json.JSONObject(String(AacPatientImages.profiles(this).profileFor(patient), Charsets.UTF_8))
        AlertDialog.Builder(this).setTitle(t("screen.personal.c84942bffe79"))
            .setMessage(t("screen.personal.2d059fb53cb3", "p0" to (profile.optString("firstName")).toString(), "p1" to (profile.optString("lastName")).toString(), "p2" to (patient).toString()))
            .setNegativeButton(t("screen.personal.245fb6f29e34"),null)
            .setPositiveButton(t("screen.personal.9c3f43e665e2")) { _, _ ->
                if (!busy && samePatient()) {
                    runCatching { store.confirmSeedPatient(hash,patient) }.onFailure { status.text = t("screen.personal.772e2ec5c25d", "p0" to userError(it)) }.onSuccess {
                        prepare {
                            val file = com.rehab2.patient.VerifiedPackageDownload().download(
                                com.rehab2.patient.VerifiedPackageDownload.LANA_URL,hash,
                                com.rehab2.patient.VerifiedPackageDownload.LANA_BYTES,
                                File(applicationContext.noBackupFilesDir,"aac-patients/$patient/downloads"),
                                { closed || cancelled }, { bytes,total -> runOnUiThread { if (!closed) status.text = t("screen.personal.1f948b3c8f57", "p0" to (bytes * 100 / total).toString()) } })
                            try { file.inputStream().use { readPackage(it) } } finally { file.delete() }
                        }
                    }
                }
            }.show()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        patient = state?.getString("patient") ?: AacPatientImages.store(this).currentPatientId()
        pickerPending = state?.getBoolean("pickerPending") ?: false
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,16,24,24) }
        setContentView(ScrollView(this).apply { addView(content) })
        header()
        status = text(if (state != null) t("screen.personal.537c5c8ee4a8") else t("screen.personal.6ce5f1aa72d9"))
        button(t("screen.personal.38aea7b0f2a5")) { if (!busy) startActivity(Intent(this,PersonalIconDisplayActivity::class.java)) }
        button(t("screen.personal.04712e74a598")) { if(!busy) startActivity(Intent(this,LanaGridImportActivity::class.java)) }
        button(t("screen.personal.5c8d3738a8e3")) { downloadLana() }
        button(t("screen.personal.db4befca4a49")) { cancelled = true }
        if (state == null && intent.getBooleanExtra("offerLana",false)) content.post { if (!closed) downloadLana() }
        button(t("screen.personal.7010a318c6e3")) {
            if (!busy && !pickerPending && samePatient()) {
                pickerPending = true
                picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            }
        }
    }
    private fun header() {
        text(t("screen.personal.a6d85a8aaef2"), 24f)
        val data = org.json.JSONObject(String(AacPatientImages.profiles(this).profileFor(patient), Charsets.UTF_8))
        text(t("screen.personal.cc12e1b66cd0", "p0" to (data.optString("firstName")).toString(), "p1" to (data.optString("lastName")).toString(), "p2" to (patient).toString()))
        button(t("screen.personal.5f1328db16a2")) { if (!busy) finish() }
    }
    private fun samePatient(): Boolean {
        if (AacPatientImages.store(this).currentPatientId() == patient) return true
        status.text = t("screen.personal.bae9b688fbfd")
        return false
    }
    private fun review() {
        content.removeAllViews(); choices.clear(); header()
        status = text(t("screen.personal.281e6f529769", "p0" to (pack!!.entries.size).toString()))
        val catalog = AacHomeLayout.catalog(this, AacEditorStorage.loadItems(this)).associateBy { it.id }
        pack!!.entries.forEach { entry ->
            text(entry.motif.uppercase(), 21f)
            val preview = ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setBackgroundColor(0xff35404b.toInt()); adjustViewBounds = true
                setImageBitmap(BitmapFactory.decodeFile(entry.file.path, BitmapFactory.Options().apply { inSampleSize = 8 }))
                contentDescription = t("screen.personal.2f6dd7dc2682", "p0" to (entry.motif).toString())
                setOnClickListener { setBackgroundColor(if (tag == true) 0xff35404b.toInt() else 0xfff4f4f4.toInt()); tag = tag != true }
            }
            if (entry.candidates.size == 1) {
                val target = catalog[entry.candidates[0]]
                text(t("screen.personal.7cdccae56930"))
                val comparison=LinearLayout(this)
                val oldFile=target?.let { AacPatientImages.resolve(this,it) }
                comparison.addView(ImageView(this).apply {
                    scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(0xff35404b.toInt())
                    contentDescription=t("screen.personal.aa70f771f314", "p0" to (target?.let(::label).orEmpty()).toString())
                    oldFile?.let { setImageBitmap(BitmapFactory.decodeFile(it.path,BitmapFactory.Options().apply{inSampleSize=8})) }
                },LinearLayout.LayoutParams(180,180))
                comparison.addView(preview,LinearLayout.LayoutParams(180,180))
                preview.setOnClickListener {
                    val color=if(preview.tag==true)0xff35404b.toInt() else 0xffeeeeee.toInt();preview.tag=preview.tag!=true
                    for(i in 0 until comparison.childCount)comparison.getChildAt(i).setBackgroundColor(color)
                }
                content.addView(comparison)
            } else content.addView(preview, LinearLayout.LayoutParams(180,180))
            text(t("screen.personal.74ab417cc818"))
            val warning = when(entry.motif) {
                "popravi" -> t("screen.personal.095012981be8")
                "boli_me" -> t("screen.personal.65298343bccb")
                "slabo" -> t("screen.personal.5b0fa4f8bf49")
                "ne", "pocakaj" -> t("screen.personal.63b0017f4416")
                "rabim", "zelim" -> t("screen.personal.dfbe5680ea9b")
                "hitreje", "gremo" -> t("screen.personal.8dcdf365e32b")
                "hvala" -> t("screen.personal.9e8ab4be4f02")
                "dobro", "da" -> t("screen.personal.027615b92955")
                else -> t("screen.personal.62890e12626e")
            }
            text(if(entry.reviewNote.isBlank()) warning else t("screen.personal.originalNote", "note" to entry.reviewNote))
            entry.candidates.forEach { id ->
                val item = catalog[id]
                if (item == null || item.locked || (id == "correct_message" &&
                    (pack!!.archiveSha256 != com.rehab2.patient.VerifiedPackageDownload.LANA_SHA256 || entry.sha256 != "ad879cca02e4cbd147baf02f2f2e743a65dda445a84a43a661f2c1f0cf571093"))) text(t("screen.personal.defeab94fcaa", "p0" to (id).toString()))
                else {
                    if (entry.candidates.size > 1) AacPatientImages.resolve(this,item)?.let { current ->
                        content.addView(ImageView(this).apply {
                            contentDescription = t("screen.personal.5ca50a0eb7fb", "p0" to (label(item)).toString())
                            setImageBitmap(BitmapFactory.decodeFile(current.path, BitmapFactory.Options().apply { inSampleSize = 8 }))
                        }, LinearLayout.LayoutParams(90,90))
                    }
                    val existing = AacPatientImages.store(this).hasBinding(patient,id) || AacPatientImages.personalFile(this,id,false) != null
                    val choice = CheckBox(this).apply {
                        text = t("screen.personal.f60f22e31c0c", "p0" to (label(item)).toString(), "p1" to (id).toString(), "p2" to (AacLocalizedTextResolver.resolveSpeakText(item, com.rehab2.settings.L10n.ui(this@PersonalIconImportActivity))).toString(), "p3" to (if(existing) t("screen.personal.replaceImage") else "").toString())
                        minHeight = 72
                    }
                    if (pack!!.archiveSha256 == com.rehab2.patient.VerifiedPackageDownload.LANA_SHA256 && id in setOf("correct_message","need","i_want")) {
                        choice.setOnClickListener {
                            if (choice.isChecked) {
                                choice.isChecked=false
                                AlertDialog.Builder(this).setTitle(t("screen.personal.860c759000b2", "p0" to (label(item)).toString()))
                                    .setMessage(entry.reviewNote+t("screen.personal.1f80233c2e04", "p0" to (id).toString()))
                                    .setNegativeButton(t("screen.personal.36d96c7d7460"),null).setPositiveButton(t("screen.personal.889841cc4265")){_,_->choice.isChecked=true}.show()
                            }
                        }
                    }
                    choices[choice] = id to entry; content.addView(choice)
                }
            }
        }
        button(t("screen.personal.52f60cf3e71a")) { if (!busy && samePatient()) confirm() }
    }
    private fun confirm() {
        val isV3 = pack?.archiveSha256 == com.rehab2.patient.VerifiedPackageDownload.LANA_SHA256
        val selected = choices.filterKeys { it.isChecked }.values.toList()
        if (selected.isEmpty()) { status.text = t("screen.personal.4a6c0be77b97"); return }
        if (selected.map { it.first }.distinct().size != selected.size) { status.text = t("screen.personal.339dfd36d693"); return }
        val replaced = selected.filter { AacPatientImages.store(this).hasBinding(patient,it.first) || AacPatientImages.personalFile(this,it.first,false) != null }.map { it.first }
        AlertDialog.Builder(this).setTitle(t("screen.personal.afcf686d379f"))
            .setMessage(t("screen.personal.f126cd571f32", "p0" to (patient).toString(), "p1" to (selected.size).toString(), "p2" to (replaced.joinToString().ifBlank { "ni" }).toString()))
            .setNegativeButton(t("screen.personal.245fb6f29e34"),null)
            .setPositiveButton(t("screen.personal.4581f99e602e")) { _, _ ->
                if (!busy && samePatient()) {
                    busy = true; status.text = t("screen.personal.0908fe04cea3"); choices.keys.forEach { it.isEnabled = false }
                    val app = applicationContext
                    Thread {
                        val result = runCatching {
                            val catalog = AacHomeLayout.catalog(app,AacEditorStorage.loadItems(app)).associateBy { it.id }
                            check(selected.all { catalog[it.first]?.locked == false }) { t("screen.personal.cac0e3e65647") }
                            if (isV3) {
                                checkLanaOwner()
                                AacPatientImages.store(app).confirmSeedPatient(com.rehab2.patient.VerifiedPackageDownload.LANA_SHA256,patient)
                            }
                            AacPatientImages.store(app).importBatch(patient, selected.associate { it.first to it.second.file },
                                selected.associate { it.first to it.second.sha256 }, true) { file ->
                                val b = BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply { inSampleSize = 4 }); val ok = b != null; b?.recycle(); ok
                            }
                        }
                        runOnUiThread {
                            busy = false
                            if (!closed) result.fold({
                                pack?.close(); pack = null; content.removeAllViews(); header()
                                status = text(t("screen.personal.af532ef92849", "p0" to (selected.size).toString(), "p1" to (it.name).toString()))
                                button(t("screen.personal.1baf330253cc")) {
                                    startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); finish()
                                }
                            }, { status.text = t("screen.personal.3245d75644d7", "p0" to userError(it)); choices.keys.forEach { it.isEnabled = true } })
                            else { pack?.close(); pack = null }
                        }
                    }.start()
                }
            }.show()
    }
    private fun text(value: String,size: Float=17f) = TextView(this).apply { text=value;textSize=size;setPadding(0,12,0,12);content.addView(this) }
    private fun button(label:String,action:()->Unit) { content.addView(Button(this).apply { text=label;minHeight=64;setOnClickListener { action() } }) }
    override fun onSaveInstanceState(out: Bundle) { out.putString("patient",patient);out.putBoolean("pickerPending",pickerPending);super.onSaveInstanceState(out) }
    override fun onDestroy() { closed=true;if(!busy){pack?.close();pack=null};super.onDestroy() }
}
