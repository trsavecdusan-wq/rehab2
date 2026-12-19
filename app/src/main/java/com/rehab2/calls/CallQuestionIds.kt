package com.rehab2.calls

import com.rehab2.aac.QuestionAnswerEngine

object CallQuestionIds {
    private val drinks=Regex("^(kaj (želiš|bi|hočeš) (za )?(piti|pit|pijačo)|що (ти )?(хочеш|будеш|бажаєш) (пити|випити))[?!. ]*$")
    private val meals=Regex("^(kaj (želiš|bi|hočeš) (za )?(jesti|jest|kosilo|zajtrk|večerjo)|що (ти )?(хочеш|будеш|бажаєш) (їсти|з’їсти|на обід|на сніданок|на вечерю))[?!. ]*$")
    private val destination=Regex("^(kam (greva|gremo|želiš iti|bi šla|bi šel)|куди (підемо|ти хочеш піти|хочеш піти))[?!. ]*$")
    private val drinksAlt=Regex("^(kaj (boš (pil|pila)|naj ti natočim|ti lahko natočim)|що (тобі налити|будеш пити))[?!. ]*$")
    fun find(text:String,available:Set<String>):List<String> = options(text,available).take(3)
    fun topic(text:String):List<String>{
        if(text.length>512)return emptyList()
        val question=text.trim().lowercase(java.util.Locale.ROOT).replace(0x27.toChar(),'’').replace(Regex("""\s+""")," ")
        if(question.count{it=='?'}>1)return emptyList()
        return when {
            drinks.matches(question)||drinksAlt.matches(question)->listOf("water","tea","juice","coffee")
            meals.matches(question)->listOf("soup","bread","food")
            destination.matches(question)->listOf("home","outside","room","shop")
            else->emptyList()
        }
    }
    fun options(text:String,available:Set<String>):List<String>{
        if(text.length>512)return emptyList()
        val topic=topic(text)
        if(topic.isNotEmpty())return topic.filter{it in available}
        val result=QuestionAnswerEngine.analyze(text,available)?:return emptyList()
        if(result.reason !in setOf("explicit_two_options","specific_question"))return emptyList()
        return result.ids.distinct().filter{it in available}.take(3)
    }
}
