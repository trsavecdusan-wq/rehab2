package com.rehab2.settings

import org.json.JSONObject

object SettingsReviewReport {
    fun paragraphs(p:SettingsReview,number:Long,events:List<JSONObject>,language:String,secondary:String?):List<ReportDocument.Paragraph> {
        ReportDocument.validateLanguages(language,secondary)
        fun t(key:String)=ReportDocument.label("ui.$key",language,secondary)
        val specs=SettingsCatalog.all.filter{it.exportable&&!it.sensitive};val known=specs.map{it.id}
        val changed=linkedSetOf<String>()
        events.filter{it.optString("module")=="settings_audit"&&it.optString("source")=="guide"&&it.optString("transaction") in p.transactions}.forEach{e->
            val values=e.getJSONArray("changes");for(i in 0 until values.length()){val key=values.getJSONObject(i).getString("id");if(key in known)changed.add(key)}
        }
        val result=mutableListOf(ReportDocument.Paragraph("REHAB",22f,true),ReportDocument.Paragraph(t("reviewSummary"),18f,true),
            ReportDocument.Paragraph(t("reportNumber")+": "+number.toString().padStart(6,'0')),
            ReportDocument.Paragraph(t("reportRevision")+": "+p.revision),ReportDocument.Paragraph(t("reviewScope")))
        fun section(key:String,ids:Collection<String>){
            result.add(ReportDocument.Paragraph(t(key)+": "+L10n.number(ids.size,language),13f,true))
            if(ids.isEmpty())result.add(ReportDocument.Paragraph(t("none")))
            else specs.filter{it.id in ids}.forEach{result.add(ReportDocument.Paragraph(ReportDocument.label(it.title.key,language,secondary)))}
        }
        section("reviewReviewed",p.reviewed);section("reviewChanged",changed);section("reviewSkipped",p.skipped);section("reviewRemaining",p.remaining(known))
        return result
    }
}
