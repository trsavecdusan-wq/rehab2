package com.rehab2.rehabilitation

import com.rehab2.data.RehabDatabase
import com.rehab2.patient.UsageStore
import org.json.JSONArray
import org.json.JSONObject

/** Compact encrypted history. A permission revision change invalidates pending writes. */
class PersonalGuide(private val db:RehabDatabase,private val owner:String) {
    companion object {
        val games=setOf("durak","easy","memory","objects","sorting","shapes","routine","puzzle","lesson")
        val topics=listOf(listOf("water","tea","juice","coffee"),listOf("soup","bread","food"),
            listOf("home","outside","room","shop"))
        val answerIds=topics.flatten().toSet()
        val adaptationKinds=listOf("music","video","daily","learning","games","practice")
        private const val KEY="individual_guide"
    }
    private fun row()=db.record(owner,"state",KEY)
    fun permission()=UsageStore(db).permission(owner)
    fun since()=row()?.value?.optLong("since")?:0L
    fun reset()=db.atomic {
        val old=row()
        val value=old?.value?:JSONObject()
        val now=maxOf(System.currentTimeMillis(),value.optLong("since"))
        val p=permission()
        value.remove("reset")
        value.remove("receivedReset")
        value.remove("answerOverflowV1")
        value.remove("practiceOverflowV1")
        value.remove("preferenceOverflowV1")
        if(p.enabled)value.put("reset",JSONObject().put("eventId",java.util.UUID.randomUUID().toString())
            .put("at",now).put("permission",p.revision))
        ChoiceOrigin.invalidate(owner)
        db.put(owner,"state",KEY,old?.revision?:0,value.put("since",now))
    }
    fun resetEvent(p:UsageStore.Permission):JSONObject? {
        check(p.enabled && permission()==p)
        val reset=row()?.value?.optJSONObject("reset")?:return null
        if(reset.optLong("permission")!=p.revision)return null
        return JSONObject().put("eventId",reset.getString("eventId")).put("at",reset.getLong("at"))
    }
    /** A remote cutoff is not a new local reset. Keep its original event id
     * so a newly authorized epoch can carry it even if the initiator left. */
    fun exchangeCutoff(p:UsageStore.Permission):JSONObject?{
        resetEvent(p)?.let{return it}
        val r=row()?.value?.optJSONObject("receivedReset")?:return null
        if(r.optLong("permission")!=p.revision || r.optLong("at")!=since())return null
        return JSONObject().put("eventId",r.getString("eventId")).put("at",r.getLong("at"))
    }
    fun mergeReset(id:String,event:JSONObject,p:UsageStore.Permission,now:Long)=db.atomic {
        check(p.enabled && permission()==p)
        GuideExchange.validateId(id)
        require(event.length()==2 && event.get("eventId")==id)
        val at=GuideExchange.number(event,"at",now+300000)
        require(at>0)
        val old=row()
        val value=old?.value?:JSONObject()
        // A reset is a monotone learning cutoff, not deletion of clinical results.
        if(at>value.optLong("since")){
            value.remove("reset")
            value.put("receivedReset",JSONObject().put("eventId",id).put("at",at).put("permission",p.revision))
            value.put("preferenceOverflowV1",JSONArray(preferences(value,p).filter{it.getLong("at")>at}))
            value.put("practiceOverflowV1",JSONArray(practiceIndex(value,p).filter{it.getLong("at")>at}))
            value.put("answerOverflowV1",JSONArray(overflow(value,p).filter{it.getLong("at")>at}))
            ChoiceOrigin.invalidate(owner)
            db.put(owner,"state",KEY,old?.revision?:0,value.put("since",at))
        }
        Unit
    }
    // A correction is a negative learning decision, not an edit of the clinical ledger.
    // Key by target rather than arrival order. Corrections can precede their target.
    private fun correctionKey(p:UsageStore.Permission)="guide_exclusions_v1_"+p.revision
    fun exclusions(p:UsageStore.Permission):List<JSONObject>{
        check(p.enabled && permission()==p)
        val v=db.record(owner,"state",correctionKey(p))?.value ?:return emptyList()
        check(v.length()<=1024)
        val cut=since()
        return v.keys().asSequence().map{key->
            v.getJSONObject(key).also{check(it.getString("exclude")==key)}
        }.filter{it.getLong("targetAt")>cut}.toList()
    }
    private fun allowedPicks(rows:List<JSONObject>,p:UsageStore.Permission):List<JSONObject>{
        val exclusions=exclusions(p)
        if(exclusions.isEmpty())return rows
        val ids=exclusions.map{it.getString("exclude")}.toHashSet()
        // Previous meaning has no event ID on older records. Do not retain a
        // transition that might have been attributed to an excluded selection.
        val boundary=exclusions.maxOf{it.getLong("at")}
        return rows.filterNot{it.optString("eventId") in ids}.map{
            if(it.has("previous") && it.optLong("at")<=boundary)
                JSONObject(it.toString()).apply{remove("previous")} else it
        }
    }
    fun mergeExclusion(id:String,event:JSONObject,p:UsageStore.Permission,now:Long)=db.atomic {
        check(p.enabled && permission()==p)
        GuideExchange.validateId(id)
        val target=event.getString("exclude")
        GuideExchange.validateId(target)
        require(event.length()==4 && id==event.get("eventId") && id!=target)
        val at=GuideExchange.number(event,"at",now+300000)
        val targetAt=GuideExchange.number(event,"targetAt",at)
        require(targetAt>0)
        if(targetAt<=since())return@atomic
        val key=correctionKey(p)
        val old=db.record(owner,"state",key)
        val values=JSONObject()
        for(row in exclusions(p)){
            val previous=row.getString("exclude")
            if(row.getString("eventId")==id) {
                require(GuideExchange.same(event,row))
                return@atomic
            }
            if(previous==target){
                require(row.getLong("targetAt")==targetAt)
                if(row.getLong("at")>at || (row.getLong("at")==at && row.getString("eventId")>id))return@atomic
            }
            values.put(previous,row)
        }
        check(values.put(target,JSONObject(event.toString())).length()<=1024)
        check(permission()==p)
        ChoiceOrigin.invalidate(owner)
        db.put(owner,"state",key,old?.revision?:0,values)
        Unit
    }
    fun reviewChoices(p:UsageStore.Permission):List<JSONObject> = db.atomic {
        if(!p.enabled || permission()!=p)return@atomic emptyList<JSONObject>()
        val value=row()?.value?:return@atomic emptyList<JSONObject>()
        val list=events()+preferences(value,p)+overflow(value,p)
        val cut=value.optLong("since")
        allowedPicks(list,p).filter{ChoiceOrigin.confirmed(it) && it.has("eventId") && it.optLong("at")>cut}
            .distinctBy{it.getString("eventId")}
            .sortedWith(compareByDescending<JSONObject>{it.getLong("at")}.thenByDescending{it.getString("eventId")}).take(24)
    }
    fun exclude(target:String,p:UsageStore.Permission)=db.atomic {
        val pick=reviewChoices(p).single{it.getString("eventId")==target}
        val now=System.currentTimeMillis()
        val at=pick.getLong("at")
        val id=java.util.UUID.randomUUID().toString()
        mergeExclusion(id,JSONObject().put("eventId",id).put("exclude",target)
            .put("targetAt",at).put("at",maxOf(now,at)),p,now)
    }
    fun events(includeBeforeReset:Boolean=false):List<JSONObject>{
        val p=permission()
        if(!p.enabled)return emptyList()
        val value=row()?.value?:return emptyList()
        if(value.optLong("revision")!=p.revision)return emptyList()
        val entries=value.optJSONArray("events")?:return emptyList()
        return (0 until entries.length()).mapNotNull{entries.optJSONObject(it)}.filter{includeBeforeReset||it.optLong("at")>value.optLong("since")}
    }
    // Keep an index of confirmed answers that have fallen outside the 512 general
    // events. A long demonstration must not erase a patient's preferences.
    // 24 per meaning is sufficient for every subset the UI can offer.
    private fun overflow(value:JSONObject,p:UsageStore.Permission):List<JSONObject>{
        if(value.optLong("revision")!=p.revision)return emptyList()
        val rows=value.optJSONArray("answerOverflowV1")?:return emptyList()
        check(rows.length()<=answerIds.size*24)
        return (0 until rows.length()).map{rows.getJSONObject(it)}.filter{
            it.getLong("at")>value.optLong("since") && ChoiceOrigin.confirmed(it)
        }
    }
    // Actor-neutral history remains available to reports. For recommendations, a
    // demo or automatic playback must not evict even a single confirmed choice.
    private fun recentPicks(rows:List<JSONObject>,cut:Long):List<JSONObject>{
        val retained=mutableMapOf<String,Int>()
        return ChoiceOrigin.unambiguous(rows).filter{
            it.optLong("at")>cut && it.optString("module") in setOf("video","music","choice") &&
                it.optString("eventId").isNotEmpty() && ChoiceOrigin.confirmed(it)
        }.sortedWith(
            compareBy<JSONObject>{it.getLong("at")}.thenBy{it.getString("eventId")}
        ).asReversed().filter{
            val module=it.getString("module")
            val count=(retained[module]?:0)+1
            retained[module]=count
            count<=64
        }.asReversed()
    }
    private fun preferences(value:JSONObject,p:UsageStore.Permission):List<JSONObject>{
        if(value.optLong("revision")!=p.revision)return emptyList()
        val a=value.optJSONArray("preferenceOverflowV1")?:return emptyList()
        check(a.length()<=192)
        return (0 until a.length()).map{a.getJSONObject(it)}
    }
    fun preferenceHistory():List<JSONObject>{
        val ticket=ChoiceOrigin.ticket(owner)?:return emptyList()
        val p=permission()
        if(!p.enabled)return emptyList()
        val head=row()?:return emptyList()
        val value=head.value
        if(value.optLong("revision")!=p.revision)return emptyList()
        val a=value.optJSONArray("events")?:return emptyList()
        val picks=recentPicks(allowedPicks(preferences(value,p)+(0 until a.length()).map{a.getJSONObject(it)},p),value.optLong("since"))
        val music=adaptation("music").enabled
        val video=adaptation("video").enabled
        val daily=adaptation("daily").enabled
        val games=adaptation("games").enabled
        val learning=adaptation("learning").enabled
        val filtered=picks.filter{when(it.optString("module")){
            "music"->music
            "video"->video
            "choice"->daily && when(it.optString("exercise")){
                "music"->music
                "puzzle","games"->games
                in LearningCatalog.categories->learning
                else->true
            }
            else->false
        }}
        return if(permission()==p && ChoiceOrigin.accepts(owner,ticket) && row()?.revision==head.revision)filtered else emptyList()
    }
    fun dailyHistory():List<JSONObject>{
        val actor=ChoiceOrigin.ticket(owner)?:return emptyList()
        val p=permission()
        if(!p.enabled || !adaptation("daily").enabled)return emptyList()
        val games=if(adaptation("games").enabled)events().filter{
            it.optString("module")=="practice" && ChoiceOrigin.personal(it) && it.opt("shared")==false
        } else emptyList()
        val history=games+preferenceHistory()
        return if(permission()==p && ChoiceOrigin.accepts(owner,actor))history else emptyList()
    }
    fun adaptation(kind:String):AnswerSetting{
        require(kind in adaptationKinds)
        val r=db.record(owner,"state","adapt_v1_"+kind)?:return AnswerSetting(true,0)
        return AnswerSetting(r.value.opt("enabled")==true,r.revision)
    }
    fun setAdaptation(kind:String,previous:AnswerSetting,enabled:Boolean,valid:()->Boolean)=db.atomic{
        check(valid() && previous==adaptation(kind))
        if(enabled==previous.enabled)return@atomic
        db.put(owner,"state","adapt_v1_"+kind,previous.revision,JSONObject().put("enabled",enabled))
        check(valid())
        ChoiceOrigin.invalidate(owner)
    }
    // Local control, independent of recording permission and sharing grants.
    // Unknown/corrupt state must never enable learning.
    data class AnswerSetting(val enabled:Boolean,val revision:Long)
    fun answerSetting():AnswerSetting {
        val stored=db.record(owner,"state","answer_filter_v1")?:return AnswerSetting(true,0)
        return AnswerSetting(stored.value.opt("enabled")==true,stored.revision)
    }
    fun setAnswerSetting(previous:AnswerSetting,enabled:Boolean,valid:()->Boolean)=db.atomic {
        check(valid() && previous==answerSetting())
        if(previous.enabled==enabled)return@atomic
        db.put(owner,"state","answer_filter_v1",previous.revision,JSONObject().put("enabled",enabled))
        check(valid())
        ChoiceOrigin.invalidate(owner)
    }
    private fun rankingHistory():List<JSONObject>{
        if(!answerSetting().enabled)return emptyList()
        val p=permission()
        if(!p.enabled)return emptyList()
        val value=row()?.value?:return emptyList()
        if(value.optLong("revision")!=p.revision)return emptyList()
        val active=value.optJSONArray("events")?:return emptyList()
        val older=overflow(value,p)
        val current=(0 until active.length()).map{active.getJSONObject(it)}.filter{
            it.optLong("at")>value.optLong("since") && it.optString("module")=="answer"
        }
        return if(permission()==p)allowedPicks(older+current,p) else emptyList()
    }
    // The ranking window is deliberately bounded. Reports and an offline
    // outbox must still see older entries until the permission revision changes.
    private fun pageKey(revision:Long,index:Long)="guide_page_${revision}_$index"
    private fun archiveSize(value:JSONObject,p:UsageStore.Permission):Long =
        if(value.optLong("revision")==p.revision)value.optLong("archived").also{require(it>=0)} else 0L
    private fun page(revision:Long,index:Long,record:RehabDatabase.Record?=db.record(owner,"state",pageKey(revision,index))):JSONArray{
        val value=checkNotNull(record).value
        check(value.getLong("revision")==revision && value.getLong("index")==index)
        return value.getJSONArray("events")
    }
    private fun persist(value:JSONObject,expected:Long,p:UsageStore.Permission,ordered:List<JSONObject>,valid:()->Boolean={true}){
        check(ordered.size<=513)
        var size=archiveSize(value,p)
        if(value.optLong("revision")!=p.revision){
            value.remove("answerOverflowV1")
            value.remove("preferenceOverflowV1")
            value.remove("practiceOverflowV1")
        }
        if(ordered.size>512){
            val evicted=ordered.first()
            if(ActivityGuide.scoredPractice(evicted) && evicted.getLong("at")>value.optLong("since")){
                // Keep the five most recent attributable games per mode, activity and
                // language, even when delayed sync delivers them out of order.
                val counts=mutableMapOf<Triple<String,String,String>,Int>()
                val kept=(practiceIndex(value,p)+evicted)
                    .sortedWith(compareBy<JSONObject>{it.getLong("at")}.thenBy{it.getString("eventId")})
                    .asReversed().filter{
                        val group=Triple(it.getString("language"),it.getString("context"),it.getString("exercise"))
                        val n=(counts[group]?:0)+1
                        counts[group]=n
                        n<=5
                    }.take(360).asReversed()
                value.put("practiceOverflowV1",JSONArray(kept))
            }
            if(evicted.optString("module") in setOf("choice","music","video") && ChoiceOrigin.confirmed(evicted)){
                val kept=recentPicks(preferences(value,p)+evicted,value.optLong("since"))
                value.put("preferenceOverflowV1",JSONArray(kept))
            }
            if(evicted.optString("module")=="answer" && ChoiceOrigin.confirmed(evicted) &&
               evicted.optString("exercise") in answerIds && evicted.getLong("at")>value.optLong("since")){
                // A late import can predate entries already archived on this device.
                val sorted=(overflow(value,p)+evicted).sortedWith(
                    compareBy<JSONObject>{it.getLong("at")}.thenBy{it.getString("eventId")})
                val retained=mutableMapOf<String,Int>()
                val recent=sorted.asReversed().filter{
                    val id=it.getString("exercise")
                    val n=(retained[id]?:0)+1
                    retained[id]=n
                    n<=24
                }.asReversed()
                value.put("answerOverflowV1",JSONArray(recent))
            }
            val index=size/128
            val key=pageKey(p.revision,index)
            val row=db.record(owner,"state",key)
            val items=if(row==null)JSONArray() else page(p.revision,index,row)
            check(items.length().toLong()==size%128)
            db.put(owner,"state",key,row?.revision?:0,JSONObject().put("revision",p.revision)
                .put("index",index).put("events",items.put(ordered.first())))
            size++
        }
        check(permission()==p && valid())
        db.put(owner,"state",KEY,expected,value.put("events",JSONArray(ordered.takeLast(512)))
            .put("revision",p.revision).put("archived",size))
        // An asynchronous speech/role lease can expire during encryption. Fail
        // inside the same transaction so neither overflow nor head is committed.
        check(permission()==p && valid())
    }
    /** Snapshot the head before reading append-only pages. Ignore a concurrent
     * append past the snapshot boundary. Never advance on a missing page. */
    fun history(p:UsageStore.Permission,includeBeforeReset:Boolean):Sequence<JSONObject> = sequence {
        if(!p.enabled)return@sequence
        check(permission()==p)
        val head=row()?.value?:return@sequence
        if(head.optLong("revision")!=p.revision)return@sequence
        val size=archiveSize(head,p)
        val cut=head.optLong("since")
        val excluded=if(includeBeforeReset)emptySet() else exclusions(p).map{it.getString("exclude")}.toSet()
        var read=0L
        while(read<size){
            check(permission()==p)
            val items=page(p.revision,read/128)
            val n=minOf(128L,size-read).toInt()
            check(items.length() in n..128)
            for(i in 0 until n){
                val event=items.getJSONObject(i)
                if(includeBeforeReset || (event.optLong("at")>cut && event.optString("eventId") !in excluded))yield(event)
            }
            read+=n
        }
        check(permission()==p)
        val entries=head.optJSONArray("events")?:JSONArray()
        for(i in 0 until entries.length()){
            val event=entries.getJSONObject(i)
            if(includeBeforeReset || (event.optLong("at")>cut && event.optString("eventId") !in excluded))yield(event)
        }
        check(permission()==p)
    }
    private fun append(event:JSONObject,p:UsageStore.Permission,started:Long,valid:()->Boolean={true})=db.atomic {
        if(!p.enabled||permission()!=p||!valid())return@atomic
        val old=row()
        val value=old?.value?:JSONObject()
        if(started<=value.optLong("since"))return@atomic
        val entries=if(value.optLong("revision")==p.revision)value.optJSONArray("events")?:JSONArray() else JSONArray()
        val added=event.put("at",System.currentTimeMillis()).put("eventId",java.util.UUID.randomUUID().toString())
        val ordered=((0 until entries.length()).map{entries.getJSONObject(it)}+added)
            .sortedWith(compareBy<JSONObject>{it.getLong("at")}.thenBy{it.optString("eventId")})
        if(!valid()){event.remove("eventId");return@atomic}
        persist(value,old?.revision?:0,p,ordered,valid)
    }
    /** Import only validated, confirmed actions. Never infer a choice from a caller's speech. */
    fun mergeChoice(event:JSONObject,permission:UsageStore.Permission):Unit = db.atomic {
        check(permission.enabled && this.permission()==permission)
        val old=row()
        val value=old?.value?:JSONObject()
        if(event.getLong("at")<=value.optLong("since")){
            // A reset cannot undo an already authorized result in transit. Retain
            // only the strict practice projection. All adaptive readers enforce
            // the cutoff and the receiver marks this ID as already exchanged.
            if(event.optString("module")!="practice")return@atomic
            check(GuideExchange.same(event,GuideExchange.practiceSummary(event)))
        }
        val entries=if(value.optLong("revision")==permission.revision)value.optJSONArray("events")?:JSONArray() else JSONArray()
        val list=(0 until entries.length()).map{entries.getJSONObject(it)}
        val existing=list.firstOrNull{it.optString("eventId")==event.getString("eventId")}
            ?: if(archiveSize(value,permission)>0)history(permission,true).firstOrNull{
                it.optString("eventId")==event.getString("eventId")
            } else null
        if(existing!=null){
            check(GuideExchange.same(existing,event)){"PROFILE_EVENT_CONFLICT"}
            return@atomic
        }
        val ordered=(list+event).sortedWith(compareBy<JSONObject>{it.getLong("at")}.thenBy{it.optString("eventId")})
        persist(value,old?.revision?:0,permission,ordered)
    }
    @JvmOverloads fun practice(raw:String,lang:String,shared:Boolean,p:UsageStore.Permission,started:Long,
                               ticket:Long?=null):String?{
        require(raw.length<=512)
        val v=JSONObject(raw)
        val kind=v.getString("kind")
        require(kind in games && (shared||kind!="lesson"))
        val outcome=v.getString("outcome")
        require(outcome in setOf("STOPPED","DECLINED","COMPLETED","WON","LOST","DRAW"))
        val event=JSONObject().put("module","practice").put("exercise",kind).put("language",lang)
            .put("shared",shared).put("outcome",outcome).put("durationMs",v.getLong("ms").coerceIn(0L,86400000L))
            .put("level",v.getInt("level").coerceIn(2,3))
        for(k in listOf("correct","help","errors","attempts"))event.put(k,v.optInt(k).coerceIn(0,1000))
        ChoiceOrigin.annotate(event,owner,started,if(shared)"joint" else "individual")
        // A shared board is not personal evidence. Only a fresh session with
        // counted patient-side moves can contribute to practice difficulty.
        fun personal()=ticket!=null && ChoiceOrigin.accepts(owner,ticket) &&
            (!v.has("resumed") || v.opt("resumed")==false) &&
            ActivityGuide.practiceCounts(v) && event.getInt("attempts")>0
        if(personal())event.put("actor","patient")
        else if(event.optString("actor")=="patient")event.put("actor","unknown")
        append(event,p,started){
            if(event.optString("actor")=="patient" && !personal())event.put("actor",if(shared)"joint" else "unknown")
            true
        }
        return event.optString("eventId").takeIf{it.isNotBlank()}
    }
    @JvmOverloads fun choice(kind:String,lang:String,p:UsageStore.Permission,started:Long,valid:()->Boolean={true}){
        require(kind in LearningCatalog.categories+listOf("games","social","communication","puzzle","drawing","music"))
        val event=JSONObject().put("module","choice").put("exercise",kind).put("language",lang).put("outcome","CHOSEN")
        append(ChoiceOrigin.annotate(event,owner,started,"menu"),p,started,valid)
    }
    /** Only an intentional tap on a displayed open-question option is a learning signal. */
    @JvmOverloads fun answer(id:String,lang:String,p:UsageStore.Permission,started:Long,context:String="ambient",valid:()->Boolean={true}){
        require(id in answerIds && lang in setOf("sl","uk") && context in listOf("ambient","call"))
        val setting=answerSetting()
        if(!setting.enabled)return
        val ticket=ChoiceOrigin.ticket(owner)?:return
        fun allowed()=valid() && ChoiceOrigin.accepts(owner,ticket) && answerSetting()==setting
        val row=ChoiceOrigin.annotate(JSONObject().put("module","answer").put("exercise",id)
            .put("language",lang).put("outcome","CHOSEN"),owner,started,context)
        if(!ChoiceOrigin.confirmed(row))return
        val prev=ChoiceOrigin.previous(owner,context,p.revision,since())
        if(prev.isNotEmpty())row.put("previous",prev)
        append(row,p,started,::allowed)
        if(allowed() && row.has("eventId") && permission()==p)ChoiceOrigin.remember(owner,context,p.revision,id,row.getLong("at"))
    }
    @JvmOverloads fun rankAnswers(ids:List<String>,channel:String="ambient",language:String="",
                                  refinement:AnswerPolicy.Refinement?=null):List<String>{
        val actor=ChoiceOrigin.ticket(owner)?:return ids
        fun context():AnswerPolicy.Session {
            val p=permission()
            return AnswerPolicy.Session(owner,p.revision,since(),p.enabled && answerSetting().enabled && ChoiceOrigin.accepts(owner,actor),
                language=language,channel=channel,actor=actor)
        }
        val session=context()
        if(!session.enabled)return ids
        val prev=ChoiceOrigin.previous(owner,channel,session.revision,session.generation)
        val scores=ChoiceOrigin.scores(rankingHistory(),ids,prev)
        val local=AnswerPolicy.rank(ids,ids.sortedByDescending{scores[it]?:0},scores.isNotEmpty(),session,::context)
        if(refinement==null)return local
        val order=refinement.resolve(ids,local,scores,session,::context)
        return if(runCatching{context()==session}.getOrDefault(false))order else ids
    }
    fun explanation()=explain("").mapValues{it.value.score}
    fun explain(channel:String):Map<String,ChoiceOrigin.Reason> {
        require(channel in listOf("","call","ambient"))
        val consent=permission()
        val cut=since()
        val setting=answerSetting()
        if(!consent.enabled || !setting.enabled)return emptyMap()
        val previous=if(channel.isEmpty())"" else ChoiceOrigin.previous(owner,channel,consent.revision,cut)
        val history=rankingHistory()
        return topics.flatMap{ids->
                ChoiceOrigin.reasons(history,ids,previous).filterValues{it.score>0}.toList()
            }.toMap().takeIf{permission()==consent && since()==cut && answerSetting()==setting}.orEmpty()
    }
    fun video(id:String,lang:String,tap:ChoiceOrigin.MediaTap){
        require(id.matches(Regex("[0-9a-f]{64}")))
        val p=permission()
        if(!tap.claim(owner,p,id))return
        val started=tap.started
        val v=JSONObject().put("module","video").put("source",id).put("language",lang.ifBlank{"und"}).put("outcome","CHOSEN")
        append(ChoiceOrigin.annotate(v,owner,started,"media"),p,started){tap.current(owner,p)}
    }
    fun music(id:String,done:Boolean,p:UsageStore.Permission,started:Long){
        require(id.length in 1..96)
        val v=JSONObject().put("module","music").put("exercise","music").put("track",id)
            .put("outcome",if(done)"COMPLETED" else "PLAYED")
        append(ChoiceOrigin.annotate(v,owner,started,"media",true),p,started)
    }
    fun selectedMusic(id:String,tap:ChoiceOrigin.MediaTap){
        require(id.length in 1..96)
        val p=permission()
        if(!tap.claim(owner,p,id))return
        val started=tap.started
        val v=JSONObject().put("module","music").put("exercise","music").put("track",id).put("outcome","CHOSEN")
        append(ChoiceOrigin.annotate(v,owner,started,"media"),p,started){tap.current(owner,p)}
    }
    /** Only measured foreground segments contribute. Ignore uncertainty rather than invent duration. */
    fun intervals(from:Long,to:Long):Map<String,List<com.rehab2.patient.PatientDates.Interval>>{
        val p=permission()
        if(!p.enabled)return emptyMap()
        val out=mutableMapOf<String,MutableList<com.rehab2.patient.PatientDates.Interval>>()
        for(row in db.list(owner,"observation")){
            val v=row.value
            if(v.optString("module")!=com.rehab2.patient.PatientUsage.MODULE||v.optString("owner")!=owner)continue
            val k=v.optString("activity")
            if(k !in com.rehab2.patient.PatientUsage.activities)continue
            val parts=v.optJSONArray("segments")?:continue
            for(i in 0 until parts.length()){
                val part=parts.optJSONObject(i)?:continue
                if(part.optLong("permissionRevision")!=p.revision)continue
                val span=runCatching{com.rehab2.patient.PatientUsage.interval(part)}.getOrNull()?:continue
                val start=maxOf(span.start,from)
                val end=minOf(span.end,to)
                if(end>start)out.getOrPut(k){mutableListOf()}.add(com.rehab2.patient.PatientDates.Interval(start,end))
            }
        }
        return out
    }
    fun recommendations(ids:List<String>,favorites:Set<String>):List<String>{
        val ticket=ChoiceOrigin.ticket(owner)?:return emptyList()
        val p=permission()
        if(!p.enabled)return emptyList()
        val cut=since()
        if(!adaptation("music").enabled)return emptyList()
        val stars=db.record(owner,"state","music_preferences")
        val verified=com.rehab2.music.MusicPreferences.confirmed(owner,stars?.value,p.revision,cut)
        val picks=ActivityGuide.recommendations(preferenceHistory(),ids,verified.intersect(favorites))
        return if(permission()==p && ChoiceOrigin.accepts(owner,ticket) && since()==cut &&
            db.record(owner,"state","music_preferences")?.revision==stars?.revision)picks else emptyList()
    }
    private fun practiceIndex(value:JSONObject,p:UsageStore.Permission):List<JSONObject>{
        if(value.optLong("revision")!=p.revision)return emptyList()
        val rows=value.optJSONArray("practiceOverflowV1")?:return emptyList()
        check(rows.length()<=360)
        return (0 until rows.length()).map{rows.getJSONObject(it)}.filter{
            it.getLong("at")>value.optLong("since") && ActivityGuide.scoredPractice(it)
        }
    }
    fun levels(lang:String,shared:Boolean):JSONObject{
        val ticket=ChoiceOrigin.ticket(owner)?:return JSONObject()
        val p=permission()
        val setting=if(shared)"practice" else "games"
        if(!p.enabled || !adaptation(setting).enabled)return JSONObject()
        val result=db.atomic{
            val head=row()?.value?:return@atomic JSONObject()
            ActivityGuide.levels(practiceIndex(head,p)+events(),lang,shared)
        }
        return if(permission()==p && adaptation(setting).enabled && ChoiceOrigin.accepts(owner,ticket))result else JSONObject()
    }
}
