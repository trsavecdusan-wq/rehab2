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
source('Context.kt','package android.content\nclass Context(val filesDir:java.io.File)')
source('Log.kt','package android.util\nobject Log {fun d(a:String,b:String)=0}')
source('Os.kt','package android.system\nobject Os {fun rename(a:String,b:String){java.nio.file.Files.move(java.nio.file.Path.of(a),java.nio.file.Path.of(b),java.nio.file.StandardCopyOption.REPLACE_EXISTING)}}')
source('Preparation.kt','package com.rehab2.aac\nobject SpeechPlaybackPreparation {fun prepare(c:android.content.Context,f:java.io.File,current:()->Boolean):java.io.File {check(current());check(f.readBytes().first().toInt()==42);return f}}')
source('Json.kt','package org.json\nclass JSONArray(val values:List<Any>) {override fun toString()=values.joinToString("|"){ "${it.toString().length}:$it" }}')
source('Metadata.kt','''package android.media
class MediaMetadataRetriever {
 companion object {const val METADATA_KEY_DURATION=9}
 var valid=false
 fun setDataSource(path:String){valid=java.io.File(path).readBytes().firstOrNull()?.toInt()==42}
 fun extractMetadata(key:Int)=if(valid) "1000" else "0"
 fun release(){}
}''')
source('Config.kt','''package com.rehab2.aac
import android.content.Context
object AacSpeechApiConfig {
 var identity="model1:instructions1:mp3"
 fun read(c:Context)=this
 fun generationIdentity(language:String)="$identity:$language"
}
object AacLocalStorage {fun getAudioSlDir(c:Context)=java.io.File(c.filesDir,"legacy")}
object AacPatientImages {
 var current="11111111-2222-3333-4444-555555555555"
 fun store(c:Context)=this
 fun currentPatientId()=current
 fun ownsLegacyImages(id:String)=id=="11111111-2222-3333-4444-555555555555"
}
object AacLanguageResolver {const val DEFAULT_LANGUAGE_CODE="sl";fun normalize(s:String)=s.lowercase()}
data class AacItem(val id:String, val locked:Boolean=false, val userEdited:Boolean=false, val translationManualOverride:Boolean=false, val translationGenerated:Boolean=false, val translationSource:String?=null)
object AudioDuckingSettings {
 const val DEFAULT_DUCKING_PERCENT=80
 val enabled=true;val duckingPercent=80
 fun load(c:Context)=this
}
''')
radio=(r/'app/src/main/java/com/rehab2/radio/RadioPlayerController.kt').read_text(encoding='utf-8-sig')
def body(name):
 start=radio.index('    fun '+name+'(');op=radio.index('{',start);end=op+1;depth=1
 while depth:
  depth+=(radio[end]=='{')-(radio[end]=='}');end+=1
 return radio[start:end]
source('Radio.kt','''package com.rehab2.radio
class Player {var volume=1f}
class RadioPlayerController {
 val player=Player();var volumeBeforeDucking:Float?=null
 fun trace(s:String){}
'''+body('applyDucking')+body('restoreDucking')+'\n}')

import json
pack=json.loads((r/'app/src/main/assets/localization/uk.json').read_text())
keys={k:v for k,v in pack.items() if k.startswith('content.legacyRecovery.')}
source('L10n.kt','package com.rehab2.settings\nobject L10n { private val uk=mapOf('+','.join(json.dumps(k,ensure_ascii=False)+' to '+json.dumps(v,ensure_ascii=False) for k,v in keys.items())+');fun text(key:String,language:String):String {check(language=="uk");return uk.getValue(key)}}')

