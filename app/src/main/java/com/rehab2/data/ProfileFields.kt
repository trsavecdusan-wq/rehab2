package com.rehab2.data

import com.rehab2.aac.ReportClock
import com.rehab2.calls.CallContactStore
import com.rehab2.rehabilitation.GuideExchange
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/** Only positive, typed projections. Absence of a local field never denotes
 * deletion. Concurrent values remain visible until a reviewed decision. */
internal class ProfileFields(private val db:RehabDatabase,private val local:String,
    private val shared:String,private val epoch:Long,private val version:Int){
    companion object {
        val flags=mapOf("contactDirectory" to 4,"profilePreferences" to 8,"reportSchedule" to 16,"proposalText" to 32,"patientLanguages" to 64,"reportLanguages" to 128,"learningPlan" to 256,"lessonResets" to 512)
        private val bits=mapOf("contact" to 4,"profile" to 8,"reporting" to 16,"proposal" to 32,"language" to 64,"reportLocale" to 128,"plan" to 256,"lessonReset" to 512)
        val causal=bits.keys+"favorite"
        fun enabled(version:Int,kind:String)=version in 7..1026 && ((version-3) and bits.getValue(kind))!=0
        private val bounds=mapOf("learning.rounds" to 1..10,"learning.minutes" to 1..60,
            "games.memoryPairs" to 2..6,"games.blocksLevel" to 1..6,"games.bubblesLevel" to 1..6,
            "games.butterflyLevel" to 1..6,"games.puzzleLevel" to 1..6,"games.sortingLevel" to 1..6,
            "games.gardenLevel" to 1..6,"games.coffeeLevel" to 1..3,"games.memoriesLevel" to 1..3)
        val languages=setOf("primaryLanguage","secondaryLanguage","displayLanguage","speechLanguage","learningLanguage")
        fun language(doc:JSONObject,key:String):String{
            require(key in languages)
            if(!doc.has(key))return ""
            return (doc.get(key) as String).also{require(it in setOf("","sl","uk"))}
        }
        fun applyLanguage(doc:JSONObject,key:String,before:String,next:String){
            validate("language",key,next)
            check(language(doc,key)==before)
            doc.put(key,next)
        }
        val preferences=bounds.keys+setOf("learning.instructionLanguage","learning.wordLanguage")
        // A separate grant. Never includes manual/automatic mode, consent,
        // personal recordings, allowed categories, device controls or module switches.
        val planLimits=mapOf("learning.responseDelayMs" to 0..3000,
            "games.fallIntervalMs" to 800..10000,"drawing.drawingWidth" to 2..24)
        const val LEVELS="learning.levels"
        val levelKeys=listOf("learning.level","learning.maximum")
        fun planKeys(field:String)=if(field==LEVELS)levelKeys else listOf(field.also{require(it in planLimits)})
        fun planValue(field:String,get:(String)->String?):String{
            val values=planKeys(field).map{get(it)}
            if(values.all{it==null})return ""
            if(values.any{it==null})return "" // incomplete local pairs require review before writing
            return values.joinToString("/"){checkNotNull(it)}.also{planChanges(field,it)}
        }
        fun planChanges(field:String,value:String):Map<String,String>{
            val keys=planKeys(field)
            val parts=value.split("/")
            require(parts.size==keys.size)
            val range=if(field==LEVELS)2..6 else planLimits.getValue(field)
            require(parts.all{it.toIntOrNull()?.let{n->n in range && n.toString()==it}==true})
            return keys.zip(parts).toMap()
        }
        fun schedule(field:String,raw:String):String{
            require(field in setOf("interim","evening","weekly") && raw.length in 1..80)
            return ReportClock.parse(raw,if(field=="interim")6 else 1).sorted()
                .joinToString(","){java.lang.String.format(java.util.Locale.ROOT,"%02d:%02d",it/60,it%60)}
        }
        fun contact(c:CallContactStore.Contact):String{
            CallContactStore.validate(c)
            return JSONArray(listOf(c.name,c.group,c.phone,c.email,c.language)).toString()
        }
        fun decode(field:String,raw:String):CallContactStore.Contact{
            val a=JSONArray(raw)
            require(a.length()==5 && CallContactStore.identity(field)==field)
            val s=List(5){a.get(it) as String}
            require(s.none{it.any{ch->ch.isISOControl() || ch in '\u202a'..'\u202e' || ch in '\u2066'..'\u2069'}} && s[2].length<=40)
            return CallContactStore.Contact(field,s[0],s[1],phone=s[2],email=s[3],language=s[4]).also{require(contact(it)==raw)}
        }
        // Device-only precondition. Never serialized into the wire format.
        fun guard(c:CallContactStore.Contact?):String =
            if(c==null)"" else listOf(c.iconId,c.incoming,c.outgoing,c.showSymbols).joinToString(":")
        fun mergeContact(field:String,raw:String,before:CallContactStore.Contact?,review:String?):CallContactStore.Contact? {
            val next=decode(field,raw)
            if(before==null)return if(review.isNullOrEmpty())next else null
            if(CallContactStore.identity(before.iconId)!=field)return null
            if(review!=null && review!=guard(before))return null
            if((before.incoming || before.outgoing) && review==null)return null
            return next.copy(iconId=before.iconId,incoming=before.incoming,outgoing=before.outgoing,
                showSymbols=before.showSymbols)
        }
        fun validate(kind:String,field:String,data:String){
            if(kind=="proposal"){com.rehab2.aac.SharedProposal.parse(field,data);return}
            require(data.length in 1..1600 && field.length in 1..160)
            when(kind){
                "profile"->{
                    require(field in preferences)
                    val range=bounds[field]
                    if(range==null)require(data in setOf("sl","uk"))
                    else require(data.toInt().toString()==data && data.toInt() in range)
                }
                "plan"->planChanges(field,data)
                "lessonReset"->LessonReset.parse(field,data)
                "reportLocale"->require(field.matches(Regex("[a-f0-9]{64}")) && data in setOf("sl","uk"))
                "language"->require(field in languages && data in setOf("sl","uk"))
                "contact"->decode(field,data)
                "reporting"->require(schedule(field,data)==data)
                else->error("UNKNOWN_FIELD")
            }
        }
        fun checkWire(kind:String,id:String,value:JSONObject,version:Int){
            require(enabled(version,kind) && value.length()==4 && value.get("eventId")==id)
            GuideExchange.validateId(id)
            require(id !in TvBookmarks.parents(value))
            validate(kind,value.get("field") as String,value.get("data") as String)
        }
        fun localeRef(scope:String,recipient:String):String{
            require(scope.isNotBlank() && recipient.matches(Regex("[a-f0-9]{64}")))
            return hash("reportLocale:v1:$scope:$recipient")
        }
        private fun hash(s:String)=MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString(""){"%02x".format(it)}
    }
    data class Ref(val kind:String,val field:String)
    data class View(val ref:Ref,val revision:Long,val base:String,val heads:Map<String,String>,val settled:Boolean,
        val retained:List<String> = emptyList(),val cutoff:Long=0){
        val choices get()=(heads.values+retained).distinct().filter{
            ref.kind!="lessonReset" || LessonReset.parse(ref.field,it).at>cutoff
        }.sorted()
    }
    private val prefix="pf_"+hash("$shared:$epoch:$version").take(24)+"_"
    private fun key(r:Ref)=prefix+hash(r.kind+":"+r.field)
    fun read(r:Ref):View{
        require(enabled(version,r.kind))
        val row=db.record(local,"sync",key(r))?:return View(r,0,"",emptyMap(),true)
        val v=row.value
        check(v.getString("kind")==r.kind && v.getString("field")==r.field)
        val h=v.getJSONObject("heads")
        val a=if(v.has("retained"))v.getJSONArray("retained") else JSONArray()
        val retained=List(a.length()){a.get(it) as String}
        check(retained.isEmpty() || !v.getBoolean("settled"))
        val heads=h.keys().asSequence().associateWith{h.getString(it)}
        val base=v.getString("base")
        if(r.kind!="lessonReset")return View(r,row.revision,base,heads,v.getBoolean("settled"),retained)
        // Keep obsolete heads as causal parents. They must neither resurrect a
        // pre-reset level nor stop a fresh choice on a restored profile.
        val cut=com.rehab2.rehabilitation.PersonalGuide(db,local).since()
        fun current(data:String)=data.isNotEmpty() && LessonReset.parse(r.field,data).at>cut
        return View(r,row.revision,base.takeIf(::current).orEmpty(),heads,
            v.getBoolean("settled") || (heads.values+retained).none(::current),retained.filter(::current),cut)
    }
    fun unsettled()=db.list(local,"sync").filter{it.id.startsWith(prefix) && !it.value.getBoolean("settled")}
        .map{read(Ref(it.value.getString("kind"),it.value.getString("field")))}.filterNot{it.settled}
    /** Registration proves continuous device, profile and consent across the
     * previous epoch. Keep unresolved options for protected local review only.
     * Old IDs are never parents in a new stream. No outbox writes here. */
    fun retainForReview(previous:Int,allowed:()->Unit){
        if(previous !in 7..1026 || epoch<=1)return
        val marker="review_"+prefix
        if(db.record(local,"sync",marker)!=null)return
        db.atomic{
            allowed()
            if(db.record(local,"sync",marker)!=null)return@atomic
            val old=ProfileFields(db,local,shared,epoch-1,previous)
            for(v in old.unsettled()){
                val r=v.ref
                if(!enabled(version,r.kind))continue
                val options=v.choices
                check(options.isNotEmpty())
                for(data in options)validate(r.kind,r.field,data)
                val row=db.record(local,"sync",key(r))
                val state=row?.value?:emptyField(r)
                state.put("retained",JSONArray(options)).put("settled",false)
                db.put(local,"sync",key(r),row?.revision?:0,state)
            }
            db.put(local,"sync",marker,0,JSONObject().put("previous",epoch-1))
            allowed()
        }
    }
    private fun emptyField(r:Ref)=JSONObject().put("kind",r.kind).put("field",r.field).put("base","")
        .put("heads",JSONObject()).put("seen",JSONObject())

    // Run inside the same transaction as the journal cursor or local outbox.
    fun receive(kind:String,id:String,v:JSONObject){
        checkWire(kind,id,v,version)
        val r=Ref(kind,v.getString("field"))
        val row=db.record(local,"sync",key(r))
        val state=row?.value?:emptyField(r)
        val seen=state.getJSONObject("seen")
        val h=state.getJSONObject("heads")
        val parents=TvBookmarks.parents(v)
        val data=v.getString("data")
        val stamp=hash(parents.joinToString(",")+":"+data)
        if(seen.has(id)){check(seen.getString(id)==stamp);return}
        check(parents.all{seen.has(it)})
        for(p in parents)h.remove(p)
        h.put(id,data)
        check(h.length()<=24 && seen.length()<4096)
        seen.put(id,stamp)
        state.put("settled",false)
        db.put(local,"sync",key(r),row?.revision?:0,state)
    }
    /** Called only after durable application. A crash between stores is
     * recovered by comparing the live value before retrying the projection. */
    fun applied(expected:View,live:String)=db.atomic{
        check(read(expected.ref)==expected && expected.retained.isEmpty() && expected.choices.singleOrNull()==live)
        val row=checkNotNull(db.record(local,"sync",key(expected.ref)))
        db.put(local,"sync",row.id,row.revision,row.value.apply{remove("retained")}.put("base",live).put("settled",true))
    }
    fun publish(expected:View,live:String,journal:ProfileJournal,review:Boolean)=db.atomic{
        val r=expected.ref
        check(read(r)==expected && (expected.settled || review) && (review || expected.base!=live))
        val id=UUID.randomUUID().toString()
        val v=JSONObject().put("field",r.field).put("eventId",id).put("data",live)
            .put("parents",JSONArray(expected.heads.keys.sorted()))
        if(r.kind=="lessonReset")require(LessonReset.parse(r.field,live).at>com.rehab2.rehabilitation.PersonalGuide(db,local).since())
        if(expected.retained.isNotEmpty()){
            check(review)
            val row=checkNotNull(db.record(local,"sync",key(r)))
            val resolved=JSONObject(row.value.toString())
            resolved.remove("retained")
            db.put(local,"sync",row.id,row.revision,resolved)
        }
        receive(r.kind,id,v)
        val raw=v.toString().toByteArray()
        try{journal.enqueue(ProfileDelta(shared,r.kind,id,id,0,false),raw)}finally{raw.fill(0)}
        applied(read(r),live)
        id
    }
}
