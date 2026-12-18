"""Execute the actual asynchronous transcript bridge with Android/storage substitutes."""
from pathlib import Path
exec((Path(__file__).parents[1]/'release-842/cache.py').read_text(encoding='utf8').split("source('Context.kt'")[0])
source('Context.kt','package android.content\nclass Context')
source('Json.kt','package org.json\nclass JSONObject')
source('Android.kt','''package android.os
object SystemClock {var now=10000L;fun elapsedRealtime()=now}
class Looper {companion object {val main=Looper();fun myLooper()=main;fun getMainLooper()=main}}
class Handler(l:Looper) {
 companion object {val queue=java.util.concurrent.LinkedBlockingQueue<()->Unit>()}
 fun post(r:()->Unit){queue.add(r)}
}
''')
source('L10n.kt','''package com.rehab2.settings
object L10n {fun supported()=setOf("sl","uk");fun message(key:String,vararg values:Pair<String,Any>)=key;fun text(key:String,lang:String)=key}
''')
source('Observe.kt','''package com.rehab2.aac.ai
object AacObservation{fun enabledPatient(c:android.content.Context)="A"}
''')
source('Fixtures.kt','''package com.rehab2.aac
import android.content.Context
import android.os.SystemClock
object LiveCaptureSettings {var discover=true;var showAnswers=false;fun load(c:Context)=this}
object AacUsageStats {fun topSuggestion(c:Context,ids:List<String>)="coffee"}
object AacLocalizedTextResolver{fun resolveSpeakText(i:AacItem,l:String)=i.id;fun resolveLabel(i:AacItem,l:String)=i.id}
object LiveTestSession {
 fun recordSystem(k:String,t:String){record(k,t)}
 fun observationWithContext(k:String,t:String,ms:Long,s:String){record(k,t)}
 val events=java.util.concurrent.CopyOnWriteArrayList<Pair<String,String>>()
 fun elapsedMs()=SystemClock.now-10000
 fun record(kind:String,detail:String=""){events.add(kind to detail)}
 fun observation(kind:String,detail:String,time:Long){events.add(kind to detail)}
}
object EventClips {fun capture(c:Context,owner:String,session:String,q:String,a:org.json.JSONObject){}}
object DevelopmentDrafts {fun propose(c:Context,owner:String,q:String,m:String,r:String,n:String,s:String,t:Long){}}
object LiveCapture {var valid=true;fun questionSessionValid(id:String,owner:String)=valid}
object AacPatientImages {var patient="A";fun store(c:Context)=this;fun currentPatientId()=patient}
data class AacItem(val id:String,val activeForPatient:Boolean=true,val labelSl:String=id,val labelUk:String?=null,val translationManualOverride:Boolean=false)
object LiveSuggestions {
 @Volatile var entered:java.util.concurrent.CountDownLatch?=null
 @Volatile var release:java.util.concurrent.CountDownLatch?=null
 fun catalog(c:Context):List<AacItem>{entered?.countDown();release?.await();return listOf("yes","no","water","tea","coffee","juice","not_this","repeat","dont_understand").map{AacItem(it)}}
}
''')
source('Test.kt','''import com.rehab2.aac.*
import android.os.*
import java.util.concurrent.TimeUnit
fun main(){
 try {
 var n=0;fun verify(b:Boolean){check(b){"check ${n+1}"};n++}
 fun drain(){Handler.queue.poll(5,TimeUnit.SECONDS)?.invoke() ?: error("bridge callback timeout")}
 val c=android.content.Context()
 LiveQuestionChoices.reset("A","session")
 SystemClock.now=20000
 LiveQuestionChoices.transcript(c,"Bi vodo ali čaj?",100,1000,"A","session");drain()
 verify(LiveQuestionChoices.state.current==null) // 848: review only, no automatic answer panel
 verify(LiveQuestionChoices.item("tea")==null)
 verify(LiveTestSession.events.any { it.first=="question_candidates" && it.second.contains("water") && it.second.contains("tea") })
 val recognized=LiveTestSession.events.count { it.first=="question_recognized" }
 LiveQuestionChoices.transcript(c,"Danes sem pil čaj.",100,1000,"A","session");drain()
 verify(LiveTestSession.events.count { it.first=="question_recognized" }==recognized)
 verify(LiveTestSession.events.none { it.first=="tap" || it.first=="sound_start" || it.first=="question_selected" })
 LiveCaptureSettings.showAnswers=true
 LiveQuestionChoices.transcript(c,"Kaj želiš piti?",2000,3600,"A","session");drain()
 val batch=LiveQuestionChoices.state.current!!
 verify(batch.ids==listOf("coffee","water","tea"))
 verify(LiveQuestionChoices.state.more(batch.serial))
 verify(LiveQuestionChoices.state.current!!.ids==listOf("juice"))
 verify(!LiveQuestionChoices.state.down(batch.serial,"tea"))
 verify(LiveTestSession.events.none { it.first=="tap" || it.first=="sound_start" || it.first=="question_selected" })
 LiveQuestionChoices.clear("manual_navigation")
 SystemClock.now=21000
 LiveQuestionChoices.transcript(c,"Bi vodo ali čaj?",9999,10500,"A","session")
 verify(LiveQuestionChoices.state.current==null) // started before the choice cutoff despite later end
 verify(LiveTestSession.events.last().first=="question_stale")
 LiveQuestionChoices.transcript(c,"Bi vodo ali čaj?",11000,11000,"B","session")
 verify(LiveQuestionChoices.state.current==null)
 LiveQuestionChoices.transcript(c,"Bi vodo ali čaj?",11000,11000,"A","other-session")
 verify(LiveQuestionChoices.state.current==null)
 LiveSuggestions.entered=java.util.concurrent.CountDownLatch(1);LiveSuggestions.release=java.util.concurrent.CountDownLatch(1)
 SystemClock.now=23000
 LiveQuestionChoices.transcript(c,"Bi vodo ali čaj?",12000,12500,"A","session")
 verify(LiveSuggestions.entered!!.await(5,TimeUnit.SECONDS))
 LiveQuestionChoices.clear("manual selection while resolving")
 LiveSuggestions.release!!.countDown();drain();verify(LiveQuestionChoices.state.current==null)
 LiveSuggestions.entered=null;LiveSuggestions.release=null
 SystemClock.now=25000;AacPatientImages.patient="B"
 LiveQuestionChoices.transcript(c,"Bi vodo ali čaj?",14000,14500,"A","session");drain()
 verify(LiveQuestionChoices.state.current==null)
 AacPatientImages.patient="A";LiveCapture.valid=false
 LiveQuestionChoices.transcript(c,"Bi vodo ali čaj?",14000,14500,"A","session");drain()
 verify(LiveQuestionChoices.state.current==null)
 LiveQuestionChoices.stop();verify(LiveQuestionChoices.item("water")==null && LiveQuestionChoices.state.patient.isEmpty())
 println("PASS: $n actual asynchronous bridge checks; synthetic transcript/Android/profile fixtures, no real microphone")
 kotlin.system.exitProcess(0)
 }catch(t:Throwable){t.printStackTrace();kotlin.system.exitProcess(1)}
}
''')
files.append(str(a.parent/'calls/CallQuestionIds.kt'))
files += [str(a/n) for n in ['LiveQuestionChoices.kt','QuestionChoiceState.kt','QuestionAnswerEngine.kt']]
subprocess.run(['java','-cp',os.pathsep.join(map(str,jars)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-nowarn','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(out),*files],check=True)
subprocess.run(['java','-cp',os.pathsep.join([str(out),str(stdlib)]),'TestKt'],check=True)
