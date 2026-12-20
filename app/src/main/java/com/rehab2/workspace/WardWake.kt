package com.rehab2.workspace

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.android.gms.tasks.Tasks
import com.rehab2.aac.LiveBackend
import com.rehab2.settings.L10n
import java.util.concurrent.TimeUnit
import org.json.JSONObject

/** A generic push grants no role. A cold process obtains a fresh decision
 * from the current host before posting. No token, name or ID in work data. */
class WardWake(context:Context,params:WorkerParameters):Worker(context,params) {
    companion object {
        fun schedule(c:Context,register:Boolean){
            if(!WorkspaceClient.available(c))return
            val task=OneTimeWorkRequestBuilder<WardWake>()
                .setInputData(workDataOf("register" to register))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,10,TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(c.applicationContext).enqueueUniqueWork(
                if(register)"ward-subscription" else "ward-inbox", ExistingWorkPolicy.REPLACE,task)
        }
    }
    override fun doWork():Result {
        val c=applicationContext
        if(!WorkspaceClient.available(c))return Result.success()
        val alert=WardAlert(c)
        return try{
            val client=WorkspaceClient(c)
            val choices=client.send("","profiles").getJSONArray("choices")
            val scopes=(0 until choices.length()).map{choices.getJSONObject(it)}
                .filter{it.getString("role")=="employee"}.map{it.getString("scope")}
            val register=inputData.getBoolean("register",false)
            if(register && scopes.isNotEmpty() && FirebaseApp.getApps(c).isNotEmpty()){
                val token=Tasks.await(FirebaseMessaging.getInstance().token,20,TimeUnit.SECONDS)
                for(scope in scopes)client.send(scope,"subscribe",JSONObject().put("push",token))
            }
            val waiting=scopes.any{client.send(it,"notice").getBoolean("waiting")}
            if(!isStopped&&client.current()){
                if(waiting)alert.offer("queue",L10n.uiText(c,"workspace.incoming")) else alert.clear()
            }
            Result.success()
        }catch(e:Exception){
            if(e is LiveBackend.HttpFailure && e.code in setOf(401,403)){alert.clear();Result.success()}
            else if(runAttemptCount<3)Result.retry() else Result.failure()
        }
    }
}
