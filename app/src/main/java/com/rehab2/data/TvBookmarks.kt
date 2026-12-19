package com.rehab2.data

import com.rehab2.rehabilitation.GuideExchange
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/** Explicit stars, never viewing history or AI evidence. No channel name,
 * package, URL, device identifier, credential or wall clock on the wire.
 * Bookmarks can decorate an existing approved source, never launch or add it.
 * A write replaces only the versions its author actually saw. Concurrent
 * decisions survive until the user resolves them. A replay is not a new edit. */
internal class TvBookmarks @JvmOverloads constructor(
    private val db:RehabDatabase, private val local:String,
    private val shared:String,private val epoch:Long, private val music:Boolean=false
) {
    companion object {
        private val hex=Regex("[a-f0-9]{64}")
        private fun digest(value:String)=MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        fun parents(value:JSONObject):List<String>{
            val a=value.getJSONArray("parents")
            require(a.length()<=24)
            return List(a.length()){i->
                val key=a.get(i) as? String?:error("PARENT")
                GuideExchange.validateId(key)
                key
            }.also{require(it==it.distinct().sorted())}
        }
        fun permitted(version:Int,music:Boolean)=version in 3..1026 && ((version-3) and (if(music)2 else 1))!=0
        fun scope(tv:Boolean,music:Boolean)=3+(if(tv)1 else 0)+(if(music)2 else 0)
        // The encrypted payload distinguishes the two kinds. Keep the existing
        // four-field TV format unchanged and never accept a guessed discriminator.
        fun checkWire(id:String,value:JSONObject,version:Int) {
            val music=value.has("media")
            require(permitted(version,music) && (!music || value.get("media")=="music"))
            GuideExchange.validateId(id)
            require(value.length()==(if(music)5 else 4) && value.get("eventId")==id && value.opt("star") is Boolean)
            require(value.opt("source") is String && value.getString("source").matches(hex))
            require(id !in parents(value))
        }
    }

    private val space=digest((if(music)"music-v1:" else "tv-v1:")+"$shared:$epoch")
    private fun key(source:String):String{
        require(source.matches(hex))
        return "tv_"+digest("$space:$source")
    }
    // A compact index allows protected status to surface pending human
    // decisions without listing the entire profile or revealing the sources.
    private val conflictKey="tv_conflict_"+space
    fun conflicts()=db.record(local,"state",conflictKey)?.value?.length()?:0
    private fun updateConflict(source:String,heads:JSONObject){
        val row=db.record(local,"state",conflictKey)
        val index=row?.value?:JSONObject()
        val unresolved=heads.keys().asSequence().map{heads.get(it) as Boolean}.toSet().size>1
        if(index.has(source)==unresolved)return
        if(unresolved)index.put(source,true) else index.remove(source)
        db.put(local,"state",conflictKey,row?.revision?:0,index)
    }
    data class Mark(val revision:Long,val starred:Boolean,val conflict:Boolean)
    fun read(source:String):Mark{
        val row=db.record(local,"state",key(source))?:return Mark(0,false,false)
        val heads=row.value.getJSONObject("heads")
        check(heads.length() in 1..24)
        val votes=heads.keys().asSequence().map{heads.get(it) as Boolean}.toSet()
        return Mark(row.revision,votes==setOf(true),votes.size>1)
    }

    /** Caller holds the transaction that also commits the encrypted cursor or outbox. */
    fun apply(id:String,value:JSONObject){
        checkWire(id,value,if(music)5 else 4)
        val source=value.getString("source")
        val key=key(source)
        val row=db.record(local,"state",key)
        val prior=row?.value
        val heads=if(prior==null)JSONObject() else prior.getJSONObject("heads")
        val seen=if(prior==null)JSONObject() else prior.getJSONObject("seen")
        val parents=parents(value)
        val star=value.getBoolean("star")
        val hash=digest("$source:$star:"+parents.joinToString(","))
        if(seen.has(id)){
            check(seen.get(id)==hash)
            return
        }
        // A missing parent must roll back this page, not erase an unseen decision.
        check(parents.all{seen.has(it)})
        for(parent in parents)heads.remove(parent)
        heads.put(id,star)
        check(heads.length()<=24 && seen.length()<4096)
        seen.put(id,hash)
        updateConflict(source,heads)
        db.put(local,"state",key,row?.revision?:0,JSONObject().put("heads",heads).put("seen",seen).put("space",space).put("source",source))
    }

    /** Carry only signed-off media scopes across adjacent key generations.
     * Each prior head remains a separate vote, including a removal. Old opaque
     * source keys are never reversed or guessed. With a known local source
     * the previous record can be addressed directly even before indexing. */
    fun carry(previous:Int,current:Int,journal:ProfileJournal,known:Collection<String>,allowed:()->Boolean){
        if(epoch<=1 || !permitted(previous,music) || !permitted(current,music))return
        val old=TvBookmarks(db,local,shared,epoch-1,music)
        val marker="tv_migrated_"+space
        val indexed=db.record(local,"sync",marker)!=null
        if(indexed && known.isEmpty())return
        db.atomic{
            check(allowed())
            val sources=known.toMutableSet()
            if(!indexed){
                db.list(local,"state").filter{it.value.optString("space")==old.space}.forEach{
                    val source=it.value.getString("source")
                    check(it.id==old.key(source))
                    sources.add(source)
                }
            }
            for(source in sources){
                val prior=db.record(local,"state",old.key(source))?:continue
                val heads=prior.value.getJSONObject("heads")
                check(heads.length() in 1..24)
                for(id in heads.keys()){
                    if(journal.has(id))continue
                    val value=JSONObject().put("eventId",id).put("source",source).put("star",heads.get(id))
                        .put("parents",JSONArray())
                    if(music)value.put("media","music")
                    apply(id,value)
                    val bytes=value.toString().toByteArray()
                    try{journal.enqueue(ProfileDelta(shared,"favorite",id,id,0,false),bytes)}
                    finally{bytes.fill(0)}
                }
            }
            if(!indexed && db.record(local,"sync",marker)==null)
                db.put(local,"sync",marker,0,JSONObject().put("previous",epoch-1))
            check(allowed())
        }
    }

    fun edit(source:String,expected:Mark,star:Boolean,journal:ProfileJournal,allowed:()->Boolean)=db.atomic{
        check(allowed() && expected==read(source) && (expected.conflict || expected.starred!=star))
        val heads=db.record(local,"state",key(source))?.value?.getJSONObject("heads")
        val parents=heads?.keys()?.asSequence()?.sorted()?.toList().orEmpty()
        val id=UUID.randomUUID().toString()
        val value=JSONObject().put("eventId",id).put("source",source).put("star",star)
            .put("parents",JSONArray(parents))
        if(music)value.put("media","music")
        apply(id,value)
        val bytes=value.toString().toByteArray(Charsets.UTF_8)
        try{journal.enqueue(ProfileDelta(shared,"favorite",id,id,0,false),bytes)}
        finally{bytes.fill(0)}
        check(allowed())
        read(source)
    }
}
