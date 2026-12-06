"""Real Media3 1.4.1 BaseAudioProcessor/AudioProcessor, real application processor.
Only Util's PCM-format helpers are substituted to avoid Android OS static setup.
This verifies buffer transport, not perceived loudness or an Android audio sink.
"""
from pathlib import Path
import os,subprocess,tempfile,zipfile
r=Path(__file__).resolve().parents[2]
cache=Path(os.environ.get('USERPROFILE',str(Path.home())))/'.gradle/caches/modules-2/files-2.1'
out=Path(tempfile.mkdtemp(prefix='nr852-radio-'))
aar=next((cache/'androidx.media3/media3-common/1.4.1').rglob('*.aar'))
with zipfile.ZipFile(aar) as z:(out/'media.jar').write_bytes(z.read('classes.jar'))
jars=[]
for name in ['kotlin-compiler-embeddable','kotlin-stdlib','kotlin-script-runtime','kotlin-daemon-embeddable']:
 jars+=list((cache/'org.jetbrains.kotlin'/name/'1.9.24').rglob('*.jar'))
jars+=list((cache/'org.jetbrains.intellij.deps/trove4j').rglob('*.jar'))+list((cache/'org.jetbrains/annotations').rglob('*.jar'))
stdlib=next(p for p in jars if p.name.startswith('kotlin-stdlib-'))
(out/'Util.java').write_text('''package androidx.media3.common.util;
public class Util {
 public static boolean isEncodingLinearPcm(int e){return e==2;}
 public static int getPcmFrameSize(int e,int channels){return 2*channels;}
}''')
subprocess.run(['javac','-d',str(out),str(out/'Util.java')],check=True)
(out/'Test.kt').write_text('''
import com.rehab2.radio.*
import androidx.media3.common.audio.AudioProcessor
import java.nio.*
fun main() {
 val p=RadioLevelProcessor()
 p.queueInput(AudioProcessor.EMPTY_BUFFER) // This crashed on SM-T575 before the fix.
 check(!p.output.hasRemaining())
 p.configure(AudioProcessor.AudioFormat(48000,2,2));p.flush()
 repeat(40) { iteration ->
  val bytes=ByteArray(3840){((it+iteration)%256).toByte()}
  val source=ByteBuffer.allocateDirect(bytes.size).put(bytes).apply{flip()}
  p.queueInput(source);check(!source.hasRemaining())
  p.queueInput(AudioProcessor.EMPTY_BUFFER) // Must not clear pending output.
  val actual=ByteArray(bytes.size);p.output.get(actual);check(actual.contentEquals(bytes))
 }
 check(RadioLevelReference.targetDb() in -16..-10)
 p.queueEndOfStream();check(p.isEnded);p.reset()
 p.queueInput(AudioProcessor.EMPTY_BUFFER);check(!p.output.hasRemaining())
 println("PASS: empty/draining/reset buffers, 40 bit-identical stereo blocks; real Media3 buffer classes")
}
''')
cp=os.pathsep.join(map(str,[out,stdlib,out/'media.jar']))
subprocess.run(['java','-cp',os.pathsep.join(map(str,jars)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-nowarn','-no-stdlib','-no-reflect','-classpath',cp,'-d',str(out),str(out/'Test.kt'),str(r/'app/src/main/java/com/rehab2/radio/RadioLevelProcessor.kt'),str(r/'app/src/main/java/com/rehab2/radio/RadioLevelReference.kt')],check=True)
subprocess.run(['java','-cp',cp,'TestKt'],check=True)
