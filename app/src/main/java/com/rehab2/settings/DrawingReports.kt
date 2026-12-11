package com.rehab2.settings

import com.rehab2.patient.PatientOverview
import com.rehab2.patient.PatientDates
import com.rehab2.rehabilitation.DrawingRecord
import com.rehab2.rehabilitation.DrawingDocument
import java.util.TimeZone

/** Only activity metadata. Original handwriting and copied characters are not an implicit export. */
object DrawingReports {
    data class Row(val id:String,val started:Long,val updated:Long,val motif:String,val mode:String,val duration:Long,
        val strokes:Int,val points:Int,val undo:Int,val redo:Int,val pauses:Int,val outcome:String)
    fun rows(source:PatientOverview.Source,view:PatientOverview.View):List<Row> {
        require(source.owner==view.owner);if(view.category.isNotEmpty()&&view.category!="activity")return emptyList()
        return source.results.filter{it.value.optString("module")=="drawing"}.mapNotNull{record->runCatching{
            val v=record.value;val result=DrawingRecord.validate(source.owner,record.id,v);val updated=v.getLong("updatedAt")
            require(updated>=result.occurredAt);val day=PatientDates.today(updated,TimeZone.getTimeZone(view.zone))
            if(day>view.reference||(view.from.isNotEmpty()&&day<view.from))return@runCatching null
            val doc=DrawingDocument.restore(v.getJSONObject("drawing"))
            Row(record.id,result.occurredAt,updated,doc.motif,doc.mode,result.actualDurationMs,doc.strokes.size,doc.points,doc.undoCount,doc.redoCount,result.pauses,result.outcome.name)
        }.getOrNull()}.sortedByDescending{it.updated}
    }
    fun summary(r:Row,language:String,zone:TimeZone)=listOf(
        "gameReport.started" to L10n.date(r.started,language,zone),"gameReport.updated" to L10n.date(r.updated,language,zone),
        "drawing.motifChoice" to L10n.text("drawing.motif.${r.motif}",language),"drawing.modeChoice" to L10n.text("drawing.mode.${r.mode}",language),
        "clinical.duration" to L10n.measure(r.duration/1000,"s",language),"drawingReport.strokes" to L10n.number(r.strokes,language),
        "drawingReport.undo" to L10n.number(r.undo,language),"drawingReport.redo" to L10n.number(r.redo,language),
        "gameReport.pauses" to L10n.number(r.pauses,language),"gameReport.state" to L10n.text("gameReport.outcome.${r.outcome}",language))
    fun csv(source:PatientOverview.Source,view:PatientOverview.View,language:String):ByteArray {
        L10n.requireLanguage(language)
        val fields=linkedMapOf("record_number" to "clinical.recordNumber","session_id" to "overview.csv.sourceId","motif_id" to "drawing.motifChoice","mode_id" to "drawing.modeChoice",
            "started_ms" to "gameReport.started","updated_ms" to "gameReport.updated","duration_ms" to "therapy.csv.known_actual_ms","strokes" to "drawingReport.strokes",
            "undo" to "drawingReport.undo","redo" to "drawingReport.redo","pauses" to "gameReport.pauses","outcome_id" to "gameReport.state")
        val all=mutableListOf(listOf("#REHAB_DRAWING_RESULTS","1",language),fields.keys.toList(),fields.values.map{L10n.text(it,language)})
        rows(source,view).forEach{r->all.add(listOf(source.number.toString(),r.id,r.motif,r.mode,r.started.toString(),r.updated.toString(),r.duration.toString(),r.strokes.toString(),r.undo.toString(),r.redo.toString(),r.pauses.toString(),r.outcome))}
        return SafeCsv.write(all).toByteArray(Charsets.UTF_8)
    }
}
