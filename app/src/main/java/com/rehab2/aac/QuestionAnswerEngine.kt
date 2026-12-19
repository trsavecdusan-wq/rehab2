package com.rehab2.aac

import java.util.Locale

/** Bounded, auditable interpretation of a final transcript; never infers patient intent. */
object QuestionAnswerEngine {
    data class Result(val language: String, val ids: List<String>, val reason: String, val missing: List<String> = emptyList())
    private fun words(pattern: String) = Regex("(?<![\\p{L}])(?:$pattern)(?![\\p{L}])")
    private val nouns = linkedMapOf(
        "water" to "vod[aeoiu]?|вод[аоуиі]", "tea" to "čaj[aueim]*|ча[йюєм]",
        "coffee" to "kav[aeoiu]|кав[аоуиі]", "juice" to "sok[aou]?|с[іо]к[уіом]*",
        "soup" to "juh[aeoiu]|суп[уіом]*", "bread" to "kruh[aou]?|хліб[аоуі]*",
        "food" to "hran[aeoiu]|jesti|lačna|lačen|їж[аіу]|їсти|голодна|голодний",
        "thirsty" to "žejna|žejen|piti|спрага|пити",
        "wc" to "stranišč[aeu]?|toalet[aeou]?|wc|туалет[уіом]*|вбиральн[яюі]",
        "diaper" to "plenic[aeou]|підгуз[а-яіїєґ]*|памперс[а-яіїєґ]*",
        "blanket" to "odej[aeoiu]|ковдр[аоуиі]", "cold" to "zebe|mraz|mrzlo|hladno|холодно|мерзнеш",
        "hot" to "vroč[eao]|vročin[aeou]|спекотно|жарко|спека",
        "head" to "glav[aeoiu]|голов[аоуиі]", "belly" to "trebuh[aou]?|жив[іо]т[аоуі]*",
        "arm" to "rok[aeoiu]|рук[аоуиі]", "leg" to "nog[aeoiu]|ног[аоуиі]",
        "home" to "domov|doma|додому", "room" to "sob[aeoiu]|кімнат[аоуиі]",
        "outside" to "ven|zunaj|надвір|вулиц[яюі]", "shop" to "trgovin[aeou]|магазин[аоуі]*"
    )
    // These are full utterances ("my arm hurts"), not neutral pictures of
    // body parts. Only use them for a complete, unambiguous pain question.
    private val sites = mapOf(
        "glava" to "head","голова" to "head","trebuh" to "belly","живіт" to "belly",
        "roka" to "arm","рука" to "arm","noga" to "leg","нога" to "leg",
        "grlo" to "throat","горло" to "throat","hrbet" to "back","спина" to "back",
        "v prsih" to "chest","prsi" to "chest","груди" to "chest","vrat" to "neck","шия" to "neck",
        "nos" to "nose","ніс" to "nose",
        "oko" to "eye","око" to "eye","uho" to "ear","вухо" to "ear","zob" to "tooth","зуб" to "tooth",
        "levo oko" to "eye_left","ліве око" to "eye_left","desno oko" to "eye_right","праве око" to "eye_right",
        "levo uho" to "ear_left","ліве вухо" to "ear_left","desno uho" to "ear_right","праве вухо" to "ear_right",
        "levi zob" to "tooth_left","лівий зуб" to "tooth_left","desni zob" to "tooth_right","правий зуб" to "tooth_right"
    )
    private val slPain=Regex("^(?:ali )?(?:te|vas) (?:boli|bolijo)(?: (.+))?$")
    private val ukPain=Regex("^(?:чи )?(?:у тебе |у вас |тобі |вам )?(?:болить|болять)(?: (.+))?$")
    private fun painChoices(text:String,language:String):List<String>?{
        val uk=language=="uk"
        val match=(if(uk)ukPain else slPain).matchEntire(text.trimEnd('?',' ','.','!'))?:return null
        val body=match.groupValues[1]
        if(body.isEmpty())return listOf("yes","no","pain")
        val parts=if(uk)body.split(" чи "," або ") else body.split(" ali ")
        if(parts.size !in 1..2)return null
        val ids=parts.map{part->
            if(uk!=part.any{it in 'а'..'я' || it in "іїєґ"})return null
            sites[part]?:return null
        }
        if(ids.size==1)return listOf("yes","no",ids.single())
        return if(ids[0]!=ids[1])ids+"not_this" else null
    }
    private val question = words("ali|bi|želiš|hočeš|želite|te|ti|vas|si|naj|gremo|greva|kaj|koga|kam|kje|чи|або|хочеш|хочете|тобі|вам|болить|болять|підемо|кого|куди|що|де")
    private val alternatives = words("ali|або|чи")
    private val pain = words("boli|bolijo|bolečin[aeou]|болить|болять|біль")
    private val desire = words("bi|želiš|hočeš|želite|ponudim|prinesem|хочеш|хочете|бажаєш|принести|потрібн[аоеі]")
    private val company = words("družb[aeou]|obisk|pride|pridem|ostanem|pridi|компані[яюї]|прий[дт][а-яіїєґ]*|залишитися|побути")
    private val changeDiaper = words("(?:za)?menjav[aeou]|zamenja[tmš]|zamenjati|menjati|menjam|змінити|зміню|зміну|поміняти|поміняю|замінити|заміну")
    private val travel = words("iti|gremo|greva|peljem|oditi|підемо|піти|поїхати|відвезти")
    private val negatedVerb = words("nočeš|ne želiš|ne želite|ne bi|ni|nisi|ne boli|ne zebe|не хочеш|не бажаєш|не болить|не холодно")

