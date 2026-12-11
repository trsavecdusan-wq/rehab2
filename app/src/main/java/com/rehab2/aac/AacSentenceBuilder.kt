package com.rehab2.aac

import java.util.Locale

object AacSentenceBuilder {
    /** Factory grammar never overrides caregiver-authored or explicitly locked content. */
    fun buildFactorySentence(items: List<AacItem>, language: String): String {
        if(items.any { it.userEdited || it.locked || it.translationManualOverride }) return ""
        return buildSentence(items, language)
    }
    private val engines=mutableMapOf<String,Engine>()
    @Synchronized private fun engine(language:String)=engines.getOrPut(language){Engine(language)}
    fun buildSlovenianSentence(items:List<AacItem>):String=buildSentence(items,"sl")
    fun buildSentence(items:List<AacItem>,language:String):String {
        val selected=AacLanguageResolver.normalize(language)
        if(selected !in com.rehab2.settings.L10n.supported())return ""
        return engine(selected).build(items)
    }
    private class Engine(private val language:String) {
    private fun t(key:String,vararg arguments:Pair<String,String>)=com.rehab2.settings.L10n.text(key,language,*arguments)
    fun build(items: List<AacItem>): String {
        if (items.isEmpty()) return ""

        val keys = items.flatMap(::itemKeys).toSet()
        // A terminal food/care shortcut must never turn a rejection into a request.
        // For an unsupported target, retain only the known rejection instead of guessing it.
        if (keys.any { it in DONT_WANT_KEYS }) return buildDontWantSentence(items)

        if (AacWcV1SentenceBuilder.canBuild(items)) {
            AacWcV1SentenceBuilder.buildSentence(items,language).takeIf { it.isNotBlank() }?.let { return it }
        }

        hungryV1TerminalSentence(items)?.let { return it }

        simpleSentence(items)?.let { return it }

        return when {
            items.anyIdIn(PERSON_ACTION_IDS) && items.hasPersonTarget() -> buildPeopleActionSentence(items)
            items.hasId("need") -> buildNeedSentence(items)
            items.hasCareIntent() -> buildCareSentence(items)
            items.hasId("problem") -> buildProblemSentence(items)
            items.hasId("please") -> buildPleaseSentence(items)
            items.hasId("wc") -> buildWcSentence(items)
            keys.any { it in WANT_KEYS } -> buildWantSentence(items)
            keys.any { it in MISS_KEYS } -> buildMissSentence(items)
            keys.any { it in PAIN_KEYS } -> buildPainSentence(items)
            else -> ""
        }
    }

    private fun simpleSentence(items: List<AacItem>): String? {
        if (items.size != 1) return null
        val item = items.first()
        SIMPLE_SENTENCES_BY_ID[item.idKey()]?.let { return it }
        val keys = itemKeys(item).toSet()
        return when {
            keys.any { it in THANK_YOU_KEYS } -> t("content.sentence.d5340cb6ac81")
            keys.any { it in HELP_KEYS } -> t("content.sentence.d704c3ae129b")
            keys.any { it in NO_UNDERSTAND_KEYS } -> t("content.sentence.1f5fdd4533f9")
            keys.any { it in YES_KEYS } -> t("content.sentence.839e2c9e62d3")
            keys.any { it in NO_KEYS } -> t("content.sentence.3c6f057c94b1")
            keys.any { it in TIRED_KEYS } -> t("content.sentence.06fa5263feb7")
            keys.any { it in REST_KEYS } -> t("content.sentence.e0910e3415eb")
            keys.any { it in WC_KEYS } -> t("content.sentence.8c317f3f647f")
            else -> null
        }
    }

    private fun hungryV1TerminalSentence(items: List<AacItem>): String? {
        // TODO: multi-item meal sentence builder in future version.
        return HUNGRY_V1_TERMINAL_SENTENCES[items.lastOrNull()?.idKey()]
    }

    private fun buildPeopleActionSentence(items: List<AacItem>): String {
        val person = items.firstNotNullOfOrNull { item -> PERSON_TARGETS[item.idKey()] } ?: return ""
        return when {
            items.hasId("miss_someone") || items.hasId("miss_you") -> {
                when (items.firstNotNullOfOrNull { item -> MISS_INTENSITIES[item.idKey()] }) {
                    "little" -> t("content.sentence.040224cfbe9c", "p0" to (person.missing))
                    "very" -> t("content.sentence.504287122f2e", "p0" to (person.missing))
                    else -> t("content.sentence.63691703c9bc", "p0" to (person.missing))
                }
            }
            items.hasId("person_see") -> t("content.sentence.b0f63f15a724", "p0" to (person.accusative))
            items.hasId("person_come") -> t("content.sentence.86e2290a7431", "p0" to (person.nominative))
            items.hasId("contact_call") -> t("content.sentence.3336f0ba31a5", "p0" to (person.accusative), "p1" to (personLaterSuffix(items)))
            items.hasId("contact_message") || items.hasId("message") -> t("content.sentence.15b1804179d1", "p0" to (person.dative), "p1" to (personLaterSuffix(items)))
            items.hasId("i_want") || items.hasId("rada_bi") -> t("content.sentence.ffe97069d2fa", "p0" to (person.instrumental))
            items.hasId("person_where_is") -> t("content.sentence.1e69b6aaa4fa", "p0" to (person.nominative))
            items.hasId("come_to_me") -> t("content.sentence.118c68373ffe", "p0" to (person.nominative))
            items.hasId("love_you") -> t("content.sentence.e7dae6932d0d", "p0" to (person.accusative))
            items.hasId("person_tell") -> t("content.sentence.9d40fc22dfce", "p0" to (person.dative))
            else -> ""
        }
    }

    private fun personLaterSuffix(items: List<AacItem>): String {
        return if (items.hasId("later")) t("content.sentence.6cb10e2d3c55") else ""
    }

    private fun buildNeedSentence(items: List<AacItem>): String {
        if (items.hasId("help")) {
            val helpTarget = items.firstNotNullOfOrNull { item -> NEED_HELP_TARGETS[item.idKey()] }
            if (helpTarget != null) return t("content.sentence.bd7b4ecf5952", "p0" to (helpTarget))
        }
        val target = items.firstNotNullOfOrNull { item -> NEED_TARGETS[item.idKey()] } ?: return ""
        return t("content.sentence.0e7d7dd19776", "p0" to (target))
    }

    private fun buildProblemSentence(items: List<AacItem>): String {
        if (items.hasId("cannot")) {
            items.firstNotNullOfOrNull { item -> CANNOT_SENTENCES[item.idKey()] }?.let { return it }
        }
        if (items.hasId("uncomfortable")) {
            items.firstNotNullOfOrNull { item -> UNCOMFORTABLE_SENTENCES[item.idKey()] }?.let { return it }
        }
        if (items.hasId("cold_hot")) {
            items.firstNotNullOfOrNull { item -> TEMPERATURE_SENTENCES[item.idKey()] }?.let { return it }
        }
        return items.firstNotNullOfOrNull { item -> PROBLEM_SENTENCES[item.idKey()] } ?: ""
    }

