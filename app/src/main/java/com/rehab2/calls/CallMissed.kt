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
    private val refresh=object:Runnable { override fun run(){
        if(closed)return
        Thread { runCatching{sync(a)};a.runOnUiThread{if(!closed)draw()} }.start()
        handler.postDelayed(this,30000)
    }}
    private val rotate=object:Runnable { override fun run(){if(closed)return;index++;draw();handler.postDelayed(this,MissedCallPolicy.ROTATION_MS)} }
    init{draw();handler.post(refresh);handler.postDelayed(rotate,MissedCallPolicy.ROTATION_MS)}
    fun close(){closed=true;handler.removeCallbacksAndMessages(null)}
    fun refreshUi(){draw()}
    private fun draw(){
        if(closed||a.isFinishing||CallContactStore.patient(a)!=patient)return
        val host=a.findViewById<LinearLayout>(R.id.missedCalls)?:return
        // A missing/unreadable pairing must not crash the phone's offline home.
        if(CallNetwork.peer(a)&&runCatching{LiveBackend.deviceToken(a)}.isFailure){host.removeAllViews();return}
        val all=rows(a)
        val role=if(CallNetwork.peer(a))"peer" else "patient"
        val midnight=java.util.Calendar.getInstance().apply{set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)}.timeInMillis
        val missed=MissedCallPolicy.reminders(all.map{MissedCallPolicy.Entry(it.optString("id"),it.optString("contact"),it.optString("caller"),it.optString("outcome"),it.optLong("startedAt"))},role,midnight)
        host.removeAllViews()
        if(role=="peer"){
            host.visibility=View.VISIBLE
            val read = prefs(a).getStringSet("read_missed", emptySet()).orEmpty()
            host.addView(Button(a).apply{text=t("call.missedHistory","count" to com.rehab2.settings.L10n.number(missed.count { it.id !in read },com.rehab2.settings.L10n.ui(a)));isAllCaps=false;textSize=18f
                minHeight=(64*a.resources.displayMetrics.density).toInt();setTextColor(0xff183344.toInt());setOnClickListener{history(all)}})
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
            androidx.appcompat.app.AlertDialog.Builder(a).setTitle(contact.name).setMessage(t("call.missedAt","date" to date(row.optLong("startedAt"))))
                .setPositiveButton(if(contact.outgoing)t("call.start") else t("call.close")){_,_->if(contact.outgoing)a.startActivity(Intent(a,com.rehab2.CallContactsActivity::class.java).putExtra("contactIcon",contact.iconId))}
                .setNegativeButton(t("call.back"),null).show()
        }
        host.setOnLongClickListener{history(all);true}
        Thread {
            val bitmap=runCatching{
                val item=AacEditorStorage.loadItems(a).firstOrNull{it.id==contact.iconId}
                val file=item?.let{AacPatientImages.resolve(a,it)}?:return@runCatching null
                val bounds=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
                android.graphics.BitmapFactory.decodeFile(file.path,bounds)
                var sample=1;while(bounds.outWidth/sample>256||bounds.outHeight/sample>256)sample*=2
                android.graphics.BitmapFactory.decodeFile(file.path,android.graphics.BitmapFactory.Options().apply{inSampleSize=sample})
            }.getOrNull()
            a.runOnUiThread{if(!closed&&CallContactStore.patient(a)==patient&&photo.parent===host)photo.setImageBitmap(bitmap?:return@runOnUiThread)else bitmap?.recycle()}
        }.start()
    }
    private fun history(all:List<JSONObject>){
        val role=if(CallNetwork.peer(a))"peer" else "patient"
        val text=all.asReversed().joinToString("\n\n") { r ->
            val outcome=t("call.outcome."+(r.optString("outcome").takeIf{it in setOf("missed","declined","ended","accepted")}?:"ringing"))
            "${CallIdentity.remote(a,r.optString("contact"))} — ${if(r.optString("caller")==role)t("call.outgoing") else t("call.incomingDirection")}\n${date(r.optLong("startedAt"))} · $outcome"
        }.ifBlank{t("call.noHistory")}
        androidx.appcompat.app.AlertDialog.Builder(a).setTitle(t("call.history")).setMessage(text).setPositiveButton(t("call.close"),null).show()
        // Acknowledge only this snapshot, not calls arriving while history is open.
        val read = prefs(a).getStringSet("read_missed", emptySet()).orEmpty() + all.filter { it.optString("outcome")=="missed" }.map { it.optString("id") }
        prefs(a).edit().putStringSet("read_missed", read.intersect(all.map { it.optString("id") }.toSet())).apply()
        draw()
    }
    companion object {
        private fun prefs(c:Context):android.content.SharedPreferences {
            val binding=java.security.MessageDigest.getInstance("SHA-256").digest(LiveBackend.deviceToken(c).toByteArray()).joinToString(""){"%02x".format(it)}
            return c.getSharedPreferences("call_history_${CallContactStore.patient(c)}_$binding",Context.MODE_PRIVATE)
        }
        private fun rows(c:Context):List<JSONObject> = runCatching {
            val arr=JSONArray(prefs(c).getString("rows","[]"));(0 until arr.length()).map{arr.getJSONObject(it)}.filter{System.currentTimeMillis()-it.optLong("startedAt")<30*86400000L}
        }.getOrDefault(emptyList())
        fun sync(c:Context){
            if(!CallNetwork.enabled(c))return
            val patient=CallContactStore.patient(c);val credential=LiveBackend.deviceToken(c);val preferences=prefs(c)
            val result=CallNetwork.request(c,"history",JSONObject().put("profile",patient))
            if(CallContactStore.patient(c)!=patient||credential!=LiveBackend.deviceToken(c))return
            val history=result.getJSONArray("history")
            check(preferences.edit().putString("rows",history.toString()).commit())
            if(!CallNetwork.peer(c))for(i in 0 until history.length()){
                val r=history.getJSONObject(i)
                if(r.optString("caller")=="peer"&&r.optString("outcome")=="missed"){
                    val name=CallIdentity.remote(c,r.optString("contact"))
                    com.rehab2.settings.L10n.init(c)
                    LiveReporting.missedCall(c,patient,r.getString("id"),com.rehab2.settings.L10n.supported().associateWith{com.rehab2.settings.MailReports.missed(it,name,CallIdentity.patientName(c),r.optLong("startedAt"))})
                }
            }
        }
    }
}
