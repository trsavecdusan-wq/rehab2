package com.rehab2.calls

/** Device dimensions, model, UI language and incoming links are never role grants. */
object RolePolicy {
    enum class Role { CHOOSE, CONTACT_SETUP, CONTACT, PATIENT }
    fun resolve(peer:Boolean, state:String?, fresh:Boolean, legacy:Boolean):Role = when {
        peer -> Role.CONTACT
        state=="contact_setup" -> Role.CONTACT_SETUP
        state=="choose" -> Role.CHOOSE
        state!=null || legacy || !fresh -> Role.PATIENT
        else -> Role.CHOOSE
    }
    fun mayPair(role:Role, bound:Boolean, admin:Boolean):Boolean =
        !bound && (role==Role.CONTACT_SETUP || (admin && role==Role.PATIENT))
}