    private fun buildPleaseSentence(items: List<AacItem>): String {
        if (items.hasId("help")) {
            val helpTarget = items.firstNotNullOfOrNull { item -> PLEASE_HELP_TARGETS[item.idKey()] }
            if (helpTarget != null) return t("content.sentence.2d8b5321b3c4", "p0" to (helpTarget))
        }
        if (items.hasId("repeat")) {
            items.firstNotNullOfOrNull { item -> REPEAT_SENTENCES[item.idKey()] }?.let { return it }
        }
        if (items.hasId("slower")) {
            items.firstNotNullOfOrNull { item -> SLOWER_SENTENCES[item.idKey()] }?.let { return it }
        }
        if (items.hasId("turn_me")) {
            items.firstNotNullOfOrNull { item -> TURN_SENTENCES[item.idKey()] }?.let { return it }
            val direction = items.firstNotNullOfOrNull { item -> TURN_DIRECTIONS[item.idKey()] }
            if (direction != null) return t("content.sentence.1db701d697ac", "p0" to (direction))
        }
        val target = items.firstNotNullOfOrNull { item -> PLEASE_TARGETS[item.idKey()] } ?: return ""
        return t("content.sentence.11aabec270a7", "p0" to (target))
    }

    private fun buildWantSentence(items: List<AacItem>): String {
        if ((items.hasId("i_want") || items.hasId("rada_bi")) && items.hasId("later")) {
            return t("content.sentence.6ed86ac95412")
        }
        buildDrinkDetailSentence(items)?.let { return it }
        buildFoodDetailSentence(items)?.let { return it }

        val targetKey = items.firstNotNullOfOrNull { item ->
            val key = item.idKey()
            if (WANT_TARGETS.containsKey(key) || DRINK_TARGETS.containsKey(key)) key else null
        } ?: return ""
        val drinkModifier = items.firstNotNullOfOrNull { item -> DRINK_MODIFIERS[item.idKey()] }
        DRINK_TARGETS[targetKey]?.let { target ->
            return when (drinkModifier) {
                "cold" -> t("content.sentence.9391947b533a", "p0" to (target.coldPhrase))
                "warm" -> t("content.sentence.9391947b533a", "p0" to (target.warmPhrase))
                "small" -> t("content.sentence.df998befde5a", "p0" to (target.genitive))
                "more" -> t("content.sentence.1341304d25fa", "p0" to (target.genitive))
                else -> t("content.sentence.9391947b533a", "p0" to (target.accusative))
            }
        }
        val target = WANT_TARGETS[targetKey] ?: return ""
        return t("content.sentence.9391947b533a", "p0" to (target))
    }

    private fun buildDrinkDetailSentence(items: List<AacItem>): String? {
        return when {
            items.hasId("cold_water") -> t("content.sentence.6840f07d5496")
            items.hasId("non_sparkling_water") -> t("content.sentence.f8d5c6758fbb")
            items.hasId("mineral_water") -> t("content.sentence.db4944f17e11")
            items.hasId("flavored_water") -> t("content.sentence.5b79c4c52a77")
            items.hasId("radenska") -> t("content.sentence.7b8d9d2a773c")
            items.hasId("orange_juice") -> t("content.sentence.3f97dc820b46")
            items.hasId("apple_juice") -> t("content.sentence.98d35e12466a")
            items.hasId("blueberry_juice") -> t("content.sentence.65c6af642257")
            items.hasId("strawberry_juice") -> t("content.sentence.d56d5d884a87")
            items.hasId("cedevita") -> t("content.sentence.bfd089dd9546")
            items.hasId("tea") && items.hasId("yes") -> t("content.sentence.7287dc03a916")
            items.hasId("tea") && items.hasId("no") -> t("content.sentence.3d832e20bb67")
            items.hasId("tea_large") -> t("content.sentence.7287dc03a916")
            items.hasId("tea_regular") -> t("content.sentence.3d832e20bb67")
            items.hasId("coffee_plain") -> t("content.sentence.ce402bd7e366")
            items.hasId("coffee_white") -> t("content.sentence.110b6fc7f24d")
            items.hasId("coffee_cappuccino") -> t("content.sentence.3868f79b9294")
            items.hasId("drink_fanta") && items.hasId("drink_no_additive") -> t("content.sentence.99488397ae4e")
            else -> null
        }
    }

    private fun buildFoodDetailSentence(items: List<AacItem>): String? {
        if (items.hasId("food_later")) return t("content.sentence.fb1c0eb7c689")
        if (items.hasId("food_enough")) return t("content.sentence.4d70fbcba4b9")

        val targetKey = items.firstNotNullOfOrNull { item ->
            val key = item.idKey()
            if (FOOD_TARGETS.containsKey(key)) key else null
        } ?: return null
        val target = FOOD_TARGETS[targetKey] ?: return null
        val genitive = FOOD_GENITIVE_TARGETS[targetKey] ?: target
        return when {
            items.hasId("food_little") -> t("content.sentence.df998befde5a", "p0" to (genitive))
            items.hasId("food_more") -> t("content.sentence.1341304d25fa", "p0" to (genitive))
            else -> t("content.sentence.9391947b533a", "p0" to (target))
        }
    }

    private fun buildWcSentence(items: List<AacItem>): String {
        return when {
            items.hasId("wc_now") -> t("content.sentence.aa8efffb4191")
            items.hasId("wc_soon") -> t("content.sentence.b9c85f8aa927")
            items.hasId("wc_help") -> t("content.sentence.2c6ffd121c3c")
            items.hasId("dressing_help") -> t("content.sentence.9b51fe2b87ef")
            items.hasId("washing_help") -> t("content.sentence.0398665d0ae3")
            else -> t("content.sentence.8c317f3f647f")
        }
    }

    private fun buildCareSentence(items: List<AacItem>): String {
        return items.firstNotNullOfOrNull { item -> CARE_SENTENCES[item.idKey()] }
            ?: if (items.hasId("care")) t("content.sentence.f63d8c53a3fc") else ""
    }

    private fun buildDontWantSentence(items: List<AacItem>): String {
        val target = items.firstNotNullOfOrNull { item -> DONT_WANT_TARGETS[item.idKey()] }
            ?: return t("content.starter.dont_want.speech")
        return t("content.sentence.083a92547d34", "p0" to (target))
    }

    private fun buildMissSentence(items: List<AacItem>): String {
        val target = items.firstNotNullOfOrNull { item -> MISS_TARGETS[item.idKey()] }
            ?: return ""
        return t("content.sentence.63691703c9bc", "p0" to (target))
    }

    private fun buildPainSentence(items: List<AacItem>): String {
        val bodyKey = items.asReversed().firstNotNullOfOrNull { item ->
            item.idKey().takeIf { key -> key in PAIN_BODY_FORMS || key in PAIN_TARGETS }
        }
        if (bodyKey == null) {
            return if (items.hasId("pain")) t("content.sentence.baab050ca041") else ""
        }
        val side = items.firstNotNullOfOrNull { item -> PAIN_SIDES[item.idKey()] }
        val target = painTargetFor(bodyKey, side)
        val intensity = items.firstNotNullOfOrNull { item -> PAIN_INTENSITIES[item.idKey()] }
        val timePrefix = items.firstNotNullOfOrNull { item -> PAIN_TIME_PREFIXES[item.idKey()] }
        val context = items.firstNotNullOfOrNull { item -> PAIN_CONTEXTS[item.idKey()] }
        val verb = painVerbFor(bodyKey, side)
        if (timePrefix != null && intensity != null) {
            return t("content.sentence.ff5af1943986", "p0" to (timePrefix), "p1" to (painContextPrefix(context)), "p2" to (painIntensityAdverb(intensity)), "p3" to (verb), "p4" to (target))
        }
        if (timePrefix != null) {
            return t("content.sentence.011df3a86754", "p0" to (timePrefix), "p1" to (painContextPrefix(context)), "p2" to (verb), "p3" to (target))
        }
        if (context != null && intensity != null) {
            return t("content.sentence.de4a7a52b4a2", "p0" to (painContextSentencePrefix(context)), "p1" to (painIntensityAdverb(intensity)), "p2" to (verb), "p3" to (target))
        }
        if (context != null) {
            return t("content.sentence.efea413c9500", "p0" to (painContextSentencePrefix(context)), "p1" to (verb), "p2" to (target))
        }
        return when (intensity) {
            "light" -> t("content.sentence.e3822ecbadaa", "p0" to (verb), "p1" to (target))
            "medium" -> t("content.sentence.5b7d1ef69a9e", "p0" to (verb), "p1" to (target))
            "strong" -> t("content.sentence.9ddb5e816530", "p0" to (verb), "p1" to (target))
            "very", "very_strong" -> t("content.sentence.10a5f1554350", "p0" to (verb), "p1" to (target))
            null -> naturalPainBodySentence(bodyKey) ?: t("content.sentence.9acb4062f8e2", "p0" to (painSentenceVerbFor(bodyKey, side)), "p1" to (target))
            else -> t("content.sentence.9acb4062f8e2", "p0" to (painSentenceVerbFor(bodyKey, side)), "p1" to (target))
        }
    }

