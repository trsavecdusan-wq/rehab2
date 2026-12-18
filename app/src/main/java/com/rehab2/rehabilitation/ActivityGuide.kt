package com.rehab2.rehabilitation

import org.json.JSONObject

/** Called only with records already scoped to a single owner. Timing never ranks ability. */
object ActivityGuide {
    fun order(choices:List<String>,previous:String,history:List<JSONObject>,language:String):List<String>{
        val recent=history.filter{it.optString("language")==language&&it.optString("outcome") in setOf("COMPLETED","STOPPED","DECLINED")}
            .sortedByDescending{it.optLong("at")}.take(16)
        fun score(k:String):Int{
            val rows=recent.filter{it.optString("category")==k||it.optString("exercise")==k}
            return (if(k==previous)1000 else 0)+rows.size*2+
                (if(rows.firstOrNull()?.optString("outcome") in listOf("STOPPED","DECLINED"))50 else 0)
        }
        return choices.distinct().sortedBy(::score)
    }
    fun since(period:String,now:Long):Long=java.util.Calendar.getInstance().run{
        timeInMillis=now;set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0)
        set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)
        when(period){
            "week"->add(java.util.Calendar.DAY_OF_MONTH,-6)
            "month"->add(java.util.Calendar.MONTH,-1)
            else->Unit
        }
        timeInMillis
    }
}
