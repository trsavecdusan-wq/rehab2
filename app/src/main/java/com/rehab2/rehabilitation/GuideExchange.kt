package com.rehab2.rehabilitation

import com.rehab2.data.RehabDatabase
import com.rehab2.patient.UsageStore
import org.json.JSONObject
import java.util.UUID

/** Encrypted, consent-scoped evidence only. No raw board, item IDs, captions or photos. */
internal object GuideExchange {
    private val terminal=setOf("COMPLETED","STOPPED","DECLINED","INTERRUPTED")
    private val games=setOf("memory","blocks","bubbles","butterfly","sorting","garden","puzzle","coffee","memories")
    private val modes=LearningCatalog.modes+"sequence_next"

    fun validateId(id:String) { require(UUID.fromString(id).toString()==id) }

    fun number(v:JSONObject,k:String,max:Long):Long {
        val n=v.get(k)
        require(n is Long || n is Int)
        return (n as Number).toLong().also{require(it in 0..max)}
    }

    /** Normalize integer representations after Android JSON round trips. */
    fun same(a:JSONObject,b:JSONObject):Boolean {
        val keys=a.keys().asSequence().toSet()
        return keys==b.keys().asSequence().toSet() && keys.all{
            val left=a.get(it);val right=b.get(it)
            if((left is Int||left is Long)&&(right is Int||right is Long))
                (left as Number).toLong()==(right as Number).toLong() else left==right
        }
    }

    /** Validate the original sender's record before adapting anything to the
     * receiving tablet. Permission revisions are device-local. Positive source
     * revisions do not on their own authorize receipt or access. */
    fun checkedActivity(kind:String,id:String,bytes:ByteArray,version:Int,outgoingRevision:Long?):JSONObject{
        validateId(id)
        require(version in 1..1026)
        val value=JSONObject(String(bytes,Charsets.UTF_8))
        val encoded=value.toString().toByteArray(Charsets.UTF_8)
        try{require(bytes.contentEquals(encoded))}finally{encoded.fill(0)}
        when(kind){
            "statistics"->{
                require(value.length()==3)
                val usage=com.rehab2.patient.PatientUsage
                require(value.getString("activity") in usage.activities)
                validateId(value.get("session") as? String?:error("SESSION"))
                val segment=value.getJSONObject("segment")
                require(segment.get("id")==id)
                usage.interval(segment)
                if(outgoingRevision!=null)require(segment.getLong("permissionRevision")==outgoingRevision)
            }
            "learning"->{
                require(version>=2 && value.get("eventId")==id && same(value,summary(id,value)))
            }
            "progress"->{
                require(version>=2 && value.get("eventId")==id)
                val at=number(value,"at",Long.MAX_VALUE)
                require(at>0)
                if(value.has("exclude")){
                    require(version>=3 && value.length()==4 && number(value,"targetAt",at)>0)
                    val target=value.get("exclude") as? String?:error("TARGET")
                    validateId(target)
                    require(target!=id)
                }else require(value.length()==2)
            }
            "profile","reporting","contact","proposal","language","reportLocale","plan","lessonReset"->com.rehab2.data.ProfileFields.checkWire(kind,id,value,version)
            "favorite"->{
                com.rehab2.data.TvBookmarks.checkWire(id,value,version)
            }
            "aiMemory"->{
                require(value.get("eventId")==id)
                require(version>=2 || (value.optString("module")!="answer" && !value.has("proof")))
                require(same(value,choice(value)))
            }
            else->error("UNSUPPORTED_ACTIVITY")
        }
        return value
    }

    /** Strict projection. Do not copy arbitrary event fields, utterances, names or local preferences. */
    fun choice(row:JSONObject):JSONObject {
        val id=row.getString("eventId")
        validateId(id)
        val kind=row.getString("module")
        if(kind=="practice")return practiceSummary(row)
        val out=JSONObject().put("eventId",id).put("at",number(row,"at",Long.MAX_VALUE).also{require(it>0)}).put("module",kind)
        if(kind!="music")out.put("language",row.getString("language").also{require(it.matches(Regex("[a-zA-Z-]{2,16}")))})
        when(kind){
            "answer"->{
                require(row.getString("outcome")=="CHOSEN" && row.getString("language") in setOf("sl","uk"))
                out.put("outcome","CHOSEN").put("exercise",row.getString("exercise").also{
                    require(it in PersonalGuide.answerIds)
                })
            }
            "choice"->{
                require(row.getString("outcome")=="CHOSEN")
                out.put("outcome","CHOSEN").put("exercise",row.getString("exercise").also{
                    require(it in LearningCatalog.categories+listOf("games","social","communication","puzzle","drawing","music"))
                })
            }
            "video"->{
                out.put("source",row.getString("source").also{require(it.matches(Regex("[0-9a-f]{64}")))})
                if(row.has("proof"))out.put("outcome",row.getString("outcome").also{require(it=="CHOSEN")})
            }
            "music"->out.put("exercise","music").put("track",row.get("track").also{require(it is String);validateId(it)})
                .put("outcome",row.getString("outcome").also{require(it=="PLAYED"||it=="COMPLETED"||(row.has("proof")&&it=="CHOSEN"))})
            else->error("UNSUPPORTED_ACTIVITY")
        }
        com.rehab2.rehabilitation.ChoiceOrigin.project(row,out)
        return out
    }

