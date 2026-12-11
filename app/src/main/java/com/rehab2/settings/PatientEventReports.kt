package com.rehab2.settings

import com.rehab2.data.RehabDatabase
import com.rehab2.patient.PatientDates

/** Protected manual export. Original prose is explicitly opted in; no automatic mail task. */
object PatientEventReports {
    fun pdf(number:Long,records:List<RehabDatabase.Record>,language:String,secondary:String?,reference:String,originals:Boolean):ByteArray {
        ReportDocument.validateLanguages(language,secondary);require(PatientDates.parse(reference)!=null)
        fun label(key:String)=ReportDocument.label(key,language,secondary)
        fun date(value:String)=L10n.calendarDate(value,language)+(secondary?.let{" / "+L10n.calendarDate(value,it)}?:"")
        val rows=mutableListOf(ReportDocument.Paragraph("REHAB — "+label("patient.timeline"),20f,true),
            ReportDocument.Paragraph(label("clinical.recordNumber")+": "+number.toString().padStart(6,'0')),
            ReportDocument.Paragraph(label("patient.referenceDate")+": "+date(reference)),ReportDocument.Paragraph(label("patient.eventPrivacy")))
        records.filter{PatientDates.daysBetween(it.value.optString("date"),reference)!=null}.forEach {record->
            val v=record.value;val day=v.getString("date");val elapsed=PatientDates.daysBetween(day,reference)!!
            rows.add(ReportDocument.Paragraph(label("patient.eventType."+v.getString("type")),14f,true))
            rows.add(ReportDocument.Paragraph(date(day)))
            if(v.optBoolean("archived"))rows.add(ReportDocument.Paragraph(label("patient.eventCsv.archived")))
            if(v.optString("time").isNotEmpty())rows.add(ReportDocument.Paragraph(label("patient.eventField.time")+": "+v.getString("time")+" ("+v.getString("zone")+")"))
            fun duration(code:String)=L10n.text("patient.daysSince",code,"value" to L10n.number(elapsed,code))
            rows.add(ReportDocument.Paragraph(duration(language)+(secondary?.let{" / "+duration(it)}?:"")))
            if(originals)for(key in listOf("description","notes","provider")) {
                val value=v.optString(key);if(value.isNotEmpty()){
                    rows.add(ReportDocument.Paragraph(label("patient.eventField.$key")+" • "+label("ui.original"),11f,true))
                    rows.add(ReportDocument.Paragraph(value))
                }
            }
        }
        return ReportDocument.pdf(rows,language,secondary)
    }
    fun csv(number:Long,records:List<RehabDatabase.Record>,language:String,reference:String,originals:Boolean):ByteArray {
        L10n.requireLanguage(language);require(PatientDates.parse(reference)!=null)
        val keys=listOf("record_number","event_id","revision","type","date","time","zone","reference_date","elapsed_days","archived")+
            if(originals)listOf("description","notes","provider") else emptyList()
        val rows=mutableListOf(listOf("#REHAB_EVENTS","1",language),keys,keys.map{L10n.text("patient.eventCsv.$it",language)})
        records.filter{PatientDates.daysBetween(it.value.optString("date"),reference)!=null}.forEach {record->
            val v=record.value
            rows.add(listOf(number.toString(),record.id,record.revision.toString(),v.getString("type"),v.getString("date"),v.optString("time"),v.optString("zone"),reference,PatientDates.daysBetween(v.getString("date"),reference).toString(),v.optBoolean("archived").toString())+
                if(originals)listOf(v.optString("description"),v.optString("notes"),v.optString("provider")) else emptyList())
        }
        return SafeCsv.write(rows).toByteArray(Charsets.UTF_8)
    }
}
