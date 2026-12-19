package com.rehab2.rehabilitation

import org.json.JSONObject

/** Called only with records already scoped to a single owner. Timing never ranks ability. */
object ActivityGuide {
    fun order(choices:List<String>,previous:String,history:List<JSONObject>,language:String):List<String>{
        val recent=history.filter{ChoiceOrigin.personal(it) && it.optString("language")==language&&it.optString("outcome") in setOf("COMPLETED","STOPPED","DECLINED")}
            .sortedByDescending{it.optLong("at")}.take(16)
        fun score(k:String):Int{
            val rows=recent.filter{it.optString("category")==k||it.optString("exercise")==k}
            val support=rows.count{it.optInt("help")>0||it.optInt("incorrect")>0}
            val mastered=rows.count{it.optInt("correct")>0&&it.optInt("help")==0&&it.optInt("incorrect")==0}
            return (if(k==previous)1000 else 0)+rows.size*2+mastered-
                (if(support>=2)5 else 0)+(if(rows.firstOrNull()?.optString("outcome") in listOf("STOPPED","DECLINED"))50 else 0)
        }
        return choices.distinct().sortedBy(::score)
    }
    /** Spaced retrieval. A repeat is offered after other items. No latency feature. */
    fun item(ids:List<String>,history:List<JSONObject>,category:String,lang:String):Int{
        val seen=history.filter{ChoiceOrigin.personal(it) && it.optString("category")==category&&it.optString("language")==lang&&
            it.optString("outcome")=="COMPLETED"}.sortedByDescending{it.optLong("at")}.take(12).flatMap{v->
            val a=v.optJSONArray("responses")
            (0 until (a?.length()?:0)).reversed().mapNotNull{a?.optJSONObject(it)}
        }
        return ids.indices.minByOrNull{i->
            val rows=seen.filter{it.optString("item")==ids[i]}
            val spaced=if(seen.firstOrNull()?.optString("item")==ids[i])1000 else 0
            val needsPractice=rows.take(4).count{it.optBoolean("help")||!it.optBoolean("correct")}
            spaced+rows.size-(if(needsPractice>=2)5 else 0)
        }?:0
    }

    /** Keep every allowed option visible, balancing recent sessions and prior choices. */
    fun daily(choices:List<String>,log:List<JSONObject>,language:String,now:Long):List<String>{
        val today=since("day",now)
        val rows=log.filter{it.optLong("at") in (now-28L*86400000)..now &&
            it.optString("language") in setOf("",language)}.sortedByDescending{it.optLong("at")}
        fun kind(v:JSONObject)=when(v.optString("module")){
            "learning"->v.optString("category")
            "games","practice"->if(v.optString("exercise")=="puzzle")"puzzle" else "games"
            "drawing"->"drawing"
            "choice"->v.optString("exercise")
            "music","video"->v.optString("module")
            else->""
        }
        val rotated=choices.distinct().sortedBy{Math.floorMod(choices.indexOf(it)+(today/86400000).toInt(),choices.size)}
        return rotated.sortedBy{k->
            // Aggregate positive preference only from explicit selections. Clinical
            // outcomes can defer today's offer, never count as a like or dislike.
            val same=rows.filter{kind(it)==k}
            val selected=same.filter{ChoiceOrigin.confirmed(it)}
            val attended=same.firstOrNull{
                ChoiceOrigin.personal(it) && it.optString("context")=="individual" &&
                    it.optString("outcome") in setOf("DECLINED","COMPLETED","STOPPED") && it.optLong("at")>=today
            }
            val days=selected.map{since("day",it.optLong("at"))}.distinct().size
            val postpone=when{
                attended?.optString("outcome") in listOf("DECLINED","STOPPED")->100
                attended!=null || (selected.firstOrNull()?.optLong("at")?:0)>=today->40
                else->0
            }
            postpone-10.0*(days+1)/(days+2)
        }
    }

