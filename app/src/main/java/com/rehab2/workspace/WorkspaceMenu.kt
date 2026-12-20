package com.rehab2.workspace

import org.json.JSONObject

/** v1 presentation boundary. The service authorizes every operation again.
 * A local phone is not a role. A companion-only binding cannot open a tablet profile. */
internal object WorkspaceMenu {
    fun allowed(selected:String,view:JSONObject,companionOnly:Boolean):Set<String>{
        require(selected in setOf("patient","contact","therapist","caregiver") && view.get("role")==selected)
        val arr=view.getJSONArray("capabilities")
        val rights=(0 until arr.length()).map{arr.get(it) as String}.toSet()
        require(rights.size==arr.length())
        val here=view.get("localMatch") as Boolean
        val result=linkedSetOf<String>()
        when(selected){
            "caregiver"->{
                if("devices" in rights)result.add("devices")
                if("devices" in rights && "invite" in rights)result.add("invite")
                if("manageProfile" in rights && !companionOnly)result.add(if(here)"setup" else "switch")
            }
            "patient"->if(here && !companionOnly){
                if("communicate" in rights)result.add("communicate")
                if("call" in rights && view.opt("ward")==true)result.add("department")
                if("call" in rights || "learn" in rights)result.add("inbox")
            }
            "contact"->if("call" in rights)result.addAll(listOf("callback","inbox"))
            "therapist"->if("lesson" in rights)result.addAll(listOf("lesson","inbox"))
        }
        return result
    }
}
