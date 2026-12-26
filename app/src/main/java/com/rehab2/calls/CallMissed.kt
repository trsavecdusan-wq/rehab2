package com.rehab2.calls

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import com.rehab2.R
import com.rehab2.aac.*
import org.json.JSONArray
import org.json.JSONObject

/** Private per-profile history; reminders are separate from retained call history. */
class CallMissed(private val a:Activity) {
    private fun t(k:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(a,k,*args)
    private fun date(time:Long)=com.rehab2.settings.L10n.date(time,com.rehab2.settings.L10n.ui(a))
    private val handler=Handler(Looper.getMainLooper())
    private val patient=CallContactStore.patient(a)
    private var closed=false
    private var index=0
    private var drawId=0L
    private val refreshing=java.util.concurrent.atomic.AtomicBoolean()
    private val refresh=object:Runnable { override fun run(){
        if(closed)return
        if(refreshing.compareAndSet(false,true))Thread {
            try{runCatching{sync(a)}}finally{refreshing.set(false)}
            a.runOnUiThread{if(!closed)draw()}
        }.start()
        handler.postDelayed(this,30000)
    }}
    private val rotate=object:Runnable { override fun run(){if(closed)return;index++;draw();handler.postDelayed(this,MissedCallPolicy.ROTATION_MS)} }
    init{draw();handler.post(refresh);handler.postDelayed(rotate,MissedCallPolicy.ROTATION_MS)}
    fun close(){closed=true;handler.removeCallbacksAndMessages(null)}
    fun refreshUi(){draw()}
    private fun draw(){
        if(closed||a.isFinishing||CallContactStore.patient(a)!=patient)return
        if(!CallBackendAccess.ready(a)){
            if(a is com.rehab2.MainActivity)com.rehab2.camera.PatientModules.badge(a,0)
            else a.findViewById<LinearLayout>(R.id.missedCalls)?.removeAllViews()
            return
        }
        val sequence=++drawId
        read(a){scope,snapshot->if(sequence==drawId && !closed && scope.patient==patient)paint(scope,snapshot)}
    }
    private fun paint(scope:Binding,snapshot:CallHistoryCache.Snapshot){

        val all=snapshot.rows
        val role=if(CallNetwork.peer(a))"peer" else "patient"
        val midnight=java.util.Calendar.getInstance().apply{set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)}.timeInMillis
        val missed=MissedCallPolicy.reminders(all.map{MissedCallPolicy.Entry(it.optString("id"),it.optString("contact"),it.optString("caller"),it.optString("outcome"),it.optLong("startedAt"))},role,midnight)
        if(a is com.rehab2.MainActivity){
            com.rehab2.camera.PatientModules.badge(a,missed.count { it.id !in snapshot.read })
            return
        }
        val host=a.findViewById<LinearLayout>(R.id.missedCalls)?:return
        host.setOnClickListener(null);host.setOnLongClickListener(null)
        host.removeAllViews()
        if(role=="peer"){
            host.visibility=View.VISIBLE
            val read = snapshot.read
            host.addView(Button(a).apply{text=t("call.missedHistory","count" to com.rehab2.settings.L10n.number(missed.count { it.id !in read },com.rehab2.settings.L10n.ui(a)));isAllCaps=false;textSize=18f
                minHeight=(64*a.resources.displayMetrics.density).toInt();setTextColor(0xff183344.toInt());setOnClickListener{history(scope,all)}})
            return
        }
        host.visibility=if(missed.isEmpty())View.GONE else View.VISIBLE
        if(missed.isEmpty())return
        val row=all.first{it.optString("id")==missed[index.mod(missed.size)].id}
        val contact=runCatching{CallContactStore.contacts(a).firstOrNull{CallNetwork.key(a,it)==row.optString("contact")}}.getOrNull()?:return
        val photo=ImageView(a).apply{scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription=t("call.missedName","name" to contact.name);setImageResource(android.R.drawable.sym_call_missed)}
        host.addView(photo,LinearLayout.LayoutParams(-1,(64*a.resources.displayMetrics.density).toInt()))
        host.addView(TextView(a).apply{text=contact.name+"\n"+t("call.missed");textSize=12f;setTextColor(android.graphics.Color.WHITE);gravity=android.view.Gravity.CENTER})
        host.setOnClickListener{
            if(!scope.current(a))return@setOnClickListener
            androidx.appcompat.app.AlertDialog.Builder(a).setTitle(contact.name).setMessage(t("call.missedAt","date" to date(row.optLong("startedAt"))))
                .setPositiveButton(if(contact.outgoing)t("call.start") else t("call.close")){_,_->if(contact.outgoing&&scope.current(a))a.startActivity(Intent(a,com.rehab2.CallContactsActivity::class.java).putExtra("contactIcon",contact.iconId))}
                .setNegativeButton(t("call.back"),null).show()
        }
        host.setOnLongClickListener{history(scope,all);true}
        Thread {
            val bitmap=runCatching{
                val item=AacEditorStorage.loadItems(a).firstOrNull{it.id==contact.iconId}
                val file=item?.let{AacPatientImages.resolve(a,it)}?:return@runCatching null
                val bounds=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
                android.graphics.BitmapFactory.decodeFile(file.path,bounds)
                var sample=1;while(bounds.outWidth/sample>256||bounds.outHeight/sample>256)sample*=2
                android.graphics.BitmapFactory.decodeFile(file.path,android.graphics.BitmapFactory.Options().apply{inSampleSize=sample})
            }.getOrNull()
            a.runOnUiThread{if(!closed&&scope.current(a)&&photo.parent===host)photo.setImageBitmap(bitmap?:return@runOnUiThread)else bitmap?.recycle()}
        }.start()
    }
    private fun history(scope:Binding,all:List<JSONObject>){
        displayHistory(a,scope,all){if(!closed)draw()}
    }
    companion object {
        internal fun showHistory(a:Activity){
            if(CallBackendAccess.ready(a))read(a){scope,snapshot->displayHistory(a,scope,snapshot.rows){}}
            else android.widget.Toast.makeText(a,com.rehab2.settings.L10n.uiText(a,"call.backendUnavailable"),android.widget.Toast.LENGTH_LONG).show()
        }
        private fun displayHistory(a:Activity,scope:Binding,all:List<JSONObject>,done:()->Unit){
        if(!scope.current(a))return
        io.execute {
            val ids=all.map{it.optString("id")}.toSet()
            val marks=runCatching{scope.timeline(a){it.read(ids,System.currentTimeMillis())}}.getOrDefault(emptyMap())
            a.runOnUiThread{
                if(!a.isDestroyed && !a.isFinishing && scope.current(a))renderHistory(a,scope,all,marks,done)
            }
        }
        }
        private fun renderHistory(a:Activity,scope:Binding,all:List<JSONObject>,marks:Map<String,List<String>>,done:()->Unit){
        fun t(k:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(a,k,*args)
        fun date(at:Long)=com.rehab2.settings.L10n.date(at,com.rehab2.settings.L10n.ui(a))
        val role=if(CallNetwork.peer(a))"peer" else "patient"
        val text=all.asReversed().joinToString("\n\n") { r ->
            val outcome=t("call.outcome."+(r.optString("outcome").takeIf{it in setOf("missed","declined","ended","accepted")}?:"ringing"))
            val detail=buildString {
                val start=r.optLong("acceptedAt")
                val end=r.optLong("endedAt")
                if(r.optBoolean("interrupted"))append("\n"+t("call.history.interrupted"))
                else if(start>0 && end>=start)append("\n"+t("call.history.talk","duration" to android.text.format.DateUtils.formatElapsedTime((end-start)/1000)))
                if(role=="patient"&&start>0&&r.has("handledHere"))append("\n"+t(if(r.optBoolean("handledHere"))"call.history.here" else "call.history.other"))
                for(key in marks[r.optString("id")].orEmpty())append("\n"+t(key))
            }
            "${CallIdentity.remote(a,r.optString("contact"))} — ${if(r.optString("caller")==role)t("call.outgoing") else t("call.incomingDirection")}\n${date(r.optLong("startedAt"))} · $outcome$detail"
        }.ifBlank{t("call.noHistory")}
        androidx.appcompat.app.AlertDialog.Builder(a).setTitle(t("call.history")).setMessage(text).setPositiveButton(t("call.close"),null).show()
        // Acknowledge only this snapshot, not calls arriving while history is open.
        val read=all.filter{it.optString("outcome")=="missed"}.map{it.optString("id")}.toSet()
        if(scope.peer && read.isNotEmpty())io.execute{
            runCatching{scope.cache(a){it.update(System.currentTimeMillis(),null,read,{scope.legacy(a)},{scope.current(a)})}}
            a.runOnUiThread{if(scope.current(a))done()}
        }
        }
        private val io=java.util.concurrent.Executors.newSingleThreadExecutor()
        private data class Binding(val patient:String,val hash:String,val peer:Boolean){
            fun current(c:Context)=runCatching{this==binding(c)&&CallBackendAccess.ready(c)}.getOrDefault(false)
            fun <T> cache(c:Context,block:(CallHistoryCache)->T)=com.rehab2.data.RehabDatabase(c).use{
                block(CallHistoryCache(it,patient,hash,peer))
            }
            fun <T> timeline(c:Context,block:(CallTimeline)->T)=com.rehab2.data.RehabDatabase(c).use{
                block(CallTimeline(it,patient,hash,peer))
            }
            fun legacy(c:Context):JSONObject{
                val prefs=c.getSharedPreferences("call_history_${patient}_$hash",Context.MODE_PRIVATE)
                return JSONObject().put("rows",JSONArray(prefs.getString("rows","[]")))
                    .put("read",JSONArray(prefs.getStringSet("read_missed",emptySet()).orEmpty().toList()))
            }
        }
        internal fun timeline(c:Context,call:CallNetwork.Active,event:String,ref:String=""){
            if(event !in setOf("PRACTICE","RECONNECT","TERMINAL_ERROR","REMOTE_AUDIO_FAILED",
                "PLAYBACK_ERROR","TRANSCRIPTION_ERROR","SIGNAL_ERROR"))return
            val app=c.applicationContext
            val at=System.currentTimeMillis()
            val target=runCatching{binding(app)}.getOrNull()?:return
            if(target.patient!=call.patient || target.peer!=(call.role=="peer"))return
            io.execute{runCatching{
                target.timeline(app){it.append(call.id,event,ref,at){target.current(app)}}
            }.onFailure{CallDiagnostics.event(app,"HISTORY_WRITE_FAILED")}}
        }
        private fun binding(c:Context):Binding {
            val hash=java.security.MessageDigest.getInstance("SHA-256").digest(LiveBackend.deviceToken(c).toByteArray()).joinToString(""){"%02x".format(it)}
            return Binding(CallContactStore.patient(c),hash,CallNetwork.peer(c))
        }
        private fun read(a:Activity,done:(Binding,CallHistoryCache.Snapshot)->Unit){
            val target=runCatching{binding(a)}.getOrNull()?:return
            io.execute{
                val result=runCatching{target.cache(a){it.load(System.currentTimeMillis()){target.legacy(a)}}}
                a.runOnUiThread{
                    if(!a.isDestroyed&&!a.isFinishing&&target.current(a))
                        done(target,result.getOrElse{CallHistoryCache.Snapshot(emptyList(),emptySet())})
                }
            }
        }
        @Synchronized fun sync(c:Context){
            if(!CallNetwork.enabled(c))return
            val target=binding(c)
            val patient=target.patient
            val result=CallNetwork.request(c,"history",JSONObject().put("profile",patient))
            if(!target.current(c))return
            val history=target.cache(c){cache->
                cache.update(System.currentTimeMillis(),result.getJSONArray("history"),emptySet(),
                    {target.legacy(c)},{target.current(c)&&CallNetwork.enabled(c)}).rows
            }
            if(!target.peer)for(r in history){
                if(r.optBoolean("missedMailOwner",true)&&r.optString("caller")=="peer"&&r.optString("outcome")=="missed"){
                    if(!target.current(c))return
                    val name=CallIdentity.remote(c,r.optString("contact"))
                    com.rehab2.settings.L10n.init(c)
                    LiveReporting.missedCall(c,patient,r.getString("id"),com.rehab2.settings.L10n.supported().associateWith{com.rehab2.settings.MailReports.missed(it,name,CallIdentity.patientName(c),r.optLong("startedAt"))})
                }
            }
        }
    }
}
