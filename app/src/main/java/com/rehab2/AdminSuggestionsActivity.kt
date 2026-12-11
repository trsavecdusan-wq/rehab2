package com.rehab2

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.AacEditorStorage
import com.rehab2.aac.AacStarterContentV1
import com.rehab2.aac.AacStoragePaths
import org.json.JSONArray
import org.json.JSONObject
import com.rehab2.aac.ai.*
import java.util.concurrent.Executors

class AdminSuggestionsActivity : com.rehab2.settings.LocalizedActivity() {
    private fun userError(error:Throwable?)=com.rehab2.settings.L10n.userErrorForUi(this,error)

    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    companion object {
        private var grantUntil = 0L
        /** Called only by SettingsActivity after its existing admin PIN check. */
        @Synchronized fun openAfterPin(context: Context) {
            grantUntil = SystemClock.elapsedRealtime() + 10000L
            context.startActivity(Intent(context, AdminSuggestionsActivity::class.java))
        }
        @Synchronized private fun consumeGrant(): Boolean {
            val allowed = grantUntil > SystemClock.elapsedRealtime()
            grantUntil = 0L
            return allowed
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var cards: LinearLayout
    private lateinit var repository: AacSuggestionRepository
    private var filter: SuggestionStatus? = null
    private var page = 0
    private var generation = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // No exported entry, intent bypass or persisted authorization. Re-entry requires the existing PIN path.
        if (!consumeGrant()) { finish(); return }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 20, 20, 20) }
        root.addView(TextView(this).apply { text = t("screen.patient.2be9b1e2bfe1"); textSize = 24f })
        root.addView(TextView(this).apply { text = t("screen.patient.b3553770663b") })
        root.addView(Switch(this).apply {
            text = t("screen.patient.d1909c2822aa")
            isChecked = AacObservation.isEnabled(this@AdminSuggestionsActivity)
            setOnCheckedChangeListener { _, value -> AacObservation.setEnabled(this@AdminSuggestionsActivity, value) }
        })
        val statuses = listOf(null, SuggestionStatus.ADMIN_REVIEW, SuggestionStatus.APPROVED, SuggestionStatus.REJECTED, SuggestionStatus.MERGED_WITH_EXISTING)
        root.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@AdminSuggestionsActivity, android.R.layout.simple_spinner_dropdown_item,
                statuses.map { t("screen.ai.status.${it?.name ?: "ALL"}") })
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    filter = statuses[position]; page = 0; refresh()
                }
            }
        })
        cards = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(cards) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(LinearLayout(this).apply {
            addView(Button(this@AdminSuggestionsActivity).apply { text = t("screen.patient.6b343af176ea"); setOnClickListener { page = (page - 1).coerceAtLeast(0); refresh() } })
            addView(Button(this@AdminSuggestionsActivity).apply { text = t("screen.patient.3a8a3c83d29b"); setOnClickListener { page++; refresh() } })
        })
        root.addView(Button(this).apply { text = t("screen.patient.0d434e303c42"); setOnClickListener { finish() } })
        setContentView(root)
        val app = applicationContext
        repository = AacSuggestionRepository(AacObservation.directory(app)) {
            // Entire catalog, not profile-filtered HOME or currently visible page.
            // Fail closed for review if a local catalog is corrupt: do not approve against a silent fallback.
            val file = AacStoragePaths.getAacItemsFile(app)
            val expectedLocalCount = file?.takeIf { it.exists() }?.let {
                val raw = it.readText().trim()
                val rows = if (raw.startsWith("[")) JSONArray(raw) else JSONObject(raw).getJSONArray("items")
                require(rows.length() > 0) { t("screen.patient.9290391abaf6") }
                repeat(rows.length()) { index -> require(rows.getJSONObject(index).getString("id").isNotBlank()) }
                rows.length()
            }
            val local = AacEditorStorage.loadItems(app)
            require(expectedLocalCount == null || local.size == expectedLocalCount) { t("screen.patient.fac86f3bd9b1") }
            (AacStarterContentV1.items() + local).associateBy { it.id }.values.toList()
        }
        refresh()
    }
    override fun onDestroy() { worker.shutdownNow(); super.onDestroy() }

    private fun refresh() {
        if (!::repository.isInitialized || !::cards.isInitialized) return
        val currentGeneration = ++generation
        val selectedFilter = filter; val requestedPage = page
        worker.execute {
            runCatching {
                val all = repository.listAll().filter { selectedFilter == null || it.status == selectedFilter }.sortedByDescending { it.updatedAt }
                val lastPage = ((all.size - 1).coerceAtLeast(0) / 20)
                val selectedPage = requestedPage.coerceIn(0, lastPage)
                val rows = all.drop(selectedPage * 20).take(20).map {
                    Triple(it, repository.duplicate(it), TemporaryIconRenderer.loadCategoryImage(applicationContext, it.temporaryCategory))
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed || currentGeneration != generation) return@runOnUiThread
                    page = selectedPage; cards.removeAllViews()
                    cards.addView(TextView(this).apply { text = t("screen.patient.ffd0cb3020b2", "p0" to (all.size).toString(), "p1" to (page + 1).toString(), "p2" to (lastPage + 1).toString()) })
                    rows.forEach { (s, duplicate, image) ->
                        cards.addView(TemporaryIconRenderer.create(this, s, image))
                        cards.addView(TextView(this).apply {
                            text = s.languages().filter { s.label(it).isNotBlank() }.joinToString("\n") { language ->
                                t("screen.ai.contentLabel","language" to com.rehab2.settings.L10n.languageName(language,com.rehab2.settings.L10n.ui(this@AdminSuggestionsActivity)),"text" to s.label(language))
                            } + "\n" + t("screen.ai.details", "source" to s.sourceType, "context" to s.sourceContext,
                                "p4" to com.rehab2.settings.L10n.number(s.confidence, com.rehab2.settings.L10n.ui(this@AdminSuggestionsActivity)),
                                "p5" to s.suggestedParentId.orEmpty(), "p6" to t("screen.ai.duplicate.${duplicate.kind.name}"),
                                "p7" to duplicate.itemIds.joinToString(), "p8" to t("screen.ai.status.${s.status.name}"))
                        })
                        fun action(label: String, run: () -> Unit) { cards.addView(Button(this).apply { text = label; setOnClickListener { run() } }) }
                        action(t("screen.patient.69e89f6d166d")) { edit(s) }
                        action(t("screen.patient.a34d9c59c963")) {
                            if (duplicate.kind == DuplicateKind.POSSIBLE_DUPLICATE) AlertDialog.Builder(this)
                                .setMessage(t("screen.patient.7cc7c5f37a0e", "p0" to (duplicate.itemIds.joinToString()).toString()))
                                .setPositiveButton(t("screen.patient.a34d9c59c963")) { _, _ -> mutate { repository.approve(s.id, acknowledgePossibleDuplicate = true) } }.setNegativeButton(t("screen.patient.245fb6f29e34"), null).show()
                            else mutate { repository.approve(s.id) }
                        }
                        action(t("screen.patient.f743d006ca20")) { mutate { repository.reject(s.id) } }
                        action(t("screen.patient.8c72c9a54298")) {
                            val input = EditText(this).apply { hint = t("screen.patient.2cec0b7db66e"); setText(duplicate.itemIds.firstOrNull().orEmpty()) }
                            AlertDialog.Builder(this).setTitle(t("screen.patient.2167b78edd9d")).setView(input)
                                .setPositiveButton(t("screen.patient.4e2ff566b428")) { _, _ -> val id = input.text.toString().trim(); mutate { repository.mergeWithExisting(s.id, id) } }
                                .setNegativeButton(t("screen.patient.245fb6f29e34"), null).show()
                        }
                    }
                }
            }.onFailure { showError(it) }
        }
    }
    private fun mutate(action: () -> Unit) {
        worker.execute { runCatching { action() }.onSuccess { runOnUiThread { if (!isFinishing && !isDestroyed) refresh() } }.onFailure { showError(it) } }
    }
    private fun showError(error: Throwable) = runOnUiThread {
        if (!isFinishing && !isDestroyed) Toast.makeText(this, t("screen.patient.1cd7c86f2753", "p0" to userError(error)), Toast.LENGTH_LONG).show()
    }
    private fun edit(s: AacSuggestion) {
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun field(label: String, value: String) = EditText(this).apply { hint = label; setText(value); form.addView(this) }
        val meaning = field(t("screen.patient.359a10b0c180"), s.normalizedMeaning)
        val languages=s.languages()
        form.addView(TextView(this).apply { text=t("screen.ai.baseLanguage") })
        val base=Spinner(this).apply {
            adapter=ArrayAdapter(this@AdminSuggestionsActivity,android.R.layout.simple_spinner_dropdown_item,
                languages.map { com.rehab2.settings.L10n.languageName(it,com.rehab2.settings.L10n.ui(this@AdminSuggestionsActivity)) })
            setSelection(languages.indexOf(s.baseLanguage));form.addView(this)
        }
        val localizedFields=languages.associateWith { language ->
            val name=com.rehab2.settings.L10n.languageName(language,com.rehab2.settings.L10n.ui(this))
            field(t("screen.ai.labelField","language" to name),s.label(language)) to field(t("screen.ai.speechField","language" to name),s.speech(language))
        }
        val parent = field(t("screen.patient.9db1a8a9cb7c"), s.suggestedParentId.orEmpty())
        val tags = field(t("screen.patient.b17a2a3b1e2b"), s.semanticTags.joinToString(","))
        val note = field(t("screen.patient.ac345823819b"), s.adminNote)
        val category = Spinner(this).apply {
            adapter = ArrayAdapter(this@AdminSuggestionsActivity, android.R.layout.simple_spinner_dropdown_item, TemporaryCategory.values().map { t("screen.ai.category.${it.name}") })
            setSelection(s.temporaryCategory.ordinal); form.addView(this)
        }
        AlertDialog.Builder(this).setTitle(t("screen.patient.7776e5f71a7a")).setView(ScrollView(this).apply { addView(form) })
            .setPositiveButton(t("screen.patient.4c8cd7d9b5c7")) { _, _ ->
                val content=s.contentJson().put("baseLanguage",languages[base.selectedItemPosition])
                localizedFields.forEach { (language,fields) ->
                    com.rehab2.aac.DraftContent.set(content,language,"label",fields.first.text.toString())
                    com.rehab2.aac.DraftContent.set(content,language,"speech",fields.second.text.toString())
                }
                val updated = s.withContent(content).copy(normalizedMeaning = meaning.text.toString().trim(), suggestedParentId = parent.text.toString().trim().ifBlank { null },
                    semanticTags = tags.text.toString().split(',').map { it.trim() }.filter { it.isNotBlank() }, adminNote = note.text.toString(),
                    temporaryCategory = TemporaryCategory.values()[category.selectedItemPosition])
                mutate { repository.update(updated) }
            }.setNegativeButton(t("screen.patient.245fb6f29e34"), null).show()
    }
}
