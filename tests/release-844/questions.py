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
source('Test.kt', r'''import com.rehab2.aac.*
fun main(){
 var checks=0
 fun verify(value:Boolean){check(value){"check ${checks+1}"};checks++}
 val ids=setOf("yes","no","not_this","repeat","dont_understand","water","tea","coffee","juice","food","thirsty","soup","bread","wc","wc_diaper_change","blanket","cold","hot","pain","head","belly","arm","leg","home","outside","room","shop","come_to_me","person_dusan")
 val names=mapOf("person_dusan" to listOf("Dušan","Душан"))
 fun answer(q:String)=QuestionAnswerEngine.analyze(q,ids,names)!!
 fun equal(q:String,expected:List<String>){val a=answer(q);check(a.ids==expected){"$q -> ${a.ids} (${a.reason})"};checks++}
 equal("Bi vodo ali čaj?",listOf("water","tea","not_this"))
 equal("Хочеш води чи чаю?",listOf("water","tea","not_this"))
 equal("Vodo ali čaj?",listOf("water","tea","not_this"))
 equal("Води чи чаю?",listOf("water","tea","not_this"))
 equal("Ti je vroče?",listOf("yes","no","hot"))
 equal("Si žejna?",listOf("yes","no","thirsty"))
 equal("Si lačna?",listOf("yes","no","food"))
 equal("Чи ти голодна?",listOf("yes","no","food"))
 equal("Te zebe?",listOf("yes","no","blanket"))
 equal("Тобі холодно?",listOf("yes","no","blanket"))
 equal("Želiš na stranišče?",listOf("yes","no","wc_diaper_change"))
 equal("Чи хочеш до туалету?",listOf("yes","no","wc_diaper_change"))
 equal("Bi juho ali kruh?",listOf("soup","bread","not_this"))
 equal("Хочеш суп або хліб?",listOf("soup","bread","not_this"))
 equal("Te boli glava ali trebuh?",listOf("head","belly","not_this"))
 equal("Болить голова чи живіт?",listOf("head","belly","not_this"))
 equal("Naj pride Dušan?",listOf("yes","no","person_dusan"))
 equal("Чи прийде Душан?",listOf("yes","no","person_dusan"))
 equal("Greva domov?",listOf("yes","no","home"))
 equal("Підемо додому?",listOf("yes","no","home"))
 equal("Želiš družbo?",listOf("yes","no","come_to_me"))
 equal("Bi čaj, ne kave?",listOf("yes","no","tea"))
 for(q in listOf("Ne želiš vode?","Ти не хочеш води?","Te ne boli?","Bi vodo ali limonado?","Bi čaj brez sladkorja?","Bi vodo ali čaj brez sladkorja?","Kaj te boli?","Želiš nekaj novega?","Bi vodo? Te zebe?"))equal(q,listOf("repeat","dont_understand"))
 for(q in listOf("voda","voda?","Na mizi je voda.","Вода на столі.","[hrup]","Rekla je: bi vodo ali čaj?","Na televiziji: Te zebe?"))verify(QuestionAnswerEngine.analyze(q,ids,names)==null)
 verify(answer("Тобі холодно?").language=="uk")
 val missing=QuestionAnswerEngine.analyze("Bi vodo ali čaj?",ids-"tea")!!
 verify(missing.missing==listOf("tea"));verify(missing.ids==listOf("repeat","dont_understand"))
 var now=1000L;val s=QuestionChoiceState{now};s.reset("A")
 verify(!s.offer("B","q","sl",listOf("yes"),now))
 verify(s.offer("A","q1","sl",listOf("yes","no","tea","water"),now));verify(s.current!!.ids.size==3)
 val first=s.current!!;verify(s.down(first.serial,"no"));verify(!s.down(first.serial,"yes"))
 now+=25000;verify(s.offer("A","q2","sl",listOf("water"),now));s.tick();verify(s.current==first)
 verify(s.choose(first.serial,"no")==first);verify(s.choose(first.serial,"no")==null)
 verify(!s.offer("A","q3","sl",listOf("tea"),now+1));s.clear()
 now+=1;verify(s.offer("A","q3","sl",listOf("tea"),now));verify(!s.offer("A","older","sl",listOf("no"),now-1))
 now+=1000;verify(s.offer("A","q4","sl",listOf("water"),now));s.tick();verify(s.current!!.question=="q3")
 now+=19000;s.tick();verify(s.current!!.question=="q4")
 s.reset("B");verify(s.current==null);verify(!s.offer("A","old patient","sl",listOf("yes"),now))
 verify(!s.offer("B","late","sl",listOf("yes"),now-45001))
 verify(s.offer("B","current","sl",listOf("yes"),now));now+=90001;s.tick();verify(s.current==null)
 val gate=CaptureAudioGate{now};val before=gate.begin();verify(gate.accepts(before));gate.event("speech_will_start");verify(!gate.accepts(before));verify(gate.begin()==null)
 gate.event("playback_end");verify(gate.begin()==null);now+=1000;verify(gate.accepts(gate.begin()));verify(!gate.accepts(before))
 val policy=CaptureLaunchPolicy();policy.stop();verify(policy.autoStart(true,false,true,false)==null);verify(!policy.mayCapture(true,true,true));policy.newLaunch();verify(policy.autoStart(true,false,true,false)==(true to false))
 val b=CaptureUtteranceBuffer();val voice=ByteArray(3200){if(it%2==0)0 else 8};val silence=ByteArray(3200)
 var t=0L
 repeat(20){t+=100;verify(b.add(silence,silence.size,t)==null)}
 repeat(8){t+=100;verify(b.add(voice,voice.size,t)==null)}
 repeat(7){t+=100;verify(b.add(silence,silence.size,t)==null)}
 t+=100;val segment=b.add(silence,silence.size,t);verify(segment!=null);verify(segment!!.pcm.size==51200);verify(segment.endMs-segment.startMs==1600L);verify(segment.speechEndMs==segment.endMs-800)
 b.reset();repeat(130){t+=100;verify(b.add(voice,voice.size,t)==null)}
 repeat(10){t+=100;verify(b.add(silence,silence.size,t)==null)}
 println("PASS: $checks question/negation/state/endpoint/consent checks; synthetic transcripts/PCM, not microphone or listening")
}''')
files += [str(a/n) for n in ['QuestionAnswerEngine.kt','QuestionChoiceState.kt','CaptureUtteranceBuffer.kt','CaptureAudioGate.kt','CaptureLaunchPolicy.kt']]
subprocess.run(['java','-cp',os.pathsep.join(map(str,jars)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-nowarn','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(out),*files],check=True)
subprocess.run(['java','-cp',os.pathsep.join([str(out),str(stdlib)]),'TestKt'],check=True)