    // Resolve only the noun actually repeated in a short offer. Do not fetch
    // the previous transcript or assume that a previous preference still applies.
    private val followSl=Regex("""^kaj pa (voda|vodo|čaj|kava|kavo|sok|juha|juho|kruh) *[?]$""")
    private val followUk=Regex("""^(?:(?:а )?як щодо|а що щодо) (води|чаю|кави|соку|супу|хліба) *[?]$""")
    private val forms=mapOf("voda" to "water","vodo" to "water","води" to "water",
        "čaj" to "tea","чаю" to "tea","kava" to "coffee","kavo" to "coffee","кави" to "coffee",
        "sok" to "juice","соку" to "juice","juha" to "soup","juho" to "soup","супу" to "soup",
        "kruh" to "bread","хліба" to "bread")
    private val followPrefix=Regex("""^(?:kaj pa|(?:а )?як щодо|а що щодо) """)
    private val modified=words("z|s|brez|razen|namesto|з|зі|із|без|крім|замість")

    fun analyze(transcript: String, available: Set<String>, names: Map<String, List<String>> = emptyMap()): Result? {
        if (transcript.length>512)return null
        val text = java.text.Normalizer.normalize(transcript.trim(),java.text.Normalizer.Form.NFC)
            .lowercase(Locale.ROOT).replace(Regex("""\s+""")," ")
        val language = if (Regex("[а-яіїєґ]", RegexOption.IGNORE_CASE).containsMatchIn(text)) "uk" else "sl"
        val follow=followPrefix.containsMatchIn(text)
        if (text.isEmpty() || (!question.containsMatchIn(text) && !follow) ||
            (!text.contains('?') && !question.find(text).let { it?.range?.first == 0 })) return null
        // Reported/quoted speech is not an invitation to select an answer.
        if (words("rekel|rekla|televiziji|oddaji|сказав|сказала|телевізор[а-яіїєґ]*").containsMatchIn(text) || text.any { it in "\"«»“”" }) return null
        fun resolved(ids: List<String>, reason: String): Result {
            val missing = ids.filterNot { it in available }
            val selected = if (missing.isEmpty()) ids else listOf("repeat", "dont_understand").filter { it in available }
            return Result(language, selected.distinct().take(3), reason, missing)
        }
        fun unclear(reason: String) = resolved(listOf("repeat", "dont_understand"), reason)
        if (text.length > 240 || text.count { it == '?' } > 1) return unclear("multiple_or_long_question")
        // Yes/no to a negative proposition is linguistically ambiguous: ask to rephrase, never invert intent.
        if (negatedVerb.containsMatchIn(text)) return unclear("negative_proposition_rephrase")
        if (words("brez|razen|без|крім").containsMatchIn(text)) return unclear("unsupported_qualifier")
        if(follow){
            val match=(if(language=="uk")followUk else followSl).matchEntire(text)
            val item=match?.let{forms[it.groupValues[1]]}
            if(match!=null && item!=null){
                if(names.values.any{labels->labels.any{it.trim().lowercase(Locale.ROOT)==match.groupValues[1]}})
                    return unclear("ambiguous_label")
                return resolved(listOf("yes","no",item),"specific_question")
            }
            // An unsupported modifier must not turn a specific recipe into
            // an unqualified answer. Explicit pairs go through the ordinary rules.
            if(alternatives.findAll(text).none{it.range.first>0})return unclear("open_question_needs_manual_choice")
        }
        if(pain.containsMatchIn(text)){
            val ids=painChoices(text,language)?:return unclear("unclear_pain_question")
            return resolved(ids,if(ids.last()=="not_this")"explicit_two_options" else "specific_question")
        }
        val matches = nouns.mapNotNull { (id, expression) -> words(expression).find(text)?.let { Triple(id, it.range.first, it.range.last) } }.toMutableList()
        for ((id, labels) in names) {
            labels.filter { it.length >= 3 }.firstNotNullOfOrNull { name ->
                words(Regex.escape(name.lowercase(Locale.ROOT))).find(text)
            }?.let { matches.add(Triple(id, it.range.first, it.range.last)) }
        }
        val mentions = matches.sortedBy { it.second }.filterNot { (_, start, _) ->
            // Explicit exclusion: “čaj, ne kave” / “чай, не каву”.
            Regex("(?:^|\\s)(?:ne|не)\\s+$").containsMatchIn(text.take(start))
        }
        // "Jesti" and "їсти" describe the action. They do not form an extra
        // alternative in "Želiš jesti juho ali kruh?".
        val concreteMeal=mentions.any{it.first=="soup"||it.first=="bread"}
        val concreteDrink=mentions.any{it.first in setOf("water","tea","coffee","juice")}
        if((concreteMeal || concreteDrink) && modified.containsMatchIn(text))
            return unclear("unsupported_qualifier")
        val offered=mentions.filterNot{(id,start,end)->
            (concreteMeal && id=="food" && text.substring(start,end+1) in setOf("jesti","їсти")) ||
                (concreteDrink && id=="thirsty" && text.substring(start,end+1) in setOf("piti","пити"))
        }
        val ordered=offered.map{it.first}.distinct()
        if(ordered.any{it in sites.values})return unclear("body_location_without_pain")
        val choiceTopics = setOf("water", "tea", "coffee", "juice", "soup", "bread", "food", "home", "room", "outside", "shop") + names.keys
        val selected = ordered.filter { it in choiceTopics }
        if (selected.size > 2) return unclear("too_many_options")
        // Initial "Ali …?" / "Чи …?" are question markers, not separators.
        // Require two non-overlapping, uniquely identified mentions with one
        // separator between them. Never invent alternatives for "A and B".
        val joins=alternatives.findAll(text).filter{it.range.first>0}.toList()
        if(joins.isNotEmpty()){
            val join=joins.singleOrNull()?:return unclear("unresolved_alternative")
            val candidates=offered.filter{it.first in choiceTopics}
            if(selected.size!=2 || candidates.size!=2 || candidates[0].third>=join.range.first ||
                candidates[1].second<=join.range.last)return unclear("unresolved_alternative")
            var remainder=text
            nouns.values.forEach { remainder=remainder.replace(words(it),"") }
            remainder=remainder.replace(alternatives,"").replace(Regex("[\\s?,.!]"),"")
            val bareChoice=text.endsWith('?') && remainder.isEmpty()
            if (!bareChoice && !desire.containsMatchIn(text) && !company.containsMatchIn(text) && !travel.containsMatchIn(text)) return unclear("unclear_choice_intent")
            return resolved(selected + "not_this", "explicit_two_options")
        }
        if(selected.size>1)return unclear("unclear_choice_intent")
        if (words("kaj|kje|koga|kam|що|де|кого|куди").containsMatchIn(text)) return unclear("open_question_needs_manual_choice")
        // The SL generic diaper tile also speaks a change request.
        // Never infer a change from a visit to the toilet,
        // or a diaper from an unrelated "menjava" (e.g. a bed sheet).
        val care=ordered.any{it=="wc" || it=="diaper"}
        if(care && ordered.size!=1)return unclear("unclear_care_question")
        val third = when {
            "thirsty" in ordered -> "thirsty"
            "food" in ordered -> "food"
            "cold" in ordered -> "blanket"
            "hot" in ordered -> "hot"
            "wc" in ordered -> "wc"
            "diaper" in ordered -> if(changeDiaper.containsMatchIn(text))"wc_diaper_change" else return unclear("unspecified_care_action")
            company.containsMatchIn(text) -> selected.singleOrNull() ?: "come_to_me"
            travel.containsMatchIn(text) -> selected.singleOrNull()
            desire.containsMatchIn(text) -> ordered.singleOrNull()
            else -> null
        } ?: return unclear("unmapped_question")
        // Do not collapse qualifiers into a materially different request.
        if (words("brez|razen|без|крім").containsMatchIn(text)) return unclear("unsupported_qualifier")
        return resolved(listOf("yes", "no", third), "specific_question")
    }
}