    private fun naturalPainBodySentence(bodyKey: String): String? {
        return when (bodyKey) {
            "left_arm" -> t("content.sentence.16115ec6c307")
            "right_arm" -> t("content.sentence.ba8e68096393")
            "left_leg" -> t("content.sentence.94971332c3eb")
            "right_leg" -> t("content.sentence.1749a306c78b")
            "arm_palm" -> t("content.sentence.e98fc863fb3a")
            else -> null
        }
    }

    private fun painContextPrefix(context: String?): String {
        return context?.let { "$it " }.orEmpty()
    }

    private fun painContextSentencePrefix(context: String): String {
        return context.replaceFirstChar { it.titlecase(Locale.forLanguageTag(language)) }
    }

    private fun painIntensityAdverb(intensity: String): String {
        return when (intensity) {
            "light" -> t("content.sentence.7d1745355140")
            "medium" -> t("content.sentence.b9d99e1c0b11")
            "strong" -> t("content.sentence.a22329969dc2")
            "very", "very_strong" -> t("content.sentence.3f488cb0aa85")
            else -> ""
        }
    }

    private fun painTargetFor(bodyKey: String, side: String?): String {
        val body = PAIN_BODY_FORMS[bodyKey]
        if (body != null) {
            return when (side) {
                "left" -> body.left ?: body.singular
                "right" -> body.right ?: body.singular
                "both" -> body.both ?: body.singular
                else -> body.singular
            }
        }
        return PAIN_TARGETS[bodyKey].orEmpty()
    }

    private fun painVerbFor(bodyKey: String, side: String?): String {
        val body = PAIN_BODY_FORMS[bodyKey]
        if(body==null)return t("content.sentence.painVerb.$bodyKey.single")
        return t("content.sentence.painVerb.$bodyKey."+if(side=="both"&&body.both!=null)"both" else "single")
    }

    private fun painSentenceVerbFor(bodyKey: String, side: String?): String {
        val both = side == "both" && PAIN_BODY_FORMS[bodyKey]?.both != null
        return t("content.sentence.painVerb.$bodyKey.sentence." + if(both) "both" else "single")
    }

    private fun itemKeys(item: AacItem): List<String> {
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
        )
            // A stable compound ID is a meaning, not just its individual words:
            // splitting dont_want first used to turn a rejection into WANT when SL text was absent.
            .flatMap { value -> listOf(value) + value.split(' ', '_', '-', '/') }
            .map(::normalize)
            .filter { it.isNotBlank() }
    }

    private fun AacItem.idKey(): String = normalize(id)

    private fun List<AacItem>.hasId(id: String): Boolean {
        return any { item -> item.idKey() == id }
    }

    private fun List<AacItem>.anyIdIn(ids: Set<String>): Boolean {
        return any { item -> item.idKey() in ids }
    }

    private fun List<AacItem>.hasPersonTarget(): Boolean {
        return any { item -> item.idKey() in PERSON_TARGETS }
    }

    private fun List<AacItem>.hasCareIntent(): Boolean {
        return any { item -> item.idKey() in CARE_ROOT_IDS || item.idKey() in CARE_SENTENCES }
    }

    private fun normalize(value: String): String {
        return value.trim()
            .lowercase(Locale.ROOT)
            .replace("č", "c").replace("š", "s").replace("ž", "z")
            .replace("ć", "c").replace("đ", "d")
            .replace("ÄŤ", "c")
            .replace("Ĺˇ", "s")
            .replace("Ĺľ", "z")
            .replace("Ä‡", "c")
            .replace("Ä‘", "d")
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }

    private data class DrinkTarget(
        val accusative: String,
        val genitive: String,
        val coldPhrase: String,
        val warmPhrase: String
    )

    private data class PersonTarget(
        val nominative: String,
        val accusative: String,
        val dative: String,
        val instrumental: String,
        val missing: String
    )

    private data class PainBodyForm(
        val singular: String,
        val left: String? = null,
        val right: String? = null,
        val both: String? = null
    )

    private val WANT_KEYS = setOf(
        "i_want",
        "rada",
        "zelim",
        "hocem",
        "rabim",
        "want",
        "need",
        "drink",
        "thirsty",
        "pijaca",
        "zejna",
        "food",
        "hungry",
        "hrana",
        "lacna"
    )
    private val DONT_WANT_KEYS = setOf("dont_want", "nocem", "noÄŤem")
    private val MISS_KEYS = setOf("miss_someone", "miss_you", "pogresam")
    private val PAIN_KEYS = setOf("pain", "pain_area", "boli", "bolecina")
    private val THANK_YOU_KEYS = setOf("thank_you", "hvala")
    private val HELP_KEYS = setOf("help", "pomoc")
    private val NO_UNDERSTAND_KEYS = setOf("no_understand", "dont_understand", "ne_razumem")
    private val YES_KEYS = setOf("yes", "da")
    private val NO_KEYS = setOf("no", "ne")
    private val TIRED_KEYS = setOf("tired", "utrujena")
    private val REST_KEYS = setOf("rest", "pocitek")
    private val WC_KEYS = setOf("wc", "toilet", "stranisce")

    private val PERSON_ACTION_IDS = setOf(
        "miss_someone",
        "miss_you",
        "contact_call",
        "contact_message",
        "message",
        "i_want",
        "rada_bi",
        "person_see",
        "person_come",
        "person_where_is",
        "come_to_me",
        "love_you",
        "person_tell"
    )

