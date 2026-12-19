package com.rehab2.aac

import android.content.Context
import androidx.work.*
import com.rehab2.calls.CallNetwork
import com.rehab2.recovery.StartupRecovery
import java.util.concurrent.TimeUnit

/** Best-effort catch-up. Only ScheduledReports decides whether a slot is actually due. */
class ReportWakeWork(c:Context,p:WorkerParameters): Worker(c,p) {
    override fun doWork():Result {
        return try {
            if(isStopped || !allowed(applicationContext))return Result.success()
            // Avoid completing before the serialized outbox pass has finished.
            LiveReporting.scheduledPass(applicationContext).get(4,TimeUnit.MINUTES)
            Result.success()
        } catch (_:InterruptedException) {
            Thread.currentThread().interrupt()
            Result.retry()
        } catch (_:Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val NAME="rehab-scheduled-report-check"
        internal fun plan(c:Context):WakePlan {
            val recovery=StartupRecovery.needed(c) || StartupRecovery.isolated(c)
            if(recovery)return WakePlan.NONE
            val peer=CallNetwork.peer(c)
            if(peer)return WakePlan.NONE
            val owner=LiveReporting.owner(c)
            val p=LiveReporting.reportingPrefs(c,owner)
            val reports=ScheduledReports.defaults.keys.any { p.getLong("enabled.$it",0L)>0L }
            val profile=!reports && com.rehab2.data.ProfileExchange.current(c,owner)?.active()==true
            return WakePlan.choose(recovery,peer,reports,profile)
        }
        internal fun allowed(c:Context)=plan(c)!=WakePlan.NONE

        internal fun refresh(c:Context) {
            // Scheduling failure must not block opening the communicator. The foreground
            // timer still works and the next launch or schedule edit retries registration.
            runCatching {
                val manager=WorkManager.getInstance(c.applicationContext)
                if(!allowed(c)) {
                    manager.cancelUniqueWork(NAME)
                    return
                }
                val request=PeriodicWorkRequestBuilder<ReportWakeWork>(15,TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                manager.enqueueUniquePeriodicWork(NAME,ExistingPeriodicWorkPolicy.KEEP,request)
            }
        }
    }
}
