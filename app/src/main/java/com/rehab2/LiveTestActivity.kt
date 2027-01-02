package com.rehab2

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*

/** Caregiver tools, entered from the existing PIN-protected settings path. */
class LiveTestActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key:String,vararg arguments:Pair<String,String>)=com.rehab2.settings.L10n.uiText(this,key,*arguments)
    private var photoItem: String? = null
    private var photoPatient: String? = null
    private val photoPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val id = photoItem; val patient = photoPatient
        photoItem = null; photoPatient = null
        if (uri != null && id != null && patient != null) {
            val saved = AacPatientImages.importPhoto(this, patient, id, uri)
            toast(if (saved) t("screen.monitor.c69c04879249") else t("screen.monitor.252774ce1a52"))
        }
    }
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var report: TextView
    private val refresh = object : Runnable {
        override fun run() {
            LiveTestSession.validate(this@LiveTestActivity)
            status.text = "${if (LiveTestSession.active) t("screen.monitor.4adb7726c2f5") else t("screen.monitor.bb823af434be")}\n${AacSpeechPreparation.status.render(this@LiveTestActivity)}"
            report.text = LiveTestSession.report(this@LiveTestActivity)
            handler.postDelayed(this, 1000)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        photoItem = savedInstanceState?.getString("photoItem")
        photoPatient = savedInstanceState?.getString("photoPatient")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 16, 24, 16) }
        fun text(value: String) = TextView(this).apply { text = value; textSize = 18f; setPadding(0, 12, 0, 12); root.addView(this) }
        fun button(value: String, action: () -> Unit) = Button(this).apply {
            text = value; textSize = 18f; minHeight = 64; setOnClickListener { action() }; root.addView(this)
        }
        text(t("screen.monitor.b9321930ce83", "p0" to (BuildConfig.VERSION_NAME).toString()))
        button(t("screen.monitor.a8f3ac112ddf")) { startActivity(Intent(this,KioskSettingsActivity::class.java)) }
        button(t("screen.monitor.11a33e84797a")) { startActivity(Intent(this, LiveCaptureActivity::class.java)) }
        text(t("screen.monitor.0dd497c52278"))
        button(t("screen.monitor.1774afbd525d")) {
            if (AacHomeLayout.backup(this)) { AacHomeLayout.setEnabled(this, true); toast(t("screen.monitor.7efb52155381")) }
            else toast(t("screen.monitor.7306d0fe6cbe"))
        }
        button(t("screen.monitor.4414fae95455")) {
            AacHomeLayout.setEnabled(this, false); toast(t("screen.monitor.8b48f4aed4e2"))
        }
        button(t("screen.monitor.b2ea5ec5f1b6")) {
            AlertDialog.Builder(this).setTitle(t("screen.monitor.f5f710e0f6ff"))
                .setMessage(t("screen.monitor.86ac2af456be"))
                .setNegativeButton(t("screen.monitor.245fb6f29e34"), null).setPositiveButton(t("screen.monitor.6c2c53220678")) { _, _ ->
                    getSharedPreferences(AacSpeechTimingSettings.PREFS_FILE, MODE_PRIVATE).edit()
                        .putLong(AacSpeechTimingSettings.PREF_FIXED_TOP_ROW_SPEAK_DELAY_MS, 0)
                        .putLong(AacSpeechTimingSettings.PREF_MAIN_ICON_SPEAK_DELAY_MS, 0)
                        .putLong(AacSpeechTimingSettings.PREF_SUB_ICON_SPEAK_DELAY_MS, 0)
                        .putLong("aac_voice_assistant_question_delay_ms", 0).apply()
                    toast(t("screen.monitor.8e760478ff64"))
                }.show()
        }
        button(t("screen.monitor.10536a1115ae")) {
            AlertDialog.Builder(this).setTitle(t("screen.monitor.122958a3d281"))
                .setMessage(t("screen.monitor.95caf3ae7179"))
                .setNegativeButton(t("screen.monitor.245fb6f29e34"), null).setPositiveButton(t("screen.monitor.16002c9b0a88")) { _, _ ->
                    if (!AacSpeechPreparation.start(this, AacLanguageResolver.readSelectedLanguageCode(this))) toast(t("screen.monitor.537d80809458"))
                }.show()
        }
        button(t("screen.monitor.inspectSpeech")) {
            if(!AacSpeechPreparation.start(this,AacLanguageResolver.readSelectedLanguageCode(this),inspectOnly=true))
                toast(t("screen.monitor.537d80809458"))
        }
        button(t("screen.monitor.7881a0e116f3")) { AacSpeechPreparation.cancel() }
        text(t("screen.monitor.151db0745a2c"))
        button(t("screen.monitor.9f721a049e86")) {
            AlertDialog.Builder(this).setTitle(t("screen.monitor.38b4c92f0412"))
                .setMessage(t("screen.monitor.385611531566"))
                .setNegativeButton(t("screen.monitor.b417d12e8818"), null).setPositiveButton(t("screen.monitor.c174f6f68027")) { _, _ ->
                    LiveTestSession.start(this)
                    startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    finish()
                }.show()
        }
        status = text("")
        text(t("screen.monitor.563c7df55c56"))
        val note = EditText(this).apply { hint = t("screen.monitor.1fccebd2dc1e"); root.addView(this) }
        button(t("screen.monitor.65f31921a39e")) {
            if (LiveTestSession.active) { LiveTestSession.record("note_observed", note.text.toString()); note.text.clear() }
            else toast(t("screen.monitor.ba03dd871f74"))
        }
        button(t("screen.monitor.0cc8fbbda33b")) {
            if (LiveTestSession.active) { LiveTestSession.record("note_confirmed", note.text.toString()); note.text.clear() }
            else toast(t("screen.monitor.ba03dd871f74"))
        }
        report = text("")
        text(t("screen.monitor.c769d1d685b0"))
        text(t("screen.monitor.31f1f360affa"))
        button(t("screen.monitor.cd9089a41eb4")) {
            AlertDialog.Builder(this).setTitle(t("screen.monitor.3705366270ab"))
                .setItems(AacHomeLayout.ids.map { id -> LiveSuggestions.catalog(this).firstOrNull { it.id==id }?.let { AacLocalizedTextResolver.resolveLabel(it,com.rehab2.settings.L10n.ui(this)) } ?: id }.toTypedArray()) { _, index ->
                    photoItem = AacHomeLayout.ids[index]
                    photoPatient = AacPatientImages.store(this).currentPatientId()
                    photoPicker.launch("image/*")
                }.setNegativeButton(t("screen.monitor.245fb6f29e34"), null).show()
        }
        button(t("screen.monitor.614ce7d4cf90")) { startActivity(Intent(this, PatientPersonalizationActivity::class.java)) }
        button(t("screen.monitor.f4322d2a9715")) { LiveTestSession.clear(); report.text = LiveTestSession.report(this@LiveTestActivity) }
        button(t("screen.monitor.0d434e303c42")) { finish() }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(LiveTestSession.cameraStop(this@LiveTestActivity),
                LinearLayout.LayoutParams(-1, -2))
            addView(ScrollView(this@LiveTestActivity).apply { addView(root) },
                LinearLayout.LayoutParams(-1, 0, 1f))
        })
        SettingsGuide.install(this, SettingsGuideTopics.live)
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("photoItem", photoItem); outState.putString("photoPatient", photoPatient)
        super.onSaveInstanceState(outState)
    }
    override fun onResume() { super.onResume(); handler.post(refresh) }
    override fun onPause() { handler.removeCallbacks(refresh); super.onPause() }
    private fun toast(text: String) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show() }
}
