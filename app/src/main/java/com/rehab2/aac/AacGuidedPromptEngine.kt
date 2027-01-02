package com.rehab2.aac

import java.util.Locale

data class AacGuidedPrompt(
    val questionKey: String,
    val childIds: List<String>
) {
    fun question(language:String):String {
        val code=AacLanguageResolver.normalize(language)
        return if(code in com.rehab2.settings.L10n.supported())com.rehab2.settings.L10n.text(questionKey,code) else ""
    }
    val questionSl:String get()=question("sl")
}

object AacGuidedPromptEngine {
    fun helpText(item:AacItem, language:String):String {
        if(item.userEdited || item.locked || item.translationManualOverride){
            val personal=AacLocalizedTextResolver.resolveSpeakTextResult(item,language)
            if(personal.languageCode==language && personal.text.isNotBlank())return personal.text
        }
        return com.rehab2.settings.L10n.text("help.urgent.urgent_help.speech",language)
    }

    /** A patient statement and the optional guide are independent choices. */
    internal data class Opening(val statement:String, val question:String, val translate:Boolean)
    internal fun opening(item:AacItem, language:String, mode:String?, single:Boolean, guided:Boolean,
                         legacyPartial:()->String, fallback:()->String):Opening {
        val legacy=mode==null
        val personal=item.locked || item.userEdited || item.translationManualOverride
        val statement=when {
            !single || mode=="navigate_only" -> ""
            legacy -> legacyPartial()
            mode=="speak_label" -> AacLocalizedTextResolver.resolveLabel(item,language)
            else -> AacLocalizedTextResolver.resolveSpeakTextResult(item,language)
                .takeIf { it.languageCode==language && !it.usedLanguageFallback }?.text.orEmpty()
        }.trim()
        val ask=guided && canAsk(item)
        val question=if(!ask) "" else branch(item,language,allowGeneric=!legacy).ifBlank {
            if(personal) "" else fallback()
        }.trim()
        return Opening(statement,question,ask && legacy && !personal && question.isBlank())
    }

    private fun canAsk(item:AacItem)=item.guidedQuestionsEnabled &&
        item.id !in setOf("yes","no","thank_you","help","soca_help","urgent_help","back_to_main") &&
        item.actionType !in setOf("go_back","go_home")

    /** Same question for offline preparation and for the live branch. */
    fun branch(item:AacItem,language:String,allowGeneric:Boolean=true):String {
        if(!canAsk(item))return ""
        val stored=AacLocalizedTextResolver.resolveQuestion(item,language).orEmpty().trim()
        if(item.userEdited || item.locked || item.translationManualOverride)return stored
        val key=when(item.id){
            "need" -> "content.starter.need.question"
            "lets_go","go" -> "content.guide.goWhere"
            else -> null
        }
        return if(key!=null)com.rehab2.settings.L10n.text(key,language)
            else questionFor(item,language).ifBlank { stored }.ifBlank {
                if(allowGeneric && (item.children.isNotEmpty() || item.opensSubicons))com.rehab2.settings.L10n.text("content.guide.choose",language) else ""
            }
    }

    fun promptFor(item: AacItem): AacGuidedPrompt? {
        return promptForId(item.id)
    }

    fun questionFor(item: AacItem, language:String="sl"): String {
        return promptFor(item)?.question(language).orEmpty()
    }

    fun childIdsFor(item: AacItem): List<String> {
        return promptFor(item)?.childIds.orEmpty()
    }

    fun followUpFor(sequenceItems: List<AacItem>, selectedItem: AacItem): AacGuidedPrompt? {
        val rootItem = sequenceItems.firstOrNull() ?: return null
        val rootId = normalize(rootItem.id)
        val selectedId = normalize(selectedItem.id)
        return dailyLifeFollowUp(rootId, selectedId)
    }

    fun hasFlow(item: AacItem): Boolean {
        return promptFor(item) != null
    }

    fun isFollowUpAnswer(item: AacItem): Boolean {
        return normalize(item.id) in FOLLOW_UP_ANSWER_IDS
    }

