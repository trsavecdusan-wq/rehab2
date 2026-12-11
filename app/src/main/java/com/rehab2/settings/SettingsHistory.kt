package com.rehab2.settings

import org.json.JSONObject

/** Projections of the existing audit only. Never mutates an event or invents an actor. */
object SettingsHistory {
    data class Change(val id:String,val before:String,val after:String,val count:Int,val continuous:Boolean)
    data class Summary(val changes:List<Change>,val transactions:Int,val omitted:Int,val revisionGaps:Boolean,val clockReversed:Boolean)
    /** Revision order is authoritative. Device-clock adjustments cannot reverse a change. */
    fun summarize(events:List<JSONObject>):Summary {
        require(events.size<=10000)
        val transactions=events.map{it.getString("transaction")}
        require(transactions.distinct().size==transactions.size)
        transactions.forEach{require(java.util.UUID.fromString(it).toString()==it)}
        val ordered=events.sortedBy{it.getLong("beforeRevision")}
        var previousRevision:Long?=null;var previousTime:Long?=null
        var gaps=false;var clockReversed=false;var omitted=0
        val merged=linkedMapOf<String,Change>()
        for(event in ordered){
            ids(event)
            val beforeRevision=event.getLong("beforeRevision");val afterRevision=event.getLong("afterRevision");val at=event.getLong("at")
            require(beforeRevision>=0&&afterRevision>beforeRevision&&at>=0)
            previousRevision?.let{require(beforeRevision>=it);if(beforeRevision!=it)gaps=true}
            previousTime?.let{if(at<it)clockReversed=true}
            previousRevision=afterRevision;previousTime=at
            val changes=event.getJSONArray("changes")
            for(index in 0 until changes.length()){
                val value=changes.getJSONObject(index);val id=value.getString("id")
                val spec=SettingsCatalog.byId[id]?.takeIf{it.exportable&&!it.sensitive}
                if(spec==null){omitted++;continue}
                val before=spec.text(spec.parse(spec.text(value.get("before"))))
                val after=spec.text(spec.parse(spec.text(value.get("after"))))
                val old=merged[id]
                merged[id]=Change(id,old?.before?:before,after,(old?.count?:0)+1,(old?.continuous?:true)&&(old==null||old.after==before))
            }
        }
        // A -> B -> A is still two recorded changes, not an empty history.
        return Summary(merged.values.toList(),events.size,omitted,gaps,clockReversed)
    }
    fun ids(event:JSONObject):List<String> {
        require(event.getString("module")=="settings_audit")
        val changes=event.getJSONArray("changes")
        val result=(0 until changes.length()).map{changes.getJSONObject(it).getString("id")}
        require(result.distinct().size==result.size)
        return result
    }
    fun filter(events:List<JSONObject>,from:Long?,until:Long?,category:String?):List<JSONObject> {
        require(from==null||from>=0);require(until==null||until>=0);require(from==null||until==null||from<=until)
        require(category==null||SettingsCatalog.all.any{it.category==category})
        return events.filter{e->val at=e.getLong("at");(from==null||at>=from)&&(until==null||at<=until)&&
            (category==null||ids(e).any{SettingsCatalog.byId[it]?.category==category})}.sortedByDescending{it.getLong("at")}
    }
    /** A conflict in any selected field rejects the whole group. Unselected fields are untouched. */
    fun rollbackPlan(event:JSONObject,current:JSONObject,selected:List<String>):Map<String,String> {
        val known=ids(event)
        require(selected.isNotEmpty()&&selected.distinct().size==selected.size&&selected.all{it in known})
        val changes=event.getJSONArray("changes")
        val result=linkedMapOf<String,String>()
        for(i in 0 until changes.length()){
            val d=changes.getJSONObject(i);val id=d.getString("id");if(id !in selected)continue
            val s=SettingsCatalog.byId[id]?:error("SCHEMA_CHANGED")
            check(s.reversible&&s.importable&&!s.sensitive&&"local_pin" in s.roles){"ACCESS_DENIED"}
            check(current.get(s.key).toString()==d.get("after").toString()){"ROLLBACK_CONFLICT"}
            result[id]=s.text(s.parse(s.text(d.get("before"))))
        }
        return result
    }
}
