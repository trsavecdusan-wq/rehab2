package com.rehab2.calls

import com.rehab2.aac.QuestionAnswerEngine

object CallQuestionIds {
    private val drinks=Regex("^(kaj (želiš|bi|hočeš) (za )?(piti|pit|pijačo)|що (ти )?(хочеш|будеш|бажаєш) (пити|випити))[?!. ]*$")
    private val meals=Regex("^(kaj (želiš|bi|hočeš) (za )?(jesti|jest|kosilo|zajtrk|večerjo)|що (ти )?(хочеш|будеш|бажаєш) (їсти|з’їсти|на обід|на сніданок|на вечерю))[?!. ]*$")
    private val destination=Regex("^(kam (greva|gremo|želiš iti|bi šla|bi šel)|куди (підемо|ти хочеш піти|хочеш піти))[?!. ]*$")
    private val drinksAlt=Regex("^(kaj (boš (pil|pila)|naj ti natočim|ti lahko natočim)|що (тобі налити|будеш пити))[?!. ]*$")
    private val politeDrink=Regex("^(kaj (bi (rad (pil|popil)|rada (pila|popila)|radi (pili|popili))|boste pili|bova pila|bi popila|želite piti|naj natočim)|що (хотів би випити|хотіла б випити|ви хочете випити|ви будете пити|вам налити|будемо пити|питимеш|хочете пити|ти питимеш))$")
    private val politeMeal=Regex("^(kaj (bi (rad (jedel|pojedel)|rada (jedla|pojedla)|radi (jedli|pojedli))|boš (jedel|jedla)|boste jedli|bova jedla|želite jesti|naj ti pripravim za kosilo)|що (будеш їсти|ви будете їсти|ти їстимеш|хотів би з’їсти|хотіла б з’їсти|хочете їсти|ви хочете їсти|тобі приготувати на обід))$")
    private val politePlace=Regex("^(kam (bi (rad šel|rada šla|radi šli)|naj greva|bova šla|želite iti)|куди (ти хочеш іти|ти хотіла б піти|ти хотів би піти|ви хочете піти|нам піти|ми підемо))$")
    private val timeSl=Regex(" (zdaj|danes|jutri|zvečer|zjutraj|potem)$")
    private val timeUk=Regex(" (зараз|сьогодні|завтра|увечері|вранці|потім)$")
    fun find(text:String,available:Set<String>):List<String> = options(text,available).take(3)
    fun topic(text:String):List<String>{
        if(text.length>512)return emptyList()
        val raw=java.text.Normalizer.normalize(text.trim(),java.text.Normalizer.Form.NFC).lowercase(java.util.Locale.ROOT).replace(0x27.toChar(),'’').replace(Regex("""\s+""")," ")
        if(raw.count{it=='?'}>1 || raw.length>240)return emptyList()
        val stem=raw.trimEnd('?','!','.',' ')
        // A time qualifier changes neither the requested topic nor the patient's intentions.
        val question=when{
            stem.startsWith("kaj ")||stem.startsWith("kam ")->stem.replace(timeSl,"")
            stem.startsWith("що ")||stem.startsWith("куди ")->stem.replace(timeUk,"")
            else->stem
        }
        return when {
            drinks.matches(question)||drinksAlt.matches(question)||politeDrink.matches(question)->listOf("water","tea","juice","coffee")
            meals.matches(question)||politeMeal.matches(question)->listOf("soup","bread","food")
            destination.matches(question)||politePlace.matches(question)->listOf("home","outside","room","shop")
            else->emptyList()
        }
    }
    fun interpret(text:String,available:Set<String>,names:Map<String,List<String>>):QuestionAnswerEngine.Result?{
        if(text.length>512)return null
        val ordinary=QuestionAnswerEngine.analyze(text,available,names)?:return null
        if(ordinary.reason!="open_question_needs_manual_choice")return ordinary
        val known=topic(text)
        if(known.isEmpty())return ordinary
        val choices=known.filter{it in available}
        // Missing fallback buttons are not missing drinks. Keep the real missing IDs
        // only if no choice in this topic can actually be displayed.
        return if(choices.isEmpty())ordinary.copy(missing=known)
            else ordinary.copy(ids=choices,reason="open_choices",missing=emptyList())
    }
    fun options(text:String,available:Set<String>):List<String>{
        val result=interpret(text,available,emptyMap())?:return emptyList()
        if(result.reason=="open_choices")return result.ids
        if(result.reason !in setOf("explicit_two_options","specific_question"))return emptyList()
        return result.ids.distinct().filter{it in available}.take(3)
    }
}
