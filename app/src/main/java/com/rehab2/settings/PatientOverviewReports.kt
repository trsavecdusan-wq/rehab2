package com.rehab2.settings

import com.rehab2.patient.PatientOverview
import java.util.TimeZone

/** One projection supplies the protected screen, multilingual PDF and machine-stable CSV.
 * No names, birth date, arbitrary audit payloads or secrets are exported by default. */
object PatientOverviewReports {
    fun date(entry:PatientOverview.Entry,language:String):String = entry.instant?.let{L10n.date(it,language,TimeZone.getTimeZone(entry.zone))}
        ?: (L10n.calendarDate(entry.date,language)+if(entry.time.isEmpty())"" else " • ${entry.time} (${entry.zone})")
    fun title(entry:PatientOverview.Entry,language:String)=L10n.text(entry.title,language)+(entry.detail?.let{" • "+L10n.text(it,language)}?:"")
    fun summary(view:PatientOverview.View,language:String,includeAge:Boolean):List<Pair<String,String>> = buildList {
        if(includeAge)add("patient.ageAtReference" to (view.age?.let{L10n.quantity("patient.years",it.toLong(),language)}?:L10n.text("ui.unknown",language)))
        view.rehabilitationDays?.let{add("overview.rehabilitationUnion" to L10n.measure(it,"days",language))}
        view.lastActivity?.let{add("overview.lastActivity" to L10n.date(it,language,TimeZone.getTimeZone(view.zone)))}
        addAll(PatientUsageReports.summary(view.usage,language,TimeZone.getTimeZone(view.zone)))
    }
    fun pdf(source:PatientOverview.Source,view:PatientOverview.View,comparison:PatientOverview.View?,language:String,secondary:String?,originals:Boolean,age:Boolean):ByteArray {
        ReportDocument.validateLanguages(language,secondary)
        require(source.owner==view.owner){"PATIENT_MISMATCH"}
        if(comparison!=null)require(comparison.owner==view.owner&&comparison.reference<=view.reference&&comparison.zone==view.zone&&comparison.includeArchived==view.includeArchived)
        fun label(key:String)=ReportDocument.label(key,language,secondary)
        fun bilingual(block:(String)->String)=block(language)+(secondary?.let{" / "+block(it)}?:"")
        val rows=mutableListOf(ReportDocument.Paragraph("REHAB — "+label("overview.title"),20f,true),
            ReportDocument.Paragraph(label("clinical.recordNumber")+": "+source.number.toString().padStart(6,'0')),
            ReportDocument.Paragraph(label("patient.referenceDate")+": "+bilingual{L10n.calendarDate(view.reference,it)}),
            ReportDocument.Paragraph(label("therapy.timeZone")+": "+view.zone),ReportDocument.Paragraph(label("overview.help")))
        if(view.from.isNotEmpty())rows.add(ReportDocument.Paragraph(label("overview.from")+": "+bilingual{L10n.calendarDate(view.from,it)}))
        rows.add(ReportDocument.Paragraph(label(if(view.category.isEmpty())"overview.allCategories" else "overview.category.${view.category}")))
        rows.add(ReportDocument.Paragraph(label("patient.eventCsv.archived")+": "+label(if(view.includeArchived)"value.yes" else "value.no")))
        fun overview(value:PatientOverview.View) {
            rows.add(ReportDocument.Paragraph(bilingual{L10n.calendarDate(value.reference,it)},15f,true))
            val other=secondary?.let{summary(value,it,age).toMap()}
            summary(value,language,age).forEach{(key,text)->rows.add(ReportDocument.Paragraph(label(key)+": "+text+(other?.get(key)?.let{" / $it"}?:"")))}
            for(course in value.courses) {
                val v=course.record.value
                rows.add(ReportDocument.Paragraph(label("therapy.type."+v.getString("type"))+" • "+bilingual{L10n.calendarDate(v.getString("startDate"),it)},12f,true))
                val translations=secondary?.let{TherapyCourseReports.summary(course.metrics,it).toMap()}
                TherapyCourseReports.summary(course.metrics,language).forEach{(key,text)->rows.add(ReportDocument.Paragraph(label(key)+": "+text+(translations?.get(key)?.let{" / $it"}?:"")))}
                if(originals&&v.optString("goals").isNotEmpty())rows.add(ReportDocument.Paragraph(label("therapy.goals")+" • "+label("ui.original")+": "+v.getString("goals")))
            }
        }
        if(comparison!=null){rows.add(ReportDocument.Paragraph(label("overview.comparison"),15f,true));overview(comparison)}
        overview(view)
        rows.add(ReportDocument.Paragraph(label("overview.usageUnknown")))
        if(view.invalidSources>0)rows.add(ReportDocument.Paragraph(label("overview.invalidSources")+": "+L10n.number(view.invalidSources,language)))
        rows.add(ReportDocument.Paragraph(label("overview.timeline"),16f,true))
        if(view.entries.isEmpty())rows.add(ReportDocument.Paragraph(label("overview.empty")))
        for(entry in view.entries) {
            rows.add(ReportDocument.Paragraph(bilingual{date(entry,it)}+" — "+bilingual{title(entry,it)},12f,true))
            if(entry.archived)rows.add(ReportDocument.Paragraph(label("patient.eventCsv.archived")))
            if(entry.sourceKind=="session")rows.add(ReportDocument.Paragraph(label("clinical.duration")+": "+bilingual{code->entry.actualMs?.let{L10n.measure(it/1000,"s",code)}?:L10n.text("clinical.unconfirmed",code)}))
            if(originals)entry.originals.forEach{(key,value)->rows.add(ReportDocument.Paragraph(label(key)+" • "+label("ui.original")+": "+value))}
        }
        val games=GameReports.rows(source,view)
        if(games.isNotEmpty()){
            rows.add(ReportDocument.Paragraph(label("gameReport.title"),16f,true));rows.add(ReportDocument.Paragraph(label("gameReport.meaning")))
            if(games.size>100)rows.add(ReportDocument.Paragraph(label("gameReport.limit")))
            for(game in games.take(100)){
                val group="game_"+game.id
                rows.add(ReportDocument.Paragraph(label("games.${game.kind}.title"),13f,true,group))
                val other=secondary?.let{GameReports.summary(game,it,TimeZone.getTimeZone(view.zone)).toMap()}
                GameReports.summary(game,language,TimeZone.getTimeZone(view.zone)).forEach{(key,text)->rows.add(ReportDocument.Paragraph(label(key)+": "+text+(other?.get(key)?.let{" / $it"}?:""),group=group))}
            }
        }
        val drawings=DrawingReports.rows(source,view)
        if(drawings.isNotEmpty()){
            rows.add(ReportDocument.Paragraph(label("drawingReport.title"),16f,true));rows.add(ReportDocument.Paragraph(label("drawing.meaning")))
            if(drawings.size>100)rows.add(ReportDocument.Paragraph(label("gameReport.limit")))
            for(drawing in drawings.take(100)){
                val other=secondary?.let{DrawingReports.summary(drawing,it,TimeZone.getTimeZone(view.zone)).toMap()}
                DrawingReports.summary(drawing,language,TimeZone.getTimeZone(view.zone)).forEach{(key,text)->rows.add(ReportDocument.Paragraph(label(key)+": "+text+(other?.get(key)?.let{" / $it"}?:""),group="drawing_"+drawing.id))}
            }
        }
        return ReportDocument.pdf(rows,language,secondary)
    }
    fun csv(source:PatientOverview.Source,view:PatientOverview.View,language:String,originals:Boolean):ByteArray {
        L10n.requireLanguage(language)
        require(source.owner==view.owner){"PATIENT_MISMATCH"}
        val columns=linkedMapOf("record_number" to "clinical.recordNumber","reference_date" to "patient.referenceDate","from_date" to "overview.from",
            "display_zone" to "therapy.timeZone","source_kind" to "overview.csv.sourceKind","source_id" to "overview.csv.sourceId",
            "revision" to "patient.eventCsv.revision","event_part" to "overview.csv.part","category" to "overview.csv.category","date" to "patient.eventField.date",
            "civil_time" to "patient.eventField.time","source_zone" to "patient.eventField.zone","instant_ms" to "overview.csv.instant",
            "title_key" to "overview.csv.titleKey","title" to "overview.csv.title","archived" to "patient.eventCsv.archived","actual_ms" to "therapy.csv.known_actual_ms")
        if(originals)columns["originals"]="ui.original"
        val rows=mutableListOf(listOf("#REHAB_PATIENT_TIMELINE","1",language),columns.keys.toList(),columns.values.map{L10n.text(it,language)})
        for(e in view.entries) {
            val row=mutableListOf(source.number.toString(),view.reference,view.from,view.zone,e.sourceKind,e.sourceId,e.revision.toString(),e.part,e.category,e.date,e.time,e.zone,
                e.instant?.toString().orEmpty(),e.title,title(e,language),e.archived.toString(),e.actualMs?.toString().orEmpty())
            if(originals)row.add(org.json.JSONObject(e.originals.toMap()).toString())
            rows.add(row)
        }
        return SafeCsv.write(rows).toByteArray(Charsets.UTF_8)
    }
}
