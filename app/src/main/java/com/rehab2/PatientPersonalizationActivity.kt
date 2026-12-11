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
    private lateinit var service: PatientIconPersonalizer
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private lateinit var preview: ImageView
    private lateinit var audio: AacAudioPlayer
    private var pickerPatient: String? = null
    private var candidate: File? = null
    private var candidateItem: String? = null
    private var candidatePatient: String? = null
    private var queue = ArrayDeque<String>()
    private var batchPatient: String? = null
    private var busy = false
    @Volatile private var generationSerial = 0
    @Volatile private var closed = false
    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val patient = pickerPatient; pickerPatient = null
        if (uri != null && patient != null) {
            busy = true; status.text = "Shranjujem fotografijo …"
            Thread {
                val result = runCatching { service.importReference(patient, uri) }
                runOnUiThread {
                    if (!closed) {
                        busy = false
                        result.fold({ status.text = "Fotografija je pripravljena."; showReference() }, { status.text = "Fotografije ni mogoče uvoziti: ${it.message}" })
                    }
                }
            }.start()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AacPatientVoiceSettings.bind(this)
        pickerPatient = savedInstanceState?.getString("pickerPatient")
        service = PatientIconPersonalizer(this)
        audio = AacAudioPlayer(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 16, 24, 24) }
        setContentView(ScrollView(this).apply { addView(content) })
        SettingsGuide.install(this, SettingsGuideTopics.personal)
        text("OSEBNE IKONE IN GLASOVA", 24f)
        button("NAZAJ") { finish() }
        button("IZBERI ALI DODAJ PACIENTA") { if (!busy && candidate == null) choosePatient() }
        button("UVOZI OSEBNE IKONE IZ ZIP-a") {
            if (!busy && candidate == null) startActivity(android.content.Intent(this, PersonalIconImportActivity::class.java))
        }
        button("PRIKAZ BREZ NAPISOV / VRNI PREJŠNJE SLIKE") { if (!busy && candidate == null) startActivity(android.content.Intent(this, PersonalIconDisplayActivity::class.java)) }
        text("Aktivni profil: ${patientId().take(8)}. Osebne slike in podatki pripadajo temu profilu.")
        text("Izberi pacientovo fotografijo in ikone. Sistem ostane nespremenjen; nove slike se uporabijo samo pri tem pacientu po tvoji potrditvi.")
        button("SPOL PACIENTA: ${if (AacPatientVoiceSettings.male(this)) "Moški" else "Ženska"}") {
            if (busy) return@button
            AlertDialog.Builder(this).setTitle("Spol pacienta")
                .setItems(arrayOf("ŽENSKA", "MOŠKI")) { _, selected ->
                    val profile = PatientProfileSettings.load(this)
                    if (PatientProfileSettings.save(this, profile.copy(gender = if (selected == 0) "FEMALE" else "MALE"))) recreate()
                    else status.text = "Spola ni mogoče shraniti."
                }.show()
        }
        text("Ženska: njene izjave z ženskim glasom, vprašanja z moškim. Pri moškem obratno. Vprašanja slovnično nagovarjajo pacienta. Glasova lahko poslušaš in spremeniš.")
        voiceButton(false)
        voiceButton(true)
        button("UPRAVLJANJE, SLOVNIČNI SPOL IN JEZIKI") { if (!busy) com.rehab2.patient.PatientAccessSettings.show(this) }
        text("Izbira glasov velja za spletni govor. Androidov nadomestni govor uporablja razpoložljiv glas naprave; razlika med glasovoma tam ni zagotovljena.")
        button("IZBERI FOTOGRAFIJO IZ GALERIJE") {
            if (!busy) { clearCandidate(); queue.clear(); pickerPatient = patientId(); picker.launch("image/*") }
        }
        preview = ImageView(this).apply { adjustViewBounds = true; maxHeight = 360 }
        content.addView(preview, LinearLayout.LayoutParams(-1, 360))
        status = text("")
        button("UPORABI OSEBNO HVALA KOT PREDLOGO") { if (!busy && candidate == null) useThankYouReference() }
        text("Najprej preglej: HVALA, RAZUMEM, NE RAZUMEM, BOLI ME, MRZLO, VROČE, SLABO, DOBRO, UTRUJENA, SPATI in JEZNA. Preveri, da podoba jasno izraža izbrani pomen; podobnost obraza sama ne zadostuje.")
        button("IZBERI IKONE ZA IZDELAVO") { if (!busy && candidate == null) chooseIcons() }
        button("PREKLIČI IZDELAVO") { generationSerial++; queue.clear(); service.cancel(); busy = false; clearCandidate(); status.text = "Izdelava preklicana." }
        button("NASTAVITEV STORITVE ZA SLIKE") { if (!busy) configureService() }
        showReference()
        if (service.configuration().optString("endpoint").isBlank()) status.text = "Storitev za izdelavo slik še ni nastavljena. Galerija in nastavitev spola/glasov sta na voljo."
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
                "${name.ifBlank { "Pacient" }} · ${id.take(8)}${if (id == current) " (aktiven)" else ""}"
            }
            AlertDialog.Builder(this).setTitle("Pacient")
                .setItems(labels.toTypedArray()) { _, which ->
                    if (ids[which] != current) AlertDialog.Builder(this).setTitle("Preklopi pacienta?")
                        .setMessage("${labels[which]}\nSpremljanje se ustavi. Osebne slike, glasova in podatki se preklopijo na izbrani profil.")
                        .setPositiveButton("PREKLOPI") { _, _ -> switchPatient(ids[which], null) }
                        .setNegativeButton("PREKLIČI", null).show()
                }
                .setNeutralButton("NOV PACIENT") { _, _ ->
                    val name = EditText(this).apply { hint = "Ime ali oznaka pacienta"; maxLines = 1; filters = arrayOf(android.text.InputFilter.LengthFilter(100)) }
                    AlertDialog.Builder(this).setTitle("Nov pacient").setView(name)
                        .setMessage("Nov profil dobi splošne slike in izključeno spremljanje. Obstoječe osebne slike se ohranijo pri prvotnem pacientu.")
                        .setPositiveButton("USTVARI") { _, _ -> switchPatient(null, name.text.toString().trim()) }
                        .setNegativeButton("PREKLIČI", null).show()
                }.setNegativeButton("ZAPRI", null).show()
        }.onFailure { status.text = "Profilov ni mogoče prebrati: ${it.message}" }
    }
    private fun switchPatient(id: String?, name: String?) {
        LiveTestSession.stop()
        generationSerial++; service.cancel(); queue.clear(); clearCandidate(); audio.release()
        busy = true; status.text = "Preklapljam pacienta …"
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
                    }, { audio = AacAudioPlayer(this); status.text = "Preklop ni uspel: ${it.message}" })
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
        button(if (guide) "GLAS VPRAŠANJ TABLICE — POSLUŠAJ / SPREMENI" else "GLAS PACIENTA — POSLUŠAJ / SPREMENI") {
            val voices = AacPatientVoiceSettings.voices
            AlertDialog.Builder(this).setTitle(if (guide) "Glas vprašanj" else "Glas pacienta")
                .setSingleChoiceItems(voices.toTypedArray(), voices.indexOf(AacPatientVoiceSettings.voice(this, guide))) { _, which ->
                    AacPatientVoiceSettings.saveVoice(this, guide, voices[which])
                    if (guide) audio.speakGuideText("Kako se počutiš?", "sl") else audio.speakPatientText("Rada bi povedala, kako se počutim.", "sl")
                }.setPositiveButton("KONČANO", null).show()
        }
    }
    private fun showReference() { preview.setImageURI(android.net.Uri.fromFile(service.reference(patientId()))) }
    private fun useThankYouReference() {
        val patient = patientId()
        val source = AacPatientImages.personalFile(this, "thank_you", includeAliases = false)
        if (source == null) {
            status.text = "Ta pacient še nima zasebne slike HVALA. Uvozi njegov izvirnik iz galerije."
            return
        }
        val image = ImageView(this).apply { adjustViewBounds = true; setImageURI(android.net.Uri.fromFile(source)) }
        AlertDialog.Builder(this).setTitle("Je to prava oseba?").setView(image)
            .setMessage("Potrdi, da osebna HVALA pripada trenutno izbranemu pacientu. Slika bo lokalna predloga; pošiljanje storitvi potrdiš ločeno pred izdelavo. Če podobnost ni ustrezna, uporabi izvirno fotografijo iz galerije.")
            .setPositiveButton("UPORABI PREDLOGO") { _, _ ->
                if (patient != patientId()) { status.text = "Pacient je spremenjen. Ponovi izbiro."; return@setPositiveButton }
                busy = true
                Thread {
                    val result = runCatching { service.importReference(patient, android.net.Uri.fromFile(source)) }
                    runOnUiThread {
                        if (!closed) {
                            busy = false
                            result.fold({ status.text = "Zasebna predloga je pripravljena."; showReference() },
                                { status.text = "Predloge ni mogoče uvoziti: ${it.message}" })
                        }
                    }
                }.start()
            }.setNegativeButton("PREKLIČI", null).show()
    }
    private fun chooseIcons() {
        if (!service.reference(patientId()).isFile) { status.text = "Najprej izberi fotografijo iz galerije."; return }
        if (service.configuration().optString("endpoint").isBlank()) { status.text = "Najprej nastavi storitev za izdelavo slik."; return }
        val patient = patientId()
        val items = service.eligible().sortedWith(compareBy<AacItem> {
            PatientIconPersonalizer.priorityIds.indexOf(it.id).let { index -> if (index < 0) Int.MAX_VALUE else index }
        }.thenBy { it.labelSl })
        val selected = BooleanArray(items.size)
        AlertDialog.Builder(this).setTitle("Izberi osebne ikone")
            .setMultiChoiceItems(items.map { it.labelSl }.toTypedArray(), selected) { _, which, checked -> selected[which] = checked }
            .setNeutralButton("VSE") { _, _ -> confirmGeneration(patient, items.map { it.id }) }
            .setPositiveButton("NAPREJ") { _, _ -> confirmGeneration(patient, items.filterIndexed { i, _ -> selected[i] }.map { it.id }) }
            .setNegativeButton("PREKLIČI", null).show()
    }
    private fun confirmGeneration(patient: String, ids: List<String>) {
        if (patient != patientId()) { status.text = "Pacient je spremenjen. Ponovno izberi ikone."; return }
        if (ids.isEmpty()) return
        val host = java.net.URI(service.configuration().getString("endpoint")).host
        AlertDialog.Builder(this).setTitle("Izdelaj ${ids.size} osebnih ikon?")
            .setMessage("Fotografija in sistemske ikone bodo poslane storitvi $host za izdelavo osebnih različic. Izdelava potrebuje internet in lahko povzroči strošek storitve. Vsako novo ikono boš pred uporabo pregledal. Obstoječe osebne slike se zamenjajo samo ob potrditvi posamezne nove ikone.")
            .setPositiveButton("IZDELAJ") { _, _ -> batchPatient = patient; queue = ArrayDeque(ids); next() }
            .setNegativeButton("PREKLIČI", null).show()
    }
    private fun next() {
        if (queue.isEmpty()) { status.text = "Pregled izbranih ikon je končan."; return }
        val patient = batchPatient
        if (patient == null || patient != patientId()) {
            queue.clear(); clearCandidate(); status.text = "Pacient je spremenjen. Izdelava je ustavljena."; return
        }
        val item = queue.removeFirst()
        val serial = ++generationSerial
        busy = true; status.text = "Izdelujem $item … Preostalih: ${queue.size}"
        Thread {
            val result = runCatching { service.generate(patient, item) { closed || serial != generationSerial } }
            runOnUiThread {
                if (closed || serial != generationSerial) { result.getOrNull()?.delete(); return@runOnUiThread }
                if (patient != patientId()) {
                    result.getOrNull()?.delete(); queue.clear(); busy = false
                    status.text = "Pacient je spremenjen. Predlog je zavržen."; return@runOnUiThread
                }
                busy = false
                result.fold({ file ->
                    candidate = file; candidateItem = item; candidatePatient = patient
                    preview.setImageURI(android.net.Uri.fromFile(file))
                    review()
                }, { queue.clear(); status.text = "Izdelava ni uspela: ${it.message ?: "preveri povezavo in nastavitev storitve"}" })
            }
        }.start()
    }
    private fun review() {
        val file = candidate ?: return
        val image = ImageView(this).apply { adjustViewBounds = true; setImageURI(android.net.Uri.fromFile(file)) }
        val comparison = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val original = ImageView(this).apply {
            adjustViewBounds = true; contentDescription = "Sistemska ikona"
            setImageURI(android.net.Uri.fromFile(service.systemPreview(requireNotNull(candidateItem))))
        }
        image.contentDescription = "Nova osebna ikona"
        comparison.addView(original, LinearLayout.LayoutParams(0, 320, 1f))
        comparison.addView(image, LinearLayout.LayoutParams(0, 320, 1f))
        AlertDialog.Builder(this).setTitle("SISTEMSKA  |  OSEBNA: $candidateItem").setView(comparison)
            .setMessage("Preveri podobnost, slog, pomen in stran telesa. RAZUMEM in NE RAZUMEM morata biti jasno različna; BOLI ME naj kaže mesto bolečine, SPATI spanec in UTRUJENA utrujenost. Če pomen ni jasen, sliko zavrni. Uporaba zamenja samo to osebno ikono; stara datoteka ostane shranjena.")
            .setPositiveButton("UPORABI") { _, _ ->
                runCatching { service.approve(requireNotNull(candidatePatient), requireNotNull(candidateItem), file) }
                    .fold({ clearCandidate(); next() }, { queue.clear(); clearCandidate(); status.text = "Ikone ni mogoče uporabiti: ${it.message}" })
            }.setNeutralButton("PONOVI") { _, _ ->
                candidateItem?.let { queue.addFirst(it) }; clearCandidate(); next()
            }.setNegativeButton("ZAVRNI") { _, _ -> clearCandidate(); next() }
            .setOnCancelListener { queue.clear(); clearCandidate() }.show()
    }
    private fun clearCandidate() { candidate?.delete(); candidate = null; candidateItem = null; candidatePatient = null }
    private fun configureService() {
        val config = service.configuration()
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val endpoint = EditText(this).apply { hint = "HTTPS naslov storitve"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI; setText(config.optString("endpoint")) }
        val token = EditText(this).apply { hint = "Dostop do te storitve"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        layout.addView(endpoint); layout.addView(token)
        AlertDialog.Builder(this).setTitle("Storitev za osebne ikone").setView(layout)
            .setMessage("Vnesi naslov in dostopni žeton namenske storitve. Ključ ponudnika slik ostane na strežniku.")
            .setPositiveButton("SHRANI") { _, _ ->
                runCatching {
                    val address = endpoint.text.toString().trim()
                    val access = token.text.toString().ifBlank { if (address == config.optString("endpoint")) config.optString("token") else "" }
                    service.configure(address, access)
                }
                    .fold({ status.text = "Storitev je nastavljena; povezava še ni preverjena." }, { status.text = "Potreben je veljaven HTTPS naslov in dostopni žeton." })
            }.setNegativeButton("PREKLIČI", null).show()
    }
    override fun onSaveInstanceState(outState: Bundle) { outState.putString("pickerPatient", pickerPatient); super.onSaveInstanceState(outState) }
    override fun onDestroy() { closed = true; generationSerial++; service.cancel(); clearCandidate(); audio.release(); super.onDestroy() }
}
