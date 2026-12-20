package com.rehab2.workspace

import android.content.Intent
import android.os.SystemClock
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

/** One process-local handoff following an approved admin action. A restored
 * Intent alone must never reconstitute a session. No local PINs are retained. */
internal class WorkspaceSetup private constructor(private val client:WorkspaceClient,
    private val scope:String,private val start:Long,private val ticket:String) {
    companion object {
        const val EXTRA="com.rehab2.workspace.setup"
        private val waiting=AtomicReference<WorkspaceSetup?>()
        fun prepare(client:WorkspaceClient,scope:String):String {
            check(client.current() && scope.isNotBlank())
            val handoff=WorkspaceSetup(client,scope,SystemClock.elapsedRealtime(),UUID.randomUUID().toString())
            waiting.set(handoff)
            return handoff.ticket
        }
        fun take(intent:Intent,owner:String):WorkspaceSetup? {
            val item=waiting.get()?:return null
            if(item.ticket!=intent.getStringExtra(EXTRA) || !waiting.compareAndSet(item,null))return null
            return item.takeIf{it.active(owner) && SystemClock.elapsedRealtime()-it.start in 0L..30000L}
        }
    }
    fun active(owner:String)=client.local==owner && client.current() &&
        SystemClock.elapsedRealtime()-start in 0L..300000L

    /** Run only on a worker. No patient fields or draft data are sent. */
    fun allowed(owner:String,companionOnly:Boolean):Boolean {
        if(!active(owner))return false
        val menu=client.send(scope,"menu")
        return "setup" in WorkspaceMenu.allowed("caregiver",menu,companionOnly) && active(owner)
    }
}