    private val PERSON_TARGETS = mapOf(
        "person_dusan" to PersonTarget(t("content.sentence.person.person_dusan.nominative"), t("content.sentence.person.person_dusan.accusative"), t("content.sentence.person.person_dusan.dative"), t("content.sentence.person.person_dusan.instrumental"), t("content.sentence.person.person_dusan.missing")),
        "dusan" to PersonTarget(t("content.sentence.person.dusan.nominative"), t("content.sentence.person.dusan.accusative"), t("content.sentence.person.dusan.dative"), t("content.sentence.person.dusan.instrumental"), t("content.sentence.person.dusan.missing")),
        "person_zana" to PersonTarget(t("content.sentence.person.person_zana.nominative"), t("content.sentence.person.person_zana.accusative"), t("content.sentence.person.person_zana.dative"), t("content.sentence.person.person_zana.instrumental"), t("content.sentence.person.person_zana.missing")),
        "sister_zana" to PersonTarget(t("content.sentence.person.sister_zana.nominative"), t("content.sentence.person.sister_zana.accusative"), t("content.sentence.person.sister_zana.dative"), t("content.sentence.person.sister_zana.instrumental"), t("content.sentence.person.sister_zana.missing")),
        "person_sergej" to PersonTarget(t("content.sentence.person.person_sergej.nominative"), t("content.sentence.person.person_sergej.accusative"), t("content.sentence.person.person_sergej.dative"), t("content.sentence.person.person_sergej.instrumental"), t("content.sentence.person.person_sergej.missing")),
        "grandfather_sergej" to PersonTarget(t("content.sentence.person.grandfather_sergej.nominative"), t("content.sentence.person.grandfather_sergej.accusative"), t("content.sentence.person.grandfather_sergej.dative"), t("content.sentence.person.grandfather_sergej.instrumental"), t("content.sentence.person.grandfather_sergej.missing")),
        "person_julija" to PersonTarget(t("content.sentence.person.person_julija.nominative"), t("content.sentence.person.person_julija.accusative"), t("content.sentence.person.person_julija.dative"), t("content.sentence.person.person_julija.instrumental"), t("content.sentence.person.person_julija.missing")),
        "julija" to PersonTarget(t("content.sentence.person.julija.nominative"), t("content.sentence.person.julija.accusative"), t("content.sentence.person.julija.dative"), t("content.sentence.person.julija.instrumental"), t("content.sentence.person.julija.missing")),
        "person_oksana" to PersonTarget(t("content.sentence.person.person_oksana.nominative"), t("content.sentence.person.person_oksana.accusative"), t("content.sentence.person.person_oksana.dative"), t("content.sentence.person.person_oksana.instrumental"), t("content.sentence.person.person_oksana.missing")),
        "oksana" to PersonTarget(t("content.sentence.person.oksana.nominative"), t("content.sentence.person.oksana.accusative"), t("content.sentence.person.oksana.dative"), t("content.sentence.person.oksana.instrumental"), t("content.sentence.person.oksana.missing")),
        "person_inna" to PersonTarget(t("content.sentence.person.person_inna.nominative"), t("content.sentence.person.person_inna.accusative"), t("content.sentence.person.person_inna.dative"), t("content.sentence.person.person_inna.instrumental"), t("content.sentence.person.person_inna.missing")),
        "inna" to PersonTarget(t("content.sentence.person.inna.nominative"), t("content.sentence.person.inna.accusative"), t("content.sentence.person.inna.dative"), t("content.sentence.person.inna.instrumental"), t("content.sentence.person.inna.missing")),
        "person_franc" to PersonTarget(t("content.sentence.person.person_franc.nominative"), t("content.sentence.person.person_franc.accusative"), t("content.sentence.person.person_franc.dative"), t("content.sentence.person.person_franc.instrumental"), t("content.sentence.person.person_franc.missing")),
        "franc" to PersonTarget(t("content.sentence.person.franc.nominative"), t("content.sentence.person.franc.accusative"), t("content.sentence.person.franc.dative"), t("content.sentence.person.franc.instrumental"), t("content.sentence.person.franc.missing"))
    )

    private val MISS_INTENSITIES = mapOf(
        "miss_little" to "little",
        "miss_very" to "very"
    )

    private val HUNGRY_V1_TERMINAL_SENTENCES = mapOf(
        "hungry_beef_soup" to t("content.sentence.25e3784473e8"),
        "hungry_chicken_soup" to t("content.sentence.6760fa84981a"),
        "hungry_vegetable_soup" to t("content.sentence.a68ec4ba14d1"),
        "hungry_pork" to t("content.sentence.19ead5d8ba75"),
        "hungry_chicken" to t("content.sentence.254420e267f5"),
        "hungry_beef" to t("content.sentence.bb4796819c0c"),
        "hungry_veal" to t("content.sentence.5c90314cba3b"),
        "hungry_lamb" to t("content.sentence.cf22d4dff52d"),
        "hungry_kid_goat" to t("content.sentence.2c698b25db3b"),
        "hungry_fish" to t("content.sentence.22f46fbb3fd7"),
        "hungry_pasta" to t("content.sentence.94088279ad42"),
        "hungry_rice" to t("content.sentence.960e1981fd41"),
        "hungry_vegetables" to t("content.sentence.dfce02827459"),
        "hungry_roasted_potato" to t("content.sentence.3ef23283ca3c"),
        "hungry_fries" to t("content.sentence.b7a533f6f2ac"),
        "hungry_mashed_potato" to t("content.sentence.bdae31cdf5b5"),
        "hungry_yogurt" to t("content.sentence.003e0b840f64"),
        "hungry_fruit_yogurt" to t("content.sentence.4b48507e3173"),
        "hungry_chips" to t("content.sentence.2b81444d483b"),
        "hungry_crackers" to t("content.sentence.229f3114fbd1"),
        "hungry_hamburger" to t("content.sentence.64a9285ede6c"),
        "hungry_cevapcici" to t("content.sentence.c4764a08222b"),
        "hungry_pleskavica" to t("content.sentence.efcd1db736c6"),
        "hungry_hotdog" to t("content.sentence.e2e43f24e198"),
        "hungry_pizza" to t("content.sentence.d71399dc29b6"),
        "hungry_burek" to t("content.sentence.1bd3b1350e0a"),
        "hungry_toast" to t("content.sentence.f0fdf6625d37"),
        "hungry_pancakes" to t("content.sentence.e952655f6e1e"),
        "hungry_apple" to t("content.sentence.555193eba9e7"),
        "hungry_pear" to t("content.sentence.decf2877c43e"),
        "hungry_banana" to t("content.sentence.11953359c559"),
        "hungry_grapes" to t("content.sentence.e10e6cba034e"),
        "hungry_blueberries" to t("content.sentence.fcf9d01fda91"),
        "hungry_strawberries" to t("content.sentence.bdbe7f75f909"),
        "hungry_kiwi" to t("content.sentence.24a526291b2c"),
        "hungry_ice_cream" to t("content.sentence.c1e97bf5dbb7"),
        "hungry_cake" to t("content.sentence.7cac54846db2"),
        "hungry_cookies" to t("content.sentence.5eeadfb932d5"),
        "hungry_doughnut" to t("content.sentence.f8594b82a776"),
        "hungry_kremsnita" to t("content.sentence.af21f89b18e1")
    )

    private val NEED_TARGETS = mapOf(
        "help" to t("content.sentence.need.help"),
        "water" to t("content.sentence.need.water"),
        "food" to t("content.sentence.need.food"),
        "wc" to t("content.sentence.need.wc"),
        "blanket" to t("content.sentence.need.blanket"),
        "wheelchair" to t("content.sentence.need.wheelchair"),
        "crutch" to t("content.sentence.need.crutch"),
        "doctor" to t("content.sentence.need.doctor"),
        "nurse" to t("content.sentence.need.nurse"),
        "therapy" to t("content.sentence.need.therapy")
    )

    private val NEED_HELP_TARGETS = mapOf(
        "wc" to t("content.sentence.fc233d527d22"),
        "help_drinking" to t("content.sentence.2d4953b48347"),
        "help_feeding" to t("content.sentence.f77e369f8799"),
        "dressing" to t("content.sentence.d0e9dbeae71e"),
        "dressing_help" to t("content.sentence.d0e9dbeae71e"),
        "washing_help" to t("content.sentence.dd19ba80e0da"),
        "position" to t("content.sentence.3e80bbc156ca"),
        "body_position" to t("content.sentence.3e80bbc156ca"),
        "bed" to t("content.sentence.e745270ab589"),
        "water" to t("content.sentence.3968fd844db5"),
        "food" to t("content.sentence.032d3380462d")
    )

