package com.rehab2.settings

import org.json.JSONObject

/** Durable per-recipient acknowledgements. A failed destination cannot block the others. */
object RecipientDelivery {
    private fun rows(row:JSONObject)=row.getJSONArray("deliveries").let{a->(0 until a.length()).map{a.getJSONObject(it)}}
    fun next(row:JSONObject,now:Long):JSONObject?=rows(row).firstOrNull{it.optString("state") !in setOf("accepted","manual_review")&&it.optLong("nextAt")<=now}
    fun refresh(row:JSONObject){val children=rows(row);require(children.isNotEmpty());val pending=children.filter{it.optString("state") !in setOf("accepted","manual_review")}
        row.put("state",if(children.all{it.optString("state")=="accepted"})"accepted" else if(pending.isEmpty())"manual_review" else "waiting")
        row.put("nextAt",pending.minOfOrNull{it.optLong("nextAt")}?:0)
    }
    fun accepted(row:JSONObject,delivery:JSONObject,receipt:String){require(receipt.isNotBlank());delivery.put("state","accepted").put("receipt",receipt);refresh(row)}
    fun failed(row:JSONObject,delivery:JSONObject,now:Long,manualReview:Boolean){val attempt=delivery.optInt("attempts")+1
        delivery.put("attempts",attempt).put("state",if(manualReview)"manual_review" else "error").put("nextAt",now+minOf(3600000L,30000L*(1L shl minOf(attempt,6))));refresh(row)
    }
}
