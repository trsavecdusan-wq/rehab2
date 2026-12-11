package com.rehab2.settings

import com.rehab2.data.RehabDatabase
import org.json.JSONObject

/** Language is supplied by the recipient/document owner, never implicitly by the patient. */
object ClinicalReports {
    fun pdf(number:Long,period:JSONObject,sessions:List<RehabDatabase.Record>,language:String,secondary:String?,includeNotes:Boolean):ByteArray {
        fun t(key:String)=ReportDocument.label("clinical.$key",language,secondary)
        fun date(at:Long)=L10n.date(at,language)+(secondary?.let{" / "+L10n.date(at,it)}?:"")
        fun amount(value:Long,unit:String)=L10n.number(value,language)+" "+L10n.text("unit.$unit",language)+(secondary?.let{" / "+L10n.number(value,it)+" "+L10n.text("unit.$unit",it)}?:"")
        val rows=mutableListOf(ReportDocument.Paragraph("REHAB — "+t("title"),20f,true),ReportDocument.Paragraph(t("recordNumber")+": "+number.toString().padStart(6,'0')),
            ReportDocument.Paragraph(t("start")+": "+date(period.getLong("start"))),ReportDocument.Paragraph(t("planned")+": "+amount(period.optLong("plannedDays"),"days")),
            ReportDocument.Paragraph(t("visits")+": "+L10n.number(sessions.size,language)),ReportDocument.Paragraph(t("limits")))
        sessions.forEach{s->val value=s.value;rows.add(ReportDocument.Paragraph(date(value.getLong("start")),13f,true));rows.add(ReportDocument.Paragraph(t("duration")+": "+if(!value.has("actualMs")||value.isNull("actualMs"))t("unconfirmed") else amount(value.getLong("actualMs")/1000,"s")))
            val state=value.optString("state");rows.add(ReportDocument.Paragraph(t("status")+": "+t(if(state=="complete")"complete" else "active")))
            if(includeNotes&&value.optString("notes").isNotBlank()){rows.add(ReportDocument.Paragraph(ReportDocument.label("ui.original",language,secondary),11f,true));rows.add(ReportDocument.Paragraph(value.getString("notes")))}
        };return ReportDocument.pdf(rows,language,secondary)
    }
    fun csv(number:Long,sessions:List<RehabDatabase.Record>,language:String):ByteArray {
        L10n.requireLanguage(language)
        val keys=listOf("record_number","start_epoch_ms","actual_ms","status")
        val rows=mutableListOf(listOf("#REHAB_CLINICAL","1",language),keys,keys.map{L10n.text("clinical.csv.$it",language)})
        sessions.forEach{s->val value=s.value;rows.add(listOf(number.toString(),value.getLong("start").toString(),if(value.has("actualMs")&&!value.isNull("actualMs"))value.getLong("actualMs").toString() else "",value.optString("state")))}
        return SafeCsv.write(rows).toByteArray(Charsets.UTF_8)
    }
}