    private val PROBLEM_SENTENCES = mapOf(
        "pain" to t("content.sentence.baab050ca041"),
        "cannot" to t("content.sentence.4eb82ee0a167"),
        "cold" to t("content.sentence.834d4e93fecb"),
        "hot" to t("content.sentence.99ebd4944d1a"),
        "afraid" to t("content.sentence.a587dd7e836b"),
        "bad" to t("content.sentence.25f0fc698b98"),
        "uncomfortable" to t("content.sentence.e70a3ab89a3f"),
        "dont_know_problem" to t("content.sentence.afbfc3e870c3")
    )

    private val CANNOT_SENTENCES = mapOf(
        "cannot_speak" to t("content.sentence.6529f53db7b1"),
        "cannot_stand" to t("content.sentence.aea65200a62c"),
        "cannot_drink" to t("content.sentence.5a549ed0fcfa"),
        "cannot_eat" to t("content.sentence.0dc9a28b4475"),
        "cannot_move" to t("content.sentence.651433640a24"),
        "cannot_understand" to t("content.sentence.a06ed753a95b")
    )

    private val UNCOMFORTABLE_SENTENCES = mapOf(
        "position" to t("content.sentence.63e0073fe72d"),
        "bed" to t("content.sentence.b7aad9c503c9"),
        "blanket" to t("content.sentence.4bdbfc1d6c62"),
        "wheelchair" to t("content.sentence.10c463724d2e"),
        "clothing" to t("content.sentence.b58c3be479d1")
    )

    private val TEMPERATURE_SENTENCES = mapOf(
        "cold" to t("content.sentence.834d4e93fecb"),
        "hot" to t("content.sentence.99ebd4944d1a")
    )

    private val PLEASE_TARGETS = mapOf(
        "help" to t("content.sentence.4d8f242301c9"),
        "wait" to t("content.sentence.b8d40b7b9015"),
        "repeat" to t("content.sentence.2e6d1bb867b6"),
        "slower" to t("content.sentence.fd742ba14ef6"),
        "come_to_me" to t("content.sentence.d35856194dc6"),
        "look_at_me" to t("content.sentence.2916941939b1"),
        "turn_me" to t("content.sentence.91bfdf09bfd7"),
        "fix_me" to t("content.sentence.21436a6b606e")
    )

    private val PLEASE_HELP_TARGETS = mapOf(
        "wc" to t("content.sentence.fc233d527d22"),
        "help_drinking" to t("content.sentence.2d4953b48347"),
        "help_feeding" to t("content.sentence.f77e369f8799"),
        "dressing" to t("content.sentence.d0e9dbeae71e"),
        "dressing_help" to t("content.sentence.d0e9dbeae71e"),
        "washing_help" to t("content.sentence.dd19ba80e0da"),
        "position" to t("content.sentence.3e80bbc156ca"),
        "body_position" to t("content.sentence.3e80bbc156ca"),
        "drink" to t("content.sentence.d91bca8a300f"),
        "water" to t("content.sentence.d91bca8a300f"),
        "food" to t("content.sentence.032d3380462d")
    )

    private val REPEAT_SENTENCES = mapOf(
        "repeat_question" to t("content.sentence.aba9a3e7d4c4"),
        "repeat_last_sentence" to t("content.sentence.afa9ca5fa2a6"),
        "repeat_slower" to t("content.sentence.9eb641b10108")
    )

    private val SLOWER_SENTENCES = mapOf(
        "slower_little" to t("content.sentence.e0619c6898e8"),
        "slower_much" to t("content.sentence.0f776d8f9563")
    )

    private val TURN_DIRECTIONS = mapOf(
        "turn_left" to t("content.sentence.f6bf38ab32da"),
        "turn_right" to t("content.sentence.f81b5e5308cb"),
        "turn_back" to t("content.sentence.104a3762f88e"),
        "turn_side" to t("content.sentence.6a5ac66617f8")
    )

    private val CARE_ROOT_IDS = setOf("care", "care_group", "change_position")

    private val CARE_SENTENCES = mapOf(
        "care" to t("content.sentence.f63d8c53a3fc"),
        "care_group" to t("content.sentence.f63d8c53a3fc"),
        "washing_help" to t("content.sentence.49eafeb3c853"),
        "dressing_help" to t("content.sentence.b3acaee73d5c"),
        "bed" to t("content.sentence.04da3f02e05c"),
        "wheelchair" to t("content.sentence.eef660b856f7"),
        "blanket" to t("content.sentence.ec9f16ca5e8a"),
        "pillow" to t("content.sentence.9d1654289ba5"),
        "change_position" to t("content.sentence.9cdf9d91b0f9"),
        "turn_left" to t("content.sentence.7b18360a816e"),
        "turn_right" to t("content.sentence.6236006308c3"),
        "sit_up" to t("content.sentence.d8f54e9c17b6"),
        "lie_down" to t("content.sentence.aadb8e0ca801")
    )

    private val TURN_SENTENCES = mapOf(
        "turn_left" to t("content.sentence.7b18360a816e"),
        "turn_right" to t("content.sentence.6236006308c3"),
        "turn_back" to t("content.sentence.7e233a87d3c4"),
        "turn_side" to t("content.sentence.357d4d62c62d")
    )