source('Test.kt','''import com.rehab2.aac.*
import android.content.Context
import java.io.File
import java.security.MessageDigest
var checks=0
fun verify(ok:Boolean){checks++;check(ok){"check $checks"}}
fun main(args:Array<String>){
 val root=File(args[0]);root.mkdirs();val cache=AacSpeechCache(Context(root))
 val rate=16000
 val quiet=FloatArray(rate){(0.02*kotlin.math.sin(2*Math.PI*330*it/rate)).toFloat()}
 val leveled=SpeechLeveling.process(quiet,rate,1)
 fun rms(x:FloatArray)=kotlin.math.sqrt(x.drop(1000).dropLast(1000).map{it*it.toDouble()}.average())
 verify(leveled.size==quiet.size && rms(leveled)>rms(quiet)*7.0)
 verify(leveled.all{it.isFinite()&&kotlin.math.abs(it)<=SpeechLeveling.CEILING+0.000001f})
 val impulse=quiet.copyOf().apply{this[rate/2]=1f}
 val limited=SpeechLeveling.process(impulse,rate,1)
 verify(limited.all{kotlin.math.abs(it)<=SpeechLeveling.CEILING+0.000001f})
 val stereo=FloatArray(rate*2){if(it%2==0)quiet[it/2] else quiet[it/2]*0.5f}
 val linked=SpeechLeveling.process(stereo,rate,2)
 verify((1000 until rate-1000).all{kotlin.math.abs(linked[it*2+1]-linked[it*2]*0.5f)<0.000001f})
 verify(SpeechLeveling.process(FloatArray(100),rate,1).all{it==0f})
 verify(SpeechLeveling.process(floatArrayOf(Float.NaN,Float.POSITIVE_INFINITY),rate,1).all{it.isFinite()})
 verify(quiet[100]==(0.02*kotlin.math.sin(2*Math.PI*330*100/rate)).toFloat())
 val ref=com.rehab2.radio.RadioLevelReference
 ref.reset();verify(ref.targetDb()==-12)
 repeat(30){ref.addBlock(0.063095734)};verify(ref.targetDb()==-12)
 ref.addBlock(Double.NaN);ref.addBlock(-1.0);verify(ref.targetDb()==-12)
 val normal=FloatArray(rate){(0.1*kotlin.math.sin(2*Math.PI*330*it/rate)).toFloat()}
 val matched=SpeechLeveling.process(normal,rate,1,ref.targetDb())
 verify(kotlin.math.abs(20*kotlin.math.log10(rms(matched))+12)<0.05)
 val loudImpulse=normal.copyOf().apply{this[rate/2]=1f}
 verify(SpeechLeveling.process(loudImpulse,rate,1,-10).all{kotlin.math.abs(it)<=SpeechLeveling.CEILING+0.000001f})
 val present=SpeechLeveling.process(normal,rate,1,-8)
 verify(kotlin.math.abs(20*kotlin.math.log10(rms(present))+8)<0.05)
 verify(rms(present)>rms(matched)*1.5)
 verify(SpeechLeveling.process(loudImpulse,rate,1,-6).all{kotlin.math.abs(it)<=SpeechLeveling.CEILING+0.000001f})
 val mixedTone=FloatArray(rate){(0.02*(kotlin.math.sin(2*Math.PI*200*it/rate)+kotlin.math.sin(2*Math.PI*2400*it/rate))).toFloat()}
 val shaped=SpeechLeveling.process(mixedTone,rate,1,-16)
 fun band(f:Double):Double {
  var re=0.0;var im=0.0
  for(i in 2000 until rate-2000){re+=shaped[i]*kotlin.math.cos(2*Math.PI*f*i/rate);im+=shaped[i]*kotlin.math.sin(2*Math.PI*f*i/rate)}
  return kotlin.math.sqrt(re*re+im*im)
 }
 verify(band(2400.0)/band(200.0) in 1.7..2.5)
 val dc=SpeechLeveling.process(FloatArray(rate){0.1f},rate,1,-6)
 verify(dc.takeLast(2000).all{kotlin.math.abs(it)<0.00001f})
 for(sr in listOf(8000,24000,48000,192000)) {
  val signal=FloatArray(sr/4){if(it==sr/8)1f else (0.25*kotlin.math.sin(2*Math.PI*210*it/sr)).toFloat()}
  verify(SpeechLeveling.process(signal,sr,1,-6).all{it.isFinite()&&kotlin.math.abs(it)<=SpeechLeveling.CEILING+0.000001f})
 }
 repeat(300){ref.addBlock(1.0)};verify(ref.targetDb()==-10)
 repeat(300){ref.addBlock(0.0)};verify(ref.targetDb()==-10)
 repeat(300){ref.addBlock(0.001)};verify(ref.targetDb()==-16)
 val text="Boli me.";val identity="sl|coral|0.88|$text"
 val hash=MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString(""){"%02x".format(it)}
 val old=File(root,"NovaRehab2/aac/audio/generated/sl/coral/$hash.mp3");old.parentFile.mkdirs();old.writeBytes(byteArrayOf(42,1))
 verify(cache.getGeneratedSpeechFile(text,"sl","coral",0.88)==null)
 verify(cache.getLegacyGeneratedSpeechFile(text,"sl","coral",0.88)==old)
 verify(cache.saveGeneratedSpeech(text,"sl","coral",0.88,byteArrayOf(0,1))==null)
 verify(old.readBytes().contentEquals(byteArrayOf(42,1)))
 val fresh=cache.saveGeneratedSpeech(text,"sl","coral",0.88,byteArrayOf(42,2))!!
 verify(fresh!=old && old.exists());verify(cache.getGeneratedSpeechFile(text,"sl","coral",0.88)==fresh)
 verify(cache.getGeneratedSpeechFile(text,"uk","coral",0.88)==null)
 verify(cache.getGeneratedSpeechFile(text,"sl","onyx",0.88)==null)
 verify(cache.getGeneratedSpeechFile(text,"sl","coral",0.881)==null)
 verify(cache.getGeneratedSpeechFile("Boli me?","sl","coral",0.88)==null)
 verify(cache.saveGeneratedSpeech(text,"sl","coral",0.88,byteArrayOf(0,7),true)==null)
 verify(fresh.readBytes().contentEquals(byteArrayOf(42,2)))
 verify(cache.saveGeneratedSpeech(text,"sl","coral",0.88,byteArrayOf(42,7),true)==fresh)
 verify(fresh.readBytes().contentEquals(byteArrayOf(42,7)))
 verify(File(fresh.path+".previous").readBytes().contentEquals(byteArrayOf(42,2)))
 verify(cache.restorePrevious(text,"sl","coral",0.88)==fresh)
 verify(fresh.readBytes().contentEquals(byteArrayOf(42,2)))
 verify(File(fresh.path+".previous").readBytes().contentEquals(byteArrayOf(42,7)))
 verify(cache.restorePrevious(text,"uk","coral",0.88)==null)
 verify(old.readBytes().contentEquals(byteArrayOf(42,1)))
 AacSpeechApiConfig.identity="model2:instructions1:mp3";verify(cache.getGeneratedSpeechFile(text,"sl","coral",0.88)==null)
 AacSpeechApiConfig.identity="model1:instructions2:mp3";verify(cache.getGeneratedSpeechFile(text,"sl","coral",0.88)==null)
 AacSpeechApiConfig.identity="model1:instructions1:wav";verify(cache.getGeneratedSpeechFile(text,"sl","coral",0.88)==null)
 val offline=object:AacSpeechApiClient {override fun generateSpeech(text:String,languageCode:String,voiceId:String,speed:Double):ByteArray?=null}
 verify(AacSpeechCoordinator(cache,offline).getOrGenerateSpeechFile(text,"sl","coral",0.88)==old)
 verify(AacSpeechCoordinator(cache,offline).regenerate(text,"sl","coral",0.88)==null)
 verify(old.exists() && fresh.exists())
 val changing=object:AacSpeechApiClient {override fun generateSpeech(text:String,languageCode:String,voiceId:String,speed:Double):ByteArray? {AacSpeechApiConfig.identity="changed-during-http";return byteArrayOf(42,9)}}
 verify(AacSpeechCoordinator(cache,changing).getOrGenerateSpeechFile(text,"sl","coral",0.88)==null)
 verify(cache.getGeneratedSpeechFile(text,"sl","coral",0.88)==null && old.exists() && fresh.exists())
 verify(root.walk().none{it.name.startsWith("speech-")})
 val neg=AacItem("cannot_eat")
 verify(AacTextCorrections842.resolve(neg,"uk","speech","ЇСТИ.")=="Я не можу їсти.")
 verify(AacTextCorrections842.resolve(neg.copy(userEdited=true),"uk","speech","ЇСТИ.")=="ЇСТИ.")
 verify(AacTextCorrections842.resolve(neg,"uk","speech","особистий текст")=="особистий текст")
 verify(AacTextCorrections842.previousSpeech("Я не можу їсти.","uk").isEmpty())
 val generated=AacItem("care",translationGenerated=true,translationSource="ai")
 verify(AacTextCorrections842.resolve(generated,"uk","label","Негатив")=="ДОГЛЯД")
 verify(AacTextCorrections842.resolve(generated.copy(userEdited=true),"uk","label","Негатив")=="Негатив")
 verify(AacTextCorrections842.resolve(generated.copy(locked=true),"uk","label","Негатив")=="Негатив")
 verify(AacTextCorrections842.resolve(generated.copy(translationManualOverride=true),"uk","label","Негатив")=="Негатив")
 verify(AacTextCorrections842.resolve(generated.copy(translationGenerated=false),"uk","label","Негатив")=="Негатив")
 verify(AacTextCorrections842.resolve(generated.copy(translationSource="manual"),"uk","label","Негатив")=="Негатив")
 verify(AacTextCorrections842.resolve(generated,"uk","label","Особистий догляд")=="Особистий догляд")
 verify(AacTextCorrections842.previousSpeech("Де?","uk").isEmpty())
 verify(AacTextCorrections842.previousSpeech("ЩО?","uk")==listOf("ЩО??"))
 val fixed=listOf("yes","no","thank_you","understand","dont_understand").map{AacItem(it)}
 val care=(AacCareLayout.toilet.keys+"personal-extra").map{AacItem(it)}
 val slots=AacCareLayout.place(care,fixed,AacCareLayout.toilet)
 for((id,slot) in mapOf("nurse_help" to 8,"wc_pee" to 17,"wc_poop" to 19,"wc_wet" to 21,"wc_diaper_change" to 23,"wc_dirty" to 25)) verify(slots[slot-1]?.id==id)
 verify(slots.filterNotNull().map{it.id}.toSet()==(fixed+care).map{it.id}.toSet())
 val nurses=AacCareLayout.nurse.keys.map{AacItem(it)}
 val ns=AacCareLayout.place(nurses,fixed,AacCareLayout.nurse)
 verify(ns[21]?.id=="help_dressing" && ns[23]?.id=="noticed_blood")
 verify(ns.filterNotNull().map{it.id}.toSet()==(fixed+nurses).map{it.id}.toSet())
 verify(AacCareLayout.visibleChildren("wc",listOf(AacItem("wc_wet_and_dirty"),AacItem("wc_pee"))).map{it.id}==listOf("wc_pee"))
 verify(AacCareLayout.visibleChildren("other",listOf(AacItem("wc_wet_and_dirty"))).size==1)
 val pain=(AacCareLayout.pain.keys+listOf("eye","ear","tooth","personal-extra")).map{AacItem(it)}
 val ps=AacCareLayout.place(pain,fixed,AacCareLayout.pain)
 for((id,slot) in mapOf("head" to 8,"left_arm" to 12,"chest" to 13,"right_arm" to 14,"back" to 18,"left_leg" to 22,"belly" to 23,"right_leg" to 24))verify(ps[slot-1]?.id==id)
 verify(ps.filterNotNull().map{it.id}.toSet()==(fixed+pain).map{it.id}.toSet())
 val radio=com.rehab2.radio.RadioPlayerController()
 val duck=com.rehab2.radio.RadioDuckingCoordinator
 val owner=Any();val second=Any();duck.register(radio)
 duck.duckForSpeech(Context(root),owner);verify(kotlin.math.abs(radio.player.volume-0.2f)<0.001)
 duck.duckForSpeech(Context(root),owner);verify(kotlin.math.abs(radio.player.volume-0.2f)<0.001)
 duck.duckForSpeech(Context(root),second);duck.restoreAfterSpeech(owner)
 verify(kotlin.math.abs(radio.player.volume-0.2f)<0.001)
 val buffering=com.rehab2.radio.RadioPlayerController();duck.register(buffering)
 verify(kotlin.math.abs(buffering.player.volume-0.2f)<0.001)
 duck.restoreAfterSpeech(second);verify(radio.player.volume==1f && buffering.player.volume==1f)
 duck.restoreAfterSpeech(owner);verify(radio.player.volume==1f)
 println("PASS: $checks cache, care layout and radio ownership checks (Android metadata/players are fakes)")
}''')
subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(out),str(a/'AacSpeechPronunciationPolicy.java')],check=True)
files+=[str(a/n) for n in ['AacSpeechCache.kt','AacSpeechCoordinator.kt','AacSpeechApiClient.kt','AacCareLayout.kt','AacTextCorrections842.kt','SpeechLeveling.kt']]
files.append(str(r/'app/src/main/java/com/rehab2/radio/RadioDuckingCoordinator.kt'))
files.append(str(r/'app/src/main/java/com/rehab2/radio/RadioLevelReference.kt'))
subprocess.run(['java','-cp',os.pathsep.join(map(str,jars)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-nowarn','-no-stdlib','-no-reflect','-classpath',os.pathsep.join([str(out),str(stdlib)]),'-d',str(out),*files],check=True)
subprocess.run(['java','-cp',os.pathsep.join([str(out),str(stdlib)]),'TestKt',str(out/'data')],check=True)
