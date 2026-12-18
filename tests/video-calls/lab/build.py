from pathlib import Path
import shutil,re
lab=Path('build/lab88')
if lab.exists():
 raise SystemExit('Use a clean build/lab88 output directory to avoid stale Android sources.')
lab.mkdir(parents=True)
for f in ('settings.gradle','build.gradle','gradle.properties','local.properties'):
  if Path(f).is_file():shutil.copyfile(f,lab/f)
shutil.copytree('app/src/main',lab/'app/src/main')
def replace(f,old,new):
 s=f.read_text('utf8');assert old in s,old;f.write_text(s.replace(old,new,1),'utf8')
app=lab/'app'
src=app/'src/main/java/com/rehab2'
shutil.copyfile('app/build.gradle',app/'build.gradle')
replace(app/'build.gradle','applicationId "com.rehab2"','applicationId "org.novarehab.duallab"')
replace(app/'build.gradle','def firebaseConfig = firebaseJson ?', 'def firebaseConfig = false ?')
manifest=app/'src/main/AndroidManifest.xml'
s=Path('app/src/main/AndroidManifest.xml').read_text('utf8')
s=s.replace('android:label="REHAB"','android:label="REHAB LAB"')
s=re.sub(r'<receiver\b.*?</receiver>|<intent-filter\b.*?</intent-filter>','',s,flags=re.S)
s=s.replace('android:exported="true"','android:exported="false"')
s=s.replace('</application>','<receiver android:name=".LabTrigger" android:permission="android.permission.DUMP" android:exported="true" /><activity android:name=".LabActivity" android:exported="true" android:screenOrientation="portrait" /></application>')
manifest.write_text(s,'utf8')
def change(name,*pairs):
 p=src/(name+'.kt')
 shutil.copyfile(Path('app/src/main/java/com/rehab2')/(name+'.kt'),p)
 for old,new in pairs:replace(p,old,new)
change('settings/L10n',('val c=if(context.packageName=="com.rehab2")context else context.createPackageContext("com.rehab2",0)','val c=context'))
change('calls/CallUpdates',('if (checking ||','if (a.packageName=="org.novarehab.duallab" || checking ||'))
change('calls/CallNetwork',('val result=LiveBackend.request(c,"/v1/calls/$action",payload,track=false,onCall=onCall)','val result=com.rehab2.LabActivity.local(c,action,payload,onCall)'))
change('calls/CallActivities',('val games=s.optBoolean("gamesEnabled")','val games=true'),('val lesson=s.optBoolean("enabled")','val lesson=games||s.optBoolean("enabled")'))
change('calls/CallMediaView',('@JavascriptInterface fun request(ticket:Int','''@JavascriptInterface fun lab(code:String){
            if(code.matches(Regex("[A-Z0-9_]{2,36}")))android.util.Log.i("DualCheck",code)
        }
        @JavascriptInterface fun request(ticket:Int'''))
change('CallIncomingActivity',('CallPush.presentedId=id;', 'android.util.Log.i("DualCheck","RING");CallPush.presentedId=id;'),('private fun close(){','private fun close(){android.util.Log.i("DualCheck","CLOSE");'))
change('aac/LiveBackend',('val config=configuration(c);val base=', 'if(c.packageName=="org.novarehab.duallab")throw HttpFailure(503)\n        val config=configuration(c);val base='))
# Prevent other optional services from starting in this build.
change('LiveApplication',('if(!optionalInitialized&&!guard.isolated(this))','if(packageName!="org.novarehab.duallab"&&!optionalInitialized&&!guard.isolated(this))'))
(src/'LabActivity.kt').write_text('''package com.rehab2
import com.rehab2.calls.*
import android.content.*
import org.json.JSONObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
class LabTrigger: BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if(context.packageName!="org.novarehab.duallab" || LabActivity.device=="peer")return
        val pending=goAsync()
        val c=context.applicationContext
        Thread {
            try {
                val r=LabActivity.local(c,"poll",JSONObject())
                if (r.optString("state")=="ringing"){
                    CallPush.receive(c,mapOf("type" to "novarehab_call","event" to "ring",
                        "expires" to (System.currentTimeMillis()+30000).toString(),
                        "id" to r.getString("id"),"contact" to r.optString("contact")))
                    android.util.Log.i("DualCheck","LOCAL_RING_DISPATCHED")
                }
            } catch(_:Exception){android.util.Log.i("DualCheck","LOCAL_RING_FAILED")}
            finally { pending.finish() }
        }.start()
    }
}
class LabActivity: android.app.Activity(){
 companion object {
    private val http=okhttp3.OkHttpClient.Builder().followRedirects(false).proxy(java.net.Proxy.NO_PROXY).build()
    val device get()=when(android.os.Build.MODEL){"SM-T575"->"one";"SM-X306B"->"two";"VOG-L29"->"peer";else->error("Unsupported")}
    fun local(c:Context,act:String,data:JSONObject,onCall:((okhttp3.Call)->Unit)?=null):JSONObject{
        check(c.packageName=="org.novarehab.duallab" && act.matches(Regex("[a-zA-Z]+")))
        val req=okhttp3.Request.Builder().url("http://127.0.0.1:39586/"+device+"/"+act)
            .post(data.toString().toRequestBody("application/json".toMediaType())).build()
        val call=http.newCall(req);onCall?.invoke(call)
        return call.execute().use{if(!it.isSuccessful)throw com.rehab2.aac.LiveBackend.HttpFailure(it.code);JSONObject(it.body!!.string())}
    }
 }
 override fun onCreate(state:android.os.Bundle?){
    super.onCreate(state);check(packageName=="org.novarehab.duallab")
    val phone=device=="peer"
    val p=CallContactStore.patient(this)
    if(com.rehab2.aac.LiveBackend.url(this).isEmpty())com.rehab2.aac.LiveBackend.save(this,"https://lab.invalid",java.util.UUID.randomUUID().toString())
    getSharedPreferences("call_role",0).edit().putBoolean("peer",phone).putBoolean("initial_permissions_requested",true).commit()
    CallTranscription.save(this,false)
    if(phone)CallTranscription.markNoticeShown(this)
    val contact=CallContactStore.Contact("person_dusan","LAB",outgoing=true,incoming=true)
    if(!phone)check(CallContactStore.save(this,p,contact))
    CallNetwork.enable(this,true)
    Thread{
      val result=runCatching{local(this,"init",JSONObject().put("profile",p).put("contact",CallNetwork.key(this,contact)))}
      runOnUiThread{
        if(result.isSuccess)startActivity(Intent(this,if(phone)CallPhoneActivity::class.java else MainActivity::class.java))
        else android.util.Log.i("DualCheck","NO_LAB")
        finish()
      }
    }.start()
 }
}
''','utf8')
assets=app/'src/main/assets/calls'
# Observe the rendered turn, never mutate the game. Both endpoints still click normal controls.
replace(assets/'play-ui.js','  const mine=g.turn===actor();',"""  globalThis.testTurn={rev:state.rev,done:g.done,kind:g.kind,mine:g.turn===actor(),round:g.round,prompt:g.prompt};
  const mine=g.turn===actor();""")
(assets/'call.js').write_text(Path('app/src/main/assets/calls/call.js').read_text('utf8')+'\n'+Path('tests/video-calls/lab/driver.js').read_text('utf8'),'utf8')
