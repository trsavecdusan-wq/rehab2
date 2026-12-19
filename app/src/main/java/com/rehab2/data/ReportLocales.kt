package com.rehab2.data

import org.json.JSONObject

/** Encrypted per-profile language preference only. Destination authorization
 * is local and is never read from a sync envelope. */
internal class ReportLocales(private val db:RehabDatabase,private val owner:String){
    private fun key(recipient:String)="locale_"+ProfileFields.localeRef(owner,recipient)
    fun read(recipient:String)=db.record(owner,"sync",key(recipient))?.value?.getString("locale")
    fun write(recipient:String,before:String?,language:String,checkAuthority:()->Unit){
        require(language.matches(Regex("[a-zA-Z]{2,8}(-[a-zA-Z0-9]{1,8})*")))
        db.atomic{
            val row=db.record(owner,"sync",key(recipient))
            check(row?.value?.getString("locale")==before)
            checkAuthority()
            if(before!=language)db.put(owner,"sync",key(recipient),row?.revision?:0,JSONObject().put("locale",language))
            checkAuthority()
        }
    }
}