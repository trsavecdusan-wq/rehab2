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
        val items=catalog(c)
        val catalog=items.associateBy{it.id}
        // A route is evidence about the active tree, never proof that the patient
        // saw or understood it. Ambiguous IDs cannot supply a trusted route.
        val active=items.groupBy{it.id}.values.mapNotNull{it.singleOrNull()}.filter{it.activeForPatient}
        val roots=if(AacHomeLayout.enabled(c))AacHomeLayout.ids else active.filter{it.isRootItem}.map{it.id}
        val edges=active.associate{it.id to if(it.opensSubicons)it.children else emptyList()}
        val routesById=ReviewRoutes(roots,edges)
        fun path(target:String):String?=routesById.path(target)?.joinToString(" → "){id->
            AacLocalizedTextResolver.resolveLabel(catalog.getValue(id),com.rehab2.settings.L10n.ui(c))
        }
        val proposals=ArrayList<Proposal>()
        // Reuse the caregiver review surface for bounded question gaps; no approval/catalogue mutation.
        events.filter { it.kind in setOf("question_missing_concept","question_missing_image","question_review_needed") }
            .distinctBy { it.kind to it.detail }.takeLast(3).forEach { gap ->
                val question=events.lastOrNull { it.kind=="question_recognized" && it.elapsedMs<=gap.elapsedMs }
                val ids=if(gap.kind=="question_review_needed")emptyList() else ReviewRoutes.ids(gap.detail)
                val findings=ids.map{id->
                    val route=path(id)
                    when{
                        id !in catalog->id+" · "+t("screen.monitor.cccec6793596")
                        route==null->id+" · "+t("screen.monitor.f963cbe5af93")
                        else->id+" · "+route
                    }
                }
                proposals+=Proposal(
                    when{
                        gap.kind=="question_missing_image"->t("screen.monitor.1be934f4dbc1")
                        ids.isNotEmpty() && ids.all{path(it)!=null}->t("screen.monitor.6ca572d6bb73")
                        ids.isNotEmpty() && ids.all{it in catalog}->t("screen.monitor.f963cbe5af93")
                        else->t("screen.monitor.3494ee100ca0")
                    },
                    t("screen.monitor.6ec9061cdc93", "p0" to (LiveTestSession.sessionId).toString(), "p1" to (gap.elapsedMs).toString(), "p2" to (gap.kind).toString(), "p3" to (gap.detail).toString(), "p4" to (question?.detail.orEmpty()).toString()),
                    findings.joinToString("\n").ifBlank{t("screen.monitor.6a123d593e97")}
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
            val routes=existing.mapNotNull{path(it.id)}
            val confirmation=events.lastOrNull{confirms(it,speech.elapsedMs)}
            val evidence=t("screen.monitor.4e4f3b9570af", "p0" to (LiveTestSession.sessionId).toString(), "p1" to (speech.elapsedMs).toString(), "p2" to (speech.detail).toString(), "p3" to (related.count{it.kind=="page_shown"}).toString(), "p4" to (selection?.detail?:t("screen.monitor.c7320e43e4e3")).toString(), "p5" to (confirmation?.detail?:t("screen.monitor.f97fdb3ae452")).toString(), "p6" to (confirmedProfile).toString())
            proposals+=Proposal(if(routes.isNotEmpty())t("screen.monitor.6ca572d6bb73") else if(existing.isNotEmpty())t("screen.monitor.f963cbe5af93") else t("screen.monitor.cccec6793596"),evidence,routes.joinToString("\n").ifBlank{t("screen.monitor.8b85acb07cf2", "p0" to (existing.joinToString{it.id}).toString())})
        }
        return proposals.take(3)
    }
}

/** One breadth-first walk for the whole review. Only declared, active edges. */
internal class ReviewRoutes(roots:List<String>,edges:Map<String,List<String>>){
    private val parent=linkedMapOf<String,String?>()
    init {
        val queue=java.util.ArrayDeque<String>()
        fun add(id:String,from:String?){
            if(id in edges && id !in parent){parent[id]=from;queue.addLast(id)}
        }
        roots.forEach{add(it,null)}
        while(queue.isNotEmpty()){
            val id=queue.removeFirst()
            if(id!="no" && id!="dont_understand")edges[id].orEmpty().forEach{add(it,id)}
        }
    }
    fun path(target:String):List<String>?{
        if(target !in parent)return null
        val route=ArrayList<String>()
        var node:String?=target
        while(node!=null){route.add(node);node=parent[node]}
        return route.asReversed()
    }
    companion object {
        @JvmStatic fun ids(detail:String):List<String>{
            if(detail.length>1024)return emptyList()
            val parts=detail.split(',').map{it.trim()}
            if(parts.size>12 || parts.any{!it.matches(Regex("[a-zA-Z0-9_-]{1,160}"))})return emptyList()
            return parts.distinct()
        }
    }
}
