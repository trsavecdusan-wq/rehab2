package com.rehab2

import android.app.AlertDialog
import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.rehab2.aac.AacContentBootstrap
import com.rehab2.aac.AacEditorAudit
import com.rehab2.aac.AacEditorStorage
import com.rehab2.aac.AacImageGallery
import com.rehab2.aac.AacItem
import com.rehab2.aac.AacLocalizedTextResolver
import com.rehab2.aac.AacStarterContentV1
import com.rehab2.aac.AacStoragePaths
import com.rehab2.aac.IconSource
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.util.Locale

class AacEditorActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args).render(this)
    private lateinit var pageButtons: LinearLayout
    private lateinit var pageTitle: TextView
    private lateinit var recycler: RecyclerView
    private var pages: List<AacEditorStorage.EditorPage> = emptyList()
    private var selectedPageIndex = 0
    private var editLanguage = "sl"
    private val adapter = AacEditorAdapter({ editLanguage }, ::showEditIconDialog)
    private fun iconLabel(item: AacItem) = AacLocalizedTextResolver.resolveLabel(item, editLanguage)
    private fun storedLabel(item: AacItem) = AacEditorStorage.storedLabel(item, editLanguage)
    private fun storedSpeech(item: AacItem) = AacEditorStorage.storedSpeech(item, editLanguage)
    private lateinit var galleryImagePicker: ActivityResultLauncher<Intent>
    private lateinit var personalImagePicker: ActivityResultLauncher<Intent>
    private lateinit var socaCollectionPicker: ActivityResultLauncher<Array<String>>
    private var pendingPersonalItemId: String? = null
    private var pendingPersonalPatientId: String? = null
    private var pendingPersonalRefresh: (() -> Unit)? = null
    private lateinit var cameraCaptureLauncher: ActivityResultLauncher<Uri>
    private var pendingGalleryItemId: String? = null
    private var pendingGalleryRefresh: (() -> Unit)? = null
    private var pendingCameraItemId: String? = null
    private var pendingCameraFile: File? = null
    private var pendingCameraRefresh: (() -> Unit)? = null
    private val imageWorkflowTestItems get() = listOf(
        "gallery" to t("screen.editor.6e320ec0db4e"),
        "camera" to t("screen.editor.32edeecd77ac"),
        "custom" to t("screen.editor.19843fb8e744"),
        "patient" to t("screen.editor.42473d90eeff"),
        "rename" to t("screen.editor.ec8d47067eaa"),
        "used_by" to t("screen.editor.cd7510923c61"),
        "remove" to t("screen.editor.82ff33e718d9"),
        "communicator_visible" to t("screen.editor.9d5ef83ff989")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        socaCollectionPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importSocaCollection(uri)
        }
        editLanguage = savedInstanceState?.getString("editorLanguage")
            ?.takeIf { it in com.rehab2.settings.L10n.supported() }
            ?: com.rehab2.aac.AacLanguageResolver.displayLanguage(this).takeIf { it in com.rehab2.settings.L10n.supported() }
            ?: com.rehab2.settings.L10n.ui(this)
        personalImagePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val itemId = pendingPersonalItemId
            val patientId = pendingPersonalPatientId
            val refresh = pendingPersonalRefresh
            pendingPersonalItemId = null
            pendingPersonalPatientId = null
            pendingPersonalRefresh = null
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && itemId != null && patientId != null && uri != null) {
                val saved = com.rehab2.aac.AacPatientImages.importPhoto(this, patientId, itemId, uri)
                Toast.makeText(this, if (saved) t("screen.editor.b3cad8ac54b5") else t("screen.editor.f46c2d87dcd6"), Toast.LENGTH_LONG).show()
                if (saved) { refresh?.invoke(); loadEditorPages() }
            }
        }
        galleryImagePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            handleGalleryImageResult(result.resultCode, result.data?.data)
        }
        cameraCaptureLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            handleCameraCaptureResult(success)
        }
        setContentView(R.layout.activity_aac_editor)
        SettingsGuide.install(this, SettingsGuideTopics.icons)

        pageButtons = findViewById(R.id.aacEditorPageButtons)
        pageTitle = findViewById(R.id.txtAacEditorPageTitle)
        recycler = findViewById(R.id.recyclerAacEditorTiles)
        recycler.layoutManager = GridLayoutManager(this, 5)
        recycler.adapter = adapter

        findViewById<Button>(R.id.btnAacEditorBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnAacEditorAudit).setOnClickListener { showCommunicatorAuditDialog() }

        loadEditorPages()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("editorLanguage", editLanguage)
        super.onSaveInstanceState(outState)
    }

    private fun loadEditorPages() {
        AacContentBootstrap.ensurePatientStartupContent(this, AacStarterContentV1.items())
        pages = AacEditorStorage.loadPages(this)
        if (pages.isEmpty()) {
            pageTitle.text = t("screen.editor.56b59d076c30")
            adapter.submitItems(emptyList())
            return
        }
        selectedPageIndex = selectedPageIndex.coerceIn(0, pages.lastIndex)
        renderPageButtons()
        showPage(selectedPageIndex)
    }

    private fun renderPageButtons() {
        pageButtons.removeAllViews()
        pageButtons.addView(Button(this).apply {
            text = t("soca.import.title"); com.rehab2.ui.RehabDesign.button(this, "icons")
            setOnClickListener {
                com.rehab2.ui.RehabDesign.report(this@AacEditorActivity, t("soca.import.title"), t("soca.import.explanation"), listOf(
                    com.rehab2.ui.RehabDesign.ReportAction(t("editor.cancel"), android.R.id.button1) {},
                    com.rehab2.ui.RehabDesign.ReportAction(t("soca.import.choose"), android.R.id.button2) {
                        socaCollectionPicker.launch(arrayOf("application/zip", "application/x-zip-compressed"))
                    }))
            }
        })
        pageButtons.addView(Button(this).apply {
            text = t("aac.routes.title"); com.rehab2.ui.RehabDesign.button(this, "icons")
            setOnClickListener { showLegacyRouteReview() }
        })
        pageButtons.addView(Button(this).apply {
            text = t("editor.contentLanguage", "language" to com.rehab2.settings.L10n.languageName(editLanguage, com.rehab2.settings.L10n.ui(this@AacEditorActivity)))
            setOnClickListener {
                val languages = com.rehab2.settings.L10n.supported()
                AlertDialog.Builder(this@AacEditorActivity)
                    .setTitle(t("editor.selectLanguage"))
                    .setSingleChoiceItems(languages.map { com.rehab2.settings.L10n.languageName(it, com.rehab2.settings.L10n.ui(this@AacEditorActivity)) }.toTypedArray(), languages.indexOf(editLanguage)) { dialog, index ->
                        editLanguage = languages[index]; dialog.dismiss(); renderPageButtons(); showPage(selectedPageIndex)
                    }.setNegativeButton(t("editor.cancel"), null).show()
            }
        })
        pages.forEachIndexed { index, page ->
            val button = Button(this).apply {
                text = page.title
                isAllCaps = false
                setTextColor(0xFFF4F7FA.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                backgroundTintList = android.content.res.ColorStateList.valueOf(
                    if (index == selectedPageIndex) 0xFF2F5F9E.toInt() else 0xFF34414D.toInt()
                )
                setOnClickListener {
                    selectedPageIndex = index
                    renderPageButtons()
                    showPage(index)
                }
            }
            val params = LinearLayout.LayoutParams(
                resources.getDimensionPixelSize(R.dimen.aac_editor_page_button_width),
                resources.getDimensionPixelSize(R.dimen.aac_editor_page_button_height)
            ).apply {
                marginEnd = resources.getDimensionPixelSize(R.dimen.aac_editor_page_button_gap)
            }
            pageButtons.addView(button, params)
        }
    }

    private fun showPage(index: Int) {
        val page = pages.getOrNull(index) ?: return
        pageTitle.text = page.title
        adapter.submitItems(page.items, AacEditorStorage.hiddenItemIds(this))
    }

    private fun showLegacyRouteReview() {
        val progress = AlertDialog.Builder(this).setMessage(t("aac.audit.running"))
            .setNegativeButton(t("editor.cancel"), null).show()
        Thread({
            val result = runCatching { com.rehab2.aac.AacLegacyRouteRecovery.prepare(this) }
            runOnUiThread {
                if (isFinishing || isDestroyed || !progress.isShowing) return@runOnUiThread
                progress.dismiss()
                val review = result.getOrNull()
                val message = if (review == null) t("aac.routes.conflict") else buildString {
                    appendLine(t("aac.routes.explanation")); appendLine()
                    val byId = review.catalogue.associateBy { it.id }
                    review.plan.additions.forEach { edge ->
                        appendLine("${iconLabel(byId.getValue(edge.parent))} → ${iconLabel(byId.getValue(edge.child))}")
                    }
                    if (review.plan.additions.isEmpty()) appendLine(t("aac.routes.noChanges"))
                }
                val actions = mutableListOf(com.rehab2.ui.RehabDesign.ReportAction(t("editor.cancel"), android.R.id.button1) {})
                if (review != null && review.plan.additions.isNotEmpty()) actions.add(
                    com.rehab2.ui.RehabDesign.ReportAction(t("aac.routes.apply"), android.R.id.button2) {
                        runLegacyRouteChange { com.rehab2.aac.AacLegacyRouteRecovery.activate(this, review) }
                    })
                if (com.rehab2.aac.AacLegacyRouteRecovery.hasApproval(this)) actions.add(
                    com.rehab2.ui.RehabDesign.ReportAction(t("aac.routes.undo"), android.R.id.button3) {
                        runLegacyRouteChange { com.rehab2.aac.AacLegacyRouteRecovery.disable(this) }
                    })
                com.rehab2.ui.RehabDesign.report(this, t("aac.routes.title"), message, actions)
            }
        }, "aac-route-review").start()
    }
    private fun importSocaCollection(uri: Uri) {
        val progress = AlertDialog.Builder(this).setMessage(t("soca.import.running")).setCancelable(false).show()
        val app = applicationContext
        Thread({
            val result = runCatching { com.rehab2.aac.AacSocaCollection.importUri(app, uri) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                progress.dismiss()
                val imported = result.getOrNull()
                val message = if (imported == null) t("soca.import.failed") else
                    t("soca.import.saved", "symbols" to imported.symbols, "corrections" to imported.corrections)
                com.rehab2.ui.RehabDesign.report(this, t("soca.import.title"), message, listOf(
                    com.rehab2.ui.RehabDesign.ReportAction(t("ui.confirm"), android.R.id.button1) {}))
            }
        }, "soca-collection-import").start()
    }
    private fun runLegacyRouteChange(operation: () -> Unit) {
        val progress = AlertDialog.Builder(this).setMessage(t("aac.audit.running")).setCancelable(false).show()
        Thread({
            val result = runCatching(operation)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                progress.dismiss()
                AlertDialog.Builder(this).setMessage(t(if (result.isSuccess) "aac.routes.saved" else "aac.routes.conflict"))
                    .setPositiveButton(t("ui.confirm"), null).show()
            }
        }, "aac-route-activation").start()
    }

    private fun showCommunicatorAuditDialog() {
        val progress = AlertDialog.Builder(this).setMessage(t("aac.audit.running"))
            .setNegativeButton(t("screen.editor.e9f0f9850b98"), null).create()
        progress.show()
        val selectedLanguage = editLanguage
        Thread({
            val result = runCatching {
                val report = AacEditorAudit.report(this, selectedLanguage)
                report to buildString {
                    appendLine(t("aac.audit.summary", "stored" to report.storedCount,
                        "inspected" to report.inspectedCount,
                        "personal" to (report.personalCount?.toString() ?: "?")))
                    appendLine()
                    append(AacEditorAudit.format(this@AacEditorActivity, report.problems))
                    appendLine(); appendLine(); append(buildImageCleanupAuditText())
                    appendLine(); appendLine(); append(buildImageWorkflowTestText())
                }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed || !progress.isShowing) return@runOnUiThread
                progress.dismiss()
                result.onSuccess { (report, message) -> showCommunicatorAuditResult(report.problems, message) }.onFailure {
                    AlertDialog.Builder(this).setMessage(t("aac.audit.failed"))
                        .setPositiveButton(t("screen.editor.e9f0f9850b98"), null).show()
                }
            }
        }, "aac-local-audit").start()
    }

    private fun showCommunicatorAuditResult(problems: List<AacEditorAudit.Problem>, message: String) {
        com.rehab2.ui.RehabDesign.report(this,
            t("screen.editor.a804a17cf796", "p0" to problems.size), message, listOf(
            com.rehab2.ui.RehabDesign.ReportAction(t("screen.editor.e9f0f9850b98"), android.R.id.button1) {},
            com.rehab2.ui.RehabDesign.ReportAction(t("screen.editor.10a7436c2ce3"), android.R.id.button2) { showImageWorkflowTestPicker() },
            com.rehab2.ui.RehabDesign.ReportAction(t("screen.editor.04ff836faae2"), android.R.id.button3) {
                resetImageWorkflowTestResults()
                Toast.makeText(this, t("screen.editor.37fb1991edd6"), Toast.LENGTH_SHORT).show()
                showCommunicatorAuditDialog()
            }))
    }

    private fun buildImageCleanupAuditText(): String {
        val usedImages = AacEditorStorage.loadItems(this)
            .filter { item -> item.imagePath.isNotBlank() }
            .map { item -> imageUsageKey(item.iconSource, item.imagePath) }
            .toSet()
        val sources = AacImageGallery.sources(this)
            .filter { source ->
                source.iconSource == IconSource.CUSTOM ||
                    source.iconSource == IconSource.CUSTOM_PHOTO ||
                    source.iconSource == IconSource.PATIENT ||
                    source.iconSource == IconSource.PATIENT_PHOTO ||
                    source.iconSource == IconSource.PLACE_PHOTO ||
                    source.iconSource == IconSource.SOCA ||
                    source.iconSource == IconSource.ARASAAC
            }

        val rows = sources.map { source ->
            val entries = AacImageGallery.scan(source)
            val usedEntries = entries.filter { entry -> imageUsageKey(entry.source.iconSource, entry.imagePath) in usedImages }
            val unusedEntries = entries.filterNot { entry -> imageUsageKey(entry.source.iconSource, entry.imagePath) in usedImages }
            ImageCleanupRow(
                title = imageCleanupSourceTitle(source.iconSource),
                total = entries.size,
                used = usedEntries.size,
                unused = unusedEntries.size,
                firstUnused = unusedEntries.take(20).map { entry -> entry.file.name }
            )
        }

        return buildString {
            appendLine(t("screen.editor.394d99713a77"))
            appendLine(t("screen.editor.97ef4fa8cfef"))
            appendLine()
            rows.forEach { row ->
                appendLine(row.title)
                appendLine(t("screen.editor.8b61b4435a7f", "p0" to (row.total)))
                appendLine(t("screen.editor.48309e53fa19", "p0" to (row.used)))
                appendLine(t("screen.editor.300f59842a6c", "p0" to (row.unused)))
                if (row.firstUnused.isNotEmpty()) {
                    appendLine(t("screen.editor.e458974a1399"))
                    row.firstUnused.forEach { fileName -> appendLine("- $fileName") }
                }
                appendLine()
            }
            if (rows.none { it.unused > 0 }) {
                append(t("screen.editor.b6b5a7cadd1a"))
            }
        }.trim()
    }

    private fun buildImageWorkflowTestText(): String = t("editor.workflowHelp", "results" to imageWorkflowTestResultsText())

    private fun imageWorkflowTestResultsText(): String {
        return imageWorkflowTestItems.mapIndexed { index, item ->
            "${index + 1}. ${item.second}: ${imageWorkflowTestStatus(item.first)}"
        }.joinToString("\n")
    }

    private fun showImageWorkflowTestPicker() {
        val labels = imageWorkflowTestItems.map { item ->
            "${item.second}: ${imageWorkflowTestStatus(item.first)}"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.10a7436c2ce3"))
            .setItems(labels) { _, which ->
                imageWorkflowTestItems.getOrNull(which)?.let { item ->
                    showImageWorkflowStatusPicker(item.first, item.second)
                }
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun showImageWorkflowStatusPicker(itemKey: String, itemLabel: String) {
        val codes = listOf("NOT_TESTED", "PASS", "FAIL")
        val statuses = codes.map { t("editor.workflow." + it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(itemLabel)
            .setItems(statuses) { _, which ->
                val selectedStatus = codes.getOrElse(which) { "NOT_TESTED" }
                imageWorkflowPrefs()
                    .edit()
                    .putString(imageWorkflowTestPreferenceKey(itemKey), selectedStatus)
                    .apply()
                Toast.makeText(this, t("screen.editor.2ea137f2c007"), Toast.LENGTH_SHORT).show()
                showCommunicatorAuditDialog()
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun imageWorkflowTestStatus(itemKey: String): String {
        val saved = imageWorkflowPrefs().getString(imageWorkflowTestPreferenceKey(itemKey), null)
        return t("editor.workflow." + AacEditorStorage.workflowStatusCode(saved))
    }

    private fun resetImageWorkflowTestResults() {
        val editor = imageWorkflowPrefs().edit()
        imageWorkflowTestItems.forEach { item ->
            editor.putString(imageWorkflowTestPreferenceKey(item.first), "NOT_TESTED")
        }
        editor.apply()
    }

    private fun imageWorkflowPrefs() = getSharedPreferences("aac_editor_image_workflow_test", MODE_PRIVATE)

    private fun imageWorkflowTestPreferenceKey(itemKey: String): String {
        return "aac_editor_image_test_$itemKey"
    }

    private fun imageUsageKey(iconSource: IconSource, imagePath: String): String {
        val normalizedPath = normalizedImageUsagePath(iconSource, imagePath)
        return "${iconSource.name}:$normalizedPath"
    }

    private fun normalizedImageUsagePath(iconSource: IconSource, imagePath: String): String {
        val normalizedPath = imagePath.trim().replace('\\', '/').removePrefix("/")
        val sourcePrefix = when (iconSource) {
            IconSource.CUSTOM, IconSource.CUSTOM_PHOTO -> "custom/"
            IconSource.PATIENT, IconSource.PATIENT_PHOTO -> "patient/"
            IconSource.PLACE_PHOTO -> "places/"
            IconSource.SOCA -> "soca/"
            IconSource.ARASAAC -> "arasaac/"
            IconSource.SYSTEM -> "system/"
        }
        return normalizedPath.removePrefix(sourcePrefix).lowercase(Locale.ROOT)
    }

    private fun imageCleanupSourceTitle(iconSource: IconSource): String {
        return when (iconSource) {
            IconSource.CUSTOM, IconSource.CUSTOM_PHOTO -> t("screen.editor.53dfea1b4566")
            IconSource.PATIENT, IconSource.PATIENT_PHOTO -> t("screen.editor.cf14c7353475")
            IconSource.PLACE_PHOTO -> t("screen.editor.7b3e5296e258")
            IconSource.SOCA -> "SOČA"
            IconSource.ARASAAC -> "ARASAAC"
            IconSource.SYSTEM -> t("screen.editor.5675a95de706")
        }
    }

    private data class ImageCleanupRow(
        val title: String,
        val total: Int,
        val used: Int,
        val unused: Int,
        val firstUnused: List<String>
    )

    private fun showEditIconDialog(item: AacItem) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_aac_editor_icon, null)
        val preview = dialogView.findViewById<ImageView>(R.id.imgAacEditorPreview)
        val itemId = dialogView.findViewById<TextView>(R.id.txtAacEditorItemId)
        val label = dialogView.findViewById<TextView>(R.id.txtAacEditorLabel)
        val speech = dialogView.findViewById<TextView>(R.id.txtAacEditorSpeech)
        val imagePath = dialogView.findViewById<TextView>(R.id.txtAacEditorImagePath)
        val hiddenStatus = dialogView.findViewById<TextView>(R.id.txtAacEditorHiddenStatus)
        val childList = dialogView.findViewById<LinearLayout>(R.id.aacEditorChildrenList)
        val changeImage = dialogView.findViewById<Button>(R.id.btnAacEditorChangeImage)
        val pickCustomFolder = dialogView.findViewById<Button>(R.id.btnAacEditorPickCustomFolder)
        val pickPatientFolder = dialogView.findViewById<Button>(R.id.btnAacEditorPickPatientFolder)
        val pickSocaFolder = dialogView.findViewById<Button>(R.id.btnAacEditorPickSocaFolder)
        val pickArasaacFolder = dialogView.findViewById<Button>(R.id.btnAacEditorPickArasaacFolder)
        val pickGalleryImage = dialogView.findViewById<Button>(R.id.btnAacEditorPickGalleryImage)
        val capturePhoto = dialogView.findViewById<Button>(R.id.btnAacEditorCapturePhoto)
        val removeImage = dialogView.findViewById<Button>(R.id.btnAacEditorRemoveImage)
        val copyIcon = dialogView.findViewById<Button>(R.id.btnAacEditorCopyIcon)
        val toggleHidden = dialogView.findViewById<Button>(R.id.btnAacEditorToggleHidden)
        val addChild = dialogView.findViewById<Button>(R.id.btnAacEditorAddChild)
        val addNewChild = dialogView.findViewById<Button>(R.id.btnAacEditorAddNewChild)
        val editLabel = dialogView.findViewById<Button>(R.id.btnAacEditorEditLabel)
        val editSpeech = dialogView.findViewById<Button>(R.id.btnAacEditorEditSpeech)

        var currentItem = item
        lateinit var dialog: AlertDialog

        fun refreshDialogContent() {
            currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == item.id } ?: currentItem
            val allItems = AacEditorStorage.loadItems(this)
            val hiddenIds = AacEditorStorage.hiddenItemIds(this)
            val isHidden = currentItem.id in hiddenIds
            bindPreview(preview, currentItem)
            itemId.text = t("editor.itemIdentity","id" to currentItem.id)
            label.text = t("editor.labelValue", "language" to editLanguage, "value" to storedLabel(currentItem))
            speech.text = t("editor.speechValue", "language" to editLanguage, "value" to storedSpeech(currentItem))
            imagePath.text = imageStatusText(currentItem)
            hiddenStatus.text = if (isHidden) t("screen.editor.1fb8a89c52ce") else ""
            toggleHidden.text = if (isHidden) t("screen.editor.4b6f0db4e70e") else t("screen.editor.10e3eca25ca4")
            renderChildSection(
                parent = currentItem,
                allItems = allItems,
                childList = childList,
                editDialog = dialog,
                refresh = { refreshDialogContent() }
            )
        }

        dialog = AlertDialog.Builder(this)
            .setTitle(t("screen.editor.1e6648cc1c04"))
            .setView(dialogView)
            .setNegativeButton(t("screen.editor.e9f0f9850b98"), null)
            .create()

        changeImage.setOnClickListener {
            showImageSourceDialog(currentItem, dialog)
        }
        pickCustomFolder.setOnClickListener {
            showSimpleImageSourceBrowser(currentItem, IconSource.CUSTOM) { refreshDialogContent() }
        }
        pickPatientFolder.setOnClickListener {
            showSimpleImageSourceBrowser(currentItem, IconSource.PATIENT) { refreshDialogContent() }
        }
        pickSocaFolder.setOnClickListener {
            showSimpleImageSourceBrowser(currentItem, IconSource.SOCA) { refreshDialogContent() }
        }
        pickArasaacFolder.setOnClickListener {
            showSimpleImageSourceBrowser(currentItem, IconSource.ARASAAC) { refreshDialogContent() }
        }
        pickGalleryImage.setOnClickListener {
            openGalleryImagePicker(currentItem) { refreshDialogContent() }
        }
        dialogView.findViewById<Button>(R.id.btnAacEditorPersonalImage).setOnClickListener {
            showPersonalImageActions(currentItem) { refreshDialogContent() }
        }
        capturePhoto.setOnClickListener {
            openCameraCapture(currentItem) { refreshDialogContent() }
        }
        removeImage.setOnClickListener {
            removeImageFromItem(currentItem) { refreshDialogContent() }
        }
        copyIcon.setOnClickListener {
            showCopyIconDialog(currentItem) { refreshDialogContent() }
        }
        toggleHidden.setOnClickListener {
            toggleHiddenMarker(currentItem) { refreshDialogContent() }
        }
        addChild.setOnClickListener {
            showAddChildDialog(currentItem) { refreshDialogContent() }
        }
        addNewChild.setOnClickListener {
            showAddNewChildIconDialog(currentItem) { refreshDialogContent() }
        }
        editLabel.setOnClickListener {
            showTextEditDialog(
                title = t("screen.editor.70ab74435a5a"),
                currentValue = storedLabel(currentItem),
                onSave = { value ->
                    saveTextChange(
                        saved = AacEditorStorage.updateLabel(this, currentItem.id, editLanguage, value),
                        dialog = dialog
                    )
                }
            )
        }
        editSpeech.setOnClickListener {
            showTextEditDialog(
                title = t("screen.editor.dd66c64926e2"),
                currentValue = storedSpeech(currentItem),
                onSave = { value ->
                    saveTextChange(
                        saved = AacEditorStorage.updateSpeechText(this, currentItem.id, editLanguage, value),
                        dialog = dialog
                    )
                }
            )
        }

        refreshDialogContent()
        dialog.show()
    }

    private fun renderChildSection(
        parent: AacItem,
        allItems: List<AacItem>,
        childList: LinearLayout,
        editDialog: AlertDialog,
        refresh: () -> Unit
    ) {
        childList.removeAllViews()
        val itemsById = allItems.associateBy { it.id }
        if (parent.children.isEmpty()) {
            childList.addView(TextView(this).apply {
                text = t("screen.editor.6153c0e5dc6b")
                setTextColor(0xFFDCE6EF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setPadding(8, 8, 8, 8)
            })
            return
        }

        parent.children.forEachIndexed { index, childId ->
            val child = itemsById[childId]
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(10, 10, 10, 10)
                setBackgroundColor(0xFF1E2329.toInt())
            }
            row.addView(TextView(this).apply {
                text = "${index + 1}. ${child?.let(::iconLabel) ?: childId} ($childId)"
                setTextColor(0xFFF4F7FA.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            val buttons = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 0)
            }
            buttons.addView(buildChildActionButton(t("screen.editor.960897180a6b")) {
                if (index > 0) {
                    updateChildren(parent, parent.children.toMutableList().also {
                        val moved = it.removeAt(index)
                        it.add(index - 1, moved)
                    }, refresh)
                }
            })
            buttons.addView(buildChildActionButton(t("screen.editor.3d879b15dddc")) {
                if (index < parent.children.lastIndex) {
                    updateChildren(parent, parent.children.toMutableList().also {
                        val moved = it.removeAt(index)
                        it.add(index + 1, moved)
                    }, refresh)
                }
            })
            buttons.addView(buildChildActionButton(t("screen.editor.5f06c8ebd79a")) {
                confirmRemoveChild(parent, childId, child?.let(::iconLabel) ?: childId, editDialog, refresh)
            })
            row.addView(buttons)
            childList.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 8
                }
            )
        }
    }

    private fun buildChildActionButton(textValue: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = textValue
            isAllCaps = false
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF34414D.toInt())
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(0, 52, 1f).apply {
                marginEnd = 6
            }
        }
    }

    private fun confirmRemoveChild(
        parent: AacItem,
        childId: String,
        childLabel: String,
        editDialog: AlertDialog,
        refresh: () -> Unit
    ) {
        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.06460566ec60"))
            .setMessage(t("screen.editor.c75600c30058", "p0" to (childLabel)))
            .setPositiveButton(t("screen.editor.5f06c8ebd79a")) { _, _ ->
                updateChildren(parent, parent.children.filterNot { it == childId }, refresh)
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun updateChildren(parent: AacItem, nextChildren: List<String>, refresh: () -> Unit) {
        val saved = AacEditorStorage.updateChildren(this, parent.id, nextChildren)
        if (saved) {
            Toast.makeText(this, t("screen.editor.73a708c93a41"), Toast.LENGTH_SHORT).show()
            loadEditorPages()
            refresh()
        } else {
            Toast.makeText(this, t("screen.editor.1421fc510c2f"), Toast.LENGTH_LONG).show()
        }
    }

    private fun showAddChildDialog(parent: AacItem, refresh: () -> Unit) {
        val allItems = AacEditorStorage.loadItems(this)
        lateinit var pickerDialog: AlertDialog
        val adapter = AacItemPickerAdapter(emptyList(), { editLanguage }) { child ->
            addChildIfAllowed(parent, child, refresh)
            pickerDialog.dismiss()
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF121417.toInt())
            setPadding(14, 14, 14, 8)
        }
        val title = TextView(this).apply {
            text = t("screen.editor.547abfa4bf37", "p0" to (iconLabel(parent)))
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(4, 0, 4, 12)
        }
        val search = EditText(this).apply {
            hint = t("screen.editor.3bc78c7b2c29")
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            setTextColor(0xFFF4F7FA.toInt())
            setHintTextColor(0xFF9EA8B2.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(16, 10, 16, 10)
            setBackgroundColor(0xFF1E2329.toInt())
        }
        val list = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@AacEditorActivity, 4)
            this.adapter = adapter
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        fun applyFilter(query: String) {
            val normalized = query.trim().lowercase()
            val filtered = allItems
                .filter { candidate ->
                    candidate.id != parent.id &&
                        candidate.id !in parent.children &&
                        !wouldCreateSimpleCycle(parent, candidate) &&
                        (
                            normalized.isBlank() ||
                                iconLabel(candidate).lowercase().contains(normalized) ||
                                candidate.id.lowercase().contains(normalized)
                            )
                }
                .sortedWith(compareBy({ iconLabel(it).lowercase() }, { it.id }))
            adapter.submitItems(filtered)
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilter(s?.toString().orEmpty())
            }

            override fun afterTextChanged(s: Editable?) = Unit
        })

        container.addView(title)
        container.addView(
            search,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 12
            }
        )
        container.addView(
            list,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                resources.getDimensionPixelSize(R.dimen.aac_editor_child_picker_height)
            )
        )
        applyFilter("")

        pickerDialog = AlertDialog.Builder(this)
            .setView(container)
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .create()
        pickerDialog.show()
    }

    private fun addChildIfAllowed(parent: AacItem, child: AacItem, refresh: () -> Unit) {
        when {
            child.id == parent.id -> {
                Toast.makeText(this, t("screen.editor.916ce96006a2"), Toast.LENGTH_LONG).show()
            }
            child.id in parent.children -> {
                Toast.makeText(this, t("screen.editor.f4f4a991d2d0"), Toast.LENGTH_LONG).show()
            }
            wouldCreateSimpleCycle(parent, child) -> {
                Toast.makeText(this, t("screen.editor.5b8415d2e81c"), Toast.LENGTH_LONG).show()
            }
            else -> {
                updateChildren(parent, parent.children + child.id, refresh)
            }
        }
    }

    private fun wouldCreateSimpleCycle(parent: AacItem, child: AacItem): Boolean {
        return parent.id in child.children
    }

    private fun showCopyIconDialog(item: AacItem, refresh: () -> Unit) {
        val allItems = AacEditorStorage.loadItems(this)
        val parent = allItems.firstOrNull { item.id in it.children }
        if (parent == null) {
            Toast.makeText(this, t("screen.editor.356894e186ee"), Toast.LENGTH_LONG).show()
            return
        }

        val existingIds = allItems.map { it.id }.toSet()
        var selectedImagePath = item.imagePath
        var selectedImageFile = resolveImageFile(item)
        var selectedIconSource = item.iconSource
        if (selectedImagePath.isNotBlank() && selectedImageFile?.isFile != true) {
            selectedImagePath = ""
            selectedImageFile = null
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF121417.toInt())
            setPadding(18, 18, 18, 8)
        }
        val labelInput = buildNewIconInput(t("screen.editor.b0d7c2637a4f")).apply { setText(storedLabel(item)) }
        val speechInput = buildNewIconInput(t("screen.editor.c12c581702fc")).apply { setText(storedSpeech(item)) }
        val itemIdInput = buildNewIconInput("itemId").apply { setText(suggestCopyItemId(item.id, existingIds)) }
        val imageInfo = TextView(this).apply {
            text = if (selectedImagePath.isBlank()) {
                t("screen.editor.a11e14a6f5e1")
            } else {
                t("screen.editor.1a4941dd1d4d", "p0" to (selectedImagePath), "p1" to (selectedIconSource.name))
            }
            setTextColor(0xFFDCE6EF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, 8, 0, 8)
        }
        val chooseImage = Button(this).apply {
            text = t("screen.editor.2363405bc95d")
            isAllCaps = false
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF34414D.toInt())
            setOnClickListener {
                showImageSourceDialogForNewIcon { entry ->
                    selectedImagePath = entry.imagePath
                    selectedImageFile = entry.file
                    selectedIconSource = entry.source.iconSource
                    imageInfo.text = t("screen.editor.1a4941dd1d4d", "p0" to (selectedImagePath), "p1" to (selectedIconSource.name))
                }
            }
        }

        container.addView(labelInput, newIconInputParams())
        container.addView(speechInput, newIconInputParams())
        container.addView(itemIdInput, newIconInputParams())
        container.addView(imageInfo)
        container.addView(chooseImage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 58))

        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(this)
            .setTitle(t("screen.editor.d2d3de1970c3"))
            .setView(container)
            .setPositiveButton(t("screen.editor.4c8cd7d9b5c7"), null)
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                saveCopiedIcon(
                    source = item,
                    labelSl = labelInput.text?.toString().orEmpty(),
                    speechTextSl = speechInput.text?.toString().orEmpty(),
                    itemId = itemIdInput.text?.toString().orEmpty(),
                    iconSource = selectedIconSource,
                    imagePath = selectedImagePath,
                    imageFile = selectedImageFile,
                    existingIds = existingIds,
                    dialog = dialog,
                    refresh = refresh
                )
            }
        }
        dialog.show()
    }

    private fun saveCopiedIcon(
        source: AacItem,
        labelSl: String,
        speechTextSl: String,
        itemId: String,
        iconSource: IconSource,
        imagePath: String,
        imageFile: File?,
        existingIds: Set<String>,
        dialog: AlertDialog,
        refresh: () -> Unit
    ) {
        val normalizedLabel = labelSl.trim()
        val normalizedSpeech = speechTextSl.trim()
        val normalizedId = normalizeItemId(itemId)
        when {
            normalizedLabel.isBlank() -> {
                Toast.makeText(this, t("screen.editor.ec0d692f54f1"), Toast.LENGTH_LONG).show()
                return
            }
            normalizedSpeech.isBlank() -> {
                Toast.makeText(this, t("screen.editor.809ccd4eab51"), Toast.LENGTH_LONG).show()
                return
            }
            normalizedId.isBlank() || normalizedId in existingIds || normalizedId == source.id -> {
                Toast.makeText(this, t("screen.editor.7a2d3ba74b55"), Toast.LENGTH_LONG).show()
                return
            }
            imagePath.isBlank() -> {
                AlertDialog.Builder(this)
                    .setTitle(t("screen.editor.ddaaf7d2ef18"))
                    .setMessage(t("screen.editor.912069d3ce55"))
                    .setPositiveButton(t("screen.editor.4c8cd7d9b5c7")) { _, _ ->
                        persistCopiedIcon(source, normalizedId, normalizedLabel, normalizedSpeech, iconSource, imagePath, dialog, refresh)
                    }
                    .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
                    .show()
            }
            imageFile == null || !imageFile.isFile || BitmapFactory.decodeFile(imageFile.absolutePath) == null -> {
                Toast.makeText(this, t("screen.editor.79cdb628518b"), Toast.LENGTH_LONG).show()
            }
            else -> {
                persistCopiedIcon(source, normalizedId, normalizedLabel, normalizedSpeech, iconSource, imagePath, dialog, refresh)
            }
        }
    }

    private fun persistCopiedIcon(
        source: AacItem,
        itemId: String,
        labelSl: String,
        speechTextSl: String,
        iconSource: IconSource,
        imagePath: String,
        dialog: AlertDialog,
        refresh: () -> Unit
    ) {
        val saved = AacEditorStorage.copyIconAsSibling(
            this,
            AacEditorStorage.CopyIcon(
                sourceId = source.id,
                newId = itemId,
                labelSl = labelSl,
                speechTextSl = speechTextSl,
                iconSource = iconSource,
                imagePath = imagePath,
                language = editLanguage
            )
        )
        if (saved) {
            Toast.makeText(this, t("screen.editor.b68a4824758d"), Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            loadEditorPages()
            refresh()
        } else {
            Toast.makeText(this, t("screen.editor.64bf7997241d"), Toast.LENGTH_LONG).show()
        }
    }

    private fun toggleHiddenMarker(item: AacItem, refresh: () -> Unit) {
        val hidden = item.id in AacEditorStorage.hiddenItemIds(this)
        val saved = AacEditorStorage.setHidden(this, item.id, !hidden)
        if (saved) {
            Toast.makeText(
                this,
                if (hidden) t("screen.editor.aa6e0b77eecc") else t("screen.editor.f64bcedc037e"),
                Toast.LENGTH_SHORT
            ).show()
            loadEditorPages()
            refresh()
        } else {
            Toast.makeText(this, t("screen.editor.0b17988ca3e2"), Toast.LENGTH_LONG).show()
        }
    }

    private fun showAddNewChildIconDialog(parent: AacItem, refresh: () -> Unit) {
        val allItems = AacEditorStorage.loadItems(this)
        val existingIds = allItems.map { it.id }.toSet()
        var selectedImagePath = ""
        var selectedImageFile: File? = null
        var selectedIconSource = IconSource.CUSTOM
        var itemIdManuallyEdited = false

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF121417.toInt())
            setPadding(18, 18, 18, 8)
        }
        val labelInput = buildNewIconInput(t("screen.editor.b0d7c2637a4f"))
        val speechInput = buildNewIconInput(t("screen.editor.c12c581702fc"))
        val itemIdInput = buildNewIconInput(t("screen.editor.44c0b0f38380"))
        val imageInfo = TextView(this).apply {
            text = t("screen.editor.a11e14a6f5e1")
            setTextColor(0xFFDCE6EF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, 8, 0, 8)
        }
        val chooseImage = Button(this).apply {
            text = t("screen.editor.2363405bc95d")
            isAllCaps = false
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF34414D.toInt())
        }

        labelInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!itemIdManuallyEdited) {
                    itemIdInput.setText(suggestNewItemId(s?.toString().orEmpty(), existingIds))
                    itemIdInput.setSelection(itemIdInput.text?.length ?: 0)
                }
            }

            override fun afterTextChanged(s: Editable?) = Unit
        })
        itemIdInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) itemIdManuallyEdited = true
        }
        chooseImage.setOnClickListener {
            showImageSourceDialogForNewIcon { entry ->
                selectedImagePath = entry.imagePath
                selectedImageFile = entry.file
                selectedIconSource = entry.source.iconSource
                imageInfo.text = t("screen.editor.1a4941dd1d4d", "p0" to (selectedImagePath), "p1" to (selectedIconSource.name))
            }
        }

        container.addView(labelInput, newIconInputParams())
        container.addView(speechInput, newIconInputParams())
        container.addView(itemIdInput, newIconInputParams())
        container.addView(imageInfo)
        container.addView(
            chooseImage,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                58
            ).apply { bottomMargin = 8 }
        )

        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(this)
            .setTitle(t("screen.editor.85b0666a938d", "p0" to (iconLabel(parent))))
            .setView(container)
            .setPositiveButton(t("screen.editor.4c8cd7d9b5c7"), null)
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                saveNewChildIcon(
                    parent = parent,
                    labelSl = labelInput.text?.toString().orEmpty(),
                    speechTextSl = speechInput.text?.toString().orEmpty(),
                    itemId = itemIdInput.text?.toString().orEmpty(),
                    iconSource = selectedIconSource,
                    imagePath = selectedImagePath,
                    imageFile = selectedImageFile,
                    existingIds = existingIds,
                    dialog = dialog,
                    refresh = refresh
                )
            }
        }
        dialog.show()
    }

    private fun buildNewIconInput(hintText: String): EditText {
        return EditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine(false)
            minLines = 1
            setTextColor(0xFFF4F7FA.toInt())
            setHintTextColor(0xFF9EA8B2.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(16, 12, 16, 12)
            setBackgroundColor(0xFF1E2329.toInt())
        }
    }

    private fun newIconInputParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = 10
        }
    }

    private fun saveNewChildIcon(
        parent: AacItem,
        labelSl: String,
        speechTextSl: String,
        itemId: String,
        iconSource: IconSource,
        imagePath: String,
        imageFile: File?,
        existingIds: Set<String>,
        dialog: AlertDialog,
        refresh: () -> Unit
    ) {
        val normalizedLabel = labelSl.trim()
        val normalizedSpeech = speechTextSl.trim()
        val normalizedId = normalizeItemId(itemId)
        when {
            normalizedLabel.isBlank() -> {
                Toast.makeText(this, t("screen.editor.ec0d692f54f1"), Toast.LENGTH_LONG).show()
                return
            }
            normalizedSpeech.isBlank() -> {
                Toast.makeText(this, t("screen.editor.809ccd4eab51"), Toast.LENGTH_LONG).show()
                return
            }
            normalizedId.isBlank() -> {
                Toast.makeText(this, t("screen.editor.b6ff9813f111"), Toast.LENGTH_LONG).show()
                return
            }
            normalizedId in existingIds -> {
                Toast.makeText(this, t("screen.editor.debbfa5827c0"), Toast.LENGTH_LONG).show()
                return
            }
            normalizedId == parent.id || normalizedId in parent.children -> {
                Toast.makeText(this, t("screen.editor.2423ecf9f7d7"), Toast.LENGTH_LONG).show()
                return
            }
            imagePath.isBlank() -> {
                AlertDialog.Builder(this)
                    .setTitle(t("screen.editor.ddaaf7d2ef18"))
                    .setMessage(t("screen.editor.912069d3ce55"))
                    .setPositiveButton(t("screen.editor.4c8cd7d9b5c7")) { _, _ ->
                        persistNewChildIcon(parent, normalizedId, normalizedLabel, normalizedSpeech, iconSource, imagePath, dialog, refresh)
                    }
                    .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
                    .show()
            }
            imageFile == null || !imageFile.isFile || BitmapFactory.decodeFile(imageFile.absolutePath) == null -> {
                Toast.makeText(this, t("screen.editor.79cdb628518b"), Toast.LENGTH_LONG).show()
            }
            else -> {
                persistNewChildIcon(parent, normalizedId, normalizedLabel, normalizedSpeech, iconSource, imagePath, dialog, refresh)
            }
        }
    }

    private fun persistNewChildIcon(
        parent: AacItem,
        itemId: String,
        labelSl: String,
        speechTextSl: String,
        iconSource: IconSource,
        imagePath: String,
        dialog: AlertDialog,
        refresh: () -> Unit
    ) {
        val saved = AacEditorStorage.addNewChildIcon(
            this,
            AacEditorStorage.NewIcon(
                id = itemId,
                parentId = parent.id,
                labelSl = labelSl,
                speechTextSl = speechTextSl,
                iconSource = iconSource,
                imagePath = imagePath,
                language = editLanguage
            )
        )
        if (saved) {
            Toast.makeText(this, t("screen.editor.98668804ab0d"), Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            loadEditorPages()
            refresh()
        } else {
            Toast.makeText(this, t("screen.editor.3cd7cf12dcd6"), Toast.LENGTH_LONG).show()
        }
    }

    private fun suggestNewItemId(labelSl: String, existingIds: Set<String>): String {
        val base = normalizeItemId("custom_${slugify(labelSl)}").ifBlank { "custom_icon" }
        if (base !in existingIds) return base
        for (index in 2..999) {
            val candidate = "${base}_$index"
            if (candidate !in existingIds) return candidate
        }
        return ""
    }

    private fun suggestCopyItemId(sourceId: String, existingIds: Set<String>): String {
        val base = normalizeItemId("${sourceId}_copy").ifBlank { "custom_icon_copy" }
        if (base !in existingIds) return base
        for (index in 2..999) {
            val candidate = "${base}_$index"
            if (candidate !in existingIds) return candidate
        }
        return ""
    }

    private fun normalizeItemId(value: String): String {
        return slugify(value).trim('_')
    }

    private fun slugify(value: String): String {
        val ascii = Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
        return ascii
            .replace("[^a-z0-9]+".toRegex(), "_")
            .replace("_+".toRegex(), "_")
            .trim('_')
    }

    private fun showImageSourceDialogForNewIcon(onSelected: (AacImageGallery.Entry) -> Unit) {
        val sources = AacImageGallery.sources(this)
        val labels = sources.map { source -> source.title }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.34141663583c"))
            .setItems(labels) { _, which ->
                showImageGalleryDialogForNewIcon(sources[which], onSelected)
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun showImageGalleryDialogForNewIcon(
        source: AacImageGallery.Source,
        onSelected: (AacImageGallery.Entry) -> Unit
    ) {
        val entries = AacImageGallery.scan(source)
        if (entries.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle(t("screen.editor.2363405bc95d"))
                .setMessage(t("screen.editor.a05a13cb211b"))
                .setPositiveButton(t("screen.editor.0d434e303c42")) { _, _ ->
                    showImageSourceDialogForNewIcon(onSelected)
                }
                .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
                .show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF121417.toInt())
            setPadding(12, 12, 12, 12)
        }
        val title = TextView(this).apply {
            text = t("screen.editor.2363405bc95d")
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(4, 0, 4, 12)
        }
        lateinit var galleryDialog: AlertDialog
        val gallery = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@AacEditorActivity, 4)
            adapter = AacImageGalleryAdapter(entries) { entry ->
                showImagePreviewDialogForNewIcon(entry) {
                    onSelected(entry)
                    galleryDialog.dismiss()
                }
            }
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        container.addView(title)
        container.addView(
            gallery,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                resources.getDimensionPixelSize(R.dimen.aac_editor_gallery_height)
            )
        )

        galleryDialog = AlertDialog.Builder(this)
            .setView(container)
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .setPositiveButton(t("screen.editor.0d434e303c42")) { _, _ ->
                showImageSourceDialogForNewIcon(onSelected)
            }
            .create()
        galleryDialog.show()
    }

    private fun showImagePreviewDialogForNewIcon(
        entry: AacImageGallery.Entry,
        onUse: () -> Unit
    ) {
        val decoded = BitmapFactory.decodeFile(entry.file.absolutePath)
        if (!entry.file.isFile || decoded == null) {
            Toast.makeText(this, t("screen.editor.71084fc0b940"), Toast.LENGTH_LONG).show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF121417.toInt())
            setPadding(18, 18, 18, 8)
        }
        val preview = ImageView(this).apply {
            setImageBitmap(decoded)
            setBackgroundColor(0xFF263746.toInt())
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            setPadding(8, 8, 8, 8)
        }
        val details = TextView(this).apply {
            text = buildString {
                appendLine(entry.file.name)
                appendLine(entry.imagePath)
                append(t("screen.editor.5eae84df2677", "p0" to (entry.source.iconSource.name)))
            }
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, 14, 0, 0)
        }
        container.addView(
            preview,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                resources.getDimensionPixelSize(R.dimen.aac_editor_preview_height)
            )
        )
        container.addView(details)

        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.7ff07de54df6"))
            .setView(container)
            .setPositiveButton(t("screen.editor.e43d010065cb")) { _, _ -> onUse() }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun showImageSourceDialog(item: AacItem, editDialog: AlertDialog) {
        val sources = AacImageGallery.sources(this)
        val labels = sources.map { source -> source.title }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.34141663583c"))
            .setItems(labels) { _, which ->
                showImageGalleryDialog(item, editDialog, sources[which])
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun showSimpleImageSourceBrowser(item: AacItem, iconSource: IconSource, refresh: () -> Unit) {
        val currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == item.id } ?: item
        if (currentItem.locked) {
            Toast.makeText(this, t("screen.editor.c8f43d2546f6"), Toast.LENGTH_SHORT).show()
            return
        }

        val source = AacImageGallery.sources(this).firstOrNull { it.iconSource == iconSource }
        if (source == null) {
            Toast.makeText(this, t("screen.editor.c8293884f87c"), Toast.LENGTH_SHORT).show()
            return
        }

        var entries = simpleImageEntries(source)

        if (entries.isEmpty()) {
            Toast.makeText(this, t("screen.editor.c8293884f87c"), Toast.LENGTH_SHORT).show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 16, 24, 8)
        }
        val searchInput = EditText(this).apply {
            hint = t("screen.editor.70bf72a5eaf4")
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine(true)
        }
        val emptyStatus = TextView(this).apply {
            text = ""
            setTextColor(0xFF9AA6B2.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, 10, 0, 8)
        }
        val listView = ListView(this)
        val filteredEntries = entries.toMutableList()
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            filteredEntries.map { entry -> entry.file.name }.toMutableList()
        )
        listView.adapter = adapter

        fun applyFilter(query: String) {
            val normalizedQuery = query.trim().lowercase(Locale.ROOT)
            filteredEntries.clear()
            filteredEntries.addAll(
                if (normalizedQuery.isBlank()) {
                    entries
                } else {
                    entries.filter { entry -> entry.file.name.lowercase(Locale.ROOT).contains(normalizedQuery) }
                }
            )
            adapter.clear()
            adapter.addAll(filteredEntries.map { entry -> entry.file.name })
            adapter.notifyDataSetChanged()
            emptyStatus.text = if (filteredEntries.isEmpty()) t("screen.editor.3b9dfd728b44") else ""
        }

        fun refreshEntries() {
            entries = simpleImageEntries(source)
            applyFilter(searchInput.text?.toString().orEmpty())
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilter(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        listView.setOnItemClickListener { _, _, position, _ ->
            filteredEntries.getOrNull(position)?.let { entry ->
                showSimpleImageEntryActions(currentItem, entry, refresh, ::refreshEntries)
            }
        }

        container.addView(searchInput)
        container.addView(emptyStatus)
        container.addView(
            listView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                resources.getDimensionPixelSize(R.dimen.aac_editor_gallery_height)
            )
        )

        AlertDialog.Builder(this)
            .setTitle(simpleImageSourceTitle(iconSource))
            .setView(container)
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun simpleImageEntries(source: AacImageGallery.Source): List<AacImageGallery.Entry> {
        return AacImageGallery.scan(source)
            .filter { entry -> !entry.file.name.startsWith(".") && entry.file.isFile }
            .sortedBy { entry -> entry.file.name.lowercase(Locale.ROOT) }
    }

    private fun showSimpleImageEntryActions(
        item: AacItem,
        entry: AacImageGallery.Entry,
        refreshEditor: () -> Unit,
        refreshBrowser: () -> Unit
    ) {
        val actions = arrayOf(t("screen.editor.58509a72fe1a"), t("screen.editor.46eb794714ce"), t("screen.editor.c928ee705bf6"))
        AlertDialog.Builder(this)
            .setTitle(entry.file.name)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> applySimpleSelectedImage(item, entry, refreshEditor)
                    1 -> showRenameImageDialog(item, entry, refreshEditor, refreshBrowser)
                    2 -> showImageUsedByDialog(entry)
                }
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun showImageUsedByDialog(entry: AacImageGallery.Entry) {
        val usedByItems = imageUsedByItems(entry)
        val message = if (usedByItems.isEmpty()) {
            t("screen.editor.5038e07adf32")
        } else {
            buildString {
                appendLine(t("screen.editor.c0fae094dbc0"))
                appendLine()
                usedByItems.forEach { item ->
                    val label = iconLabel(item).trim().ifBlank { item.id }
                    appendLine(label)
                }
            }.trim()
        }
        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.c928ee705bf6"))
            .setMessage(message)
            .setPositiveButton(t("screen.editor.e9f0f9850b98"), null)
            .show()
    }

    private fun showRenameImageDialog(
        item: AacItem,
        entry: AacImageGallery.Entry,
        refreshEditor: () -> Unit,
        refreshBrowser: () -> Unit
    ) {
        if (!canRenameImageSource(entry.source.iconSource)) {
            Toast.makeText(this, t("screen.editor.94d7463fc710"), Toast.LENGTH_SHORT).show()
            return
        }
        val parentDir = entry.file.parentFile
        if (parentDir == null || !parentDir.isDirectory || !entry.file.canWrite()) {
            Toast.makeText(this, t("screen.editor.94d7463fc710"), Toast.LENGTH_SHORT).show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 12, 24, 0)
        }
        val help = TextView(this).apply {
            text = buildString {
                append(t("screen.editor.94af13882cef"))
                if (isImageUsedByAacItem(entry)) {
                    append(t("screen.editor.a320ff52f261"))
                }
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, 0, 0, 12)
        }
        val input = EditText(this).apply {
            setText(entry.file.nameWithoutExtension)
            setSelectAllOnFocus(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine(true)
        }
        container.addView(help)
        container.addView(input)

        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.46eb794714ce"))
            .setView(container)
            .setPositiveButton(t("screen.editor.4c8cd7d9b5c7")) { _, _ ->
                renameImageFile(item, entry, input.text?.toString().orEmpty(), refreshEditor, refreshBrowser)
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun renameImageFile(
        item: AacItem,
        entry: AacImageGallery.Entry,
        requestedName: String,
        refreshEditor: () -> Unit,
        refreshBrowser: () -> Unit
    ) {
        val parentDir = entry.file.parentFile
        if (parentDir == null || !parentDir.isDirectory) {
            Toast.makeText(this, t("screen.editor.94d7463fc710"), Toast.LENGTH_SHORT).show()
            return
        }
        val safeBaseName = safeLibraryImageBaseName(requestedName)
        if (safeBaseName.isBlank()) {
            Toast.makeText(this, t("screen.editor.3ffe0e1faa22"), Toast.LENGTH_SHORT).show()
            return
        }
        val extension = entry.file.extension.lowercase(Locale.ROOT).ifBlank { "jpg" }
        val targetFile = File(parentDir, "$safeBaseName.$extension")
        if (targetFile.exists() && !targetFile.equals(entry.file)) {
            Toast.makeText(this, t("screen.editor.9a267590e485"), Toast.LENGTH_SHORT).show()
            return
        }
        if (targetFile.equals(entry.file)) {
            Toast.makeText(this, t("screen.editor.3eb13a3e862c"), Toast.LENGTH_SHORT).show()
            refreshBrowser()
            return
        }
        if (entry.file.renameTo(targetFile)) {
            val currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == item.id } ?: item
            if (currentItem.iconSource == entry.source.iconSource && currentItem.imagePath == entry.imagePath) {
                val nextImagePath = renamedImagePath(entry.imagePath, targetFile.name)
                val updated = AacEditorStorage.updateImage(
                    context = this,
                    itemId = currentItem.id,
                    iconSource = currentItem.iconSource,
                    imagePath = nextImagePath
                )
                if (updated) {
                    Toast.makeText(this, t("screen.editor.8fa2e4b6ab4d"), Toast.LENGTH_SHORT).show()
                    refreshEditor()
                    refreshBrowser()
                    loadEditorPages()
                } else {
                    targetFile.renameTo(entry.file)
                    Toast.makeText(this, t("screen.editor.a244f8c08f72"), Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, t("screen.editor.3eb13a3e862c"), Toast.LENGTH_SHORT).show()
                refreshBrowser()
            }
        } else {
            Toast.makeText(this, t("screen.editor.a244f8c08f72"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun renamedImagePath(oldImagePath: String, newFileName: String): String {
        val normalizedPath = oldImagePath.replace('\\', '/')
        val parentPath = normalizedPath.substringBeforeLast('/', missingDelimiterValue = "")
        return if (parentPath.isBlank()) newFileName else "$parentPath/$newFileName"
    }

    private fun canRenameImageSource(iconSource: IconSource): Boolean {
        return iconSource == IconSource.CUSTOM ||
            iconSource == IconSource.CUSTOM_PHOTO ||
            iconSource == IconSource.PATIENT ||
            iconSource == IconSource.PATIENT_PHOTO ||
            iconSource == IconSource.PLACE_PHOTO
    }

    private fun isImageUsedByAacItem(entry: AacImageGallery.Entry): Boolean {
        return imageUsedByItems(entry).isNotEmpty()
    }

    private fun imageUsedByItems(entry: AacImageGallery.Entry): List<AacItem> {
        return AacEditorStorage.loadItems(this).filter { item ->
            item.iconSource == entry.source.iconSource && item.imagePath == entry.imagePath
        }
    }

    private fun safeLibraryImageBaseName(rawName: String): String {
        val withoutExtension = rawName.trim().substringBeforeLast('.', rawName.trim())
        return Normalizer.normalize(withoutExtension.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("\\s+"), "_")
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_', '-')
    }

    private fun applySimpleSelectedImage(item: AacItem, entry: AacImageGallery.Entry, refresh: () -> Unit) {
        val currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == item.id } ?: item
        if (currentItem.locked) {
            Toast.makeText(this, t("screen.editor.c8f43d2546f6"), Toast.LENGTH_SHORT).show()
            return
        }
        if (!entry.file.isFile) {
            Toast.makeText(this, t("screen.editor.c8293884f87c"), Toast.LENGTH_SHORT).show()
            return
        }
        confirmImageReplacementIfNeeded(currentItem) {
            applySelectedImageNow(currentItem, entry, refresh)
        }
    }

    private fun applySelectedImageNow(item: AacItem, entry: AacImageGallery.Entry, refresh: () -> Unit) {
        val saved = AacEditorStorage.updateImage(
            context = this,
            itemId = item.id,
            iconSource = entry.source.iconSource,
            imagePath = entry.imagePath
        )
        if (saved) {
            Toast.makeText(this, t("screen.editor.439cf0612363"), Toast.LENGTH_SHORT).show()
            refresh()
            loadEditorPages()
        } else {
            Toast.makeText(this, t("screen.editor.3ab0624bafb1"), Toast.LENGTH_LONG).show()
        }
    }

    private fun simpleImageSourceTitle(iconSource: IconSource): String {
        return when (iconSource) {
            IconSource.CUSTOM, IconSource.CUSTOM_PHOTO -> t("screen.editor.12bd68686eb3")
            IconSource.PATIENT, IconSource.PATIENT_PHOTO -> t("screen.editor.c1753f98468d")
            IconSource.PLACE_PHOTO -> t("screen.editor.6cc50acb66cd")
            IconSource.SOCA -> t("screen.editor.f11ca7fb4463")
            IconSource.ARASAAC -> t("screen.editor.9a3e2129a0ae")
            IconSource.SYSTEM -> t("screen.editor.5675a95de706")
        }
    }

    private fun openGalleryImagePicker(item: AacItem, refresh: () -> Unit) {
        val currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == item.id } ?: item
        if (currentItem.locked) {
            Toast.makeText(this, t("screen.editor.c8f43d2546f6"), Toast.LENGTH_SHORT).show()
            return
        }
        confirmImageReplacementIfNeeded(currentItem) {
            openGalleryImagePickerNow(currentItem, refresh)
        }
    }

    private fun openGalleryImagePickerNow(item: AacItem, refresh: () -> Unit) {
        pendingGalleryItemId = item.id
        pendingGalleryRefresh = refresh
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            galleryImagePicker.launch(intent)
        } catch (_: Exception) {
            pendingGalleryItemId = null
            pendingGalleryRefresh = null
            Toast.makeText(this, t("screen.editor.252774ce1a52"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleGalleryImageResult(resultCode: Int, uri: Uri?) {
        val itemId = pendingGalleryItemId
        val refresh = pendingGalleryRefresh
        pendingGalleryItemId = null
        pendingGalleryRefresh = null
        if (resultCode != Activity.RESULT_OK || uri == null || itemId.isNullOrBlank()) {
            return
        }

        val currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == itemId }
        if (currentItem?.locked == true) {
            Toast.makeText(this, t("screen.editor.c8f43d2546f6"), Toast.LENGTH_SHORT).show()
            return
        }

        val savedImagePath = copyGalleryImageToCustomIcons(uri, itemId)
        if (savedImagePath.isNullOrBlank()) {
            Toast.makeText(this, t("screen.editor.252774ce1a52"), Toast.LENGTH_SHORT).show()
            return
        }

        val saved = AacEditorStorage.updateImage(
            context = this,
            itemId = itemId,
            iconSource = IconSource.CUSTOM,
            imagePath = savedImagePath
        )
        if (saved) {
            Toast.makeText(this, t("screen.editor.439cf0612363"), Toast.LENGTH_SHORT).show()
            refresh?.invoke()
            loadEditorPages()
        } else {
            Toast.makeText(this, t("screen.editor.252774ce1a52"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openCameraCapture(item: AacItem, refresh: () -> Unit) {
        val currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == item.id } ?: item
        if (currentItem.locked) {
            Toast.makeText(this, t("screen.editor.c8f43d2546f6"), Toast.LENGTH_SHORT).show()
            return
        }
        confirmImageReplacementIfNeeded(currentItem) {
            openCameraCaptureNow(currentItem, refresh)
        }
    }

    private fun openCameraCaptureNow(item: AacItem, refresh: () -> Unit) {
        val targetFile = createCameraImageFile(item.id)
        if (targetFile == null) {
            Toast.makeText(this, t("screen.editor.1ed242dbfe6a"), Toast.LENGTH_SHORT).show()
            return
        }

        val outputUri = try {
            FileProvider.getUriForFile(this, "$packageName.fileprovider", targetFile)
        } catch (_: Exception) {
            targetFile.delete()
            Toast.makeText(this, t("screen.editor.1ed242dbfe6a"), Toast.LENGTH_SHORT).show()
            return
        }

        pendingCameraItemId = item.id
        pendingCameraFile = targetFile
        pendingCameraRefresh = refresh
        try {
            cameraCaptureLauncher.launch(outputUri)
        } catch (_: Exception) {
            clearPendingCameraCapture(deleteFile = true)
            Toast.makeText(this, t("screen.editor.1ed242dbfe6a"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmImageReplacementIfNeeded(item: AacItem, onConfirmed: () -> Unit) {
        if (item.imagePath.isBlank()) {
            onConfirmed()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.32e5f8b85fa9"))
            .setMessage(t("screen.editor.f56225f4a86b"))
            .setPositiveButton(t("screen.editor.3614a7d2eab3")) { _, _ -> onConfirmed() }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun handleCameraCaptureResult(success: Boolean) {
        val itemId = pendingCameraItemId
        val targetFile = pendingCameraFile
        val refresh = pendingCameraRefresh
        pendingCameraItemId = null
        pendingCameraFile = null
        pendingCameraRefresh = null

        if (!success || itemId.isNullOrBlank() || targetFile == null || !targetFile.exists() || targetFile.length() <= 0L) {
            targetFile?.delete()
            Toast.makeText(this, t("screen.editor.1ed242dbfe6a"), Toast.LENGTH_SHORT).show()
            return
        }

        val currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == itemId }
        if (currentItem?.locked == true) {
            targetFile.delete()
            Toast.makeText(this, t("screen.editor.c8f43d2546f6"), Toast.LENGTH_SHORT).show()
            return
        }

        val saved = AacEditorStorage.updateImage(
            context = this,
            itemId = itemId,
            iconSource = IconSource.CUSTOM,
            imagePath = targetFile.name
        )
        if (saved) {
            Toast.makeText(this, t("screen.editor.98c379b053e0"), Toast.LENGTH_SHORT).show()
            refresh?.invoke()
            loadEditorPages()
        } else {
            targetFile.delete()
            Toast.makeText(this, t("screen.editor.1ed242dbfe6a"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeImageFromItem(item: AacItem, refresh: () -> Unit) {
        val currentItem = AacEditorStorage.loadItems(this).firstOrNull { it.id == item.id } ?: item
        if (currentItem.locked) {
            Toast.makeText(this, t("screen.editor.c8f43d2546f6"), Toast.LENGTH_SHORT).show()
            return
        }
        val saved = AacEditorStorage.clearImage(this, currentItem.id)
        if (saved) {
            Toast.makeText(this, t("screen.editor.28aae5e8ac20"), Toast.LENGTH_SHORT).show()
            refresh()
            loadEditorPages()
        } else {
            Toast.makeText(this, t("screen.editor.d1961c3ac305"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun createCameraImageFile(itemId: String): File? {
        val customDir = AacStoragePaths.getIconsCustomDir(this) ?: return null
        if (!customDir.exists() && !customDir.mkdirs()) return null
        val safeItemId = safeImageItemId(itemId).ifBlank { "aac_icon" }
        return uniqueCustomImageFile(customDir, "custom_${safeItemId}_camera", "jpg")
    }

    private fun clearPendingCameraCapture(deleteFile: Boolean) {
        if (deleteFile) {
            pendingCameraFile?.delete()
        }
        pendingCameraItemId = null
        pendingCameraFile = null
        pendingCameraRefresh = null
    }

    private fun copyGalleryImageToCustomIcons(uri: Uri, itemId: String): String? {
        val customDir = AacStoragePaths.getIconsCustomDir(this) ?: return null
        if (!customDir.exists() && !customDir.mkdirs()) return null
        val extension = galleryImageExtension(uri)
        val safeItemId = safeImageItemId(itemId).ifBlank { "aac_icon" }
        val targetFile = uniqueCustomImageFile(customDir, "custom_$safeItemId", extension)
        return try {
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (!targetFile.exists() || targetFile.length() <= 0L) {
                targetFile.delete()
                return null
            }
            targetFile.name
        } catch (_: Exception) {
            targetFile.delete()
            null
        }
    }

    private fun galleryImageExtension(uri: Uri): String {
        val mimeType = contentResolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()
        val lastPath = uri.lastPathSegment?.lowercase(Locale.ROOT).orEmpty()
        return when {
            mimeType.contains("png") || lastPath.endsWith(".png") -> "png"
            mimeType.contains("webp") || lastPath.endsWith(".webp") -> "webp"
            else -> "jpg"
        }
    }

    private fun uniqueCustomImageFile(directory: File, baseName: String, extension: String): File {
        var candidate = File(directory, "$baseName.$extension")
        var index = 2
        while (candidate.exists()) {
            candidate = File(directory, "${baseName}_$index.$extension")
            index += 1
        }
        return candidate
    }

    private fun safeImageItemId(itemId: String): String {
        return Normalizer.normalize(itemId.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9_]+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
    }

    private fun showImageGalleryDialog(
        item: AacItem,
        editDialog: AlertDialog,
        source: AacImageGallery.Source
    ) {
        val entries = AacImageGallery.scan(source)
        if (entries.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle(t("screen.editor.390c624d18bb", "p0" to (iconLabel(item))))
                .setMessage(t("screen.editor.a05a13cb211b"))
                .setPositiveButton(t("screen.editor.0d434e303c42")) { _, _ ->
                    showImageSourceDialog(item, editDialog)
                }
                .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
                .show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF121417.toInt())
            setPadding(12, 12, 12, 12)
        }
        val title = TextView(this).apply {
            text = t("screen.editor.390c624d18bb", "p0" to (iconLabel(item)))
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(4, 0, 4, 12)
        }
        val gallery = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@AacEditorActivity, 4)
            adapter = AacImageGalleryAdapter(entries) { entry ->
                showImagePreviewDialog(item, editDialog, entry)
            }
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        container.addView(title)
        container.addView(
            gallery,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                resources.getDimensionPixelSize(R.dimen.aac_editor_gallery_height)
            )
        )

        AlertDialog.Builder(this)
            .setView(container)
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .setPositiveButton(t("screen.editor.0d434e303c42")) { _, _ ->
                showImageSourceDialog(item, editDialog)
            }
            .show()
    }

    private fun showImagePreviewDialog(
        item: AacItem,
        editDialog: AlertDialog,
        entry: AacImageGallery.Entry
    ) {
        val decoded = BitmapFactory.decodeFile(entry.file.absolutePath)
        if (!entry.file.isFile || decoded == null) {
            Toast.makeText(this, t("screen.editor.71084fc0b940"), Toast.LENGTH_LONG).show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF121417.toInt())
            setPadding(18, 18, 18, 8)
        }
        val preview = ImageView(this).apply {
            setImageBitmap(decoded)
            setBackgroundColor(0xFF263746.toInt())
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            setPadding(8, 8, 8, 8)
        }
        val details = TextView(this).apply {
            text = buildString {
                appendLine(entry.file.name)
                appendLine(entry.imagePath)
                append(t("screen.editor.5eae84df2677", "p0" to (entry.source.iconSource.name)))
            }
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, 14, 0, 0)
        }
        container.addView(
            preview,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                resources.getDimensionPixelSize(R.dimen.aac_editor_preview_height)
            )
        )
        container.addView(details)

        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.7ff07de54df6"))
            .setView(container)
            .setPositiveButton(t("screen.editor.e43d010065cb")) { _, _ ->
                applySelectedImage(item, editDialog, entry)
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun applySelectedImage(
        item: AacItem,
        editDialog: AlertDialog,
        entry: AacImageGallery.Entry
    ) {
        if (!entry.file.isFile || BitmapFactory.decodeFile(entry.file.absolutePath) == null) {
            Toast.makeText(this, t("screen.editor.6dbcde69818b"), Toast.LENGTH_LONG).show()
            return
        }
        val saved = AacEditorStorage.updateImage(
            context = this,
            itemId = item.id,
            iconSource = entry.source.iconSource,
            imagePath = entry.imagePath
        )
        if (saved) {
            Toast.makeText(this, t("screen.editor.6fc61bd1f407"), Toast.LENGTH_SHORT).show()
            editDialog.dismiss()
            loadEditorPages()
        } else {
            Toast.makeText(this, t("screen.editor.3ab0624bafb1"), Toast.LENGTH_LONG).show()
        }
    }

    private fun showTextEditDialog(title: String, currentValue: String, onSave: (String) -> Unit) {
        val input = EditText(this).apply {
            setText(currentValue)
            setSelectAllOnFocus(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            setPadding(24, 16, 24, 16)
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setPositiveButton(t("screen.editor.4c8cd7d9b5c7")) { _, _ ->
                onSave(input.text.toString())
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private fun saveTextChange(saved: Boolean, dialog: AlertDialog) {
        if (saved) {
            Toast.makeText(this, com.rehab2.settings.L10n.uiText(this, "editor.saved"), Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            loadEditorPages()
        } else {
            Toast.makeText(this, t("screen.editor.dba3e076c614"), Toast.LENGTH_LONG).show()
        }
    }

    private fun bindPreview(imageView: ImageView, item: AacItem) {
        val imageFile = resolveImageFile(item)
        if (imageFile == null) {
            imageView.setImageDrawable(null)
            return
        }
        imageView.setImageBitmap(BitmapFactory.decodeFile(imageFile.absolutePath))
    }

    private fun imageStatusText(item: AacItem): String {
        if (com.rehab2.aac.AacPatientImages.personalFile(this, item.id) != null) {
            return t("screen.editor.73ff014b399e")
        }
        val sourceLabel = imageSourceDisplayName(item.iconSource)
        val imagePath = item.imagePath.trim()
        if (imagePath.isEmpty()) {
            return t("screen.editor.17022cb79616")
        }
        val imageFile = resolveImageFile(item)
        val fileStatus = if (imageFile != null) t("screen.editor.fd9c3633360f") else t("screen.editor.aeea290d4927")
        return t("screen.editor.c6a3c7975031", "p0" to (sourceLabel), "p1" to (imagePath), "p2" to (fileStatus))
    }

    private fun imageSourceDisplayName(iconSource: IconSource): String {
        return when (iconSource) {
            IconSource.SYSTEM -> t("screen.editor.cf07b40a902e")
            IconSource.CUSTOM, IconSource.CUSTOM_PHOTO -> t("screen.editor.abd8064c7fc6")
            IconSource.PATIENT, IconSource.PATIENT_PHOTO -> t("screen.editor.0d28af191f27")
            IconSource.PLACE_PHOTO -> t("screen.editor.78a3ca33342f")
            IconSource.SOCA -> t("screen.editor.1f24229018c9")
            IconSource.ARASAAC -> "ARASAAC"
        }
    }

    private fun resolveImageFile(item: AacItem): File? {
        return com.rehab2.aac.AacPatientImages.resolve(this, item)
            ?.takeIf { it.exists() && it.isFile }
    }

    private fun showPersonalImageActions(item: AacItem, refresh: () -> Unit) {
        if (item.locked) {
            Toast.makeText(this, t("screen.editor.c8f43d2546f6"), Toast.LENGTH_SHORT).show()
            return
        }
        val patientId = try {
            com.rehab2.aac.AacPatientImages.store(this).currentPatientId()
        } catch (_: Exception) {
            Toast.makeText(this, t("screen.editor.6e641b5b16f0"), Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(t("screen.editor.b36b973f7985"))
            .setMessage(t("screen.editor.2c6c8c89c263"))
            .setPositiveButton(t("screen.editor.fdb2cfe08607")) { _, _ ->
                pendingPersonalItemId = item.id
                pendingPersonalPatientId = patientId
                pendingPersonalRefresh = refresh
                try {
                    personalImagePicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                } catch (_: Exception) {
                    pendingPersonalItemId = null
                    pendingPersonalPatientId = null
                    pendingPersonalRefresh = null
                    Toast.makeText(this, t("screen.editor.352c353fb47b"), Toast.LENGTH_LONG).show()
                }
            }
            .setNeutralButton(t("screen.editor.b82abf0bfdec")) { _, _ ->
                val saved = com.rehab2.aac.AacPatientImages.clear(this, patientId, item.id)
                if (saved) { refresh(); loadEditorPages() }
                else Toast.makeText(this, t("screen.editor.0fba3bcff579"), Toast.LENGTH_LONG).show()
            }
            .setNegativeButton(t("screen.editor.245fb6f29e34"), null)
            .show()
    }

    private class AacEditorAdapter(
        private val language: () -> String,
        private val onItemClick: (AacItem) -> Unit
    ) : RecyclerView.Adapter<AacEditorAdapter.ViewHolder>() {
        private var items: List<AacItem> = emptyList()
        private var hiddenIds: Set<String> = emptySet()

        fun submitItems(nextItems: List<AacItem>, nextHiddenIds: Set<String> = emptySet()) {
            items = nextItems
            hiddenIds = nextHiddenIds
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_aac_tile, parent, false)
            return ViewHolder(view, language, onItemClick)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(items[position], items[position].id in hiddenIds)
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(
            itemView: View,
            private val language: () -> String,
            private val onItemClick: (AacItem) -> Unit
        ) : RecyclerView.ViewHolder(itemView) {
            private fun t(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args).render(itemView.context)
            private val image: ImageView = itemView.findViewById(R.id.imgAacTile)
            private val label: TextView = itemView.findViewById(R.id.txtAacTileLabel)

            fun bind(item: AacItem, hidden: Boolean) {
                itemView.setBackgroundColor(0xFF263746.toInt())
                val resolvedLabel = AacLocalizedTextResolver.resolveLabel(item, language())
                label.text = if (hidden) t("screen.editor.e5dc3ce4ad85", "p0" to (resolvedLabel)) else resolvedLabel
                label.gravity = Gravity.CENTER
                label.visibility = View.VISIBLE
                image.setImageDrawable(null)

                val imageFile = com.rehab2.aac.AacPatientImages.resolve(itemView.context, item)
                    ?.takeIf { it.exists() && it.isFile }
                if (imageFile != null) {
                    image.alpha = 1.0f
                    image.setImageBitmap(BitmapFactory.decodeFile(imageFile.absolutePath))
                } else {
                    image.alpha = 0.0f
                }

                itemView.setOnClickListener { onItemClick(item) }
            }
        }
    }

    private class AacImageGalleryAdapter(
        private val entries: List<AacImageGallery.Entry>,
        private val onEntryClick: (AacImageGallery.Entry) -> Unit
    ) : RecyclerView.Adapter<AacImageGalleryAdapter.ViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val context = parent.context
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(8, 8, 8, 8)
                setBackgroundColor(0xFF263746.toInt())
                isClickable = true
                isFocusable = true
            }
            val image = ImageView(context).apply {
                id = View.generateViewId()
                setBackgroundColor(0xFF16202B.toInt())
                scaleType = ImageView.ScaleType.FIT_CENTER
                adjustViewBounds = true
                setPadding(4, 4, 4, 4)
            }
            val label = TextView(context).apply {
                id = View.generateViewId()
                gravity = Gravity.CENTER
                setTextColor(0xFFF4F7FA.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                maxLines = 2
                setPadding(2, 8, 2, 0)
            }
            container.addView(
                image,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    context.resources.getDimensionPixelSize(R.dimen.aac_editor_gallery_thumb_size)
                )
            )
            container.addView(label, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            return ViewHolder(container, image, label, onEntryClick)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(entries[position])
        }

        override fun getItemCount(): Int = entries.size

        class ViewHolder(
            itemView: View,
            private val image: ImageView,
            private val label: TextView,
            private val onEntryClick: (AacImageGallery.Entry) -> Unit
        ) : RecyclerView.ViewHolder(itemView) {
            private fun t(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args).render(itemView.context)
            fun bind(entry: AacImageGallery.Entry) {
                label.text = entry.file.name
                val bitmap = BitmapFactory.decodeFile(entry.file.absolutePath)
                if (bitmap != null) {
                    image.alpha = 1.0f
                    image.setImageBitmap(bitmap)
                } else {
                    image.alpha = 0.0f
                    image.setImageDrawable(null)
                }
                itemView.setOnClickListener { onEntryClick(entry) }
            }
        }
    }

    private class AacItemPickerAdapter(
        private var items: List<AacItem>,
        private val language: () -> String,
        private val onItemClick: (AacItem) -> Unit
    ) : RecyclerView.Adapter<AacItemPickerAdapter.ViewHolder>() {
        fun submitItems(nextItems: List<AacItem>) {
            items = nextItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val context = parent.context
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(8, 8, 8, 8)
                setBackgroundColor(0xFF263746.toInt())
                isClickable = true
                isFocusable = true
            }
            val image = ImageView(context).apply {
                setBackgroundColor(0xFF16202B.toInt())
                scaleType = ImageView.ScaleType.FIT_CENTER
                adjustViewBounds = true
                setPadding(4, 4, 4, 4)
            }
            val label = TextView(context).apply {
                gravity = Gravity.CENTER
                setTextColor(0xFFF4F7FA.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                maxLines = 2
                setPadding(2, 8, 2, 0)
            }
            container.addView(
                image,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    context.resources.getDimensionPixelSize(R.dimen.aac_editor_gallery_thumb_size)
                )
            )
            container.addView(label, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            return ViewHolder(container, image, label, language, onItemClick)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(
            itemView: View,
            private val image: ImageView,
            private val label: TextView,
            private val language: () -> String,
            private val onItemClick: (AacItem) -> Unit
        ) : RecyclerView.ViewHolder(itemView) {
            private fun t(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args).render(itemView.context)
            fun bind(item: AacItem) {
                label.text = "${AacLocalizedTextResolver.resolveLabel(item, language())}\n${item.id}"
                val imageFile = com.rehab2.aac.AacPatientImages.resolve(itemView.context, item)
                    ?.takeIf { it.exists() && it.isFile }
                val bitmap = imageFile?.let { BitmapFactory.decodeFile(it.absolutePath) }
                if (bitmap != null) {
                    image.alpha = 1.0f
                    image.setImageBitmap(bitmap)
                } else {
                    image.alpha = 0.0f
                    image.setImageDrawable(null)
                }
                itemView.setOnClickListener { onItemClick(item) }
            }
        }
    }
}
