package com.rehab2.aac

object AacNaturalSentenceBuilder {
    private fun t(value:String,language:String)=com.rehab2.settings.L10n.text(value,language)
    fun buildSentence(tokens:List<String>):String=buildSentence(tokens,"sl")

    fun buildSentence(tokens: List<String>, language:String): String {
        if(language !in com.rehab2.settings.L10n.supported())return ""
        val normalized = tokens.map(::normalizeToken).filter { it.isNotBlank() }
        if (normalized.isEmpty()) return ""

        return when {
            normalized.isSingle("pomoc", "help") -> t("content.composition.d704c3ae129b",language)
            normalized.isNoUnderstand() -> t("content.composition.1f5fdd4533f9",language)
            normalized.isSingle("da", "yes") -> t("content.composition.839e2c9e62d3",language)
            normalized.isSingle("ne", "no") -> t("content.composition.3c6f057c94b1",language)
            normalized.isSingle("utrujen", "utrujena", "tired") -> t("content.composition.0025029078b0",language)
            normalized.isSingle("slabo", "bad") -> t("content.composition.272ac7c35b5f",language)
            normalized.isSingle("dobro", "good") -> t("content.composition.15e17756cc58",language)
            normalized.containsPain() -> buildPainSentence(normalized,language)
            normalized.containsCare() -> buildCareSentence(normalized,language)
            normalized.containsWant() -> buildWantSentence(normalized,language)
            normalized.containsGo() -> buildGoSentence(normalized,language)
            else -> fallbackSentence(tokens,language)
        }
    }

    fun buildSentence(vararg tokens: String): String = buildSentence(tokens.toList())

    private fun buildWantSentence(tokens: List<String>,language:String): String {
        val wantsColdWater = tokens.any { it in COLD_WATER_TOKENS }
        val wantsWarmWater = tokens.any { it in WARM_WATER_TOKENS }
        val wantsSparklingWater = tokens.any { it in SPARKLING_WATER_TOKENS }
        val wantsNonSparklingWater = tokens.any { it in NON_SPARKLING_WATER_TOKENS }
        return when {
            wantsColdWater && wantsSparklingWater -> t("content.composition.5890f269403b",language)
            wantsColdWater && wantsNonSparklingWater -> t("content.composition.c92f8c7cfcca",language)
            wantsWarmWater && wantsSparklingWater -> t("content.composition.199928a9755a",language)
            wantsWarmWater && wantsNonSparklingWater -> t("content.composition.7878ec444861",language)
            wantsColdWater -> t("content.composition.6840f07d5496",language)
            wantsWarmWater -> t("content.composition.e81788bf97ac",language)
            tokens.any { it in STILL_WATER_TOKENS } -> t("content.composition.f96e41c42639",language)
            wantsSparklingWater -> t("content.composition.56a3baee31c5",language)
            wantsNonSparklingWater -> t("content.composition.f8d5c6758fbb",language)
            tokens.any { it in WATER_TOKENS } -> t("content.composition.9a77935f92c0",language)
            tokens.any { it in COFFEE_TOKENS } -> t("content.composition.93951d86d770",language)
            tokens.any { it in JUICE_TOKENS } -> t("content.composition.37b7b1583327",language)
            tokens.any { it in TEA_TOKENS } -> t("content.composition.3d832e20bb67",language)
            tokens.any { it in SOUP_TOKENS } -> t("content.composition.43f329c7eccd",language)
            tokens.any { it in BREAD_TOKENS } -> t("content.composition.6ea93c489675",language)
            tokens.any { it in FRUIT_TOKENS } -> t("content.composition.9733e85211ed",language)
            tokens.any { it in FOOD_TOKENS } -> t("content.composition.2bdce1a7b5c8",language)
            else -> fallbackSentence(tokens,language)
        }
    }

    private fun buildPainSentence(tokens: List<String>,language:String): String {
        return when {
            tokens.any { it in LEG_TOKENS } -> t("content.composition.cf8e00878bb7",language)
            tokens.any { it in HEAD_TOKENS } -> t("content.composition.9b7c01f3b7be",language)
            tokens.any { it in ARM_TOKENS } -> t("content.composition.90770ef797b6",language)
            else -> fallbackSentence(tokens,language)
        }
    }