    private fun promptForId(id: String): AacGuidedPrompt? {
        return when (normalize(id)) {
            "thirsty", "drink" -> AacGuidedPrompt(
                questionKey = "content.guide.chooseDrink",
                childIds = listOf(
                    "water",
                    "tea",
                    "coffee",
                    "juice",
                    "sparkling_drink",
                    "milk_drinks"
                )
            )
            "hungry", "food" -> AacGuidedPrompt(
                questionKey = "content.guide.chooseFood",
                childIds = listOf("soup", "bread", "food_yogurt", "food_banana", "food_apple", "food_lunch", "food_dinner", "sweet")
            )
            "pain", "pain_area" -> AacGuidedPrompt(
                questionKey = "content.guide.painPart",
                childIds = listOf("head", "left_arm", "right_arm", "left_leg", "right_leg", "back", "belly", "chest")
            )
            "wc" -> AacGuidedPrompt(
                questionKey = "content.guide.chooseNeed",
                childIds = listOf("wc_now", "wc_soon", "wc_help", "dressing_help", "washing_help")
            )
            "real_world" -> AacGuidedPrompt(
                questionKey = "content.guide.helpWhere",
                childIds = listOf("vending_drinks", "vending_coffee_tea", "shop", "restaurant", "transport")
            )
            "vending_drinks" -> AacGuidedPrompt(
                questionKey = "content.guide.choose",
                childIds = listOf("drink_fanta", "drink_coca_cola", "drink_pepsi", "water", "juice")
            )
            "vending_coffee_tea" -> AacGuidedPrompt(
                questionKey = "content.guide.choose",
                childIds = listOf("coffee", "tea", "drink_milk", "vending_photo_step_1", "vending_photo_step_2")
            )
            "miss_someone" -> AacGuidedPrompt(
                questionKey = "content.guide.missWhom",
                childIds = listOf(
                    "person_dusan",
                    "person_zana",
                    "person_sergej",
                    "person_julija",
                    "person_oksana",
                    "person_inna",
                    "person_franc"
                )
            )
            "dont_want" -> AacGuidedPrompt(
                questionKey = "content.guide.dontWant",
                childIds = listOf(
                    "water",
                    "tea",
                    "coffee",
                    "drink_fanta",
                    "drink_pepsi",
                    "drink_coca_cola",
                    "juice",
                    "soup",
                    "bread",
                    "food_yogurt",
                    "food_banana",
                    "therapy"
                )
            )
            else -> null
        }
    }

    private fun dailyLifeFollowUp(rootId: String, selectedId: String): AacGuidedPrompt? {
        return when {
            rootId in FOOD_ROOT_IDS && selectedId in FOOD_TARGET_IDS -> AacGuidedPrompt(
                questionKey = "content.guide.amountWhen",
                childIds = listOf("food_little", "food_more", "food_enough", "food_later")
            )
            rootId in PAIN_ROOT_IDS && selectedId in PAIN_BODY_PART_IDS -> AacGuidedPrompt(
                questionKey = "content.guide.painStrength",
                childIds = listOf("pain_light", "pain_medium", "pain_strong", "pain_very_strong")
            )
            rootId in PAIN_ROOT_IDS && selectedId in PAIN_INTENSITY_IDS -> AacGuidedPrompt(
                questionKey = "content.guide.sinceWhen",
                childIds = listOf("pain_since_today", "pain_since_yesterday", "pain_since_morning", "pain_since_evening", "pain_since_long")
            )
            else -> null
        }
    }

    private fun normalize(value: String): String {
        return value.trim()
            .lowercase(Locale.ROOT)
            .replace("č", "c")
            .replace("š", "s")
            .replace("ž", "z")
            .replace("ć", "c")
            .replace("đ", "d")
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }

    private val DRINK_ROOT_IDS = setOf("thirsty", "drink")
    private val FOOD_ROOT_IDS = setOf("hungry", "food")
    private val DRINK_TARGET_IDS = setOf(
        "water",
        "tea",
        "coffee",
        "juice",
        "sparkling_drink",
        "milk_drinks"
    )
    private val FOOD_TARGET_IDS = setOf(
        "soup",
        "bread",
        "food_yogurt",
        "food_banana",
        "food_apple",
        "food_lunch",
        "food_dinner",
        "sweet"
    )
    private val PAIN_ROOT_IDS = setOf("pain", "pain_area")
    private val PAIN_BODY_PART_IDS = setOf(
        "head",
        "left_arm",
        "right_arm",
        "left_leg",
        "right_leg",
        "back",
        "belly",
        "chest",
        "neck",
        "eye",
        "ear",
        "nose",
        "mouth",
        "tooth",
        "arm_shoulder",
        "arm_upper",
        "arm_elbow",
        "arm_forearm",
        "arm_wrist",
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
        "tooth_lower"
    )
    private val PAIN_INTENSITY_IDS = setOf("pain_light", "pain_medium", "pain_strong", "pain_very", "pain_very_strong")
    private val FOLLOW_UP_ANSWER_IDS = setOf(
        "yes",
        "drink_cold",
        "drink_warm",
        "drink_small",
        "drink_more",
        "drink_no_additive",
        "coffee_plain",
        "coffee_milk",
        "coffee_no_sugar",
        "food_little",
        "food_enough",
        "food_later",
        "pain_light",
        "pain_medium",
        "pain_strong",
        "pain_very",
        "pain_now",
        "pain_today",
        "pain_many_days",
        "pain_very_strong",
        "pain_since_today",
        "pain_since_yesterday",
        "pain_since_morning",
        "pain_since_evening",
        "pain_since_long",
        "pain_when_moving",
        "pain_when_lifting",
        "pain_when_gripping",
        "pain_when_walking",
        "pain_when_sitting",
        "pain_when_standing"
    )
}
