package com.rehab2.aac

object AacStarterContentV1 {
    internal val toaletaChildren = listOf(
        "wc_pee", "nurse_help", "wc_poop", "wc_diaper_change", "wc_wet", "wc_wet_and_dirty", "wc_dirty"
    )

    fun items(): List<AacItem> = listOf(
        starter("vest", "care.vest", "NEED", "care", listOf("body:upper", "sleeves:none"), visibleUnderIds = listOf("clothing")),
        starter("choose_myself", "conversation.choose_myself", "CORE_ACTION", "conversation", listOf("choice", "shopping"), visibleUnderIds = listOf("i_want", "need")),
        starter("show_you", "conversation.show_you", "CORE_ACTION", "conversation", listOf("show_you"), visibleUnderIds = listOf("pogovor")),
        starter("not_here", "conversation.not_here", "CORE_ACTION", "conversation", listOf("not_here"), visibleUnderIds = listOf("pogovor")),
        starter("not_this", "conversation.not_this", "CORE_ACTION", "conversation", listOf("not_this"), visibleUnderIds = listOf("pogovor")),
        starter("no", "core.no", "CONFIRMATION", "core", listOf("ne", "zavrnitev"), fixedTopRowPosition = AacFixedTopRow.positions["no"], imagePath = "system/no.png", iconSource = IconSource.SYSTEM),
        starter("yes", "core.yes", "CONFIRMATION", "core", listOf("da", "potrditev"), fixedTopRowPosition = AacFixedTopRow.positions["yes"], imagePath = "system/yes.png", iconSource = IconSource.SYSTEM),
        starter("dont_understand", "core.dont_understand", "CONFIRMATION", "core", listOf("razumevanje", "ne_razumem"), fixedTopRowPosition = AacFixedTopRow.positions["dont_understand"], imagePath = "system/daily_dont_understand_798.png", iconSource = IconSource.SYSTEM),
        starter("thank_you", "core.thank_you", "CONFIRMATION", "core", listOf("hvala", "zahvala"), fixedTopRowPosition = AacFixedTopRow.positions["thank_you"], imagePath = "system/thank_you.png", iconSource = IconSource.SYSTEM),
        starter("help", "core.help", "NEED", "core", listOf("pomoč", "nujno"), visibleUnderIds = listOf("need", "please", "care"), fixedTopRowPosition = AacFixedTopRow.positions["help"], opensSubicons = true, children = listOf("help_drinking", "help_feeding", "wc", "dressing", "washing_help", "position"), hasQuestion = true, imagePath = "system/help.png", iconSource = IconSource.SYSTEM),
        starter("wait", "core.wait", "CORE_ACTION", "core", listOf("počakaj", "čas"), placements = pageOne(16), imagePath = "system/wait.png", iconSource = IconSource.SYSTEM),
        starter("repeat", "core.repeat", "CORE_ACTION", "core", listOf("ponovi", "razumevanje"), placements = pageOne(17), opensSubicons = true, children = listOf("pogovor", "repeat_question", "repeat_last_sentence", "repeat_slower"), hasQuestion = true, imagePath = "system/repeat.png", iconSource = IconSource.SYSTEM),
        starter("slower", "core.slower", "CORE_ACTION", "core", listOf("počasneje", "razumevanje"), placements = pageOne(18), visibleUnderIds = listOf("please"), opensSubicons = true, children = listOf("slower_little", "slower_much"), hasQuestion = true, imagePath = "system/slower.png", iconSource = IconSource.SYSTEM),
        starter("understand", "core.understand", "CONFIRMATION", "core", listOf("razumem", "potrditev"), placements = pageOne(19), imagePath = "system/yes.png", iconSource = IconSource.SYSTEM),
        starter("people", "people.root", "PEOPLE", "people", listOf("ljudje", "osebe"), opensSubicons = true, children = listOf("family_group", "friends_group", "acquaintances_group", "about_me", "socialno", "miss_someone"), hasQuestion = true, imagePath = "system/people.png", iconSource = IconSource.SYSTEM),
        starter("need", "need.root", "NEED", "need", listOf("potrebujem", "pomoč"), opensSubicons = true, children = listOf("choose_myself", "help", "water", "food", "wc", "blanket", "wheelchair", "crutch", "doctor", "nurse", "therapy"), hasQuestion = true, imagePath = "system/need.png", iconSource = IconSource.SYSTEM),
        starter("problem", "problem.root", "NEED", "problem", listOf("težava", "problem"), opensSubicons = true, children = listOf("pain", "cannot", "cold", "hot", "afraid", "bad", "uncomfortable", "dont_know_problem"), hasQuestion = true, imagePath = "system/problem.png", iconSource = IconSource.SYSTEM),
        starter("family_group", "people.family_group", "PEOPLE", "people", listOf("družina", "ljudje"), visibleUnderIds = listOf("people", "call"), placements = pageOne(21), opensSubicons = true, children = listOf("person_zana", "person_sergej"), questionByLanguage = mapOf("en" to "Which family member?"), hasQuestion = true),
        starter("friends_group", "people.friends_group", "PEOPLE", "people", listOf("prijatelji", "ljudje"), visibleUnderIds = listOf("people", "call"), placements = pageOne(22), opensSubicons = true, children = listOf("person_dusan", "person_franc", "person_inna", "person_julija", "person_oksana"), questionByLanguage = mapOf("en" to "Which friend?"), hasQuestion = true),
        starter("call", "people.call", "CORE_ACTION", "people", listOf("pokliči", "telefon"), placements = pageOne(24), opensSubicons = true, children = listOf("family_group", "friends_group", "acquaintances_group"), questionByLanguage = mapOf("en" to "Who should I call?"), hasQuestion = true, imagePath = "system/daily_call_798.png", iconSource = IconSource.SYSTEM),
        starter("acquaintances_group", "people.acquaintances_group", "PEOPLE", "people", listOf("znanci", "ljudje"), visibleUnderIds = listOf("people", "call"), placements = pageOne(23), opensSubicons = true, children = listOf("doctor", "nurse", "therapist", "person_other"), hasQuestion = true),
        starter("message", "people.message", "CORE_ACTION", "people", listOf("sporočilo"), visibleUnderIds = listOf("legacy_people")),
        starter("miss_someone", "people.miss_someone", "PEOPLE", "people", listOf("pogrešam", "ljudje"), visibleUnderIds = listOf("people", "person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other"), opensSubicons = true, children = listOf("miss_little", "miss_very"), hasQuestion = true, imagePath = "system/miss_someone.png", iconSource = IconSource.SYSTEM),
        starter("about_me", "patient.about_me", "PEOPLE", "patient_profile", listOf("o_meni", "pacient", "podatki"), placements = pageOne(20), visibleUnderIds = listOf("people", "socialno", "pogovor"), opensSubicons = true, children = listOf("stroke_info", "speech_difficulty", "i_understand", "speak_slowly", "give_me_time", "be_patient", "my_name", "my_age", "my_birth_date", "my_home", "my_country", "my_language", "my_caregiver", "my_therapist", "call_my_caregiver", "call_my_therapist"), hasQuestion = true, imagePath = "system/review_profile_card_bef437f2.png", iconSource = IconSource.SYSTEM),
        starter("stroke_info", "patient.stroke_info", "PEOPLE", "patient_profile", listOf("možganska_kap", "o_meni"), visibleUnderIds = listOf("about_me"), labelByLanguage = mapOf("en" to "AFTER A STROKE"), speechTextByLanguage = mapOf("en" to "I have had a stroke.")),
        starter("speech_difficulty", "patient.speech_difficulty", "PEOPLE", "patient_profile", listOf("težko_govorim", "afazija"), visibleUnderIds = listOf("about_me")),
        starter("i_understand", "patient.i_understand", "PEOPLE", "patient_profile", listOf("razumem", "afazija"), visibleUnderIds = listOf("about_me")),
        starter("speak_slowly", "patient.speak_slowly", "CORE_ACTION", "patient_profile", listOf("počasneje", "afazija"), visibleUnderIds = listOf("about_me")),
        starter("give_me_time", "patient.give_me_time", "CORE_ACTION", "patient_profile", listOf("čas", "afazija"), visibleUnderIds = listOf("about_me"), imagePath = "system/wait.png", iconSource = IconSource.SYSTEM),
        starter("be_patient", "patient.be_patient", "CORE_ACTION", "patient_profile", listOf("potrpite", "afazija"), visibleUnderIds = listOf("about_me")),
        starter("my_name", "patient.my_name", "PEOPLE", "patient_profile", listOf("ime", "pacient"), visibleUnderIds = listOf("about_me")),
        starter("my_age", "patient.my_age", "PEOPLE", "patient_profile", listOf("starost", "pacient"), visibleUnderIds = listOf("about_me")),
        starter("my_birth_date", "patient.my_birth_date", "PEOPLE", "patient_profile", listOf("rojstvo", "datum"), visibleUnderIds = listOf("about_me")),
        starter("my_home", "patient.my_home", "PEOPLE", "patient_profile", listOf("dom", "kraj"), visibleUnderIds = listOf("about_me")),
        starter("my_country", "patient.my_country", "PEOPLE", "patient_profile", listOf("država", "pacient"), visibleUnderIds = listOf("about_me")),
        starter("my_language", "patient.my_language", "PEOPLE", "patient_profile", listOf("jezik", "govor"), visibleUnderIds = listOf("about_me")),
        starter("my_caregiver", "patient.my_caregiver", "PEOPLE", "patient_profile", listOf("skrbnik", "kontakt"), visibleUnderIds = listOf("about_me")),
        starter("my_therapist", "patient.my_therapist", "PEOPLE", "patient_profile", listOf("terapevt", "kontakt"), visibleUnderIds = listOf("about_me")),
        starter("call_my_caregiver", "patient.call_my_caregiver", "PEOPLE", "patient_profile", listOf("pokliči", "skrbnik"), visibleUnderIds = listOf("about_me")),
        starter("call_my_therapist", "patient.call_my_therapist", "PEOPLE", "patient_profile", listOf("pokliči", "terapevt"), visibleUnderIds = listOf("about_me")),
        starter("thirsty", "drink.thirsty", "DRINK", "drink", listOf("pijača", "piti"), placements = pageOne(8), opensSubicons = true, children = drinkRootChildren(), questionByLanguage = mapOf("en" to "What do you want to drink?"), hasQuestion = true, imagePath = "system/review_drink_category_7141f96c.png", iconSource = IconSource.SYSTEM),
        starter("hungry", "food.hungry", "FOOD", "food", listOf("hrana", "jesti"), placements = pageOne(9), opensSubicons = true, children = hungryRootChildren(), questionByLanguage = mapOf("en" to "What do you want to eat?"), hasQuestion = true, imagePath = "system/hungry.png", iconSource = IconSource.SYSTEM),
        starter("wc", "care.wc", "NEED", "care", listOf("wc", "stranišče", "toaleta"), placements = pageOne(6), opensSubicons = true, children = toaletaChildren, hasQuestion = true, imagePath = "system/wc.png", iconSource = IconSource.SYSTEM),
        starter("tired", "feeling.tired", "FEELING", "feeling", listOf("utrujena", "počutje"), placements = pageOne(10), visibleUnderIds = listOf("feeling"), imagePath = "system/tired.png", iconSource = IconSource.SYSTEM),

        starter("what_root", "question.what", "QUESTION", "question", listOf("kaj", "vprašanje"), opensSubicons = true, children = listOf("activity_group", "what_do", "what_is_this", "what_is_happening", "what_next", "what_did_i_say"), hasQuestion = true, imagePath = "system/what.png", iconSource = IconSource.SYSTEM),
        starter("where_root", "question.where", "QUESTION", "question", listOf("kje", "vprašanje"), opensSubicons = true, children = listOf("place_group", "where_zana", "where_dusan", "where_are_we", "where_phone", "where_wheelchair"), hasQuestion = true, imagePath = "system/where.png", iconSource = IconSource.SYSTEM),
        starter("when_root", "question.when", "QUESTION", "question", listOf("kdaj", "vprašanje"), opensSubicons = true, children = listOf("time_group", "when_come", "when_go", "when_therapy", "when_home", "when_eat"), hasQuestion = true, imagePath = "system/when.png", iconSource = IconSource.SYSTEM),
        starter("home", "place.home", "PLACE", "place", listOf("domov", "dom"), imagePath = "system/home.png", iconSource = IconSource.SYSTEM),
        starter("other", "core.other", "CORE_ACTION", "core", listOf("drugo"), imagePath = "system/review_other_18728943.png", iconSource = IconSource.SYSTEM),
        starter("real_world", "scenario.real_world", "SCENARIO", "scenario", listOf("real_world", "scenarij"), opensSubicons = true, children = listOf("vending_drinks", "vending_coffee_tea", "shop", "restaurant", "transport"), hasQuestion = true, imagePath = "system/real_world.png", iconSource = IconSource.SYSTEM),
        starter("what_do", "activity.what_do", "QUESTION", "activity", listOf("kaj", "delali"), visibleUnderIds = listOf("what_root"), imagePath = "system/review_activity_group_789fd08c.png", iconSource = IconSource.CUSTOM),
        starter("what_is_this", "question.what_is_this", "QUESTION", "question", listOf("kaj", "to"), visibleUnderIds = listOf("what_root"), imagePath = "custom/question/what_is_this.jpg", iconSource = IconSource.CUSTOM),
        starter("what_is_happening", "question.what_is_happening", "QUESTION", "question", listOf("kaj", "dogaja"), visibleUnderIds = listOf("what_root"), imagePath = "custom/question/what_is_happening.jpg", iconSource = IconSource.CUSTOM),
        starter("what_next", "question.what_next", "QUESTION", "question", listOf("kaj", "potem"), visibleUnderIds = listOf("what_root"), imagePath = "custom/question/what_next.jpg", iconSource = IconSource.CUSTOM),
        starter("what_did_i_say", "question.what_did_i_say", "QUESTION", "question", listOf("kaj", "rekla"), visibleUnderIds = listOf("what_root"), imagePath = "system/review_pogovor_6b62dd63.png", iconSource = IconSource.CUSTOM),
        starter("activity_group", "activity.root", "ACTIVITY", "activity", listOf("dejavnost", "delala"), visibleUnderIds = listOf("what_root"), opensSubicons = true, children = listOf("rest", "music", "tv", "environment_group", "walk", "visit", "animals", "therapy"), hasQuestion = true),
        starter("music", "activity.music", "ACTIVITY", "activity", listOf("glasba", "dejavnost"), visibleUnderIds = listOf("activity_group")),
        starter("tv", "activity.tv", "ACTIVITY", "activity", listOf("televizija", "dejavnost"), visibleUnderIds = listOf("activity_group")),
        starter("environment_group", "environment.root", "ENVIRONMENT", "environment", listOf("okolje", "prostor", "soba"), visibleUnderIds = listOf("activity_group"), opensSubicons = true, children = listOf("turn_on_tv", "turn_off_tv", "turn_on_light", "turn_off_light", "open_window", "close_window"), hasQuestion = true),
        starter("turn_on_tv", "environment.turn_on_tv", "ENVIRONMENT", "environment", listOf("tv", "prižgi", "televizija"), visibleUnderIds = listOf("environment_group")),
        starter("turn_off_tv", "environment.turn_off_tv", "ENVIRONMENT", "environment", listOf("tv", "ugasni", "televizija"), visibleUnderIds = listOf("environment_group")),
        starter("turn_on_light", "environment.turn_on_light", "ENVIRONMENT", "environment", listOf("luč", "prižgi", "svetloba"), visibleUnderIds = listOf("environment_group")),
        starter("turn_off_light", "environment.turn_off_light", "ENVIRONMENT", "environment", listOf("luč", "ugasni", "svetloba"), visibleUnderIds = listOf("environment_group")),
        starter("open_window", "environment.open_window", "ENVIRONMENT", "environment", listOf("okno", "odpri", "zrak"), visibleUnderIds = listOf("environment_group")),
        starter("close_window", "environment.close_window", "ENVIRONMENT", "environment", listOf("okno", "zapri", "zrak"), visibleUnderIds = listOf("environment_group")),
        starter("walk", "activity.walk", "ACTIVITY", "activity", listOf("sprehod", "spremstvo", "dejavnost"), visibleUnderIds = listOf("activity_group")),
        starter("visit", "activity.visit", "ACTIVITY", "activity", listOf("obisk", "dejavnost"), visibleUnderIds = listOf("activity_group")),
        starter("animals", "activity.animals", "ACTIVITY", "activity", listOf("živali", "žival", "dejavnost"), visibleUnderIds = listOf("activity_group"), opensSubicons = true, children = listOf("dog", "cat", "bird", "fish", "horse", "rabbit"), hasQuestion = true),
        starter("dog", "activity.animals.dog", "ACTIVITY", "activity", listOf("pes", "živali"), visibleUnderIds = listOf("animals")),
        starter("cat", "activity.animals.cat", "ACTIVITY", "activity", listOf("mačka", "živali"), visibleUnderIds = listOf("animals")),
        starter("bird", "activity.animals.bird", "ACTIVITY", "activity", listOf("ptič", "živali"), visibleUnderIds = listOf("animals")),
        starter("fish", "activity.animals.fish", "ACTIVITY", "activity", listOf("riba", "živali"), visibleUnderIds = listOf("animals")),
        starter("horse", "activity.animals.horse", "ACTIVITY", "activity", listOf("konj", "živali"), visibleUnderIds = listOf("animals")),
        starter("rabbit", "activity.animals.rabbit", "ACTIVITY", "activity", listOf("zajec", "živali"), visibleUnderIds = listOf("animals")),
        starter("where_go", "place.where_go", "QUESTION", "place", listOf("kam", "gremo"), visibleUnderIds = listOf("where_root")),
        starter("where_zana", "question.where_zana", "QUESTION", "question", listOf("kje", "žana"), visibleUnderIds = listOf("where_root"), imagePath = "custom/where/where_zana.jpg", iconSource = IconSource.CUSTOM),
        starter("where_dusan", "question.where_dusan", "QUESTION", "question", listOf("kje", "dušan"), visibleUnderIds = listOf("where_root"), imagePath = "custom/where/where_dusan.jpg", iconSource = IconSource.CUSTOM),
        starter("where_are_we", "question.where_are_we", "QUESTION", "question", listOf("kje", "smo"), visibleUnderIds = listOf("where_root"), imagePath = "system/review_reuse_daily_place_group_798_12986d00.png", iconSource = IconSource.CUSTOM),
        starter("where_phone", "question.where_phone", "QUESTION", "question", listOf("kje", "telefon"), visibleUnderIds = listOf("where_root"), imagePath = "system/review_reuse_daily_call_798_85433d19.png", iconSource = IconSource.CUSTOM),
        starter("where_wheelchair", "question.where_wheelchair", "QUESTION", "question", listOf("kje", "voziček"), visibleUnderIds = listOf("where_root"), imagePath = "system/review_wheelchair_46e4c622.png", iconSource = IconSource.CUSTOM),
        starter("place_group", "place.root", "PLACE", "place", listOf("kam", "želim", "kraj", "kje"), visibleUnderIds = listOf("where_root"), placements = pageOne(25), opensSubicons = true, children = listOf("shop", "room", "terrace", "balcony", "courtyard", "go_outside_with_wheelchair", "go_inside", "bathroom", "dining_room", "home", "outside", "inside", "therapy"), hasQuestion = true),
        starter("room", "place.room", "PLACE", "place", listOf("soba", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("terrace", "place.terrace", "PLACE", "place", listOf("terasa", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("balcony", "place.balcony", "PLACE", "place", listOf("balkon", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("courtyard", "place.courtyard", "PLACE", "place", listOf("dvorišče", "zunaj", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("go_outside_with_wheelchair", "mobility.outside_wheelchair", "NEED", "mobility", listOf("ven", "voziček", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("go_inside", "place.go_inside", "PLACE", "place", listOf("notri", "nazaj", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("bathroom", "place.bathroom", "PLACE", "place", listOf("kopalnica", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("dining_room", "place.dining_room", "PLACE", "place", listOf("jedilnica", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("outside", "place.outside", "PLACE", "place", listOf("zunaj", "ven", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("inside", "place.inside", "PLACE", "place", listOf("notri", "kraj"), visibleUnderIds = listOf("place_group")),
        starter("miss_little", "people.miss_little", "PEOPLE", "people", listOf("malo", "pogrešam"), visibleUnderIds = listOf("miss_someone")),
        starter("miss_very", "people.miss_very", "PEOPLE", "people", listOf("zelo", "pogrešam"), visibleUnderIds = listOf("miss_someone")),
        starter("repeat_question", "core.repeat_question", "CORE_ACTION", "core", listOf("ponovi", "vprašanje"), visibleUnderIds = listOf("repeat")),
        starter("repeat_last_sentence", "core.repeat_last_sentence", "CORE_ACTION", "core", listOf("ponovi", "zadnji", "stavek"), visibleUnderIds = listOf("repeat")),
        starter("repeat_slower", "core.repeat_slower", "CORE_ACTION", "core", listOf("ponovi", "počasneje"), visibleUnderIds = listOf("repeat")),
        starter("slower_little", "core.slower_little", "CORE_ACTION", "core", listOf("malo", "počasneje"), visibleUnderIds = listOf("slower")),
        starter("slower_much", "core.slower_much", "CORE_ACTION", "core", listOf("zelo", "počasneje"), visibleUnderIds = listOf("slower")),
        starter("help_drinking", "care.help_drinking", "NEED", "care", listOf("pitje", "pomoč"), visibleUnderIds = listOf("help"), imagePath = "system/review_help_drinking_cba9d2fd.png", iconSource = IconSource.CUSTOM),
        starter("help_feeding", "care.help_feeding", "NEED", "care", listOf("hranjenje", "pomoč"), visibleUnderIds = listOf("help"), imagePath = "system/review_help_feeding_3591d4bb.png", iconSource = IconSource.CUSTOM),
        starter("dressing", "care.dressing.topic", "NEED", "care", listOf("oblačenje", "pomoč"), visibleUnderIds = listOf("help"), imagePath = "system/review_reuse_toilet_dress_97089135.png", iconSource = IconSource.CUSTOM),
        starter("position", "care.position.topic", "NEED", "care", listOf("položaj", "pomoč"), visibleUnderIds = listOf("help", "uncomfortable"), imagePath = "system/review_reuse_care_turn_bed_3c7caecd.png", iconSource = IconSource.CUSTOM),
        starter("i_want", "core.i_want", "CORE_ACTION", "core", listOf("rada_bi", "želim"), visibleUnderIds = listOf("need"), opensSubicons = true, children = listOf("thirsty", "hungry", "rest", "walk", "shop", "choose_myself", "smoking", "cigarette", "lighter", "ashtray"), hasQuestion = true, imagePath = "system/daily_i_want_798.png", iconSource = IconSource.SYSTEM),
        starter("cigarette", "daily.cigarette", "CORE_ACTION", "daily_life", listOf("cigareta", "rada_bi"), visibleUnderIds = listOf("i_want", "please_cigarettes"), labelByLanguage = mapOf("en" to "A CIGARETTE, PLEASE"), speechTextByLanguage = mapOf("en" to "Could you give me one cigarette, please?")),
        starter("smoking", "daily.smoking", "CORE_ACTION", "daily_life", listOf("kaditi", "cigareta"), visibleUnderIds = listOf("i_want")),
        starter("lighter", "daily.lighter", "CORE_ACTION", "daily_life", listOf("vžigalnik", "cigareta"), visibleUnderIds = listOf("i_want")),
        starter("ashtray", "daily.ashtray", "CORE_ACTION", "daily_life", listOf("pepelnik", "cigareta"), visibleUnderIds = listOf("i_want")),
        starter("dont_want", "core.dont_want", "CORE_ACTION", "core", listOf("ne_želim", "nočem", "zavrnitev"), visibleUnderIds = listOf("problem", "other"), imagePath = "system/no.png", iconSource = IconSource.SYSTEM),
        starter("rest", "care.rest", "NEED", "care", listOf("počitek", "utrujena"), imagePath = "system/rest.png", iconSource = IconSource.SYSTEM),
        starter("drink", "drink.root", "DRINK", "drink", listOf("pijača", "piti"), visibleUnderIds = listOf("legacy_drink"), opensSubicons = true, children = drinkRootChildren(), questionByLanguage = mapOf("en" to "What do you want to drink?"), hasQuestion = true),
        starter("food", "food.root", "FOOD", "food", listOf("hrana", "jesti"), visibleUnderIds = listOf("need", "legacy_food"), opensSubicons = true, children = listOf("soup", "bread", "fruit", "ice_cream", "potato", "rice", "food_yogurt", "food_banana", "food_apple", "food_lunch", "food_dinner", "sweet"), questionByLanguage = mapOf("en" to "What do you want to eat?"), hasQuestion = true),
        starter("feeling", "feeling.root", "FEELING", "feeling", listOf("počutje"), placements = pageOne(14), opensSubicons = true, children = listOf("good", "bad", "sad", "happy", "afraid", "tired", "cold_feeling", "hot_feeling", "sleepy", "need_rest", "cold", "hot", "peace", "rest"), questionByLanguage = mapOf("en" to "How do you feel?"), hasQuestion = true),
        starter("care", "care.root", "NEED", "care", listOf("nega", "pomoč"), opensSubicons = true, children = listOf("washing_help", "dressing_help", "clothing", "bed", "wheelchair", "blanket", "pillow", "change_position", "crutch", "body_position", "movement_pain", "wait", "help"), questionByLanguage = mapOf("en" to "What do you need?"), hasQuestion = true),
        starter("health", "health.root", "NEED", "health", listOf("zdravje"), opensSubicons = true, children = listOf("emergency", "pain", "head", "arm", "leg", "belly", "back", "throat", "medicine", "therapy", "doctor"), questionByLanguage = mapOf("en" to "What is wrong with health?"), hasQuestion = true),
        starter("emergency", "emergency.root", "NEED", "emergency", listOf("nujno", "pomoč"), visibleUnderIds = listOf("health"), opensSubicons = true, children = listOf("urgent_help", "feel_bad", "cannot_breathe", "chest_pain", "call_doctor", "call_nurse"), hasQuestion = true),
        starter("urgent_help", "emergency.urgent_help", "NEED", "emergency", listOf("nujno", "pomoč"), visibleUnderIds = listOf("emergency")),
        starter("feel_bad", "emergency.feel_bad", "NEED", "emergency", listOf("slabo", "nujno"), visibleUnderIds = listOf("emergency")),
        starter("cannot_breathe", "emergency.cannot_breathe", "NEED", "emergency", listOf("dihati", "nujno"), visibleUnderIds = listOf("emergency")),
        starter("chest_pain", "emergency.chest_pain", "PAIN", "emergency", listOf("prsi", "bolečina", "nujno"), visibleUnderIds = listOf("emergency")),
        starter("call_doctor", "emergency.call_doctor", "NEED", "emergency", listOf("zdravnik", "pokliči", "nujno"), visibleUnderIds = listOf("emergency")),
        starter("call_nurse", "emergency.call_nurse", "NEED", "emergency", listOf("sestra", "pokliči", "nujno"), visibleUnderIds = listOf("emergency")),
        starter("more", "core.more", "CORE_ACTION", "core", listOf("več"), visibleUnderIds = listOf("legacy_more"), opensSubicons = true, children = listOf("pogovor", "socialno", "repeat", "slower", "understand", "wheelchair", "not_safe", "stop_movement", "need_rest", "fear_falling", "move_me"), questionByLanguage = mapOf("en" to "What else do you need?"), hasQuestion = true),
        starter("pain_area", "pain.area", "PAIN", "pain", listOf("bolečina", "kje"), opensSubicons = true, children = listOf("head", "arm", "leg", "belly", "back", "chest", "throat"), questionByLanguage = mapOf("en" to "Where does it hurt?"), hasQuestion = true),

        starter("sister_zana", "people.sister_zana", "PEOPLE", "people", listOf("žana", "sestra"), placements = pageTwo(6)),
        starter("grandfather_sergej", "people.grandfather_sergej", "PEOPLE", "people", listOf("sergej", "dedek"), placements = pageTwo(7)),
        starter("julija", "people.julija", "PEOPLE", "people", listOf("julija", "prijatelji"), placements = pageTwo(8)),
        starter("oksana", "people.oksana", "PEOPLE", "people", listOf("oksana", "prijatelji"), placements = pageTwo(9)),
        starter("inna", "people.inna", "PEOPLE", "people", listOf("inna", "prijatelji"), placements = pageTwo(10)),
        starter("franc", "people.franc", "PEOPLE", "people", listOf("franc", "prijatelji"), placements = pageTwo(12)),
        starter("miss_you", "people.miss_you", "PEOPLE", "people", listOf("pogrešam", "ljubezen"), placements = pageTwo(13)),
        starter("love_you", "people.love_you", "PEOPLE", "people", listOf("rada_te_imam", "ljubezen"), placements = pageTwo(14), imagePath = "system/review_reuse_miss_someone_3c864c60.png", iconSource = IconSource.CUSTOM),
        starter("sorry", "core.sorry", "FEELING", "core", listOf("oprosti"), placements = pageTwo(15), imagePath = "system/sorry.png", iconSource = IconSource.SYSTEM),
        starter("please", "core.please", "CORE_ACTION", "core", listOf("prosim"), placements = pageTwo(16), opensSubicons = true, children = listOf("wc_diaper_change", "please_more", "pogovor", "socialno", "help", "wait", "repeat", "slower", "come_to_me", "look_at_me", "turn_me", "fix_me"), hasQuestion = true, imagePath = "system/please.png", iconSource = IconSource.SYSTEM),
        starter("please_more", "core.please.more", "CORE_ACTION", "core", listOf("prosim", "več"), visibleUnderIds = listOf("please"), opensSubicons = true, children = listOf("please_cigarettes", "please_blanket"), imagePath = "system/aac_please_more.png", labelByLanguage = mapOf("en" to "MORE REQUESTS")),
        starter("please_cigarettes", "daily.cigarette.requests", "CORE_ACTION", "daily_life", listOf("cigarete"), visibleUnderIds = listOf("please_more"), opensSubicons = true, children = listOf("cigarette", "please_buy_cigarettes"), imagePath = "system/aac_please_cigarettes.png", labelByLanguage = mapOf("en" to "CIGARETTES")),
        starter("please_buy_cigarettes", "daily.cigarette.buy", "CORE_ACTION", "daily_life", listOf("cigarete", "nakup"), visibleUnderIds = listOf("please_cigarettes"), imagePath = "system/aac_please_buy_cigarettes.png", labelByLanguage = mapOf("en" to "BUY ME CIGARETTES"), speechTextByLanguage = mapOf("en" to "Could you buy me cigarettes, please?")),
        starter("please_blanket", "care.blanket.requests", "CORE_ACTION", "care", listOf("odeja"), visibleUnderIds = listOf("please_more"), opensSubicons = true, children = listOf("please_blanket_laundry", "please_blanket_bed"), imagePath = "system/aac_please_blanket.png", labelByLanguage = mapOf("en" to "BLANKET")),
        starter("please_blanket_laundry", "care.blanket.laundry", "CORE_ACTION", "care", listOf("odeja", "pranje"), visibleUnderIds = listOf("please_blanket"), imagePath = "system/aac_please_blanket_laundry.png", labelByLanguage = mapOf("en" to "FOR LAUNDRY"), speechTextByLanguage = mapOf("en" to "Please give this blanket to the staff to wash.")),
        starter("please_blanket_bed", "care.blanket.clean_on_bed", "CORE_ACTION", "care", listOf("odeja", "postelja"), visibleUnderIds = listOf("please_blanket"), imagePath = "system/aac_please_blanket_bed.png", labelByLanguage = mapOf("en" to "CLEAN BLANKET ON BED"), speechTextByLanguage = mapOf("en" to "Please take a clean blanket from the wardrobe and put it on the bed.")),
        starter("socialno", "social.root", "CORE_ACTION", "social", listOf("socialno", "pogovor"), visibleUnderIds = listOf("people", "please", "more"), opensSubicons = true, children = listOf("about_me", "dober_dan", "dobro_jutro", "dober_vecer", "lahko_noc", "prosim", "oprosti_social", "v_redu_je", "rada_te_imam", "pogresam_te"), hasQuestion = true),
        starter("pogovor", "conversation.root", "CORE_ACTION", "conversation", listOf("pogovor", "razumevanje"), visibleUnderIds = listOf("please", "repeat", "more"), opensSubicons = true, children = listOf("show_you", "not_here", "not_this", "about_me", "govori_pocasneje", "ponovi", "pocakaj", "nisem_koncala", "dajte_mi_cas", "napisi_mi", "pokazi_mi"), hasQuestion = true),
        starter("dober_dan", "social.good_day", "CORE_ACTION", "social", listOf("dober_dan", "pozdrav"), visibleUnderIds = listOf("socialno")),
        starter("dobro_jutro", "social.good_morning", "CORE_ACTION", "social", listOf("dobro_jutro", "pozdrav"), visibleUnderIds = listOf("socialno")),
        starter("dober_vecer", "social.good_evening", "CORE_ACTION", "social", listOf("dober_večer", "pozdrav"), visibleUnderIds = listOf("socialno")),
        starter("lahko_noc", "social.good_night", "CORE_ACTION", "social", listOf("lahko_noč", "pozdrav"), visibleUnderIds = listOf("socialno")),
        starter("prosim", "social.please", "CORE_ACTION", "social", listOf("prosim"), visibleUnderIds = listOf("socialno")),
        starter("oprosti_social", "social.sorry", "CORE_ACTION", "social", listOf("oprosti"), visibleUnderIds = listOf("socialno")),
        starter("v_redu_je", "social.ok", "CORE_ACTION", "social", listOf("v_redu", "pomiritev"), visibleUnderIds = listOf("socialno")),
        starter("rada_te_imam", "social.love_you", "PEOPLE", "social", listOf("rada_te_imam", "ljubezen"), visibleUnderIds = listOf("socialno")),
        starter("pogresam_te", "social.miss_you", "PEOPLE", "social", listOf("pogrešam", "ljubezen"), visibleUnderIds = listOf("socialno")),
        starter("govori_pocasneje", "conversation.slower", "CORE_ACTION", "conversation", listOf("počasneje", "razumevanje"), visibleUnderIds = listOf("pogovor")),
        starter("ponovi", "conversation.repeat", "CORE_ACTION", "conversation", listOf("ponovi", "razumevanje"), visibleUnderIds = listOf("pogovor")),
        starter("pocakaj", "conversation.wait", "CORE_ACTION", "conversation", listOf("počakaj", "čas"), visibleUnderIds = listOf("pogovor")),
        starter("nisem_koncala", "conversation.not_finished", "CORE_ACTION", "conversation", listOf("nisem_končala", "čas"), visibleUnderIds = listOf("pogovor")),
        starter("dajte_mi_cas", "conversation.give_time", "CORE_ACTION", "conversation", listOf("čas", "počakaj"), visibleUnderIds = listOf("pogovor")),
        starter("napisi_mi", "conversation.write", "CORE_ACTION", "conversation", listOf("napiši", "razumevanje"), visibleUnderIds = listOf("pogovor")),
        starter("pokazi_mi", "conversation.show", "CORE_ACTION", "conversation", listOf("pokaži", "razumevanje"), visibleUnderIds = listOf("pogovor")),
        starter("call_me", "people.call_me", "CORE_ACTION", "people", listOf("pokliči_me"), placements = pageTwo(17)),
        starter("come_to_me", "people.come_to_me", "CORE_ACTION", "people", listOf("pridi", "k_meni"), placements = pageTwo(19), imagePath = "system/come_to_me.png", iconSource = IconSource.SYSTEM),
        starter("look_at_me", "core.look_at_me", "CORE_ACTION", "core", listOf("poglej", "pozornost"), visibleUnderIds = listOf("please")),
        starter("turn_me", "care.turn_me", "NEED", "care", listOf("obrni", "nega"), visibleUnderIds = listOf("please", "care"), opensSubicons = true, children = listOf("turn_left", "turn_right", "turn_back", "turn_side"), hasQuestion = true),
        starter("fix_me", "care.fix_me", "NEED", "care", listOf("popravi", "nega"), visibleUnderIds = listOf("please", "care"), imagePath = "system/review_reuse_care_turn_bed_3c7caecd.png", iconSource = IconSource.CUSTOM),
        starter("turn_left", "care.turn_left", "NEED", "care", listOf("obrni", "levo"), visibleUnderIds = listOf("turn_me", "change_position"), imagePath = "system/review_turn_left_4f39ba6d.png", iconSource = IconSource.CUSTOM),
        starter("turn_right", "care.turn_right", "NEED", "care", listOf("obrni", "desno"), visibleUnderIds = listOf("turn_me", "change_position"), imagePath = "system/review_turn_right_011ebb78.png", iconSource = IconSource.CUSTOM),
        starter("turn_back", "care.turn_back", "NEED", "care", listOf("obrni", "hrbet"), visibleUnderIds = listOf("turn_me"), imagePath = "system/review_turn_back_15c7f796.png", iconSource = IconSource.CUSTOM),
        starter("turn_side", "care.turn_side", "NEED", "care", listOf("obrni", "bok"), visibleUnderIds = listOf("turn_me"), imagePath = "system/review_turn_side_c5d4b3e7.png", iconSource = IconSource.CUSTOM),
        starter("cannot", "core.cannot", "CORE_ACTION", "core", listOf("ne_morem", "zmorem"), opensSubicons = true, children = listOf("cannot_speak", "cannot_stand", "cannot_drink", "cannot_eat", "cannot_move", "cannot_understand"), hasQuestion = true),
        starter("cannot_speak", "problem.cannot_speak", "CORE_ACTION", "problem", listOf("ne_morem", "govoriti"), visibleUnderIds = listOf("cannot"), imagePath = "system/review_cannot_speak_d2293812.png", iconSource = IconSource.CUSTOM),
        starter("cannot_stand", "problem.cannot_stand", "CORE_ACTION", "problem", listOf("ne_morem", "vstati"), visibleUnderIds = listOf("cannot"), imagePath = "system/review_cannot_stand_022017fc.png", iconSource = IconSource.CUSTOM),
        starter("cannot_drink", "problem.cannot_drink", "CORE_ACTION", "problem", listOf("ne_morem", "piti"), visibleUnderIds = listOf("cannot")),
        starter("cannot_eat", "problem.cannot_eat", "CORE_ACTION", "problem", listOf("ne_morem", "jesti"), visibleUnderIds = listOf("cannot")),
        starter("cannot_move", "problem.cannot_move", "CORE_ACTION", "problem", listOf("ne_morem", "premakniti"), visibleUnderIds = listOf("cannot"), imagePath = "system/review_cannot_move_08ec742e.png", iconSource = IconSource.CUSTOM),
        starter("cannot_understand", "problem.cannot_understand", "CORE_ACTION", "problem", listOf("ne_morem", "razumeti"), visibleUnderIds = listOf("cannot"), imagePath = "system/review_cannot_understand_a408604a.png", iconSource = IconSource.CUSTOM),
        starter("cold_hot", "feeling.temperature", "FEELING", "feeling", listOf("mraz", "vroče", "temperatura"), opensSubicons = true, children = listOf("cold", "hot"), hasQuestion = true),
        starter("contact_message", "people.contact_message", "CORE_ACTION", "people", listOf("sporočilo", "ljudje"), placements = pageTwo(22), visibleUnderIds = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other"), opensSubicons = true, children = listOf("later"), hasQuestion = true),
        starter("contact_call", "people.contact_call", "CORE_ACTION", "people", listOf("kliči", "pokliči", "ljudje"), visibleUnderIds = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other", "doctor", "nurse", "therapist"), imagePath = "system/review_reuse_daily_call_798_85433d19.png", iconSource = IconSource.CUSTOM),
        starter("cancel_call", "people.cancel_call", "CORE_ACTION", "people", listOf("prekliči", "klic"), visibleUnderIds = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other", "doctor", "nurse", "therapist"), imagePath = "system/no.png", iconSource = IconSource.SYSTEM),
        starter("contact_help", "people.contact_help", "NEED", "people", listOf("pomoč", "ljudje"), placements = pageTwo(24)),
        starter("back_to_main", "core.back", "CORE_ACTION", "core", listOf("nazaj"), placements = pageTwo(25) + pageFour(20), targetPageId = "page_1"),

        starter("person_dusan", "person.dusan", "PEOPLE", "people", listOf("dušan", "družina"), visibleUnderIds = listOf("friends_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true, imagePath = "person_dusan.jpg", iconSource = IconSource.PATIENT),
        starter("person_zana", "person.zana", "PEOPLE", "people", listOf("žana", "družina"), visibleUnderIds = listOf("family_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true, imagePath = "person_zana.jpg", iconSource = IconSource.PATIENT),
        starter("person_sergej", "person.sergej", "PEOPLE", "people", listOf("sergej", "družina"), visibleUnderIds = listOf("family_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true, imagePath = "person_sergej.jpg", iconSource = IconSource.PATIENT),
        starter("person_julija", "person.julija", "PEOPLE", "people", listOf("julija", "družina"), visibleUnderIds = listOf("friends_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true, imagePath = "person_julija.jpg", iconSource = IconSource.PATIENT),
        starter("person_oksana", "person.oksana", "PEOPLE", "people", listOf("oksana", "družina"), visibleUnderIds = listOf("friends_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true, imagePath = "person_oksana.jpg", iconSource = IconSource.PATIENT),
        starter("person_inna", "person.inna", "PEOPLE", "people", listOf("inna", "družina"), visibleUnderIds = listOf("friends_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true, imagePath = "person_inna.jpg", iconSource = IconSource.PATIENT),
        starter("person_franc", "person.franc", "PEOPLE", "people", listOf("franc", "družina"), visibleUnderIds = listOf("friends_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true, imagePath = "person_franc.jpg", iconSource = IconSource.PATIENT),
        starter("person_other", "person.other", "PEOPLE", "people", listOf("drugo", "oseba"), visibleUnderIds = listOf("people", "acquaintances_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true, imagePath = "custom/people/person_other.jpg", iconSource = IconSource.CUSTOM),
        starter("person_see", "people.person_see", "CORE_ACTION", "people", listOf("videla", "oseba"), visibleUnderIds = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other")),
        starter("person_come", "people.person_come", "CORE_ACTION", "people", listOf("pride", "oseba"), visibleUnderIds = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other")),
        starter("later", "core.later", "CORE_ACTION", "core", listOf("kasneje"), visibleUnderIds = listOf("contact_call", "contact_message", "time_group")),
        starter("person_where_is", "people.person_where_is", "QUESTION", "people", listOf("kje", "oseba"), visibleUnderIds = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other"), imagePath = "system/review_reuse_where_e6d70b54.png", iconSource = IconSource.CUSTOM),
        starter("person_tell", "people.person_tell", "CORE_ACTION", "people", listOf("povej", "oseba"), visibleUnderIds = listOf("person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna", "person_franc", "person_other"), imagePath = "system/review_pogovor_6b62dd63.png", iconSource = IconSource.CUSTOM),
        starter("friend_1", "person.friend_1", "PEOPLE", "people", listOf("prijatelj", "placeholder"), visibleUnderIds = listOf("friends_group"), imagePath = "patient/contacts/friend_1.jpg", iconSource = IconSource.PATIENT),
        starter("friend_2", "person.friend_2", "PEOPLE", "people", listOf("prijatelj", "placeholder"), visibleUnderIds = listOf("friends_group"), imagePath = "patient/contacts/friend_2.jpg", iconSource = IconSource.PATIENT),
        starter("friend_3", "person.friend_3", "PEOPLE", "people", listOf("prijatelj", "placeholder"), visibleUnderIds = listOf("friends_group"), imagePath = "patient/contacts/friend_3.jpg", iconSource = IconSource.PATIENT),

        starter("water", "drink.water", "DRINK", "drink", listOf("voda", "piti"), placements = pageThree(6), visibleUnderIds = listOf("drink", "thirsty", "need"), opensSubicons = true, children = waterDrinkChildren(), hasQuestion = true, imagePath = "system/review_reuse_drink_water_still_6c987aa3.png", iconSource = IconSource.CUSTOM),
        starter("water_detail", "drink.water.detail", "QUESTION", "drink", listOf("voda", "podrobno", "kakšna"), visibleUnderIds = listOf("drink", "thirsty")),
        starter("cold_water", "drink.water.cold", "DRINK", "drink", listOf("hladna", "voda"), visibleUnderIds = listOf("water"), addsToSentence = true),
        starter("non_sparkling_water", "drink.water.plain", "DRINK", "drink", listOf("navadna", "voda"), visibleUnderIds = listOf("water"), addsToSentence = true),
        starter("flavored_water", "drink.water.flavored", "DRINK", "drink", listOf("okus", "voda"), visibleUnderIds = listOf("water"), addsToSentence = true),
        starter("mineral_water", "drink.water.mineral", "DRINK", "drink", listOf("mineralna", "voda"), visibleUnderIds = listOf("water"), addsToSentence = true),
        starter("sparkling_water", "drink.water.sparkling", "DRINK", "drink", listOf("z_mehurčki", "voda"), visibleUnderIds = listOf("water_detail"), addsToSentence = true),
        starter("coffee", "drink.coffee", "DRINK", "drink", listOf("kava", "piti"), placements = pageThree(7), visibleUnderIds = listOf("drink", "thirsty"), opensSubicons = true, children = coffeeDrinkChildren(), hasQuestion = true, imagePath = "custom/drinks/coffee.jpg", iconSource = IconSource.CUSTOM),
        starter("tea", "drink.tea", "DRINK", "drink", listOf("čaj", "piti"), placements = pageThree(8), visibleUnderIds = listOf("drink", "thirsty"), opensSubicons = true, children = teaDrinkChildren(), hasQuestion = true, imagePath = "custom/drinks/tea.jpg", iconSource = IconSource.CUSTOM),
        starter("juice", "drink.juice", "DRINK", "drink", listOf("sok", "piti"), placements = pageThree(9), visibleUnderIds = listOf("drink", "thirsty"), opensSubicons = true, children = juiceDrinkChildren(), hasQuestion = true, imagePath = "custom/drinks/juice.jpg", iconSource = IconSource.CUSTOM),
        starter("sparkling_drink", "drink.sparkling.root", "DRINK", "drink", listOf("gazirana", "pijača"), visibleUnderIds = listOf("drink", "thirsty"), opensSubicons = true, children = sparklingDrinkChildren(), hasQuestion = true),
        starter("drink_fanta", "drink.fanta", "DRINK", "drink", listOf("fanta", "piti"), visibleUnderIds = listOf("sparkling_drink"), imagePath = "custom/drinks/drink_fanta.jpg", iconSource = IconSource.CUSTOM),
        starter("drink_coca_cola", "drink.coca_cola", "DRINK", "drink", listOf("coca_cola", "piti"), visibleUnderIds = listOf("sparkling_drink"), imagePath = "custom/drinks/drink_coca_cola.jpg", iconSource = IconSource.CUSTOM),
        starter("drink_pepsi", "drink.pepsi", "DRINK", "drink", listOf("pepsi", "piti"), visibleUnderIds = listOf("sparkling_drink"), imagePath = "custom/drinks/drink_pepsi.jpg", iconSource = IconSource.CUSTOM),
        starter("radenska", "drink.radenska", "DRINK", "drink", listOf("radenska", "piti"), visibleUnderIds = listOf("sparkling_drink")),
        starter("milk_drinks", "drink.milk_drinks", "DRINK", "drink", listOf("mlečni", "napitki"), visibleUnderIds = listOf("drink", "thirsty"), opensSubicons = true, children = milkDrinkChildren(), hasQuestion = true),
        starter("drink_yogurt", "drink.yogurt", "DRINK", "drink", listOf("jogurt", "piti"), visibleUnderIds = listOf("milk_drinks")),
        starter("cocoa_drink", "drink.cocoa", "DRINK", "drink", listOf("kakav", "piti"), visibleUnderIds = listOf("milk_drinks")),
        starter("drink_milk", "drink.milk", "DRINK", "drink", listOf("mleko", "piti"), visibleUnderIds = listOf("milk_drinks"), imagePath = "system/review_reuse_aac_drink_milk_440d1a3e.png", iconSource = IconSource.CUSTOM),
        starter("chocolate_milk", "drink.chocolate_milk", "DRINK", "drink", listOf("čokoladno", "mleko", "piti"), visibleUnderIds = listOf("milk_drinks")),
        starter("drink_warm", "drink.warm", "DRINK", "drink", listOf("toplo", "piti"), visibleUnderIds = listOf("drink", "thirsty")),
        starter("drink_cold", "drink.cold", "DRINK", "drink", listOf("hladno", "piti"), visibleUnderIds = listOf("drink", "thirsty")),
        starter("drink_small", "drink.small", "DRINK", "drink", listOf("malo", "piti"), visibleUnderIds = listOf("drink", "thirsty")),
        starter("drink_more", "drink.more", "DRINK", "drink", listOf("več", "piti"), visibleUnderIds = listOf("drink", "thirsty")),
        starter("drink_no_additive", "drink.no_additive", "DRINK", "drink", listOf("brez", "dodatek", "piti"), visibleUnderIds = listOf("drink_fanta")),
        starter("coffee_plain", "drink.coffee.plain", "DRINK", "drink", listOf("navadna", "kava"), visibleUnderIds = listOf("coffee"), imagePath = "custom/drinks/detail/coffee_plain.jpg", iconSource = IconSource.CUSTOM),
        starter("coffee_milk", "drink.coffee.milk", "DRINK", "drink", listOf("mleko", "kava"), visibleUnderIds = listOf("coffee"), imagePath = "custom/drinks/detail/coffee_milk.jpg", iconSource = IconSource.CUSTOM),
        starter("coffee_no_sugar", "drink.coffee.no_sugar", "DRINK", "drink", listOf("brez", "sladkor", "kava"), visibleUnderIds = listOf("coffee"), imagePath = "system/review_coffee_no_sugar_1c9fdcce.png", iconSource = IconSource.CUSTOM),
        starter("tea_chamomile", "drink.tea.chamomile", "DRINK", "drink", listOf("kamilični", "čaj"), visibleUnderIds = listOf("tea"), opensSubicons = true, children = teaAddonChildren("tea_chamomile"), hasQuestion = true),
        starter("tea_chamomile_lemon", "drink.tea.chamomile.lemon", "DRINK", "drink", listOf("limona", "kamilični", "čaj"), visibleUnderIds = listOf("tea_chamomile")),
        starter("tea_chamomile_honey", "drink.tea.chamomile.honey", "DRINK", "drink", listOf("med", "kamilični", "čaj"), visibleUnderIds = listOf("tea_chamomile")),
        starter("tea_chamomile_honey_lemon", "drink.tea.chamomile.honey_lemon", "DRINK", "drink", listOf("med", "limona", "kamilični", "čaj"), visibleUnderIds = listOf("tea_chamomile")),
        starter("tea_fruit", "drink.tea.fruit", "DRINK", "drink", listOf("sadni", "čaj"), visibleUnderIds = listOf("tea"), opensSubicons = true, children = teaAddonChildren("tea_fruit"), hasQuestion = true),
        starter("tea_fruit_lemon", "drink.tea.fruit.lemon", "DRINK", "drink", listOf("limona", "sadni", "čaj"), visibleUnderIds = listOf("tea_fruit")),
        starter("tea_fruit_honey", "drink.tea.fruit.honey", "DRINK", "drink", listOf("med", "sadni", "čaj"), visibleUnderIds = listOf("tea_fruit")),
        starter("tea_fruit_honey_lemon", "drink.tea.fruit.honey_lemon", "DRINK", "drink", listOf("med", "limona", "sadni", "čaj"), visibleUnderIds = listOf("tea_fruit")),
        starter("tea_green", "drink.tea.green", "DRINK", "drink", listOf("zeleni", "čaj"), visibleUnderIds = listOf("tea"), opensSubicons = true, children = teaAddonChildren("tea_green"), hasQuestion = true),
        starter("tea_green_lemon", "drink.tea.green.lemon", "DRINK", "drink", listOf("limona", "zeleni", "čaj"), visibleUnderIds = listOf("tea_green")),
        starter("tea_green_honey", "drink.tea.green.honey", "DRINK", "drink", listOf("med", "zeleni", "čaj"), visibleUnderIds = listOf("tea_green")),
        starter("tea_green_honey_lemon", "drink.tea.green.honey_lemon", "DRINK", "drink", listOf("med", "limona", "zeleni", "čaj"), visibleUnderIds = listOf("tea_green")),
        starter("tea_black", "drink.tea.black", "DRINK", "drink", listOf("črni", "čaj"), visibleUnderIds = listOf("tea"), opensSubicons = true, children = teaAddonChildren("tea_black"), hasQuestion = true),
        starter("tea_black_lemon", "drink.tea.black.lemon", "DRINK", "drink", listOf("limona", "črni", "čaj"), visibleUnderIds = listOf("tea_black")),
        starter("tea_black_honey", "drink.tea.black.honey", "DRINK", "drink", listOf("med", "črni", "čaj"), visibleUnderIds = listOf("tea_black")),
        starter("tea_black_honey_lemon", "drink.tea.black.honey_lemon", "DRINK", "drink", listOf("med", "limona", "črni", "čaj"), visibleUnderIds = listOf("tea_black")),
        starter("tea_mint", "drink.tea.mint", "DRINK", "drink", listOf("metin", "čaj"), visibleUnderIds = listOf("tea"), opensSubicons = true, children = teaAddonChildren("tea_mint"), hasQuestion = true),
        starter("tea_mint_lemon", "drink.tea.mint.lemon", "DRINK", "drink", listOf("limona", "metin", "čaj"), visibleUnderIds = listOf("tea_mint")),
        starter("tea_mint_honey", "drink.tea.mint.honey", "DRINK", "drink", listOf("med", "metin", "čaj"), visibleUnderIds = listOf("tea_mint")),
        starter("tea_mint_honey_lemon", "drink.tea.mint.honey_lemon", "DRINK", "drink", listOf("med", "limona", "metin", "čaj"), visibleUnderIds = listOf("tea_mint")),
        starter("tea_rosehip", "drink.tea.rosehip", "DRINK", "drink", listOf("šipkov", "čaj"), visibleUnderIds = listOf("tea"), opensSubicons = true, children = teaAddonChildren("tea_rosehip"), hasQuestion = true),
        starter("tea_rosehip_lemon", "drink.tea.rosehip.lemon", "DRINK", "drink", listOf("limona", "šipkov", "čaj"), visibleUnderIds = listOf("tea_rosehip")),
        starter("tea_rosehip_honey", "drink.tea.rosehip.honey", "DRINK", "drink", listOf("med", "šipkov", "čaj"), visibleUnderIds = listOf("tea_rosehip")),
        starter("tea_rosehip_honey_lemon", "drink.tea.rosehip.honey_lemon", "DRINK", "drink", listOf("med", "limona", "šipkov", "čaj"), visibleUnderIds = listOf("tea_rosehip")),
        starter("orange_juice", "drink.juice.orange", "DRINK", "drink", listOf("pomarančni", "sok"), visibleUnderIds = listOf("juice")),
        starter("apple_juice", "drink.juice.apple", "DRINK", "drink", listOf("jabolčni", "sok"), visibleUnderIds = listOf("juice")),
        starter("blueberry_juice", "drink.juice.blueberry", "DRINK", "drink", listOf("borovničev", "sok"), visibleUnderIds = listOf("juice")),
        starter("strawberry_juice", "drink.juice.strawberry", "DRINK", "drink", listOf("jagodni", "sok"), visibleUnderIds = listOf("juice")),
        starter("cedevita", "drink.juice.cedevita", "DRINK", "drink", listOf("cedevita", "sok"), visibleUnderIds = listOf("juice")),
        starter("not_thirsty", "drink.not_thirsty", "DRINK", "drink", listOf("nisem_žejna", "piti"), visibleUnderIds = listOf("drink", "thirsty"), imagePath = "system/review_not_thirsty_5f3a1827.png", iconSource = IconSource.CUSTOM),

        starter("not_hungry", "food.not_hungry", "FOOD", "food", listOf("nisem_lačna", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "system/review_not_hungry_bc078ea1.png", iconSource = IconSource.CUSTOM),
        starter("hungry_main_dish", "food.hungry.main_dish", "FOOD", "food", listOf("glavna_jed", "jesti"), visibleUnderIds = listOf("hungry"), opensSubicons = true, children = hungryMainDishChildren(), hasQuestion = true),
        starter("hungry_snack", "food.hungry.snack", "FOOD", "food", listOf("prigrizek", "jesti"), visibleUnderIds = listOf("hungry"), opensSubicons = true, children = hungrySnackChildren(), hasQuestion = true),
        starter("hungry_fast_food", "food.hungry.fast_food", "FOOD", "food", listOf("hitra_prehrana", "jesti"), visibleUnderIds = listOf("hungry"), opensSubicons = true, children = hungryFastFoodChildren(), hasQuestion = true),
        starter("hungry_fruit", "food.hungry.fruit", "FOOD", "food", listOf("sadje", "jesti"), visibleUnderIds = listOf("hungry"), opensSubicons = true, children = hungryFruitChildren(), hasQuestion = true),
        starter("hungry_dessert", "food.hungry.dessert", "FOOD", "food", listOf("sladica", "jesti"), visibleUnderIds = listOf("hungry"), opensSubicons = true, children = hungryDessertChildren(), hasQuestion = true),
        starter("hungry_soup", "food.hungry.soup", "FOOD", "food", listOf("juha", "jesti"), visibleUnderIds = listOf("hungry_main_dish"), opensSubicons = true, children = hungrySoupChildren(), hasQuestion = true),
        starter("hungry_meat", "food.hungry.meat", "FOOD", "food", listOf("meso", "jesti"), visibleUnderIds = listOf("hungry_main_dish"), opensSubicons = true, children = hungryMeatChildren(), hasQuestion = true),
        starter("hungry_side_dishes", "food.hungry.side_dishes", "FOOD", "food", listOf("priloge", "jesti"), visibleUnderIds = listOf("hungry_main_dish"), opensSubicons = true, children = hungrySideDishChildren(), hasQuestion = true),
        starter("hungry_potato", "food.hungry.potato", "FOOD", "food", listOf("krompir", "jesti"), visibleUnderIds = listOf("hungry_side_dishes"), opensSubicons = true, children = hungryPotatoChildren(), hasQuestion = true),
        starter("hungry_beef_soup", "food.hungry.beef_soup", "FOOD", "food", listOf("goveja", "juha", "jesti"), visibleUnderIds = listOf("hungry_soup")),
        starter("hungry_chicken_soup", "food.hungry.chicken_soup", "FOOD", "food", listOf("kokošja", "juha", "jesti"), visibleUnderIds = listOf("hungry_soup")),
        starter("hungry_vegetable_soup", "food.hungry.vegetable_soup", "FOOD", "food", listOf("zelenjavna", "juha", "jesti"), visibleUnderIds = listOf("hungry_soup")),
        starter("hungry_pork", "food.hungry.pork", "FOOD", "food", listOf("svinjina", "jesti"), visibleUnderIds = listOf("hungry_meat")),
        starter("hungry_chicken", "food.hungry.chicken", "FOOD", "food", listOf("piščanec", "jesti"), visibleUnderIds = listOf("hungry_meat")),
        starter("hungry_beef", "food.hungry.beef", "FOOD", "food", listOf("govedina", "jesti"), visibleUnderIds = listOf("hungry_meat")),
        starter("hungry_veal", "food.hungry.veal", "FOOD", "food", listOf("teletina", "jesti"), visibleUnderIds = listOf("hungry_meat")),
        starter("hungry_lamb", "food.hungry.lamb", "FOOD", "food", listOf("jagnjetina", "jesti"), visibleUnderIds = listOf("hungry_meat")),
        starter("hungry_kid_goat", "food.hungry.kid_goat", "FOOD", "food", listOf("kozliček", "jesti"), visibleUnderIds = listOf("hungry_meat")),
        starter("hungry_fish", "food.hungry.fish", "FOOD", "food", listOf("riba", "jesti"), visibleUnderIds = listOf("hungry_meat")),
        starter("hungry_pasta", "food.hungry.pasta", "FOOD", "food", listOf("testenine", "jesti"), visibleUnderIds = listOf("hungry_side_dishes")),
        starter("hungry_rice", "food.hungry.rice", "FOOD", "food", listOf("riž", "jesti"), visibleUnderIds = listOf("hungry_side_dishes")),
        starter("hungry_vegetables", "food.hungry.vegetables", "FOOD", "food", listOf("zelenjava", "jesti"), visibleUnderIds = listOf("hungry_side_dishes")),
        starter("hungry_roasted_potato", "food.hungry.roasted_potato", "FOOD", "food", listOf("pečen_krompir", "jesti"), visibleUnderIds = listOf("hungry_potato")),
        starter("hungry_fries", "food.hungry.fries", "FOOD", "food", listOf("pomfri", "jesti"), visibleUnderIds = listOf("hungry_potato")),
        starter("hungry_mashed_potato", "food.hungry.mashed_potato", "FOOD", "food", listOf("pire", "krompir", "jesti"), visibleUnderIds = listOf("hungry_potato")),
        starter("hungry_yogurt", "food.hungry.yogurt", "FOOD", "food", listOf("jogurt", "jesti"), visibleUnderIds = listOf("hungry_snack")),
        starter("hungry_fruit_yogurt", "food.hungry.fruit_yogurt", "FOOD", "food", listOf("sadni_jogurt", "jesti"), visibleUnderIds = listOf("hungry_snack")),
        starter("hungry_chips", "food.hungry.chips", "FOOD", "food", listOf("čips", "jesti"), visibleUnderIds = listOf("hungry_snack")),
        starter("hungry_crackers", "food.hungry.crackers", "FOOD", "food", listOf("krekerji", "jesti"), visibleUnderIds = listOf("hungry_snack")),
        starter("hungry_hamburger", "food.hungry.hamburger", "FOOD", "food", listOf("hamburger", "jesti"), visibleUnderIds = listOf("hungry_fast_food")),
        starter("hungry_cevapcici", "food.hungry.cevapcici", "FOOD", "food", listOf("čevapčiči", "jesti"), visibleUnderIds = listOf("hungry_fast_food")),
        starter("hungry_pleskavica", "food.hungry.pleskavica", "FOOD", "food", listOf("pleskavica", "jesti"), visibleUnderIds = listOf("hungry_fast_food")),
        starter("hungry_hotdog", "food.hungry.hotdog", "FOOD", "food", listOf("hotdog", "jesti"), visibleUnderIds = listOf("hungry_fast_food")),
        starter("hungry_pizza", "food.hungry.pizza", "FOOD", "food", listOf("pica", "jesti"), visibleUnderIds = listOf("hungry_fast_food")),
        starter("hungry_burek", "food.hungry.burek", "FOOD", "food", listOf("burek", "jesti"), visibleUnderIds = listOf("hungry_fast_food")),
        starter("hungry_toast", "food.hungry.toast", "FOOD", "food", listOf("toast", "jesti"), visibleUnderIds = listOf("hungry_fast_food")),
        starter("hungry_pancakes", "food.hungry.pancakes", "FOOD", "food", listOf("palačinke", "jesti"), visibleUnderIds = listOf("hungry_fast_food")),
        starter("hungry_apple", "food.hungry.apple", "FOOD", "food", listOf("jabolko", "jesti"), visibleUnderIds = listOf("hungry_fruit")),
        starter("hungry_pear", "food.hungry.pear", "FOOD", "food", listOf("hruška", "jesti"), visibleUnderIds = listOf("hungry_fruit")),
        starter("hungry_banana", "food.hungry.banana", "FOOD", "food", listOf("banana", "jesti"), visibleUnderIds = listOf("hungry_fruit")),
        starter("hungry_grapes", "food.hungry.grapes", "FOOD", "food", listOf("grozdje", "jesti"), visibleUnderIds = listOf("hungry_fruit")),
        starter("hungry_blueberries", "food.hungry.blueberries", "FOOD", "food", listOf("borovnice", "jesti"), visibleUnderIds = listOf("hungry_fruit")),
        starter("hungry_strawberries", "food.hungry.strawberries", "FOOD", "food", listOf("jagode", "jesti"), visibleUnderIds = listOf("hungry_fruit")),
        starter("hungry_kiwi", "food.hungry.kiwi", "FOOD", "food", listOf("kivi", "jesti"), visibleUnderIds = listOf("hungry_fruit")),
        starter("hungry_ice_cream", "food.hungry.ice_cream", "FOOD", "food", listOf("sladoled", "jesti"), visibleUnderIds = listOf("hungry_dessert")),
        starter("hungry_cake", "food.hungry.cake", "FOOD", "food", listOf("torta", "jesti"), visibleUnderIds = listOf("hungry_dessert")),
        starter("hungry_cookies", "food.hungry.cookies", "FOOD", "food", listOf("piškoti", "jesti"), visibleUnderIds = listOf("hungry_dessert")),
        starter("hungry_doughnut", "food.hungry.doughnut", "FOOD", "food", listOf("krof", "jesti"), visibleUnderIds = listOf("hungry_dessert")),
        starter("hungry_kremsnita", "food.hungry.kremsnita", "FOOD", "food", listOf("kremšnita", "jesti"), visibleUnderIds = listOf("hungry_dessert")),
        starter("soup", "food.soup", "FOOD", "food", listOf("juha", "jesti"), placements = pageThree(10), imagePath = "custom/food/soup.jpg", iconSource = IconSource.CUSTOM),
        starter("bread", "food.bread", "FOOD", "food", listOf("kruh", "jesti"), placements = pageThree(11), imagePath = "custom/food/bread.jpg", iconSource = IconSource.CUSTOM),
        starter("fruit", "food.fruit", "FOOD", "food", listOf("sadje", "jesti"), placements = pageThree(12)),
        starter("ice_cream", "food.ice_cream", "FOOD", "food", listOf("sladoled", "jesti"), visibleUnderIds = listOf("food", "hungry")),
        starter("potato", "food.potato", "FOOD", "food", listOf("krompir", "jesti"), visibleUnderIds = listOf("food", "hungry")),
        starter("rice", "food.rice", "FOOD", "food", listOf("riž", "jesti"), visibleUnderIds = listOf("food", "hungry")),
        starter("meat", "food.meat", "FOOD", "food", listOf("meso", "jesti"), placements = pageThree(13)),
        starter("sweet", "food.sweet", "FOOD", "food", listOf("sladko", "jesti"), placements = pageThree(14), imagePath = "system/review_hungry_cookies_8346c61e.png", iconSource = IconSource.CUSTOM),
        starter("other_food", "food.other", "FOOD", "food", listOf("drugo", "jesti"), placements = pageThree(15)),
        starter("food_yogurt", "food.yogurt", "FOOD", "food", listOf("jogurt", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "system/review_plain_yogurt_7d5b945b.png", iconSource = IconSource.CUSTOM),
        starter("food_banana", "food.banana", "FOOD", "food", listOf("banana", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "custom/food/banana.jpg", iconSource = IconSource.CUSTOM),
        starter("food_apple", "food.apple", "FOOD", "food", listOf("jabolko", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "custom/food/apple.jpg", iconSource = IconSource.CUSTOM),
        starter("food_lunch", "food.lunch", "FOOD", "food", listOf("kosilo", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "custom/food/meal.jpg", iconSource = IconSource.CUSTOM),
        starter("food_dinner", "food.dinner", "FOOD", "food", listOf("večerja", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "custom/food/dinner.jpg", iconSource = IconSource.CUSTOM),
        starter("food_little", "food.little", "FOOD", "food", listOf("malo", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "system/review_food_little_3d607c54.png", iconSource = IconSource.CUSTOM),
        starter("food_more", "food.more", "FOOD", "food", listOf("še", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "system/review_reuse_other_844b78eb.png", iconSource = IconSource.CUSTOM),
        starter("food_enough", "food.enough", "FOOD", "food", listOf("dovolj", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "system/review_reuse_yes_287fe28f.png", iconSource = IconSource.CUSTOM),
        starter("food_later", "food.later", "FOOD", "food", listOf("kasneje", "jesti"), visibleUnderIds = listOf("food", "hungry"), imagePath = "system/review_reuse_wait_cf2f6d11.png", iconSource = IconSource.CUSTOM),

        starter("diaper", "care.diaper", "NEED", "care", listOf("plenica", "nega"), visibleUnderIds = listOf("care")),
        starter("wc_now", "care.wc.now", "NEED", "care", listOf("takoj", "wc"), imagePath = "custom/wc/wc_now.jpg", iconSource = IconSource.CUSTOM),
        starter("wc_soon", "care.wc.soon", "NEED", "care", listOf("kmalu", "wc"), imagePath = "custom/wc/wc_soon.jpg", iconSource = IconSource.CUSTOM),
        starter("wc_help", "care.wc.help", "NEED", "care", listOf("pomoč", "wc"), imagePath = "custom/wc/wc_help.jpg", iconSource = IconSource.CUSTOM),
        starter("dressing_help", "care.dressing", "NEED", "care", listOf("preoblačenje", "nega"), visibleUnderIds = listOf("care")),
        starter("washing_help", "care.washing", "NEED", "care", listOf("umivanje", "nega"), visibleUnderIds = listOf("care"), imagePath = "system/review_reuse_toilet_wash_4982e59c.png", iconSource = IconSource.CUSTOM),
        starter("body_position", "care.position", "NEED", "care", listOf("položaj", "nega"), visibleUnderIds = listOf("care"), imagePath = "custom/body/body_position.jpg", iconSource = IconSource.CUSTOM),
        starter("wc_wet", "wc.state.wet", "STATE", "wc", listOf("mokra", "wc", "plenica"), visibleUnderIds = listOf("wc"), imagePath = "arasaac/wc/mokra_sem.png", iconSource = IconSource.ARASAAC),
        starter("wc_dirty", "wc.state.dirty", "STATE", "wc", listOf("umazana", "wc", "plenica"), visibleUnderIds = listOf("wc"), imagePath = "arasaac/wc/umazana_sem.png", iconSource = IconSource.ARASAAC),
        starter("wc_wet_and_dirty", "wc.state.wet_dirty", "STATE", "wc", listOf("mokra", "umazana", "wc", "plenica"), visibleUnderIds = listOf("wc"), imagePath = "arasaac/wc/oboje.png", iconSource = IconSource.ARASAAC),
        starter("nurse_help", "wc.nurse_help", "HELPER", "wc", listOf("medicinska_sestra", "pomoč", "wc"), visibleUnderIds = listOf("wc"), opensSubicons = true, children = listOf("help_dressing", "help_washing", "help_showering", "noticed_blood"), hasQuestion = true, imagePath = "system/aac_nurse.png", iconSource = IconSource.SYSTEM),
        starter("help_dressing", "wc.nurse_help.dressing", "HELPER", "wc", listOf("oblačenje", "pomoč", "wc"), visibleUnderIds = listOf("nurse_help")),
        starter("help_washing", "wc.nurse_help.washing", "HELPER", "wc", listOf("umivanje", "pomoč", "wc"), visibleUnderIds = listOf("nurse_help")),
        starter("help_showering", "wc.nurse_help.showering", "HELPER", "wc", listOf("tuširanje", "pomoč", "wc"), visibleUnderIds = listOf("nurse_help")),
        starter("noticed_blood", "wc.nurse_help.blood", "PROBLEM", "wc", listOf("kri", "wc"), visibleUnderIds = listOf("nurse_help")),
        starter("wc_pee", "wc.action.pee", "ACTION", "wc", listOf("wc", "lulat", "urin"), visibleUnderIds = listOf("wc"), imagePath = "system/aac_wc_pee.png", labelByLanguage = mapOf("en" to "PEE"), speechTextByLanguage = mapOf("en" to "I need to pee.")),
        starter("wc_poop", "wc.action.poop", "ACTION", "wc", listOf("wc", "blato", "odvajanje"), visibleUnderIds = listOf("wc"), imagePath = "system/aac_wc_poop.png", labelByLanguage = mapOf("en" to "BOWEL MOVEMENT"), speechTextByLanguage = mapOf("en" to "I need to have a bowel movement.")),
        starter("wc_diaper_change", "wc.action.diaper_change", "ACTION", "wc", listOf("plenica", "zamenjava"), visibleUnderIds = listOf("wc", "please"), imagePath = "system/review_diaper_da07c79b.png", labelByLanguage = mapOf("en" to "DIAPER CHANGE"), speechTextByLanguage = mapOf("en" to "Please change my diaper.")),
        starter("wc_burning", "wc.problem.burning", "PROBLEM", "wc", listOf("peče", "wc"), imagePath = "system/review_wc_burning_e11e546b.png", iconSource = IconSource.ARASAAC),
        starter("wc_pain", "wc.problem.pain", "PROBLEM", "wc", listOf("boli", "wc"), imagePath = "system/review_pain_general_e8a89094.png", iconSource = IconSource.ARASAAC),
        starter("wc_itching", "wc.problem.itching", "PROBLEM", "wc", listOf("srbi", "wc"), imagePath = "system/review_wc_itching_4926ec8a.png", iconSource = IconSource.ARASAAC),
        starter("wc_blood", "wc.problem.blood", "PROBLEM", "wc", listOf("kri", "wc"), imagePath = "system/review_reuse_toilet_blood_3a11da8e.png", iconSource = IconSource.ARASAAC),
        starter("wc_please", "wc.modifier.please", "MODIFIER", "wc", listOf("prosim", "wc"), imagePath = "system/please.png", iconSource = IconSource.SYSTEM),
        starter("wc_very_urgent", "wc.modifier.very_urgent", "MODIFIER", "wc", listOf("zelo_nujno", "wc"), imagePath = "system/review_reuse_problem_e432a520.png", iconSource = IconSource.ARASAAC),
        starter("wc_call_nurse", "wc.helper.call_nurse", "HELPER", "wc", listOf("medicinska_sestra", "wc"), imagePath = "system/review_reuse_person_nurse_bccee6f9.png", iconSource = IconSource.ARASAAC),
        starter("pillow", "care.pillow", "NEED", "care", listOf("blazina", "udobje"), visibleUnderIds = listOf("care")),
        starter("blanket", "care.blanket", "NEED", "care", listOf("odeja", "udobje"), visibleUnderIds = listOf("care", "need"), imagePath = "system/review_blanket_8994e8c4.png", iconSource = IconSource.CUSTOM),
        starter("uncomfortable", "care.uncomfortable", "FEELING", "care", listOf("neudobno", "udobje"), visibleUnderIds = listOf("care", "problem"), opensSubicons = true, children = listOf("position", "bed", "blanket", "wheelchair", "clothing"), hasQuestion = true, imagePath = "system/review_pain_light_11f05cd6.png", iconSource = IconSource.CUSTOM),
        starter("clothing", "care.clothing", "NEED", "care", listOf("oblačila", "oblačenje", "nega"), visibleUnderIds = listOf("care", "uncomfortable"), opensSubicons = true, children = listOf("vest", "shirt", "pants", "socks", "shoes", "jacket", "pajamas", "underwear", "hat", "scarf", "gloves"), hasQuestion = true),
        starter("shirt", "care.clothing.shirt", "NEED", "care", listOf("majica", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("pants", "care.clothing.pants", "NEED", "care", listOf("hlače", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("socks", "care.clothing.socks", "NEED", "care", listOf("nogavice", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("shoes", "care.clothing.shoes", "NEED", "care", listOf("čevlji", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("jacket", "care.clothing.jacket", "NEED", "care", listOf("jakna", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("pajamas", "care.clothing.pajamas", "NEED", "care", listOf("pižama", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("underwear", "care.clothing.underwear", "NEED", "care", listOf("spodnje_perilo", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("hat", "care.clothing.hat", "NEED", "care", listOf("kapa", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("scarf", "care.clothing.scarf", "NEED", "care", listOf("šal", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("gloves", "care.clothing.gloves", "NEED", "care", listOf("rokavice", "oblačila"), visibleUnderIds = listOf("clothing")),
        starter("bed", "care.bed", "NEED", "care", listOf("postelja", "nega"), visibleUnderIds = listOf("care")),
        starter("change_position", "care.change_position", "NEED", "care", listOf("premestitev", "položaj", "sprememba", "nega"), visibleUnderIds = listOf("care"), placements = pageOne(15), opensSubicons = true, children = listOf("turn_left", "turn_right", "sit_up", "lie_down"), hasQuestion = true, imagePath = "custom/body/body_position.jpg", iconSource = IconSource.CUSTOM),
        starter("sit_up", "care.sit_up", "NEED", "care", listOf("dvigni", "položaj", "nega"), visibleUnderIds = listOf("change_position")),
        starter("lie_down", "care.lie_down", "NEED", "care", listOf("položi", "položaj", "nega"), visibleUnderIds = listOf("change_position")),
        starter("movement_pain", "care.movement_pain", "PAIN", "care", listOf("premik", "boli"), visibleUnderIds = listOf("care")),

        starter("pain", "pain.general", "PAIN", "pain", listOf("bolečina", "boli"), placements = pageOne(7), opensSubicons = true, children = painRootChildren(), questionByLanguage = mapOf("en" to "Where does it hurt?"), hasQuestion = true, imagePath = "system/review_pain_general_e8a89094.png", iconSource = IconSource.SYSTEM),
        starter("arm", "pain.arm", "PAIN", "pain", listOf("bolečina"), visibleUnderIds = listOf("pain")),
        starter("leg", "pain.leg", "PAIN", "pain", listOf("bolečina"), visibleUnderIds = listOf("pain")),
        starter("throat", "pain.throat", "PAIN", "pain", listOf("bolečina"), visibleUnderIds = listOf("pain")),
        starter("head", "pain.head", "PAIN", "pain", listOf("glava", "bolečina"), placements = pageFour(6), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true, imagePath = "custom/pain/head.jpg", iconSource = IconSource.CUSTOM),
        starter("left_arm", "pain.left_arm", "PAIN", "pain", listOf("leva", "roka", "bolečina"), opensSubicons = true, children = painArmDetailChildren(), hasQuestion = true, imagePath = "custom/pain/arm.jpg", iconSource = IconSource.CUSTOM),
        starter("right_arm", "pain.right_arm", "PAIN", "pain", listOf("desna", "roka", "bolečina"), opensSubicons = true, children = painArmDetailChildren(), hasQuestion = true, imagePath = "custom/pain/arm.jpg", iconSource = IconSource.CUSTOM),
        starter("left_leg", "pain.left_leg", "PAIN", "pain", listOf("leva", "noga", "bolečina"), opensSubicons = true, children = painLegDetailChildren(), hasQuestion = true, imagePath = "custom/pain/leg.jpg", iconSource = IconSource.CUSTOM),
        starter("right_leg", "pain.right_leg", "PAIN", "pain", listOf("desna", "noga", "bolečina"), opensSubicons = true, children = painLegDetailChildren(), hasQuestion = true, imagePath = "custom/pain/leg.jpg", iconSource = IconSource.CUSTOM),
        starter("back", "pain.back", "PAIN", "pain", listOf("hrbet", "bolečina"), placements = pageFour(9), opensSubicons = true, children = painBackDetailChildren(), hasQuestion = true, imagePath = "custom/pain/back.jpg", iconSource = IconSource.CUSTOM),
        starter("belly", "pain.belly", "PAIN", "pain", listOf("trebuh", "bolečina"), placements = pageFour(10), opensSubicons = true, children = painBellyDetailChildren(), hasQuestion = true, imagePath = "system/review_belly_23aaf562.png", iconSource = IconSource.CUSTOM),
        starter("chest", "pain.chest", "PAIN", "pain", listOf("prsi", "bolečina"), placements = pageFour(11), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("neck", "pain.neck", "PAIN", "pain", listOf("vrat", "bolečina"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("eye", "pain.eye", "PAIN", "pain", listOf("oko", "bolečina"), opensSubicons = true, children = painEyeSideChildren(), hasQuestion = true),
        starter("ear", "pain.ear", "PAIN", "pain", listOf("uho", "bolečina"), opensSubicons = true, children = painEarSideChildren(), hasQuestion = true),
        starter("nose", "pain.nose", "PAIN", "pain", listOf("nos", "bolečina"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("mouth", "pain.mouth", "PAIN", "pain", listOf("usta", "bolečina"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("tooth", "pain.tooth", "PAIN", "pain", listOf("zob", "bolečina"), opensSubicons = true, children = painToothPartChildren(), hasQuestion = true),
        starter("arm_shoulder", "pain.arm.shoulder", "PAIN", "pain", listOf("rama", "roka", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("arm_upper", "pain.arm.upper", "PAIN", "pain", listOf("nadlaht", "roka", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("arm_elbow", "pain.arm.elbow", "PAIN", "pain", listOf("komolec", "roka", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("arm_forearm", "pain.arm.forearm", "PAIN", "pain", listOf("podlaht", "roka", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("arm_wrist", "pain.arm.wrist", "PAIN", "pain", listOf("zapestje", "roka", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("arm_palm", "pain.arm.palm", "PAIN", "pain", listOf("dlan", "roka", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("arm_fingers", "pain.arm.fingers", "PAIN", "pain", listOf("prsti", "roka", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("leg_hip", "pain.leg.hip", "PAIN", "pain", listOf("kolk", "noga", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("leg_thigh", "pain.leg.thigh", "PAIN", "pain", listOf("stegno", "noga", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("leg_knee", "pain.leg.knee", "PAIN", "pain", listOf("koleno", "noga", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("leg_shin", "pain.leg.shin", "PAIN", "pain", listOf("golen", "noga", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("leg_ankle", "pain.leg.ankle", "PAIN", "pain", listOf("gleženj", "noga", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("leg_foot", "pain.leg.foot", "PAIN", "pain", listOf("stopalo", "noga", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("leg_toes", "pain.leg.toes", "PAIN", "pain", listOf("prsti", "noga", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("back_upper", "pain.back.upper", "PAIN", "pain", listOf("zgornji", "hrbet", "bolečina"), visibleUnderIds = listOf("back"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("back_middle", "pain.back.middle", "PAIN", "pain", listOf("srednji", "hrbet", "bolečina"), visibleUnderIds = listOf("back"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("back_lower", "pain.back.lower", "PAIN", "pain", listOf("spodnji", "hrbet", "bolečina"), visibleUnderIds = listOf("back"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("belly_left", "pain.belly.left", "PAIN", "pain", listOf("levo", "trebuh", "bolečina"), visibleUnderIds = listOf("belly"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("belly_right", "pain.belly.right", "PAIN", "pain", listOf("desno", "trebuh", "bolečina"), visibleUnderIds = listOf("belly"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("belly_upper", "pain.belly.upper", "PAIN", "pain", listOf("zgoraj", "trebuh", "bolečina"), visibleUnderIds = listOf("belly"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("belly_lower", "pain.belly.lower", "PAIN", "pain", listOf("spodaj", "trebuh", "bolečina"), visibleUnderIds = listOf("belly"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("eye_left", "pain.eye.left", "PAIN", "pain", listOf("levo", "oko", "bolečina"), visibleUnderIds = listOf("eye"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("eye_right", "pain.eye.right", "PAIN", "pain", listOf("desno", "oko", "bolečina"), visibleUnderIds = listOf("eye"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("eye_both", "pain.eye.both", "PAIN", "pain", listOf("obe", "oko", "bolečina"), visibleUnderIds = listOf("eye"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("ear_left", "pain.ear.left", "PAIN", "pain", listOf("levo", "uho", "bolečina"), visibleUnderIds = listOf("ear"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("ear_right", "pain.ear.right", "PAIN", "pain", listOf("desno", "uho", "bolečina"), visibleUnderIds = listOf("ear"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("ear_both", "pain.ear.both", "PAIN", "pain", listOf("obe", "uho", "bolečina"), visibleUnderIds = listOf("ear"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("tooth_left", "pain.tooth.left", "PAIN", "pain", listOf("levo", "zob", "bolečina"), visibleUnderIds = listOf("tooth"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("tooth_right", "pain.tooth.right", "PAIN", "pain", listOf("desno", "zob", "bolečina"), visibleUnderIds = listOf("tooth"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("tooth_upper", "pain.tooth.upper", "PAIN", "pain", listOf("zgoraj", "zob", "bolečina"), visibleUnderIds = listOf("tooth"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("tooth_lower", "pain.tooth.lower", "PAIN", "pain", listOf("spodaj", "zob", "bolečina"), visibleUnderIds = listOf("tooth"), opensSubicons = true, children = painStrengthChildren(), hasQuestion = true),
        starter("left_side", "pain.left", "PAIN", "pain", listOf("leva", "stran"), placements = pageFour(13)),
        starter("right_side", "pain.right", "PAIN", "pain", listOf("desna", "stran"), placements = pageFour(14)),
        starter("other_body", "pain.other", "PAIN", "pain", listOf("drugo", "bolečina"), placements = pageFour(15)),
        starter("pain_light", "pain.light", "PAIN", "pain", listOf("malo_boli", "bolečina"), visibleUnderIds = listOf("pain", "head", "belly", "leg", "arm", "back", "chest", "throat", "pain_left", "pain_right", "pain_both"), opensSubicons = true, children = painTimeChildren(), hasQuestion = true),
        starter("pain_medium", "pain.medium", "PAIN", "pain", listOf("srednje", "bolečina"), placements = pageFour(17), opensSubicons = true, children = painTimeChildren(), hasQuestion = true),
        starter("pain_strong", "pain.strong", "PAIN", "pain", listOf("močno_boli", "bolečina"), placements = pageFour(18), opensSubicons = true, children = painTimeChildren(), hasQuestion = true),
        starter("pain_very", "pain.very", "PAIN", "pain", listOf("zelo", "bolečina"), visibleUnderIds = listOf("pain"), imagePath = "system/review_pain_very_strong_ec6c4eca.png", iconSource = IconSource.CUSTOM),
        starter("pain_very_strong", "pain.very_strong", "PAIN", "pain", listOf("zelo_močno", "bolečina"), placements = pageFour(19), opensSubicons = true, children = painTimeChildren(), hasQuestion = true),
        starter("pain_now", "pain.now", "PAIN", "pain", listOf("zdaj", "bolečina"), visibleUnderIds = listOf("pain"), imagePath = "system/review_now_eb4b343c.png", iconSource = IconSource.CUSTOM),
        starter("pain_today", "pain.today", "PAIN", "pain", listOf("danes", "bolečina"), visibleUnderIds = listOf("pain"), imagePath = "system/review_today_1e80e967.png", iconSource = IconSource.CUSTOM),
        starter("pain_many_days", "pain.many_days", "PAIN", "pain", listOf("več_dni", "bolečina"), visibleUnderIds = listOf("pain"), imagePath = "system/review_many_days_4fabc567.png", iconSource = IconSource.CUSTOM),
        starter("pain_since_today", "pain.since_today", "PAIN", "pain", listOf("od_danes", "čas", "bolečina"), visibleUnderIds = listOf("pain_light", "pain_medium", "pain_strong", "pain_very_strong")),
        starter("pain_since_yesterday", "pain.since_yesterday", "PAIN", "pain", listOf("od_včeraj", "čas", "bolečina"), visibleUnderIds = listOf("pain_light", "pain_medium", "pain_strong", "pain_very_strong")),
        starter("pain_since_morning", "pain.since_morning", "PAIN", "pain", listOf("od_jutra", "čas", "bolečina"), visibleUnderIds = listOf("pain_light", "pain_medium", "pain_strong", "pain_very_strong")),
        starter("pain_since_evening", "pain.since_evening", "PAIN", "pain", listOf("od_večera", "čas", "bolečina"), visibleUnderIds = listOf("pain_light", "pain_medium", "pain_strong", "pain_very_strong")),
        starter("pain_since_long", "pain.since_long", "PAIN", "pain", listOf("dolgo", "čas", "bolečina"), visibleUnderIds = listOf("pain_light", "pain_medium", "pain_strong", "pain_very_strong")),
        starter("pain_when_moving", "pain.when_moving", "PAIN", "pain", listOf("gibanje", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm")),
        starter("pain_when_lifting", "pain.when_lifting", "PAIN", "pain", listOf("dvigovanje", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm")),
        starter("pain_when_gripping", "pain.when_gripping", "PAIN", "pain", listOf("prijem", "bolečina"), visibleUnderIds = listOf("left_arm", "right_arm")),
        starter("pain_when_walking", "pain.when_walking", "PAIN", "pain", listOf("hoja", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg", "back")),
        starter("pain_when_sitting", "pain.when_sitting", "PAIN", "pain", listOf("sedenje", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg", "back")),
        starter("pain_when_standing", "pain.when_standing", "PAIN", "pain", listOf("vstajanje", "bolečina"), visibleUnderIds = listOf("left_leg", "right_leg", "back")),

        starter("good", "feeling.good", "FEELING", "feeling", listOf("dobro", "počutje"), visibleUnderIds = listOf("feeling")),
        starter("bad", "feeling.bad", "FEELING", "feeling", listOf("slabo", "počutje"), visibleUnderIds = listOf("feeling", "problem"), imagePath = "custom/emotion/bad.jpg", iconSource = IconSource.CUSTOM),
        starter("afraid", "feeling.afraid", "FEELING", "feeling", listOf("strah", "počutje"), visibleUnderIds = listOf("feeling", "problem"), imagePath = "custom/emotion/afraid.jpg", iconSource = IconSource.CUSTOM),
        starter("dont_know_problem", "problem.dont_know", "QUESTION", "problem", listOf("ne_vem", "težava"), visibleUnderIds = listOf("problem")),
        starter("angry", "feeling.angry", "FEELING", "feeling", listOf("jezna", "počutje"), visibleUnderIds = listOf("feeling")),
        starter("sad", "feeling.sad", "FEELING", "feeling", listOf("žalostna", "počutje"), placements = pageTwo(21), visibleUnderIds = listOf("feeling")),
        starter("happy", "feeling.happy", "FEELING", "feeling", listOf("vesela", "počutje"), placements = pageTwo(20), visibleUnderIds = listOf("feeling")),
        starter("cold", "feeling.cold", "FEELING", "feeling", listOf("zebe", "mraz"), visibleUnderIds = listOf("feeling", "problem"), imagePath = "custom/emotion/cold.jpg", iconSource = IconSource.CUSTOM),
        starter("hot", "feeling.hot", "FEELING", "feeling", listOf("vroče", "počutje"), visibleUnderIds = listOf("feeling", "problem"), imagePath = "custom/emotion/hot.jpg", iconSource = IconSource.CUSTOM),
        starter("peace", "feeling.peace", "FEELING", "feeling", listOf("mir", "počutje"), visibleUnderIds = listOf("feeling")),

        starter("dusan", "people.dusan", "PEOPLE", "people", listOf("dušan", "družina"), placements = pageTwo(11)),
        starter("daughter", "people.daughter", "PEOPLE", "people", listOf("hčerka", "družina"), visibleUnderIds = listOf("call")),
        starter("son", "people.son", "PEOPLE", "people", listOf("sin", "družina"), visibleUnderIds = listOf("call")),
        starter("therapist", "people.therapist", "PEOPLE", "people", listOf("terapevt", "oseba"), visibleUnderIds = listOf("acquaintances_group"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), hasQuestion = true),
        starter("doctor", "people.doctor", "PEOPLE", "people", listOf("zdravnik", "oseba"), placements = pageOne(12), visibleUnderIds = listOf("acquaintances_group", "health", "need"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), imagePath = "custom/care/doctor.jpg", iconSource = IconSource.CUSTOM, hasQuestion = true),
        starter("nurse", "people.nurse", "PEOPLE", "people", listOf("medicinska_sestra", "oseba"), placements = pageOne(11), visibleUnderIds = listOf("acquaintances_group", "health", "need"), opensSubicons = true, children = listOf("contact_call", "cancel_call"), imagePath = "custom/care/nurse.jpg", iconSource = IconSource.CUSTOM, hasQuestion = true),
        starter("who_is_coming", "people.who_is_coming", "QUESTION", "people", listOf("kdo", "prihaja")),
        starter("when_come", "people.when_come", "QUESTION", "people", listOf("kdaj", "pride"), placements = pageTwo(18), visibleUnderIds = listOf("when_root"), imagePath = "system/review_when_come_5fa9375d.png", iconSource = IconSource.CUSTOM),
        starter("when_go", "question.when_go", "QUESTION", "question", listOf("kdaj", "gremo"), visibleUnderIds = listOf("when_root"), imagePath = "system/review_when_go_ea9b7bad.png", iconSource = IconSource.CUSTOM),
        starter("when_therapy", "question.when_therapy", "QUESTION", "question", listOf("kdaj", "terapija"), visibleUnderIds = listOf("when_root"), imagePath = "system/review_when_therapy_12890474.png", iconSource = IconSource.CUSTOM),
        starter("when_home", "question.when_home", "QUESTION", "question", listOf("kdaj", "domov"), visibleUnderIds = listOf("when_root"), imagePath = "system/review_when_home_fd1bba6d.png", iconSource = IconSource.CUSTOM),
        starter("when_eat", "question.when_eat", "QUESTION", "question", listOf("kdaj", "jemo"), visibleUnderIds = listOf("when_root"), imagePath = "system/review_when_eat_75a5e488.png", iconSource = IconSource.CUSTOM),
        starter("time_group", "time.root", "QUESTION", "time", listOf("čas", "kdaj"), visibleUnderIds = listOf("when_root"), opensSubicons = true, children = listOf("today", "tomorrow", "yesterday", "now", "later", "morning", "afternoon", "evening", "night"), hasQuestion = true),
        starter("today", "time.today", "QUESTION", "time", listOf("danes", "čas"), visibleUnderIds = listOf("time_group")),
        starter("tomorrow", "time.tomorrow", "QUESTION", "time", listOf("jutri", "čas"), visibleUnderIds = listOf("time_group")),
        starter("yesterday", "time.yesterday", "QUESTION", "time", listOf("včeraj", "čas"), visibleUnderIds = listOf("time_group")),
        starter("now", "time.now", "QUESTION", "time", listOf("zdaj", "čas"), visibleUnderIds = listOf("time_group")),
        starter("morning", "time.morning", "QUESTION", "time", listOf("zjutraj", "čas"), visibleUnderIds = listOf("time_group")),
        starter("afternoon", "time.afternoon", "QUESTION", "time", listOf("popoldne", "čas"), visibleUnderIds = listOf("time_group")),
        starter("evening", "time.evening", "QUESTION", "time", listOf("zvečer", "čas"), visibleUnderIds = listOf("time_group")),
        starter("night", "time.night", "QUESTION", "time", listOf("ponoči", "čas"), visibleUnderIds = listOf("time_group")),
        starter("medicine", "health.medicine", "NEED", "health", listOf("zdravila", "zdravje"), visibleUnderIds = listOf("health"), placements = pageOne(13), imagePath = "system/review_medicine_1346ce92.png", iconSource = IconSource.SYSTEM),
        starter("therapy", "health.therapy", "QUESTION", "health", listOf("terapija", "zdravje"), visibleUnderIds = listOf("health", "need", "place_group"), imagePath = "system/review_therapy_4ea445a8.png", iconSource = IconSource.CUSTOM),

        starter("wheelchair", "mobility.wheelchair", "NEED", "mobility", listOf("voziček", "premik"), visibleUnderIds = listOf("care", "need"), imagePath = "system/review_wheelchair_46e4c622.png", iconSource = IconSource.CUSTOM),
        starter("crutch", "mobility.crutch", "NEED", "mobility", listOf("bergla", "varnost"), visibleUnderIds = listOf("care", "need"), imagePath = "system/review_crutch_0e61d767.png", iconSource = IconSource.CUSTOM),
        starter("not_safe", "mobility.not_safe", "FEELING", "mobility", listOf("varnost", "ne_varno")),
        starter("stop_movement", "mobility.stop", "CORE_ACTION", "mobility", listOf("ustavimo", "varnost")),
        starter("need_rest", "mobility.rest", "NEED", "mobility", listOf("počitek", "utrujena"), visibleUnderIds = listOf("feeling", "more")),
        starter("cold_feeling", "feeling.cold_feeling", "FEELING", "feeling", listOf("mrzlo", "zebe", "mraz"), visibleUnderIds = listOf("feeling", "problem"), imagePath = "custom/emotion/cold.jpg", iconSource = IconSource.CUSTOM),
        starter("hot_feeling", "feeling.hot_feeling", "FEELING", "feeling", listOf("vroče", "toplo", "temperatura"), visibleUnderIds = listOf("feeling", "problem"), imagePath = "custom/emotion/hot.jpg", iconSource = IconSource.CUSTOM),
        starter("sleepy", "feeling.sleepy", "FEELING", "feeling", listOf("spi", "spanje", "utrujena"), visibleUnderIds = listOf("feeling")),
        starter("fear_falling", "mobility.fear_falling", "FEELING", "mobility", listOf("padec", "strah")),
        starter("help_to_wc", "mobility.help_to_wc", "NEED", "mobility", listOf("wc", "pomoč", "varno")),
        starter("vending_drinks", "scenario.vending_drinks", "SCENARIO", "scenario", listOf("avtomat", "pijače"), visibleUnderIds = listOf("real_world"), opensSubicons = true, children = listOf("drink_fanta", "drink_coca_cola", "drink_pepsi", "water", "juice"), hasQuestion = true),
        starter("vending_coffee_tea", "scenario.vending_coffee_tea", "SCENARIO", "scenario", listOf("avtomat", "kava", "čaj"), visibleUnderIds = listOf("real_world"), opensSubicons = true, children = listOf("coffee", "tea", "drink_milk", "vending_photo_step_1", "vending_photo_step_2"), hasQuestion = true),
        starter("shop", "scenario.shop", "SCENARIO", "scenario", listOf("trgovina", "real_world"), visibleUnderIds = listOf("real_world")),
        starter("restaurant", "scenario.restaurant", "SCENARIO", "scenario", listOf("restavracija", "real_world"), visibleUnderIds = listOf("real_world")),
        starter("transport", "scenario.transport", "SCENARIO", "scenario", listOf("prevoz", "real_world"), visibleUnderIds = listOf("real_world")),
        starter("vending_photo_step_1", "scenario.vending_photo_step_1", "SCENARIO", "scenario", listOf("foto", "korak", "avtomat"), visibleUnderIds = listOf("vending_coffee_tea")),
        starter("vending_photo_step_2", "scenario.vending_photo_step_2", "SCENARIO", "scenario", listOf("foto", "korak", "avtomat"), visibleUnderIds = listOf("vending_coffee_tea")),
        starter("move_me", "mobility.move_me", "NEED", "mobility", listOf("premik", "pomoč"))
    ) + AacHomeLayout.additions()

    private fun starter(
        id: String,
        meaningId: String,
        meaningType: String,
        meaningGroup: String,
        semanticTags: List<String>,
        visibleUnderIds: List<String> = emptyList(),
        addsToSentence: Boolean = false,
        fixedTopRowPosition: Int? = null,
        placements: List<AacPlacement> = emptyList(),
        opensSubicons: Boolean = false,
        children: List<String> = emptyList(),
        hasQuestion: Boolean = false,
        questionByLanguage: Map<String, String> = emptyMap(),
        labelByLanguage: Map<String, String> = emptyMap(),
        speechTextByLanguage: Map<String, String> = emptyMap(),
        targetPageId: String = "",
        imagePath: String = "",
        iconSource: IconSource = IconSource.SYSTEM
    ): AacItem {
        // Only factory content is read here. Stored personal translations are merged elsewhere.
        val languages = com.rehab2.settings.L10n.supported()
        fun texts(field: String) = languages.associateWith { language ->
            com.rehab2.settings.L10n.text("content.starter.$id.$field", language)
        }
        val effectiveLabelByLanguage = labelByLanguage + texts("label")
        val effectiveSpeechTextByLanguage = speechTextByLanguage + texts("speech")
        val effectiveQuestionByLanguage = questionByLanguage + if (hasQuestion) texts("question") else emptyMap()
        val label = effectiveLabelByLanguage.getValue("sl") // legacy storage adapter
        val speech = effectiveSpeechTextByLanguage.getValue("sl")
        val effectiveImagePath = safeStarterSystemIconPath(
            id = id,
            meaningType = meaningType,
            meaningGroup = meaningGroup,
            imagePath = imagePath,
            iconSource = iconSource
        )
        return AacItem(
            id = id,
            labelSl = label,
            imagePath = effectiveImagePath,
            actionType = when {
                targetPageId.isNotBlank() -> "open_page"
                opensSubicons -> "open_subicons"
                else -> "speak"
            },
            targetPageId = targetPageId,
            speakTextSl = speech,
            speechText = speech,
            iconSource = IconSource.SYSTEM,
            suggestedIconPath = suggestedIconPath(IconSource.SYSTEM, effectiveImagePath),
            isRootItem = visibleUnderIds.isEmpty(),
            isHiddenUntilParent = false,
            visibleUnderIds = visibleUnderIds,
            canAppearInMultipleParents = true,
            children = children,
            placements = placements,
            protectedPlacement = id in AacFixedTopRow.positions || id in CORE_V2_PROTECTED_MAIN_IDS,
            questionByLanguage = effectiveQuestionByLanguage,
            labelByLanguage = effectiveLabelByLanguage,
            speechTextByLanguage = effectiveSpeechTextByLanguage,
            addsToSentence = addsToSentence,
            speaksImmediately = !opensSubicons,
            opensSubicons = opensSubicons,
            semanticType = semanticTypeFor(meaningType),
            meaningId = meaningId,
            meaningType = meaningType,
            meaningGroup = meaningGroup,
            fixedTopRowPosition = AacFixedTopRow.positions[id],
            semanticTags = semanticTags,
            searchKeywordsByLanguage = mapOf("sl" to semanticTags),
            priority = START_PRIORITY + STARTER_IDS.indexOf(id).takeIf { it >= 0 }.orZero()
        )
    }

    private fun safeStarterSystemIconPath(
        id: String,
        meaningType: String,
        meaningGroup: String,
        imagePath: String,
        iconSource: IconSource
    ): String {
        val normalizedPath = imagePath.trim().replace('\\', '/').removePrefix("/")
        AacAuditedIcons.defaultPaths[id]?.let { return it }
        if (iconSource == IconSource.SYSTEM && normalizedPath in SAFE_SYSTEM_ICON_PATHS) {
            return normalizedPath
        }
        return SYSTEM_ICON_BY_STARTER_ID[id]
            ?: SYSTEM_ICON_BY_MEANING_GROUP[meaningGroup.trim().lowercase()]
            ?: SYSTEM_ICON_BY_MEANING_TYPE[meaningType.trim().uppercase()]
            ?: "system/other.png"
    }

    private val SAFE_SYSTEM_ICON_PATHS = setOf(
        "system/aac_please_more.png",
        "system/aac_please_cigarettes.png",
        "system/aac_please_buy_cigarettes.png",
        "system/aac_please_blanket.png",
        "system/aac_please_blanket_laundry.png",
        "system/aac_please_blanket_bed.png",
        "system/aac_wc_pee.png",
        "system/aac_wc_poop.png",
        "system/review_diaper_da07c79b.png",
        "system/daily_feeling_798.png",
        "system/daily_care_798.png",
        "system/daily_health_798.png",
        "system/daily_shop_798.png",
        "system/daily_family_group_798.png",
        "system/daily_friends_group_798.png",
        "system/daily_call_798.png",
        "system/daily_i_want_798.png",
        "system/daily_place_group_798.png",
        "system/daily_dont_understand_798.png",
        "system/come_to_me.png",
        "system/dont_understand.png",
        "system/help.png",
        "system/home.png",
        "system/hungry.png",
        "system/miss_someone.png",
        "system/need.png",
        "system/no.png",
        "system/other.png",
        "system/pain.png",
        "system/people.png",
        "system/please.png",
        "system/problem.png",
        "system/real_world.png",
        "system/repeat.png",
        "system/rest.png",
        "system/slower.png",
        "system/sorry.png",
        "system/thank_you.png",
        "system/thirsty.png",
        "system/tired.png",
        "system/wait.png",
        "system/wc.png",
        "system/what.png",
        "system/when.png",
        "system/where.png",
        "system/yes.png"
    ).plus(AacReviewedIcons.paths.values)

    private val SYSTEM_ICON_BY_STARTER_ID = mapOf(
        "place_group" to "system/daily_place_group_798.png",
        "i_want" to "system/daily_i_want_798.png",
        "friends_group" to "system/daily_friends_group_798.png",
        "family_group" to "system/daily_family_group_798.png",
        "vest" to "system/vest.png",
        "choose_myself" to "system/choose_myself.png",
        "show_you" to "system/show_you.png",
        "not_here" to "system/not_here.png",
        "not_this" to "system/not_this.png",

        "help_washing" to "system/aac_toilet_washing.png",
        "help_showering" to "system/aac_toilet_shower.png",
        "help_dressing" to "system/aac_toilet_dressing.png",
        "noticed_blood" to "system/aac_toilet_blood.png",
        "nurse_help" to "system/aac_nurse.png",
        "wc_help" to "system/aac_help.png",
        "wc_now" to "system/aac_now.png",
        "wc_soon" to "system/aac_soon.png",
        "wc_wet" to "system/aac_wc_wet.png",
        "wc_dirty" to "system/aac_wc_dirty.png",
        "wc_wet_and_dirty" to "system/aac_wc_both.png",
        "water" to "system/aac_drink_water.png",
        "tea" to "system/aac_drink_tea.png",
        "coffee" to "system/aac_drink_coffee.png",
        "juice" to "system/aac_drink_juice.png",
        "sparkling_drink" to "system/drink_sparkling_category.png",
        "milk_drinks" to "system/aac_drink_milk.png",
        "drink_fanta" to "system/aac_drink_fanta.png",
        "drink_coca_cola" to "system/drink_coca_cola.png",
        "drink_pepsi" to "system/aac_drink_pepsi.png",
        "drink_radenska" to "system/aac_drink_radenska.png",
        "radenska" to "system/aac_drink_radenska.png",
        "non_sparkling_water" to "system/aac_drink_still_water.png",
        "mineral_water" to "system/aac_drink_sparkling_water.png",
        "cold_water" to "system/aac_drink_cold_water.png",
        "flavored_water" to "system/drink_flavored_water.png",
        "orange_juice" to "system/aac_drink_juice.png",
        "apple_juice" to "system/aac_drink_juice.png",
        "blueberry_juice" to "system/aac_drink_juice.png",
        "strawberry_juice" to "system/aac_drink_juice.png",
        "cedevita" to "system/aac_drink_juice.png",
        "coffee_plain" to "system/coffee_black.png",
        "coffee_milk" to "system/coffee_milk.png",
        "coffee_no_sugar" to "system/coffee_no_sugar.png",
        "tea_chamomile" to "system/tea_chamomile.png",
        "tea_chamomile_lemon" to "system/tea_add_lemon.png",
        "tea_chamomile_honey" to "system/tea_add_honey.png",
        "tea_chamomile_honey_lemon" to "system/tea_add_lemon_honey.png",
        "tea_fruit" to "system/tea_fruit.png",
        "tea_fruit_lemon" to "system/tea_add_lemon.png",
        "tea_fruit_honey" to "system/tea_add_honey.png",
        "tea_fruit_honey_lemon" to "system/tea_add_lemon_honey.png",
        "tea_green" to "system/tea_green.png",
        "tea_green_lemon" to "system/tea_add_lemon.png",
        "tea_green_honey" to "system/tea_add_honey.png",
        "tea_green_honey_lemon" to "system/tea_add_lemon_honey.png",
        "tea_black" to "system/tea_black.png",
        "tea_black_lemon" to "system/tea_add_lemon.png",
        "tea_black_honey" to "system/tea_add_honey.png",
        "tea_black_honey_lemon" to "system/tea_add_lemon_honey.png",
        "tea_mint" to "system/tea_mint.png",
        "tea_mint_lemon" to "system/tea_add_lemon.png",
        "tea_mint_honey" to "system/tea_add_honey.png",
        "tea_mint_honey_lemon" to "system/tea_add_lemon_honey.png",
        "tea_rosehip_lemon" to "system/tea_add_lemon.png",
        "tea_rosehip_honey" to "system/tea_add_honey.png",
        "tea_rosehip_honey_lemon" to "system/tea_add_lemon_honey.png",
        "soup" to "system/food_soup.png",
        "bread" to "system/food_bread.png",
        "fruit" to "system/food_fruit.png",
        "meat" to "system/food_meat.png",
        "potato" to "system/food_potato.png",
        "rice" to "system/food_rice.png",
        "ice_cream" to "system/snack_ice_cream.png",
        "food_yogurt" to "system/food_yogurt.png",
        "food_banana" to "system/food_banana.png",
        "food_apple" to "system/food_apple.png",
        "food_lunch" to "system/food_main_dish.png",
        "food_dinner" to "system/food_main_dish.png",
        "hungry_main_dish" to "system/food_main_dish.png",
        "hungry_snack" to "system/food_snack.png",
        "hungry_fast_food" to "system/food_fast_food.png",
        "hungry_soup" to "system/food_soup.png",
        "hungry_beef_soup" to "system/food_beef_soup.png",
        "hungry_chicken_soup" to "system/food_chicken_soup.png",
        "hungry_meat" to "system/food_meat.png",
        "hungry_side_dishes" to "system/food_sides.png",
        "hungry_fruit" to "system/food_fruit.png",
        "hungry_dessert" to "system/food_dessert.png",
        "hungry_potato" to "system/food_potato.png",
        "hungry_chicken" to "system/food_chicken.png",
        "hungry_fish" to "system/food_fish.png",
        "hungry_pasta" to "system/food_pasta.png",
        "hungry_rice" to "system/food_rice.png",
        "hungry_vegetables" to "system/food_vegetables.png",
        "hungry_yogurt" to "system/food_yogurt.png",
        "hungry_apple" to "system/food_apple.png",
        "hungry_pear" to "system/food_pear.png",
        "hungry_banana" to "system/food_banana.png",
        "hungry_grapes" to "system/food_grapes.png",
        "hungry_blueberries" to "system/food_blueberries.png",
        "hungry_strawberries" to "system/food_strawberry.png",
        "hungry_kiwi" to "system/food_kiwi.png",
        "hungry_mashed_potato" to "system/food_mashed_potato.png",
        "hungry_ice_cream" to "system/food_icecream.png",
        "hungry_cake" to "system/food_cake.png",
        "hungry_cookies" to "system/snack_cookies.png",
        "hungry_hamburger" to "system/food_hamburger.png",
        "hungry_pizza" to "system/food_pizza.png",
        "hungry_doughnut" to "system/food_donut.png",
        "hungry_pancakes" to "system/food_pancakes.png",
        "back" to "system/aac_pain_back.png",
        "belly" to "system/aac_pain_belly.png",
        "chest" to "system/aac_pain_chest.png",
        "head" to "system/aac_pain_head.png",
        "left_arm" to "system/aac_pain_left_arm.png",
        "right_arm" to "system/aac_pain_right_arm.png",
        "left_leg" to "system/aac_pain_left_leg.png",
        "right_leg" to "system/aac_pain_right_leg.png",
        "back_upper" to "system/pain_back_upper.png",
        "back_middle" to "system/pain_back_middle.png",
        "back_lower" to "system/pain_back_lower.png",
        "belly_left" to "system/body_belly.png",
        "belly_right" to "system/body_belly.png",
        "belly_upper" to "system/body_belly.png",
        "belly_lower" to "system/body_belly.png",
        "arm_shoulder" to "system/aac_pain_shoulder.png",
        "arm_upper" to "system/pain_upper_arm.png",
        "arm_elbow" to "system/aac_pain_elbow.png",
        "arm_forearm" to "system/pain_forearm.png",
        "arm_wrist" to "system/aac_pain_wrist.png",
        "arm_palm" to "system/aac_pain_palm.png",
        "arm_fingers" to "system/pain_hand_fingers.png",
        "leg_hip" to "system/aac_pain_hip.png",
        "leg_thigh" to "system/pain_thigh.png",
        "leg_knee" to "system/aac_pain_knee.png",
        "leg_shin" to "system/pain_shin.png",
        "leg_ankle" to "system/aac_pain_ankle.png",
        "leg_foot" to "system/aac_pain_foot.png",
        "leg_toes" to "system/pain_toes.png",
        "pain_light" to "system/aac_pain_light.png",
        "pain_medium" to "system/aac_pain_medium.png",
        "pain_strong" to "system/aac_pain_strong.png",
        "pain_very_strong" to "system/aac_pain_very_strong.png",
        "good" to "system/feeling_good.png",
        "bad" to "system/feeling_bad.png",
        "happy" to "system/feeling_happy.png",
        "sad" to "system/feeling_sad.png",
        "afraid" to "system/feeling_afraid.png",
        "cold" to "system/feeling_cold.png",
        "cold_feeling" to "system/feeling_cold.png",
        "hot" to "system/feeling_hot.png",
        "hot_feeling" to "system/feeling_hot.png",
        "peace" to "system/feeling_calm.png",
        "call" to "system/daily_call_798.png",
        "come_to_me" to "system/come_to_me.png",
        "contact_call" to "system/come_to_me.png",
        "cannot" to "system/cannot.png",
        "cold_hot" to "system/cold_hot.png",
        "dont_understand" to "system/daily_dont_understand_798.png",
        "no_understand" to "system/dont_understand.png",
        "feeling" to "system/daily_feeling_798.png",
        "care" to "system/daily_care_798.png",
        "health" to "system/daily_health_798.png",
        "dressing" to "system/care_dress.png",
        "dressing_help" to "system/care_change_clothes.png",
        "turn_me" to "system/care_turn_bed.png",
        "body_position" to "system/care_turn_bed.png",
        "change_position" to "system/care_transfer.png",
        "washing_help" to "system/care_wash.png",
        "diaper" to "system/care_diaper.png",
        "medicine" to "system/care_medicine.png",
        "doctor" to "system/person_doctor_v2.png",
        "nurse" to "system/person_nurse_v2.png",
        "therapy" to "system/place_therapy.png",
        "wheelchair" to "system/transport_wheelchair.png",
        "bed" to "system/place_bed.png",
        "room" to "system/place_room.png",
        "balcony" to "system/place_balcony.png",
        "courtyard" to "system/place_yard.png",
        "bathroom" to "system/place_bathroom.png",
        "shop" to "system/daily_shop_798.png",
        "vending_drinks" to "system/place_vending_machine.png",
        "vending_coffee_tea" to "system/place_vending_machine.png",
        "help" to "system/help.png",
        "home" to "system/home.png",
        "hungry" to "system/hungry.png",
        "food" to "system/hungry.png",
        "miss_someone" to "system/miss_someone.png",
        "miss_you" to "system/miss_someone.png",
        "need" to "system/need.png",
        "no" to "system/no.png",
        "other" to "system/other.png",
        "pain" to "system/pain.png",
        "people" to "system/people.png",
        "person_other" to "system/people.png",
        "please" to "system/please.png",
        "problem" to "system/problem.png",
        "real_world" to "system/real_world.png",
        "repeat" to "system/repeat.png",
        "repeat_question" to "system/repeat.png",
        "repeat_last_sentence" to "system/repeat.png",
        "repeat_slower" to "system/repeat.png",
        "rest" to "system/feeling_rest.png",
        "need_rest" to "system/feeling_rest.png",
        "slower" to "system/slower.png",
        "slower_little" to "system/slower.png",
        "slower_much" to "system/slower.png",
        "sorry" to "system/sorry.png",
        "thank_you" to "system/thank_you.png",
        "thirsty" to "system/thirsty.png",
        "drink_water" to "system/thirsty.png",
        "tired" to "system/feeling_tired.png",
        "sleepy" to "system/feeling_sleepy.png",
        "wc" to "system/wc.png",
        "toilet" to "system/wc.png",
        "what_root" to "system/what.png",
        "where_root" to "system/where.png",
        "when_root" to "system/when.png",
        "yes" to "system/yes.png"
    ).plus(AacReviewedIcons.paths)

    private val SYSTEM_ICON_BY_MEANING_GROUP = mapOf(
        "care" to "system/help.png",
        "core" to "system/other.png",
        "drink" to "system/thirsty.png",
        "environment" to "system/home.png",
        "feeling" to "system/tired.png",
        "food" to "system/hungry.png",
        "health" to "system/problem.png",
        "mobility" to "system/help.png",
        "need" to "system/need.png",
        "pain" to "system/pain.png",
        "patient_profile" to "system/people.png",
        "people" to "system/people.png",
        "place" to "system/where.png",
        "problem" to "system/problem.png",
        "question" to "system/what.png",
        "scenario" to "system/real_world.png",
        "social" to "system/people.png",
        "time" to "system/when.png",
        "wc" to "system/wc.png"
    )

    private val SYSTEM_ICON_BY_MEANING_TYPE = mapOf(
        "ACTION" to "system/other.png",
        "ACTIVITY" to "system/other.png",
        "CONFIRMATION" to "system/yes.png",
        "CORE_ACTION" to "system/other.png",
        "DRINK" to "system/thirsty.png",
        "ENVIRONMENT" to "system/home.png",
        "FEELING" to "system/tired.png",
        "FOOD" to "system/hungry.png",
        "HELPER" to "system/help.png",
        "MODIFIER" to "system/other.png",
        "NEED" to "system/need.png",
        "PAIN" to "system/pain.png",
        "PEOPLE" to "system/people.png",
        "PLACE" to "system/where.png",
        "PROBLEM" to "system/problem.png",
        "QUESTION" to "system/what.png",
        "SCENARIO" to "system/real_world.png",
        "STATE" to "system/other.png",
        "TIME" to "system/when.png"
    )

    private fun semanticTypeFor(meaningType: String): AacSemanticType {
        return when (meaningType.trim().uppercase()) {
            "STATE", "FEELING", "CONFIRMATION" -> AacSemanticType.STATE
            "ACTION", "CORE_ACTION", "QUESTION", "SCENARIO" -> AacSemanticType.ACTION
            "MODIFIER" -> AacSemanticType.MODIFIER
            "PEOPLE" -> AacSemanticType.PERSON
            "PLACE" -> AacSemanticType.LOCATION
            "TIME" -> AacSemanticType.TIME
            "PROBLEM", "PAIN" -> AacSemanticType.PROBLEM
            "HELPER" -> AacSemanticType.HELPER
            "BODY_PART" -> AacSemanticType.BODY_PART
            "DRINK" -> AacSemanticType.DRINK
            "FOOD" -> AacSemanticType.FOOD
            else -> AacSemanticType.CATEGORY
        }
    }

    private fun suggestedIconPath(iconSource: IconSource, imagePath: String): String? {
        val normalizedPath = imagePath.trim().replace('\\', '/').removePrefix("/")
        if (normalizedPath.isBlank()) return null
        return if (normalizedPath.startsWith("NovaRehab/icons/", ignoreCase = true)) {
            normalizedPath
        } else {
            "NovaRehab/icons/$normalizedPath"
        }
    }

    private fun pageOne(position: Int): List<AacPlacement> {
        return listOf(AacPlacement(pageId = "page_1", position5x5 = position))
    }

    private fun pageTwo(position: Int): List<AacPlacement> {
        return listOf(AacPlacement(pageId = "page_2", position5x5 = position))
    }

    private fun pageThree(position: Int): List<AacPlacement> {
        return listOf(AacPlacement(pageId = "page_3", position5x5 = position))
    }

    private fun pageFour(position: Int): List<AacPlacement> {
        return listOf(AacPlacement(pageId = "page_4", position5x5 = position))
    }

    private fun painSideStrengthAndTimeChildren(): List<String> {
        return listOf(
            "pain_left",
            "pain_right",
            "pain_both",
            "pain_light",
            "pain_medium",
            "pain_strong",
            "pain_since_today",
            "pain_since_yesterday",
            "pain_since_morning",
            "pain_since_evening"
        )
    }

    private fun painRootChildren(): List<String> {
        return listOf(
            "head",
            "left_arm",
            "right_arm",
            "left_leg",
            "right_leg",
            "back",
            "belly",
            "chest",
            "eye",
            "ear",
            "nose",
            "mouth",
            "tooth",
            "neck"
        )
    }

    private fun painArmDetailChildren(): List<String> {
        return listOf(
            "arm_shoulder",
            "arm_upper",
            "arm_elbow",
            "arm_forearm",
            "arm_wrist",
            "arm_palm",
            "arm_fingers"
        )
    }

    private fun painLegDetailChildren(): List<String> {
        return listOf(
            "leg_hip",
            "leg_thigh",
            "leg_knee",
            "leg_shin",
            "leg_ankle",
            "leg_foot",
            "leg_toes"
        )
    }

    private fun painBackDetailChildren(): List<String> {
        return listOf(
            "back_upper",
            "back_middle",
            "back_lower"
        )
    }

    private fun painBellyDetailChildren(): List<String> {
        return listOf(
            "belly_left",
            "belly_right",
            "belly_upper",
            "belly_lower"
        )
    }

    private fun painEyeSideChildren(): List<String> {
        return listOf("eye_left", "eye_right", "eye_both")
    }

    private fun painEarSideChildren(): List<String> {
        return listOf("ear_left", "ear_right", "ear_both")
    }

    private fun painToothPartChildren(): List<String> {
        return listOf("tooth_left", "tooth_right", "tooth_upper", "tooth_lower")
    }

    private fun painStrengthChildren(): List<String> {
        return listOf(
            "pain_light",
            "pain_medium",
            "pain_strong",
            "pain_very_strong"
        )
    }

    private fun painStrengthAndTimeChildren(): List<String> {
        return listOf(
            "pain_light",
            "pain_medium",
            "pain_strong",
            "pain_since_today",
            "pain_since_yesterday",
            "pain_since_morning",
            "pain_since_evening"
        )
    }

    private fun painTimeChildren(): List<String> {
        return listOf(
            "pain_since_today",
            "pain_since_yesterday",
            "pain_since_morning",
            "pain_since_evening",
            "pain_since_long"
        )
    }

    private fun drinkRootChildren(): List<String> {
        return listOf(
            "water",
            "tea",
            "coffee",
            "juice",
            "sparkling_drink",
            "milk_drinks"
        )
    }

    private fun waterDrinkChildren(): List<String> {
        return listOf(
            "non_sparkling_water",
            "flavored_water",
            "mineral_water",
            "cold_water"
        )
    }

    private fun teaDrinkChildren(): List<String> {
        return listOf(
            "tea_chamomile",
            "tea_fruit",
            "tea_green",
            "tea_black",
            "tea_mint",
            "tea_rosehip"
        )
    }

    private fun teaAddonChildren(teaId: String): List<String> {
        return listOf(
            "${teaId}_lemon",
            "${teaId}_honey",
            "${teaId}_honey_lemon"
        )
    }

    private fun coffeeDrinkChildren(): List<String> {
        return listOf(
            "coffee_plain",
            "coffee_milk",
            "coffee_no_sugar"
        )
    }

    private fun juiceDrinkChildren(): List<String> {
        return listOf(
            "orange_juice",
            "apple_juice",
            "blueberry_juice",
            "strawberry_juice",
            "cedevita"
        )
    }

    private fun sparklingDrinkChildren(): List<String> {
        return listOf(
            "drink_fanta",
            "drink_coca_cola",
            "drink_pepsi",
            "radenska"
        )
    }

    private fun milkDrinkChildren(): List<String> {
        return listOf(
            "drink_yogurt",
            "cocoa_drink",
            "drink_milk",
            "chocolate_milk"
        )
    }

    private fun hungryRootChildren(): List<String> {
        return listOf("hungry_main_dish", "hungry_snack", "hungry_fast_food", "hungry_fruit", "hungry_dessert")
    }

    private fun hungryMainDishChildren(): List<String> {
        return listOf("hungry_soup", "hungry_meat", "hungry_side_dishes")
    }

    private fun hungrySoupChildren(): List<String> {
        return listOf("hungry_beef_soup", "hungry_chicken_soup", "hungry_vegetable_soup")
    }

    private fun hungryMeatChildren(): List<String> {
        return listOf("hungry_pork", "hungry_chicken", "hungry_beef", "hungry_veal", "hungry_lamb", "hungry_kid_goat", "hungry_fish")
    }

    private fun hungrySideDishChildren(): List<String> {
        return listOf("hungry_potato", "hungry_pasta", "hungry_rice", "hungry_vegetables")
    }

    private fun hungryPotatoChildren(): List<String> {
        return listOf("hungry_roasted_potato", "hungry_fries", "hungry_mashed_potato")
    }

    private fun hungrySnackChildren(): List<String> {
        return listOf("hungry_yogurt", "hungry_fruit_yogurt", "hungry_chips", "hungry_crackers")
    }

    private fun hungryFastFoodChildren(): List<String> {
        return listOf("hungry_hamburger", "hungry_cevapcici", "hungry_pleskavica", "hungry_hotdog", "hungry_pizza", "hungry_burek", "hungry_toast", "hungry_pancakes")
    }

    private fun hungryFruitChildren(): List<String> {
        return listOf("hungry_apple", "hungry_pear", "hungry_banana", "hungry_grapes", "hungry_blueberries", "hungry_strawberries", "hungry_kiwi")
    }

    private fun hungryDessertChildren(): List<String> {
        return listOf("hungry_ice_cream", "hungry_cake", "hungry_cookies", "hungry_doughnut", "hungry_kremsnita")
    }

    private fun Int?.orZero(): Int = this ?: 0

    private const val START_PRIORITY = 100
    private val CORE_V2_PROTECTED_MAIN_IDS = setOf(
        "wc",
        "pain",
        "thirsty",
        "hungry",
        "tired",
        "i_want",
        "need",
        "people",
        "family_group",
        "friends_group",
        "acquaintances_group",
        "miss_someone",
        "call",
        "feeling",
        "place_group",
        "care",
        "health",
        "dont_want",
        "please",
        "wait",
        "repeat",
        "pogovor",
        "activity_group"
    )
    private val STARTER_IDS = listOf(
        "no", "yes", "dont_understand", "thank_you", "sorry", "help", "wait", "repeat", "repeat_question", "repeat_last_sentence", "repeat_slower",
        "slower", "slower_little", "slower_much", "understand",
        "people", "need", "problem", "what_root", "where_root", "when_root", "home", "other", "real_world", "cannot", "cold_hot",
        "family_group", "friends_group", "acquaintances_group", "call", "message", "miss_someone",
        "about_me", "stroke_info", "speech_difficulty", "i_understand", "speak_slowly", "give_me_time", "be_patient",
        "thirsty", "hungry", "pain", "wc", "tired", "what_do", "what_is_this", "what_is_happening", "what_next", "what_did_i_say",
        "activity_group", "music", "tv", "environment_group", "turn_on_tv", "turn_off_tv", "turn_on_light", "turn_off_light", "open_window", "close_window", "walk", "visit",
        "animals", "dog", "cat", "bird", "fish", "horse", "rabbit",
        "where_go", "where_zana", "where_dusan", "where_are_we", "where_phone", "where_wheelchair",
        "place_group", "room", "terrace", "balcony", "courtyard", "go_outside_with_wheelchair", "go_inside", "bathroom", "dining_room", "outside", "inside",
        "miss_little", "miss_very",
        "dressing", "position", "i_want", "cigarette", "smoking", "lighter", "ashtray", "dont_want",
        "rest", "drink", "food", "feeling", "care", "health", "emergency", "urgent_help", "feel_bad", "cannot_breathe", "chest_pain", "call_doctor", "call_nurse",
        "sister_zana", "grandfather_sergej", "julija", "oksana", "inna",
        "dusan", "franc", "miss_you", "love_you", "sorry", "please",
        "socialno", "dober_dan", "dobro_jutro", "dober_vecer", "lahko_noc", "prosim", "oprosti_social", "v_redu_je", "rada_te_imam", "pogresam_te",
        "pogovor", "govori_pocasneje", "ponovi", "pocakaj", "nisem_koncala", "dajte_mi_cas", "napisi_mi", "pokazi_mi",
        "call_me", "when_come", "when_go", "when_therapy", "when_home", "when_eat",
        "time_group", "today", "tomorrow", "yesterday", "now", "morning", "afternoon", "evening", "night",
        "come_to_me", "look_at_me", "turn_me", "turn_left", "turn_right", "turn_back", "turn_side", "fix_me",
        "cannot_speak", "cannot_stand", "cannot_drink", "cannot_eat", "cannot_move", "cannot_understand", "happy",
        "sad", "contact_message", "contact_call", "cancel_call", "contact_help", "back_to_main", "person_see", "person_come", "later",
        "person_dusan", "person_zana", "person_sergej", "person_julija", "person_oksana", "person_inna",
        "person_franc", "person_other", "person_where_is", "person_tell", "friend_1", "friend_2", "friend_3",
        "water", "tea", "coffee", "juice", "sparkling_drink", "milk_drinks",
        "non_sparkling_water", "flavored_water", "mineral_water", "cold_water",
        "tea_chamomile", "tea_chamomile_lemon", "tea_chamomile_honey", "tea_chamomile_honey_lemon",
        "tea_fruit", "tea_fruit_lemon", "tea_fruit_honey", "tea_fruit_honey_lemon",
        "tea_green", "tea_green_lemon", "tea_green_honey", "tea_green_honey_lemon",
        "tea_black", "tea_black_lemon", "tea_black_honey", "tea_black_honey_lemon",
        "tea_mint", "tea_mint_lemon", "tea_mint_honey", "tea_mint_honey_lemon",
        "tea_rosehip", "tea_rosehip_lemon", "tea_rosehip_honey", "tea_rosehip_honey_lemon",
        "coffee_plain", "coffee_milk", "coffee_no_sugar",
        "orange_juice", "apple_juice", "blueberry_juice", "strawberry_juice", "cedevita",
        "drink_fanta", "drink_coca_cola", "drink_pepsi", "radenska",
        "drink_yogurt", "cocoa_drink", "drink_milk", "chocolate_milk",
        "drink_warm", "drink_cold", "drink_small", "drink_more", "drink_no_additive", "coffee_white", "coffee_cappuccino",
        "hungry_main_dish", "hungry_snack", "hungry_fast_food", "hungry_fruit", "hungry_dessert",
        "hungry_soup", "hungry_meat", "hungry_side_dishes", "hungry_potato",
        "hungry_beef_soup", "hungry_chicken_soup", "hungry_vegetable_soup",
        "hungry_pork", "hungry_chicken", "hungry_beef", "hungry_veal", "hungry_lamb", "hungry_kid_goat", "hungry_fish",
        "hungry_pasta", "hungry_rice", "hungry_vegetables", "hungry_roasted_potato", "hungry_fries", "hungry_mashed_potato",
        "hungry_yogurt", "hungry_fruit_yogurt", "hungry_chips", "hungry_crackers",
        "hungry_hamburger", "hungry_cevapcici", "hungry_pleskavica", "hungry_hotdog", "hungry_pizza", "hungry_burek", "hungry_toast", "hungry_pancakes",
        "hungry_apple", "hungry_pear", "hungry_banana", "hungry_grapes", "hungry_blueberries", "hungry_strawberries", "hungry_kiwi",
        "hungry_ice_cream", "hungry_cake", "hungry_cookies", "hungry_doughnut", "hungry_kremsnita",
        "soup", "bread", "fruit", "ice_cream", "potato", "rice", "meat", "sweet", "other_food", "food_yogurt", "food_banana",
        "food_apple", "food_lunch", "food_dinner", "food_little", "food_more", "food_enough", "food_later",
        "head", "arm", "leg", "back", "belly", "chest", "throat", "pain_left", "pain_right", "pain_both", "left_side", "right_side", "other_body",
        "pain_light", "pain_medium", "pain_strong", "pain_very", "pain_very_strong", "pain_now", "pain_today", "pain_many_days", "pain_since_today", "pain_since_yesterday", "pain_since_morning", "pain_since_evening",
        "water_detail", "cold_water", "warm_water", "non_sparkling_water", "sparkling_water", "not_thirsty",
        "not_hungry", "diaper", "wc_wet", "wc_dirty", "wc_wet_and_dirty", "nurse_help", "help_dressing", "help_washing", "help_showering", "noticed_blood", "wc_now", "wc_soon", "wc_help", "wc_diaper_change", "wc_burning", "wc_pain", "wc_itching", "wc_blood", "wc_please", "wc_very_urgent", "wc_call_nurse", "dressing_help", "washing_help", "body_position", "pillow", "blanket", "change_position", "sit_up", "lie_down", "uncomfortable",
        "clothing", "shirt", "pants", "socks", "shoes", "jacket", "pajamas", "underwear", "hat", "scarf", "gloves", "bed", "movement_pain",
        "pain_area", "good", "bad", "afraid", "dont_know_problem", "angry", "cold", "hot", "peace",
        "daughter", "son", "therapist", "doctor", "nurse", "who_is_coming", "medicine", "therapy",
        "wheelchair", "crutch", "not_safe", "stop_movement", "need_rest", "cold_feeling", "hot_feeling", "sleepy", "fear_falling", "help_to_wc",
        "vending_drinks", "vending_coffee_tea", "shop", "restaurant", "transport", "vending_photo_step_1", "vending_photo_step_2", "move_me",
        "more",
        "vest", "choose_myself", "show_you", "not_here", "not_this"
    )
}
