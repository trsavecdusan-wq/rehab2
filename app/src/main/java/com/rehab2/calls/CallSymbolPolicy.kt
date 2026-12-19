package com.rehab2.calls

/** A configured voice-only contact may still receive speech. A missing,
 * ambiguous, wrong-direction or revoked association cannot receive any AAC. */
object CallSymbolPolicy {
    enum class Access { NONE, SPEECH, SYMBOLS }
    fun access(patient:String,currentPatient:String,contact:String,caller:String,
               contacts:List<CallContactStore.Contact>):Access {
        if(patient.isBlank() || currentPatient!=patient)return Access.NONE
        val match=contacts.singleOrNull { patient+"_"+CallContactStore.identity(it.iconId)==contact }
            ?:return Access.NONE
        val authorized=when(caller){
            "patient"->match.outgoing
            "peer"->match.incoming
            else->false
        }
        return when{
            !authorized->Access.NONE
            match.showSymbols->Access.SYMBOLS
            else->Access.SPEECH
        }
    }

    /** Permission cannot grow in flight, even if a contact is later upgraded. */
    fun permits(generation:Long,current:Long,initial:Access,latest:Access,image:Boolean):Boolean =
        generation==current && initial!=Access.NONE && latest!=Access.NONE &&
            (!image || initial==Access.SYMBOLS && latest==Access.SYMBOLS)
}