    /** A validated result can arrive after a learning reset. Its exercise counts
     * still belong in the clinical report, but never carry media or a transcript. */
    fun practiceSummary(row:JSONObject):JSONObject {
        val id=row.getString("eventId")
        validateId(id)
        require(row.get("module")=="practice")
        val out=JSONObject().put("eventId",id).put("module","practice")
            .put("at",number(row,"at",Long.MAX_VALUE).also{require(it>0)})
            .put("language",row.getString("language").also{require(it.matches(Regex("[a-zA-Z-]{2,16}")))})
        out.put("exercise",row.getString("exercise").also{require(it in PersonalGuide.games)})
        out.put("outcome",row.getString("outcome").also{require(it in setOf("STOPPED","DECLINED","COMPLETED","WON","LOST","DRAW"))})
        out.put("shared",row.get("shared").also{require(it is Boolean)}).put("durationMs",number(row,"durationMs",86400000L))
        out.put("level",number(row,"level",3).also{require(it>=2)}.toInt())
        for(k in listOf("correct","help","errors","attempts"))out.put(k,number(row,k,1000).toInt())
        ChoiceOrigin.project(row,out)
        return out
    }

    fun summary(id:String,v:JSONObject):JSONObject {
        validateId(id)
        val module=v.getString("module")
        val exercise=v.getString("exercise")
        val outcome=v.getString("outcome")
        require(outcome in terminal)
        val result=JSONObject().put("eventId",id).put("module",module).put("exercise",exercise)
            .put("outcome",outcome).put("language",v.getString("language").also{require(it.matches(Regex("[a-zA-Z-]{2,16}")))})
            .put("at",number(v,"at",Long.MAX_VALUE).also{require(it>0)})
            .put("durationMs",number(v,"durationMs",Long.MAX_VALUE))
            .put("level",number(v,"level",100))
        when(module){
            "learning"->{
                val category=v.getString("category")
                require(category in LearningCatalog.categories && modes.any{exercise==category+"_"+it})
                result.put("category",category)
                require(result.getInt("level") in 2..6)
                result.put("repeats",number(v,"repeats",1000000))
            }
            "games"->{
                require(exercise in games)
                require(result.getInt("level") in (if(exercise=="memory")2..6 else 1..6))
            }
            else->error("UNSUPPORTED_RESULT")
        }
        for(k in listOf("correct","incorrect","help","pauses"))result.put(k,number(v,k,1000000))
        if(outcome=="DECLINED")require(result.getInt("correct")==0&&result.getInt("incorrect")==0)
        ChoiceOrigin.project(v,result)
        if(result.has("proof"))require(result.getString("context")=="individual")
        return result
    }

    fun local(owner:String,id:String,value:JSONObject,permission:UsageStore.Permission):JSONObject? {
        if(!permission.enabled || value.optLong("guideRevision")!=permission.revision ||
            value.optString("outcome") !in terminal)return null
        val v=when(value.optString("module")){
            "learning"->value
            "games"->{
                val result=GameRecord.validate(owner,id,value)
                JSONObject(value.toString()).put("correct",result.correct).put("incorrect",result.incorrect)
            }
            else->return null
        }
        return summary(id,v)
    }

    fun receive(db:RehabDatabase,owner:String,id:String,v:JSONObject,p:UsageStore.Permission) {
        check(p.enabled && UsageStore(db).permission(owner)==p)
        val accepted=summary(id,v)
        check(same(v,accepted))
        val existing=db.record(owner,"result",id)
        if(existing!=null){
            check(same(checkNotNull(local(owner,id,existing.value,p)),accepted)){"RESULT_CONFLICT"}
            return
        }
        val key="evidence_"+id
        val old=db.record(owner,"sync",key)
        if(old!=null){
            check(same(old.value.getJSONObject("summary"),accepted)){"RESULT_CONFLICT"}
            return
        }
        db.put(owner,"sync",key,0,JSONObject().put("permission",p.revision).put("summary",accepted))
    }

