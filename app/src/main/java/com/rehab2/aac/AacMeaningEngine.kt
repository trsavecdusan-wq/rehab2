package com.rehab2.aac

enum class MeaningType {
    CORE_PERSON,
    CORE_ACTION,
    QUESTION,
    NEED,
    FOOD,
    DRINK,
    PAIN,
    PLACE,
    PEOPLE,
    FEELING,
    CONFIRMATION,
    UNKNOWN
}

data class AacMeaningContext(
    val currentSequence: List<String> = emptyList(),
    val currentProfileId: String? = null,
    val currentPageId: String? = null,
    val lastSelectedItemId: String? = null
)

data class AacSuggestion(
    val itemId: String,
    val reason: String,
    val priority: Int
)

object AacMeaningEngine {
    fun suggest(context: AacMeaningContext): List<AacSuggestion> = suggest(context, "sl")

    fun suggest(context: AacMeaningContext, language: String): List<AacSuggestion> {
        val normalizedSequence = context.currentSequence.map(::normalizeToken)
        val last = normalizedSequence.lastOrNull().orEmpty()
        val painContext = normalizedSequence.any { it in PAIN_TOKENS }
        val foodContext = normalizedSequence.any { it in FOOD_TOKENS }
        val drinkContext = normalizedSequence.any { it in DRINK_TOKENS }

        return when {
            last in WANT_TOKENS -> suggestions(language,
                "drink" to "content.meaning.59dd6bdce2e1",
                "food" to "content.meaning.cf045788e896",
                "wc" to "content.meaning.60c80c51f275",
                "help" to "content.meaning.770e763c9d4f",
                "rest" to "content.meaning.469ad35487ab"
            )
            last in GO_TOKENS -> suggestions(language,
                "question_where" to "content.meaning.90a525eeecba",
                "home" to "content.meaning.3c2330df87e0",
                "wc" to "content.meaning.2ec1f810cea3",
                "room" to "content.meaning.b4dc8d6b9e2f",
                "walk" to "content.meaning.175e1e4597ed"
            )
            last in PAIN_TOKENS -> suggestions(language,
                "question_where" to "content.meaning.0362770c5d10",
                "head" to "content.meaning.b2a2249cdfdf",
                "arm" to "content.meaning.b2a2249cdfdf",
                "leg" to "content.meaning.b2a2249cdfdf",
                "belly" to "content.meaning.b2a2249cdfdf"
            )
            last in WHERE_TOKENS && painContext -> suggestions(language,
                "head" to "content.meaning.f8668162de45",
                "arm" to "content.meaning.f8668162de45",
                "leg" to "content.meaning.f8668162de45",
                "belly" to "content.meaning.f8668162de45",
                "back" to "content.meaning.f8668162de45"
            )
            last in WHAT_TOKENS && foodContext -> suggestions(language,
                "soup" to "content.meaning.6407d2d31fee",
                "bread" to "content.meaning.9ce5e094555c",
                "fruit" to "content.meaning.105461413dad"
            )
            last in WHAT_TOKENS && drinkContext -> suggestions(language,
                "water" to "content.meaning.6bed4461b55e",
                "juice" to "content.meaning.93ee320121d8",
                "tea" to "content.meaning.e0baa016d822",
                "coffee" to "content.meaning.66271510b29f"
            )
            else -> emptyList()
        }
    }

    fun buildDebugSuggestions(sequenceLabels: List<String>): List<String> = buildDebugSuggestions(sequenceLabels, "sl")

    fun buildDebugSuggestions(sequenceLabels: List<String>, language: String): List<String> {
        return suggest(AacMeaningContext(currentSequence = sequenceLabels), language)
            .map { suggestion -> "${suggestion.itemId}: ${suggestion.reason}" }
    }

    fun meaningTypeFor(labelOrItemId: String): MeaningType {
        val token = normalizeToken(labelOrItemId)
        return when {
            token in PERSON_TOKENS -> MeaningType.CORE_PERSON
            token in WANT_TOKENS || token in GO_TOKENS -> MeaningType.CORE_ACTION
            token in WHERE_TOKENS || token in WHAT_TOKENS -> MeaningType.QUESTION
            token in FOOD_TOKENS -> MeaningType.FOOD
            token in DRINK_TOKENS -> MeaningType.DRINK
            token in PAIN_TOKENS -> MeaningType.PAIN
            token in PLACE_TOKENS -> MeaningType.PLACE
            token in PEOPLE_TOKENS -> MeaningType.PEOPLE
            token in FEELING_TOKENS -> MeaningType.FEELING
            token in CONFIRMATION_TOKENS -> MeaningType.CONFIRMATION
            else -> MeaningType.UNKNOWN
        }
    }

    private fun suggestions(language: String, vararg pairs: Pair<String, String>): List<AacSuggestion> {
        return pairs.mapIndexed { index, pair ->
            AacSuggestion(
                itemId = pair.first,
                reason = com.rehab2.settings.L10n.text(pair.second, language),
                priority = index + 1
            )
        }
    }

    private fun normalizeToken(value: String): String {
        return value.trim()
            .lowercase(java.util.Locale.ROOT)
            .replace("č", "c")
            .replace("š", "s")
            .replace("ž", "z")
            .replace("ć", "c")
            .replace("đ", "d")
            .replace(Regex("\\s+"), "_")
    }

    private val PERSON_TOKENS = setOf("jaz", "me", "i")
    private val WANT_TOKENS = setOf("zelim", "rabim", "hocem", "want", "need")
    private val GO_TOKENS = setOf("grem", "iti", "go")
    private val WHERE_TOKENS = setOf("kje", "kam", "question_where", "where")
    private val WHAT_TOKENS = setOf("kaj", "question_what", "what")
    private val FOOD_TOKENS = setOf("hrana", "food", "hungry", "lacna")
    private val DRINK_TOKENS = setOf("pijaca", "drink", "drinks", "thirsty", "zejna")
    private val PAIN_TOKENS = setOf("boli", "bolecina", "pain")
    private val PLACE_TOKENS = setOf("domov", "home", "wc", "soba", "room", "sprehod", "walk")
    private val PEOPLE_TOKENS = setOf("druzina", "family", "zdravnik", "doctor")
    private val FEELING_TOKENS = setOf("dobro", "slabo", "strah", "utrujena", "good", "bad", "fear", "tired")
    private val CONFIRMATION_TOKENS = setOf("da", "ne", "yes", "no", "tak", "ni")
}