    private fun buildCareSentence(tokens: List<String>,language:String): String {
        return when {
            tokens.any { it in DIAPER_TOKENS } -> t("content.composition.b9eddcb24904",language)
            tokens.any { it in BODY_POSITION_TOKENS } -> t("content.composition.50278cde6551",language)
            tokens.any { it in WASHING_TOKENS } -> t("content.composition.4330286ba4a8",language)
            tokens.any { it in DRESSING_TOKENS } -> t("content.composition.5a76ede1d5ed",language)
            else -> fallbackSentence(tokens,language)
        }
    }

    private fun buildGoSentence(tokens: List<String>,language:String): String {
        return when {
            tokens.any { it in HOME_TOKENS } -> t("content.composition.533cf696583a",language)
            tokens.any { it in WC_TOKENS } -> t("content.composition.e7ec0f751847",language)
            else -> fallbackSentence(tokens,language)
        }
    }

    private fun fallbackSentence(tokens: List<String>,language:String): String {
        if(language!="sl")return "" // Stable IDs are not patient speech in an unknown composition.
        val text = tokens
            .filter { it.isNotBlank() }
            .joinToString(" ") { it.trim() }
            .trim()

        return when {
            text.isBlank() -> ""
            text.endsWith(".") || text.endsWith("!") || text.endsWith("?") -> text
            else -> "$text."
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
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }

    private fun List<String>.containsWant(): Boolean = any { it in WANT_TOKENS }

    private fun List<String>.containsPain(): Boolean = any { it in PAIN_TOKENS }

    private fun List<String>.containsGo(): Boolean = any { it in GO_TOKENS }

    private fun List<String>.containsCare(): Boolean = any { it in CARE_TOKENS }

    private fun List<String>.isNoUnderstand(): Boolean {
        return isSingle("ne_razumem", "no_understand", "dont_understand") ||
            containsAll(listOf("ne", "razumem"))
    }

    private fun List<String>.isSingle(vararg values: String): Boolean {
        return size == 1 && first() in values.toSet()
    }

    private val WANT_TOKENS = setOf("zelim", "hocem", "rabim", "jaz_zelim", "want", "need")
    private val PAIN_TOKENS = setOf("boli", "bolecina", "pain")
    private val GO_TOKENS = setOf("grem", "iti", "go")
    private val WATER_TOKENS = setOf("voda", "vodo", "water")
    private val COLD_WATER_TOKENS = setOf("cold_water", "mrzla", "mrzlo", "cold")
    private val WARM_WATER_TOKENS = setOf("warm_water", "topla", "toplo", "warm")
    private val STILL_WATER_TOKENS = setOf("still_water", "navadna", "navadno", "still")
    private val SPARKLING_WATER_TOKENS = setOf("sparkling_water", "gazirana", "gazirano", "sparkling")
    private val NON_SPARKLING_WATER_TOKENS = setOf(
        "non_sparkling_water",
        "still_water",
        "negazirana",
        "negazirano",
        "navadna",
        "navadno",
        "still"
    )
    private val COFFEE_TOKENS = setOf("kava", "kavo", "coffee")
    private val JUICE_TOKENS = setOf("sok", "juice")
    private val TEA_TOKENS = setOf("caj", "tea")
    private val SOUP_TOKENS = setOf("juha", "juho", "soup")
    private val BREAD_TOKENS = setOf("kruh", "bread")
    private val FRUIT_TOKENS = setOf("sadje", "fruit")
    private val FOOD_TOKENS = setOf("hrana", "hrano", "jesti", "food", "hungry")
    private val LEG_TOKENS = setOf("noga", "nogo", "leg")
    private val HEAD_TOKENS = setOf("glava", "glavo", "head")
    private val ARM_TOKENS = setOf("roka", "roko", "arm")
    private val HOME_TOKENS = setOf("domov", "dom", "home")
    private val WC_TOKENS = setOf("wc", "stranisce", "toilet")
    private val CARE_TOKENS = setOf("nega", "care")
    private val DIAPER_TOKENS = setOf("plenica", "plenico", "diaper")
    private val BODY_POSITION_TOKENS = setOf("polozaj", "position", "body")
    private val WASHING_TOKENS = setOf("umivanje", "washing")
    private val DRESSING_TOKENS = setOf("oblacenje", "dressing")
}
