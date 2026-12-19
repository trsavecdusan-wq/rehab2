package com.rehab2.patient

import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Same encrypted patient database and central settings source. No microphone, speech,
 * answer text, profile names or hidden service. One bounded record per activity session. */
class UsageStore(private val db:RehabDatabase) {
    data class Permission(val enabled:Boolean,val revision:Long)
    fun permission(owner:String):Permission {
        val row=db.record(owner,"state","usage_settings")
        return Permission(row?.value?.optBoolean("tracking",false)==true,row?.revision?:0)
    }
    fun append(owner:String,activity:String,session:String,segment:JSONObject):Boolean = db.atomic {
        require(UUID.fromString(owner).toString()==owner&&UUID.fromString(session).toString()==session)
        require(activity in PatientUsage.activities)
        PatientUsage.interval(segment) // also validate explicitly uncertain evidence
        val permission=permission(owner)
        if(!permission.enabled||permission.revision!=segment.getLong("permissionRevision"))return@atomic false
        val id="usage_$session"
        val records=db.list(owner,"observation");val old=records.firstOrNull{it.id==id}
        for(r in records){
            if(r.id==id || r.value.optString("module")!=PatientUsage.MODULE)continue
            val parts=r.value.getJSONArray("segments")
            check(parts.length()<=1000)
            for(i in 0 until parts.length())
                check(parts.getJSONObject(i).getString("id")!=segment.getString("id")){"USAGE_REPLAY_CONFLICT"}
        }
        val value=if(old==null)JSONObject().put("schema",1).put("module",PatientUsage.MODULE).put("owner",owner)
            .put("activity",activity).put("session",session).put("segments",JSONArray()) else JSONObject(old.value.toString())
        require(value.getString("module")==PatientUsage.MODULE&&value.getString("owner")==owner&&value.getString("activity")==activity&&value.getString("session")==session)
        val segments=value.getJSONArray("segments")
        for(i in 0 until segments.length())if(segments.getJSONObject(i).getString("id")==segment.getString("id")) {
            check(PatientUsage.canonicalSegment(segments.getJSONObject(i))==PatientUsage.canonicalSegment(segment)){"USAGE_REPLAY_CONFLICT"};return@atomic true
        }
        require(segments.length()<1000&&records.count{it.value.optString("module")==PatientUsage.MODULE}<10000){"USAGE_CAPACITY"}
        segments.put(JSONObject(segment.toString()))
        db.put(owner,"observation",id,old?.revision?:0,value);true
    }
}
