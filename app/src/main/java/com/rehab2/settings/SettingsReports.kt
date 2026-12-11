package com.rehab2.settings

import android.content.Context
import com.rehab2.data.RehabDatabase
import org.json.JSONObject

/** Local A4 reports. Original notes are never translated or sent to a provider. */
object SettingsReports {
    data class Row(val name:String,val before:String,val after:String,val detail:String="")
    private fun secondary(language:String,bilingual:Boolean)=if(bilingual)L10n.supported().firstOrNull{it!=language} else null
    fun transactionInLanguages(c:Context,db:RehabDatabase,owner:String,event:JSONObject,language:String,secondary:String?,includeReason:Boolean):ByteArray {
        ReportDocument.validateLanguages(language,secondary);SettingsHistory.ids(event)
        val changes=event.getJSONArray("changes")
        val rows=(0 until changes.length()).mapNotNull{index->val d=changes.getJSONObject(index)
            SettingsCatalog.byId[d.getString("id")]?.takeIf{it.exportable&&!it.sensitive}?.let{s->Row(ReportDocument.label(s.title.key,language,secondary),
                displayInLanguages(s,d.get("before"),language,secondary),displayInLanguages(s,d.get("after"),language,secondary))}}
        fun text(key:String)=ReportDocument.label(key,language,secondary)
        val source=event.getString("source");require(source in setOf("manual","csv","template","rollback","guide","legacy_editor"))
        val transaction=event.getString("transaction");require(java.util.UUID.fromString(transaction).toString()==transaction)
        val metadata=listOf(text("ui.transaction")+": "+transaction,text("ui.changeTime")+": "+L10n.date(event.getLong("at"),language),
            text("ui.changeSource")+": "+text("ui.source.$source"),text("ui.changeActor")+": "+text("ui.unverifiedActor"),
            text("ui.reportRevision")+": "+event.getLong("beforeRevision")+" → "+event.getLong("afterRevision"))
        val reason=if(includeReason)event.optString("reason").take(1000) else ""
        return pdf(c,db.number(owner),event.getLong("afterRevision"),language,secondary,"ui.reportTransactionTitle",rows,reason,"ui.before","ui.after",metadata)
    }
    fun current(c:Context,db:RehabDatabase,snapshot:SettingsStore.Snapshot,language:String,bilingual:Boolean,notes:String):ByteArray =
        currentInLanguages(c,db,snapshot,language,secondary(language,bilingual),notes)
    fun currentInLanguages(c:Context,db:RehabDatabase,snapshot:SettingsStore.Snapshot,language:String,secondary:String?,notes:String):ByteArray {
        ReportDocument.validateLanguages(language,secondary)
        val defaults=SettingsCatalog.defaults(c,snapshot.owner)
        val rows=SettingsCatalog.all.filter{it.exportable&&!it.sensitive}.map{s->Row(ReportDocument.label(s.title.key,language,secondary),
            displayInLanguages(s,snapshot.values.get(s.key),language,secondary),displayInLanguages(s,defaults.get(s.key),language,secondary),ReportDocument.label(s.help.key,language,secondary))}
        return pdf(c,db.number(snapshot.owner),snapshot.revision,language,secondary,"ui.reportCurrentTitle",rows,notes,"ui.current","ui.default")
    }
    fun changes(c:Context,db:RehabDatabase,snapshot:SettingsStore.Snapshot,events:List<JSONObject>,language:String,bilingual:Boolean,notes:String):ByteArray =
        changesInLanguages(c,db,snapshot,events,language,secondary(language,bilingual),notes)
    fun changesInLanguages(c:Context,db:RehabDatabase,snapshot:SettingsStore.Snapshot,events:List<JSONObject>,language:String,secondary:String?,notes:String):ByteArray {
        return changesDocument(c,db,snapshot,events,language,secondary,notes,null,null)
    }
    fun changesInPeriod(c:Context,db:RehabDatabase,snapshot:SettingsStore.Snapshot,events:List<JSONObject>,from:Long,until:Long,language:String,secondary:String?,notes:String):ByteArray {
        val selected=SettingsHistory.filter(events,from,until,null)
        return changesDocument(c,db,snapshot,selected,language,secondary,notes,from,until)
    }
    private fun changesDocument(c:Context,db:RehabDatabase,snapshot:SettingsStore.Snapshot,events:List<JSONObject>,language:String,secondary:String?,notes:String,from:Long?,until:Long?):ByteArray {
        ReportDocument.validateLanguages(language,secondary)
        fun text(key:String)=ReportDocument.label(key,language,secondary)
        val summary=SettingsHistory.summarize(events)
        val rows=summary.changes.map{change->val s=SettingsCatalog.byId.getValue(change.id)
            val detail=text("ui.recordedChanges")+": "+L10n.number(change.count,language)+
                if(!change.continuous)"\n"+text("ui.historyDiscontinuity") else if(change.before==change.after)"\n"+text("ui.historyReturned") else ""
            Row(text(s.title.key),displayInLanguages(s,s.parse(change.before),language,secondary),displayInLanguages(s,s.parse(change.after),language,secondary),detail)}
        val metadata=mutableListOf(text("ui.historyPeriodScope"),text("ui.recordedGroups")+": "+L10n.number(summary.transactions,language))
        val first=from?:events.minOfOrNull{it.getLong("at")};val last=until?:events.maxOfOrNull{it.getLong("at")}
        if(first!=null&&last!=null)metadata.add(text("ui.from")+": "+L10n.date(first,language)+" — "+text("ui.to")+": "+L10n.date(last,language)+" ("+java.util.TimeZone.getDefault().id+")")
        if(summary.revisionGaps)metadata.add(text("ui.historyRevisionGap"))
        if(summary.clockReversed)metadata.add(text("ui.historyClockReversed"))
        if(summary.omitted>0)metadata.add(text("ui.historyOmitted")+": "+L10n.number(summary.omitted,language))
        if(rows.isEmpty())metadata.add(text("ui.historyNoExportableChanges"))
        return pdf(c,db.number(snapshot.owner),snapshot.revision,language,secondary,"ui.reportChangesTitle",rows,notes,"ui.before","ui.after",metadata)
    }
    fun display(s:SettingsCatalog.Spec,value:Any,language:String,bilingual:Boolean=false):String {
        secondary(language,bilingual)?.let{return display(s,value,language)+" / "+display(s,value,it)}
        return when(s.kind){
            SettingsCatalog.Kind.BOOLEAN->L10n.text(if(value.toString()=="true")"value.on" else "value.off",language)
            SettingsCatalog.Kind.DATE->if(value.toString().isBlank())L10n.text("ui.unknown",language) else L10n.calendarDate(value.toString(),language)
            SettingsCatalog.Kind.INTEGER->L10n.number(value.toString().toInt(),language)+if(s.unit.isBlank())"" else " "+L10n.text("unit."+s.unit,language)
            SettingsCatalog.Kind.ENUM->if(s.id=="drawing.drawingColor")L10n.text("drawing.color.$value",language) else when(value.toString()){in L10n.supported()->L10n.languageName(value.toString(),language);"synth","recording","familiar"->L10n.text("value.$value",language);else->value.toString()+if(s.unit.isBlank())"" else " "+L10n.text("unit."+s.unit,language)}
            SettingsCatalog.Kind.SET,SettingsCatalog.Kind.ORDER->{val a=org.json.JSONArray(value.toString());(0 until a.length()).joinToString(", "){choice(s,a.getString(it),language)}}
            else->value.toString().ifBlank{L10n.text("value.defaultVoice",language)}
        }
    }
    fun choice(s:SettingsCatalog.Spec,value:String,language:String)=L10n.text((if(s.id=="modules.moduleOrder")"screen.modules.label." else if(s.id=="drawing.drawingMotifs")"drawing.motif." else "content.")+value,language)
    private fun displayInLanguages(s:SettingsCatalog.Spec,value:Any,language:String,secondary:String?)=
        display(s,value,language)+(secondary?.let{" / "+display(s,value,it)}?:"")
    private fun pdf(c:Context,number:Long,revision:Long,language:String,secondary:String?,title:String,rows:List<Row>,notes:String,first:String,second:String,metadata:List<String> = emptyList()):ByteArray {
        ReportDocument.validateLanguages(language,secondary);require(notes.length<=3000&&rows.size<=500)
        fun text(k:String)=ReportDocument.label(k,language,secondary)
        val blocks=mutableListOf(ReportDocument.Paragraph("REHAB",22f,true),ReportDocument.Paragraph(text(title),18f,true))
        val version=runCatching{c.packageManager.getPackageInfo("com.rehab2",0).versionName}.getOrNull().orEmpty()
        listOf(text("ui.reportNumber")+": "+number.toString().padStart(6,'0'),text("ui.reportDate")+": "+L10n.date(System.currentTimeMillis(),language),text("ui.reportVersion")+": "+version+"   "+text("ui.reportRevision")+": "+revision,
            text("ui.reportDevice")+": "+android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL,text(if(title=="ui.reportCurrentTitle")"ui.reportScope" else "ui.reportChangesScope")).forEach{blocks.add(ReportDocument.Paragraph(it,10f))}
        metadata.forEach{blocks.add(ReportDocument.Paragraph(it,10f))}
        for((index,row) in rows.withIndex()){
            val group="setting_$index"
            blocks.add(ReportDocument.Paragraph(row.name,12f,true,group))
            if(row.detail.isNotBlank())blocks.add(ReportDocument.Paragraph(row.detail,10f,group=group))
            blocks.add(ReportDocument.Paragraph(text(first)+": "+row.before+"\n"+text(second)+": "+row.after,group=group))
        }
        if(notes.isNotBlank()){blocks.add(ReportDocument.Paragraph(text("ui.reportNotes"),12f,true));blocks.add(ReportDocument.Paragraph(notes,10f))}
        return ReportDocument.pdf(blocks,language,secondary)
    }
}
