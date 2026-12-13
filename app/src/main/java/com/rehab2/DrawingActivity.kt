package com.rehab2

import android.os.*
import android.graphics.*
import android.view.*
import android.widget.*
import com.rehab2.aac.AacPatientImages
import com.rehab2.calls.CallLobby
import com.rehab2.calls.CallNetwork
import com.rehab2.rehabilitation.*
import com.rehab2.patient.*
import com.rehab2.settings.L10n
import com.rehab2.settings.SettingsStore
import com.rehab2.ui.RehabDesign
import org.json.JSONObject
import java.util.UUID

/** Private offline drawing; no recognition/diagnostic inference, recording or automatic speech. */
class DrawingActivity:com.rehab2.settings.LocalizedActivity() {
    private lateinit var owner:String
    private lateinit var repo:LearningRepository
    private lateinit var root:LinearLayout
    private lateinit var message:TextView
    private var screen=0L
    private var foreground=false
    private var closed=false
    private var busy=false
    private var visibleDrawings=20
    private var session:ActivitySession?=null
    private var document:DrawingDocument?=null
    private var record=JSONObject()
    private var settings=JSONObject()
    private var duration=0L
    private var activeAt=0L
    private var canvas:Paper?=null
    private var tool="pen"
    private var color="blue"
    private var width=8
    private var lobby:CallLobby?=null
    private var permission=UsageStore.Permission(false,0)
    private var collector:PatientUsage.Collector?=null
    private var usageFailed=false
    private val run=UUID.randomUUID().toString()
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val handler=Handler(Looper.getMainLooper())
    private val heartbeat=object:Runnable {override fun run(){if(active()){saveUsage(true);handler.postDelayed(this,30000)}else saveUsage(false)}}
    private fun current()=::owner.isInitialized&&!closed&&owner==AacPatientImages.store(this).currentPatientId()
    private fun active()=current()&&foreground&&CallNetwork.active==null&&session?.state()==ActivitySession.State.ACTIVE
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun t(key:String,vararg values:Pair<String,String>)=L10n.uiText(this,"drawing.$key",*values)
    override fun onCreate(saved:Bundle?){super.onCreate(saved)
        if(Build.VERSION.SDK_INT<26||CallNetwork.peer(this)||CallNetwork.active!=null){finish();return}
        owner=AacPatientImages.store(this).currentPatientId();repo=LearningRepository(this);home()
    }
    private fun page(title:String,scroll:Boolean=true){screen++;canvas=null
        val shell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(8),dp(6),dp(8),dp(6));setBackgroundColor(RehabDesign.background)}
        shell.addView(Button(this).apply{text=t("exit");RehabDesign.patientButton(this);setOnClickListener{exit()}},LinearLayout.LayoutParams(-1,-2))
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val body=if(scroll)ScrollView(this).apply{addView(root)} else root
        shell.addView(body,LinearLayout.LayoutParams(-1,0,1f));setContentView(shell)
        root.addView(TextView(this).apply{text=title;textSize=24f;RehabDesign.text(this,true)})
        message=TextView(this).apply{textSize=17f;RehabDesign.text(this);setPadding(0,dp(6),0,dp(6))};root.addView(message)
    }
    private fun button(label:String,parent:LinearLayout=root,action:()->Unit):Button {
        val token=screen
        return Button(this).apply{text=label;RehabDesign.patientButton(this);maxLines=2
            setOnClickListener{if(current()&&this@DrawingActivity.foreground&&!busy&&token==screen&&CallNetwork.active==null)action()}
            parent.addView(this,if(parent==root)LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(0,-2,1f))
            if(parent!=root)RehabDesign.bindGroup(parent,(0 until parent.childCount).mapNotNull{parent.getChildAt(it) as? Button},21f)}
    }
    private fun <T> work(action:()->T,done:(T)->Unit){busy=true;val token=screen
        worker.execute{val result=runCatching(action);runOnUiThread{busy=false;if(current()&&token==screen)result.fold(done){message.text=t("storageError")}}}
    }
    private fun home(){session=null;document=null;collector=null;page(t("title"));message.text=t("loading")
        work({repo.db.atomic{Triple(SettingsStore(this,repo.db).read(owner).values,repo.drawings(owner).map{it.value},UsageStore(repo.db).permission(owner))}}){(values,drawings,allowed)->
            settings=values;permission=allowed;width=values.getInt("drawingWidth");color=values.getString("drawingColor")
            if(!values.optBoolean("drawingEnabled")){message.text=t("disabled");return@work}
            message.text=t("meaning");button(t("new")){choose()}
            drawings.asReversed().take(visibleDrawings).forEach{v->if(runCatching{DrawingRecord.validate(owner,v.getString("session"),v)}.isSuccess){
                val d=v.getJSONObject("drawing");val label=t("motif."+d.getString("motif"))+" • "+L10n.date(v.optLong("updatedAt",v.getLong("at")),L10n.ui(this))
                button(label){open(v)}
            }}
            if(drawings.size>visibleDrawings)button(L10n.uiText(this,"overview.more")){visibleDrawings+=20;home()}
            button(t("notNow")){finish()}
        }
    }
    private fun choose(){page(t("new"));message.text=t("chooseHelp")
        val allowed=settings.getJSONArray("drawingMotifs").let{a->(0 until a.length()).map{a.getString(it)}}
        if(allowed.isEmpty()){message.text=t("disabled");return}
        fun select(label:String,labels:List<String>):Spinner{
            root.addView(TextView(this).apply{text=label;textSize=19f;RehabDesign.text(this)});return Spinner(this).apply{contentDescription=label;minimumHeight=dp(64);adapter=ArrayAdapter(this@DrawingActivity,android.R.layout.simple_spinner_dropdown_item,labels);root.addView(this,LinearLayout.LayoutParams(-1,-2))}
        }
        val motif=select(t("motifChoice"),allowed.map{t("motif.$it")})
        val modes=DrawingDocument.modes
        val mode=select(t("modeChoice"),modes.map{t("mode.$it")}).apply{setSelection(1)}
        val chars=DrawingDocument.characters
        val letter=select(t("characterChoice"),chars)
        button(t("start")){val selected=allowed[motif.selectedItemPosition];val selectedMode=if(selected=="free")"free" else modes[mode.selectedItemPosition]
            start(DrawingDocument(selected,selectedMode,if(selected=="letter")chars[letter.selectedItemPosition] else ""))}
        button(t("notNow")){home()}
    }
    private fun start(doc:DrawingDocument){document=doc;val id=UUID.randomUUID().toString();val language=L10n.ui(this)
        session=ActivitySession(owner,id,language).also{check(it.accept(owner,it.generation()));check(it.start(owner,it.generation()))}
        duration=0;activeAt=SystemClock.elapsedRealtime();collector=null
        record=JSONObject().put("module","drawing").put("patient",owner).put("session",id).put("language",language).put("at",System.currentTimeMillis())
            .put("help",0).put("pauses",0).put("sequence",0)
        persist("ACTIVE");render()
    }
    private fun open(value:JSONObject){runCatching{
        DrawingRecord.validate(owner,value.getString("session"),value);document=DrawingDocument.restore(value.getJSONObject("drawing"));record=JSONObject(value.toString())
        duration=value.getLong("durationMs");activeAt=0;collector=null
        if(value.getString("outcome") in listOf("ACTIVE","PAUSED","INTERRUPTED_BY_CALL")){
            session=ActivitySession.restorePaused(owner,value.getString("session"),value.getString("language"),value.getLong("generation"));persist("PAUSED");paused()
        }else{session=null;page(t("saved"),false);message.text=t("meaning")
            root.addView(Paper(false,false),LinearLayout.LayoutParams(-1,0,1f))
            button(t("continueCopy")){record=JSONObject();start(DrawingDocument.restore(document!!.snapshot()))};button(t("home")){home()}
        }
    }.onFailure{message.text=t("storageError")}}
    private fun render(){if(!active())return
        val doc=document?:return;page(t("title"),false)
        message.text=t("mode."+doc.mode)+" • "+t("motif."+doc.motif)
        if(permission.enabled)root.addView(TextView(this).apply{text=L10n.uiText(this@DrawingActivity,if(usageFailed)"usage.unavailable" else "usage.visibleNotice");textSize=15f})
        if(doc.mode=="copy"){
            root.addView(TextView(this).apply{text=t("example");textSize=16f})
            root.addView(Paper(false,true),LinearLayout.LayoutParams(-1,dp(100)))
        }
        canvas=Paper(true,false);root.addView(canvas,LinearLayout.LayoutParams(-1,0,1f))
        val penRow=LinearLayout(this);root.addView(penRow)
        button(t("tool.$tool"),penRow){android.app.AlertDialog.Builder(this).setTitle(t("tools")).setItems(DrawingDocument.tools.map{t("tool.$it")}.toTypedArray()){_,index->tool=DrawingDocument.tools[index];render()}.setNegativeButton(L10n.uiText(this,"ui.back"),null).show()}
        button(t("width","value" to L10n.number(width,L10n.ui(this))),penRow){val widths=(listOf(4,8,12,16,24)+width).distinct().sorted()
            android.app.AlertDialog.Builder(this).setTitle(t("widthTitle")).setItems(widths.map{L10n.measure(it,"dp",L10n.ui(this))}.toTypedArray()){_,i->width=widths[i];render()}.setNegativeButton(L10n.uiText(this,"ui.back"),null).show()}
        button(t("color.$color"),penRow){android.app.AlertDialog.Builder(this).setTitle(t("colors")).setItems(DrawingDocument.colors.map{t("color.$it")}.toTypedArray()){_,i->color=DrawingDocument.colors[i];render()}.setNegativeButton(L10n.uiText(this,"ui.back"),null).show()}
        val edit=LinearLayout(this);root.addView(edit)
        button(t("undo"),edit){if(doc.undo()){persist("ACTIVE");render()}}.isEnabled=doc.canUndo
        button(t("redo"),edit){if(doc.redo()){persist("ACTIVE");render()}}.isEnabled=doc.canRedo
        val finish=LinearLayout(this);root.addView(finish)
        button(t("save"),finish){pause();message.text=t("saving");persist("PAUSED"){message.text=t("saved")}}
        button(t("pause"),finish){pause()}
        button(t("done"),finish){canvas?.finishStroke();account();session?.complete();persist("COMPLETED");page(t("finished"));message.text=t("meaning");button(t("home")){home()}}
        if(permission.enabled&&!usageFailed){val s=session!!;if(collector==null)collector=PatientUsage.Collector(owner,"drawing",s.activity(),permission.revision)
            if(collector?.begin(clock())==true){handler.removeCallbacks(heartbeat);handler.postDelayed(heartbeat,30000)}}
    }
    private fun clock()=PatientUsage.Clock(System.currentTimeMillis(),SystemClock.elapsedRealtime(),run)
    private fun saveUsage(keep:Boolean){if(!keep)handler.removeCallbacks(heartbeat);val c=collector?:return
        val part=if(keep)c.checkpoint(clock())else c.pause(clock())
        if(part!=null)worker.execute{val ok=runCatching{if(AacPatientImages.store(this).currentPatientId()==owner)UsageStore(repo.db).append(owner,"drawing",c.session,part)else false}.getOrDefault(false)
            if(!ok)runOnUiThread{if(current()){usageFailed=true;collector=null;handler.removeCallbacks(heartbeat);message.text=L10n.uiText(this,"usage.unavailable")}}}
    }
    private fun account(){saveUsage(false);if(activeAt>0){duration+=(SystemClock.elapsedRealtime()-activeAt).coerceAtLeast(0);activeAt=0}}
    private fun pause(){val s=session?:return
        canvas?.finishStroke()
        if(s.state()==ActivitySession.State.ACTIVE){account();s.incomingCall();record.put("pauses",record.getInt("pauses")+1);persist("PAUSED")}
        if(foreground&&s.state()==ActivitySession.State.PAUSED)paused()
    }
    private fun paused(){page(t("pause"),false);message.text=t("pausedHelp")
        root.addView(Paper(false,false),LinearLayout.LayoutParams(-1,0,1f))
        button(t("resume")){if(session?.resumeByPatient(owner)==true){activeAt=SystemClock.elapsedRealtime();persist("ACTIVE");render()}}
        button(t("home")){home()}
    }
    private fun persist(outcome:String,done:(()->Unit)?=null){val s=session?:return;val doc=document?:return
        record.put("sequence",record.optLong("sequence")+1)
        val value=JSONObject(record.toString()).put("drawing",doc.snapshot()).put("outcome",outcome).put("generation",s.generation())
            .put("updatedAt",System.currentTimeMillis()).put("durationMs",duration+if(activeAt>0)(SystemClock.elapsedRealtime()-activeAt).coerceAtLeast(0)else 0)
        DrawingRecord.validate(owner,s.activity(),value);val id=s.activity()
        worker.execute{val ok=runCatching{repo.writeDrawingResult(owner,id,value)}.getOrDefault(false)
            runOnUiThread{if(current()&&session?.activity()==id){if(ok)done?.invoke() else message.text=t("storageError")}}}
    }
    private fun exit(){if(::repo.isInitialized)pause();finish()}
    override fun onBackPressed(){exit()}
    override fun onResume(){super.onResume();foreground=true;if(::owner.isInitialized&&!current()){finish();return}
        if(::repo.isInitialized){if(session?.state()==ActivitySession.State.PAUSED)paused();if(CallNetwork.enabled(this))lobby=CallLobby(this){pause()}}}
    override fun onPause(){foreground=false;if(::repo.isInitialized)pause();lobby?.close();lobby=null;super.onPause()}
    override fun onDestroy(){handler.removeCallbacksAndMessages(null);if(::repo.isInitialized){pause();closed=true;worker.execute{repo.close()}}else closed=true
        worker.shutdown();super.onDestroy()}
    private inner class Paper(val editable:Boolean,val example:Boolean):View(this@DrawingActivity){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        private val pending=mutableListOf<DrawingDocument.Point>()
        private var pointer=-1
        private var penTool=tool;private var penColor=color;private var penWidth=this@DrawingActivity.width
        init{contentDescription=t(if(example)"example" else "canvas");setBackgroundColor(Color.WHITE);isClickable=editable}
        private fun side()=minOf(width,height).toFloat().coerceAtLeast(1f)
        private fun bounds()=RectF((width-side())/2,(height-side())/2,(width+side())/2,(height+side())/2)
        private fun point(x:Float,y:Float):DrawingDocument.Point{val r=bounds();return DrawingDocument.Point(((x-r.left)/side()*10000).toInt().coerceIn(0,10000),((y-r.top)/side()*10000).toInt().coerceIn(0,10000))}
        override fun onDraw(c:Canvas){super.onDraw(c);val doc=document?:return;val r=bounds()
            paint.color=0xff607d8b.toInt();paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(1).toFloat();c.drawRect(r,paint)
            val saved=c.save();c.clipRect(r);c.translate(r.left,r.top);c.scale(side()/10000,side()/10000)
            fun path(points:List<DrawingDocument.Point>,color:Int,stroke:Float){if(points.isEmpty())return
                paint.color=color;paint.strokeWidth=stroke;paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND;paint.style=Paint.Style.STROKE
                val p=Path();p.moveTo(points.first().x.toFloat(),points.first().y.toFloat());points.drop(1).forEach{p.lineTo(it.x.toFloat(),it.y.toFloat())}
                if(points.size==1)c.drawPoint(points[0].x.toFloat(),points[0].y.toFloat(),paint)else c.drawPath(p,paint)
            }
            if(example||doc.mode=="trace"){
                if(doc.motif=="letter"){paint.color=0xffbcc7ce.toInt();paint.style=Paint.Style.FILL;paint.typeface=Typeface.create("sans-serif",Typeface.NORMAL);paint.textSize=7000f;paint.textAlign=Paint.Align.CENTER;c.drawText(doc.character,5000f,7500f,paint)}
                else for(line in DrawingDocument.guide(doc.motif)){
                    if(doc.motif=="dots"){line.forEachIndexed{i,p->paint.color=0xff607d8b.toInt();paint.style=Paint.Style.FILL;c.drawCircle(p.x.toFloat(),p.y.toFloat(),130f,paint)
                        paint.textSize=450f;paint.textAlign=Paint.Align.CENTER;c.drawText(L10n.number(i+1,L10n.ui(this@DrawingActivity)),p.x.toFloat(),p.y-300f,paint)}}
                    else path(line,0xffbcc7ce.toInt(),110f)
                }
            }
            if(!example){for(s in doc.strokes)path(DrawingDocument.path(s),inkColor(s.color),s.width*resources.displayMetrics.density*10000f/side())
                if(pending.isNotEmpty())path(DrawingDocument.path(DrawingDocument.Stroke(penTool,penColor,penWidth,pending)),inkColor(penColor),penWidth*resources.displayMetrics.density*10000f/side())}
            c.restoreToCount(saved)
        }
        override fun onTouchEvent(event:MotionEvent):Boolean {
            if(!editable||!active())return false
            when(event.actionMasked){
                MotionEvent.ACTION_DOWN->{if(!bounds().contains(event.x,event.y))return false
                    pointer=event.getPointerId(0);pending.clear();penTool=tool;penColor=color;penWidth=this@DrawingActivity.width
                    pending.add(point(event.x,event.y));parent?.requestDisallowInterceptTouchEvent(true);invalidate();return true}
                MotionEvent.ACTION_MOVE->{val index=event.findPointerIndex(pointer);if(index>=0){val p=point(event.getX(index),event.getY(index))
                    if(penTool!="pen"){if(pending.size>1)pending.removeAt(pending.lastIndex);pending.add(p)}
                    else if(pending.size<DrawingDocument.MAX_STROKE_POINTS&&pending.lastOrNull()!=p)pending.add(p)
                    else if(pending.size>=DrawingDocument.MAX_STROKE_POINTS)message.text=t("strokeLimit")
                    invalidate()};return true}
                MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{finishStroke();performClick();return true}
                MotionEvent.ACTION_POINTER_UP->{if(event.getPointerId(event.actionIndex)==pointer)finishStroke();return true}
            };return true
        }
        override fun performClick():Boolean{super.performClick();return true}
        fun finishStroke(){if(pending.isEmpty())return
            val added=document?.add(DrawingDocument.Stroke(penTool,penColor,penWidth,pending.toList()))==true
            pending.clear();pointer=-1;parent?.requestDisallowInterceptTouchEvent(false)
            if(added){persist("ACTIVE");if(this@DrawingActivity.foreground)handler.post{if(active()&&canvas===this)render()}}else message.text=t("limit")
            invalidate()
        }
    }
    private fun inkColor(value:String)=when(value){"black"->0xff182b37.toInt();"green"->0xff257044.toInt();"red"->0xffa6313b.toInt();else->0xff145f99.toInt()}
}
