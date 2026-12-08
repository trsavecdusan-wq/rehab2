package com.rehab2.calls

import android.content.Context
import androidx.work.*
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.android.gms.tasks.Tasks
import com.rehab2.aac.LiveBackend
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Durable bounded retries; credentials are read only at execution, never put in work data. */
class CallPushWork(c:Context,p:WorkerParameters):Worker(c,p){
    override fun doWork():Result {
        val c=applicationContext
        if(inputData.getString("binding")!=binding(c))return Result.success()
        return try{
            if(inputData.getString("action")=="history"){
                CallMissed.sync(c)
            }else if(inputData.getString("action")=="decline"){
                val id=inputData.getString("callId")?:return Result.failure()
                val r=CallNetwork.request(c,"poll",JSONObject().put("id",id))
                val role=if(CallNetwork.peer(c))"peer" else "patient"
                if(r.optString("id")==id&&r.optString("state")=="ringing"&&r.optString("caller")!=role)
                    CallNetwork.request(c,"end",JSONObject().put("id",id).put("contact",r.optString("contact")))
            }else{
                if(!CallNetwork.enabled(c)||FirebaseApp.getApps(c).isEmpty())return Result.success()
                val token=Tasks.await(FirebaseMessaging.getInstance().token,30,TimeUnit.SECONDS)
                if(inputData.getString("binding")!=binding(c))return Result.success()
                CallNetwork.request(c,"registerPush",JSONObject().put("token",token).put("profile",CallContactStore.patient(c)).put("patientName",if(CallNetwork.peer(c))"" else CallIdentity.patientName(c)))
            }
            Result.success()
        }catch(_:Exception){if(runAttemptCount<8)Result.retry()else Result.failure()}
    }
    companion object {
        private fun binding(c:Context)=java.security.MessageDigest.getInstance("SHA-256").digest((LiveBackend.deviceToken(c)+":"+CallContactStore.patient(c)).toByteArray()).joinToString(""){"%02x".format(it)}
        fun schedule(c:Context,action:String,id:String=""){
            val b=binding(c)
            val request=OneTimeWorkRequestBuilder<CallPushWork>().setInputData(workDataOf("binding" to b,"action" to action,"callId" to id))
                .setInitialDelay(if(action=="history")60 else 0,TimeUnit.SECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,10,TimeUnit.SECONDS).build()
            WorkManager.getInstance(c).enqueueUniqueWork("call-push-"+action+"-"+b+"-"+id,ExistingWorkPolicy.KEEP,request)
        }
        fun history(c:Context){
            val b=binding(c)
            val request=PeriodicWorkRequestBuilder<CallPushWork>(15,TimeUnit.MINUTES)
                .setInputData(workDataOf("binding" to b,"action" to "history"))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("call-history",ExistingPeriodicWorkPolicy.UPDATE,request)
        }
    }
}
