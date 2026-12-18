package com.rehab2

import com.rehab2.aac.ai.AacObservation
import com.rehab2.aac.ai.AacEventType

import com.rehab2.aac.AacHomeLayout
import com.rehab2.aac.AacFixedTopRow

import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.rehab2.aac.AacAudioPlayer
import com.rehab2.aac.AacCommunicationContext
import com.rehab2.aac.AacCommunicationContextPrefs
import com.rehab2.aac.AacContextSuggestions
import com.rehab2.aac.AacGuidedFollowUpSettings
import com.rehab2.aac.AacItem
import com.rehab2.aac.AacLabelMode
import com.rehab2.aac.AacLanguageResolver
import com.rehab2.aac.AacLocalStorage
import com.rehab2.aac.AacLocalizedTextResolver
import com.rehab2.aac.AacPage
import com.rehab2.aac.AacProfileStore
import com.rehab2.aac.AacRepository
import com.rehab2.aac.AacSentenceBuilder
import com.rehab2.aac.AacSentenceItem
import com.rehab2.aac.AacSentenceStateManager
import com.rehab2.aac.AacSpeechTimingSettings
import com.rehab2.aac.AacStoragePaths
import com.rehab2.aac.AacUsageStats
import com.rehab2.aac.AacV2JsonParser
import com.rehab2.aac.AacV2PageAdapter
import com.rehab2.aac.AacVendingScenario
import java.io.File

private fun logTechnical(tag: String, message: String) {
    val safe = com.rehab2.aac.TechnicalAudioEvent.redact(message)
    if (safe.isNotBlank()) android.util.Log.d(tag, safe)
}

class AacCommunicatorActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg args: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *args)
    private fun patientText(key: String): String = if (languageCode in com.rehab2.settings.L10n.supported())
        com.rehab2.settings.L10n.text(key, languageCode) else ""
    // These are newly constructed fallback controls, never replacements for patient-authored items.
    private fun builtinTexts(item: AacItem, concept: String): AacItem = item.copy(
        labelByLanguage = com.rehab2.settings.L10n.supported().associateWith { com.rehab2.settings.L10n.text("content.aac.word.$concept.label", it) },
        speechTextByLanguage = com.rehab2.settings.L10n.supported().associateWith { com.rehab2.settings.L10n.text("content.aac.word.$concept.speech", it) }
    )
    // Speech modes stay separate so tile feedback, sentence composition, and future
    // learning/message flows can share AAC items without double-speaking one tap.
    private enum class SpeechMode {
        SINGLE_ICON,
        SENTENCE
    }

    private data class DeferredSingleIconSpeech(
        val text: String,
        val requestId: Int,
        val delayMs: Long
    )

    private lateinit var repository: AacRepository
    private var personalContentStamp = ""
    private val pageHistory = ArrayDeque<String>()
    private val sentenceManager = AacSentenceStateManager()
    private var currentV2ItemsById: Map<String, AacItem> = emptyMap()
    private val currentV2VisibleHistory: ArrayDeque<List<AacItem>> = ArrayDeque()
    private var currentVisibleItems: List<AacItem> = emptyList()
    private var currentContextSuggestionIds: List<String> = emptyList()
    private var currentV2RootItems: List<AacItem> = emptyList()
    private lateinit var audioPlayer: AacAudioPlayer
    private val autoSpeakHandler = Handler(Looper.getMainLooper())
    private var pendingSingleIconSpeak: Runnable? = null
    private var deferredSingleIconSpeech: DeferredSingleIconSpeech? = null
    private var pendingAutoSpeakSentence: Runnable? = null
    private var pendingPartialAutoReturn: Runnable? = null
    private var pendingSentenceKeepsFollowUpOpen = false
    private var activeSentenceKeepsFollowUpOpen = false
    private var isSpeakingSentence = false
    private var isSpeakingSingleIcon = false
    private var lastSpeechRequestId = 0
    private var pendingSpeechMode: SpeechMode? = null
    private var activeSpeechMode: SpeechMode? = null
    private var aacGridSize = DEFAULT_AAC_GRID_SIZE
    private var persistentTopRowEnabled = true
    private var persistentTopRowCount = DEFAULT_PERSISTENT_TOP_ROW_COUNT
    private var persistentTopRowItemIds: List<String> = DEFAULT_PERSISTENT_TOP_ROW_ITEM_IDS
    private lateinit var txtTitle: TextView
    private lateinit var txtPath: TextView
    private lateinit var btnBackNav: Button
    private lateinit var sentenceBar: View
    private lateinit var txtPrompt: TextView
    private lateinit var txtSentence: TextView
    private lateinit var btnOpenDrinksV2Test: Button
    private lateinit var btnSpeakSentence: Button
    private lateinit var btnClearSentence: Button
    private lateinit var recycler: RecyclerView
    private var contentPageIndex = 0
    private var contentPageCount = 1
    private lateinit var txtWaterTraceDebug: TextView
    private var labelMode: AacLabelMode = AacLabelMode.DEFAULT
    private var languageCode: String = AacLanguageResolver.DEFAULT_LANGUAGE_CODE
    private var speechTimingSettings: AacSpeechTimingSettings = AacSpeechTimingSettings()
    private var guidedFollowUpSettings: AacGuidedFollowUpSettings = AacGuidedFollowUpSettings()
    private var activeAacProfileId: String = AacProfileStore.DEFAULT_PROFILE_ID
    private var aacCommunicationContext: AacCommunicationContext = AacCommunicationContext.NORMAL_COMMUNICATION
    private var realWorldHelpersEnabled = true
    private var singleIconSpeechOccurredInCurrentSentence = false
    private var sentenceCompositionStartedAt = 0L
    private var lastIconClickAt = 0L
    private var lastSpeechEndedAt = 0L
    private var pendingVendingDigitsSpeech: String? = null
    private var currentPageId: String = "home"
    private var waterPageModelChildrenCount: Int = -1
    private var waterBeforeAdapterChildrenCount: Int = -1
    private var waterAdapterBindChildrenCount: Int = -1
    private var waterClickItemChildrenCount: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AacHomeLayout.initialize(this)
        com.rehab2.aac.AacContentBootstrap.ensurePatientStartupContent(this, com.rehab2.aac.AacStarterContentV1.items())
        com.rehab2.aac.AacPatientVoiceSettings.bind(this)
        AacObservation.initialize(applicationContext)
        setContentView(R.layout.activity_aac_communicator)
        addWaterTraceDebugView()
        repository = AacRepository(this)
        audioPlayer = AacAudioPlayer(this)
        audioPlayer.setSpeechListener(object : AacAudioPlayer.SpeechListener {
            override fun onSpeechStarted() {
                activeSpeechMode = pendingSpeechMode
                logTechnical(TAG, "AAC_INPUT speech_started inputLocked=false mode=$activeSpeechMode")
                when (activeSpeechMode) {
                    SpeechMode.SENTENCE -> {
                        isSpeakingSentence = true
                        isSpeakingSingleIcon = false
                    }
                    SpeechMode.SINGLE_ICON -> {
                        isSpeakingSingleIcon = true
                        isSpeakingSentence = false
                    }
                    null -> Unit
                }
                logTechnical(TAG, "AAC_SPEECH SPEECH_STARTED mode=$activeSpeechMode")
            }

            override fun onSpeechCompleted() {
                if(finishQuestionReply("completed"))return
                if (finishTerminalSelection()) return
                com.rehab2.aac.LiveTestSession.record("input_ready")
                val completedMode = activeSpeechMode
                lastSpeechEndedAt = System.currentTimeMillis()
                logTechnical(TAG, "AAC_INPUT speech_completed inputLocked=false mode=$completedMode")
                logTechnical(TAG, "AAC_SPEECH SPEECH_COMPLETED mode=$completedMode")
                val keepFollowUpOpen = activeSentenceKeepsFollowUpOpen
                resetSpeechState("completed")
                if (completedMode == SpeechMode.SENTENCE) {
                    resetSentenceCompositionTracking()
                    if (keepFollowUpOpen) {
                        schedulePartialAutoReturnIfNeeded()
                        speakPendingVendingDigitsIfNeeded()
                        return
                    }
                    if (speechTimingSettings.clearSentenceAfterSentenceEnabled) {
                        logTechnical(TAG, "AAC_SENTENCE CLEAR_AFTER_SENTENCE_COMPLETED")
                        sentenceManager.clear()
                        updateSentenceBar()
                    }
                    if (speechTimingSettings.returnToRootAfterSentenceEnabled) {
                        returnToRootMenuAfterSentence()
                    }
                    speakPendingVendingDigitsIfNeeded()
                } else if (completedMode == SpeechMode.SINGLE_ICON) {
                    scheduleDeferredSingleIconSpeechAfterCurrent()
                }
            }

            override fun onSpeechCancelled() {
                if(finishQuestionReply("cancelled"))return
                if (finishTerminalSelection()) return
                lastSpeechEndedAt = System.currentTimeMillis()
                logTechnical(TAG, "AAC_INPUT speech_cancelled inputLocked=false mode=$activeSpeechMode")
                logTechnical(TAG, "AAC_SPEECH SPEECH_CANCELLED mode=$activeSpeechMode")
                pendingVendingDigitsSpeech = null
                resetSpeechState("cancelled")
            }

            override fun onSpeechError() {
                if(finishQuestionReply("error"))return
                if (finishTerminalSelection()) return
                val errorMode = activeSpeechMode
                lastSpeechEndedAt = System.currentTimeMillis()
                logTechnical(TAG, "AAC_INPUT speech_error inputLocked=false mode=$errorMode")
                logTechnical(TAG, "AAC_SPEECH SPEECH_ERROR mode=$errorMode")
                pendingVendingDigitsSpeech = null
                resetSpeechState("error")
                if (errorMode == SpeechMode.SINGLE_ICON) {
                    scheduleDeferredSingleIconSpeechAfterCurrent()
                }
            }
        })

        logTechnical(TAG, "AAC_STORAGE ensureStructure=${AacLocalStorage.ensureStructure(this)}")
        logTechnical(TAG, "AAC_STORAGE seedBundledDefaultPages=${AacLocalStorage.seedBundledDefaultPages(this)}")
        logTechnical(TAG, "AAC_STORAGE seedBundledAudio=${AacLocalStorage.seedBundledTestAudio(this)}")

        txtTitle = findViewById(R.id.txtAacTitle)
        txtPath = findViewById(R.id.txtAacPath)
        btnBackNav = findViewById(R.id.btnAacBackNav)
        sentenceBar = findViewById(R.id.aacSentenceBar)
        txtPrompt = findViewById(R.id.txtAacPrompt)
        txtSentence = findViewById(R.id.txtAacSentence)
        btnOpenDrinksV2Test = findViewById(R.id.btnOpenDrinksV2Test)
        btnOpenDrinksV2Test.text = t("screen.communicator.drinks")
        btnSpeakSentence = findViewById(R.id.btnAacSpeakSentence)
        btnClearSentence = findViewById(R.id.btnAacClearSentence)
        recycler = findViewById(R.id.recyclerAacTiles)
        if(questionChoicePanel==null)questionChoicePanel=com.rehab2.aac.QuestionChoicePanel(this,recycler,::speakQuestionAnswer)
        findViewById<Button>(R.id.btnAacPreviousContentPage).setOnClickListener {
            if (contentPageIndex > 0) {
                contentPageIndex--
                showItems(currentVisibleItems, resetPaging = false)
            }
        }
        findViewById<Button>(R.id.btnAacNextContentPage).setOnClickListener {
            if (contentPageIndex < contentPageCount - 1) {
                contentPageIndex++
                showItems(currentVisibleItems, resetPaging = false)
            }
        }
        readAacGridSize()
        recycler.layoutManager = createAacGridLayoutManager()
        labelMode = readAacLabelMode()
        languageCode = AacLanguageResolver.readSelectedLanguageCode(this)
        speechTimingSettings = AacSpeechTimingSettings.read(this)
        guidedFollowUpSettings = AacGuidedFollowUpSettings.read(this)
        AacProfileStore.applyProfileDefaultsIfNeeded(this)
        activeAacProfileId = AacProfileStore.getActiveAacProfile(this).id
        aacCommunicationContext = AacProfileStore.getActiveAacContext(this)
        realWorldHelpersEnabled = AacCommunicationContextPrefs.areRealWorldHelpersEnabled(this)
        readPersistentTopRowSettings()

        btnSpeakSentence.setOnClickListener {
            cancelPendingSpeech()
            speakCurrentSentence()
        }
        btnClearSentence.setOnClickListener {
            cancelPendingSpeech()
            sentenceManager.clear()
            resetSentenceCompositionTracking()
            currentV2VisibleHistory.clear()
            clearPromptText()
            returnToRootMenuAfterClear()
            updateSentenceBar()
            observeAac(AacEventType.SENTENCE_CLEARED)
        }
        btnBackNav.setOnClickListener {
            cancelPendingSpeech()
            recordBackCorrection()
            goBack()
        }
        setupQuickAccessRow()
        btnOpenDrinksV2Test.setOnClickListener {
            resetWaterTraceDebug()
            updateWaterTraceDebug("PIJAČE")
            openDrinksCategory()
        }

        val homePage = repository.loadHomePage()
        showPage(homePage)
        showRepositoryDebugStatus()
    }

    override fun onResume() {
        super.onResume()
        // Monitoring must not resize the patient's grid or offer automatic answers.
        questionChoicePanel?.resume()
        AacHomeLayout.initialize(this)
        com.rehab2.aac.LiveTestSession.attach(this)
        val updatedLabelMode = readAacLabelMode()
        val updatedPersonalContentStamp = com.rehab2.aac.AacPatientVoiceSettings.stamp(this) + ":layout=" + AacHomeLayout.enabled(this)
        val updatedLanguageCode = AacLanguageResolver.readSelectedLanguageCode(this)
        val updatedSpeechTimingSettings = AacSpeechTimingSettings.read(this)
        val updatedGuidedFollowUpSettings = AacGuidedFollowUpSettings.read(this)
        AacProfileStore.applyProfileDefaultsIfNeeded(this)
        val updatedProfileId = AacProfileStore.getActiveAacProfile(this).id
        val updatedCommunicationContext = AacProfileStore.getActiveAacContext(this)
        val updatedRealWorldHelpersEnabled = AacCommunicationContextPrefs.areRealWorldHelpersEnabled(this)
        val oldGridSize = aacGridSize
        val oldTopRowEnabled = persistentTopRowEnabled
        val oldTopRowCount = persistentTopRowCount
        val oldTopRowItemIds = persistentTopRowItemIds
        readAacGridSize()
        readPersistentTopRowSettings()
        if (
            updatedPersonalContentStamp != personalContentStamp ||
            updatedLabelMode != labelMode ||
            updatedLanguageCode != languageCode ||
            updatedSpeechTimingSettings != speechTimingSettings ||
            updatedGuidedFollowUpSettings != guidedFollowUpSettings ||
            updatedProfileId != activeAacProfileId ||
            updatedCommunicationContext != aacCommunicationContext ||
            updatedRealWorldHelpersEnabled != realWorldHelpersEnabled ||
            oldGridSize != aacGridSize ||
            oldTopRowEnabled != persistentTopRowEnabled ||
            oldTopRowCount != persistentTopRowCount ||
            oldTopRowItemIds != persistentTopRowItemIds
        ) {
            personalContentStamp = updatedPersonalContentStamp
            labelMode = updatedLabelMode
            languageCode = updatedLanguageCode
            setupQuickAccessRow()
            speechTimingSettings = updatedSpeechTimingSettings
            guidedFollowUpSettings = updatedGuidedFollowUpSettings
            activeAacProfileId = updatedProfileId
            aacCommunicationContext = updatedCommunicationContext
            realWorldHelpersEnabled = updatedRealWorldHelpersEnabled
            applyAacGridSize()
            if (currentVisibleItems.isNotEmpty()) {
                showPage(repository.loadHomePage())
            }
            updateSentenceBar()
        }
    }

    override fun onDestroy() {
        questionChoicePanel?.close()
        cancelPendingSpeech()
        cancelPendingPartialAutoReturn()
        audioPlayer.setSpeechListener(null)
        audioPlayer.release()
        super.onDestroy()
    }

    override fun onPause() {
        questionChoicePanel?.pause()
        cancelPendingSpeech()
        audioPlayer.stopCurrentSpeech()
        cancelPendingPartialAutoReturn()
        super.onPause()
    }

    private fun showPage(page: AacPage) {
        currentPageId = page.pageId
        txtTitle.text = buildTitleText(page.titleFor(languageCode))
        updateNavigationChrome(page.titleFor(languageCode))
        if (isV2Page(page)) {
            currentV2ItemsById = page.items.associateBy { it.id }
            currentV2RootItems = getV2RootItems(page.items)
            currentV2VisibleHistory.clear()
            sentenceBar.visibility = View.VISIBLE
            clearPromptText()
            updateSentenceBar()
            showItems(currentV2RootItems)
            if (page.pageId == DRINKS_CATEGORY_PAGE_ID) {
                showDrinksCategoryWaterLog(page)
            }
        } else {
            clearV2State()
            showItems(page.items)
        }
    }

    private fun showItems(items: List<AacItem>, resetPaging: Boolean = true) {
        if (resetPaging) contentPageIndex = 0
        currentVisibleItems = items
        applyAacGridSize()
        val waterItem = items.firstOrNull { it.id == WATER_NODE_ID }
        waterBeforeAdapterChildrenCount = waterItem?.children?.size ?: -1
        logWaterTrace("before adapter", waterItem)
        updateWaterTraceDebug("before adapter")
        val displayedItems = contentPageItems(items)
        findViewById<Button>(R.id.btnAacPreviousContentPage).isEnabled = contentPageIndex > 0
        findViewById<Button>(R.id.btnAacNextContentPage).isEnabled = contentPageIndex < contentPageCount - 1
        findViewById<TextView>(R.id.txtAacContentPage).text = "${contentPageIndex + 1} / $contentPageCount"
        currentContextSuggestionIds = AacContextSuggestions.suggest(
            context = this,
            currentPageId = currentPageId,
            visibleItems = displayedItems,
            recentItems = recentSentenceAacItems()
        )
        recycler.adapter = AacAdapter(
            items = displayedItems,
            gridSize = getAacGridSize(),
            labelMode = if (AacHomeLayout.enabled(this) && currentV2VisibleHistory.isEmpty() && currentPageId == "home") AacLabelMode.NORMAL else labelMode,
            languageCode = languageCode,
            suggestionIds = currentContextSuggestionIds.toSet(),
            onItemClick = { item ->
                val observedPage = currentPageId
                handleItemClick(item)
                observeAac(AacEventType.ICON_ACTIVATED, item.id, observedPage)
            },
            onWaterBindTrace = { item ->
                waterAdapterBindChildrenCount = item.children.size
                updateWaterTraceDebug("adapter bind")
            }
        )
        updateNavigationChrome(txtTitle.text.toString().lineSequence().firstOrNull().orEmpty())
        com.rehab2.aac.LiveTestSession.record("page_shown")
        observeAacPageOpened(displayedItems)
    }

    private fun recentSentenceAacItems(): List<AacItem> {
        if (currentV2ItemsById.isEmpty()) {
            return emptyList()
        }
        val itemsByConceptId = currentV2ItemsById.values
            .mapNotNull { item -> item.conceptId?.takeIf { it.isNotBlank() }?.let { conceptId -> conceptId to item } }
            .toMap()
        return sentenceManager.getItems().mapNotNull { sentenceItem ->
            currentV2ItemsById[sentenceItem.conceptId] ?:
                itemsByConceptId[sentenceItem.conceptId] ?:
                currentV2ItemsById[sentenceItem.text] ?:
                itemsByConceptId[sentenceItem.text]
        }
    }

    private fun buildMissPersonTerminalSentence(item: AacItem): String? {
        if (!item.id.startsWith("person_")) {
            return null
        }
        val recentItems = recentSentenceAacItems()
        if (recentItems.none { recentItem -> recentItem.id == "miss_someone" }) {
            return null
        }
        return AacSentenceBuilder.buildFactorySentence(recentItems + item, languageCode)
            .trim()
            .takeIf { it.isNotBlank() }
    }

    private fun resolveTreeFixChildItems(item: AacItem, existingChildren: List<AacItem>): List<AacItem> {
        if (item.id != "miss_someone" || recentSentenceHasPersonTarget()) {
            return existingChildren
        }
        return MISS_PERSON_TARGET_IDS.mapNotNull { personId -> currentV2ItemsById[personId] }
    }

    private fun recentSentenceHasPersonTarget(): Boolean {
        return recentSentenceAacItems().any { recentItem -> recentItem.id.startsWith("person_") }
    }

    private fun readAacLabelMode(): AacLabelMode {
        val prefs = getSharedPreferences(AacLabelMode.PREFS_FILE, MODE_PRIVATE)
        return AacLabelMode.fromPreference(
            prefs.getString(AacLabelMode.PREF_AAC_LABEL_MODE, AacLabelMode.DEFAULT.name)
        )
    }

    private var lastObservedAacPage = ""
    private fun observeAac(type: AacEventType, itemId: String? = null, page: String = currentPageId) {
        if (!AacObservation.isEnabled(this)) return
        runCatching {
            AacObservation.record(this, "AacCommunicatorActivity", type, itemId, page, getAacGridSize(), languageCode,
                if (type == AacEventType.SENTENCE_SPOKEN) sentenceManager.getItems().map { it.conceptId } else emptyList())
        }
    }

    private fun observeAacPageOpened(items: List<AacItem>) {
        if (!AacObservation.isEnabled(this)) return
        // Submenus share currentPageId in the existing renderer; include displayed IDs for deduplication.
        val key = "$currentPageId:$contentPageIndex:" + items.joinToString(",") { it.id }
        if (key != lastObservedAacPage) {
            observeAac(AacEventType.PAGE_OPENED, page = "$currentPageId:$contentPageIndex")
            lastObservedAacPage = key
        }
    }

    private var questionChoicePanel: com.rehab2.aac.QuestionChoicePanel? = null
    private var questionReplyPending=false
    private fun speakQuestionAnswer(item:AacItem,language:String) {
        cancelPendingSpeech()
        cancelPendingPartialAutoReturn()
        audioPlayer.interruptCurrentSpeechForNewInput()
        resetSpeechState("question_answer")
        sentenceManager.clear();updateSentenceBar();clearPromptText()
        returnHomeAfterSelection=false
        questionReplyPending=true
        val text=com.rehab2.aac.LiveQuestionChoices.speechText(item,language)
        if(text!=null)audioPlayer.speakPatientText(text,language) else audioPlayer.playOrSpeak(item,language)
    }
    private fun finishQuestionReply(kind:String):Boolean {
        if(!questionReplyPending)return false
        questionReplyPending=false
        com.rehab2.aac.LiveQuestionChoices.answerFinished(kind)
        resetSpeechState("question_$kind");goHome()
        return true
    }

    private var returnHomeAfterSelection = false

    private fun finishTerminalSelection(): Boolean {
        if (!returnHomeAfterSelection) return false
        returnHomeAfterSelection = false
        resetSpeechState("terminal_selection")
        sentenceManager.clear()
        updateSentenceBar()
        goHome()
        return true
    }

    private fun handleItemClick(item: AacItem) {
        if(questionReplyPending){questionReplyPending=false;audioPlayer.interruptCurrentSpeechForNewInput();resetSpeechState("manual_navigation")}
        // Monitoring evidence must survive manual navigation; there is no answer panel.
        // A newer tap owns navigation; an interrupted older utterance must not close it.
        returnHomeAfterSelection = false
        com.rehab2.aac.LiveTestSession.record("tap", item.id)
        logTechnical(
            TAG,
            "AAC_INPUT handle_click item=${item.id} inputLocked=false " +
                "isSpeakingSentence=$isSpeakingSentence isSpeakingSingleIcon=$isSpeakingSingleIcon"
        )
        cancelPendingPartialAutoReturn()
        if (item.id == "no") {
            cancelPendingSpeech()
            interruptActiveSpeechForNewInput()
            sentenceManager.clear()
            if (currentV2VisibleHistory.isNotEmpty() || pageHistory.isNotEmpty()) goBack()
            else audioPlayer.speakPatientText(patientText("content.aac.no"), languageCode)
            return
        }
        val v4PersonChoice = com.rehab2.aac.AacGridV4.enabled(this) &&
            currentVisibleItems.any { it.id == "v4_hug" } && item.id !in com.rehab2.aac.AacGridV4.home(this)
        (com.rehab2.aac.AacGridV4.mode(this,item.id)
            ?: "speak_label".takeIf { v4PersonChoice }
            ?: "speak".takeIf { item.id == "dont_understand" || com.rehab2.aac.AacGridV4.enabled(this) })?.let { mode ->
            cancelPendingSpeech()
            interruptActiveSpeechForNewInput()
            sentenceManager.clear()
            clearPromptText()
            val children = if (item.id == "dont_understand") emptyList() else resolveV2ChildItems(item)
            AacUsageStats.recordUseLater(this,item.id)
            if(children.isNotEmpty()) { currentV2VisibleHistory.addLast(currentVisibleItems);showItems(children) }
            returnHomeAfterSelection = children.isEmpty()
            if (!speechTimingSettings.speakSingleIconEnabled || mode == "navigate_only") {
                finishTerminalSelection()
            } else if (mode == "speak_label") {
                audioPlayer.speakPatientText(AacLocalizedTextResolver.resolveLabel(item, languageCode), languageCode)
            } else if (item.id == "dont_understand") {
                audioPlayer.speakPatientText(patientText("content.aac.dontUnderstand"), languageCode)
            } else {
                if(com.rehab2.aac.AacAnatomy848.contextual(item))audioPlayer.speakPatientText(AacLocalizedTextResolver.resolveSpeakText(item,languageCode),languageCode)
                else audioPlayer.playOrSpeak(item, languageCode)
            }
            return
        }
        confirmGuidedTopSuggestionIfYesItem(item)?.let { suggestedItem ->
            handleItemClick(suggestedItem)
            return
        }

        confirmContextSuggestionIfYesItem(item)?.let { suggestedItem ->
            handleItemClick(suggestedItem)
            return
        }

        if (isGuidedBackNoItem(item)) {
            cancelPendingSpeech()
            recordBackCorrection()
            goBack()
            return
        }

        when (item.actionType) {
            "open_page" -> {
                cancelPendingSpeech()
                openTargetPage(item.targetPageId)
                return
            }
            "go_home" -> {
                cancelPendingSpeech()
                goHome()
                return
            }
            "go_back" -> {
                cancelPendingSpeech()
                recordBackCorrection()
                goBack()
                return
            }
        }

        if (isV2Item(item)) {
            val isSubIconTap = isInSubIconMenu()
            val speechRequestId = nextSpeechRequestId("ITEM_SELECTED:${item.id}")
            interruptActiveSpeechForNewInput()
            if (item.id == WATER_NODE_ID) {
                waterClickItemChildrenCount = item.children.size
                logWaterTrace("click item", item)
                updateWaterTraceDebug("click water")
            }
            val clickedAt = System.currentTimeMillis()
            startSentenceCompositionTrackingIfNeeded(clickedAt)
            val missPersonSentence = buildMissPersonTerminalSentence(item)
            val childItems = if (missPersonSentence != null) {
                emptyList()
            } else {
                resolveTreeFixChildItems(item, resolveGuidedChildItems(item, resolveV2ChildItems(item)))
            }
            if (item.id == WATER_NODE_ID) {
                debugLog("WATER clicked children=${childItems.size}")
                if (childItems.isEmpty()) {
                    updateWaterTraceDebug("WATER CLICK CHILDREN=0")
                } else {
                    updateWaterTraceDebug("WATER CLICK CHILDREN=${childItems.size}")
                }
            }
            AacUsageStats.recordUseLater(this, item.id)
            if (handleVendingScenarioSelection(item)) {
                return
            }
            if (missPersonSentence != null) {
                sentenceManager.removeLast()
            }
            val sentenceText = missPersonSentence ?: AacLocalizedTextResolver.resolveSpeakText(item, languageCode)
            // These complete utterances replace the navigation context and speak exactly once.
            if (item.id in setOf("vest", "choose_myself", "show_you", "not_here", "not_this") && childItems.isEmpty()) {
                sentenceManager.clear()
                sentenceManager.addItem(AacSentenceItem(
                    conceptId = item.conceptId ?: item.id,
                    text = sentenceText,
                    role = item.sentenceRole,
                    allowFactoryComposition = !item.userEdited && !item.locked && !item.translationManualOverride
                ))
                updateSentenceBar()
                clearPromptText()
                cancelPendingAutoSpeakSentence()
                cancelPendingPartialAutoReturn()
                startSentenceSpeech(sentenceText, speechRequestId)
                return
            }
            sentenceManager.addItem(
                AacSentenceItem(
                    conceptId = item.conceptId ?: item.id,
                    text = sentenceText,
                    role = item.sentenceRole,
                    allowFactoryComposition = !item.userEdited && !item.locked && !item.translationManualOverride
                )
            )
            logTechnical(TAG, "AAC_SENTENCE ITEM_ADDED count=${sentenceManager.getItems().size} item=${item.id}")
            updateSentenceBar()
            val singleIconText = sentenceText
            maybeShowVendingNumber(item)

            if (childItems.isNotEmpty()) {
                val allowParentAutoSentence = shouldAllowParentAutoSentence(item)
                if (!(allowParentAutoSentence && speechTimingSettings.autoSpeakSentenceEnabled)) {
                    speakSingleIconIfEnabled(singleIconText, speechRequestId, item, isSubIconTap)
                }
                scheduleAutoSpeakSentenceIfEnabled(
                    speechRequestId,
                    allowSingleItem = allowParentAutoSentence,
                    keepFollowUpOpenAfterSpeech = shouldKeepPainFollowUpOpenAfterSpeech(childItems)
                )
                setPromptText(resolveFollowUpQuestion(item))
                currentV2VisibleHistory.addLast(currentVisibleItems)
                showItems(childItems)
                return
            } else {
                clearPromptText()
            }
            speakSingleIconIfEnabled(singleIconText, speechRequestId, item, isSubIconTap)
            scheduleAutoSpeakSentenceIfEnabled(speechRequestId)
            return
        }

        interruptActiveSpeechForNewInput()
        audioPlayer.playOrSpeak(item, languageCode)
    }

    private fun confirmGuidedTopSuggestionIfYesItem(item: AacItem): AacItem? {
        if (!isGuidedYesItem(item) || !isGuidedFollowUpAllowed() || currentV2VisibleHistory.isEmpty()) {
            return null
        }

        val topSuggestionId = AacUsageStats.topSuggestion(
            this,
            currentVisibleItems.map { visibleItem -> visibleItem.id }
        ) ?: return null

        return currentVisibleItems.firstOrNull { visibleItem -> visibleItem.id == topSuggestionId }
    }

    private fun confirmContextSuggestionIfYesItem(item: AacItem): AacItem? {
        if (!isGuidedYesItem(item) || currentContextSuggestionIds.isEmpty()) {
            return null
        }

        val topSuggestionId = currentContextSuggestionIds.firstOrNull() ?: return null

        return currentVisibleItems.firstOrNull { visibleItem -> visibleItem.id == topSuggestionId }
    }

    private fun isGuidedYesItem(item: AacItem): Boolean {
        if (item.id in AacFixedTopRow.positions) return false
        val conceptId = item.conceptId?.trim().orEmpty()
        return item.id == "yes" ||
            item.id == "quick_yes" ||
            conceptId == "yes" ||
            conceptId == "core.yes"
    }

    private fun handleVendingScenarioSelection(item: AacItem): Boolean {
        if (!isVendingScenarioActive() || currentV2VisibleHistory.isEmpty() || !AacVendingScenario.canHandle(item)) {
            return false
        }

        cancelPendingSpeech()
        setPromptText(AacVendingScenario.codePromptFor(this, item))
        val requestId = nextSpeechRequestId("VENDING_SCENARIO:${item.id}")
        startSingleIconSpeech(AacVendingScenario.speechFor(this, item), requestId)
        return true
    }

    private fun isVendingScenarioActive(): Boolean {
        return isRealWorldHelperAllowed() &&
            getActiveAacProfileId() == AacVendingScenario.PROFILE_ID &&
            getAacCommunicationContext() == AacCommunicationContext.REAL_WORLD_ASSISTANT
    }

    private fun isGuidedBackNoItem(item: AacItem): Boolean {
        if (currentV2VisibleHistory.isEmpty() && pageHistory.isEmpty()) {
            return false
        }

        val conceptId = item.conceptId?.trim().orEmpty()
        return item.id == "no" ||
            item.id == "quick_no" ||
            conceptId == "no" ||
            conceptId == "core.no"
    }

    private fun setupQuickAccessRow() {
        bindQuickAacButton(R.id.btnQuickWater, quickSpeakItem("quick_water", "VODA", "voda", "water"))
        bindQuickAacButton(R.id.btnQuickWc, quickSpeakItem("quick_wc", "WC", "WC", "wc"))
        bindQuickAacButton(R.id.btnQuickHelp, quickSpeakItem("quick_help", "POMOČ", "pomoč", "help"))
        bindQuickAacButton(R.id.btnQuickYes, quickSpeakItem("quick_yes", "DA", "da", "yes"))
        bindQuickAacButton(R.id.btnQuickNo, quickSpeakItem("quick_no", "NE", "ne", "no"))
        bindQuickAacButton(
            R.id.btnQuickHome,
            builtinTexts(AacItem(
                id = "quick_home",
                labelSl = "DOMOV",
                imagePath = "",
                audioSl = "",
                actionType = "go_home",
                targetPageId = "home"
            ), "home")
        )
        bindQuickAacButton(R.id.btnQuickPain, quickSpeakItem("quick_pain", "BOLI", "boli", "pain"))
        bindQuickAacButton(R.id.btnQuickTired, quickSpeakItem("quick_tired", "UTRUJENA", "utrujena", "tired"))
    }

    private fun bindQuickAacButton(buttonId: Int, item: AacItem) {
        findViewById<Button>(buttonId).apply { text = AacLocalizedTextResolver.resolveLabel(item, languageCode) }.setOnClickListener {
            val observedPage = currentPageId
            handleItemClick(item)
            observeAac(AacEventType.ICON_ACTIVATED, item.id, observedPage)
        }
    }

    private fun quickSpeakItem(id: String, label: String, speakText: String, conceptId: String): AacItem {
        return builtinTexts(AacItem(
            id = id,
            labelSl = label,
            imagePath = "",
            audioSl = "",
            actionType = "speak",
            targetPageId = "",
            speakTextSl = speakText,
            conceptId = conceptId,
            sentenceRole = "quick",
            isRootItem = false
        ), conceptId)
    }

    private fun openTargetPage(targetPageId: String) {
        val normalizedTargetPageId = targetPageId.trim()
        if (normalizedTargetPageId.isBlank()) {
            Toast.makeText(this, t("screen.communicator.unknownPage"), Toast.LENGTH_SHORT).show()
            return
        }

        val effectiveTargetPageId = if (normalizedTargetPageId == "drinks") {
            val refreshResult = refreshBundledDrinksCategoryPage()
            showDrinksCategoryRefreshLog(refreshResult)
            if (refreshResult.isReady) DRINKS_CATEGORY_PAGE_ID else normalizedTargetPageId
        } else {
            normalizedTargetPageId
        }
        val page = repository.loadPage(effectiveTargetPageId)
        if (page == null) {
            showRepositoryDebugStatus()
            return
        }

        pageHistory.addLast(currentPageId)
        showPage(page)
    }

    private fun updateNavigationChrome(pageTitle: String) {
        val normalizedTitle = pageTitle.trim().ifBlank { "AAC" }
        val inSubcategory = currentV2VisibleHistory.isNotEmpty()
        val canGoBack = pageHistory.isNotEmpty() || inSubcategory

        txtPath.text = buildString {
            append(t("screen.communicator.category", "title" to normalizedTitle))
            if (inSubcategory) {
                append(t("screen.communicator.selection"))
            }
        }
        btnBackNav.isEnabled = canGoBack
        btnBackNav.text = if (canGoBack) t("screen.communicator.back") else t("screen.communicator.start")
        btnBackNav.visibility = if (canGoBack) View.VISIBLE else View.INVISIBLE
        btnBackNav.alpha = 1.0f
    }

    private fun openDrinksCategory() {
        val refreshResult = refreshBundledDrinksCategoryPage()
        showDrinksCategoryRefreshLog(refreshResult)
        if (refreshResult.isReady) {
            updateWaterTraceDebug("PIJAČE")
            openTargetPage(DRINKS_CATEGORY_PAGE_ID)
        } else {
            logTechnical(TAG, "DRINKS CATEGORY REFRESH FAILED")
        }
    }

    private fun refreshBundledDrinksCategoryPage(): DrinksCategoryRefreshResult {
        val pagesDir = AacLocalStorage.getPagesDir(this)
        val runtimeFile = pagesDir?.let { File(it, "$DRINKS_CATEGORY_PAGE_ID.json") }
        val rebuilt = AacLocalStorage.rebuildBundledDrinksV2Page(this)
        val exists = runtimeFile?.exists() == true
        val size = runtimeFile?.takeIf { it.exists() }?.length() ?: 0L
        return DrinksCategoryRefreshResult(
            rebuilt = rebuilt,
            exists = exists,
            size = size,
            path = runtimeFile?.absolutePath.orEmpty()
        )
    }

    private fun showDrinksCategoryRefreshLog(result: DrinksCategoryRefreshResult) {
        val existsText = if (result.exists) "yes" else "no"
        val message = "page=$DRINKS_CATEGORY_PAGE_ID runtime exists=$existsText size=${result.size}"
        debugLog("$message path=${result.path} rebuilt=${result.rebuilt}")
    }

    private fun showDrinksCategoryWaterLog(page: AacPage) {
        val waterItem = page.items.firstOrNull { it.id == WATER_NODE_ID }
        waterPageModelChildrenCount = waterItem?.children?.size ?: -1
        logWaterTrace("page model", waterItem)
        updateWaterTraceDebug("page model")
        val waterChildrenCount = waterItem?.children?.size ?: 0
        val message = if (waterChildrenCount == 4) {
            "WATER children=4"
        } else {
            "WATER children=$waterChildrenCount - category data not ready"
        }
        debugLog("page=${page.pageId} $message")
    }

    private fun logWaterTrace(stage: String, item: AacItem?) {
        val children = item?.children.orEmpty()
        debugLog("TRACE category $stage children=${children.size} ids=$children")
    }

    private fun debugLog(message: String) {
        logTechnical(TAG, message)
    }

    private fun addWaterTraceDebugView() {
        val root = findViewById<FrameLayout>(android.R.id.content)
        txtWaterTraceDebug = TextView(this).apply {
            text = "AAC CATEGORY TRACE: waiting"
            setTextColor(Color.WHITE)
            setBackgroundColor(0xDD111820.toInt())
            setPadding(10, 8, 10, 8)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 10
            visibility = View.GONE
        }
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
        }
        root.addView(txtWaterTraceDebug, params)
    }

    private fun resetWaterTraceDebug() {
        waterPageModelChildrenCount = -1
        waterBeforeAdapterChildrenCount = -1
        waterAdapterBindChildrenCount = -1
        waterClickItemChildrenCount = -1
    }

    private fun updateWaterTraceDebug(stage: String) {
        txtWaterTraceDebug.visibility = View.GONE
        txtWaterTraceDebug.text = buildString {
            appendLine("AAC CATEGORY TRACE: $stage")
            appendLine("JSON children=${AacV2JsonParser.lastWaterJsonChildrenCount}")
            appendLine("parsed model children=${AacV2PageAdapter.lastWaterParsedModelChildrenCount}")
            appendLine("mapped AacItem children=${AacV2PageAdapter.lastWaterMappedItemChildrenCount}")
            appendLine("page model children=$waterPageModelChildrenCount")
            appendLine("before adapter children=$waterBeforeAdapterChildrenCount")
            appendLine("adapter bind children=$waterAdapterBindChildrenCount")
            append("click item children=$waterClickItemChildrenCount")
        }
    }

    private fun goHome() {
        cancelPendingSpeech()
        clearV2State()
        val page = repository.loadPage("home")
        if (page == null) {
            showRepositoryDebugStatus()
            return
        }

        pageHistory.clear()
        showPage(page)
    }

    private fun goBack() {
        if (currentV2VisibleHistory.isNotEmpty()) {
            val previousItems = currentV2VisibleHistory.removeLast()
            clearPromptText()
            showItems(previousItems)
            return
        }

        if (pageHistory.isEmpty()) {
            return
        }

        val previousPageId = pageHistory.last()
        val page = repository.loadPage(previousPageId)
        if (page == null) {
            showRepositoryDebugStatus()
            return
        }

        pageHistory.removeLast()
        showPage(page)
    }

    private fun recordBackCorrection() {
        com.rehab2.aac.LiveTestSession.record("correction")
        AacUsageStats.recordBackCorrection(this)
        logTechnical(TAG, "AAC_CORRECTION BACK count=${AacUsageStats.backCorrectionCount(this)}")
    }

    private fun clearV2State() {
        cancelPendingSpeech()
        sentenceManager.clear()
        resetSentenceCompositionTracking()
        pendingVendingDigitsSpeech = null
        currentV2ItemsById = emptyMap()
        currentV2VisibleHistory.clear()
        currentVisibleItems = emptyList()
        currentContextSuggestionIds = emptyList()
        currentV2RootItems = emptyList()
        clearPromptText()
        sentenceBar.visibility = View.GONE
        txtSentence.text = ""
        updateSentenceBar()
    }

    private fun returnToRootMenuAfterSentence() {
        logTechnical(TAG, "AAC_NAV RETURN_TO_ROOT_AFTER_SENTENCE")
        returnToRootMenu()
    }

    private fun returnToRootMenuAfterClear() {
        logTechnical(TAG, "AAC_NAV RETURN_TO_ROOT_AFTER_CLEAR")
        returnToRootMenu()
    }

    private fun returnToRootMenu() {
        currentV2VisibleHistory.clear()
        clearPromptText()
        if (currentV2RootItems.isNotEmpty()) {
            showItems(currentV2RootItems)
        }
    }

    private fun isV2Page(page: AacPage): Boolean {
        return page.items.any { item -> isV2Item(item) }
    }

    private fun isV2Item(item: AacItem): Boolean {
        return item.conceptId != null || item.children.isNotEmpty() || item.sentenceRole != null
    }

    private fun getV2RootItems(items: List<AacItem>): List<AacItem> {
        if (currentPageId == "home" && AacHomeLayout.enabled(this) && AacProfileStore.getActiveAacProfile(this).id == "dom") return if (com.rehab2.aac.AacGridV4.enabled(this)) com.rehab2.aac.AacGridV4.ordered(this,items) else AacHomeLayout.homeItems(items)
        val explicitRootItems = items
            .filter { it.isRootItem && !it.isHiddenUntilParent }
            .sortedBy { it.priority }
        if (explicitRootItems.isNotEmpty()) {
            return explicitRootItems
        }

        val childIds = items.flatMap { it.children }.toSet()
        val rootItems = items.filter { it.id !in childIds }
        return rootItems.ifEmpty { items }
    }

    private fun readAacGridSize() {
        if (AacHomeLayout.enabled(this)) { aacGridSize = 5; return }
        val prefs = getSharedPreferences(AAC_PREFS_FILE, MODE_PRIVATE)
        aacGridSize = normalizeAacGridSize(
            prefs.getInt(PREF_AAC_GRID_SIZE, DEFAULT_AAC_GRID_SIZE)
        )
    }

    private fun createAacGridLayoutManager(): GridLayoutManager {
        // The complete NxN page fits the viewport; paging changes only rows below the first.
        return object : GridLayoutManager(this, aacGridSize) {
            override fun canScrollVertically() = false
            override fun canScrollHorizontally() = false
        }
    }

    private fun applyAacGridSize() {
        val layoutManager = recycler.layoutManager as? GridLayoutManager
        if (layoutManager == null) {
            recycler.layoutManager = createAacGridLayoutManager()
        } else if (layoutManager.spanCount != aacGridSize) {
            layoutManager.spanCount = aacGridSize
        }
    }

    private fun getAacGridSize(): Int {
        if (AacHomeLayout.enabled(this)) return 5
        return normalizeAacGridSize(aacGridSize)
    }

    private fun getAacItemsPerPage(): Int {
        val gridSize = getAacGridSize()
        return gridSize * gridSize
    }

    private fun readPersistentTopRowSettings() {
        persistentTopRowEnabled = true
        persistentTopRowCount = getAacGridSize()
        persistentTopRowItemIds = AacFixedTopRow.rowIds(getAacGridSize())
    }

    private fun getPersistentTopRowCount(): Int {
        return normalizePersistentTopRowCount(persistentTopRowCount, getAacGridSize())
    }

    private fun getPersistentTopRowItems(items: List<AacItem>): List<AacItem> {
        val homeItems = repository.loadPage("home")?.items.orEmpty()
        // The page/suggestion list is untrusted for fixed meanings; use the home catalog only.
        return AacFixedTopRow.rowItems(homeItems, getAacGridSize()).map(::asPersistentTopRowItem)
    }

    private fun contentPageItems(items: List<AacItem>): List<AacItem> {
        val homeItems = repository.loadPage("home")?.items.orEmpty()
        val content = AacFixedTopRow.dynamicItems(items, homeItems, getAacGridSize())
        val capacity = AacFixedTopRow.dynamicCapacity(getAacGridSize())
        contentPageCount = ((content.size + capacity - 1) / capacity).coerceAtLeast(1)
        contentPageIndex = contentPageIndex.coerceIn(0, contentPageCount - 1)
        val fixed = getPersistentTopRowItems(items)
        val page = content.drop(contentPageIndex * capacity).take(capacity)
        if (getAacGridSize() == 5 && currentV2VisibleHistory.isNotEmpty()) {
            val ids = items.map { it.id }.toSet()
            val positions = when {
                "wc_pee" in ids || "wc_poop" in ids -> com.rehab2.aac.AacCareLayout.toilet
                "help_dressing" in ids || "noticed_blood" in ids -> com.rehab2.aac.AacCareLayout.nurse
                "left_arm" in ids && "right_leg" in ids -> com.rehab2.aac.AacCareLayout.pain
                "v4_nausea" in ids && "peace" in ids -> com.rehab2.aac.AacCareLayout.feeling
                else -> null
            }
            if (positions != null) return com.rehab2.aac.AacCareLayout.place(page, fixed, positions)
                .mapIndexed { index, item -> item ?: AacItem(id="__care_empty_$index", labelSl="", imagePath="", actionType="", targetPageId="") }
        }
        return fixed + page
    }

    private fun asPersistentTopRowItem(item: AacItem): AacItem {
        return item.copy(
            actionType = "speak",
            targetPageId = "",
            conceptId = item.conceptId ?: item.id,
            sentenceRole = item.sentenceRole ?: "quick"
        )
    }

    private fun normalizeAacGridSize(value: Int): Int {
        return when (value) {
            3, 4, 5, 6 -> value
            else -> DEFAULT_AAC_GRID_SIZE
        }
    }

    private fun normalizePersistentTopRowCount(value: Int, gridSize: Int): Int {
        return getAacGridSize()
    }

    private fun normalizePersistentTopRowConfiguredCount(value: Int): Int {
        return getAacGridSize()
    }

    private fun updateSentenceBar() {
        val displayText = com.rehab2.aac.AacPatientVoiceSettings.text(this, sentenceManager.getDisplayText(), languageCode)
        txtSentence.text = displayText
        val hasSentence = displayText.isNotBlank()
        btnSpeakSentence.isEnabled = hasSentence
        btnClearSentence.isEnabled = hasSentence
    }

    private fun speakSingleIconIfEnabled(text: String, requestId: Int, item: AacItem, isSubIconTap: Boolean) {
        cancelPendingSingleIconRunnable()
        if (!speechTimingSettings.speakSingleIconEnabled) {
            return
        }

        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return
        }

        deferredSingleIconSpeech = null
        startSingleIconSpeech(trimmed, requestId)
    }

    private fun scheduleSingleIconSpeech(text: String, requestId: Int, delayMs: Long) {
        val pending = Runnable {
            pendingSingleIconSpeak = null
            startSingleIconSpeech(text, requestId)
        }
        logTechnical(
            TAG,
            "AAC_INPUT single_icon_delay requestId=$requestId delayMs=$delayMs"
        )
        pendingSingleIconSpeak = pending
        autoSpeakHandler.postDelayed(pending, delayMs)
    }

    private fun scheduleDeferredSingleIconSpeechAfterCurrent() {
        val deferred = deferredSingleIconSpeech ?: return
        deferredSingleIconSpeech = null
        val delayMs = effectiveSingleIconSpeakDelayMs(deferred.delayMs)
        logTechnical(TAG, "AAC_SPEECH SINGLE_ICON_DEFERRED_SCHEDULED requestId=${deferred.requestId} delayMs=$delayMs")
        if (delayMs <= 0L) {
            startSingleIconSpeech(deferred.text, deferred.requestId)
        } else {
            scheduleSingleIconSpeech(deferred.text, deferred.requestId, delayMs)
        }
    }

    private fun scheduleAutoSpeakSentenceIfEnabled(
        requestId: Int,
        allowSingleItem: Boolean = false,
        keepFollowUpOpenAfterSpeech: Boolean = false
    ) {
        cancelPendingAutoSpeakSentence()
        pendingSentenceKeepsFollowUpOpen = false
        if (!speechTimingSettings.autoSpeakSentenceEnabled) {
            return
        }

        val itemCount = sentenceManager.getItems().size
        val sentence = getCurrentSentenceSpeakText()
        if (sentence.isEmpty()) {
            return
        }
        // A single tile already has its own speech path; auto-sentence is reserved for composed phrases.
        if (itemCount <= 1 && speechTimingSettings.speakSingleIconEnabled && !allowSingleItem) {
            logTechnical(TAG, "AAC_SENTENCE AUTO_SKIP_SINGLE_ITEM_DUPLICATE requestId=$requestId")
            return
        }

        logTechnical(TAG, "AAC_SENTENCE AUTO_SCHEDULED count=$itemCount requestId=$requestId")
        pendingSentenceKeepsFollowUpOpen = keepFollowUpOpenAfterSpeech

        val pending = Runnable {
            pendingAutoSpeakSentence = null
            logTechnical(TAG, "AAC_SENTENCE AUTO_SPEAK_START count=$itemCount requestId=$requestId")
            startSentenceSpeech(sentence, requestId)
        }
        pendingAutoSpeakSentence = pending
        autoSpeakHandler.postDelayed(pending, speechTimingSettings.autoSpeakSentenceDelayMs)
    }

    private fun startSingleIconSpeech(text: String, requestId: Int) {
        if (requestId != lastSpeechRequestId) {
            logTechnical(TAG, "AAC_SPEECH REQUEST_IGNORED_OLD_ID single_icon requestId=$requestId active=$lastSpeechRequestId")
            return
        }
        if (isSpeakingSentence) {
            logTechnical(TAG, "AAC_SPEECH SINGLE_ICON_INTERRUPT sentence_active requestId=$requestId")
            interruptActiveSpeechForNewInput()
        }
        if (shouldSkipFastCompositionLastIcon()) {
            logTechnical(TAG, "AAC_SPEECH FAST_COMPOSITION_SKIP_LAST_ICON requestId=$requestId text=$text")
            isSpeakingSingleIcon = false
            return
        }

        isSpeakingSingleIcon = true
        pendingSpeechMode = SpeechMode.SINGLE_ICON
        activeSpeechMode = SpeechMode.SINGLE_ICON
        singleIconSpeechOccurredInCurrentSentence = true
        logTechnical(TAG, "AAC_SPEECH SINGLE_ICON_OCCURRED_IN_SENTENCE requestId=$requestId")
        logTechnical(TAG, "AAC_SPEECH SINGLE_ICON_START requestId=$requestId text=$text")
        audioPlayer.speakPatientText(text, languageCode)
    }

    private fun startSentenceSpeech(text: String, requestId: Int) {
        if (requestId != lastSpeechRequestId) {
            logTechnical(TAG, "AAC_SPEECH REQUEST_IGNORED_OLD_ID sentence requestId=$requestId active=$lastSpeechRequestId")
            return
        }
        if (isSpeakingSentence) {
            logTechnical(TAG, "AAC_SPEECH SENTENCE_CANCEL previous requestId=$requestId")
        }

        cancelPendingSingleIconSpeak()
        isSpeakingSingleIcon = false
        isSpeakingSentence = true
        activeSentenceKeepsFollowUpOpen = pendingSentenceKeepsFollowUpOpen
        pendingSentenceKeepsFollowUpOpen = false
        pendingSpeechMode = SpeechMode.SENTENCE
        activeSpeechMode = SpeechMode.SENTENCE
        logTechnical(TAG, "AAC_SPEECH SENTENCE_START requestId=$requestId text=$text")
        audioPlayer.speakPatientText(text, languageCode)
        observeAac(AacEventType.SENTENCE_SPOKEN)
    }

    private fun cancelPendingAutoSpeakSentence() {
        pendingAutoSpeakSentence?.let { pending ->
            autoSpeakHandler.removeCallbacks(pending)
            logTechnical(TAG, "AAC_SPEECH SENTENCE_CANCEL pending requestId=$lastSpeechRequestId")
        }
        pendingAutoSpeakSentence = null
        pendingSentenceKeepsFollowUpOpen = false
    }

    private fun schedulePartialAutoReturnIfNeeded() {
        cancelPendingPartialAutoReturn()
        if (!speechTimingSettings.partialSentenceAutoReturnEnabled || currentV2VisibleHistory.isEmpty()) {
            return
        }
        val delayMs = speechTimingSettings.partialSentenceAutoReturnMs
        val pending = Runnable {
            pendingPartialAutoReturn = null
            logTechnical(TAG, "AAC_NAV PARTIAL_AUTO_RETURN delayMs=$delayMs")
            AacUsageStats.recordAutoReturnAfterPartial(this)
            returnToRootMenu()
        }
        pendingPartialAutoReturn = pending
        autoSpeakHandler.postDelayed(pending, delayMs)
    }

    private fun cancelPendingPartialAutoReturn() {
        pendingPartialAutoReturn?.let { pending ->
            autoSpeakHandler.removeCallbacks(pending)
            logTechnical(TAG, "AAC_NAV PARTIAL_AUTO_RETURN_CANCEL")
        }
        pendingPartialAutoReturn = null
    }

    private fun cancelPendingSingleIconSpeak() {
        cancelPendingSingleIconRunnable()
        deferredSingleIconSpeech = null
        isSpeakingSingleIcon = false
    }

    private fun cancelPendingSingleIconRunnable() {
        pendingSingleIconSpeak?.let { pending ->
            autoSpeakHandler.removeCallbacks(pending)
            logTechnical(TAG, "AAC_SPEECH SINGLE_ICON_CANCEL pending requestId=$lastSpeechRequestId")
        }
        pendingSingleIconSpeak = null
    }

    private fun cancelPendingSpeech() {
        returnHomeAfterSelection = false
        cancelPendingSingleIconSpeak()
        cancelPendingAutoSpeakSentence()
        cancelPendingPartialAutoReturn()
        isSpeakingSentence = false
        isSpeakingSingleIcon = false
        pendingSpeechMode = null
        activeSpeechMode = null
        pendingVendingDigitsSpeech = null
        audioPlayer.stopCurrentSpeech()
        nextSpeechRequestId("CANCEL_ALL")
    }

    private fun interruptActiveSpeechForNewInput() {
        // Also invalidate a pending cloud/TTS request which has not started yet.
        deferredSingleIconSpeech = null
        cancelPendingSingleIconRunnable()
        isSpeakingSentence = false
        isSpeakingSingleIcon = false
        pendingSpeechMode = null
        activeSpeechMode = null
        lastSpeechEndedAt = System.currentTimeMillis()
        audioPlayer.interruptCurrentSpeechForNewInput()
        logTechnical(TAG, "AAC_SPEECH INTERRUPT_FOR_NEW_INPUT")
    }

    private fun effectiveSingleIconSpeakDelayMs(configuredDelayMs: Long): Long {
        val sinceSpeechEndedMs = System.currentTimeMillis() - lastSpeechEndedAt
        return if (lastSpeechEndedAt > 0L && sinceSpeechEndedMs in 0..POST_SPEECH_FAST_RESPONSE_WINDOW_MS) {
            configuredDelayMs.coerceAtMost(MAX_POST_SPEECH_SINGLE_ICON_DELAY_MS)
        } else {
            configuredDelayMs
        }
    }

    private fun selectedIconSpeakDelayMs(item: AacItem, isSubIconTap: Boolean): Long {
        if (item.fixedTopRowPosition != null) {
            return speechTimingSettings.fixedTopRowSpeakDelayMs
        }
        return if (isSubIconTap) {
            speechTimingSettings.subIconSpeakDelayMs
        } else {
            speechTimingSettings.mainIconSpeakDelayMs
        }
    }

    private fun isInSubIconMenu(): Boolean {
        return currentV2VisibleHistory.isNotEmpty()
    }

    private fun resetSpeechState(reason: String) {
        isSpeakingSentence = false
        isSpeakingSingleIcon = false
        pendingSpeechMode = null
        activeSpeechMode = null
        activeSentenceKeepsFollowUpOpen = false
        logTechnical(TAG, "AAC_SPEECH STATE_RESET reason=$reason")
    }

    private fun shouldAllowParentAutoSentence(item: AacItem): Boolean {
        return item.children.isNotEmpty() || item.opensSubicons
    }

    private fun shouldKeepPainFollowUpOpenAfterSpeech(childItems: List<AacItem>): Boolean {
        if (childItems.isEmpty()) return false
        val recentItems = recentSentenceAacItems()
        if (recentItems.none { item -> item.id == "pain" || item.meaningGroup == "pain" }) return false
        return childItems.any { item ->
            item.id in PAIN_FOLLOW_UP_ITEM_IDS ||
                item.id in PAIN_SIDE_ITEM_IDS ||
                item.id in PAIN_TIME_ITEM_IDS
        }
    }

    private fun resolveV2ChildItems(item: AacItem): List<AacItem> {
        return com.rehab2.aac.AacAnatomy848.children(item,resolveV2RawChildItems(item))
    }
    private fun resolveV2RawChildItems(item: AacItem): List<AacItem> {
        val explicitChildren = com.rehab2.aac.AacCareLayout.visibleChildren(item.id, item.children.mapNotNull { childId ->
            currentV2ItemsById[childId]
        })
        if (com.rehab2.aac.AacGridV4.mode(this,item.id)!=null) return com.rehab2.aac.AacCareLayout.visibleChildren(item.id, explicitChildren + currentV2ItemsById.values.filter { item.id in it.visibleUnderIds || it.parentId==item.id })
        if (explicitChildren.isNotEmpty()) {
            return explicitChildren.sortedBy { it.priority }
        }

        return currentV2ItemsById.values
            .filter { it.parentId == item.id && !(item.id=="wc" && it.id=="wc_wet_and_dirty") }
            .sortedBy { it.priority }
    }

    private fun resolveGuidedChildItems(item: AacItem, existingChildren: List<AacItem>): List<AacItem> {
        if (!isGuidedFollowUpAllowed()) {
            return existingChildren
        }
        if (existingChildren.isNotEmpty()) {
            return existingChildren
        }
        if (!isDrinkFollowUpTrigger(item)) {
            return existingChildren
        }
        return createFallbackDrinkChildItems(parentId = item.id)
    }

    private fun isDrinkFollowUpTrigger(item: AacItem): Boolean {
        val id = item.id.lowercase()
        val concept = item.conceptId?.lowercase().orEmpty()
        val label = item.labelSl.uppercase()
        return id == "thirsty" ||
            id == "drinks" ||
            id == "drink" ||
            concept == "thirsty" ||
            concept == "drinks" ||
            label.contains("ŽEJNA") ||
            label.contains("PIJAČA")
    }

    private fun createFallbackDrinkChildItems(parentId: String): List<AacItem> {
        return listOf(
            AacItem(
                id = "guided_water",
                labelSl = "VODA",
                imagePath = "",
                audioSl = "",
                actionType = "speak",
                targetPageId = "",
                speakTextSl = "voda",
                conceptId = "water",
                sentenceRole = "object",
                parentId = parentId,
                isRootItem = false,
                isHiddenUntilParent = true,
                priority = 0,
                vendingNumber = "12"
            ),
            AacItem(
                id = "guided_juice",
                labelSl = "SOK",
                imagePath = "",
                audioSl = "",
                actionType = "speak",
                targetPageId = "",
                speakTextSl = "sok",
                conceptId = "juice",
                sentenceRole = "object",
                parentId = parentId,
                isRootItem = false,
                isHiddenUntilParent = true,
                priority = 1,
                vendingNumber = "14"
            ),
            AacItem(
                id = "guided_coffee",
                labelSl = "KAVA",
                imagePath = "",
                audioSl = "",
                actionType = "speak",
                targetPageId = "",
                speakTextSl = "kava",
                conceptId = "coffee",
                sentenceRole = "object",
                parentId = parentId,
                isRootItem = false,
                isHiddenUntilParent = true,
                priority = 2,
                vendingNumber = "21",
                hasLargeCupOption = true
            ),
            AacItem(
                id = "guided_tea",
                labelSl = "ČAJ",
                imagePath = "",
                audioSl = "",
                actionType = "speak",
                targetPageId = "",
                speakTextSl = "čaj",
                conceptId = "tea",
                sentenceRole = "object",
                parentId = parentId,
                isRootItem = false,
                isHiddenUntilParent = true,
                priority = 3,
                vendingNumber = "22",
                hasLargeCupOption = true
            )
        ).map { builtinTexts(it, requireNotNull(it.conceptId)) }
    }

    private fun resolveFollowUpQuestion(item: AacItem): String? {
        if (isVendingScenarioActive() && isDrinkFollowUpTrigger(item)) {
            return patientText("content.aac.question.choose")
        }
        if (isGuidedFollowUpAllowed()) {
            if (item.id == "miss_someone" && !recentSentenceHasPersonTarget()) {
                return patientText("content.aac.question.miss")
            }
            AacLocalizedTextResolver.resolveQuestion(item, languageCode)?.takeIf { it.isNotBlank() }?.let { return it }
            if (AacLanguageResolver.normalize(languageCode) == AacLanguageResolver.normalize(item.baseLanguage)) {
                item.followUpQuestion?.takeIf { it.isNotBlank() }?.let { return it }
            }
            if (isDrinkFollowUpTrigger(item)) {
                return patientText("content.aac.question.drink")
            }
        } else if (isDrinkFollowUpTrigger(item)) {
            return null
        }
        return AacLocalizedTextResolver.resolveQuestion(item, languageCode)
    }

    private fun maybeShowVendingNumber(item: AacItem) {
        if (!isRealWorldHelperAllowed() ||
            !guidedFollowUpSettings.guidedFollowUpEnabled ||
            !guidedFollowUpSettings.vendingNumberDisplayEnabled ||
            !isDrinkMachineHelperItem(item)) {
            pendingVendingDigitsSpeech = null
            return
        }
        val vendingNumber = item.vendingNumber?.trim().orEmpty()
        if (vendingNumber.isEmpty()) {
            pendingVendingDigitsSpeech = null
            return
        }
        showVendingNumberDialog(item, vendingNumber)
        pendingVendingDigitsSpeech = if (guidedFollowUpSettings.speakDigitsSeparatelyEnabled) {
            buildDigitSpeechText(vendingNumber)
        } else {
            null
        }
    }

    private fun showVendingNumberDialog(item: AacItem, vendingNumber: String) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 16)
        }
        val titleView = TextView(this).apply {
            text = AacLocalizedTextResolver.resolveLabel(item, languageCode)
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        }
        val numberView = TextView(this).apply {
            text = vendingNumber
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 48f)
        }
        val subtitleView = TextView(this).apply {
            text = t("screen.communicator.machineNumber")
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        }
        container.addView(titleView)
        container.addView(numberView)
        container.addView(subtitleView)

        AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton(t("screen.communicator.ok"), null)
            .show()
    }

    private fun buildDigitSpeechText(vendingNumber: String): String {
        val digits = vendingNumber.filter { it.isDigit() }
        if (digits.isBlank()) {
            return vendingNumber
        }
        if (languageCode !in com.rehab2.settings.L10n.supported()) return digits.toCharArray().joinToString(" ")
        return digits.map { digit ->
            digit.digitToIntOrNull()?.let { patientText("content.aac.digit.$it") } ?: digit.toString()
        }.joinToString(", ")
    }

    private fun speakPendingVendingDigitsIfNeeded() {
        val pendingText = pendingVendingDigitsSpeech?.trim().orEmpty()
        pendingVendingDigitsSpeech = null
        if (pendingText.isNotEmpty() &&
            isRealWorldHelperAllowed() &&
            guidedFollowUpSettings.speakDigitsSeparatelyEnabled) {
            audioPlayer.speakPatientText(pendingText, languageCode)
        }
    }

    private fun getAacCommunicationContext(): AacCommunicationContext {
        return aacCommunicationContext
    }

    private fun getActiveAacProfileId(): String {
        return activeAacProfileId.ifBlank { AacProfileStore.DEFAULT_PROFILE_ID }
    }

    private fun isGuidedFollowUpAllowed(): Boolean {
        return guidedFollowUpSettings.guidedFollowUpEnabled &&
            getActiveAacProfileId() != VIDEO_CALL_PROFILE_ID &&
            getAacCommunicationContext() != AacCommunicationContext.VIDEO_CALL_COMMUNICATION
    }

    private fun isRealWorldHelperAllowed(): Boolean {
        return realWorldHelpersEnabled &&
            getActiveAacProfileId() != VIDEO_CALL_PROFILE_ID &&
            getAacCommunicationContext() != AacCommunicationContext.VIDEO_CALL_COMMUNICATION
    }

    private fun isDrinkMachineHelperItem(item: AacItem): Boolean {
        val concept = item.conceptId?.lowercase().orEmpty()
        return !item.vendingNumber.isNullOrBlank() ||
            !item.vendingInstructionImagePath.isNullOrBlank() ||
            item.hasLargeCupOption ||
            !item.largeCupImagePath.isNullOrBlank() ||
            concept == "coffee" ||
            concept == "tea"
    }

    private fun startSentenceCompositionTrackingIfNeeded(clickedAt: Long) {
        if (sentenceCompositionStartedAt == 0L) {
            sentenceCompositionStartedAt = clickedAt
            singleIconSpeechOccurredInCurrentSentence = false
        }
        lastIconClickAt = clickedAt
    }

    private fun resetSentenceCompositionTracking() {
        singleIconSpeechOccurredInCurrentSentence = false
        sentenceCompositionStartedAt = 0L
        lastIconClickAt = 0L
    }

    private fun shouldSkipFastCompositionLastIcon(): Boolean {
        if (!speechTimingSettings.speakSingleIconEnabled ||
            !speechTimingSettings.delayedSingleIconSpeakEnabled ||
            !speechTimingSettings.fastCompositionSkipLastIconEnabled ||
            !speechTimingSettings.autoSpeakSentenceEnabled ||
            singleIconSpeechOccurredInCurrentSentence
        ) {
            return false
        }

        val itemCount = sentenceManager.getItems().size
        if (itemCount <= 1) {
            return false
        }

        if (sentenceCompositionStartedAt <= 0L || lastIconClickAt <= sentenceCompositionStartedAt) {
            return false
        }

        val compositionDuration = lastIconClickAt - sentenceCompositionStartedAt
        val fastCompositionThreshold = speechTimingSettings.singleIconSpeakDelayMs * itemCount
        return compositionDuration < fastCompositionThreshold
    }

    private fun speakCurrentSentence() {
        val text = getCurrentSentenceSpeakText()
        if (text.isNotBlank()) {
            val requestId = nextSpeechRequestId("MANUAL_SENTENCE")
            startSentenceSpeech(text, requestId)
        }
    }

    private fun getCurrentSentenceSpeakText(): String {
        val builtSentence = AacSentenceBuilder.buildFactorySentence(recentSentenceAacItems(), languageCode).trim()
        if (builtSentence.isNotBlank()) return builtSentence
        return sentenceManager.getSpeakText(languageCode).trim()
    }

    private fun nextSpeechRequestId(reason: String): Int {
        lastSpeechRequestId += 1
        logTechnical(TAG, "AAC_SPEECH $reason requestId=$lastSpeechRequestId")
        return lastSpeechRequestId
    }

    private fun setPromptText(text: String?) {
        val value = com.rehab2.aac.AacPatientVoiceSettings.text(this, text?.trim().orEmpty(), languageCode)
        txtPrompt.text = value
        txtPrompt.visibility = if (value.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun clearPromptText() {
        setPromptText(null)
    }

    private fun buildTitleText(baseTitle: String): String {
        return baseTitle
    }

    private fun showRepositoryDebugStatus() {
        if (repository.lastDebugCode == "OK") {
            return
        }

        txtTitle.text = buildTitleText(txtTitle.text.toString().lineSequence().firstOrNull().orEmpty())
    }

    private class AacAdapter(
        private val items: List<AacItem>,
        private val gridSize: Int,
        private val labelMode: AacLabelMode,
        private val languageCode: String,
        private val suggestionIds: Set<String>,
        private val onItemClick: (AacItem) -> Unit,
        private val onWaterBindTrace: (AacItem) -> Unit
    ) : RecyclerView.Adapter<AacAdapter.AacViewHolder>() {
        private companion object {
            const val IMAGE_LOG_TAG = "AacCommunicatorActivity"

            fun resolveAacImageFile(
                context: android.content.Context,
                item: AacItem
            ): File? {
                val rawPath = item.imagePath.trim()
                val resolved = com.rehab2.aac.AacPatientImages.resolve(context, item)
                val resolvedFile = resolved?.takeIf { it.exists() && it.isFile }
                if (
                    item.iconSource == com.rehab2.aac.IconSource.SOCA ||
                    item.iconSource == com.rehab2.aac.IconSource.SYSTEM
                ) {
                    val state = if (resolvedFile != null) "resolved" else "missing"
                    debugLog("AAC_IMAGE ${item.iconSource.name}_$state item=${item.id} path=$rawPath")
                }
                return resolvedFile ?: run {
                    debugLog("AAC_IMAGE IMAGE_MISSING item=${item.id}")
                    null
                }
            }

            fun debugLog(message: String) {
                logTechnical(IMAGE_LOG_TAG, message)
            }
        }

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): AacViewHolder {
            val view = android.view.LayoutInflater.from(parent.context)
                .inflate(R.layout.item_aac_tile, parent, false)
            return AacViewHolder(view, gridSize, labelMode, languageCode, suggestionIds, onItemClick, onWaterBindTrace)
        }

        override fun onBindViewHolder(holder: AacViewHolder, position: Int) {
            holder.bind(items[position])
            holder.itemView.post { (holder.itemView.parent as? RecyclerView)?.let { styleVisibleGrid(it) } }
        }

        private fun styleVisibleGrid(grid: RecyclerView) {
            val labels = (0 until grid.childCount).mapNotNull { index ->
                val tile = grid.getChildAt(index)
                tile.findViewById<TextView>(R.id.txtAacTileLabel)?.also { label ->
                    com.rehab2.ui.RehabDesign.label(label)
                    val height = (tile.height * com.rehab2.ui.RehabDesign.LABEL_FRACTION).toInt()
                    if (height > 0 && label.layoutParams.height != height) {
                        label.layoutParams = label.layoutParams.apply { this.height = height }
                    }
                }
            }
            val base = when (gridSize) { 3 -> 18f; 4 -> 16f; 5 -> 14f; else -> 12f }
            val size = when (labelMode) { AacLabelMode.SMALL -> base - 2; AacLabelMode.LARGE -> base + 2; else -> base }
            com.rehab2.ui.RehabDesign.bindGroup(grid, labels, size)
        }

        override fun getItemCount(): Int = items.size

        class AacViewHolder(
            itemView: View,
            private val gridSize: Int,
            private val labelMode: AacLabelMode,
            private val languageCode: String,
            private val suggestionIds: Set<String>,
            private val onItemClick: (AacItem) -> Unit,
            private val onWaterBindTrace: (AacItem) -> Unit
        ) : RecyclerView.ViewHolder(itemView) {
            private companion object {
                val TILE_DEFAULT_COLOR = 0xFF263746.toInt()
                val TILE_CATEGORY_COLOR = 0xFF265B7E.toInt()
                val TILE_SUBCATEGORY_COLOR = 0xFF316A8D.toInt()
                val TILE_NAVIGATION_COLOR = 0xFF5B4A78.toInt()
                val TILE_PRESSED_COLOR = 0xFF3A8790.toInt()
                const val TILE_PRESS_FEEDBACK_MS = 180L
                const val MAX_TILE_IMAGE_DECODE_SIZE = 1024
            }

            private val image: ImageView = itemView.findViewById(R.id.imgAacTile)
            private val label: TextView = itemView.findViewById(R.id.txtAacTileLabel)
            private val context: android.content.Context = itemView.context
            private val defaultImagePaddingPx: Int = (1 * context.resources.displayMetrics.density).toInt()
            private var tileColor: Int = TILE_DEFAULT_COLOR

            fun bind(item: AacItem) {
                applyGridTileHeight(allowRetry = true)
                if (item.id.startsWith("__care_empty_")) {
                    itemView.visibility = View.INVISIBLE
                    itemView.setOnClickListener(null)
                    itemView.contentDescription = null
                    return
                }
                itemView.visibility = View.VISIBLE
                tileColor = tileColorFor(item)
                itemView.setBackgroundColor(tileColor)
                image.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                if (isYesNoVisualItem(item)) {
                    image.setPadding(0, 0, 0, 0)
                    image.alpha = 1.0f
                } else {
                    image.setPadding(
                        defaultImagePaddingPx,
                        defaultImagePaddingPx,
                        defaultImagePaddingPx,
                        defaultImagePaddingPx
                    )
                }
                if (item.id == "water") {
                    debugLog("TRACE water adapter bind children=${item.children.size} ids=${item.children}")
                    onWaterBindTrace(item)
                }
                val resolvedLabel = AacLocalizedTextResolver.resolveLabel(item, AacLanguageResolver.displayLanguage(itemView.context))
                label.text = if (item.id in suggestionIds) "\u2B50 $resolvedLabel" else resolvedLabel
                label.gravity = Gravity.CENTER
                label.setTypeface(label.typeface, Typeface.BOLD)
                label.maxLines = 1
                image.setImageBitmap(null)
                bindImage(item)
                applyLabelMode()
                if (item.fixedTopRowPosition != null) {
                    if (image.drawable == null) label.visibility = View.VISIBLE
                    label.maxLines = 2
                    androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                        label, 8, 12, 1, TypedValue.COMPLEX_UNIT_SP
                    )
                }

                itemView.contentDescription = resolvedLabel
                if (com.rehab2.aac.AacIconPresentation.hidden(context)) {
                    label.visibility=View.GONE
                    image.scaleType=android.widget.ImageView.ScaleType.FIT_CENTER
                    image.setPadding(2,2,2,2)
                    tileColor=if(com.rehab2.aac.AacIconPresentation.light(context)) 0xffeeeeee.toInt() else 0xff34414d.toInt()
                    itemView.setBackgroundColor(tileColor)
                }
                itemView.setOnClickListener {
                    debugLog("AAC_INPUT tile_tap_received item=${item.id}")
                    showPressedFeedback()
                    onItemClick(item)
                }
            }

            private fun showPressedFeedback() {
                itemView.setBackgroundColor(TILE_PRESSED_COLOR)
                itemView.postDelayed({
                    itemView.setBackgroundColor(tileColor)
                }, TILE_PRESS_FEEDBACK_MS)
            }

            private fun applyGridTileHeight(allowRetry: Boolean) {
                val recyclerView = itemView.parent as? RecyclerView
                val availableHeight = recyclerView?.let { parent ->
                    parent.height - parent.paddingTop - parent.paddingBottom
                } ?: 0
                if (availableHeight <= 0) {
                    if (allowRetry) {
                        itemView.post { applyGridTileHeight(allowRetry = false) }
                    }
                    return
                }

                val margins = (itemView.layoutParams as? android.view.ViewGroup.MarginLayoutParams)
                val verticalMargins = (margins?.topMargin ?: 0) + (margins?.bottomMargin ?: 0)
                val targetHeight = ((availableHeight / gridSize.coerceIn(3, 6)) - verticalMargins)
                    .coerceAtLeast(1)
                val layoutParams = itemView.layoutParams
                if (layoutParams.height != targetHeight) {
                    layoutParams.height = targetHeight
                    itemView.layoutParams = layoutParams
                }
            }

            private fun tileColorFor(item: AacItem): Int {
                return when {
                    isYesNoVisualItem(item) -> TILE_DEFAULT_COLOR
                    item.actionType == "go_back" || item.actionType == "go_home" -> TILE_NAVIGATION_COLOR
                    item.actionType == "open_page" -> TILE_CATEGORY_COLOR
                    item.children.isNotEmpty() -> TILE_SUBCATEGORY_COLOR
                    else -> TILE_DEFAULT_COLOR
                }
            }

            private fun isYesNoVisualItem(item: AacItem): Boolean {
                val conceptId = item.conceptId?.trim().orEmpty()
                return item.id == "no" ||
                    item.id == "yes" ||
                    item.id == "quick_no" ||
                    item.id == "quick_yes" ||
                    conceptId == "no" ||
                    conceptId == "yes" ||
                    conceptId == "core.no" ||
                    conceptId == "core.yes"
            }

            private fun bindImage(item: AacItem) {
                val imageFile = resolveAacImageFile(context, item)
                if (imageFile == null) {
                    debugLog("AAC_IMAGE FALLBACK_TEXT_ICON item=${item.id}")
                    showMissingImageFallback()
                    return
                }

                try {
                    val bitmap = decodeTileBitmap(imageFile)
                    if (bitmap != null) {
                        debugLog("AAC_IMAGE IMAGE_LOADED item=${item.id}")
                        image.alpha = 1.0f
                        image.setImageBitmap(bitmap)
                    } else {
                        handleImageLoadFailure(item)
                    }
                } catch (_: Exception) {
                    handleImageLoadFailure(item)
                } catch (_: OutOfMemoryError) {
                    handleImageLoadFailure(item)
                }
            }

            private fun handleImageLoadFailure(item: AacItem) {
                debugLog("AAC_IMAGE IMAGE_LOAD_ERROR item=${item.id}")
                if (item.iconSource == com.rehab2.aac.IconSource.SOCA) {
                    debugLog("AAC_IMAGE SOCA_decode_failed item=${item.id} path=${item.imagePath}")
                }
                debugLog("AAC_IMAGE FALLBACK_TEXT_ICON item=${item.id}")
                showMissingImageFallback()
            }

            private fun debugLog(message: String) {
                logTechnical("AacCommunicatorActivity", message)
            }

            private fun decodeTileBitmap(imageFile: File): android.graphics.Bitmap? {
                val boundsOptions = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeFile(imageFile.absolutePath, boundsOptions)
                if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                    return null
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = calculateImageSampleSize(boundsOptions.outWidth, boundsOptions.outHeight)
                }
                return BitmapFactory.decodeFile(imageFile.absolutePath, decodeOptions)
            }

            private fun calculateImageSampleSize(width: Int, height: Int): Int {
                var sampleSize = 1
                while (width / sampleSize > MAX_TILE_IMAGE_DECODE_SIZE || height / sampleSize > MAX_TILE_IMAGE_DECODE_SIZE) {
                    sampleSize *= 2
                }
                return sampleSize
            }

            private fun showMissingImageFallback() {
                image.alpha = 0.0f
                image.setImageDrawable(null)
                if (labelMode == AacLabelMode.HIDDEN) {
                    label.visibility = View.VISIBLE
                    label.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelTextSizeSp())
                    label.maxLines = 1
                }
            }

            private fun applyLabelMode() {
                when (labelMode) {
                    AacLabelMode.HIDDEN -> {
                        label.visibility = View.GONE
                    }
                    AacLabelMode.SMALL -> {
                        label.visibility = View.VISIBLE
                        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, (labelTextSizeSp() - 2f).coerceAtLeast(10f))
                        label.maxLines = 1
                    }
                    AacLabelMode.NORMAL -> {
                        label.visibility = View.VISIBLE
                        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelTextSizeSp())
                        label.maxLines = 1
                    }
                    AacLabelMode.LARGE -> {
                        label.visibility = View.VISIBLE
                        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, (labelTextSizeSp() + 2f).coerceAtMost(18f))
                        label.maxLines = 1
                    }
                }
            }

            private fun labelTextSizeSp(): Float {
                return when (gridSize) {
                    3 -> 18f
                    4 -> 16f
                    5 -> 14f
                    6 -> 12f
                    else -> 16f
                }
            }
        }
    }

    private data class DrinksCategoryRefreshResult(
        val rebuilt: Boolean,
        val exists: Boolean,
        val size: Long,
        val path: String
    ) {
        val isReady: Boolean
            get() = rebuilt && exists && size > 0L
    }

    private companion object {
        const val TAG = "AacCommunicatorActivity"
        const val DRINKS_CATEGORY_PAGE_ID = "drinks_v2"
        const val WATER_NODE_ID = "water"
        const val VIDEO_CALL_PROFILE_ID = "video_call"
        const val AAC_PREFS_FILE = "rehab2_prefs"
        const val PREF_AAC_GRID_SIZE = "aac_grid_size"
        const val DEFAULT_AAC_GRID_SIZE = 3
        const val PREF_AAC_PERSISTENT_TOP_ROW_ENABLED = "aac_persistent_top_row_enabled"
        const val PREF_AAC_PERSISTENT_TOP_ROW_COUNT = "aac_persistent_top_row_count"
        const val PREF_AAC_PERSISTENT_TOP_ROW_ITEM_IDS = "aac_persistent_top_row_item_ids"
        const val MIN_PERSISTENT_TOP_ROW_COUNT = 3
        const val MAX_PERSISTENT_TOP_ROW_COUNT = 5
        const val MAX_POST_SPEECH_SINGLE_ICON_DELAY_MS = 100L
        const val POST_SPEECH_FAST_RESPONSE_WINDOW_MS = 1500L
        // The first grid row is locked; its size follows the selected 3..6 columns.
        const val DEFAULT_PERSISTENT_TOP_ROW_COUNT = 5
        val DEFAULT_PERSISTENT_TOP_ROW_ITEM_IDS = AacFixedTopRow.ids
        val PAIN_SIDE_ITEM_IDS = setOf("pain_left", "pain_right", "pain_both")
        val PAIN_FOLLOW_UP_ITEM_IDS = setOf("pain_light", "pain_medium", "pain_strong")
        val PAIN_TIME_ITEM_IDS = setOf(
            "pain_since_today",
            "pain_since_yesterday",
            "pain_since_morning",
            "pain_since_evening"
        )
        val MISS_PERSON_TARGET_IDS = listOf(
            "person_dusan",
            "person_zana",
            "person_sergej",
            "person_julija",
            "person_oksana",
            "person_inna",
            "person_franc"
        )
    }
}
