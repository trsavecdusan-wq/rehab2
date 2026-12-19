package com.rehab2

import com.rehab2.aac.AacFixedTopRow

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.rehab2.aac.AacContentBootstrap
import com.rehab2.aac.AacCoreV2HomeRepair
import com.rehab2.aac.AacIconZipImporter
import com.rehab2.aac.AacLocalJsonLoader
import com.rehab2.aac.AacPackExporter
import com.rehab2.aac.AacPackImporter
import com.rehab2.aac.AacPackImportPreflight
import com.rehab2.aac.AacStarterContentV1
import com.rehab2.aac.AacStoragePaths
import com.rehab2.aac.AacStoredTranslationCache
import com.rehab2.aac.IconSource
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Faza 2A — zaslon za IZVOZ lokalnega AAC paketa.
 *
 * Ta aktivnost zna izkljucno:
 *   - sprozit izvoz lokalnega AAC paketa v ZIP (AacPackExporter),
 *   - deliti nastali ZIP prek standardnega Android deljenja (FileProvider).
 *
 * Uvoz je dovoljen samo po uspesnem preflight pregledu in izrecni potrditvi.
 * Brez prepisa obstojecih datotek, brez brisanja in brez samodejnega ponovnega zagona AAC.
 */
class AacPackSettingsActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg args: Pair<String, Any>) = com.rehab2.settings.L10n.message(key, *args).render(this)

    companion object {
        private const val EXPORT_BUTTON_COLOR = 0xFF3E7C4A.toInt()
        private const val SHARE_READY_COLOR = 0xFF214A78.toInt()
        private const val BUSY_BUTTON_COLOR = 0xFF5B6672.toInt()
        private const val IMPORT_PREFS_NAME = "aac_pack_import_diagnostics"
        private const val KEY_IMPORT_REPORTS = "import_reports"
        private const val IMPORT_REPORT_SEPARATOR = "\u001E"
        private const val MAX_IMPORT_REPORTS = 5
        private const val PROFILE_SELECTION_PREFS_NAME = "aac_therapist_profile_selection"
        private const val KEY_SELECTED_PROFILE_ID = "selected_profile_id"
        private const val KEY_SELECTED_PROFILE_NAME = "selected_profile_name"
        private const val KEY_SELECTED_PROFILE_TIMESTAMP = "selected_profile_timestamp"
        private const val SOURCE_ACTIVATION_PREFS_NAME = "aac_source_activation"
        private const val KEY_ACTIVE_LIBRARY_SOURCES = "active_library_sources"
        private const val PATIENT_PAGE_PREFS_NAME = "aac_patient_pages"
        private const val KEY_PATIENT_PAGES = "patient_pages"
        private const val KEY_DEFAULT_PATIENT_PAGE_ID = "default_patient_page_id"
        private const val PATIENT_PAGE_SEPARATOR = "\u001E"
        private const val PATIENT_PAGE_FIELD_SEPARATOR = "\u001F"
        private const val AAC_GRID_PREFS_NAME = "aac_grid_settings"
        private const val KEY_AAC_GRID_SIZE = "aac_grid_size"
        private const val KEY_SHOW_SUBICONS_ON_MAIN_PAGES = "show_subicons_on_main_pages"
        private const val DEFAULT_AAC_GRID_SIZE = 4
        private const val AAC_LANGUAGE_PREFS_NAME = "aac_language_settings"
        private const val KEY_AAC_ACTIVE_LANGUAGES = "active_languages"
        private const val KEY_AAC_BASE_LANGUAGE = "base_language"
        private const val PREFS_FILE = "rehab2_prefs"
        private const val PREF_PATIENT_LANGUAGE_1 = "patient_language_1"
        private const val PREF_PATIENT_LANGUAGE_2 = "patient_language_2"
        private const val PREF_PATIENT_LANGUAGE_3 = "patient_language_3"
        private const val PREF_ACTIVE_SPEECH_LANGUAGE = "active_speech_language"
        private const val LIBRARY_PLACEMENT_SOURCE = "library_activation"
        private const val LIBRARY_PAGE_SIZE = 25
        private const val MAX_EDITOR_LIST_ITEMS = 80
        private const val MAX_PROFILE_PREVIEW_BYTES = 64 * 1024
        private const val MAX_ITEMS_PREVIEW_BYTES = 512 * 1024
        private const val SUSPICIOUS_ITEMS_PER_PROFILE = 250
        private val STARTER_DIAGNOSTIC_PRIORITY = listOf(
            "no",
            "yes",
            "dont_understand",
            "thank_you",
            "sorry",
            "help",
            "wait",
            "water",
            "coffee",
            "diaper",
            "body_position",
            "uncomfortable",
            "pain",
            "bad",
            "tired",
            "afraid",
            "not_safe",
            "stop_movement",
            "fear_falling"
        )
    }

    private lateinit var btnExport: Button
    private lateinit var btnShare: Button
    private lateinit var btnCreateTestZip: Button
    private lateinit var btnImportPreflight: Button
    private lateinit var btnImportIconZip: Button
    private lateinit var txtStatus: TextView
    private lateinit var txtLastImportStatus: TextView
    private lateinit var txtAacHealthSummary: TextView
    private lateinit var communicatorDashboardActions: LinearLayout
    private lateinit var txtAacBootstrapStatus: TextView
    private lateinit var btnRepairAacBootstrap: Button
    private lateinit var btnCoreV2HomeRepair: Button
    private lateinit var txtAacGridSizeStatus: TextView
    private lateinit var btnAacGrid3x3: Button
    private lateinit var btnAacGrid4x4: Button
    private lateinit var btnAacGrid5x5: Button
    private lateinit var btnAacGrid6x6: Button
    private lateinit var txtShowSubiconsOnMainPagesStatus: TextView
    private lateinit var btnToggleShowSubiconsOnMainPages: Button
    private lateinit var txtFixedTopRowStatus: TextView
    private lateinit var editFixedTopRowItemId: EditText
    private lateinit var editFixedTopRowPosition: EditText
    private lateinit var btnChooseFixedTopRowItem: Button
    private lateinit var btnSaveFixedTopRowPosition: Button
    private lateinit var btnClearFixedTopRowPosition: Button
    private lateinit var fixedTopRowVisualActions: LinearLayout
    private lateinit var previewFixedTopRowActions: LinearLayout
    private lateinit var previewGridActions: LinearLayout
    private lateinit var txtFixedTopRowAvailableItems: TextView
    private lateinit var iconSourceFilterButtons: Map<TherapistIconSourceFilter, Button>
    private lateinit var txtSourceActivationStatus: TextView
    private lateinit var btnActivateSocaLibrary: Button
    private lateinit var btnDeactivateSocaLibrary: Button
    private lateinit var btnActivateCustomLibrary: Button
    private lateinit var btnDeactivateCustomLibrary: Button
    private lateinit var btnActivateArasaacLibrary: Button
    private lateinit var btnDeactivateArasaacLibrary: Button
    private lateinit var editAacLibrarySearch: EditText
    private lateinit var translationFilterButtons: Map<TherapistTranslationFilter, Button>
    private lateinit var pageUsageFilterButtons: Map<TherapistPageUsageFilter, Button>
    private lateinit var txtBulkAacSelectionStatus: TextView
    private lateinit var editBulkAacCategory: EditText
    private lateinit var editBulkAacSource: EditText
    private lateinit var editBulkAacLanguages: EditText
    private lateinit var editBulkPlacementPageId: EditText
    private lateinit var editBulkPlacementStartPosition: EditText
    private lateinit var btnBulkSelectVisible: Button
    private lateinit var btnBulkClearSelection: Button
    private lateinit var btnBulkAssignCategory: Button
    private lateinit var btnBulkAssignSource: Button
    private lateinit var btnBulkActivate: Button
    private lateinit var btnBulkDeactivate: Button
    private lateinit var btnBulkAssignLanguages: Button
    private lateinit var btnBulkPlaceSequentially: Button
    private lateinit var aacItemListActions: LinearLayout
    private lateinit var editAacItemId: EditText
    private lateinit var editAacLabelSl: EditText
    private lateinit var editAacLabelUk: EditText
    private lateinit var editAacLabelEn: EditText
    private lateinit var additionalLabelHost: LinearLayout
    private val additionalLabelFields = linkedMapOf<String, EditText>()
    private var editorSpeechDraft = org.json.JSONObject()
    private var editorSpeechLanguage = "sl"
    private var loadingEditorText = false
    private var editorOriginalQuestionText = ""
    private var loadedEditorItem: String? = null
    private lateinit var editAacBaseLanguage: EditText
    private lateinit var editAacActiveLanguages: EditText
    private lateinit var txtAacLanguageManagerStatus: TextView
    private lateinit var editAacLanguageCode: EditText
    private lateinit var btnAddAacActiveLanguage: Button
    private lateinit var btnSetAacBaseLanguage: Button
    private lateinit var editAacSpeechText: EditText
    private lateinit var editAacQuestionByLanguage: EditText
    private lateinit var editAacIconSource: EditText
    private lateinit var editAacImagePath: EditText
    private lateinit var btnChooseAacImage: Button
    private lateinit var imgAacImagePreview: ImageView
    private lateinit var aacItemUsageInspectorActions: LinearLayout
    private lateinit var editAacCategoryId: EditText
    private lateinit var checkAacAddsToSentence: CheckBox
    private lateinit var checkAacSpeaksImmediately: CheckBox
    private lateinit var checkAacOpensSubicons: CheckBox
    private lateinit var checkLearningImageText: CheckBox
    private lateinit var checkLearningImageOnly: CheckBox
    private lateinit var checkLearningTextOnly: CheckBox
    private lateinit var btnSaveAacItem: Button
    private lateinit var editPlacementItemId: EditText
    private lateinit var editPlacementPageId: EditText
    private lateinit var editPlacementPosition5x5: EditText
    private lateinit var btnAddPlacement: Button
    private lateinit var btnRemovePlacement: Button
    private lateinit var txtPlacementStatus: TextView
    private lateinit var txtPatientPagesStatus: TextView
    private lateinit var patientPageActions: LinearLayout
    private lateinit var editPatientPageId: EditText
    private lateinit var editPatientPageTitle: EditText
    private lateinit var btnSavePatientPage: Button
    private lateinit var btnSetDefaultPatientPage: Button
    private lateinit var pageWorkspaceActions: LinearLayout
    private lateinit var placementGridActions: LinearLayout
    private lateinit var communicatorStructureActions: LinearLayout
    private lateinit var editSubiconParentId: EditText
    private lateinit var editSubiconChildId: EditText
    private lateinit var btnChooseSubiconParent: Button
    private lateinit var btnChooseSubiconChild: Button
    private lateinit var btnAddSubicon: Button
    private lateinit var btnRemoveSubicon: Button
    private lateinit var txtSubiconStatus: TextView
    private lateinit var txtActiveProfileStatus: TextView
    private lateinit var txtIconFolderStatus: TextView
    private lateinit var txtLocalProfilesStatus: TextView
    private lateinit var localProfileActions: LinearLayout

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastExportedZipPath: String? = null
    private var therapistIconSourceFilter = TherapistIconSourceFilter.ALL
    private var therapistTranslationFilter = TherapistTranslationFilter.ALL
    private var therapistPageUsageFilter = TherapistPageUsageFilter.ALL
    private var currentFilteredAacItems: List<AacListItem> = emptyList()
    private val bulkSelectedAacItemIds = linkedSetOf<String>()
    private var previewPageStack: MutableList<String> = mutableListOf()
    private val pickZipForPreflight = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            txtStatus.text = t("screen.zip.da0e4ee002e2")
        } else {
            startImportPreflight(uri)
        }
    }
    private val pickIconZip = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            txtStatus.text = t("screen.zip.88d941646c8d")
        } else {
            startIconZipImport(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_aac_pack_settings)
        SettingsGuide.install(this, SettingsGuideTopics.pack)

        btnExport = findViewById(R.id.btnExportAacPack)
        btnShare = findViewById(R.id.btnShareAacPack)
        btnCreateTestZip = findViewById(R.id.btnCreateTestAacZip)
        btnImportPreflight = findViewById(R.id.btnImportAacPackPreflight)
        btnImportIconZip = findViewById(R.id.btnImportAacIconZip)
        txtStatus = findViewById(R.id.txtExportStatus)
        txtLastImportStatus = findViewById(R.id.txtLastImportStatus)
        txtAacHealthSummary = findViewById(R.id.txtAacHealthSummary)
        communicatorDashboardActions = findViewById(R.id.communicatorDashboardActions)
        txtAacBootstrapStatus = findViewById(R.id.txtAacBootstrapStatus)
        btnRepairAacBootstrap = findViewById(R.id.btnRepairAacBootstrap)
        btnCoreV2HomeRepair = findViewById(R.id.btnCoreV2HomeRepair)
        txtAacGridSizeStatus = findViewById(R.id.txtAacGridSizeStatus)
        btnAacGrid3x3 = findViewById(R.id.btnAacGrid3x3)
        btnAacGrid4x4 = findViewById(R.id.btnAacGrid4x4)
        btnAacGrid5x5 = findViewById(R.id.btnAacGrid5x5)
        btnAacGrid6x6 = findViewById(R.id.btnAacGrid6x6)
        txtShowSubiconsOnMainPagesStatus = findViewById(R.id.txtShowSubiconsOnMainPagesStatus)
        btnToggleShowSubiconsOnMainPages = findViewById(R.id.btnToggleShowSubiconsOnMainPages)
        txtFixedTopRowStatus = findViewById(R.id.txtFixedTopRowStatus)
        editFixedTopRowItemId = findViewById(R.id.editFixedTopRowItemId)
        editFixedTopRowPosition = findViewById(R.id.editFixedTopRowPosition)
        btnChooseFixedTopRowItem = findViewById(R.id.btnChooseFixedTopRowItem)
        btnSaveFixedTopRowPosition = findViewById(R.id.btnSaveFixedTopRowPosition)
        btnClearFixedTopRowPosition = findViewById(R.id.btnClearFixedTopRowPosition)
        listOf(editFixedTopRowItemId, editFixedTopRowPosition, btnChooseFixedTopRowItem,
            btnSaveFixedTopRowPosition, btnClearFixedTopRowPosition).forEach { it.isEnabled = false }
        fixedTopRowVisualActions = findViewById(R.id.fixedTopRowVisualActions)
        previewFixedTopRowActions = findViewById(R.id.previewFixedTopRowActions)
        previewGridActions = findViewById(R.id.previewGridActions)
        txtFixedTopRowAvailableItems = findViewById(R.id.txtFixedTopRowAvailableItems)
        iconSourceFilterButtons = mapOf(
            TherapistIconSourceFilter.ALL to findViewById(R.id.btnIconSourceAll),
            TherapistIconSourceFilter.SOCA to findViewById(R.id.btnIconSourceSoca),
            TherapistIconSourceFilter.CUSTOM to findViewById(R.id.btnIconSourceCustom),
            TherapistIconSourceFilter.ARASAAC to findViewById(R.id.btnIconSourceArasaac),
            TherapistIconSourceFilter.SYSTEM to findViewById(R.id.btnIconSourceSystem)
        )
        txtSourceActivationStatus = findViewById(R.id.txtSourceActivationStatus)
        btnActivateSocaLibrary = findViewById(R.id.btnActivateSocaLibrary)
        btnDeactivateSocaLibrary = findViewById(R.id.btnDeactivateSocaLibrary)
        btnActivateCustomLibrary = findViewById(R.id.btnActivateCustomLibrary)
        btnDeactivateCustomLibrary = findViewById(R.id.btnDeactivateCustomLibrary)
        btnActivateArasaacLibrary = findViewById(R.id.btnActivateArasaacLibrary)
        btnDeactivateArasaacLibrary = findViewById(R.id.btnDeactivateArasaacLibrary)
        editAacLibrarySearch = findViewById(R.id.editAacLibrarySearch)
        translationFilterButtons = mapOf(
            TherapistTranslationFilter.ALL to findViewById(R.id.btnTranslationAll),
            TherapistTranslationFilter.TRANSLATED to findViewById(R.id.btnTranslationTranslated),
            TherapistTranslationFilter.MISSING to findViewById(R.id.btnTranslationMissing),
            TherapistTranslationFilter.PENDING to findViewById(R.id.btnTranslationPending)
        )
        pageUsageFilterButtons = mapOf(
            TherapistPageUsageFilter.ALL to findViewById(R.id.btnPageUsageAll),
            TherapistPageUsageFilter.NOT_USED to findViewById(R.id.btnPageUsageNotUsed),
            TherapistPageUsageFilter.USED_ON_PAGE to findViewById(R.id.btnPageUsageUsed)
        )
        txtBulkAacSelectionStatus = findViewById(R.id.txtBulkAacSelectionStatus)
        editBulkAacCategory = findViewById(R.id.editBulkAacCategory)
        editBulkAacSource = findViewById(R.id.editBulkAacSource)
        editBulkAacLanguages = findViewById(R.id.editBulkAacLanguages)
        editBulkPlacementPageId = findViewById(R.id.editBulkPlacementPageId)
        editBulkPlacementStartPosition = findViewById(R.id.editBulkPlacementStartPosition)
        btnBulkSelectVisible = findViewById(R.id.btnBulkSelectVisible)
        btnBulkClearSelection = findViewById(R.id.btnBulkClearSelection)
        btnBulkAssignCategory = findViewById(R.id.btnBulkAssignCategory)
        btnBulkAssignSource = findViewById(R.id.btnBulkAssignSource)
        btnBulkActivate = findViewById(R.id.btnBulkActivate)
        btnBulkDeactivate = findViewById(R.id.btnBulkDeactivate)
        btnBulkAssignLanguages = findViewById(R.id.btnBulkAssignLanguages)
        btnBulkPlaceSequentially = findViewById(R.id.btnBulkPlaceSequentially)
        aacItemListActions = findViewById(R.id.aacItemListActions)
        editAacItemId = findViewById(R.id.editAacItemId)
        editAacLabelSl = findViewById(R.id.editAacLabelSl)
        editAacLabelUk = findViewById(R.id.editAacLabelUk)
        editAacLabelEn = findViewById(R.id.editAacLabelEn)
        editAacBaseLanguage = findViewById(R.id.editAacBaseLanguage)
        editAacActiveLanguages = findViewById(R.id.editAacActiveLanguages)
        txtAacLanguageManagerStatus = findViewById(R.id.txtAacLanguageManagerStatus)
        editAacLanguageCode = findViewById(R.id.editAacLanguageCode)
        btnAddAacActiveLanguage = findViewById(R.id.btnAddAacActiveLanguage)
        btnSetAacBaseLanguage = findViewById(R.id.btnSetAacBaseLanguage)
        editAacSpeechText = findViewById(R.id.editAacSpeechText)
        configureEditorLanguageFields()
        editAacQuestionByLanguage = findViewById(R.id.editAacQuestionByLanguage)
        editAacIconSource = findViewById(R.id.editAacIconSource)
        editAacImagePath = findViewById(R.id.editAacImagePath)
        btnChooseAacImage = findViewById(R.id.btnChooseAacImage)
        imgAacImagePreview = findViewById(R.id.imgAacImagePreview)
        aacItemUsageInspectorActions = findViewById(R.id.aacItemUsageInspectorActions)
        editAacCategoryId = findViewById(R.id.editAacCategoryId)
        checkAacAddsToSentence = findViewById(R.id.checkAacAddsToSentence)
        checkAacSpeaksImmediately = findViewById(R.id.checkAacSpeaksImmediately)
        checkAacOpensSubicons = findViewById(R.id.checkAacOpensSubicons)
        checkLearningImageText = findViewById(R.id.checkLearningImageText)
        checkLearningImageOnly = findViewById(R.id.checkLearningImageOnly)
        checkLearningTextOnly = findViewById(R.id.checkLearningTextOnly)
        btnSaveAacItem = findViewById(R.id.btnSaveAacItem)
        editPlacementItemId = findViewById(R.id.editPlacementItemId)
        editPlacementPageId = findViewById(R.id.editPlacementPageId)
        editPlacementPosition5x5 = findViewById(R.id.editPlacementPosition5x5)
        btnAddPlacement = findViewById(R.id.btnAddPlacement)
        btnRemovePlacement = findViewById(R.id.btnRemovePlacement)
        txtPlacementStatus = findViewById(R.id.txtPlacementStatus)
        txtPatientPagesStatus = findViewById(R.id.txtPatientPagesStatus)
        patientPageActions = findViewById(R.id.patientPageActions)
        editPatientPageId = findViewById(R.id.editPatientPageId)
        editPatientPageTitle = findViewById(R.id.editPatientPageTitle)
        btnSavePatientPage = findViewById(R.id.btnSavePatientPage)
        btnSetDefaultPatientPage = findViewById(R.id.btnSetDefaultPatientPage)
        pageWorkspaceActions = findViewById(R.id.pageWorkspaceActions)
        placementGridActions = findViewById(R.id.placementGridActions)
        communicatorStructureActions = findViewById(R.id.communicatorStructureActions)
        editSubiconParentId = findViewById(R.id.editSubiconParentId)
        editSubiconChildId = findViewById(R.id.editSubiconChildId)
        btnChooseSubiconParent = findViewById(R.id.btnChooseSubiconParent)
        btnChooseSubiconChild = findViewById(R.id.btnChooseSubiconChild)
        btnAddSubicon = findViewById(R.id.btnAddSubicon)
        btnRemoveSubicon = findViewById(R.id.btnRemoveSubicon)
        txtSubiconStatus = findViewById(R.id.txtSubiconStatus)
        txtActiveProfileStatus = findViewById(R.id.txtActiveProfileStatus)
        txtIconFolderStatus = findViewById(R.id.txtIconFolderStatus)
        txtLocalProfilesStatus = findViewById(R.id.txtLocalProfilesStatus)
        localProfileActions = findViewById(R.id.localProfileActions)

        configureSettingsModuleNavigation()

        findViewById<Button>(R.id.btnBackAacPackSettings).setOnClickListener {
            finish()
        }

        btnExport.setOnClickListener {
            startExport()
        }

        btnShare.setOnClickListener {
            shareLastExportedZip()
        }

        btnCreateTestZip.setOnClickListener {
            startCreateTestZip()
        }

        btnImportPreflight.setOnClickListener {
            pickZipForPreflight.launch(
                arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
            )
        }

        btnImportIconZip.setOnClickListener {
            pickIconZip.launch(
                arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
            )
        }

        btnSaveFixedTopRowPosition.setOnClickListener {
            saveFixedTopRowPosition()
        }

        btnChooseFixedTopRowItem.setOnClickListener {
            showFixedTopRowItemChooser()
        }

        btnClearFixedTopRowPosition.setOnClickListener {
            clearFixedTopRowPosition()
        }

        iconSourceFilterButtons.forEach { (filter, button) ->
            button.setOnClickListener {
                therapistIconSourceFilter = filter
                updateLibraryFilterButtons()
                refreshLocalAacOverview()
            }
        }
        translationFilterButtons.forEach { (filter, button) ->
            button.setOnClickListener {
                therapistTranslationFilter = filter
                updateLibraryFilterButtons()
                refreshLocalAacOverview()
            }
        }
        pageUsageFilterButtons.forEach { (filter, button) ->
            button.setOnClickListener {
                therapistPageUsageFilter = filter
                updateLibraryFilterButtons()
                refreshLocalAacOverview()
            }
        }
        btnBulkSelectVisible.setOnClickListener {
            bulkSelectedAacItemIds += currentFilteredAacItems.take(MAX_EDITOR_LIST_ITEMS).map { item -> item.itemId }
            refreshBulkAacSelectionStatus()
            renderAacItemEditorList(currentFilteredAacItems)
        }
        btnBulkClearSelection.setOnClickListener {
            bulkSelectedAacItemIds.clear()
            refreshBulkAacSelectionStatus()
            renderAacItemEditorList(currentFilteredAacItems)
        }
        btnBulkAssignCategory.setOnClickListener {
            showBulkAacDryRun(
                title = "Kategorija",
                changeLines = listOf("categoryId -> ${editBulkAacCategory.text.toString().trim().ifBlank { "(pocisti)" }}")
            ) {
                bulkUpdateSelectedItems { item ->
                    putOptionalString(item, "categoryId", editBulkAacCategory.text.toString())
                }
            }
        }
        btnBulkAssignSource.setOnClickListener {
            showBulkAacDryRun(
                title = t("screen.zip.5aebb099e4dc"),
                changeLines = listOf("iconSource -> ${editBulkAacSource.text.toString().trim().uppercase(Locale.ROOT)}")
            ) {
                bulkAssignIconSource()
            }
        }
        btnBulkActivate.setOnClickListener {
            showBulkAacDryRun(
                title = "Aktivacija",
                changeLines = listOf("active -> true")
            ) {
                bulkUpdateSelectedItems { item -> item.put("active", true) }
            }
        }
        btnBulkDeactivate.setOnClickListener {
            showBulkAacDryRun(
                title = "Deaktivacija",
                changeLines = listOf("active -> false", t("screen.zip.e9561233f0cd"))
            ) {
                bulkUpdateSelectedItems { item -> item.put("active", false) }
            }
        }
        btnBulkAssignLanguages.setOnClickListener {
            showBulkAacDryRun(
                title = "Jeziki",
                changeLines = listOf("activeLanguages -> ${editBulkAacLanguages.text.toString().trim()}", t("screen.zip.be8cdb4605e8"))
            ) {
                bulkAssignActiveLanguages()
            }
        }
        btnBulkPlaceSequentially.setOnClickListener {
            showBulkPlacementDryRun()
        }
        btnRepairAacBootstrap.setOnClickListener {
            repairPatientAacBootstrap()
        }
        btnCoreV2HomeRepair.setOnClickListener {
            confirmCoreV2HomeRepair()
        }
        btnAacGrid3x3.setOnClickListener { saveAacGridSize(3) }
        btnAacGrid4x4.setOnClickListener { saveAacGridSize(4) }
        btnAacGrid5x5.setOnClickListener { saveAacGridSize(5) }
        btnAacGrid6x6.setOnClickListener { saveAacGridSize(6) }
        btnToggleShowSubiconsOnMainPages.setOnClickListener { toggleShowSubiconsOnMainPages() }
        editAacLibrarySearch.setOnEditorActionListener { _, _, _ ->
            refreshLocalAacOverview()
            false
        }

        btnSaveAacItem.setOnClickListener {
            saveTherapistAacItem()
        }
        btnChooseAacImage.setOnClickListener {
            showAacImageChooser()
        }
        btnAddAacActiveLanguage.setOnClickListener {
            addAacActiveLanguage()
        }
        btnSetAacBaseLanguage.setOnClickListener {
            setAacBaseLanguage()
        }
        btnActivateSocaLibrary.setOnClickListener {
            setLibrarySourceActive(LibraryIconSource.SOCA, active = true)
        }
        btnDeactivateSocaLibrary.setOnClickListener {
            setLibrarySourceActive(LibraryIconSource.SOCA, active = false)
        }
        btnActivateCustomLibrary.setOnClickListener {
            setLibrarySourceActive(LibraryIconSource.CUSTOM, active = true)
        }
        btnDeactivateCustomLibrary.setOnClickListener {
            setLibrarySourceActive(LibraryIconSource.CUSTOM, active = false)
        }
        btnActivateArasaacLibrary.setOnClickListener {
            setLibrarySourceActive(LibraryIconSource.ARASAAC, active = true)
        }
        btnDeactivateArasaacLibrary.setOnClickListener {
            setLibrarySourceActive(LibraryIconSource.ARASAAC, active = false)
        }
        btnAddPlacement.setOnClickListener {
            updatePlacement(add = true)
        }
        btnRemovePlacement.setOnClickListener {
            updatePlacement(add = false)
        }
        btnSavePatientPage.setOnClickListener {
            savePatientPage()
        }
        btnSetDefaultPatientPage.setOnClickListener {
            setDefaultPatientPage()
        }
        btnChooseSubiconParent.setOnClickListener {
            showSubiconItemChooser(targetParent = true)
        }
        btnChooseSubiconChild.setOnClickListener {
            showSubiconItemChooser(targetParent = false)
        }
        btnAddSubicon.setOnClickListener {
            updateSubicon(add = true)
        }
        btnRemoveSubicon.setOnClickListener {
            updateSubicon(add = false)
        }

        AacStoragePaths.ensureAacContentDirs(this)
        AacContentBootstrap.ensurePatientStartupContent(this, AacLocalJsonLoader.loadItems(this, emptyList()))
        setShareEnabled(false)
        txtStatus.text = t("screen.zip.54b1f526aae3")
        updateLibraryFilterButtons()
        refreshAacLanguageManagerStatus()
        refreshLastImportDiagnostic()
        refreshLocalAacOverview()
    }

    private fun configureSettingsModuleNavigation() {
        fun bind(buttonId: Int, targetId: Int) {
            findViewById<Button>(buttonId).setOnClickListener {
                scrollToSettingsSection(targetId)
            }
        }
        bind(R.id.btnModuleCommunicator, R.id.communicatorDashboardActions)
        bind(R.id.btnModuleVideoCalls, R.id.sectionFutureModules)
        bind(R.id.btnModuleMessages, R.id.sectionFutureModules)
        bind(R.id.btnModuleGallery, R.id.sectionFutureModules)
        bind(R.id.btnModuleMirror, R.id.sectionFutureModules)
        bind(R.id.btnModuleSpeechApi, R.id.sectionAacLanguages)
        bind(R.id.btnModuleSystemUpdates, R.id.sectionAacImportExport)
    }

    private fun startExport() {
        btnExport.isEnabled = false
        btnExport.text = t("screen.zip.df6e01481f63")
        btnExport.backgroundTintList = ColorStateList.valueOf(BUSY_BUTTON_COLOR)
        setShareEnabled(false)
        txtStatus.text = t("screen.zip.f635b2b4d1ef")

        // Izvoz tece na ozadju; ZIP + slike lahko zmrznejo UI nit.
        Thread {
            val result = AacPackExporter.export(this)
            mainHandler.post {
                handleExportResult(result)
            }
        }.start()
    }

    private fun handleExportResult(result: AacPackExporter.Result) {
        btnExport.isEnabled = true
        btnExport.text = t("screen.zip.1535fdc5391d")
        btnExport.backgroundTintList = ColorStateList.valueOf(EXPORT_BUTTON_COLOR)

        when (result) {
            is AacPackExporter.Result.Success -> {
                lastExportedZipPath = result.zipFile.absolutePath
                setShareEnabled(true)
                txtStatus.text = buildString {
                    append(t("screen.zip.5fe370eeaeb3"))
                    append(t("screen.zip.374323122b2f", "p0" to (result.fileCount)))
                    append(t("screen.zip.f470e6a65295", "p0" to (formatSize(result.zipSizeBytes))))
                    append(t("screen.zip.d1cbb2cedcd1", "p0" to (result.zipFile.absolutePath)))
                }
            }
            is AacPackExporter.Result.NoLocalPackage -> {
                lastExportedZipPath = null
                setShareEnabled(false)
                txtStatus.text = t("screen.zip.3fe0f9d1e873") +
                    t("screen.zip.9b58f5cafee3")
            }
            is AacPackExporter.Result.Failure -> {
                lastExportedZipPath = null
                setShareEnabled(false)
                txtStatus.text = t("screen.zip.a4232a3da2cd", "p0" to (result.reason.render(this@AacPackSettingsActivity)))
            }
        }
    }

    private fun shareLastExportedZip() {
        val path = lastExportedZipPath
        if (path == null) {
            txtStatus.text = t("screen.zip.ff2e82684032")
            return
        }
        val zipFile = File(path)
        if (!zipFile.exists() || zipFile.length() <= 0L) {
            txtStatus.text = t("screen.zip.abf8b8d183e7")
            setShareEnabled(false)
            return
        }

        try {
            val zipUri: Uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                zipFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, zipUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, t("screen.zip.b1a926aee9fa")))
        } catch (error: ActivityNotFoundException) {
            Log.e("NovaRehabAacExport", "Share target not found", error)
            txtStatus.text = t("screen.zip.70fcca6ebec9")
        } catch (error: Exception) {
            Log.e("NovaRehabAacExport", "Share failed", error)
            txtStatus.text = t("screen.zip.b7532d7cc7f8")
        }
    }

    private fun startCreateTestZip() {
        btnCreateTestZip.isEnabled = false
        btnCreateTestZip.backgroundTintList = ColorStateList.valueOf(BUSY_BUTTON_COLOR)
        txtStatus.text = t("screen.zip.33ab8f7fba6d")

        Thread {
            val result = createTestZip()
            mainHandler.post {
                handleCreateTestZipResult(result)
            }
        }.start()
    }

    private fun handleCreateTestZipResult(result: TestZipResult) {
        btnCreateTestZip.isEnabled = true
        btnCreateTestZip.backgroundTintList = ColorStateList.valueOf(SHARE_READY_COLOR)

        when (result) {
            is TestZipResult.Success -> {
                lastExportedZipPath = result.zipFile.absolutePath
                setShareEnabled(true)
                txtStatus.text = buildString {
                    append(t("screen.zip.b965b8e88653"))
                    append(t("screen.zip.374323122b2f", "p0" to (result.fileCount)))
                    append(t("screen.zip.f470e6a65295", "p0" to (formatSize(result.zipFile.length()))))
                    append(t("screen.zip.6cbeea90979a", "p0" to (result.zipFile.absolutePath)))
                    append(t("screen.zip.e3ac26a997f1"))
                }
            }
            is TestZipResult.Failure -> {
                txtStatus.text = t("screen.zip.61254a27e85a", "p0" to (result.reason))
            }
        }
    }

    private fun createTestZip(): TestZipResult {
        return try {
            val exportsDir = AacPackExporter.getExportsDir(this)
            if (!exportsDir.exists() && !exportsDir.mkdirs()) {
                return TestZipResult.Failure(com.rehab2.settings.L10n.message("screen.zip.52728851d451"))
            }

            val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date())
            val zipFile = File(exportsDir, "NovaRehab_AAC_TEST_$timestamp.zip")
            val exportedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply { timeZone=java.util.TimeZone.getTimeZone("UTC") }.format(Date())

            val entries = linkedMapOf(
                "aac_export_manifest.json" to buildTestManifest(exportedAt),
                "data/aac_items.json" to buildTestItemsJson(),
                "data/profiles/test_profile.json" to buildTestProfileJson()
            )

            ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
                entries.forEach { (entryName, content) ->
                    zip.putNextEntry(ZipEntry(entryName))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }

            if (!zipFile.exists() || zipFile.length() <= 0L) {
                TestZipResult.Failure(com.rehab2.settings.L10n.message("screen.zip.a62f3986e410"))
            } else {
                TestZipResult.Success(zipFile = zipFile, fileCount = entries.size)
            }
        } catch (error: Exception) {
            TestZipResult.Failure(com.rehab2.settings.L10n.message("screen.zip.53bea37f705e"))
        }
    }

    private fun buildTestManifest(exportedAt: String): String {
        return org.json.JSONObject().apply {
            put("packageName", t("screen.zip.d24d5dddce0f"))
            put("packageVersion", "1")
            put("exportTimestamp", exportedAt)
            put("author", t("screen.zip.4b4217df2a84"))
            put("therapist", t("screen.zip.8113ad50e316"))
            put("description", t("screen.zip.085433d6a2e6"))
        }.toString(2)
    }

    private fun buildTestItemsJson(): String {
        fun labels() = org.json.JSONObject().apply { com.rehab2.settings.L10n.supported().forEach { language -> put(language,com.rehab2.settings.L10n.text("screen.zip.testGreeting",language)) } }
        return org.json.JSONObject().put("items", org.json.JSONArray().put(
            org.json.JSONObject().put("id", "test_hello").put("labelSl",com.rehab2.settings.L10n.text("screen.zip.testGreeting","sl"))
                .put("labelByLanguage",labels()).put("speechTextByLanguage",labels()).put("profileId","test_profile")
                .put("baseLanguage",com.rehab2.settings.L10n.ui(this))
        )).toString(2)
    }

    private fun buildTestProfileJson(): String = org.json.JSONObject().put("id", "test_profile")
        .put("name", t("screen.zip.testProfile")).put("description", t("screen.zip.testDescription")).toString(2)

    private fun startImportPreflight(uri: Uri) {
        btnImportPreflight.isEnabled = false
        btnImportPreflight.backgroundTintList = ColorStateList.valueOf(BUSY_BUTTON_COLOR)
        txtStatus.text = t("screen.zip.44d448c3079f")

        Thread {
            val result = AacPackImportPreflight.inspect(contentResolver, uri)
            mainHandler.post {
                handleImportPreflightResult(uri, result)
            }
        }.start()
    }

    private fun handleImportPreflightResult(uri: Uri, result: AacPackImportPreflight.Result) {
        btnImportPreflight.isEnabled = true
        btnImportPreflight.backgroundTintList = ColorStateList.valueOf(SHARE_READY_COLOR)

        when (result) {
            is AacPackImportPreflight.Result.Success -> {
                txtStatus.text = buildPreflightSuccessText(result)
                showImportConfirmDialog(uri, result)
            }
            is AacPackImportPreflight.Result.Rejected ->
                txtStatus.text = t("screen.zip.cd0567ee2896", "p0" to (result.reason.render(this@AacPackSettingsActivity)))
            is AacPackImportPreflight.Result.Failure ->
                txtStatus.text = t("screen.zip.5b574a45db2c", "p0" to (result.reason.render(this@AacPackSettingsActivity)))
        }
    }

    private fun buildPreflightSuccessText(result: AacPackImportPreflight.Result.Success): String {
        val conflictPreview = buildConflictPreview(result)
        return buildString {
            append(t("screen.zip.cbfd238ed284"))
            append(t("screen.zip.3b726550367f"))
            append(t("screen.zip.98da02a4217f"))
            append(t("screen.zip.933bdadb7719"))
            append(t("screen.zip.295edbf8abcd", "p0" to (if (result.hasItems) 1 else 0)))
            append(t("screen.zip.dcb35dd0bd67", "p0" to (result.profileCount)))
            append(formatProfilePreview(result.profileNames))
            append(t("screen.zip.0ac6791db154", "p0" to (result.customIconCount)))
            append(t("screen.zip.4d3957754bfe", "p0" to (result.socaIconCount)))
            append(t("screen.zip.a5b78c8b3231", "p0" to (result.arasaacIconCount)))
            append(t("screen.zip.23c63eb5659e", "p0" to (if (result.hasManifest) 1 else 0)))
            append(formatManifestMetadata(result))
            append("\n")
            append(formatIntegrityWarnings(result.integrityWarnings))
            append("\n")
            append(formatConflictPreview(conflictPreview))
            append("\n")
            append(t("screen.zip.b6b8ebc7914c"))
            append(t("screen.zip.2ef8db3810bf"))
        }
    }

    private fun showImportConfirmDialog(
        uri: Uri,
        result: AacPackImportPreflight.Result.Success
    ) {
        val conflictPreview = buildConflictPreview(result)
        AlertDialog.Builder(this)
            .setTitle(t("screen.zip.1035b533e2eb"))
            .setMessage(
                buildString {
                    append(t("screen.zip.67ff49ab9236"))
                    append(t("screen.zip.b6b8ebc7914c"))
                    append(t("screen.zip.491d79ef4cae"))
                    append(t("screen.zip.295edbf8abcd", "p0" to (if (result.hasItems) 1 else 0)))
                    append(t("screen.zip.dcb35dd0bd67", "p0" to (result.profileCount)))
                    append(formatProfilePreview(result.profileNames))
                    append(t("screen.zip.0ac6791db154", "p0" to (result.customIconCount)))
                    append(t("screen.zip.4d3957754bfe", "p0" to (result.socaIconCount)))
                    append(t("screen.zip.a5b78c8b3231", "p0" to (result.arasaacIconCount)))
                    append(t("screen.zip.23c63eb5659e", "p0" to (if (result.hasManifest) 1 else 0)))
                    append(formatManifestMetadata(result))
                    append("\n")
                    append(formatIntegrityWarnings(result.integrityWarnings))
                    append("\n")
                    append(formatConflictPreview(conflictPreview))
                }
            )
            .setNegativeButton(t("ui.cancel"), null)
            .setPositiveButton(t("ui.import")) { _, _ ->
                startConfirmedImport(uri)
            }
            .show()
    }

    private fun startConfirmedImport(uri: Uri) {
        btnImportPreflight.isEnabled = false
        btnImportPreflight.backgroundTintList = ColorStateList.valueOf(BUSY_BUTTON_COLOR)
        txtStatus.text = t("screen.zip.55e14eac939e")

        Thread {
            val result = AacPackImporter.importNoOverwrite(this, uri)
            mainHandler.post {
                handleImportResult(result)
            }
        }.start()
    }

    private fun handleImportResult(result: AacPackImporter.Result) {
        btnImportPreflight.isEnabled = true
        btnImportPreflight.backgroundTintList = ColorStateList.valueOf(SHARE_READY_COLOR)

        val statusText = buildImportStatusText(result)
        txtStatus.text = statusText
        saveImportReport(buildImportReport(result))
        refreshLastImportDiagnostic()
        refreshLocalAacOverview()
    }

    private fun startIconZipImport(uri: Uri) {
        btnImportIconZip.isEnabled = false
        btnImportIconZip.backgroundTintList = ColorStateList.valueOf(BUSY_BUTTON_COLOR)
        txtStatus.text = t("screen.zip.739b5154d13e")

        Thread {
            val result = AacIconZipImporter.importNoOverwrite(this, uri)
            mainHandler.post {
                handleIconZipImportResult(result)
            }
        }.start()
    }

    private fun handleIconZipImportResult(result: AacIconZipImporter.Result) {
        btnImportIconZip.isEnabled = true
        btnImportIconZip.backgroundTintList = ColorStateList.valueOf(SHARE_READY_COLOR)

        txtStatus.text = when (result) {
            is AacIconZipImporter.Result.Success -> buildString {
                append(t("screen.zip.6a4a00d59676"))
                append(t("screen.zip.606cd7c26171", "p0" to (result.importedCount)))
                append(t("screen.zip.39b689437421", "p0" to (result.skippedExistingCount)))
                append(t("screen.zip.4d72da875c53", "p0" to (result.rejectedUnsafeCount)))
                append(t("screen.zip.d262993e527c", "p0" to (result.ignoredUnsupportedCount)))
                append(t("screen.zip.544a8bfafad9", "p0" to (result.importedSocaCount), "p1" to (result.importedCustomCount), "p2" to (result.importedArasaacCount)))
                append(t("screen.zip.75e298422cf1"))
                append(t("screen.zip.91398ccd7261"))
            }
            is AacIconZipImporter.Result.Failure ->
                t("screen.zip.6df4bfba3d18", "p0" to (result.reason.render(this@AacPackSettingsActivity)))
        }
        refreshLocalAacOverview()
    }

    private fun buildImportStatusText(result: AacPackImporter.Result): String {
        return when (result) {
            is AacPackImporter.Result.Success -> buildString {
                append(t("screen.zip.ea5f952048fa"))
                append(t("screen.zip.f52670665ea0", "p0" to (result.importedCount)))
                append(t("screen.zip.e3d044309aba", "p0" to (result.skippedExistingCount)))
                append(t("screen.zip.3108be4dc639"))
                append(formatCategoryCounts(result.importedByCategory))
                append(t("screen.zip.ea151dc2c09a"))
                append(formatCategoryCounts(result.skippedExistingByCategory))
                append("\n")
                append(t("screen.zip.a9d4f877a343"))
            }
            is AacPackImporter.Result.Rejected ->
                t("screen.zip.8f433e1b494a", "p0" to (result.reason.render(this@AacPackSettingsActivity)))
            is AacPackImporter.Result.Failure ->
                t("screen.zip.0f87b52d9a5c", "p0" to (result.reason.render(this@AacPackSettingsActivity)))
        }
    }

    private fun setShareEnabled(enabled: Boolean) {
        btnShare.isEnabled = enabled
        btnShare.backgroundTintList = ColorStateList.valueOf(
            if (enabled) SHARE_READY_COLOR else BUSY_BUTTON_COLOR
        )
    }

    private fun formatSize(bytes: Long): String {
        val language = com.rehab2.settings.L10n.ui(this)
        return when {
            bytes >= 1024L * 1024L -> com.rehab2.settings.L10n.measure(bytes / (1024.0 * 1024.0), "MiB", language)
            bytes >= 1024L -> com.rehab2.settings.L10n.measure(bytes / 1024.0, "KiB", language)
            else -> com.rehab2.settings.L10n.measure(bytes, "B", language)
        }
    }

    private fun formatCategoryCounts(counts: AacPackImporter.CategoryCounts): String {
        return buildString {
            append(t("screen.zip.295edbf8abcd", "p0" to (counts.aacItems)))
            append(t("screen.zip.dcb35dd0bd67", "p0" to (counts.profiles)))
            append(t("screen.zip.0ac6791db154", "p0" to (counts.customIcons)))
            append(t("screen.zip.4d3957754bfe", "p0" to (counts.socaIcons)))
            append(t("screen.zip.a5b78c8b3231", "p0" to (counts.arasaacIcons)))
            append(t("screen.zip.4a2dd3bacf9e", "p0" to (counts.manifest)))
        }
    }

    private fun formatProfilePreview(profileNames: List<String>): String {
        if (profileNames.isEmpty()) {
            return t("screen.zip.3c7c37f82ddf")
        }
        return buildString {
            append(t("screen.zip.badf2be9e45a"))
            profileNames.take(12).forEach { profileName ->
                append("- $profileName\n")
            }
            val remainingCount = profileNames.size - 12
            if (remainingCount > 0) {
                append(t("screen.zip.afce9bb2b5a0", "p0" to (remainingCount)))
            }
        }
    }

    private fun formatManifestMetadata(result: AacPackImportPreflight.Result.Success): String {
        if (!result.hasManifest) {
            return t("screen.zip.417a7eaea715")
        }

        val metadata = result.manifestMetadata
            ?: return t("screen.zip.2e8c049302e4")

        return buildString {
            append(t("screen.zip.157a8c4670d8"))
            if (metadata.warning != null) {
                append(t("screen.zip.09c4fc476380", "p0" to (metadata.warning.render(this@AacPackSettingsActivity))))
            }
            append(t("screen.zip.524e8197416a", "p0" to (metadata.packageName ?: t("screen.zip.48e3f5b5c135"))))
            append(t("screen.zip.c85775c31938", "p0" to (metadata.packageVersion ?: t("screen.zip.48e3f5b5c135"))))
            append(t("screen.zip.3873172086c2", "p0" to (metadata.exportTimestamp?.let { com.rehab2.settings.L10n.timestamp(it,com.rehab2.settings.L10n.ui(this@AacPackSettingsActivity)) } ?: t("screen.zip.48e3f5b5c135"))))
            if (metadata.therapistAuthor != null) {
                append(t("screen.zip.f3b9d6b7d469", "p0" to (metadata.therapistAuthor)))
            }
            if (metadata.description != null) {
                append(t("screen.zip.e9e9a4b187e1", "p0" to (metadata.description)))
            }
        }
    }

    private fun formatIntegrityWarnings(warnings: List<com.rehab2.settings.L10n.Message>): String {
        if (warnings.isEmpty()) {
            return t("screen.zip.86d528c30281")
        }
        return buildString {
            append(t("screen.zip.f701f2035a2a"))
            warnings.forEach { warning ->
                append("- ${warning.render(this@AacPackSettingsActivity)}\n")
            }
        }
    }

    private data class ConflictPreview(
        val newCounts: AacPackImporter.CategoryCounts,
        val existingCounts: AacPackImporter.CategoryCounts,
        val duplicateNames: List<String>
    )

    private fun buildConflictPreview(
        result: AacPackImportPreflight.Result.Success
    ): ConflictPreview {
        val externalFilesDir = getExternalFilesDir(null)
        var newCounts = AacPackImporter.CategoryCounts.empty()
        var existingCounts = AacPackImporter.CategoryCounts.empty()
        val duplicateNames = mutableListOf<String>()

        result.importEntryNames.forEach { entryName ->
            val relativePath = AacPackImportPreflight.relativeDestinationPath(entryName) ?: return@forEach
            val exists = externalFilesDir?.let { File(it, relativePath).exists() } ?: false
            if (exists) {
                existingCounts = incrementCategory(existingCounts, entryName)
                if (duplicateNames.size < 10) {
                    duplicateNames += entryName
                }
            } else {
                newCounts = incrementCategory(newCounts, entryName)
            }
        }

        return ConflictPreview(
            newCounts = newCounts,
            existingCounts = existingCounts,
            duplicateNames = duplicateNames
        )
    }

    private fun formatConflictPreview(preview: ConflictPreview): String {
        return buildString {
            append(t("screen.zip.d5b362c29fd5"))
            append(formatCategoryCounts(preview.newCounts))
            append(t("screen.zip.7eb5e95c1c53"))
            append(formatCategoryCounts(preview.existingCounts))
            if (preview.duplicateNames.isNotEmpty()) {
                append(t("screen.zip.1e61393d7e18"))
                preview.duplicateNames.forEach { name ->
                    append("- $name\n")
                }
            }
        }
    }

    private fun incrementCategory(
        counts: AacPackImporter.CategoryCounts,
        name: String
    ): AacPackImporter.CategoryCounts {
        return when {
            name == "data/aac_items.json" -> counts.copy(aacItems = counts.aacItems + 1)
            name.startsWith("data/profiles/") -> counts.copy(profiles = counts.profiles + 1)
            name.startsWith("icons/custom/") -> counts.copy(customIcons = counts.customIcons + 1)
            name.startsWith("icons/soca/") -> counts.copy(socaIcons = counts.socaIcons + 1)
            name.startsWith("icons/arasaac/") -> counts.copy(arasaacIcons = counts.arasaacIcons + 1)
            name == "aac_export_manifest.json" -> counts.copy(manifest = counts.manifest + 1)
            else -> counts
        }
    }

    private fun buildImportReport(result: AacPackImporter.Result): String {
        fun counts(c: AacPackImporter.CategoryCounts) = org.json.JSONArray(listOf(c.aacItems,c.profiles,c.customIcons,c.socaIcons,c.arasaacIcons,c.manifest))
        return org.json.JSONObject().put("reportVersion",1).put("at",System.currentTimeMillis()).apply {
            when(result) {
                is AacPackImporter.Result.Success -> { put("state","success");put("imported",result.importedCount);put("skipped",result.skippedExistingCount);put("importedCounts",counts(result.importedByCategory));put("skippedCounts",counts(result.skippedExistingByCategory)) }
                is AacPackImporter.Result.Rejected -> { put("state","rejected");put("reason",com.rehab2.settings.L10n.messageToJson(result.reason)) }
                is AacPackImporter.Result.Failure -> { put("state","failure");put("reason",com.rehab2.settings.L10n.messageToJson(result.reason)) }
            }
        }.toString()
    }

    private fun renderImportReport(raw: String): String {
        if(!raw.startsWith("{")) return t("screen.zip.legacyReport", "original" to raw)
        return runCatching {
            val record=org.json.JSONObject(raw);require(record.getInt("reportVersion")==1)
            val time=com.rehab2.settings.L10n.date(record.getLong("at"),com.rehab2.settings.L10n.ui(this))
            fun counts(key:String):String { val a=record.getJSONArray(key);require(a.length()==6);return formatCategoryCounts(AacPackImporter.CategoryCounts(a.getInt(0),a.getInt(1),a.getInt(2),a.getInt(3),a.getInt(4),a.getInt(5))) }
            when(record.getString("state")) {
                "success" -> t("screen.zip.4d52ecdfb782","p0" to time) + t("screen.zip.1f170b5cf7ae","p0" to record.getInt("imported"),"p1" to record.getInt("skipped")) + t("screen.zip.1bdc863bdcd3") + counts("importedCounts") + t("screen.zip.ea151dc2c09a") + counts("skippedCounts")
                "rejected", "failure" -> t(if(record.getString("state")=="rejected") "screen.zip.d494db04eda3" else "screen.zip.7d79d8b1a0d5","p0" to time) + com.rehab2.settings.L10n.messageFromJson(record.getJSONObject("reason")).render(this)
                else -> error("UNKNOWN_REPORT_STATE")
            }
        }.getOrElse { t("screen.zip.invalidReport") }
    }

    private fun saveImportReport(report: String) {
        val prefs = getSharedPreferences(IMPORT_PREFS_NAME, Context.MODE_PRIVATE)
        val reports = loadImportReports().toMutableList()
        reports.add(0, report)
        val encodedReports = reports
            .take(MAX_IMPORT_REPORTS)
            .joinToString(IMPORT_REPORT_SEPARATOR)
        prefs.edit()
            .putString(KEY_IMPORT_REPORTS, encodedReports)
            .apply()
    }

    private fun refreshLastImportDiagnostic() {
        val reports = loadImportReports()
        txtLastImportStatus.text = if (reports.isEmpty()) {
            t("screen.zip.c8b9890757d7")
        } else {
            buildString {
                append(t("screen.zip.c8ffd1e91d98"))
                reports.forEachIndexed { index, report ->
                    if (index > 0) {
                        append("\n")
                    }
                    append(renderImportReport(report))
                    append("\n")
                }
            }.trimEnd()
        }
    }

    private fun loadImportReports(): List<String> {
        val rawReports = getSharedPreferences(IMPORT_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_IMPORT_REPORTS, null)
            ?: return emptyList()
        return rawReports
            .split(IMPORT_REPORT_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(MAX_IMPORT_REPORTS)
    }

    private fun refreshLocalAacOverview() {
        val overview = buildLocalAacOverview()
        txtAacHealthSummary.text = buildAacHealthSummary(overview)
        renderCommunicatorDashboard(overview)
        txtAacBootstrapStatus.text = buildAacBootstrapStatus(overview)
        txtSourceActivationStatus.text = buildSourceActivationStatus()
        renderAacItemEditorList(overview.relationAnalysis.availableItems)
        refreshAacGridSizeStatus()
        refreshShowSubiconsOnMainPagesStatus()
        txtFixedTopRowStatus.text = buildFixedTopRowStatus(overview.relationAnalysis.fixedTopRowItems)
        renderFixedTopRowVisualEditor()
        txtFixedTopRowAvailableItems.text = buildFixedTopRowAvailableItems(overview.relationAnalysis.availableItems)
        txtPatientPagesStatus.text = buildPatientPagesStatus()
        renderPatientPageBrowser()
        txtPlacementStatus.text = buildPlacementStatus(overview.relationAnalysis.availableItems)
        renderPageWorkspace()
        renderPlacementGrid()
        renderPatientFlowPreview()
        renderCommunicatorStructureOverview(overview)
        txtSubiconStatus.text = buildSubiconStatus()
        txtActiveProfileStatus.text = buildActiveProfileStatus()
        txtIconFolderStatus.text = buildIconFolderStatus()
        txtLocalProfilesStatus.text = buildLocalAacProfilesReport(overview)
        renderLocalProfileActions(overview)
    }

    private fun buildLocalAacOverview(): LocalAacOverview {
        val profilesDir = AacStoragePaths.getProfilesDataDir(this)
        val profileFiles = profilesDir
            ?.takeIf { it.isDirectory }
            ?.listFiles { file -> file.isFile && file.extension.equals("json", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase(Locale.ROOT) }
            .orEmpty()

        val aacItemsFile = AacStoragePaths.getAacItemsFile(this)
        val hasAacItems = aacItemsFile?.isFile == true && aacItemsFile.length() > 0L
        val relationAnalysis = analyzeLocalAacRelations(aacItemsFile)
        val iconCount = countLocalIconsSafely()
        val profileSummaries = profileFiles.map { profileFile ->
            readLocalProfileSummary(profileFile)
        }
        val duplicateProfileIds = profileSummaries
            .map { profile -> profile.profileId }
            .filter { profileId -> profileId.isNotBlank() }
            .groupingBy { profileId -> profileId }
            .eachCount()
            .filterValues { count -> count > 1 }
            .keys
        val profiles = profileSummaries.map { summary ->
            val relation = relationAnalysis.profileRelations[summary.profileId]
            val linkedItemCount = relation?.itemCount ?: 0
            val extraWarnings = mutableListOf<String>()
            if (linkedItemCount == 0) {
                extraWarnings += if (summary.profileId == "real_world" || summary.profileId == "video_call") {
                    t("screen.pack.c5323ef6a9ab")
                } else {
                    t("screen.pack.32d8c4e76f99")
                }
            }
            if (summary.profileId in duplicateProfileIds) {
                extraWarnings += t("screen.pack.b8ff248c689c")
            }
            if (linkedItemCount > SUSPICIOUS_ITEMS_PER_PROFILE) {
                extraWarnings += t("screen.pack.f23e2d7ad008")
            }
            summary.copy(
                linkedItemCount = linkedItemCount,
                missingIconCount = relation?.missingIconCount ?: 0,
                warnings = summary.warnings + extraWarnings
            )
        }

        return LocalAacOverview(
            profiles = profiles,
            hasAacItems = hasAacItems,
            iconCount = iconCount,
            duplicateProfileIdCount = duplicateProfileIds.size,
            relationAnalysis = relationAnalysis,
            lastImportSummary = lastImportSummary()
        )
    }

    private fun buildAacHealthSummary(overview: LocalAacOverview): String {
        return buildString {
            append(t("screen.pack.059714342b44"))
            append(t("screen.pack.e4bd86432a0c", "p0" to (overview.profiles.size)))
            append(t("screen.pack.c04ee2f06567", "p0" to (overview.iconCount)))
            append(t("screen.pack.1a8cd01fdac0", "p0" to (overview.suspiciousProfileCount)))
            append(t("screen.pack.313a53526e39", "p0" to (overview.emptyOrInvalidProfileCount)))
            append(t("screen.pack.295edbf8abcd", "p0" to (if (overview.hasAacItems) t("screen.pack.594b06cffc84") else t("screen.pack.69907b2f67d5"))))
            append(t("screen.pack.54d789654b7f", "p0" to (overview.orphanItemCount)))
            append(t("screen.pack.269fb72cb7b3", "p0" to (overview.zeroItemProfileCount)))
            append(t("screen.pack.a7b87ab4f9c3", "p0" to (overview.relationAnalysis.missingIconReferenceCount)))
            append(t("screen.pack.3194e162047f", "p0" to (overview.relationAnalysis.duplicateItemIdCount)))
            append(t("screen.pack.1898ee3ec08d", "p0" to (overview.duplicateProfileIdCount)))
            append(t("screen.pack.2f8b4cbc9dd5", "p0" to (overview.relationAnalysis.invalidItemCount)))
            append(t("screen.pack.81f7416f52ac", "p0" to (overview.relationAnalysis.invalidIconReferenceCount)))
            append(t("screen.pack.69e890cff6a7", "p0" to (overview.lastImportSummary)))
        }
    }

    private fun buildAacBootstrapStatus(overview: LocalAacOverview): String {
        val pages = loadPatientPages()
        val defaultPageId = defaultPatientPageId()
        val visibleItemCount = defaultPageId
            .takeIf { it.isNotBlank() }
            ?.let { patientPageItemCounts()[it] ?: 0 }
            ?: 0
        val fixedRowCount = fixedTopRowCellItems().size
        val domLinkedCount = overview.relationAnalysis.profileRelations["dom"]?.itemCount ?: 0
        val domDebug = AacContentBootstrap.inspectDomProfileDebug(this)
        val domCountDebug = buildDomProfileCountDebug(domLinkedCount)
        val health = when {
            overview.relationAnalysis.availableItems.isEmpty() -> t("screen.pack.991b21c5506c")
            pages.isEmpty() -> t("screen.pack.20818b748159")
            defaultPageId.isBlank() -> t("screen.pack.73ad2c9ae7a5")
            visibleItemCount == 0 -> t("screen.pack.90e7daec650d")
            domLinkedCount == 0 -> t("screen.pack.46cdc48e96d3")
            else -> t("screen.pack.565339bc4d33")
        }
        return buildString {
            append(t("screen.pack.c014cc67dbb8"))
            append(t("screen.pack.e747bb34fd9c", "p0" to (health)))
            append(t("screen.pack.58836b1eb44e", "p0" to (overview.relationAnalysis.availableItems.size)))
            append(t("screen.pack.218bca49863a", "p0" to (pages.size)))
            append(t("screen.pack.c39cbea8ca8f", "p0" to (defaultPageId.ifBlank { t("screen.pack.96bc992e7096") })))
            append(t("screen.pack.78ded341c23b", "p0" to (visibleItemCount)))
            append(t("screen.pack.b428430a5736", "p0" to (fixedRowCount)))
            append(t("screen.pack.f848c3ddb6b3", "p0" to (domLinkedCount)))
            append(t("screen.pack.536eb5bef3ae", "p0" to (overview.iconCount)))
            append(t("screen.pack.7343e0e5b99a"))
            append(t("screen.pack.56bc3937793c", "p0" to (domDebug.profileFilePath.ifBlank { t("screen.pack.f370f6dfe3d1") })))
            append(t("screen.pack.688092503bc4", "p0" to (if (domDebug.profileFileExists) t("screen.pack.f91711645937") else t("screen.pack.23794d91c53a"))))
            append(t("screen.pack.10019257ac77", "p0" to (domDebug.profileType)))
            append(t("screen.pack.09cb0745933b", "p0" to (if (domDebug.domProfileFound) t("screen.pack.f91711645937") else t("screen.pack.23794d91c53a"))))
            append(t("screen.pack.391ea641a11c", "p0" to (domDebug.domProfileId.ifBlank { t("screen.pack.58562b112675") })))
            append(t("screen.pack.7b1662d048f2", "p0" to (domDebug.itemIdsBefore)))
            append(t("screen.pack.a9972eaafc49", "p0" to (domDebug.itemIdsAfter)))
            append(t("screen.pack.410ea89bd745"))
            append(t("screen.pack.496519f2265b", "p0" to (domCountDebug.countSource)))
            append(t("screen.pack.f69467257507", "p0" to (domCountDebug.filePath.ifBlank { t("screen.pack.f370f6dfe3d1") })))
            append(t("screen.pack.751b647ae1e6", "p0" to (domCountDebug.profileId.ifBlank { t("screen.pack.58562b112675") })))
            append(t("screen.pack.ff44e7bd0a03", "p0" to (domCountDebug.loadedItemIds.ifEmpty { t("screen.pack.68e8b636b8fe") })))
            append(t("screen.pack.038ca893c3d1", "p0" to (domCountDebug.loadedItemIdsCount)))
            append(t("screen.pack.fc45c41e3bfc", "p0" to (domCountDebug.displayedCount)))
            append(buildStarterPackDebug(defaultPageId, pages.size))
        }
    }

    private fun buildStarterPackDebug(defaultPageId: String, patientPageCount: Int): String {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText)
        val localItemIds = itemIdsInArray(itemsArray)
        val starterIds = AacStarterContentV1.items()
            .map { item -> item.id.trim() }
            .filter { itemId -> itemId.isNotBlank() }
            .distinct()
        val starterIdSet = starterIds.toSet()
        val localStarterIds = starterIds.filter { itemId -> itemId in localItemIds }
        val missingStarterIds = starterIds.filterNot { itemId -> itemId in localItemIds }
        val starterIdsOnAnyPage = starterIds.filter { itemId -> itemId in itemIdsPlacedOnAnyPage(itemsArray) }
        val starterIdsOnDefaultPage = if (defaultPageId.isNotBlank()) {
            starterIds.filter { itemId -> itemId in itemIdsPlacedOnPage(itemsArray, defaultPageId) }
        } else {
            emptyList()
        }
        val occupiedDefaultSlots = if (defaultPageId.isNotBlank()) {
            occupiedPagePositions(itemsArray, defaultPageId)
        } else {
            emptySet()
        }
        val freeDefaultSlots = (6..25).count { position -> position !in occupiedDefaultSlots }
        val patientPagesPrefsPresent = getSharedPreferences(PATIENT_PAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .contains(KEY_PATIENT_PAGES)
        val selectedProfileId = loadSelectedProfile()?.profileId.orEmpty()
        val priorityNotVisible = STARTER_DIAGNOSTIC_PRIORITY
            .filter { itemId -> itemId in starterIdSet }
            .filter { itemId -> itemId in localItemIds }
            .filterNot { itemId -> itemId in starterIdsOnDefaultPage }

        return buildString {
            append(t("screen.pack.af7c777d51de"))
            append(t("screen.pack.971608ed52b0", "p0" to (itemsFile?.absolutePath.orEmpty().ifBlank { t("screen.pack.f370f6dfe3d1") })))
            append(t("screen.pack.fe9f267ded42", "p0" to (if (itemsFile?.isFile == true) t("screen.pack.f91711645937") else t("screen.pack.23794d91c53a"))))
            append(t("screen.pack.593f9a32dd8b", "p0" to (itemsArray?.length() ?: 0)))
            append(t("screen.pack.377436dc70a4", "p0" to (starterIds.size)))
            append(t("screen.pack.709121080dde", "p0" to (localStarterIds.size)))
            append(t("screen.pack.a7a5f5ca00f1", "p0" to (missingStarterIds.size)))
            append(t("screen.pack.8cfce2280ebe", "p0" to (starterIdsOnAnyPage.size)))
            append(t("screen.pack.d9fdd94dbf95", "p0" to (starterIdsOnDefaultPage.size)))
            append(t("screen.pack.c7397cbefd37", "p0" to (defaultPageId.ifBlank { t("screen.pack.96bc992e7096") })))
            append(t("screen.pack.60ce943141e6", "p0" to (patientPageCount)))
            append(t("screen.pack.b07b7cba6541", "p0" to (PATIENT_PAGE_PREFS_NAME), "p1" to (KEY_PATIENT_PAGES)))
            append(t("screen.pack.1d5e672bca93", "p0" to (if (patientPagesPrefsPresent) t("screen.pack.f91711645937") else t("screen.pack.23794d91c53a"))))
            append(t("screen.pack.363f6492431b", "p0" to (selectedProfileId.ifBlank { t("screen.pack.75cd9997426a") })))
            append(t("screen.pack.dd4a43a2f24a", "p0" to (freeDefaultSlots)))
            append(t("screen.pack.148601322285", "p0" to (priorityNotVisible.joinToString(", ").ifBlank { t("screen.pack.d311ce7e2807") })))
        }
    }

    private fun itemIdsInArray(itemsArray: org.json.JSONArray?): Set<String> {
        if (itemsArray == null) return emptySet()
        return buildSet {
            for (index in 0 until itemsArray.length()) {
                val itemId = itemsArray.optJSONObject(index)?.optString("id")?.trim().orEmpty()
                if (itemId.isNotBlank()) add(itemId)
            }
        }
    }

    private fun itemIdsPlacedOnAnyPage(itemsArray: org.json.JSONArray?): Set<String> {
        if (itemsArray == null) return emptySet()
        return buildSet {
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                val itemId = item.optString("id").trim()
                if (itemId.isBlank()) continue
                val placements = item.optJSONArray("placements") ?: continue
                for (placementIndex in 0 until placements.length()) {
                    val placement = placements.optJSONObject(placementIndex) ?: continue
                    val pageId = placement.optString("pageId").trim()
                    val position = placement.optInt("position5x5", 0)
                    if (isSafePatientPageId(pageId) && position in 1..25) {
                        add(itemId)
                        break
                    }
                }
            }
        }
    }

    private fun itemIdsPlacedOnPage(itemsArray: org.json.JSONArray?, pageId: String): Set<String> {
        if (itemsArray == null || pageId.isBlank()) return emptySet()
        return buildSet {
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                val itemId = item.optString("id").trim()
                if (itemId.isBlank()) continue
                val placements = item.optJSONArray("placements") ?: continue
                for (placementIndex in 0 until placements.length()) {
                    val placement = placements.optJSONObject(placementIndex) ?: continue
                    val position = placement.optInt("position5x5", 0)
                    if (placement.optString("pageId").trim() == pageId && position in 1..25) {
                        add(itemId)
                        break
                    }
                }
            }
        }
    }

    private fun occupiedPagePositions(itemsArray: org.json.JSONArray?, pageId: String): Set<Int> {
        if (itemsArray == null || pageId.isBlank()) return emptySet()
        return buildSet {
            for (index in 0 until itemsArray.length()) {
                val placements = itemsArray.optJSONObject(index)?.optJSONArray("placements") ?: continue
                for (placementIndex in 0 until placements.length()) {
                    val placement = placements.optJSONObject(placementIndex) ?: continue
                    val position = placement.optInt("position5x5", 0)
                    if (placement.optString("pageId").trim() == pageId && position in 1..25) {
                        add(position)
                    }
                }
            }
        }
    }

    private fun buildDomProfileCountDebug(displayedCount: Int): DomProfileCountDebug {
        val profileFile = AacStoragePaths.getProfilesDataDir(this)?.let { profilesDir ->
            java.io.File(profilesDir, "dom.json")
        }
        val profileJson = profileFile
            ?.takeIf { it.isFile }
            ?.let { file ->
                try {
                    org.json.JSONObject(file.readText(Charsets.UTF_8))
                } catch (_: Exception) {
                    null
                }
            }
        val domProfile = when {
            profileJson == null -> null
            profileJson.optString("id").trim() == "dom" -> profileJson
            else -> {
                val profiles = profileJson.optJSONArray("profiles")
                var found: org.json.JSONObject? = null
                if (profiles != null) {
                    for (index in 0 until profiles.length()) {
                        val candidate = profiles.optJSONObject(index) ?: continue
                        if (candidate.optString("id").trim() == "dom") {
                            found = candidate
                            break
                        }
                    }
                }
                found
            }
        }
        val loadedItemIds = stringArrayValues(domProfile?.optJSONArray("itemIds"))
        return DomProfileCountDebug(
            countSource = "aac_items.json profileId/profileIds/profiles -> relationAnalysis.profileRelations[\"dom\"].itemCount",
            filePath = profileFile?.absolutePath.orEmpty(),
            profileId = domProfile?.optString("id")?.trim().orEmpty(),
            loadedItemIds = loadedItemIds.joinToString(", "),
            loadedItemIdsCount = loadedItemIds.size,
            displayedCount = displayedCount
        )
    }

    private fun repairPatientAacBootstrap() {
        val result = AacContentBootstrap.ensurePatientStartupContent(this, AacLocalJsonLoader.loadItems(this, emptyList()))
        val reason = result.reason.takeIf { it in setOf("no_aac_items", "bootstrap_created", "pages_already_exist") } ?: "unknown"
        txtStatus.text = t("screen.repair.pageDone", "placements" to result.addedPlacements, "icons" to result.domProfileLinkedItemCount,
            "state" to t("screen.repair.bootstrap.$reason"), "page" to result.defaultPageId.ifBlank { t("screen.repair.noPage") })
        refreshLocalAacOverview()
    }

    private fun confirmCoreV2HomeRepair() {
        AlertDialog.Builder(this)
            .setTitle(t("screen.repair.lockHome"))
            .setMessage(t("screen.repair.confirm"))
            .setPositiveButton(t("screen.repair.lock")) { _, _ -> runCoreV2HomeRepair() }
            .setNegativeButton(t("screen.repair.cancel"), null)
            .show()
    }

    private fun runCoreV2HomeRepair() {
        btnCoreV2HomeRepair.isEnabled = false
        btnCoreV2HomeRepair.backgroundTintList = ColorStateList.valueOf(BUSY_BUTTON_COLOR)
        txtStatus.text = t("screen.repair.working")
        Thread {
            val result = try {
                AacCoreV2HomeRepair.execute(this)
            } catch (error: Throwable) {
                val reportPath = AacCoreV2HomeRepair.writeExceptionReport(
                    context = this,
                    error = error,
                    stage = "activity_execute"
                )
                AacCoreV2HomeRepair.Result.Failure(
                    com.rehab2.settings.L10n.message("screen.repair.failed", "type" to error.javaClass.name), reportPath
                )
            }
            val displayedResult = when (result) {
                is AacCoreV2HomeRepair.Result.Success -> result
                is AacCoreV2HomeRepair.Result.Failure -> {
                    if (result.reportPath.isNotBlank()) {
                        result
                    } else {
                        val reportPath = AacCoreV2HomeRepair.writeFailureReport(
                            context = this,
                            reason = result.reason,
                            stage = "activity_failure_result"
                        )
                        if (reportPath.isBlank()) {
                            result
                        } else {
                            result.copy(reportPath = reportPath)
                        }
                    }
                }
            }
            mainHandler.post {
                btnCoreV2HomeRepair.isEnabled = true
                btnCoreV2HomeRepair.backgroundTintList = ColorStateList.valueOf(0xFF8A6D2F.toInt())
                val title = coreV2HomeRepairResultTitle(displayedResult)
                val message = buildCoreV2HomeRepairResultMessage(displayedResult)
                txtStatus.text = message
                showCoreV2HomeRepairResultDialog(title, message)
                if (displayedResult is AacCoreV2HomeRepair.Result.Success) {
                    refreshLocalAacOverview()
                }
            }
        }.start()
    }

    private fun coreV2HomeRepairResultTitle(result: AacCoreV2HomeRepair.Result): String {
        return when (result) {
            is AacCoreV2HomeRepair.Result.Failure -> t("screen.repair.error")
            is AacCoreV2HomeRepair.Result.Success -> {
                val changed = result.fixedRowUpdatedCount +
                    result.placementsUpdatedCount +
                    result.domRootChangedCount +
                    result.activeProfileChangedCount
                when {
                    changed == 0 -> t("screen.repair.noChanges")
                    result.jsonWriteVerified -> t("screen.repair.success")
                    else -> t("screen.repair.error")
                }
            }
        }
    }

    private fun buildCoreV2HomeRepairResultMessage(result: AacCoreV2HomeRepair.Result): String {
        return when (result) {
            is AacCoreV2HomeRepair.Result.Success -> {
                val changed = result.fixedRowUpdatedCount +
                    result.placementsUpdatedCount +
                    result.domRootChangedCount +
                    result.activeProfileChangedCount
                buildString {
                    fun line(field: String, value: Any) { append(t("screen.repair.line", "label" to t("screen.repair.$field"), "value" to value)) }
                    line("executed", true)
                    line("fixedChanged", result.fixedRowUpdatedCount)
                    line("placementsChanged", result.placementsUpdatedCount)
                    line("homeChanged", result.domRootChangedCount)
                    line("profileChanged", result.activeProfileChangedCount)
                    line("writeVerified", result.jsonWriteVerified)
                    line("beforeCount", result.beforeDomRootCount)
                    line("afterCount", result.afterDomRootCount)
                    line("beforeProfile", result.activeProfileBefore)
                    line("afterProfile", result.activeProfileAfter)
                    line("backup", result.backupDir.absolutePath)
                    line("itemsFile", result.itemsFilePath)
                    line("homeFile", result.domFilePath)
                    line("beforeHome", result.beforeDomRootItemIds.joinToString(", "))
                    line("afterHome", result.afterDomRootItemIds.joinToString(", "))
                    append(t("screen.repair.firstPositions"))
                    append(result.afterPage1Positions.take(25).joinToString("\n"))
                    if (changed == 0) {
                        append("\n\n" + t("screen.repair.noChanges") + "\n")
                        line("reason", t(result.noChangeReason.ifBlank { "screen.repair.noChanges" }))
                        line("beforePositions", result.beforePage1Positions.take(25).joinToString("\n"))
                        line("afterPositions", result.afterPage1Positions.take(25).joinToString("\n"))
                    }
                }
            }
            is AacCoreV2HomeRepair.Result.Failure -> {
                t("screen.repair.line", "label" to t("screen.repair.executed"), "value" to false) +
                    result.reason.render(this) + if(result.reportPath.isNotBlank()) "\n" +
                    t("screen.repair.line", "label" to t("screen.repair.backup"), "value" to result.reportPath) else ""
            }
        }
    }

    private fun showCoreV2HomeRepairResultDialog(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(t("screen.repair.ok"), null)
            .show()
    }

    private fun saveAacGridSize(gridSize: Int) {
        if (gridSize !in 3..6) {
            txtStatus.text = t("screen.pack.a9473a5464d1")
            return
        }
        getSharedPreferences(AAC_GRID_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_AAC_GRID_SIZE, gridSize)
            .apply()
        refreshAacGridSizeStatus()
        refreshShowSubiconsOnMainPagesStatus()
        txtStatus.text = if (gridSize == 6) {
            t("screen.pack.2314103b03e2")
        } else {
            t("screen.pack.ae06acf24efc", "p0" to (gridSize), "p1" to (gridSize))
        }
    }

    private fun refreshAacGridSizeStatus() {
        val gridSize = selectedAacGridSize()
        txtAacGridSizeStatus.text = buildString {
            appendLine(t("screen.pack.4d94de418b5c", "p0" to (gridSize), "p1" to (gridSize)))
            appendLine(t("screen.pack.026a4e8036a5"))
            append(t("screen.pack.69688abdeae8"))
        }
        val selectedColor = 0xFF2E8B57.toInt()
        val normalColor = 0xFF34414D.toInt()
        listOf(
            3 to btnAacGrid3x3,
            4 to btnAacGrid4x4,
            5 to btnAacGrid5x5,
            6 to btnAacGrid6x6
        ).forEach { (size, button) ->
            button.backgroundTintList = ColorStateList.valueOf(if (size == gridSize) selectedColor else normalColor)
        }
    }

    private fun selectedAacGridSize(): Int {
        return getSharedPreferences(AAC_GRID_PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_AAC_GRID_SIZE, DEFAULT_AAC_GRID_SIZE)
            .takeIf { it in 3..6 }
            ?: DEFAULT_AAC_GRID_SIZE
    }

    private fun toggleShowSubiconsOnMainPages() {
        val currentValue = showSubiconsOnMainPages()
        val newValue = !currentValue
        getSharedPreferences(AAC_GRID_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_SUBICONS_ON_MAIN_PAGES, newValue)
            .apply()
        refreshShowSubiconsOnMainPagesStatus()
        txtStatus.text = if (newValue) {
            t("screen.pack.ec0c37420635")
        } else {
            t("screen.pack.e08c185790ec")
        }
    }

    private fun refreshShowSubiconsOnMainPagesStatus() {
        val enabled = showSubiconsOnMainPages()
        txtShowSubiconsOnMainPagesStatus.text = buildString {
            appendLine(t("screen.pack.705698f7b391", "p0" to (if (enabled) "VKLOPLJENO" else "IZKLOPLJENO")))
            append(t("screen.pack.8e56f24313bb"))
        }
        btnToggleShowSubiconsOnMainPages.text = if (enabled) {
            t("screen.pack.f9342ae3fdc0")
        } else {
            t("screen.pack.f027cffff759")
        }
        btnToggleShowSubiconsOnMainPages.backgroundTintList = ColorStateList.valueOf(
            if (enabled) 0xFF2E8B57.toInt() else 0xFF34414D.toInt()
        )
    }

    private fun showSubiconsOnMainPages(): Boolean {
        return getSharedPreferences(AAC_GRID_PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_SUBICONS_ON_MAIN_PAGES, false)
    }

    private fun renderCommunicatorDashboard(overview: LocalAacOverview) {
        communicatorDashboardActions.removeAllViews()
        val pages = loadPatientPages()
        val defaultPageId = defaultPatientPageId().ifBlank { t("screen.pack.b1ec4e61280c") }
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText)
        val translationStatus = itemsArray?.let { buildTranslationStatus(it, loadAacActiveLanguages()) }
            ?: TranslationStatus.empty(loadAacActiveLanguages())
        val subiconStatus = itemsArray?.let { buildSubiconDashboardStatus(it) } ?: SubiconDashboardStatus.empty()
        val warnings = buildCommunicatorWarnings(overview, translationStatus)

        communicatorDashboardActions.addView(TextView(this).apply {
            text = t("screen.pack.3e7574f0e730")
            textSize = 22f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(0, 0, 0, 10.dp())
        })
        addDashboardCard(
            title = t("screen.pack.c7712e224318"),
            accentColor = 0xFF2F5F9E.toInt(),
            lines = listOf(t("screen.pack.bf0ce2d9aff9", "p0" to (pages.size)), t("screen.pack.e48bfe93f284", "p0" to (defaultPageId))),
            actionText = t("screen.pack.c69ff06c029c"),
            targetId = R.id.sectionAacPlacement
        )
        addDashboardCard(
            title = t("screen.pack.b101839ae641"),
            accentColor = 0xFF3E7C4A.toInt(),
            lines = listOf(t("screen.pack.43e04416ed9b", "p0" to (overview.relationAnalysis.availableItems.size))),
            actionText = t("screen.pack.403721adf092"),
            targetId = R.id.sectionAacLibrary
        )
        addDashboardCard(
            title = t("screen.pack.d350dd52b0ae"),
            accentColor = if (translationStatus.missingCount > 0) 0xFF8F6B2D.toInt() else 0xFF3E7C4A.toInt(),
            lines = listOf(
                t("screen.pack.1cb20378554f", "p0" to (translationStatus.translatedCount)),
                t("screen.pack.4c841d19ec3c", "p0" to (translationStatus.missingCount)),
                t("screen.pack.6f7e4ff7dd2d", "p0" to (translationStatus.pendingCount))
            ),
            actionText = t("screen.pack.a60152e757b5"),
            targetId = R.id.sectionAacLanguages
        )
        addDashboardCard(
            title = t("screen.pack.49131c65b80a"),
            accentColor = 0xFF5B6672.toInt(),
            lines = listOf(
                t("screen.pack.ae4c68249a61", "p0" to (subiconStatus.parentCount)),
                t("screen.pack.6ce015d770b6", "p0" to (subiconStatus.childCount)),
                t("screen.pack.e2102e752d1d", "p0" to (subiconStatus.orphanCount))
            ),
            actionText = t("screen.pack.becea7a6a804"),
            targetId = R.id.sectionAacSubicons
        )
        addDashboardCard(
            title = t("screen.pack.56261b81750a"),
            accentColor = if (overview.relationAnalysis.fixedTopRowItems.size < 5) 0xFF8F6B2D.toInt() else 0xFF3E7C4A.toInt(),
            lines = listOf(
                t("screen.pack.919a4bde1ad2", "p0" to (overview.relationAnalysis.fixedTopRowItems.size)),
                t("screen.pack.4c841d19ec3c", "p0" to (5 - overview.relationAnalysis.fixedTopRowItems.size))
            ),
            actionText = t("screen.pack.56261b81750a"),
            targetId = R.id.sectionAacFixedRow
        )
        addDashboardCard(
            title = t("screen.pack.6539cfc31d59"),
            accentColor = if (warnings.isEmpty()) 0xFF3E7C4A.toInt() else 0xFF8F3A3A.toInt(),
            lines = warnings.ifEmpty { listOf(t("screen.pack.55f5efcfb6c8")) },
            actionText = t("screen.pack.840f68d3c385"),
            targetId = R.id.sectionAacPlacement
        )
    }

    private fun addDashboardCard(
        title: String,
        accentColor: Int,
        lines: List<String>,
        actionText: String,
        targetId: Int
    ) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF26323D.toInt())
            setPadding(18.dp(), 16.dp(), 18.dp(), 16.dp())
        }
        card.addView(
            TextView(this).apply {
                text = title
                textSize = 20f
                setTextColor(0xFFF4F7FA.toInt())
            }
        )
        card.addView(
            android.view.View(this).apply {
                setBackgroundColor(accentColor)
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                3.dp()
            ).apply {
                topMargin = 6.dp()
                bottomMargin = 6.dp()
            }
        )
        lines.forEach { line ->
            card.addView(
                TextView(this).apply {
                    text = line
                    textSize = 17f
                    setTextColor(0xFFB8C0C8.toInt())
                    setPadding(0, 4.dp(), 0, 0)
                }
            )
        }
        card.addView(
            Button(this).apply {
                text = actionText
                setAllCaps(false)
                textSize = 17f
                setTextColor(0xFFF4F7FA.toInt())
                backgroundTintList = ColorStateList.valueOf(accentColor)
                setOnClickListener { scrollToSettingsSection(targetId) }
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                58.dp()
            ).apply {
                topMargin = 12.dp()
            }
        )
        communicatorDashboardActions.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 12.dp()
            }
        )
    }

    private fun scrollToSettingsSection(targetId: Int) {
        val scrollView = findViewById<ScrollView>(R.id.aacSettingsScrollView)
        val target = findViewById<android.view.View>(targetId)
        scrollView.post {
            scrollView.smoothScrollTo(0, target.top)
        }
    }

    private fun buildSubiconDashboardStatus(itemsArray: org.json.JSONArray): SubiconDashboardStatus {
        val allItemIds = linkedSetOf<String>()
        val parentIds = linkedSetOf<String>()
        val childIds = linkedSetOf<String>()
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val itemId = item.optString("id").trim()
            if (itemId.isBlank()) continue
            allItemIds += itemId
            val children = stringArrayValues(item.optJSONArray("children"))
            if (children.isNotEmpty()) {
                parentIds += itemId
                childIds += children
            }
        }
        val orphanCount = allItemIds.count { itemId -> itemId !in parentIds && itemId !in childIds }
        return SubiconDashboardStatus(
            parentCount = parentIds.size,
            childCount = childIds.size,
            orphanCount = orphanCount
        )
    }

    private fun buildCommunicatorWarnings(
        overview: LocalAacOverview,
        translationStatus: TranslationStatus
    ): List<String> {
        val warnings = mutableListOf<String>()
        if (translationStatus.missingCount > 0) {
            warnings += t("screen.pack.04fcd36dc198", "p0" to (translationStatus.missingCount))
        }
        if (overview.orphanItemCount > 0) {
            warnings += t("screen.pack.bbeb9ceb2fe3", "p0" to (overview.orphanItemCount))
        }
        if (overview.relationAnalysis.invalidIconReferenceCount > 0) {
            warnings += t("screen.pack.b7746ed230ba", "p0" to (overview.relationAnalysis.invalidIconReferenceCount))
        }
        if (overview.relationAnalysis.availableItems.any { it.pageCount == 0 }) {
            warnings += t("screen.pack.e7268dc135ee", "p0" to (overview.relationAnalysis.availableItems.count { it.pageCount == 0 }))
        }
        return warnings
    }

    private fun buildFixedTopRowStatus(fixedItems: List<FixedTopRowItem>): String {
        return buildString {
            append(t("screen.pack.5f200b3db509"))
            append(t("screen.pack.395d9288ae53"))
            append(t("screen.pack.3ecf873addeb"))
            append(t("screen.pack.1f67954dc3cd"))

            if (fixedItems.isEmpty()) {
                append(t("screen.pack.57c5f6e8293a"))
                return@buildString
            }

            val itemsByPosition = fixedItems.associateBy { it.position }
            for (position in 1..5) {
                val item = itemsByPosition[position]
                if (item == null) {
                    append(t("screen.pack.3cbb14cedb58", "p0" to (position)))
                } else {
                    append(t("screen.pack.1c35ae4437a4", "p0" to (position), "p1" to (item.label.ifBlank { t("screen.pack.5b7dd5380982") }), "p2" to (item.itemId)))
                }
            }
        }.trimEnd()
    }

    private fun buildFixedTopRowAvailableItems(items: List<AacListItem>): String {
        val filteredItems = items.filter { item -> therapistIconSourceFilter.matches(item.iconSource) }
        return buildString {
            append(t("screen.pack.da65a556815c"))
            append(t("screen.pack.f09c3d1fba44", "p0" to (t(therapistIconSourceFilter.labelKey))))
            append(t("screen.pack.e3864fada910"))
            if (filteredItems.isEmpty()) {
                append(t("screen.pack.98237c034d55"))
                return@buildString
            }
            filteredItems.take(20).forEach { item ->
                append("- ${item.itemId}: ${item.label.ifBlank { t("screen.pack.5b7dd5380982") }} (${t("icon.source.${item.iconSource.name}")})\n")
            }
            val remaining = filteredItems.size - 20
            if (remaining > 0) {
                append(t("screen.pack.5a8e648efee4", "p0" to (remaining)))
            }
        }.trimEnd()
    }

    private fun renderFixedTopRowVisualEditor() {
        fixedTopRowVisualActions.removeAllViews()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val fixedCells = fixedTopRowCellItems()
        for (position in 1..5) {
            val cellItem = fixedCells[position]
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(6.dp(), 6.dp(), 6.dp(), 6.dp())
                setBackgroundColor(if (cellItem == null) 0xFF172029.toInt() else 0xFF214A78.toInt())
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    editFixedTopRowPosition.setText(position.toString())
                    if (cellItem == null) {
                        showFixedPlacementCellItemChooser(position, null)
                    } else {
                        showFixedPlacementCellActions(position, cellItem)
                    }
                }
            }
            val image = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setBackgroundColor(0xFF172029.toInt())
                setPadding(4.dp(), 4.dp(), 4.dp(), 4.dp())
            }
            val label = TextView(this).apply {
                text = cellItem?.let { item ->
                    "F$position\n${item.label.ifBlank { item.itemId }}"
                } ?: t("screen.pack.5ca242a33922", "p0" to (position))
                gravity = Gravity.CENTER
                maxLines = 3
                textSize = 13f
                setTextColor(if (cellItem == null) 0xFF9CA8B5.toInt() else 0xFFF4F7FA.toInt())
            }
            if (cellItem != null) {
                bindPlacementCellIconPreview(image, cellItem)
                cell.addView(
                    image,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        54.dp()
                    )
                )
            }
            cell.addView(
                label,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )
            row.addView(
                cell,
                LinearLayout.LayoutParams(
                    0,
                    116.dp(),
                    1f
                ).apply {
                    marginEnd = if (position < 5) 4.dp() else 0
                }
            )
        }
        fixedTopRowVisualActions.addView(
            row,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun fixedTopRowCellItems(): Map<Int, PlacementCellItem> {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText) ?: return emptyMap()
        val cells = linkedMapOf<Int, PlacementCellItem>()
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val fixedPosition = itemFixedTopRowPosition(item)
            if (fixedPosition == null || fixedPosition !in 1..5) continue
            val itemId = item.optString("id").trim()
            if (itemId.isBlank()) continue
            cells[fixedPosition] = placementCellItemFromJson(item, fixedPosition, isFixedTopRowCell = true)
        }
        return cells
    }

    private fun showFixedTopRowItemChooser() {
        val items = buildLocalAacOverview()
            .relationAnalysis
            .availableItems
            .filter { item -> therapistIconSourceFilter.matches(item.iconSource) }
        if (items.isEmpty()) {
            txtStatus.text = t("screen.pack.6b97f218ad1d")
            return
        }
        val labels = items.map { item ->
            val title = item.label.ifBlank { item.itemId }
            "$title (${item.itemId}, ${t("icon.source.${item.iconSource.name}")})"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.f95d7110fd0a"))
            .setItems(labels) { _, index ->
                val selectedItem = items[index]
                editFixedTopRowItemId.setText(selectedItem.itemId)
                txtStatus.text = t("screen.pack.1ca9d73a56fd", "p0" to (selectedItem.itemId))
            }
            .setNegativeButton(t("screen.pack.c516106b8488"), null)
            .show()
    }

    private fun renderAacItemEditorList(items: List<AacListItem>) {
        aacItemListActions.removeAllViews()
        val searchText = editAacLibrarySearch.text.toString().trim().lowercase(Locale.ROOT)
        val filteredItems = items
            .filter { item -> therapistIconSourceFilter.matches(item.iconSource) }
            .filter { item -> therapistTranslationFilter.matches(item.translationStatus) }
            .filter { item -> therapistPageUsageFilter.matches(item.pageCount) }
            .filter { item -> item.matchesLibrarySearch(searchText) }
        currentFilteredAacItems = filteredItems
        bulkSelectedAacItemIds.retainAll(items.map { item -> item.itemId }.toSet())
        refreshBulkAacSelectionStatus()
        if (filteredItems.isEmpty()) {
            aacItemListActions.addView(buildAacItemListMessage(t("screen.pack.b64233114ee5")))
            return
        }

        aacItemListActions.addView(
            buildAacItemListMessage(
                t("screen.pack.61ea5bd40ce6") +
                    t("screen.pack.f58ecfecd8a2", "p0" to (filteredItems.size), "p1" to (t(therapistIconSourceFilter.labelKey)))
            )
        )

        filteredItems.take(MAX_EDITOR_LIST_ITEMS).chunked(3).forEach { rowItems ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            rowItems.forEachIndexed { index, item ->
                row.addView(
                    buildAacGalleryCard(item),
                    LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    ).apply {
                        marginEnd = if (index < rowItems.lastIndex) 10.dp() else 0
                    }
                )
            }
            repeat(3 - rowItems.size) {
                row.addView(
                    LinearLayout(this),
                    LinearLayout.LayoutParams(
                        0,
                        1,
                        1f
                    )
                )
            }
            aacItemListActions.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 12.dp()
                }
            )
        }

        val remaining = filteredItems.size - MAX_EDITOR_LIST_ITEMS
        if (remaining > 0) {
            aacItemListActions.addView(
                buildAacItemListMessage(t("screen.pack.a2102753530d", "p0" to (MAX_EDITOR_LIST_ITEMS), "p1" to (remaining)))
            )
        }
    }

    private fun buildAacGalleryCard(item: AacListItem): LinearLayout {
        val isMissingImage = itemHasMissingImage(item)
        val isSelected = item.itemId in bulkSelectedAacItemIds
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(
                when {
                    isSelected -> 0xFF214A78.toInt()
                    isMissingImage -> 0xFF3B3327.toInt()
                    item.translationStatus == ItemTranslationStatus.MISSING -> 0xFF3A313E.toInt()
                    item.pageCount == 0 -> 0xFF24313C.toInt()
                    else -> 0xFF26323D.toInt()
                }
            )
            setPadding(12.dp(), 12.dp(), 12.dp(), 12.dp())
            isClickable = true
            isFocusable = true
            setOnClickListener { loadAacItemIntoEditor(item.itemId) }
            setOnLongClickListener {
                toggleBulkAacSelection(item.itemId)
                true
            }
        }
        val preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setBackgroundColor(0xFF172029.toInt())
            setPadding(8.dp(), 8.dp(), 8.dp(), 8.dp())
        }
        bindAacListIconPreview(preview, item)
        card.addView(
            preview,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                132.dp()
            )
        )
        card.addView(TextView(this).apply {
            text = if (isSelected) "✓ ${item.label.ifBlank { t("screen.pack.5b7dd5380982") }}" else item.label.ifBlank { t("screen.pack.5b7dd5380982") }
            gravity = Gravity.CENTER
            maxLines = 2
            textSize = 18f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(0, 10.dp(), 0, 2.dp())
        })
        card.addView(TextView(this).apply {
            text = item.itemId
            gravity = Gravity.CENTER
            maxLines = 1
            textSize = 12f
            setTextColor(0xFF9CA8B5.toInt())
        })
        val badges = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 8.dp(), 0, 0)
        }
        badges.addView(buildGalleryBadge(item.iconSource.name, 0xFF2F5F9E.toInt()))
        badges.addView(
            buildGalleryBadge(
                t(item.translationStatus.labelKey),
                when (item.translationStatus) {
                    ItemTranslationStatus.TRANSLATED -> 0xFF2F6F50.toInt()
                    ItemTranslationStatus.MISSING -> 0xFF8A5A24.toInt()
                    ItemTranslationStatus.PENDING -> 0xFF5A4F8A.toInt()
                }
            )
        )
        card.addView(badges)
        val indicators = galleryIndicators(item, isMissingImage)
        if (indicators.isNotEmpty()) {
            card.addView(TextView(this).apply {
                text = indicators.joinToString(" · ")
                gravity = Gravity.CENTER
                maxLines = 3
                textSize = 14f
                setTextColor(if (isMissingImage || item.translationStatus == ItemTranslationStatus.MISSING) 0xFFFFD27A.toInt() else 0xFFB8C0C8.toInt())
                setPadding(0, 8.dp(), 0, 0)
            })
        }
        val quickActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 8.dp(), 0, 0)
        }
        quickActions.addView(buildLibraryQuickButton(t("screen.pack.1e06cf4e57b4")) {
            editPlacementItemId.setText(item.itemId)
            editPlacementPageId.setText(selectedPlacementPageId())
            txtStatus.text = t("screen.pack.b0fcdb209fde", "p0" to (item.itemId))
        })
        quickActions.addView(buildLibraryQuickButton(t("screen.pack.2d09016d6965")) {
            editFixedTopRowItemId.setText(item.itemId)
            txtStatus.text = t("screen.pack.7a690c446319", "p0" to (item.itemId))
        })
        quickActions.addView(buildLibraryQuickButton(t("screen.pack.6aa584558eee")) {
            editSubiconChildId.setText(item.itemId)
            txtStatus.text = t("screen.pack.56d00153c531", "p0" to (item.itemId))
        })
        card.addView(quickActions)
        return card
    }

    private fun buildGalleryBadge(label: String, color: Int): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 12f
            setTextColor(0xFFF4F7FA.toInt())
            setBackgroundColor(color)
            setPadding(8.dp(), 4.dp(), 8.dp(), 4.dp())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 6.dp()
            }
        }
    }

    private fun galleryIndicators(item: AacListItem, isMissingImage: Boolean): List<String> {
        return buildList {
            if (item.pageCount > 0) add(t("screen.pack.6e9b6257819d", "p0" to (item.pageCount)))
            if (item.fixedTopRowPosition != null) add("F${item.fixedTopRowPosition}")
            if (item.subiconCount > 0) add(t("screen.pack.040463b7a7c5", "p0" to (item.subiconCount)))
            if (item.translationStatus == ItemTranslationStatus.MISSING) add(t("screen.pack.856c02518973"))
            if (isMissingImage) add(t("screen.pack.4a06e5db209e"))
        }
    }

    private fun itemHasMissingImage(item: AacListItem): Boolean {
        return item.imagePath.isNotBlank() &&
            item.iconSource != IconSource.SYSTEM &&
            AacStoragePaths.resolveIconFile(this, item.imagePath, item.iconSource)?.isFile != true
    }

    private fun buildLibraryQuickButton(label: String, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setAllCaps(false)
            textSize = 13f
            setTextColor(0xFFF4F7FA.toInt())
            backgroundTintList = ColorStateList.valueOf(0xFF26323D.toInt())
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(
                0,
                56.dp(),
                1f
            ).apply {
                marginEnd = 6.dp()
            }
        }
    }

    private fun toggleBulkAacSelection(itemId: String) {
        if (!bulkSelectedAacItemIds.add(itemId)) {
            bulkSelectedAacItemIds.remove(itemId)
        }
        refreshBulkAacSelectionStatus()
        renderAacItemEditorList(currentFilteredAacItems)
    }

    private fun refreshBulkAacSelectionStatus() {
        if (!::txtBulkAacSelectionStatus.isInitialized) return
        val selectedItems = buildLocalAacOverview()
            .relationAnalysis
            .availableItems
            .filter { item -> item.itemId in bulkSelectedAacItemIds }
        val translated = selectedItems.count { it.translationStatus == ItemTranslationStatus.TRANSLATED }
        val missing = selectedItems.count { it.translationStatus == ItemTranslationStatus.MISSING }
        val pending = selectedItems.count { it.translationStatus == ItemTranslationStatus.PENDING }
        txtBulkAacSelectionStatus.text = t("screen.pack.d3637d117f18", "p0" to (bulkSelectedAacItemIds.size)) +
            t("screen.pack.5916c5fe96d3", "p0" to (translated), "p1" to (missing), "p2" to (pending)) +
            t("screen.pack.d57448b601e2")
    }

    private fun showBulkAacDryRun(
        title: String,
        changeLines: List<String>,
        action: () -> Unit
    ) {
        if (bulkSelectedAacItemIds.isEmpty()) {
            txtStatus.text = t("screen.pack.a0c1e03fadda")
            return
        }
        val selectedItems = buildLocalAacOverview()
            .relationAnalysis
            .availableItems
            .filter { item -> item.itemId in bulkSelectedAacItemIds }
        val skippedCount = bulkSelectedAacItemIds.size - selectedItems.size
        val warningLines = buildList {
            if (skippedCount > 0) add(t("screen.pack.e6efc4a44da1", "p0" to (skippedCount)))
            add(t("screen.pack.7445f208a3b5"))
            add(t("screen.pack.a1e7c7bc902f"))
        }
        val previewText = buildString {
            append(t("screen.pack.d3637d117f18", "p0" to (bulkSelectedAacItemIds.size)))
            append(t("screen.pack.13dc3374f9f9"))
            changeLines.forEach { line -> append("- $line\n") }
            append(t("screen.pack.d1d2193cad6c"))
            selectedItems.take(12).forEach { item ->
                append("- ${item.label.ifBlank { item.itemId }} (${item.itemId})\n")
            }
            val remaining = selectedItems.size - 12
            if (remaining > 0) append(t("screen.pack.07cc64651166", "p0" to (remaining)))
            append(t("screen.pack.90ee9b1cdea3"))
            warningLines.forEach { warning -> append("- $warning\n") }
        }.trimEnd()
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.00c6eb6c2d6e", "p0" to (title)))
            .setMessage(previewText)
            .setPositiveButton(t("screen.pack.88ecad19e2f6")) { _, _ -> action() }
            .setNegativeButton(t("screen.pack.1703e4bf314e"), null)
            .show()
    }

    private fun bulkUpdateSelectedItems(updateItem: (org.json.JSONObject) -> Unit) {
        val selectedIds = bulkSelectedAacItemIds.toSet()
        var updatedCount = 0
        val result = updateItemsJsonMetadata { itemsArray ->
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                if (item.optString("id").trim() in selectedIds) {
                    updateItem(item)
                    updatedCount += 1
                }
            }
            AacMetadataWriteResult.Success
        }
        if (result == AacMetadataWriteResult.Success) {
            val skippedCount = (selectedIds.size - updatedCount).coerceAtLeast(0)
            txtStatus.text = t("screen.pack.fca6b5240d3a", "p0" to (updatedCount), "p1" to (skippedCount))
            refreshLocalAacOverview()
        } else {
            txtStatus.text = t("screen.pack.4f816dc138e4")
        }
    }

    private fun bulkAssignIconSource() {
        val sourceText = editBulkAacSource.text.toString().trim().uppercase(Locale.ROOT)
        if (sourceText.isBlank() || parseLocalIconSource(sourceText) == null) {
            txtStatus.text = t("screen.pack.8087e7a5037b")
            return
        }
        bulkUpdateSelectedItems { item ->
            item.put("iconSource", sourceText)
        }
    }

    private fun bulkAssignActiveLanguages() {
        val languages = editBulkAacLanguages.text.toString()
            .split(',', ';', ' ')
            .mapNotNull(::normalizeAacLanguageCode)
            .distinct()
            .take(3)
        if (languages.isEmpty()) {
            txtStatus.text = t("screen.pack.78dc32a73461")
            return
        }
        bulkUpdateSelectedItems { item ->
            item.put("activeLanguages", org.json.JSONArray().apply {
                languages.forEach { language -> put(language) }
            })
        }
    }

    private fun showBulkPlacementDryRun() {
        val preview = buildBulkPlacementPreview()
        if (preview == null) return
        val previewText = buildString {
            append(t("screen.pack.14723ddf3c0a", "p0" to (preview.pageId)))
            append(t("screen.pack.f4b743d67399", "p0" to (preview.startPosition)))
            append(t("screen.pack.d3637d117f18", "p0" to (bulkSelectedAacItemIds.size)))
            append(t("screen.pack.8dfe9051c60d", "p0" to (preview.toPlace.size)))
            append(t("screen.pack.62c5927e9a2d", "p0" to (preview.skippedLines.size)))
            append(t("screen.pack.b8f688160d45", "p0" to (if (preview.hasEnoughSpace) t("screen.pack.41a556b38313") else t("screen.pack.d539cd97ca1a"))))
            append(t("screen.pack.dc0057525e8d"))
            preview.toPlace.take(15).forEach { line -> append("- $line\n") }
            val remainingToPlace = preview.toPlace.size - 15
            if (remainingToPlace > 0) append(t("screen.pack.07cc64651166", "p0" to (remainingToPlace)))
            append(t("screen.pack.761c41abbcbc"))
            if (preview.skippedLines.isEmpty()) {
                append(t("screen.pack.c02bfb9b36bd"))
            } else {
                preview.skippedLines.take(15).forEach { line -> append("- $line\n") }
                val remainingSkipped = preview.skippedLines.size - 15
                if (remainingSkipped > 0) append(t("screen.pack.07cc64651166", "p0" to (remainingSkipped)))
            }
            append(t("screen.pack.3f5111d40833"))
            append(t("screen.pack.36345be684c6"))
            append(t("screen.pack.65635f7c7ab8"))
            append(t("screen.pack.1234e0772eb8"))
        }.trimEnd()
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.a3c4871d323d"))
            .setMessage(previewText)
            .setPositiveButton(t("screen.pack.88ecad19e2f6")) { _, _ ->
                bulkPlaceSelectedItemsSequentially(preview)
            }
            .setNegativeButton(t("screen.pack.1703e4bf314e"), null)
            .show()
    }

    private fun buildBulkPlacementPreview(): BulkPlacementPreview? {
        if (bulkSelectedAacItemIds.isEmpty()) {
            txtStatus.text = t("screen.pack.855c9cb668de")
            return null
        }
        val pageId = editBulkPlacementPageId.text.toString().trim()
            .ifBlank { selectedPlacementPageId() }
        val startPosition = editBulkPlacementStartPosition.text.toString().trim().toIntOrNull() ?: 1
        if (!isSafePatientPageId(pageId)) {
            txtStatus.text = t("screen.pack.5a3cc6a1888f")
            return null
        }
        if (startPosition !in 1..25) {
            txtStatus.text = t("screen.pack.353534a4b054")
            return null
        }
        val orderedSelectedIds = orderedBulkSelectedItemIds()
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText)
        if (itemsArray == null) {
            txtStatus.text = t("screen.pack.0482ce1fe0b6")
            return null
        }
        val itemById = mutableMapOf<String, org.json.JSONObject>()
        val occupiedPositions = mutableSetOf<Int>()
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val itemId = item.optString("id").trim()
            if (itemId.isNotBlank()) itemById[itemId] = item
            val placements = item.optJSONArray("placements") ?: continue
            for (placementIndex in 0 until placements.length()) {
                val placement = placements.optJSONObject(placementIndex) ?: continue
                val position = placement.optInt("position5x5", 0)
                if (placement.optString("pageId").trim() == pageId && position in 1..25) {
                    occupiedPositions += position
                }
            }
        }
        val toPlace = mutableListOf<String>()
        val skippedLines = mutableListOf<String>()
        var nextPosition = startPosition
        var spaceExhausted = false
        orderedSelectedIds.forEach { itemId ->
            val item = itemById[itemId]
            if (item == null) {
                skippedLines += t("screen.pack.d66dfa89ab6a", "p0" to (itemId))
                return@forEach
            }
            if (itemAlreadyPlacedOnPage(item, pageId)) {
                skippedLines += t("screen.pack.21d3975ab82e", "p0" to (itemId), "p1" to (pageId))
                return@forEach
            }
            while (nextPosition <= 25 && nextPosition in occupiedPositions) {
                skippedLines += t("screen.pack.2d12985c1cf3", "p0" to (nextPosition))
                nextPosition += 1
            }
            if (nextPosition > 25) {
                spaceExhausted = true
                skippedLines += t("screen.pack.a48f317d601b", "p0" to (itemId))
                return@forEach
            }
            val label = itemLabel(item).ifBlank { itemId }
            toPlace += "$label ($itemId) -> $pageId / $nextPosition"
            occupiedPositions += nextPosition
            nextPosition += 1
        }
        return BulkPlacementPreview(
            pageId = pageId,
            startPosition = startPosition,
            toPlace = toPlace,
            skippedLines = skippedLines,
            hasEnoughSpace = toPlace.isNotEmpty() && !spaceExhausted
        )
    }

    private fun orderedBulkSelectedItemIds(): List<String> {
        return currentFilteredAacItems
            .map { item -> item.itemId }
            .filter { itemId -> itemId in bulkSelectedAacItemIds } +
            bulkSelectedAacItemIds.filterNot { itemId -> currentFilteredAacItems.any { it.itemId == itemId } }
    }

    private fun bulkPlaceSelectedItemsSequentially(preview: BulkPlacementPreview) {
        val pageId = preview.pageId
        val startPosition = preview.startPosition
        val orderedSelectedIds = orderedBulkSelectedItemIds()
        var placedCount = 0
        var skippedCount = 0
        var warningCount = preview.skippedLines.size
        val result = updateItemsJsonMetadata { itemsArray ->
            val itemById = mutableMapOf<String, org.json.JSONObject>()
            val occupiedPositions = mutableSetOf<Int>()
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                val itemId = item.optString("id").trim()
                if (itemId.isNotBlank()) itemById[itemId] = item
                val placements = item.optJSONArray("placements") ?: continue
                for (placementIndex in 0 until placements.length()) {
                    val placement = placements.optJSONObject(placementIndex) ?: continue
                    if (placement.optString("pageId").trim() == pageId &&
                        placement.optInt("position5x5", 0) in 1..25
                    ) {
                        occupiedPositions += placement.optInt("position5x5", 0)
                    }
                }
            }
            var nextPosition = startPosition
            orderedSelectedIds.forEach { itemId ->
                val item = itemById[itemId]
                if (item == null || itemAlreadyPlacedOnPage(item, pageId)) {
                    skippedCount += 1
                    return@forEach
                }
                while (nextPosition <= 25 && nextPosition in occupiedPositions) {
                    warningCount += 1
                    nextPosition += 1
                }
                if (nextPosition > 25) {
                    skippedCount += 1
                    return@forEach
                }
                val placements = item.optJSONArray("placements") ?: org.json.JSONArray()
                placements.put(org.json.JSONObject().put("pageId", pageId).put("position5x5", nextPosition))
                item.put("placements", placements)
                occupiedPositions += nextPosition
                nextPosition += 1
                placedCount += 1
            }
            AacMetadataWriteResult.Success
        }
        if (result == AacMetadataWriteResult.Success) {
            editPlacementPageId.setText(pageId)
            txtStatus.text = t("screen.pack.96732586d4aa", "p0" to (placedCount), "p1" to (skippedCount), "p2" to (warningCount))
            refreshLocalAacOverview()
        } else {
            txtStatus.text = t("screen.pack.c5e1937d7ee4")
        }
    }

    private fun itemAlreadyPlacedOnPage(item: org.json.JSONObject, pageId: String): Boolean {
        val placements = item.optJSONArray("placements") ?: return false
        for (index in 0 until placements.length()) {
            val placement = placements.optJSONObject(index) ?: continue
            if (placement.optString("pageId").trim() == pageId && !placement.optBoolean("generated", false)) {
                return true
            }
        }
        return false
    }

    private fun bindAacListIconPreview(preview: ImageView, item: AacListItem) {
        val imageFile = AacStoragePaths.resolveIconFile(this, item.imagePath, item.iconSource)
        if (imageFile?.isFile != true) {
            preview.setImageDrawable(null)
            return
        }
        val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
        if (bitmap == null) {
            preview.setImageDrawable(null)
        } else {
            preview.setImageBitmap(bitmap)
        }
    }

    private fun buildAacItemListMessage(message: String): TextView {
        return TextView(this).apply {
            text = message
            setTextColor(0xFFB8C0C8.toInt())
            textSize = 15f
            setPadding(0, 4.dp(), 0, 8.dp())
        }
    }

    private fun loadAacItemIntoEditor(itemId: String) {
        val itemsText = runCatching {
            AacStoragePaths.getAacItemsFile(this)?.let { com.rehab2.aac.AacCatalogueEdit(it).text }
        }.getOrNull()
        val item = currentItemsArray(itemsText)?.let { findItemById(it, itemId) }
        if (item == null) {
            txtStatus.text = t("screen.pack.e1d2b0e63274", "p0" to (itemId))
            return
        }

        loadedEditorItem = item.toString()
        editAacItemId.setText(item.optString("id").trim())
        loadingEditorText = true
        editAacLabelSl.setText(storedItemLabel(item, "sl"))
        editAacLabelUk.setText(storedItemLabel(item, "uk"))
        editAacLabelEn.setText(storedItemLabel(item, "en"))
        additionalLabelFields.clear()
        additionalLabelHost.removeAllViews()
        val baseLanguage = item.optString("baseLanguage").ifBlank { "sl" }
        val labelLanguages = item.optJSONObject("labelByLanguage")?.keys()?.asSequence()?.toList().orEmpty()
        (com.rehab2.settings.L10n.supported() + labelLanguages + baseLanguage).distinct().forEach { language ->
            ensureEditorLabelField(language)?.setText(storedItemLabel(item, language))
        }
        editorSpeechDraft = com.rehab2.aac.AacEditorStorage.draftSpeechTexts(item)
        editorSpeechLanguage = baseLanguage
        editAacBaseLanguage.setText(baseLanguage)
        editAacActiveLanguages.setText(
            stringArrayValues(item.optJSONArray("activeLanguages"))
                .ifEmpty { listOf(baseLanguage) }
                .take(3)
                .joinToString(",")
        )
        editAacSpeechText.setText(editorSpeechDraft.optString(baseLanguage))
        loadingEditorText = false
        editorOriginalQuestionText = formatQuestionByLanguageForEditor(item)
        editAacQuestionByLanguage.setText(editorOriginalQuestionText)
        val iconSource = itemIconSource(item)
        val imagePath = item.optString("imagePath")
            .ifBlank { item.optString("image_path") }
            .ifBlank { item.optString("icon") }
        editAacIconSource.setText(iconSource.name)
        editAacImagePath.setText(imagePath)
        editAacCategoryId.setText(item.optString("categoryId"))
        checkAacAddsToSentence.isChecked = item.optBoolean("addsToSentence", true)
        checkAacSpeaksImmediately.isChecked = item.optBoolean("speaksImmediately", true)
        checkAacOpensSubicons.isChecked = item.optBoolean("opensSubicons", false)
        loadLearningRepresentationChecks(item.optJSONArray("learningRepresentations"))
        val fixedTopRowPosition = itemFixedTopRowPosition(item)
        if (fixedTopRowPosition != null) {
            editFixedTopRowItemId.setText(itemId)
            editFixedTopRowPosition.setText(fixedTopRowPosition.toString())
        } else {
            editFixedTopRowItemId.setText(itemId)
            editFixedTopRowPosition.setText("")
        }
        updateAacImagePreview(imagePath, iconSource)
        renderAacItemUsageInspector(item)
        txtStatus.text = t("screen.pack.7e5e6246aed3", "p0" to (itemId))
    }

    private fun loadLearningRepresentationChecks(array: org.json.JSONArray?) {
        val modes = mutableSetOf<String>()
        if (array != null) {
            for (index in 0 until array.length()) {
                val mode = array.optJSONObject(index)?.optString("mode")?.trim().orEmpty()
                if (mode.isNotBlank()) modes += mode
            }
        }
        checkLearningImageText.isChecked = modes.isEmpty() || "image_text" in modes
        checkLearningImageOnly.isChecked = "image_only" in modes
        checkLearningTextOnly.isChecked = "text_only" in modes
    }

    private fun renderAacItemUsageInspector(item: org.json.JSONObject) {
        aacItemUsageInspectorActions.removeAllViews()
        val itemId = item.optString("id").trim()
        if (itemId.isBlank()) {
            aacItemUsageInspectorActions.addView(buildAacItemListMessage(t("screen.pack.18a4b9413d97")))
            return
        }
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val usage = buildAacItemUsage(item, currentItemsArray(itemsText))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF26323D.toInt())
            setPadding(18.dp(), 16.dp(), 18.dp(), 16.dp())
        }
        card.addView(TextView(this).apply {
            text = t("screen.pack.9395873504d3")
            textSize = 19f
            setTextColor(0xFFF4F7FA.toInt())
        })
        card.addView(TextView(this).apply {
            text = buildString {
                append(t("screen.pack.f69dae6f1f31", "p0" to (usage.label.ifBlank { usage.itemId }), "p1" to (usage.iconSource.name)))
                append(t("screen.pack.106c2c777735", "p0" to (usage.translatedLanguages.joinToString(", ").ifBlank { t("screen.pack.c5ae294e785a") })))
                append(t("screen.pack.f880f0217d60", "p0" to (usage.missingLanguages.joinToString(", ").ifBlank { t("screen.pack.80352a970571") })))
                append(t("screen.pack.03b9e64f2609", "p0" to (if (usage.hasQuestion) t("screen.pack.9f06e9b6406e") else t("screen.pack.d1bf24d7a727"))))
                append(t("screen.pack.dacf08fbc9d7", "p0" to (usage.fixedTopRowPosition?.let { "F$it" } ?: t("screen.pack.96bc992e7096"))))
            }
            textSize = 16f
            setTextColor(0xFFB8C0C8.toInt())
            setPadding(0, 8.dp(), 0, 12.dp())
        })
        addUsageSection(
            card = card,
            title = t("screen.pack.329126a21cc2", "p0" to (usage.pageUsages.size)),
            emptyText = t("screen.pack.449c5f438df2"),
            rows = usage.pageUsages.map { page ->
                UsageNavigationRow(
                    label = t("screen.pack.b41b91d83fba", "p0" to (page.pageTitle), "p1" to (page.pageId), "p2" to (page.position5x5)),
                    action = { openPageInEditor(page.pageId, page.pageTitle) }
                )
            }
        )
        addUsageSection(
            card = card,
            title = t("screen.pack.e2346df9a9d8", "p0" to (usage.parentItems.size)),
            emptyText = t("screen.pack.d0f8d7537d4f"),
            rows = usage.parentItems.map { parent ->
                UsageNavigationRow(
                    label = "${parent.label.ifBlank { parent.itemId }} (${parent.itemId})",
                    action = { loadAacItemIntoEditor(parent.itemId) }
                )
            }
        )
        addUsageSection(
            card = card,
            title = t("screen.pack.1ff5ad81916c", "p0" to (usage.childItems.size)),
            emptyText = t("screen.pack.f209cf1e5f37"),
            rows = usage.childItems.map { child ->
                UsageNavigationRow(
                    label = "${child.label.ifBlank { child.itemId }} (${child.itemId})",
                    action = { loadAacItemIntoEditor(child.itemId) }
                )
            }
        )
        aacItemUsageInspectorActions.addView(card)
    }

    private fun addUsageSection(
        card: LinearLayout,
        title: String,
        emptyText: String,
        rows: List<UsageNavigationRow>
    ) {
        card.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(0, 10.dp(), 0, 6.dp())
        })
        if (rows.isEmpty()) {
            card.addView(TextView(this).apply {
                text = emptyText
                textSize = 14f
                setTextColor(0xFF9CA8B5.toInt())
            })
            return
        }
        rows.forEach { row ->
            card.addView(Button(this).apply {
                text = row.label
                setAllCaps(false)
                textSize = 17f
                setTextColor(0xFFF4F7FA.toInt())
                backgroundTintList = ColorStateList.valueOf(0xFF1E252C.toInt())
                setOnClickListener { row.action() }
            })
        }
    }

    private fun buildAacItemUsage(
        item: org.json.JSONObject,
        itemsArray: org.json.JSONArray?
    ): AacItemUsage {
        val itemId = item.optString("id").trim()
        val pageTitles = loadPatientPages().associate { page -> page.pageId to page.pageTitle }
        val translatedLanguages = storedTextLanguages(item)
        val activeLanguages = loadAacActiveLanguages()
        val missingLanguages = activeLanguages.filterNot { language -> language in translatedLanguages }
        val pageUsages = item.optJSONArray("placements")?.let { placements ->
            buildList {
                for (index in 0 until placements.length()) {
                    val placement = placements.optJSONObject(index) ?: continue
                    if (placement.optBoolean("generated", false)) continue
                    val pageId = placement.optString("pageId").trim()
                    val position = placement.optInt("position5x5", 0)
                    if (isSafePatientPageId(pageId) && position in 1..25) {
                        add(
                            AacItemPageUsage(
                                pageId = pageId,
                                pageTitle = pageTitles[pageId] ?: pageId,
                                position5x5 = position
                            )
                        )
                    }
                }
            }
        }.orEmpty()
        val children = stringArrayValues(item.optJSONArray("children"))
        val parentIdsFromItem = buildList {
            addAll(stringArrayValues(item.optJSONArray("visibleUnderIds")))
            addAll(stringArrayValues(item.optJSONArray("parentIds")))
            item.optString("parentId").trim().takeIf { it.isNotBlank() }?.let { add(it) }
        }
        val parents = mutableMapOf<String, UsageItemRef>()
        val childItems = mutableMapOf<String, UsageItemRef>()
        if (itemsArray != null) {
            for (index in 0 until itemsArray.length()) {
                val other = itemsArray.optJSONObject(index) ?: continue
                val otherId = other.optString("id").trim()
                if (otherId.isBlank()) continue
                if (otherId in children) {
                    childItems[otherId] = UsageItemRef(otherId, itemLabel(other))
                }
                if (itemId in stringArrayValues(other.optJSONArray("children")) || otherId in parentIdsFromItem) {
                    parents[otherId] = UsageItemRef(otherId, itemLabel(other))
                }
            }
        }
        return AacItemUsage(
            itemId = itemId,
            label = itemLabel(item),
            iconSource = itemIconSource(item),
            pageUsages = pageUsages.sortedWith(compareBy<AacItemPageUsage> { it.pageTitle }.thenBy { it.position5x5 }),
            parentItems = parents.values.sortedBy { it.label.ifBlank { it.itemId }.lowercase(Locale.ROOT) },
            childItems = childItems.values.sortedBy { it.label.ifBlank { it.itemId }.lowercase(Locale.ROOT) },
            fixedTopRowPosition = itemFixedTopRowPosition(item),
            translatedLanguages = translatedLanguages.sorted(),
            missingLanguages = missingLanguages,
            hasQuestion = itemHasQuestion(item)
        )
    }

    private fun storedTextLanguages(item: org.json.JSONObject): Set<String> {
        val languages = mutableSetOf<String>()
        listOf("labelByLanguage", "speechTextByLanguage").forEach { key ->
            val values = item.optJSONObject(key) ?: return@forEach
            val keys = values.keys()
            while (keys.hasNext()) {
                val language = keys.next().trim().lowercase(Locale.ROOT)
                if (language.isNotBlank() && values.optString(language).isNotBlank()) {
                    languages += language
                }
            }
        }
        if (item.optString("labelSl").isNotBlank() || item.optString("speechText").isNotBlank() || item.optString("speakTextSl").isNotBlank()) languages += "sl"
        if (item.optString("labelUk").isNotBlank() || item.optString("speakTextUk").isNotBlank() || item.optString("speechTextUk").isNotBlank()) languages += "uk"
        if (item.optString("labelEn").isNotBlank() || item.optString("speakTextEn").isNotBlank() || item.optString("speechTextEn").isNotBlank()) languages += "en"
        return languages
    }

    private fun itemHasQuestion(item: org.json.JSONObject): Boolean {
        val questionByLanguage = item.optJSONObject("questionByLanguage")
        if (questionByLanguage != null) {
            val keys = questionByLanguage.keys()
            while (keys.hasNext()) {
                if (questionByLanguage.optString(keys.next()).trim().isNotBlank()) {
                    return true
                }
            }
        }
        return item.optString("questionSl").isNotBlank() || item.optString("questionUk").isNotBlank()
    }

    private fun itemLanguageText(item: org.json.JSONObject, objectKey: String, languageCode: String): String {
        return item.optJSONObject(objectKey)
            ?.optString(languageCode.trim().lowercase(Locale.ROOT))
            ?.trim()
            .orEmpty()
    }

    private fun refreshAacLanguageManagerStatus() {
        val activeLanguages = loadAacActiveLanguages()
        val baseLanguage = loadAacBaseLanguage()
        txtAacLanguageManagerStatus.text = buildString {
            append(t("screen.pack.3f6f075151a3", "p0" to (activeLanguages.joinToString(", "))))
            append(t("screen.pack.8af5f4deb4eb", "p0" to (baseLanguage)))
            AacStoredTranslationCache.readLastPretranslationResult(this@AacPackSettingsActivity)?.let { result ->
                append(t("screen.pack.105ba093383d", "p0" to (result.languageCode), "p1" to (result.missingCount), "p2" to (result.translatedCount), "p3" to (result.failedCount)))
            }
            append(t("screen.pack.f2d87b57cf72"))
        }
        editAacActiveLanguages.setText(activeLanguages.joinToString(","))
        if (editAacBaseLanguage.text.isNullOrBlank()) {
            editAacBaseLanguage.setText(baseLanguage)
        }
    }

    private fun addAacActiveLanguage() {
        val newLanguage = normalizeAacLanguageCode(editAacLanguageCode.text.toString())
        if (newLanguage == null) {
            txtStatus.text = t("screen.pack.6b41e48fae69")
            return
        }
        val activeLanguages = loadAacActiveLanguages()
        if (newLanguage in activeLanguages) {
            txtStatus.text = t("screen.pack.c6501ee64d48", "p0" to (newLanguage))
            return
        }
        if (activeLanguages.size < 3) {
            saveAacActiveLanguages(activeLanguages + newLanguage)
            txtStatus.text = t("screen.pack.c9ff17e39289", "p0" to (newLanguage))
            refreshAacLanguageManagerStatus()
            return
        }
        showReplaceActiveLanguageDialog(activeLanguages, newLanguage)
    }

    private fun showReplaceActiveLanguageDialog(activeLanguages: List<String>, newLanguage: String) {
        val baseLanguage = loadAacBaseLanguage()
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.005bea0425aa"))
            .setMessage(t("screen.pack.1eaaaae959aa"))
            .setItems(activeLanguages.toTypedArray()) { _, index ->
                val replacedLanguage = activeLanguages[index]
                if (replacedLanguage == baseLanguage) {
                    txtStatus.text = t("screen.pack.8e2d10f7dd57", "p0" to (baseLanguage))
                    return@setItems
                }
                val updatedLanguages = activeLanguages.toMutableList()
                updatedLanguages[index] = newLanguage
                saveAacActiveLanguages(updatedLanguages.distinct().take(3))
                txtStatus.text = t("screen.pack.41a9a76886e9", "p0" to (replacedLanguage), "p1" to (newLanguage))
                refreshAacLanguageManagerStatus()
            }
            .setNegativeButton(t("screen.pack.1703e4bf314e"), null)
            .show()
    }

    private fun setAacBaseLanguage() {
        val language = normalizeAacLanguageCode(editAacLanguageCode.text.toString())
            ?: normalizeAacLanguageCode(editAacBaseLanguage.text.toString())
        if (language == null) {
            txtStatus.text = t("screen.pack.34bd3333009c")
            return
        }
        val activeLanguages = loadAacActiveLanguages()
        if (language !in activeLanguages) {
            txtStatus.text = t("screen.pack.f118fffb1b79", "p0" to (language))
            return
        }
        getSharedPreferences(AAC_LANGUAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AAC_BASE_LANGUAGE, language)
            .apply()
        editAacBaseLanguage.setText(language)
        txtStatus.text = t("screen.pack.a1798bb53205", "p0" to (language))
        refreshAacLanguageManagerStatus()
    }

    private fun loadAacActiveLanguages(): List<String> {
        val raw = getSharedPreferences(AAC_LANGUAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AAC_ACTIVE_LANGUAGES, null)
        return raw
            ?.split(',', ';', ' ')
            ?.mapNotNull(::normalizeAacLanguageCode)
            ?.distinct()
            ?.take(3)
            ?.takeIf { it.isNotEmpty() }
            ?: listOf("sl", "uk", "en")
    }

    private fun loadAacBaseLanguage(): String {
        val saved = getSharedPreferences(AAC_LANGUAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AAC_BASE_LANGUAGE, null)
        val activeLanguages = loadAacActiveLanguages()
        return normalizeAacLanguageCode(saved)
            ?.takeIf { it in activeLanguages }
            ?: activeLanguages.firstOrNull()
            ?: "sl"
    }

    private fun saveAacActiveLanguages(languages: List<String>) {
        val cleanLanguages = languages.mapNotNull(::normalizeAacLanguageCode).distinct().take(3).ifEmpty { listOf("sl") }
        val baseLanguage = loadAacBaseLanguage()
        val safeLanguages = if (baseLanguage in cleanLanguages) cleanLanguages else (listOf(baseLanguage) + cleanLanguages).distinct().take(3)
        getSharedPreferences(AAC_LANGUAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AAC_ACTIVE_LANGUAGES, safeLanguages.joinToString(","))
            .apply()
        val runtimePrefs = getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        val activeSpeechLanguage = runtimePrefs.getString(PREF_ACTIVE_SPEECH_LANGUAGE, "sl").orEmpty()
        runtimePrefs.edit()
            .putString(PREF_PATIENT_LANGUAGE_1, safeLanguages.getOrElse(0) { "sl" })
            .putString(PREF_PATIENT_LANGUAGE_2, safeLanguages.getOrElse(1) { safeLanguages.first() })
            .putString(PREF_PATIENT_LANGUAGE_3, safeLanguages.getOrElse(2) { safeLanguages.last() })
            .putString(
                PREF_ACTIVE_SPEECH_LANGUAGE,
                normalizeAacLanguageCode(activeSpeechLanguage)?.takeIf { it in safeLanguages } ?: safeLanguages.first()
            )
            .apply()
    }

    private fun normalizeAacLanguageCode(rawValue: String?): String? {
        val value = rawValue?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return value.takeIf { it.matches(Regex("[a-z]{2,5}(-[a-z0-9]{2,8}){0,3}")) }
    }

    private fun buildSourceActivationStatus(): String {
        val activeSources = loadActiveLibrarySources()
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText)
        return buildString {
            append(t("screen.pack.83fc3eb5f56b"))
            append(t("screen.pack.9aee389c4342"))
            LibraryIconSource.values().forEach { source ->
                val generatedCount = countGeneratedLibraryPlacements(itemsArray, source)
                val pageCount = generatedLibraryPageIds(itemsArray, source).size
                val activeText = if (source in activeSources) t("screen.pack.9e08ccb72426") else t("screen.pack.d204ec51deb3")
                append(t("screen.pack.28fa5dc9c6b8", "p0" to (t(source.labelKey)), "p1" to (activeText), "p2" to (pageCount), "p3" to (generatedCount)))
            }
            append(t("screen.pack.6a55d3911347"))
        }.trimEnd()
    }

    private fun setLibrarySourceActive(source: LibraryIconSource, active: Boolean) {
        val result = if (active) {
            regenerateLibraryPlacements(source)
        } else {
            removeGeneratedLibraryPlacements(source)
        }
        when (result) {
            AacMetadataWriteResult.Success -> {
                updateActiveLibrarySource(source, active)
                txtStatus.text = if (active) {
                    t("screen.pack.41f52e4a737a", "p0" to (t(source.labelKey)))
                } else {
                    t("screen.pack.bd1cead21fbe", "p0" to (t(source.labelKey)))
                }
                refreshLocalAacOverview()
            }
            AacMetadataWriteResult.ItemNotFound -> {
                txtStatus.text = t("screen.pack.82dd44bc5d59", "p0" to (t(source.labelKey)))
            }
            AacMetadataWriteResult.WriteFailed -> {
                txtStatus.text = t("screen.pack.79e8cde7a4a1", "p0" to (t(source.labelKey)))
            }
        }
    }

    private fun regenerateLibraryPlacements(source: LibraryIconSource): AacMetadataWriteResult {
        return updateItemsJsonMetadata { itemsArray ->
            val candidates = libraryCandidates(itemsArray, source)
            if (candidates.isEmpty()) {
                return@updateItemsJsonMetadata AacMetadataWriteResult.ItemNotFound
            }
            removeGeneratedLibraryPlacementsFromArray(itemsArray, source)
            candidates.forEachIndexed { index, item ->
                val pageIndex = index / LIBRARY_PAGE_SIZE + 1
                val position = index % LIBRARY_PAGE_SIZE + 1
                val pageId = "library_${source.key}_$pageIndex"
                val placements = item.optJSONArray("placements") ?: org.json.JSONArray()
                placements.put(
                    org.json.JSONObject()
                        .put("pageId", pageId)
                        .put("position5x5", position)
                        .put("generated", true)
                        .put("placementSource", LIBRARY_PLACEMENT_SOURCE)
                )
                item.put("placements", placements)
            }
            AacMetadataWriteResult.Success
        }
    }

    private fun removeGeneratedLibraryPlacements(source: LibraryIconSource): AacMetadataWriteResult {
        return updateItemsJsonMetadata { itemsArray ->
            removeGeneratedLibraryPlacementsFromArray(itemsArray, source)
            AacMetadataWriteResult.Success
        }
    }

    private fun removeGeneratedLibraryPlacementsFromArray(itemsArray: org.json.JSONArray, source: LibraryIconSource) {
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val placements = item.optJSONArray("placements") ?: continue
            val preservedPlacements = org.json.JSONArray()
            for (placementIndex in 0 until placements.length()) {
                val placement = placements.optJSONObject(placementIndex) ?: continue
                if (!isGeneratedLibraryPlacementForSource(placement, source)) {
                    preservedPlacements.put(placement)
                }
            }
            if (preservedPlacements.length() > 0) {
                item.put("placements", preservedPlacements)
            } else {
                item.remove("placements")
            }
        }
    }

    private fun libraryCandidates(itemsArray: org.json.JSONArray, source: LibraryIconSource): List<org.json.JSONObject> {
        return buildList {
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                if (source.matches(itemIconSource(item))) {
                    add(item)
                }
            }
        }.sortedWith(
            compareBy<org.json.JSONObject> { itemLabel(it).ifBlank { it.optString("id") }.lowercase(Locale.ROOT) }
                .thenBy { it.optString("id") }
        )
    }

    private fun countGeneratedLibraryPlacements(itemsArray: org.json.JSONArray?, source: LibraryIconSource): Int {
        if (itemsArray == null) return 0
        var count = 0
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val placements = item.optJSONArray("placements") ?: continue
            for (placementIndex in 0 until placements.length()) {
                val placement = placements.optJSONObject(placementIndex) ?: continue
                if (isGeneratedLibraryPlacementForSource(placement, source)) {
                    count += 1
                }
            }
        }
        return count
    }

    private fun generatedLibraryPageIds(itemsArray: org.json.JSONArray?, source: LibraryIconSource): Set<String> {
        if (itemsArray == null) return emptySet()
        return buildSet {
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                val placements = item.optJSONArray("placements") ?: continue
                for (placementIndex in 0 until placements.length()) {
                    val placement = placements.optJSONObject(placementIndex) ?: continue
                    if (isGeneratedLibraryPlacementForSource(placement, source)) {
                        val pageId = placement.optString("pageId").trim()
                        if (pageId.isNotBlank()) add(pageId)
                    }
                }
            }
        }
    }

    private fun isGeneratedLibraryPlacementForSource(
        placement: org.json.JSONObject,
        source: LibraryIconSource
    ): Boolean {
        val pageId = placement.optString("pageId").trim()
        return placement.optBoolean("generated", false) &&
            placement.optString("placementSource").trim() == LIBRARY_PLACEMENT_SOURCE &&
            pageId.startsWith("library_${source.key}_")
    }

    private fun loadActiveLibrarySources(): Set<LibraryIconSource> {
        val rawSources = getSharedPreferences(SOURCE_ACTIVATION_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_LIBRARY_SOURCES, "")
            .orEmpty()
        return rawSources.split(',')
            .mapNotNull { raw -> LibraryIconSource.fromKey(raw.trim()) }
            .toSet()
    }

    private fun updateActiveLibrarySource(source: LibraryIconSource, active: Boolean) {
        val updatedSources = loadActiveLibrarySources().toMutableSet()
        if (active) {
            updatedSources += source
        } else {
            updatedSources -= source
        }
        getSharedPreferences(SOURCE_ACTIVATION_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_LIBRARY_SOURCES, updatedSources.joinToString(",") { it.key })
            .apply()
    }

    private fun buildPlacementStatus(items: List<AacListItem>): String {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        return buildString {
            append(t("screen.pack.870a2a95343b"))
            append(t("screen.pack.93f819b01c7c"))
            val placementLines = currentItemsArray(itemsText)
                ?.let { array ->
                    buildList {
                        for (index in 0 until array.length()) {
                            val item = array.optJSONObject(index) ?: continue
                            val itemId = item.optString("id").trim()
                            val placements = item.optJSONArray("placements") ?: continue
                            for (placementIndex in 0 until placements.length()) {
                                val placement = placements.optJSONObject(placementIndex) ?: continue
                                val pageId = placement.optString("pageId").trim()
                                val position = placement.optInt("position5x5", 0)
                                if (itemId.isNotBlank() && pageId.isNotBlank() && position in 1..25) {
                                    add("- $itemId -> $pageId / $position")
                                }
                            }
                        }
                    }
                }
                .orEmpty()
            if (placementLines.isEmpty()) {
                append(t("screen.pack.3d61983d0e7f"))
            } else {
                placementLines.take(20).forEach { append("$it\n") }
                val remaining = placementLines.size - 20
                if (remaining > 0) append(t("screen.pack.5a8e648efee4", "p0" to (remaining)))
            }
            if (items.isEmpty()) {
                append(t("screen.pack.e50c454e36f6"))
            }
        }.trimEnd()
    }

    private fun buildPatientPagesStatus(): String {
        val pages = loadPatientPages()
        val defaultPageId = defaultPatientPageId()
        val itemCounts = patientPageItemCounts()
        return buildString {
            append(t("screen.pack.38333e7decca"))
            append(t("screen.pack.5d9ed099f5bf"))
            append(t("screen.pack.bee03aa9c7f3"))
            if (defaultPageId.isBlank()) {
                append(t("screen.pack.137aea4aa0c1"))
            } else {
                append(t("screen.pack.c39cbea8ca8f", "p0" to (defaultPageId)))
            }
            if (pages.isEmpty()) {
                append(t("screen.pack.6a21457abfcb"))
            } else {
                pages.forEach { page ->
                    val marker = if (page.pageId == defaultPageId) t("screen.pack.26051b3ad19b") else ""
                    val count = itemCounts[page.pageId] ?: 0
                    append(t("screen.pack.0013efe82896", "p0" to (page.pageTitle), "p1" to (page.pageId), "p2" to (count), "p3" to (marker)))
                }
            }
        }.trimEnd()
    }

    private fun renderPatientPageBrowser() {
        patientPageActions.removeAllViews()
        val pages = loadPatientPages()
        val itemCounts = patientPageItemCounts()
        val fixedRowCount = fixedTopRowCellItems().size
        val defaultPageId = defaultPatientPageId()
        val selectedPageId = selectedPlacementPageId()
        if (pages.isEmpty()) {
            patientPageActions.addView(buildAacItemListMessage(t("screen.pack.be0b30cc01f9")))
            return
        }
        pages.forEach { page ->
            val button = Button(this).apply {
                val marker = if (page.pageId == defaultPageId) t("screen.pack.56f0beada76a") else ""
                text = t("screen.pack.fb193847c574", "p0" to (page.pageTitle), "p1" to (page.pageId), "p2" to (itemCounts[page.pageId] ?: 0), "p3" to (fixedRowCount), "p4" to (marker))
                setAllCaps(false)
                textSize = 17f
                setTextColor(0xFFF4F7FA.toInt())
                setBackgroundColor(
                    when (page.pageId) {
                        selectedPageId -> 0xFF214A78.toInt()
                        defaultPageId -> 0xFF2F5F9E.toInt()
                        else -> 0xFF34414D.toInt()
                    }
                )
                setPadding(18.dp(), 10.dp(), 18.dp(), 10.dp())
                setOnClickListener {
                    editPatientPageId.setText(page.pageId)
                    editPatientPageTitle.setText(page.pageTitle)
                    editPlacementPageId.setText(page.pageId)
                    previewPageStack.clear()
                    previewPageStack += page.pageId
                    txtStatus.text = t("screen.pack.054c3f82af08", "p0" to (page.pageTitle), "p1" to (page.pageId))
                    renderPageWorkspace()
                    renderPlacementGrid()
                    renderPatientFlowPreview()
                }
            }
            patientPageActions.addView(
                button,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    96.dp()
                ).apply {
                    bottomMargin = 10.dp()
                }
            )
        }
    }

    private fun patientPageItemCounts(): Map<String, Int> {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText) ?: return emptyMap()
        val counts = mutableMapOf<String, Int>()
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val placements = item.optJSONArray("placements") ?: continue
            for (placementIndex in 0 until placements.length()) {
                val placement = placements.optJSONObject(placementIndex) ?: continue
                val pageId = placement.optString("pageId").trim()
                val position = placement.optInt("position5x5", 0)
                if (isSafePatientPageId(pageId) && position in 1..25) {
                    counts[pageId] = (counts[pageId] ?: 0) + 1
                }
            }
        }
        return counts
    }

    private fun renderPlacementGrid() {
        placementGridActions.removeAllViews()
        val pageId = selectedPlacementPageId()
        if (!isSafePatientPageId(pageId)) {
            placementGridActions.addView(buildAacItemListMessage(t("screen.pack.a276dea04eea")))
            return
        }
        val pageTitle = loadPatientPages()
            .firstOrNull { it.pageId == pageId }
            ?.pageTitle
            ?: pageId
        val placedItems = pageCellItems(pageId)
        placementGridActions.addView(
            buildAacItemListMessage(t("screen.pack.de3ae83cacee", "p0" to (pageTitle), "p1" to (pageId)))
        )
        placementGridActions.addView(buildPlacementGridHeading(t("screen.pack.56261b81750a")))
        placementGridActions.addView(buildPatientDesignerFixedRow())
        placementGridActions.addView(buildPlacementGridHeading(t("screen.pack.759bc8b46897")))
        for (rowIndex in 0 until 5) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (columnIndex in 0 until 5) {
                val position = rowIndex * 5 + columnIndex + 1
                val cellItem = placedItems[position]
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(5.dp(), 5.dp(), 5.dp(), 5.dp())
                    setBackgroundColor(placementCellBackground(cellItem))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        editPlacementPageId.setText(pageId)
                        editPlacementPosition5x5.setText(position.toString())
                        if (cellItem == null) {
                            showPlacementCellItemChooser(pageId, position, null)
                        } else if (cellItem.isFixedTopRowCell) {
                            loadAacItemIntoEditor(cellItem.itemId)
                        } else {
                            loadAacItemIntoEditor(cellItem.itemId)
                        }
                    }
                    setOnLongClickListener {
                        editPlacementPageId.setText(pageId)
                        editPlacementPosition5x5.setText(position.toString())
                        if (cellItem == null) {
                            showPlacementCellItemChooser(pageId, position, null)
                        } else if (cellItem.isFixedTopRowCell) {
                            showFixedPlacementCellActions(position, cellItem)
                        } else {
                            showPlacementCellActions(pageId, position, cellItem)
                        }
                        true
                    }
                }
                val image = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    setBackgroundColor(0xFF172029.toInt())
                    setPadding(4.dp(), 4.dp(), 4.dp(), 4.dp())
                }
                val label = TextView(this).apply {
                    text = placementCellLabel(position, cellItem)
                    gravity = Gravity.CENTER
                    maxLines = 4
                    textSize = 13f
                    setTextColor(if (cellItem == null) 0xFF7F8A96.toInt() else 0xFFF4F7FA.toInt())
                }
                if (cellItem != null) {
                    bindPlacementCellIconPreview(image, cellItem)
                    cell.addView(
                        image,
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            52.dp()
                        )
                    )
                }
                cell.addView(
                    label,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                    )
                )
                row.addView(
                    cell,
                    LinearLayout.LayoutParams(
                        0,
                        104.dp(),
                        1f
                    ).apply {
                        marginEnd = if (columnIndex < 4) 6.dp() else 0
                    }
                )
            }
            placementGridActions.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 6.dp()
                }
            )
        }
    }

    private fun buildPlacementGridHeading(textValue: String): TextView {
        return TextView(this).apply {
            text = textValue
            textSize = 17f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(0, 12.dp(), 0, 8.dp())
        }
    }

    private fun buildPatientDesignerFixedRow(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val fixedCells = fixedTopRowCellItems()
        for (position in 1..5) {
            val cellItem = fixedCells[position]
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(6.dp(), 6.dp(), 6.dp(), 6.dp())
                setBackgroundColor(if (cellItem == null) 0xFF172029.toInt() else 0xFF214A78.toInt())
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    editFixedTopRowPosition.setText(position.toString())
                    if (cellItem == null) {
                        showFixedPlacementCellItemChooser(position, null)
                    } else {
                        loadAacItemIntoEditor(cellItem.itemId)
                    }
                }
                setOnLongClickListener {
                    editFixedTopRowPosition.setText(position.toString())
                    if (cellItem == null) {
                        showFixedPlacementCellItemChooser(position, null)
                    } else {
                        showFixedPlacementCellActions(position, cellItem)
                    }
                    true
                }
            }
            val image = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setBackgroundColor(0xFF172029.toInt())
                setPadding(4.dp(), 4.dp(), 4.dp(), 4.dp())
            }
            val label = TextView(this).apply {
                text = cellItem?.let { item ->
                    "F$position\n${item.label.ifBlank { item.itemId }}"
                } ?: t("screen.pack.5ca242a33922", "p0" to (position))
                gravity = Gravity.CENTER
                maxLines = 3
                textSize = 13f
                setTextColor(if (cellItem == null) 0xFF9CA8B5.toInt() else 0xFFF4F7FA.toInt())
            }
            if (cellItem != null) {
                bindPlacementCellIconPreview(image, cellItem)
                cell.addView(
                    image,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        54.dp()
                    )
                )
            }
            cell.addView(
                label,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )
            row.addView(
                cell,
                LinearLayout.LayoutParams(
                    0,
                    116.dp(),
                    1f
                ).apply {
                    marginEnd = if (position < 5) 4.dp() else 0
                }
            )
        }
        return row
    }

    private fun placementCellBackground(cellItem: PlacementCellItem?): Int {
        return when {
            cellItem == null -> 0xFF172029.toInt()
            placementCellHasProblem(cellItem) -> 0xFF604B24.toInt()
            cellItem.isFixedTopRowCell -> 0xFF214A78.toInt()
            else -> 0xFF34414D.toInt()
        }
    }

    private fun placementCellLabel(position: Int, cellItem: PlacementCellItem?): String {
        if (cellItem == null) {
            return t("screen.pack.5185aeb9792c", "p0" to (position))
        }
        return buildString {
            append(cellItem.label.ifBlank { cellItem.itemId })
            cellItem.fixedTopRowPosition?.let { fixedPosition ->
                append("\nF$fixedPosition")
            }
            if (placementCellHasProblem(cellItem)) {
                append(t("screen.pack.1bec1cd67cb5"))
            }
        }
    }

    private fun placementCellHasProblem(cellItem: PlacementCellItem): Boolean {
        return cellItem.translationStatus == ItemTranslationStatus.MISSING || placementCellMissingImage(cellItem)
    }

    private fun placementCellMissingImage(cellItem: PlacementCellItem): Boolean {
        return cellItem.imagePath.isNotBlank() &&
            cellItem.iconSource != IconSource.SYSTEM &&
            AacStoragePaths.resolveIconFile(this, cellItem.imagePath, cellItem.iconSource)?.isFile != true
    }

    private fun renderPageWorkspace() {
        pageWorkspaceActions.removeAllViews()
        val pageId = selectedPlacementPageId()
        if (!isSafePatientPageId(pageId)) {
            pageWorkspaceActions.addView(buildAacItemListMessage(t("screen.pack.c3059c0b030a")))
            return
        }
        val pageTitle = loadPatientPages().firstOrNull { it.pageId == pageId }?.pageTitle ?: pageId
        val cells = pageCellItems(pageId)
        val diagnostics = pageWorkspaceDiagnostics(pageId, cells)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF26323D.toInt())
            setPadding(18.dp(), 16.dp(), 18.dp(), 16.dp())
        }
        card.addView(TextView(this).apply {
            text = t("screen.pack.bac38cd5396a", "p0" to (pageTitle))
            textSize = 20f
            setTextColor(0xFFF4F7FA.toInt())
        })
        card.addView(TextView(this).apply {
            text = buildString {
                append(t("screen.pack.a91fa242d057", "p0" to (pageId), "p1" to (cells.size), "p2" to (fixedTopRowCellItems().size)))
                append(t("screen.pack.343a3558a20f", "p0" to (diagnostics.subiconCount)))
                append(t("screen.pack.7cda585989bc", "p0" to (diagnostics.missingTranslations)))
                append(t("screen.pack.4cd294f59be0", "p0" to (diagnostics.missingImages)))
                append(t("screen.pack.a8b7ca14d790", "p0" to (diagnostics.duplicatePlacements)))
            }
            textSize = 16f
            setTextColor(0xFFB8C0C8.toInt())
            setPadding(0, 8.dp(), 0, 8.dp())
        })
        card.addView(TextView(this).apply {
            text = t("screen.pack.c09162236075")
            textSize = 15f
            setTextColor(0xFFD7DEE7.toInt())
            setPadding(0, 0, 0, 4.dp())
        })
        card.addView(TextView(this).apply {
            text = t("screen.pack.10a4abd89fae")
            textSize = 14f
            setTextColor(0xFF9CA8B5.toInt())
            setPadding(0, 2.dp(), 0, 4.dp())
        })
        if (diagnostics.warningLines.isNotEmpty()) {
            card.addView(TextView(this).apply {
                text = diagnostics.warningLines.joinToString("\n")
                textSize = 15f
                setTextColor(0xFFFFD27A.toInt())
                setPadding(0, 8.dp(), 0, 0)
            })
        }
        pageWorkspaceActions.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun savePatientPage() {
        val pageId = editPatientPageId.text.toString().trim()
        val pageTitle = editPatientPageTitle.text.toString().trim().ifBlank { pageId }
        if (!isSafePatientPageId(pageId)) {
            txtStatus.text = t("screen.pack.ec54e6c6b88c")
            return
        }
        val pages = loadPatientPages().toMutableList()
        val existingIndex = pages.indexOfFirst { it.pageId == pageId }
        val updatedPage = PatientPage(pageId = pageId, pageTitle = pageTitle)
        if (existingIndex >= 0) {
            pages[existingIndex] = updatedPage
            txtStatus.text = t("screen.pack.a47eec091699", "p0" to (pageId), "p1" to (pageTitle))
        } else {
            pages += updatedPage
            txtStatus.text = t("screen.pack.7b6046d146ad", "p0" to (pageId), "p1" to (pageTitle))
        }
        savePatientPages(pages)
        refreshLocalAacOverview()
    }

    private fun setDefaultPatientPage() {
        val pageId = editPatientPageId.text.toString().trim()
        if (!isSafePatientPageId(pageId)) {
            txtStatus.text = t("screen.pack.364df4485179")
            return
        }
        val pages = loadPatientPages()
        if (pages.none { it.pageId == pageId }) {
            txtStatus.text = t("screen.pack.86c4baa7a69a")
            return
        }
        getSharedPreferences(PATIENT_PAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEFAULT_PATIENT_PAGE_ID, pageId)
            .apply()
        txtStatus.text = t("screen.pack.597b9b39c9f7", "p0" to (pageId))
        refreshLocalAacOverview()
    }

    private fun loadPatientPages(): List<PatientPage> {
        val rawPages = getSharedPreferences(PATIENT_PAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PATIENT_PAGES, "")
            .orEmpty()
        return rawPages.split(PATIENT_PAGE_SEPARATOR)
            .mapNotNull { raw ->
                val parts = raw.split(PATIENT_PAGE_FIELD_SEPARATOR, limit = 2)
                val pageId = parts.getOrNull(0).orEmpty().trim()
                val pageTitle = parts.getOrNull(1).orEmpty().trim()
                if (isSafePatientPageId(pageId)) {
                    PatientPage(pageId = pageId, pageTitle = pageTitle.ifBlank { pageId })
                } else {
                    null
                }
            }
            .distinctBy { it.pageId }
            .sortedBy { it.pageId.lowercase(Locale.ROOT) }
    }

    private fun savePatientPages(pages: List<PatientPage>) {
        val encodedPages = pages
            .filter { isSafePatientPageId(it.pageId) }
            .distinctBy { it.pageId }
            .sortedBy { it.pageId.lowercase(Locale.ROOT) }
            .joinToString(PATIENT_PAGE_SEPARATOR) { page ->
                page.pageId + PATIENT_PAGE_FIELD_SEPARATOR + page.pageTitle
                    .replace(PATIENT_PAGE_SEPARATOR, " ")
                    .replace(PATIENT_PAGE_FIELD_SEPARATOR, " ")
            }
        getSharedPreferences(PATIENT_PAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PATIENT_PAGES, encodedPages)
            .apply()
    }

    private fun defaultPatientPageId(): String {
        return getSharedPreferences(PATIENT_PAGE_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DEFAULT_PATIENT_PAGE_ID, "")
            .orEmpty()
            .trim()
            .takeIf { isSafePatientPageId(it) }
            .orEmpty()
    }

    private fun isSafePatientPageId(pageId: String): Boolean {
        return pageId.isNotBlank() && pageId.matches(Regex("[A-Za-z0-9_-]+"))
    }

    private fun buildSubiconStatus(): String {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        return buildString {
            append(t("screen.pack.a70c4fb3595e"))
            append(t("screen.pack.972a0feb407a"))
            val selectedParent = editSubiconParentId.text.toString().trim().ifBlank { t("screen.pack.75cd9997426a") }
            val selectedChild = editSubiconChildId.text.toString().trim().ifBlank { t("screen.pack.310a6a71286e") }
            append(t("screen.pack.65ea258f750d", "p0" to (selectedParent)))
            append(t("screen.pack.15c6ed698e5f", "p0" to (selectedChild)))
            val childLines = currentItemsArray(itemsText)
                ?.let { array ->
                    val labelsById = buildMap {
                        for (index in 0 until array.length()) {
                            val item = array.optJSONObject(index) ?: continue
                            val itemId = item.optString("id").trim()
                            if (itemId.isNotBlank()) {
                                put(itemId, itemLabel(item).ifBlank { itemId })
                            }
                        }
                    }
                    buildList {
                        for (index in 0 until array.length()) {
                            val item = array.optJSONObject(index) ?: continue
                            val parentId = item.optString("id").trim()
                            val children = item.optJSONArray("children") ?: continue
                            if (parentId.isBlank()) continue
                            add("${labelsById[parentId] ?: parentId}")
                            for (childIndex in 0 until children.length()) {
                                val childId = children.optString(childIndex).trim()
                                if (childId.isNotBlank()) {
                                    val branch = if (childIndex == children.length() - 1) "└─" else "├─"
                                    add("$branch ${labelsById[childId] ?: childId} ($childId)")
                                }
                            }
                            add("")
                        }
                    }
                }
                .orEmpty()
            if (childLines.isEmpty()) {
                append(t("screen.pack.8a1b3a613f74"))
            } else {
                childLines.take(40).forEach { append("$it\n") }
                val remaining = childLines.size - 40
                if (remaining > 0) append(t("screen.pack.5a8e648efee4", "p0" to (remaining)))
            }
        }.trimEnd()
    }

    private fun showSubiconItemChooser(targetParent: Boolean) {
        val items = buildLocalAacOverview()
            .relationAnalysis
            .availableItems
            .filter { item -> therapistIconSourceFilter.matches(item.iconSource) }
        if (items.isEmpty()) {
            txtStatus.text = t("screen.pack.6b97f218ad1d")
            return
        }
        val labels = items.map { item ->
            val title = item.label.ifBlank { item.itemId }
            "$title (${item.itemId}, ${t("icon.source.${item.iconSource.name}")})"
        }.toTypedArray()
        val title = if (targetParent) t("screen.pack.c2b61720b8ca") else t("screen.pack.d9a725b2cd21")
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(labels) { _, index ->
                val selectedItem = items[index]
                if (targetParent) {
                    editSubiconParentId.setText(selectedItem.itemId)
                    txtStatus.text = t("screen.pack.4e7a34d021bc", "p0" to (selectedItem.itemId))
                } else {
                    editSubiconChildId.setText(selectedItem.itemId)
                    txtStatus.text = t("screen.pack.4800aca3647a", "p0" to (selectedItem.itemId))
                }
                txtSubiconStatus.text = buildSubiconStatus()
            }
            .setNegativeButton(t("screen.pack.c516106b8488"), null)
            .show()
    }

    private fun updateIconSourceFilterButtons() {
        iconSourceFilterButtons.forEach { (filter, button) ->
            val color = if (filter == therapistIconSourceFilter) 0xFF2F5F9E.toInt() else 0xFF34414D.toInt()
            button.backgroundTintList = ColorStateList.valueOf(color)
        }
    }

    private fun updateLibraryFilterButtons() {
        updateIconSourceFilterButtons()
        translationFilterButtons.forEach { (filter, button) ->
            val color = if (filter == therapistTranslationFilter) 0xFF2F5F9E.toInt() else 0xFF34414D.toInt()
            button.backgroundTintList = ColorStateList.valueOf(color)
        }
        pageUsageFilterButtons.forEach { (filter, button) ->
            val color = if (filter == therapistPageUsageFilter) 0xFF2F5F9E.toInt() else 0xFF34414D.toInt()
            button.backgroundTintList = ColorStateList.valueOf(color)
        }
    }

    private fun saveFixedTopRowPosition() {
        val itemId = editFixedTopRowItemId.text.toString().trim()
        val position = editFixedTopRowPosition.text.toString().trim().toIntOrNull()
        if (itemId.isBlank()) {
            txtStatus.text = t("screen.pack.4711a12661ce")
            return
        }
        if (position == null || position !in 1..5) {
            txtStatus.text = t("screen.pack.0365edb9ea98")
            return
        }

        when (val result = writeFixedTopRowPosition(itemId, position)) {
            FixedTopRowWriteResult.Success -> {
                txtStatus.text = t("screen.pack.4b5f4bc82acb", "p0" to (itemId), "p1" to (position))
                refreshLocalAacOverview()
            }
            FixedTopRowWriteResult.ItemsFileMissing -> {
                txtStatus.text = t("screen.pack.9acca623d2aa")
            }
            FixedTopRowWriteResult.ItemNotFound -> {
                txtStatus.text = t("screen.pack.f763d256c7f0")
            }
            FixedTopRowWriteResult.WriteFailed -> {
                txtStatus.text = t("screen.pack.b194470fc01a")
            }
        }
    }

    private fun selectedPlacementPageId(): String {
        return editPlacementPageId.text.toString().trim()
            .ifBlank { editPatientPageId.text.toString().trim() }
            .ifBlank { defaultPatientPageId() }
    }

    private fun pageCellItems(pageId: String): Map<Int, PlacementCellItem> {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText) ?: return emptyMap()
        val cells = linkedMapOf<Int, PlacementCellItem>()
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val itemId = item.optString("id").trim()
            if (itemId.isBlank()) continue
            val placements = item.optJSONArray("placements") ?: continue
            for (placementIndex in 0 until placements.length()) {
                val placement = placements.optJSONObject(placementIndex) ?: continue
                if (placement.optBoolean("generated", false)) continue
                val placementPageId = placement.optString("pageId").trim()
                val position = placement.optInt("position5x5", 0)
                if (placementPageId == pageId && position in 1..25 && !cells.containsKey(position)) {
                    cells[position] = placementCellItemFromJson(item, itemFixedTopRowPosition(item), isFixedTopRowCell = false)
                }
            }
        }
        return cells
    }

    private fun placementCellItemFromJson(
        item: org.json.JSONObject,
        fixedTopRowPosition: Int?,
        isFixedTopRowCell: Boolean
    ): PlacementCellItem {
        val targetPageId = item.optString("targetPageId")
            .ifBlank { item.optString("opensPageId") }
            .ifBlank { item.optString("pageIdToOpen") }
            .trim()
        return PlacementCellItem(
            itemId = item.optString("id").trim(),
            label = itemLabel(item),
            iconSource = itemIconSource(item),
            imagePath = item.optString("imagePath")
                .ifBlank { item.optString("image_path") }
                .ifBlank { item.optString("icon") },
            fixedTopRowPosition = fixedTopRowPosition,
            isFixedTopRowCell = isFixedTopRowCell,
            targetPageId = targetPageId.ifBlank { null },
            translationStatus = itemTranslationStatus(item, loadAacActiveLanguages())
        )
    }

    private fun bindPlacementCellIconPreview(preview: ImageView, item: PlacementCellItem) {
        val imageFile = AacStoragePaths.resolveIconFile(this, item.imagePath, item.iconSource)
        if (imageFile?.isFile != true) {
            preview.setImageDrawable(null)
            return
        }
        val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
        if (bitmap == null) {
            preview.setImageDrawable(null)
        } else {
            preview.setImageBitmap(bitmap)
        }
    }

    private fun showPlacementCellActions(pageId: String, position: Int, currentItem: PlacementCellItem) {
        val title = t("screen.pack.083c5ef762cc", "p0" to (position))
        val message = "${currentItem.label.ifBlank { currentItem.itemId }}\n${currentItem.itemId}"
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(t("screen.pack.05f5ab0bd159")) { _, _ ->
                loadAacItemIntoEditor(currentItem.itemId)
            }
            .setNegativeButton(t("screen.pack.2fa53e418c97")) { _, _ ->
                showPlacementCellItemChooser(pageId, position, currentItem)
            }
            .setNeutralButton(t("screen.pack.4b9c8d149601")) { _, _ ->
                confirmClearPlacementCell(pageId, position, currentItem)
            }
            .show()
    }

    private fun showFixedPlacementCellActions(position: Int, currentItem: PlacementCellItem) {
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.13f40887e22c", "p0" to (position)))
            .setMessage(t("screen.pack.73c28eaa5395", "p0" to (currentItem.label.ifBlank { currentItem.itemId }), "p1" to (currentItem.itemId)))
            .setPositiveButton(t("screen.pack.2fa53e418c97")) { _, _ ->
                showFixedPlacementCellItemChooser(position, currentItem)
            }
            .setNegativeButton(t("screen.pack.4b9c8d149601")) { _, _ ->
                confirmClearFixedPlacementCell(position, currentItem)
            }
            .setNeutralButton(t("screen.pack.c516106b8488"), null)
            .show()
    }

    private fun showFixedPlacementCellItemChooser(position: Int, currentItem: PlacementCellItem?) {
        val items = buildLocalAacOverview()
            .relationAnalysis
            .availableItems
            .filter { item -> therapistIconSourceFilter.matches(item.iconSource) }
        if (items.isEmpty()) {
            txtStatus.text = t("screen.pack.6b97f218ad1d")
            return
        }
        val labels = items.map { item ->
            val title = item.label.ifBlank { item.itemId }
            "$title (${item.itemId}, ${t("icon.source.${item.iconSource.name}")})"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.cfc325b1d436", "p0" to (position)))
            .setItems(labels) { _, index ->
                val selectedItem = items[index]
                when (writeFixedTopRowPosition(selectedItem.itemId, position)) {
                    FixedTopRowWriteResult.Success -> {
                        editFixedTopRowItemId.setText(selectedItem.itemId)
                        editFixedTopRowPosition.setText(position.toString())
                        txtStatus.text = if (currentItem == null) {
                            t("screen.pack.0c3bcfbefe79", "p0" to (position), "p1" to (selectedItem.itemId))
                        } else {
                            t("screen.pack.14ef6dcfe48a", "p0" to (currentItem.itemId), "p1" to (selectedItem.itemId))
                        }
                        refreshLocalAacOverview()
                    }
                    FixedTopRowWriteResult.ItemsFileMissing -> txtStatus.text = t("screen.pack.0482ce1fe0b6")
                    FixedTopRowWriteResult.ItemNotFound -> txtStatus.text = t("screen.pack.f763d256c7f0")
                    FixedTopRowWriteResult.WriteFailed -> txtStatus.text = t("screen.pack.b194470fc01a")
                }
            }
            .setNegativeButton(t("screen.pack.c516106b8488"), null)
            .show()
    }

    private fun confirmClearFixedPlacementCell(position: Int, currentItem: PlacementCellItem) {
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.e71b5d311d8c"))
            .setMessage(t("screen.pack.91a2aa894a36", "p0" to (currentItem.label.ifBlank { currentItem.itemId }), "p1" to (position)))
            .setPositiveButton(t("screen.pack.4b9c8d149601")) { _, _ ->
                when (clearFixedTopRowPositionInJson(position)) {
                    FixedTopRowWriteResult.Success -> {
                        editFixedTopRowPosition.setText(position.toString())
                        txtStatus.text = t("screen.pack.c03379ed83b9", "p0" to (position))
                        refreshLocalAacOverview()
                    }
                    FixedTopRowWriteResult.ItemsFileMissing -> txtStatus.text = t("screen.pack.0482ce1fe0b6")
                    FixedTopRowWriteResult.ItemNotFound -> txtStatus.text = t("screen.pack.6c8f3cefb235", "p0" to (position))
                    FixedTopRowWriteResult.WriteFailed -> txtStatus.text = t("screen.pack.ade671a4ff57")
                }
            }
            .setNegativeButton(t("screen.pack.c516106b8488"), null)
            .show()
    }

    private fun showPlacementCellItemChooser(pageId: String, position: Int, currentItem: PlacementCellItem?) {
        val items = buildLocalAacOverview()
            .relationAnalysis
            .availableItems
            .filter { item -> therapistIconSourceFilter.matches(item.iconSource) }
        if (items.isEmpty()) {
            txtStatus.text = t("screen.pack.6b97f218ad1d")
            return
        }
        val labels = items.map { item ->
            val title = item.label.ifBlank { item.itemId }
            "$title (${item.itemId}, ${t("icon.source.${item.iconSource.name}")})"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.6cd67cb55d6b", "p0" to (position)))
            .setItems(labels) { _, index ->
                val selectedItem = items[index]
                when (replacePlacementCell(pageId, position, selectedItem.itemId)) {
                    AacMetadataWriteResult.Success -> {
                        editPlacementItemId.setText(selectedItem.itemId)
                        editPlacementPageId.setText(pageId)
                        editPlacementPosition5x5.setText(position.toString())
                        txtStatus.text = if (currentItem == null) {
                            t("screen.pack.a9b82d48feee", "p0" to (selectedItem.itemId), "p1" to (pageId), "p2" to (position))
                        } else {
                            t("screen.pack.7ec9434a4979", "p0" to (currentItem.itemId), "p1" to (selectedItem.itemId))
                        }
                        refreshLocalAacOverview()
                    }
                    AacMetadataWriteResult.ItemNotFound -> txtStatus.text = t("screen.pack.f763d256c7f0")
                    AacMetadataWriteResult.WriteFailed -> txtStatus.text = t("screen.pack.0eac3f53d2c9")
                }
            }
            .setNegativeButton(t("screen.pack.c516106b8488"), null)
            .show()
    }

    private fun confirmClearPlacementCell(pageId: String, position: Int, currentItem: PlacementCellItem) {
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.093367465306"))
            .setMessage(t("screen.pack.b20d409ecdc4", "p0" to (currentItem.label.ifBlank { currentItem.itemId }), "p1" to (pageId), "p2" to (position)))
            .setPositiveButton(t("screen.pack.4b9c8d149601")) { _, _ ->
                when (clearPlacementCell(pageId, position)) {
                    AacMetadataWriteResult.Success -> {
                        txtStatus.text = t("screen.pack.94162887fbf1", "p0" to (pageId), "p1" to (position))
                        refreshLocalAacOverview()
                    }
                    AacMetadataWriteResult.ItemNotFound -> txtStatus.text = t("screen.pack.8ca87bcfe580")
                    AacMetadataWriteResult.WriteFailed -> txtStatus.text = t("screen.pack.11169e48c864")
                }
            }
            .setNegativeButton(t("screen.pack.c516106b8488"), null)
            .show()
    }

    private fun renderPatientFlowPreview() {
        previewFixedTopRowActions.removeAllViews()
        previewGridActions.removeAllViews()
        renderPreviewFixedTopRow()
        val pageId = currentPreviewPageId()
        if (!isSafePatientPageId(pageId)) {
            previewGridActions.addView(buildAacItemListMessage(t("screen.pack.acc5436d13f3")))
            return
        }
        val pageTitle = loadPatientPages().firstOrNull { it.pageId == pageId }?.pageTitle ?: pageId
        previewGridActions.addView(
            buildAacItemListMessage(t("screen.pack.4bef54a778d7", "p0" to (pageTitle), "p1" to (pageId)))
        )
        val pageItems = previewPageCellItems(pageId)
        for (rowIndex in 0 until 5) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (columnIndex in 0 until 5) {
                val position = rowIndex * 5 + columnIndex + 1
                val item = pageItems[position]
                val cell = if (position == 25) {
                    buildPreviewBackCell()
                } else {
                    buildPreviewCell(item, position)
                }
                row.addView(
                    cell,
                    LinearLayout.LayoutParams(
                        0,
                        104.dp(),
                        1f
                    ).apply {
                        marginEnd = if (columnIndex < 4) 6.dp() else 0
                    }
                )
            }
            previewGridActions.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 6.dp()
                }
            )
        }
    }

    private fun renderPreviewFixedTopRow() {
        val fixedCells = fixedTopRowCellItems()
        previewFixedTopRowActions.addView(
            buildAacItemListMessage(t("screen.pack.5107878465da"))
        )
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        for (position in 1..5) {
            row.addView(
                buildPreviewCell(fixedCells[position], position, fixedLabel = "F$position"),
                LinearLayout.LayoutParams(
                    0,
                    104.dp(),
                    1f
                ).apply {
                    marginEnd = if (position < 5) 6.dp() else 0
                }
            )
        }
        previewFixedTopRowActions.addView(row)
    }

    private fun buildPreviewCell(
        item: PlacementCellItem?,
        position: Int,
        fixedLabel: String? = null
    ): LinearLayout {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(5.dp(), 5.dp(), 5.dp(), 5.dp())
            setBackgroundColor(
                when {
                    item == null -> 0xFF172029.toInt()
                    fixedLabel != null -> 0xFF214A78.toInt()
                    placementCellHasProblem(item) -> 0xFF604B24.toInt()
                    else -> 0xFF34414D.toInt()
                }
            )
            isClickable = item != null
            isFocusable = item != null
            if (item != null) {
                setOnClickListener { openPreviewItem(item) }
            }
        }
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setBackgroundColor(0xFF172029.toInt())
            setPadding(4.dp(), 4.dp(), 4.dp(), 4.dp())
        }
        val label = TextView(this).apply {
            text = item?.let { previewCellLabel(it, fixedLabel) } ?: fixedLabel ?: position.toString()
            gravity = Gravity.CENTER
            maxLines = 3
            textSize = 13f
            setTextColor(if (item == null) 0xFF7F8A96.toInt() else 0xFFF4F7FA.toInt())
        }
        if (item != null) {
            bindPlacementCellIconPreview(image, item)
            cell.addView(
                image,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    52.dp()
                )
            )
        }
        cell.addView(
            label,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        return cell
    }

    private fun buildPreviewBackCell(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(5.dp(), 5.dp(), 5.dp(), 5.dp())
            setBackgroundColor(0xFF214A78.toInt())
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (previewPageStack.size > 1) {
                    previewPageStack.removeAt(previewPageStack.lastIndex)
                } else {
                    previewPageStack.clear()
                }
                renderPatientFlowPreview()
            }
            addView(
                TextView(this@AacPackSettingsActivity).apply {
                    text = if (previewPageStack.size > 1) t("screen.pack.0d434e303c42") else t("content.aac.word.home.label")
                    gravity = Gravity.CENTER
                    textSize = 15f
                    setTextColor(0xFFF4F7FA.toInt())
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
    }

    private fun previewCellLabel(item: PlacementCellItem, fixedLabel: String?): String {
        return buildString {
            if (fixedLabel != null) {
                append(fixedLabel)
                append("\n")
            }
            append(item.label.ifBlank { item.itemId })
            append("\n")
            append(item.iconSource.name)
            append(" · ")
            append(t(item.translationStatus.labelKey))
        }
    }

    private fun openPreviewItem(item: PlacementCellItem) {
        val targetPage = item.targetPageId?.takeIf { isSafePatientPageId(it) }
        val childPageId = "children_${item.itemId}"
        when {
            targetPage != null -> {
                previewPageStack += targetPage
                renderPatientFlowPreview()
            }
            previewChildItems(item.itemId).isNotEmpty() -> {
                previewPageStack += childPageId
                renderPatientFlowPreview()
            }
            else -> {
                txtStatus.text = t("screen.pack.534b805caacf", "p0" to (item.label.ifBlank { item.itemId }))
            }
        }
    }

    private fun currentPreviewPageId(): String {
        if (previewPageStack.isEmpty()) {
            val startPage = editPlacementPageId.text.toString().trim()
                .ifBlank { editPatientPageId.text.toString().trim() }
                .ifBlank { defaultPatientPageId() }
            if (isSafePatientPageId(startPage)) {
                previewPageStack += startPage
            }
        }
        return previewPageStack.lastOrNull().orEmpty()
    }

    private fun previewChildItems(parentId: String): List<PlacementCellItem> {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText) ?: return emptyList()
        val parent = findItemById(itemsArray, parentId) ?: return emptyList()
        val childIds = stringArrayValues(parent.optJSONArray("children"))
        return childIds.mapNotNull { childId ->
            findItemById(itemsArray, childId)?.let { item ->
                placementCellItemFromJson(
                    item = item,
                    fixedTopRowPosition = itemFixedTopRowPosition(item),
                    isFixedTopRowCell = false
                )
            }
        }
    }

    private fun previewPageCellItems(pageId: String): Map<Int, PlacementCellItem> {
        if (!pageId.startsWith("children_")) {
            return pageCellItems(pageId)
        }
        val parentId = pageId.removePrefix("children_")
        val children = previewChildItems(parentId)
        return children
            .take(24)
            .mapIndexed { index, item -> index + 1 to item }
            .toMap()
    }

    private fun pageWorkspaceDiagnostics(
        pageId: String,
        cells: Map<Int, PlacementCellItem>
    ): PageWorkspaceDiagnostics {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText)
        val duplicatePlacements = itemsArray?.let { countDuplicatePlacementsForPage(it, pageId) } ?: 0
        val pageItems = cells.values.filter { !it.isFixedTopRowCell }
        val missingTranslations = pageItems.count { it.translationStatus == ItemTranslationStatus.MISSING }
        val missingImages = pageItems.count { item ->
            item.imagePath.isNotBlank() &&
                item.iconSource != IconSource.SYSTEM &&
                AacStoragePaths.resolveIconFile(this, item.imagePath, item.iconSource)?.isFile != true
        }
        val subiconCount = pageItems.count { previewChildItems(it.itemId).isNotEmpty() }
        val warningLines = mutableListOf<String>()
        if (missingTranslations > 0) warningLines += t("screen.pack.c85737f2aee7")
        if (missingImages > 0) warningLines += t("screen.pack.c1d1bebf5d49")
        if (duplicatePlacements > 0) warningLines += t("screen.pack.89723da582f7")
        if (pageItems.isEmpty()) warningLines += t("screen.pack.e487c11329b3")
        return PageWorkspaceDiagnostics(
            subiconCount = subiconCount,
            missingTranslations = missingTranslations,
            missingImages = missingImages,
            duplicatePlacements = duplicatePlacements,
            warningLines = warningLines
        )
    }

    private fun countDuplicatePlacementsForPage(itemsArray: org.json.JSONArray, pageId: String): Int {
        val counts = mutableMapOf<Int, Int>()
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val placements = item.optJSONArray("placements") ?: continue
            for (placementIndex in 0 until placements.length()) {
                val placement = placements.optJSONObject(placementIndex) ?: continue
                if (placement.optBoolean("generated", false)) continue
                val placementPageId = placement.optString("pageId").trim()
                val position = placement.optInt("position5x5", 0)
                if (placementPageId == pageId && position in 1..25) {
                    counts[position] = (counts[position] ?: 0) + 1
                }
            }
        }
        return counts.values.count { count -> count > 1 }
    }

    private fun renderCommunicatorStructureOverview(overview: LocalAacOverview) {
        communicatorStructureActions.removeAllViews()
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText)
        val activeLanguages = loadAacActiveLanguages()
        val translationStatus = itemsArray?.let { buildTranslationStatus(it, activeLanguages) }
            ?: TranslationStatus.empty(activeLanguages)
        communicatorStructureActions.addView(
            buildAacItemListMessage(
                buildString {
                    append(t("screen.pack.3acd8555f67d", "p0" to (loadPatientPages().size)))
                    append(t("screen.pack.295edbf8abcd", "p0" to (overview.relationAnalysis.availableItems.size)))
                    append(t("screen.pack.b428430a5736", "p0" to (overview.relationAnalysis.fixedTopRowItems.size)))
                    append(t("screen.pack.d9d5fc994b6a", "p0" to (overview.orphanItemCount)))
                    append(t("screen.pack.0c59f2d0ec48", "p0" to (translationStatus.missingCount)))
                    append(t("screen.pack.9e2579cb8335", "p0" to (translationStatus.translatedCount)))
                    append(t("screen.pack.f20e167c87e5", "p0" to (translationStatus.pendingCount)))
                }
            )
        )
        if (itemsArray == null) {
            communicatorStructureActions.addView(buildAacItemListMessage(t("screen.pack.0482ce1fe0b6")))
            return
        }
        val structure = buildCommunicatorStructure(itemsArray)
        if (structure.pages.isEmpty()) {
            communicatorStructureActions.addView(buildAacItemListMessage(t("screen.pack.5847edf60a8f")))
            return
        }
        structure.pages.forEach { page ->
            addStructurePageCard(page)
        }
    }

    private fun addStructurePageCard(page: StructurePage) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF26323D.toInt())
            setPadding(12.dp(), 10.dp(), 12.dp(), 10.dp())
            isClickable = true
            isFocusable = true
            setOnClickListener {
                openPageInEditor(page.pageId, page.pageTitle)
            }
        }
        val title = TextView(this).apply {
            text = "${page.pageTitle} (${page.pageId})"
            textSize = 16f
            setTextColor(0xFFF4F7FA.toInt())
        }
        val detail = TextView(this).apply {
            text = t("screen.pack.3eeea060f0d4", "p0" to (page.items.size))
            textSize = 13f
            setTextColor(0xFFB8C0C8.toInt())
        }
        card.addView(title)
        card.addView(detail)
        page.items.take(12).forEach { item ->
            card.addView(buildStructureItemRow(item, indentLevel = 1))
            item.children.take(8).forEach { child ->
                card.addView(buildStructureItemRow(child, indentLevel = 2))
            }
        }
        if (page.items.size > 12) {
            card.addView(buildAacItemListMessage(t("screen.pack.daabda189c72", "p0" to (page.items.size - 12))))
        }
        communicatorStructureActions.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 10.dp()
            }
        )
    }

    private fun buildStructureItemRow(item: StructureItem, indentLevel: Int): TextView {
        return TextView(this).apply {
            val prefix = if (indentLevel == 1) "  ├ " else "      └ "
            val translationText = t(item.translationStatus.labelKey)
            text = "$prefix${item.label.ifBlank { item.itemId }} (${item.itemId}) · $translationText"
            textSize = if (indentLevel == 1) 14f else 13f
            setTextColor(if (item.translationStatus == ItemTranslationStatus.MISSING) 0xFFFFD27A.toInt() else 0xFFDEE5EC.toInt())
            setBackgroundColor(if (indentLevel == 1) 0xFF1E252C.toInt() else 0xFF202A33.toInt())
            setPadding(8.dp(), 6.dp(), 8.dp(), 6.dp())
            isClickable = true
            isFocusable = true
            setOnClickListener {
                loadAacItemIntoEditor(item.itemId)
            }
        }
    }

    private fun openPageInEditor(pageId: String, pageTitle: String) {
        editPatientPageId.setText(pageId)
        editPatientPageTitle.setText(pageTitle)
        editPlacementPageId.setText(pageId)
        txtStatus.text = t("screen.pack.f009ba2a4251", "p0" to (pageTitle), "p1" to (pageId))
        previewPageStack.clear()
        previewPageStack.add(pageId)
        renderPageWorkspace()
        renderPlacementGrid()
        renderPatientFlowPreview()
    }

    private fun buildCommunicatorStructure(itemsArray: org.json.JSONArray): CommunicatorStructure {
        val pagesById = loadPatientPages().associateBy { it.pageId }
        val pageItems = linkedMapOf<String, MutableList<StructureItem>>()
        val labelsById = mutableMapOf<String, String>()
        val itemsById = mutableMapOf<String, org.json.JSONObject>()
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val itemId = item.optString("id").trim()
            if (itemId.isBlank()) continue
            labelsById[itemId] = itemLabel(item).ifBlank { itemId }
            itemsById[itemId] = item
        }
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            val itemId = item.optString("id").trim()
            if (itemId.isBlank()) continue
            val placements = item.optJSONArray("placements") ?: continue
            for (placementIndex in 0 until placements.length()) {
                val placement = placements.optJSONObject(placementIndex) ?: continue
                if (placement.optBoolean("generated", false)) continue
                val pageId = placement.optString("pageId").trim()
                val position = placement.optInt("position5x5", 0)
                if (!isSafePatientPageId(pageId) || position !in 1..25) continue
                pageItems.getOrPut(pageId) { mutableListOf() } += structureItemFromJson(
                    item = item,
                    position = position,
                    labelsById = labelsById,
                    itemsById = itemsById
                )
            }
        }
        val pages = pageItems.map { (pageId, items) ->
            val page = pagesById[pageId]
            StructurePage(
                pageId = pageId,
                pageTitle = page?.pageTitle ?: pageId,
                items = items.sortedWith(compareBy<StructureItem> { it.position }.thenBy { it.itemId })
            )
        }.sortedBy { page -> page.pageTitle.lowercase(Locale.ROOT) }
        return CommunicatorStructure(pages)
    }

    private fun structureItemFromJson(
        item: org.json.JSONObject,
        position: Int,
        labelsById: Map<String, String>,
        itemsById: Map<String, org.json.JSONObject>
    ): StructureItem {
        val itemId = item.optString("id").trim()
        val children = stringArrayValues(item.optJSONArray("children"))
            .mapNotNull { childId ->
                val childItem = itemsById[childId] ?: return@mapNotNull null
                StructureItem(
                    itemId = childId,
                    label = labelsById[childId].orEmpty(),
                    position = 0,
                    children = emptyList(),
                    translationStatus = itemTranslationStatus(childItem, loadAacActiveLanguages())
                )
            }
        return StructureItem(
            itemId = itemId,
            label = labelsById[itemId].orEmpty(),
            position = position,
            children = children,
            translationStatus = itemTranslationStatus(item, loadAacActiveLanguages())
        )
    }

    private fun buildTranslationStatus(
        itemsArray: org.json.JSONArray,
        activeLanguages: List<String>
    ): TranslationStatus {
        var translated = 0
        var missing = 0
        var pending = 0
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            when (itemTranslationStatus(item, activeLanguages)) {
                ItemTranslationStatus.TRANSLATED -> translated += 1
                ItemTranslationStatus.MISSING -> missing += 1
                ItemTranslationStatus.PENDING -> pending += 1
            }
        }
        return TranslationStatus(activeLanguages, translated, missing, pending)
    }

    private fun itemTranslationStatus(
        item: org.json.JSONObject,
        activeLanguages: List<String>
    ): ItemTranslationStatus {
        val languages = activeLanguages.ifEmpty { listOf("sl") }
        val labelMap = item.optJSONObject("labelByLanguage")
        val speechMap = item.optJSONObject("speechTextByLanguage")
        val missingLanguage = languages.any { language ->
            !hasStoredLabelForLanguage(item, labelMap, language) ||
                !hasStoredSpeechForLanguage(item, speechMap, language)
        }
        if (!missingLanguage) return ItemTranslationStatus.TRANSLATED
        val generated = item.optBoolean("translationGenerated", false)
        val source = item.optString("translationSource").trim()
        return if (generated && source.isNotBlank()) ItemTranslationStatus.PENDING else ItemTranslationStatus.MISSING
    }

    private fun manualPlacementPageIds(item: org.json.JSONObject): Set<String> {
        val placements = item.optJSONArray("placements") ?: return emptySet()
        val pageIds = linkedSetOf<String>()
        for (index in 0 until placements.length()) {
            val placement = placements.optJSONObject(index) ?: continue
            if (placement.optBoolean("generated", false)) continue
            val pageId = placement.optString("pageId").trim()
            val position = placement.optInt("position5x5", 0)
            if (isSafePatientPageId(pageId) && position in 1..25) {
                pageIds += pageId
            }
        }
        return pageIds
    }

    private fun hasStoredLabelForLanguage(
        item: org.json.JSONObject,
        labelMap: org.json.JSONObject?,
        language: String
    ): Boolean {
        val normalizedLanguage = language.trim().lowercase(Locale.ROOT)
        return labelMap?.optString(normalizedLanguage)?.trim()?.isNotBlank() == true ||
            (normalizedLanguage == "sl" && itemLabel(item).isNotBlank()) ||
            (normalizedLanguage == "uk" && item.optString("labelUk").trim().isNotBlank()) ||
            (normalizedLanguage == "en" && item.optString("labelEn").trim().isNotBlank())
    }

    private fun hasStoredSpeechForLanguage(
        item: org.json.JSONObject,
        speechMap: org.json.JSONObject?,
        language: String
    ): Boolean {
        val normalizedLanguage = language.trim().lowercase(Locale.ROOT)
        return speechMap?.optString(normalizedLanguage)?.trim()?.isNotBlank() == true ||
            (normalizedLanguage == "sl" && (
                item.optString("speechText").trim().isNotBlank() ||
                    item.optString("speakTextSl").trim().isNotBlank() ||
                    itemLabel(item).isNotBlank()
                )) ||
            (normalizedLanguage == "uk" && (
                item.optString("speechTextUk").trim().isNotBlank() ||
                    item.optString("speakTextUk").trim().isNotBlank()
                )) ||
            (normalizedLanguage == "en" && (
                item.optString("speechTextEn").trim().isNotBlank() ||
                    item.optString("speakTextEn").trim().isNotBlank()
                ))
    }

    private fun clearFixedTopRowPosition() {
        val position = editFixedTopRowPosition.text.toString().trim().toIntOrNull()
        if (position == null || position !in 1..5) {
            txtStatus.text = t("screen.pack.0365edb9ea98")
            return
        }

        when (clearFixedTopRowPositionInJson(position)) {
            FixedTopRowWriteResult.Success -> {
                txtStatus.text = t("screen.pack.edb9c341d28b")
                refreshLocalAacOverview()
            }
            FixedTopRowWriteResult.ItemsFileMissing -> {
                txtStatus.text = t("screen.pack.9acca623d2aa")
            }
            FixedTopRowWriteResult.ItemNotFound -> {
                txtStatus.text = t("screen.pack.6c8f3cefb235", "p0" to (position))
            }
            FixedTopRowWriteResult.WriteFailed -> {
                txtStatus.text = t("screen.pack.ade671a4ff57")
            }
        }
    }

    private fun configureEditorLanguageFields() {
        additionalLabelHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val host = editAacLabelEn.parent as LinearLayout
        host.addView(additionalLabelHost, host.indexOfChild(editAacLabelEn) + 1)
        com.rehab2.settings.L10n.supported().forEach { ensureEditorLabelField(it) }
        editAacBaseLanguage.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (loadingEditorText) return
                val language = normalizeAacLanguageCode(s?.toString()) ?: return
                ensureEditorLabelField(language)
                if (language != editorSpeechLanguage) {
                    editorSpeechDraft.put(editorSpeechLanguage, editAacSpeechText.text.toString())
                    editorSpeechLanguage = language
                    editAacSpeechText.setText(editorSpeechDraft.optString(language))
                }
            }
        })
    }

    /** Language packs and stored content add fields without modifying the editor's save logic. */
    private fun ensureEditorLabelField(language: String): EditText? {
        if (language in setOf("sl", "uk", "en") || normalizeAacLanguageCode(language) == null) return null
        return additionalLabelFields.getOrPut(language) {
            EditText(this).apply {
                hint = t("screen.pack.editorLabelLanguage", "language" to com.rehab2.settings.L10n.languageName(language, com.rehab2.settings.L10n.ui(this@AacPackSettingsActivity)))
                setTextColor(editAacLabelSl.currentTextColor)
                setHintTextColor(editAacLabelSl.currentHintTextColor)
                setSingleLine(true)
                additionalLabelHost.addView(this, LinearLayout.LayoutParams(-1, -2))
            }
        }
    }

    private fun editorLabels(): Map<String, String> = linkedMapOf(
        "sl" to editAacLabelSl.text.toString().trim(),
        "uk" to editAacLabelUk.text.toString().trim(),
        "en" to editAacLabelEn.text.toString().trim()
    ) + additionalLabelFields.mapValues { it.value.text.toString().trim() }

    private fun saveTherapistAacItem() {
        val baseLanguage = normalizeAacLanguageCode(editAacBaseLanguage.text.toString())
        if (baseLanguage == null) {
            txtStatus.text = t("screen.pack.editorLanguageRequired")
            return
        }
        val labels = editorLabels()
        val baseLabel = labels[baseLanguage].orEmpty()
        if (baseLabel.isBlank()) {
            txtStatus.text = t("screen.pack.editorLabelRequired", "language" to com.rehab2.settings.L10n.languageName(baseLanguage, com.rehab2.settings.L10n.ui(this)))
            return
        }

        val existingItemIds = currentAacItemIds()
        val rawItemId = editAacItemId.text.toString().trim()
        val itemId = if (rawItemId.isBlank()) {
            generateUniqueAacItemId(baseLabel, existingItemIds)
        } else {
            rawItemId
        }
        if (itemId.isBlank()) {
            txtStatus.text = t("screen.pack.ed6fa8c7ff5b")
            return
        }
        if (rawItemId.isNotBlank() && !rawItemId.matches(Regex("[A-Za-z0-9_-]+"))) {
            txtStatus.text = t("screen.pack.5e38670f998f")
            return
        }
        if (rawItemId.isBlank()) {
            editAacItemId.setText(itemId)
        }

        val iconSource = editAacIconSource.text.toString().trim().uppercase(Locale.ROOT)
        if (iconSource.isNotBlank() && parseLocalIconSource(iconSource) == null) {
            txtStatus.text = t("screen.pack.eec52ece4bab")
            return
        }
        val imagePath = editAacImagePath.text.toString().trim()
        if (imagePath.isNotBlank() && isInvalidIconPath(imagePath)) {
            txtStatus.text = t("screen.pack.5d9e44d07118")
            return
        }
        val editorWarnings = buildList {
            if (imagePath.isBlank() && iconSource != "SYSTEM") add(t("screen.pack.4a06e5db209e"))
            if (iconSource.isBlank()) add(t("screen.pack.fe625c1f19eb"))
        }

        val activeLanguages = parseTherapistLanguages(editAacActiveLanguages.text.toString())
        if (activeLanguages.size > 3) {
            txtStatus.text = t("screen.pack.88cf180a2a00")
            return
        }

        if (activeLanguages.any { normalizeAacLanguageCode(it) == null }) {
            txtStatus.text = t("screen.pack.editorLanguageRequired")
            return
        }
        when (saveTherapistAacItemToJson(itemId, labels, baseLanguage, activeLanguages)) {
            AacItemEditorWriteResult.SuccessCreated -> {
                txtStatus.text = buildEditorSaveStatus(t("screen.pack.ae33ba81c80d"), itemId, editorWarnings)
                refreshLocalAacOverview()
            }
            AacItemEditorWriteResult.SuccessUpdated -> {
                txtStatus.text = buildEditorSaveStatus(t("screen.pack.640e4563a6da"), itemId, editorWarnings)
                refreshLocalAacOverview()
            }
            AacItemEditorWriteResult.WriteFailed -> {
                txtStatus.text = t("screen.pack.29b84847d8e7")
            }
        }
    }

    private fun buildEditorSaveStatus(
        headline: String,
        itemId: String,
        warnings: List<String>
    ): String {
        return buildString {
            append(headline)
            append("\n")
            append(itemId)
            if (warnings.isNotEmpty()) {
                append(t("screen.pack.0c6c091e2041"))
                append(warnings.joinToString(", "))
            }
        }
    }

    private fun showAacImageChooser() {
        val iconSource = parseLocalIconSource(iconSourceForEditor())
        if (iconSource == null || iconSource == IconSource.SYSTEM) {
            txtStatus.text =
                t("screen.pack.6ef0c21a533f")
            return
        }
        val sourceDir = iconSourceDir(iconSource)
        if (sourceDir?.isDirectory != true) {
            txtStatus.text = t("screen.pack.b36b86d945b0", "p0" to (iconSource.name))
            return
        }
        val imageFiles = sourceDir.walkTopDown()
            .filter { file -> file.isFile && isSupportedAacImageFile(file) }
            .sortedBy { file -> file.relativeTo(sourceDir).invariantSeparatorsPath.lowercase(Locale.ROOT) }
            .take(200)
            .toList()
        if (imageFiles.isEmpty()) {
            txtStatus.text = t("screen.pack.0192489a1b01", "p0" to (iconSource.name))
            return
        }
        val labels = imageFiles.map { file ->
            file.relativeTo(sourceDir).invariantSeparatorsPath
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.pack.2daab9dccf27"))
            .setItems(labels) { _, index ->
                val selectedFile = imageFiles[index]
                val imagePath = relativeImagePathForIconSource(iconSource, selectedFile, sourceDir)
                editAacIconSource.setText(iconSource.name)
                editAacImagePath.setText(imagePath)
                updateAacImagePreview(imagePath, iconSource)
                txtStatus.text = t("screen.pack.78aec5b3f3e1", "p0" to (imagePath))
            }
            .setNegativeButton(t("screen.pack.c516106b8488"), null)
            .show()
    }

    private fun updateAacImagePreview(imagePath: String, iconSource: IconSource?) {
        val source = iconSource ?: parseLocalIconSource(iconSourceForEditor())
        val imageFile = source?.let { AacStoragePaths.resolveIconFile(this, imagePath, it) }
        if (imageFile?.isFile != true) {
            imgAacImagePreview.setImageDrawable(null)
            return
        }
        val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
        if (bitmap == null) {
            imgAacImagePreview.setImageDrawable(null)
        } else {
            imgAacImagePreview.setImageBitmap(bitmap)
        }
    }

    private fun updatePlacement(add: Boolean) {
        val itemId = editPlacementItemId.text.toString().trim()
        val pageId = editPlacementPageId.text.toString().trim()
        val position = editPlacementPosition5x5.text.toString().trim().toIntOrNull()
        if (itemId.isBlank() || pageId.isBlank()) {
            txtStatus.text = t("screen.pack.f5bbe7276ab7")
            return
        }
        if (position == null || position !in 1..25) {
            txtStatus.text = t("screen.pack.96e4032ebf13")
            return
        }

        when (updatePlacementInJson(itemId, pageId, position, add)) {
            AacMetadataWriteResult.Success -> {
                txtStatus.text = if (add) t("screen.pack.a9b82d48feee", "p0" to (itemId), "p1" to (pageId), "p2" to (position)) else t("screen.pack.6cd5779879dc")
                refreshLocalAacOverview()
            }
            AacMetadataWriteResult.ItemNotFound -> txtStatus.text = t("screen.pack.f763d256c7f0")
            AacMetadataWriteResult.WriteFailed -> txtStatus.text = t("screen.pack.0eac3f53d2c9")
        }
    }

    private fun updateSubicon(add: Boolean) {
        val parentId = editSubiconParentId.text.toString().trim()
        val childId = editSubiconChildId.text.toString().trim()
        if (parentId.isBlank() || childId.isBlank()) {
            txtStatus.text = t("screen.pack.73d474aec0f1")
            return
        }
        if (parentId == childId) {
            txtStatus.text = t("screen.pack.ed7c9b587b24")
            return
        }

        when (updateSubiconInJson(parentId, childId, add)) {
            AacMetadataWriteResult.Success -> {
                txtStatus.text = if (add) t("screen.pack.b527c7db541b", "p0" to (parentId), "p1" to (childId)) else t("screen.pack.a47e6241ad24")
                refreshLocalAacOverview()
            }
            AacMetadataWriteResult.ItemNotFound -> txtStatus.text = t("screen.pack.90eaa11b31ce")
            AacMetadataWriteResult.WriteFailed -> txtStatus.text = t("screen.pack.f6113ef3c5cf")
        }
    }

    private fun updatePlacementInJson(
        itemId: String,
        pageId: String,
        position: Int,
        add: Boolean
    ): AacMetadataWriteResult {
        return updateItemsJsonMetadata { itemsArray ->
            val item = findItemById(itemsArray, itemId) ?: return@updateItemsJsonMetadata AacMetadataWriteResult.ItemNotFound
            val placements = item.optJSONArray("placements") ?: org.json.JSONArray()
            val nextPlacements = org.json.JSONArray()
            for (index in 0 until placements.length()) {
                val placement = placements.optJSONObject(index) ?: continue
                val samePlacement = placement.optString("pageId").trim() == pageId &&
                    placement.optInt("position5x5", 0) == position
                if (!samePlacement) {
                    nextPlacements.put(placement)
                }
            }
            if (add) {
                nextPlacements.put(org.json.JSONObject().put("pageId", pageId).put("position5x5", position))
            }
            if (nextPlacements.length() > 0) {
                item.put("placements", nextPlacements)
            } else {
                item.remove("placements")
            }
            AacMetadataWriteResult.Success
        }
    }

    private fun replacePlacementCell(pageId: String, position: Int, itemId: String): AacMetadataWriteResult {
        return updateItemsJsonMetadata { itemsArray ->
            val targetItem = findItemById(itemsArray, itemId)
                ?: return@updateItemsJsonMetadata AacMetadataWriteResult.ItemNotFound
            removePlacementFromAllItems(itemsArray, pageId, position)
            val placements = targetItem.optJSONArray("placements") ?: org.json.JSONArray()
            placements.put(org.json.JSONObject().put("pageId", pageId).put("position5x5", position))
            targetItem.put("placements", placements)
            AacMetadataWriteResult.Success
        }
    }

    private fun clearPlacementCell(pageId: String, position: Int): AacMetadataWriteResult {
        return updateItemsJsonMetadata { itemsArray ->
            val removed = removePlacementFromAllItems(itemsArray, pageId, position)
            if (removed) AacMetadataWriteResult.Success else AacMetadataWriteResult.ItemNotFound
        }
    }

    private fun removePlacementFromAllItems(
        itemsArray: org.json.JSONArray,
        pageId: String,
        position: Int
    ): Boolean {
        var removed = false
        for (itemIndex in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(itemIndex) ?: continue
            val placements = item.optJSONArray("placements") ?: continue
            val nextPlacements = org.json.JSONArray()
            for (placementIndex in 0 until placements.length()) {
                val placement = placements.optJSONObject(placementIndex) ?: continue
                val samePlacement = placement.optString("pageId").trim() == pageId &&
                    placement.optInt("position5x5", 0) == position
                if (samePlacement && !placement.optBoolean("generated", false)) {
                    removed = true
                } else {
                    nextPlacements.put(placement)
                }
            }
            if (nextPlacements.length() > 0) {
                item.put("placements", nextPlacements)
            } else {
                item.remove("placements")
            }
        }
        return removed
    }

    private fun updateSubiconInJson(parentId: String, childId: String, add: Boolean): AacMetadataWriteResult {
        return updateItemsJsonMetadata { itemsArray ->
            val parentItem = findItemById(itemsArray, parentId)
            val childItem = findItemById(itemsArray, childId)
            if (parentItem == null || childItem == null) {
                return@updateItemsJsonMetadata AacMetadataWriteResult.ItemNotFound
            }
            parentItem.put("children", updateStringArray(parentItem.optJSONArray("children"), childId, add))
            val visibleUnderIds = updateStringArray(childItem.optJSONArray("visibleUnderIds"), parentId, add)
            childItem.put("visibleUnderIds", visibleUnderIds)
            childItem.put("isRootItem", visibleUnderIds.length() == 0)
            childItem.put("isHiddenUntilParent", visibleUnderIds.length() > 0)
            AacMetadataWriteResult.Success
        }
    }

    private fun updateStringArray(array: org.json.JSONArray?, value: String, add: Boolean): org.json.JSONArray {
        val values = linkedSetOf<String>()
        if (array != null) {
            for (index in 0 until array.length()) {
                val existing = array.optString(index).trim()
                if (existing.isNotBlank()) values += existing
            }
        }
        if (add) {
            values += value
        } else {
            values -= value
        }
        return org.json.JSONArray().apply {
            values.forEach { put(it) }
        }
    }

    private fun updateItemsJsonMetadata(update: (org.json.JSONArray) -> AacMetadataWriteResult): AacMetadataWriteResult {
        return try {
            val itemsFile = AacStoragePaths.getAacItemsFile(this) ?: return AacMetadataWriteResult.WriteFailed
            val edit = com.rehab2.aac.AacCatalogueEdit(itemsFile)
            val itemsText = edit.text ?: return AacMetadataWriteResult.WriteFailed
            val trimmed = itemsText.trimStart()
            val rootObject = if (trimmed.startsWith("[")) null else org.json.JSONObject(itemsText)
            val itemsArray = rootObject?.optJSONArray("items")
                ?: if (rootObject == null) org.json.JSONArray(itemsText) else return AacMetadataWriteResult.WriteFailed
            val result = update(itemsArray)
            if (result != AacMetadataWriteResult.Success) return result
            AacFixedTopRow.repairMetadata(itemsArray)
            val output = rootObject?.toString(2) ?: itemsArray.toString(2)
            edit.commit(output)
            AacMetadataWriteResult.Success
        } catch (error: Exception) {
            Log.w("NovaRehabAacEditor", "AAC placement/subicon metadata write failed")
            AacMetadataWriteResult.WriteFailed
        }
    }

    private fun currentItemsArray(itemsText: String?): org.json.JSONArray? {
        if (itemsText.isNullOrBlank()) return null
        return try {
            val trimmed = itemsText.trimStart()
            if (trimmed.startsWith("[")) {
                org.json.JSONArray(itemsText)
            } else {
                org.json.JSONObject(itemsText).optJSONArray("items")
            }
        } catch (error: Exception) {
            null
        }
    }

    private fun findItemById(itemsArray: org.json.JSONArray, itemId: String): org.json.JSONObject? {
        for (index in 0 until itemsArray.length()) {
            val item = itemsArray.optJSONObject(index) ?: continue
            if (item.optString("id").trim() == itemId) {
                return item
            }
        }
        return null
    }

    private fun saveTherapistAacItemToJson(
        itemId: String,
        labels: Map<String, String>,
        baseLanguage: String,
        activeLanguages: List<String>
    ): AacItemEditorWriteResult {
        return try {
            val itemsFile = AacStoragePaths.getAacItemsFile(this) ?: return AacItemEditorWriteResult.WriteFailed
            val edit = com.rehab2.aac.AacCatalogueEdit(itemsFile)
            val existingText = edit.text
            val trimmed = existingText?.trimStart().orEmpty()
            val rootObject = when {
                trimmed.isBlank() -> org.json.JSONObject().put("items", org.json.JSONArray())
                trimmed.startsWith("[") -> null
                else -> org.json.JSONObject(existingText.orEmpty())
            }
            val itemsArray = rootObject?.optJSONArray("items")
                ?: if (rootObject == null && trimmed.isNotBlank()) org.json.JSONArray(existingText.orEmpty()) else org.json.JSONArray()

            var target: org.json.JSONObject? = null
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                if (item.optString("id").trim() == itemId) {
                    target = item
                    break
                }
            }

            com.rehab2.aac.AacCatalogueEdit.checkTarget(itemId, target, loadedEditorItem)
            val created = target == null
            val item = target ?: org.json.JSONObject().also { newItem ->
                newItem.put("id", itemId)
                newItem.put("actionType", "speak")
                newItem.put("targetPageId", "")
                newItem.put("isRootItem", true)
                newItem.put("priority", itemsArray.length())
                itemsArray.put(newItem)
            }

            com.rehab2.aac.AacEditorStorage.applyDraftLabels(item, labels)
            item.put("baseLanguage", baseLanguage)
            item.put("activeLanguages", org.json.JSONArray().apply {
                activeLanguages.ifEmpty { listOf(baseLanguage) }.take(3).forEach { put(it) }
            })
            putOptionalString(item, "speechText", editAacSpeechText.text.toString())
            val questionText = editAacQuestionByLanguage.text.toString()
            if (questionText != editorOriginalQuestionText) {
                val questionByLanguage = parseLanguageAssignments(questionText)
                item.put("questionByLanguage", org.json.JSONObject(questionByLanguage))
                item.remove("questionSl")
                item.remove("questionUk")
            }
            putOptionalString(item, "iconSource", iconSourceForEditor())
            putOptionalString(item, "imagePath", editAacImagePath.text.toString())
            item.remove("image_path")
            item.remove("icon")
            putOptionalString(item, "categoryId", editAacCategoryId.text.toString())
            item.put("addsToSentence", checkAacAddsToSentence.isChecked)
            item.put("speaksImmediately", checkAacSpeaksImmediately.isChecked)
            item.put("opensSubicons", checkAacOpensSubicons.isChecked)
            item.put("speechTextByLanguage", buildSpeechByLanguageJson(item.optJSONObject("speechTextByLanguage")))
            // Legacy readers retain their original language-specific fields.
            val speech = editAacSpeechText.text.toString().trim()
            when (baseLanguage) {
                "sl" -> putOptionalString(item, "speakTextSl", speech)
                "uk" -> putOptionalString(item, "speakTextUk", speech)
                "en" -> putOptionalString(item, "speechTextEn", speech)
            }
            val learningRepresentations = buildLearningRepresentationsJson()
            if (learningRepresentations.length() > 0) {
                item.put("learningRepresentations", learningRepresentations)
            }

            val parentDir = itemsFile.parentFile ?: return AacItemEditorWriteResult.WriteFailed
            if (!parentDir.exists() && !parentDir.mkdirs()) {
                return AacItemEditorWriteResult.WriteFailed
            }
            AacFixedTopRow.repairMetadata(itemsArray)
            val output = rootObject?.toString(2) ?: itemsArray.toString(2)
            edit.commit(output)
            loadedEditorItem = item.toString()
            if (created) AacItemEditorWriteResult.SuccessCreated else AacItemEditorWriteResult.SuccessUpdated
        } catch (error: Exception) {
            Log.w("NovaRehabAacEditor", "AAC item editor write failed")
            AacItemEditorWriteResult.WriteFailed
        }
    }

    private fun iconSourceForEditor(): String {
        return editAacIconSource.text.toString().trim().uppercase(Locale.ROOT).ifBlank { "SYSTEM" }
    }

    private fun currentAacItemIds(): Set<String> {
        val itemsFile = AacStoragePaths.getAacItemsFile(this)
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
        val itemsArray = currentItemsArray(itemsText) ?: return emptySet()
        return buildSet {
            for (index in 0 until itemsArray.length()) {
                val itemId = itemsArray.optJSONObject(index)?.optString("id")?.trim().orEmpty()
                if (itemId.isNotBlank()) add(itemId)
            }
        }
    }

    private fun generateUniqueAacItemId(label: String, existingIds: Set<String>): String {
        val baseId = sanitizeAacItemId(label).ifBlank { "aac_item" }
        if (baseId !in existingIds) return baseId
        for (suffix in 2..999) {
            val candidate = "${baseId}_$suffix"
            if (candidate !in existingIds) return candidate
        }
        return ""
    }

    private fun sanitizeAacItemId(rawValue: String): String {
        val normalized = Normalizer.normalize(rawValue.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_', '-')
        return normalized.take(80)
    }

    private fun iconSourceDir(iconSource: IconSource): File? {
        return when (iconSource) {
            IconSource.SOCA -> AacStoragePaths.getIconsSocaDir(this)
            IconSource.CUSTOM, IconSource.CUSTOM_PHOTO -> AacStoragePaths.getIconsCustomDir(this)
            IconSource.PATIENT, IconSource.PATIENT_PHOTO -> AacStoragePaths.getIconsPatientDir(this)
            IconSource.PLACE_PHOTO -> AacStoragePaths.getIconsPlacesDir(this)
            IconSource.ARASAAC -> AacStoragePaths.getIconsArasaacDir(this)
            IconSource.SYSTEM -> null
        }
    }

    private fun relativeImagePathForIconSource(iconSource: IconSource, imageFile: File, sourceDir: File): String {
        val relativePath = imageFile.relativeTo(sourceDir).invariantSeparatorsPath
        val prefix = when (iconSource) {
            IconSource.SOCA -> "soca"
            IconSource.CUSTOM, IconSource.CUSTOM_PHOTO -> "custom"
            IconSource.PATIENT, IconSource.PATIENT_PHOTO -> "patient"
            IconSource.PLACE_PHOTO -> "places"
            IconSource.ARASAAC -> "arasaac"
            IconSource.SYSTEM -> ""
        }
        return if (prefix.isBlank()) relativePath else "$prefix/$relativePath"
    }

    private fun isSupportedAacImageFile(file: File): Boolean {
        return when (file.extension.lowercase(Locale.ROOT)) {
            "png", "jpg", "jpeg", "webp" -> true
            else -> false
        }
    }

    private fun parseTherapistLanguages(rawValue: String): List<String> {
        return rawValue.split(',', ';', ' ')
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun putOptionalString(item: org.json.JSONObject, key: String, value: String) {
        val cleanValue = value.trim()
        if (cleanValue.isBlank()) {
            item.remove(key)
        } else {
            item.put(key, cleanValue)
        }
    }

    private fun formatQuestionByLanguageForEditor(item: org.json.JSONObject): String {
        val values = linkedMapOf<String, String>()
        item.optJSONObject("questionByLanguage")?.let { questions ->
            questions.keys().forEach { key ->
                val language = key.trim().lowercase(Locale.ROOT)
                val value = questions.optString(key).trim()
                if (language.isNotBlank() && value.isNotBlank()) {
                    values[language] = value
                }
            }
        }
        item.optString("questionSl").trim().takeIf { it.isNotBlank() }?.let { values.putIfAbsent("sl", it) }
        item.optString("questionUk").trim().takeIf { it.isNotBlank() }?.let { values.putIfAbsent("uk", it) }
        return values.entries.joinToString("; ") { (language, value) -> "$language=$value" }
    }

    private fun parseLanguageAssignments(rawValue: String): Map<String, String> {
        if (rawValue.isBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        rawValue.split(';').forEach { assignment ->
                val separatorIndex = assignment.indexOf('=')
                require(separatorIndex > 0) { "INVALID_LANGUAGE_ASSIGNMENT" }
                val language = normalizeAacLanguageCode(assignment.substring(0, separatorIndex))
                require(language != null && !result.containsKey(language)) { "INVALID_LANGUAGE_ASSIGNMENT" }
                val value = assignment.substring(separatorIndex + 1).trim()
                require(value.isNotBlank()) { "INVALID_LANGUAGE_ASSIGNMENT" }
                result[language] = value
        }
        return result
    }

    private fun buildSpeechByLanguageJson(existing: org.json.JSONObject?): org.json.JSONObject {
        return org.json.JSONObject(existing?.toString() ?: "{}").apply {
            editorSpeechDraft.keys().forEach { language -> put(language, editorSpeechDraft.getString(language)) }
            val speechText = editAacSpeechText.text.toString().trim()
            put(editorSpeechLanguage, speechText)
        }
    }

    private fun buildLearningRepresentationsJson(): org.json.JSONArray {
        return org.json.JSONArray().apply {
            if (checkLearningImageText.isChecked) put(org.json.JSONObject().put("mode", "image_text"))
            if (checkLearningImageOnly.isChecked) put(org.json.JSONObject().put("mode", "image_only"))
            if (checkLearningTextOnly.isChecked) put(org.json.JSONObject().put("mode", "text_only"))
        }
    }

    private fun writeFixedTopRowPosition(itemId: String, position: Int): FixedTopRowWriteResult {
        if (AacFixedTopRow.positions[itemId] != position) return FixedTopRowWriteResult.WriteFailed
        return updateFixedTopRowItemsJson { itemsArray ->
            var targetFound = false
            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                if (itemFixedTopRowPosition(item) == position) {
                    item.remove("fixedTopRowPosition")
                    item.remove("fixed_top_row_position")
                }
                if (item.optString("id").trim() == itemId) {
                    item.remove("fixed_top_row_position")
                    item.put("fixedTopRowPosition", position)
                    targetFound = true
                }
            }
            if (targetFound) FixedTopRowWriteResult.Success else FixedTopRowWriteResult.ItemNotFound
        }
    }

    private fun clearFixedTopRowPositionInJson(position: Int): FixedTopRowWriteResult {
        // Slots 1..5 are a project invariant, including therapist tools.
        return FixedTopRowWriteResult.WriteFailed
    }

    private fun updateFixedTopRowItemsJson(
        update: (org.json.JSONArray) -> FixedTopRowWriteResult
    ): FixedTopRowWriteResult {
        return try {
            val itemsFile = AacStoragePaths.getAacItemsFile(this) ?: return FixedTopRowWriteResult.ItemsFileMissing
            val edit = com.rehab2.aac.AacCatalogueEdit(itemsFile)
            val itemsText = edit.text ?: return FixedTopRowWriteResult.WriteFailed
            val trimmed = itemsText.trimStart()
            val rootObject = if (trimmed.startsWith("[")) null else org.json.JSONObject(itemsText)
            val itemsArray = rootObject?.optJSONArray("items")
                ?: if (rootObject == null) org.json.JSONArray(itemsText) else return FixedTopRowWriteResult.WriteFailed
            val updateResult = update(itemsArray)
            if (updateResult != FixedTopRowWriteResult.Success) {
                return updateResult
            }

            AacFixedTopRow.repairMetadata(itemsArray)
            val output = rootObject?.toString(2) ?: itemsArray.toString(2)
            edit.commit(output)
            FixedTopRowWriteResult.Success
        } catch (error: Exception) {
            Log.w("NovaRehabAacTopRow", "Fixed top-row metadata write failed")
            FixedTopRowWriteResult.WriteFailed
        }
    }

    private fun buildLocalAacProfilesReport(overview: LocalAacOverview): String {
        return buildString {
            append(t("screen.pack.c8e87287452c"))
            append(t("screen.pack.295edbf8abcd", "p0" to (if (overview.hasAacItems) t("screen.pack.594b06cffc84") else t("screen.pack.69907b2f67d5"))))
            append(t("screen.pack.3019b1931c16", "p0" to (overview.iconCount)))

            if (overview.profiles.isEmpty()) {
                append(t("screen.pack.a6282e753428"))
                return@buildString
            }

            overview.profiles.forEach { summary ->
                append("- ${summary.displayName}\n")
                append(t("screen.pack.3099baa92d09", "p0" to (summary.fileName)))
                append(t("screen.pack.e4943732edc6", "p0" to (summary.profileId.ifBlank { t("screen.pack.48e3f5b5c135") })))
                append(t("screen.pack.a7b71af6d511", "p0" to (summary.linkedItemCount)))
                append(t("screen.pack.e64b272f787d", "p0" to (summary.missingIconCount)))
                append(t("screen.pack.b7b9d2bf6d2f", "p0" to (formatSize(summary.fileSizeBytes))))
                if (summary.warnings.isNotEmpty()) {
                    append(t("screen.pack.005b70b163e8", "p0" to (summary.warnings.joinToString("; "))))
                }
            }
        }.trimEnd()
    }

    private fun renderLocalProfileActions(overview: LocalAacOverview) {
        localProfileActions.removeAllViews()
        val selectedProfile = loadSelectedProfile()

        overview.profiles.forEach { profile ->
            val isSelected = selectedProfile?.profileId == profile.profileId
            val button = Button(this).apply {
                text = if (isSelected) {
                    t("screen.pack.34e3ec9f0523", "p0" to (profile.displayName))
                } else {
                    t("screen.pack.6de42a891282", "p0" to (profile.displayName))
                }
                isEnabled = !isSelected
                setAllCaps(false)
                setTextColor(0xFFF4F7FA.toInt())
                textSize = 18f
                backgroundTintList = ColorStateList.valueOf(
                    if (isSelected) BUSY_BUTTON_COLOR else SHARE_READY_COLOR
                )
                setOnClickListener {
                    activateLocalProfile(profile)
                }
            }
            localProfileActions.addView(
                button,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    64.dp()
                ).apply {
                    bottomMargin = 12.dp()
                }
            )
        }
    }

    private fun activateLocalProfile(profile: LocalProfileSummary) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date())
        getSharedPreferences(PROFILE_SELECTION_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_PROFILE_ID, profile.profileId)
            .putString(KEY_SELECTED_PROFILE_NAME, profile.displayName)
            .putString(KEY_SELECTED_PROFILE_TIMESTAMP, timestamp)
            .apply()

        txtStatus.text = buildString {
            append(t("screen.pack.bef80966f020"))
            append(t("screen.pack.f53040ea598c", "p0" to (profile.displayName)))
            append(t("screen.pack.57a4938f9349", "p0" to (profile.profileId)))
            append(t("screen.pack.a9d4f877a343"))
        }
        refreshLocalAacOverview()
    }

    private fun buildActiveProfileStatus(): String {
        val selectedProfile = loadSelectedProfile()
            ?: return t("screen.pack.8906560bfaa4")

        return buildString {
            append(t("screen.pack.f3fbd6bdf0b8"))
            append(t("screen.pack.f53040ea598c", "p0" to (selectedProfile.displayName)))
            append(t("screen.pack.2236aca7e51c", "p0" to (selectedProfile.profileId)))
            append(t("screen.pack.e847ddc7b43a", "p0" to com.rehab2.settings.L10n.timestamp(selectedProfile.selectedAt, com.rehab2.settings.L10n.ui(this@AacPackSettingsActivity))))
        }
    }

    private fun buildIconFolderStatus(): String {
        return buildString {
            append(t("screen.pack.be36b51bf3c3"))
            append(formatIconFolderLine("Soča", AacStoragePaths.getIconsSocaDir(this@AacPackSettingsActivity)))
            append('\n')
            append(formatIconFolderLine(t("ui.personalImages"), AacStoragePaths.getIconsCustomDir(this@AacPackSettingsActivity)))
            append('\n')
            append(formatIconFolderLine("ARASAAC", AacStoragePaths.getIconsArasaacDir(this@AacPackSettingsActivity)))
            append(t("screen.pack.e5716f815043"))
            append(t("screen.pack.527c844dd4ec"))
            append(formatSocaStarterFileLine(AacStoragePaths.SOCA_STARTER_WATER_ICON))
            append('\n')
            append(formatSocaStarterFileLine(AacStoragePaths.SOCA_STARTER_WC_ICON))
            append('\n')
            append(formatSocaStarterFileLine(AacStoragePaths.SOCA_STARTER_HELP_ICON))
            append('\n')
            append(formatSocaStarterFileLine(AacStoragePaths.SOCA_STARTER_PAIN_ICON))
        }
    }

    private fun formatIconFolderLine(label: String, dir: File?): String {
        val existsText = t(if (dir?.isDirectory == true) "ui.filePresent" else "ui.fileMissing")
        val pngCount = dir
            ?.takeIf { it.isDirectory }
            ?.listFiles { file -> file.isFile && file.extension.equals("png", ignoreCase = true) }
            ?.size
            ?: 0
        return t("screen.pack.2fb73e07a7bd", "p0" to (label), "p1" to (existsText), "p2" to (pngCount))
    }

    private fun formatSocaStarterFileLine(fileName: String): String {
        val socaDir = AacStoragePaths.getIconsSocaDir(this)
        val file = socaDir?.let { File(it, fileName) }
        val status = if (file?.isFile == true && file.extension.equals("png", ignoreCase = true)) {
            t("ui.filePresent")
        } else {
            t("ui.fileMissing")
        }
        return t("screen.pack.07e3a63ea0ed", "p0" to (fileName), "p1" to (status))
    }

    private fun loadSelectedProfile(): SelectedProfile? {
        val prefs = getSharedPreferences(PROFILE_SELECTION_PREFS_NAME, Context.MODE_PRIVATE)
        val profileId = prefs.getString(KEY_SELECTED_PROFILE_ID, null)?.trim().orEmpty()
        val displayName = prefs.getString(KEY_SELECTED_PROFILE_NAME, null)?.trim().orEmpty()
        val selectedAt = prefs.getString(KEY_SELECTED_PROFILE_TIMESTAMP, null)?.trim().orEmpty()
        if (profileId.isEmpty()) {
            return null
        }
        return SelectedProfile(
            profileId = profileId,
            displayName = displayName.ifBlank { profileId },
            selectedAt = selectedAt.ifBlank { t("screen.pack.48e3f5b5c135") }
        )
    }

    private fun readLocalProfileSummary(profileFile: File): LocalProfileSummary {
        val fallbackName = profileFile.nameWithoutExtension.ifBlank { profileFile.name }
        val fileSizeBytes = profileFile.length()
        val warnings = mutableListOf<String>()
        if (fileSizeBytes <= 0L) {
            warnings += t("screen.pack.3575b3250636")
        }
        val profileText = readTextSafely(profileFile, MAX_PROFILE_PREVIEW_BYTES)
        if (profileText == null) {
            if (fileSizeBytes > MAX_PROFILE_PREVIEW_BYTES.toLong()) {
                warnings += t("screen.pack.00b7c7ffa64b")
            } else if (fileSizeBytes > 0L) {
                warnings += t("screen.pack.de8454c3cdad")
            }
            return LocalProfileSummary(
                fileName = profileFile.name,
                displayName = fallbackName,
                profileId = profileFile.nameWithoutExtension,
                fileSizeBytes = fileSizeBytes,
                warnings = warnings,
                isEmptyOrInvalid = fileSizeBytes <= 0L,
                linkedItemCount = 0,
                missingIconCount = 0
            )
        }

        if (profileText.isBlank()) {
            warnings += t("screen.pack.869e6220db7d")
        }

        return try {
            val json = org.json.JSONObject(profileText)
            val profileName = json.optString("name").trim()
            val profileId = json.optString("id").trim()
            if (profileName.isBlank()) {
                warnings += t("screen.pack.8777a7f58be4")
            }
            if (profileId.isBlank()) {
                warnings += t("screen.pack.f0a197e8644a")
            }
            if (json.length() == 0) {
                warnings += t("screen.pack.8332da702d17")
            }
            LocalProfileSummary(
                fileName = profileFile.name,
                displayName = profileName.ifBlank { fallbackName },
                profileId = profileId.ifBlank { profileFile.nameWithoutExtension },
                fileSizeBytes = fileSizeBytes,
                warnings = warnings,
                isEmptyOrInvalid = fileSizeBytes <= 0L || profileText.isBlank(),
                linkedItemCount = 0,
                missingIconCount = 0
            )
        } catch (error: Exception) {
            warnings += t("screen.pack.170dedd95796")
            LocalProfileSummary(
                fileName = profileFile.name,
                displayName = fallbackName,
                profileId = profileFile.nameWithoutExtension,
                fileSizeBytes = fileSizeBytes,
                warnings = warnings,
                isEmptyOrInvalid = true,
                linkedItemCount = 0,
                missingIconCount = 0
            )
        }
    }

    private fun countLocalIconsSafely(): Int {
        return listOf(
            AacStoragePaths.getIconsCustomDir(this),
            AacStoragePaths.getIconsSocaDir(this),
            AacStoragePaths.getIconsArasaacDir(this)
        ).sumOf { dir ->
            dir
                ?.takeIf { it.isDirectory }
                ?.listFiles { file -> file.isFile }
                ?.size
                ?: 0
        }
    }

    private fun analyzeLocalAacRelations(itemsFile: File?): AacRelationAnalysis {
        val itemsText = itemsFile?.let { readTextSafely(it, MAX_ITEMS_PREVIEW_BYTES) }
            ?: return AacRelationAnalysis.empty()

        return try {
            val itemsArray = when {
                itemsText.trimStart().startsWith("[") -> org.json.JSONArray(itemsText)
                else -> org.json.JSONObject(itemsText).optJSONArray("items") ?: org.json.JSONArray()
            }
            val mutableRelations = mutableMapOf<String, MutableProfileRelation>()
            val itemIds = mutableListOf<String>()
            var orphanItemCount = 0
            var missingIconReferenceCount = 0
            var invalidItemCount = 0
            var invalidIconReferenceCount = 0
            val fixedTopRowItems = mutableListOf<FixedTopRowItem>()
            val availableItems = mutableListOf<AacListItem>()

            for (index in 0 until itemsArray.length()) {
                val item = itemsArray.optJSONObject(index) ?: continue
                val itemWarnings = mutableListOf<String>()
                val itemId = item.optString("id").trim()
                if (itemId.isBlank()) {
                    itemWarnings += t("screen.pack.31b71cc05070")
                } else {
                    itemIds += itemId
                }
                if (!itemHasLabelOrText(item)) {
                    itemWarnings += t("screen.pack.fe6361b202f4")
                }
                val profileIds = itemProfileIds(item)
                if (profileIds.isEmpty()) {
                    orphanItemCount += 1
                    itemWarnings += t("screen.pack.400ffcb97c20")
                }

                val iconStatus = itemIconStatus(item)
                if (iconStatus.isMissing) {
                    missingIconReferenceCount += 1
                }
                if (iconStatus.isInvalid) {
                    invalidIconReferenceCount += 1
                    itemWarnings += t("screen.pack.79bba192456e")
                }
                if (itemWarnings.isNotEmpty()) {
                    invalidItemCount += 1
                }
                if (itemId.isNotBlank()) {
                    val manualPages = manualPlacementPageIds(item)
                    val children = stringArrayValues(item.optJSONArray("children"))
                    availableItems += AacListItem(
                        itemId = itemId,
                        label = itemLabel(item),
                        speechText = item.optString("speechText")
                            .ifBlank { item.optString("speakTextSl") }
                            .ifBlank { item.optString("text") },
                        iconSource = itemIconSource(item),
                        imagePath = item.optString("imagePath")
                            .ifBlank { item.optString("image_path") }
                            .ifBlank { item.optString("icon") },
                        fixedTopRowPosition = itemFixedTopRowPosition(item),
                        pageCount = manualPages.size,
                        subiconCount = children.size,
                        translationStatus = itemTranslationStatus(item, loadAacActiveLanguages())
                    )
                }
                val fixedTopRowPosition = itemFixedTopRowPosition(item)
                if (fixedTopRowPosition != null && itemId.isNotBlank()) {
                    fixedTopRowItems += FixedTopRowItem(
                        position = fixedTopRowPosition,
                        label = itemLabel(item),
                        itemId = itemId
                    )
                }

                profileIds.forEach { profileId ->
                    val relation = mutableRelations.getOrPut(profileId) { MutableProfileRelation() }
                    relation.itemCount += 1
                    if (iconStatus.isMissing) {
                        relation.missingIconCount += 1
                    }
                }
            }
            val duplicateItemIdCount = itemIds
                .groupingBy { itemId -> itemId }
                .eachCount()
                .count { (_, count) -> count > 1 }

            AacRelationAnalysis(
                profileRelations = mutableRelations.mapValues { (_, relation) ->
                    ProfileRelation(
                        itemCount = relation.itemCount,
                        missingIconCount = relation.missingIconCount
                    )
                },
                orphanItemCount = orphanItemCount,
                missingIconReferenceCount = missingIconReferenceCount,
                duplicateItemIdCount = duplicateItemIdCount,
                invalidItemCount = invalidItemCount,
                invalidIconReferenceCount = invalidIconReferenceCount,
                fixedTopRowItems = fixedTopRowItems
                    .sortedWith(compareBy<FixedTopRowItem> { it.position }.thenBy { it.itemId })
                    .distinctBy { it.position },
                availableItems = availableItems
                    .sortedWith(compareBy<AacListItem> { it.label.ifBlank { it.itemId }.lowercase(Locale.ROOT) }.thenBy { it.itemId })
                    .distinctBy { it.itemId }
            )
        } catch (error: Exception) {
            AacRelationAnalysis.empty()
        }
    }

    private fun itemHasLabelOrText(item: org.json.JSONObject): Boolean {
        return listOf("label", "labelSl", "labelUk", "labelEn", "text", "speakTextSl", "name")
            .any { key -> (item.opt(key) as? String)?.isNotBlank() == true } ||
            listOf("labelByLanguage", "speechTextByLanguage").any { field ->
                item.optJSONObject(field)?.let { map -> map.keys().asSequence().any { (map.opt(it) as? String)?.isNotBlank() == true } } == true
            }
    }

    /** Read a stored translation only; do not copy a displayed fallback into another language. */
    private fun storedItemLabel(item: org.json.JSONObject, language: String): String {
        (item.optJSONObject("labelByLanguage")?.opt(language) as? String)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        val legacyKey = when(language) { "sl" -> "labelSl"; "uk" -> "labelUk"; "en" -> "labelEn"; else -> null }
        legacyKey?.let { (item.opt(it) as? String)?.trim()?.takeIf { value -> value.isNotBlank() }?.let { value -> return value } }
        if(language == item.optString("baseLanguage").ifBlank { "sl" }) {
            listOf("label", "text", "name").forEach { key ->
                (item.opt(key) as? String)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return ""
    }

    private fun itemLabel(item: org.json.JSONObject): String = storedItemLabel(item, com.rehab2.settings.L10n.ui(this))
        .ifBlank { storedItemLabel(item, item.optString("baseLanguage").ifBlank { "sl" }) }
        .ifBlank { (item.opt("speakTextSl") as? String).orEmpty().trim() }

    private fun itemFixedTopRowPosition(item: org.json.JSONObject): Int? {
        return AacFixedTopRow.positions[item.optString("id").trim()]
    }

    private fun itemProfileIds(item: org.json.JSONObject): List<String> {
        val directIds = listOf("profileId", "profile_id", "profile")
            .mapNotNull { key ->
                val profileId = item.optString(key).trim()
                if (profileId.isEmpty()) null else profileId
            }
        val arrayIds = listOf("profileIds", "profile_ids", "profiles")
            .flatMap { key -> stringArrayValues(item.optJSONArray(key)) }
        return (directIds + arrayIds).distinct()
    }

    private fun stringArrayValues(array: org.json.JSONArray?): List<String> {
        if (array == null) {
            return emptyList()
        }
        return buildList {
            for (index in 0 until array.length()) {
                val value = array.optString(index).trim()
                if (value.isNotEmpty()) {
                    add(value)
                }
            }
        }
    }

    private fun itemIconStatus(item: org.json.JSONObject): IconReferenceStatus {
        val imagePath = item.optString("imagePath")
            .ifBlank { item.optString("image_path") }
            .ifBlank { item.optString("icon") }
            .trim()
        if (imagePath.isBlank()) {
            return IconReferenceStatus(isMissing = false, isInvalid = false)
        }
        val rawIconSource = item.optString("iconSource").ifBlank { item.optString("icon_source") }
        val iconSource = parseLocalIconSource(rawIconSource)
        val invalidSource = rawIconSource.isNotBlank() && iconSource == null
        val invalidPath = isInvalidIconPath(imagePath)
        if (invalidSource || invalidPath) {
            return IconReferenceStatus(isMissing = false, isInvalid = true)
        }
        if (iconSource == null || iconSource == IconSource.SYSTEM) {
            return IconReferenceStatus(isMissing = false, isInvalid = false)
        }
        val resolvedIcon = AacStoragePaths.resolveIconFile(this, imagePath, iconSource)
        return IconReferenceStatus(
            isMissing = resolvedIcon != null && !resolvedIcon.exists(),
            isInvalid = resolvedIcon == null
        )
    }

    private fun parseLocalIconSource(rawSource: String): IconSource? {
        return when (rawSource.trim().uppercase(Locale.ROOT)) {
            "SOCA" -> IconSource.SOCA
            "ARASAAC" -> IconSource.ARASAAC
            "CUSTOM", "CUSTOM_PHOTO" -> IconSource.CUSTOM_PHOTO
            "PATIENT", "PATIENT_PHOTO" -> IconSource.PATIENT_PHOTO
            "PLACE", "PLACE_PHOTO" -> IconSource.PLACE_PHOTO
            "SYSTEM", "" -> IconSource.SYSTEM
            else -> null
        }
    }

    private fun itemIconSource(item: org.json.JSONObject): IconSource {
        val rawIconSource = item.optString("iconSource").ifBlank { item.optString("icon_source") }
        return parseLocalIconSource(rawIconSource) ?: IconSource.SYSTEM
    }

    private fun isInvalidIconPath(imagePath: String): Boolean {
        val normalizedPath = imagePath.replace('\\', '/')
        return normalizedPath.contains("../") ||
            normalizedPath.startsWith("/") ||
            Regex("^[A-Za-z]:").containsMatchIn(normalizedPath)
    }

    private fun readTextSafely(file: File, maxBytes: Int): String? {
        return try {
            if (!file.isFile || file.length() > maxBytes.toLong()) {
                return null
            }
            file.readText(Charsets.UTF_8)
        } catch (error: Exception) {
            null
        }
    }

    private fun lastImportSummary(): String {
        val report = loadImportReports().firstOrNull()?.let(::renderImportReport) ?: return t("screen.zip.48e3f5b5c135")
        return report.lineSequence().firstOrNull()?.ifBlank { null } ?: t("screen.pack.48e3f5b5c135")
    }

    private data class LocalAacOverview(
        val profiles: List<LocalProfileSummary>,
        val hasAacItems: Boolean,
        val iconCount: Int,
        val duplicateProfileIdCount: Int,
        val relationAnalysis: AacRelationAnalysis,
        val lastImportSummary: String
    ) {
        val suspiciousProfileCount: Int
            get() = profiles.count { it.warnings.isNotEmpty() }

        val emptyOrInvalidProfileCount: Int
            get() = profiles.count { it.isEmptyOrInvalid }

        val zeroItemProfileCount: Int
            get() = profiles.count { it.linkedItemCount == 0 }

        val orphanItemCount: Int
            get() {
                val localProfileIds = profiles.map { it.profileId }.toSet()
                val missingProfileItemCount = relationAnalysis.profileRelations
                    .filterKeys { profileId -> profileId !in localProfileIds }
                    .values
                    .sumOf { relation -> relation.itemCount }
                return relationAnalysis.orphanItemCount + missingProfileItemCount
            }
    }

    private data class LocalProfileSummary(
        val fileName: String,
        val displayName: String,
        val profileId: String,
        val fileSizeBytes: Long,
        val warnings: List<String>,
        val isEmptyOrInvalid: Boolean,
        val linkedItemCount: Int,
        val missingIconCount: Int
    )

    private data class DomProfileCountDebug(
        val countSource: String,
        val filePath: String,
        val profileId: String,
        val loadedItemIds: String,
        val loadedItemIdsCount: Int,
        val displayedCount: Int
    )

    private data class AacRelationAnalysis(
        val profileRelations: Map<String, ProfileRelation>,
        val orphanItemCount: Int,
        val missingIconReferenceCount: Int,
        val duplicateItemIdCount: Int,
        val invalidItemCount: Int,
        val invalidIconReferenceCount: Int,
        val fixedTopRowItems: List<FixedTopRowItem>,
        val availableItems: List<AacListItem>
    ) {
        companion object {
            fun empty(): AacRelationAnalysis {
                return AacRelationAnalysis(
                    profileRelations = emptyMap(),
                    orphanItemCount = 0,
                    missingIconReferenceCount = 0,
                    duplicateItemIdCount = 0,
                    invalidItemCount = 0,
                    invalidIconReferenceCount = 0,
                    fixedTopRowItems = emptyList(),
                    availableItems = emptyList()
                )
            }
        }
    }

    private data class FixedTopRowItem(
        val position: Int,
        val label: String,
        val itemId: String
    )

    private data class AacListItem(
        val itemId: String,
        val label: String,
        val speechText: String,
        val iconSource: IconSource,
        val imagePath: String,
        val fixedTopRowPosition: Int?,
        val pageCount: Int,
        val subiconCount: Int,
        val translationStatus: ItemTranslationStatus
    ) {
        fun matchesLibrarySearch(searchText: String): Boolean {
            if (searchText.isBlank()) return true
            return itemId.lowercase(Locale.ROOT).contains(searchText) ||
                label.lowercase(Locale.ROOT).contains(searchText) ||
                speechText.lowercase(Locale.ROOT).contains(searchText)
        }
    }

    private data class AacItemUsage(
        val itemId: String,
        val label: String,
        val iconSource: IconSource,
        val pageUsages: List<AacItemPageUsage>,
        val parentItems: List<UsageItemRef>,
        val childItems: List<UsageItemRef>,
        val fixedTopRowPosition: Int?,
        val translatedLanguages: List<String>,
        val missingLanguages: List<String>,
        val hasQuestion: Boolean
    )

    private data class AacItemPageUsage(
        val pageId: String,
        val pageTitle: String,
        val position5x5: Int
    )

    private data class BulkPlacementPreview(
        val pageId: String,
        val startPosition: Int,
        val toPlace: List<String>,
        val skippedLines: List<String>,
        val hasEnoughSpace: Boolean
    )

    private data class UsageItemRef(
        val itemId: String,
        val label: String
    )

    private data class UsageNavigationRow(
        val label: String,
        val action: () -> Unit
    )

    private data class PatientPage(
        val pageId: String,
        val pageTitle: String
    )

    private data class PlacementCellItem(
        val itemId: String,
        val label: String,
        val iconSource: IconSource,
        val imagePath: String,
        val fixedTopRowPosition: Int?,
        val isFixedTopRowCell: Boolean,
        val targetPageId: String?,
        val translationStatus: ItemTranslationStatus
    )

    private data class CommunicatorStructure(
        val pages: List<StructurePage>
    )

    private data class StructurePage(
        val pageId: String,
        val pageTitle: String,
        val items: List<StructureItem>
    )

    private data class StructureItem(
        val itemId: String,
        val label: String,
        val position: Int,
        val children: List<StructureItem>,
        val translationStatus: ItemTranslationStatus
    )

    private data class TranslationStatus(
        val languages: List<String>,
        val translatedCount: Int,
        val missingCount: Int,
        val pendingCount: Int
    ) {
        companion object {
            fun empty(languages: List<String>): TranslationStatus {
                return TranslationStatus(
                    languages = languages,
                    translatedCount = 0,
                    missingCount = 0,
                    pendingCount = 0
                )
            }
        }
    }

    private data class SubiconDashboardStatus(
        val parentCount: Int,
        val childCount: Int,
        val orphanCount: Int
    ) {
        companion object {
            fun empty(): SubiconDashboardStatus {
                return SubiconDashboardStatus(
                    parentCount = 0,
                    childCount = 0,
                    orphanCount = 0
                )
            }
        }
    }

    private data class PageWorkspaceDiagnostics(
        val subiconCount: Int,
        val missingTranslations: Int,
        val missingImages: Int,
        val duplicatePlacements: Int,
        val warningLines: List<String>
    )

    private enum class ItemTranslationStatus(val labelKey: String) {
        TRANSLATED("screen.pack.ItemTranslationStatus.TRANSLATED"),
        MISSING("screen.pack.ItemTranslationStatus.MISSING"),
        PENDING("screen.pack.ItemTranslationStatus.PENDING")
    }

    private enum class TherapistIconSourceFilter(val labelKey: String) {
        ALL("screen.pack.TherapistIconSourceFilter.ALL"),
        SOCA("screen.pack.TherapistIconSourceFilter.SOCA"),
        CUSTOM("screen.pack.TherapistIconSourceFilter.CUSTOM"),
        ARASAAC("screen.pack.TherapistIconSourceFilter.ARASAAC"),
        SYSTEM("screen.pack.TherapistIconSourceFilter.SYSTEM");

        fun matches(iconSource: IconSource): Boolean {
            return when (this) {
                ALL -> true
                SOCA -> iconSource == IconSource.SOCA
                CUSTOM -> iconSource == IconSource.CUSTOM ||
                    iconSource == IconSource.CUSTOM_PHOTO ||
                    iconSource == IconSource.PATIENT ||
                    iconSource == IconSource.PATIENT_PHOTO ||
                    iconSource == IconSource.PLACE_PHOTO
                ARASAAC -> iconSource == IconSource.ARASAAC
                SYSTEM -> iconSource == IconSource.SYSTEM
            }
        }
    }

    private enum class TherapistTranslationFilter(val label: String) {
        ALL("ALL"),
        TRANSLATED("TRANSLATED"),
        MISSING("MISSING"),
        PENDING("PENDING");

        fun matches(status: ItemTranslationStatus): Boolean {
            return when (this) {
                ALL -> true
                TRANSLATED -> status == ItemTranslationStatus.TRANSLATED
                MISSING -> status == ItemTranslationStatus.MISSING
                PENDING -> status == ItemTranslationStatus.PENDING
            }
        }
    }

    private enum class TherapistPageUsageFilter(val label: String) {
        ALL("ALL"),
        NOT_USED("NOT_USED"),
        USED_ON_PAGE("USED_ON_PAGE");

        fun matches(pageCount: Int): Boolean {
            return when (this) {
                ALL -> true
                NOT_USED -> pageCount == 0
                USED_ON_PAGE -> pageCount > 0
            }
        }
    }

    private enum class LibraryIconSource(val key: String, val labelKey: String) {
        SOCA("soca", "screen.pack.LibraryIconSource.SOCA"),
        CUSTOM("custom", "screen.pack.LibraryIconSource.CUSTOM"),
        ARASAAC("arasaac", "screen.pack.LibraryIconSource.ARASAAC");

        fun matches(iconSource: IconSource): Boolean {
            return when (this) {
                SOCA -> iconSource == IconSource.SOCA
                CUSTOM -> iconSource == IconSource.CUSTOM ||
                    iconSource == IconSource.CUSTOM_PHOTO ||
                    iconSource == IconSource.PATIENT ||
                    iconSource == IconSource.PATIENT_PHOTO ||
                    iconSource == IconSource.PLACE_PHOTO
                ARASAAC -> iconSource == IconSource.ARASAAC
            }
        }

        companion object {
            fun fromKey(value: String): LibraryIconSource? {
                return values().firstOrNull { it.key == value.trim().lowercase(Locale.ROOT) }
            }
        }
    }

    private enum class FixedTopRowWriteResult {
        Success,
        ItemsFileMissing,
        ItemNotFound,
        WriteFailed
    }

    private enum class AacItemEditorWriteResult {
        SuccessCreated,
        SuccessUpdated,
        WriteFailed
    }

    private enum class AacMetadataWriteResult {
        Success,
        ItemNotFound,
        WriteFailed
    }

    private data class ProfileRelation(
        val itemCount: Int,
        val missingIconCount: Int
    )

    private data class MutableProfileRelation(
        var itemCount: Int = 0,
        var missingIconCount: Int = 0
    )

    private data class IconReferenceStatus(
        val isMissing: Boolean,
        val isInvalid: Boolean
    )

    private data class SelectedProfile(
        val profileId: String,
        val displayName: String,
        val selectedAt: String
    )

    private fun Int.dp(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }

    private sealed class TestZipResult {
        data class Success(
            val zipFile: File,
            val fileCount: Int
        ) : TestZipResult()

        data class Failure(val reason: com.rehab2.settings.L10n.Message) : TestZipResult()
    }
}