    private val SIMPLE_SENTENCES_BY_ID = mapOf(
        "cannot" to t("content.sentence.4eb82ee0a167"),
        "cold" to t("content.sentence.834d4e93fecb"),
        "hot" to t("content.sentence.99ebd4944d1a"),
        "afraid" to t("content.sentence.a587dd7e836b"),
        "bad" to t("content.sentence.25f0fc698b98"),
        "uncomfortable" to t("content.sentence.e70a3ab89a3f"),
        "dont_know_problem" to t("content.sentence.afbfc3e870c3"),
        "what_do" to t("content.sentence.74071dd6b01c"),
        "what_is_this" to t("content.sentence.cbe773adef97"),
        "what_is_happening" to t("content.sentence.704bf98b3315"),
        "what_next" to t("content.sentence.0f33bac830b8"),
        "what_did_i_say" to t("content.sentence.785795c8db44"),
        "activity_group" to t("content.sentence.31cbb8415794"),
        "music" to t("content.sentence.931647e4656f"),
        "tv" to t("content.sentence.ba78ee0211a5"),
        "environment_group" to t("content.sentence.4636e43ed696"),
        "turn_on_tv" to t("content.sentence.6b7841eefc92"),
        "turn_off_tv" to t("content.sentence.1df8607ebe18"),
        "turn_on_light" to t("content.sentence.5d5488b81a7e"),
        "turn_off_light" to t("content.sentence.a689c7195de0"),
        "open_window" to t("content.sentence.bb465bfab59f"),
        "close_window" to t("content.sentence.879ec97c621a"),
        "walk" to t("content.sentence.5778223fde8e"),
        "visit" to t("content.sentence.0aaa5429e916"),
        "where_zana" to t("content.sentence.3bc7ba4980cc"),
        "where_dusan" to t("content.sentence.ebc3571f5ee4"),
        "where_are_we" to t("content.sentence.b788406d8916"),
        "where_phone" to t("content.sentence.5f331a38c28c"),
        "where_wheelchair" to t("content.sentence.20db8c22d9ed"),
        "when_come" to t("content.sentence.a96c73364b40"),
        "when_go" to t("content.sentence.be1b97885fdb"),
        "when_therapy" to t("content.sentence.7d360c50ee88"),
        "when_home" to t("content.sentence.fbde2da90e2a"),
        "when_eat" to t("content.sentence.e242f6a55317"),
        "time_group" to t("content.sentence.b1a154fe4888"),
        "today" to t("content.sentence.1b0190641eb2"),
        "tomorrow" to t("content.sentence.4116aa469470"),
        "yesterday" to t("content.sentence.df562405961b"),
        "now" to t("content.sentence.2d5091eedacb"),
        "later" to t("content.sentence.8b95ed774381"),
        "morning" to t("content.sentence.85c97b28d363"),
        "afternoon" to t("content.sentence.be7204837eee"),
        "evening" to t("content.sentence.8bdab0a9b97e"),
        "night" to t("content.sentence.e6b98d0a6b5b"),
        "miss_little" to t("content.sentence.b90dc066d677"),
        "miss_very" to t("content.sentence.6251e13597a7"),
        "repeat_question" to t("content.sentence.aba9a3e7d4c4"),
        "repeat_last_sentence" to t("content.sentence.afa9ca5fa2a6"),
        "repeat_slower" to t("content.sentence.9eb641b10108"),
        "slower_little" to t("content.sentence.e0619c6898e8"),
        "slower_much" to t("content.sentence.0f776d8f9563"),
        "turn_left" to t("content.sentence.7b18360a816e"),
        "turn_right" to t("content.sentence.6236006308c3"),
        "turn_back" to t("content.sentence.7e233a87d3c4"),
        "turn_side" to t("content.sentence.357d4d62c62d"),
        "cannot_speak" to t("content.sentence.6529f53db7b1"),
        "cannot_stand" to t("content.sentence.aea65200a62c"),
        "cannot_drink" to t("content.sentence.5a549ed0fcfa"),
        "cannot_eat" to t("content.sentence.0dc9a28b4475"),
        "cannot_move" to t("content.sentence.651433640a24"),
        "cannot_understand" to t("content.sentence.a06ed753a95b"),
        "cold_feeling" to t("content.sentence.65df78200175"),
        "hot_feeling" to t("content.sentence.99ebd4944d1a"),
        "sleepy" to t("content.sentence.2e1ebc0f1bf8"),
        "need_rest" to t("content.sentence.07df175c68e7"),
        "help_drinking" to t("content.sentence.f6d235fee10e"),
        "help_feeding" to t("content.sentence.81c0e1f16793"),
        "dressing" to t("content.sentence.6a4d6fbff4c3"),
        "change_position" to t("content.sentence.9cdf9d91b0f9"),
        "sit_up" to t("content.sentence.d8f54e9c17b6"),
        "lie_down" to t("content.sentence.aadb8e0ca801"),
        "tea_large" to t("content.sentence.7287dc03a916"),
        "tea_regular" to t("content.sentence.3d832e20bb67"),
        "coffee_plain" to t("content.sentence.ce402bd7e366"),
        "coffee_white" to t("content.sentence.110b6fc7f24d"),
        "coffee_cappuccino" to t("content.sentence.3868f79b9294"),
        "food_little" to t("content.sentence.34a276ae62d1"),
        "food_more" to t("content.sentence.e09dc52c37e2"),
        "food_enough" to t("content.sentence.4d70fbcba4b9"),
        "food_later" to t("content.sentence.fb1c0eb7c689"),
        "pain_now" to t("content.sentence.8c174563a50f"),
        "pain_today" to t("content.sentence.9afb1dd89371"),
        "pain_many_days" to t("content.sentence.cd0cc24f289f"),
        "pain_very" to t("content.sentence.6408cde4b526"),
        "shop" to t("content.sentence.ada458d70e53"),
        "restaurant" to t("content.sentence.d2c700530851"),
        "transport" to t("content.sentence.3e655086fa20"),
        "place_group" to t("content.sentence.44368954c052"),
        "room" to t("content.sentence.05c724d82526"),
        "terrace" to t("content.sentence.8ffab085413d"),
        "bathroom" to t("content.sentence.be0e88550390"),
        "dining_room" to t("content.sentence.df82b34b00bb"),
        "outside" to t("content.sentence.045b6ccbad0d"),
        "inside" to t("content.sentence.a967d6ec5ba7"),
        "therapy" to t("content.sentence.e4f1e3591526"),
        "good" to t("content.sentence.15e17756cc58"),
        "angry" to t("content.sentence.4370680b740a"),
        "sad" to t("content.sentence.452778d23f4f"),
        "happy" to t("content.sentence.192f6254c8d9"),
        "peace" to t("content.sentence.01cfe282e1db"),
        "fix_me" to t("content.sentence.f4776c624a77"),
        "body_position" to t("content.sentence.50278cde6551"),
        "clothing" to t("content.sentence.b58c3be479d1")
    )

    private val DRINK_TARGETS = mapOf(
        "drink_fanta" to DrinkTarget(t("content.sentence.85d01eef3f86"), t("content.sentence.63ab1281408d"), t("content.sentence.644bb2655cc2"), t("content.sentence.9cae16ea8078")),
        "drink_coca_cola" to DrinkTarget(t("content.sentence.61ded2089b6a"), t("content.sentence.5541290241e8"), t("content.sentence.69a66e6f91fe"), t("content.sentence.6a879ac756f2")),
        "drink_pepsi" to DrinkTarget(t("content.sentence.5a0f3752155e"), t("content.sentence.6416b037c9e8"), t("content.sentence.9ea55cdbf061"), t("content.sentence.842e0e05bb14")),
        "drink_water" to DrinkTarget(t("content.sentence.f0be6c802c1c"), t("content.sentence.d6289856c731"), t("content.sentence.6717d2bb5261"), t("content.sentence.4ea1b4a7929d")),
        "water" to DrinkTarget(t("content.sentence.f0be6c802c1c"), t("content.sentence.d6289856c731"), t("content.sentence.6717d2bb5261"), t("content.sentence.4ea1b4a7929d")),
        "drink_tea" to DrinkTarget(t("content.sentence.eb4a73079a23"), t("content.sentence.032a5f58569e"), t("content.sentence.9ede493cd320"), t("content.sentence.eb10001e41a1")),
        "tea" to DrinkTarget(t("content.sentence.eb4a73079a23"), t("content.sentence.032a5f58569e"), t("content.sentence.9ede493cd320"), t("content.sentence.eb10001e41a1")),
        "drink_coffee" to DrinkTarget(t("content.sentence.c6216a168117"), t("content.sentence.54bd0cff859c"), t("content.sentence.cec167c992cd"), t("content.sentence.ba74c0f27ddf")),
        "coffee" to DrinkTarget(t("content.sentence.c6216a168117"), t("content.sentence.54bd0cff859c"), t("content.sentence.cec167c992cd"), t("content.sentence.ba74c0f27ddf")),
        "juice" to DrinkTarget(t("content.sentence.ffa67ff84b79"), t("content.sentence.9542657b861a"), t("content.sentence.4507a7d04af9"), t("content.sentence.ba66e88a3135")),
        "drink_milk" to DrinkTarget(t("content.sentence.09cbe7d090fc"), t("content.sentence.04672bc9703e"), t("content.sentence.6132d1485a0a"), t("content.sentence.7b6388afd381"))
    )