    fun since(period:String,now:Long):Long=java.util.Calendar.getInstance().run{
        timeInMillis=now;set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0)
        set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)
        when(period){
            "week"->add(java.util.Calendar.DAY_OF_MONTH,-6)
            "month"->add(java.util.Calendar.MONTH,-1)
            else->Unit
        }
        timeInMillis
    }
    fun recommendations(events:List<JSONObject>,ids:List<String>,favorites:Set<String>):List<String>{
        val history=events.filter{it.optString("module")=="music" && ChoiceOrigin.confirmed(it)}.takeLast(64)
        val recent=history.lastOrNull()?.optString("track")
        return ids.map{key->
            val rows=history.filter{it.optString("track")==key}
            key to ((if(key in favorites)5 else 0)+rows.size.coerceAtMost(5)-
                (if(key==recent)4 else 0))
        }.filter{it.second>0}.sortedByDescending{it.second}.take(3).map{it.first}
    }
    fun practiceCounts(row:JSONObject)=listOf("correct","attempts","errors","help").all{field->
        val n=row.opt(field)
        (n is Int || n is Long) && (n as Number).toLong() in 0L..1000L
    }
    fun scoredPractice(row:JSONObject):Boolean{
        val shared=row.opt("shared") as? Boolean ?:return false
        if(row.optString("module")!="practice" || !ChoiceOrigin.patientEvidence(row) ||
            !practiceCounts(row) || row.optString("context")!=(if(shared)"joint" else "individual") ||
            row.optString("language").isBlank() || row.optInt("attempts")<=0)return false
        // Mirror play-ui's terminal outcomes and play-engine's patient-side counters.
        // Inconsistent legacy rows stay in clinical history but never raise difficulty.
        val kind=row.optString("exercise")
        val outcome=row.optString("outcome")
        if(kind=="durak" || kind=="easy")return outcome in setOf("WON","LOST","DRAW") &&
            row.getInt("correct")==0 && row.getInt("errors")==0
        if(kind=="lesson" && !shared)return false
        return kind in setOf("memory","objects","shapes","sorting","routine","lesson","puzzle") &&
            outcome=="COMPLETED" && row.getInt("attempts")==row.getInt("correct")+row.getInt("errors")
    }
    fun levels(events:List<JSONObject>,lang:String,shared:Boolean):JSONObject{
        val log=ChoiceOrigin.unambiguous(events).filter{
            scoredPractice(it) && it.optString("language")==lang && it.optBoolean("shared")==shared
        }
        val result=JSONObject()
        for(kind in listOf("durak","easy","objects","shapes","sorting","routine","lesson","memory","puzzle")){
            val rows=log.filter{it.optString("exercise")==kind&&it.optString("outcome") in setOf("WON","LOST","DRAW","COMPLETED")}.takeLast(5)
            if(rows.size<3)continue
            val wins=rows.count{(it.optString("outcome")=="WON"&&it.optInt("help")==0)||
                (it.optString("outcome")=="COMPLETED"&&it.optInt("errors")==0&&it.optInt("help")==0&&
                    it.optInt("correct")>=2 && it.optInt("correct")==it.optInt("attempts") && kind in setOf("objects","shapes","routine","sorting","lesson"))}
            // A completed board can be entirely the partner's work. Legacy
            // rows only tracked joint rounds and have zero personal attempts.
            val memory=kind=="memory"&&rows.all{
                val hits=it.optInt("correct")
                val misses=it.optInt("errors",-1)
                it.optString("outcome")=="COMPLETED" && it.optInt("help")==0 &&
                    hits>=2 && misses in 0..2 && it.optInt("attempts")==hits+misses
            }
            val puzzle=kind=="puzzle"&&rows.all{it.optInt("attempts")>0&&it.optInt("errors",99)==0&&it.optInt("help")==0}
            if(memory||puzzle||(kind !in setOf("memory","puzzle")&&wins*4>=rows.size*3))result.put(kind,3)
        }
        return result
    }
}

/** A tap can return to the communicator's chooser, never a station, URL
 * or phone number. Only the process which received the tap can request it. */
object DailyMenu {
    private var target:String?=null
    private var profile=""
    private var issued=0L
    @Synchronized fun request(owner:String,menu:String,now:Long){
        require(owner.isNotBlank() && menu in setOf("social","video"))
        profile=owner;target=menu;issued=now
    }
    @Synchronized fun consume(owner:String,now:Long,busy:Boolean):String?{
        val menu=target
        target=null
        val allowed=owner==profile && !busy && now>=issued && now-issued<=5000
        profile=""
        return if(allowed)menu else null
    }
    @Synchronized fun pending()=target!=null
}
