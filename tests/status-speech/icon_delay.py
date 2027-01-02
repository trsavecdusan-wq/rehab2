"""Deterministic scheduler around the actual MainActivity method bodies; no acoustic claim."""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
source=(root/'app/src/main/java/com/rehab2/MainActivity.kt').read_text(encoding='utf-8-sig')
def body(name):
 start=source.index('    private fun '+name+'(');end=source.index('{',start)+1;depth=1
 while depth:
  depth+=(source[end]=='{')-(source[end]=='}');end+=1
 return source[start:end].replace('private fun','fun').replace('com.rehab2.aac.AacPatientImages','Images')
code='''
data class Item(val fixedTopRowPosition:Int?=null)
data class AacItem(val id:String)
object AacGuidedPromptEngine {data class Opening(val statement:String,val question:String,val translate:Boolean)}
data class Timing(val delayedSingleIconSpeakEnabled:Boolean=true,val fixedTopRowSpeakDelayMs:Long=0,val mainIconSpeakDelayMs:Long=0,val subIconSpeakDelayMs:Long=0)
object AacSpeechTimingSettings { var settings=Timing(); fun read(c:Any)=settings }
object Images {var owner="one";fun store(c:Any)=this;fun currentPatientId()=owner}
class Scheduler {
 val jobs=mutableListOf<Pair<Runnable,Long>>()
 fun post(r:Runnable)=postDelayed(r,0L)
 fun postDelayed(r:Runnable,d:Long){jobs.add(r to d)}
 fun removeCallbacks(r:Runnable){jobs.removeAll{it.first===r}}
 fun run(){val copy=jobs.toList();jobs.clear();copy.forEach{it.first.run()}}
}
class Audio {val spoken=mutableListOf<String>();fun speakGuideText(t:String,l:String){spoken.add("guide:"+t)};fun speakPatientText(t:String,l:String,i:Item?){spoken.add(t)}}
class Screen {
 val mainHandler=Scheduler();val aacAudioPlayer=Audio();val mainAacItemsById=mapOf("normal" to Item(),"fixed" to Item(1));val mainAacHistory=mutableListOf<String>()
 var mainAacTapId=0L;var mainAacSpeakCallNumberForTap=0;var isFinishing=false;var isDestroyed=false
 var pendingMainIconSpeech:Runnable?=null
 var mainAacVoiceAssistantQuestionRunnable:Runnable?=null
 var shouldLockMainAacInputOnSpeechStart=true
 var language="sl"
 fun getActiveSpeechLanguage()=language
 fun mainAacVoiceAssistantQuestionDelayMs()=500L
 fun showMainAacQuestion(t:String){}
 fun requestMainAacQuestionTranslation(i:AacItem,l:String){aacAudioPlayer.spoken.add("translate")}
 fun recordLastAudioEvent(t:String){}
'''+body('speakMainAacTextOnce')+'\n'+body('cancelPendingMainIconSpeech')+'\n'+body('speakMainAacVoiceAssistantPartialThenPrompt')+'\n'+body('schedulePendingMainAacVoiceAssistantQuestionAfterSpeech')+'\n'+body('cancelMainAacVoiceAssistantQuestion')+'''
}
fun main(){
 var checks=0;fun verify(b:Boolean){checks++;check(b){"delay check $checks"}}
 var s=Screen();s.speakMainAacTextOnce("test","normal","zero","sl");verify(s.aacAudioPlayer.spoken==listOf("zero")&&s.mainHandler.jobs.isEmpty())
 AacSpeechTimingSettings.settings=Timing(mainIconSpeakDelayMs=100,subIconSpeakDelayMs=700,fixedTopRowSpeakDelayMs=200)
 for((id,sub,delay) in listOf(Triple("normal",false,100L),Triple("normal",true,700L),Triple("fixed",true,200L))){
  s=Screen();if(sub)s.mainAacHistory.add("parent");s.speakMainAacTextOnce("test",id,"later","uk")
  verify(s.aacAudioPlayer.spoken.isEmpty()&&s.mainHandler.jobs.single().second==delay);s.mainHandler.run();verify(s.aacAudioPlayer.spoken==listOf("later"))
 }
 s=Screen();s.speakMainAacTextOnce("test","normal","old","sl");s.mainAacTapId++;s.speakMainAacTextOnce("test","normal","new","sl");s.mainHandler.run();verify(s.aacAudioPlayer.spoken==listOf("new"))
 for(reason in listOf("tap","pause","owner","destroy")){
  s=Screen();s.speakMainAacTextOnce("test","normal","stale","sl")
  when(reason){"tap"->s.mainAacTapId++;"pause"->s.cancelPendingMainIconSpeech();"owner"->Images.owner="two";else->s.isDestroyed=true}
  s.mainHandler.run();verify(s.aacAudioPlayer.spoken.isEmpty());Images.owner="one"
 }
 AacSpeechTimingSettings.settings=Timing(delayedSingleIconSpeakEnabled=false,mainIconSpeakDelayMs=700)
 s=Screen();s.speakMainAacTextOnce("test","normal","disabled","sl");verify(s.aacAudioPlayer.spoken==listOf("disabled"))
 for((language,statement) in listOf("sl" to "Utrujena sem.","uk" to "Я втомлена.")){
  for(guide in listOf(true,false)){
   s=Screen();s.language=language
   s.speakMainAacVoiceAssistantPartialThenPrompt(AacGuidedPromptEngine.Opening(statement,if(guide)"?" else "",false),language,AacItem("tired"))
   verify(s.aacAudioPlayer.spoken==listOf(statement) && s.mainHandler.jobs.isEmpty())
   s.schedulePendingMainAacVoiceAssistantQuestionAfterSpeech()
   verify(s.mainHandler.jobs.map{it.second}==if(guide)listOf(500L)else emptyList<Long>())
   s.mainHandler.run()
   s.schedulePendingMainAacVoiceAssistantQuestionAfterSpeech();s.mainHandler.run()
   verify(s.aacAudioPlayer.spoken==if(guide)listOf(statement,"guide:?")else listOf(statement))
  }
 }
 for(cause in listOf("tap","cancel","language","finish","owner","translate")){
  s=Screen()
  s.speakMainAacVoiceAssistantPartialThenPrompt(AacGuidedPromptEngine.Opening("partial","",true),"sl",AacItem("legacy"))
  s.schedulePendingMainAacVoiceAssistantQuestionAfterSpeech()
  when(cause){
   "tap"->s.mainAacTapId++
   "cancel"->s.cancelMainAacVoiceAssistantQuestion()
   "language"->s.language="uk"
   "finish"->s.isFinishing=true
   "owner"->Images.owner="other"
  }
  s.mainHandler.run()
  verify(s.aacAudioPlayer.spoken==if(cause=="translate")listOf("partial","translate")else listOf("partial"))
  Images.owner="one"
 }
 println("PASS $checks real-method scheduler checks: zero immediate, configured delays, supersession, pause, owner, destruction and disabled delay. Acoustic latency NOT measured.")
}
'''
cache=Path(os.environ.get('USERPROFILE',str(Path.home())))/'.gradle/caches/modules-2/files-2.1'
compiler=[]
for artifact in ['kotlin-compiler-embeddable','kotlin-stdlib','kotlin-script-runtime','kotlin-daemon-embeddable']:
 compiler+=list((cache/'org.jetbrains.kotlin'/artifact/'1.9.24').rglob('*.jar'))
compiler+=list((cache/'org.jetbrains.intellij.deps/trove4j').rglob('*.jar'))+list((cache/'org.jetbrains/annotations').rglob('*.jar'))
stdlib=list((cache/'org.jetbrains.kotlin/kotlin-stdlib/1.9.24').rglob('*.jar'))[0]
out=Path(tempfile.mkdtemp(prefix='rehab-icon-delay-'));(out/'Delay.kt').write_text(code,encoding='utf-8')
subprocess.run(['java','-cp',os.pathsep.join(map(str,compiler)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-nowarn','-classpath',str(stdlib),'-d',str(out/'classes'),str(out/'Delay.kt')],check=True)
subprocess.run(['java','-cp',str(out/'classes')+os.pathsep+str(stdlib),'DelayKt'],check=True)