    private val WANT_TARGETS = mapOf(
        "food_soup" to t("content.sentence.db59afbda2f2"),
        "soup" to t("content.sentence.db59afbda2f2"),
        "bread" to t("content.sentence.a25fe027d583"),
        "fruit" to t("content.sentence.59ae2544e490"),
        "ice_cream" to t("content.sentence.90f1136d01f0"),
        "potato" to t("content.sentence.347dcc7b6a74"),
        "rice" to t("content.sentence.21a2c03ca5e1"),
        "food_yogurt" to t("content.sentence.72f07d87bc0f"),
        "food_banana" to t("content.sentence.6bff847ec000"),
        "food_apple" to t("content.sentence.500f87de1b0a"),
        "food_lunch" to t("content.sentence.d8f0b00b0423"),
        "food_dinner" to t("content.sentence.b2115eab5a45"),
        "sweet" to t("content.sentence.d12c28ab7a72"),
        "rest" to t("content.sentence.b24fa75f0a3d"),
        "wc" to t("content.sentence.5857304d083e"),
        "music" to t("content.sentence.bff63c7e20aa"),
        "tv" to t("content.sentence.1719a86e1232"),
        "walk" to t("content.sentence.8a75f08ad4f6"),
        "visit" to t("content.sentence.405cf41cc97c"),
        "room" to t("content.sentence.656a3095d1a3"),
        "terrace" to t("content.sentence.955173fe7845"),
        "bathroom" to t("content.sentence.d1d7437c1ccf"),
        "dining_room" to t("content.sentence.e9cbb8fea1df"),
        "home" to t("content.sentence.5191591be994"),
        "outside" to t("content.sentence.f734ad4e8428"),
        "inside" to t("content.sentence.ebf5da842683"),
        "therapy" to t("content.sentence.8310324c5802")
    )

    private val FOOD_TARGETS = mapOf(
        "food_soup" to t("content.sentence.db59afbda2f2"),
        "soup" to t("content.sentence.db59afbda2f2"),
        "bread" to t("content.sentence.a25fe027d583"),
        "fruit" to t("content.sentence.59ae2544e490"),
        "ice_cream" to t("content.sentence.90f1136d01f0"),
        "potato" to t("content.sentence.347dcc7b6a74"),
        "rice" to t("content.sentence.21a2c03ca5e1"),
        "food_yogurt" to t("content.sentence.72f07d87bc0f"),
        "food_banana" to t("content.sentence.6bff847ec000"),
        "food_apple" to t("content.sentence.500f87de1b0a"),
        "food_lunch" to t("content.sentence.d8f0b00b0423"),
        "food_dinner" to t("content.sentence.b2115eab5a45"),
        "sweet" to t("content.sentence.d12c28ab7a72")
    )

    private val FOOD_GENITIVE_TARGETS = mapOf(
        "food_soup" to t("content.sentence.d9bd4a0f5461"),
        "soup" to t("content.sentence.d9bd4a0f5461"),
        "bread" to t("content.sentence.3b19ccb801e3"),
        "fruit" to t("content.sentence.aa571079c130"),
        "ice_cream" to t("content.sentence.af2f17865dc7"),
        "potato" to t("content.sentence.3a45f6259648"),
        "rice" to t("content.sentence.bb89bad5ebd2"),
        "food_yogurt" to t("content.sentence.70759210d861"),
        "food_banana" to t("content.sentence.0df55addf230"),
        "food_apple" to t("content.sentence.abae6034a634"),
        "food_lunch" to t("content.sentence.822174f1fe67"),
        "food_dinner" to t("content.sentence.6dddb2f062aa"),
        "sweet" to t("content.sentence.1448c97d508e")
    )

    private val DONT_WANT_TARGETS = mapOf(
        "drink_fanta" to t("content.sentence.63ab1281408d"),
        "drink_coca_cola" to t("content.sentence.5541290241e8"),
        "drink_pepsi" to t("content.sentence.6416b037c9e8"),
        "drink_water" to t("content.sentence.d6289856c731"),
        "water" to t("content.sentence.d6289856c731"),
        "drink_tea" to t("content.sentence.032a5f58569e"),
        "tea" to t("content.sentence.032a5f58569e"),
        "drink_coffee" to t("content.sentence.54bd0cff859c"),
        "coffee" to t("content.sentence.54bd0cff859c"),
        "juice" to t("content.sentence.9542657b861a"),
        "drink_milk" to t("content.sentence.04672bc9703e"),
        "food_soup" to t("content.sentence.d9bd4a0f5461"),
        "soup" to t("content.sentence.d9bd4a0f5461"),
        "bread" to t("content.sentence.3b19ccb801e3"),
        "fruit" to t("content.sentence.aa571079c130"),
        "ice_cream" to t("content.sentence.af2f17865dc7"),
        "potato" to t("content.sentence.3a45f6259648"),
        "rice" to t("content.sentence.bb89bad5ebd2"),
        "food_yogurt" to t("content.sentence.70759210d861"),
        "food_banana" to t("content.sentence.0df55addf230"),
        "food_apple" to t("content.sentence.abae6034a634"),
        "therapy" to t("content.sentence.250d189a81b5")
    )

    private val MISS_TARGETS = mapOf(
        "person_zana" to t("content.sentence.missTarget.person_zana"),
        "sister_zana" to t("content.sentence.missTarget.sister_zana"),
        "person_dusan" to t("content.sentence.missTarget.person_dusan"),
        "dusan" to t("content.sentence.missTarget.dusan"),
        "person_sergej" to t("content.sentence.missTarget.person_sergej"),
        "grandfather_sergej" to t("content.sentence.missTarget.grandfather_sergej"),
        "person_julija" to t("content.sentence.missTarget.person_julija"),
        "julija" to t("content.sentence.missTarget.julija"),
        "person_oksana" to t("content.sentence.missTarget.person_oksana"),
        "oksana" to t("content.sentence.missTarget.oksana"),
        "person_inna" to t("content.sentence.missTarget.person_inna"),
        "inna" to t("content.sentence.missTarget.inna"),
        "person_franc" to t("content.sentence.missTarget.person_franc"),
        "franc" to t("content.sentence.missTarget.franc")
    )

    private val PAIN_TARGETS = mapOf(
        "leg" to t("content.sentence.cb5c14ecb9f8"),
        "head" to t("content.sentence.12a3a0ef23f1"),
        "arm" to t("content.sentence.0f9e49136675"),
        "belly" to t("content.sentence.461122292b40"),
        "back" to t("content.sentence.7e5f0b17c0a4"),
        "chest" to t("content.sentence.5fa57599214b"),
        "throat" to t("content.sentence.7254a970e86b"),
        "neck" to t("content.sentence.6d0800bf5dee"),
        "nose" to t("content.sentence.2c9e378375ea"),
        "mouth" to t("content.sentence.aa54dd773020"),
        "left_arm" to t("content.sentence.e9b1014bb15e"),
        "right_arm" to t("content.sentence.2681051b8ffc"),
        "left_leg" to t("content.sentence.ba327d12c5ee"),
        "right_leg" to t("content.sentence.f5eb53736d06"),
        "arm_shoulder" to t("content.sentence.65ec920cb42d"),
        "arm_upper" to t("content.sentence.afcf62be12f2"),
        "arm_elbow" to t("content.sentence.c1d18947509f"),
        "arm_forearm" to t("content.sentence.b2910b332309"),
        "arm_wrist" to t("content.sentence.702519e0625b"),
        "arm_palm" to t("content.sentence.156ee43d17c9"),
        "arm_fingers" to t("content.sentence.0661209ca7e1"),
        "leg_hip" to t("content.sentence.989767efcec7"),
        "leg_thigh" to t("content.sentence.b11cb3c9c68e"),
        "leg_knee" to t("content.sentence.aaab3f03b787"),
        "leg_shin" to t("content.sentence.47f89dee1235"),
        "leg_ankle" to t("content.sentence.8e10cb9506e9"),
        "leg_foot" to t("content.sentence.31a349db866a"),
        "leg_toes" to t("content.sentence.0e0996338057"),
        "back_upper" to t("content.sentence.1594360e560a"),
        "back_middle" to t("content.sentence.0517f46cc636"),
        "back_lower" to t("content.sentence.5c8adcb3a4f0"),
        "belly_left" to t("content.sentence.cb8bb77f0f8c"),
        "belly_right" to t("content.sentence.b3dee30b1fb3"),
        "belly_upper" to t("content.sentence.e6e9d90255f6"),
        "belly_lower" to t("content.sentence.adf7b55abab3"),
        "eye" to t("content.sentence.0b4c62acca23"),
        "eye_left" to t("content.sentence.3dad3d81c1c3"),
        "eye_right" to t("content.sentence.41a3d95208aa"),
        "eye_both" to t("content.sentence.50ff914d4492"),
        "ear" to t("content.sentence.2d80c14da672"),
        "ear_left" to t("content.sentence.732db0509e2a"),
        "ear_right" to t("content.sentence.8d18e30c5cc2"),
        "ear_both" to t("content.sentence.4e1b264842f5"),
        "tooth" to t("content.sentence.6d41366d187a"),
        "tooth_left" to t("content.sentence.c2281e07d60e"),
        "tooth_right" to t("content.sentence.8b310b724fbd"),
        "tooth_upper" to t("content.sentence.681d7db1fb2e"),
        "tooth_lower" to t("content.sentence.3c5968a44b4b")
    )

