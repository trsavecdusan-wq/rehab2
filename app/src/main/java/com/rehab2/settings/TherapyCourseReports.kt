package com.rehab2.settings

import com.rehab2.data.RehabDatabase
import com.rehab2.patient.TherapyCourseStore
import java.util.TimeZone

object TherapyCourseReports {
    fun summary(metrics:TherapyCourseStore.Companion.Metrics,language:String):List<Pair<String,String>> {
        fun days(n:Long?)=n?.let{L10n.measure(it,"days",language)}?:L10n.text("ui.unknown",language)
        return listOf("rehab.duration" to days(metrics.elapsedDays),"rehab.active" to days(metrics.activeDays),"rehab.paused" to days(metrics.pausedDays),
            "therapy.completedVisits" to L10n.number(metrics.completedVisits,language),"therapy.knownActual" to L10n.measure(metrics.knownActualMs/1000,"s",language),
            "therapy.unknownDurations" to L10n.number(metrics.unknownDurations,language),"therapy.sinceVisit" to days(metrics.daysSinceVisit),"therapy.untilPlanned" to days(metrics.daysUntilPlanned))
    }
    fun pdf(number:Long,record:RehabDatabase.Record,sessions:List<RehabDatabase.Record>,language:String,secondary:String?,reference:String,originals:Boolean,zone:TimeZone):ByteArray {
        ReportDocument.validateLanguages(language,secondary)
        val v=record.value;val metrics=TherapyCourseStore.metrics(record.id,v,sessions,reference,zone)
        fun label(key:String)=ReportDocument.label(key,language,secondary)
        fun date(value:String)=if(value.isEmpty())label("ui.unknown") else L10n.calendarDate(value,language)+(secondary?.let{" / "+L10n.calendarDate(value,it)}?:"")
        val rows=mutableListOf(ReportDocument.Paragraph("REHAB — "+label("therapy.courses"),20f,true),
            ReportDocument.Paragraph(label("clinical.recordNumber")+": "+number.toString().padStart(6,'0')),
            ReportDocument.Paragraph(label("patient.referenceDate")+": "+date(reference)),ReportDocument.Paragraph(label("therapy.timeZone")+": "+zone.id),
            ReportDocument.Paragraph(label("therapy.type."+v.getString("type")),15f,true))
        for((field,key) in listOf("startDate" to "therapy.start","endDate" to "therapy.end","plannedEndDate" to "therapy.plannedEnd"))rows.add(ReportDocument.Paragraph(label(key)+": "+date(v.getString(field))))
        if(v.getBoolean("archived"))rows.add(ReportDocument.Paragraph(label("patient.eventCsv.archived")))
        val translated=secondary?.let{summary(metrics,it).toMap()}
        summary(metrics,language).forEach{(key,value)->rows.add(ReportDocument.Paragraph(label(key)+": "+value+(translated?.get(key)?.let{" / $it"}?:"")))}
        rows.add(ReportDocument.Paragraph(label("therapy.help")))
        if(originals)for((field,key) in listOf("provider" to "therapy.provider","goals" to "therapy.goals","notes" to "patient.eventField.notes"))if(v.optString(field).isNotEmpty()) {
            rows.add(ReportDocument.Paragraph(label(key)+" • "+label("ui.original"),12f,true));rows.add(ReportDocument.Paragraph(v.getString(field)))
        }
        rows.add(ReportDocument.Paragraph(label("therapy.visitHistory"),15f,true))
        for(visit in TherapyCourseStore.completedVisits(record.id,sessions,reference,zone).sortedBy{it.value.getLong("start")}) {
            val source=visit.value
            val group="visit_"+visit.id
            fun stamp(field:String)=L10n.date(source.getLong(field),language,zone)+(secondary?.let{" / "+L10n.date(source.getLong(field),it,zone)}?:"")
            rows.add(ReportDocument.Paragraph(stamp("start")+" → "+stamp("end"),12f,true,group))
            val raw=source.opt("actualMs");val ms=if(raw is Int||raw is Long)(raw as Number).toLong().takeIf{it>=0} else null
            fun duration(code:String)=ms?.let{L10n.measure(it/1000,"s",code)}?:L10n.text("clinical.unconfirmed",code)
            rows.add(ReportDocument.Paragraph(label("clinical.duration")+": "+duration(language)+(secondary?.let{" / "+duration(it)}?:""),group=group))
            if(originals&&source.optString("notes").isNotEmpty()) {rows.add(ReportDocument.Paragraph(label("ui.original"),11f,true,group));rows.add(ReportDocument.Paragraph(source.getString("notes"),group=group))}
        }
        return ReportDocument.pdf(rows,language,secondary)
    }
    fun csv(number:Long,record:RehabDatabase.Record,sessions:List<RehabDatabase.Record>,language:String,reference:String,originals:Boolean,zone:TimeZone):ByteArray {
        L10n.requireLanguage(language);val v=record.value;val m=TherapyCourseStore.metrics(record.id,v,sessions,reference,zone)
        val columns=linkedMapOf("record_number" to "clinical.recordNumber","period_id" to "rehab.csv.period_id","revision" to "patient.eventCsv.revision",
            "reference_date" to "patient.referenceDate","zone" to "therapy.timeZone","type" to "therapy.csv.type","start_date" to "therapy.start",
            "end_date" to "therapy.end","planned_end_date" to "therapy.plannedEnd","elapsed_days" to "rehab.csv.elapsed_days","active_days" to "rehab.csv.active_days",
            "paused_days" to "rehab.csv.paused_days","completed_visits" to "therapy.completedVisits","known_actual_ms" to "therapy.csv.known_actual_ms",
            "unknown_durations" to "therapy.unknownDurations","days_since_visit" to "therapy.csv.days_since_visit","days_until_planned" to "therapy.csv.days_until_planned",
            "pauses" to "rehab.csv.pauses","archived" to "patient.eventCsv.archived")
        val values=mutableListOf(number.toString(),record.id,record.revision.toString(),reference,zone.id,v.getString("type"),v.getString("startDate"),v.getString("endDate"),v.getString("plannedEndDate"),
            m.elapsedDays.toString(),m.activeDays.toString(),m.pausedDays.toString(),m.completedVisits.toString(),m.knownActualMs.toString(),m.unknownDurations.toString(),
            m.daysSinceVisit?.toString().orEmpty(),m.daysUntilPlanned?.toString().orEmpty(),v.getJSONArray("pauses").toString(),v.getBoolean("archived").toString())
        if(originals)for((field,key) in listOf("provider" to "therapy.provider","goals" to "therapy.goals","notes" to "patient.eventField.notes")){columns[field]=key;values.add(v.getString(field))}
        return SafeCsv.write(listOf(listOf("#REHAB_THERAPY_COURSE","1",language),columns.keys.toList(),columns.values.map{L10n.text(it,language)},values)).toByteArray(Charsets.UTF_8)
    }
}
