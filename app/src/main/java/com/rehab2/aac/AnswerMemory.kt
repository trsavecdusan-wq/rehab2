package com.rehab2.aac

import android.content.Context
import com.rehab2.rehabilitation.ChoiceOrigin
import com.rehab2.aac.ai.AacObservation
import com.rehab2.patient.UsageStore
import com.rehab2.rehabilitation.LearningRepository
import com.rehab2.rehabilitation.PersonalGuide
import com.rehab2.rehabilitation.AnswerPolicy
import com.rehab2.rehabilitation.AnswerTierSession

/** Background use only. Never retain question text, image paths or a UI context. */
internal class AnswerMemory private constructor(private val context:Context,private val owner:String,
    private val lang:String,private val permission:UsageStore.Permission,private val started:Long,
    val ids:List<String>,private val channel:String,private val ticket:Long,private val observation:Long) {
    private val used=java.util.concurrent.atomic.AtomicBoolean()
    fun active()=ChoiceOrigin.accepts(owner,ticket) && AacObservation.stillEnabled(owner,observation)
    companion object {
        fun offer(c:Context,owner:String,lang:String,ids:List<String>,ticket:Long?,channel:String="ambient",
                  capture:()->Boolean):AnswerMemory?=runCatching {
            if(owner.isBlank() || lang !in setOf("sl","uk") || ids.isEmpty() ||
                ids.any{it !in PersonalGuide.answerIds})return null
            if(ticket==null || !ChoiceOrigin.accepts(owner,ticket))return null
            val observation=AacObservation.snapshot(c,owner)?:return null
            val start=System.currentTimeMillis()
            if(!capture())return null
            val optional=AnswerTierSession.attached()
            val result=LearningRepository(c).use { repo ->
                val guide=PersonalGuide(repo.db,owner)
                fun offerNow():AnswerMemory? {
                    val p=guide.permission()
                    if(!p.enabled || !guide.answerSetting().enabled || !ChoiceOrigin.accepts(owner,ticket) ||
                        !AacObservation.stillEnabled(owner,observation))return null
                    val refinement=if(!optional)null else AnswerTierSession.forQuestion(
                        AnswerPolicy.Session(owner,p.revision,guide.since(),true,language=lang,channel=channel,actor=ticket),
                        ids
                    ){capture() && AacObservation.stillEnabled(owner,observation)}
                    val ranked=guide.rankAnswers(ids,channel,lang,refinement)
                    if(optional && (guide.permission()!=p || !guide.answerSetting().enabled))return null
                    return AnswerMemory(c.applicationContext,owner,lang,p,start,ranked,channel,ticket,observation)
                }
                // The optional worker must be able to re-read permission. Never
                // keep an Android database transaction open while waiting on it.
                if(!optional)repo.db.atomic{offerNow()} else offerNow()
            }
            result?.takeIf{capture() && it.active() && AacObservation.snapshot(c,owner)==observation}
        }.getOrNull()
    }

    fun pending(id:String):ChoiceOrigin.Reply? {
        if(id !in ids || !active() || !used.compareAndSet(false,true))return null
        return ChoiceOrigin.Reply(owner,ticket,id)
    }
    fun delivered(reply:ChoiceOrigin.Reply,kind:String,permitted:()->Boolean) {
        if(reply.owner!=owner || reply.ticket!=ticket || reply.id !in ids || !reply.completed(kind))return
        if(!active() || !permitted())return
        runCatching {
            if(AacObservation.snapshot(context,owner)!=observation)return
            LearningRepository(context).use{
                PersonalGuide(it.db,owner).answer(reply.id,lang,permission,started,channel){active() && permitted()}
            }
        }
    }
}
