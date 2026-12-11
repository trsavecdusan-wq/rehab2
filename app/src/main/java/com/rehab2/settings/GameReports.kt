package com.rehab2.settings

import com.rehab2.patient.PatientOverview
import com.rehab2.patient.PatientDates
import com.rehab2.rehabilitation.GameRecord
import com.rehab2.rehabilitation.FallingBlocks
import java.util.TimeZone

/** Projects validated snapshots only, without exporting card locations, seeds or private notes. */
object GameReports {
    data class Row(val id:String,val started:Long,val updated:Long,val kind:String,val language:String,val level:Int,
        val duration:Long,val attempts:Int,val correct:Int?,val misses:Int?,val placed:Int?,val lines:Int?,val help:Int,val pauses:Int,val outcome:String,
        val planSelections:Int?=null,val planRevisions:Int?=null,val photoResponses:Int?=null,val photoSkipped:Int?=null)
    fun rows(source:PatientOverview.Source,view:PatientOverview.View):List<Row> {
        require(source.owner==view.owner);if(view.category.isNotEmpty()&&view.category!="activity")return emptyList()
        val zone=TimeZone.getTimeZone(view.zone)
        return source.results.filter{it.value.optString("module")=="games"}.mapNotNull{record->runCatching{
            val v=record.value;val result=GameRecord.validate(source.owner,record.id,v);val started=v.getLong("at");val updated=v.optLong("updatedAt",0)
            if(updated<started||updated<=0)return@runCatching null
            val day=PatientDates.today(updated,zone);if(day>view.reference||(view.from.isNotEmpty()&&day<view.from))return@runCatching null
            val matching=result.exerciseId !in setOf("blocks","coffee","memories");val blocks=if(result.exerciseId=="blocks")FallingBlocks.restore(v.getJSONObject("game"))else null
            val coffee=if(result.exerciseId=="coffee")com.rehab2.rehabilitation.CoffeeGame.restore(v.getJSONObject("game"))else null
            val memories=if(result.exerciseId=="memories")com.rehab2.rehabilitation.MemoriesGame.restore(v.getJSONObject("game"))else null
            Row(record.id,started,updated,result.exerciseId,result.language,result.difficulty,result.actualDurationMs,result.attempts,
                if(matching)result.correct else null,if(matching)result.incorrect else null,blocks?.placed,blocks?.lines,v.getInt("help"),result.pauses,result.outcome.name,coffee?.selections,coffee?.revisions,memories?.responses,memories?.skipped)
        }.getOrNull()}.sortedByDescending{it.updated}
    }
    fun summary(row:Row,language:String,zone:TimeZone):List<Pair<String,String>> = buildList {
        add("gameReport.started" to L10n.date(row.started,language,zone));add("gameReport.updated" to L10n.date(row.updated,language,zone))
        add("gameReport.language" to (if(row.language in L10n.supported())L10n.languageName(row.language,language)else row.language))
        add("gameReport.level" to L10n.number(row.level,language));add("clinical.duration" to L10n.measure(row.duration/1000,"s",language))
        add("gameReport.state" to L10n.text("gameReport.outcome.${row.outcome}",language))
        row.correct?.let{add((when(row.kind){"memory"->"gameReport.pairs";"puzzle"->"gameReport.puzzlePlaced";"garden"->"gameReport.gardenSteps";"sorting"->"gameReport.sortedCards";else->"gameReport.targetHits"}) to L10n.number(it,language));add("gameReport.attempts" to L10n.number(row.attempts,language))}
        row.misses?.let{add((when(row.kind){"memory"->"gameReport.misses";"puzzle"->"gameReport.puzzleOther";"garden"->"gameReport.gardenOther";"sorting"->"gameReport.otherBaskets";else->"gameReport.nonTargetChoices"}) to L10n.number(it,language))}
        row.placed?.let{add("gameReport.placed" to L10n.number(it,language))};row.lines?.let{add("gameReport.lines" to L10n.number(it,language))}
        row.planSelections?.let{add("gameReport.planSelections" to L10n.number(it,language))};row.planRevisions?.let{add("gameReport.planRevisions" to L10n.number(it,language))}
        row.photoResponses?.let{add("gameReport.photoResponses" to L10n.number(it,language))};row.photoSkipped?.let{add("gameReport.photoSkipped" to L10n.number(it,language))}
        add("gameReport.help" to L10n.number(row.help,language));add("gameReport.pauses" to L10n.number(row.pauses,language))
    }
    fun csv(source:PatientOverview.Source,view:PatientOverview.View,language:String):ByteArray {
        L10n.requireLanguage(language)
        val fields=linkedMapOf("record_number" to "clinical.recordNumber","session_id" to "overview.csv.sourceId","activity_id" to "usage.csv.activity",
            "activity" to "overview.csv.title","started_ms" to "gameReport.started","updated_ms" to "gameReport.updated","language" to "gameReport.language",
            "level" to "gameReport.level","duration_ms" to "therapy.csv.known_actual_ms","attempts" to "gameReport.attempts","matched_pairs" to "gameReport.pairs",
            "mismatched_pairs" to "gameReport.misses","placed_shapes" to "gameReport.placed","cleared_rows" to "gameReport.lines","help_requests" to "gameReport.help",
            "pauses" to "gameReport.pauses","outcome_id" to "gameReport.state","outcome" to "gameReport.state",
            "target_hits" to "gameReport.targetHits","non_target_choices" to "gameReport.nonTargetChoices",
            "placed_photo_tiles" to "gameReport.puzzlePlaced","other_tile_placements" to "gameReport.puzzleOther",
            "sorted_cards" to "gameReport.sortedCards","other_basket_choices" to "gameReport.otherBaskets",
            "garden_care_steps" to "gameReport.gardenSteps","garden_other_actions" to "gameReport.gardenOther",
            "plan_selections" to "gameReport.planSelections","plan_revisions" to "gameReport.planRevisions","photo_responses" to "gameReport.photoResponses","photo_skipped" to "gameReport.photoSkipped")
        val all=mutableListOf(listOf("#REHAB_GAME_RESULTS","7",language),fields.keys.toList(),fields.values.map{L10n.text(it,language)})
        rows(source,view).forEach{r->all.add(listOf(source.number.toString(),r.id,r.kind,L10n.text("games.${r.kind}.title",language),r.started.toString(),r.updated.toString(),r.language,
            r.level.toString(),r.duration.toString(),r.attempts.toString(),if(r.kind=="memory")r.correct.toString()else "",if(r.kind=="memory")r.misses.toString()else "",r.placed?.toString().orEmpty(),r.lines?.toString().orEmpty(),
            r.help.toString(),r.pauses.toString(),r.outcome,L10n.text("gameReport.outcome.${r.outcome}",language),
            if(r.kind in com.rehab2.rehabilitation.TargetGame.kinds)r.correct.toString()else "",if(r.kind in com.rehab2.rehabilitation.TargetGame.kinds)r.misses.toString()else "",
            if(r.kind=="puzzle")r.correct.toString()else "",if(r.kind=="puzzle")r.misses.toString()else "",
            if(r.kind=="sorting")r.correct.toString()else "",if(r.kind=="sorting")r.misses.toString()else "",
            if(r.kind=="garden")r.correct.toString()else "",if(r.kind=="garden")r.misses.toString()else "",r.planSelections?.toString().orEmpty(),r.planRevisions?.toString().orEmpty(),r.photoResponses?.toString().orEmpty(),r.photoSkipped?.toString().orEmpty()))}
        return SafeCsv.write(all).toByteArray(Charsets.UTF_8)
    }
}
