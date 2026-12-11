package com.rehab2

import com.rehab2.aac.ai.AacObservation
import com.rehab2.aac.ai.AacEventType

import com.rehab2.aac.AacHomeLayout
import com.rehab2.aac.AacFixedTopRow

import android.Manifest
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.text.method.PasswordTransformationMethod
import android.util.Log
import android.util.TypedValue
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.TextViewCompat
import com.rehab2.aac.AacAudioPlayer
import com.rehab2.aac.AacContentBootstrap
import com.rehab2.aac.AacItem
import com.rehab2.aac.AacGuidedPromptEngine
import com.rehab2.aac.AacLanguageResolver
import com.rehab2.aac.AacLocalJsonLoader
import com.rehab2.aac.AacLocalizedTextResolver
import com.rehab2.aac.AacNaturalSentenceBuilder
import com.rehab2.aac.AacPlacement
import com.rehab2.aac.AacQuestionEngine
import com.rehab2.aac.AacSentenceItem
import com.rehab2.aac.AacSentenceBuilder
import com.rehab2.aac.AacSentenceStateManager
import com.rehab2.aac.AacSpeechTimingSettings
import com.rehab2.aac.AacStarterContentV1
import com.rehab2.aac.AacStoragePaths
import com.rehab2.aac.AacStoredTranslationCache
import com.rehab2.aac.AacUsageStats
import com.rehab2.aac.IconSource
import com.rehab2.aac.StatusOrientationSettings
import com.rehab2.aac.StatusOrientationSpeaker
import com.rehab2.aac.WeatherClient
import com.rehab2.radio.RadioPlayerController
import com.rehab2.radio.SavedRadioStation
import com.rehab2.radio.RadioStationStore
import com.rehab2.settings.L10n
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlin.math.roundToLong

class MainActivity : com.rehab2.settings.LocalizedActivity() {
    private fun uiText(key: String) = L10n.uiText(this, key)
    private fun patientText(key: String, language: String, fallback: String = ""): String {
        L10n.init(this)
        return if (language in L10n.supported()) L10n.text(key, language) else fallback
    }
    private fun patientDisplayLanguage(): String {
        L10n.init(this)
        return AacLanguageResolver.displayLanguage(this).takeIf { it in L10n.supported() } ?: L10n.ui(this)
    }
    private fun logTechnical(tag: String, message: String) {
        val safe = com.rehab2.aac.TechnicalAudioEvent.redact(message)
        if (safe.isNotBlank()) android.util.Log.d(tag, safe)
    }
    companion object {
        private const val TAG = "MainActivity"
        private const val RADIO_TILE_BLUE = 0xFF2F5F9E.toInt()
        private const val RADIO_TILE_GREEN = 0xFF2E8B57.toInt()
        private const val RADIO_TILE_EMPTY = 0xFF3A3F45.toInt()
        private const val RADIO_TILE_MP3 = 0xFF356B73.toInt()
        private const val PREFS_FILE = "rehab2_prefs"
        private const val PREF_PATIENT_LANGUAGE_1 = "patient_language_1"
        private const val PREF_PATIENT_LANGUAGE_2 = "patient_language_2"
        private const val PREF_PATIENT_LANGUAGE_3 = "patient_language_3"
        private const val PREF_ACTIVE_SPEECH_LANGUAGE = "active_speech_language"
        private const val PREF_ADMIN_PIN = "admin_pin"
        private const val DEFAULT_ADMIN_PIN = "0416"
        private const val MAIN_AAC_HOME_PAGE_ID = "home"
        private const val PREFS_AAC_PATIENT_PAGES = "aac_patient_pages"
        private const val KEY_PATIENT_PAGES = "patient_pages"
        private const val KEY_DEFAULT_PATIENT_PAGE_ID = "default_patient_page_id"
        private const val PATIENT_PAGE_FIELD_SEPARATOR = "\u001F"
        private const val CORE_V2_REPAIR_PREFS_NAME = "aac_core_v2_home_repair"
        private const val KEY_CORE_V2_HOME_REPAIR_DONE = "aac_core_v2_home_repair_done"
        private const val KEY_AAC_HOME_LAYOUT_VERSION = "aac_home_layout_version"
        private const val CORE_V2_HOME_LAYOUT_VERSION = "core_v2"
        private const val CORE_V2_HOME_PAGE_ID = "page_1"
        private const val PREFS_AAC_GRID_SETTINGS = "aac_grid_settings"
        private const val KEY_AAC_GRID_SIZE = "aac_grid_size"
        private const val KEY_SHOW_SUBICONS_ON_MAIN_PAGES = "show_subicons_on_main_pages"
        private const val KEY_AAC_GUIDED_PROMPT_DISPLAY_MODE = "aac_guided_prompt_display_mode"
        private const val KEY_AAC_GUIDED_AUTO_COMPLETE_TIMEOUT_MS = "aac_guided_auto_complete_timeout_ms"
        private const val KEY_AAC_VOICE_ASSISTANT_QUESTION_DELAY_MS = "aac_voice_assistant_question_delay_ms"
        private const val AAC_GUIDED_PROMPT_OFF = "OFF"
        private const val AAC_GUIDED_PROMPT_FULL_TEXT = "FULL_TEXT"
        private const val AAC_GUIDED_PROMPT_WORD_BY_WORD = "WORD_BY_WORD"
        private const val AAC_GUIDED_PROMPT_LETTER_BY_LETTER = "LETTER_BY_LETTER"
        private const val DEFAULT_AAC_GUIDED_PROMPT_DISPLAY_MODE = AAC_GUIDED_PROMPT_FULL_TEXT
        private const val DEFAULT_AAC_GUIDED_AUTO_COMPLETE_TIMEOUT_MS = 2_000L
        private const val DEFAULT_AAC_VOICE_ASSISTANT_QUESTION_DELAY_MS = 0L
        private const val DEFAULT_AAC_GRID_SIZE = 4
        private const val MAIN_AAC_FIXED_TOP_ROW_MAX = 5
        private const val STATUS_REFRESH_INTERVAL_MS = 1000L
        private const val STATUS_WEATHER_REFRESH_INTERVAL_MS = 15 * 60 * 1000L
        private const val PREF_DISTANCE_TODAY_METERS = "distance_today_meters"
        private const val PREF_DISTANCE_TOTAL_METERS = "distance_total_meters"
        private const val PREF_DISTANCE_DAY_STAMP = "distance_day_stamp"
        private const val PREF_DISTANCE_WEEK_METERS = "distance_week_meters"
        private const val PREF_DISTANCE_MONTH_METERS = "distance_month_meters"
        private const val PREF_DISTANCE_YEAR_METERS = "distance_year_meters"
        private const val PREF_GPS_LAST_ACCURACY_METERS = "gps_last_accuracy_meters"
        private const val PREF_GPS_LAST_SIGNAL = "gps_last_signal"
        private const val PREF_GPS_LAST_IGNORED_REASON = "gps_last_ignored_reason"
        private const val PREF_GPS_RESET_BASELINE_REQUESTED = "gps_reset_baseline_requested"
        private const val PREF_LOCATION_PERMISSION_REQUESTED = "location_permission_requested"
        private const val REQUEST_LOCATION_PERMISSION_CODE = 600
        private const val MAX_REASONABLE_DISTANCE_METERS = 250f
        private const val MAX_REASONABLE_ACCURACY_METERS = 30f
        private const val MIN_REASONABLE_DISTANCE_METERS = 3f
        private const val MAX_REASONABLE_SPEED_KMH = 9f
        private const val GPS_SIGNAL_GOOD = "GOOD"
        private const val GPS_SIGNAL_WEAK = "WEAK"
        private const val GPS_REASON_NONE = "NONE"
        private const val GPS_REASON_NO_ACCURACY = "NO_ACCURACY"
        private const val GPS_REASON_POOR_ACCURACY = "POOR_ACCURACY"
        private const val GPS_REASON_INVALID_TIME = "INVALID_TIME"
        private const val GPS_REASON_TOO_FAST = "TOO_FAST"
        private const val GPS_REASON_JITTER = "JITTER"

        private const val PREF_POWER_MODE = "power_mode"
        private const val PREF_POWER_ALLOWED_UNPLUG_MINUTES = "power_allowed_unplug_minutes"
        private const val PREF_POWER_WARNING_GRACE_MINUTES = "power_warning_grace_minutes"
        private const val PREF_POWER_CRITICAL_BATTERY_PERCENT = "power_critical_battery_percent"
        private const val PREF_POWER_ADMIN_BYPASS_UNTIL = "power_admin_bypass_until"
        private const val PREF_KEEP_SCREEN_ON_WHILE_CHARGING = "keep_screen_on_while_charging"

        private const val POWER_MODE_ALWAYS_ON = "ALWAYS_ON"
        private const val POWER_MODE_BATTERY_SAVER = "BATTERY_SAVER"
        private const val POWER_MODE_POWER_SLEEP = "POWER_SLEEP"

        private const val DEFAULT_POWER_MODE = POWER_MODE_ALWAYS_ON
        private const val DEFAULT_POWER_ALLOWED_UNPLUG_MINUTES = 15
        private const val DEFAULT_POWER_WARNING_GRACE_MINUTES = 5
        private const val DEFAULT_POWER_CRITICAL_BATTERY_PERCENT = 20
        private const val DEFAULT_POWER_ADMIN_BYPASS_UNTIL = 0L
        private const val DEFAULT_KEEP_SCREEN_ON_WHILE_CHARGING = true

        private const val POWER_BYPASS_DURATION_MS = 15 * 60 * 1000L
        private const val POWER_CHECK_INTERVAL_MS = 1000L
        private const val RADIO_STATION_TILE_COUNT = 5
        private const val MP3_TILE_INDEX = 5
        private const val RADIO_SWIPE_THRESHOLD_PX = 80f
        private const val MAIN_AAC_AUTO_SENTENCE_DELAY_MS = 4_000L
        private const val MAIN_AAC_SENTENCE_CLEAR_DELAY_MS = 30_000L
        private const val MAIN_AAC_INPUT_LOCK_TIMEOUT_MS = 5_000L
        private const val MAIN_AAC_WATER_DETAIL_ID = "water_detail"
        private const val MAIN_AAC_WATER_TEMPERATURE_GROUP = "temperature"
        private const val MAIN_AAC_WATER_CARBONATION_GROUP = "carbonation"
        private val AAC_DRINK_ROOT_CHILDREN = listOf(
            "water",
            "tea",
            "coffee",
            "juice",
            "sparkling_drink",
            "milk_drinks"
        )
        private val AAC_DRINK_WATER_CHILDREN = listOf(
            "non_sparkling_water",
            "flavored_water",
            "mineral_water",
            "cold_water"
        )
        private val AAC_DRINK_TEA_CHILDREN = listOf(
            "tea_chamomile",
            "tea_fruit",
            "tea_green",
            "tea_black",
            "tea_mint",
            "tea_rosehip"
        )
        private val AAC_DRINK_TEA_IDS = AAC_DRINK_TEA_CHILDREN.toSet()
        private val AAC_DRINK_COFFEE_CHILDREN = listOf(
            "coffee_plain",
            "coffee_milk",
            "coffee_no_sugar"
        )
        private val AAC_DRINK_JUICE_CHILDREN = listOf(
            "orange_juice",
            "apple_juice",
            "blueberry_juice",
            "strawberry_juice",
            "cedevita"
        )
        private val AAC_DRINK_SPARKLING_CHILDREN = listOf(
            "drink_fanta",
            "drink_coca_cola",
            "drink_pepsi",
            "radenska"
        )
        private val AAC_DRINK_MILK_CHILDREN = listOf(
            "drink_yogurt",
            "cocoa_drink",
            "drink_milk",
            "chocolate_milk"
        )
        private val AAC_DRINK_TERMINAL_IDS = setOf(
            "non_sparkling_water",
            "flavored_water",
            "mineral_water",
            "cold_water",
            "tea_chamomile_lemon",
            "tea_chamomile_honey",
            "tea_chamomile_honey_lemon",
            "tea_fruit_lemon",
            "tea_fruit_honey",
            "tea_fruit_honey_lemon",
            "tea_green_lemon",
            "tea_green_honey",
            "tea_green_honey_lemon",
            "tea_black_lemon",
            "tea_black_honey",
            "tea_black_honey_lemon",
            "tea_mint_lemon",
            "tea_mint_honey",
            "tea_mint_honey_lemon",
            "tea_rosehip_lemon",
            "tea_rosehip_honey",
            "tea_rosehip_honey_lemon",
            "coffee_plain",
            "coffee_milk",
            "coffee_no_sugar",
            "orange_juice",
            "apple_juice",
            "blueberry_juice",
            "strawberry_juice",
            "cedevita",
            "drink_fanta",
            "drink_coca_cola",
            "drink_pepsi",
            "radenska",
            "drink_yogurt",
            "cocoa_drink",
            "drink_milk",
            "chocolate_milk"
        )
        private const val PREFS_AUDIO_DIAGNOSTICS = "audio_diagnostics"
        private const val KEY_AUDIO_EVENTS = "audio_events"
        private const val AUDIO_EVENT_LIMIT = 20
        private const val KEY_AAC_PAIN_EXTENDED_VERSION_ENABLED = "aac_pain_extended_version_enabled"
        private val MAIN_AAC_CONVERSATION_GROUP_KEYS = setOf(
            "drink",
            "drinks",
            "pijaca",
            "thirsty",
            "zejna",
            "žejna",
            "food",
            "hrana",
            "pain",
            "boli",
            "bolecina",
            "feeling",
            "feelings",
            "pocutje",
            "help",
            "pomoc",
            "people",
            "ljudje",
            "family",
            "care",
            "nega"
        )
        private val AAC_PAIN_EXTENDED_ROOT_IDS = setOf(
            "eye",
            "ear",
            "nose",
            "mouth",
            "tooth",
            "neck"
        )
        private val AAC_PAIN_EXTENDED_DETAIL_IDS = setOf(
            "arm_shoulder",
            "arm_upper",
            "arm_elbow",
            "arm_forearm",
            "arm_wrist",
            "arm_palm",
            "arm_fingers",
            "leg_hip",
            "leg_thigh",
            "leg_knee",
            "leg_shin",
            "leg_ankle",
            "leg_foot",
            "leg_toes",
            "back_upper",
            "back_middle",
            "back_lower",
            "belly_left",
            "belly_right",
            "belly_upper",
            "belly_lower"
        )
        private val AAC_PAIN_ROOT_BASE_CHILDREN = listOf(
            "head",
            "left_arm",
            "right_arm",
            "left_leg",
            "right_leg",
            "back",
            "belly",
            "chest"
        )
        private val AAC_PAIN_ROOT_EXTENDED_CHILDREN = listOf(
            "neck",
            "eye",
            "ear",
            "nose",
            "mouth",
            "tooth"
        )
        private val AAC_PAIN_STRENGTH_CHILDREN = listOf(
            "pain_light",
            "pain_medium",
            "pain_strong",
            "pain_very_strong"
        )
        private val AAC_PAIN_TIME_CHILDREN = listOf(
            "pain_since_today",
            "pain_since_yesterday",
            "pain_since_morning",
            "pain_since_evening",
            "pain_since_long"
        )
        private val AAC_PAIN_LEG_DETAIL_CHILDREN = listOf(
            "leg_hip",
            "leg_thigh",
            "leg_knee",
            "leg_shin",
            "leg_ankle",
            "leg_foot",
            "leg_toes"
        )
        private val AAC_PAIN_ARM_DETAIL_CHILDREN = listOf(
            "arm_shoulder",
            "arm_upper",
            "arm_elbow",
            "arm_forearm",
            "arm_wrist",
            "arm_palm",
            "arm_fingers"
        )
        private val AAC_PAIN_BACK_DETAIL_CHILDREN = listOf(
            "back_upper",
            "back_middle",
            "back_lower"
        )
        private val AAC_PAIN_BELLY_DETAIL_CHILDREN = listOf(
            "belly_left",
            "belly_right",
            "belly_upper",
            "belly_lower"
        )
        private val AAC_PAIN_EYE_SIDE_CHILDREN = listOf("eye_left", "eye_right", "eye_both")
        private val AAC_PAIN_EAR_SIDE_CHILDREN = listOf("ear_left", "ear_right", "ear_both")
        private val AAC_PAIN_TOOTH_PART_CHILDREN = listOf("tooth_left", "tooth_right", "tooth_upper", "tooth_lower")
        private val AAC_PAIN_CONTEXT_CHILDREN = listOf(
            "pain_when_walking",
            "pain_when_sitting",
            "pain_when_standing"
        )
        private val AAC_PAIN_TIME_IDS = AAC_PAIN_TIME_CHILDREN.toSet()
        private val AAC_PAIN_LEG_CONTEXT_IDS = setOf(
            "left_leg",
            "right_leg",
            "leg_hip",
            "leg_thigh",
            "leg_knee",
            "leg_shin",
            "leg_ankle",
            "leg_foot",
            "leg_toes"
        )
        private val AAC_PAIN_BACK_CONTEXT_IDS = setOf(
            "back",
            "back_upper",
            "back_middle",
            "back_lower"
        )
        private val AAC_PAIN_ROOT_VISUAL_SLOT_BY_ID = com.rehab2.aac.AacCareLayout.pain
        private val AAC_DEFAULT_VISUAL_SLOTS_BY_PARENT_ID = mapOf(
            "wc" to com.rehab2.aac.AacCareLayout.toilet,
            "nurse_help" to com.rehab2.aac.AacCareLayout.nurse,
            "feeling" to com.rehab2.aac.AacCareLayout.feeling,
            "hungry" to mapOf(
                "hungry_main_dish" to 10,
                "hungry_snack" to 12,
                "hungry_fast_food" to 14,
                "hungry_fruit" to 22,
                "hungry_dessert" to 24
            ),
            "hungry_main_dish" to mapOf(
                "hungry_soup" to 15,
                "hungry_meat" to 17,
                "hungry_side_dishes" to 19
            ),
            "hungry_soup" to mapOf(
                "hungry_beef_soup" to 15,
                "hungry_chicken_soup" to 17,
                "hungry_vegetable_soup" to 19
            ),
            "hungry_meat" to mapOf(
                "hungry_pork" to 15,
                "hungry_chicken" to 16,
                "hungry_beef" to 18,
                "hungry_veal" to 19,
                "hungry_lamb" to 20,
                "hungry_kid_goat" to 22,
                "hungry_fish" to 24
            ),
            "hungry_side_dishes" to mapOf(
                "hungry_potato" to 15,
                "hungry_pasta" to 16,
                "hungry_rice" to 18,
                "hungry_vegetables" to 19
            ),
            "hungry_potato" to mapOf(
                "hungry_roasted_potato" to 15,
                "hungry_fries" to 17,
                "hungry_mashed_potato" to 19
            ),
            "hungry_snack" to mapOf(
                "hungry_yogurt" to 15,
                "hungry_fruit_yogurt" to 17,
                "hungry_chips" to 18,
                "hungry_crackers" to 19
            ),
            "hungry_fast_food" to mapOf(
                "hungry_hamburger" to 15,
                "hungry_cevapcici" to 16,
                "hungry_pleskavica" to 18,
                "hungry_hotdog" to 19,
                "hungry_pizza" to 20,
                "hungry_burek" to 21,
                "hungry_toast" to 23,
                "hungry_pancakes" to 24
            ),
            "hungry_fruit" to mapOf(
                "hungry_apple" to 15,
                "hungry_pear" to 16,
                "hungry_banana" to 18,
                "hungry_grapes" to 19,
                "hungry_blueberries" to 20,
                "hungry_strawberries" to 22,
                "hungry_kiwi" to 24
            ),
            "hungry_dessert" to mapOf(
                "hungry_ice_cream" to 15,
                "hungry_cake" to 17,
                "hungry_cookies" to 19,
                "hungry_doughnut" to 21,
                "hungry_kremsnita" to 23
            ),
            "thirsty" to mapOf(
                "water" to 20,
                "tea" to 12,
                "coffee" to 14,
                "juice" to 22,
                "sparkling_drink" to 24,
                "milk_drinks" to 10
            ),
            "drink" to mapOf(
                "water" to 20,
                "tea" to 12,
                "coffee" to 14,
                "juice" to 22,
                "sparkling_drink" to 24,
                "milk_drinks" to 10
            ),
            "water" to mapOf(
                "non_sparkling_water" to 20,
                "flavored_water" to 24,
                "mineral_water" to 22,
                "cold_water" to 12
            ),
            "tea" to mapOf(
                "tea_chamomile" to 20,
                "tea_fruit" to 12,
                "tea_green" to 22,
                "tea_black" to 14,
                "tea_mint" to 24,
                "tea_rosehip" to 10
            ),
            "tea_chamomile" to teaAddonVisualSlots("tea_chamomile"),
            "tea_fruit" to teaAddonVisualSlots("tea_fruit"),
            "tea_green" to teaAddonVisualSlots("tea_green"),
            "tea_black" to teaAddonVisualSlots("tea_black"),
            "tea_mint" to teaAddonVisualSlots("tea_mint"),
            "tea_rosehip" to teaAddonVisualSlots("tea_rosehip"),
            "coffee" to mapOf(
                "coffee_plain" to 15,
                "coffee_milk" to 17,
                "coffee_no_sugar" to 19
            ),
            "juice" to mapOf(
                "orange_juice" to 20,
                "apple_juice" to 16,
                "blueberry_juice" to 12,
                "strawberry_juice" to 18,
                "cedevita" to 24
            ),
            "sparkling_drink" to mapOf(
                "drink_fanta" to 20,
                "drink_coca_cola" to 16,
                "drink_pepsi" to 18,
                "radenska" to 24
            ),
            "pain" to AAC_PAIN_ROOT_VISUAL_SLOT_BY_ID,
            "belly" to mapOf(
                "belly_upper" to 13,
                "belly_left" to 16,
                "belly_right" to 18,
                "belly_lower" to 22
            ),
            "back" to mapOf(
                "back_upper" to 12,
                "back_middle" to 17,
                "back_lower" to 22
            ),
            "left_leg" to mapOf(
                "leg_hip" to 10,
                "leg_thigh" to 11,
                "leg_knee" to 13,
                "leg_shin" to 14,
                "leg_ankle" to 20,
                "leg_foot" to 22,
                "leg_toes" to 24
            ),
            "right_leg" to mapOf(
                "leg_hip" to 10,
                "leg_thigh" to 11,
                "leg_knee" to 13,
                "leg_shin" to 14,
                "leg_ankle" to 20,
                "leg_foot" to 22,
                "leg_toes" to 24
            ),
            "left_arm" to mapOf(
                "arm_shoulder" to 10,
                "arm_upper" to 11,
                "arm_elbow" to 13,
                "arm_forearm" to 14,
                "arm_wrist" to 20,
                "arm_palm" to 22,
                "arm_fingers" to 24
            ),
            "right_arm" to mapOf(
                "arm_shoulder" to 10,
                "arm_upper" to 11,
                "arm_elbow" to 13,
                "arm_forearm" to 14,
                "arm_wrist" to 20,
                "arm_palm" to 22,
                "arm_fingers" to 24
            )
        )
        private val AAC_PAIN_STRENGTH_VISUAL_SLOT_BY_ID = mapOf(
            "pain_very_strong" to 12,
            "pain_light" to 20,
            "pain_medium" to 22,
            "pain_strong" to 24
        )
        private val AAC_PAIN_TIME_VISUAL_SLOT_BY_ID = mapOf(
            "pain_since_yesterday" to 10,
            "pain_since_long" to 14,
            "pain_since_today" to 20,
            "pain_since_morning" to 22,
            "pain_since_evening" to 24
        )

        private fun teaAddonVisualSlots(teaId: String): Map<String, Int> {
            return mapOf(
                "${teaId}_lemon" to 15,
                "${teaId}_honey" to 19,
                "${teaId}_honey_lemon" to 17
            )
        }
        private val CORE_V2_FIXED_TOP_ROW_POSITIONS get() = AacFixedTopRow.positions
        private val CORE_V2_HOME_PAGE_POSITIONS = mapOf(
            "wc" to 6,
            "pain" to 7,
            "thirsty" to 8,
            "hungry" to 9,
            "tired" to 10,
            "i_want" to 11,
            "need" to 12,
            "people" to 13,
            "miss_someone" to 14,
            "call" to 15,
            "feeling" to 16,
            "place_group" to 17,
            "care" to 18,
            "health" to 19,
            "dont_want" to 20,
            "please" to 21,
            "wait" to 22,
            "repeat" to 23,
            "pogovor" to 24,
            "activity_group" to 25
        )
    }

    private var questionChoicePanel: com.rehab2.aac.QuestionChoicePanel? = null
    private var questionReplyPending = false
    private fun speakQuestionAnswer(item:AacItem, language:String) {
        mainAacTapId++
        aacAudioPlayer.interruptCurrentSpeechForNewInput()
        cancelMainAacVoiceAssistantQuestion()
        cancelMainAacGuidedAutoComplete()
        clearMainAacSentenceState()
        shouldResetMainAacRootAfterSpeech=false
        questionReplyPending=true
        shouldLockMainAacInputOnSpeechStart=false
        unlockMainAacInput()
        val text=com.rehab2.aac.LiveQuestionChoices.speechText(item,language)
        if(text!=null)aacAudioPlayer.speakPatientText(text,language) else aacAudioPlayer.playOrSpeak(item,language)
    }
    private fun finishQuestionReply(kind:String):Boolean {
        if(!questionReplyPending)return false
        questionReplyPending=false
        com.rehab2.aac.LiveQuestionChoices.answerFinished(kind)
        shouldLockMainAacInputOnSpeechStart=true
        unlockMainAacInput()
        resetMainAacRoot()
        return true
    }

    private val mainAacIconLoader = com.rehab2.aac.AacIconLoader()

    private data class MainAacTileBinding(
        val view: View,
        val icon: TextView?,
        val label: TextView,
        val fallbackIconText: CharSequence,
        var item: AacItem? = null,
        var iconRequest: java.util.concurrent.Future<*>? = null,
        var iconToken: Any = Any()
    ) {
        companion object {
            fun from(view: View): MainAacTileBinding {
                val icon = findFirstTextView(view)
                return MainAacTileBinding(
                    view = view,
                    icon = icon,
                    fallbackIconText = icon?.text ?: "",
                    label = findLastTextView(view) ?: error("AAC tile label missing")
                )
            }

            private fun findFirstTextView(view: View): TextView? {
                if (view is TextView) {
                    return view
                }
                val group = view as? ViewGroup ?: return null
                for (index in 0 until group.childCount) {
                    findFirstTextView(group.getChildAt(index))?.let { return it }
                }
                return null
            }

            private fun findLastTextView(view: View): TextView? {
                if (view is TextView) {
                    return view
                }
                val group = view as? ViewGroup ?: return null
                var result: TextView? = null
                for (index in 0 until group.childCount) {
                    findLastTextView(group.getChildAt(index))?.let { result = it }
                }
                return result
            }
        }
    }

    private data class MainAacHistoryEntry(
        val items: List<AacItem>,
        val selectedItemId: String?,
        val pageDebugId: String,
        val questionText: String,
        val displaySlots: List<AacItem?>,
        val gridPageIndex: Int = 0,
        val conversationItems: List<AacItem> = emptyList(),
        val modifierItemsByGroup: Map<String, AacItem> = emptyMap()
    )

    private data class MainAacVoiceAssistantStep(
        val partialSpeechText: String,
        val nextQuestionText: String,
        val finalSpeechText: String,
        val nextPageItems: List<AacItem>,
        val targetPageId: String,
        val delayBeforeQuestionMs: Long,
        val isTerminalSelection: Boolean,
        val nextPageSnapshot: MainAacHistoryEntry? = null
    )

