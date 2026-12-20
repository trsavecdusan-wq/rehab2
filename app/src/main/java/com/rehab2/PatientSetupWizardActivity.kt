package com.rehab2

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.AacContentBootstrap
import com.rehab2.aac.AacEditorStorage
import com.rehab2.aac.AacStarterContentV1
import com.rehab2.aac.AacStoragePaths
import com.rehab2.aac.PatientProfileSettings
import java.io.File
import java.util.Locale

class PatientSetupWizardActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    private companion object {
        private const val PREFS_FILE = "rehab2_prefs"
        private const val PREF_AAC_GRID_SIZE = "aac_grid_size"
        private const val PREF_AAC_PERSISTENT_TOP_ROW_COUNT = "aac_persistent_top_row_count"
        private const val DEFAULT_AAC_GRID_SIZE = 5
        private const val DEFAULT_TOP_ROW_COUNT = 5
        private const val REQUEST_PICK_PATIENT_PHOTO = 4301
        private val GRID_OPTIONS = listOf(3, 4, 5, 6)
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var content: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var helperView: TextView
    private lateinit var cancelWizardButton: Button
    private lateinit var backButton: Button
    private lateinit var skipButton: Button
    private lateinit var nextButton: Button

    private var step = 0
    private var patientName = ""
    private var patientGender = PatientProfileSettings.GENDER_FEMALE
    private var mainLanguage = ""
    private lateinit var owner: String
    private var displayChoice: String? = null
    private var speechChoice: String? = null
    private var controlsChoice: String? = null
    private var draftPhoto: ByteArray? = null
    private var draftExtension = ""
    private var gridSize = DEFAULT_AAC_GRID_SIZE
    private var selectedPhotoFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(PREFS_FILE, MODE_PRIVATE)
        owner = com.rehab2.calls.CallContactStore.patient(this)
        loadExistingValues()
        buildLayout()
        renderStep()
    }

    private fun loadExistingValues() {
        val profile = PatientProfileSettings.load(this)
        patientName = profile.firstName
        patientGender = PatientProfileSettings.normalizeGender(profile.gender)
        mainLanguage = profile.mainLanguage
        gridSize = prefs.getInt(com.rehab2.aac.AacStoragePaths.profileKey(this@PatientSetupWizardActivity,PREF_AAC_GRID_SIZE), DEFAULT_AAC_GRID_SIZE).coerceIn(3, 6)
        selectedPhotoFile = existingPatientPhotoFile()
    }

    private fun buildLayout() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF121417.toInt())
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        titleView = TextView(this).apply {
            setTextColor(0xFFF4F7FA.toInt())
            textSize = 30f
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val titleParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        root.addView(titleView, titleParams)

        helperView = TextView(this).apply {
            setTextColor(0xFFC8D0D8.toInt())
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(20))
        }
        val helperParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        root.addView(helperView, helperParams)

        cancelWizardButton = actionButton(t("screen.patient.dd3d7858e977"), 0xFF8A3A3A.toInt()).apply {
            setOnClickListener { finish() }
        }
        val cancelParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(64)
        ).apply {
            bottomMargin = dp(16)
        }
        root.addView(cancelWizardButton, cancelParams)

        val scrollView = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scrollView.addView(content)
        val scrollParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        root.addView(scrollView, scrollParams)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(16), 0, 0)
        }
        backButton = actionButton(t("screen.patient.0d434e303c42"), 0xFF3A3F45.toInt()).apply {
            setOnClickListener {
                if (step == 0) finish() else {
                    step -= 1
                    renderStep()
                }
            }
        }
        skipButton = actionButton(t("screen.patient.303ad4132a42"), 0xFF3A3F45.toInt()).apply {
            setOnClickListener {
                if (step == 3) {
                    step += 1
                    renderStep()
                }
            }
        }
        nextButton = actionButton(t("screen.patient.f96f3856be79"), 0xFF2F5F9E.toInt()).apply {
            setOnClickListener { handleNext() }
        }
        val backParams = LinearLayout.LayoutParams(0, dp(64), 1f).apply {
            marginEnd = dp(8)
        }
        val skipParams = LinearLayout.LayoutParams(0, dp(64), 1f).apply {
            marginEnd = dp(8)
        }
        val nextParams = LinearLayout.LayoutParams(0, dp(64), 1f)
        buttonRow.addView(backButton, backParams)
        buttonRow.addView(skipButton, skipParams)
        buttonRow.addView(nextButton, nextParams)
        val buttonRowParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        root.addView(buttonRow, buttonRowParams)

        setContentView(root)
    }

    private fun renderStep() {
        content.removeAllViews()
        skipButton.visibility = if (step == 3) View.VISIBLE else View.GONE
        nextButton.text = if (step == 4) t("screen.patient.71e54c5e652c") else t("screen.patient.f96f3856be79")
        titleView.text = t("screen.patient.4ba98634035d", "p0" to (step + 1).toString())
        when (step) {
            0 -> renderNameStep()
            1 -> renderLanguageStep()
            2 -> renderGridStep()
            3 -> renderPhotoStep()
            else -> renderConfirmStep()
        }
    }

    private fun renderNameStep() {
        helperView.text = t("screen.patient.0dbb4efc98d2")
        content.addView(sectionText(t("screen.patient.b5029748f87e")))
        content.addView(editText(t("screen.patient.0dbb4efc98d2"), patientName) { patientName = it })
        content.addView(choiceButton(t("screen.patient.4aeadb75e400"), selected = patientGender == PatientProfileSettings.GENDER_FEMALE) {
            patientGender = PatientProfileSettings.GENDER_FEMALE
            renderStep()
        })
        content.addView(choiceButton(t("screen.patient.f2d0837678ca"), selected = patientGender == PatientProfileSettings.GENDER_MALE) {
            patientGender = PatientProfileSettings.GENDER_MALE
            renderStep()
        })
    }

    private fun renderLanguageStep() {
        val display = displayChoice ?: com.rehab2.aac.AacLanguageResolver.displayLanguage(this)
        val speech = speechChoice ?: com.rehab2.aac.AacLanguageResolver.readSelectedLanguageCode(this)
        for (isDisplay in listOf(true,false)) {
            content.addView(sectionText(t(if(isDisplay) "workspace.display" else "workspace.speech")))
            com.rehab2.settings.L10n.supported().forEach { code ->
                content.addView(choiceButton(com.rehab2.settings.L10n.languageName(code, code),
                    selected = code == (if(isDisplay) display else speech)) {
                    if(isDisplay) displayChoice = code else speechChoice = code
                    renderStep()
                })
            }
        }
        helperView.text = t("screen.patient.85a94999724b")
        content.addView(sectionText(t("screen.patient.a3f66754c7e7")))
        content.addView(editText(t("screen.patient.85a94999724b"), PatientProfileSettings.languageDisplay(mainLanguage.ifBlank { "sl" }, com.rehab2.settings.L10n.ui(this))) { mainLanguage = it })
        com.rehab2.settings.L10n.supported().forEach { language ->
            content.addView(choiceButton(com.rehab2.settings.L10n.languageName(language, language)) {
                mainLanguage = language
                renderStep()
            })
        }
    }

    private fun renderGridStep() {
        helperView.text = t("screen.patient.792468a10563")
        content.addView(sectionText(t("screen.patient.304b7d0037ff")))
        val side = controlsChoice ?: com.rehab2.patient.PatientProfileStore.load(this).controlsSide
        for (option in listOf("left","right")) {
            content.addView(choiceButton(t("workspace."+option),selected=option==side) {
                controlsChoice=option
                renderStep()
            })
        }
        GRID_OPTIONS.forEach { size ->
            content.addView(choiceButton("${size}x$size", selected = gridSize == size) {
                gridSize = size
                renderStep()
            })
        }
    }

    private fun renderPhotoStep() {
        helperView.text = t("screen.patient.de157dd51e84")
        content.addView(sectionText(t("screen.patient.2760c27855c2")))
        val currentPhoto = selectedPhotoFile?.takeIf { it.exists() && it.isFile && it.length() > 0L }
        val staged = draftPhoto
        if (currentPhoto != null || staged != null) {
            fun decode(options: BitmapFactory.Options) = if (staged == null)
                BitmapFactory.decodeFile(currentPhoto!!.path,options)
            else BitmapFactory.decodeByteArray(staged,0,staged.size,options)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            decode(bounds)
            bounds.inJustDecodeBounds = false
            while(maxOf(bounds.outHeight,bounds.outWidth) / bounds.inSampleSize.coerceAtLeast(1)>1024)
                bounds.inSampleSize = bounds.inSampleSize.coerceAtLeast(1)*2
            decode(bounds)?.let { bitmap ->
                val previewView = ImageView(this).apply {
                    setImageBitmap(bitmap)
                    adjustViewBounds = true
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(0xFF1E2329.toInt())
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                }
                val previewParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(260)
                ).apply {
                    bottomMargin = dp(12)
                }
                content.addView(previewView, previewParams)
            }
            content.addView(summaryText(t("screen.patient.c638f74452fc"), if(staged!=null)t("workspace.preview") else currentPhoto!!.name))
        } else {
            content.addView(summaryText(t("screen.patient.0b1d1942fdb1"), t("screen.patient.4f6f23788c48")))
        }
        content.addView(choiceButton(t("screen.patient.fdb2cfe08607")) {
            openPatientPhotoPicker()
        })
    }

    private fun renderConfirmStep() {
        helperView.text = t("screen.patient.b40cfddc7211")
        content.addView(sectionText(t("screen.patient.e9e2f7a470ca")))
        content.addView(summaryText(t("screen.patient.0dbb4efc98d2"), patientName.ifBlank { t("screen.patient.c587f24f872c") }))
        content.addView(summaryText(t("screen.patient.b1f8eb5f48b1"), t(if(patientGender == PatientProfileSettings.GENDER_MALE) "screen.settings.genderMale" else "screen.settings.genderFemale")))
        content.addView(summaryText(t("screen.patient.85a94999724b"), PatientProfileSettings.languageDisplay(mainLanguage.ifBlank { "sl" }, com.rehab2.settings.L10n.ui(this))))
        displayChoice?.let { content.addView(summaryText(t("workspace.display"),com.rehab2.settings.L10n.languageName(it,it))) }
        speechChoice?.let { content.addView(summaryText(t("workspace.speech"),com.rehab2.settings.L10n.languageName(it,it))) }
        controlsChoice?.let { content.addView(sectionText(t("workspace."+it))) }
        content.addView(summaryText(t("screen.patient.792468a10563"), "${gridSize}x$gridSize"))
        content.addView(summaryText(t("screen.patient.0b1d1942fdb1"), if(draftPhoto!=null)t("workspace.preview") else selectedPhotoFile?.takeIf { it.exists() && it.length() > 0L }?.name ?: t("screen.patient.6bfb235d880f")))
    }

    private fun handleNext() {
        when (step) {
            0 -> {
                if (patientName.isBlank()) {
                    Toast.makeText(this, t("screen.patient.7a47c65f4504"), Toast.LENGTH_SHORT).show()
                    return
                }
                step += 1
            }
            1 -> {
                if (mainLanguage.isBlank()) mainLanguage = "sl"
                step += 1
            }
            2, 3 -> step += 1
            else -> {
                saveWizardValues()
                return
            }
        }
        renderStep()
    }

    private fun saveWizardValues() {
        if (owner != com.rehab2.calls.CallContactStore.patient(this)) { finish();return }
        val currentProfile = PatientProfileSettings.load(this)
        val updatedProfile = currentProfile.copy(
            firstName = patientName,
            gender = patientGender,
            mainLanguage = mainLanguage.ifBlank { "sl" }
        )
        val profileSaved = PatientProfileSettings.saveWithChoices(this, updatedProfile, owner, displayChoice, speechChoice, controlsChoice)
        if (!profileSaved || owner != com.rehab2.calls.CallContactStore.patient(this)) {
            Toast.makeText(this,t("screen.patient.ddb14a6ead02"),Toast.LENGTH_LONG).show()
            return
        }
        if (!commitPhoto()) {
            Toast.makeText(this,t("screen.patient.1ed242dbfe6a"),Toast.LENGTH_LONG).show()
            return
        }
        val speechSynced = profileSaved && syncPatientProfileAacSpeech(currentProfile, updatedProfile)
        val normalizedTopRowCount = gridSize
        prefs.edit()
            .putInt(com.rehab2.aac.AacStoragePaths.profileKey(this@PatientSetupWizardActivity,PREF_AAC_GRID_SIZE), gridSize)
            .putInt(com.rehab2.aac.AacStoragePaths.profileKey(this@PatientSetupWizardActivity,PREF_AAC_PERSISTENT_TOP_ROW_COUNT), normalizedTopRowCount)
            .apply()

        Toast.makeText(
            this,
            when {
                profileSaved && speechSynced -> t("screen.patient.fb6372625684")
                profileSaved -> t("screen.patient.200073ad0f77")
                else -> t("screen.patient.ddb14a6ead02")
            },
            Toast.LENGTH_LONG
        ).show()
        finish()
    }

    @Deprecated("Uses the platform picker without adding new storage or permissions.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PICK_PATIENT_PHOTO) return

        val selectedUri = data?.data
        if (resultCode == Activity.RESULT_OK && selectedUri != null && saveSelectedPatientPhoto(selectedUri)) {
            Toast.makeText(this, t("screen.patient.98c379b053e0"), Toast.LENGTH_SHORT).show()
            renderStep()
        } else {
            Toast.makeText(this, t("screen.patient.1ed242dbfe6a"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openPatientPhotoPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            startActivityForResult(intent, REQUEST_PICK_PATIENT_PHOTO)
        } catch (_: Exception) {
            Toast.makeText(this, t("screen.patient.1ed242dbfe6a"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveSelectedPatientPhoto(uri: Uri): Boolean {
        if (owner != com.rehab2.calls.CallContactStore.patient(this)) return false
        return runCatching {
            val bytes = contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val block = ByteArray(16384)
                while(true) {
                    val n = input.read(block)
                    if(n < 0) break
                    if(out.size()+n > 8*1024*1024) return false
                    out.write(block,0,n)
                }
                out.toByteArray()
            } ?: return false
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            if(bounds.outWidth<=0 || bounds.outHeight<=0 || bounds.outWidth.toLong()*bounds.outHeight>64000000L) return false
            val ext=when(bounds.outMimeType){
                "image/jpeg"->"jpg"
                "image/webp"->"webp"
                "image/png"->"png"
                else->return false
            }
            if (selectedPhotoFile?.let { it.extension!=ext }==true) return false
            draftPhoto?.fill(0)
            draftPhoto = bytes
            draftExtension = ext
            true
        }.getOrDefault(false)
    }

    private fun commitPhoto(): Boolean {
        val draft = draftPhoto ?: return true
        if(owner != com.rehab2.calls.CallContactStore.patient(this)) return false
        val dir = AacStoragePaths.getIconsPatientDir(this) ?: return false
        val target = File(dir,"patient_profile_photo."+draftExtension)
        return runCatching {
            check(dir.isDirectory || dir.mkdirs())
            check(existingPatientPhotoFile() == selectedPhotoFile)
            val atomic = android.util.AtomicFile(target)
            val out = atomic.startWrite()
            try { out.write(draft);atomic.finishWrite(out) }
            catch(e: Exception){ atomic.failWrite(out);throw e }
            true
        }.getOrDefault(false)
    }

    override fun onDestroy() {
        draftPhoto?.fill(0)
        draftPhoto = null
        super.onDestroy()
    }

    private fun existingPatientPhotoFile(): File? {
        val patientDir = AacStoragePaths.getIconsPatientDir(this) ?: return null
        return listOf("patient_profile_photo.jpg", "patient_profile_photo.png", "patient_profile_photo.webp")
            .map { File(patientDir, it) }
            .firstOrNull { it.exists() && it.isFile && it.length() > 0L }
    }

    private fun syncPatientProfileAacSpeech(previous: PatientProfileSettings, profile: PatientProfileSettings): Boolean {
        return try {
            AacContentBootstrap.ensurePatientStartupContent(this, AacStarterContentV1.items())
            AacEditorStorage.syncProfileSpeech(this, previous, profile)
        } catch (_: Exception) {
            false
        }
    }

    private fun editText(hintText: String, value: String, onChange: (String) -> Unit): EditText {
        return EditText(this).apply {
            hint = hintText
            setText(value)
            setTextColor(0xFFF4F7FA.toInt())
            setHintTextColor(0xFF9EA8B2.toInt())
            textSize = 20f
            minHeight = dp(64)
            setPadding(dp(16), 0, dp(16), 0)
            backgroundTintList = ColorStateList.valueOf(0xFF2A3138.toInt())
            setOnFocusChangeListener { _, hasFocus ->
                if (!hasFocus) onChange(text?.toString().orEmpty())
            }
            addTextChangedListener(SimpleTextWatcher { onChange(it) })
        }
    }

    private fun choiceButton(text: String, selected: Boolean = false, onClick: () -> Unit): Button {
        return actionButton(text, if (selected) 0xFF2F5F9E.toInt() else 0xFF3A3F45.toInt()).apply {
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(64)).apply {
                bottomMargin = dp(12)
            }
        }
    }

    private fun actionButton(text: String, color: Int): Button {
        return Button(this).apply {
            this.text = text
            setAllCaps(false)
            setTextColor(0xFFF4F7FA.toInt())
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            backgroundTintList = ColorStateList.valueOf(color)
        }
    }

    private fun sectionText(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(0xFFC8D0D8.toInt())
            textSize = 18f
            setPadding(0, 0, 0, dp(16))
        }
    }

    private fun summaryText(label: String, value: String): TextView {
        return TextView(this).apply {
            text = "$label\n$value"
            setTextColor(0xFFF4F7FA.toInt())
            textSize = 20f
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = android.graphics.drawable.ColorDrawable(0xFF1E2329.toInt())
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private class SimpleTextWatcher(private val onChanged: (String) -> Unit) : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            onChanged(s?.toString().orEmpty())
        }
        override fun afterTextChanged(s: android.text.Editable?) = Unit
    }
}
