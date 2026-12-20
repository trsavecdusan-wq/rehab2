package com.rehab2.workspace

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.*
import com.rehab2.calls.CallNetwork
import com.rehab2.settings.L10n
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.Executors

/** Roles come only from the current authenticated workspace. Screen size never selects one. */
class WorkspaceActivity : com.rehab2.settings.LocalizedActivity() {
    companion object {
        fun available(context: Context) = WorkspaceClient.available(context)
    }
    private lateinit var client: WorkspaceClient
    private lateinit var list: LinearLayout
    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var epoch = 0
    private var scope = ""
    private var role = ""
    private var pending = ""
    private var generation = 0
    private var video: WardVideo? = null
    private var snapshot = ""
    private var active = false
    private lateinit var alert: WardAlert

    private fun t(key: String) = L10n.uiText(this,"workspace.$key")
    private fun label(value: String) { list.addView(TextView(this).apply { text=value; textSize=21f }) }
    private fun button(key: String, suffix: String = "", action: () -> Unit) {
        list.addView(Button(this).apply {
            text=t(key)+suffix
            minHeight=(60*resources.displayMetrics.density).toInt()
            setOnClickListener { action() }
        })
    }
    private fun page(title: String) {
        snapshot=""
        list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(20,24,20,20) }
        setContentView(ScrollView(this).apply { addView(list) })
        label(t(title))
        button("back"){ onBackPressed() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (!available(this)) { finish();return }
        client=WorkspaceClient(this)
        alert=WardAlert(this)
    }
    override fun onResume() {
        super.onResume()
        if (!::client.isInitialized || active) return
        active=true
        choose()
    }
    override fun onStop() {
        active=false
        if (::client.isInitialized) leave()
        super.onStop()
    }
    override fun onDestroy() { io.shutdown(); super.onDestroy() }
    @Deprecated("Compatibility with existing activities")
    override fun onBackPressed() {
        if (scope.isEmpty()) finish() else { leave();choose() }
    }
    private fun leave() {
        epoch++
        ui.removeCallbacksAndMessages(null)
        video?.close();video=null
        alert.clear()
        if (pending.isNotEmpty()) {
            val selected=scope
            val data=message()
            io.execute { runCatching { client.send(selected,"end",data) } }
        }
        pending="";generation=0;scope="";role=""
    }
    private fun message() = JSONObject().put("id",pending).put("generation",generation)
    private fun send(op: String, body: JSONObject = JSONObject(), done: (JSONObject)->Unit) {
        val token=++epoch
        val selected=scope
        io.execute {
            val result=runCatching { client.send(selected,op,body) }
            runOnUiThread {
                if (!active || epoch!=token || isFinishing) return@runOnUiThread
                result.mapCatching(done).onFailure {
                    alert.clear()
                    page("failed")
                    button("refresh"){ if (pending.isNotEmpty() && role=="patient") status() else openRole() }
                }
            }
        }
    }
    private fun later(action: ()->Unit) {
        val token=epoch
        ui.postDelayed({if(active && token==epoch)action()},2000)
    }
    private fun choose() {
        page("working")
        send("profiles"){ data ->
            page("title")
            val choices=data.getJSONArray("choices")
            if(choices.length()==0)label(t("empty"))
            for(i in 0 until choices.length()) {
                val row=choices.getJSONObject(i)
                val selected=row.getString("role")
                if(selected in setOf("employee","administrator","caregiver","patient","contact","therapist"))
                    button(selected," · "+row.getString("label")) {
                        scope=row.getString("scope");role=selected;openRole()
                    }
            }
        }
    }
    private fun openRole() {
        when(role){
            ""->choose()
            "employee"->dashboard()
            "administrator"->send("stats"){ data ->
                page(role)
                for(key in listOf("active","waiting"))label(t(key)+" · "+data.getInt(key))
                button("refresh"){ openRole() }
            }
            else->send("menu"){ view ->
                page(role)
                label(t("plan")+" · "+view.getString("plan"))
                if(role=="caregiver") {
                    button("devices"){ devices() }
                    if(view.optBoolean("localMatch") && !CallNetwork.peer(this))button("setup"){
                        com.rehab2.security.AdminAccess.require(this) {
                            if(active && role=="caregiver")send("menu"){ fresh ->
                                if (fresh.optBoolean("localMatch") && fresh.optString("role")=="caregiver")
                                    startActivity(Intent(this,com.rehab2.PatientSetupWizardActivity::class.java))
                                else leaveAndReturn()
                            }
                        }
                    }
                }
                if(role=="patient"){
                    if(view.optBoolean("localMatch") && !CallNetwork.peer(this))button("communicate"){
                        startActivity(Intent(this,com.rehab2.MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    } else label(t("unavailable"))
                    if(view.optBoolean("ward"))button("call"){
                        if(ready()){
                            pending=UUID.randomUUID().toString()
                            page("wait")
                            send("request",message()){ status() }
                        }
                    }
                }
                if(role=="contact" || role=="therapist")label(t("connected"))
            }
        }
    }
    private fun ready(): Boolean {
        if (CallNetwork.active==null && CallNetwork.mediaPermissions(this)) return true
        Toast.makeText(this,t("permission"),Toast.LENGTH_LONG).show()
        return false
    }
    private fun status() {
        send("status",message()){ data ->
            generation=data.getInt("generation")
            when(data.getString("state")){
                "waiting"->{page("wait");later { status() }}
                "active"->connect()
                else->{pending="";leave();choose()}
            }
        }
    }
    private fun leaveAndReturn(){ leave();choose() }
    private fun dashboard() {
        send("dashboard"){ data ->
            val current=data.toString()
            if(snapshot==current){ later { dashboard() };return@send }
            page(role)
            snapshot=current
            val rows=data.getJSONArray("requests")
            if(rows.length()==0)alert.clear()
            for(i in 0 until rows.length()){
                val row=rows.getJSONObject(i)
                val id=row.getString("id")
                val gen=row.getInt("generation")
                val name=" · "+row.getString("patient")
                if(row.getString("state")=="waiting"){
                    alert.offer(id,t("incoming"))
                    if(!row.optBoolean("received"))button("received",name){
                        send("respond",JSONObject().put("op","received").put("id",id).put("generation",gen)){dashboard()}
                    }
                } else alert.clear()
                button("accept",name){
                    if(ready()){
                        page("working")
                        if(row.getString("state")=="active"){pending=id;generation=gen;connect()}
                        else send("respond",JSONObject().put("op","accept").put("id",id).put("generation",gen)){
                            pending=id;generation=it.getInt("generation");connect()
                        }
                    }
                }
            }
            val patients=data.getJSONArray("patients")
            for(i in 0 until patients.length()){
                val item=patients.getJSONObject(i)
                label(item.getString("room")+" · "+item.getString("patient"))
            }
            later { dashboard() }
        }
    }
    private fun connect(){
        alert.clear()
        if(!active || video!=null || CallNetwork.active!=null){leave();choose();return}
        video=WardVideo(this,client,scope,pending,generation,role=="patient"){leave();choose()}
        runCatching { video?.open() }.onFailure { leave();page("failed") }
    }
    private fun devices(){
        send("devices"){ data ->
            page("devices")
            val entries=data.getJSONArray("devices")
            for(i in 0 until entries.length()){
                val d=entries.getJSONObject(i)
                val field=EditText(this).apply{setText(d.getString("name"));isSingleLine=true}
                list.addView(field)
                button("rename"){
                    send("rename",JSONObject().put("id",d.getString("id")).put("name",field.text.toString())){devices()}
                }
                button("revoke"){
                    android.app.AlertDialog.Builder(this).setTitle(t("revoke"))
                        .setMessage(d.getString("name")).setNegativeButton(t("cancel"),null)
                        .setPositiveButton(t("confirm")){_,_->
                            send("revoke",JSONObject().put("id",d.getString("id"))){devices()}
                        }.show()
                }
            }
        }
    }
}
