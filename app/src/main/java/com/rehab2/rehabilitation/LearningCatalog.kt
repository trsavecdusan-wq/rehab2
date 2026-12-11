package com.rehab2.rehabilitation

import com.rehab2.settings.L10n
import java.text.DateFormat
import java.text.DateFormatSymbols
import java.util.Calendar

/** Stable concept IDs; user-facing words share the central language packs.
 * Existing personal SL/UK fields are originals, never overwritten by a UI translation. */
object LearningCatalog {
    data class Item(val id:String,val sl:String="",val uk:String="",val glyph:String="",val asset:String="",val file:String="",val reference:String="",
        val key:String="",val translations:Map<String,String> = emptyMap()) {
        fun word(language:String):String = if(key.isNotBlank())L10n.text("content.learning.word.$key",language)
            else (mapOf("sl" to sl,"uk" to uk)+translations)[language].orEmpty()
    }
    val categories=listOf("objects","letters","numbers","colors","shapes","days","date","clock","sequence","personal")
    val modes=listOf("word_image","spoken_image","image_word","same_image","object_photo")
    fun personal(id:String,value:org.json.JSONObject):Item {
        val words=value.optJSONObject("words")
        return Item(id,value.optString("sl"),value.optString("uk"),file=value.optString("file"),reference=value.optString("reference"),
            translations=words?.keys()?.asSequence()?.associateWith{words.getString(it)}.orEmpty())
    }
    fun category(id:String,language:String)=if(id in categories)L10n.text("content.learning.category.$id",language) else id
    fun mode(id:String,language:String)=if(id in modes||id=="sequence_next")L10n.text("content.learning.mode.$id",language) else id
    fun exercise(id:String,language:String):String {
        val category=categories.firstOrNull{id.startsWith(it+"_")}?:return id
        return category(category,language)+" · "+mode(id.removePrefix(category+"_"),language)
    }
    fun outcome(code:String,language:String)=L10n.text("content.learning.outcome."+(code.takeIf{it in setOf("ACTIVE","PAUSED","COMPLETED","DECLINED","STOPPED","INTERRUPTED")}?:"UNKNOWN"),language)
    private fun concept(id:String,glyph:String="",asset:String="")=Item(id,glyph=glyph,asset=asset,key=id)
    private fun literal(id:String,value:String,language:String,glyph:String=value)=Item(id,glyph=glyph,translations=mapOf(language to value))
    val objects=listOf(concept("water",asset="drink_water.png"),concept("bread",asset="breakfast_bread.png"),
        concept("fish",asset="food_fish.png"),concept("cheese",asset="food_cheese.png"),
        concept("grapes",asset="food_grapes.png"),concept("icecream",asset="food_icecream.png"))
    fun items(category:String,language:String,personal:List<Item>):List<Item> {
        L10n.requireLanguage(language)
        return when(category) {
        "objects"->objects
        "personal"->personal.filter{it.word(language).isNotBlank()}
        "letters"->L10n.text("content.learning.letters",language).split('|').mapIndexed{i,v->literal("letter_$i",v,language)}
        "numbers"->(1..10).map{literal("number_$it",L10n.number(it,language),language)}
        "colors"->listOf(concept("red","🔴"),concept("blue","🔵"),concept("green","🟢"),concept("yellow","🟡"),concept("white","⚪"),concept("black","⚫"))
        "shapes"->listOf(concept("circle","●"),concept("square","■"),concept("triangle","▲"),concept("diamond","◆"))
        "days"->{val names=DateFormatSymbols(L10n.locale(language)).weekdays;(0..6).map{i->literal("day_$i",names[(i+1)%7+1],language)}}
        "date"->{val today=Calendar.getInstance();(0..5).map{i->val day=today.clone() as Calendar;day.add(Calendar.DAY_OF_MONTH,i)
            literal("date_$i",DateFormat.getDateInstance(DateFormat.SHORT,L10n.locale(language)).format(day.time),language)}}
        "clock"->listOf("🕐","🕑","🕒","🕓","🕔","🕕").mapIndexed{i,v->val clock=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,i+1);set(Calendar.MINUTE,0);set(Calendar.SECOND,0)}
            literal("clock_$i",DateFormat.getTimeInstance(DateFormat.SHORT,L10n.locale(language)).format(clock.time),language,v)}
        "sequence"->listOf(concept("morning","🌅"),concept("daytime","☀"),concept("evening","🌇"),concept("night","🌙"))
        else->emptyList()
        }
    }
}
