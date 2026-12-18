package com.rehab2.calls

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.*
import com.rehab2.aac.*
import com.rehab2.rehabilitation.LearningRepository
import com.rehab2.settings.L10n
import com.rehab2.settings.SettingsStore
import java.util.concurrent.ExecutorService
import java.io.ByteArrayOutputStream

/** UI thread only. No command from the peer can select a photo or speak an AAC reply. */
internal class CallActivities(
    private val a:Activity,private val call:CallNetwork.Active,private val io:ExecutorService,
    private val js:(String)->Unit,private val reply:(AacItem,String)->Unit
) {
    private var closed=false
    private var enabled=false
    private var expanded=false
    private var tts:TextToSpeech?=null
    private var voice=0L
    private var answers:LinearLayout?=null
    private val loader=AacIconLoader()
    private var revision=0L
    private var dialog:android.app.AlertDialog?=null
    private fun valid()=!closed&&!a.isFinishing&&call.role=="patient"&&
        CallNetwork.active?.id==call.id&&CallContactStore.patient(a)==call.patient
    private fun text(key:String)=L10n.uiText(a,"web.play."+key)
    private fun header()=a.findViewById<LinearLayout>(com.rehab2.R.id.callPreviewHeader)
    private fun dp(value:Int)=(value*a.resources.displayMetrics.density).toInt()
    fun init(){
        if(!valid())return
        io.execute {
            val allow=runCatching { LearningRepository(a).use {
                SettingsStore(a,it.db).read(call.patient).values.optBoolean("gamesEnabled")
            }}.getOrDefault(false)
            a.runOnUiThread { if(valid()&&allow){enabled=true;js("RehabPlay.allow()")} }
        }
    }
    fun area(on:Boolean){
        if(!valid()||!enabled)return
        expanded=on
        layout()
    }
    private fun layout(){
        val h=header()?:return
        answers?.visibility=if(expanded)View.GONE else View.VISIBLE
        val height=a.resources.displayMetrics.heightPixels
        h.layoutParams=h.layoutParams.apply{
            this.height=if(expanded)(height*.82).toInt() else (height*.32).toInt()+if(answers==null)0 else dp(88)
        }
    }
    fun silence(){
        tts?.stop();tts?.shutdown();tts=null
        if(voice!=0L)js("RehabPlay.voiceDone($voice)")
        voice=0
    }
    fun invite(kind:String,token:Long){
        if(!valid()||!enabled||token<=0||kind !in setOf("durak","easy","objects","shapes","sorting","routine","puzzle","memory")){
            js("RehabPlay.voiceDone($token)");return
        }
        silence();voice=token
        val lang=(CallNetwork.active?.language?:call.language).takeIf{it in L10n.supported()}?:L10n.ui(a)
        val message=listOf("invite",kind,"explain").joinToString(". "){L10n.text("web.play."+it,lang)}
        fun done(){a.runOnUiThread{if(voice==token)silence()}}
        header()?.postDelayed({done()},12000L)
        runCatching {
            tts=TextToSpeech(a){status->a.runOnUiThread{
                if(voice!=token)return@runOnUiThread
                val engine=tts
                val v=engine?.voices?.firstOrNull{!it.isNetworkConnectionRequired&&it.locale.language==lang}
                if(status!=TextToSpeech.SUCCESS||!valid()||engine==null||v==null){done();return@runOnUiThread}
                engine.voice=v
                engine.setOnUtteranceProgressListener(object:android.speech.tts.UtteranceProgressListener(){
                    override fun onStart(id:String?){}
                    override fun onDone(id:String?){done()}
                    override fun onError(id:String?){done()}
                })
                if(engine.speak(message,TextToSpeech.QUEUE_FLUSH,null,"game")!=TextToSpeech.SUCCESS)done()
            }}
        }.onFailure{done()}
    }
    fun photos(id:Int){
        if(!valid()||!enabled||!expanded||dialog!=null)return
        io.execute {
            val choices=runCatching{LearningRepository(a).use{repo->
                repo.photos(call.patient).mapNotNull{row->
                    val label=row.value.optJSONObject("words")?.optString(L10n.ui(a)).orEmpty().ifBlank{row.value.optString(L10n.ui(a))}
                    repo.file(call.patient,row.value.optString("file"))?.takeIf{label.isNotBlank()&&it.isFile}?.let{label to it}
                }
            }}.getOrDefault(emptyList())
            a.runOnUiThread {
                if(!valid()||!expanded||dialog!=null)return@runOnUiThread
                if(choices.isEmpty()){Toast.makeText(a,text("noPhotos"),Toast.LENGTH_LONG).show();return@runOnUiThread}
                dialog=android.app.AlertDialog.Builder(a).setTitle(text("choose"))
                    .setItems(choices.map{it.first}.toTypedArray()){_,index->
                        io.execute{
                            val bytes=runCatching{
                                val path=choices[index].second.path
                                val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                                BitmapFactory.decodeFile(path,opts)
                                while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize>512)opts.inSampleSize*=2
                                opts.inJustDecodeBounds=false
                                val src=requireNotNull(BitmapFactory.decodeFile(path,opts))
                                val scale=240.0/maxOf(src.width,src.height)
                                val small=Bitmap.createScaledBitmap(src,maxOf(1,(src.width*scale).toInt()),maxOf(1,(src.height*scale).toInt()),true)
                                val out=ByteArrayOutputStream()
                                for(q in listOf(80,60,40,25)){out.reset();check(small.compress(Bitmap.CompressFormat.JPEG,q,out));if(out.size()<=14000)break}
                                check(out.size()<=14000);out.toByteArray()
                            }.getOrNull()
                            a.runOnUiThread preview@{
                                if(!valid()||!expanded||dialog!=null)return@preview
                                if(bytes==null){Toast.makeText(a,text("noPhotos"),Toast.LENGTH_LONG).show();return@preview}
                                dialog=android.app.AlertDialog.Builder(a).setTitle(text("share"))
                                    .setView(ImageView(a).apply{setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.size))})
                                    .setPositiveButton(text("send")){_,_->
                                        if(valid()&&expanded)js("RehabPlay.setPhoto($id,'"+android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP)+"')")
                                    }.setNegativeButton(text("no"),null).setOnDismissListener{dialog=null}.show()
                            }
                        }
                    }.setOnDismissListener{dialog=null}.show()
            }
        }
    }
    fun question(raw:String){
        if(!valid())return
        if(raw.isBlank()||!CallTranscription.enabled(a)){clearAnswers();return}
        val token=++revision
        io.execute {
            val items=runCatching{
                val catalog=LiveSuggestions.catalog(a).filter{it.activeForPatient}.associateBy{it.id}
                val ids=CallQuestionIds.find(raw,catalog.keys)
                ids.mapNotNull{catalog[it]}.filter{item->AacPatientImages.resolve(a,item)?.isFile==true}
            }.getOrDefault(emptyList())
            a.runOnUiThread{
                if(!valid()||revision!=token||!CallTranscription.enabled(a))return@runOnUiThread
                clearAnswers()
                if(items.isEmpty())return@runOnUiThread
                val row=LinearLayout(a);answers=row
                header()?.addView(row,LinearLayout.LayoutParams(-1,dp(88)))
                layout()
                items.forEach{item->
                    val b=ImageButton(a).apply{
                        scaleType=ImageView.ScaleType.FIT_CENTER
                        contentDescription=AacLocalizedTextResolver.resolveLabel(item,L10n.ui(a))
                        isEnabled=false
                        setOnClickListener {
                            if(valid()&&row===answers&&!expanded&&CallTranscription.enabled(a)){
                                clearAnswers();reply(item,CallNetwork.active?.language?:call.language)
                            }
                        }
                    }
                    row.addView(b,LinearLayout.LayoutParams(0,-1,1f))
                    loader.load({AacPatientImages.resolve(a,item)}) { bitmap->
                        if(valid()&&row===answers&&bitmap!=null){b.setImageBitmap(bitmap);b.isEnabled=true}
                    }
                }
                row.addView(Button(a).apply{text="×";contentDescription=text("no");setOnClickListener{clearAnswers()}},LinearLayout.LayoutParams(dp(64),-1))
            }
        }
    }
    private fun clearAnswers(){
        revision++
        answers?.let{header()?.removeView(it);answers=null;layout()}
    }
    fun close(){closed=true;silence();dialog?.dismiss();clearAnswers();loader.close()}
}
