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
            else->throw IllegalArgumentException("UNKNOWN_GAME")
        }
        val helped=v.getInt("help");require(helped in 0..100000)
        val outcome=ExerciseResult.Outcome.valueOf(v.getString("outcome"))
        if(outcome==ExerciseResult.Outcome.COMPLETED)require(if(kind=="memory")MemoryGame.restore(game).complete else FallingBlocks.restore(game).finished)
        return ExerciseResult(id,owner,id,kind,v.getString("language"),v.getInt("level"),v.getLong("at"),null,v.getLong("durationMs"),
            counts.first,counts.second,counts.third,0,0,emptyList(),v.getInt("pauses"),outcome==ExerciseResult.Outcome.STOPPED,outcome,
            presentation=if(kind=="memory")"pair_recognition" else "shape_placement",helpType=if(helped>0)"image" else "none")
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
}
