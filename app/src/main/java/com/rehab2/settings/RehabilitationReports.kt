package com.rehab2.settings

import com.rehab2.data.RehabDatabase
import com.rehab2.patient.PatientDates
import com.rehab2.patient.RehabilitationStore

object RehabilitationReports {
    private fun selected(records:List<RehabDatabase.Record>,reference:String):List<RehabDatabase.Record> {
        require(PatientDates.parse(reference)!=null)
        return records.filter{PatientDates.daysBetween(it.value.optString("startDate"),reference)!=null}
    }
    fun pdf(number:Long,records:List<RehabDatabase.Record>,language:String,secondary:String?,reference:String,originals:Boolean):ByteArray {
        ReportDocument.validateLanguages(language,secondary)
        val source=selected(records,reference)
        fun label(key:String)=ReportDocument.label(key,language,secondary)
        fun date(value:String)=L10n.calendarDate(value,language)+(secondary?.let{" / "+L10n.calendarDate(value,it)}?:"")
        fun days(value:Long)=L10n.measure(value,"days",language)+(secondary?.let{" / "+L10n.measure(value,"days",it)}?:"")
        val rows=mutableListOf(ReportDocument.Paragraph("REHAB — "+label("rehab.courses"),20f,true),
            ReportDocument.Paragraph(label("clinical.recordNumber")+": "+number.toString().padStart(6,'0')),
            ReportDocument.Paragraph(label("patient.referenceDate")+": "+date(reference)),ReportDocument.Paragraph(label("rehab.help")),
            ReportDocument.Paragraph(label("rehab.totalActive")+": "+days(RehabilitationStore.totalActive(source,reference)),13f,true))
        source.forEach{record->
            val v=record.value;val duration=RehabilitationStore.duration(v,reference)
            rows.add(ReportDocument.Paragraph(date(v.getString("startDate"))+" → "+v.optString("endDate").takeIf{it.isNotEmpty()}.let{if(it==null)label("rehab.ongoing") else date(it)},14f,true))
            for((key,value) in listOf("rehab.duration" to duration.elapsed,"rehab.active" to duration.active,"rehab.paused" to duration.paused))rows.add(ReportDocument.Paragraph(label(key)+": "+days(value)))
            duration.sinceEnd?.let{rows.add(ReportDocument.Paragraph(label("rehab.sinceEnd")+": "+days(it)))}
            if(v.optBoolean("archived"))rows.add(ReportDocument.Paragraph(label("patient.eventCsv.archived")))
            val pauses=v.getJSONArray("pauses")
            for(i in 0 until pauses.length()){val p=pauses.getJSONObject(i);rows.add(ReportDocument.Paragraph(label("rehab.paused")+": "+date(p.getString("start"))+" → "+p.getString("end").takeIf{it.isNotEmpty()}.let{if(it==null)label("rehab.ongoing") else date(it)}))}
            if(originals)for(key in listOf("provider","notes"))if(v.optString(key).isNotEmpty()) {
                rows.add(ReportDocument.Paragraph(label("patient.eventField.$key")+" • "+label("ui.original"),11f,true));rows.add(ReportDocument.Paragraph(v.getString(key)))
            }
        }
        return ReportDocument.pdf(rows,language,secondary)
    }
    fun csv(number:Long,records:List<RehabDatabase.Record>,language:String,reference:String,originals:Boolean):ByteArray {
        L10n.requireLanguage(language);val source=selected(records,reference)
        val columns=listOf("record_number","period_id","revision","start_date","end_date","reference_date","elapsed_days","active_days","paused_days","pauses","archived")+
            if(originals)listOf("provider","notes") else emptyList()
        val clinical=setOf("period_id","start_date","end_date","elapsed_days","active_days","paused_days","pauses")
        val rows=mutableListOf(listOf("#REHAB_REHABILITATION","1",language),columns,columns.map{L10n.text((if(it in clinical)"rehab.csv." else "patient.eventCsv.")+it,language)})
        source.forEach{record->val v=record.value;val duration=RehabilitationStore.duration(v,reference)
            rows.add(listOf(number.toString(),record.id,record.revision.toString(),v.getString("startDate"),v.getString("endDate"),reference,duration.elapsed.toString(),duration.active.toString(),duration.paused.toString(),v.getJSONArray("pauses").toString(),v.getBoolean("archived").toString())+
                if(originals)listOf(v.getString("provider"),v.getString("notes")) else emptyList())
        }
        return SafeCsv.write(rows).toByteArray(Charsets.UTF_8)
    }
}