    private val PAIN_BODY_FORMS = mapOf(
        "leg" to PainBodyForm(
            singular = t("content.sentence.cb5c14ecb9f8"),
            left = t("content.sentence.ba327d12c5ee"),
            right = t("content.sentence.f5eb53736d06"),
            both = t("content.sentence.98bb7c35699d")
        ),
        "arm" to PainBodyForm(
            singular = t("content.sentence.0f9e49136675"),
            left = t("content.sentence.e9b1014bb15e"),
            right = t("content.sentence.2681051b8ffc"),
            both = t("content.sentence.10cc33e16d09")
        ),
        "head" to PainBodyForm(singular = t("content.sentence.12a3a0ef23f1")),
        "belly" to PainBodyForm(singular = t("content.sentence.461122292b40")),
        "back" to PainBodyForm(singular = t("content.sentence.7e5f0b17c0a4")),
        "left_arm" to PainBodyForm(singular = t("content.sentence.e9b1014bb15e")),
        "right_arm" to PainBodyForm(singular = t("content.sentence.2681051b8ffc")),
        "left_leg" to PainBodyForm(singular = t("content.sentence.ba327d12c5ee")),
        "right_leg" to PainBodyForm(singular = t("content.sentence.f5eb53736d06")),
        "arm_shoulder" to PainBodyForm(singular = t("content.sentence.65ec920cb42d"), left = t("content.sentence.1efaf6797826"), right = t("content.sentence.29831e9a024b")),
        "arm_upper" to PainBodyForm(singular = t("content.sentence.afcf62be12f2"), left = t("content.sentence.f7dbe7b100a0"), right = t("content.sentence.d74c76fed71a")),
        "arm_elbow" to PainBodyForm(singular = t("content.sentence.c1d18947509f"), left = t("content.sentence.2fb1a30b3971"), right = t("content.sentence.d3f0f90b0145")),
        "arm_forearm" to PainBodyForm(singular = t("content.sentence.b2910b332309"), left = t("content.sentence.73166da072fd"), right = t("content.sentence.9a4b0e98a1e4")),
        "arm_wrist" to PainBodyForm(singular = t("content.sentence.702519e0625b"), left = t("content.sentence.af5aeec618e2"), right = t("content.sentence.02121db6d4cd")),
        "arm_palm" to PainBodyForm(singular = t("content.sentence.156ee43d17c9"), left = t("content.sentence.dd62b060ebd1"), right = t("content.sentence.46eaba7f2e46")),
        "arm_fingers" to PainBodyForm(singular = t("content.sentence.0661209ca7e1"), left = t("content.sentence.3a7f45cdcd23"), right = t("content.sentence.5084104fb4f1")),
        "leg_hip" to PainBodyForm(singular = t("content.sentence.989767efcec7"), left = t("content.sentence.900714988420"), right = t("content.sentence.c22c72725f07")),
        "leg_thigh" to PainBodyForm(singular = t("content.sentence.b11cb3c9c68e"), left = t("content.sentence.46e7d7cfd401"), right = t("content.sentence.2c721ac66155")),
        "leg_knee" to PainBodyForm(singular = t("content.sentence.aaab3f03b787"), left = t("content.sentence.b16c0ae23e6f"), right = t("content.sentence.971133ae4d84")),
        "leg_shin" to PainBodyForm(singular = t("content.sentence.47f89dee1235"), left = t("content.sentence.982955e353ec"), right = t("content.sentence.9ec098f4046f")),
        "leg_ankle" to PainBodyForm(singular = t("content.sentence.8e10cb9506e9"), left = t("content.sentence.79ef762e9d5c"), right = t("content.sentence.a467be76290b")),
        "leg_foot" to PainBodyForm(singular = t("content.sentence.31a349db866a"), left = t("content.sentence.a8632141f8f5"), right = t("content.sentence.d77a5a32e025")),
        "leg_toes" to PainBodyForm(singular = t("content.sentence.0e0996338057"), left = t("content.sentence.2c6deb282b15"), right = t("content.sentence.d1075471ae6d"))
    )

    private val PAIN_SIDES = mapOf(
        "pain_left" to "left",
        "left_side" to "left",
        "left_arm" to "left",
        "left_leg" to "left",
        "pain_right" to "right",
        "right_side" to "right",
        "right_arm" to "right",
        "right_leg" to "right",
        "pain_both" to "both"
    )

    private val DRINK_MODIFIERS = mapOf(
        "drink_cold" to "cold",
        "drink_warm" to "warm",
        "drink_small" to "small",
        "drink_more" to "more",
        "drink_no_additive" to "no_additive"
    )

    private val PAIN_INTENSITIES = mapOf(
        "pain_light" to "light",
        "pain_medium" to "medium",
        "pain_strong" to "strong",
        "pain_very" to "very",
        "pain_very_strong" to "very_strong"
    )

    private val PAIN_TIME_PREFIXES = mapOf(
        "pain_now" to t("content.sentence.9051b6939fce"),
        "pain_today" to t("content.sentence.933a90aa7963"),
        "pain_many_days" to t("content.sentence.ee88476ac2dd"),
        "pain_since_today" to t("content.sentence.933a90aa7963"),
        "pain_since_yesterday" to t("content.sentence.cbf3c24261c4"),
        "pain_since_morning" to t("content.sentence.ed0ff1829ae3"),
        "pain_since_evening" to t("content.sentence.02f80e454d3d"),
        "pain_since_long" to t("content.sentence.4b16f959bdda")
    )

    private val PAIN_CONTEXTS = mapOf(
        "pain_when_moving" to t("content.sentence.d1e5323f6758"),
        "pain_when_lifting" to t("content.sentence.5cd556718042"),
        "pain_when_gripping" to t("content.sentence.ab354c61cc43"),
        "pain_when_walking" to t("content.sentence.3b96fdfff0fe"),
        "pain_when_sitting" to t("content.sentence.12a2e7062675"),
        "pain_when_standing" to t("content.sentence.b7dfdfc8948e")
    )
}
}
