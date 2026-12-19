package com.rehab2.aac

import android.content.Context
import com.rehab2.aac.ai.AacObservation
import com.rehab2.patient.UsageStore
import com.rehab2.rehabilitation.LearningRepository
import com.rehab2.rehabilitation.PersonalGuide

/** Background use only. Never retain question text, image paths or a UI context. */
internal class AnswerMemory private constructor(private val context:Context,private val owner:String,
    private val lang:String,private val permission:UsageStore.Permission,private val started:Long,
    val ids:List<String>,private val channel:String) {
    companion object {
        fun offer(c:Context,owner:String,lang:String,ids:List<String>,channel:String="ambient"):AnswerMemory?=runCatching {
            if(owner.isBlank() || lang !in setOf("sl","uk") || ids.isEmpty() ||
                ids.any{it !in PersonalGuide.answerIds} || AacObservation.enabledPatient(c)!=owner)return null
            val start=System.currentTimeMillis()
            LearningRepository(c).use {
                val guide=PersonalGuide(it.db,owner)
                val p=guide.permission()
                if(!p.enabled)return null
                val ranked=guide.rankAnswers(ids,channel)
                if(guide.permission()!=p || AacObservation.enabledPatient(c)!=owner)return null
                AnswerMemory(c.applicationContext,owner,lang,p,start,ranked,channel)
            }
        }.getOrNull()
    }

    fun chosen(id:String) {
        if(id !in ids)return
        runCatching {
            if(AacObservation.enabledPatient(context)!=owner)return
            LearningRepository(context).use{
                PersonalGuide(it.db,owner).answer(id,lang,permission,started,channel)
            }
        }
    }
}
