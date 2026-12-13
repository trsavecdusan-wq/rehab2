package com.rehab2.aac

/** Existing main-screen defaults, shared with the protected recovery review. No storage writes. */
object AacRuntimeDefaults {
    private fun mainAacPageOnePlacement(position: Int): List<AacPlacement> {
        return listOf(AacPlacement(pageId = "page_1", position5x5 = position))
    }

    fun items(): List<AacItem> {
        val legacyItems = listOf(
            mainAacItem("drink", opensSubicons = true, children = listOf("water", "tea", "coffee", "drink_fanta", "drink_coca_cola", "drink_pepsi", "juice", "drink_milk"), isRootItem = false, visibleUnderIds = listOf("thirsty"), questionByLanguage = mapOf("en" to "What do you want to drink?"), hasQuestion = true, placements = emptyList()),
            mainAacItem("food", opensSubicons = true, children = listOf("soup", "bread", "food_yogurt", "food_banana", "food_apple", "food_lunch", "food_dinner", "sweet"), isRootItem = false, visibleUnderIds = listOf("hungry"), questionByLanguage = mapOf("en" to "What do you want to eat?"), hasQuestion = true, placements = emptyList()),
            mainAacItem("thirsty", labelEn = "THIRSTY", speechTextEn = "I am thirsty", opensSubicons = true, children = listOf("water", "tea", "coffee", "drink_fanta", "drink_coca_cola", "drink_pepsi", "juice", "drink_milk"), questionByLanguage = mapOf("en" to "What do you want to drink?"), hasQuestion = true, placements = mainAacPageOnePlacement(4)),
            mainAacItem("hungry", labelEn = "HUNGRY", speechTextEn = "I am hungry", opensSubicons = true, children = listOf("hungry_main_dish", "hungry_snack", "hungry_fast_food", "hungry_fruit", "hungry_dessert"), questionByLanguage = mapOf("en" to "What do you want to eat?"), hasQuestion = true, placements = mainAacPageOnePlacement(5)),
            mainAacItem("people", opensSubicons = true, children = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other"), hasQuestion = true, placements = mainAacPageOnePlacement(1)),
            mainAacItem("need", opensSubicons = true, children = listOf("help", "water", "food", "wc", "blanket", "wheelchair", "crutch", "doctor", "nurse", "therapy"), hasQuestion = true, placements = mainAacPageOnePlacement(2)),
            mainAacItem("problem", opensSubicons = true, children = listOf("pain", "cannot", "cold", "hot", "afraid", "bad", "uncomfortable", "dont_know_problem"), hasQuestion = true, placements = mainAacPageOnePlacement(3)),
            mainAacItem("help", labelEn = "HELP", speechTextEn = "Help me", fixedTopRowPosition = AacFixedTopRow.positions["help"], isRootItem = false, visibleUnderIds = listOf("need", "please", "care"), opensSubicons = true, children = listOf("wc", "dressing", "washing_help", "position", "bed", "water", "drink", "food"), hasQuestion = true),
            mainAacItem("yes", labelEn = "YES", speechTextEn = "yes", fixedTopRowPosition = AacFixedTopRow.positions["yes"]),
            mainAacItem("thank_you", labelEn = "THANK YOU", speechTextEn = "thank you", fixedTopRowPosition = AacFixedTopRow.positions["thank_you"]),
            mainAacItem("sorry", labelEn = "SORRY", speechTextEn = "sorry", fixedTopRowPosition = null),
            mainAacItem("wc", labelEn = "TOILET", speechTextEn = "I need the toilet", opensSubicons = true, children = AacStarterContentV1.toaletaChildren, placements = mainAacPageOnePlacement(7)),
            mainAacItem("family_group", labelEn = "FAMILY", speechTextEn = "family", opensSubicons = true, children = listOf("dusan", "daughter", "son", "family", "who_is_coming", "when_come"), isRootItem = false, visibleUnderIds = listOf("people"), questionByLanguage = mapOf("en" to "Which family member?"), hasQuestion = true, placements = emptyList()),
            mainAacItem("friends_group", labelEn = "FRIENDS", speechTextEn = "friends", opensSubicons = true, children = listOf("therapist", "doctor", "nurse", "who_is_coming", "when_come"), isRootItem = false, visibleUnderIds = listOf("people"), questionByLanguage = mapOf("en" to "Which friend?"), hasQuestion = true, placements = emptyList()),
            mainAacItem("miss_someone", labelEn = "I MISS", speechTextEn = "I miss you", isRootItem = false, visibleUnderIds = listOf("people", "person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other"), opensSubicons = true, children = listOf("miss_little", "miss_very"), hasQuestion = true, placements = emptyList()),
            mainAacItem("where_go", labelEn = "WHERE ARE WE GOING?", speechTextEn = "Where are we going?", isRootItem = false, visibleUnderIds = listOf("where_root"), placements = emptyList()),
            mainAacItem("what_do", labelEn = "WHAT WILL WE DO?", speechTextEn = "What will we do?", isRootItem = false, visibleUnderIds = listOf("what_root"), placements = emptyList()),
            mainAacItem("what_root", opensSubicons = true, children = listOf("what_do", "what_is_this", "what_is_happening", "what_next", "what_did_i_say"), hasQuestion = true, placements = mainAacPageOnePlacement(11)),
            mainAacItem("where_root", opensSubicons = true, children = listOf("where_zana", "where_dusan", "where_are_we", "where_phone", "where_wheelchair"), hasQuestion = true, placements = mainAacPageOnePlacement(12)),
            mainAacItem("when_root", opensSubicons = true, children = listOf("when_come", "when_go", "when_therapy", "when_home", "when_eat"), hasQuestion = true, placements = mainAacPageOnePlacement(13)),
            mainAacItem("home", placements = mainAacPageOnePlacement(14)),
            mainAacItem("other", placements = mainAacPageOnePlacement(15)),
            mainAacItem("real_world", opensSubicons = true, children = listOf("vending_drinks", "vending_coffee_tea", "shop", "restaurant", "transport"), hasQuestion = true, placements = mainAacPageOnePlacement(16)),
            mainAacItem("feeling", opensSubicons = true, children = listOf("good", "bad", "tired", "afraid", "cold", "hot"), questionByLanguage = mapOf("en" to "How do you feel?"), hasQuestion = true, placements = mainAacPageOnePlacement(17)),
            mainAacItem("care", opensSubicons = true, children = listOf("diaper", "dressing_help", "washing_help", "body_position", "uncomfortable"), questionByLanguage = mapOf("en" to "What do you need?"), hasQuestion = true, placements = mainAacPageOnePlacement(18)),
            mainAacItem("i_want", labelEn = "I WANT", speechTextEn = "I want", isRootItem = false, visibleUnderIds = listOf("need"), placements = emptyList()),
            mainAacItem("dont_want", labelEn = "I DON'T WANT", speechTextEn = "I don't want that", isRootItem = false, visibleUnderIds = listOf("problem", "other"), placements = emptyList()),
            mainAacItem("call", labelEn = "CALL", speechTextEn = "Please call someone", opensSubicons = true, children = listOf("dusan", "daughter", "son", "doctor", "family"), isRootItem = false, visibleUnderIds = listOf("people", "need"), questionByLanguage = mapOf("en" to "Who should I call?"), hasQuestion = true, placements = emptyList()),
            mainAacItem("message", labelEn = "MESSAGE", speechTextEn = "Send a message", isRootItem = false, visibleUnderIds = listOf("people"), placements = emptyList()),
            mainAacItem("rest", labelEn = "REST", speechTextEn = "I want to rest", placements = mainAacPageOnePlacement(9)),
            mainAacItem("good", labelEn = "GOOD", speechTextEn = "I am good", isRootItem = false, visibleUnderIds = listOf("feeling")),
            mainAacItem("bad", labelEn = "BAD", speechTextEn = "I feel bad", isRootItem = false, visibleUnderIds = listOf("feeling")),
            mainAacItem("turn_me", labelEn = "TURN ME", speechTextEn = "Please turn me", opensSubicons = true, children = listOf("turn_left", "turn_right", "turn_back", "turn_side"), isRootItem = false, visibleUnderIds = listOf("please", "care"), hasQuestion = true),
            mainAacItem("dont_understand", labelEn = "I DON'T UNDERSTAND", speechTextEn = "I don't understand", fixedTopRowPosition = AacFixedTopRow.positions["dont_understand"]),
            mainAacItem("no", labelEn = "NO", speechTextEn = "no", fixedTopRowPosition = AacFixedTopRow.positions["no"]),
            mainAacItem("sleep", labelEn = "SLEEP", speechTextEn = "I want to sleep"),
            mainAacItem("tired", labelEn = "TIRED", speechTextEn = "I am tired", isRootItem = true, visibleUnderIds = listOf("feeling"), placements = mainAacPageOnePlacement(8)),
            mainAacItem("cold", labelEn = "COLD", speechTextEn = "I am cold", isRootItem = false, visibleUnderIds = listOf("feeling")),
            mainAacItem("hot", labelEn = "HOT", speechTextEn = "I am hot", isRootItem = false, visibleUnderIds = listOf("feeling")),
            mainAacItem("pain", labelEn = "PAIN", speechTextEn = "I am in pain", opensSubicons = true, children = listOf("head", "arm", "leg", "belly", "back", "throat"), questionByLanguage = mapOf("en" to "Where does it hurt?"), hasQuestion = true, placements = mainAacPageOnePlacement(6)),
            mainAacItem("pain_area", labelEn = "PAIN", speechTextEn = "Where does it hurt?", opensSubicons = true, children = listOf("head", "arm", "leg", "belly", "back", "chest", "throat"), questionByLanguage = mapOf("en" to "Where does it hurt?"), hasQuestion = true, isRootItem = false, visibleUnderIds = listOf("pain", "more")),
            mainAacItem("health", opensSubicons = true, children = listOf("doctor", "nurse", "pain_area", "bad"), questionByLanguage = mapOf("en" to "What is wrong with health?"), hasQuestion = true, placements = mainAacPageOnePlacement(19)),
            mainAacItem("more", opensSubicons = true, children = listOf("repeat", "slower", "understand", "wheelchair", "not_safe", "stop_movement", "need_rest", "fear_falling", "move_me"), questionByLanguage = mapOf("en" to "What else do you need?"), hasQuestion = true, isRootItem = false, visibleUnderIds = listOf("legacy_more")),
            mainAacItem("doctor", labelEn = "DOCTOR", speechTextEn = "Call the doctor", isRootItem = false, visibleUnderIds = listOf("call", "health")),
            mainAacItem("family", labelEn = "FAMILY", speechTextEn = "Call my family", isRootItem = false, visibleUnderIds = listOf("call")),
            mainAacItem("wait", labelEn = "WAIT", speechTextEn = "wait, please", placements = mainAacPageOnePlacement(21)),
            mainAacItem("repeat", labelEn = "REPEAT", speechTextEn = "please repeat", opensSubicons = true, children = listOf("repeat_question", "repeat_last_sentence", "repeat_slower"), hasQuestion = true, placements = mainAacPageOnePlacement(20)),
            mainAacItem("slower", labelEn = "SLOWER", speechTextEn = "please speak slower", opensSubicons = true, children = listOf("slower_little", "slower_much"), isRootItem = false, visibleUnderIds = listOf("please"), hasQuestion = true),
            mainAacItem("stop"),
            mainAacItem("cannot", opensSubicons = true, children = listOf("cannot_speak", "cannot_stand", "cannot_drink", "cannot_eat", "cannot_move", "cannot_understand"), hasQuestion = true, placements = mainAacPageOnePlacement(23)),
            mainAacItem("cold_hot", opensSubicons = true, children = listOf("cold", "hot"), hasQuestion = true, placements = mainAacPageOnePlacement(24)),
            mainAacItem("water", labelEn = "WATER", speechTextEn = "I want to drink water", isRootItem = false, visibleUnderIds = listOf("drink", "thirsty")),
            mainAacItem("water_detail", labelEn = "WATER DETAILS", speechTextEn = "What kind of water?", opensSubicons = true, children = listOf("cold_water", "warm_water", "sparkling_water", "non_sparkling_water"), isRootItem = false, visibleUnderIds = listOf("drink", "thirsty"), questionByLanguage = mapOf("en" to "What kind of water?"), hasQuestion = true),
            mainAacItem("juice", labelEn = "JUICE", speechTextEn = "I want to drink juice", isRootItem = false, visibleUnderIds = listOf("drink", "thirsty")),
            mainAacItem("tea", labelEn = "TEA", speechTextEn = "I want to drink tea", isRootItem = false, visibleUnderIds = listOf("drink", "thirsty")),
            mainAacItem("coffee", labelEn = "COFFEE", speechTextEn = "I want to drink coffee", isRootItem = false, visibleUnderIds = listOf("drink", "thirsty")),
            mainAacItem("cold_water", labelEn = "COLD", speechTextEn = "I want cold water", isRootItem = false, visibleUnderIds = listOf("water_detail")),
            mainAacItem("warm_water", labelEn = "WARM", speechTextEn = "I want warm water", isRootItem = false, visibleUnderIds = listOf("water_detail")),
            mainAacItem("non_sparkling_water", labelEn = "STILL", speechTextEn = "I want still water", isRootItem = false, visibleUnderIds = listOf("water_detail")),
            mainAacItem("sparkling_water", labelEn = "SPARKLING", speechTextEn = "I want sparkling water", isRootItem = false, visibleUnderIds = listOf("water_detail")),
            mainAacItem("soup", labelEn = "SOUP", speechTextEn = "I want to eat soup", isRootItem = false, visibleUnderIds = listOf("food", "hungry")),
            mainAacItem("bread", labelEn = "BREAD", speechTextEn = "I want to eat bread", isRootItem = false, visibleUnderIds = listOf("food", "hungry")),
            mainAacItem("fruit", labelEn = "FRUIT", speechTextEn = "I want to eat fruit", isRootItem = false, visibleUnderIds = listOf("food", "hungry")),
            mainAacItem("head", labelEn = "HEAD", speechTextEn = "My head hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("arm", labelEn = "ARM", speechTextEn = "My arm hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("leg", labelEn = "LEG", speechTextEn = "My leg hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("belly", labelEn = "BELLY", speechTextEn = "My stomach hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("back", labelEn = "BACK", speechTextEn = "My back hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("chest", labelEn = "CHEST", speechTextEn = "My chest hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area")),
            mainAacItem("throat", labelEn = "THROAT", speechTextEn = "My throat hurts", isRootItem = false, visibleUnderIds = listOf("pain", "pain_area"))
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
        opensSubicons: Boolean = false,
        children: List<String> = emptyList(),
        isRootItem: Boolean = true,
        visibleUnderIds: List<String> = emptyList(),
        fixedTopRowPosition: Int? = null,
        labelEn: String? = null,
        speechTextEn: String? = null,
        hasQuestion: Boolean = false,
        questionByLanguage: Map<String, String> = emptyMap(),
        placements: List<AacPlacement> = emptyList()
    ): AacItem {
        fun texts(field: String) = com.rehab2.settings.L10n.supported().associateWith {
            com.rehab2.settings.L10n.text("content.fallback.$id.$field", it)
        }
        val labels = texts("label"); val speech = texts("speech")
        val questions = questionByLanguage + if (hasQuestion) texts("question") else emptyMap()
        return AacItem(
            id = id,
            labelSl = labels.getValue("sl"),
            labelUk = labels["uk"],
            labelEn = labelEn,
            imagePath = "",
            actionType = if (opensSubicons) "open_subicons" else "speak",
            targetPageId = "",
            speakTextSl = speech.getValue("sl"),
            speakTextUk = speech["uk"],
            speechText = speech.getValue("sl"),
            labelByLanguage = labels, speechTextByLanguage = speech,
            speechTextEn = speechTextEn,
            iconSource = IconSource.SYSTEM,
            visibleUnderIds = visibleUnderIds,
            children = children,
            questionByLanguage = questions,
            placements = placements,
            isRootItem = isRootItem,
            fixedTopRowPosition = fixedTopRowPosition,
            addsToSentence = !opensSubicons,
            speaksImmediately = !opensSubicons,
            opensSubicons = opensSubicons
        )
    }

}
