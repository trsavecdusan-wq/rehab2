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
            "games"->require(exercise in games)
            else->error("UNSUPPORTED_RESULT")
        }
        for(k in listOf("correct","incorrect","help","pauses"))result.put(k,number(v,k,1000000))
        if(outcome=="DECLINED")require(result.getInt("correct")==0&&result.getInt("incorrect")==0)
        ChoiceOrigin.project(v,result)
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
        guide.events(true).filter{it.has("eventId") && it.optString("module") in setOf("practice","video","music")}.forEach{add(it)}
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
