package com.rehab2.rehabilitation

import org.json.JSONObject

/** A placement count is not an accuracy score. Memory misses count pair attempts, not diagnoses. */
object GameRecord {
    fun validate(owner:String,id:String,v:JSONObject):ExerciseResult {
        require(v.getString("module")=="games"&&v.getString("patient")==owner&&v.getString("session")==id)
        java.util.UUID.fromString(id);require(v.getLong("generation")>0&&v.getLong("sequence")>0&&v.getLong("at")>0)
        val kind=v.getString("exercise");val game=v.getJSONObject("game")
        val counts=when(kind){
            "memory"->{val g=MemoryGame.restore(game);require(v.getInt("level")==g.pairs);Triple(g.attempts,g.matches,g.misses)}
            "blocks"->{val g=FallingBlocks.restore(game);require(v.getInt("level")==g.level);Triple(g.placed,0,0)}
            "bubbles","butterfly"->{val g=TargetGame.restore(game);require(g.kind==kind&&v.getInt("level")==g.level);Triple(g.attempts,g.hits,g.misses)}
            "puzzle"->{val g=PhotoPuzzle.restore(game);require(v.getInt("level")==g.level);Triple(g.attempts,g.hits,g.misses)}
            "sorting"->{val g=SortingGame.restore(game);require(v.getInt("level")==g.level);Triple(g.attempts,g.hits,g.misses)}
            "garden"->{val g=GardenGame.restore(game);require(v.getInt("level")==g.level);Triple(g.attempts,g.steps,g.otherActions)}
            "coffee"->{val g=CoffeeGame.restore(game);require(v.getInt("level")==g.level);Triple(g.selections,0,0)}
            "memories"->{val g=MemoriesGame.restore(game);require(v.getInt("level")==g.level);Triple(g.responses+g.skipped,0,0)}
            else->throw IllegalArgumentException("UNKNOWN_GAME")
        }
        val helped=v.getInt("help");require(helped in 0..100000)
        val outcome=ExerciseResult.Outcome.valueOf(v.getString("outcome"))
        if(outcome==ExerciseResult.Outcome.COMPLETED)require(when(kind){"memory"->MemoryGame.restore(game).complete;"blocks"->FallingBlocks.restore(game).finished;"puzzle"->PhotoPuzzle.restore(game).complete;"sorting"->SortingGame.restore(game).complete;"garden"->GardenGame.restore(game).complete;"coffee"->CoffeeGame.restore(game).complete;"memories"->MemoriesGame.restore(game).complete;else->TargetGame.restore(game).complete})
        return ExerciseResult(id,owner,id,kind,v.getString("language"),v.getInt("level"),v.getLong("at"),null,v.getLong("durationMs"),
            counts.first,counts.second,counts.third,0,0,emptyList(),v.getInt("pauses"),outcome==ExerciseResult.Outcome.STOPPED,outcome,
            presentation=when(kind){"memory"->"pair_recognition";"blocks"->"shape_placement";"bubbles"->"colour_sample_matching";"puzzle"->"photo_tile_placement";"sorting"->"cued_colour_shape_sorting";"garden"->"cued_garden_sequence";"coffee"->"voluntary_cafe_plan";"memories"->"voluntary_photo_response";else->"static_target_selection"},helpType=if(helped>0)"image" else "none")
    }
    /** A larger garden means more beds, not a medical or independent-recall score. */
    fun gardenProposal(records:List<JSONObject>,owner:String,language:String,level:Int):Int {
        require(level in 1..6)
        val recent=records.filter{it.optString("patient")==owner&&it.optString("exercise")=="garden"&&it.optString("language")==language}.sortedBy{it.optLong("at")}.takeLast(3)
        if(recent.size!=3||recent.any{it.optString("outcome")!="COMPLETED"||it.optInt("level")!=level||it.optInt("help")!=0})return level
        val games=runCatching{recent.map{validate(owner,it.getString("session"),it);GardenGame.restore(it.getJSONObject("game"))}}.getOrNull()?:return level
        return when {games.all{it.otherActions==0}->(level+1).coerceAtMost(6);games.count{it.otherActions>it.steps}>=2->(level-1).coerceAtLeast(1);else->level}
    }
    fun sortingProposal(records:List<JSONObject>,owner:String,language:String,level:Int):Int {
        require(level in 1..6)
        val recent=records.filter{it.optString("patient")==owner&&it.optString("exercise")=="sorting"&&it.optString("language")==language}.sortedBy{it.optLong("at")}.takeLast(3)
        if(recent.size!=3||recent.any{it.optString("outcome")!="COMPLETED"||it.optInt("level")!=level||it.optInt("help")!=0})return level
        val games=runCatching{recent.map{validate(owner,it.getString("session"),it);SortingGame.restore(it.getJSONObject("game"))}}.getOrNull()?:return level
        return when {games.all{it.misses==0}->(level+1).coerceAtMost(6);games.count{it.misses>it.hits}>=2->(level-1).coerceAtLeast(1);else->level}
    }
    /** Only three comparable finished games can suggest a change. Acceptance remains explicit. */
    fun memoryProposal(records:List<JSONObject>,owner:String,language:String,level:Int):Int {
        require(level in 2..6)
        val recent=records.filter{it.optString("patient")==owner&&it.optString("exercise")=="memory"&&it.optString("language")==language}
            .sortedBy{it.optLong("at")}.takeLast(3)
        if(recent.size!=3||recent.any{it.optString("outcome")!="COMPLETED"||it.optInt("level")!=level||it.optInt("help")!=0})return level
        val games=runCatching{recent.map{validate(owner,it.getString("session"),it);MemoryGame.restore(it.getJSONObject("game"))}}.getOrNull()?:return level
        return when {games.all{it.misses==0}->(level+1).coerceAtMost(6);games.count{it.misses>it.pairs*2}>=2->(level-1).coerceAtLeast(2);else->level}
    }
    fun targetProposal(records:List<JSONObject>,owner:String,kind:String,language:String,level:Int):Int {
        require(kind in TargetGame.kinds&&level in 1..6)
        val recent=records.filter{it.optString("patient")==owner&&it.optString("exercise")==kind&&it.optString("language")==language}
            .sortedBy{it.optLong("at")}.takeLast(3)
        if(recent.size!=3||recent.any{it.optString("outcome")!="COMPLETED"||it.optInt("level")!=level||it.optInt("help")!=0})return level
        val games=runCatching{recent.map{validate(owner,it.getString("session"),it);TargetGame.restore(it.getJSONObject("game"))}}.getOrNull()?:return level
        return when {games.all{it.misses==0}->(level+1).coerceAtMost(6);games.count{it.misses>it.hits}>=2->(level-1).coerceAtLeast(1);else->level}
    }
    fun puzzleProposal(records:List<JSONObject>,owner:String,language:String,level:Int,photo:String,fingerprint:String):Int {
        require(level in 1..6)
        val recent=records.filter{it.optString("patient")==owner&&it.optString("exercise")=="puzzle"&&it.optString("language")==language}
            .sortedBy{it.optLong("at")}.takeLast(3)
        if(recent.size!=3||recent.any{it.optString("outcome")!="COMPLETED"||it.optInt("level")!=level||it.optInt("help")!=0})return level
        val games=runCatching{recent.map{validate(owner,it.getString("session"),it);PhotoPuzzle.restore(it.getJSONObject("game"))}}.getOrNull()?:return level
        if(games.any{it.photo!=photo||it.fingerprint!=fingerprint})return level
        return when {games.all{it.misses==0}->(level+1).coerceAtMost(6);games.count{it.misses>it.hits}>=2->(level-1).coerceAtLeast(1);else->level}
    }
}