    private lateinit var radioTiles: List<TextView>
    private lateinit var fallbackRadioLabels: List<CharSequence>
    private lateinit var seekVolume: SeekBar
    private lateinit var audioManager: AudioManager
    private lateinit var aacAudioPlayer: AacAudioPlayer
    private lateinit var radioPlayerController: RadioPlayerController
    private lateinit var prefs: SharedPreferences
    private lateinit var locationManager: LocationManager
    private lateinit var txtStatusLanguageFlag: TextView
    private lateinit var txtStatusBatteryNetwork: TextView
    private lateinit var txtStatusDay: TextView
    private lateinit var txtStatusDate: TextView
    private lateinit var txtStatusYearTime: TextView
    private lateinit var txtStatusWeather: TextView
    private lateinit var txtStatusSpeed: TextView
    private lateinit var txtStatusTodayDistance: TextView
    private lateinit var powerOverlay: View
    private lateinit var txtPowerOverlayTitle: TextView
    private lateinit var txtPowerOverlaySubtitle: TextView
    private var visibleRadioStations: List<SavedRadioStation?> = List(6) { null }
    private var activeStationKey: String? = null
    private var currentRadioPage = 1
    private var radioTouchStartX = 0f
    private var currentSpeedKmh = 0f
    @Volatile private var currentStatusWeatherText: String? = null
    @Volatile private var isStatusWeatherFetchRunning = false
    private var lastStatusWeatherFetchAtMs = 0L
    private var statusOrientationRequestSerial = 0
    private var hasCurrentSpeedData = false
    private var previousTrackedLocation: Location? = null
    private var locationPermissionRequestShown = false
    private var isPowerConnected = true
    private var powerDisconnectedAtMs = 0L
    private var powerWarningShownAtMs = 0L
    private var isPowerOverlayVisible = false
    private var isSleepDimActive = false
    private var isKeepScreenOnApplied = false
    private val mainAacSentenceManager = AacSentenceStateManager()
    private lateinit var mainAacQuestionText: TextView
    private var mainAacQuestionRevealRunnable: Runnable? = null
    private lateinit var mainAacGridContainer: LinearLayout
    private lateinit var mainAacTileBindings: List<MainAacTileBinding>
    private var mainAacItemsById: Map<String, AacItem> = emptyMap()
    private var currentMainAacItems: List<AacItem> = emptyList()
    private var currentMainAacOrderedItems: List<AacItem> = emptyList()
    private var currentMainAacGridPageIndex = 0
    private var lastMainAacGridPageCount = 1
    private var mainAacTouchStartX = 0f
    private var mainAacTouchStartY = 0f
    private var configuredMainAacGridSize: Int = 0
    private var currentMainAacPageDebugId: String = "root"
    private var coreV2HomeLayoutCurrentlyActive = false
    private var lastMainAacPageItemCountBeforeFixed = 0
    private var lastMainAacFixedRowItemCount = 0
    private var lastMainAacNormalItemCount = 0
    private var lastMainAacFinalOrderedItemCount = 0
    private var lastMainAacFinalItemCountAfterCap = 0
    private val mainAacHistory = ArrayDeque<MainAacHistoryEntry>()
    private val pendingMainAacTranslationKeys = com.rehab2.aac.LatestSelectionRequests()
    private val pendingMainAacPretranslationLanguages = mutableSetOf<String>()
    private var mainAacAutoSentenceMaySpeakSingle = false
    private var isMainAacInputLocked = false
    private var shouldLockMainAacInputOnSpeechStart = true
    private var isMainAacTerminalSelectionAccepted = false
    private var shouldResetMainAacRootAfterSpeech = false
    private var pendingMainAacHelpShortcuts = false
    private var selectedMainAacItemId: String? = null
    private var selectedMainAacItemIdBeforeTap: String? = null
    private var mainAacTapId = 0L
    private var mainAacSpeakCallNumberForTap = 0
    private var hadMainAacSelectionBeforeTap = false
    private var currentMainAacConversationParentItem: AacItem? = null
    private var currentMainAacConversationItems: List<AacItem> = emptyList()
    private val currentMainAacModifierItemsByGroup = mutableMapOf<String, AacItem>()
    private var pendingMainAacGuidedAutoCompleteSentence = ""
    private var pendingMainAacGuidedAutoCompleteLanguageCode = ""
    private var lastMainAacRenderedLanguage = ""
    private var savedScreenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    private var isPowerReceiverRegistered = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainAacSentenceClearRunnable = Runnable {
        mainAacSentenceManager.clear()
        mainAacAutoSentenceMaySpeakSingle = false
    }
    private val mainAacAutoSentenceSpeakRunnable = Runnable {
        speakMainAacSentenceIfReady()
    }
    private val mainAacGuidedAutoCompleteRunnable = Runnable {
        speakPendingMainAacGuidedAutoCompleteSentence()
    }
    private var mainAacVoiceAssistantQuestionRunnable: Runnable? = null
    private var pendingMainAacVoiceAssistantStep: MainAacVoiceAssistantStep? = null
    private val mainAacInputUnlockRunnable = Runnable {
        completeMainAacSpeechLock()
    }
    private val distanceDayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
    private val statusRefreshRunnable = object : Runnable {
        override fun run() {
            refreshStatusModule()
            mainHandler.postDelayed(this, STATUS_REFRESH_INTERVAL_MS)
        }
    }

    // TODO 1.0.54+: derive daily/weekly/monthly/yearly/total GPS distance from these updates with distanceTo() and ignore unrealistic jumps.

