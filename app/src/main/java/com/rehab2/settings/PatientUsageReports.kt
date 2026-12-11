package com.rehab2.settings

import com.rehab2.patient.PatientOverview
import com.rehab2.patient.PatientUsage
import java.util.TimeZone

/** Local, explicit exports. No patient name, date of birth, tokens, original speech or answers. */
object PatientUsageReports {
    fun summary(value:PatientUsage.Metrics,language:String,zone:TimeZone):List<Pair<String,String>> = buildList {
        if(value.startedOn.isNotEmpty()) {
            add("usage.startedOn" to L10n.calendarDate(value.startedOn,language))
            add("usage.daysSinceStart" to (value.daysSinceStart?.let{L10n.measure(it,"days",language)}?:L10n.text("ui.unknown",language)))
        }
        if(value.startedOn.isNotEmpty()||value.totalMs!=null)add("usage.firstActivation" to L10n.text("ui.unknown",language))
        value.firstObserved?.let{add("usage.firstObserved" to L10n.date(it,language,zone))}
        value.totalMs?.let {
            add("usage.total" to L10n.measure(it/1000,"s",language))
            add("usage.activeDays" to L10n.measure(value.activeDays.toLong(),"days",language))
            add("usage.average" to L10n.measure(requireNotNull(value.averageMs)/1000,"s",language))
            value.byActivity.toSortedMap().forEach{(kind,ms)->add("usage.activity.$kind" to L10n.measure(ms/1000,"s",language))}
        }
        if(value.uncertain>0)add("usage.uncertain" to L10n.number(value.uncertain,language))
    }
    fun csv(source:PatientOverview.Source,view:PatientOverview.View,language:String):ByteArray {
        L10n.requireLanguage(language);require(source.owner==view.owner){"PATIENT_MISMATCH"}
        val u=view.usage
        val fields=linkedMapOf("record_number" to "clinical.recordNumber","reference_date" to "patient.referenceDate","display_zone" to "therapy.timeZone",
            "row_kind" to "usage.csv.rowKind","date" to "patient.eventField.date","activity" to "usage.csv.activity","description" to "usage.csv.description",
            "duration_ms" to "therapy.csv.known_actual_ms","active_days" to "usage.activeDays","average_ms" to "usage.average",
            "started_on" to "usage.startedOn","days_since_start" to "usage.daysSinceStart","uncertain_intervals" to "usage.uncertain")
        val rows=mutableListOf(listOf("#REHAB_PATIENT_USAGE","1",language),fields.keys.toList(),fields.values.map{L10n.text(it,language)})
        fun row(kind:String,date:String,activity:String,label:String,ms:Long?)=listOf(source.number.toString(),view.reference,view.zone,kind,date,activity,
            L10n.text(label,language),ms?.toString().orEmpty(),if(kind=="summary")u.activeDays.toString() else "",if(kind=="summary")u.averageMs?.toString().orEmpty() else "",
            u.startedOn,u.daysSinceStart?.toString().orEmpty(),if(kind=="summary")u.uncertain.toString() else "")
        rows.add(row("summary","","","usage.total",u.totalMs))
        u.byDay.forEach{(date,ms)->rows.add(row("day",date,"","usage.day",ms))}
        u.byActivity.toSortedMap().forEach{(activity,ms)->rows.add(row("activity","",activity,"usage.activity.$activity",ms))}
        return SafeCsv.write(rows).toByteArray(Charsets.UTF_8)
    }
}
