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
    private val wardOnly by lazy { intent.getBooleanExtra("patientWard",false) }
    private var pending = ""
    private var expectedPicture:String?=null
    private var generation = 0
    private var video: WardVideo? = null
    private var snapshot = ""
    private var active = false
    private lateinit var alert: WardAlert
    private var dialogs:android.app.Dialog?=null
    private fun track(d:android.app.Dialog){ dialogs?.dismiss();dialogs=d }
    private var scanned:String?=null
    private var reading=false
    private var requestedRole=""
    private val reader=registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()){ result->
        if(reading && result.resultCode==RESULT_OK && ::client.isInitialized && client.current()){
            scanned=InvitationQr.deviceCode(result.data?.getStringExtra("value").orEmpty(),com.rehab2.aac.LiveBackend.url(this))
            if(scanned==null)Toast.makeText(this,t("invalid"),Toast.LENGTH_LONG).show()
        }
        reading=false
        if(active)choose()
    }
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
        if (::client.isInitialized) {
            // Release media immediately. Backgrounding alone is not consent to
            // cancel a request. The server lease bounds voluntary reconnection.
            leave(explicit=isFinishing)
        }
        super.onStop()
    }
    override fun onDestroy() { io.shutdown(); super.onDestroy() }
    @Deprecated("Compatibility with existing activities")
    override fun onBackPressed() {
        if (scope.isEmpty() || wardOnly) finish() else { leave();choose() }
    }
    private fun leave(explicit:Boolean=true) {
        dialogs?.dismiss();dialogs=null
        epoch++
        ui.removeCallbacksAndMessages(null)
        video?.close();video=null
        if(explicit)alert.clear()
        if(role=="employee" && client.current()) WardWake.schedule(this,false)
        if (explicit && pending.isNotEmpty()) {
            val selected=scope
            val data=message()
            io.execute { runCatching { client.send(selected,"end",data) } }
        }
        pending="";expectedPicture=null;generation=0;scope="";role=""
    }
    private fun message() = JSONObject().put("id",pending).put("generation",generation)
    private fun send(op: String, body: JSONObject = JSONObject(), done: (JSONObject)->Unit) {
        val token=++epoch
        val selected=scope
        io.execute {
            val result=runCatching { client.send(selected,op,body) }
            runOnUiThread {
                if (!active || epoch!=token || selected!=scope || isFinishing) return@runOnUiThread
                if(!client.current()){ finish();return@runOnUiThread }
                result.mapCatching(done).onFailure {
                    alert.clear()
                    page("failed")
                    button("refresh"){
                        when {
                            pending.isEmpty() || role!="patient" -> openRole()
                            op=="request" -> submitPending()
                            else -> status()
                        }
                    }
                }
            }
        }
    }
    private fun later(action: ()->Unit) {
        val token=epoch
        ui.postDelayed({if(active && token==epoch)action()},2000)
    }
    private fun choose() {
        if (wardOnly) {
            page("working")
            send("profiles"){ data ->
                val rows=data.getJSONArray("choices")
                val patients=(0 until rows.length()).map { rows.getJSONObject(it) }
                    .filter { it.optString("role")=="patient" && it.optBoolean("localWard") }
                if (patients.size!=1) { page("unavailable");return@send }
                scope=patients.single().getString("scope")
                role="patient"
                openRole()
            }
            return
        }
        page("working")
        send("profiles"){ data ->
            page("title")
            val choices=data.getJSONArray("choices")
            val code=scanned
            scanned=null
            if(data.optBoolean("joinable")){
                val requested=data.optString("joinRole","patient")
                check(requested in setOf("patient","contact","therapist","caregiver","employee"))
                label(t(requested))
                button("join"){requestedRole=requested;reading=true;reader.launch(Intent(this,InvitationReader::class.java))}
                button("enterLink"){
                    panels().readLink{token->requestedRole=requested;scanned=token;choose()}
                }
                val guard=epoch
                if(code!=null && requestedRole!=requested)label(t("invalid"))
                if(code!=null && requestedRole==requested)track(android.app.AlertDialog.Builder(this).setMessage(t("join")+" · "+t(requested))
                    .setNegativeButton(t("cancel"),null)
                    .setPositiveButton(t("confirm")){_,_->
                        if(guard==epoch&&active&&client.current()){
                            page("working")
                            send("joinLink",JSONObject().put("code",code).put("expectedRole",requested)){choose()}
                        }
                    }.show())
            }
            else if(choices.length()==0)label(t("empty"))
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
            "employee"->{WardWake.schedule(this,true);dashboard()}
            "administrator"->send("stats"){ data ->
                page(role)
                panels().invite("employee")
                for(key in listOf("active","waiting","receivedCount","answeredCount"))label(t(key)+" · "+data.optInt(when(key){"receivedCount"->"received";"answeredCount"->"answered";else->key}))
                button("refresh"){ openRole() }
            }
            else->send("menu"){ view ->
                val allowed=WorkspaceMenu.allowed(role,view,CallNetwork.peer(this))
                if(wardOnly) {
                    if ("department" in allowed) wardMenu(view)
                    else page("unavailable")
                    return@send
                }
                page(role)
                label(t("plan")+" · "+view.getString("plan"))
                if(role=="caregiver") {
                    if("devices" in allowed)button("devices"){ panels().devices("invite" in allowed) }
                    if("switch" in allowed)button("switch"){
                        val selected=scope
                        val guard=epoch
                        com.rehab2.security.AdminAccess.require(this){
                            if(active && guard==epoch && selected==scope && role=="caregiver" && client.current()){
                                page("working")
                                send("selectLocal"){ fresh ->
                                    check(active && selected==scope && client.current())
                                    ProfileTransition.select(this,client.local,fresh.getString("target"))
                                }
                            }
                        }
                    }
                    if("setup" in allowed)button("setup"){
                        val guard=epoch
                        val selected=scope
                        com.rehab2.security.AdminAccess.require(this) {
                            if(active && guard==epoch && selected==scope && role=="caregiver" && client.current())send("menu"){ fresh ->
                                if ("setup" in WorkspaceMenu.allowed(role,fresh,CallNetwork.peer(this)))
                                    startActivity(Intent(this,com.rehab2.PatientSetupWizardActivity::class.java)
                                        .putExtra(WorkspaceSetup.EXTRA,WorkspaceSetup.prepare(client,selected)))
                                else leaveAndReturn()
                            }
                        }
                    }
                }
                if(role=="patient"){
                    if("communicate" in allowed)button("communicate"){
                        startActivity(Intent(this,com.rehab2.MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    } else label(t("unavailable"))
                    if("department" in allowed)button("department"){
                        page("working")
                        send("menu"){ fresh ->
                            if("department" in WorkspaceMenu.allowed(role,fresh,CallNetwork.peer(this)))wardMenu(fresh)
                            else page("unavailable")
                        }
                    }
                }
                if("callback" in allowed || "lesson" in allowed){
                    button(if(role=="contact")"callback" else "lesson"){
                        page("working")
                        send("propose",JSONObject().put("id",UUID.randomUUID().toString())){panels().offers()}
                    }
                    button("inbox"){panels().offers()}
                } else if("inbox" in allowed){
                    button("inbox"){panels().offers()}
                } else if(role=="therapist" || role=="contact")label(t("unavailable"))
            }
        }
    }
    private fun wardMenu(view:JSONObject){
        page("department")
        val prior=view.optJSONObject("pending")
        if(prior!=null){
            val id=prior.getString("id")
            val gen=prior.getInt("generation")
            val symbol=if(prior.isNull("symbol"))null else prior.getString("symbol")
            check(id.isNotBlank() && gen>=0)
            if(symbol!=null) {
                check(WardPictures.options.containsKey(symbol))
                label(WardPictures.description(symbol,::t))
            }
            button(if(symbol==null)"resumeVideo" else "resumePicture"){
                if(pending.isEmpty() && client.current() && (symbol!=null || ready())){
                    pending=id;generation=gen;expectedPicture=symbol
                    page("working")
                    status()
                }
            }
            button("end"){
                page("working")
                send("end",JSONObject().put("id",id).put("generation",gen)){openRole()}
            }
            return
        }
        button("call"){ if(ready())request(null) }
        WardPictures.options.forEach { (key,image) ->
            button(key,"   "+image){ request(key) }
        }
    }
    private fun request(symbol:String?){
        if(pending.isNotEmpty())return
        expectedPicture=symbol
        pending=UUID.randomUUID().toString()
        submitPending()
    }
    private fun submitPending(){
        if(pending.isEmpty() || !client.current() || role!="patient")return
        if(expectedPicture==null && !ready())return
        page("wait")
        send("request",message().put("symbol",expectedPicture)){status()}
    }
    private fun ready(): Boolean {
        if (CallNetwork.active==null && CallNetwork.mediaPermissions(this)) return true
        Toast.makeText(this,t("permission"),Toast.LENGTH_LONG).show()
        return false
    }
    private fun status() {
        send("status",message()){ data ->
            generation=data.getInt("generation")
            check(expectedPicture==null || expectedPicture==data.optString("symbol"))
            if(!data.isNull("symbol") && data.getString("state")!="closed"){
                val title=when {
                    data.getString("state")=="active"->"taken"
                    data.optBoolean("received")->"noted"
                    else->"wait"
                }
                val key=data.getString("symbol")
                if(snapshot!=title){
                    page(title)
                    label(WardPictures.description(key,::t))
                    snapshot=title
                }
                later { status() }
                return@send
            }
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
                val picture=!row.isNull("symbol")
                val name=" · "+row.getString("patient")
                if(picture)label(WardPictures.description(row.getString("symbol"),::t))
                if(row.getString("state")=="waiting"){
                    alert.offer(id,t("incoming"))
                    if(!row.optBoolean("received"))button("received",name){
                        send("respond",JSONObject().put("op","received").put("id",id).put("generation",gen)){dashboard()}
                    }
                } else alert.clear()
                if(picture){
                    val claim=row.getString("state")=="waiting"
                    button(if(claim)"take" else "done",name){
                        page("working")
                        val response=JSONObject().put("op",if(claim)"accept" else "end")
                            .put("id",id).put("generation",gen)
                        send("respond",response){dashboard()}
                    }
                    continue
                }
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
    private fun panels()=WorkspacePanels(this,object:WorkspacePanels.Port{
        override fun revision()=epoch
        override fun valid(value:Int)=active && value==epoch && client.current() && !isFinishing
        override fun track(dialog:android.app.Dialog)=this@WorkspaceActivity.track(dialog)
        override fun field(input:EditText){list.addView(input)}
        override fun page(key:String)=this@WorkspaceActivity.page(key)
        override fun label(value:String)=this@WorkspaceActivity.label(value)
        override fun button(key:String,action:()->Unit)=this@WorkspaceActivity.button(key,"",action)
        override fun send(op:String,body:JSONObject,done:(JSONObject)->Unit)=this@WorkspaceActivity.send(op,body,done)
    },role)
}