    /** Prefer the detailed local row only when it agrees with the imported projection.
     * An imported summary is evidence, never a resumable game or an instruction to play. */
    fun evidence(db:RehabDatabase,owner:String):List<JSONObject> = db.atomic {
        val guide=PersonalGuide(db,owner)
        val p=guide.permission()
        if(!p.enabled || ChoiceOrigin.current(owner)!="patient")return@atomic emptyList<JSONObject>()
        val cut=guide.since()
        val byId=linkedMapOf<String,JSONObject>()
        for(r in imported(db,owner))byId[r.getString("eventId")]=r
        for(r in db.list(owner,"result")){
            if(r.value.optLong("guideRevision")!=p.revision)continue
            val v=r.value
            if(v.optString("module") !in setOf("games","learning"))continue
            if(byId.containsKey(r.id)){
                val projection=runCatching{local(owner,r.id,v,p)}.getOrNull()
                if(projection==null || !same(projection,byId.getValue(r.id))){
                    byId.remove(r.id)
                    continue
                }
            }
            byId[r.id]=JSONObject(v.toString()).put("eventId",r.id)
        }
        if(guide.permission()!=p || ChoiceOrigin.current(owner)!="patient")return@atomic emptyList<JSONObject>()
        val enabled=setOf("learning","games").filter{guide.adaptation(it).enabled}
        byId.values.filter{it.optString("module") in enabled && it.optLong("at")>cut && ChoiceOrigin.personal(it) && it.optString("context")=="individual"}
            .sortedWith(compareBy<JSONObject>{it.getLong("at")}.thenBy{it.getString("eventId")})
    }

    fun samples(db:RehabDatabase,owner:String,after:Long=0):List<LearningPolicy.Sample>{
        return evidence(db,owner).filter{it.optLong("at")>after && ChoiceOrigin.personal(it) && it.optString("module")=="learning"}.map {v->
        LearningPolicy.Sample(owner,v.optString("exercise"),v.optString("language"),v.optInt("level"),v.optInt("correct"),v.optInt("incorrect"),v.optInt("help"),v.optInt("repeats"),v.optString("outcome"))}
    }
    fun proposal(db:RehabDatabase,owner:String,kind:String,lang:String,s:JSONObject):LearningPolicy.Proposal {
        val maximum=s.getInt("maximum").coerceIn(2,3)
        val initial=LessonCollections.visibleCount(s.getInt("level"),maximum)
        if(s.optBoolean("manual") || ChoiceOrigin.current(owner)!="patient")return LearningPolicy.lesson(owner,kind,lang,initial,maximum,true,emptyList())
        val guide=PersonalGuide(db,owner)
        val p=guide.permission()
        if(!p.enabled || !guide.adaptation("learning").enabled)return LearningPolicy.lesson(owner,kind,lang,initial,maximum,true,emptyList())
        val cut=guide.since()
        val choice=db.record(owner,"state","learning_level_${kind}_$lang")?.value
        val restored=choice?.takeIf{p.enabled && it.optLong("permission")==p.revision && it.optLong("restoreAt")>cut}
        val start=LessonCollections.visibleCount(restored?.optInt("restoreLevel",initial)?:initial,maximum)
        val rows=samples(db,owner,restored?.optLong("restoreAt")?:cut)
        if(guide.permission()!=p || !guide.adaptation("learning").enabled || guide.since()!=cut || ChoiceOrigin.current(owner)!="patient")
            return LearningPolicy.lesson(owner,kind,lang,initial,maximum,true,emptyList())
        return LearningPolicy.lesson(owner,kind,lang,start,maximum,false,rows)
    }

