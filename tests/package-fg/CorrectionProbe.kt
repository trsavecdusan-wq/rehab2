package com.rehab2

import android.app.*
import android.content.Intent
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*
import com.rehab2.aac.*
import com.rehab2.camera.*
import com.rehab2.patient.*
import com.rehab2.rehabilitation.lessonLanguages
import com.rehab2.settings.L10n
import org.json.JSONObject
import java.util.concurrent.FutureTask
import java.nio.ByteBuffer
import java.nio.ByteOrder

class CorrectionHost : Activity()
class CorrectionProbe : Instrumentation(){
    override fun onCreate(arguments:Bundle?){super.onCreate(arguments);start()}
    override fun onStart(){
        val result=Bundle()
        val failure=runCatching {
            check(BuildConfig.DEBUG && android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
            val c=targetContext
            L10n.init(c)
            val a=startActivitySync(Intent(c,CorrectionHost::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            val size=Point()
            a.windowManager.defaultDisplay.getRealSize(size)
            val w=size.x
            val h=size.y
            val d=a.resources.displayMetrics.density
            val values=JSONObject().put("wordLanguage","sl").put("instructionLanguage","sl")
            val drink=AacItem(id="drink",labelSl="",imagePath="",actionType="speak",targetPageId="",isRootItem=false)
            val cache=AacSpeechCache(c)
            val metrics=mutableListOf<Long>()
            val elapsed=android.os.SystemClock::elapsedRealtime
            for(lang in listOf("sl","uk","sl")){
                lessonLanguages(values,lang)
                check(values.getString("wordLanguage")==lang && values.getString("instructionLanguage")==lang)
                check(AacGuidedPromptEngine.branch(drink,lang)==L10n.text("content.guide.chooseDrink",lang))
                check(AacGuidedPromptEngine.branch(drink.copy(guidedQuestionsEnabled=false),lang).isEmpty())
                check(AacGuidedPromptEngine.branch(drink.copy(id="no"),lang).isEmpty())
                val help=AacGuidedPromptEngine.helpText(drink.copy(id="help"),lang)
                check(help==L10n.text("help.urgent.urgent_help.speech",lang))
                val bytes=ByteBuffer.allocate(1644).order(ByteOrder.LITTLE_ENDIAN).apply {
                    put("RIFF".toByteArray());putInt(1636);put("WAVEfmt ".toByteArray());putInt(16)
                    putShort(1);putShort(1);putInt(8000);putInt(16000);putShort(2);putShort(16)
                    put("data".toByteArray());putInt(1600);repeat(800){putShort((if(it%20<10)400 else -400).toShort())}
                }.array()
                val key="synthetic-"+lang
                val old=cache.getGeneratedSpeechFile(key,lang,"coral",1.0)
                if(c.filesDir.resolve("offline-fixture").exists())check(old!=null)
                if(old==null)checkNotNull(cache.saveGeneratedSpeech(key,lang,"coral",1.0,bytes))
                check(cache.getGeneratedSpeechFile(key,if(lang=="uk")"sl" else "uk","coral",1.0)==null)
                val start=elapsed()
                val file=checkNotNull(cache.getGeneratedSpeechFile(key,lang,"coral",1.0))
                val p=android.media.MediaPlayer()
                try {
                    p.setDataSource(file.path);p.prepare();p.start()
                    while(p.currentPosition==0 && elapsed()-start<3000)Thread.sleep(3)
                    check(p.currentPosition>0);metrics.add(elapsed()-start)
                } finally { p.release() }
            }
            c.filesDir.resolve("offline-fixture").writeText("fixture")
            lessonLanguages(values.put("wordLanguage","uk"),"sl")
            check(values.getString("wordLanguage")=="uk" && values.getString("instructionLanguage")=="sl")
            val cameras=c.getSystemService(android.hardware.camera2.CameraManager::class.java)
            check(cameras.cameraIdList.size>=2)
            val jpeg=java.io.ByteArrayOutputStream()
            Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG,90,jpeg)
            check(PatientGallery.save(c,java.util.UUID.randomUUID().toString(),jpeg.toByteArray()).length()>0)
            val ui=FutureTask<Unit>{
                fun draw(v:View) {
                    repeat(3){
                        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
                        v.layout(0,0,w,h)
                    }
                    val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
                    v.draw(Canvas(bitmap));bitmap.recycle()
                }
                for(lang in listOf("sl","uk")) for(side in listOf("left","right")){
                    check(PatientProfileStore.save(c,PatientProfile(displayLanguage=lang,speechLanguage=lang,controlsSide=side)))
                    val panel=MirrorPanel(a){}
                    draw(panel)
                    val bar=panel.getChildAt(panel.childCount-1) as LinearLayout
                    check(bar.bottom==h && bar.childCount==3)
                    val exit=bar.getChildAt(if(side=="left")0 else 2) as Button
                    check(exit.text.contains("🏠") && (if(side=="left")exit.left==0 else exit.right==w))
                    for(i in 0..2)check(bar.getChildAt(i).width>=48*d && bar.getChildAt(i).height>=48*d)
                    panel.destroy()
                    val root=a.layoutInflater.inflate(R.layout.activity_main,FrameLayout(a),false)
                    com.rehab2.ui.fitStatus(root)
                    val rows=mapOf(R.id.txtStatusWeather to "☀ 24°C",R.id.txtStatusDay to if(lang=="uk")"Понеділок" else "Ponedeljek",
                        R.id.txtStatusDate to "31. 12.", R.id.txtStatusYearTime to "2027\n23:59",R.id.txtStatusSpeed to "12 km/h",
                        R.id.txtStatusTodayDistance to "123 km",R.id.txtStatusBatteryNetwork to "100%")
                    for((id,value) in rows)root.findViewById<TextView>(id).apply{visibility=View.VISIBLE;text=value}
                    draw(root)
                    for(id in rows.keys){
                        val v=root.findViewById<TextView>(id)
                        val l=checkNotNull(v.layout)
                        check(l.lineCount>0 && l.height<=v.height && l.getLineEnd(l.lineCount-1)==v.text.length &&
                            (0 until l.lineCount).all{l.getEllipsisCount(it)==0 && l.getLineWidth(it)<=v.width+1}){
                            "clipped ${v.resources.getResourceEntryName(id)} ${v.width}x${v.height} layout=${l.width}x${l.height}"
                        }
                    }
                    check(root.findViewById<View>(R.id.statusHelp).height>=48*d)
                }
                a.finish()
            }
            runOnMainSync(ui);ui.get()
            result.putString("result","PASS_1114_${w}x${h} offline_media_position_ms=$metrics")
        }.exceptionOrNull()
        if(failure!=null)result.putString("error",failure.stackTraceToString().take(2400))
        finish(if(failure==null) Activity.RESULT_OK else Activity.RESULT_CANCELED,result)
    }
}
