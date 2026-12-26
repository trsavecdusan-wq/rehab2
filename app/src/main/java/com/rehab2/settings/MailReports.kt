package com.rehab2.settings

import org.json.JSONArray
import org.json.JSONObject

/** Localized labels plus immutable original statements; translations are always a separate block. */
object MailReports {
    fun callHeader(language:String,patient:String,contact:String,caller:String,info:JSONObject,selections:List<String>):String {
        fun t(k:String)=L10n.text("mail.$k",language)
        fun date(key:String)=info.optLong(key).takeIf{it>0}?.let{L10n.date(it,language)}?:t("unconfirmed")
        val accepted=info.optLong("acceptedAt");val ended=info.optLong("endedAt")
        val duration=if(accepted>0&&ended>=accepted&&!info.optBoolean("timingEstimated"))L10n.number((ended-accepted)/1000,language)+" "+L10n.text("unit.s",language) else t("unconfirmed")
        return (if(info.optBoolean("timingEstimated"))t("estimated")+"\n\n" else "")+t("callTitle")+"\n"+
            t("caller")+": "+ifName(caller=="patient",patient,contact)+"\n"+t("callee")+": "+ifName(caller=="patient",contact,patient)+"\n"+
            t("started")+": "+date("startedAt")+"\n"+t("accepted")+": "+date("acceptedAt")+"\n"+t("ended")+": "+date("endedAt")+"\n"+t("duration")+": "+duration+"\n"+
            t("zone")+": "+java.util.TimeZone.getDefault().id+"\n"+t("transcription")+": "+t(if(info.optBoolean("transcription"))"transcriptionOn" else "transcriptionOff")+"\n\n"+
            t("selections")+"\n"+L10n.text("ui.original",language)+":\n"+selections.joinToString("\n").ifBlank{t("noSelections")}+"\n\n"
    }
    private fun ifName(test:Boolean,a:String,b:String)=if(test)a else b
    private val draftFields=listOf("label","speech","motif","reason","placement","meaning")
    private fun draftContent(p:JSONObject,language:String):JSONObject?=p.optJSONObject("content")?.optJSONObject(language)
        ?.takeIf { content -> draftFields.all { content.optString(it).isNotBlank() } }
    private fun legacyDraft(p:JSONObject)=JSONObject().put("label",p.optString("labelSl"))
        .put("speech",p.optString("speechSl")).put("motif",p.optString("motif"))
        .put("reason",p.optString("reason")).put("placement",p.optString("placementSl")).put("meaning",p.optString("meaningSl"))
    fun callBody(language:String,rows:List<JSONObject>,proposals:JSONArray,unavailable:Boolean,synthetic:Boolean):String {
        fun t(k:String)=L10n.text("mail.$k",language)
        val drafts=(0 until proposals.length()).joinToString("\n\n"){i->val p=proposals.getJSONObject(i)
            val localized=draftContent(p,language)
            val content=localized?:legacyDraft(p)
            t("draft")+" "+L10n.number(i+1,language)+": "+content.optString("label")+"\n"+
                (if(localized==null)t("draftOriginal")+"\n"+(if(language!="sl")t("translationMissing")+"\n" else "") else "")+
                listOf("meaning","placement","speech","motif","reason").joinToString("\n"){t(it)+": "+content.optString(it)}+"\n"+
                t("quote")+": "+p.optString("question")+"\n"+(if(p.optString("imageJpeg").isNotBlank())t("attachment")+" draft-${i+1}.jpg" else t("noImage"))
        }
        return (if(synthetic)t("synthetic")+"\n\n" else "")+t("reviewNotice")+"\n\n"+t("drafts")+"\n"+drafts+"\n\n"+t("partial")+"\n"+(if(unavailable)t("unavailable")+"\n" else "")+
            rows.joinToString("\n\n"){r->val source=r.optString("source");t("source")+": "+when(source){"patient","patient_microphone"->t("patientSource");"peer","peer_microphone"->t(if(r.optString("speaker")=="guest")"guestSource" else "peerSource");"communicator_text"->t("communicatorSource");"synthetic_test"->t("syntheticSource");else->t("unknownSource")}+"\n"+
                L10n.text("ui.original",language)+" ["+r.optString("language")+"]: "+r.optString("text")+
                (if(r.optString("language").substringBefore('-').equals(language,ignoreCase=true))"" else "\n"+L10n.text("mail.translationIn",language,"language" to L10n.languageName(language,language))+": "+
                    (r.optJSONObject("translations")?.optString(language).orEmpty().ifBlank { if(language=="sl")r.optString("translationSl") else "" }).ifBlank{t("translationMissing")})}+"\n"
    }
    fun missed(language:String,caller:String,callee:String,at:Long):String {
        fun t(k:String)=L10n.text("mail.$k",language)
        return t("missedTitle")+"\n"+t("caller")+": "+caller+"\n"+t("callee")+": "+callee+"\n"+t("started")+": "+L10n.date(at,language)+"\n"+t("missedDetail")
    }
    fun header(language:String,version:String,patient:String,at:Long,state:JSONObject):String {
        fun t(k:String)=L10n.text("mail.$k",language)
        return "REHAB $version\n"+t("started")+": "+L10n.date(at,language)+"\n"+t("patientId")+": "+patient+"\n"+t("observationNotice")+"\n"+listOf("microphone","camera","video","ai").joinToString("\n"){t(it)+": "+L10n.text(if(state.optBoolean(it))"value.on" else "value.off",language)}+"\n"
    }
}
