package com.rehab2.aac

/** Local speech actions. Neither layout reserves any patient grid slot. */
object HelpEntry {
    val ids = listOf("urgent_help", "call_nurse", "cannot_breathe", "chest_pain", "call_doctor", "emergency")
    enum class Entry { FULL, COMPACT }
    fun entry(full:Boolean)=if(full)Entry.FULL else Entry.COMPACT
}