    /** Use the same scoring rules on both tablets. Puzzle identity stays local. */
    fun gameLevel(records:List<JSONObject>,owner:String,kind:String,lang:String,level:Int):Int{
        if(kind !in setOf("memory","sorting","garden","butterfly","bubbles") || ChoiceOrigin.current(owner)!="patient")return level
        val recent=ChoiceOrigin.unambiguous(records).filter{it.optString("module")=="games" && ChoiceOrigin.personal(it) &&
            it.optString("context")=="individual" && it.optString("exercise")==kind && it.optString("language")==lang &&
            it.has("eventId")}.sortedWith(compareBy<JSONObject>{it.optLong("at")}.thenBy{it.getString("eventId")}).takeLast(3)
        if(recent.size!=3)return level
        val normalized=runCatching{
            recent.map{r->
                val id=r.getString("eventId")
                if(r.has("game")){
                    val validated=GameRecord.validate(owner,id,r)
                    summary(id,JSONObject(r.toString()).put("correct",validated.correct).put("incorrect",validated.incorrect))
                }else summary(id,r)
            }
        }.getOrNull()?:return level
        if(normalized.any{it.getString("outcome")!="COMPLETED" || it.getInt("level")!=level ||
            it.getInt("correct")<1 || it.getInt("help")!=0 || (kind=="memory" && it.getInt("correct")!=level)})return level
        val memory=kind=="memory"
        return when{
            normalized.all{it.getInt("incorrect")==0}->minOf(6,level+1)
            normalized.count{it.getInt("incorrect")>it.getInt("correct")*(if(memory)2 else 1)}>=2->
                maxOf(if(memory)2 else 1,level-1)
            else->level
        }
    }

    /** Only compare the last four independent attempts. In particular a
     * replaced photograph can retain its local ID, but not its fingerprint.
     * A remote summary has no photo identity. Never use it to identify one. */
    fun withSupport(records:List<JSONObject>,owner:String,kind:String,lang:String,level:Int,next:Int,
                    photo:String?,fingerprint:String?):Int{
        val actor=ChoiceOrigin.ticket(owner)?:return level
        if(kind !in games || kind in setOf("coffee","memories"))return level
        val minimum=if(kind=="memory")2 else 1
        if(level !in minimum..6 || next !in minimum..6)return level
        val attempts=ChoiceOrigin.unambiguous(records).filter{
            it.optString("module")=="games" && it.optString("exercise")==kind &&
                it.optString("language")==lang && it.optString("context")=="individual" && ChoiceOrigin.personal(it)
        }.sortedWith(compareBy<JSONObject>{it.optLong("at")}.thenBy{it.getString("eventId")}).takeLast(4)
        val lower=attempts.size==4 && attempts.all{v->
            runCatching{
                val id=v.getString("eventId")
                if(v.has("game"))GameRecord.validate(owner,id,v)
                else {
                    if(kind=="puzzle")return@runCatching false
                    require(same(v,summary(id,v)))
                }
                val help=v.opt("help")
                v.getString("outcome")=="COMPLETED" && number(v,"level",6)==level.toLong() &&
                    (help is Int || help is Long) && number(v,"help",1000000)>=0 &&
                    (kind!="puzzle" || (photo!=null && fingerprint!=null &&
                        v.getJSONObject("game").getString("photo")==photo &&
                        v.getJSONObject("game").getString("fingerprint")==fingerprint))
            }.getOrDefault(false)
        } && attempts.count{it.getInt("help")>0}>=3
        if(!ChoiceOrigin.accepts(owner,actor))return level
        return if(lower)(level-1).coerceAtLeast(minimum) else next
    }

    /** Resetting recommendations must not rewrite earlier clinical totals. */
    fun report(db:RehabDatabase,owner:String,from:Long,to:Long):List<JSONObject> = db.atomic {
        val guide=PersonalGuide(db,owner)
        val p=guide.permission()
        if(!p.enabled)return@atomic emptyList<JSONObject>()
        val rows=linkedMapOf<String,JSONObject>()
        fun add(row:JSONObject) {
            if(row.optLong("at") !in from until to)return
            val key=row.getString("eventId")
            val old=rows[key]
            if(old==null)rows[key]=row else check(same(old,row)){"RESULT_CONFLICT"}
        }
        for(r in db.list(owner,"result")){
            if(r.value.optLong("at") in from until to)
                local(owner,r.id,r.value,p)?.let{add(it)}
        }
        imported(db,owner).forEach{add(it)}
        guide.history(p,true).filter{it.has("eventId") && it.optString("module") in setOf("practice","video","music")}.forEach{add(it)}
        check(guide.permission()==p)
        rows.values.toList()
    }

    fun imported(db:RehabDatabase,owner:String):List<JSONObject>{
        val p=UsageStore(db).permission(owner)
        if(!p.enabled)return emptyList()
        return db.list(owner,"sync").asSequence().filter{
            it.id.startsWith("evidence_") && it.value.optLong("permission")==p.revision
        }.map{it.value.getJSONObject("summary")}.toList()
    }
}
