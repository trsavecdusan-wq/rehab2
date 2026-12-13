package com.rehab2

import com.rehab2.aac.AacFixedTopRow

import android.app.AlertDialog
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.BroadcastReceiver
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.util.Patterns
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.rehab2.aac.AacAssistSettings
import com.rehab2.aac.AacEmailRecipients
import com.rehab2.aac.ai.AacObservation
import com.rehab2.aac.AudioDuckingSettings
import com.rehab2.aac.AacAudioPlayer
import com.rehab2.aac.AacCommunicationContext
import com.rehab2.aac.AacCommunicationContextPrefs
import com.rehab2.aac.AacLanguageResolver
import com.rehab2.aac.AacGuidedFollowUpSettings
import com.rehab2.aac.AacItem
import com.rehab2.aac.AacContentDiagnostics
import com.rehab2.aac.AacContentBootstrap
import com.rehab2.aac.AacEditorStorage
import com.rehab2.aac.AacKeywordMatcher
import com.rehab2.aac.AacKeywordListenerSettings
import com.rehab2.aac.AacLocalJsonLoader
import com.rehab2.aac.AacProfileStore
import com.rehab2.aac.AacSampleContentCreator
import com.rehab2.aac.AacStoragePaths
import com.rehab2.aac.AacStarterContentV1
import com.rehab2.aac.AacSpeechApiConfig
import com.rehab2.aac.AacSpeechCache
import com.rehab2.aac.AacSpeechCoordinator
import com.rehab2.aac.AacSpeechLoudnessSettings
import com.rehab2.aac.AacSpeechTimingSettings
import com.rehab2.aac.AacUsageStats
import com.rehab2.aac.AacVendingScenario
import com.rehab2.aac.IconSource
import com.rehab2.aac.OpenAiAacSpeechApiClient
import com.rehab2.aac.PatientProfileSettings
import com.rehab2.aac.StatusOrientationSettings
import com.rehab2.aac.WeatherSource
import org.json.JSONArray
import java.io.File
import java.text.DateFormat
import java.text.Normalizer
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class CoreAacAuditItem(
    val key: String,
    val label: String,
    val color: String,
    val emojiFallback: String,
    val speechTextSl: String,
    val filename: String,
    val ids: Set<String>,
    val labels: Set<String>,
    val starterIds: Set<String> = ids
)

private data class ImageQualityAudit(
    val checkedImages: Int,
    val smallImages: Int,
    val largeImages: Int
)

private data class CoreIconVisualAudit(
    val existingCount: Int,
    val smallCount: Int,
    val missingFilenames: List<String>
)

private data class PersonPhotoAuditItem(
    val itemId: String,
    val label: String,
    val filename: String
)

private data class PeoplePhotoAudit(
    val existingCount: Int,
    val missingFilenames: List<String>,
    val lines: List<String>
)

class SettingsActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    private fun measure(value: Number, unit: String) = com.rehab2.settings.L10n.measure(value, unit, com.rehab2.settings.L10n.ui(this))
    private var selectedPatientGender = PatientProfileSettings.GENDER_FEMALE
    private fun patientGenderLabel(gender: String) = t(if(gender == PatientProfileSettings.GENDER_MALE) "screen.settings.genderMale" else "screen.settings.genderFemale")
    private enum class SettingsSection {
        PATIENT,
        COMMUNICATOR,
        SPEECH,
        ORIENTATION,
        ADVANCED
    }

    private enum class SettingsDisplayMode {
        THERAPIST,
        ADVANCED
    }

    companion object {
        private const val PREFS_FILE = "rehab2_prefs"
        private const val PREF_POWER_MODE = "power_mode"
        private const val PREF_POWER_ALLOWED_UNPLUG_MINUTES = "power_allowed_unplug_minutes"
        private const val PREF_POWER_WARNING_GRACE_MINUTES = "power_warning_grace_minutes"
        private const val PREF_POWER_CRITICAL_BATTERY_PERCENT = "power_critical_battery_percent"
        private const val PREF_POWER_ADMIN_BYPASS_UNTIL = "power_admin_bypass_until"
        private const val PREF_KEEP_SCREEN_ON_WHILE_CHARGING = "keep_screen_on_while_charging"
        private const val PREF_DISTANCE_TODAY_METERS = "distance_today_meters"
        private const val PREF_DISTANCE_TOTAL_METERS = "distance_total_meters"
        private const val PREF_GPS_LAST_ACCURACY_METERS = "gps_last_accuracy_meters"
        private const val PREF_GPS_LAST_SIGNAL = "gps_last_signal"
        private const val PREF_GPS_LAST_IGNORED_REASON = "gps_last_ignored_reason"
        private const val PREF_GPS_RESET_BASELINE_REQUESTED = "gps_reset_baseline_requested"
        private const val PREF_ADMIN_PIN = "admin_pin"
        private const val PREF_ADVANCED_SETTINGS_PIN = "advanced_settings_pin"
        private const val PREF_DISTANCE_WEEK_METERS = "distance_week_meters"
        private const val PREF_DISTANCE_MONTH_METERS = "distance_month_meters"
        private const val PREF_DISTANCE_YEAR_METERS = "distance_year_meters"
        // Internal legacy name; visible UI calls this therapist PIN.
        private const val DEFAULT_ADMIN_PIN = "0416"
        private const val DEFAULT_ADVANCED_SETTINGS_PIN = "1604"
        private const val DEFAULT_PROGRAMMER_PIN = "1964"

        private const val POWER_MODE_ALWAYS_ON = "ALWAYS_ON"
        private const val POWER_MODE_BATTERY_SAVER = "BATTERY_SAVER"
        private const val POWER_MODE_POWER_SLEEP = "POWER_SLEEP"

        private const val DEFAULT_POWER_MODE = POWER_MODE_ALWAYS_ON
        private const val DEFAULT_ALLOWED_UNPLUG_MINUTES = 15
        private const val DEFAULT_WARNING_GRACE_MINUTES = 5
        private const val DEFAULT_CRITICAL_BATTERY_PERCENT = 20
        private const val DEFAULT_KEEP_SCREEN_ON_WHILE_CHARGING = true
        private const val REQUEST_IMPORT_SPEECH_API_KEY = 3001
        private const val PREFS_AUDIO_DIAGNOSTICS = "audio_diagnostics"
        private const val KEY_AUDIO_EVENTS = "audio_events"
        private const val PREF_ACTIVE_SPEECH_LANGUAGE = "active_speech_language"
        private val SPEECH_VOICE_OPTIONS = arrayOf(
            "marin",
            "alloy",
            "ash",
            "ballad",
            "coral",
            "echo",
            "fable",
            "nova",
            "onyx",
            "sage",
            "shimmer",
            "verse",
            "cedar"
        )
        private val SPEECH_SPEED_OPTIONS = arrayOf(
            "Počasno (0.75)" to 0.75,
            "Normalno (0.88)" to 0.88,
            "Hitro (1.10)" to 1.10
        )
        private val MAIN_ICON_DELAY_OPTIONS = arrayOf(
            "0 ms" to 0L,
            "100 ms" to 100L,
            "200 ms" to 200L,
            "250 ms" to 250L,
            "300 ms" to 300L,
            "500 ms" to 500L,
            "700 ms" to 700L,
            "1000 ms" to 1000L
        )
        private val FIXED_TOP_ROW_DELAY_OPTIONS = MAIN_ICON_DELAY_OPTIONS.filter { it.second != 250L }.toTypedArray()
        private val SUB_ICON_DELAY_OPTIONS = arrayOf(
            "0 ms" to 0L,
            "100 ms" to 100L,
            "200 ms" to 200L,
            "300 ms" to 300L,
            "500 ms" to 500L,
            "700 ms" to 700L,
            "1000 ms" to 1000L,
            "1500 ms" to 1500L,
            "2000 ms" to 2000L
        )
        private val AUTO_SENTENCE_DELAY_OPTIONS = arrayOf(
            "OFF" to null,
            "1000 ms" to 1000L,
            "1500 ms" to 1500L,
            "2000 ms" to 2000L,
            "3000 ms" to 3000L,
            "4000 ms" to 4000L,
            "5000 ms" to 5000L
        )
        private val VOICE_ASSISTANT_QUESTION_DELAY_OPTIONS = arrayOf(
            "0 ms" to 0L,
            "500 ms" to 500L,
            "750 ms" to 750L,
            "1000 ms" to 1000L,
            "1500 ms" to 1500L,
            "2000 ms" to 2000L,
            "2500 ms" to 2500L,
            "3000 ms" to 3000L
        )
        private const val PREF_VOICE_ASSISTANT_QUESTION_DELAY_MS = "aac_voice_assistant_question_delay_ms"
        private const val DEFAULT_VOICE_ASSISTANT_QUESTION_DELAY_MS = 0L
        private val PARTIAL_SENTENCE_AUTO_RETURN_OPTIONS = arrayOf(
            "3s" to 3000L,
            "5s" to 5000L,
            "7s" to 7000L,
            "10s" to 10000L,
            "15s" to 15000L
        )
        private const val PREF_AAC_GRID_SIZE = "aac_grid_size"
        private const val DEFAULT_AAC_GRID_SIZE = 3
        private val AAC_GRID_SIZE_OPTIONS = arrayOf(3, 4, 5, 6)
        private const val PREF_AAC_PERSISTENT_TOP_ROW_ENABLED = "aac_persistent_top_row_enabled"
        private const val PREF_AAC_PERSISTENT_TOP_ROW_COUNT = "aac_persistent_top_row_count"
        private const val PREF_AAC_PERSISTENT_TOP_ROW_ITEM_IDS = "aac_persistent_top_row_item_ids"
        private const val PREFS_AAC_GRID_SETTINGS = "aac_grid_settings"
        private const val KEY_AAC_PAIN_EXTENDED_VERSION_ENABLED = "aac_pain_extended_version_enabled"
        private const val DEFAULT_AAC_PERSISTENT_TOP_ROW_COUNT = 5
        private val AAC_PERSISTENT_TOP_ROW_COUNT_OPTIONS = arrayOf(3, 4, 5)
        private val DEFAULT_AAC_PERSISTENT_TOP_ROW_ITEM_IDS = AacFixedTopRow.ids
        private val CORE_AAC_AUDIT_ITEMS = listOf(
            CoreAacAuditItem("da", "DA", "#4CAF50", "✅", "Da.", "core_yes.png", setOf("yes", "quick_yes", "da"), setOf("DA"), setOf("yes")),
            CoreAacAuditItem("ne", "NE", "#F44336", "❌", "Ne.", "core_no.png", setOf("no", "quick_no", "ne"), setOf("NE"), setOf("no")),
            CoreAacAuditItem("ne_razumem", "NE RAZUMEM", "#FF9800", "😕", "Ne razumem.", "core_dont_understand.png", setOf("dont_understand", "ne_razumem"), setOf("NE RAZUMEM")),
            CoreAacAuditItem("hvala", "HVALA", "#9C27B0", "🙏", "Hvala.", "core_thank_you.png", setOf("thank_you", "hvala"), setOf("HVALA")),
            CoreAacAuditItem("pomoc", "POMOČ", "#D32F2F", "🆘", "Prosim, pomagajte mi.", "core_help.png", setOf("help", "pomoc"), setOf("POMOČ", "POMAGAJ MI")),
            CoreAacAuditItem("zejna", "ŽEJNA SEM", "#2196F3", "💧", "Žejna sem.", "core_thirsty.png", setOf("thirsty", "zejna"), setOf("ŽEJNA SEM", "ŽEJNA")),
            CoreAacAuditItem("lacna", "LAČNA SEM", "#FF5722", "🍽️", "Lačna sem.", "core_hungry.png", setOf("hungry", "lacna"), setOf("LAČNA SEM", "LAČNA")),
            CoreAacAuditItem("boli", "BOLI ME", "#E91E63", "🤕", "Boli me.", "core_pain.png", setOf("pain", "boli"), setOf("BOLI ME")),
            CoreAacAuditItem("wc", "WC", "#3F51B5", "🚽", "Moram na stranišče.", "core_wc.png", setOf("wc"), setOf("WC")),
            CoreAacAuditItem("utrujena", "UTRUJENA SEM", "#9E9E9E", "😴", "Utrujena sem.", "core_tired.png", setOf("tired", "utrujena"), setOf("UTRUJENA SEM", "UTRUJENA")),
            CoreAacAuditItem("rada_bi", "RADA BI", "#FFC107", "❤️", "Rada bi.", "core_i_want.png", setOf("i_want", "rada_bi"), setOf("RADA BI")),
            CoreAacAuditItem("nocem", "NOČEM", "#B71C1C", "🚫", "Nočem.", "core_dont_want.png", setOf("dont_want", "nocem"), setOf("NOČEM")),
            CoreAacAuditItem("druzina", "DRUŽINA", "#8BC34A", "👨‍👩‍👧", "Rada bi družino.", "core_family.png", setOf("family_group", "druzina"), setOf("DRUŽINA")),
            CoreAacAuditItem("poklici", "POKLIČI", "#00BCD4", "📞", "Prosim, pokličite.", "core_call.png", setOf("call", "poklici"), setOf("POKLIČI")),
            CoreAacAuditItem("sporocilo", "SPOROČILO", "#673AB7", "💬", "Rada bi poslati sporočilo.", "core_message.png", setOf("message", "sporocilo"), setOf("SPOROČILO")),
            CoreAacAuditItem("pijaca", "PIJAČA", "#03A9F4", "🥤", "Rada bi pijačo.", "core_drink.png", setOf("drink", "pijaca"), setOf("PIJAČA")),
            CoreAacAuditItem("hrana", "HRANA", "#FF9800", "🍲", "Rada bi hrano.", "core_food.png", setOf("food", "hrana"), setOf("HRANA")),
            CoreAacAuditItem("pocutje", "POČUTJE", "#FFEB3B", "😐", "Rada bi povedati, kako se počutim.", "core_feeling.png", setOf("feeling", "pocutje"), setOf("POČUTJE")),
            CoreAacAuditItem("nega", "NEGA", "#B2DFDB", "🧴", "Potrebujem pomoč pri negi.", "core_care.png", setOf("care", "nega"), setOf("NEGA")),
            CoreAacAuditItem("zdravje", "ZDRAVJE", "#F44336", "🏥", "Potrebujem zdravstveno pomoč.", "core_health.png", setOf("health", "zdravje"), setOf("ZDRAVJE"))
        )
        private val PEOPLE_PHOTO_AUDIT_ITEMS = listOf(
            PersonPhotoAuditItem("person_dusan", "DUŠAN", "person_dusan.jpg"),
            PersonPhotoAuditItem("person_zana", "ŽANA", "person_zana.jpg"),
            PersonPhotoAuditItem("person_franc", "FRANC", "person_franc.jpg"),
            PersonPhotoAuditItem("person_inna", "INNA", "person_inna.jpg"),
            PersonPhotoAuditItem("person_julija", "JULIJA", "person_julija.jpg"),
            PersonPhotoAuditItem("person_oksana", "OKSANA", "person_oksana.jpg"),
            PersonPhotoAuditItem("person_sergej", "SERGEJ", "person_sergej.jpg")
        )
        private val ABOUT_ME_PACK_AUDIT_ITEMS = listOf(
            "about_me" to "O MENI",
            "stroke_info" to "IMAM MOŽGANSKO KAP",
            "speech_difficulty" to "TEŽKO GOVORIM",
            "i_understand" to "RAZUMEM VAS",
            "speak_slowly" to "GOVORITE POČASI",
            "give_me_time" to "DAJTE MI ČAS",
            "be_patient" to "POTRPITE Z MANO"
        )
        private val EMERGENCY_PACK_AUDIT_ITEMS = listOf(
            "emergency" to "NUJNO",
            "urgent_help" to "NUJNO",
            "feel_bad" to "SLABO MI JE",
            "cannot_breathe" to "NE MOREM DIHATI",
            "chest_pain" to "BOLI ME V PRSIH",
            "call_doctor" to "POKLIČI ZDRAVNIKA",
            "call_nurse" to "POKLIČI SESTRO"
        )
        private val TIME_PACK_AUDIT_ITEMS = listOf(
            "today" to "DANES",
            "tomorrow" to "JUTRI",
            "yesterday" to "VČERAJ",
            "now" to "ZDAJ",
            "later" to "KASNEJE",
            "morning" to "ZJUTRAJ",
            "afternoon" to "POPOLDNE",
            "evening" to "ZVEČER",
            "night" to "PONOČI"
        )
        private val PLACE_PACK_AUDIT_ITEMS = listOf(
            "place_group" to "KRAJ",
            "room" to "SOBA",
            "terrace" to "TERASA",
            "bathroom" to "KOPALNICA",
            "dining_room" to "JEDILNICA",
            "home" to "DOMOV",
            "outside" to "ZUNAJ",
            "inside" to "NOTRI",
            "therapy" to "TERAPIJA"
        )
        private val ACTIVITY_PACK_AUDIT_ITEMS = listOf(
            "activity_group" to "KAJ BI DELALA?",
            "rest" to "POČITEK",
            "music" to "GLASBA",
            "tv" to "TELEVIZIJA",
            "walk" to "SPREHOD",
            "visit" to "OBISK",
            "therapy" to "TERAPIJA"
        )
        private val ANIMALS_PACK_AUDIT_ITEMS = listOf(
            "animals" to "ŽIVALI",
            "dog" to "PES",
            "cat" to "MAČKA",
            "bird" to "PTIČ",
            "fish" to "RIBA",
            "horse" to "KONJ",
            "rabbit" to "ZAJEC"
        )
        private val CARE_PACK_AUDIT_ITEMS = listOf(
            "care" to "NEGA",
            "washing_help" to "UMIVANJE",
            "dressing_help" to "PREOBLAČENJE",
            "clothing" to "OBLAČILA",
            "bed" to "POSTELJA",
            "wheelchair" to "VOZIČEK",
            "blanket" to "ODEJA",
            "pillow" to "BLAZINA",
            "change_position" to "SPREMEMBA POLOŽAJA",
            "turn_left" to "OBRNI LEVO",
            "turn_right" to "OBRNI DESNO",
            "sit_up" to "DVIGNI ME",
            "lie_down" to "POLOŽI ME"
        )
        private val CLOTHING_PACK_AUDIT_ITEMS = listOf(
            "clothing" to "OBLAČILA",
            "shirt" to "MAJICA",
            "pants" to "HLAČE",
            "socks" to "NOGAVICE",
            "shoes" to "ČEVLJI",
            "jacket" to "JAKNA",
            "pajamas" to "PIŽAMA",
            "underwear" to "SPODNJE PERILO",
            "hat" to "KAPA",
            "scarf" to "ŠAL",
            "gloves" to "ROKAVICE"
        )
        private val OUTDOOR_SMOKING_PACK_AUDIT_ITEMS = listOf(
            "cigarette" to "CIGARETA",
            "smoking" to "KADITI",
            "lighter" to "VŽIGALNIK",
            "ashtray" to "PEPELNIK",
            "balcony" to "BALKON",
            "courtyard" to "DVORIŠČE",
            "go_outside_with_wheelchair" to "VEN Z VOZIČKOM",
            "go_inside" to "NAZAJ NOTRI"
        )
        private const val AAC_FIRST_PAGE_FIXED_ROW_SNAPSHOT = "DA | NE RAZUMEM | NE | HVALA | POMOČ"
        private val AAC_FIRST_PAGE_VISIBLE_SNAPSHOT = listOf(
            6 to ("LJUDJE" to "people"),
            7 to ("POTREBUJEM" to "need"),
            8 to ("TEŽAVA" to "problem"),
            9 to ("ŽEJNA SEM" to "thirsty"),
            10 to ("LAČNA SEM" to "hungry"),
            11 to ("BOLI ME" to "pain"),
            12 to ("WC" to "wc"),
            13 to ("UTRUJENA" to "tired"),
            14 to ("POČITEK" to "rest"),
            15 to ("PROSIM" to "please"),
            16 to ("KAJ?" to "what_root"),
            17 to ("KJE?" to "where_root"),
            18 to ("KDAJ?" to "when_root"),
            19 to ("RADA BI" to "i_want"),
            20 to ("DRUGO" to "other"),
            21 to ("KRAJ" to "place_group"),
            22 to ("POČUTJE" to "feeling"),
            23 to ("NEGA" to "care"),
            24 to ("ZDRAVJE" to "health"),
            25 to ("PONOVI" to "repeat")
        )
        private val AAC_FIRST_PAGE_TEST_PATHS = listOf(
            "CIGARETA: RADA BI -> CIGARETA",
            "BALKON: KRAJ -> BALKON",
            "DVORIŠČE: KRAJ -> DVORIŠČE",
            "WC",
            "BOLI ME -> NOGA -> LEVA",
            "BOLI ME -> NOGA -> LEVA -> MOČNO -> OD VČERAJ",
            "LJUDJE -> ŽANA"
        )

        // Faza 1: najvec manjkajocih ikon, prikazanih v diagnostiki; ostalo se sesteje.
        private const val MAX_MISSING_ICONS_SHOWN = 15
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var btnPowerOff: Button
    private lateinit var btnPowerWarning: Button
    private lateinit var btnPowerSleep: Button
    private lateinit var btnKeepScreenOnWhileCharging: Button
    private lateinit var txtAllowedUnplugValue: TextView
    private lateinit var txtWarningGraceValue: TextView
    private lateinit var txtCriticalBatteryValue: TextView
    private lateinit var txtPowerStatusValue: TextView
    private lateinit var txtTodayDistanceValue: TextView
    private lateinit var txtTotalDistanceValue: TextView
    private lateinit var txtGpsSignalValue: TextView
    private lateinit var txtGpsAccuracyValue: TextView
    private lateinit var txtGpsIgnoredReasonValue: TextView
    private lateinit var btnResetGpsStatistics: Button
    private lateinit var txtSpeechApiStatus: TextView
    private lateinit var editSpeechApiKey: EditText
    private lateinit var editSpeechApiBaseUrl: EditText
    private lateinit var editSpeechApiModel: EditText
    private lateinit var editSpeechApiVoice: EditText
    private lateinit var editSpeechApiSpeed: EditText
    private lateinit var switchSingleIconSpeech: SwitchCompat
    private lateinit var editFixedTopRowDelay: EditText
    private lateinit var editSingleIconDelay: EditText
    private lateinit var editSubIconDelay: EditText
    private lateinit var switchFastCompositionSkipLastIcon: SwitchCompat
    private lateinit var switchAutoSentenceSpeech: SwitchCompat
    private lateinit var editAutoSentenceDelay: EditText
    private lateinit var editVoiceAssistantQuestionDelay: EditText
    private lateinit var switchReturnToRootAfterSentence: SwitchCompat
    private lateinit var switchClearSentenceAfterSentence: SwitchCompat
    private lateinit var switchPartialSentenceAutoReturn: SwitchCompat
    private lateinit var editPartialSentenceAutoReturnDelay: EditText
    private lateinit var txtAacGridSizeStatus: TextView
    private lateinit var editAacGridSize: EditText
    private lateinit var switchPersistentTopRowEnabled: SwitchCompat
    private lateinit var switchPainExtendedVersionEnabled: SwitchCompat
    private lateinit var txtPersistentTopRowStatus: TextView
    private lateinit var editPersistentTopRowCount: EditText
    private lateinit var txtAacPatientAuditStatus: TextView
    private lateinit var switchGuidedFollowUpEnabled: SwitchCompat
    private lateinit var switchVendingNumberDisplayEnabled: SwitchCompat
    private lateinit var switchSpeakDigitsSeparatelyEnabled: SwitchCompat
    private lateinit var txtActiveAacProfileStatus: TextView
    private lateinit var editActiveAacProfile: EditText
    private lateinit var txtAacCommunicationContextStatus: TextView
    private lateinit var editAacCommunicationContext: EditText
    private lateinit var switchRealWorldHelpersEnabled: SwitchCompat
    private lateinit var editVendingCodes: EditText
    private lateinit var txtAacAssistStatus: TextView
    private lateinit var switchAacAssistShowSuggestions: SwitchCompat
    private lateinit var editAacAssistInfo: EditText
    private lateinit var txtKeywordListenerStatus: TextView
    private lateinit var editKeywordListenerInfo: EditText
    private lateinit var editKeywordMatcherInput: EditText
    private lateinit var txtKeywordMatcherResult: TextView
    private lateinit var txtAiObservationStatus: TextView
    private lateinit var editAiObservationInfo: EditText
    private lateinit var txtAudioDuckingStatus: TextView
    private lateinit var switchAudioDuckingEnabled: SwitchCompat
    private lateinit var editAudioDuckingPercent: EditText
    private lateinit var txtAacSpeechLoudnessStatus: TextView
    private lateinit var editAacSpeechLoudnessGain: EditText
    private lateinit var txtStatusOrientationStatus: TextView
    private lateinit var switchStatusOrientationEnabled: SwitchCompat
    private lateinit var switchStatusOrientationGreeting: SwitchCompat
    private lateinit var switchStatusOrientationDate: SwitchCompat
    private lateinit var switchStatusOrientationTime: SwitchCompat
    private lateinit var switchStatusOrientationWeather: SwitchCompat
    private lateinit var editStatusWeatherSourceName: EditText
    private lateinit var editStatusWeatherSourceUrl: EditText
    private lateinit var editStatusOrientationInfo: EditText
    private lateinit var txtPatientProfileStatus: TextView
    private lateinit var editPatientFirstName: EditText
    private lateinit var editPatientLastName: EditText
    private lateinit var editPatientGender: EditText
    private lateinit var editPatientAge: EditText
    private lateinit var editPatientBirthDate: EditText
    private lateinit var patientBirthDate: com.rehab2.settings.CalendarDateField
    private val ageRefreshHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private val ageRefresh=object:Runnable {
        override fun run(){refreshCalculatedAge();ageRefreshHandler.postDelayed(this,60000L)}
    }
    private lateinit var editPatientHomeTown: EditText
    private lateinit var editPatientCountry: EditText
    private lateinit var editPatientMainLanguage: EditText
    private lateinit var editPatientCaregiverContact: EditText
    private lateinit var editPatientTherapistContact: EditText
    private lateinit var editPatientShortDescription: EditText
    private var speechApiTestPlayer: MediaPlayer? = null
    private var audioDuckingTestPlayer: AacAudioPlayer? = null
    private var speechLoudnessTestPlayer: AacAudioPlayer? = null
    private var fixedTopRowDelayTestPlayer: AacAudioPlayer? = null
    private val fixedTopRowDelayTestHandler = Handler(Looper.getMainLooper())
    private var fixedTopRowDelayTestRunnable: Runnable? = null
    private var settingsDisplayMode = SettingsDisplayMode.THERAPIST
    private var latestBatteryPercent: Int? = null
    private var latestPluggedIn = false
    private var isBatteryReceiverRegistered = false
    private var activeSettingsSection: SettingsSection? = null
    private val gpsDiagnosticsRefreshHandler = Handler(Looper.getMainLooper())
    private val powerFeedbackHandler = Handler(Looper.getMainLooper())
    private val gpsDiagnosticsRefreshRunnable = object : Runnable {
        override fun run() {
            refreshGpsDiagnosticsSection()
            refreshStatisticsSection()
            gpsDiagnosticsRefreshHandler.postDelayed(this, 1500L)
        }
    }
    private var pendingPowerStatusRefresh: Runnable? = null
    private val batteryStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateBatterySnapshot(intent)
            refreshPowerSection()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        findViewById<Button>(R.id.btnSettingsCatalog).apply {
            text = com.rehab2.settings.L10n.text("ui.center", com.rehab2.settings.L10n.ui(this@SettingsActivity))
            setOnClickListener { showAdminPinDialog { SettingsCenterActivity.openAfterPin(this@SettingsActivity, com.rehab2.aac.AacPatientImages.store(this@SettingsActivity).currentPatientId()) } }
        }
        findViewById<Button>(R.id.btnLiveTestSettings).setOnClickListener {
            showAdminPinDialog { startActivity(Intent(this, LiveTestActivity::class.java)) }
        }
        prefs = getSharedPreferences(PREFS_FILE, MODE_PRIVATE)

        btnPowerOff = findViewById(R.id.btnPowerModeOff)
        btnPowerWarning = findViewById(R.id.btnPowerModeWarning)
        btnPowerSleep = findViewById(R.id.btnPowerModeSleep)
        btnKeepScreenOnWhileCharging = findViewById(R.id.btnKeepScreenOnWhileCharging)
        txtAllowedUnplugValue = findViewById(R.id.txtAllowedUnplugValue)
        txtWarningGraceValue = findViewById(R.id.txtWarningGraceValue)
        txtCriticalBatteryValue = findViewById(R.id.txtCriticalBatteryValue)
        txtPowerStatusValue = findViewById(R.id.txtPowerStatusValue)
        txtTodayDistanceValue = findViewById(R.id.txtTodayDistanceValue)
        txtTotalDistanceValue = findViewById(R.id.txtTotalDistanceValue)
        txtGpsSignalValue = findViewById(R.id.txtGpsSignalValue)
        txtGpsAccuracyValue = findViewById(R.id.txtGpsAccuracyValue)
        txtGpsIgnoredReasonValue = findViewById(R.id.txtGpsIgnoredReasonValue)
        btnResetGpsStatistics = findViewById(R.id.btnResetGpsStatistics)
        txtSpeechApiStatus = findViewById(R.id.txtSpeechApiStatus)
        editSpeechApiKey = findViewById(R.id.editSpeechApiKey)
        editSpeechApiBaseUrl = findViewById(R.id.editSpeechApiBaseUrl)
        editSpeechApiModel = findViewById(R.id.editSpeechApiModel)
        editSpeechApiVoice = findViewById(R.id.editSpeechApiVoice)
        editSpeechApiSpeed = findViewById(R.id.editSpeechApiSpeed)
        switchSingleIconSpeech = findViewById(R.id.switchSingleIconSpeech)
        editFixedTopRowDelay = findViewById(R.id.editFixedTopRowDelay)
        editSingleIconDelay = findViewById(R.id.editSingleIconDelay)
        editSubIconDelay = findViewById(R.id.editSubIconDelay)
        switchFastCompositionSkipLastIcon = findViewById(R.id.switchFastCompositionSkipLastIcon)
        switchAutoSentenceSpeech = findViewById(R.id.switchAutoSentenceSpeech)
        editAutoSentenceDelay = findViewById(R.id.editAutoSentenceDelay)
        editVoiceAssistantQuestionDelay = findViewById(R.id.editVoiceAssistantQuestionDelay)
        switchReturnToRootAfterSentence = findViewById(R.id.switchReturnToRootAfterSentence)
        switchClearSentenceAfterSentence = findViewById(R.id.switchClearSentenceAfterSentence)
        switchPartialSentenceAutoReturn = findViewById(R.id.switchPartialSentenceAutoReturn)
        editPartialSentenceAutoReturnDelay = findViewById(R.id.editPartialSentenceAutoReturnDelay)
        txtAacGridSizeStatus = findViewById(R.id.txtAacGridSizeStatus)
        editAacGridSize = findViewById(R.id.editAacGridSize)
        switchPersistentTopRowEnabled = findViewById(R.id.switchPersistentTopRowEnabled)
        switchPainExtendedVersionEnabled = findViewById(R.id.switchPainExtendedVersionEnabled)
        txtPersistentTopRowStatus = findViewById(R.id.txtPersistentTopRowStatus)
        editPersistentTopRowCount = findViewById(R.id.editPersistentTopRowCount)
        txtAacPatientAuditStatus = findViewById(R.id.txtAacPatientAuditStatus)
        switchGuidedFollowUpEnabled = findViewById(R.id.switchGuidedFollowUpEnabled)
        switchVendingNumberDisplayEnabled = findViewById(R.id.switchVendingNumberDisplayEnabled)
        switchSpeakDigitsSeparatelyEnabled = findViewById(R.id.switchSpeakDigitsSeparatelyEnabled)
        txtActiveAacProfileStatus = findViewById(R.id.txtActiveAacProfileStatus)
        editActiveAacProfile = findViewById(R.id.editActiveAacProfile)
        txtAacCommunicationContextStatus = findViewById(R.id.txtAacCommunicationContextStatus)
        editAacCommunicationContext = findViewById(R.id.editAacCommunicationContext)
        switchRealWorldHelpersEnabled = findViewById(R.id.switchRealWorldHelpersEnabled)
        editVendingCodes = findViewById(R.id.editVendingCodes)
        txtAacAssistStatus = findViewById(R.id.txtAacAssistStatus)
        switchAacAssistShowSuggestions = findViewById(R.id.switchAacAssistShowSuggestions)
        editAacAssistInfo = findViewById(R.id.editAacAssistInfo)
        bindAacEmailRecipientFields(savedInstanceState == null)
        findViewById<Button>(R.id.btnAacYesDisplay).setOnClickListener {
            showFixedAnswerDisplayPicker("yes", R.string.aac_yes_display)
        }
        findViewById<Button>(R.id.btnAacNoDisplay).setOnClickListener {
            showFixedAnswerDisplayPicker("no", R.string.aac_no_display)
        }
        txtKeywordListenerStatus = findViewById(R.id.txtKeywordListenerStatus)
        editKeywordListenerInfo = findViewById(R.id.editKeywordListenerInfo)
        editKeywordMatcherInput = findViewById(R.id.editKeywordMatcherInput)
        txtKeywordMatcherResult = findViewById(R.id.txtKeywordMatcherResult)
        txtAiObservationStatus = findViewById(R.id.txtAiObservationStatus)
        AacObservation.initialize(applicationContext)
        txtAiObservationStatus.setOnClickListener {
            showAdminPinDialog { AdminSuggestionsActivity.openAfterPin(this) }
        }
        editAiObservationInfo = findViewById(R.id.editAiObservationInfo)
        txtAudioDuckingStatus = findViewById(R.id.txtAudioDuckingStatus)
        switchAudioDuckingEnabled = findViewById(R.id.switchAudioDuckingEnabled)
        editAudioDuckingPercent = findViewById(R.id.editAudioDuckingPercent)
        txtAacSpeechLoudnessStatus = findViewById(R.id.txtAacSpeechLoudnessStatus)
        editAacSpeechLoudnessGain = findViewById(R.id.editAacSpeechLoudnessGain)
        txtStatusOrientationStatus = findViewById(R.id.txtStatusOrientationStatus)
        switchStatusOrientationEnabled = findViewById(R.id.switchStatusOrientationEnabled)
        switchStatusOrientationGreeting = findViewById(R.id.switchStatusOrientationGreeting)
        switchStatusOrientationDate = findViewById(R.id.switchStatusOrientationDate)
        switchStatusOrientationTime = findViewById(R.id.switchStatusOrientationTime)
        switchStatusOrientationWeather = findViewById(R.id.switchStatusOrientationWeather)
        editStatusWeatherSourceName = findViewById(R.id.editStatusWeatherSourceName)
        editStatusWeatherSourceUrl = findViewById(R.id.editStatusWeatherSourceUrl)
        editStatusOrientationInfo = findViewById(R.id.editStatusOrientationInfo)
        txtPatientProfileStatus = findViewById(R.id.txtPatientProfileStatus)
        editPatientFirstName = findViewById(R.id.editPatientFirstName)
        editPatientLastName = findViewById(R.id.editPatientLastName)
        editPatientGender = findViewById(R.id.editPatientGender)
        editPatientAge = findViewById(R.id.editPatientAge)
        editPatientBirthDate = findViewById(R.id.editPatientBirthDate)
        patientBirthDate = com.rehab2.settings.CalendarDateField(this,editPatientBirthDate) { com.rehab2.settings.L10n.ui(this) }
        patientBirthDate.pastOnly=true
        patientBirthDate.changed={refreshCalculatedAge()}
        editPatientAge.inputType=android.text.InputType.TYPE_NULL
        editPatientAge.isFocusable=false
        editPatientAge.hint=t("patient.ageCalculated")
        editPatientAge.setOnClickListener {
            AlertDialog.Builder(this).setTitle(t("patient.ageCalculated")).setMessage(t("patient.ageHelp"))
                .setPositiveButton(t("ui.back"),null).show()
        }
        editPatientHomeTown = findViewById(R.id.editPatientHomeTown)
        editPatientCountry = findViewById(R.id.editPatientCountry)
        editPatientMainLanguage = findViewById(R.id.editPatientMainLanguage)
        editPatientCaregiverContact = findViewById(R.id.editPatientCaregiverContact)
        editPatientTherapistContact = findViewById(R.id.editPatientTherapistContact)
        editPatientShortDescription = findViewById(R.id.editPatientShortDescription)
        findViewById<Button>(R.id.btnBackSettings).setOnClickListener {
            if (activeSettingsSection == null) {
                finish()
            } else {
                showSettingsHub()
            }
        }
        findViewById<Button>(R.id.btnExitSettingsToMain).setOnClickListener {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
            finish()
        }

        findViewById<Button>(R.id.btnSettingsModeTherapist).setOnClickListener {
            setSettingsDisplayMode(SettingsDisplayMode.THERAPIST)
        }

        findViewById<Button>(R.id.btnSettingsModeAdvanced).setOnClickListener {
            confirmAdvancedSettingsMode()
        }

        findViewById<Button>(R.id.btnSettingsHubPatient).setOnClickListener {
            showSettingsSection(SettingsSection.PATIENT)
        }

        findViewById<Button>(R.id.btnSettingsHubCommunicator).setOnClickListener {
            showSettingsSection(SettingsSection.COMMUNICATOR)
        }

        findViewById<Button>(R.id.btnSettingsHubIcons).setOnClickListener {
            startActivity(Intent(this, AacEditorActivity::class.java))
        }

        findViewById<Button>(R.id.btnSettingsHubSpeech).setOnClickListener {
            showSettingsSection(SettingsSection.SPEECH)
        }

        findViewById<Button>(R.id.btnSettingsHubVideoMessages).setOnClickListener {
            if (settingsDisplayMode == SettingsDisplayMode.ADVANCED) {
                showAdminPinDialog { CallSettingsActivity.openAfterPin(this) }
            } else {
                confirmAdvancedSettingsMode { showAdminPinDialog { CallSettingsActivity.openAfterPin(this) } }
            }
        }

        findViewById<Button>(R.id.btnSettingsHubOrientation).setOnClickListener {
            showSettingsSection(SettingsSection.ORIENTATION)
        }

        findViewById<Button>(R.id.btnSettingsHubBackup).setOnClickListener {
            startActivity(Intent(this, BackupSettingsActivity::class.java))
        }

        findViewById<Button>(R.id.btnSettingsHubAdvanced).setOnClickListener {
            showSettingsSection(SettingsSection.ADVANCED)
        }

        findViewById<Button>(R.id.btnRefreshAacPatientAudit).setOnClickListener {
            refreshAacPatientAuditPanel()
        }

        findViewById<Button>(R.id.btnOpenAacEditorFromAudit).setOnClickListener {
            startActivity(Intent(this, AacEditorActivity::class.java))
        }

        findViewById<Button>(R.id.btnAddMissingCoreAacIcons).setOnClickListener {
            confirmRepairMissingCoreAacIcons()
        }

        findViewById<Button>(R.id.btnShowCoreIconFilenames).setOnClickListener {
            showCoreIconFilenamesDialog()
        }

        findViewById<Button>(R.id.btnChangeAdvancedSettingsPin).setOnClickListener {
            showChangeAdvancedSettingsPinDialog()
        }

        findViewById<Button>(R.id.btnChangeAdminPin).setOnClickListener {
            showChangeAdminPinDialog()
        }

        findViewById<Button>(R.id.btnRadioSettings).setOnClickListener {
            startActivity(Intent(this, RadioSettingsActivity::class.java))
        }

        findViewById<Button>(R.id.btnBackupSettings).setOnClickListener {
            startActivity(Intent(this, BackupSettingsActivity::class.java))
        }

        findViewById<Button>(R.id.btnAacPackSettings).setOnClickListener {
            startActivity(Intent(this, AacPackSettingsActivity::class.java))
        }

        findViewById<Button>(R.id.btnAacEditor).setOnClickListener {
            startActivity(Intent(this, AacEditorActivity::class.java))
        }

        findViewById<Button>(R.id.btnAacSettings).setOnClickListener {
            startActivity(Intent(this, AacPackSettingsActivity::class.java))
        }

        findViewById<Button>(R.id.btnSettingsModuleVideoCalls).setOnClickListener {
            showAdminPinDialog { CallSettingsActivity.openAfterPin(this) }
        }

        findViewById<Button>(R.id.btnSettingsModuleMessages).setOnClickListener {
            showModulePlaceholder(t("screen.settings.messages"))
        }

        findViewById<Button>(R.id.btnSettingsModuleGallery).setOnClickListener {
            showAdminPinDialog { com.rehab2.camera.PatientGallery.show(this) }
        }

        findViewById<Button>(R.id.btnTherapyRecords).setOnClickListener {
            showAdminPinDialog { TherapyActivity.openAfterPin(this) }
        }
        findViewById<Button>(R.id.btnSettingsModuleMirror).setOnClickListener {
            showAdminPinDialog { AlertDialog.Builder(this).setTitle(t("screen.settings.modules"))
                .setItems(arrayOf(t("screen.settings.mirror"), t("screen.settings.moduleButtons"))) { _,which->
                    if(which==0)com.rehab2.camera.MirrorSettings.show(this) else com.rehab2.camera.PatientModules.show(this)
                }.setNegativeButton(t("screen.settings.backShort"),null).show() }
        }

        findViewById<Button>(R.id.btnSettingsModuleSystem).setOnClickListener {
            scrollToSettingsSection(R.id.sectionSystemSettings)
        }

        findViewById<Button>(R.id.btnCreateSampleAacPack).setOnClickListener {
            createSampleAacPack()
        }

        findViewById<Button>(R.id.btnCheckAacFiles).setOnClickListener {
            showAacContentDiagnostics()
        }

        findViewById<Button>(R.id.btnStatusSettings).setOnClickListener {
            scrollToSettingsSection(R.id.sectionSpeechApiSettings)
        }

        findViewById<Button>(R.id.btnSaveSpeechApiSettings).setOnClickListener {
            saveSpeechApiSettings(showSavedToast = true)
        }

        findViewById<Button>(R.id.btnTestSpeechApi).setOnClickListener {
            testSpeechApi()
        }

        findViewById<Button>(R.id.btnImportSpeechApiKey).setOnClickListener {
            openSpeechApiKeyImport()
        }
        editSpeechApiVoice.setOnClickListener {
            showSpeechVoicePicker()
        }
        editSpeechApiSpeed.setOnClickListener {
            showSpeechSpeedPicker()
        }
        editFixedTopRowDelay.setOnClickListener {
            showFixedTopRowDelayPicker()
        }
        findViewById<Button>(R.id.btnTestFixedTopRowDelay).setOnClickListener {
            testFixedTopRowDelay()
        }
        editSingleIconDelay.setOnClickListener {
            showMainIconDelayPicker()
        }
        editSubIconDelay.setOnClickListener {
            showSubIconDelayPicker()
        }
        editPatientGender.setOnClickListener {
            showPatientGenderPicker()
        }
        editAutoSentenceDelay.setOnClickListener {
            showAutoSentenceDelayPicker()
        }
        editVoiceAssistantQuestionDelay.setOnClickListener {
            showVoiceAssistantQuestionDelayPicker()
        }
        editPartialSentenceAutoReturnDelay.setOnClickListener {
            showPartialSentenceAutoReturnDelayPicker()
        }
        editAacGridSize.setOnClickListener {
            showAacGridSizePicker()
        }
        editPersistentTopRowCount.setOnClickListener {
            showPersistentTopRowCountPicker()
        }
        editActiveAacProfile.setOnClickListener {
            showAacProfilePicker()
        }
        editAacCommunicationContext.setOnClickListener {
            showAacProfilePicker()
        }
        editVendingCodes.setOnClickListener {
            showVendingCodePicker()
        }
        editAudioDuckingPercent.setOnClickListener {
            showAudioDuckingPercentPicker()
        }
        editAacSpeechLoudnessGain.isEnabled = false
        findViewById<Button>(R.id.btnTestAacSpeechLoudness).setOnClickListener {
            testAacSpeechLoudness()
        }
        findViewById<Button>(R.id.btnTestAudioDucking).setOnClickListener {
            testAudioDucking()
        }
        findViewById<Button>(R.id.btnAudioDiagnostics).setOnClickListener {
            showAudioDiagnosticsDialog()
        }
        editStatusWeatherSourceName.setOnClickListener {
            showStatusWeatherSourcePicker()
        }
        findViewById<Button>(R.id.btnSaveStatusWeatherSource).setOnClickListener {
            saveStatusWeatherSource()
        }
        findViewById<Button>(R.id.btnSavePatientProfile).setOnClickListener {
            savePatientProfileSettings()
        }
        findViewById<Button>(R.id.btnPatientSetupWizard).setOnClickListener {
            startActivity(Intent(this, PatientSetupWizardActivity::class.java))
        }
        findViewById<Button>(R.id.btnPatientPersonalization).setOnClickListener {
            startActivity(Intent(this, PatientPersonalizationActivity::class.java))
        }
        findViewById<Button>(R.id.btnKeywordMatcherTest).setOnClickListener {
            runKeywordMatcherTest()
        }
        bindSpeechTimingSwitchListeners()
        bindPersistentTopRowSwitchListener()

        btnPowerOff.setOnClickListener {
            setPowerMode(POWER_MODE_ALWAYS_ON)
        }

        btnPowerWarning.setOnClickListener {
            setPowerMode(POWER_MODE_BATTERY_SAVER)
        }

        btnPowerSleep.setOnClickListener {
            setPowerMode(POWER_MODE_POWER_SLEEP)
        }

        btnKeepScreenOnWhileCharging.setOnClickListener {
            val enabled = prefs.getBoolean(PREF_KEEP_SCREEN_ON_WHILE_CHARGING, DEFAULT_KEEP_SCREEN_ON_WHILE_CHARGING)
            prefs.edit().putBoolean(PREF_KEEP_SCREEN_ON_WHILE_CHARGING, !enabled).apply()
            refreshPowerSection()
            applyKeepScreenOnWhileCharging()
        }

        findViewById<TextView>(R.id.btnAllowedUnplugMinus).setOnClickListener {
            adjustIntPreference(PREF_POWER_ALLOWED_UNPLUG_MINUTES, -1, 1, 180, DEFAULT_ALLOWED_UNPLUG_MINUTES)
        }

        findViewById<TextView>(R.id.btnAllowedUnplugPlus).setOnClickListener {
            adjustIntPreference(PREF_POWER_ALLOWED_UNPLUG_MINUTES, 1, 1, 180, DEFAULT_ALLOWED_UNPLUG_MINUTES)
        }

        findViewById<TextView>(R.id.btnWarningGraceMinus).setOnClickListener {
            adjustIntPreference(PREF_POWER_WARNING_GRACE_MINUTES, -1, 1, 60, DEFAULT_WARNING_GRACE_MINUTES)
        }

        findViewById<TextView>(R.id.btnWarningGracePlus).setOnClickListener {
            adjustIntPreference(PREF_POWER_WARNING_GRACE_MINUTES, 1, 1, 60, DEFAULT_WARNING_GRACE_MINUTES)
        }

        findViewById<TextView>(R.id.btnCriticalBatteryMinus).setOnClickListener {
            adjustIntPreference(PREF_POWER_CRITICAL_BATTERY_PERCENT, -1, 5, 50, DEFAULT_CRITICAL_BATTERY_PERCENT)
        }

        findViewById<TextView>(R.id.btnCriticalBatteryPlus).setOnClickListener {
            adjustIntPreference(PREF_POWER_CRITICAL_BATTERY_PERCENT, 1, 5, 50, DEFAULT_CRITICAL_BATTERY_PERCENT)
        }

        btnResetGpsStatistics.setOnClickListener {
            showAdminPinDialog {
                prefs.edit()
                    .putLong(PREF_DISTANCE_TODAY_METERS, 0L)
                    .putLong(PREF_DISTANCE_TOTAL_METERS, 0L)
                    .putBoolean(PREF_GPS_RESET_BASELINE_REQUESTED, true)
                    .apply()
                refreshStatisticsSection()
                refreshGpsDiagnosticsSection()
                Toast.makeText(this, R.string.gps_statistics_reset_done, Toast.LENGTH_SHORT).show()
            }
        }

        refreshBatterySnapshot()
        refreshPowerSection()
        refreshStatisticsSection()
        refreshGpsDiagnosticsSection()
        refreshSpeechApiSection()
        refreshSpeechTimingSection()
        refreshAacPatientAuditPanel()
        refreshAacGridSizeSection()
        refreshPersistentTopRowSection()
        refreshPainScopeSection()
        refreshGuidedFollowUpSection()
        refreshAacCommunicationContextSection()
        refreshVendingCodesSection()
        refreshAacAssistSection()
        refreshKeywordListenerSection()
        refreshAiObservationSection()
        refreshAudioDuckingSection()
        refreshAacSpeechLoudnessSection()
        refreshStatusOrientationSection()
        refreshPatientProfileSection()
        bindAacAssistSwitchListeners()
        bindAudioDuckingSwitchListener()
        bindStatusOrientationSwitchListeners()
        applyKeepScreenOnWhileCharging()
        styleSettingsCards()
        showSettingsHub()
    }

    override fun onBackPressed() {
        if (activeSettingsSection != null) {
            showSettingsHub()
            return
        }
        super.onBackPressed()
    }

    private fun showSettingsHub() {
        activeSettingsSection = null
        findViewById<View>(R.id.btnBackSettings).visibility = View.GONE
        val hubIds = mutableSetOf(
            R.id.btnSettingsCatalog,
            R.id.txtSettingsTitle,
            R.id.btnExitSettingsToMain,
            R.id.btnSettingsModeTherapist,
            R.id.btnSettingsModeAdvanced,
            R.id.sectionHub,
            R.id.btnSettingsHubPatient,
            R.id.btnSettingsHubCommunicator,
            R.id.btnSettingsHubIcons,
            R.id.btnSettingsHubSpeech,
            R.id.btnSettingsHubVideoMessages,
            R.id.btnSettingsHubOrientation,
            R.id.btnSettingsHubBackup
        )
        if (settingsDisplayMode == SettingsDisplayMode.ADVANCED) {
            hubIds += R.id.btnSettingsHubAdvanced
            hubIds += R.id.btnLiveTestSettings
            hubIds += R.id.btnSettingsModuleVideoCalls
        }
        settingsContentView()?.let { content ->
            for (index in 0 until content.childCount) {
                val child = content.getChildAt(index)
                child.visibility = if (child.id in hubIds) View.VISIBLE else View.GONE
            }
        }
        findViewById<TextView>(R.id.txtSettingsSectionHelper).text = ""
        updateSettingsModeButtons()
        SettingsGuide.install(this, SettingsGuideTopics.hub)
        scrollSettingsToTop()
    }

    private fun showSettingsSection(section: SettingsSection) {
        if (section == SettingsSection.ADVANCED && settingsDisplayMode != SettingsDisplayMode.ADVANCED) {
            showSettingsHub()
            return
        }
        activeSettingsSection = section
        val content = settingsContentView() ?: return
        for (index in 0 until content.childCount) {
            content.getChildAt(index).visibility = View.GONE
        }

        setSettingsChildVisible(R.id.txtSettingsTitle)
        setSettingsChildVisible(R.id.btnBackSettings)
        setSettingsChildVisible(R.id.btnExitSettingsToMain)
        setSettingsChildVisible(R.id.txtSettingsSectionHelper)
        setSettingsChildVisible(R.id.btnSettingsModeTherapist)
        setSettingsChildVisible(R.id.btnSettingsModeAdvanced)
        findViewById<Button>(R.id.btnBackSettings).text = t("ui.back")
        findViewById<TextView>(R.id.txtSettingsSectionHelper).text = when (section) {
            SettingsSection.PATIENT -> t("screen.settings.patientHelp")
            SettingsSection.COMMUNICATOR -> t("screen.settings.communicatorHelp")
            SettingsSection.SPEECH -> t("screen.settings.speechHelp")
            SettingsSection.ORIENTATION -> t("screen.settings.orientationHelp")
            SettingsSection.ADVANCED -> t("screen.settings.advancedHelp")
        }

        when (section) {
            SettingsSection.PATIENT -> {
                setSettingsChildVisible(R.id.btnTherapyRecords)
                setSettingsRangeVisible(content, R.id.txtPatientProfileTitle, R.id.btnSavePatientProfile)
            }
            SettingsSection.COMMUNICATOR -> {
                setSettingsChildVisible(R.id.btnSettingsModuleMirror)
                setSettingsChildVisible(R.id.btnSettingsModuleGallery)
                setSettingsRangeVisible(content, R.id.subgroupCommunicatorAudit, R.id.switchSpeakDigitsSeparatelyEnabled)
                setSettingsRangeVisible(content, R.id.subgroupCommunicatorRealWorld, R.id.editVendingCodes)
                setSettingsRangeVisible(content, R.id.subgroupCommunicatorProfile, R.id.switchRealWorldHelpersEnabled)
            }
            SettingsSection.SPEECH -> {
                setSettingsRangeVisible(content, R.id.sectionSpeechApiSettings, R.id.editPartialSentenceAutoReturnDelay)
                setSettingsRangeVisible(content, R.id.subgroupSpeechVolume, R.id.btnAudioDiagnostics)
                setSettingsChildVisible(R.id.btnSaveSpeechApiSettings)
                setSettingsChildVisible(R.id.btnTestSpeechApi)
                setSettingsChildVisible(R.id.btnImportSpeechApiKey)
            }
            SettingsSection.ORIENTATION -> {
                setSettingsRangeVisible(content, R.id.txtStatusOrientationTitle, R.id.editStatusOrientationInfo)
            }
            SettingsSection.ADVANCED -> {
                setSettingsChildVisible(R.id.btnLiveTestSettings)
                setSettingsChildVisible(R.id.btnSettingsModuleVideoCalls)
                setSettingsRangeVisible(content, R.id.sectionAdvancedSettings, R.id.btnCheckAacFiles)
                setSettingsRangeVisible(content, R.id.subgroupAdvancedAi, R.id.editAiObservationInfo)
                setSettingsRangeVisible(content, R.id.sectionSystemSettings, R.id.btnResetGpsStatistics)
            }
        }
        applyTherapistModeVisibility()
        updateSettingsModeButtons()
        SettingsGuide.install(this, when (section) {
            SettingsSection.PATIENT -> SettingsGuideTopics.patient
            SettingsSection.COMMUNICATOR -> SettingsGuideTopics.communicator
            SettingsSection.SPEECH -> SettingsGuideTopics.speech
            SettingsSection.ORIENTATION -> SettingsGuideTopics.orientation
            SettingsSection.ADVANCED -> SettingsGuideTopics.advanced
        })
        scrollSettingsToTop()
    }

    private fun styleSettingsCards() {
        data class Card(val id: Int, val title: String, val detail: String, val icon: Int)
        val cards = listOf(
            Card(R.id.btnSettingsHubPatient,t("screen.settings.patient"),t("screen.settings.patientDetail"),android.R.drawable.ic_menu_myplaces),
            Card(R.id.btnSettingsHubCommunicator,t("screen.settings.communicator"),t("screen.settings.communicatorDetail"),android.R.drawable.ic_dialog_dialer),
            Card(R.id.btnSettingsHubIcons,t("screen.settings.icons"),t("screen.settings.iconsDetail"),android.R.drawable.ic_menu_gallery),
            Card(R.id.btnSettingsHubSpeech,t("screen.settings.speech"),t("screen.settings.speechDetail"),android.R.drawable.ic_btn_speak_now),
            Card(R.id.btnSettingsHubVideoMessages,t("screen.settings.calls"),t("screen.settings.callsDetail"),android.R.drawable.ic_menu_call),
            Card(R.id.btnSettingsHubOrientation,t("screen.settings.orientation"),t("screen.settings.orientationDetail"),android.R.drawable.ic_menu_today),
            Card(R.id.btnSettingsHubBackup,t("screen.settings.backup"),t("screen.settings.backupDetail"),android.R.drawable.ic_menu_save),
            Card(R.id.btnSettingsHubAdvanced,t("screen.settings.advanced"),t("screen.settings.advancedDetail"),android.R.drawable.ic_menu_preferences)
        )
        val categories = listOf("patient", "communicator", "icons", "speech", "calls", "orientation", "backup", "advanced")
        for ((index, card) in cards.withIndex()) findViewById<Button>(card.id).apply {
            com.rehab2.settings.SettingsAppearance.button(this, categories[index], primary = true)
            val label = card.title + "\n" + card.detail
            text = android.text.SpannableString(label).apply {
                setSpan(android.text.style.RelativeSizeSpan(0.75f),card.title.length+1,length,0)
            }
            gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
            minHeight = (100 * resources.displayMetrics.density).toInt()
            layoutParams = layoutParams.apply { height = ViewGroup.LayoutParams.WRAP_CONTENT }
            val density = resources.displayMetrics.density
            setPadding((20*density).toInt(),(16*density).toInt(),(20*density).toInt(),(16*density).toInt())
            val icon = getDrawable(card.icon)?.mutate()?.apply {
                setTint(android.graphics.Color.WHITE)
                val side = com.rehab2.settings.SettingsAppearance.dp(this@SettingsActivity, 28)
                setBounds(0, 0, side, side)
            }
            setCompoundDrawablesRelative(icon,null,null,null)
            compoundDrawablePadding = (16*resources.displayMetrics.density).toInt()
            contentDescription = card.title + ". " + card.detail
        }
        com.rehab2.settings.SettingsAppearance.button(findViewById(R.id.btnSettingsCatalog), "modules")
        for (id in listOf(R.id.btnBackSettings, R.id.btnExitSettingsToMain)) {
            findViewById<Button>(id).apply {
                com.rehab2.settings.SettingsAppearance.button(this, if (id == R.id.btnExitSettingsToMain) "exit" else null, primary = id == R.id.btnExitSettingsToMain)
                // Short navigation labels leave room for enlarged text on a phone.
                // The full destination remains available to accessibility services.
                text = t(if (id == R.id.btnBackSettings) "ui.back" else "ui.mainScreen")
                contentDescription = if (id == R.id.btnBackSettings) t("screen.settings.back") else getString(R.string.layout_activity_settings_btnexitsettingstomain_text)
                setCompoundDrawablesRelative(null, null, null, null)
                compoundDrawablePadding = 0
                setPadding(com.rehab2.settings.SettingsAppearance.dp(this@SettingsActivity, 10), com.rehab2.settings.SettingsAppearance.dp(this@SettingsActivity, 8), com.rehab2.settings.SettingsAppearance.dp(this@SettingsActivity, 10), com.rehab2.settings.SettingsAppearance.dp(this@SettingsActivity, 8))
                gravity = android.view.Gravity.CENTER
                setLineSpacing(0f, 1f)
                layoutParams = android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (id == R.id.btnBackSettings) marginEnd = com.rehab2.settings.SettingsAppearance.dp(this@SettingsActivity, 8)
                }
            }
        }
    }

    private fun setSettingsDisplayMode(mode: SettingsDisplayMode) {
        settingsDisplayMode = mode
        val section = activeSettingsSection
        if (section == null || (section == SettingsSection.ADVANCED && mode != SettingsDisplayMode.ADVANCED)) {
            showSettingsHub()
        } else {
            showSettingsSection(section)
        }
    }

    private fun confirmAdvancedSettingsMode(onUnlocked: () -> Unit = {}) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            transformationMethod = PasswordTransformationMethod.getInstance()
            hint = "PIN"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        }
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.advancedPin"))
            .setMessage(t("screen.settings.advancedPinHelp"))
            .setView(input)
            .setPositiveButton(t("screen.settings.continue")) { _, _ ->
                val enteredPin = input.text?.toString().orEmpty()
                if (enteredPin == currentAdvancedSettingsPin() || isProgrammerPin(enteredPin)) {
                    unlockAdvancedSettingsMode()
                    onUnlocked()
                } else {
                    setSettingsDisplayMode(SettingsDisplayMode.THERAPIST)
                    Toast.makeText(this, t("screen.settings.wrongPin"), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(t("screen.settings.cancel")) { _, _ ->
                setSettingsDisplayMode(SettingsDisplayMode.THERAPIST)
            }
            .show()
    }

    private fun unlockAdvancedSettingsMode() {
        settingsDisplayMode = SettingsDisplayMode.ADVANCED
        activeSettingsSection = null
        showSettingsHub()
        Toast.makeText(this, t("screen.settings.advancedUnlocked"), Toast.LENGTH_SHORT).show()
    }

    private fun currentAdvancedSettingsPin(): String {
        return prefs.getString(PREF_ADVANCED_SETTINGS_PIN, DEFAULT_ADVANCED_SETTINGS_PIN)
            .orEmpty()
            .ifBlank { DEFAULT_ADVANCED_SETTINGS_PIN }
    }

    private fun currentAdminPin(): String {
        return prefs.getString(PREF_ADMIN_PIN, DEFAULT_ADMIN_PIN)
            .orEmpty()
            .ifBlank { DEFAULT_ADMIN_PIN }
    }

    private fun showChangeAdvancedSettingsPinDialog() {
        showAdvancedPinInputDialog(
            title = t("screen.settings.currentPin"),
            message = t("screen.settings.currentPinHelp")
        ) { currentPin ->
            if (currentPin != currentAdvancedSettingsPin() && !isProgrammerPin(currentPin)) {
                Toast.makeText(this, t("screen.settings.currentPinWrong"), Toast.LENGTH_SHORT).show()
                return@showAdvancedPinInputDialog
            }
            askNewAdvancedSettingsPin()
        }
    }

    private fun askNewAdvancedSettingsPin() {
        showAdvancedPinInputDialog(
            title = t("screen.settings.newPin"),
            message = t("screen.settings.newPinHelp")
        ) { newPin ->
            if (!isValidAdvancedSettingsPin(newPin)) {
                Toast.makeText(this, t("screen.settings.pinLength"), Toast.LENGTH_SHORT).show()
                return@showAdvancedPinInputDialog
            }
            askRepeatAdvancedSettingsPin(newPin)
        }
    }

    private fun askRepeatAdvancedSettingsPin(newPin: String) {
        showAdvancedPinInputDialog(
            title = t("screen.settings.repeatPin"),
            message = t("screen.settings.repeatPinHelp")
        ) { repeatedPin ->
            if (newPin != repeatedPin) {
                Toast.makeText(this, t("screen.settings.pinMismatch"), Toast.LENGTH_SHORT).show()
                return@showAdvancedPinInputDialog
            }
            prefs.edit().putString(PREF_ADVANCED_SETTINGS_PIN, newPin).apply()
            Toast.makeText(this, t("screen.settings.advancedPinSaved"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAdvancedPinInputDialog(title: String, message: String, onPinEntered: (String) -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            transformationMethod = PasswordTransformationMethod.getInstance()
            hint = "PIN"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setView(input)
            .setPositiveButton(t("screen.settings.continue")) { _, _ ->
                onPinEntered(input.text?.toString().orEmpty())
            }
            .setNegativeButton(t("screen.settings.cancel"), null)
            .show()
    }

    private fun isValidAdvancedSettingsPin(pin: String): Boolean {
        return pin.length in 4..8 && pin.all { it.isDigit() }
    }

    private fun showChangeAdminPinDialog() {
        showAdvancedPinInputDialog(
            title = t("screen.settings.currentTherapyPin"),
            message = t("screen.settings.currentTherapyPinHelp")
        ) { currentPin ->
            if (currentPin != currentAdminPin() && !isProgrammerPin(currentPin)) {
                Toast.makeText(this, t("screen.settings.currentTherapyPinWrong"), Toast.LENGTH_SHORT).show()
                return@showAdvancedPinInputDialog
            }
            askNewAdminPin()
        }
    }

    private fun askNewAdminPin() {
        showAdvancedPinInputDialog(
            title = t("screen.settings.newTherapyPin"),
            message = t("screen.settings.newTherapyPinHelp")
        ) { newPin ->
            if (!isValidAdvancedSettingsPin(newPin)) {
                Toast.makeText(this, t("screen.settings.therapyPinLength"), Toast.LENGTH_SHORT).show()
                return@showAdvancedPinInputDialog
            }
            askRepeatAdminPin(newPin)
        }
    }

    private fun askRepeatAdminPin(newPin: String) {
        showAdvancedPinInputDialog(
            title = t("screen.settings.repeatTherapyPin"),
            message = t("screen.settings.repeatTherapyPinHelp")
        ) { repeatedPin ->
            if (newPin != repeatedPin) {
                Toast.makeText(this, t("screen.settings.therapyPinMismatch"), Toast.LENGTH_SHORT).show()
                return@showAdvancedPinInputDialog
            }
            prefs.edit().putString(PREF_ADMIN_PIN, newPin).apply()
            Toast.makeText(this, t("screen.settings.therapyPinSaved"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun isProgrammerPin(pin: String): Boolean {
        return pin == DEFAULT_PROGRAMMER_PIN
    }

    private fun updateSettingsModeButtons() {
        val therapistSelected = settingsDisplayMode == SettingsDisplayMode.THERAPIST
        findViewById<Button>(R.id.btnSettingsModeTherapist).backgroundTintList = ColorStateList.valueOf(
            if (therapistSelected) 0xFF2F5F9E.toInt() else 0xFF3A3F45.toInt()
        )
        findViewById<Button>(R.id.btnSettingsModeAdvanced).backgroundTintList = ColorStateList.valueOf(
            if (therapistSelected) 0xFF3A3F45.toInt() else 0xFF2F5F9E.toInt()
        )
        findViewById<Button>(R.id.btnSettingsModeTherapist).isSelected = therapistSelected
        findViewById<Button>(R.id.btnSettingsModeAdvanced).isSelected = !therapistSelected
    }

    private fun applyTherapistModeVisibility() {
        val speechHelper = findViewById<TextView>(R.id.helperSpeechApi)
        if (settingsDisplayMode == SettingsDisplayMode.ADVANCED) {
            speechHelper?.text = t("screen.settings.speechApiHelp")
            return
        }

        speechHelper?.text = t("screen.settings.speechVoiceHelp")
        val hiddenIds = listOf(
            R.id.txtSpeechApiStatus,
            R.id.editSpeechApiKey,
            R.id.editSpeechApiBaseUrl,
            R.id.editSpeechApiModel,
            R.id.btnImportSpeechApiKey,
            R.id.txtStatusWeatherSourceUrlLabel,
            R.id.editStatusWeatherSourceUrl,
            R.id.btnSaveStatusWeatherSource,
            R.id.sectionAdvancedSettings,
            R.id.helperAdvancedTop,
            R.id.subgroupAdvancedTools,
            R.id.helperAdvancedTools,
            R.id.btnChangeAdvancedSettingsPin,
            R.id.btnChangeAdminPin,
            R.id.btnRadioSettings,
            R.id.btnAacPackSettings,
            R.id.btnCreateSampleAacPack,
            R.id.btnCheckAacFiles,
            R.id.subgroupAdvancedAi,
            R.id.helperAdvancedAi,
            R.id.txtAacAssistTitle,
            R.id.txtAacAssistStatus,
            R.id.switchAacAssistShowSuggestions,
            R.id.editAacAssistInfo,
            R.id.editAiEmailRecipientOne,
            R.id.editAiEmailRecipientTwo,
            R.id.editAiEmailRecipientThree,
            R.id.btnSaveAiEmailRecipients,
            R.id.txtKeywordListenerTitle,
            R.id.txtKeywordListenerStatus,
            R.id.editKeywordListenerInfo,
            R.id.subgroupAdvancedTests,
            R.id.helperAdvancedTests,
            R.id.txtKeywordMatcherTitle,
            R.id.editKeywordMatcherInput,
            R.id.btnKeywordMatcherTest,
            R.id.txtKeywordMatcherResult,
            R.id.txtAiObservationTitle,
            R.id.txtAiObservationStatus,
            R.id.editAiObservationInfo,
            R.id.sectionSystemSettings,
            R.id.subgroupAdvancedSystem,
            R.id.helperAdvancedSystem,
            R.id.btnPowerModeOff,
            R.id.btnPowerModeWarning,
            R.id.btnPowerModeSleep,
            R.id.btnKeepScreenOnWhileCharging,
            R.id.btnAllowedUnplugMinus,
            R.id.btnAllowedUnplugPlus,
            R.id.btnCriticalBatteryMinus,
            R.id.btnCriticalBatteryPlus,
            R.id.btnWarningGraceMinus,
            R.id.btnWarningGracePlus,
            R.id.btnResetGpsStatistics
        )
        hiddenIds.forEach { id ->
            findViewById<View>(id)?.visibility = View.GONE
        }
    }

    private fun settingsContentView(): ViewGroup? {
        val scrollView = findViewById<ScrollView>(R.id.settingsScrollView)
        return scrollView.getChildAt(0) as? ViewGroup
    }

    private fun setSettingsChildVisible(viewId: Int) {
        findViewById<View>(viewId)?.visibility = View.VISIBLE
    }

    private fun setSettingsRangeVisible(content: ViewGroup, startId: Int, endId: Int) {
        var isInRange = false
        for (index in 0 until content.childCount) {
            val child = content.getChildAt(index)
            if (child.id == startId) {
                isInRange = true
            }
            if (isInRange) {
                child.visibility = View.VISIBLE
            }
            if (child.id == endId && isInRange) {
                return
            }
        }
    }

    private fun scrollSettingsToTop() {
        findViewById<ScrollView>(R.id.settingsScrollView).post {
            findViewById<ScrollView>(R.id.settingsScrollView).smoothScrollTo(0, 0)
        }
    }

    private fun scrollToSettingsSection(targetId: Int) {
        val scrollView = findViewById<ScrollView>(R.id.settingsScrollView)
        val target = findViewById<View>(targetId)
        scrollView.post {
            scrollView.smoothScrollTo(0, target.top)
        }
    }

    private fun showModulePlaceholder(moduleName: String) {
        Toast.makeText(this, t("screen.settings.runtime.08ce3eb845c8", "p0" to (moduleName).toString()), Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        registerBatteryReceiver()
        refreshBatterySnapshot()
        refreshPowerSection()
        refreshStatisticsSection()
        refreshGpsDiagnosticsSection()
        refreshSpeechApiSection()
        refreshSpeechTimingSection()
        refreshAacPatientAuditPanel()
        refreshAacGridSizeSection()
        refreshPersistentTopRowSection()
        refreshGuidedFollowUpSection()
        refreshAacCommunicationContextSection()
        refreshAacAssistSection()
        refreshKeywordListenerSection()
        refreshAiObservationSection()
        refreshAudioDuckingSection()
        refreshStatusOrientationSection()
        refreshPatientProfileSection()
        applyKeepScreenOnWhileCharging()
        startGpsDiagnosticsRefresh()
        ageRefreshHandler.removeCallbacks(ageRefresh)
        ageRefresh.run()
    }

    override fun onPause() {
        ageRefreshHandler.removeCallbacks(ageRefresh)
        stopGpsDiagnosticsRefresh()
        unregisterBatteryReceiver()
        super.onPause()
    }

    override fun onDestroy() {
        releaseSpeechApiTestPlayer()
        releaseAudioDuckingTestPlayer()
        releaseSpeechLoudnessTestPlayer()
        releaseFixedTopRowDelayTestPlayer()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMPORT_SPEECH_API_KEY && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            importSpeechApiKey(uri)
        }
    }

    private fun setPowerMode(mode: String) {
        prefs.edit().putString(PREF_POWER_MODE, mode).apply()
        showPowerClickFeedback(mode)
        updateModeButtonStyles(mode)
    }

    private fun adjustIntPreference(
        key: String,
        delta: Int,
        min: Int,
        max: Int,
        defaultValue: Int
    ) {
        val current = prefs.getInt(key, defaultValue)
        val updated = (current + delta).coerceIn(min, max)
        prefs.edit().putInt(key, updated).apply()
        refreshPowerSection()
    }

    private fun refreshPowerSection() {
        val powerMode = prefs.getString(PREF_POWER_MODE, DEFAULT_POWER_MODE).orEmpty().ifBlank { DEFAULT_POWER_MODE }
        val allowedUnplugMinutes = prefs.getInt(PREF_POWER_ALLOWED_UNPLUG_MINUTES, DEFAULT_ALLOWED_UNPLUG_MINUTES)
        val warningGraceMinutes = prefs.getInt(PREF_POWER_WARNING_GRACE_MINUTES, DEFAULT_WARNING_GRACE_MINUTES)
        val criticalBatteryPercent = prefs.getInt(PREF_POWER_CRITICAL_BATTERY_PERCENT, DEFAULT_CRITICAL_BATTERY_PERCENT)
        val keepScreenOnWhileCharging = prefs.getBoolean(
            PREF_KEEP_SCREEN_ON_WHILE_CHARGING,
            DEFAULT_KEEP_SCREEN_ON_WHILE_CHARGING
        )

        txtAllowedUnplugValue.text = measure(allowedUnplugMinutes, "min")
        txtWarningGraceValue.text = measure(warningGraceMinutes, "min")
        txtCriticalBatteryValue.text = measure(criticalBatteryPercent, "percent")
        txtPowerStatusValue.text = buildPowerStatus(powerMode)
        btnKeepScreenOnWhileCharging.text = if (keepScreenOnWhileCharging) {
            getString(R.string.keep_screen_on_charging_enabled)
        } else {
            getString(R.string.keep_screen_on_charging_disabled)
        }
        btnKeepScreenOnWhileCharging.backgroundTintList = ColorStateList.valueOf(
            if (keepScreenOnWhileCharging) 0xFF2E8B57.toInt() else 0xFF3A3F45.toInt()
        )

        updateModeButtonStyles(powerMode)
    }

    private fun refreshStatisticsSection() {
        val todayMeters = prefs.getLong(PREF_DISTANCE_TODAY_METERS, 0L)
        val totalMeters = prefs.getLong(PREF_DISTANCE_TOTAL_METERS, 0L)
        txtTodayDistanceValue.text = formatDistance(todayMeters)
        txtTotalDistanceValue.text = formatDistance(totalMeters)
    }

    private fun refreshGpsDiagnosticsSection() {
        val signal = prefs.getString(PREF_GPS_LAST_SIGNAL, "WEAK").orEmpty().ifBlank { "WEAK" }
        val accuracyMeters = prefs.getFloat(PREF_GPS_LAST_ACCURACY_METERS, -1f)
        val ignoredReason = prefs.getString(PREF_GPS_LAST_IGNORED_REASON, "NONE").orEmpty().ifBlank { "NONE" }
        txtGpsSignalValue.text = signal
        txtGpsAccuracyValue.text = if (accuracyMeters >= 0f) {
            measure(accuracyMeters, "m")
        } else {
            getString(R.string.gps_no_accuracy)
        }
        txtGpsIgnoredReasonValue.text = ignoredReason
    }

    private fun refreshSpeechApiSection() {
        val config = AacSpeechApiConfig.read(this)
        txtSpeechApiStatus.text = if (config.apiKey.isBlank()) {
            t("screen.settings.runtime.63642ec33737")
        } else {
            t("screen.settings.runtime.1b5a9e262c66", "p0" to (maskApiKey(config.apiKey)).toString())
        }

        editSpeechApiKey.setText("")
        editSpeechApiKey.hint = if (config.apiKey.isBlank()) {
            t("screen.settings.runtime.228f40db4d45")
        } else {
            t("screen.settings.runtime.625c1ddac339")
        }
        editSpeechApiBaseUrl.setText(config.baseUrl.ifBlank { AacSpeechApiConfig.DEFAULT_BASE_URL })
        editSpeechApiModel.setText(config.model.ifBlank { AacSpeechApiConfig.DEFAULT_MODEL })
        editSpeechApiVoice.setText(com.rehab2.aac.AacPatientVoiceSettings.voice(this, false))
        editSpeechApiSpeed.setText(formatSpeechSpeedLabel(com.rehab2.aac.AacPatientVoiceSettings.speed(this)))
    }

    private fun refreshSpeechTimingSection() {
        val settings = AacSpeechTimingSettings.read(this)
        switchSingleIconSpeech.setOnCheckedChangeListener(null)
        switchFastCompositionSkipLastIcon.setOnCheckedChangeListener(null)
        switchAutoSentenceSpeech.setOnCheckedChangeListener(null)
        switchReturnToRootAfterSentence.setOnCheckedChangeListener(null)
        switchClearSentenceAfterSentence.setOnCheckedChangeListener(null)
        switchPartialSentenceAutoReturn.setOnCheckedChangeListener(null)
        switchSingleIconSpeech.isChecked = settings.speakSingleIconEnabled
        switchFastCompositionSkipLastIcon.isChecked = settings.fastCompositionSkipLastIconEnabled
        switchAutoSentenceSpeech.isChecked = settings.autoSpeakSentenceEnabled
        switchReturnToRootAfterSentence.isChecked = settings.returnToRootAfterSentenceEnabled
        switchClearSentenceAfterSentence.isChecked = settings.clearSentenceAfterSentenceEnabled
        switchPartialSentenceAutoReturn.isChecked = settings.partialSentenceAutoReturnEnabled
        // A populated picker hides its hint. Keep the localized purpose visible
        // alongside the value so the three timing controls remain distinguishable.
        editFixedTopRowDelay.setText("${editFixedTopRowDelay.hint}\n${measure(settings.fixedTopRowSpeakDelayMs, "ms")}")
        editSingleIconDelay.setText("${editSingleIconDelay.hint}\n${measure(settings.mainIconSpeakDelayMs, "ms")}")
        editSubIconDelay.setText("${editSubIconDelay.hint}\n${measure(settings.subIconSpeakDelayMs, "ms")}")
        editAutoSentenceDelay.setText(
            if (settings.autoSpeakSentenceEnabled) {
                measure(settings.autoSpeakSentenceDelayMs, "ms")
            } else {
                t("ui.off")
            }
        )
        editVoiceAssistantQuestionDelay.setText(measure(voiceAssistantQuestionDelayMs(), "ms"))
        editPartialSentenceAutoReturnDelay.setText(measure(settings.partialSentenceAutoReturnMs / 1000L, "s"))
        editFixedTopRowDelay.isEnabled = settings.speakSingleIconEnabled
        editSingleIconDelay.isEnabled = settings.speakSingleIconEnabled
        editSubIconDelay.isEnabled = settings.speakSingleIconEnabled
        editAutoSentenceDelay.isEnabled = settings.autoSpeakSentenceEnabled
        editVoiceAssistantQuestionDelay.isEnabled = true
        editPartialSentenceAutoReturnDelay.isEnabled = settings.partialSentenceAutoReturnEnabled
        bindSpeechTimingSwitchListeners()
    }

    private fun refreshPersistentTopRowSection() {
        val enabled = true
        val count = getPersistentTopRowCount()
        val itemIds = getPersistentTopRowItemIds().take(count)
        switchPersistentTopRowEnabled.setOnCheckedChangeListener(null)
        switchPersistentTopRowEnabled.isChecked = enabled
        switchPersistentTopRowEnabled.isEnabled = false
        txtPersistentTopRowStatus.text = buildString {
            append(t("screen.settings.runtime.99387e95947f"))
            append(if (enabled) t("screen.settings.runtime.e02782c74b21") else t("screen.settings.runtime.63c730d12002"))
            append(t("screen.settings.runtime.267072f89189"))
            append(itemIds.joinToString(", ") { persistentTopRowLabel(it) })
        }
        editPersistentTopRowCount.setText(t("screen.settings.runtime.6cc5e7420f1e", "p0" to (count).toString()))
        editPersistentTopRowCount.isEnabled = false
        bindPersistentTopRowSwitchListener()
    }

    private fun refreshPainScopeSection() {
        val enabled = getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
            .getBoolean(KEY_AAC_PAIN_EXTENDED_VERSION_ENABLED, false)
        switchPainExtendedVersionEnabled.setOnCheckedChangeListener(null)
        switchPainExtendedVersionEnabled.isChecked = enabled
        bindPainScopeSwitchListener()
    }

    private fun refreshGuidedFollowUpSection() {
        val settings = AacGuidedFollowUpSettings.read(this)
        val activeProfile = AacProfileStore.getActiveAacProfile(this)
        val guidedAllowed = activeProfile.context != AacCommunicationContext.VIDEO_CALL_COMMUNICATION
        switchGuidedFollowUpEnabled.setOnCheckedChangeListener(null)
        switchVendingNumberDisplayEnabled.setOnCheckedChangeListener(null)
        switchSpeakDigitsSeparatelyEnabled.setOnCheckedChangeListener(null)
        switchGuidedFollowUpEnabled.isChecked = settings.guidedFollowUpEnabled
        switchVendingNumberDisplayEnabled.isChecked = settings.vendingNumberDisplayEnabled
        switchSpeakDigitsSeparatelyEnabled.isChecked = settings.speakDigitsSeparatelyEnabled
        switchGuidedFollowUpEnabled.isEnabled = guidedAllowed
        switchVendingNumberDisplayEnabled.isEnabled = guidedAllowed && settings.guidedFollowUpEnabled
        switchSpeakDigitsSeparatelyEnabled.isEnabled =
            guidedAllowed && settings.guidedFollowUpEnabled && settings.vendingNumberDisplayEnabled
        bindGuidedFollowUpSwitchListeners()
    }

    private fun refreshAacCommunicationContextSection() {
        AacProfileStore.applyProfileDefaultsIfNeeded(this)
        val activeProfile = AacProfileStore.getActiveAacProfile(this)
        val contextMode = AacProfileStore.getActiveAacContext(this)
        val realWorldHelpersEnabled = AacCommunicationContextPrefs.areRealWorldHelpersEnabled(this)
        txtActiveAacProfileStatus.text = t("screen.settings.runtime.434eef55746f", "p0" to (activeProfile.localizedName(com.rehab2.settings.L10n.ui(this))).toString())
        editActiveAacProfile.setText(activeProfile.localizedName(com.rehab2.settings.L10n.ui(this)))
        txtAacCommunicationContextStatus.text = t("screen.settings.runtime.cd0bd5ef3580", "p0" to (aacCommunicationContextLabel(contextMode)).toString())
        editAacCommunicationContext.setText(aacCommunicationContextLabel(contextMode))
        switchRealWorldHelpersEnabled.setOnCheckedChangeListener(null)
        switchRealWorldHelpersEnabled.isChecked = realWorldHelpersEnabled
        switchRealWorldHelpersEnabled.isEnabled = contextMode != AacCommunicationContext.VIDEO_CALL_COMMUNICATION
        bindAacCommunicationContextSwitchListener()
    }

    private fun refreshAacGridSizeSection() {
        val gridSize = getAacGridSize()
        txtAacGridSizeStatus.text = t("screen.settings.runtime.cba5af62f6b0", "p0" to (gridSize).toString(), "p1" to (gridSize).toString())
        editAacGridSize.setText("$gridSize x $gridSize")
    }

    private fun refreshAacPatientAuditPanel() {
        txtAacPatientAuditStatus.text = buildAacPatientAuditText()
    }

    private fun confirmRepairMissingCoreAacIcons() {
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.1718b812136d"))
            .setMessage(t("screen.settings.runtime.f49d79b0e9a3"))
            .setPositiveButton(t("screen.learningsettings.a0368ea902cc")) { _, _ -> repairMissingCoreAacIcons() }
            .setNegativeButton(t("ui.cancel"), null)
            .show()
    }

    private fun repairMissingCoreAacIcons() {
        try {
            val currentItems = AacEditorStorage.loadItems(this)
            val missingCoreItems = missingCoreAacRepairItems(currentItems)
            if (missingCoreItems.isEmpty()) {
                Toast.makeText(this, t("screen.settings.runtime.cff55a881b2a"), Toast.LENGTH_SHORT).show()
                refreshAacPatientAuditPanel()
                return
            }

            val addedCount = AacEditorStorage.addMissingCoreStarterItems(this, missingCoreItems)
            if (addedCount > 0) {
                Toast.makeText(this, t("screen.settings.runtime.c0f27484b766"), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, t("screen.settings.runtime.27e53e094936"), Toast.LENGTH_SHORT).show()
            }
            refreshAacPatientAuditPanel()
        } catch (_: Exception) {
            Toast.makeText(this, t("screen.settings.runtime.27e53e094936"), Toast.LENGTH_SHORT).show()
            refreshAacPatientAuditPanel()
        }
    }

    private fun showCoreIconFilenamesDialog() {
        val message = CORE_AAC_AUDIT_ITEMS.joinToString("\n") { core ->
            "${auditContentLabel(core.starterIds.first(), core.label)}: NovaRehab/icons/system/core/${core.filename}"
        }
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.2d6041715b2a"))
            .setMessage(message)
            .setPositiveButton(t("call.ok"), null)
            .show()
    }

    private fun buildAacPatientAuditText(): String {
        return try {
            val items = AacEditorStorage.loadItems(this)
            val gridSize = getAacGridSize()
            val fixedItems = AacFixedTopRow.rowIds(gridSize).mapNotNull { id -> items.firstOrNull { it.id == id } }
            val firstPageItems = items
                .filter { item -> item.placements.any { it.pageId == "page_1" && it.position5x5 in 1..25 } }
                .filterNot { it.isHiddenUntilParent }
                .sortedBy { item -> item.placements.firstOrNull { it.pageId == "page_1" }?.position5x5 ?: Int.MAX_VALUE }
            val fixedCount = fixedItems.size
            val firstPageCount = firstPageItems.size
            val minimumFirstPageCount = if (gridSize == 5) 15 else (gridSize * gridSize - fixedCount).coerceAtLeast(0)
            val blankItems = items.count { item ->
                item.labelSl.trim().isBlank() && !hasUsableImage(item.imagePath, item.iconSource)
            }
            val imageQuality = auditImageQuality(items)
            val coreIconVisualAudit = auditCoreIconVisualQuality()
            val peoplePhotoAudit = auditPeoplePhotoStatus()
            val backCorrections = AacUsageStats.backCorrectionCount(this)
            val partialAutoReturns = AacUsageStats.autoReturnAfterPartialCount(this)
            val emptySpeechItems = items.filter { explicitSlSpeechText(it).isBlank() }
            val missingCore = missingCoreAacLabels(items)
            val itemIds = items.map { it.id.trim() }.toSet()
            val painSideOk = listOf("pain_left", "pain_right", "pain_both").all { it in itemIds }
            val painTimeOk = listOf(
                "pain_since_today",
                "pain_since_yesterday",
                "pain_since_morning",
                "pain_since_evening"
            ).all { it in itemIds }
            val missingAboutMeLabels = ABOUT_ME_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val missingEmergencyLabels = EMERGENCY_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val missingTimeLabels = TIME_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val missingPlaceLabels = PLACE_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val missingActivityLabels = ACTIVITY_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val missingAnimalsLabels = ANIMALS_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val missingCareLabels = CARE_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val missingClothingLabels = CLOTHING_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val missingOutdoorSmokingLabels = OUTDOOR_SMOKING_PACK_AUDIT_ITEMS
                .filter { (itemId, _) -> itemId !in itemIds }
                .map { (id, label) -> auditContentLabel(id, label) }
            val coreWithoutSpeech = emptySpeechItems.filter { item ->
                CORE_AAC_AUDIT_ITEMS.any { core ->
                    matchesCoreAacItem(item, core)
                }
            }
            val warnings = mutableListOf<String>()
            if (fixedCount != gridSize) warnings += t("screen.settings.runtime.19edf33b3cb0")
            if (firstPageCount < minimumFirstPageCount) warnings += t("screen.settings.runtime.98a8b9d50855")
            if (blankItems > 0) warnings += t("screen.settings.runtime.bdf1789cf8cf")
            if (imageQuality.smallImages > 0) warnings += t("screen.settings.runtime.c19277277fd3")
            if (coreIconVisualAudit.missingFilenames.isNotEmpty()) warnings += t("screen.settings.runtime.b2afd8670ceb")
            if (coreIconVisualAudit.smallCount > 0) warnings += t("screen.settings.runtime.9469477df968")
            if (peoplePhotoAudit.missingFilenames.isNotEmpty()) warnings += t("screen.settings.runtime.4150d6a3ab2d")
            if (missingCore.isNotEmpty()) warnings += t("screen.settings.runtime.b206ee197e21")
            if (missingTimeLabels.isNotEmpty()) warnings += t("screen.settings.runtime.cc70f350f208")
            if (missingPlaceLabels.isNotEmpty()) warnings += t("screen.settings.runtime.96447e63b146")
            if (missingActivityLabels.isNotEmpty()) warnings += t("screen.settings.runtime.18ab73d85bf1")
            if (missingAnimalsLabels.isNotEmpty()) warnings += t("screen.settings.runtime.234c90403d29")
            if (missingCareLabels.isNotEmpty()) warnings += t("screen.settings.runtime.c034a2b3069f")
            if (missingClothingLabels.isNotEmpty()) warnings += t("screen.settings.runtime.361559d41f07")
            if (missingOutdoorSmokingLabels.isNotEmpty()) warnings += t("screen.settings.runtime.b9c16810a8ef")
            if (!painSideOk) warnings += t("screen.settings.runtime.9412282a73be")
            if (!painTimeOk) warnings += t("screen.settings.runtime.b1aaa073c18e")
            if (missingAboutMeLabels.isNotEmpty()) warnings += t("screen.settings.runtime.7595f958d6c2")
            if (missingEmergencyLabels.isNotEmpty()) warnings += t("screen.settings.runtime.93a106b68eb4")
            if (coreWithoutSpeech.isNotEmpty()) warnings += t("screen.settings.runtime.624cc765461c")
            val overall = if (warnings.isEmpty()) t("screen.settings.runtime.e6436a0f4790") else t("screen.settings.runtime.97aa11c8146c")
            val activeProfile = AacProfileStore.getActiveAacProfile(this).localizedName(com.rehab2.settings.L10n.ui(this))

            listOf(
                t("screen.settings.runtime.dcc5dbda6062"),
                "",
                t("screen.settings.runtime.cb33bf6a6ea7", "p0" to (activeProfile).toString()),
                t("screen.settings.runtime.23b1750db294", "p0" to (gridSize).toString(), "p1" to (gridSize).toString()),
                statusLine(t("screen.settings.runtime.2b5c658a4ea1"), t("screen.settings.runtime.6cc5e7420f1e", "p0" to (fixedCount).toString()), fixedCount == gridSize),
                t("screen.settings.runtime.143302761794", "p0" to (getPersistentTopRowItemIds().joinToString(" | ") { persistentTopRowLabel(it) }).toString()),
                statusLine(t("screen.settings.runtime.b05035089057"), t("screen.settings.runtime.6cc5e7420f1e", "p0" to (firstPageCount).toString()), firstPageCount >= minimumFirstPageCount),
                t("screen.settings.runtime.e82f10eb850b"),
                AAC_FIRST_PAGE_VISIBLE_SNAPSHOT.joinToString("\n") { (position, item) ->
                    "$position. ${auditContentLabel(item.second, item.first)} [${item.second}]"
                },
                t("screen.settings.runtime.84d6cbd0b461"),
                AAC_FIRST_PAGE_TEST_PATHS.indices.map { t("screen.settings.auditPath.$it") }.joinToString("\n") { path -> t("screen.settings.runtime.d401c1c8263e", "p0" to (path).toString()) },
                statusLine(t("screen.settings.runtime.dbdc5fe3703e"), "$blankItems", blankItems == 0),
                statusLine(
                    t("screen.settings.runtime.a0878fb36805"),
                    t("screen.settings.runtime.807e5a8df591", "p0" to (imageQuality.checkedImages).toString(), "p1" to (imageQuality.smallImages).toString(), "p2" to (imageQuality.largeImages).toString()),
                    imageQuality.smallImages == 0
                ),
                t("screen.settings.runtime.26ea61089630"),
                statusLine(
                    t("screen.settings.runtime.46f5362e8be6"),
                    t("screen.settings.runtime.16ebd72695f4", "p0" to (coreIconVisualAudit.existingCount).toString(), "p1" to (coreIconVisualAudit.smallCount).toString()),
                    coreIconVisualAudit.missingFilenames.isEmpty() && coreIconVisualAudit.smallCount == 0
                ),
                if (coreIconVisualAudit.missingFilenames.isEmpty()) {
                    t("screen.settings.runtime.6f2457c6740a")
                } else {
                    t("screen.settings.runtime.0afc3ed5dc05", "p0" to (coreIconVisualAudit.missingFilenames.joinToString(", ")).toString())
                },
                t("screen.settings.runtime.7039d89055fd"),
                "",
                t("screen.settings.runtime.14823c49fda9"),
                statusLine(
                    t("screen.settings.runtime.36f13388c3f5"),
                    t("screen.settings.runtime.fbe6258a9a24", "p0" to (peoplePhotoAudit.existingCount).toString(), "p1" to (PEOPLE_PHOTO_AUDIT_ITEMS.size).toString()),
                    peoplePhotoAudit.missingFilenames.isEmpty()
                ),
                if (peoplePhotoAudit.missingFilenames.isEmpty()) {
                    t("screen.settings.runtime.85f5d51473c1")
                } else {
                    t("screen.settings.runtime.38d9088cb69e", "p0" to (peoplePhotoAudit.missingFilenames.joinToString(", ")).toString())
                },
                t("screen.settings.runtime.7b6cc441d787"),
                peoplePhotoAudit.lines.joinToString("\n"),
                "",
                t("screen.settings.runtime.d0bb1265d573"),
                t("screen.settings.runtime.c1ff6246ffd8"),
                statusLine(
                    t("screen.settings.runtime.bd3ed63bad0d"),
                    if (missingTimeLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingTimeLabels.joinToString(", ")).toString()),
                    missingTimeLabels.isEmpty()
                ),
                statusLine(
                    t("screen.settings.runtime.bb01faba561a"),
                    if (missingPlaceLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingPlaceLabels.joinToString(", ")).toString()),
                    missingPlaceLabels.isEmpty()
                ),
                statusLine(
                    t("screen.settings.runtime.0fd07a69a826"),
                    if (missingActivityLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingActivityLabels.joinToString(", ")).toString()),
                    missingActivityLabels.isEmpty()
                ),
                statusLine(
                    t("screen.settings.runtime.af565bde9bd7"),
                    if (missingAnimalsLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingAnimalsLabels.joinToString(", ")).toString()),
                    missingAnimalsLabels.isEmpty()
                ),
                statusLine(
                    t("screen.settings.runtime.4ea7c73ae0b0"),
                    if (missingCareLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingCareLabels.joinToString(", ")).toString()),
                    missingCareLabels.isEmpty()
                ),
                statusLine(
                    t("screen.settings.runtime.758643671a66"),
                    if (missingClothingLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingClothingLabels.joinToString(", ")).toString()),
                    missingClothingLabels.isEmpty()
                ),
                statusLine(
                    t("screen.settings.runtime.3d8c151d5e8b"),
                    if (missingOutdoorSmokingLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingOutdoorSmokingLabels.joinToString(", ")).toString()),
                    missingOutdoorSmokingLabels.isEmpty()
                ),
                t("screen.settings.runtime.8dbdfa4dcc7c", "p0" to (if (painSideOk) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")).toString()),
                t("screen.settings.runtime.49b6b40e9cbb", "p0" to (if (painTimeOk) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")).toString()),
                statusLine(
                    t("screen.settings.runtime.8c5b11938177"),
                    if (missingAboutMeLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingAboutMeLabels.joinToString(", ")).toString()),
                    missingAboutMeLabels.isEmpty()
                ),
                statusLine(
                    t("screen.settings.runtime.4a682b804d12"),
                    if (missingEmergencyLabels.isEmpty()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingEmergencyLabels.joinToString(", ")).toString()),
                    missingEmergencyLabels.isEmpty()
                ),
                statusLine(
                    t("screen.settings.runtime.b1a7511f4f57"),
                    if (missingCore.isEmpty()) t("screen.settings.runtime.8624c13a052c") else t("screen.settings.runtime.9141f0c0aacd", "p0" to (missingCore.joinToString(", ")).toString()),
                    missingCore.isEmpty()
                ),
                statusLine(t("screen.settings.runtime.7abb6e7fc141"), t("screen.settings.runtime.043806120882", "p0" to (emptySpeechItems.size).toString()), coreWithoutSpeech.isEmpty()),
                t("screen.settings.runtime.4f3485b54bd8", "p0" to (backCorrections).toString()),
                t("screen.settings.runtime.5d8b2693bd94", "p0" to (partialAutoReturns).toString()),
                t("screen.settings.runtime.c5508117a4e3", "p0" to (if (patientProfilePhotoExists()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")).toString()),
                "",
                t("screen.settings.runtime.24543f4f7299", "p0" to (overall).toString())
            ).joinToString("\n")
        } catch (_: Exception) {
            t("screen.settings.runtime.1b1949102330")
        }
    }

    private fun statusLine(label: String, value: String, ok: Boolean): String {
        return "${if (ok) "OK" else t("screen.settings.runtime.c3798b1112fb")} - $label: $value"
    }

    private fun explicitSlSpeechText(item: AacItem): String {
        return item.speechTextByLanguage["sl"]?.trim().orEmpty()
            .ifBlank { item.speakTextSl?.trim().orEmpty() }
            .ifBlank { item.speechText?.trim().orEmpty() }
    }

    private fun hasUsableImage(imagePath: String, iconSource: IconSource): Boolean {
        val resolved = AacStoragePaths.resolveIconFile(this, imagePath, iconSource)
        return resolved?.exists() == true && resolved.isFile && resolved.length() > 0L
    }

    private fun auditImageQuality(items: List<AacItem>): ImageQualityAudit {
        var checkedImages = 0
        var smallImages = 0
        var largeImages = 0
        items.forEach { item ->
            val file = AacStoragePaths.resolveIconFile(this, item.imagePath, item.iconSource)
                ?.takeIf { it.exists() && it.isFile && it.length() > 0L }
                ?: return@forEach
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
            val width = options.outWidth
            val height = options.outHeight
            if (width <= 0 || height <= 0) return@forEach
            checkedImages += 1
            if (width < 256 || height < 256) smallImages += 1
            if (width >= 512 && height >= 512) largeImages += 1
        }
        return ImageQualityAudit(
            checkedImages = checkedImages,
            smallImages = smallImages,
            largeImages = largeImages
        )
    }

    private fun auditCoreIconVisualQuality(): CoreIconVisualAudit {
        var existingCount = 0
        var smallCount = 0
        val missingFilenames = mutableListOf<String>()
        CORE_AAC_AUDIT_ITEMS.forEach { core ->
            val file = AacStoragePaths.resolveIconFile(this, coreIconImagePath(core), IconSource.SYSTEM)
            if (file?.exists() != true || !file.isFile || file.length() <= 0L) {
                missingFilenames += core.filename
                return@forEach
            }
            existingCount += 1
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
            val width = options.outWidth
            val height = options.outHeight
            if (width <= 0 || height <= 0 || width < 256 || height < 256) {
                smallCount += 1
            }
        }
        return CoreIconVisualAudit(
            existingCount = existingCount,
            smallCount = smallCount,
            missingFilenames = missingFilenames
        )
    }

    private fun auditPeoplePhotoStatus(): PeoplePhotoAudit {
        val patientDir = AacStoragePaths.getIconsPatientDir(this)
        var existingCount = 0
        val missingFilenames = mutableListOf<String>()
        val lines = PEOPLE_PHOTO_AUDIT_ITEMS.map { person ->
            val file = patientDir?.let { File(it, person.filename) }
            val exists = file?.exists() == true && file.isFile && file.length() > 0L
            if (exists) {
                existingCount += 1
            } else {
                missingFilenames += person.filename
            }
            "${person.label}: ${if (exists) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")} (${person.filename})"
        }
        return PeoplePhotoAudit(
            existingCount = existingCount,
            missingFilenames = missingFilenames,
            lines = lines
        )
    }

    private fun missingCoreAacLabels(items: List<AacItem>): List<String> {
        return CORE_AAC_AUDIT_ITEMS
            .filterNot { core ->
                items.any { item ->
                    matchesCoreAacItem(item, core)
                }
            }
            .map { auditContentLabel(it.starterIds.first(), it.label) }
    }

    private fun missingCoreAacRepairItems(items: List<AacItem>): List<AacEditorStorage.CoreRepairItem> {
        return CORE_AAC_AUDIT_ITEMS
            .filterNot { core ->
                items.any { item ->
                    matchesCoreAacItem(item, core)
                }
            }
            .flatMap { core ->
                core.starterIds.map { itemId ->
                    AacEditorStorage.CoreRepairItem(
                        id = itemId,
                        labelSl = core.label,
                        speechTextSl = core.speechTextSl,
                        imagePath = coreIconImagePath(core).takeIf(::coreIconFileExists).orEmpty()
                    )
                }
            }
            .distinctBy { it.id }
    }

    private fun matchesCoreAacItem(item: AacItem, core: CoreAacAuditItem): Boolean {
        return item.id.trim() in core.ids || normalizedCoreLabel(item.labelSl) in core.labels.map(::normalizedCoreLabel)
    }

    private fun normalizedCoreLabel(value: String): String {
        return Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .uppercase(Locale("sl", "SI"))
            .replace("\\s+".toRegex(), " ")
    }

    private fun coreIconImagePath(core: CoreAacAuditItem): String {
        return "system/core/${core.filename}"
    }

    private fun coreIconFileExists(imagePath: String): Boolean {
        val file = AacStoragePaths.resolveIconFile(this, imagePath, IconSource.SYSTEM)
        return file?.exists() == true && file.isFile && file.length() > 0L
    }

    private fun refreshVendingCodesSection() {
        val location = AacVendingScenario.activeLocation(this)
        editVendingCodes.setText(
            buildString {
                appendLine(AacVendingScenario.locationLabel(location,com.rehab2.settings.L10n.ui(this@SettingsActivity)))
                location.machines.forEachIndexed { index, machine ->
                    if (index > 0) appendLine()
                    appendLine(AacVendingScenario.machineLabel(machine,com.rehab2.settings.L10n.ui(this@SettingsActivity)))
                    AacVendingScenario.productsForMachine(machine.id).forEach { product ->
                        val code = machine.codes[product.itemId].orEmpty().ifBlank { t("screen.settings.runtime.ac3321f6e93d") }
                        appendLine("${AacVendingScenario.productLabel(product,com.rehab2.settings.L10n.ui(this@SettingsActivity))}: $code")
                    }
                }
            }
        )
    }

    private fun refreshAudioDuckingSection() {
        val settings = AudioDuckingSettings.load(this)
        val settingsPath = AudioDuckingSettings.settingsFile(this)?.absolutePath.orEmpty().ifBlank { t("screen.settings.runtime.f370f6dfe3d1") }
        switchAudioDuckingEnabled.setOnCheckedChangeListener(null)
        switchAudioDuckingEnabled.isChecked = settings.enabled
        txtAudioDuckingStatus.text = if (settings.enabled && settings.duckingPercent > 0) {
            t("screen.settings.runtime.92be25e4edaf", "p0" to (settings.duckingPercent).toString())
        } else {
            t("screen.settings.runtime.350d68931cbf")
        }
        editAudioDuckingPercent.setText("${settings.duckingPercent} %\n$settingsPath")
        bindAudioDuckingSwitchListener()
    }

    private fun refreshAacSpeechLoudnessSection() {
        txtAacSpeechLoudnessStatus.text = t("screen.settings.runtime.3a7957b5fc0e")
        editAacSpeechLoudnessGain.visibility = View.GONE
    }

    private fun refreshPatientProfileSection() {
        val profile = PatientProfileSettings.load(this)
        txtPatientProfileStatus.text = buildPatientSummaryText(profile)
        editPatientFirstName.setText(profile.firstName)
        editPatientLastName.setText(profile.lastName)
        selectedPatientGender = profile.gender
        editPatientGender.setText(patientGenderLabel(selectedPatientGender))
        patientBirthDate.setOriginal(profile.birthDate)
        editPatientHomeTown.setText(profile.homeTown)
        editPatientCountry.setText(profile.country)
        editPatientMainLanguage.setText(profile.mainLanguage)
        editPatientCaregiverContact.setText(profile.caregiverContact)
        editPatientTherapistContact.setText(profile.therapistContact)
        editPatientShortDescription.setText(profile.shortDescription)
    }

    private fun refreshCalculatedAge() {
        if(!::patientBirthDate.isInitialized)return
        val language=com.rehab2.settings.L10n.ui(this)
        val age=com.rehab2.patient.PatientDates.age(patientBirthDate.value)
        editPatientAge.setText(age?.let{com.rehab2.settings.L10n.quantity("patient.years",it.toLong(),language)}?:t("ui.unknown"))
    }

    private fun buildPatientSummaryText(profile: PatientProfileSettings): String {
        val patientName = listOf(profile.firstName, profile.lastName)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { t("screen.settings.runtime.c587f24f872c") }
        val language = profile.mainLanguage.trim().ifBlank { t("screen.settings.runtime.afb15b144feb") }
        val gender = patientGenderLabel(profile.gender)
        val gridSize = getAacGridSize()
        val photoStatus = if (patientProfilePhotoExists()) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")
        val activeProfile = AacProfileStore.getActiveAacProfile(this).localizedName(com.rehab2.settings.L10n.ui(this))
        val lastUpdated = patientProfileLastUpdatedLabel()

        return listOf(
            t("screen.settings.runtime.f39f22c89426"),
            patientName,
            "",
            t("screen.settings.runtime.973e43e2dfb4", "p0" to (language).toString()),
            t("screen.settings.runtime.9038a5336c9d", "p0" to (gender).toString()),
            t("screen.settings.runtime.3a2daab86cd6", "p0" to (gridSize).toString(), "p1" to (gridSize).toString()),
            t("screen.settings.runtime.c5508117a4e3", "p0" to (photoStatus).toString()),
            t("screen.settings.runtime.e365937cad70", "p0" to (activeProfile).toString()),
            t("screen.settings.runtime.984fce3f142a", "p0" to (lastUpdated).toString())
        ).joinToString("\n")
    }

    private fun patientProfilePhotoExists(): Boolean {
        val patientDir = AacStoragePaths.getIconsPatientDir(this) ?: return false
        return patientProfilePhotoFiles(patientDir).any { it.exists() && it.isFile && it.length() > 0L }
    }

    private fun patientProfileLastUpdatedLabel(): String {
        val profileFile = AacStoragePaths.getPatientProfileFile(this)
            ?.takeIf { it.exists() && it.isFile && it.lastModified() > 0L }
            ?: return t("screen.settings.runtime.f70ae41c9ad6")
        return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, com.rehab2.settings.L10n.locale(com.rehab2.settings.L10n.ui(this)))
            .format(Date(profileFile.lastModified()))
    }

    private fun patientProfilePhotoFiles(patientDir: File): List<File> {
        return listOf("patient_profile_photo.jpg", "patient_profile_photo.png", "patient_profile_photo.webp")
            .map { File(patientDir, it) }
    }

    private fun savePatientProfileSettings() {
        val previous = PatientProfileSettings.load(this)
        if(patientBirthDate.value!=previous.birthDate && patientBirthDate.value.isNotEmpty() &&
            !com.rehab2.patient.PatientDates.validBirthDate(patientBirthDate.value)) {
            Toast.makeText(this,t("patient.invalidBirthDate"),Toast.LENGTH_LONG).show();return
        }
        val profile = PatientProfileSettings(
            firstName = editPatientFirstName.text?.toString().orEmpty(),
            lastName = editPatientLastName.text?.toString().orEmpty(),
            gender = selectedPatientGender,
            age = previous.age,
            birthDate = patientBirthDate.value,
            homeTown = editPatientHomeTown.text?.toString().orEmpty(),
            country = editPatientCountry.text?.toString().orEmpty(),
            mainLanguage = editPatientMainLanguage.text?.toString().orEmpty(),
            caregiverContact = editPatientCaregiverContact.text?.toString().orEmpty(),
            therapistContact = editPatientTherapistContact.text?.toString().orEmpty(),
            shortDescription = editPatientShortDescription.text?.toString().orEmpty()
        )
        val saved = PatientProfileSettings.save(this, profile)
        val synced = if (saved) syncPatientProfileAacSpeech(previous, profile) else false
        Toast.makeText(
            this,
            when {
                saved && synced -> t("screen.settings.runtime.b0d4f9402ae8")
                saved -> t("screen.settings.runtime.568de18f3c49")
                else -> t("screen.settings.runtime.d4b7ad6da58c")
            },
            Toast.LENGTH_SHORT
        ).show()
        refreshPatientProfileSection()
    }

    private fun syncPatientProfileAacSpeech(previous: PatientProfileSettings, profile: PatientProfileSettings): Boolean {
        return try {
            AacContentBootstrap.ensurePatientStartupContent(this, AacStarterContentV1.items())
            val linked = ensurePatientProfileAacLink()
            AacEditorStorage.syncProfileSpeech(this, previous, profile) && linked
        } catch (_: Exception) {
            false
        }
    }

    private fun ensurePatientProfileAacLink(): Boolean {
        val people = AacEditorStorage.loadItems(this).firstOrNull { it.id == "people" } ?: return false
        if ("about_me" in people.children) return true
        return AacEditorStorage.updateChildren(this, "people", people.children + "about_me")
    }

    private fun bindAudioDuckingSwitchListener() {
        switchAudioDuckingEnabled.setOnCheckedChangeListener { _, isChecked ->
            val current = AudioDuckingSettings.load(this)
            val saved = AudioDuckingSettings.save(
                this,
                current.copy(
                    enabled = isChecked,
                    lastUpdatedAt = System.currentTimeMillis()
                )
            )
            if (!saved) {
                Toast.makeText(this, t("screen.settings.runtime.73019056c7f4"), Toast.LENGTH_SHORT).show()
            }
            refreshAudioDuckingSection()
        }
    }

    private fun showAudioDuckingPercentPicker() {
        val options = intArrayOf(0, 25, 50, 70, 75, 90)
        val current = AudioDuckingSettings.load(this).duckingPercent
        val labels = options.map { percent ->
            if (percent == 0) t("screen.settings.runtime.e8d3e81b7a24") else "$percent %"
        }.toTypedArray()
        val selectedIndex = options.indexOf(current).takeIf { it >= 0 } ?: options.indexOf(AudioDuckingSettings.DEFAULT_DUCKING_PERCENT)
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.1580432c8360"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val currentSettings = AudioDuckingSettings.load(this)
                val saved = AudioDuckingSettings.save(
                    this,
                    currentSettings.copy(
                        duckingPercent = options[which],
                        lastUpdatedAt = System.currentTimeMillis()
                    )
                )
                if (!saved) {
                    Toast.makeText(this, t("screen.settings.runtime.73019056c7f4"), Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
                refreshAudioDuckingSection()
            }
            .show()
    }

    private fun showAacSpeechLoudnessPicker() {
        val gains = AacSpeechLoudnessSettings.ALLOWED_GAINS
        val current = AacSpeechLoudnessSettings.load(this).gain
        val labels = gains.map { gain ->
            AacSpeechLoudnessSettings(gain = gain).label()
        }.toTypedArray()
        val selectedIndex = gains.indexOfFirst { kotlin.math.abs(it - current) < 0.001 }
            .takeIf { it >= 0 }
            ?: gains.indexOfFirst { kotlin.math.abs(it - AacSpeechLoudnessSettings.DEFAULT_GAIN) < 0.001 }
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.4362a1f02c52"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val saved = AacSpeechLoudnessSettings.save(
                    this,
                    AacSpeechLoudnessSettings(
                        gain = gains[which],
                        lastUpdatedAt = System.currentTimeMillis()
                    )
                )
                if (!saved) {
                    Toast.makeText(this, t("screen.settings.runtime.bffaf75850de"), Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
                refreshAacSpeechLoudnessSection()
            }
            .show()
    }

    private fun testAacSpeechLoudness() {
        releaseSpeechLoudnessTestPlayer()
        speechLoudnessTestPlayer = AacAudioPlayer(this).apply {
            setSpeechListener(object : AacAudioPlayer.SpeechListener {
                override fun onSpeechStarted() = Unit
                override fun onSpeechCompleted() {
                    releaseSpeechLoudnessTestPlayer()
                }

                override fun onSpeechCancelled() {
                    releaseSpeechLoudnessTestPlayer()
                }

                override fun onSpeechError() {
                    releaseSpeechLoudnessTestPlayer()
                }
            })
            speakText(t("screen.settings.runtime.21e00f5c3824"), com.rehab2.settings.L10n.ui(this@SettingsActivity))
        }
    }

    private fun testFixedTopRowDelay() {
        releaseFixedTopRowDelayTestPlayer()
        val delayMs = AacSpeechTimingSettings.read(this).fixedTopRowSpeakDelayMs
        Toast.makeText(this, t("screen.settings.runtime.284e65723b02", "p0" to (delayMs).toString()), Toast.LENGTH_SHORT).show()
        val runnable = Runnable {
            fixedTopRowDelayTestRunnable = null
            fixedTopRowDelayTestPlayer = AacAudioPlayer(this).apply {
                setSpeechListener(object : AacAudioPlayer.SpeechListener {
                    override fun onSpeechStarted() = Unit

                    override fun onSpeechCompleted() {
                        releaseFixedTopRowDelayTestPlayer()
                    }

                    override fun onSpeechCancelled() {
                        releaseFixedTopRowDelayTestPlayer()
                    }

                    override fun onSpeechError() {
                        releaseFixedTopRowDelayTestPlayer()
                    }
                })
                speakText(t("screen.settings.runtime.12b763f76c5b"), com.rehab2.settings.L10n.ui(this@SettingsActivity))
            }
        }
        if (delayMs <= 0L) {
            runnable.run()
        } else {
            fixedTopRowDelayTestRunnable = runnable
            fixedTopRowDelayTestHandler.postDelayed(runnable, delayMs)
        }
    }

    private fun testAudioDucking() {
        releaseAudioDuckingTestPlayer()
        audioDuckingTestPlayer = AacAudioPlayer(this).apply {
            setSpeechListener(object : AacAudioPlayer.SpeechListener {
                override fun onSpeechStarted() = Unit
                override fun onSpeechCompleted() {
                    releaseAudioDuckingTestPlayer()
                }

                override fun onSpeechCancelled() {
                    releaseAudioDuckingTestPlayer()
                }

                override fun onSpeechError() {
                    releaseAudioDuckingTestPlayer()
                }
            })
            speakText(t("screen.settings.runtime.aa74eb32b401"), com.rehab2.settings.L10n.ui(this@SettingsActivity))
        }
        Toast.makeText(this, t("screen.settings.runtime.4b2c65404a66"), Toast.LENGTH_SHORT).show()
    }

    private fun showAudioDiagnosticsDialog() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val events = readAudioDiagnosticEvents()
        val packageInfo = runCatching { packageManager.getPackageInfo(packageName, 0) }.getOrNull()
        val report = buildString {
            appendLine(t("screen.settings.audio.application"))
            appendLine("versionName: ${packageInfo?.versionName ?: "unknown"}")
            @Suppress("DEPRECATION")
            appendLine("versionCode: ${packageInfo?.versionCode ?: -1}")
            appendLine()
            appendLine(t("screen.settings.runtime.f29562e64f49"))
            appendLine("${t("screen.settings.audio.volume")}: ${audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)} / ${audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}")
            appendLine("${t("screen.settings.audio.language")}: ${prefs.getString(PREF_ACTIVE_SPEECH_LANGUAGE, "sl").orEmpty().ifBlank { "sl" }}")
            appendLine()
            appendLine(t("screen.settings.runtime.0376b7fd5b7e"))
            appendLine("${t("screen.settings.audio.aacClick")}: ${latestAudioEvent(events, "AAC click")}")
            appendLine("${t("screen.settings.audio.aacResolved")}: ${latestAudioEvent(events, "AAC resolved")}")
            appendLine("${t("screen.settings.audio.speechRequest")}: ${latestAudioEvent(events, "speakText called")}")
            appendLine("${t("screen.settings.audio.tts")}: ${latestAudioEvent(events, "TTS")}")
            appendLine("${t("screen.settings.audio.focus")}: ${latestAudioEvent(events, "audio focus request")}")
            appendLine("${t("screen.settings.audio.radioClick")}: ${latestAudioEvent(events, "RADIO tile click")}")
            appendLine("${t("screen.settings.audio.radioPlay")}: ${latestAudioEvent(events, "RADIO play request")}")
            appendLine("${t("screen.settings.audio.radioError")}: ${latestAudioEvent(events, "player error")}")
            appendLine()
            appendLine(t("screen.settings.runtime.41a0ee5b7e31"))
            if (events.isEmpty()) {
                appendLine(t("screen.settings.runtime.e5b22fb74ba2"))
            } else {
                events.forEach { event ->
                    appendLine("${formatAudioEventTime(event.timestamp)}  ${com.rehab2.settings.AudioDiagnosticText.render(event.text, com.rehab2.settings.L10n.ui(this@SettingsActivity))}")
                }
            }
        }

        AlertDialog.Builder(this)
            .setTitle(t("android.layout_activity_settings_btnaudiodiagnostics_text"))
            .setMessage(report + "\n\n" + com.rehab2.aac.SpeechPlaybackDiagnostic.formatted(this))
            .setPositiveButton(R.string.dialog_ok, null)
            .show()
    }

    private data class AudioDiagnosticEvent(
        val timestamp: Long,
        val text: String
    )

    private fun readAudioDiagnosticEvents(): List<AudioDiagnosticEvent> {
        val raw = com.rehab2.aac.TechnicalAudioPreferences.forPatient(this)
            .getString(KEY_AUDIO_EVENTS, "[]")
            .orEmpty()
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val text = item.optString("event").trim()
                if (text.isBlank()) continue
                add(AudioDiagnosticEvent(item.optLong("timestamp", 0L), text))
            }
        }
    }

    private fun latestAudioEvent(events: List<AudioDiagnosticEvent>, marker: String): String {
        return events.lastOrNull { it.text.contains(marker, ignoreCase = true) }?.let { com.rehab2.settings.AudioDiagnosticText.render(it.text, com.rehab2.settings.L10n.ui(this)) } ?: "—"
    }

    private fun formatAudioEventTime(timestamp: Long): String {
        if (timestamp <= 0L) return "--:--:--"
        return DateFormat.getTimeInstance(DateFormat.MEDIUM, com.rehab2.settings.L10n.locale(com.rehab2.settings.L10n.ui(this))).format(Date(timestamp))
    }

    private fun refreshStatusOrientationSection() {
        val settings = StatusOrientationSettings.load(this)
        val settingsPath = StatusOrientationSettings.settingsFile(this)?.absolutePath.orEmpty().ifBlank { t("screen.settings.runtime.f370f6dfe3d1") }
        switchStatusOrientationEnabled.setOnCheckedChangeListener(null)
        switchStatusOrientationGreeting.setOnCheckedChangeListener(null)
        switchStatusOrientationDate.setOnCheckedChangeListener(null)
        switchStatusOrientationTime.setOnCheckedChangeListener(null)
        switchStatusOrientationWeather.setOnCheckedChangeListener(null)
        switchStatusOrientationEnabled.isChecked = settings.enabled
        switchStatusOrientationGreeting.isChecked = settings.speakGreeting
        switchStatusOrientationDate.isChecked = settings.speakDate
        switchStatusOrientationTime.isChecked = settings.speakTime
        switchStatusOrientationWeather.isChecked = settings.speakWeather
        switchStatusOrientationGreeting.isEnabled = settings.enabled
        switchStatusOrientationDate.isEnabled = settings.enabled
        switchStatusOrientationTime.isEnabled = settings.enabled
        switchStatusOrientationWeather.isEnabled = settings.enabled && settings.weatherSourceUrl.isNotBlank()
        editStatusWeatherSourceName.setText(settings.editableSourceName())
        editStatusWeatherSourceName.hint = settings.sourceName(com.rehab2.settings.L10n.ui(this))
        editStatusWeatherSourceUrl.setText(settings.weatherSourceUrl)
        txtStatusOrientationStatus.text = if (settings.enabled) {
            t("screen.settings.runtime.cd2c7acfb139")
        } else {
            t("screen.settings.runtime.d64ebc0c5eed")
        }
        editStatusOrientationInfo.setText(
            buildString {
                appendLine(t("screen.settings.runtime.962a387a15f9"))
                appendLine(t("screen.settings.runtime.a6a79d3258dc", "p0" to (if (settings.speakGreeting) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")).toString()))
                appendLine(t("screen.settings.runtime.cf186ead20b2", "p0" to (if (settings.speakDate) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")).toString()))
                appendLine(t("screen.settings.runtime.822d8519e7df", "p0" to (if (settings.speakTime) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")).toString()))
                appendLine(t("screen.settings.runtime.5e8918bfc617", "p0" to (if (settings.speakWeather) t("screen.settings.runtime.65cd0f8c0324") else t("screen.settings.runtime.81752e310eec")).toString()))
                appendLine(t("screen.settings.runtime.e398cbeed222"))
                appendLine(t("screen.settings.runtime.2269d97a4f87"))
                append(t("screen.settings.runtime.009b11781cab", "p0" to (settingsPath).toString()))
            }
        )
        bindStatusOrientationSwitchListeners()
    }

    private fun bindStatusOrientationSwitchListeners() {
        switchStatusOrientationEnabled.setOnCheckedChangeListener { _, isChecked ->
            saveStatusOrientationSettings { current ->
                current.copy(enabled = isChecked)
            }
        }
        switchStatusOrientationGreeting.setOnCheckedChangeListener { _, isChecked ->
            saveStatusOrientationSettings { current ->
                current.copy(speakGreeting = isChecked)
            }
        }
        switchStatusOrientationDate.setOnCheckedChangeListener { _, isChecked ->
            saveStatusOrientationSettings { current ->
                current.copy(speakDate = isChecked)
            }
        }
        switchStatusOrientationTime.setOnCheckedChangeListener { _, isChecked ->
            saveStatusOrientationSettings { current ->
                current.copy(speakTime = isChecked)
            }
        }
        switchStatusOrientationWeather.setOnCheckedChangeListener { _, isChecked ->
            saveStatusOrientationSettings { current ->
                current.copy(speakWeather = isChecked && current.weatherSourceUrl.isNotBlank())
            }
        }
    }

    private fun saveStatusOrientationSettings(update: (StatusOrientationSettings) -> StatusOrientationSettings) {
        val current = StatusOrientationSettings.load(this)
        val saved = StatusOrientationSettings.save(
            this,
            update(current).copy(
                lastUpdatedAt = System.currentTimeMillis()
            )
        )
        if (!saved) {
            Toast.makeText(this, t("screen.settings.runtime.cc3ac60ac0b9"), Toast.LENGTH_SHORT).show()
        }
        refreshStatusOrientationSection()
    }

    private fun showStatusWeatherSourcePicker() {
        val sources = WeatherSource.PREDEFINED
        val labels = sources.map { source -> source.name }.toTypedArray()
        val currentName = StatusOrientationSettings.load(this).selectedWeatherSourceName
        val selectedIndex = sources.indexOfFirst { it.name == currentName }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.7e225238a112"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val selected = sources[which]
                StatusOrientationSettings.save(
                    this,
                    StatusOrientationSettings.load(this).copy(
                        selectedWeatherSourceName = selected.name,
                        sourceNameKind = "custom",
                        weatherSourceUrl = selected.url,
                        lastUpdatedAt = System.currentTimeMillis()
                    )
                )
                dialog.dismiss()
                refreshStatusOrientationSection()
            }
            .show()
    }

    private fun saveStatusWeatherSource() {
        val sourceName = editStatusWeatherSourceName.text?.toString().orEmpty().trim()
        val sourceUrl = editStatusWeatherSourceUrl.text?.toString().orEmpty().trim()
        val saved = StatusOrientationSettings.save(
            this,
            StatusOrientationSettings.load(this).copy(
                selectedWeatherSourceName = sourceName,
                sourceNameKind = if(sourceName.isNotBlank()) "custom" else if(sourceUrl.isBlank() || sourceUrl==StatusOrientationSettings.DEFAULT_WEATHER_SOURCE_URL) "default" else "manual",
                weatherSourceUrl = sourceUrl,
                speakWeather = sourceUrl.isNotBlank() && switchStatusOrientationWeather.isChecked,
                lastUpdatedAt = System.currentTimeMillis()
            )
        )
        if (!saved) {
            Toast.makeText(this, t("screen.settings.runtime.e9f9b2eca9c1"), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, t("screen.settings.runtime.e4461acdd743"), Toast.LENGTH_SHORT).show()
        }
        refreshStatusOrientationSection()
    }

    private fun bindAacEmailRecipientFields(loadSavedValues: Boolean) {
        val fields = listOf(
            findViewById<EditText>(R.id.editAiEmailRecipientOne),
            findViewById<EditText>(R.id.editAiEmailRecipientTwo),
            findViewById<EditText>(R.id.editAiEmailRecipientThree)
        )
        if (loadSavedValues) {
            fields.zip(AacEmailRecipients.load(this)).forEach { (field, address) ->
                field.setText(address)
            }
        }
        findViewById<Button>(R.id.btnSaveAiEmailRecipients).setOnClickListener {
            val addresses = fields.map { it.text.toString().trim() }
            var valid = true
            fields.zip(addresses).forEach { (field, address) ->
                val invalid = address.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(address).matches()
                field.error = if (invalid) getString(R.string.aac_email_invalid) else null
                if (invalid) valid = false
            }
            if (valid) {
                AacEmailRecipients.save(this, addresses)
                fields.zip(addresses).forEach { (field, address) -> field.setText(address) }
                Toast.makeText(this, R.string.aac_email_recipients_saved, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showFixedAnswerDisplayPicker(key: String, title: Int) {
        val displayPrefs = getSharedPreferences("aac_fixed_answer_display", MODE_PRIVATE)
        val values = listOf("both", "symbol", "text")
        val labels = arrayOf(
            getString(R.string.aac_fixed_answer_both),
            getString(R.string.aac_fixed_answer_symbol),
            getString(R.string.aac_fixed_answer_text)
        )
        val current = values.indexOf(displayPrefs.getString(key, null).orEmpty())
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                displayPrefs.edit().putString(key, values[which]).apply()
                dialog.dismiss()
            }
            .setNeutralButton(R.string.aac_fixed_answer_default) { _, _ ->
                displayPrefs.edit().remove(key).apply()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun refreshAacAssistSection() {
        val settings = AacAssistSettings.load(this)
        val contextSuggestionsReady = settings.enabled && settings.showSuggestions
        val stateLabel = if (contextSuggestionsReady) t("screen.settings.runtime.5bc438f19575") else t("screen.settings.runtime.81752e310eec")
        val settingsPath = AacAssistSettings.settingsFile(this)?.absolutePath.orEmpty().ifBlank { t("screen.settings.runtime.f370f6dfe3d1") }
        switchAacAssistShowSuggestions.setOnCheckedChangeListener(null)
        switchAacAssistShowSuggestions.isChecked = contextSuggestionsReady
        txtAacAssistStatus.text = t("android.layout_activity_settings_txtaacassiststatus_text")
        editAacAssistInfo.setText(
            buildString {
                appendLine(t("screen.settings.runtime.b58b4067459c"))
                appendLine(t("screen.settings.runtime.8c1b9a8f4574", "p0" to (stateLabel).toString()))
                appendLine(t("screen.settings.runtime.69ad4467a6aa", "p0" to if(settings.mode==AacKeywordListenerSettings.MODE_OFF)t("value.off") else settings.mode))
                appendLine(t("screen.settings.runtime.c7de32adfe90", "p0" to (if (settings.showSuggestions) t("screen.settings.runtime.41a556b38313") else t("screen.settings.runtime.d539cd97ca1a")).toString()))
                appendLine(t("screen.settings.runtime.e5ed4f74b653", "p0" to (if (contextSuggestionsReady) t("screen.settings.runtime.5bc438f19575") else t("screen.settings.runtime.566121dd1a12")).toString()))
                appendLine(t("screen.settings.runtime.33076ed7d94e"))
                appendLine(t("screen.settings.runtime.760c21fed78e"))
                appendLine(t("screen.settings.runtime.c1552db14cf0"))
                append(t("screen.settings.runtime.009b11781cab", "p0" to (settingsPath).toString()))
            }
        )
        bindAacAssistSwitchListeners()
    }

    private fun bindAacAssistSwitchListeners() {
        switchAacAssistShowSuggestions.setOnCheckedChangeListener { _, isChecked ->
            val current = AacAssistSettings.load(this)
            val saved = AacAssistSettings.save(
                this,
                current.copy(
                    enabled = isChecked,
                    mode = if (isChecked) AacAssistSettings.MODE_TEST else AacAssistSettings.MODE_OFF,
                    showSuggestions = isChecked,
                    allowMicrophone = false,
                    allowNetwork = false,
                    lastUpdatedAt = System.currentTimeMillis()
                )
            )
            if (!saved) {
                Toast.makeText(this, t("screen.settings.runtime.f4271a14c2dc"), Toast.LENGTH_SHORT).show()
            }
            refreshAacAssistSection()
        }
    }

    private fun refreshKeywordListenerSection() {
        val settings = AacKeywordListenerSettings.load(this)
        val settingsPath = AacKeywordListenerSettings.settingsFile(this)?.absolutePath.orEmpty().ifBlank { t("screen.settings.runtime.f370f6dfe3d1") }
        txtKeywordListenerStatus.text = t("screen.settings.runtime.35daf8fcae4b")
        editKeywordListenerInfo.setText(
            buildString {
                appendLine(t("screen.settings.runtime.546ca5ea1c5d"))
                appendLine(t("screen.settings.runtime.1a8114002543", "p0" to com.rehab2.aac.LiveCapture.status.render(this@SettingsActivity)))
                appendLine(t("screen.settings.runtime.8c1b9a8f4574", "p0" to (if (settings.enabled) t("screen.settings.runtime.5bc438f19575") else t("screen.settings.runtime.81752e310eec")).toString()))
                appendLine(t("screen.settings.runtime.69ad4467a6aa", "p0" to (settings.mode).toString()))
                appendLine(t("screen.settings.runtime.33076ed7d94e"))
                appendLine(t("screen.settings.runtime.abb50421eff8"))
                appendLine(t("screen.settings.runtime.760c21fed78e"))
                appendLine(t("screen.settings.keywordOriginals","language" to com.rehab2.settings.L10n.languageName(settings.language,com.rehab2.settings.L10n.ui(this@SettingsActivity)),"words" to settings.keywords.joinToString(", ")))
                append(t("screen.settings.runtime.009b11781cab", "p0" to (settingsPath).toString()))
            }
        )
    }

    private fun runKeywordMatcherTest() {
        val input = editKeywordMatcherInput.text?.toString().orEmpty().trim()
        if (input.isBlank()) {
            txtKeywordMatcherResult.text = t("android.layout_activity_settings_txtkeywordmatcherresult_text")
            return
        }

        val matches = AacKeywordMatcher.matchToAacItems(input)
        txtKeywordMatcherResult.text = if (matches.isEmpty()) {
            t("screen.settings.runtime.ce4f3d866866")
        } else {
            formatKeywordMatcherResults(matches)
        }
    }

    private fun formatKeywordMatcherResults(itemIds: List<String>): String {
        val labelsById = AacLocalJsonLoader.loadItems(this, AacStarterContentV1.items())
            .associate { item -> item.id to com.rehab2.aac.AacLocalizedTextResolver.resolveLabel(item, com.rehab2.settings.L10n.ui(this)).trim() }
        return itemIds.joinToString(separator = "\n") { itemId ->
            val label = labelsById[itemId].orEmpty()
            if (label.isBlank()) itemId else "$label ($itemId)"
        }
    }

    private fun refreshAiObservationSection() {
        txtAiObservationStatus.text = t("screen.settings.runtime.98a7bb36fb07")
        editAiObservationInfo.setText(t("screen.settings.runtime.a2ee92df67d0") +
            t("screen.settings.runtime.83a649447939"))
    }

    private fun pendingSpeechConfig(): AacSpeechApiConfig {
        val service = AacSpeechApiConfig.read(this)
        val key = editSpeechApiKey.text?.toString().orEmpty().trim().ifBlank { service.apiKey }
        return service.copy(enabled = key.isNotBlank(), apiKey = key,
            baseUrl = editSpeechApiBaseUrl.text?.toString().orEmpty().trim(),
            model = editSpeechApiModel.text?.toString().orEmpty().trim(),
            voiceId = editSpeechApiVoice.text?.toString().orEmpty().trim(), speed = selectedSpeechSpeed())
    }

    private fun saveSpeechApiSettings(showSavedToast: Boolean): Boolean {
        val owner = com.rehab2.aac.AacPatientImages.store(this).currentPatientId()
        val selected = pendingSpeechConfig()
        if (selected.voiceId !in com.rehab2.aac.AacPatientVoiceSettings.voices) return false
        val previous = AacSpeechApiConfig.read(this)
        // Credentials remain device-local; voice/rate belong to the active patient.
        // Saving an offline speech preference never requires a provider credential.
        val serviceChanged = selected.apiKey != previous.apiKey || selected.baseUrl != previous.baseUrl || selected.model != previous.model
        if (serviceChanged && !AacSpeechApiConfig.saveOpenAiConfig(this, selected.apiKey, selected.enabled,
                selected.baseUrl, selected.model, previous.voiceId, previous.responseFormat, previous.speed)) {
            Toast.makeText(this, t("speech.saveFailed"), Toast.LENGTH_LONG).show(); return false
        }
        val saved = runCatching { com.rehab2.aac.AacPatientVoiceSettings.saveSelection(this, owner, false, selected.voiceId, selected.normalizedSpeed()) }.getOrDefault(false)
        refreshSpeechApiSection()
        if (showSavedToast || !saved) Toast.makeText(this, t(if(saved) "screen.settings.runtime.b9ce523f4f64" else "speech.saveFailed"), Toast.LENGTH_LONG).show()
        return saved
    }

    private fun testSpeechApi() {
        com.rehab2.aac.SpeechPreferencesDialog.show(this, false, pendingSpeechConfig()) {
            editSpeechApiVoice.setText(com.rehab2.aac.AacPatientVoiceSettings.voice(this, false))
            editSpeechApiSpeed.setText(formatSpeechSpeedLabel(com.rehab2.aac.AacPatientVoiceSettings.speed(this)))
        }
    }

    private fun openSpeechApiKeyImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "application/json", "application/octet-stream"))
        }
        startActivityForResult(intent, REQUEST_IMPORT_SPEECH_API_KEY)
    }

    private fun showSpeechVoicePicker() {
        val current = editSpeechApiVoice.text?.toString().orEmpty()
        val selectedIndex = SPEECH_VOICE_OPTIONS.indexOf(current).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.b4aa7d98befd"))
            .setSingleChoiceItems(SPEECH_VOICE_OPTIONS, selectedIndex) { dialog, which ->
                editSpeechApiVoice.setText(SPEECH_VOICE_OPTIONS[which])
                dialog.dismiss()
            }
            .show()
    }

    private fun showPersistentTopRowCountPicker() {
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.abd2c413eba3"))
            .setMessage(getPersistentTopRowItemIds().joinToString(" | ") { persistentTopRowLabel(it) })
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showAacGridSizePicker() {
        val currentGridSize = getAacGridSize()
        val labels = AAC_GRID_SIZE_OPTIONS.map { "$it x $it" }.toTypedArray()
        val selectedIndex = AAC_GRID_SIZE_OPTIONS
            .indexOf(currentGridSize)
            .coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.cd17774d0f7d"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val gridSize = AAC_GRID_SIZE_OPTIONS[which]
                val normalizedTopRowCount = normalizePersistentTopRowCount(getPersistentTopRowCount(), gridSize)
                prefs.edit()
                    .putInt(PREF_AAC_GRID_SIZE, gridSize)
                    .putInt(PREF_AAC_PERSISTENT_TOP_ROW_COUNT, normalizedTopRowCount)
                    .apply()
                refreshAacGridSizeSection()
                refreshPersistentTopRowSection()
                dialog.dismiss()
            }
            .show()
    }

    private fun showSpeechSpeedPicker() {
        val currentSpeed = selectedSpeechSpeed()
        val selectedIndex = SPEECH_SPEED_OPTIONS
            .indexOfFirst { (_, value) -> value == currentSpeed }
            .takeIf { it >= 0 } ?: 1
        val labels = SPEECH_SPEED_OPTIONS.map { formatSpeechSpeedLabel(it.second) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.af40158c9415"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                editSpeechApiSpeed.setText(formatSpeechSpeedLabel(SPEECH_SPEED_OPTIONS[which].second))
                dialog.dismiss()
            }
            .show()
    }

    private fun showMainIconDelayPicker() {
        val settings = AacSpeechTimingSettings.read(this)
        val labels = MAIN_ICON_DELAY_OPTIONS.map { measure(it.second, "ms") }.toTypedArray()
        val selectedIndex = MAIN_ICON_DELAY_OPTIONS
            .indexOfFirst { it.second == settings.mainIconSpeakDelayMs }
        AlertDialog.Builder(this)
            .setTitle(t("android.layout_activity_settings_editsingleicondelay_hint"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val delayMs = MAIN_ICON_DELAY_OPTIONS[which].second
                prefs.edit()
                    .putLong(AacSpeechTimingSettings.PREF_MAIN_ICON_SPEAK_DELAY_MS, delayMs)
                    .apply()
                refreshSpeechTimingSection()
                dialog.dismiss()
            }
            .show()
    }

    private fun showFixedTopRowDelayPicker() {
        val settings = AacSpeechTimingSettings.read(this)
        val labels = FIXED_TOP_ROW_DELAY_OPTIONS.map { measure(it.second, "ms") }.toTypedArray()
        val selectedIndex = FIXED_TOP_ROW_DELAY_OPTIONS
            .indexOfFirst { it.second == settings.fixedTopRowSpeakDelayMs }
            .coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(t("android.layout_activity_settings_editfixedtoprowdelay_hint"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val delayMs = FIXED_TOP_ROW_DELAY_OPTIONS[which].second
                prefs.edit()
                    .putLong(AacSpeechTimingSettings.PREF_FIXED_TOP_ROW_SPEAK_DELAY_MS, delayMs)
                    .apply()
                refreshSpeechTimingSection()
                dialog.dismiss()
            }
            .show()
    }

    private fun showSubIconDelayPicker() {
        val settings = AacSpeechTimingSettings.read(this)
        val labels = SUB_ICON_DELAY_OPTIONS.map { measure(it.second, "ms") }.toTypedArray()
        val selectedIndex = SUB_ICON_DELAY_OPTIONS
            .indexOfFirst { it.second == settings.subIconSpeakDelayMs }
            .coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(t("android.layout_activity_settings_editsubicondelay_hint"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val delayMs = SUB_ICON_DELAY_OPTIONS[which].second
                prefs.edit()
                    .putLong(AacSpeechTimingSettings.PREF_SUB_ICON_SPEAK_DELAY_MS, delayMs)
                    .putLong(AacSpeechTimingSettings.PREF_SINGLE_ICON_SPEAK_DELAY_MS, delayMs)
                    .apply()
                refreshSpeechTimingSection()
                dialog.dismiss()
            }
            .show()
    }

    private fun showPatientGenderPicker() {
        val options = arrayOf(patientGenderLabel(PatientProfileSettings.GENDER_FEMALE), patientGenderLabel(PatientProfileSettings.GENDER_MALE))
        val currentGender = selectedPatientGender
        val selectedIndex = if (currentGender == PatientProfileSettings.GENDER_MALE) 1 else 0
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.850a2190ee33"))
            .setSingleChoiceItems(options, selectedIndex) { dialog, which ->
                selectedPatientGender = if(which == 1) PatientProfileSettings.GENDER_MALE else PatientProfileSettings.GENDER_FEMALE
                editPatientGender.setText(options[which])
                dialog.dismiss()
            }
            .show()
    }

    private fun showAutoSentenceDelayPicker() {
        val settings = AacSpeechTimingSettings.read(this)
        val labels = AUTO_SENTENCE_DELAY_OPTIONS.map { option -> option.second?.let { measure(it, "ms") } ?: t("ui.off") }.toTypedArray()
        val selectedIndex = if (!settings.autoSpeakSentenceEnabled) {
            0
        } else {
            AUTO_SENTENCE_DELAY_OPTIONS
                .indexOfFirst { it.second == settings.autoSpeakSentenceDelayMs }
                .coerceAtLeast(4)
        }
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.1f8e5d9320a1"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val delayMs = AUTO_SENTENCE_DELAY_OPTIONS[which].second
                prefs.edit().apply {
                    putBoolean(
                        AacSpeechTimingSettings.PREF_AUTO_SPEAK_SENTENCE_ENABLED,
                        delayMs != null
                    )
                    if (delayMs != null) {
                        putLong(AacSpeechTimingSettings.PREF_AUTO_SPEAK_SENTENCE_DELAY_MS, delayMs)
                    }
                }.apply()
                refreshSpeechTimingSection()
                dialog.dismiss()
            }
            .show()
    }

    private fun showPartialSentenceAutoReturnDelayPicker() {
        val settings = AacSpeechTimingSettings.read(this)
        val labels = PARTIAL_SENTENCE_AUTO_RETURN_OPTIONS.map { measure(it.second / 1000L, "s") }.toTypedArray()
        val selectedIndex = PARTIAL_SENTENCE_AUTO_RETURN_OPTIONS
            .indexOfFirst { it.second == settings.partialSentenceAutoReturnMs }
            .coerceAtLeast(1)
        AlertDialog.Builder(this)
            .setTitle(t("android.layout_activity_settings_switchpartialsentenceautoreturn_text"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val delayMs = PARTIAL_SENTENCE_AUTO_RETURN_OPTIONS[which].second
                prefs.edit()
                    .putLong(AacSpeechTimingSettings.PREF_PARTIAL_SENTENCE_AUTO_RETURN_MS, delayMs)
                    .apply()
                refreshSpeechTimingSection()
                dialog.dismiss()
            }
            .show()
    }

    private fun showVoiceAssistantQuestionDelayPicker() {
        val labels = VOICE_ASSISTANT_QUESTION_DELAY_OPTIONS.map { measure(it.second, "ms") }.toTypedArray()
        val selectedIndex = VOICE_ASSISTANT_QUESTION_DELAY_OPTIONS
            .indexOfFirst { it.second == voiceAssistantQuestionDelayMs() }
            .coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(t("android.layout_activity_settings_editvoiceassistantquestiondelay_hint"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                val delayMs = VOICE_ASSISTANT_QUESTION_DELAY_OPTIONS[which].second
                prefs.edit()
                    .putLong(PREF_VOICE_ASSISTANT_QUESTION_DELAY_MS, delayMs)
                    .apply()
                refreshSpeechTimingSection()
                dialog.dismiss()
            }
            .show()
    }

    private fun voiceAssistantQuestionDelayMs(): Long {
        val storedDelay = prefs.getLong(
            PREF_VOICE_ASSISTANT_QUESTION_DELAY_MS,
            DEFAULT_VOICE_ASSISTANT_QUESTION_DELAY_MS
        )
        return VOICE_ASSISTANT_QUESTION_DELAY_OPTIONS
            .map { it.second }
            .firstOrNull { it == storedDelay }
            ?: DEFAULT_VOICE_ASSISTANT_QUESTION_DELAY_MS
    }

    private fun showAacProfilePicker() {
        val options = AacProfileStore.loadProfilesFromStorage(this)
        val labels = options.map { it.localizedName(com.rehab2.settings.L10n.ui(this)) }.toTypedArray()
        val current = AacProfileStore.getActiveAacProfile(this)
        val selectedIndex = options.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.c88a389c0235"))
            .setSingleChoiceItems(labels, selectedIndex) { dialog, which ->
                prefs.edit()
                    .putString(AacProfileStore.PREF_ACTIVE_PROFILE_ID, options[which].id)
                    .apply()
                AacProfileStore.applyProfileDefaultsIfNeeded(this)
                refreshGuidedFollowUpSection()
                refreshAacCommunicationContextSection()
                refreshVendingCodesSection()
                dialog.dismiss()
            }
            .show()
    }

    private fun showVendingCodePicker() {
        val location = AacVendingScenario.activeLocation(this)
        val editableItems = location.machines.flatMap { machine ->
            AacVendingScenario.productsForMachine(machine.id).map { product ->
                machine to product
            }
        }
        val labels = editableItems.map { (machine, product) ->
            val code = machine.codes[product.itemId].orEmpty().ifBlank { t("screen.settings.runtime.ac3321f6e93d") }
            "${AacVendingScenario.machineLabel(machine,com.rehab2.settings.L10n.ui(this@SettingsActivity))} – ${AacVendingScenario.productLabel(product,com.rehab2.settings.L10n.ui(this@SettingsActivity))}: $code"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.7290442e91aa"))
            .setItems(labels) { _, which ->
                val (machine, product) = editableItems[which]
                showVendingCodeEditor(machine, product)
            }
            .show()
    }

    private fun showVendingCodeEditor(
        machine: AacVendingScenario.Machine,
        product: AacVendingScenario.Product
    ) {
        val currentCode = machine.codes[product.itemId].orEmpty()
        val input = EditText(this).apply {
            setText(currentCode)
            hint = t("screen.settings.runtime.04c5cb281561")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setSelectAllOnFocus(true)
            setPadding(40, 24, 40, 24)
        }
        AlertDialog.Builder(this)
            .setTitle("${AacVendingScenario.machineLabel(machine,com.rehab2.settings.L10n.ui(this@SettingsActivity))} – ${AacVendingScenario.productLabel(product,com.rehab2.settings.L10n.ui(this@SettingsActivity))}")
            .setView(input)
            .setPositiveButton(t("screen.settings.runtime.f5c38d4466d3")) { _, _ ->
                val saved = AacVendingScenario.saveCode(
                    this,
                    machine.id,
                    product.itemId,
                    input.text?.toString().orEmpty()
                )
                refreshVendingCodesSection()
                Toast.makeText(
                    this,
                    if (saved) t("screen.settings.runtime.5effde446675") else t("screen.settings.runtime.95366c5f4164"),
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton(t("screen.settings.runtime.c516106b8488"), null)
            .show()
    }

    private fun bindSpeechTimingSwitchListeners() {
        switchSingleIconSpeech.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacSpeechTimingSettings.PREF_SPEAK_SINGLE_ICON_ENABLED, isChecked)
                .apply()
            refreshSpeechTimingSection()
        }
        switchFastCompositionSkipLastIcon.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacSpeechTimingSettings.PREF_FAST_COMPOSITION_SKIP_LAST_ICON_ENABLED, isChecked)
                .apply()
            refreshSpeechTimingSection()
        }
        switchAutoSentenceSpeech.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacSpeechTimingSettings.PREF_AUTO_SPEAK_SENTENCE_ENABLED, isChecked)
                .apply()
            refreshSpeechTimingSection()
        }
        switchReturnToRootAfterSentence.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacSpeechTimingSettings.PREF_RETURN_TO_ROOT_AFTER_SENTENCE_ENABLED, isChecked)
                .apply()
            refreshSpeechTimingSection()
        }
        switchClearSentenceAfterSentence.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacSpeechTimingSettings.PREF_CLEAR_SENTENCE_AFTER_SENTENCE_ENABLED, isChecked)
                .apply()
            refreshSpeechTimingSection()
        }
        switchPartialSentenceAutoReturn.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacSpeechTimingSettings.PREF_PARTIAL_SENTENCE_AUTO_RETURN_ENABLED, isChecked)
                .apply()
            refreshSpeechTimingSection()
        }
    }

    private fun bindPersistentTopRowSwitchListener() {
        switchPersistentTopRowEnabled.setOnCheckedChangeListener(null)
    }

    private fun bindPainScopeSwitchListener() {
        switchPainExtendedVersionEnabled.setOnCheckedChangeListener { _, isChecked ->
            getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AAC_PAIN_EXTENDED_VERSION_ENABLED, isChecked)
                .apply()
            refreshPainScopeSection()
            Toast.makeText(this, t("screen.settings.runtime.81510e308579"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun bindGuidedFollowUpSwitchListeners() {
        switchGuidedFollowUpEnabled.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacGuidedFollowUpSettings.PREF_GUIDED_FOLLOW_UP_ENABLED, isChecked)
                .apply()
            refreshGuidedFollowUpSection()
        }
        switchVendingNumberDisplayEnabled.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacGuidedFollowUpSettings.PREF_VENDING_NUMBER_DISPLAY_ENABLED, isChecked)
                .apply()
            refreshGuidedFollowUpSection()
        }
        switchSpeakDigitsSeparatelyEnabled.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacGuidedFollowUpSettings.PREF_SPEAK_DIGITS_SEPARATELY_ENABLED, isChecked)
                .apply()
            refreshGuidedFollowUpSection()
        }
    }

    private fun bindAacCommunicationContextSwitchListener() {
        switchRealWorldHelpersEnabled.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit()
                .putBoolean(AacCommunicationContextPrefs.PREF_AAC_REAL_WORLD_HELPERS_ENABLED, isChecked)
                .apply()
            refreshAacCommunicationContextSection()
        }
    }

    private fun aacCommunicationContextLabel(contextMode: AacCommunicationContext): String {
        return when (contextMode) {
            AacCommunicationContext.NORMAL_COMMUNICATION -> t("screen.settings.runtime.08317e670128")
            AacCommunicationContext.VIDEO_CALL_COMMUNICATION -> t("screen.settings.runtime.145bd80fa294")
            AacCommunicationContext.REAL_WORLD_ASSISTANT -> t("screen.settings.runtime.2e1785dd655b")
        }
    }

    private fun importSpeechApiKey(uri: Uri) {
        val raw = try {
            contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            }.orEmpty()
        } catch (_: Exception) {
            Toast.makeText(this, t("screen.settings.runtime.f62a1cedb0c9"), Toast.LENGTH_SHORT).show()
            return
        }

        val importedKey = parseImportedApiKey(raw)
        if (importedKey.isBlank()) {
            Toast.makeText(this, t("screen.settings.runtime.7a03ffdf7105"), Toast.LENGTH_SHORT).show()
            return
        }

        editSpeechApiKey.setText(importedKey)
        saveSpeechApiSettings(showSavedToast = true)
    }

    private fun parseImportedApiKey(raw: String): String {
        return raw.replace("\uFEFF", "")
            .replace("\r", "\n")
            .lines()
            .map { it.trim().trim(',', '"', '\'') }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .firstNotNullOfOrNull { line ->
                val value = valueAfterSeparator(line)
                when {
                    line.contains("apiKey", ignoreCase = true) -> value
                    line.contains("api_key", ignoreCase = true) -> value
                    line.contains("key", ignoreCase = true) -> value
                    line.contains("token", ignoreCase = true) -> value
                    line.startsWith("Bearer ", ignoreCase = true) -> line.removePrefix("Bearer ").trim()
                    !line.startsWith("http", ignoreCase = true) && line.length >= 12 -> line
                    else -> null
                }
            }.orEmpty()
    }

    private fun valueAfterSeparator(line: String): String {
        val cleaned = line.trim().trim(',', '"', '\'')
        val separatorIndex = listOf(cleaned.indexOf('='), cleaned.indexOf(':'))
            .filter { it >= 0 }
            .minOrNull()
        val value = if (separatorIndex != null && !cleaned.startsWith("http", ignoreCase = true)) {
            cleaned.substring(separatorIndex + 1)
        } else {
            cleaned
        }
        return value.trim()
            .trim(',', '"', '\'')
            .removePrefix("Bearer ")
            .trim()
    }

    private fun maskApiKey(apiKey: String): String {
        val trimmed = apiKey.trim()
        return if (trimmed.length <= 4) "****" else "****${trimmed.takeLast(4)}"
    }

    private fun selectedSpeechSpeed(): Double {
        val current = editSpeechApiSpeed.text?.toString().orEmpty()
        return SPEECH_SPEED_OPTIONS.firstOrNull { (label, value) -> label == current || formatSpeechSpeedLabel(value) == current }?.second
            ?: com.rehab2.settings.L10n.parseNumber(current, com.rehab2.settings.L10n.ui(this))
            ?: AacSpeechApiConfig.DEFAULT_SPEED
    }

    private fun formatSpeechSpeedLabel(speed: Double): String {
        val normalized = String.format(Locale.ROOT, "%.2f", speed.coerceIn(0.25, 4.0)).toDouble()
        val value = com.rehab2.settings.L10n.number(normalized, com.rehab2.settings.L10n.ui(this))
        val index = SPEECH_SPEED_OPTIONS.indexOfFirst { it.second == normalized }
        return if(index >= 0) t("screen.settings.speed.$index", "value" to value) else value
    }

    private fun getPersistentTopRowCount(): Int {
        val gridSize = getAacGridSize()
        return prefs.getInt(
            PREF_AAC_PERSISTENT_TOP_ROW_COUNT,
            DEFAULT_AAC_PERSISTENT_TOP_ROW_COUNT
        ).let { normalizePersistentTopRowCount(it, gridSize) }
    }

    private fun getPersistentTopRowItemIds(): List<String> = AacFixedTopRow.rowIds(getAacGridSize())

    private val auditStarterById by lazy { AacStarterContentV1.items().associateBy { it.id } }
    private fun auditContentLabel(id: String, original: String): String {
        val item = auditStarterById[id] ?: return original
        return com.rehab2.aac.AacLocalizedTextResolver.resolveLabel(item, com.rehab2.settings.L10n.ui(this)).ifBlank { original }
    }

    private fun persistentTopRowLabel(itemId: String): String {
        return when (itemId) {
            "no" -> t("screen.settings.runtime.d539cd97ca1a")
            "yes" -> t("screen.settings.runtime.41a556b38313")
            "dont_understand", "no_understand" -> t("screen.settings.runtime.4cd97f80c65c")
            "thank_you" -> t("screen.settings.runtime.a854780ea816")
            "sorry" -> t("screen.settings.runtime.613a309d8d77")
            "help" -> t("screen.settings.runtime.a60d5e57df3d")
            "pain" -> t("screen.settings.runtime.a927c263f9f4")
            "stop" -> t("screen.settings.runtime.04dedf8afeb8")
            "wc" -> "WC"
            else -> itemId.uppercase(Locale.ROOT)
        }
    }

    private fun getAacGridSize(): Int {
        return normalizeAacGridSize(prefs.getInt(PREF_AAC_GRID_SIZE, DEFAULT_AAC_GRID_SIZE))
    }

    private fun normalizeAacGridSize(value: Int): Int {
        return when (value) {
            3, 4, 5, 6 -> value
            else -> DEFAULT_AAC_GRID_SIZE
        }
    }

    private fun normalizePersistentTopRowCount(value: Int, gridSize: Int): Int {
        return normalizeAacGridSize(gridSize)
    }

    private fun createSampleAacPack() {
        val result = AacSampleContentCreator.createIfMissing(this)
        val message = when {
            result.failed -> t("screen.settings.runtime.cd7eaaaf3d22")
            result.createdFiles.isNotEmpty() && result.skippedFiles.isEmpty() ->
                t("screen.settings.runtime.2ac0f1bfc172")
            result.createdFiles.isNotEmpty() ->
                t("screen.settings.runtime.c579c13735e2")
            result.skippedFiles.isNotEmpty() ->
                t("screen.settings.runtime.02d9e4b11532")
            else ->
                t("screen.settings.runtime.ad0ddcdf17e9")
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showAacContentDiagnostics() {
        val report = AacContentDiagnostics.inspect(this)
        val message = buildAacDiagnosticsMessage(report)

        AlertDialog.Builder(this)
            .setTitle(t("screen.settings.runtime.fcba11796673"))
            .setMessage(message)
            .setPositiveButton(t("screen.settings.runtime.d1759f8ce24c"), null)
            .show()
    }

    // Faza 1: terapevtu razumljivo poročilo o lokalnem AAC paketu.
    // Brez Android terminologije, brez razvijalskih napak (npr. JSONException).
    private fun buildAacDiagnosticsMessage(report: AacContentDiagnostics.Report): String {
        if (report.storageUnavailable) {
            return t("screen.settings.runtime.7acc4ef45c24") +
                t("screen.settings.runtime.3602c2c9a4a3")
        }

        return buildString {
            append(t("screen.settings.runtime.549f23e929fe"))
            append(aacSeverityLabel(report.severity))
            append("\n\n")

            if (report.severity == AacContentDiagnostics.Severity.NO_PACKAGE) {
                append(t("screen.settings.runtime.73076578936d"))
                append(t("screen.settings.runtime.297ea98fe2dd"))
            }

            append(t("screen.settings.runtime.4647a03c8907"))
            when (report.itemsJsonState) {
                AacContentDiagnostics.JsonState.OK ->
                    append(t("screen.settings.runtime.e198db6fea47", "p0" to (report.itemCount).toString()))
                AacContentDiagnostics.JsonState.MISSING ->
                    append(t("screen.settings.runtime.aa79cdadcd61"))
                AacContentDiagnostics.JsonState.CORRUPT ->
                    append(t("screen.settings.runtime.b0974979a6df"))
            }
            append("\n")

            append(t("screen.settings.runtime.cbea4e63a3a5"))
            if (report.validProfileCount > 0) {
                append(t("screen.settings.runtime.6aea0a1e0fdc", "p0" to (report.validProfileCount).toString()))
                append(report.validProfileFileNames.joinToString("\n") { "- ${profileDisplayName(it)}" })
                append("\n")
            } else {
                append(t("screen.settings.runtime.fe02cbab9dfc"))
            }
            if (report.corruptProfileFileNames.isNotEmpty()) {
                append(t("screen.settings.runtime.93aee7017801"))
                append(report.corruptProfileFileNames.joinToString("\n") { "- ${profileDisplayName(it)}" })
                append("\n")
            }
            append("\n")

            append(t("screen.settings.runtime.d8557992be19"))
            append(t("screen.settings.runtime.2dd7ffeaee59", "p0" to (report.customIconFileCount).toString()))
            append(t("screen.settings.runtime.64abb1efedff", "p0" to (report.socaIconFileCount).toString()))
            append(t("screen.settings.runtime.8b990548076c", "p0" to (report.arasaacIconFileCount).toString()))
            when {
                report.iconCheckSkipped ->
                    append(t("screen.settings.runtime.9b5067e89d4a") +
                        t("screen.settings.runtime.69bb6da73a17"))
                report.missingIconPaths.isEmpty() ->
                    append(t("screen.settings.runtime.a04b6c68808a"))
                else -> {
                    append(t("screen.settings.runtime.b948deb8309d", "p0" to (report.missingIconPaths.size).toString()))
                    val shown = report.missingIconPaths.take(MAX_MISSING_ICONS_SHOWN)
                    append(shown.joinToString("\n") { "- $it" })
                    append("\n")
                    val remaining = report.missingIconPaths.size - shown.size
                    if (remaining > 0) {
                        append(t("screen.settings.runtime.13ba5bfeff71", "p0" to (remaining).toString()))
                    }
                }
            }
            append("\n")

            if (report.packageTotalBytes > 0L) {
                append(t("screen.settings.runtime.24525db92e89"))
                append(t("screen.settings.runtime.b90792f2bbe4", "p0" to (formatPackageSize(report.packageTotalBytes)).toString()))
                if (report.packageLastModified > 0L) {
                    append(t("screen.settings.runtime.caf8e850532e", "p0" to (formatPackageDate(report.packageLastModified)).toString()))
                }
                append("\n")
            }

            append(t("screen.settings.runtime.c69d62092d60"))
            append(t("screen.settings.runtime.ded0fc926974"))
            append(t("screen.settings.runtime.aac2bc5cd35f"))
        }.trimEnd()
    }

    private fun aacSeverityLabel(severity: AacContentDiagnostics.Severity): String {
        return when (severity) {
            AacContentDiagnostics.Severity.OK -> t("screen.settings.runtime.905073f2e437")
            AacContentDiagnostics.Severity.WARNING -> t("screen.settings.runtime.59eb7568a825")
            AacContentDiagnostics.Severity.ERROR -> t("screen.settings.runtime.6d89bfbe1e21")
            AacContentDiagnostics.Severity.NO_PACKAGE -> t("screen.settings.runtime.9d5c5d805ad9")
        }
    }

    // Iz imena datoteke (npr. "dom.json") naredi berljiv naziv ("DOM").
    private fun profileDisplayName(fileName: String): String {
        return fileName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .trim()
            .uppercase(Locale.ROOT)
            .ifBlank { fileName }
    }

    private fun formatPackageSize(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L -> measure(bytes / (1024.0 * 1024.0), "MiB")
            bytes >= 1024L -> measure(bytes / 1024.0, "KiB")
            else -> measure(bytes, "B")
        }
    }

    private fun formatPackageDate(epochMs: Long): String {
        return com.rehab2.settings.L10n.date(epochMs, com.rehab2.settings.L10n.ui(this))
    }

    private fun releaseSpeechApiTestPlayer() {
        speechApiTestPlayer?.release()
        speechApiTestPlayer = null
    }

    private fun releaseAudioDuckingTestPlayer() {
        audioDuckingTestPlayer?.setSpeechListener(null)
        audioDuckingTestPlayer?.release()
        audioDuckingTestPlayer = null
    }

    private fun releaseSpeechLoudnessTestPlayer() {
        speechLoudnessTestPlayer?.setSpeechListener(null)
        speechLoudnessTestPlayer?.release()
        speechLoudnessTestPlayer = null
    }

    private fun releaseFixedTopRowDelayTestPlayer() {
        fixedTopRowDelayTestRunnable?.let(fixedTopRowDelayTestHandler::removeCallbacks)
        fixedTopRowDelayTestRunnable = null
        fixedTopRowDelayTestPlayer?.setSpeechListener(null)
        fixedTopRowDelayTestPlayer?.release()
        fixedTopRowDelayTestPlayer = null
    }

    private fun updateModeButtonStyles(powerMode: String) {
        val activeColor = 0xFF3AAE63.toInt()
        val inactiveColor = 0xFF3A3F45.toInt()

        btnPowerOff.backgroundTintList =
            ColorStateList.valueOf(if (powerMode == POWER_MODE_ALWAYS_ON) activeColor else inactiveColor)
        btnPowerWarning.backgroundTintList =
            ColorStateList.valueOf(if (powerMode == POWER_MODE_BATTERY_SAVER) activeColor else inactiveColor)
        btnPowerSleep.backgroundTintList =
            ColorStateList.valueOf(if (powerMode == POWER_MODE_POWER_SLEEP) activeColor else inactiveColor)
    }

    private fun buildPowerStatus(powerMode: String): String {
        val selectedModeText = getString(R.string.power_selected_mode_format, powerModeLabel(powerMode))
        val descriptionText = powerModeDescription(powerMode)

        val powerSourceText = if (latestPluggedIn) {
            getString(R.string.power_status_plugged)
        } else {
            getString(R.string.power_status_on_battery)
        }
        return "$selectedModeText\n$descriptionText\n$powerSourceText\n${batteryStatusLine()}"
    }

    private fun readBatteryPercent(batteryIntent: Intent?): Int? {
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
        } else {
            null
        }
    }

    private fun formatDistance(meters: Long): String {
        return if (meters >= 1000L) {
            measure(meters / 1000f, "km")
        } else {
            measure(meters, "m")
        }
    }

    private fun applyKeepScreenOnWhileCharging() {
        val keepScreenOn = isCurrentlyPluggedIn() &&
            prefs.getBoolean(PREF_KEEP_SCREEN_ON_WHILE_CHARGING, DEFAULT_KEEP_SCREEN_ON_WHILE_CHARGING)
        if (keepScreenOn) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun isCurrentlyPluggedIn(): Boolean {
        return latestPluggedIn
    }

    private fun registerBatteryReceiver() {
        if (isBatteryReceiverRegistered) {
            return
        }
        registerReceiver(batteryStatusReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        isBatteryReceiverRegistered = true
    }

    private fun unregisterBatteryReceiver() {
        if (!isBatteryReceiverRegistered) {
            return
        }
        try {
            unregisterReceiver(batteryStatusReceiver)
        } catch (_: IllegalArgumentException) {
        } finally {
            isBatteryReceiverRegistered = false
        }
    }

    private fun refreshBatterySnapshot() {
        updateBatterySnapshot(registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
    }

    private fun updateBatterySnapshot(batteryIntent: Intent?) {
        latestPluggedIn = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val freshPercent = readBatteryPercent(batteryIntent)
        if (freshPercent != null) {
            latestBatteryPercent = freshPercent
        }
    }

    private fun startGpsDiagnosticsRefresh() {
        gpsDiagnosticsRefreshHandler.removeCallbacks(gpsDiagnosticsRefreshRunnable)
        gpsDiagnosticsRefreshHandler.post(gpsDiagnosticsRefreshRunnable)
    }

    private fun stopGpsDiagnosticsRefresh() {
        gpsDiagnosticsRefreshHandler.removeCallbacks(gpsDiagnosticsRefreshRunnable)
    }

    private fun showPowerClickFeedback(mode: String) {
        txtPowerStatusValue.text = buildSavedPowerStatus(mode)
        pendingPowerStatusRefresh?.let { powerFeedbackHandler.removeCallbacks(it) }
        val refreshRunnable = Runnable {
            refreshPowerSection()
            pendingPowerStatusRefresh = null
        }
        pendingPowerStatusRefresh = refreshRunnable
        powerFeedbackHandler.postDelayed(refreshRunnable, 450L)
    }

    private fun powerModeLabel(mode: String): String {
        return when (mode) {
            POWER_MODE_BATTERY_SAVER -> getString(R.string.power_mode_warning_label)
            POWER_MODE_POWER_SLEEP -> getString(R.string.power_mode_sleep_label)
            else -> getString(R.string.power_mode_off_label)
        }
    }

    private fun powerModeDescription(mode: String): String {
        return when (mode) {
            POWER_MODE_BATTERY_SAVER -> getString(R.string.power_mode_warning_description)
            POWER_MODE_POWER_SLEEP -> getString(R.string.power_mode_sleep_description)
            else -> getString(R.string.power_mode_off_description)
        }
    }

    private fun buildSavedPowerStatus(mode: String): String {
        return buildString {
            append(getString(R.string.power_mode_saved))
            append('\n')
            append(getString(R.string.power_selected_mode_format, powerModeLabel(mode)))
            append('\n')
            append(powerModeDescription(mode))
        }
    }

    private fun batteryStatusLine(): String {
        return latestBatteryPercent?.let {
            getString(R.string.power_status_battery_percent_format, it)
        } ?: getString(R.string.power_status_battery_unknown)
    }

    private fun showAdminPinDialog(onSuccess: () -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            transformationMethod = PasswordTransformationMethod.getInstance()
            hint = getString(R.string.admin_pin_hint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.admin_pin_title)
            .setView(input)
            .setPositiveButton(R.string.dialog_ok) { _, _ ->
                val enteredPin = input.text?.toString().orEmpty()
                val expectedPin = currentAdminPin()
                if (enteredPin == expectedPin || isProgrammerPin(enteredPin)) {
                    onSuccess()
                } else {
                    Toast.makeText(this, getString(R.string.wrong_pin), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .show()
    }
}
