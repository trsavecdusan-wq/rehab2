package com.rehab2.aac

/** Deciding whether to schedule work is not authorization for a transfer.
 * The worker rereads the active profile and every request checks its live grant. */
internal enum class WakePlan {
    NONE, PROFILE, REPORTS;

    companion object {
        fun choose(recovery:Boolean,peer:Boolean,reports:Boolean,profile:Boolean):WakePlan = when {
            recovery || peer -> NONE
            reports -> REPORTS // existing report path first catches up this profile
            profile -> PROFILE
            else -> NONE
        }
    }
    fun execute(sameOwner:()->Boolean,profile:()->Unit,reports:()->Unit) {
        if(this == NONE || !sameOwner())return
        if(this == PROFILE)profile() else reports()
    }
}