    private val speedLocationListener = object : LocationListener {
    override fun onLocationChanged(location: Location) {
            currentSpeedKmh = resolveSpeedKmh(previousTrackedLocation, location)
            hasCurrentSpeedData = hasUsableSpeedLocation(location)
            trackDistance(location)
            txtStatusSpeed.text = formatSpeedKmh(currentSpeedKmh, hasCurrentSpeedData)
            txtStatusTodayDistance.text = formatTodayDistance(readTodayDistanceMeters())
        }
    }
    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED,
                Intent.ACTION_BATTERY_CHANGED -> {
                    updatePowerConnectedState(when(intent.action) {
                        Intent.ACTION_POWER_CONNECTED -> true
                        Intent.ACTION_POWER_DISCONNECTED -> false
                        else -> isPluggedFromBatteryIntent(intent)
                    })
                    refreshStatusModule()
                    applyKeepScreenOnPolicy()
                    evaluatePowerState()
                }
            }
        }
    }
    private val powerMonitorRunnable = object : Runnable {
        override fun run() {
            evaluatePowerState()
            mainHandler.postDelayed(this, POWER_CHECK_INTERVAL_MS)
        }
    }

    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus){
            WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.statusBars())
            com.rehab2.calls.CallInstallHandoff.offer(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.rehab2.calls.CallInstallHandoff.initialize(this)
        prepareHomeWindow()
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if(mirrorPanel!=null){closeMirror();return}
                if(callMedia!=null){closeVideoCall();return}
                if (KioskPolicy.home(this@MainActivity) || KioskPolicy.enabled(this@MainActivity)) {
                    if (mainAacHistory.isNotEmpty()) resetMainAacRootOnResume()
                    return
                }
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        })
        AacHomeLayout.initialize(this)
        com.rehab2.aac.AacPatientVoiceSettings.bind(this)
        AacObservation.initialize(applicationContext)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)
        prefs = getSharedPreferences(PREFS_FILE, MODE_PRIVATE)
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        aacAudioPlayer = AacAudioPlayer(this) { event ->
            recordLastAudioEvent(event)
        }
        aacAudioPlayer.setSpeechListener(object : AacAudioPlayer.SpeechListener {
            override fun beforeAudioPlayback(ready: (Boolean) -> Unit) {
                val media=callMedia
                if(media==null)ready(true) else media.beforeSpeech(ready)
            }
            override fun handlesCommunicationAudio() = callMedia != null
            override fun onAudioStopped() { callMedia?.finishSpeech(); callMedia?.cancelSpeech() }
            override fun onAudioFileReady(file:java.io.File) { callMedia?.audio(file) }
            override fun onSpeechStarted() {
                recordLastAudioEvent("AAC callback onSpeechStarted lock=$shouldLockMainAacInputOnSpeechStart")
                if (shouldLockMainAacInputOnSpeechStart) {
                    lockMainAacInput()
                }
            }

            override fun onSpeechCompleted() {
                callMedia?.finishSpeech()
                if(finishQuestionReply("completed"))return
                recordLastAudioEvent("AAC callback onSpeechCompleted")
                shouldLockMainAacInputOnSpeechStart = true
                completeMainAacSpeechLock()
                schedulePendingMainAacVoiceAssistantQuestionAfterSpeech()
            }

            override fun onSpeechCancelled() {
                callMedia?.finishSpeech()
                callMedia?.cancelSpeech()
                if(finishQuestionReply("cancelled"))return
                recordLastAudioEvent("AAC callback onSpeechCancelled")
                shouldLockMainAacInputOnSpeechStart = true
                completeMainAacSpeechLock()
            }

            override fun onSpeechError() {
                callMedia?.finishSpeech()
                callMedia?.cancelSpeech()
                if(finishQuestionReply("error"))return
                recordLastAudioEvent("AAC callback onSpeechError")
                shouldLockMainAacInputOnSpeechStart = true
                completeMainAacSpeechLock()
            }
        })
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        seekVolume = findViewById(R.id.seekVolume)
        txtStatusLanguageFlag = findViewById(R.id.txtStatusLanguageFlag)
        txtStatusBatteryNetwork = findViewById(R.id.txtStatusBatteryNetwork)
        txtStatusDay = findViewById(R.id.txtStatusDay)
        txtStatusDate = findViewById(R.id.txtStatusDate)
        txtStatusYearTime = findViewById(R.id.txtStatusYearTime)
        txtStatusWeather = findViewById(R.id.txtStatusWeather)
        txtStatusSpeed = findViewById(R.id.txtStatusSpeed)
        txtStatusTodayDistance = findViewById(R.id.txtStatusTodayDistance)
        powerOverlay = findViewById(R.id.powerOverlay)
        txtPowerOverlayTitle = findViewById(R.id.txtPowerOverlayTitle)
        txtPowerOverlaySubtitle = findViewById(R.id.txtPowerOverlaySubtitle)
        WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.statusBars())
        val content: ViewGroup = findViewById(android.R.id.content)
        val root = content.getChildAt(0)
        val baseLeft = root.paddingLeft
        val baseRight = root.paddingRight
        val baseBottom = root.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(baseLeft, 0, baseRight, baseBottom + systemBars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)

        radioTiles = listOf(
            findViewById(R.id.txtRadioTile1),
            findViewById(R.id.txtRadioTile2),
            findViewById(R.id.txtRadioTile3),
            findViewById(R.id.txtRadioTile4),
            findViewById(R.id.txtRadioTile5),
            findViewById(R.id.txtRadioTile6)
        )
        fallbackRadioLabels = radioTiles.map { it.text }
        configureVolumeSlider()
        radioPlayerController = RadioPlayerController(
            this,
            onStatusChanged = { status ->
                recordLastAudioEvent("RADIO status=$status")
                if (status == RadioPlayerController.Status.ERROR) {
                    runOnUiThread {
                        Toast.makeText(this, status.label(this), Toast.LENGTH_SHORT).show()
                        radioPlayerController.stop()
                        activeStationKey = null
                        updateRadioTileColors()
                    }
                }
            },
            onDebug = { event ->
                recordLastAudioEvent(event)
            }
        )

        radioTiles.forEachIndexed { index, textView ->
            textView.setOnClickListener {
                handleRadioTileClick(index)
            }
            textView.setOnTouchListener { _, event ->
                handleRadioSwipe(event)
            }
        }

        txtStatusLanguageFlag.setOnClickListener {
            showLanguagePicker()
        }
        txtStatusDate.setOnClickListener {
            speakStatusOrientation()
        }
        // The entire visible date (day/date/year/time) is one short-tap target.
        (txtStatusDate.parent as? View)?.setOnClickListener { speakStatusOrientation() }
        txtStatusDate.setOnLongClickListener {
            speakStatusOrientation()
            true
        }
        txtStatusWeather.setOnClickListener {
            speakStatusOrientation()
        }
        txtStatusWeather.setOnLongClickListener {
            speakStatusOrientation()
            true
        }
        txtStatusSpeed.setOnLongClickListener {
            showAdminPinDialog()
            true
        }
        findViewById<View>(R.id.btnVideoCalls).setOnClickListener {
            if (callMedia != null) {
                Toast.makeText(this, uiText("screen.main.finishCall"), Toast.LENGTH_SHORT).show()
            } else {
                aacAudioPlayer.interruptCurrentSpeechForNewInput()
                startActivity(Intent(this, CallContactsActivity::class.java))
            }
        }
        findViewById<View>(R.id.btnMirror).setOnClickListener { openMirror() }
        findViewById<View>(R.id.btnPatientGallery).setOnClickListener { com.rehab2.camera.PatientGallery.show(this) }
        powerOverlay.setOnLongClickListener {
            showAdminPinDialog {
                activatePowerBypass()
            }
            true
        }

        configureMainAacTiles()

        refreshStatusModule()
        refreshInitialPowerState()
        applyKeepScreenOnPolicy()
        evaluatePowerState()
    }

    private var mirrorPanel:com.rehab2.camera.MirrorPanel?=null
    private var mirrorHostResumed=false
    private var mirrorPending=false
    private var resumeMirrorAfterCall=false
    private fun openMirror() {
        if(callMedia!=null || mirrorPanel!=null)return
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
            mirrorPending=true
            androidx.core.app.ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.CAMERA),782)
            return
        }
        val grid=findViewById<View>(R.id.mainAacGridContainer)
        val host=grid.parent as LinearLayout
        val panel=com.rehab2.camera.MirrorPanel(this){closeMirror()}
        mirrorPanel=panel
        host.addView(panel,host.indexOfChild(grid),LinearLayout.LayoutParams(-1,0,1f))
        grid.visibility=View.GONE
        panel.resume()
    }
    private fun closeMirror() {
        mirrorPending=false;resumeMirrorAfterCall=false
        val panel=mirrorPanel;mirrorPanel=null
        panel?.destroy();(panel?.parent as? ViewGroup)?.removeView(panel)
        findViewById<View>(R.id.mainAacGridContainer).visibility=View.VISIBLE
    }

    private var callLayoutPreview = false
    private var callMedia:com.rehab2.calls.CallMediaView?=null
    private var callLobby:com.rehab2.calls.CallLobby?=null
    override fun onConfigurationChanged(newConfig:android.content.res.Configuration){
        super.onConfigurationChanged(newConfig)
        if(callMedia==null){recreate();return}
        if(callMedia!=null){findViewById<View>(R.id.callPreviewHeader).layoutParams=findViewById<View>(R.id.callPreviewHeader).layoutParams.apply{height=(resources.displayMetrics.heightPixels*0.32).toInt()};configureMainAacTiles()}
    }
    private fun attachVideoCall(){
        val active=com.rehab2.calls.CallNetwork.active?:return
        if(callMedia!=null)return
        if(Build.VERSION.SDK_INT>=27)setShowWhenLocked(true)
        if(active.patient!=com.rehab2.calls.CallContactStore.patient(this)){com.rehab2.calls.CallNetwork.stop(this);return}
        val hadMirror=mirrorPanel!=null
        if(hadMirror)closeMirror()
        resumeMirrorAfterCall=hadMirror
        aacAudioPlayer.interruptCurrentSpeechForNewInput()
        radioPlayerController.stop();activeStationKey=null;updateRadioTileColors()
        callLayoutPreview=true
        val header=findViewById<android.widget.LinearLayout>(R.id.callPreviewHeader)
        header.visibility=View.VISIBLE
        for(i in 0 until header.childCount)header.getChildAt(i).visibility=View.GONE
        header.layoutParams=header.layoutParams.apply{height=(resources.displayMetrics.heightPixels*0.32).toInt()}
        findViewById<View>(R.id.radioAndStatusHeader).visibility=View.GONE
        callMedia=com.rehab2.calls.CallMediaView(this,active,{
            aacAudioPlayer.interruptCurrentSpeechForNewInput()
            cancelMainAacVoiceAssistantQuestion();cancelMainAacGuidedAutoComplete()
            mainHandler.removeCallbacks(mainAacAutoSentenceSpeakRunnable)
            configureMainAacTiles();refreshStatusModule()
        }){closeVideoCall()}
        header.addView(callMedia!!.view,android.widget.LinearLayout.LayoutParams(-1,-1))
        configureMainAacTiles();resetMainAacRootOnResume()
    }
    private fun closeVideoCall(){
        if(Build.VERSION.SDK_INT>=27)setShowWhenLocked(false)
        val media=callMedia;callMedia=null
        if(media!=null){findViewById<android.widget.LinearLayout>(R.id.callPreviewHeader).removeView(media.view);media.close()}
        com.rehab2.calls.CallNetwork.stop(this)
        updateCallPreviewLayout(false);resetMainAacRootOnResume()
        if(resumeMirrorAfterCall && mirrorHostResumed && !isFinishing) {resumeMirrorAfterCall=false;openMirror()}
    }
    private fun updateCallPreviewLayout(enabled: Boolean) {
        callLayoutPreview = enabled
        findViewById<View>(R.id.radioAndStatusHeader).visibility = if(enabled) View.GONE else View.VISIBLE
        findViewById<View>(R.id.callPreviewHeader).visibility = if(enabled) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnCloseCallPreview).setOnClickListener {
            updateCallPreviewLayout(false)
            resetMainAacRootOnResume()
        }
        if(enabled) {
            if(callMedia==null){
                val preview=findViewById<android.widget.LinearLayout>(R.id.callPreviewHeader)
                for(i in 0 until preview.childCount)preview.getChildAt(i).visibility=View.VISIBLE
                preview.layoutParams=preview.layoutParams.apply{height=(220*resources.displayMetrics.density).toInt()}
            }
            radioPlayerController.stop()
            activeStationKey=null
            updateRadioTileColors()
        }
        configureMainAacTiles()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        prepareHomeWindow()
    }

    private fun isHomeReturn(): Boolean = intent.getBooleanExtra("power_return", false) ||
        (intent.hasCategory(Intent.CATEGORY_HOME) && KioskPolicy.home(this))

    private fun prepareHomeWindow() {
        if (!isHomeReturn()) return
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        if (Build.VERSION.SDK_INT >= 27) {
            setTurnScreenOn(true)
            if (!keyguard.isKeyguardSecure) setShowWhenLocked(true)
        }
    }

    override fun onResume() {
        super.onResume()
        mirrorHostResumed=true
        if(com.rehab2.calls.CallNetwork.peer(this)){startActivity(Intent(this,CallPhoneActivity::class.java));finish();return}
        KioskPolicy.enter(this)
        WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.statusBars())
        val controlsSide = com.rehab2.patient.PatientProfileStore.load(this).controlsSide
        val statusControls = findViewById<View>(R.id.statusModule)
        val controlsHost = statusControls.parent as? LinearLayout
        if (controlsHost != null && controlsSide in setOf("left", "right")) {
            val wanted = if (controlsSide == "left") 0 else controlsHost.childCount - 1
            if (controlsHost.indexOfChild(statusControls) != wanted) {
                controlsHost.removeView(statusControls); controlsHost.addView(statusControls, wanted)
            }
        }
        if(Build.VERSION.SDK_INT>=27)setTurnScreenOn(true)
        if(isHomeReturn()) {
            intent.removeExtra("power_return")
            val keyguard=getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
            // A swipe-only keyguard can be dismissed. Never bypass a secure PIN,
            // password, pattern or the first secure unlock after Android boot.
            if(!keyguard.isKeyguardSecure && keyguard.isKeyguardLocked) {
                if(Build.VERSION.SDK_INT>=26)keyguard.requestDismissKeyguard(this,object : android.app.KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() { if(Build.VERSION.SDK_INT>=27)setShowWhenLocked(false) }
                })
                else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
            }
        }
        findViewById<View>(R.id.btnAllowedApps).setOnClickListener { startActivity(Intent(this,AllowedAppsActivity::class.java)) }
        com.rehab2.camera.PatientModules.apply(this)
        // Monitoring is for caregiver review; never reserve space in the patient's grid.
        questionChoicePanel?.resume()
        AacHomeLayout.initialize(this)
        com.rehab2.aac.LiveTestSession.attach(this)
        setVolumeControlStream(AudioManager.STREAM_MUSIC)
        syncVolumeSlider()
        refreshRadioTiles()
        refreshStatusModule()
        applyKeepScreenOnPolicy()
        startStatusUpdates()
        startSpeedUpdates()
        registerPowerReceiver()
        refreshInitialPowerState()
        startPowerMonitoring()
        resetMainAacRootOnResume()
        if (com.rehab2.calls.CallPreview.consume(this)) {
            updateCallPreviewLayout(true)
            resetMainAacRootOnResume()
        }
        com.rehab2.patient.LanaIconOffer.showOnce(this)
        if(resumeMirrorAfterCall && com.rehab2.calls.CallNetwork.active==null){resumeMirrorAfterCall=false;openMirror()}
        mirrorPanel?.resume()
        attachVideoCall()
        if(com.rehab2.calls.CallNetwork.enabled(this))callLobby=com.rehab2.calls.CallLobby(this){attachVideoCall()}
    }

    override fun onStop() {
        if(callMedia!=null)closeVideoCall()
        super.onStop()
    }

    override fun onPause() {
        mirrorHostResumed=false
        mirrorPanel?.pause()
        callLobby?.close();callLobby=null
        // A lock-screen handoff can briefly pause without hiding this Activity.
        if(callLayoutPreview && callMedia==null) updateCallPreviewLayout(false)
        questionChoicePanel?.pause()
        questionReplyPending=false
        cancelMainAacVoiceAssistantQuestion()
        cancelMainAacGuidedAutoComplete()
        mainAacQuestionRevealRunnable?.let(mainHandler::removeCallbacks)
        mainAacQuestionRevealRunnable = null
        aacAudioPlayer.interruptCurrentSpeechForNewInput()
        mainHandler.removeCallbacks(mainAacAutoSentenceSpeakRunnable)
        mainHandler.removeCallbacks(mainAacSentenceClearRunnable)
        mainAacTapId += 1
        statusOrientationRequestSerial += 1
        radioPlayerController.stop()
        activeStationKey = null
        updateRadioTileColors()
        stopStatusUpdates()
        stopSpeedUpdates()
        stopPowerMonitoring()
        unregisterPowerReceiver()
        super.onPause()
    }

    override fun onDestroy() {
        mirrorPanel?.destroy();mirrorPanel=null
        questionChoicePanel?.close()
        mainAacIconLoader.close()
        stopStatusUpdates()
        stopSpeedUpdates()
        stopPowerMonitoring()
        unregisterPowerReceiver()
        mainHandler.removeCallbacks(mainAacAutoSentenceSpeakRunnable)
        mainHandler.removeCallbacks(mainAacGuidedAutoCompleteRunnable)
        mainHandler.removeCallbacks(mainAacSentenceClearRunnable)
        mainHandler.removeCallbacks(mainAacInputUnlockRunnable)
        mainAacQuestionRevealRunnable?.let(mainHandler::removeCallbacks)
        radioPlayerController.release()
        aacAudioPlayer.setSpeechListener(null)
        aacAudioPlayer.release()
        super.onDestroy()
    }

    private fun configureMainAacTiles() {
        mainAacQuestionText = findViewById(R.id.txtMainAacQuestion)
        hideMainAacQuestion()
        mainAacGridContainer = findViewById(R.id.mainAacGridContainer)
        ensureMainAacGridBindings()
        val fallbackItems = buildMainAacItems()
        AacContentBootstrap.ensurePatientStartupContent(this, fallbackItems)
        val loadedItems = AacLocalJsonLoader.loadItems(this, fallbackItems)
        val items = mergeMainAacFallbackItems(fallbackItems, loadedItems)
        val coreV2HomeLayoutActive = isCoreV2HomeLayoutActive(items)
        coreV2HomeLayoutCurrentlyActive = coreV2HomeLayoutActive
        if (coreV2HomeLayoutActive) {
            enforceCoreV2SinglePatientHomePage()
        }
        val startPageItems = selectMainStartPlacementItems(items, coreV2HomeLayoutActive)
        mainAacItemsById = items.associateBy { it.id }
        val fallbackRootItems = orderedMainAacItemsWithFixedTopRow(
            items.filter { it.isRootItem && !it.isHiddenUntilParent }
        )
        if (startPageItems.isEmpty()) {
            if (coreV2HomeLayoutActive) {
                currentMainAacPageDebugId = "core_v2_empty"
                updateMainAacGridSelectionDebug("core_v2_empty", emptyList())
            } else {
                currentMainAacPageDebugId = "fallback_root"
                updateMainAacGridSelectionDebug("fallback_root", fallbackRootItems)
            }
        }
        val displayItems = when {
            startPageItems.isNotEmpty() -> startPageItems
            coreV2HomeLayoutActive -> emptyList()
            else -> fallbackRootItems
        }
        showMainAacItems(displayItems)
        recordMainAacRuntimeAudit()
    }

    private fun recordMainAacRuntimeAudit() {
        recordMainAacSpeechSourceAudit()
        recordMainAacTimingAudit()
        recordMainAacAutoReturnAudit()
    }

    private fun recordMainAacSpeechSourceAudit() {
        val auditIds = listOf(
            "left_arm",
            "right_arm",
            "left_leg",
            "right_leg",
            "arm_shoulder",
            "arm_elbow",
            "arm_wrist",
            "arm_palm",
            "leg_hip",
            "leg_knee",
            "leg_ankle",
            "leg_foot"
        )
        auditIds.forEach { itemId ->
            val item = mainAacItemsById[itemId]
            if (item == null) {
                logTechnical(TAG, "AAC_SPEECH_SOURCE_AUDIT id=$itemId missing=true")
                return@forEach
            }
            val resolvedLabel = AacLocalizedTextResolver.resolveLabel(item, "sl")
            val resolvedSpeech = AacLocalizedTextResolver.resolveSpeakText(item, "sl")
            val builderSpeech = AacSentenceBuilder.buildSlovenianSentence(listOf(item)).trim()
            logTechnical(
                TAG,
                "AAC_SPEECH_SOURCE_AUDIT id=${item.id} label='$resolvedLabel' " +
                    "speechText='${item.speakTextSl.orEmpty().ifBlank { item.speechText.orEmpty() }}' " +
                    "sentenceBuilder='$builderSpeech' resolved='$resolvedSpeech'"
            )
        }
    }

    private fun recordMainAacTimingAudit() {
        val questionDelayRaw = getSharedPreferences(PREFS_FILE, MODE_PRIVATE)
            .all[KEY_AAC_VOICE_ASSISTANT_QUESTION_DELAY_MS]
        val questionDelayMs = mainAacVoiceAssistantQuestionDelayMs()
        logTechnical(
            TAG,
            "AAC_TIMING_AUDIT questionDelayKey=$KEY_AAC_VOICE_ASSISTANT_QUESTION_DELAY_MS " +
                "raw=$questionDelayRaw runtimeMs=$questionDelayMs defaultMs=$DEFAULT_AAC_VOICE_ASSISTANT_QUESTION_DELAY_MS " +
                "usedBy=schedulePendingMainAacVoiceAssistantQuestionAfterSpeech"
        )
    }

    private fun recordMainAacAutoReturnAudit() {
        val guidedPrefs = getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
        val speechPrefs = getSharedPreferences(AacSpeechTimingSettings.PREFS_FILE, MODE_PRIVATE)
        val timingSettings = AacSpeechTimingSettings.read(this)
        logTechnical(
            TAG,
            "AAC_AUTO_RETURN_AUDIT guidedKey=$KEY_AAC_GUIDED_AUTO_COMPLETE_TIMEOUT_MS " +
                "guidedRaw=${guidedPrefs.all[KEY_AAC_GUIDED_AUTO_COMPLETE_TIMEOUT_MS]} " +
                "guidedRuntimeMs=${mainAacGuidedAutoCompleteTimeoutMs()} " +
                "guidedDefaultMs=$DEFAULT_AAC_GUIDED_AUTO_COMPLETE_TIMEOUT_MS"
        )
        logTechnical(
            TAG,
            "AAC_AUTO_RETURN_AUDIT partialEnabledKey=${AacSpeechTimingSettings.PREF_PARTIAL_SENTENCE_AUTO_RETURN_ENABLED} " +
                "partialEnabled=${timingSettings.partialSentenceAutoReturnEnabled} " +
                "partialDelayKey=${AacSpeechTimingSettings.PREF_PARTIAL_SENTENCE_AUTO_RETURN_MS} " +
                "partialRaw=${speechPrefs.all[AacSpeechTimingSettings.PREF_PARTIAL_SENTENCE_AUTO_RETURN_MS]} " +
                "partialRuntimeMs=${timingSettings.partialSentenceAutoReturnMs} " +
                "partialDefaultMs=${AacSpeechTimingSettings.DEFAULT_PARTIAL_SENTENCE_AUTO_RETURN_MS} " +
                "returnToRootKey=${AacSpeechTimingSettings.PREF_RETURN_TO_ROOT_AFTER_SENTENCE_ENABLED} " +
                "returnToRoot=${timingSettings.returnToRootAfterSentenceEnabled}"
        )
    }

    private fun ensureMainAacGridBindings() {
        val gridSize = mainAacSelectedGridSize()
        if (
            ::mainAacTileBindings.isInitialized &&
            configuredMainAacGridSize == gridSize &&
            mainAacTileBindings.size == gridSize * gridSize
        ) {
            return
        }

        configuredMainAacGridSize = gridSize
        mainAacGridContainer.removeAllViews()
        mainAacGridContainer.orientation = LinearLayout.VERTICAL
        mainAacGridContainer.setOnLongClickListener {
            resetMainAacRoot()
            true
        }

        val bindings = mutableListOf<MainAacTileBinding>()
        repeat(gridSize) { rowIndex ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(0xFF232A31.toInt())
                minimumHeight = 0
                setPadding(dp(1), dp(1), dp(1), dp(1))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                ).apply {
                    if (rowIndex < gridSize - 1) bottomMargin = dp(1)
                }
            }
            repeat(gridSize) { columnIndex ->
                val tile = createMainAacTileView(gridSize).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        1f
                    ).apply {
                        if (columnIndex > 0) leftMargin = dp(1)
                    }
                }
                row.addView(tile)
                bindings += MainAacTileBinding.from(tile)
            }
            mainAacGridContainer.addView(row)
        }
        mainAacTileBindings = bindings
    }

    private fun createMainAacTileView(gridSize: Int): FrameLayout {
        val iconTextSize = when (gridSize) {
            3 -> 46f
            4 -> 42f
            5 -> 32f
            else -> 20f
        }
        val labelTextSize = when (gridSize) {
            3 -> 13f
            4 -> 12f
            5 -> 10f
            else -> 7f
        }
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(0xFF34414D.toInt())
                cornerRadius = 0f
            }
            minimumHeight = 0
            isClickable = true
            isFocusable = true
            setPadding(dp(1), dp(1), dp(1), dp(1))
            addView(TextView(context).apply {
                minimumHeight = 0
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                gravity = android.view.Gravity.CENTER
                includeFontPadding = false
                setTextColor(0xFFF4F7FA.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, iconTextSize)
            })
            addView(TextView(context).apply {
                minimumHeight = 0
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = android.view.Gravity.BOTTOM
                }
                gravity = android.view.Gravity.CENTER
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                includeFontPadding = false
                ellipsize = TextUtils.TruncateAt.END
                maxLines = 1
                setPadding(dp(1), 0, dp(1), dp(1))
                setShadowLayer(3f, 0f, 1f, 0xFF000000.toInt())
                setTextColor(0xFFFFF56A.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, labelTextSize)
                TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                    this,
                    minOf(7, labelTextSize.toInt() - 1).coerceAtLeast(1),
                    labelTextSize.toInt(),
                    1,
                    TypedValue.COMPLEX_UNIT_SP
                )
                setTypeface(typeface, Typeface.BOLD)
            })
        }
    }

    private fun showMainAacItems(items: List<AacItem>, resetPaging: Boolean = true) {
        ensureMainAacGridBindings()
        if (resetPaging) {
            currentMainAacGridPageIndex = 0
        }
        currentMainAacOrderedItems = items
        val visibleItems = mainAacVisiblePageItems(items)
        lastMainAacFinalItemCountAfterCap = visibleItems.size
        currentMainAacItems = visibleItems
        val languageCode = AacLanguageResolver.displayLanguage(this)
        lastMainAacRenderedLanguage = languageCode
        val topSuggestionItemId = mainAacTopSuggestionItemId(visibleItems)
        val displaySlots = mainAacDisplaySlots(visibleItems)
        mainAacTileBindings.forEachIndexed { index, binding ->
            val item = displaySlots.getOrNull(index)
            binding.item = item
            binding.view.visibility = View.VISIBLE
            item?.let {
                binding.view.background = mainAacTileBackgroundFor(it)
                binding.view.isEnabled = true
                bindMainAacItemLabel(binding, it, languageCode, topSuggestionItemId)
                bindMainAacIcon(binding, it)
                binding.view.setOnClickListener(null)
                binding.view.setOnTouchListener { _, event ->
                    handleMainAacTileTouch(event, item)
                }
            } ?: run {
                binding.view.contentDescription = null
                binding.view.background = mainAacTileBackgroundFor(null)
                binding.view.isEnabled = false
                binding.view.findViewWithTag<ImageView>("aac-no-label-image")?.apply { setImageDrawable(null);visibility=View.GONE }
                binding.view.alpha = 0.45f
                binding.view.scaleX = 1f
                binding.view.scaleY = 1f
                binding.view.findViewWithTag<ImageView>("aac-no-label-image")?.apply { setImageDrawable(null);visibility=View.GONE }
                bindMainAacOverlayLabel(binding.label, "")
                binding.icon?.apply {
                    setCompoundDrawables(null, null, null, null)
                    text = ""
                }
                binding.view.setOnClickListener(null)
                binding.view.setOnTouchListener(null)
            }
        }
        refreshMainAacInputLockVisualState()
        logMainAacGridDebug(
            boundItemCount = visibleItems.size,
            visibleTileCount = mainAacTileBindings.count { it.view.visibility == View.VISIBLE }
        )
        mainAacGridContainer.post {
            logMainAacGridDebug(
                boundItemCount = currentMainAacItems.size,
                visibleTileCount = mainAacTileBindings.count { it.view.visibility == View.VISIBLE }
            )
        }
        com.rehab2.aac.LiveTestSession.record("page_shown")
        observeMainPageOpened()
    }

    private var lastObservedMainPage = ""
    private fun observeMainAac(type: AacEventType, itemId: String? = null, page: String = currentMainAacPageDebugId) {
        if (!AacObservation.isEnabled(this)) return
        runCatching {
            AacObservation.record(this, "MainActivity", type, itemId, page, mainAacSelectedGridSize(), getActiveSpeechLanguage(),
                if (type == AacEventType.SENTENCE_SPOKEN) mainAacSentenceManager.getItems().map { it.conceptId } else emptyList())
        }
    }

    private fun observeMainPageOpened() {
        if (!AacObservation.isEnabled(this)) return
        val key = "$currentMainAacPageDebugId:$currentMainAacGridPageIndex"
        if (key != lastObservedMainPage) { observeMainAac(AacEventType.PAGE_OPENED, page = key); lastObservedMainPage = key }
    }

    private fun bindMainAacOverlayLabel(labelView: TextView, label: CharSequence) {
        val value = label.toString().trim()
        labelView.text = value
        labelView.visibility = if (value.isBlank() || com.rehab2.aac.AacIconPresentation.hidden(this)) View.GONE else View.VISIBLE
    }

    private fun bindMainAacItemLabel(
        binding: MainAacTileBinding,
        item: AacItem,
        languageCode: String,
        topSuggestionItemId: String?
    ) {
        binding.view.contentDescription = mainAacDisplayLabel(item, languageCode, topSuggestionItemId)
        val mode = fixedMainAacAnswerDisplayMode(item)
        (binding.label.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
            val gravity = if (mode == "text") android.view.Gravity.CENTER else android.view.Gravity.BOTTOM
            if (params.gravity != gravity) {
                params.gravity = gravity
                binding.label.layoutParams = params
            }
        }
        val label = if (mode == "symbol") "" else mainAacDisplayLabel(item, languageCode, topSuggestionItemId)
        bindMainAacOverlayLabel(binding.label, label)
    }

    private fun currentMainAacPageSnapshot(
        selectedItemId: String?,
        questionTextOverride: String? = null
    ): MainAacHistoryEntry {
        val questionText = questionTextOverride ?: if (
            ::mainAacQuestionText.isInitialized &&
            mainAacQuestionText.visibility == View.VISIBLE
        ) {
            mainAacQuestionText.text?.toString().orEmpty()
        } else {
            ""
        }
        val displaySlots = if (::mainAacTileBindings.isInitialized) {
            mainAacTileBindings.map { binding -> binding.item }
        } else {
            emptyList()
        }
        return MainAacHistoryEntry(
            items = currentMainAacOrderedItems.ifEmpty { currentMainAacItems },
            selectedItemId = selectedItemId,
            pageDebugId = currentMainAacPageDebugId,
            questionText = questionText,
            displaySlots = displaySlots,
            gridPageIndex = currentMainAacGridPageIndex,
            conversationItems = currentMainAacConversationItems,
            modifierItemsByGroup = currentMainAacModifierItemsByGroup.toMap()
        )
    }

    private fun restoreMainAacPageSnapshot(page: MainAacHistoryEntry) {
        ensureMainAacGridBindings()
        currentMainAacPageDebugId = page.pageDebugId
        selectedMainAacItemId = page.selectedItemId
        currentMainAacOrderedItems = page.items
        currentMainAacGridPageIndex = page.gridPageIndex
        mainAacVisiblePageItems(page.items) // Restore the content page count/index for navigation.
        currentMainAacItems = page.displaySlots.filterNotNull()
        lastMainAacFinalItemCountAfterCap = currentMainAacItems.size
        val languageCode = AacLanguageResolver.displayLanguage(this)
        lastMainAacRenderedLanguage = languageCode
        val topSuggestionItemId = mainAacTopSuggestionItemId(currentMainAacItems)
        mainAacTileBindings.forEachIndexed { index, binding ->
            val item = page.displaySlots.getOrNull(index)
            binding.item = item
            binding.view.visibility = View.VISIBLE
            item?.let {
                binding.view.background = mainAacTileBackgroundFor(it)
                binding.view.isEnabled = true
                bindMainAacItemLabel(binding, it, languageCode, topSuggestionItemId)
                bindMainAacIcon(binding, it)
                binding.view.setOnClickListener(null)
                binding.view.setOnTouchListener { _, event ->
                    handleMainAacTileTouch(event, item)
                }
            } ?: run {
                binding.view.contentDescription = null
                binding.view.background = mainAacTileBackgroundFor(null)
                binding.view.isEnabled = false
                binding.view.alpha = 0.45f
                binding.view.scaleX = 1f
                binding.view.scaleY = 1f
                binding.view.findViewWithTag<ImageView>("aac-no-label-image")?.apply { setImageDrawable(null);visibility=View.GONE }
                bindMainAacOverlayLabel(binding.label, "")
                binding.icon?.apply {
                    setCompoundDrawables(null, null, null, null)
                    text = ""
                }
                binding.view.setOnClickListener(null)
                binding.view.setOnTouchListener(null)
            }
        }
        mainAacQuestionRevealRunnable?.let(mainHandler::removeCallbacks)
        mainAacQuestionRevealRunnable = null
        if (::mainAacQuestionText.isInitialized) {
            if (page.questionText.isBlank()) {
                mainAacQuestionText.text = ""
                mainAacQuestionText.visibility = View.GONE
            } else {
                mainAacQuestionText.text = page.questionText
                mainAacQuestionText.visibility = View.VISIBLE
            }
        }
        refreshMainAacInputLockVisualState()
        logMainAacGridDebug(
            boundItemCount = currentMainAacItems.size,
            visibleTileCount = mainAacTileBindings.count { it.view.visibility == View.VISIBLE }
        )
        mainAacGridContainer.post {
            logMainAacGridDebug(
                boundItemCount = currentMainAacItems.size,
                visibleTileCount = mainAacTileBindings.count { it.view.visibility == View.VISIBLE }
            )
        }
        com.rehab2.aac.LiveTestSession.record("page_shown")
        observeMainPageOpened()
    }

    private fun lockMainAacInput() {
        // Speech is interruptible. Keep selection feedback without disabling navigation.
        isMainAacInputLocked = false
        mainHandler.removeCallbacks(mainAacInputUnlockRunnable)
        refreshMainAacInputLockVisualState()
    }

    private fun unlockMainAacInput() {
        com.rehab2.aac.LiveTestSession.record("input_ready")
        recordLastAudioEvent("AAC input unlocked")
        mainHandler.removeCallbacks(mainAacInputUnlockRunnable)
        isMainAacInputLocked = false
        selectedMainAacItemId = null
        refreshMainAacInputLockVisualState()
    }

    private fun completeMainAacSpeechLock() {
        val resetAfterSpeech = shouldResetMainAacRootAfterSpeech
        val showHelpShortcuts = pendingMainAacHelpShortcuts
        shouldResetMainAacRootAfterSpeech = false
        pendingMainAacHelpShortcuts = false
        unlockMainAacInput()
        if (showHelpShortcuts) {
            openMainAacHelpShortcuts()
        } else if (resetAfterSpeech) {
            resetMainAacAfterTerminalSpeech()
        }
    }

    private fun refreshMainAacInputLockVisualState() {
        if (!::mainAacTileBindings.isInitialized) return
        mainAacTileBindings.forEach { binding ->
            if (binding.item != null) {
                binding.view.isEnabled = true
                val isSelected = selectedMainAacItemId != null && binding.item?.id == selectedMainAacItemId
                binding.view.alpha = when {
                    isSelected -> 1f
                    isMainAacInputLocked -> 0.62f
                    else -> 1f
                }
                binding.view.scaleX = if (isSelected && binding.item?.fixedTopRowPosition == null) 1.05f else 1f
                binding.view.scaleY = if (isSelected && binding.item?.fixedTopRowPosition == null) 1.05f else 1f
            }
        }
    }

    private fun showPreviousMainAacItems() {
        if (mainAacHistory.isEmpty()) {
            return
        }
        val previousPage = mainAacHistory.removeLast()
        isMainAacTerminalSelectionAccepted = false
        currentMainAacConversationItems = previousPage.conversationItems
        currentMainAacConversationParentItem = currentMainAacConversationItems.firstOrNull()
        currentMainAacModifierItemsByGroup.clear()
        currentMainAacModifierItemsByGroup.putAll(previousPage.modifierItemsByGroup)
        cancelMainAacGuidedAutoComplete()
        restoreMainAacPageSnapshot(previousPage)
    }

    private fun showPreviousMainAacGridPage() {
        if (isMainAacInputLocked) {
            return
        }
        if (currentMainAacGridPageIndex <= 0) {
            return
        }
        currentMainAacGridPageIndex -= 1
        showMainAacItems(currentMainAacOrderedItems, resetPaging = false)
    }

    private fun showNextMainAacGridPage() {
        if (isMainAacInputLocked) {
            return
        }
        if (currentMainAacGridPageIndex >= lastMainAacGridPageCount - 1) {
            return
        }
        currentMainAacGridPageIndex += 1
        showMainAacItems(currentMainAacOrderedItems, resetPaging = false)
    }

    private fun handleMainAacTileTouch(event: MotionEvent, item: AacItem): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                mainAacTouchStartX = event.rawX
                mainAacTouchStartY = event.rawY
                return true
            }
            MotionEvent.ACTION_UP -> {
                val previousSelectedItemId = selectedMainAacItemId
                val deltaX = event.rawX - mainAacTouchStartX
                val deltaY = event.rawY - mainAacTouchStartY
                val absDeltaX = if (deltaX < 0) -deltaX else deltaX
                val absDeltaY = if (deltaY < 0) -deltaY else deltaY
                mainAacTouchStartX = 0f
                mainAacTouchStartY = 0f
                if (lastMainAacGridPageCount > 1 && absDeltaX >= RADIO_SWIPE_THRESHOLD_PX && absDeltaX > absDeltaY) {
                    if (deltaX < 0) {
                        showNextMainAacGridPage()
                    } else {
                        showPreviousMainAacGridPage()
                    }
                    return true
                }
                com.rehab2.aac.LiveTestSession.record("tap", item.id)
                cancelMainAacVoiceAssistantQuestion()
                cancelMainAacGuidedAutoComplete()
                mainAacQuestionRevealRunnable?.let(mainHandler::removeCallbacks)
                mainAacQuestionRevealRunnable = null
                mainHandler.removeCallbacks(mainAacAutoSentenceSpeakRunnable)
                mainHandler.removeCallbacks(mainAacSentenceClearRunnable)
                aacAudioPlayer.interruptCurrentSpeechForNewInput()
                shouldResetMainAacRootAfterSpeech = false
                isMainAacTerminalSelectionAccepted = false
                pendingMainAacHelpShortcuts = false
                unlockMainAacInput()
                statusOrientationRequestSerial += 1
                mainAacTapId += 1
                mainAacSpeakCallNumberForTap = 0
                selectedMainAacItemIdBeforeTap = previousSelectedItemId
                hadMainAacSelectionBeforeTap = previousSelectedItemId != null ||
                    currentMainAacConversationItems.isNotEmpty()
                selectedMainAacItemId = item.id
                val languageCode = getActiveSpeechLanguage()
                val resolvedLabel = AacLocalizedTextResolver.resolveLabel(item, languageCode)
                val resolvedSpeech = AacLocalizedTextResolver.resolveSpeakTextResult(item, languageCode)
                val speechText = resolvedSpeech.text
                recordLastAudioEvent(
                    "AAC click tapId=$mainAacTapId itemId=${item.id} label=${item.labelSl} speech='${speechText.take(60)}' language=$languageCode speaksImmediately=${item.speaksImmediately}"
                )
                recordMainAacSpeechDiagnostics(
                    item = item,
                    languageCode = languageCode,
                    resolvedLabel = resolvedLabel,
                    resolvedSpeechText = speechText,
                    finalSpeechText = speechText,
                    phase = "click",
                    sourcePath = mainAacResolverSourcePath(item, languageCode, speechText, resolvedLabel)
                )
                refreshMainAacInputLockVisualState()
                val observedPage = currentMainAacPageDebugId
                handleMainAacItemAction(item)
                observeMainAac(AacEventType.ICON_ACTIVATED, item.id, observedPage)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                mainAacTouchStartX = 0f
                mainAacTouchStartY = 0f
                return true
            }
        }
        return true
    }

    private fun mainAacVisiblePageItems(items: List<AacItem>): List<AacItem> {
        val gridSize = mainAacSelectedGridSize()
        val catalog = mainAacItemsById.values
        val fixed = AacFixedTopRow.rowItems(catalog, gridSize)
        val content = AacFixedTopRow.dynamicItems(items, catalog, gridSize)
        val capacity = AacFixedTopRow.dynamicCapacity(gridSize)
        lastMainAacGridPageCount = ((content.size + capacity - 1) / capacity).coerceAtLeast(1)
        currentMainAacGridPageIndex = currentMainAacGridPageIndex.coerceIn(0, lastMainAacGridPageCount - 1)
        return fixed + content.drop(currentMainAacGridPageIndex * capacity).take(capacity)
    }

    private fun mainAacDisplaySlots(visibleItems: List<AacItem>): List<AacItem?> {
        val gridSize = mainAacSelectedGridSize()
        val slots = MutableList<AacItem?>(gridSize * gridSize) { null }
        val fixed = AacFixedTopRow.rowItems(mainAacItemsById.values, gridSize)
        fixed.forEachIndexed { index, item -> slots[index] = item }
        val fixedIds = fixed.map { it.id }.toSet()
        val content = visibleItems.filter { it.id !in fixedIds }.map { it.copy(fixedTopRowPosition = null) }
        val v4Branch = com.rehab2.aac.AacGridV4.mode(this,currentMainAacPageDebugId.removePrefix("children:")) != null
        if (currentMainAacPageDebugId in setOf("children:wc", "children:nurse_help", "children:pain", "children:feeling") &&
            applyDefaultVisualSlots(slots, content, gridSize)) return slots
        if ((AacHomeLayout.enabled(this) && mainAacHistory.isEmpty()) || v4Branch) {
            content.forEachIndexed { index, item -> if (index + gridSize < slots.size) slots[index + gridSize] = item }
            return slots
        }
        if (applyDefaultVisualSlots(slots, content, gridSize)) return slots
        val rows = if (mainAacHistory.isEmpty()) 1 until gridSize else gridSize - 1 downTo 1
        val contentSlots = rows.flatMap { row -> (0 until gridSize).map { column -> row * gridSize + column } }
        content.zip(contentSlots).forEach { (item, index) -> slots[index] = item }
        return slots
    }

    private fun applyDefaultVisualSlots(
        slots: MutableList<AacItem?>,
        items: List<AacItem>,
        gridSize: Int
    ): Boolean {
        if (gridSize != 5) {
            return false
        }
        val parentId = if (currentMainAacPageDebugId.startsWith("children:"))
            currentMainAacPageDebugId.removePrefix("children:") else normalizeMainAacKey(selectedMainAacItemId.orEmpty())
        val itemIds = items.map { item -> normalizeMainAacKey(item.id) }.toSet()
        val slotMap = AAC_DEFAULT_VISUAL_SLOTS_BY_PARENT_ID[parentId]
            ?: painSequentialSlotMapFor(items)
            ?: return false
        if (parentId !in setOf("wc", "nurse_help", "pain", "feeling") && itemIds != slotMap.keys) {
            return false
        }
        items.forEach { item ->
            val slotIndex = slotMap[normalizeMainAacKey(item.id)] ?: return@forEach
            if (slotIndex in gridSize until slots.size) slots[slotIndex] = item
        }
        val placed = slots.filterNotNull().map { it.id }.toSet()
        val free = (gridSize until slots.size).filter { slots[it] == null }
        items.filter { it.id !in placed }.zip(free).forEach { (item, slot) -> slots[slot] = item }
        return true
    }

    private fun painSequentialSlotMapFor(items: List<AacItem>): Map<String, Int>? {
        val itemIds = items.map { item -> normalizeMainAacKey(item.id) }.toSet()
        return when (itemIds) {
            AAC_PAIN_STRENGTH_VISUAL_SLOT_BY_ID.keys -> AAC_PAIN_STRENGTH_VISUAL_SLOT_BY_ID
            AAC_PAIN_TIME_VISUAL_SLOT_BY_ID.keys -> AAC_PAIN_TIME_VISUAL_SLOT_BY_ID
            else -> null
        }
    }

    private fun resetMainAacRoot() {
        mainAacHistory.clear()
        isMainAacTerminalSelectionAccepted = false
        shouldResetMainAacRootAfterSpeech = false
        pendingMainAacHelpShortcuts = false
        selectedMainAacItemId = null
        hideMainAacQuestion()
        currentMainAacConversationParentItem = null
        currentMainAacConversationItems = emptyList()
        currentMainAacModifierItemsByGroup.clear()
        cancelMainAacGuidedAutoComplete()
        val fallbackItems = buildMainAacItems()
        AacContentBootstrap.ensurePatientStartupContent(this, fallbackItems)
        val loadedItems = AacLocalJsonLoader.loadItems(this, fallbackItems)
        val items = mergeMainAacFallbackItems(fallbackItems, loadedItems)
        val startPageItems = selectMainStartPlacementItems(items)
        val coreV2HomeLayoutActive = isCoreV2HomeLayoutActive(items)
        mainAacItemsById = items.associateBy { it.id }
        val fallbackRootItems = orderedMainAacItemsWithFixedTopRow(
            items.filter { it.isRootItem && !it.isHiddenUntilParent && !isMainAacPainDetail(it) }
        )
        if (startPageItems.isEmpty()) {
            if (coreV2HomeLayoutActive) {
                currentMainAacPageDebugId = "core_v2_empty"
                updateMainAacGridSelectionDebug("core_v2_empty", emptyList())
            } else {
                currentMainAacPageDebugId = "fallback_root"
                updateMainAacGridSelectionDebug("fallback_root", fallbackRootItems)
            }
        }
        val displayItems = when {
            startPageItems.isNotEmpty() -> startPageItems
            coreV2HomeLayoutActive -> emptyList()
            else -> fallbackRootItems
        }
        showMainAacItems(displayItems)
    }

    private fun resetMainAacRootOnResume() {
        if (::mainAacTileBindings.isInitialized) {
            clearMainAacSentenceState()
            resetMainAacRoot()
        }
    }

    private fun handleMainAacItemAction(item: AacItem) {
        if((callLayoutPreview || com.rehab2.calls.CallNetwork.enabled(this)) && item.actionType=="call_contacts") {
            aacAudioPlayer.interruptCurrentSpeechForNewInput()
            val destination=Intent(this,CallContactsActivity::class.java)
            if(item.targetPageId in setOf("family","friends")) destination.putExtra("group",item.targetPageId)
            startActivity(destination)
            return
        }
        if(questionReplyPending){questionReplyPending=false;aacAudioPlayer.interruptCurrentSpeechForNewInput();unlockMainAacInput()}
        // Monitoring evidence must survive manual navigation; there is no answer panel.
        if (item.id == "no") {
            shouldResetMainAacRootAfterSpeech = false
            isMainAacTerminalSelectionAccepted = false
            pendingMainAacHelpShortcuts = false
            aacAudioPlayer.interruptCurrentSpeechForNewInput()
            cancelMainAacVoiceAssistantQuestion()
            clearMainAacSentenceState()
            unlockMainAacInput()
            if (mainAacHistory.isNotEmpty()) {
                showPreviousMainAacItems()
            } else {
                val language = getActiveSpeechLanguage()
                val text = patientText("content.aac.no", language, AacLocalizedTextResolver.resolveSpeakText(item, language))
                if (text.isNotBlank()) aacAudioPlayer.speakPatientText(text, language)
            }
            return
        }
        if (isMainAacInputLocked) {
            recordLastAudioEvent("AAC action ignored locked itemId=${item.id}")
            return
        }
        cancelMainAacVoiceAssistantQuestion()
        if (mainAacHistory.isNotEmpty() && normalizeMainAacKey(item.id) in setOf("back_to_main", "no")) {
            aacAudioPlayer.interruptCurrentSpeechForNewInput()
            showPreviousMainAacItems()
            return
        }
        if (item.id == "help") {
            speakMainAacHelp(item)
            return
        }
        if (mainAacHistory.isNotEmpty() && isMainAacGlobalDirectAction(item)) {
            clearMainAacConversationContext()
            mainAacHistory.clear()
            isMainAacTerminalSelectionAccepted = false
        }
        val v4PersonChoice = com.rehab2.aac.AacGridV4.enabled(this) &&
            currentMainAacPageDebugId in setOf("children:family_group","children:friends_group") &&
            item.id !in com.rehab2.aac.AacGridV4.home(this)
        (com.rehab2.aac.AacGridV4.mode(this,item.id) ?: "speak_label".takeIf { v4PersonChoice }
            ?: "speak".takeIf { item.id == "dont_understand" || com.rehab2.aac.AacGridV4.enabled(this) })?.let { mode ->
            aacAudioPlayer.interruptCurrentSpeechForNewInput()
            clearMainAacConversationContext()
            clearMainAacSentenceState()
            val children=if (item.id == "dont_understand") emptyList() else mainAacChildrenFor(item)
            shouldResetMainAacRootAfterSpeech = children.isEmpty()
            recordMainAacUsage(item)
            if(children.isNotEmpty()) {
                mainAacHistory.addLast(currentMainAacPageSnapshot(selectedMainAacItemIdBeforeTap))
                currentMainAacPageDebugId="children:${item.id}"
                isMainAacTerminalSelectionAccepted=false
                showMainAacItems(children)
            }
            if(mode!="navigate_only" && AacSpeechTimingSettings.read(this).speakSingleIconEnabled) {
                val language=getActiveSpeechLanguage()
                val text=if(item.id=="dont_understand") {
                    patientText("content.aac.dontUnderstand", language, AacLocalizedTextResolver.resolveSpeakText(item, language))
                } else if(mode=="speak_label") AacLocalizedTextResolver.resolveLabel(item,language) else AacLocalizedTextResolver.resolveSpeakText(item,language)
                if(text.isNotBlank()) {
                    shouldLockMainAacInputOnSpeechStart=false
                    speakMainAacTextOnce("v4_direct",item.id,text,language)
                } else completeMainAacSpeechLock()
            } else completeMainAacSpeechLock()
            return
        }
        val targetPageItems = mainAacPageItems(item.targetPageId)
        if (targetPageItems.isNotEmpty()) {
            val previousPage = currentMainAacPageSnapshot(selectedMainAacItemIdBeforeTap)
            recordLastAudioEvent("AAC opens target page itemId=${item.id} target=${item.targetPageId}")
            isMainAacTerminalSelectionAccepted = false
            selectedMainAacItemId = item.id
            updateMainAacConversationContextForBranch(item)
            prepareMainAacContextPrompt(item)
            mainAacHistory.addLast(previousPage)
            currentMainAacPageDebugId = item.targetPageId
            showMainAacItems(targetPageItems)
            captureMainAacVoiceAssistantNextPageSnapshot()
            return
        }

        val childItems = mainAacChildrenFor(item)
        val canOpenChildItems = item.opensSubicons ||
            item.children.isNotEmpty() ||
            (childItems.isNotEmpty() && (mainAacHistory.isNotEmpty() || AacGuidedPromptEngine.hasFlow(item)))
        if (canOpenChildItems) {
            if (childItems.isNotEmpty()) {
                val previousPage = currentMainAacPageSnapshot(selectedMainAacItemIdBeforeTap)
                recordLastAudioEvent("AAC opens children itemId=${item.id} count=${childItems.size}")
                isMainAacTerminalSelectionAccepted = false
                selectedMainAacItemId = item.id
                updateMainAacConversationContextForBranch(item)
                prepareMainAacContextPrompt(item)
                mainAacHistory.addLast(previousPage)
                currentMainAacPageDebugId = "children:${item.id}"
                updateMainAacGridSelectionDebug(currentMainAacPageDebugId, childItems)
                showMainAacItems(childItems)
                captureMainAacVoiceAssistantNextPageSnapshot()
            }
            return
        }

        val languageCode = getActiveSpeechLanguage()
        if (mainAacHistory.isNotEmpty()) {
            if (isMainAacTerminalSelectionAccepted) {
                return
            }
            if (handleMainAacWaterModifierSelection(item, languageCode)) {
                return
            }
            if (handleMainAacGuidedFollowUpSelection(item, languageCode)) {
                return
            }
            selectedMainAacItemId = item.id
        }
        if (needsMainAacTranslation(item, languageCode)) {
            translateMainAacItemForAction(item, languageCode)
            return
        }
        handleMainAacResolvedSpeech(
            item = item,
            languageCode = languageCode,
            resolvedLabel = AacLocalizedTextResolver.resolveLabel(item, languageCode),
            resolvedSpeechText = AacLocalizedTextResolver.resolveSpeakText(item, languageCode),
            inContextFlow = mainAacHistory.isNotEmpty()
        )
    }

    private fun speakMainAacHelp(item: AacItem) {
        aacAudioPlayer.interruptCurrentSpeechForNewInput()
        clearMainAacSentenceState(clearConversationContext = false)
        val languageCode = getActiveSpeechLanguage()
        val text = patientText("content.aac.helpRequest", languageCode, AacLocalizedTextResolver.resolveSpeakText(item, languageCode))
        recordMainAacUsage(item)
        pendingMainAacHelpShortcuts = true
        shouldLockMainAacInputOnSpeechStart = true
        lockMainAacInput()
        if (text.isNotBlank()) speakMainAacTextOnce("direct_help", item.id, text, languageCode)
        else completeMainAacSpeechLock()
    }

    private fun openMainAacHelpShortcuts() {
        val shortcuts = listOf("wc_diaper_change", "pain", "please").mapNotNull { mainAacItemsById[it] }
        if (shortcuts.isEmpty() || currentMainAacPageDebugId == "help_shortcuts") return
        mainAacHistory.addLast(currentMainAacPageSnapshot(selectedMainAacItemIdBeforeTap))
        clearMainAacConversationContext()
        isMainAacTerminalSelectionAccepted = false
        currentMainAacPageDebugId = "help_shortcuts"
        updateMainAacGridSelectionDebug(currentMainAacPageDebugId, shortcuts)
        showMainAacItems(shortcuts)
    }


    private fun prepareMainAacContextPrompt(item: AacItem) {
        clearMainAacSentenceState(clearConversationContext = false)
        if (item.id in setOf("please", "please_more", "please_cigarettes", "please_blanket")) {
            hideMainAacQuestion()
            return
        }
        val languageCode = getActiveSpeechLanguage()
        val guidedPrompt = if (languageCode.trim().lowercase(Locale.ROOT) == "sl") {
            AacGuidedPromptEngine.questionFor(item,languageCode)
        } else {
            ""
        }
        val localizedPrompt = AacLocalizedTextResolver.resolveQuestion(item, languageCode).orEmpty()
        val prompt = guidedPrompt.ifBlank { localizedPrompt }
            .trim()
            .ifBlank { mainAacQuestionFallback(item, languageCode) }
        if (prompt.isBlank() && requestMainAacQuestionTranslation(item, languageCode)) {
            speakMainAacVoiceAssistantPartialThenPrompt("", languageCode, item)
            hideMainAacQuestion()
            return
        }
        if (speakMainAacVoiceAssistantPartialThenPrompt(prompt, languageCode, item)) {
            return
        }
        if (prompt.isNotBlank()) {
            showMainAacQuestion(prompt)
            shouldLockMainAacInputOnSpeechStart = false
            aacAudioPlayer.speakGuideText(prompt, languageCode)
        } else {
            val speechText = AacLocalizedTextResolver.resolveSpeakText(item, languageCode).trim()
            if (speechText.isNotBlank()) {
                shouldLockMainAacInputOnSpeechStart = false
                speakMainAacTextOnce(
                    source = "submenu_speech",
                    itemId = item.id,
                    text = speechText,
                    languageCode = languageCode
                )
            } else {
                hideMainAacQuestion()
            }
        }
    }

    private fun updateMainAacConversationContextForBranch(item: AacItem) {
        val existingItems = currentMainAacConversationItems
        val nextItems = when {
            isMainAacConversationGroup(item) -> listOf(item)
            existingItems.isNotEmpty() && isMainAacItemInCurrentConversationBranch(item) -> existingItems + item
            else -> emptyList()
        }.distinctBy { conversationItem -> conversationItem.id }
        if (nextItems.size <= 1 || !nextItems.any(::isMainAacWaterDetailItem)) {
            currentMainAacModifierItemsByGroup.clear()
        }
        currentMainAacConversationItems = nextItems
        currentMainAacConversationParentItem = nextItems.firstOrNull()
    }

    private fun clearMainAacConversationContext() {
        hideMainAacQuestion()
        currentMainAacConversationParentItem = null
        currentMainAacConversationItems = emptyList()
        currentMainAacModifierItemsByGroup.clear()
        cancelMainAacGuidedAutoComplete()
    }

    private fun showMainAacQuestion(question: String) {
        if (!::mainAacQuestionText.isInitialized) return
        val displayQuestion = com.rehab2.aac.AacPatientVoiceSettings.text(this, question, getActiveSpeechLanguage()).trim().uppercase(Locale("sl", "SI"))
        val displayMode = mainAacGuidedPromptDisplayMode()
        if (displayQuestion.isBlank() || displayMode == AAC_GUIDED_PROMPT_OFF) {
            hideMainAacQuestion()
            return
        }
        mainAacQuestionRevealRunnable?.let(mainHandler::removeCallbacks)
        mainAacQuestionRevealRunnable = null
        mainAacQuestionText.visibility = View.VISIBLE
        try {
            when (displayMode) {
                AAC_GUIDED_PROMPT_WORD_BY_WORD -> revealMainAacQuestionByWord(displayQuestion, 1)
                AAC_GUIDED_PROMPT_LETTER_BY_LETTER -> {
                    mainAacQuestionText.text = ""
                    revealMainAacQuestionByLetter(displayQuestion, 1)
                }
                else -> mainAacQuestionText.text = displayQuestion
            }
        } catch (_: Exception) {
            mainAacQuestionRevealRunnable?.let(mainHandler::removeCallbacks)
            mainAacQuestionRevealRunnable = null
            mainAacQuestionText.text = displayQuestion
            mainAacQuestionText.visibility = View.VISIBLE
        }
    }

    private fun hideMainAacQuestion() {
        if (!::mainAacQuestionText.isInitialized) return
        mainAacQuestionRevealRunnable?.let(mainHandler::removeCallbacks)
        mainAacQuestionRevealRunnable = null
        mainAacQuestionText.text = ""
        mainAacQuestionText.visibility = View.GONE
    }

    private fun revealMainAacQuestionByWord(question: String, visibleWords: Int) {
        if (!::mainAacQuestionText.isInitialized) return
        val words = question.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) {
            hideMainAacQuestion()
            return
        }
        val safeVisibleWords = visibleWords.coerceIn(1, words.size)
        mainAacQuestionText.text = words.take(safeVisibleWords).joinToString(" ")
        if (safeVisibleWords >= words.size) {
            mainAacQuestionRevealRunnable = null
            return
        }
        val revealRunnable = Runnable {
            revealMainAacQuestionByWord(question, safeVisibleWords + 1)
        }
        mainAacQuestionRevealRunnable = revealRunnable
        mainHandler.postDelayed(revealRunnable, 260L)
    }

    private fun revealMainAacQuestionByLetter(question: String, visibleChars: Int) {
        if (!::mainAacQuestionText.isInitialized) return
        if (question.isBlank()) {
            hideMainAacQuestion()
            return
        }
        val safeVisibleChars = visibleChars.coerceIn(1, question.length)
        mainAacQuestionText.text = question.take(safeVisibleChars)
        if (safeVisibleChars >= question.length) {
            mainAacQuestionRevealRunnable = null
            return
        }
        val nextVisibleChars = safeVisibleChars + 1
        val delayMs = if (question[safeVisibleChars - 1].isWhitespace()) 40L else 65L
        val revealRunnable = Runnable {
            revealMainAacQuestionByLetter(question, nextVisibleChars)
        }
        mainAacQuestionRevealRunnable = revealRunnable
        mainHandler.postDelayed(revealRunnable, delayMs)
    }

    private fun mainAacGuidedPromptDisplayMode(): String {
        val storedMode = getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
            .getString(KEY_AAC_GUIDED_PROMPT_DISPLAY_MODE, DEFAULT_AAC_GUIDED_PROMPT_DISPLAY_MODE)
            ?.trim()
            ?.uppercase(Locale.ROOT)
            .orEmpty()
        return when (storedMode) {
            AAC_GUIDED_PROMPT_OFF,
            AAC_GUIDED_PROMPT_FULL_TEXT,
            AAC_GUIDED_PROMPT_WORD_BY_WORD,
            AAC_GUIDED_PROMPT_LETTER_BY_LETTER -> storedMode
            else -> DEFAULT_AAC_GUIDED_PROMPT_DISPLAY_MODE
        }
    }

    @Suppress("unused")
    private fun saveMainAacGuidedPromptDisplayMode(displayMode: String): Boolean {
        val normalizedMode = displayMode.trim().uppercase(Locale.ROOT)
        val safeMode = when (normalizedMode) {
            AAC_GUIDED_PROMPT_OFF,
            AAC_GUIDED_PROMPT_FULL_TEXT,
            AAC_GUIDED_PROMPT_WORD_BY_WORD,
            AAC_GUIDED_PROMPT_LETTER_BY_LETTER -> normalizedMode
            else -> DEFAULT_AAC_GUIDED_PROMPT_DISPLAY_MODE
        }
        return getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
            .edit()
            .putString(KEY_AAC_GUIDED_PROMPT_DISPLAY_MODE, safeMode)
            .commit()
    }

    private fun mainAacGuidedAutoCompleteTimeoutMs(): Long {
        val rawValue = getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
            .all[KEY_AAC_GUIDED_AUTO_COMPLETE_TIMEOUT_MS]
        val timeoutMs = when (rawValue) {
            is Number -> rawValue.toLong()
            is String -> rawValue.trim().toLongOrNull()
            else -> DEFAULT_AAC_GUIDED_AUTO_COMPLETE_TIMEOUT_MS
        }
        return when (timeoutMs) {
            0L,
            500L,
            1_000L,
            1_500L,
            2_000L,
            3_000L,
            5_000L -> timeoutMs
            else -> DEFAULT_AAC_GUIDED_AUTO_COMPLETE_TIMEOUT_MS
        }
    }

    private fun mainAacVoiceAssistantQuestionDelayMs(): Long {
        val rawValue = getSharedPreferences(PREFS_FILE, MODE_PRIVATE)
            .all[KEY_AAC_VOICE_ASSISTANT_QUESTION_DELAY_MS]
        val delayMs = when (rawValue) {
            is Number -> rawValue.toLong()
            is String -> rawValue.trim().toLongOrNull()
            else -> DEFAULT_AAC_VOICE_ASSISTANT_QUESTION_DELAY_MS
        }
        return when (delayMs) {
            0L,
            500L,
            750L,
            1_000L,
            1_500L,
            2_000L,
            2_500L,
            3_000L -> delayMs
            else -> DEFAULT_AAC_VOICE_ASSISTANT_QUESTION_DELAY_MS
        }
    }

    private fun handleMainAacResolvedSpeech(
        item: AacItem,
        languageCode: String,
        resolvedLabel: String,
        resolvedSpeechText: String,
        inContextFlow: Boolean
    ) {
        mainHandler.removeCallbacks(mainAacAutoSentenceSpeakRunnable)
        mainHandler.removeCallbacks(mainAacSentenceClearRunnable)
        recordLastAudioEvent(
            "AAC resolved tapId=$mainAacTapId itemId=${item.id} speech='${resolvedSpeechText.take(60)}' language=$languageCode inContext=$inContextFlow"
        )
        recordMainAacSpeechDiagnostics(
            item = item,
            languageCode = languageCode,
            resolvedLabel = resolvedLabel,
            resolvedSpeechText = resolvedSpeechText,
            finalSpeechText = resolvedSpeechText,
            phase = "resolved",
            sourcePath = mainAacResolverSourcePath(item, languageCode, resolvedSpeechText, resolvedLabel)
        )
        if (inContextFlow && (item.addsToSentence || AacGuidedPromptEngine.isFollowUpAnswer(item))) {
            selectedMainAacItemId = item.id
            recordMainAacUsage(item)
            if (isMainAacTerminalChild(item)) {
                cancelMainAacGuidedAutoComplete()
                val terminalStep = mainAacVoiceAssistantTerminalStep(
                    item = item,
                    languageCode = languageCode,
                    resolvedLabel = resolvedLabel,
                    resolvedSpeechText = resolvedSpeechText
                )
                if (terminalStep.finalSpeechText.isNotBlank()) {
                    recordMainAacSpeechDiagnostics(
                        item = item,
                        languageCode = languageCode,
                        resolvedLabel = resolvedLabel,
                        resolvedSpeechText = resolvedSpeechText,
                        finalSpeechText = terminalStep.finalSpeechText,
                        phase = "terminal",
                        sourcePath = mainAacFinalSpeechSourcePath(
                            item = item,
                            languageCode = languageCode,
                            resolvedLabel = resolvedLabel,
                            resolvedSpeechText = resolvedSpeechText,
                            finalSpeechText = terminalStep.finalSpeechText
                        )
                    )
                    shouldLockMainAacInputOnSpeechStart = true
                    lockMainAacInput()
                    speakMainAacTextOnce(
                        source = "terminal_child",
                        itemId = item.id,
                        text = terminalStep.finalSpeechText,
                        languageCode = languageCode
                    )
                    shouldResetMainAacRootAfterSpeech = true
                } else {
                    recordLastAudioEvent("AAC no speech tapId=$mainAacTapId itemId=${item.id} reason=blank_terminal_child")
                }
                clearMainAacSentenceState()
                return
            }
            val speechText = mainAacNaturalConversationSpeech(
                item = item,
                languageCode = languageCode,
                resolvedLabel = resolvedLabel,
                resolvedSpeechText = resolvedSpeechText
            )
            val finalSpeechText = resolvedSpeechText
                .ifBlank { mainAacSentenceBuilderSpeech(item, languageCode) }
                .ifBlank { speechText.ifBlank { resolvedLabel } }
            recordMainAacSpeechDiagnostics(
                item = item,
                languageCode = languageCode,
                resolvedLabel = resolvedLabel,
                resolvedSpeechText = resolvedSpeechText,
                finalSpeechText = finalSpeechText,
                phase = "context",
                sourcePath = mainAacFinalSpeechSourcePath(
                    item = item,
                    languageCode = languageCode,
                    resolvedLabel = resolvedLabel,
                    resolvedSpeechText = resolvedSpeechText,
                    finalSpeechText = finalSpeechText
                )
            )
            if (!scheduleMainAacGuidedAutoComplete(finalSpeechText, languageCode) &&
                mainAacGuidedAutoCompleteTimeoutMs() > 0L
            ) {
                speakMainAacGuidedAutoCompleteSentence(finalSpeechText, languageCode)
            }
            return
        }
        if (resolvedSpeechText.isNotBlank()) {
            recordMainAacSpeechDiagnostics(
                item = item,
                languageCode = languageCode,
                resolvedLabel = resolvedLabel,
                resolvedSpeechText = resolvedSpeechText,
                finalSpeechText = resolvedSpeechText,
                phase = "direct",
                sourcePath = mainAacResolverSourcePath(item, languageCode, resolvedSpeechText, resolvedLabel)
            )
            selectedMainAacItemId = item.id
            recordMainAacUsage(item)
            shouldLockMainAacInputOnSpeechStart = true
            lockMainAacInput()
            speakMainAacTextOnce(
                source = "direct_terminal",
                itemId = item.id,
                text = resolvedSpeechText,
                languageCode = languageCode,
                delayMs = if (item.fixedTopRowPosition != null) {
                    AacSpeechTimingSettings.read(this).fixedTopRowSpeakDelayMs
                } else {
                    0L
                }
            )
            shouldResetMainAacRootAfterSpeech = true
        } else {
            recordLastAudioEvent("AAC no speech: blank resolved text itemId=${item.id}")
        }
        clearMainAacSentenceState()
    }

    private fun isMainAacTerminalChild(item: AacItem): Boolean {
        return mainAacHistory.isNotEmpty() &&
            item.targetPageId.isBlank() &&
            item.children.isEmpty() &&
            !item.opensSubicons &&
            mainAacChildrenFor(item).isEmpty()
    }

    private fun speakMainAacTextOnce(
        source: String,
        itemId: String,
        text: String,
        languageCode: String,
        delayMs: Long = 0L
    ) {
        if(callMedia!=null){val item=mainAacItemsById[itemId];callMedia?.symbol(text,item?.let{com.rehab2.aac.AacPatientImages.resolve(this,it)})}
        mainAacSpeakCallNumberForTap += 1
        recordLastAudioEvent(
            "AAC speakCall #$mainAacSpeakCallNumberForTap tapId=$mainAacTapId source=$source itemId=$itemId delayMs=$delayMs resolvedSpeechText='${text.take(80)}' language=$languageCode"
        )
        // A selected utterance starts immediately; do not retain anonymous delayed requests.
        aacAudioPlayer.speakPatientText(text, languageCode)
    }

    private fun recordMainAacSpeechDiagnostics(
        item: AacItem,
        languageCode: String,
        resolvedLabel: String,
        resolvedSpeechText: String,
        finalSpeechText: String,
        phase: String,
        sourcePath: String
    ) {
        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        recordLastAudioEvent(
            "AAC speech diag phase=$phase itemId=${item.id} labelSl='${item.labelSl}' speechTextSl='${item.speakTextSl.orEmpty().take(70)}' speechText='${item.speechText.orEmpty().take(70)}' resolved='${resolvedSpeechText.take(70)}'"
        )
        recordLastAudioEvent(
            "AAC speech diag itemId=${item.id} final='${finalSpeechText.take(70)}' sourcePath=$sourcePath language=$normalizedLanguage labelResolved='${resolvedLabel.take(50)}' imagePath='${item.imagePath}' iconSource=${item.iconSource}"
        )
    }

    private fun mainAacFinalSpeechSourcePath(
        item: AacItem,
        languageCode: String,
        resolvedLabel: String,
        resolvedSpeechText: String,
        finalSpeechText: String
    ): String {
        val finalText = finalSpeechText.trim()
        val resolvedText = resolvedSpeechText.trim()
        if (finalText.isBlank()) return "fallback blank"
        if (resolvedText.isNotBlank() && finalText == resolvedText) {
            return mainAacResolverSourcePath(item, languageCode, resolvedText, resolvedLabel)
        }
        val sentenceBuilderSpeech = mainAacSentenceBuilderSpeech(item, languageCode)
        if (sentenceBuilderSpeech.isNotBlank() && finalText == sentenceBuilderSpeech) {
            return "sentenceBuilder"
        }
        if (finalText == resolvedLabel.trim()) {
            return "fallback label"
        }
        return "resolver/naturalConversation"
    }

    private fun mainAacResolverSourcePath(
        item: AacItem,
        languageCode: String,
        resolvedSpeechText: String,
        resolvedLabel: String
    ): String {
        val resolvedText = resolvedSpeechText.trim()
        if (resolvedText.isBlank()) return "resolver blank"
        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        fun matches(value: String?): Boolean = value?.trim()?.takeIf { it.isNotBlank() } == resolvedText
        return when {
            matches(item.speechTextByLanguage[normalizedLanguage]) -> "resolver speechTextByLanguage[$normalizedLanguage]"
            normalizedLanguage == AacLanguageResolver.DEFAULT_LANGUAGE_CODE && matches(item.speakTextSl) -> "resolver speakTextSl"
            normalizedLanguage == AacLanguageResolver.DEFAULT_LANGUAGE_CODE && matches(item.speechText) -> "resolver speechText"
            normalizedLanguage == "uk" && matches(item.speakTextUk) -> "resolver speakTextUk"
            matches(resolvedLabel) -> "fallback label"
            else -> "resolver"
        }
    }

    private fun mainAacQuestionFallback(item: AacItem, languageCode: String): String {
        if (AacLanguageResolver.normalize(languageCode) !in com.rehab2.settings.L10n.supported()) {
            return ""
        }
        if (isMainAacWaterDetailItem(item)) {
            return patientText("content.guide.waterKind",languageCode)
        }
        AacGuidedPromptEngine.questionFor(item,languageCode).takeIf { it.isNotBlank() }?.let { return it }
        if (isMainAacDrinkIntent(item)) {
            return patientText("content.guide.drinkWant",languageCode)
        }
        if (!isMainAacConversationGroup(item)) {
            return ""
        }
        return AacQuestionEngine.nextQuestion(mainAacConversationTokens(item, null),languageCode).orEmpty()
    }

    private fun requestMainAacQuestionTranslation(item: AacItem, languageCode: String): Boolean {
        val normalizedLanguage = AacLanguageResolver.normalize(languageCode)
        if (normalizedLanguage.isBlank() || normalizedLanguage == AacLanguageResolver.DEFAULT_LANGUAGE_CODE) {
            return false
        }
        if (!AacStoredTranslationCache.needsTranslationRefresh(item, normalizedLanguage)) {
            return false
        }
        val translationOwner = com.rehab2.aac.AacPatientImages.store(this).currentPatientId()
        val translationKey = "$translationOwner:${item.id}:$normalizedLanguage:question"
        if (!pendingMainAacTranslationKeys.begin(translationKey, mainAacTapId.toLong())) return true
        Thread {
            val translation = AacStoredTranslationCache.ensureTranslation(
                context = applicationContext,
                item = item,
                languageCode = normalizedLanguage
            )
            mainHandler.post {
                if (!pendingMainAacTranslationKeys.complete(translationKey, mainAacTapId.toLong()) || isFinishing || isDestroyed ||
                    translationOwner != com.rehab2.aac.AacPatientImages.store(this).currentPatientId() || normalizedLanguage != getActiveSpeechLanguage()) return@post
                val questionText = translation?.questionText?.trim().orEmpty()
                if (translation == null || questionText.isBlank()) {
                    recordLastAudioEvent("AAC missing translated question itemId=${item.id} language=$normalizedLanguage")
                    return@post
                }
                val updatedItem = item.copy(
                    labelByLanguage = item.labelByLanguage + (normalizedLanguage to translation.label),
                    speechTextByLanguage = item.speechTextByLanguage + (normalizedLanguage to translation.speechText),
                    questionByLanguage = item.questionByLanguage + (normalizedLanguage to questionText),
                    translationCacheMeta = translation.cacheEntry?.let { cacheEntry ->
                        item.translationCacheMeta + (normalizedLanguage to cacheEntry)
                    } ?: item.translationCacheMeta,
                    translationGenerated = true,
                    translationSource = "ai"
                )
                replaceMainAacItem(updatedItem)
                if (selectedMainAacItemId == item.id) {
                    showMainAacQuestion(questionText)
                    shouldLockMainAacInputOnSpeechStart = false
                    aacAudioPlayer.speakGuideText(questionText, normalizedLanguage)
                }
            }
        }.start()
        return true
    }

    private fun handleMainAacWaterModifierSelection(item: AacItem, languageCode: String): Boolean {
        val modifierGroup = mainAacWaterModifierGroup(item) ?: return false
        if (!currentMainAacConversationItems.any(::isMainAacWaterDetailItem)) {
            return false
        }

        selectedMainAacItemId = item.id
        recordMainAacUsage(item)
        currentMainAacModifierItemsByGroup[modifierGroup] = item
        currentMainAacConversationItems = (
            currentMainAacConversationItems.filter { existingItem ->
                mainAacWaterModifierGroup(existingItem) != modifierGroup
            } + item
        ).distinctBy { conversationItem -> conversationItem.id }

        val temperatureItem = currentMainAacModifierItemsByGroup[MAIN_AAC_WATER_TEMPERATURE_GROUP]
        val carbonationItem = currentMainAacModifierItemsByGroup[MAIN_AAC_WATER_CARBONATION_GROUP]
        val sentence = mainAacWaterModifierSentence(temperatureItem, carbonationItem, languageCode)
        if (sentence.isNotBlank()) {
            if (!scheduleMainAacGuidedAutoComplete(sentence, languageCode) &&
                mainAacGuidedAutoCompleteTimeoutMs() > 0L
            ) {
                speakMainAacGuidedAutoCompleteSentence(sentence, languageCode)
            }
        }
        if (temperatureItem != null && carbonationItem != null) {
            return true
        }

        val prompt = if (temperatureItem == null) {
            patientText("content.aac.waterTemperature", languageCode)
        } else {
            patientText("content.aac.waterCarbonation", languageCode)
        }
        showMainAacQuestion(prompt)
        return true
    }

    private fun handleMainAacGuidedFollowUpSelection(item: AacItem, languageCode: String): Boolean {
        val followUp = AacGuidedPromptEngine.followUpFor(currentMainAacConversationItems, item)
            ?: return false
        val question=followUp.question(languageCode).takeIf{it.isNotBlank()}?:return false
        val followUpItems = sortMainAacGuidedItemsByUsage(
            followUp.childIds.mapNotNull { childId -> mainAacItemsById[childId] }
        )
        if (followUpItems.isEmpty()) {
            return false
        }

        val previousPage = currentMainAacPageSnapshot(selectedMainAacItemIdBeforeTap)
        selectedMainAacItemId = item.id
        recordMainAacUsage(item)
        currentMainAacConversationItems = currentMainAacConversationItems + item
        currentMainAacConversationParentItem = currentMainAacConversationItems.firstOrNull()
        cancelMainAacGuidedAutoComplete()
        mainAacHistory.addLast(previousPage)
        currentMainAacPageDebugId = "guided:${item.id}"
        updateMainAacGridSelectionDebug(currentMainAacPageDebugId, followUpItems)
        showMainAacQuestion(question)
        aacAudioPlayer.speakGuideText(question, languageCode)
        lockMainAacInput()
        showMainAacItems(followUpItems)
        return true
    }

    private fun mainAacWaterModifierSentence(
        temperatureItem: AacItem?,
        carbonationItem: AacItem?,
        languageCode: String
    ): String {
        val selectedModifierItems = listOfNotNull(temperatureItem, carbonationItem)
        if (selectedModifierItems.isEmpty()) {
            return ""
        }
        if (languageCode.trim().lowercase(Locale.ROOT) != "sl") {
            val modifierLabels = selectedModifierItems.map { selectedItem ->
                AacLocalizedTextResolver.resolveLabel(selectedItem, languageCode).lowercase(Locale.ROOT)
            }
            return (modifierLabels + AacLocalizedTextResolver.resolveLabel(mainAacItemsById["water"] ?: selectedModifierItems.last(), languageCode))
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
        return AacNaturalSentenceBuilder.buildSentence(
            mainAacConversationParentTokens(currentMainAacConversationParentItem ?: mainAacItemsById["drink"] ?: selectedModifierItems.first()) +
                currentMainAacConversationItems.flatMap(::mainAacItemSpeechTokens) +
                selectedModifierItems.flatMap(::mainAacItemSpeechTokens)
        ).ifBlank {
            val modifiers = selectedModifierItems.joinToString(" ") { selectedItem ->
                AacLocalizedTextResolver.resolveLabel(selectedItem, languageCode).lowercase(Locale("sl", "SI"))
            }
            L10n.text("content.aac.waterModifiers", languageCode, "modifiers" to modifiers)
        }
    }

    private fun scheduleMainAacGuidedAutoComplete(sentence: String, languageCode: String): Boolean {
        val safeSentence = sentence.trim()
        if (safeSentence.isBlank()) {
            return false
        }
        mainHandler.removeCallbacks(mainAacAutoSentenceSpeakRunnable)
        mainHandler.removeCallbacks(mainAacSentenceClearRunnable)
        val timeoutMs = mainAacGuidedAutoCompleteTimeoutMs()
        if (timeoutMs <= 0L) {
            cancelMainAacGuidedAutoComplete()
            return false
        }
        pendingMainAacGuidedAutoCompleteSentence = safeSentence
        pendingMainAacGuidedAutoCompleteLanguageCode = languageCode
        mainHandler.removeCallbacks(mainAacGuidedAutoCompleteRunnable)
        mainHandler.postDelayed(mainAacGuidedAutoCompleteRunnable, timeoutMs)
        return true
    }

    private fun speakPendingMainAacGuidedAutoCompleteSentence() {
        val sentence = pendingMainAacGuidedAutoCompleteSentence.trim()
        val languageCode = pendingMainAacGuidedAutoCompleteLanguageCode.ifBlank { getActiveSpeechLanguage() }
        if (sentence.isBlank()) {
            cancelMainAacGuidedAutoComplete()
            return
        }
        speakMainAacGuidedAutoCompleteSentence(sentence, languageCode)
    }

    private fun speakMainAacGuidedAutoCompleteSentence(sentence: String, languageCode: String) {
        val safeSentence = sentence.trim()
        if (safeSentence.isBlank()) {
            cancelMainAacGuidedAutoComplete()
            return
        }
        cancelMainAacGuidedAutoComplete()
        isMainAacTerminalSelectionAccepted = true
        lockMainAacInput()
        showMainAacQuestion(safeSentence)
        speakMainAacTextOnce(
            source = "guided_auto_complete",
            itemId = selectedMainAacItemId ?: "(none)",
            text = safeSentence,
            languageCode = languageCode
        )
        observeMainAac(AacEventType.SENTENCE_SPOKEN)
        shouldResetMainAacRootAfterSpeech = true
        clearMainAacSentenceState()
    }

    private fun cancelMainAacGuidedAutoComplete() {
        mainHandler.removeCallbacks(mainAacGuidedAutoCompleteRunnable)
        pendingMainAacGuidedAutoCompleteSentence = ""
        pendingMainAacGuidedAutoCompleteLanguageCode = ""
    }

    private fun speakMainAacVoiceAssistantPartialThenPrompt(
        prompt: String,
        languageCode: String,
        clickedItem: AacItem
    ): Boolean {
        val step = mainAacVoiceAssistantStep(clickedItem, prompt, languageCode) ?: return false
        hideMainAacQuestion()
        shouldLockMainAacInputOnSpeechStart = false
        speakMainAacTextOnce(
            source = "voice_assistant_partial",
            itemId = clickedItem.id,
            text = step.partialSpeechText,
            languageCode = languageCode
        )
        if (step.nextQuestionText.isNotBlank()) {
            scheduleMainAacVoiceAssistantQuestion(step, languageCode)
        }
        return true
    }

    private fun captureMainAacVoiceAssistantNextPageSnapshot() {
        val pendingStep = pendingMainAacVoiceAssistantStep ?: return
        if (pendingStep.nextPageItems.isEmpty()) {
            return
        }
        pendingMainAacVoiceAssistantStep = pendingStep.copy(
            nextPageSnapshot = currentMainAacPageSnapshot(
                selectedItemId = selectedMainAacItemId,
                questionTextOverride = pendingStep.nextQuestionText
            )
        )
    }

    private fun mainAacVoiceAssistantStep(
        clickedItem: AacItem,
        prompt: String,
        languageCode: String
    ): MainAacVoiceAssistantStep? {
        val partialSpeech = mainAacVoiceAssistantPartialSpeech(clickedItem, languageCode)
        if (partialSpeech.isBlank()) {
            return null
        }
        val nextPageItems = mainAacVoiceAssistantNextPageItems(clickedItem)
        val nextQuestion = prompt.trim()
        if (nextQuestion.isBlank() && nextPageItems.isEmpty()) {
            return null
        }
        return MainAacVoiceAssistantStep(
            partialSpeechText = partialSpeech,
            nextQuestionText = nextQuestion,
            finalSpeechText = "",
            nextPageItems = nextPageItems,
            targetPageId = clickedItem.targetPageId,
            delayBeforeQuestionMs = mainAacVoiceAssistantQuestionDelayMs(),
            isTerminalSelection = false
        )
    }

    private fun mainAacVoiceAssistantTerminalStep(
        item: AacItem,
        languageCode: String,
        resolvedLabel: String,
        resolvedSpeechText: String
    ): MainAacVoiceAssistantStep {
        val finalSpeech = resolvedSpeechText
            .ifBlank { mainAacVoiceAssistantSentenceBuilderSpeech(item, languageCode) }
            .ifBlank { resolvedLabel }
            .trim()
        return MainAacVoiceAssistantStep(
            partialSpeechText = "",
            nextQuestionText = "",
            finalSpeechText = finalSpeech,
            nextPageItems = emptyList(),
            targetPageId = item.targetPageId,
            delayBeforeQuestionMs = 0L,
            isTerminalSelection = true
        )
    }

    private fun mainAacVoiceAssistantNextPageItems(item: AacItem): List<AacItem> {
        val targetPageItems = mainAacPageItems(item.targetPageId)
        return targetPageItems.ifEmpty { mainAacChildrenFor(item) }
    }

    private fun scheduleMainAacVoiceAssistantQuestion(step: MainAacVoiceAssistantStep, languageCode: String) {
        val safeQuestion = step.nextQuestionText.trim()
        if (safeQuestion.isBlank()) {
            return
        }
        cancelMainAacVoiceAssistantQuestion()
        pendingMainAacVoiceAssistantStep = step
        val runnable = Runnable {
            val activeStep = pendingMainAacVoiceAssistantStep ?: step
            mainAacVoiceAssistantQuestionRunnable = null
            pendingMainAacVoiceAssistantStep = null
            val snapshot = activeStep.nextPageSnapshot
            if (snapshot != null) {
                restoreMainAacPageSnapshot(snapshot)
            } else if (activeStep.nextPageItems.isEmpty()) {
                showMainAacQuestion(safeQuestion)
            } else {
                recordLastAudioEvent("AAC voice assistant missing next page snapshot target=${activeStep.targetPageId}")
            }
            shouldLockMainAacInputOnSpeechStart = false
            aacAudioPlayer.speakGuideText(safeQuestion, languageCode)
        }
        mainAacVoiceAssistantQuestionRunnable = runnable
        recordLastAudioEvent(
            "AAC voice assistant question pending after speech itemTarget=${step.targetPageId} delayMs=${step.delayBeforeQuestionMs}"
        )
    }

    private fun schedulePendingMainAacVoiceAssistantQuestionAfterSpeech() {
        val step = pendingMainAacVoiceAssistantStep ?: return
        val runnable = mainAacVoiceAssistantQuestionRunnable ?: return
        val timeoutMs = step.delayBeforeQuestionMs.coerceIn(0L, 3_000L)
        mainHandler.removeCallbacks(runnable)
        recordLastAudioEvent("AAC voice assistant question scheduled after speech delayMs=$timeoutMs")
        if (timeoutMs == 0L) {
            mainHandler.post(runnable)
        } else {
            mainHandler.postDelayed(runnable, timeoutMs)
        }
    }

    private fun cancelMainAacVoiceAssistantQuestion() {
        mainAacVoiceAssistantQuestionRunnable?.let(mainHandler::removeCallbacks)
        mainAacVoiceAssistantQuestionRunnable = null
        pendingMainAacVoiceAssistantStep = null
    }

    private fun mainAacNaturalConversationSpeech(
        item: AacItem,
        languageCode: String,
        resolvedLabel: String,
        resolvedSpeechText: String
    ): String {
        val parentItem = currentMainAacConversationParentItem ?: return resolvedSpeechText.ifBlank { resolvedLabel }
        if (languageCode.trim().lowercase(Locale.ROOT) != "sl" || !isMainAacConversationGroup(parentItem)) {
            return resolvedSpeechText.ifBlank { resolvedLabel }
        }
        val naturalSentence = AacNaturalSentenceBuilder
            .buildSentence(mainAacConversationTokens(item))
            .trim()
        val fallback = resolvedSpeechText.ifBlank { resolvedLabel }.trim()
        val rawLabels = listOf(
            AacLocalizedTextResolver.resolveLabel(parentItem, languageCode),
            resolvedLabel
        ).joinToString(" ").trim()
        return if (
            naturalSentence.isNotBlank() &&
            !naturalSentence.equals(rawLabels, ignoreCase = true) &&
            !naturalSentence.equals(fallback, ignoreCase = true)
        ) {
            naturalSentence
        } else {
            fallback
        }
    }

    private fun mainAacSentenceBuilderSpeech(item: AacItem, languageCode: String): String {
        if (languageCode.trim().lowercase(Locale.ROOT) != "sl") return ""
        val builderItems = currentMainAacConversationItems + item
        return AacSentenceBuilder.buildSlovenianSentence(builderItems).trim()
    }

    private fun mainAacVoiceAssistantPartialSpeech(item: AacItem?, languageCode: String): String {
        if (item != null) {
            AacLocalizedTextResolver.resolveSpeakText(item, languageCode).trim()
                .takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        val sentenceBuilderSpeech = mainAacVoiceAssistantSentenceBuilderSpeech(item, languageCode)
        if (sentenceBuilderSpeech.isNotBlank()) {
            return sentenceBuilderSpeech
        }
        val selectedItem = item ?: currentMainAacConversationItems.lastOrNull()
        return selectedItem?.let { AacLocalizedTextResolver.resolveSpeakText(it, languageCode).trim() }.orEmpty()
    }

    private fun mainAacVoiceAssistantSentenceBuilderSpeech(item: AacItem?, languageCode: String): String {
        if (languageCode.trim().lowercase(Locale.ROOT) != "sl") return ""
        val builderItems = currentMainAacConversationItems + listOfNotNull(item)
        if (builderItems.isEmpty()) return ""
        return AacSentenceBuilder.buildSlovenianSentence(builderItems).trim()
            .takeUnless { sentence -> sentence == "Boli me." }
            .orEmpty()
    }

    private fun mainAacConversationTokens(parentItem: AacItem, childItem: AacItem?): List<String> {
        val sequenceItems = currentMainAacConversationItems.ifEmpty { listOf(parentItem) }
        return mainAacConversationParentTokens(parentItem) +
            sequenceItems.flatMap(::mainAacItemSpeechTokens) +
            childItem?.let(::mainAacItemSpeechTokens).orEmpty()
    }

    private fun mainAacConversationTokens(item: AacItem): List<String> {
        val parentItem = currentMainAacConversationParentItem
        val parentTokens = parentItem?.let(::mainAacConversationParentTokens).orEmpty()
        return parentTokens +
            currentMainAacConversationItems.flatMap(::mainAacItemSpeechTokens) +
            mainAacItemSpeechTokens(item)
    }

    private fun mainAacConversationParentTokens(parentItem: AacItem): List<String> {
        val parentTokens = when (parentItem.id.trim().lowercase(Locale.ROOT)) {
            "drink", "drinks", "thirsty" -> listOf("zelim", "pijaca")
            "food", "hungry" -> listOf("zelim", "hrana")
            "pain" -> listOf("boli")
            "feeling", "feelings", "bad", "good" -> listOf("pocutje")
            "help" -> listOf("pomoc")
            "people", "family" -> listOf("ljudje")
            "care", "nega", "diaper", "body_position" -> listOf("nega")
            else -> emptyList()
        }
        return parentTokens
    }

    private fun mainAacItemSpeechTokens(item: AacItem): List<String> {
        return listOfNotNull(
            item.id,
            item.conceptId,
            item.meaningId,
            item.meaningType,
            item.meaningGroup,
            item.categoryId,
            item.labelSl,
            item.speakTextSl,
            item.speechText
        ).flatMap { value ->
            value.split(' ', '_', '-', '/')
        }.map { token ->
            token.trim()
        }.filter { token ->
            token.isNotBlank()
        }
    }

    private fun isMainAacConversationGroup(item: AacItem): Boolean {
        val keys = listOfNotNull(
            item.id,
            item.conceptId,
            item.meaningId,
            item.meaningType,
            item.meaningGroup,
            item.categoryId,
            item.labelSl
        ).map(::normalizeMainAacKey)
        return keys.any { key ->
            AacGuidedPromptEngine.hasFlow(item) ||
            key in MAIN_AAC_CONVERSATION_GROUP_KEYS ||
                key.contains("pijaca") ||
                key.contains("zejna") ||
                key.contains("žejna") ||
                key.contains("hrana") ||
                key.contains("bolecina") ||
                key.contains("pocutje") ||
                key.contains("nega")
        }
    }

    private fun isMainAacGlobalDirectAction(item: AacItem): Boolean {
        val id = item.id.trim().lowercase(Locale.ROOT)
        return (item.fixedTopRowPosition ?: 0) in 1..MAIN_AAC_FIXED_TOP_ROW_MAX ||
            id in setOf("yes", "no", "help", "dont_understand", "thank_you", "wait", "repeat", "slower", "stop")
    }

    private fun isMainAacItemInCurrentConversationBranch(item: AacItem): Boolean {
        val lastConversationItem = currentMainAacConversationItems.lastOrNull() ?: return false
        return item.id in lastConversationItem.children ||
            lastConversationItem.id in item.visibleUnderIds
    }

    private fun isMainAacWaterDetailItem(item: AacItem): Boolean {
        return normalizeMainAacKey(item.id) == MAIN_AAC_WATER_DETAIL_ID ||
            normalizeMainAacKey(item.meaningId.orEmpty()).contains("water_detail") ||
            normalizeMainAacKey(item.labelSl).contains("voda_podrobno") ||
            normalizeMainAacKey(item.labelSl).contains("kaksna_voda")
    }

    private fun isMainAacDrinkIntent(item: AacItem): Boolean {
        val keys = listOfNotNull(
            item.id,
            item.conceptId,
            item.meaningId,
            item.meaningType,
            item.meaningGroup,
            item.categoryId,
            item.labelSl
        ).map(::normalizeMainAacKey)
        return keys.any { key ->
            key == "drink" ||
                key == "drinks" ||
                key == "pijaca" ||
                key == "thirsty" ||
                key == "zejna" ||
                key.contains("pijaca") ||
                key.contains("zejna")
        }
    }

    private fun mainAacWaterModifierGroup(item: AacItem): String? {
        return when (normalizeMainAacKey(item.id)) {
            "cold_water", "warm_water" -> MAIN_AAC_WATER_TEMPERATURE_GROUP
            "sparkling_water", "non_sparkling_water", "still_water" -> MAIN_AAC_WATER_CARBONATION_GROUP
            else -> null
        }
    }

    private fun normalizeMainAacKey(value: String): String {
        return value.trim()
            .lowercase(Locale.ROOT)
            .replace('č', 'c')
            .replace('š', 's')
            .replace('ž', 'z')
            .replace('ć', 'c')
            .replace('đ', 'd')
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }

    private fun needsMainAacTranslation(item: AacItem, languageCode: String): Boolean {
        val normalizedLanguage = languageCode.trim().lowercase(Locale.ROOT)
        if (normalizedLanguage.isBlank() || normalizedLanguage == "sl") {
            return false
        }
        return AacStoredTranslationCache.needsTranslationRefresh(item, normalizedLanguage)
    }

    private fun translateMainAacItemForAction(item: AacItem, languageCode: String) {
        val normalizedLanguage = languageCode.trim().lowercase(Locale.ROOT)
        val translationOwner = com.rehab2.aac.AacPatientImages.store(this).currentPatientId()
        val translationKey = "$translationOwner:${item.id}:$normalizedLanguage"
        if (!pendingMainAacTranslationKeys.begin(translationKey, mainAacTapId.toLong())) return
        Thread {
            val translation = AacStoredTranslationCache.ensureTranslation(
                context = applicationContext,
                item = item,
                languageCode = normalizedLanguage
            )
            mainHandler.post {
                if (!pendingMainAacTranslationKeys.complete(translationKey, mainAacTapId.toLong()) || isFinishing || isDestroyed ||
                    translationOwner != com.rehab2.aac.AacPatientImages.store(this).currentPatientId() || normalizedLanguage != getActiveSpeechLanguage()) return@post
                if (translation == null) {
                    val resolvedSpeech = AacLocalizedTextResolver.resolveSpeakTextResult(item, normalizedLanguage)
                    handleMainAacResolvedSpeech(
                        item = item,
                        languageCode = resolvedSpeech.languageCode,
                        resolvedLabel = AacLocalizedTextResolver.resolveLabel(item, normalizedLanguage),
                        resolvedSpeechText = resolvedSpeech.text,
                        inContextFlow = mainAacHistory.isNotEmpty()
                    )
                    return@post
                }
                val updatedItem = item.copy(
                    labelByLanguage = item.labelByLanguage + (normalizedLanguage to translation.label),
                    speechTextByLanguage = item.speechTextByLanguage + (normalizedLanguage to translation.speechText),
                    questionByLanguage = translation.questionText?.trim()?.takeIf { it.isNotBlank() }?.let { questionText ->
                        item.questionByLanguage + (normalizedLanguage to questionText)
                    } ?: item.questionByLanguage,
                    translationCacheMeta = translation.cacheEntry?.let { cacheEntry ->
                        item.translationCacheMeta + (normalizedLanguage to cacheEntry)
                    } ?: item.translationCacheMeta,
                    translationGenerated = true,
                    translationSource = "ai"
                )
                replaceMainAacItem(updatedItem)
                handleMainAacResolvedSpeech(
                    item = updatedItem,
                    languageCode = normalizedLanguage,
                    resolvedLabel = translation.label,
                    resolvedSpeechText = translation.speechText,
                    inContextFlow = mainAacHistory.isNotEmpty()
                )
            }
        }.start()
    }

    private fun replaceMainAacItem(updatedItem: AacItem) {
        mainAacItemsById = mainAacItemsById + (updatedItem.id to updatedItem)
        currentMainAacItems = currentMainAacItems.map { item ->
            if (item.id == updatedItem.id) updatedItem else item
        }
        currentMainAacOrderedItems = currentMainAacOrderedItems.map { item ->
            if (item.id == updatedItem.id) updatedItem else item
        }
        val remappedHistory = mainAacHistory.map { page ->
            page.copy(
                items = page.items.map { item -> if (item.id == updatedItem.id) updatedItem else item },
                displaySlots = page.displaySlots.map { item -> item?.let { if (it.id == updatedItem.id) updatedItem else it } }
            )
        }
        mainAacHistory.clear()
        remappedHistory.forEach { mainAacHistory.addLast(it) }
        showMainAacItems(currentMainAacOrderedItems.ifEmpty { currentMainAacItems }, resetPaging = false)
    }

    private fun startMainAacPretranslation(languageCode: String) {
        val normalizedLanguage = languageCode.trim().lowercase(Locale.ROOT)
        if (normalizedLanguage.isBlank() || normalizedLanguage == "sl") {
            return
        }
        synchronized(pendingMainAacPretranslationLanguages) {
            if (!pendingMainAacPretranslationLanguages.add(normalizedLanguage)) {
                return
            }
        }
        val itemsSnapshot = mainAacItemsById.values
            .ifEmpty {
                val fallbackItems = buildMainAacItems()
                mergeMainAacFallbackItems(
                    fallbackItems = fallbackItems,
                    loadedItems = AacLocalJsonLoader.loadItems(this, fallbackItems)
                )
            }
            .toList()
        Thread {
            val result = AacStoredTranslationCache.ensureTranslationsForLanguage(
                context = applicationContext,
                languageCode = normalizedLanguage,
                items = itemsSnapshot
            )
            mainHandler.post {
                synchronized(pendingMainAacPretranslationLanguages) {
                    pendingMainAacPretranslationLanguages.remove(normalizedLanguage)
                }
                if (result.translatedCount > 0) {
                    refreshMainAacLanguageText()
                }
                logTechnical(
                    "MainAAC",
                    "AAC_PRETRANSLATION language=${result.languageCode} missing=${result.missingCount} translated=${result.translatedCount} failed=${result.failedCount}"
                )
            }
        }.start()
    }

    private fun refreshMainAacLanguageText() {
        if (!::mainAacTileBindings.isInitialized || currentMainAacItems.isEmpty()) {
            return
        }
        val fallbackItems = buildMainAacItems()
        val mergedItemsById = mergeMainAacFallbackItems(
            fallbackItems = fallbackItems,
            loadedItems = AacLocalJsonLoader.loadItems(this, fallbackItems)
        ).associateBy { it.id }
        if (mergedItemsById.isNotEmpty()) {
            mainAacItemsById = mergedItemsById
            currentMainAacItems = currentMainAacItems.map { item -> mergedItemsById[item.id] ?: item }
            currentMainAacOrderedItems = currentMainAacOrderedItems.map { item -> mergedItemsById[item.id] ?: item }
            val remappedHistory = mainAacHistory.map { page ->
                page.copy(
                    items = page.items.map { item -> mergedItemsById[item.id] ?: item },
                    displaySlots = page.displaySlots.map { item -> item?.let { mergedItemsById[it.id] ?: it } }
                )
            }
            mainAacHistory.clear()
            remappedHistory.forEach { mainAacHistory.addLast(it) }
        }
        showMainAacItems(currentMainAacOrderedItems.ifEmpty { currentMainAacItems }, resetPaging = false)
    }

    private fun mergeMainAacFallbackItems(
        fallbackItems: List<AacItem>,
        loadedItems: List<AacItem>
    ): List<AacItem> {
        val coreV2HomeLayoutActive = isCoreV2HomeLayoutActive(loadedItems)
        val loadedById = loadedItems.associateBy { it.id }
        val fallbackIds = fallbackItems.map { it.id }.toSet()
        val mergedFallbackItems = fallbackItems.map { fallbackItem ->
            loadedById[fallbackItem.id]?.let { storedItem ->
                mergeMainAacFallbackItem(fallbackItem, storedItem, coreV2HomeLayoutActive)
            } ?: fallbackItem
        }
        val extraLoadedItems = loadedItems.filter { it.id !in fallbackIds }
            .map { it.copy(fixedTopRowPosition = AacFixedTopRow.positions[it.id]) }
        return AacHomeLayout.catalog(this, mergedFallbackItems + extraLoadedItems)
    }

    private fun mergeMainAacFallbackItem(
        fallbackItem: AacItem,
        storedItem: AacItem,
        coreV2HomeLayoutActive: Boolean
    ): AacItem {
        val mergedPlacements = when {
            storedItem.placements.isNotEmpty() -> if (coreV2HomeLayoutActive) {
                storedItem.placements.filter { placement ->
                    placement.pageId != CORE_V2_HOME_PAGE_ID ||
                        CORE_V2_HOME_PAGE_POSITIONS[fallbackItem.id] == placement.position5x5
                }
            } else {
                storedItem.placements
            }
            coreV2HomeLayoutActive -> emptyList()
            else -> fallbackItem.placements
        }
        return fallbackItem.copy(
            labelSl = storedItem.labelSl.ifBlank { fallbackItem.labelSl },
            speakTextSl = storedItem.speakTextSl ?: fallbackItem.speakTextSl,
            labelUk = storedItem.labelUk ?: fallbackItem.labelUk,
            labelEn = storedItem.labelEn ?: fallbackItem.labelEn,
            speakTextUk = storedItem.speakTextUk ?: fallbackItem.speakTextUk,
            speechText = storedItem.speechText ?: fallbackItem.speechText,
            speechTextEn = storedItem.speechTextEn ?: fallbackItem.speechTextEn,
            labelByLanguage = storedItem.labelByLanguage.ifEmpty { fallbackItem.labelByLanguage },
            speechTextByLanguage = storedItem.speechTextByLanguage.ifEmpty { fallbackItem.speechTextByLanguage },
            activeLanguages = storedItem.activeLanguages.ifEmpty { fallbackItem.activeLanguages },
            questionByLanguage = storedItem.questionByLanguage.ifEmpty { fallbackItem.questionByLanguage },
            baseLanguage = storedItem.baseLanguage,
            translationGenerated = storedItem.translationGenerated,
            translationSource = storedItem.translationSource,
            translationManualOverride = storedItem.translationManualOverride,
            imagePath = storedItem.imagePath.ifBlank { fallbackItem.imagePath },
            iconSource = if (storedItem.imagePath.isNotBlank()) storedItem.iconSource else fallbackItem.iconSource,
            categoryId = storedItem.categoryId ?: fallbackItem.categoryId,
            scenarioIds = storedItem.scenarioIds.ifEmpty { fallbackItem.scenarioIds },
            conceptId = storedItem.conceptId ?: fallbackItem.conceptId,
            children = storedItem.children.ifEmpty { fallbackItem.children },
            visibleUnderIds = storedItem.visibleUnderIds.ifEmpty { fallbackItem.visibleUnderIds },
            placements = mergedPlacements,
            isRootItem = storedItem.isRootItem,
            isHiddenUntilParent = storedItem.isHiddenUntilParent,
            fixedTopRowPosition = AacFixedTopRow.positions[storedItem.id],
            addsToSentence = storedItem.addsToSentence,
            speaksImmediately = storedItem.speaksImmediately,
            opensSubicons = storedItem.opensSubicons,
            priority = storedItem.priority
        )
    }

    private fun isCoreV2HomeLayoutActive(items: List<AacItem>): Boolean {
        return isCoreV2HomeRepairMarked() ||
            isCoreV2HomeLayout(items) ||
            isCoreV2DomProfileItemIds()
    }

    private fun isCoreV2HomeRepairMarked(): Boolean {
        val prefs = getSharedPreferences(CORE_V2_REPAIR_PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean(KEY_CORE_V2_HOME_REPAIR_DONE, false) ||
            prefs.getString(KEY_AAC_HOME_LAYOUT_VERSION, "").orEmpty() == CORE_V2_HOME_LAYOUT_VERSION
    }

    private fun enforceCoreV2SinglePatientHomePage() {
        if (AacHomeLayout.enabled(this)) return
        getSharedPreferences(PREFS_AAC_PATIENT_PAGES, MODE_PRIVATE)
            .edit()
            .putString(KEY_PATIENT_PAGES, CORE_V2_HOME_PAGE_ID + PATIENT_PAGE_FIELD_SEPARATOR + "DOM")
            .putString(KEY_DEFAULT_PATIENT_PAGE_ID, CORE_V2_HOME_PAGE_ID)
            .apply()
    }

    private fun isCoreV2SingleHomePageVisible(): Boolean {
        return coreV2HomeLayoutCurrentlyActive && currentMainAacPageDebugId == CORE_V2_HOME_PAGE_ID
    }

    private fun isCoreV2HomeLayout(items: List<AacItem>): Boolean {
        val itemsById = items.associateBy { it.id }
        val fixedMatches = CORE_V2_FIXED_TOP_ROW_POSITIONS.all { (itemId, position) ->
            itemsById[itemId]?.fixedTopRowPosition == position
        }
        val pageMatches = CORE_V2_HOME_PAGE_POSITIONS.all { (itemId, position) ->
            itemsById[itemId]?.placements?.any { placement ->
                placement.pageId == CORE_V2_HOME_PAGE_ID && placement.position5x5 == position
            } == true
        }
        return fixedMatches && pageMatches
    }

    private fun isCoreV2DomProfileItemIds(): Boolean {
        val lockedIds = CORE_V2_FIXED_TOP_ROW_POSITIONS.keys.toList() + CORE_V2_HOME_PAGE_POSITIONS.keys.toList()
        return AacLocalJsonLoader.loadProfiles(this).any { profile ->
            profile.id == "dom" && profile.itemIds == lockedIds
        }
    }

    private fun selectMainStartPlacementItems(
        items: List<AacItem>,
        coreV2HomeLayoutActive: Boolean = isCoreV2HomeLayoutActive(items)
    ): List<AacItem> {
        val defaultPageId = if (AacHomeLayout.enabled(this) || coreV2HomeLayoutActive) {
            CORE_V2_HOME_PAGE_ID
        } else {
            getSharedPreferences(PREFS_AAC_PATIENT_PAGES, MODE_PRIVATE)
                .getString(KEY_DEFAULT_PATIENT_PAGE_ID, "")
                .orEmpty()
                .trim()
                .takeIf { isSafeMainAacPageId(it) }
                ?: MAIN_AAC_HOME_PAGE_ID
        }
        currentMainAacPageDebugId = defaultPageId
        return mainAacPageItems(defaultPageId, items)
    }

    private fun mainAacPageItems(pageId: String): List<AacItem> {
        return mainAacPageItems(pageId, mainAacItemsById.values.toList())
    }

    private fun mainAacPageItems(pageId: String, items: List<AacItem>): List<AacItem> {
        val normalizedPageId = pageId.trim()
        if (!isSafeMainAacPageId(normalizedPageId)) {
            return emptyList()
        }
        val configuredHome = getSharedPreferences(PREFS_AAC_PATIENT_PAGES, MODE_PRIVATE)
            .getString(KEY_DEFAULT_PATIENT_PAGE_ID, "").orEmpty().trim()
        val isHome = normalizedPageId == CORE_V2_HOME_PAGE_ID ||
            normalizedPageId == MAIN_AAC_HOME_PAGE_ID || normalizedPageId == configuredHome
        if (isHome && AacHomeLayout.enabled(this)) return if (com.rehab2.aac.AacGridV4.enabled(this)) com.rehab2.aac.AacGridV4.ordered(this,items) else AacHomeLayout.homeItems(items)
        val pageCatalog = if (isHome) items.filterNot(::isMainAacPainDetail) else items
        val itemsById = pageCatalog.associateBy { it.id }
        val fixedItems = fixedTopRowItems(items)
        val fixedItemIds = fixedItems.map { it.id }.toSet()
        val placedItems = pageCatalog
            .flatMap { item ->
                item.placements
                    .filter { placement -> placement.pageId == normalizedPageId }
                    .map { placement -> placement.position5x5 to item.id }
            }
            .filter { (position, itemId) -> position > 0 && itemsById.containsKey(itemId) }
            .sortedBy { (position, _) -> position }
            .mapNotNull { (_, itemId) -> itemsById[itemId] }
            .filter { item -> item.id !in fixedItemIds }
            .distinctBy { item -> item.id }
        val usedItemIds = fixedItemIds + placedItems.map { it.id }.toSet()
        val rootFillItems = pageCatalog
            .filter { item -> item.isRootItem && !item.isHiddenUntilParent }
            .filter { item -> item.id !in usedItemIds }
            .sortedWith(compareBy<AacItem> { it.priority }.thenBy { it.id })
        val usedAfterRootFillIds = usedItemIds + rootFillItems.map { it.id }.toSet()
        val terminalFillItems = if (showSubiconsOnMainPages()) {
            pageCatalog
                .filter { item -> item.id !in usedAfterRootFillIds }
                .filter { item -> !item.opensSubicons && item.children.isEmpty() && item.addsToSentence }
                .sortedWith(compareBy<AacItem> { it.priority }.thenBy { it.id })
        } else {
            emptyList()
        }
        val fillItems = rootFillItems + terminalFillItems
        val finalOrderedItems = (placedItems + fillItems)
            .distinctBy { item -> item.id }
        lastMainAacPageItemCountBeforeFixed = placedItems.size
        lastMainAacFixedRowItemCount = fixedItems.size
        lastMainAacNormalItemCount = placedItems.size + fillItems.size
        lastMainAacFinalOrderedItemCount = finalOrderedItems.size
        lastMainAacFinalItemCountAfterCap = finalOrderedItems.take(mainAacVisibleContentCapacity()).size
        logTechnical(
            "MainAAC",
            "PAGE FILL DEBUG pageId=$normalizedPageId totalItems=${items.size} placed=${placedItems.size} fixed=${fixedItems.size} rootFill=${rootFillItems.size} terminalFill=${terminalFillItems.size} finalOrdered=${finalOrderedItems.size} capacity=${mainAacVisibleContentCapacity()} excluded=${items.size - finalOrderedItems.size}"
        )
        return finalOrderedItems
    }

    private fun isMainAacPainDetail(item: AacItem): Boolean {
        val id = normalizeMainAacKey(item.id)
        return id != "pain" && (
            item.categoryId == "pain" ||
                id in AAC_PAIN_ROOT_BASE_CHILDREN ||
                id in AAC_PAIN_EXTENDED_ROOT_IDS ||
                id in AAC_PAIN_EXTENDED_DETAIL_IDS
            )
    }

    private fun orderedMainAacItemsWithFixedTopRow(items: List<AacItem>): List<AacItem> {
        return AacFixedTopRow.content(items)
    }

    private fun updateMainAacGridSelectionDebug(pageId: String, orderedItems: List<AacItem>) {
        currentMainAacPageDebugId = pageId
        val fixedCount = fixedTopRowItems(orderedItems).size
        lastMainAacPageItemCountBeforeFixed = orderedItems.count { item ->
            (item.fixedTopRowPosition ?: 0) !in 1..MAIN_AAC_FIXED_TOP_ROW_MAX
        }
        lastMainAacFixedRowItemCount = fixedCount
        lastMainAacNormalItemCount = AacFixedTopRow.content(orderedItems).size
        lastMainAacFinalOrderedItemCount = orderedItems.size
        lastMainAacFinalItemCountAfterCap = orderedItems.take(mainAacVisibleContentCapacity()).size
    }

    private fun fixedTopRowItems(items: List<AacItem>): List<AacItem> {
        return AacFixedTopRow.rowItems(items, mainAacSelectedGridSize())
    }

    private fun mainAacVisibleContentCapacity(): Int {
        return mainAacSelectedGridCellCount()
    }

    private fun mainAacSelectedGridCellCount(): Int {
        val gridSize = mainAacSelectedGridSize()
        return gridSize * gridSize
    }

    private fun mainAacSelectedGridSize(): Int {
        if (callLayoutPreview) return getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
            .getInt(KEY_AAC_GRID_SIZE, DEFAULT_AAC_GRID_SIZE).takeIf { it in 3..6 } ?: DEFAULT_AAC_GRID_SIZE
        if (AacHomeLayout.enabled(this)) return 5
        if (coreV2HomeLayoutCurrentlyActive || isCoreV2HomeRepairMarked()) {
            return 5
        }
        return getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
            .getInt(KEY_AAC_GRID_SIZE, DEFAULT_AAC_GRID_SIZE)
            .takeIf { it in 3..6 }
            ?: DEFAULT_AAC_GRID_SIZE
    }

    private fun showSubiconsOnMainPages(): Boolean {
        return getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
            .getBoolean(KEY_SHOW_SUBICONS_ON_MAIN_PAGES, false)
    }

    private fun logMainAacGridDebug(boundItemCount: Int, visibleTileCount: Int) {
        val selectedGridSize = mainAacSelectedGridSize()
        val expectedSlotCount = selectedGridSize * selectedGridSize
        val createdTileViewCount = if (::mainAacTileBindings.isInitialized) mainAacTileBindings.size else 0
        val attachedChildCount = if (::mainAacGridContainer.isInitialized) mainAacGridContainer.childCount else 0
        val gridRowCount = attachedChildCount
        val firstRow = if (::mainAacGridContainer.isInitialized && mainAacGridContainer.childCount > 0) {
            mainAacGridContainer.getChildAt(0) as? ViewGroup
        } else {
            null
        }
        val gridColumnCount = firstRow?.childCount ?: 0
        val containerHeight = if (::mainAacGridContainer.isInitialized) mainAacGridContainer.height else 0
        val tileHeight = mainAacTileBindings.firstOrNull()?.view?.height ?: 0
        var rowsHeight = 0
        if (::mainAacGridContainer.isInitialized) {
            for (index in 0 until mainAacGridContainer.childCount) {
                rowsHeight += mainAacGridContainer.getChildAt(index).height
            }
        }
        val isClippedOrScrollable = containerHeight > 0 && rowsHeight > containerHeight
        val emptySlots = (expectedSlotCount - boundItemCount).coerceAtLeast(0)
        logTechnical(
            "MainAAC",
            "GRID DEBUG selectedGridSize=$selectedGridSize runtimeGridSize=$configuredMainAacGridSize expectedSlotCount=$expectedSlotCount createdTileViewCount=$createdTileViewCount attachedChildCount=$attachedChildCount visibleTileCount=$visibleTileCount gridRowCount=$gridRowCount gridColumnCount=$gridColumnCount containerHeight=$containerHeight tileHeight=$tileHeight isClippedOrScrollable=$isClippedOrScrollable currentPageId=$currentMainAacPageDebugId pageItemCountBeforeFixed=$lastMainAacPageItemCountBeforeFixed fixedRowItemCount=$lastMainAacFixedRowItemCount normalItemCount=$lastMainAacNormalItemCount finalOrderedItemCountBeforeTake=$lastMainAacFinalOrderedItemCount finalItemCountAfterTake=$lastMainAacFinalItemCountAfterCap boundItemCount=$boundItemCount cappedAtOldLimit=${boundItemCount < expectedSlotCount && createdTileViewCount < expectedSlotCount} emptySlots=$emptySlots pageIndex=${currentMainAacGridPageIndex + 1} pageCount=$lastMainAacGridPageCount"
        )
    }

    /** Image-only refresh after a private test import; preserves navigation, text and speech state. */
    fun refreshPersonalAacImages(itemIds: Set<String>) {
        mainAacTileBindings.forEach { binding ->
            binding.item?.takeIf { it.id in itemIds }?.let { bindMainAacIcon(binding, it) }
        }
    }

    private fun bindMainAacIcon(binding: MainAacTileBinding, item: AacItem) {
        val iconView = binding.icon ?: return
        binding.iconRequest?.cancel(true)
        val token = Any().also { binding.iconToken = it }
        val noLabels = com.rehab2.aac.AacIconPresentation.hidden(this)
        val frame = binding.view as? FrameLayout
        frame?.findViewWithTag<ImageView>("aac-no-label-image")?.apply {
            visibility = View.GONE
            setImageDrawable(null)
        }
        if (!noLabels && fixedMainAacAnswerDisplayMode(item) == "text") {
            iconView.visibility = View.INVISIBLE
            iconView.setCompoundDrawables(null, null, null, null)
            iconView.text = ""
            return
        }
        iconView.visibility = View.VISIBLE
        iconView.setTextColor(mainAacIconTextColorFor(item))
        iconView.setTextSize(TypedValue.COMPLEX_UNIT_SP, mainAacFallbackIconTextSizeSp())
        restoreMainAacFallbackIcon(binding, item)
        binding.iconRequest = mainAacIconLoader.load(
            { com.rehab2.aac.AacPatientImages.resolve(this, item) }
        ) { bitmap ->
            if (binding.iconToken !== token || binding.item !== item || isDestroyed || bitmap == null) return@load
            if (noLabels && frame != null) {
                val fitImage = frame.findViewWithTag<ImageView>("aac-no-label-image") ?: ImageView(this).apply {
                    tag = "aac-no-label-image"
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    frame.addView(this, FrameLayout.LayoutParams(-1, -1).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    })
                }
                fitImage.setImageBitmap(bitmap)
                fitImage.visibility = View.VISIBLE
                iconView.setCompoundDrawables(null, null, null, null)
                iconView.text = ""
                iconView.visibility = View.GONE
            } else {
                iconView.text = ""
                bindMainAacBitmapDrawable(iconView, bitmap) {
                    binding.iconToken === token && binding.item === item && !isDestroyed
                }
            }
        }
    }

    private fun bindMainAacBitmapDrawable(iconView: TextView, bitmap: Bitmap, current: () -> Boolean) {
        if (!current()) return
        val availableWidth = (iconView.width - iconView.paddingLeft - iconView.paddingRight).coerceAtLeast(0)
        val availableHeight = (iconView.height - iconView.paddingTop - iconView.paddingBottom).coerceAtLeast(0)
        if (availableWidth <= 0 || availableHeight <= 0) {
            iconView.post {
                if (current() && iconView.width > iconView.paddingLeft + iconView.paddingRight &&
                    iconView.height > iconView.paddingTop + iconView.paddingBottom) {
                    bindMainAacBitmapDrawable(iconView, bitmap, current)
                }
            }
            return
        }
        val scale = minOf(
            availableWidth.toFloat() / bitmap.width,
            availableHeight.toFloat() / bitmap.height
        )
        val resultWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val resultHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val drawable = BitmapDrawable(resources, bitmap).apply {
            setBounds(0, 0, resultWidth, resultHeight)
        }
        iconView.setCompoundDrawables(null, drawable, null, null)
    }

    private fun mainAacTileBackgroundFor(item: AacItem?): GradientDrawable {
        if (com.rehab2.aac.AacIconPresentation.hidden(this)) return GradientDrawable().apply {
            val light=com.rehab2.aac.AacIconPresentation.light(this@MainActivity)
            setColor(if(light) 0xffeeeeee.toInt() else 0xff34414d.toInt())
            setStroke(dp(1),if(light) 0xff777777.toInt() else 0xff677581.toInt())
        }
        val color = when (normalizeMainAacKey(item?.id.orEmpty())) {
            "help" -> 0xFF214A78.toInt()
            "stop", "stop_movement" -> 0xFF8B2E2E.toInt()
            else -> 0xFF34414D.toInt()
        }
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = 0f
        }
    }

    private fun mainAacFallbackIconTextSizeSp(): Float {
        return when (mainAacSelectedGridSize()) {
            3 -> 52f
            4 -> 44f
            5 -> 34f
            else -> 24f
        }
    }

    private fun isMainAacYesNoVisualItem(item: AacItem?): Boolean {
        val keys = listOfNotNull(
            item?.id?.trim()?.lowercase(Locale.ROOT),
            item?.conceptId?.trim()?.lowercase(Locale.ROOT)
        )
        return keys.any { key -> key == "yes" || key == "no" || key == "core.yes" || key == "core.no" }
    }

    private fun mainAacIconTextColorFor(item: AacItem?): Int {
        val keys = listOfNotNull(
            item?.id?.trim()?.lowercase(Locale.ROOT),
            item?.conceptId?.trim()?.lowercase(Locale.ROOT)
        )
        return when {
            keys.any { key -> key == "yes" || key == "core.yes" } -> 0xFF44D66E.toInt()
            keys.any { key -> key == "no" || key == "core.no" } -> 0xFFFF4A4A.toInt()
            else -> 0xFFF4F7FA.toInt()
        }
    }

    private fun restoreMainAacFallbackIcon(binding: MainAacTileBinding, item: AacItem?) {
        binding.icon?.apply {
            setCompoundDrawables(null, null, null, null)
            setTextColor(mainAacIconTextColorFor(item))
            text = mainAacFallbackIconFor(item) ?: binding.fallbackIconText
        }
    }

    private fun mainAacFallbackIconFor(item: AacItem?): CharSequence? {
        val keys = listOfNotNull(
            item?.id?.trim()?.lowercase(Locale.ROOT),
            item?.conceptId?.trim()?.lowercase(Locale.ROOT)
        ).filter { it.isNotBlank() }
        keys.forEach { key ->
            when (key) {
                "drink", "drinks", "thirsty", "water", "juice", "soca_water" -> return "\uD83E\uDD64"
                "coffee" -> return "☕"
                "tea" -> return "\uD83C\uDF75"
                "food", "hungry" -> return "\uD83C\uDF7D"
                "soup" -> return "\uD83C\uDF72"
                "bread" -> return "\uD83C\uDF5E"
                "fruit" -> return "\uD83C\uDF4E"
                "meat" -> return "\uD83C\uDF56"
                "sweet" -> return "\uD83C\uDF6C"
                "other_food" -> return "⋯"
                "help", "soca_help" -> return "\uD83C\uDD98"
                "thank_you" -> return "\uD83D\uDE4F"
                "wait" -> return "⏳"
                "repeat" -> return "\uD83D\uDD01"
                "slower" -> return "\uD83D\uDC22"
                "miss_someone", "miss_you" -> return "\uD83D\uDC9B"
                "love_you" -> return "❤"
                "sorry", "please" -> return "\uD83E\uDD32"
                "call_me", "contact_call" -> return "\uD83D\uDCDE"
                "come_to_me" -> return "\uD83D\uDC49"
                "contact_message" -> return "\uD83D\uDCE9"
                "contact_help" -> return "\uD83C\uDD98"
                "back_to_main" -> return "↩"
                "family_group" -> return "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
                "friends_group" -> return "\uD83D\uDC65"
                "sister_zana", "julija", "oksana", "inna" -> return "\uD83D\uDC69"
                "grandfather_sergej", "franc" -> return "\uD83D\uDC64"
                "who_is_coming", "when_come" -> return "?"
                "where_go" -> return "\uD83D\uDCCD"
                "what_do" -> return "?"
                "feeling" -> return "\uD83D\uDE42"
                "care" -> return "\uD83E\uDD32"
                "i_want" -> return "\uD83D\uDCAC"
                "dont_want" -> return "\uD83D\uDEAB"
                "call" -> return "\uD83D\uDCDE"
                "message" -> return "\uD83D\uDCE9"
                "more" -> return "⋯"
                "health" -> return "\uD83E\uDE7A"
                "yes" -> return "✓"
                "wc", "toilet", "soca_wc" -> return "\uD83D\uDEBD"
                "good" -> return "\uD83D\uDE42"
                "bad" -> return "\uD83D\uDE1F"
                "no" -> return "✕"
                "dont_understand" -> return "❓"
                "will" -> return "\uD83D\uDCAC"
                "calm" -> return "\uD83C\uDF3F"
                "turn_me" -> return "\uD83D\uDD04"
                "tired" -> return "\uD83D\uDE34"
                "night", "sleep", "rest", "pocitek", "spanje" -> return "\uD83C\uDF19"
                "cold" -> return "❄"
                "hot" -> return "☀"
                "diaper" -> return "\uD83E\uDDF7"
                "dressing_help" -> return "\uD83D\uDC55"
                "washing_help" -> return "\uD83E\uDDFC"
                "body_position" -> return "\uD83D\uDECF"
                "pillow" -> return "\uD83D\uDECF"
                "blanket" -> return "\uD83E\uDDE3"
                "uncomfortable" -> return "\uD83D\uDE23"
                "pain", "pain_area", "soca_pain" -> return "\uD83E\uDD15"
                "head" -> return "\uD83D\uDE35"
                "arm" -> return "\uD83D\uDCAA"
                "leg" -> return "\uD83E\uDDB5"
                "back" -> return "\uD83E\uDDCD"
                "belly" -> return "\uD83E\uDD30"
                "chest" -> return "\uD83E\uDEC0"
                "throat" -> return "\uD83D\uDDE3"
                "left_side" -> return "←"
                "right_side" -> return "→"
                "other_body" -> return "⋯"
                "pain_light" -> return "1"
                "pain_medium" -> return "2"
                "pain_strong" -> return "3"
                "pain_very_strong" -> return "4"
                "doctor" -> return "\uD83D\uDC68\u200D⚕️"
                "therapist" -> return "\uD83E\uDDD1\u200D⚕️"
                "nurse" -> return "\uD83D\uDC69\u200D⚕️"
                "dusan" -> return "\uD83D\uDC64"
                "daughter" -> return "\uD83D\uDC69"
                "son" -> return "\uD83D\uDC68"
                "family" -> return "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
                "wheelchair" -> return "♿"
                "crutch" -> return "\uD83E\uDDBD"
                "not_safe", "fear_falling" -> return "⚠"
                "stop_movement", "stop" -> return "\uD83D\uDED1"
                "need_rest" -> return "\uD83D\uDE34"
                "help_to_wc" -> return "\uD83D\uDEBD"
                "move_me" -> return "\uD83D\uDD04"
            }
        }
        return null
    }

    private fun isSafeMainAacPageId(pageId: String): Boolean {
        return pageId.isNotBlank() && pageId.matches(Regex("[A-Za-z0-9_-]+"))
    }

    private fun mainAacChildrenFor(item: AacItem): List<AacItem> {
        val existing=com.rehab2.aac.AacAnatomy848.children(item,mainAacRawChildrenFor(item))
        // Review-only entry: preserve the patient's stored catalogue and every existing ID.
        if((callLayoutPreview || com.rehab2.calls.CallNetwork.enabled(this)) && item.id in setOf("family_group","friends_group","i_want")) {
            val group=when(item.id) { "family_group"->"family"; "friends_group"->"friends"; else->"all" }
            L10n.init(this)
            val call=AacItem(id="call_preview_$group",labelSl=L10n.text("content.aac.callLabel","sl"),labelUk=L10n.text("content.aac.callLabel","uk"),
                labelByLanguage=L10n.supported().associateWith { L10n.text("content.aac.callLabel",it) },imagePath="system/action_call.png",
                actionType="call_contacts",targetPageId=group,isRootItem=false,addsToSentence=false,speaksImmediately=false)
            return listOf(call)+existing
        }
        return existing
    }
    private fun mainAacRawChildrenFor(item: AacItem): List<AacItem> {
        if (item.id in setOf("no", "dont_understand")) return emptyList()
        val explicitChildren = item.children.mapNotNull { childId -> mainAacItemsById[childId] }
        val visibleUnderChildren = mainAacItemsById.values
            .filter { child -> item.id in child.visibleUnderIds && child.id !in item.children }
            .sortedBy { it.priority }
        val existingChildren = com.rehab2.aac.AacCareLayout.visibleChildren(item.id, explicitChildren + visibleUnderChildren)
        if (com.rehab2.aac.AacGridV4.mode(this,item.id)!=null && item.id !in setOf("pain","thirsty","hungry")) return existingChildren.distinctBy { it.id }
        if (item.id == "wc" || item.id == "nurse_help") {
            return existingChildren.distinctBy { child -> child.id }
        }
        drinkLockedChildrenFor(item)?.let { lockedChildIds ->
            return lockedChildIds.mapNotNull { childId -> mainAacItemsById[childId] }
        }
        painLockedChildrenFor(item)?.let { lockedChildIds ->
            return (lockedChildIds.mapNotNull { childId -> mainAacItemsById[childId] } + existingChildren).distinctBy { it.id }
        }
        val guidedChildren = AacGuidedPromptEngine.childIdsFor(item).mapNotNull { childId -> mainAacItemsById[childId] }
        val children = filterPainExtendedChildren(
            parentItem = item,
            children = (existingChildren + guidedChildren).distinctBy { child -> child.id }
        )
        return if (guidedChildren.isNotEmpty()) {
            sortMainAacGuidedItemsByUsage(children)
        } else {
            children
        }
    }

    private fun drinkLockedChildrenFor(parentItem: AacItem): List<String>? {
        return when (normalizeMainAacKey(parentItem.id)) {
            "thirsty",
            "drink" -> AAC_DRINK_ROOT_CHILDREN
            "water" -> AAC_DRINK_WATER_CHILDREN
            "tea" -> AAC_DRINK_TEA_CHILDREN
            in AAC_DRINK_TEA_IDS -> teaAddonChildrenFor(parentItem.id)
            "coffee" -> AAC_DRINK_COFFEE_CHILDREN
            "juice" -> AAC_DRINK_JUICE_CHILDREN
            "sparkling_drink" -> AAC_DRINK_SPARKLING_CHILDREN
            "milk_drinks" -> AAC_DRINK_MILK_CHILDREN
            in AAC_DRINK_TERMINAL_IDS -> emptyList()
            else -> null
        }
    }

    private fun teaAddonChildrenFor(teaId: String): List<String> {
        val normalizedTeaId = normalizeMainAacKey(teaId)
        return listOf(
            "${normalizedTeaId}_lemon",
            "${normalizedTeaId}_honey",
            "${normalizedTeaId}_honey_lemon"
        )
    }

    private fun painLockedChildrenFor(parentItem: AacItem): List<String>? {
        val parentId = normalizeMainAacKey(parentItem.id)
        return when (parentId) {
            "pain" -> if (isPainExtendedVersionEnabled()) {
                AAC_PAIN_ROOT_BASE_CHILDREN + AAC_PAIN_ROOT_EXTENDED_CHILDREN
            } else {
                AAC_PAIN_ROOT_BASE_CHILDREN
            }
            "head",
            "chest",
            "neck",
            "nose",
            "mouth" -> AAC_PAIN_STRENGTH_CHILDREN
            "left_arm",
            "right_arm" -> AAC_PAIN_ARM_DETAIL_CHILDREN
            "left_leg",
            "right_leg" -> AAC_PAIN_LEG_DETAIL_CHILDREN
            "back" -> AAC_PAIN_BACK_DETAIL_CHILDREN
            "belly" -> AAC_PAIN_BELLY_DETAIL_CHILDREN
            "eye" -> AAC_PAIN_EYE_SIDE_CHILDREN
            "ear" -> AAC_PAIN_EAR_SIDE_CHILDREN
            "tooth" -> AAC_PAIN_TOOTH_PART_CHILDREN
            "arm_shoulder",
            "arm_upper",
            "arm_elbow",
            "arm_forearm",
            "arm_wrist",
            "arm_palm",
            "arm_fingers",
            "leg_hip",
            "leg_thigh",
            "leg_knee",
            "leg_shin",
            "leg_ankle",
            "leg_foot",
            "leg_toes",
            "back_upper",
            "back_middle",
            "back_lower",
            "belly_left",
            "belly_right",
            "belly_upper",
            "belly_lower",
            "eye_left",
            "eye_right",
            "eye_both",
            "ear_left",
            "ear_right",
            "ear_both",
            "tooth_left",
            "tooth_right",
            "tooth_upper",
            "tooth_lower" -> AAC_PAIN_STRENGTH_CHILDREN
            "pain_light",
            "pain_medium",
            "pain_strong",
            "pain_very_strong" -> AAC_PAIN_TIME_CHILDREN
            in AAC_PAIN_TIME_IDS -> if (shouldShowPainContextChildren()) {
                AAC_PAIN_CONTEXT_CHILDREN
            } else {
                emptyList()
            }
            else -> null
        }
    }

    private fun shouldShowPainContextChildren(): Boolean {
        return currentMainAacConversationItems.any { item ->
            val itemId = normalizeMainAacKey(item.id)
            itemId in AAC_PAIN_LEG_CONTEXT_IDS || itemId in AAC_PAIN_BACK_CONTEXT_IDS
        }
    }

    private fun filterPainExtendedChildren(parentItem: AacItem, children: List<AacItem>): List<AacItem> {
        if (isPainExtendedVersionEnabled()) {
            return children
        }
        val parentId = normalizeMainAacKey(parentItem.id)
        val hiddenIds = when (parentId) {
            "pain" -> AAC_PAIN_EXTENDED_ROOT_IDS
            "left_arm",
            "right_arm",
            "left_leg",
            "right_leg",
            "back",
            "belly" -> AAC_PAIN_EXTENDED_DETAIL_IDS
            else -> emptySet<String>()
        }
        if (hiddenIds.isEmpty()) {
            return children
        }
        return children.filter { child -> normalizeMainAacKey(child.id) !in hiddenIds }
    }

    private fun isPainExtendedVersionEnabled(): Boolean {
        return getSharedPreferences(PREFS_AAC_GRID_SETTINGS, MODE_PRIVATE)
            .getBoolean(KEY_AAC_PAIN_EXTENDED_VERSION_ENABLED, false)
    }

    private fun recordMainAacUsage(item: AacItem) {
        AacUsageStats.recordUse(this, item.id)
    }

    private fun sortMainAacGuidedItemsByUsage(items: List<AacItem>): List<AacItem> {
        return AacUsageStats.sortByUsage(this, items)
    }

    private fun mainAacTopSuggestionItemId(items: List<AacItem>): String? {
        if(com.rehab2.aac.LiveQuestionChoices.questionActive())return null
        if (currentMainAacPageDebugId.startsWith("children:") ||
            currentMainAacPageDebugId.startsWith("guided:")
        ) {
            return AacUsageStats.topSuggestion(this, items.map { item -> item.id })
        }
        return null
    }

    private fun mainAacDisplayLabel(
        item: AacItem,
        languageCode: String,
        topSuggestionItemId: String?
    ): String {
        if (currentMainAacPageDebugId == "help_shortcuts" && item.id == "please") {
            return patientText("content.aac.moreOptions", languageCode, AacLocalizedTextResolver.resolveLabel(item, languageCode))
        }
        val resolvedLabel = AacLocalizedTextResolver.resolveLabel(item, languageCode).trim()
        val safeLabel = if (isLikelyCorruptAacDisplayText(resolvedLabel)) {
            item.labelSl.trim().takeUnless(::isLikelyCorruptAacDisplayText).orEmpty()
        } else {
            resolvedLabel
        }.uppercase(Locale.ROOT).ifBlank {
            when (item.id) {
                "yes" -> patientText("content.aac.word.yes.label", languageCode, "✓")
                "no" -> patientText("content.aac.word.no.label", languageCode, "✕")
                else -> ""
            }
        }
        return if (item.id == topSuggestionItemId && safeLabel.isNotBlank()) {
            val label = safeLabel
            "\u2b50 $label"
        } else {
            safeLabel
        }
    }

    private fun fixedMainAacAnswerDisplayMode(item: AacItem): String? {
        if (AacHomeLayout.enabled(this) && mainAacHistory.isEmpty() && item.id in AacHomeLayout.ids) return "both"
        if (item.id != "yes" && item.id != "no") return null
        return getSharedPreferences("aac_fixed_answer_display", MODE_PRIVATE)
            .getString(item.id, "both")
            ?.takeIf { it in setOf("symbol", "text", "both") }
            ?: "symbol"
    }

    private fun isLikelyCorruptAacDisplayText(text: String): Boolean {
        val normalizedText = text.trim()
        if (normalizedText.isBlank()) {
            return false
        }
        return listOf("Đ", "Ń", "Ĺ", "Â", "â", "�").any(normalizedText::contains)
    }

    private fun scheduleMainAacSentenceSpeech(itemSpeaksImmediately: Boolean) {
        mainAacAutoSentenceMaySpeakSingle = mainAacAutoSentenceMaySpeakSingle || !itemSpeaksImmediately
        mainHandler.removeCallbacks(mainAacAutoSentenceSpeakRunnable)
        mainHandler.postDelayed(mainAacAutoSentenceSpeakRunnable, MAIN_AAC_AUTO_SENTENCE_DELAY_MS)
        mainHandler.removeCallbacks(mainAacSentenceClearRunnable)
        mainHandler.postDelayed(mainAacSentenceClearRunnable, MAIN_AAC_SENTENCE_CLEAR_DELAY_MS)
    }

    private fun speakMainAacSentenceIfReady() {
        val items = mainAacSentenceManager.getItems()
        val shouldSpeakSentence = items.size > 1 || mainAacAutoSentenceMaySpeakSingle
        val languageCode = getActiveSpeechLanguage()
        val sentence = mainAacSentenceManager.getSpeakText(languageCode).trim()
        if (shouldSpeakSentence && sentence.isNotBlank()) {
            shouldLockMainAacInputOnSpeechStart = true
            lockMainAacInput()
            cancelMainAacGuidedAutoComplete()
            aacAudioPlayer.speakPatientText(sentence, languageCode)
            observeMainAac(AacEventType.SENTENCE_SPOKEN)
            clearMainAacSentenceState()
            shouldResetMainAacRootAfterSpeech = true
        }
    }

    private fun speakMainAacSentenceNow(languageCode: String) {
        val sentence = mainAacSentenceManager.getSpeakText(languageCode).trim()
        if (sentence.isNotBlank()) {
            shouldLockMainAacInputOnSpeechStart = true
            lockMainAacInput()
            showMainAacQuestion(sentence)
            aacAudioPlayer.speakPatientText(sentence, languageCode)
            observeMainAac(AacEventType.SENTENCE_SPOKEN)
            shouldResetMainAacRootAfterSpeech = true
        }
        clearMainAacSentenceState()
    }

    private fun resetMainAacAfterTerminalSpeech() {
        mainAacHistory.clear()
        hideMainAacQuestion()
        currentMainAacConversationParentItem = null
        currentMainAacConversationItems = emptyList()
        currentMainAacModifierItemsByGroup.clear()
        cancelMainAacGuidedAutoComplete()
        cancelMainAacVoiceAssistantQuestion()
        resetMainAacRoot()
    }

    private fun clearMainAacSentenceState(clearConversationContext: Boolean = true) {
        val observedNonEmpty = AacObservation.isEnabled(this) && !mainAacSentenceManager.isEmpty()
        mainAacSentenceManager.clear()
        if (observedNonEmpty) observeMainAac(AacEventType.SENTENCE_CLEARED)
        if (clearConversationContext) {
            currentMainAacConversationParentItem = null
            currentMainAacConversationItems = emptyList()
            currentMainAacModifierItemsByGroup.clear()
        }
        cancelMainAacGuidedAutoComplete()
        cancelMainAacVoiceAssistantQuestion()
        mainAacAutoSentenceMaySpeakSingle = false
        mainHandler.removeCallbacks(mainAacAutoSentenceSpeakRunnable)
        mainHandler.removeCallbacks(mainAacSentenceClearRunnable)
    }

    private fun mainAacPageOnePlacement(position: Int): List<AacPlacement> {
        return listOf(AacPlacement(pageId = "page_1", position5x5 = position))
    }

    private fun buildMainAacItems(): List<AacItem> {
        val legacyItems = listOf(
            mainAacItem(
                "drink",
                "PIJAČA",
                opensSubicons = true,
                children = listOf("water", "tea", "coffee", "drink_fanta", "drink_coca_cola", "drink_pepsi", "juice", "drink_milk"),
                isRootItem = false,
                visibleUnderIds = listOf("thirsty"),
                questionByLanguage = mapOf(
                    "sl" to "Kaj bi pila?",
                    "uk" to "Що ти хочеш пити?",
                    "en" to "What do you want to drink?"
                ),
                placements = emptyList()
            ),
            mainAacItem(
                "food",
                "HRANA",
                opensSubicons = true,
                children = listOf("soup", "bread", "food_yogurt", "food_banana", "food_apple", "food_lunch", "food_dinner", "sweet"),
                isRootItem = false,
                visibleUnderIds = listOf("hungry"),
                questionByLanguage = mapOf(
                    "sl" to "Kaj bi jedla?",
                    "uk" to "Що ти хочеш їсти?",
                    "en" to "What do you want to eat?"
                ),
                placements = emptyList()
            ),
            mainAacItem(
                "thirsty",
                "ŽEJNA SEM",
                "žejna sem",
                labelUk = "ХОЧУ ПИТИ",
                labelEn = "THIRSTY",
                speakTextUk = "Я хочу пити",
                speechTextEn = "I am thirsty",
                opensSubicons = true,
                children = listOf("water", "tea", "coffee", "drink_fanta", "drink_coca_cola", "drink_pepsi", "juice", "drink_milk"),
                questionByLanguage = mapOf(
                    "sl" to "Kaj bi pila?",
                    "uk" to "Що ти хочеш пити?",
                    "en" to "What do you want to drink?"
                ),
                placements = mainAacPageOnePlacement(4)
            ),
            mainAacItem(
                "hungry",
                "LAČNA SEM",
                "lačna sem",
                labelUk = "ХОЧУ ЇСТИ",
                labelEn = "HUNGRY",
                speakTextUk = "Я хочу їсти",
                speechTextEn = "I am hungry",
                opensSubicons = true,
                children = listOf("hungry_main_dish", "hungry_snack", "hungry_fast_food", "hungry_fruit", "hungry_dessert"),
                questionByLanguage = mapOf(
                    "sl" to "Kaj bi jedla?",
                    "uk" to "Що ти хочеш їсти?",
                    "en" to "What do you want to eat?"
                ),
                placements = mainAacPageOnePlacement(5)
            ),
            mainAacItem(
                "people",
                "LJUDJE",
                "ljudje",
                opensSubicons = true,
                children = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other"),
                questionByLanguage = mapOf("sl" to "O kom želiš govoriti?"),
                placements = mainAacPageOnePlacement(1)
            ),
            mainAacItem(
                "need",
                "POTREBUJEM",
                "potrebujem",
                opensSubicons = true,
                children = listOf("help", "water", "food", "wc", "blanket", "wheelchair", "crutch", "doctor", "nurse", "therapy"),
                questionByLanguage = mapOf("sl" to "Kaj potrebuješ?"),
                placements = mainAacPageOnePlacement(2)
            ),
            mainAacItem(
                "problem",
                "TEŽAVA",
                "imam težavo",
                opensSubicons = true,
                children = listOf("pain", "cannot", "cold", "hot", "afraid", "bad", "uncomfortable", "dont_know_problem"),
                questionByLanguage = mapOf("sl" to "Kaj je narobe?"),
                placements = mainAacPageOnePlacement(3)
            ),
            mainAacItem(
                "help",
                "POMOČ",
                "pomagaj mi",
                labelUk = "ДОПОМОГА",
                labelEn = "HELP",
                speakTextUk = "Допоможіть мені",
                speechTextEn = "Help me",
                fixedTopRowPosition = AacFixedTopRow.positions["help"],
                isRootItem = false,
                visibleUnderIds = listOf("need", "please", "care"),
                opensSubicons = true,
                children = listOf("wc", "dressing", "washing_help", "position", "bed", "water", "drink", "food"),
                questionByLanguage = mapOf("sl" to "Pri čem potrebuješ pomoč?")
            ),
            mainAacItem(
                "yes",
                "DA",
                "da",
                labelUk = "ТАК",
                labelEn = "YES",
                speakTextUk = "так",
                speechTextEn = "yes",
                fixedTopRowPosition = AacFixedTopRow.positions["yes"]
            ),
            mainAacItem(
                "thank_you",
                "HVALA",
                "hvala",
                labelUk = "ДЯКУЮ",
                labelEn = "THANK YOU",
                speakTextUk = "дякую",
                speechTextEn = "thank you",
                fixedTopRowPosition = AacFixedTopRow.positions["thank_you"]
            ),
            mainAacItem(
                "sorry",
                "OPROSTI",
                "oprosti",
                labelUk = "ВИБАЧТЕ",
                labelEn = "SORRY",
                speakTextUk = "вибачте",
                speechTextEn = "sorry",
                fixedTopRowPosition = null
            ),
            mainAacItem(
                "wc",
                "TOALETA",
                "Toaleta.",
                labelUk = "ТУАЛЕТ",
                labelEn = "TOILET",
                speakTextUk = "Мені потрібно в туалет",
                speechTextEn = "I need the toilet",
                opensSubicons = true,
                children = AacStarterContentV1.toaletaChildren,
                placements = mainAacPageOnePlacement(7)
            ),
            mainAacItem(
                "family_group",
                "DRUŽINA",
                "družina",
                labelUk = "СІМ'Я",
                labelEn = "FAMILY",
                speakTextUk = "сім'я",
                speechTextEn = "family",
                opensSubicons = true,
                children = listOf("dusan", "daughter", "son", "family", "who_is_coming", "when_come"),
                isRootItem = false,
                visibleUnderIds = listOf("people"),
                questionByLanguage = mapOf(
                    "sl" to "Koga iz družine?",
                    "uk" to "Кого з родини?",
                    "en" to "Which family member?"
                ),
                placements = emptyList()
            ),
            mainAacItem(
                "friends_group",
                "PRIJATELJI",
                "prijatelji",
                labelUk = "ДРУЗІ",
                labelEn = "FRIENDS",
                speakTextUk = "друзі",
                speechTextEn = "friends",
                opensSubicons = true,
                children = listOf("therapist", "doctor", "nurse", "who_is_coming", "when_come"),
                isRootItem = false,
                visibleUnderIds = listOf("people"),
                questionByLanguage = mapOf(
                    "sl" to "Kateri prijatelj?",
                    "uk" to "Який друг?",
                    "en" to "Which friend?"
                ),
                placements = emptyList()
            ),
            mainAacItem(
                "miss_someone",
                "POGREŠAM",
                "pogrešam vas",
                labelUk = "СУМУЮ",
                labelEn = "I MISS",
                speakTextUk = "Я сумую за вами",
                speechTextEn = "I miss you",
                isRootItem = false,
                visibleUnderIds = listOf("people", "person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other"),
                opensSubicons = true,
                children = listOf("miss_little", "miss_very"),
                questionByLanguage = mapOf("sl" to "Kako zelo?"),
                placements = emptyList()
            ),
            mainAacItem(
                "where_go",
                "KAM GREMO?",
                "kam gremo?",
                labelUk = "КУДИ ЙДЕМО?",
                labelEn = "WHERE ARE WE GOING?",
                speakTextUk = "Куди ми йдемо?",
                speechTextEn = "Where are we going?",
                isRootItem = false,
                visibleUnderIds = listOf("where_root"),
                placements = emptyList()
            ),
            mainAacItem(
                "what_do",
                "KAJ BOMO DELALI?",
                "kaj bomo delali?",
                labelUk = "ЩО МИ РОБИМО?",
                labelEn = "WHAT WILL WE DO?",
                speakTextUk = "Що ми будемо робити?",
                speechTextEn = "What will we do?",
                isRootItem = false,
                visibleUnderIds = listOf("what_root"),
                placements = emptyList()
            ),
            mainAacItem(
                "what_root",
                "KAJ?",
                "kaj?",
                opensSubicons = true,
                children = listOf("what_do", "what_is_this", "what_is_happening", "what_next", "what_did_i_say"),
                questionByLanguage = mapOf("sl" to "Kaj želiš vprašati?"),
                placements = mainAacPageOnePlacement(11)
            ),
            mainAacItem(
                "where_root",
                "KJE?",
                "kje?",
                opensSubicons = true,
                children = listOf("where_zana", "where_dusan", "where_are_we", "where_phone", "where_wheelchair"),
                questionByLanguage = mapOf("sl" to "Kaj iščeš ali kje je?"),
                placements = mainAacPageOnePlacement(12)
            ),
            mainAacItem(
                "when_root",
                "KDAJ?",
                "kdaj?",
                opensSubicons = true,
                children = listOf("when_come", "when_go", "when_therapy", "when_home", "when_eat"),
                questionByLanguage = mapOf("sl" to "Kaj želiš vprašati glede časa?"),
                placements = mainAacPageOnePlacement(13)
            ),
            mainAacItem("home", "DOMOV", "domov", placements = mainAacPageOnePlacement(14)),
            mainAacItem("other", "DRUGO", "drugo", placements = mainAacPageOnePlacement(15)),
            mainAacItem(
                "real_world",
                "RESNIČNI SVET",
                "resnični svet",
                opensSubicons = true,
                children = listOf("vending_drinks", "vending_coffee_tea", "shop", "restaurant", "transport"),
                questionByLanguage = mapOf("sl" to "Kje potrebuješ pomoč?"),
                placements = mainAacPageOnePlacement(16)
            ),
            mainAacItem(
                "feeling",
                "POČUTJE",
                opensSubicons = true,
                children = listOf("good", "bad", "tired", "afraid", "cold", "hot"),
                questionByLanguage = mapOf(
                    "sl" to "Kako se počutiš?",
                    "uk" to "Як ти почуваєшся?",
                    "en" to "How do you feel?"
                ),
                placements = mainAacPageOnePlacement(17)
            ),
            mainAacItem(
                "care",
                "NEGA",
                opensSubicons = true,
                children = listOf("diaper", "dressing_help", "washing_help", "body_position", "uncomfortable"),
                questionByLanguage = mapOf(
                    "sl" to "Kaj potrebuješ?",
                    "uk" to "Що тобі потрібно?",
                    "en" to "What do you need?"
                ),
                placements = mainAacPageOnePlacement(18)
            ),
            mainAacItem(
                "i_want",
                "RADA BI",
                "rada bi nekaj",
                labelUk = "Я ХОЧУ",
                labelEn = "I WANT",
                speakTextUk = "Я хочу",
                speechTextEn = "I want",
                isRootItem = false,
                visibleUnderIds = listOf("need"),
                placements = emptyList()
            ),
            mainAacItem(
                "dont_want",
                "NOČEM",
                "tega nočem",
                labelUk = "НЕ ХОЧУ",
                labelEn = "I DON'T WANT",
                speakTextUk = "Я цього не хочу",
                speechTextEn = "I don't want that",
                isRootItem = false,
                visibleUnderIds = listOf("problem", "other"),
                placements = emptyList()
            ),
            mainAacItem(
                "call",
                "POKLIČI",
                "prosim, pokličite nekoga",
                labelUk = "ПОДЗВОНИ",
                labelEn = "CALL",
                speakTextUk = "Будь ласка, подзвоніть комусь",
                speechTextEn = "Please call someone",
                opensSubicons = true,
                children = listOf("dusan", "daughter", "son", "doctor", "family"),
                isRootItem = false,
                visibleUnderIds = listOf("people", "need"),
                questionByLanguage = mapOf(
                    "sl" to "Koga naj pokličem?",
                    "uk" to "Кому подзвонити?",
                    "en" to "Who should I call?"
                ),
                placements = emptyList()
            ),
            mainAacItem(
                "message",
                "SPOROČILO",
                "pošljite sporočilo",
                labelUk = "ПОВІДОМЛЕННЯ",
                labelEn = "MESSAGE",
                speakTextUk = "Надішліть повідомлення",
                speechTextEn = "Send a message",
                isRootItem = false,
                visibleUnderIds = listOf("people"),
                placements = emptyList()
            ),
            mainAacItem(
                "rest",
                "POČITEK",
                "rada bi počivala",
                labelUk = "ВІДПОЧИНОК",
                labelEn = "REST",
                speakTextUk = "Я хочу відпочити",
                speechTextEn = "I want to rest",
                placements = mainAacPageOnePlacement(9)
            ),
            mainAacItem(
                "good",
                "DOBRO",
                "dobro sem",
                labelUk = "ДОБРЕ",
                labelEn = "GOOD",
                speakTextUk = "Мені добре",
                speechTextEn = "I am good",
                isRootItem = false,
                visibleUnderIds = listOf("feeling")
            ),
            mainAacItem(
                "bad",
                "SLABO",
                "slabo mi je",
                labelUk = "ПОГАНО",
                labelEn = "BAD",
                speakTextUk = "Мені погано",
                speechTextEn = "I feel bad",
                isRootItem = false,
                visibleUnderIds = listOf("feeling")
            ),
            mainAacItem(
                "turn_me",
                "OBRNI ME",
                "prosim, obrni me",
                labelUk = "ПОВЕРНІТЬ МЕНЕ",
                labelEn = "TURN ME",
                speakTextUk = "Будь ласка, поверніть мене",
                speechTextEn = "Please turn me",
                opensSubicons = true,
                children = listOf("turn_left", "turn_right", "turn_back", "turn_side"),
                isRootItem = false,
                visibleUnderIds = listOf("please", "care"),
                questionByLanguage = mapOf("sl" to "Kam?")
            ),
            mainAacItem(
                "dont_understand",
                "NE RAZUMEM",
                "ne razumem",
                labelUk = "НЕ РОЗУМІЮ",
                labelEn = "I DON'T UNDERSTAND",
                speakTextUk = "Я не розумію.",
                speechTextEn = "I don't understand",
                fixedTopRowPosition = AacFixedTopRow.positions["dont_understand"]
            ),
            mainAacItem(
                "no",
                "NE",
                "ne",
                labelUk = "НІ",
                labelEn = "NO",
                speakTextUk = "ні",
                speechTextEn = "no",
                fixedTopRowPosition = AacFixedTopRow.positions["no"]
            ),
            mainAacItem(
                "sleep",
                "SPATI",
                "želim spati",
                labelUk = "СПАТИ",
                labelEn = "SLEEP",
                speakTextUk = "Я хочу спати",
                speechTextEn = "I want to sleep"
            ),
            mainAacItem(
                "tired",
                "UTRUJENA",
                "utrujena sem",
                labelUk = "ВТОМЛЕНА",
                labelEn = "TIRED",
                speakTextUk = "Я втомлена",
                speechTextEn = "I am tired",
                isRootItem = true,
                visibleUnderIds = listOf("feeling"),
                placements = mainAacPageOnePlacement(8)
            ),
            mainAacItem(
                "cold",
                "MRAZ",
                "zebe me",
                labelUk = "ХОЛОДНО",
                labelEn = "COLD",
                speakTextUk = "Мені холодно",
                speechTextEn = "I am cold",
                isRootItem = false,
                visibleUnderIds = listOf("feeling")
            ),
            mainAacItem(
                "hot",
                "VROČE",
                "vroče mi je",
                labelUk = "ЖАРКО",
                labelEn = "HOT",
                speakTextUk = "Мені жарко",
                speechTextEn = "I am hot",
                isRootItem = false,
                visibleUnderIds = listOf("feeling")
            ),
            mainAacItem(
                "pain",
                "BOLI ME",
                "boli me",
                labelUk = "БОЛИТЬ",
                labelEn = "PAIN",
                speakTextUk = "Мені болить",
                speechTextEn = "I am in pain",
                opensSubicons = true,
                children = listOf("head", "arm", "leg", "belly", "back", "throat"),
                questionByLanguage = mapOf(
                    "sl" to "Kje te boli?",
                    "uk" to "Де тебе болить?",
                    "en" to "Where does it hurt?"
                ),
                placements = mainAacPageOnePlacement(6)
            ),
            mainAacItem(
                "pain_area",
                "BOLEČINA",
                "kje te boli?",
                labelUk = "БІЛЬ",
                labelEn = "PAIN",
                speakTextUk = "Де болить?",
                speechTextEn = "Where does it hurt?",
                opensSubicons = true,
                children = listOf("head", "arm", "leg", "belly", "back", "chest", "throat"),
                questionByLanguage = mapOf(
                    "sl" to "Kje te boli?",
                    "uk" to "Де тебе болить?",
                    "en" to "Where does it hurt?"
                ),
                isRootItem = false,
                visibleUnderIds = listOf("pain", "more")
            ),
            mainAacItem(
                "health",
                "ZDRAVJE",
                opensSubicons = true,
                children = listOf("doctor", "nurse", "pain_area", "bad"),
                questionByLanguage = mapOf(
                    "sl" to "Kaj je z zdravjem?",
                    "uk" to "Що зі здоров'ям?",
                    "en" to "What is wrong with health?"
                ),
                placements = mainAacPageOnePlacement(19)
            ),
            mainAacItem(
                "more",
                "VEČ",
                opensSubicons = true,
                children = listOf("repeat", "slower", "understand", "wheelchair", "not_safe", "stop_movement", "need_rest", "fear_falling", "move_me"),
                questionByLanguage = mapOf(
                    "sl" to "Kaj še potrebuješ?",
                    "uk" to "Що ще потрібно?",
                    "en" to "What else do you need?"
                ),
                isRootItem = false,
                visibleUnderIds = listOf("legacy_more")
            ),
            mainAacItem(
                "doctor",
                "ZDRAVNIK",
                "pokličite zdravnika",
                labelUk = "ЛІКАР",
                labelEn = "DOCTOR",
                speakTextUk = "Покличте лікаря",
                speechTextEn = "Call the doctor",
                isRootItem = false,
                visibleUnderIds = listOf("call", "health")
            ),
            mainAacItem(
                "family",
                "DRUŽINA",
                "pokličite družino",
                labelUk = "СІМ'Я",
                labelEn = "FAMILY",
                speakTextUk = "Покличте сім'ю",
                speechTextEn = "Call my family",
                isRootItem = false,
                visibleUnderIds = listOf("call")
            ),
            mainAacItem("wait", "POČAKAJ", "počakajte, prosim", labelUk = "ЗАЧЕКАЙТЕ", labelEn = "WAIT", speakTextUk = "зачекайте, будь ласка", speechTextEn = "wait, please", placements = mainAacPageOnePlacement(21)),
            mainAacItem(
                "repeat",
                "PONOVI",
                "prosim, ponovite",
                labelUk = "ПОВТОРІТЬ",
                labelEn = "REPEAT",
                speakTextUk = "повторіть, будь ласка",
                speechTextEn = "please repeat",
                opensSubicons = true,
                children = listOf("repeat_question", "repeat_last_sentence", "repeat_slower"),
                questionByLanguage = mapOf("sl" to "Kaj naj ponovim?"),
                placements = mainAacPageOnePlacement(20)
            ),
            mainAacItem(
                "slower",
                "POČASNEJE",
                "prosim, govorite počasneje",
                labelUk = "ПОВІЛЬНІШЕ",
                labelEn = "SLOWER",
                speakTextUk = "говоріть повільніше, будь ласка",
                speechTextEn = "please speak slower",
                opensSubicons = true,
                children = listOf("slower_little", "slower_much"),
                isRootItem = false,
                visibleUnderIds = listOf("please"),
                questionByLanguage = mapOf("sl" to "Kako počasi?")
            ),
            mainAacItem("stop", "USTAVI", "ustavi"),
            mainAacItem(
                "cannot",
                "NE MOREM",
                "ne morem",
                opensSubicons = true,
                children = listOf("cannot_speak", "cannot_stand", "cannot_drink", "cannot_eat", "cannot_move", "cannot_understand"),
                questionByLanguage = mapOf("sl" to "Česa ne moreš?"),
                placements = mainAacPageOnePlacement(23)
            ),
            mainAacItem(
                "cold_hot",
                "MRAZ/VROČE",
                "mraz ali vroče",
                opensSubicons = true,
                children = listOf("cold", "hot"),
                questionByLanguage = mapOf("sl" to "Kaj je?"),
                placements = mainAacPageOnePlacement(24)
            ),
            mainAacItem(
                "water",
                "VODA",
                "želim piti vodo",
                labelUk = "ВОДА",
                labelEn = "WATER",
                speakTextUk = "Я хочу пити воду",
                speechTextEn = "I want to drink water",
                isRootItem = false,
                visibleUnderIds = listOf("drink", "thirsty")
            ),
            mainAacItem(
                "water_detail",
                "VODA PODROBNO",
                "kakšno vodo",
                labelUk = "ЯКА ВОДА",
                labelEn = "WATER DETAILS",
                speakTextUk = "Яка вода?",
                speechTextEn = "What kind of water?",
                opensSubicons = true,
                children = listOf("cold_water", "warm_water", "sparkling_water", "non_sparkling_water"),
                isRootItem = false,
                visibleUnderIds = listOf("drink", "thirsty"),
                questionByLanguage = mapOf(
                    "sl" to "Kakšno vodo?",
                    "uk" to "Яку воду?",
                    "en" to "What kind of water?"
                )
            ),
            mainAacItem(
                "juice",
                "SOK",
                "želim piti sok",
                labelUk = "СІК",
                labelEn = "JUICE",
                speakTextUk = "Я хочу пити сік",
                speechTextEn = "I want to drink juice",
                isRootItem = false,
                visibleUnderIds = listOf("drink", "thirsty")
            ),
            mainAacItem(
                "tea",
                "ČAJ",
                "želim piti čaj",
                labelUk = "ЧАЙ",
                labelEn = "TEA",
                speakTextUk = "Я хочу пити чай",
                speechTextEn = "I want to drink tea",
                isRootItem = false,
                visibleUnderIds = listOf("drink", "thirsty")
            ),
            mainAacItem(
                "coffee",
                "KAVA",
                "želim piti kavo",
                labelUk = "КАВА",
                labelEn = "COFFEE",
                speakTextUk = "Я хочу пити каву",
                speechTextEn = "I want to drink coffee",
                isRootItem = false,
                visibleUnderIds = listOf("drink", "thirsty")
            ),
            mainAacItem(
                "cold_water",
                "MRZLA",
                "rada bi mrzlo vodo",
                labelUk = "ХОЛОДНА",
                labelEn = "COLD",
                speakTextUk = "Я хочу холодну воду",
                speechTextEn = "I want cold water",
                isRootItem = false,
                visibleUnderIds = listOf("water_detail")
            ),
            mainAacItem(
                "warm_water",
                "TOPLA",
                "rada bi toplo vodo",
                labelUk = "ТЕПЛА",
                labelEn = "WARM",
                speakTextUk = "Я хочу теплу воду",
                speechTextEn = "I want warm water",
                isRootItem = false,
                visibleUnderIds = listOf("water_detail")
            ),
            mainAacItem(
                "non_sparkling_water",
                "NEGAZIRANA",
                "rada bi negazirano vodo",
                labelUk = "НЕГАЗОВАНА",
                labelEn = "STILL",
                speakTextUk = "Я хочу негазовану воду",
                speechTextEn = "I want still water",
                isRootItem = false,
                visibleUnderIds = listOf("water_detail")
            ),
            mainAacItem(
                "sparkling_water",
                "GAZIRANA",
                "rada bi gazirano vodo",
                labelUk = "ГАЗОВАНА",
                labelEn = "SPARKLING",
                speakTextUk = "Я хочу газовану воду",
                speechTextEn = "I want sparkling water",
                isRootItem = false,
                visibleUnderIds = listOf("water_detail")
            ),
            mainAacItem(
                "soup",
                "JUHA",
                "želim jesti juho",
                labelUk = "СУП",
                labelEn = "SOUP",
                speakTextUk = "Я хочу їсти суп",
                speechTextEn = "I want to eat soup",
                isRootItem = false,
                visibleUnderIds = listOf("food", "hungry")
            ),
            mainAacItem(
                "bread",
                "KRUH",
                "želim jesti kruh",
                labelUk = "ХЛІБ",
                labelEn = "BREAD",
                speakTextUk = "Я хочу їсти хліб",
                speechTextEn = "I want to eat bread",
                isRootItem = false,
                visibleUnderIds = listOf("food", "hungry")
            ),
            mainAacItem(
                "fruit",
                "SADJE",
                "želim jesti sadje",
                labelUk = "ФРУКТИ",
                labelEn = "FRUIT",
                speakTextUk = "Я хочу їсти фрукти",
                speechTextEn = "I want to eat fruit",
                isRootItem = false,
                visibleUnderIds = listOf("food", "hungry")
            ),
            mainAacItem("head", "GLAVA", "boli me glava", labelUk = "ГОЛОВА", labelEn = "HEAD", speakTextUk = "У мене болить голова", speechTextEn = "My head hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("arm", "ROKA", "boli me roka", labelUk = "РУКА", labelEn = "ARM", speakTextUk = "У мене болить рука", speechTextEn = "My arm hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("leg", "NOGA", "boli me noga", labelUk = "НОГА", labelEn = "LEG", speakTextUk = "У мене болить нога", speechTextEn = "My leg hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("belly", "TREBUH", "boli me trebuh", labelUk = "ЖИВІТ", labelEn = "BELLY", speakTextUk = "У мене болить живіт", speechTextEn = "My stomach hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("back", "HRBET", "boli me hrbet", labelUk = "СПИНА", labelEn = "BACK", speakTextUk = "У мене болить спина", speechTextEn = "My back hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("chest", "PRSI", "boli me v prsih", labelUk = "ГРУДИ", labelEn = "CHEST", speakTextUk = "У мене болить у грудях", speechTextEn = "My chest hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("throat", "GRLO", "boli me grlo", labelUk = "ГОРЛО", labelEn = "THROAT", speakTextUk = "У мене болить горло", speechTextEn = "My throat hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area"))
        )
        val starterItems = AacStarterContentV1.items()
        val starterItemsById = starterItems.associateBy { item -> item.id }
        val enrichedLegacyItems = legacyItems.map { legacyItem ->
            val starterItem = starterItemsById[legacyItem.id]
            if (starterItem == null) {
                legacyItem
            } else {
                legacyItem.copy(
                    placements = legacyItem.placements.ifEmpty { starterItem.placements },
                    priority = if (legacyItem.priority == 0) starterItem.priority else legacyItem.priority,
                    isRootItem = legacyItem.isRootItem || starterItem.placements.isNotEmpty()
                )
            }
        }
        val legacyIds = legacyItems.map { item -> item.id }.toSet()
        val starterOnlyItems = starterItems.filter { item -> item.id !in legacyIds }
        return enrichedLegacyItems + starterOnlyItems
    }

    private fun mainAacItem(
        id: String,
        labelSl: String,
        speechText: String = labelSl.lowercase(Locale.ROOT),
        opensSubicons: Boolean = false,
        children: List<String> = emptyList(),
        isRootItem: Boolean = true,
        visibleUnderIds: List<String> = emptyList(),
        fixedTopRowPosition: Int? = null,
        labelUk: String? = null,
        labelEn: String? = null,
        speakTextUk: String? = null,
        speechTextEn: String? = null,
        questionByLanguage: Map<String, String> = emptyMap(),
        placements: List<AacPlacement> = emptyList()
    ): AacItem {
        return AacItem(
            id = id,
            labelSl = labelSl,
            labelUk = labelUk,
            labelEn = labelEn,
            imagePath = "",
            actionType = if (opensSubicons) "open_subicons" else "speak",
            targetPageId = "",
            speakTextSl = speechText,
            speakTextUk = speakTextUk,
            speechText = speechText,
            speechTextEn = speechTextEn,
            iconSource = IconSource.SYSTEM,
            visibleUnderIds = visibleUnderIds,
            children = children,
            questionByLanguage = questionByLanguage,
            placements = placements,
            isRootItem = isRootItem,
            fixedTopRowPosition = fixedTopRowPosition,
            addsToSentence = !opensSubicons,
            speaksImmediately = !opensSubicons,
            opensSubicons = opensSubicons
        )
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_VOLUME_MUTE -> return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun startStatusUpdates() {
        mainHandler.removeCallbacks(statusRefreshRunnable)
        mainHandler.post(statusRefreshRunnable)
    }

    private fun stopStatusUpdates() {
        mainHandler.removeCallbacks(statusRefreshRunnable)
    }

    private fun startSpeedUpdates() {
        if (!hasLocationPermission()) {
            previousTrackedLocation = null
            hasCurrentSpeedData = false
            currentSpeedKmh = 0f
            txtStatusSpeed.text = formatSpeedKmh(currentSpeedKmh, hasCurrentSpeedData)
            txtStatusTodayDistance.text = formatTodayDistance(readTodayDistanceMeters())
            requestLocationPermissionIfNeeded()
            return
        }

        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        val anyProviderEnabled = providers.any { provider ->
            try {
                locationManager.isProviderEnabled(provider)
            } catch (_: Exception) {
                false
            }
        }
        if (!anyProviderEnabled) {
            previousTrackedLocation = null
            hasCurrentSpeedData = false
            currentSpeedKmh = 0f
            txtStatusSpeed.text = formatSpeedKmh(currentSpeedKmh, hasCurrentSpeedData)
            txtStatusTodayDistance.text = formatTodayDistance(readTodayDistanceMeters())
            return
        }

        resetDailyDistanceIfNeeded()
        var lastLocation: Location? = null
        for (provider in providers) {
            if (!locationManager.isProviderEnabled(provider)) {
                continue
            }
            try {
                locationManager.requestLocationUpdates(provider, 1000L, 0f, speedLocationListener, Looper.getMainLooper())
                val candidate = locationManager.getLastKnownLocation(provider)
                if (candidate != null && (lastLocation == null || candidate.time > lastLocation.time)) {
                    lastLocation = candidate
                }
            } catch (_: SecurityException) {
                currentSpeedKmh = 0f
            } catch (_: IllegalArgumentException) {
            }
        }

        currentSpeedKmh = 0f
        previousTrackedLocation = lastLocation
        hasCurrentSpeedData = lastLocation?.let(::hasUsableSpeedLocation) == true
        txtStatusSpeed.text = formatSpeedKmh(currentSpeedKmh, hasCurrentSpeedData)
        txtStatusTodayDistance.text = formatTodayDistance(readTodayDistanceMeters())
    }

    private fun stopSpeedUpdates() {
        previousTrackedLocation = null
        try {
            locationManager.removeUpdates(speedLocationListener)
        } catch (_: SecurityException) {
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun requestLocationPermissionIfNeeded() {
        if (locationPermissionRequestShown ||
            prefs.getBoolean(PREF_LOCATION_PERMISSION_REQUESTED, false) ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M
        ) {
            return
        }
        locationPermissionRequestShown = true
        prefs.edit().putBoolean(PREF_LOCATION_PERMISSION_REQUESTED, true).apply()
        requestPermissions(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            REQUEST_LOCATION_PERMISSION_CODE
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if(requestCode==782) {
            val pending=mirrorPending;mirrorPending=false
            if(pending && grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED)openMirror()
            return
        }
        if (requestCode == REQUEST_LOCATION_PERMISSION_CODE && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
            startSpeedUpdates()
        } else if (requestCode == REQUEST_LOCATION_PERMISSION_CODE) {
            hasCurrentSpeedData = false
            currentSpeedKmh = 0f
            txtStatusSpeed.text = formatSpeedKmh(currentSpeedKmh, hasCurrentSpeedData)
            txtStatusTodayDistance.text = formatTodayDistance(readTodayDistanceMeters())
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun refreshStatusModule() {
        val displayLanguage = patientDisplayLanguage()
        findViewById<TextView>(R.id.btnAllowedApps).text=L10n.text("screen.main.apps", displayLanguage)
        com.rehab2.aac.OrientationWeatherCache.warm(this,getActiveSpeechLanguage())
        val activeLanguage = getActiveSpeechLanguage()
        if (::mainAacTileBindings.isInitialized &&
            currentMainAacItems.isNotEmpty() &&
            AacLanguageResolver.displayLanguage(this) != lastMainAacRenderedLanguage
        ) {
            refreshMainAacLanguageText()
            startMainAacPretranslation(activeLanguage)
        }
        val flagDrawable = flagDrawableForLanguage(activeLanguage)
        if (flagDrawable != 0) {
            txtStatusLanguageFlag.text = ""
            txtStatusLanguageFlag.background = ContextCompat.getDrawable(this, flagDrawable)
            txtStatusLanguageFlag.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0)
        } else {
            txtStatusLanguageFlag.background = null
            txtStatusLanguageFlag.text = flagForLanguage(activeLanguage)
        }
        val batteryLabel = readBatteryPercentage()?.let { java.text.NumberFormat.getPercentInstance(L10n.locale(displayLanguage)).format(it / 100.0) } ?: getString(R.string.battery_unknown_short)
        txtStatusBatteryNetwork.text = "$batteryLabel ${readNetworkLabel()}"
        val now = Date()
        txtStatusDay.text = L10n.dateSkeleton(now.time, "EEEE", displayLanguage).replaceFirstChar { it.titlecase(L10n.locale(displayLanguage)) }
        txtStatusDate.text = L10n.dateSkeleton(now.time, "Md", displayLanguage)
        txtStatusYearTime.text = L10n.dateSkeleton(now.time, "yHm", displayLanguage)
        refreshCompactStatusWeather()
        txtStatusSpeed.text = formatSpeedKmh(currentSpeedKmh, hasCurrentSpeedData)
        txtStatusTodayDistance.text = formatTodayDistance(readTodayDistanceMeters())
    }

    private fun refreshCompactStatusWeather() {
        val settings = StatusOrientationSettings.load(this)
        if (!settings.speakWeather || settings.weatherSourceUrl.isBlank()) {
            currentStatusWeatherText = null
            txtStatusWeather.visibility = View.GONE
            txtStatusWeather.text = ""
            return
        }
        val weatherText = currentStatusWeatherText
        if (weatherText.isNullOrBlank()) {
            txtStatusWeather.visibility = View.GONE
            txtStatusWeather.text = ""
        } else {
            txtStatusWeather.text = weatherText
            txtStatusWeather.visibility = View.VISIBLE
        }
        maybeFetchCompactStatusWeather(settings)
    }

    private fun maybeFetchCompactStatusWeather(settings: StatusOrientationSettings) {
        val nowMs = System.currentTimeMillis()
        if (isStatusWeatherFetchRunning || nowMs - lastStatusWeatherFetchAtMs < STATUS_WEATHER_REFRESH_INTERVAL_MS) {
            return
        }
        isStatusWeatherFetchRunning = true
        lastStatusWeatherFetchAtMs = nowMs
        val language = patientDisplayLanguage()
        Thread {
            val compactWeather = WeatherClient.fetchCompactStatus(applicationContext, settings.weatherSourceUrl, language)
            runOnUiThread {
                currentStatusWeatherText = compactWeather.takeIf { language == patientDisplayLanguage() }
                isStatusWeatherFetchRunning = false
                refreshCompactStatusWeather()
            }
        }.start()
    }

    private fun speakStatusOrientation() {
        val tapped=android.os.SystemClock.elapsedRealtime()
        ++statusOrientationRequestSerial
        val languageCode=getActiveSpeechLanguage()
        L10n.init(this)
        if (languageCode !in L10n.supported()) {
            Toast.makeText(this,uiText("screen.main.speechUnavailable"),Toast.LENGTH_SHORT).show();return
        }
        val speechText=StatusOrientationSpeaker.buildSpeechText(this,
            weatherSentence=com.rehab2.aac.OrientationWeatherCache.fresh(this,languageCode),languageCode=languageCode)
        logTechnical(TAG,"STATUS_TIMING eventReceivedMs=$tapped textPreparedMs=${android.os.SystemClock.elapsedRealtime()-tapped}")
        if(speechText.isBlank()) {
            Toast.makeText(this,uiText("screen.main.statusOff"),Toast.LENGTH_SHORT).show();return
        }
        aacAudioPlayer.speakStatusText(speechText,languageCode)
        com.rehab2.aac.OrientationWeatherCache.warm(this,languageCode)
    }

    private fun readBatteryPercentage(): Int? {
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
        } else {
            null
        }
    }

    private fun readNetworkLabel(): String {
        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            val networkInfo = connectivityManager.activeNetworkInfo ?: return "OFF"
            @Suppress("DEPRECATION")
            return when (networkInfo.type) {
                ConnectivityManager.TYPE_WIFI -> "WiFi"
                ConnectivityManager.TYPE_MOBILE -> "4G"
                else -> "OFF"
            }
        }

        val activeNetwork = connectivityManager.activeNetwork ?: return "OFF"
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return "OFF"
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "4G"
            else -> "OFF"
        }
    }

    private fun getActiveSpeechLanguage(): String {
        return AacLanguageResolver.readSelectedLanguageCode(this)
    }

    private fun getRawActiveSpeechLanguage(): String? {
        return prefs.getString(PREF_ACTIVE_SPEECH_LANGUAGE, null)
    }

    private fun getConfiguredSpeechLanguages(): List<String> {
        val first = prefs.getString(PREF_PATIENT_LANGUAGE_1, "sl").orEmpty().trim().lowercase(Locale.ROOT)
        val second = prefs.getString(PREF_PATIENT_LANGUAGE_2, "uk").orEmpty().trim().lowercase(Locale.ROOT)
        val third = prefs.getString(PREF_PATIENT_LANGUAGE_3, "").orEmpty().trim().lowercase(Locale.ROOT)
        return listOf(first.ifBlank { "sl" }, second.ifBlank { "uk" }, third)
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun flagForLanguage(languageCode: String): String {
        return when (languageCode.lowercase(Locale.ROOT)) {
            "sl" -> "SI"
            "uk" -> "UA"
            "en" -> "EN"
            "de" -> "DE"
            "hr" -> "HR"
            "sr" -> "RS"
            else -> languageCode.uppercase(Locale.ROOT)
        }
    }

    private fun languageLabel(languageCode: String): String {
        return when (languageCode.lowercase(Locale.ROOT)) {
            "sl" -> getString(R.string.language_label_sl)
            "uk" -> getString(R.string.language_label_uk)
            "en" -> getString(R.string.language_label_en)
            "de" -> getString(R.string.language_label_de)
            "hr" -> getString(R.string.language_label_hr)
            "sr" -> getString(R.string.language_label_sr)
            else -> Locale.forLanguageTag(languageCode).getDisplayName(Locale.forLanguageTag(languageCode)).ifBlank { languageCode }
        }
    }

    private fun showLanguagePicker() {
        val configuredLanguages = getConfiguredSpeechLanguages()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(8))
        }
        val content = ScrollView(this).apply {
            addView(container)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.language_picker_title)
            .setView(content)
            .setNegativeButton(R.string.dialog_cancel, null)
            .create()

        configuredLanguages.forEach { languageCode ->
            container.addView(createLanguageOptionView(languageCode) {
                if(callMedia!=null){callMedia?.selectLanguage(languageCode);dialog.dismiss();return@createLanguageOptionView}
                val profile = com.rehab2.patient.PatientProfileStore.load(this)
                if (!com.rehab2.patient.PatientProfileStore.save(this, profile.copy(speechLanguage=languageCode))) return@createLanguageOptionView
                prefs.edit().putString(PREF_ACTIVE_SPEECH_LANGUAGE, languageCode).apply()
                com.rehab2.camera.PatientModules.apply(this)
                refreshStatusModule()
                refreshMainAacLanguageText()
                startMainAacPretranslation(languageCode)
                dialog.dismiss()
            })
        }

        dialog.show()
    }

    private fun createLanguageOptionView(languageCode: String, onClick: () -> Unit): View {
        val option = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            minimumHeight = dp(120)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            val params = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = dp(12)
            layoutParams = params
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(0xFF1E2329.toInt())
                setStroke(dp(2), 0xFF5B6773.toInt())
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

        val flagDrawable = flagDrawableForLanguage(languageCode)
        if (flagDrawable != 0) {
            option.addView(ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(120), dp(72)).apply {
                    marginEnd = dp(18)
                }
                scaleType = ImageView.ScaleType.FIT_XY
                setImageResource(flagDrawable)
            })
        } else {
            option.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(120), dp(72)).apply {
                    marginEnd = dp(18)
                }
                gravity = android.view.Gravity.CENTER
                setTextColor(0xFFF4F7FA.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f)
                setTypeface(typeface, Typeface.BOLD)
                text = flagForLanguage(languageCode)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(0xFF2B3138.toInt())
                }
            })
        }

        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        labels.addView(TextView(this).apply {
            setTextColor(0xFFF4F7FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            setTypeface(typeface, Typeface.BOLD)
            text = flagForLanguage(languageCode)
        })

        labels.addView(TextView(this).apply {
            setTextColor(0xFFD6DDE4.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            text = languageLabel(languageCode).substringAfter(' ', languageLabel(languageCode))
        })

        option.addView(labels)
        return option
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).roundToInt()
    }

    private fun showAdminPinDialog(onSuccess: (() -> Unit)? = null) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            transformationMethod = PasswordTransformationMethod.getInstance()
            hint = getString(R.string.admin_pin_hint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.admin_pin_title)
            .setView(input)
            .setPositiveButton(R.string.dialog_ok) { _, _ ->
                val enteredPin = input.text?.toString().orEmpty()
                val expectedPin = prefs.getString(PREF_ADMIN_PIN, DEFAULT_ADMIN_PIN).orEmpty().ifBlank { DEFAULT_ADMIN_PIN }
                if (enteredPin == expectedPin) {
                    if (onSuccess != null) {
                        onSuccess()
                    } else {
                        startActivity(Intent(this, SettingsActivity::class.java))
                    }
                } else {
                    Toast.makeText(this, getString(R.string.wrong_pin), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .create()
        dialog.setOnShowListener {
            input.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
            input.postDelayed({
                val inputMethodManager = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                inputMethodManager?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            }, 120L)
        }
        dialog.show()
    }

    private fun trackDistance(location: Location) {
        resetDailyDistanceIfNeeded()
        if (consumePendingGpsBaselineReset()) {
            previousTrackedLocation = null
        }
        if (!isValidTrackedLocation(location)) {
            updateGpsDiagnostics(location, GPS_SIGNAL_WEAK, GPS_REASON_INVALID_TIME)
            return
        }
        if (!location.hasAccuracy()) {
            updateGpsDiagnostics(location, GPS_SIGNAL_WEAK, GPS_REASON_NO_ACCURACY)
            return
        }
        if (location.accuracy > MAX_REASONABLE_ACCURACY_METERS) {
            updateGpsDiagnostics(location, GPS_SIGNAL_WEAK, GPS_REASON_POOR_ACCURACY)
            return
        }
        val previousLocation = previousTrackedLocation
        if (previousLocation == null) {
            previousTrackedLocation = location
            updateGpsDiagnostics(location, GPS_SIGNAL_GOOD, GPS_REASON_NONE)
            return
        }

        val distanceMeters = previousLocation.distanceTo(location)
        if (!isReasonableDistance(previousLocation, location, distanceMeters)) {
            previousTrackedLocation = location
            return
        }

        previousTrackedLocation = location
        updateGpsDiagnostics(location, GPS_SIGNAL_GOOD, GPS_REASON_NONE)
        val roundedDistance = distanceMeters.roundToLong().coerceAtLeast(0L)
        if (roundedDistance <= 0L) {
            return
        }

        prefs.edit()
            .putLong(PREF_DISTANCE_TODAY_METERS, prefs.getLong(PREF_DISTANCE_TODAY_METERS, 0L) + roundedDistance)
            .putLong(PREF_DISTANCE_TOTAL_METERS, prefs.getLong(PREF_DISTANCE_TOTAL_METERS, 0L) + roundedDistance)
            .apply()
    }

    private fun isReasonableDistance(previousLocation: Location, location: Location, distanceMeters: Float): Boolean {
        if (!isValidTrackedLocation(previousLocation) || !isValidTrackedLocation(location)) {
            updateGpsDiagnostics(location, gpsSignalForAccuracy(location), GPS_REASON_INVALID_TIME, distanceMeters)
            return false
        }
        if (!distanceMeters.isFinite() || distanceMeters <= 0f) {
            updateGpsDiagnostics(location, gpsSignalForAccuracy(location), GPS_REASON_INVALID_TIME, distanceMeters)
            return false
        }
        if (distanceMeters < MIN_REASONABLE_DISTANCE_METERS) {
            updateGpsDiagnostics(location, gpsSignalForAccuracy(location), GPS_REASON_JITTER, distanceMeters)
            return false
        }
        if (distanceMeters > MAX_REASONABLE_DISTANCE_METERS) {
            updateGpsDiagnostics(location, GPS_SIGNAL_WEAK, GPS_REASON_TOO_FAST, distanceMeters)
            return false
        }
        val elapsedSeconds = (location.time - previousLocation.time) / 1000f
        if (!elapsedSeconds.isFinite() || elapsedSeconds <= 0f) {
            updateGpsDiagnostics(location, gpsSignalForAccuracy(location), GPS_REASON_INVALID_TIME, distanceMeters)
            return false
        }
        val speedKmh = resolveCalculatedSpeedKmh(distanceMeters, elapsedSeconds)
        if (!speedKmh.isFinite() || speedKmh > MAX_REASONABLE_SPEED_KMH) {
            updateGpsDiagnostics(location, gpsSignalForAccuracy(location), GPS_REASON_TOO_FAST, distanceMeters)
            return false
        }
        return true
    }

    private fun updateGpsDiagnostics(
        location: Location,
        signal: String,
        ignoredReason: String,
        rawDistanceMeters: Float = -1f
    ) {
        val accuracyMeters = if (location.hasAccuracy()) location.accuracy else -1f
        logTechnical(
            "Rehab2Gps",
            "decision=${if (ignoredReason == GPS_REASON_NONE) "ACCEPTED" else "REJECTED"} " +
                "signal=$signal accuracy=$accuracyMeters rawDistance=$rawDistanceMeters reason=$ignoredReason"
        )
        prefs.edit()
            .putFloat(PREF_GPS_LAST_ACCURACY_METERS, accuracyMeters)
            .putString(PREF_GPS_LAST_SIGNAL, signal)
            .putString(PREF_GPS_LAST_IGNORED_REASON, ignoredReason)
            .apply()
    }

    private fun resolveSpeedKmh(previousLocation: Location?, location: Location): Float {
        if (!location.hasAccuracy() || location.accuracy > MAX_REASONABLE_ACCURACY_METERS) {
            return 0f
        }
        if (location.hasSpeed()) {
            val speedKmh = location.speed * 3.6f
            return if (speedKmh.isFinite() && speedKmh <= MAX_REASONABLE_SPEED_KMH) {
                speedKmh.coerceAtLeast(0f)
            } else {
                0f
            }
        }
        if (previousLocation == null || !previousLocation.hasAccuracy() || previousLocation.accuracy > MAX_REASONABLE_ACCURACY_METERS) {
            return 0f
        }
        if (!isValidTrackedLocation(previousLocation) || !isValidTrackedLocation(location)) {
            return 0f
        }
        val distanceMeters = previousLocation.distanceTo(location)
        if (!distanceMeters.isFinite() || distanceMeters < MIN_REASONABLE_DISTANCE_METERS || distanceMeters > MAX_REASONABLE_DISTANCE_METERS) {
            return 0f
        }
        val elapsedSeconds = (location.time - previousLocation.time) / 1000f
        if (!elapsedSeconds.isFinite() || elapsedSeconds <= 0f) {
            return 0f
        }
        val speedKmh = resolveCalculatedSpeedKmh(distanceMeters, elapsedSeconds)
        return if (speedKmh.isFinite() && speedKmh <= MAX_REASONABLE_SPEED_KMH) {
            speedKmh.coerceAtLeast(0f)
        } else {
            0f
        }
    }

    private fun resolveCalculatedSpeedKmh(distanceMeters: Float, elapsedSeconds: Float): Float {
        return (distanceMeters / elapsedSeconds) * 3.6f
    }

    private fun isValidTrackedLocation(location: Location): Boolean {
        return location.time > 0L &&
            location.latitude.isFinite() &&
            location.longitude.isFinite() &&
            location.latitude in -90.0..90.0 &&
            location.longitude in -180.0..180.0
    }

    private fun hasUsableSpeedLocation(location: Location): Boolean {
        return location.hasAccuracy() && location.accuracy <= MAX_REASONABLE_ACCURACY_METERS
    }

    private fun formatSpeedKmh(speedKmh: Float, hasSpeedData: Boolean): String {
        if (!hasSpeedData) {
            return "0"
        }
        if (speedKmh < 0.05f) {
            return "0"
        }
        return L10n.number(speedKmh.roundToInt().coerceAtLeast(0), patientDisplayLanguage())
    }

    private fun readTodayDistanceMeters(): Long {
        return prefs.getLong(PREF_DISTANCE_TODAY_METERS, 0L).coerceAtLeast(0L)
    }

    private fun formatTodayDistance(distanceMeters: Long): String {
        val language = patientDisplayLanguage()
        val unit = if (distanceMeters < 1000L) "m" else "km"
        val amount = if (unit == "m") L10n.number(distanceMeters, language) else
            java.text.NumberFormat.getInstance(L10n.locale(language)).apply {
                minimumFractionDigits=2;maximumFractionDigits=2
            }.format(distanceMeters / 1000.0)
        val distanceText = L10n.text("unit.format", language, "value" to amount, "unit" to L10n.text("unit.$unit", language))
        return L10n.text("screen.main.distance", language, "distance" to distanceText)
    }

    private fun gpsSignalForAccuracy(location: Location): String {
        return if (location.hasAccuracy() && location.accuracy <= MAX_REASONABLE_ACCURACY_METERS) {
            GPS_SIGNAL_GOOD
        } else {
            GPS_SIGNAL_WEAK
        }
    }

    private fun consumePendingGpsBaselineReset(): Boolean {
        if (!prefs.getBoolean(PREF_GPS_RESET_BASELINE_REQUESTED, false)) {
            return false
        }
        prefs.edit().putBoolean(PREF_GPS_RESET_BASELINE_REQUESTED, false).apply()
        return true
    }

    private fun resetDailyDistanceIfNeeded() {
        val todayStamp = distanceDayFormat.format(Date())
        val storedStamp = prefs.getString(PREF_DISTANCE_DAY_STAMP, null)
        if (storedStamp == todayStamp) {
            return
        }
        prefs.edit()
            .putString(PREF_DISTANCE_DAY_STAMP, todayStamp)
            .putLong(PREF_DISTANCE_TODAY_METERS, 0L)
            .apply()
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).roundToInt()
    }

    private fun getPowerMode(): String =
        prefs.getString(PREF_POWER_MODE, DEFAULT_POWER_MODE).orEmpty().ifBlank { DEFAULT_POWER_MODE }

    private fun getAllowedUnplugMinutes(): Int =
        prefs.getInt(PREF_POWER_ALLOWED_UNPLUG_MINUTES, DEFAULT_POWER_ALLOWED_UNPLUG_MINUTES)

    private fun getWarningGraceMinutes(): Int =
        prefs.getInt(PREF_POWER_WARNING_GRACE_MINUTES, DEFAULT_POWER_WARNING_GRACE_MINUTES)

    private fun getCriticalBatteryPercent(): Int =
        prefs.getInt(PREF_POWER_CRITICAL_BATTERY_PERCENT, DEFAULT_POWER_CRITICAL_BATTERY_PERCENT)

    private fun getPowerBypassUntil(): Long =
        prefs.getLong(PREF_POWER_ADMIN_BYPASS_UNTIL, DEFAULT_POWER_ADMIN_BYPASS_UNTIL)

    private fun isKeepScreenOnWhileChargingEnabled(): Boolean =
        prefs.getBoolean(PREF_KEEP_SCREEN_ON_WHILE_CHARGING, DEFAULT_KEEP_SCREEN_ON_WHILE_CHARGING)

    private fun isPowerBypassActive(): Boolean =
        System.currentTimeMillis() < getPowerBypassUntil()

    private fun activatePowerBypass() {
        prefs.edit()
            .putLong(PREF_POWER_ADMIN_BYPASS_UNTIL, System.currentTimeMillis() + POWER_BYPASS_DURATION_MS)
            .apply()
        hidePowerOverlay()
        setScreenDimmed(false)
    }

    private fun registerPowerReceiver() {
        if (isPowerReceiverRegistered) {
            return
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(powerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(powerReceiver, filter)
        }
        isPowerReceiverRegistered = true
    }

    private fun unregisterPowerReceiver() {
        if (!isPowerReceiverRegistered) {
            return
        }
        try {
            unregisterReceiver(powerReceiver)
        } catch (_: IllegalArgumentException) {
        } finally {
            isPowerReceiverRegistered = false
        }
    }

    private fun refreshInitialPowerState() {
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        updatePowerConnectedState(isPluggedFromBatteryIntent(batteryIntent))
    }

    private fun isPluggedFromBatteryIntent(intent: Intent?): Boolean {
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return plugged != 0
    }

    private fun startPowerMonitoring() {
        mainHandler.removeCallbacks(powerMonitorRunnable)
        mainHandler.post(powerMonitorRunnable)
    }

    private fun stopPowerMonitoring() {
        mainHandler.removeCallbacks(powerMonitorRunnable)
    }

    private fun updatePowerConnectedState(isConnected: Boolean) {
        PowerRecovery.record(this,isConnected)
        if (isConnected) {
            isPowerConnected = true
            powerDisconnectedAtMs = 0L
            powerWarningShownAtMs = 0L
            PowerRecovery.cancelSleep(this)
            hidePowerOverlay()
            setScreenDimmed(false)
        } else {
            if (isPowerConnected) {
                powerDisconnectedAtMs = PowerRecovery.disconnectAt(this)
                powerWarningShownAtMs = 0L
            }
            isPowerConnected = false
        }
        applyKeepScreenOnPolicy()
    }

    private fun applyKeepScreenOnPolicy() {
        val waitingForSleep = !isPowerConnected && getPowerMode()!=POWER_MODE_ALWAYS_ON &&
            (isPowerBypassActive() || System.currentTimeMillis()<PowerRecovery.disconnectAt(this)+(getAllowedUnplugMinutes()+getWarningGraceMinutes())*60_000L)
        val shouldKeepScreenOn = (isPowerConnected && isKeepScreenOnWhileChargingEnabled()) || waitingForSleep
        if (shouldKeepScreenOn == isKeepScreenOnApplied) {
            return
        }
        if (shouldKeepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        isKeepScreenOnApplied = shouldKeepScreenOn
    }

    private fun evaluatePowerState() {
        applyKeepScreenOnPolicy()
        if (isPowerConnected) {
            hidePowerOverlay()
            setScreenDimmed(false)
            return
        }

        if (isPowerBypassActive()) {
            PowerRecovery.cancelSleep(this)
            hidePowerOverlay()
            setScreenDimmed(false)
            return
        }

        if (getPowerMode() == POWER_MODE_ALWAYS_ON) {
            PowerRecovery.cancelSleep(this)
            hidePowerOverlay()
            setScreenDimmed(false)
            return
        }

        val now = System.currentTimeMillis()
        powerDisconnectedAtMs = PowerRecovery.disconnectAt(this)

        val warningAt = powerDisconnectedAtMs + getAllowedUnplugMinutes() * 60_000L
        val sleepAt = warningAt + getWarningGraceMinutes() * 60_000L

        if (now < warningAt) {
            PowerRecovery.cancelSleep(this)
            hidePowerOverlay()
            setScreenDimmed(false)
            return
        }

        if (powerWarningShownAtMs == 0L) {
            powerWarningShownAtMs = now
        }

        if (now < sleepAt) {
            PowerRecovery.cancelSleep(this)
            showPowerOverlay(
                getString(R.string.power_overlay_connect_power),
                getString(R.string.power_overlay_power_disconnected)
            )
            setScreenDimmed(false)
            return
        }

        val secondaryText = if (getPowerMode() == POWER_MODE_BATTERY_SAVER) {
            getString(R.string.power_overlay_battery_saver_active)
        } else {
            getString(R.string.power_overlay_sleep_mode_active)
        }
        showPowerOverlay(
            getString(R.string.power_overlay_connect_power),
            secondaryText
        )
        setScreenDimmed(true)
        PowerRecovery.sleep(this)
    }

    private fun showPowerOverlay(primaryText: String, secondaryText: String) {
        txtPowerOverlayTitle.text = primaryText
        txtPowerOverlaySubtitle.text = secondaryText
        powerOverlay.visibility = View.VISIBLE
        isPowerOverlayVisible = true
    }

    private fun hidePowerOverlay() {
        powerOverlay.visibility = View.GONE
        isPowerOverlayVisible = false
    }

    private fun setScreenDimmed(dimmed: Boolean) {
        if (isSleepDimActive == dimmed) {
            return
        }

        val attributes = window.attributes
        if (dimmed) {
            savedScreenBrightness = attributes.screenBrightness
            attributes.screenBrightness = 0.05f
            window.attributes = attributes
            isSleepDimActive = true
        } else {
            attributes.screenBrightness = savedScreenBrightness
            window.attributes = attributes
            isSleepDimActive = false
        }
    }

    private fun refreshRadioTiles() {
        val stations = RadioStationStore(this)
            .getStationsForPage(currentRadioPage)
            .filter { it.visible }

        visibleRadioStations = List(6) { index ->
            if (index < RADIO_STATION_TILE_COUNT) {
                stations.firstOrNull { it.position == index + 1 }
            } else {
                null
            }
        }

        radioTiles.forEachIndexed { index, textView ->
            if (index == MP3_TILE_INDEX) {
                textView.text = getString(R.string.mp3_tile_label)
            } else {
                val station = visibleRadioStations[index]
                textView.text = station?.buttonLabel?.ifBlank { station.name } ?: getString(R.string.radio_empty_label)
            }
        }

        if (activeStationKey != null) {
            val stillVisible = visibleRadioStations.any { station ->
                station != null && stationKey(station) == activeStationKey
            }
            if (!stillVisible) {
                radioPlayerController.stop()
                activeStationKey = null
            }
        }

        updateRadioTileColors()
    }
    private fun handleRadioSwipe(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                radioTouchStartX = event.x
            }

            MotionEvent.ACTION_UP -> {
                val deltaX = event.x - radioTouchStartX
                if (deltaX <= -RADIO_SWIPE_THRESHOLD_PX) {
                    currentRadioPage += 1
                    refreshRadioTiles()
                    return true
                }
                if (deltaX >= RADIO_SWIPE_THRESHOLD_PX) {
                    currentRadioPage = (currentRadioPage - 1).coerceAtLeast(1)
                    refreshRadioTiles()
                    return true
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                radioTouchStartX = 0f
            }
        }
        return false
    }


    private fun handleRadioTileClick(index: Int) {
        recordLastAudioEvent("RADIO tile click index=${index + 1}")
        if (index == MP3_TILE_INDEX) {
            recordLastAudioEvent("RADIO MP3 tile opens local music")
            radioPlayerController.stop()
            activeStationKey = null
            updateRadioTileColors()
            startActivity(Intent(this, LocalMusicActivity::class.java))
            return
        }

        val station = visibleRadioStations.getOrNull(index)
        if (station == null) {
            recordLastAudioEvent("RADIO missing station index=${index + 1}")
            Toast.makeText(this, getString(R.string.radio_station_missing), Toast.LENGTH_SHORT).show()
            return
        }

        val key = stationKey(station)
        if (activeStationKey == key) {
            recordLastAudioEvent("RADIO stop active station=${station.buttonLabel.ifBlank { station.name }}")
            radioPlayerController.stop()
            activeStationKey = null
            updateRadioTileColors()
            return
        }

        activeStationKey = key
        updateRadioTileColors()
        recordLastAudioEvent("RADIO play request station=${station.buttonLabel.ifBlank { station.name }}")
        radioPlayerController.play(station.streamUrl)
    }

    private fun recordLastAudioEvent(event: String) {
        val safeEvent = com.rehab2.aac.TechnicalAudioEvent.redact(event)
        if (safeEvent.isBlank()) return
        val storedEvent = safeEvent.take(180)
        appendAudioDiagnosticEvent(storedEvent)
        logTechnical(TAG, "AUDIO EVENT: $storedEvent")
    }

    private fun appendAudioDiagnosticEvent(event: String) {
        val prefs = com.rehab2.aac.TechnicalAudioPreferences.forPatient(this)
        val existing = prefs.getString(KEY_AUDIO_EVENTS, "[]").orEmpty()
        val sourceArray = runCatching { JSONArray(existing) }.getOrElse { JSONArray() }
        val events = mutableListOf<JSONObject>()
        for (index in 0 until sourceArray.length()) {
            sourceArray.optJSONObject(index)?.let(events::add)
        }
        events += JSONObject()
            .put("timestamp", System.currentTimeMillis())
            .put("event", event)
        val trimmed = events.takeLast(AUDIO_EVENT_LIMIT)
        val targetArray = JSONArray()
        trimmed.forEach { targetArray.put(it) }
        prefs.edit().putString(KEY_AUDIO_EVENTS, targetArray.toString()).apply()
    }

    private fun stationKey(station: SavedRadioStation): String {
        return station.stationUuid.ifBlank { station.streamUrl }
    }

    private fun updateRadioTileColors() {
        radioTiles.forEachIndexed { index, textView ->
            if (index == MP3_TILE_INDEX) {
                textView.setBackgroundColor(RADIO_TILE_MP3)
                return@forEachIndexed
            }
            val station = visibleRadioStations.getOrNull(index)
            if (station == null) {
                textView.setBackgroundColor(RADIO_TILE_EMPTY)
            } else {
                val isActive = activeStationKey == stationKey(station)
                textView.setBackgroundColor(if (isActive) RADIO_TILE_GREEN else RADIO_TILE_BLUE)
            }
        }
    }

    private fun flagDrawableForLanguage(languageCode: String): Int {
        return when (languageCode.lowercase(Locale.ROOT)) {
            "sl" -> R.drawable.flag_si
            "uk" -> R.drawable.flag_ua
            else -> 0
        }
    }

    private fun configureVolumeSlider() {
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (audioManager.isVolumeFixed || maxVolume <= 0) {
            seekVolume.max = if (maxVolume > 0) maxVolume else 1
            seekVolume.progress = 0
            seekVolume.isEnabled = false
            return
        }

        seekVolume.isEnabled = true
        seekVolume.max = maxVolume
        syncVolumeSlider()
        seekVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || audioManager.isVolumeFixed) {
                    return
                }
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    private fun syncVolumeSlider() {
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (maxVolume <= 0) {
            seekVolume.isEnabled = false
            return
        }

        seekVolume.max = maxVolume
        val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        seekVolume.progress = currentVolume.coerceIn(0, maxVolume)
        seekVolume.isEnabled = !audioManager.isVolumeFixed
    }
}

