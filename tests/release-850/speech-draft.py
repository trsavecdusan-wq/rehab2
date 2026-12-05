"""Real durable draft logic, fake service/decoder/cache. No acoustic validation."""
from pathlib import Path
import os,subprocess,tempfile
r=Path(__file__).resolve().parents[2];out=Path(tempfile.mkdtemp(prefix='nr850-draft-'));files=[]
def source(name,text):
 p=out/name;p.write_text(text,encoding='utf8');files.append(str(p))
source('Context.kt','package android.content\nclass Context(val noBackupFilesDir:java.io.File)')
source('Atomic.kt','''package android.util
import java.io.*
class AtomicFile(val file:File){
 fun openRead()=file.inputStream()
 fun startWrite()=FileOutputStream(File(file.path+".pending"))
 fun finishWrite(out:FileOutputStream){out.close();java.nio.file.Files.move(File(file.path+".pending").toPath(),file.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING)}
 fun failWrite(out:FileOutputStream){out.close();File(file.path+".pending").delete()}
 fun delete(){file.delete()}
}''')
source('Dependencies.kt','''package com.rehab2.aac
import android.content.Context
import java.io.File
object AacPatientImages {var owner="patient-one";fun store(c:Context)=this;fun currentPatientId()=owner}
class AacSpeechCache(val c:Context){
 companion object {var identity="model-1";var saves=0}
 fun generationIdentity(lang:String)=identity
 fun saveGeneratedSpeech(t:String,l:String,v:String,s:Double,b:ByteArray,replace:Boolean):File {saves++;return File(c.noBackupFilesDir,"active.mp3").apply{writeBytes(b)}}
}
class OpenAiAacSpeechApiClient(c:Context){
 companion object {var response=byteArrayOf(42,1);var action:()->Unit={}}
 fun generateSpeech(t:String,l:String,v:String,s:Double):ByteArray {action();return response}
}
object SpeechPlaybackPreparation {
 var valid=true;var action:()->Unit={}
 fun prepare(c:Context,f:File,current:()->Boolean):File {action();check(current()&&valid);return f}
}''')
source('Test.kt','''import android.content.Context
import com.rehab2.aac.*
import java.io.File
fun main(args:Array<String>){
 val c=Context(File(args[0]).apply{mkdirs()});var count=0
 fun verify(value:Boolean){count++;check(value){"draft check $count"}}
 fun prepare()=SpeechRepairDraft.prepare(c,"Boli me.","sl","coral",0.88)
 val active=File(c.noBackupFilesDir,"active.mp3").apply{writeText("old")}
 val first=prepare()!!;verify(active.readText()=="old"&&AacSpeechCache.saves==0)
 verify(SpeechRepairDraft.load(Context(c.noBackupFilesDir))!!.getString("file")==first.getString("file"))
 val original=SpeechRepairDraft.file(c,first);verify(original.isFile)
 SpeechPlaybackPreparation.valid=false;verify(prepare()==null)
 verify(SpeechRepairDraft.load(c)!!.getString("file")==first.getString("file")&&original.isFile)
 SpeechPlaybackPreparation.valid=true
 AacPatientImages.owner="patient-two";verify(SpeechRepairDraft.load(c)==null);verify(SpeechRepairDraft.approve(c,first)==null)
 verify(active.readText()=="old"&&original.isFile)
 AacPatientImages.owner="patient-one";AacSpeechCache.identity="changed";verify(SpeechRepairDraft.approve(c,first)==null)
 verify(active.readText()=="old"&&original.isFile);AacSpeechCache.identity="model-1"
 OpenAiAacSpeechApiClient.action={AacPatientImages.owner="patient-two"};verify(prepare()==null)
 AacPatientImages.owner="patient-one";OpenAiAacSpeechApiClient.action={}
 SpeechPlaybackPreparation.action={AacPatientImages.owner="patient-two"};verify(prepare()==null)
 verify(SpeechRepairDraft.load(c)==null)
 AacPatientImages.owner="patient-one";SpeechPlaybackPreparation.action={}
 verify(SpeechRepairDraft.load(c)!!.getString("file")==first.getString("file"))
 verify(SpeechRepairDraft.approve(c,first)==active)
 verify(active.readBytes().contentEquals(byteArrayOf(42,1))&&AacSpeechCache.saves==1)
 verify(SpeechRepairDraft.load(c)==null&&!original.exists())
 println("PASS: $count durable draft/profile/restart/approval checks; service/decoder/cache are substitutes")
}''')
files.append(str(r/'app/src/main/java/com/rehab2/aac/SpeechRepairDraft.kt'))
cache=Path(os.environ['USERPROFILE'])/'.gradle/caches/modules-2/files-2.1';jars=[]
for name in ['kotlin-compiler-embeddable','kotlin-stdlib','kotlin-script-runtime','kotlin-daemon-embeddable']:
 jars+=list((cache/'org.jetbrains.kotlin'/name/'1.9.24').rglob('*.jar'))
jars+=list((cache/'org.jetbrains.intellij.deps/trove4j').rglob('*.jar'))+list((cache/'org.jetbrains/annotations').rglob('*.jar'))
stdlib=next(p for p in jars if p.name.startswith('kotlin-stdlib-'))
jsonjar=Path(os.environ['TEMP'])/'novarehab-json-20240303.jar';assert jsonjar.is_file()
cp=os.pathsep.join([str(stdlib),str(jsonjar)])
subprocess.run(['java','-cp',os.pathsep.join(map(str,jars)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-nowarn','-no-stdlib','-no-reflect','-classpath',cp,'-d',str(out),*files],check=True)
subprocess.run(['java','-cp',str(out)+os.pathsep+cp,'TestKt',str(out/'data')],check=True)
