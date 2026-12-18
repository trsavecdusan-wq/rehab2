package com.rehab2.calls

import com.rehab2.aac.QuestionAnswerEngine

object CallQuestionIds {
    private val drinks=Regex("^(kaj (želiš|bi|hočeš) (za )?(piti|pit|pijačo)|що (ти )?(хочеш|будеш|бажаєш) (пити|випити))[?!. ]*$")
    fun find(text:String,available:Set<String>):List<String>{
        val question=text.trim().lowercase()
        if(drinks.matches(question))return listOf("water","tea","juice").filter{it in available}
        val result=QuestionAnswerEngine.analyze(question,available)?:return emptyList()
        if(result.reason !in setOf("explicit_two_options","specific_question"))return emptyList()
        return result.ids.distinct().filter{it in available}.take(3)
    }
}
