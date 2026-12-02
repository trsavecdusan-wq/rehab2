"""Real cache/coordinator with fake Android metadata and service; no live audio claims."""
from pathlib import Path
import os,subprocess,tempfile
r=Path(__file__).resolve().parents[2];a=r/'app/src/main/java/com/rehab2/aac'
cache=Path(os.environ['USERPROFILE'])/'.gradle/caches/modules-2/files-2.1'
jars=[]
for name in ['kotlin-compiler-embeddable','kotlin-stdlib','kotlin-script-runtime','kotlin-daemon-embeddable']:
 jars+=list((cache/'org.jetbrains.kotlin'/name/'1.9.24').rglob('*.jar'))
jars+=list((cache/'org.jetbrains.intellij.deps/trove4j').rglob('*.jar'))+list((cache/'org.jetbrains/annotations').rglob('*.jar'))
stdlib=next(p for p in jars if p.name.startswith('kotlin-stdlib-'))
out=Path(tempfile.mkdtemp(prefix='nr842-cache-'));files=[]
def source(name,s):
 p=out/name;p.write_text(s,encoding='utf8');files.append(str(p))
def method(text,name,visibility='private'):
 start=text.index('    '+visibility+' fun '+name+'(');op=text.index('{',start);end=op+1;depth=1
 while depth:
  depth+=(text[end]=='{')-(text[end]=='}');end+=1
 return text[start:end].replace('private fun','fun',1)
audio=(a/'AacAudioPlayer.kt').read_text(encoding='utf8')
main=(r/'app/src/main/java/com/rehab2/MainActivity.kt').read_text(encoding='utf8')
source('Stop.kt','''import com.rehab2.aac.*
object RadioDuckingCoordinator {var restores=0;fun restoreAfterSpeech(owner:Any){restores++}}
class Player {var stopped=false;fun stopSafely(){stopped=true}}
class Audio {
 var mediaPlayer:Player?=null;var isSpeechActive=false;var cancellations=0;var abandons=0
 fun releaseMediaPlayer(){mediaPlayer=null}
 fun notifySpeechCancelled(){cancellations++;LiveTestSession.record("speech_cancelled")}
 fun abandonMusicAudioFocus(){abandons++}
'''+method(audio,'stopPlayback')+'\n}')
source('Bridge.kt','''package com.rehab2.aac
object LiveTestSession {var now=1000L;val gate=CaptureAudioGate{now};fun record(kind:String){gate.event(kind)}}
data class AacItem(val id:String)
object LiveQuestionChoices {
 var finished=""
 fun answerFinished(kind:String){finished=kind}
 fun clear(reason:String){}
'''+(a/'LiveQuestionChoices.kt').read_text(encoding='utf8').split('    fun speechText(')[1].split('\n}')[0].join(['    fun speechText(', '\n}']))
manual=main[main.index('    private fun handleMainAacItemAction('):main.index('        if (isMainAacInputLocked)',main.index('    private fun handleMainAacItemAction('))]+'\n    }'
source('Navigation.kt','''import com.rehab2.aac.*
class FakeAudio {
 val spoken=mutableListOf<String>();var interrupts=0
 fun interruptCurrentSpeechForNewInput(){interrupts++}
 fun speakPatientText(text:String,language:String){spoken+=text}
 fun playOrSpeak(item:AacItem,language:String){spoken+="item:${item.id}"}
}
class Navigation {
 val aacAudioPlayer=FakeAudio();var questionReplyPending=false;var shouldResetMainAacRootAfterSpeech=false;var shouldLockMainAacInputOnSpeechStart=true;var homes=0
 fun cancelMainAacVoiceAssistantQuestion(){}
 fun cancelMainAacGuidedAutoComplete(){}
 fun clearMainAacSentenceState(){}
 fun unlockMainAacInput(){}
 fun resetMainAacRoot(){homes++}
'''+method(main,'speakQuestionAnswer')+method(main,'finishQuestionReply')+manual.replace('private fun','fun',1)+'\n}')
source('Test.kt','''import com.rehab2.aac.*
fun main(){
 var n=0;fun verify(b:Boolean){check(b){"check ${n+1}"};n++}
 val a=Audio();a.mediaPlayer=Player();a.isSpeechActive=true
 LiveTestSession.record("speech_will_start");verify(LiveTestSession.gate.begin()==null)
 a.stopPlayback(false);verify(a.cancellations==0 && a.mediaPlayer==null && !a.isSpeechActive)
 verify(a.abandons==1 && RadioDuckingCoordinator.restores==1)
 LiveTestSession.now+=1000;verify(LiveTestSession.gate.accepts(LiveTestSession.gate.begin()))
 val navigation=Navigation();navigation.handleMainAacItemAction(AacItem("no"))
 verify(navigation.homes==1 && navigation.aacAudioPlayer.spoken.isEmpty())
 navigation.speakQuestionAnswer(AacItem("no"),"sl");verify(navigation.aacAudioPlayer.spoken==listOf("Ne."))
 verify(navigation.homes==1 && navigation.questionReplyPending)
 verify(navigation.finishQuestionReply("completed"));verify(navigation.homes==2 && !navigation.questionReplyPending)
 verify(!navigation.finishQuestionReply("completed"));verify(navigation.homes==2)
 navigation.speakQuestionAnswer(AacItem("no"),"uk");verify(navigation.aacAudioPlayer.spoken.last()=="Ні.")
 navigation.speakQuestionAnswer(AacItem("water"),"sl");verify(navigation.aacAudioPlayer.spoken.last()=="item:water")
 navigation.handleMainAacItemAction(AacItem("no"));verify(navigation.homes==3 && !navigation.questionReplyPending)
 println("PASS: $n real speech-stop and MainActivity question/manual NE dispatch checks with player substitutes")
}
''')
files.append(str(a/'CaptureAudioGate.kt'))
subprocess.run(['java','-cp',os.pathsep.join(map(str,jars)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-nowarn','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(out),*files],check=True)
subprocess.run(['java','-cp',os.pathsep.join([str(out),str(stdlib)]),'TestKt'],check=True)
