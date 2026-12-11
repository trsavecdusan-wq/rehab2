package com.rehab2.settings

import org.json.JSONObject

/** Projections of the existing audit only. Never mutates an event or invents an actor. */
object SettingsHistory {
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
