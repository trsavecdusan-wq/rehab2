package com.rehab2.patient

import android.app.Activity
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import com.rehab2.aac.AacPatientImages
import com.rehab2.calls.CallNetwork
import com.rehab2.data.RehabDatabase
import com.rehab2.rehabilitation.ChoiceOrigin
import java.util.concurrent.*

/** Only MainActivity submits accepted gestures, never motion paths or text. */
internal class CommunicationUsage(private val activity:Activity,private val changed:()->Unit){
    private val app=activity.applicationContext
    private val ui=Handler(Looper.getMainLooper())
    private val run=java.util.UUID.randomUUID().toString()
    private var generation=0L
    private var tracker:CommunicationClock?=null
    private var actor:Long?=null
    companion object{
        private val worker=ThreadPoolExecutor(1,1,15,TimeUnit.SECONDS,ArrayBlockingQueue(64)).apply{
            allowCoreThreadTimeOut(true)
        }
    }
    private fun clock()=PatientUsage.Clock(System.currentTimeMillis(),SystemClock.elapsedRealtime(),run)
    private fun owner()=AacPatientImages.store(app).currentPatientId()
    private fun valid(v:CommunicationClock,ticket:Long)=ChoiceOrigin.accepts(v.owner,ticket)
    fun enabled()=tracker?.let{v->actor?.let{valid(v,it)}==true && CallNetwork.active==null}==true
    fun resume(){
        val token=++generation
        tracker=null;actor=null
        if(CallNetwork.active!=null)return
        runCatching{worker.execute{
            runCatching{
                val profile=owner()
                val ticket=ChoiceOrigin.ticket(profile)?:return@execute
                if(!RehabDatabase.exists(app))return@execute
                val approval=RehabDatabase(app).use{CommunicationClock.approval(it,profile)}
                if(!approval.enabled || owner()!=profile)return@execute
                ui.post{
                    if(token==generation && !activity.isDestroyed && !activity.isFinishing &&
                        CallNetwork.active==null && ChoiceOrigin.accepts(profile,ticket)){
                        tracker=CommunicationClock(profile,approval);actor=ticket;changed()
                    }
                }
            }
        }}
    }
    fun pause(){generation++;tracker=null;actor=null}
    fun selected(){if(enabled())tracker?.select(SystemClock.elapsedRealtime())}
    fun touch(held:Long){if(enabled())offer(tracker?.gesture(clock(),held))}
    fun automatic(){tracker?.automatic()}
    fun started(){if(enabled())tracker?.start(clock())}
    fun stopped(){if(enabled())offer(tracker?.stop(clock()))}
    private fun offer(part:CommunicationClock.Part?){
        val v=tracker?:return
        val ticket=actor?:return
        if(part==null)return
        fun failed(){if(tracker===v){pause();changed()}}
        try{
            worker.execute{
                runCatching{RehabDatabase(app).use{db->
                    v.persist(db,part){valid(v,ticket) && owner()==v.owner}
                }}.onFailure{ui.post{failed()}}
            }
        }catch(_:RejectedExecutionException){failed()}
    }
}
