package com.rehab2.security

/** UI lifetime only. No credential, role or replacement proof is stored here.
 * Losing the foreground invalidates the instance, except for Android's
 * explicit device-owner prompt, which returns only to the change-PIN form. */
internal class AdminWindow {
    private enum class Phase { NEW, VISIBLE, OWNER_PROMPT, RETURNED, CLOSED }
    private var phase=Phase.NEW
    private var foreground=false
    private var token=0L
    private var waiting=false
    private var requestedAt=0L
    val usable get()=foreground && phase==Phase.VISIBLE
    val canSubmit get()=usable && !waiting
    val awaitingOwner get()=phase==Phase.OWNER_PROMPT

    fun resume(){
        foreground=true
        if(phase==Phase.NEW)phase=Phase.VISIBLE
    }
    fun pause(){
        foreground=false
        if(!awaitingOwner)close()
    }
    fun close(){phase=Phase.CLOSED;waiting=false;token++}

    fun work():Long{
        check(usable && !waiting)
        waiting=true
        return ++token
    }
    fun finish(id:Long):Boolean{
        if(!usable || !waiting || token!=id)return false
        waiting=false
        return true
    }
    fun requestOwner(now:Long):Boolean{
        if(!usable || waiting)return false
        phase=Phase.OWNER_PROMPT
        requestedAt=now
        return true
    }
    fun returned(success:Boolean,now:Long):Boolean{
        if(!awaitingOwner)return false
        if(!success || now-requestedAt !in 0L..300000L){close();return false}
        phase=Phase.RETURNED
        return true
    }
    fun takeOwner(now:Long):Boolean{
        if(!foreground || phase!=Phase.RETURNED)return false
        if(now-requestedAt !in 0L..300000L){close();return false}
        phase=Phase.VISIBLE
        return true
    }
}
