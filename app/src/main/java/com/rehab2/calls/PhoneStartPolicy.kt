package com.rehab2.calls

/** A delayed start response must not reopen an abandoned page or end an adopted call. */
object PhoneStartPolicy {
    enum class Action { OPEN, KEEP_ACTIVE, END_STALE, IGNORE }
    fun decide(id:String, sameBinding:Boolean, pageCurrent:Boolean, activeId:String?):Action {
        if(!id.matches(Regex("[a-f0-9]{48}"))||!sameBinding)return Action.IGNORE
        if(id==activeId)return Action.KEEP_ACTIVE
        return if(pageCurrent&&activeId==null)Action.OPEN else Action.END_STALE
    }
}
