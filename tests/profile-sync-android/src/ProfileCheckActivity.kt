package com.rehab2

import android.app.Activity
import android.os.Bundle
import android.util.Log
import com.rehab2.data.*
import com.rehab2.patient.*
import com.rehab2.rehabilitation.PersonalGuide
import com.rehab2.security.DeviceKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Two synthetic local profiles. No network or interaction with installed REHAB. */
class ProfileCheckActivity : Activity() {
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        check(packageName=="com.rehab2.profilecheck" && BuildConfig.DEBUG)
        val stage=intent.getIntExtra("phase",0)
        Thread {
            try {
                check(stage in 1..2)
                val prefs=getSharedPreferences("synthetic",MODE_PRIVATE)
                if(stage==1)check(prefs.edit().putString("run",UUID.randomUUID().toString()).commit())
                val run=checkNotNull(prefs.getString("run",null))
                val key=DeviceKey.get("test-$run",stage==1)
                fun id(s:String)=UUID.nameUUIDFromBytes((run+s).toByteArray()).toString()
                val a=id("A");val b=id("B")
                val event=id("event")
                // The first process publishes a synthetic export and downloads
                // only the index and grid. The second has to reuse both.
                val wire=java.io.File(cacheDir,"test-transport-"+run)
                if(stage==1)check(wire.mkdir())
                var reads=0
                val remote=object:ReviewedCatalog.Transport{
                    override fun fetch(part:ProfileDelta):ByteArray? {
                        reads++
                        return java.io.File(wire,part.id).takeIf{it.isFile}?.readBytes()
                    }
                    override fun publish(part:ProfileDelta,encrypted:ByteArray){
                        check(stage==1)
                        java.io.File(wire,part.id).writeBytes(encrypted)
                    }
                }
                val entries=linkedMapOf("layout" to "Mreža · Сітка".toByteArray(),
                    "imageChunk" to ByteArray(150000){(it%37).toByte()},"speechChunk" to ByteArray(4500))
                val index=JSONArray()
                for((kind,bytes) in entries)index.put(JSONArray().put(kind).put(kind)
                    .put(bytes.size).put(ReviewedCatalog.digest(bytes)))
                val manifest=JSONObject().put("v",1).put("items",index).toString().toByteArray()
                val catalog=ReviewedCatalog(cacheDir,run,1L,ReviewedCatalog.digest(manifest),{key},remote)
                if(stage==1){
                    catalog.publish(manifest){entry->entries.getValue(entry).inputStream()}
                    reads=0
                    check(!catalog.stage(2)&&reads==2)
                }else{
                    check(catalog.stage(3)&&reads==3)
                    check(catalog.stage(0)&&reads==3)
                    check(!ReviewedCatalog(cacheDir,run,2L,ReviewedCatalog.digest(manifest),{key},remote).stage(0))
                }
                RehabDatabase(this).use { db->
                    fun journal(owner:String,revision:Long=1L)=ProfileJournal(db,owner,run,1L,
                        OutboxScope(owner,revision,"catalog","inventory")){key}
                    val left=journal(a);val right=journal(b)
                    val content="Hvala · Дякую"
                    if(stage==1){
                        for(owner in listOf(a,b))db.put(owner,"state","usage_settings",0,JSONObject().put("tracking",true))
                        left.enqueue(ProfileDelta(run,"statistics",event,event,0,false),content.toByteArray())
                        check(left.pending().size==1&&right.pending().isEmpty())
                    } else {
                        fun page(row:JSONObject,seq:Int)=JSONObject().put("records",JSONArray().put(
                            JSONObject(row.toString()).put("revision",1).put("sequence",seq))).put("next",seq)
                        val renewed=journal(a,2L)
                        check(renewed.pending().isEmpty() && renewed.conflicted())
                        check(runCatching{renewed.finish(event,1)}.isFailure)
                        val first=left.pending().single()
                        check(first.getString("eventId")==event)
                        val packet=page(first,1)
                        val test=runCatching {
                            right.receive(0,packet){_,bytes->
                                check(String(bytes)==content)
                                db.put(b,"state","synthetic",0,JSONObject().put("ok",true))
                                error("SIMULATED_INTERRUPTION")
                            }
                        }
                        check(test.exceptionOrNull()?.message=="SIMULATED_INTERRUPTION")
                        check(right.cursor()==0L && db.record(b,"state","synthetic")==null)
                        right.receive(0,packet){delta,bytes->
                            check(String(bytes)==content && delta.eventId==event)
                            db.put(b,"state","synthetic",0,JSONObject().put("ok",true))
                            right.rememberRemote(event)
                        }
                        check(right.cursor()==1L&&right.has(event)&&db.record(b,"state","synthetic")!!.revision==1L)
                        check(runCatching{right.receive(0,packet){_,_->}}.isFailure)
                        left.finish(event,1)
                        check(left.pending().isEmpty())
                        val other=id("other")
                        right.enqueue(ProfileDelta(run,"aiMemory",other,other,0,false),"Дякую".toByteArray())
                        val reverse=page(right.pending().single(),2)
                        left.receive(0,reverse){_,bytes-> check(String(bytes)=="Дякую")}
                        check(left.cursor()==2L)
                        right.finish(other,null)
                        check(right.conflicted()&&right.pending().isEmpty()&&!left.conflicted())
                        val guide=PersonalGuide(db,b)
                        val choice=JSONObject().put("at",System.currentTimeMillis()).put("eventId",event).put("module","choice")
                            .put("exercise","music").put("language","sl").put("outcome","CHOSEN")
                        repeat(2){guide.mergeChoice(choice,guide.permission())}
                        check(guide.events().size==1 && PersonalGuide(db,a).events().isEmpty())
                        check(runCatching{guide.mergeChoice(JSONObject(choice.toString()).put("exercise","games"),guide.permission())}.isFailure)
                        check(guide.events().single().getString("exercise")=="music")
                        val store=UsageStore(db)
                        fun add(shift:Long){
                            val session=id("session$shift")
                            val seg=JSONObject().put("id",id("seg$shift")).put("permissionRevision",store.permission(b).revision)
                                .put("start",10000L+shift).put("observedEnd",12000L+shift).put("elapsedStart",10L)
                                .put("elapsedEnd",2010L).put("run",run).put("endRun",run).put("state","measured")
                            repeat(2){check(store.append(b,"music",session,seg))}
                        }
                        add(0);add(1000)
                        val spans=guide.intervals(1000,15000).values.flatten()
                        check(spans.size==2)
                        check(com.rehab2.aac.ScheduledReports.measuredMs(spans,1000L)==3000L)
                    }
                }
                Log.i("RehabProfileCheck","PASS phase $stage")
            }catch(e:Throwable){
                val line=e.stackTrace.firstOrNull{it.className.contains("rehab2")}
                Log.e("RehabProfileCheck","FAIL phase $stage "+e.javaClass.simpleName+" "+line)
            }finally{runOnUiThread{finish()}}
        }.start()
    }
}
