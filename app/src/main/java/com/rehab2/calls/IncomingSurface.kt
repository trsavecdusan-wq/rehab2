package com.rehab2.calls

/** Process-local arbitration of the foreground poll and the push notification.
 * Delivery and dismissal use the same lock. No network work or activity starts
 * under this lock. The server remains the sole authority on who answered. */
class IncomingSurface(private val elapsed:()->Long) {
    private val ended=linkedMapOf<String,Long>()
    private var visible:String?=null
    private var screen:Any?=null

    @Synchronized fun eligible(id:String):Boolean {
        val now=elapsed()
        ended.entries.removeAll{it.value<=now}
        return visible==null && id !in ended
    }
    @Synchronized fun show(id:String,identity:Any,remove:()->Unit):Boolean {
        if(!eligible(id))return false
        visible=id
        screen=identity
        remove()
        return true
    }
    @Synchronized fun leave(identity:Any){
        if(screen===identity){screen=null;visible=null}
    }
    @Synchronized fun post(id:String,action:()->Unit):Boolean {
        if(!eligible(id))return false
        action()
        return true
    }
    @Synchronized fun stop(id:String,remove:()->Unit){
        ended[id]=elapsed()+120000L
        while(ended.size>32)ended.remove(ended.keys.first())
        remove()
    }
}

/** Tracks optional windows of one activity. Detach first because dismiss
 * callbacks can add a new window. Never invoke a window's positive action. */
class CallPrompts<T:Any>{
    private val pending=mutableListOf<java.lang.ref.WeakReference<T>>()
    fun remember(window:T){
        pending.removeAll{it.get()==null || it.get()===window}
        pending.add(java.lang.ref.WeakReference(window))
    }
    fun clear(dismiss:(T)->Unit){
        val old=pending.mapNotNull{it.get()}
        pending.clear()
        old.forEach(dismiss)
    }
}
