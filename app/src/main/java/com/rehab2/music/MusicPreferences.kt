package com.rehab2.music

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Patient-owned favourites, independent of the existing device-local imported library. */
object MusicPreferences {
    // Only opened through LocalMusicStore.resolveTrack, on a worker. Hash the
    // complete file or decline the match. Do not equate titles, paths or sizes.
    const val maxBytes=128L*1024L*1024L
    fun fingerprint(input:java.io.InputStream,expected:Long,active:()->Boolean):String{
        require(expected in 1..maxBytes)
        val digest=java.security.MessageDigest.getInstance("SHA-256")
        digest.update("rehab:music:file:v1:".toByteArray(Charsets.UTF_8))
        val buffer=ByteArray(32768)
        var left=expected
        try{
            while(left>0){
                check(active())
                val count=input.read(buffer,0,minOf(left,buffer.size.toLong()).toInt())
                check(count>0)
                digest.update(buffer,0,count)
                left-=count
            }
            check(active() && input.read()==-1)
            return digest.digest().joinToString(""){"%02x".format(it)}
        }finally{buffer.fill(0)}
    }

    fun favorites(owner:String,value:JSONObject?):Set<String> {
        require(UUID.fromString(owner).toString()==owner)
        if(value==null)return emptySet()
        require(value.getInt("schema")==1&&value.getString("patient")==owner)
        val list=value.getJSONArray("favorites");require(list.length()<=500)
        return (0 until list.length()).map{list.getString(it).also{id->require(UUID.fromString(id).toString()==id)}}.toSet()
    }
    fun snapshot(owner:String,ids:Set<String>):JSONObject {
        val value=JSONObject().put("schema",1).put("patient",owner).put("favorites",JSONArray(ids.sorted()))
        favorites(owner,value);return value
    }
    /** Older stars remain visible in the library. They say nothing about who chose them.
     * Authorisation is local to this profile, usage revision and reset boundary. */
    fun confirmed(owner:String,value:JSONObject?,revision:Long,since:Long):Set<String>{
        val saved=favorites(owner,value)
        val evidence=value?.optJSONObject("confirmedStarsV1")?:return emptySet()
        require(evidence.length()<=500)
        return saved.filterTo(linkedSetOf()){id->
            val row=evidence.optJSONObject(id)?:return@filterTo false
            val rev=row.opt("revision")
            val at=row.opt("at")
            revision>0 && (rev is Long || rev is Int) && (rev as Number).toLong()==revision &&
                (at is Long || at is Int) && (at as Number).toLong()>since &&
                row.opt("actor")=="patient" && row.opt("action")=="add"
        }
    }

    /** One intentional action edits one bookmark. Never attribute all existing stars
     * to the current user. A cancelled edit cannot leave recommendation evidence. */
    fun edit(db:com.rehab2.data.RehabDatabase,owner:String,id:String,add:Boolean,expected:Long,
             tap:com.rehab2.rehabilitation.ChoiceOrigin.MediaTap?,current:()->Boolean):Long=db.atomic{
        check(current())
        val old=db.record(owner,"state","music_preferences")
        check((old?.revision?:0L)==expected)
        val existing=favorites(owner,old?.value)
        check((id in existing)!=add)
        val guide=com.rehab2.rehabilitation.PersonalGuide(db,owner)
        val permission=guide.permission()
        val cut=guide.since()
        val confirmed=if(permission.enabled)confirmed(owner,old?.value,permission.revision,cut) else emptySet()
        val next=snapshot(owner,if(add)existing+id else existing-id)
        val evidence=JSONObject()
        for(track in confirmed)if(track!=id)
            evidence.put(track,old!!.value.getJSONObject("confirmedStarsV1").getJSONObject(track))
        val eligible=add && tap!=null && tap.started>cut && tap.claim(owner,permission,id)
        if(eligible)evidence.put(id,JSONObject().put("revision",permission.revision)
            .put("at",checkNotNull(tap).started).put("actor","patient").put("action","add"))
        if(evidence.length()>0)next.put("confirmedStarsV1",evidence)
        val rev=db.put(owner,"state","music_preferences",expected,next)
        check(current() && (!eligible || (checkNotNull(tap).current(owner,guide.permission()) && guide.since()==cut)))
        rev
    }

    /** Voluntary tapping, not a timing test or speech/clinical ability estimate. No audio capture. */
    class Rhythm {
        var taps=0;private set
        private var previous=-1L
        fun tap(now:Long):Boolean {
            if(now<0||now<previous||(previous>=0&&now-previous<100)||taps>=1000)return false
            previous=now;taps++;return true
        }
        fun reset(){taps=0;previous=-1}
    }
}
