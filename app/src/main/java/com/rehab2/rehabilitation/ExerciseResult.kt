package com.rehab2.rehabilitation

/** Data contract only; no inferred diagnosis or recovery percentage. Refusal is a distinct outcome. */
data class ExerciseResult(
    val eventId:String,
    val patientId:String,
    val sessionId:String,
    val exerciseId:String,
    val language:String,
    val difficulty:Int,
    val occurredAt:Long,
    val plannedDurationMs:Long?,
    val actualDurationMs:Long,
    val attempts:Int,
    val correct:Int,
    val incorrect:Int,
    val independent:Int,
    val assisted:Int,
    val responseTimesMs:List<Long>,
    val pauses:Int,
    val voluntarilyStopped:Boolean,
    val outcome:Outcome,
    val instructionLanguage:String=language,
    val presentation:String="recognition",
    val repetitions:Int=0,
    val helpType:String="none"
) {
    enum class Outcome { ACTIVE, PAUSED, COMPLETED, DECLINED, STOPPED, INTERRUPTED_BY_CALL, INTERRUPTED }
    init {
        java.util.UUID.fromString(patientId)
        require(eventId.isNotBlank()&&exerciseId.isNotBlank()&&language.isNotBlank())
        require(actualDurationMs>=0&&(plannedDurationMs==null||plannedDurationMs>=0)&&difficulty>=0&&pauses>=0)
        require(listOf(attempts,correct,incorrect,independent,assisted).all{it>=0})
        require(correct.toLong()+incorrect<=attempts&&independent.toLong()+assisted<=attempts)
        require(responseTimesMs.size<=attempts&&responseTimesMs.all{it>=0})
        require(instructionLanguage.isNotBlank()&&presentation.isNotBlank()&&repetitions>=0&&helpType in setOf("none","word","image","caregiver"))
        if(outcome==Outcome.DECLINED)require(attempts==0&&incorrect==0)
    }
}
