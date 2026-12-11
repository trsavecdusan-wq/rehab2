package com.rehab2.rehabilitation

import org.json.JSONObject

/** Pseudonymised activity and private original strokes stay in the same encrypted result. */
object DrawingRecord {
    fun validate(owner:String,id:String,v:JSONObject):ExerciseResult {
        require(v.getString("module")=="drawing"&&v.getString("patient")==owner&&v.getString("session")==id)
        java.util.UUID.fromString(id);require(v.getLong("generation")>0&&v.getLong("sequence")>0&&v.getLong("at")>0)
        val doc=DrawingDocument.restore(v.getJSONObject("drawing"));val help=v.getInt("help");require(help in 0..100000)
        val outcome=ExerciseResult.Outcome.valueOf(v.getString("outcome"))
        return ExerciseResult(id,owner,id,"drawing_"+doc.motif,v.getString("language"),0,v.getLong("at"),null,v.getLong("durationMs"),
            0,0,0,0,0,emptyList(),v.getInt("pauses"),outcome==ExerciseResult.Outcome.STOPPED,outcome,
            presentation=doc.mode,helpType=if(help>0)"image" else "none")
    }
}
