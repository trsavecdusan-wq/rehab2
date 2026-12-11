package com.rehab2.aac
import android.content.Context

/** Evidence-linked review proposals. No catalogue mutation and no claim of confirmed patient intent. */
object LiveSuggestions {
    data class Proposal(val text:String,val evidence:String,val existingPath:String)
    fun confirms(event:LiveTestSession.Event,elapsedMs:Long):Boolean = event.kind=="review_confirmed" &&
        (event.referenceMs?.let { it==elapsedMs } ?: event.detail.startsWith("Dogodek $elapsedMs ms; vir "))
    fun catalog(c:Context):List<AacItem> = AacHomeLayout.catalog(c, AacLocalJsonLoader.loadItems(c, AacStarterContentV1.items()+AacHomeLayout.additions()))

    fun review(c:Context):List<Proposal> {
        fun t(key:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(c,key,*args)
        val events=LiveTestSession.snapshot()
        val catalog=catalog(c).associateBy{it.id}
        val proposals=ArrayList<Proposal>()
        // Reuse the caregiver review surface for bounded question gaps; no approval/catalogue mutation.
        events.filter { it.kind in setOf("question_missing_concept","question_missing_image","question_review_needed") }
            .distinctBy { it.kind to it.detail }.takeLast(3).forEach { gap ->
                val question=events.lastOrNull { it.kind=="question_recognized" && it.elapsedMs<=gap.elapsedMs }
                proposals+=Proposal(
                    if(gap.kind=="question_missing_image") t("screen.monitor.1be934f4dbc1")
                    else t("screen.monitor.3494ee100ca0"),
                    t("screen.monitor.6ec9061cdc93", "p0" to (LiveTestSession.sessionId).toString(), "p1" to (gap.elapsedMs).toString(), "p2" to (gap.kind).toString(), "p3" to (gap.detail).toString(), "p4" to (question?.detail.orEmpty()).toString()),
                    catalog[gap.detail]?.let { t("screen.monitor.fb17b8773cf7", "p0" to (it.id).toString(), "p1" to (AacLocalizedTextResolver.resolveLabel(it,com.rehab2.settings.L10n.ui(c))).toString()) } ?: t("screen.monitor.6a123d593e97")
                )
            }
        val profile=LivePatientNotes.load(c)
        val confirmedProfile=(0 until profile.length()).map{profile.getJSONObject(it)}.filter{LivePatientNotes.confirmedSource(it.optString("source"))}
            .joinToString("\n"){"${LivePatientNotes.sourceLabel(c,it.optString("source"))}: ${it.optString("text")}"}
        val concepts=listOf(Triple(listOf("voda","vode","вод"),"water","thirsty"),Triple(listOf("kava","kavo","кав"),"coffee","thirsty"),Triple(listOf("toalet","stranišč","туалет"),"wc","wc"))
        for((words,id,root) in concepts){
            val speech=events.lastOrNull{it.kind=="ai_transcript" && words.any{w->it.detail.lowercase().contains(w)}}?:continue
            val related=events.filter{it.elapsedMs>=speech.elapsedMs-30000 && it.elapsedMs<=speech.elapsedMs+120000}
            val selection=related.lastOrNull{it.kind=="tap" && it.detail==root}
            val existing=catalog.values.filter{item->item.id==id || words.any{w->item.labelSl.lowercase().contains(w)||item.labelUk.orEmpty().lowercase().contains(w)}}
            fun path(target:String):String? {
                val queue=java.util.ArrayDeque<List<String>>();AacHomeLayout.ids.forEach{queue.add(listOf(it))};val seen=HashSet<String>()
                while(queue.isNotEmpty()) { val route=queue.removeFirst();val last=route.last();if(!seen.add(last))continue
                    if(last==target)return route.joinToString(" → "){catalog[it]?.let { item -> AacLocalizedTextResolver.resolveLabel(item,com.rehab2.settings.L10n.ui(c)) }?:it}
                    catalog[last]?.children.orEmpty().filter{catalog.containsKey(it)}.forEach{queue.add(route+it)}
                };return null
            }
            val routes=existing.mapNotNull{path(it.id)}
            val confirmation=events.lastOrNull{confirms(it,speech.elapsedMs)}
            val evidence=t("screen.monitor.4e4f3b9570af", "p0" to (LiveTestSession.sessionId).toString(), "p1" to (speech.elapsedMs).toString(), "p2" to (speech.detail).toString(), "p3" to (related.count{it.kind=="page_shown"}).toString(), "p4" to (selection?.detail?:t("screen.monitor.c7320e43e4e3")).toString(), "p5" to (confirmation?.detail?:t("screen.monitor.f97fdb3ae452")).toString(), "p6" to (confirmedProfile).toString())
            proposals+=Proposal(if(routes.isNotEmpty())t("screen.monitor.6ca572d6bb73") else if(existing.isNotEmpty())t("screen.monitor.f963cbe5af93") else t("screen.monitor.cccec6793596"),evidence,routes.joinToString("\n").ifBlank{t("screen.monitor.8b85acb07cf2", "p0" to (existing.joinToString{it.id}).toString())})
        }
        return proposals.take(3)
    }
}
